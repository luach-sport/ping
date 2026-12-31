package com.luachsport.ping;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.PowerManager;
import java.util.Arrays;
import java.util.Random;

/**
 * The Bluetooth side of Lite. Android 4.4 can listen and connect, but not announce itself: so a Lite phone looks for
 * phones with the regular Ping, connects to one that holds something different (Meeting), and swaps with it.
 * Two Lite phones never see each other. Everything runs on the mesh thread (Mesh.h).
 */
final class Ble {
    private final Mesh m;
    private final Context ctx;
    final String node = U.hex(U.rnd(4), 4);
    private BluetoothAdapter ad;
    private BroadcastReceiver btState;
    private boolean running, scanning;
    private int gen = 0;
    /** When something new was last written, heard or met. */
    private long news;
    private byte[] told;
    private Runnable resting;
    private Meeting meeting;
    private long breatheUntil;
    /** More than a few phones around (read by Mesh from other threads). */
    volatile boolean crowded;

    private final Approach<BluetoothDevice> approach = new Approach<>(new Approach.Mine() {
        @Override public byte[] digest() { return m.node.store.digest(); }
        @Override public int version() { return -1; } // versions of the regular app don't concern Lite
    }, new Random());

    Ble(Mesh m) {
        this.m = m;
        this.ctx = m.ctx;
    }

    // ---------- start / stop ----------
    void start() {
        if (running) return;
        BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
        ad = bm == null ? null : bm.getAdapter();
        if (ad == null || !Phone.hasBle(ctx)) { m.status = "nobt"; m.changed(); return; }
        m.canAdvertise = false;
        watchSwitch();
        if (!ad.isEnabled()) { m.status = "btoff"; m.changed(); return; }
        running = true;
        news = System.currentTimeMillis();
        told = m.node.store.digest();
        Alive.started(ctx);
        m.status = "on";
        m.scanStarted = System.currentTimeMillis();
        search(gen);
        m.h.postDelayed(watchdog, 5_000);
        m.changed();
    }

    private void watchSwitch() {
        if (btState != null) return;
        btState = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                int s = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1);
                if (s == BluetoothAdapter.STATE_ON) m.h.post(() -> { if (!running && m.joined() && m.wantsRunning()) start(); });
                if (s == BluetoothAdapter.STATE_TURNING_OFF || s == BluetoothAdapter.STATE_OFF) m.h.post(() -> { teardown(); Alive.stopped(ctx); m.status = "btoff"; m.changed(); });
            }
        };
        ctx.registerReceiver(btState, new IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED));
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
        m.h.removeCallbacks(pumpLater);
        approach.clearQueue();
        quiet();
        if (meeting != null) meeting.end(false, "stop");
        meeting = null;
        Nap.awake(ctx, 0);
    }

    private final Runnable watchdog = new Runnable() {
        @Override public void run() {
            if (!running) return;
            Alive.beat(ctx);
            if (meeting != null) meeting.check(System.currentTimeMillis());
            m.h.postDelayed(this, 5_000);
        }
    };

    // ---------- looking for others ----------
    /** A few seconds of search, then a rest. No search while connected: old Bluetooth chips can't do both. */
    private void search(int g) {
        if (!running || g != gen) return;
        resting = null;
        boolean open = MainActivity.visible;
        if (meeting != null) { m.h.postDelayed(() -> search(g), 2_000); return; }
        long most = Turns.searchFor(open);
        Nap.awake(ctx, most + 4_000);
        Alive.beat(ctx);
        try {
            scanning = ad.startLeScan(heard);
            if (!scanning) m.lastError = "scan failed";
        } catch (Exception e) { scanning = false; m.lastError = "scan: " + e.getMessage(); }
        m.h.postDelayed(() -> { if (g == gen) rest(g); }, most);
    }

    private void rest(int g) {
        quiet();
        long rest = Turns.restFor(MainActivity.visible, screenOn(), System.currentTimeMillis() - news);
        Runnable next = () -> search(g);
        resting = next;
        if (!MainActivity.visible) Nap.set(ctx, rest);
        if (meeting == null) Nap.awake(ctx, 0);
        m.h.postDelayed(next, rest);
    }

    private void quiet() {
        try { if (scanning) ad.stopLeScan(heard); } catch (Exception ignored) { }
        scanning = false;
    }

    /** Ends a rest of the search, if it is in one. */
    void wake() {
        Runnable r = resting;
        if (!running || r == null) return;
        m.h.removeCallbacks(r);
        r.run();
    }

    @SuppressWarnings("deprecation")
    private boolean screenOn() {
        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        return pm == null || pm.isScreenOn();
    }

    private final BluetoothAdapter.LeScanCallback heard = new BluetoothAdapter.LeScanCallback() {
        @Override public void onLeScan(BluetoothDevice d, int rssi, byte[] record) {
            AdRecord a = AdRecord.read(record);
            if (a.ping || a.details != null) m.h.post(() -> seen(d, rssi, a));
        }
    };

    private void seen(BluetoothDevice d, int rssi, AdRecord a) {
        if (!running || m.node == null) return;
        long now = System.currentTimeMillis();
        String peer = "?" + d.getAddress();
        byte[] digest = null;
        m.sawAny(d.getAddress());
        if (a.details != null && a.details.length >= 12) {
            byte[] tag = Arrays.copyOfRange(a.details, 0, 4);
            if (!Arrays.equals(tag, m.node.net.tag)) { m.sawOtherNet(d.getAddress(), tag); return; }
            peer = U.hex(Arrays.copyOfRange(a.details, 4, 8), 4);
            digest = Arrays.copyOfRange(a.details, 8, 12);
            synchronized (m.near) { m.near.put(peer, now); }
            m.peerSeen(peer, rssi);
        }
        if (approach.seen(peer, d, digest, -1, now)) news = now;
        crowded = Pace.crowded(approach.around(now));
        pump();
    }

    // ---------- meeting them ----------
    /** The store changed: tell the phones seen in the last minutes, or search for one now. */
    void digestMaybeChanged() {
        m.h.post(() -> {
            if (!running || m.node == null || Arrays.equals(told, m.node.store.digest())) return;
            told = m.node.store.digest();
            news = System.currentTimeMillis();
            approach.changed(news);
            pump();
            if (meeting == null) wake();
        });
    }

    private void pump() {
        if (!running || meeting != null || m.node == null) return;
        long now = System.currentTimeMillis();
        Approach.Near<BluetoothDevice> k = now < breatheUntil ? null : approach.next(now, node -> false);
        if (k != null) {
            quiet();
            Nap.awake(ctx, Turns.SESSION_MAX);
            meeting = new Meeting(this, m, k.dev, k.node);
            meeting.connect();
        } else if (approach.waiting()) { m.h.removeCallbacks(pumpLater); m.h.postDelayed(pumpLater, 2_000); }
    }

    private final Runnable pumpLater = this::pump;

    /** peerNode2: how the phone called itself, when the announcement didn't say. */
    void met(Meeting who, String peerNode, String peerNode2, boolean ok, boolean more) {
        if (meeting != who) return;
        meeting = null;
        long now = System.currentTimeMillis();
        if (m.node != null) {
            approach.met(peerNode, ok, now);
            if (!peerNode2.isEmpty() && !peerNode2.equals(peerNode)) approach.met(peerNode2, ok, now);
        }
        if (!running) return;
        if (more) { breatheUntil = now + Turns.BREATHE; news = now; }
        Nap.awake(ctx, 15_000);
        m.h.postDelayed(this::pump, 500);
        if (more) m.h.postDelayed(this::wake, Turns.BREATHE);
    }
}
