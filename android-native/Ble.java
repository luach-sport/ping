package com.luachsport.ping;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattServer;
import android.bluetooth.BluetoothGattServerCallback;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.le.AdvertiseCallback;
import android.bluetooth.le.AdvertiseData;
import android.bluetooth.le.AdvertiseSettings;
import android.bluetooth.le.BluetoothLeAdvertiser;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanRecord;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import android.os.ParcelUuid;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Bluetooth side. Every phone at once:
 *  - announces itself (BLE advertising): "a Tir's phone of network X, node N, holding state D",
 *  - listens for others (BLE scan, a few seconds every half minute),
 *  - runs a small GATT server that other phones connect to,
 *  - connects to a phone it sees whose state differs from its own, and runs one Sync with it.
 * Phones that can't announce (some old ones) still find and connect to the others.
 * Everything runs on the mesh thread (Mesh.h); Bluetooth callbacks only hand over to it.
 */
@SuppressWarnings({ "MissingPermission", "deprecation" })
final class Ble {
    // פינג's own ids (not the old app's): an old copy still installed on a phone can't get in the way.
    static final UUID SERVICE = UUID.fromString("eef60001-c079-4f7d-a2df-0fd5a50db8cb");
    static final UUID IN = UUID.fromString("eef60002-c079-4f7d-a2df-0fd5a50db8cb");
    static final UUID OUT = UUID.fromString("eef60003-c079-4f7d-a2df-0fd5a50db8cb");
    static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    static final int MANUF = 0x0F7E;
    /** A meeting ends when nothing moved for IDLE_MAX (so a big picture on a slow phone can still finish), or after SESSION_MAX. */
    private static final long IDLE_MAX = 25_000, SESSION_MAX = 600_000;
    /** A characteristic value is at most 512 bytes, whatever MTU the phones agreed on. */
    static int pieceSize(int mtu) { return Math.max(20, Math.min(mtu - 3, 512)); }

    private final Mesh m;
    private final Context ctx;
    private final byte[] nodeId = U.rnd(4);
    private final String node = U.hex(nodeId, 4);
    private BluetoothManager bm;
    private BluetoothAdapter ad;
    private BluetoothLeAdvertiser adv;
    private BluetoothLeScanner scanner;
    private BluetoothGattServer server;
    private BluetoothGattCharacteristic outChar;
    private boolean running, scanning, advertising;
    private int gen = 0;
    private byte[] advDigest;
    private int advVersion;
    private BroadcastReceiver btState;

    private final Map<String, Peer> serverPeers = new HashMap<>();
    /** What waits to be sent to phones that connected here: {device, piece, what to run when it was sent}. */
    private final ArrayDeque<Object[]> notifyQ = new ArrayDeque<>();
    private Object[] notifyOnWay;
    private boolean notifying;
    private long notifyStarted;
    private Client client;

    Ble(Mesh m) {
        this.m = m;
        this.ctx = m.ctx;
    }

    // ---------- start / stop ----------
    void start() {
        if (running) return;
        if (!Phone.blePermsOk(ctx)) { m.status = "perms"; m.changed(); return; }
        bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
        ad = bm == null ? null : bm.getAdapter();
        if (ad == null) { m.status = "nobt"; m.changed(); return; }
        if (btState == null) {
            btState = new BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) {
                    int s = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1);
                    if (s == BluetoothAdapter.STATE_ON) m.h.post(() -> { if (!running && m.joined() && m.wantsRunning()) start(); });
                    if (s == BluetoothAdapter.STATE_TURNING_OFF || s == BluetoothAdapter.STATE_OFF) m.h.post(() -> { teardown(); Alive.stopped(ctx); m.status = "btoff"; m.changed(); });
                }
            };
            ctx.registerReceiver(btState, new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED));
        }
        if (!ad.isEnabled()) { m.status = "btoff"; m.changed(); return; }
        running = true;
        news = System.currentTimeMillis();
        Alive.started(ctx);
        m.status = "on";
        m.scanStarted = System.currentTimeMillis();
        try { openServer(); } catch (Exception e) { android.util.Log.w("Ping", "server", e); }
        advertise();
        scanCycle(gen);
        m.h.postDelayed(watchdog, 5_000);
        m.changed();
    }

    void stop() {
        if (btState != null) { try { ctx.unregisterReceiver(btState); } catch (Exception ignored) { } btState = null; }
        teardown();
    }

    private void teardown() {
        running = false;
        gen++;
        resting = null;
        m.h.removeCallbacks(watchdog);
        m.h.removeCallbacks(readvertise);
        m.h.removeCallbacks(pumpLater);
        approach.clearQueue();
        try { if (scanning && scanner != null) scanner.stopScan(scanCb); } catch (Exception ignored) { }
        scanning = false;
        try { if (advertising && adv != null) adv.stopAdvertising(advCb); } catch (Exception ignored) { }
        advertising = false;
        if (client != null) client.end(false, "stop");
        client = null;
        for (Peer p : new ArrayList<>(serverPeers.values())) { if (p.sync != null) p.sync.stop(false, "stop"); }
        serverPeers.clear();
        notifyQ.clear();
        notifyOnWay = null;
        notifying = false;
        try { if (server != null) server.close(); } catch (Exception ignored) { }
        server = null;
    }

    /** Checks stuck sessions and notifications every few seconds. */
    private final Runnable watchdog = new Runnable() {
        @Override public void run() {
            if (!running) return;
            Alive.beat(ctx);
            long now = System.currentTimeMillis();
            if (client != null && (now - client.active > IDLE_MAX || now - client.started > SESSION_MAX)) client.end(false, "timeout");
            for (Peer p : new ArrayList<>(serverPeers.values())) {
                if (now - p.active > IDLE_MAX || now - p.started > SESSION_MAX) { try { server.cancelConnection(p.dev); } catch (Exception ignored) { } drop(p.dev.getAddress()); }
            }
            if (notifying && now - notifyStarted > 3_000) { notifying = false; notifyOnWay = null; notifyNext(); }
            m.h.postDelayed(this, 5_000);
        }
    };

    // ---------- announcing ----------
    private byte[] advPayload(byte[] digest) {
        byte[] p = new byte[14];
        System.arraycopy(m.node.net.tag, 0, p, 0, 4);
        System.arraycopy(nodeId, 0, p, 4, 4);
        System.arraycopy(digest, 0, p, 8, 4);
        p[12] = (byte) (advVersion >> 8);
        p[13] = (byte) advVersion;
        return p;
    }

    private void advertise() {
        if (!running || m.node == null) return;
        adv = ad.getBluetoothLeAdvertiser();
        if (adv == null || (Build.VERSION.SDK_INT < 26 && !ad.isMultipleAdvertisementSupported())) {
            m.canAdvertise = false;
            return;
        }
        try { if (advertising) adv.stopAdvertising(advCb); } catch (Exception ignored) { }
        advDigest = m.node.store.digest();
        advVersion = Math.min(0xFFFF, m.updater.files.bestVersion());
        AdvertiseSettings s = new AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .setConnectable(true).setTimeout(0).build();
        AdvertiseData d = new AdvertiseData.Builder().addServiceUuid(new ParcelUuid(SERVICE)).setIncludeDeviceName(false).setIncludeTxPowerLevel(false).build();
        AdvertiseData sr = new AdvertiseData.Builder().addManufacturerData(MANUF, advPayload(advDigest)).setIncludeDeviceName(false).setIncludeTxPowerLevel(false).build();
        try { adv.startAdvertising(s, d, sr, advCb); advertising = true; } catch (Exception e) { advertising = false; m.canAdvertise = false; }
    }

    private final AdvertiseCallback advCb = new AdvertiseCallback() {
        @Override public void onStartSuccess(AdvertiseSettings s) { m.canAdvertise = true; m.advBusy = false; }
        @Override public void onStartFailure(int code) {
            m.h.post(() -> {
                advertising = false;
                m.lastError = "advertise failed " + code;
                // 2 = too many advertisers: another app holds the phone's Bluetooth announcing (often an old copy of this app)
                m.advBusy = code == ADVERTISE_FAILED_TOO_MANY_ADVERTISERS;
                if (code == ADVERTISE_FAILED_FEATURE_UNSUPPORTED) m.canAdvertise = false;
                else if (code != ADVERTISE_FAILED_ALREADY_STARTED && running) m.h.postDelayed(Ble.this::advertise, 10_000);
                m.changed();
            });
        }
    };

    /**
     * The store changed (I wrote something, or a meeting brought something new): announce the new state at once,
     * and go to the phones seen in the last minutes right away instead of waiting for them to notice. This is
     * what makes a message hop on quickly from phone to phone.
     */
    void digestMaybeChanged() {
        m.h.post(() -> {
            if (!running || m.node == null) return;
            boolean same = advDigest != null && Arrays.equals(advDigest, m.node.store.digest()) && advVersion == Math.min(0xFFFF, m.updater.files.bestVersion());
            if (same) return;
            if (m.canAdvertise) { m.h.removeCallbacks(readvertise); m.h.postDelayed(readvertise, 300); }
            else { advDigest = m.node.store.digest(); advVersion = Math.min(0xFFFF, m.updater.files.bestVersion()); }
            news = System.currentTimeMillis();
            approach.changed(news);
            wake();
            pump();
        });
    }

    private final Runnable readvertise = this::advertise;

    // ---------- looking for others ----------
    /**
     * Searches in rounds: almost all the time while the app is open, a third of the time in the background, and less
     * when the screen is off and nothing new came for a while. Announcing never stops, so a phone that does have
     * something new finds this one also while it rests.
     */
    private void scanCycle(int g) {
        if (!running || g != gen) return;
        resting = null;
        Alive.beat(ctx);
        boolean open = MainActivity.visible;
        scanner = ad.getBluetoothLeScanner();
        if (scanner == null) { m.h.postDelayed(() -> scanCycle(g), Pace.restFor(false, false)); return; }
        try {
            List<ScanFilter> f = new ArrayList<>();
            f.add(new ScanFilter.Builder().setServiceUuid(new ParcelUuid(SERVICE)).build());
            ScanSettings ss = new ScanSettings.Builder()
                .setScanMode(open ? ScanSettings.SCAN_MODE_LOW_LATENCY : ScanSettings.SCAN_MODE_BALANCED).build();
            scanner.startScan(f, ss, scanCb);
            scanning = true;
        } catch (Exception e) { scanning = false; m.lastError = "scan: " + e.getMessage(); }
        m.h.postDelayed(() -> {
            if (g != gen) return;
            try { if (scanning) scanner.stopScan(scanCb); } catch (Exception ignored) { }
            scanning = false;
            boolean quiet = !MainActivity.visible && Pace.quiet(screenOn(), advertising && m.canAdvertise && !m.advBusy, System.currentTimeMillis() - news);
            long rest = Pace.restFor(MainActivity.visible, quiet);
            Runnable next = () -> scanCycle(g);
            if (quiet) { resting = next; Nap.set(ctx, rest + 5_000); }
            m.h.postDelayed(next, rest);
        }, Pace.searchFor(open));
    }

    /** When something new was last written, heard or met. */
    private long news;
    /** The search is in its longer rest: this ends it. */
    private Runnable resting;

    /** Ends the longer rest of the search, if it is in one. */
    void wake() {
        Runnable r = resting;
        if (!running || r == null) return;
        m.h.removeCallbacks(r);
        r.run();
    }

    private boolean screenOn() {
        android.os.PowerManager pm = (android.os.PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        return pm == null || pm.isInteractive();
    }

    private final ScanCallback scanCb = new ScanCallback() {
        @Override public void onScanResult(int type, ScanResult r) { m.h.post(() -> seen(r)); }
        @Override public void onBatchScanResults(List<ScanResult> rs) { for (ScanResult r : rs) m.h.post(() -> seen(r)); }
        @Override public void onScanFailed(int code) { m.h.post(() -> { scanning = false; m.lastError = "scan failed " + code; }); }
    };

    /** Whom to connect to, and when. */
    private final Approach<BluetoothDevice> approach = new Approach<>(new Approach.Mine() {
        @Override public byte[] digest() { return m.node.store.digest(); }
        @Override public int version() { return Math.min(0xFFFF, m.updater.files.bestVersion()); }
    }, new java.util.Random());
    /** More than a few phones around (read by Mesh from other threads). */
    volatile boolean crowded;

    /** A phone that is connected here right now needs no second connection. */
    private boolean busyWith(String peerNode) {
        for (Peer p : serverPeers.values()) if (p.sync != null && peerNode.equals(p.sync.peerNode)) return true;
        return false;
    }

    private void seen(ScanResult r) {
        if (!running || m.node == null) return;
        ScanRecord rec = r.getScanRecord();
        byte[] p = rec == null ? null : rec.getManufacturerSpecificData(MANUF);
        String peerNode;
        byte[] digest = null;
        int peerVersion = -1;
        m.sawAny(r.getDevice().getAddress());
        if (p != null && p.length >= 12) {
            if (!Arrays.equals(Arrays.copyOfRange(p, 0, 4), m.node.net.tag)) { m.sawOtherNet(r.getDevice().getAddress(), Arrays.copyOfRange(p, 0, 4)); return; } // another network
            peerNode = U.hex(Arrays.copyOfRange(p, 4, 8), 4);
            digest = Arrays.copyOfRange(p, 8, 12);
            if (p.length >= 14) peerVersion = (p[12] & 0xFF) << 8 | (p[13] & 0xFF);
            if (peerNode.equals(node)) return;
        } else peerNode = "?" + r.getDevice().getAddress(); // the answer with the details didn't arrive
        long now = System.currentTimeMillis();
        if (digest != null) {
            synchronized (m.near) { m.near.put(peerNode, now); }
            m.peerSeen(peerNode, r.getRssi());
        }
        if (approach.seen(peerNode, r.getDevice(), digest, peerVersion, now)) news = now;
        crowded = Pace.crowded(approach.around(now));
        pump();
    }

    /** Connects to the next phone waiting, one at a time. */
    private void pump() {
        if (!running || client != null || m.node == null) return;
        Approach.Near<BluetoothDevice> k = approach.next(System.currentTimeMillis(), this::busyWith);
        if (k != null) {
            client = new Client(k.dev, k.node);
            client.connect();
        } else if (approach.waiting()) { m.h.removeCallbacks(pumpLater); m.h.postDelayed(pumpLater, 2_000); }
    }

    private final Runnable pumpLater = this::pump;

    private void synced(String peerNode, boolean ok) {
        if (m.node != null) approach.met(peerNode, ok, System.currentTimeMillis());
    }

    // ---------- this phone connects to another (it starts the Sync) ----------
    private final class Client extends BluetoothGattCallback {
        final BluetoothDevice dev;
        final String peerNode;
        final long started = System.currentTimeMillis();
        long active = started;
        final Outbox box = new Outbox();
        final Chunks.Joiner join = new Chunks.Joiner();
        BluetoothGatt g;
        BluetoothGattCharacteristic in;
        Sync sync;
        int mtu = 23;
        boolean discovered, over, refreshed;
        /** Both sides have everything, and it really arrived. */
        boolean done, told;

        Client(BluetoothDevice d, String peerNode) { dev = d; this.peerNode = peerNode; }

        void connect() {
            try {
                g = Build.VERSION.SDK_INT >= 23 ? dev.connectGatt(ctx, false, this, BluetoothDevice.TRANSPORT_LE) : dev.connectGatt(ctx, false, this);
            } catch (Exception e) { end(false, "connect"); return; }
            m.h.postDelayed(() -> { if (!over && sync == null) end(false, "slow connect"); }, 15_000);
        }

        @Override public void onConnectionStateChange(BluetoothGatt gatt, int status, int state) {
            m.h.post(() -> {
                if (over) return;
                if (state == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                    active = System.currentTimeMillis();
                    // a shorter connection interval: several times faster for pictures and updates
                    try { gatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH); } catch (Exception ignored) { }
                    if (!gatt.requestMtu(517)) discover();
                    else m.h.postDelayed(() -> { if (!discovered) discover(); }, 2_500); // some phones never answer
                } else end(done, "disconnected " + status);
            });
        }

        @Override public void onMtuChanged(BluetoothGatt gatt, int newMtu, int status) {
            m.h.post(() -> { if (status == BluetoothGatt.GATT_SUCCESS) mtu = newMtu; if (!discovered) discover(); });
        }

        void discover() {
            if (over || discovered) return;
            discovered = true;
            if (!g.discoverServices()) end(false, "discover");
        }

        @Override public void onServicesDiscovered(BluetoothGatt gatt, int status) {
            m.h.post(() -> {
                if (over) return;
                BluetoothGattService s = gatt.getService(SERVICE);
                if (status != BluetoothGatt.GATT_SUCCESS || s == null) {
                    // Android may remember an old list of services from this address: clear it once and look again
                    if (!refreshed && refreshCache(gatt)) { refreshed = true; m.h.postDelayed(() -> { if (!over && !gatt.discoverServices()) end(false, "discover"); }, 600); return; }
                    end(false, "no service");
                    return;
                }
                in = s.getCharacteristic(IN);
                BluetoothGattCharacteristic out = s.getCharacteristic(OUT);
                if (in == null || out == null) { end(false, "no chars"); return; }
                gatt.setCharacteristicNotification(out, true);
                BluetoothGattDescriptor d = out.getDescriptor(CCCD);
                if (d == null) { end(false, "no cccd"); return; }
                d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
                if (!gatt.writeDescriptor(d)) end(false, "subscribe");
            });
        }

        @Override public void onDescriptorWrite(BluetoothGatt gatt, BluetoothGattDescriptor d, int status) {
            m.h.post(() -> {
                if (over || sync != null) return;
                if (status != BluetoothGatt.GATT_SUCCESS) { end(false, "subscribe " + status); return; }
                sync = new Sync(m.node.store, m.node.id(), node, true, new Sync.Out() {
                    @Override public void send(byte[] msg) { send(msg, null); }
                    @Override public void send(byte[] msg, Runnable arrived) { box.add(Chunks.split(msg, pieceSize(mtu)), arrived); writeNext(); }
                    @Override public void finished(boolean ok, String why) {
                        if (!ok) { m.h.postDelayed(() -> end(false, why), 300); return; }
                        // what this phone gives may still be on its way: hang up only when all of it arrived
                        box.whenEmpty(() -> { done = true; tell(true, why); m.h.postDelayed(() -> end(true, why), 300); });
                    }
                }, m::arrived).withUpdates(m.updater.files);
                sync.start();
            });
        }

        void tell(boolean ok, String why) {
            if (told || sync == null) return;
            told = true;
            m.synced(peerNode, sync.peerUser, ok, why);
        }

        void writeNext() {
            byte[] c = over ? null : box.next();
            if (c == null) return;
            in.setValue(c);
            in.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
            if (g.writeCharacteristic(in)) box.took();
            else m.h.postDelayed(this::writeNext, 40); // busy: try again in a moment
        }

        @Override public void onCharacteristicWrite(BluetoothGatt gatt, BluetoothGattCharacteristic c, int status) {
            m.h.post(() -> {
                active = System.currentTimeMillis();
                if (over) return;
                if (status != BluetoothGatt.GATT_SUCCESS) { end(false, "write " + status); return; }
                box.arrived();
                writeNext();
            });
        }

        @Override public void onCharacteristicChanged(BluetoothGatt gatt, BluetoothGattCharacteristic c) {
            byte[] v = c.getValue();
            if (v != null) piece(v.clone());
        }

        @Override public void onCharacteristicChanged(BluetoothGatt gatt, BluetoothGattCharacteristic c, byte[] value) {
            if (value != null) piece(value.clone());
        }

        void piece(byte[] v) {
            m.h.post(() -> {
                active = System.currentTimeMillis();
                if (over || sync == null) return;
                try {
                    byte[] whole = join.feed(v);
                    if (whole != null) sync.onMessage(whole);
                } catch (Exception e) { end(false, "too big"); }
            });
        }

        private boolean refreshCache(BluetoothGatt gatt) {
            try {
                java.lang.reflect.Method r = gatt.getClass().getMethod("refresh");
                return (Boolean) r.invoke(gatt);
            } catch (Exception e) { return false; }
        }

        void end(boolean ok, String why) {
            if (over) return;
            over = true;
            if (sync != null && !sync.isOver()) sync.stop(false, why);
            tell(ok, why);
            try { if (g != null) { g.disconnect(); g.close(); } } catch (Exception ignored) { }
            if (client == this) client = null;
            synced(peerNode, ok);
            if (sync != null && !sync.peerNode.isEmpty() && !sync.peerNode.equals(peerNode)) synced(sync.peerNode, ok);
            if (!ok) m.peerFailed(peerNode, why);
            m.h.postDelayed(Ble.this::pump, 300);
        }
    }

    // ---------- other phones connect to this one ----------
    private static final class Peer {
        final BluetoothDevice dev;
        final long started = System.currentTimeMillis();
        long active = started;
        final Chunks.Joiner join = new Chunks.Joiner();
        int mtu = 23;
        Sync sync;
        Peer(BluetoothDevice d) { dev = d; }
    }

    private void openServer() {
        server = bm.openGattServer(ctx, serverCb);
        if (server == null) return;
        BluetoothGattService s = new BluetoothGattService(SERVICE, BluetoothGattService.SERVICE_TYPE_PRIMARY);
        BluetoothGattCharacteristic in = new BluetoothGattCharacteristic(IN,
            BluetoothGattCharacteristic.PROPERTY_WRITE, BluetoothGattCharacteristic.PERMISSION_WRITE);
        outChar = new BluetoothGattCharacteristic(OUT,
            BluetoothGattCharacteristic.PROPERTY_NOTIFY | BluetoothGattCharacteristic.PROPERTY_READ, BluetoothGattCharacteristic.PERMISSION_READ);
        outChar.addDescriptor(new BluetoothGattDescriptor(CCCD, BluetoothGattDescriptor.PERMISSION_READ | BluetoothGattDescriptor.PERMISSION_WRITE));
        s.addCharacteristic(in);
        s.addCharacteristic(outChar);
        server.addService(s);
    }

    private void drop(String addr) {
        Peer p = serverPeers.remove(addr);
        if (p != null && p.sync != null && !p.sync.isOver()) p.sync.stop(false, "gone");
        for (java.util.Iterator<Object[]> it = notifyQ.iterator(); it.hasNext(); ) {
            if (((BluetoothDevice) it.next()[0]).getAddress().equals(addr)) it.remove();
        }
    }

    private Peer peer(BluetoothDevice d) {
        Peer p = serverPeers.get(d.getAddress());
        if (p == null) { p = new Peer(d); serverPeers.put(d.getAddress(), p); }
        return p;
    }

    private final BluetoothGattServerCallback serverCb = new BluetoothGattServerCallback() {
        @Override public void onConnectionStateChange(BluetoothDevice d, int status, int state) {
            m.h.post(() -> {
                if (state == BluetoothProfile.STATE_CONNECTED) peer(d);
                else if (state == BluetoothProfile.STATE_DISCONNECTED) drop(d.getAddress());
            });
        }

        @Override public void onMtuChanged(BluetoothDevice d, int mtu) { m.h.post(() -> peer(d).mtu = mtu); }

        @Override public void onDescriptorWriteRequest(BluetoothDevice d, int req, BluetoothGattDescriptor desc, boolean prepared, boolean needsReply, int offset, byte[] value) {
            if (needsReply) respond(d, req, null);
            m.h.post(() -> {
                if (!running || m.node == null) return;
                Peer p = peer(d);
                if (p.sync != null) return;
                p.sync = new Sync(m.node.store, m.node.id(), node, false, new Sync.Out() {
                    @Override public void send(byte[] msg) { send(msg, null); }
                    @Override public void send(byte[] msg, Runnable arrived) {
                        List<byte[]> cs = Chunks.split(msg, pieceSize(p.mtu));
                        for (int i = 0; i < cs.size(); i++) notifyQ.add(new Object[] { d, cs.get(i), i == cs.size() - 1 ? arrived : null });
                        notifyNext();
                    }
                    @Override public void finished(boolean ok, String why) {
                        m.synced(p.sync.peerNode, p.sync.peerUser, ok, why);
                        synced(p.sync.peerNode, ok); // it just met me: no need to go back to it at once
                    }
                }, m::arrived).withUpdates(m.updater.files);
            });
        }

        @Override public void onCharacteristicWriteRequest(BluetoothDevice d, int req, BluetoothGattCharacteristic c, boolean prepared, boolean needsReply, int offset, byte[] value) {
            if (needsReply) respond(d, req, null);
            byte[] v = value == null ? null : value.clone();
            m.h.post(() -> {
                Peer p = serverPeers.get(d.getAddress());
                if (p == null || p.sync == null || v == null) return;
                p.active = System.currentTimeMillis();
                try {
                    byte[] whole = p.join.feed(v);
                    if (whole != null) p.sync.onMessage(whole);
                } catch (Exception e) { p.sync.stop(false, "too big"); try { server.cancelConnection(d); } catch (Exception ignored) { } }
            });
        }

        @Override public void onCharacteristicReadRequest(BluetoothDevice d, int req, int offset, BluetoothGattCharacteristic c) { respond(d, req, new byte[0]); }

        @Override public void onDescriptorReadRequest(BluetoothDevice d, int req, int offset, BluetoothGattDescriptor desc) { respond(d, req, new byte[] { 0, 0 }); }

        @Override public void onNotificationSent(BluetoothDevice d, int status) {
            m.h.post(() -> {
                Peer p = serverPeers.get(d.getAddress());
                if (p != null) p.active = System.currentTimeMillis();
                Object[] sent = notifyOnWay;
                notifyOnWay = null;
                notifying = false;
                if (p != null && sent != null && sent[2] != null && status == BluetoothGatt.GATT_SUCCESS) ((Runnable) sent[2]).run();
                notifyNext();
            });
        }
    };

    private void respond(BluetoothDevice d, int req, byte[] value) {
        try { if (server != null) server.sendResponse(d, req, BluetoothGatt.GATT_SUCCESS, 0, value); } catch (Exception ignored) { }
    }

    /** One notification at a time for all connected phones (they share one characteristic). */
    private void notifyNext() {
        if (notifying || notifyQ.isEmpty() || server == null) return;
        Object[] o = notifyQ.peek();
        BluetoothDevice d = (BluetoothDevice) o[0];
        byte[] v = (byte[]) o[1];
        if (!serverPeers.containsKey(d.getAddress())) { notifyQ.poll(); notifyNext(); return; }
        boolean ok;
        try {
            if (Build.VERSION.SDK_INT >= 33) ok = server.notifyCharacteristicChanged(d, outChar, false, v) == 0;
            else { outChar.setValue(v); ok = server.notifyCharacteristicChanged(d, outChar, false); }
        } catch (Exception e) { ok = false; }
        if (ok) { notifyOnWay = notifyQ.poll(); notifying = true; notifyStarted = System.currentTimeMillis(); }
        else m.h.postDelayed(this::notifyNext, 40);
    }
}
