package com.luachsport.ping;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothProfile;
import android.os.Handler;
import android.os.Looper;
import java.util.List;
import java.util.UUID;

/**
 * One connection from this Lite phone to a phone with the regular Ping, and the Sync that runs in it. Android 4.4
 * can't ask for bigger pieces, so everything goes 20 bytes at a time: text is quick, a picture takes a minute or two.
 */
final class Meeting extends BluetoothGattCallback {
    static final UUID SERVICE = UUID.fromString("eef60001-c079-4f7d-a2df-0fd5a50db8cb");
    static final UUID IN = UUID.fromString("eef60002-c079-4f7d-a2df-0fd5a50db8cb");
    static final UUID OUT = UUID.fromString("eef60003-c079-4f7d-a2df-0fd5a50db8cb");
    static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    static final int PIECE = 20;

    private final Ble ble;
    private final Mesh m;
    private final BluetoothDevice dev;
    private final String peerNode;
    private final long started = System.currentTimeMillis();
    private long active = started;
    private final Outbox box = new Outbox();
    private final Chunks.Joiner join = new Chunks.Joiner();
    private volatile BluetoothGatt g;
    private BluetoothGattCharacteristic in;
    private Sync sync;
    /** Pieces of mine that haven't arrived yet. */
    private int left;
    private boolean discovered, over, refreshed, done, told;

    Meeting(Ble ble, Mesh m, BluetoothDevice dev, String peerNode) {
        this.ble = ble;
        this.m = m;
        this.dev = dev;
        this.peerNode = peerNode;
    }

    /** Connecting starts on the main thread: some phones of those years do it only there. */
    void connect() {
        new Handler(Looper.getMainLooper()).post(() -> {
            try { g = dev.connectGatt(m.ctx, false, this); } catch (Exception e) { android.util.Log.w("Ping", "connect", e); }
            if (g == null) m.h.post(() -> end(false, "connect"));
        });
        m.h.postDelayed(() -> { if (sync == null) end(false, "slow connect"); }, 20_000);
    }

    void check(long now) {
        if (now - active > Turns.IDLE_MAX || now - started > Turns.SESSION_MAX) end(false, "timeout");
    }

    @Override public void onConnectionStateChange(BluetoothGatt gatt, int status, int state) {
        m.h.post(() -> {
            if (over) return;
            g = gatt;
            if (state == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                active = System.currentTimeMillis();
                m.h.postDelayed(this::discover, 300); // a moment for the old Bluetooth to settle
            } else end(done, "disconnected " + status);
        });
    }

    private void discover() {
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
                if (!refreshed && refresh(gatt)) { refreshed = true; m.h.postDelayed(() -> { if (!over && !gatt.discoverServices()) end(false, "discover"); }, 600); return; }
                end(false, "no service");
                return;
            }
            in = s.getCharacteristic(IN);
            BluetoothGattCharacteristic out = s.getCharacteristic(OUT);
            BluetoothGattDescriptor d = out == null ? null : out.getDescriptor(CCCD);
            if (in == null || d == null) { end(false, "no chars"); return; }
            gatt.setCharacteristicNotification(out, true);
            d.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
            if (!gatt.writeDescriptor(d)) end(false, "subscribe");
        });
    }

    @Override public void onDescriptorWrite(BluetoothGatt gatt, BluetoothGattDescriptor d, int status) {
        m.h.post(() -> {
            if (over || sync != null || m.node == null) return;
            if (status != BluetoothGatt.GATT_SUCCESS) { end(false, "subscribe " + status); return; }
            sync = new Sync(m.node.store, m.node.id(), ble.node, true, new Sync.Out() {
                @Override public void send(byte[] msg) { send(msg, null); }
                @Override public void send(byte[] msg, Runnable arrived) { List<byte[]> l = Chunks.split(msg, PIECE); left += l.size(); box.add(l, arrived); write(); }
                @Override public void finished(boolean ok, String why) {
                    if (!ok) { m.h.postDelayed(() -> end(false, why), 300); return; }
                    // what this phone gives may still be on its way: hang up only when all of it arrived
                    box.whenEmpty(() -> { done = true; tell(true, why); m.h.postDelayed(() -> end(true, why), 300); });
                }
            }, m.arrived); // no withUpdates: versions of the regular app are never sent to Lite
            sync.start();
        });
    }

    private void write() {
        byte[] c = over ? null : box.next();
        if (c == null) return;
        in.setValue(c);
        in.setWriteType(BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT);
        if (g.writeCharacteristic(in)) box.took();
        else m.h.postDelayed(this::write, 40); // busy: try again in a moment
    }

    @Override public void onCharacteristicWrite(BluetoothGatt gatt, BluetoothGattCharacteristic c, int status) {
        m.h.post(() -> {
            active = System.currentTimeMillis();
            if (over) return;
            if (status != BluetoothGatt.GATT_SUCCESS) { end(false, "write " + status); return; }
            left--;
            box.arrived();
            write();
        });
    }

    @Override public void onCharacteristicChanged(BluetoothGatt gatt, BluetoothGattCharacteristic c) {
        byte[] v = c.getValue();
        if (v == null) return;
        byte[] piece = v.clone();
        m.h.post(() -> {
            active = System.currentTimeMillis();
            if (over || sync == null) return;
            try {
                byte[] whole = join.feed(piece);
                if (whole == null) return;
                sync.onMessage(whole);
                if (!sync.isOver() && Turns.letGo(started, active, true, left == 0)) { done = true; tell(true, "more later"); end(true, "more later"); }
            } catch (Exception e) { end(false, "too big"); }
        });
    }

    private static boolean refresh(BluetoothGatt gatt) {
        try { return (Boolean) gatt.getClass().getMethod("refresh").invoke(gatt); } catch (Exception e) { return false; }
    }

    private void tell(boolean ok, String why) {
        if (told || sync == null) return;
        told = true;
        m.synced(peerNode, sync.peerUser, ok, why);
    }

    void end(boolean ok, String why) {
        if (over) return;
        over = true;
        if (sync != null && !sync.isOver()) sync.stop(false, why);
        tell(ok, why);
        BluetoothGatt was = g;
        if (was != null) {
            try { was.disconnect(); } catch (Exception ignored) { }
            // closing in the same moment leaves the connection open on some old phones
            m.h.postDelayed(() -> { try { was.close(); } catch (Exception ignored) { } }, 400);
        }
        if (!ok) m.peerFailed(peerNode, why);
        ble.met(this, peerNode, sync == null ? "" : sync.peerNode, ok, "more later".equals(why));
    }
}
