package com.luachsport.ping;

import java.util.ArrayDeque;
import java.util.List;

/**
 * The pieces one connection still has to send, one on its way at a time. The connection may only be closed when
 * everything arrived (whenEmpty); closing earlier used to cut updates and pictures in the middle.
 */
final class Outbox {
    private static final class Piece {
        final byte[] data;
        final Runnable arrived;
        Piece(byte[] d, Runnable a) { data = d; arrived = a; }
    }

    private final ArrayDeque<Piece> q = new ArrayDeque<>();
    private Piece onWay;
    private Runnable whenEmpty;

    /** arrived: called when the last of these pieces reached the other phone. */
    void add(List<byte[]> pieces, Runnable arrived) {
        for (int i = 0; i < pieces.size(); i++) q.add(new Piece(pieces.get(i), i == pieces.size() - 1 ? arrived : null));
    }

    /** The piece to send now, or null (nothing left, or one is still on its way). */
    byte[] next() { return onWay != null || q.isEmpty() ? null : q.peek().data; }

    /** Bluetooth took the piece that next() gave. */
    void took() { onWay = q.poll(); }

    /** The piece on its way reached the other phone. */
    void arrived() {
        Piece p = onWay;
        onWay = null;
        if (p != null && p.arrived != null) p.arrived.run();
        check();
    }

    /** Runs once, when everything was sent and arrived (at once, if that is already so). */
    void whenEmpty(Runnable r) { whenEmpty = r; check(); }

    private void check() {
        if (whenEmpty == null || onWay != null || !q.isEmpty()) return;
        Runnable r = whenEmpty;
        whenEmpty = null;
        r.run();
    }
}
