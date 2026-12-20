package com.luachsport.ping;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Whom to connect to, and when. With a few phones around: everyone who has something different, at once. In a full
 * room: new things go straight to two phones, and any other phone is approached only if it still has something
 * different after a short random wait – so 30 phones don't all run to each other for every message.
 * Plain Java (tested on a PC); Ble does the connecting.
 */
final class Approach<D> {
    /** What this phone holds now. */
    interface Mine { byte[] digest(); int version(); }

    /** Another phone of the network. */
    static final class Near<D> {
        final String node;
        D dev;
        long seen, nextTry;
        int fails, version = -1;
        byte[] digest;
        private boolean queued;
        /** In a crowd: not before this (0 = not decided yet), and what it was queued for is old news after this. */
        private long waitUntil, staleAt = Long.MAX_VALUE;
        Near(String node) { this.node = node; }
    }

    static final long RECENT = 180_000, AROUND = 90_000, AGAIN = 4_000, RESYNC_BLIND = 60_000;
    private static final long FRESH = 3_000, FRESH_FAN = 6_000, FORGET = 15 * 60_000;

    private final Mine mine;
    private final Random dice;
    private final Map<String, Near<D>> known = new HashMap<>();
    private final ArrayDeque<Near<D>> queue = new ArrayDeque<>();

    Approach(Mine mine, Random dice) { this.mine = mine; this.dice = dice; }

    private Near<D> known(String node) {
        Near<D> k = known.get(node);
        if (k == null) { k = new Near<>(node); known.put(node, k); }
        return k;
    }

    void clearQueue() { for (Near<D> k : queue) k.queued = false; queue.clear(); }

    boolean waiting() { return !queue.isEmpty(); }

    /** How many phones of the network are around now. */
    int around(long now) {
        int n = 0;
        for (Near<D> k : known.values()) if (k.digest != null && now - k.seen < AROUND) n++;
        return n;
    }

    /** Is there anything to swap with this phone? (Different messages, or a different app version.) */
    private boolean needs(Near<D> k) {
        if (k.digest == null) return true; // can't tell: try (with a longer wait)
        return !Arrays.equals(k.digest, mine.digest()) || (k.version >= 0 && k.version != mine.version());
    }

    private void enqueue(Near<D> k, long staleAt) {
        k.staleAt = staleAt;
        if (k.queued) return;
        k.queued = true;
        queue.add(k);
    }

    /**
     * The search heard a phone. digest null = it didn't say what it holds. Returns whether there is something to swap
     * (not counting a phone that doesn't say, or that keeps failing or is blocked: those are no reason to stay awake).
     */
    boolean seen(String node, D dev, byte[] digest, int version, long now) {
        Near<D> k = known(node);
        k.dev = dev;
        k.seen = now;
        k.digest = digest;
        k.version = version;
        if (!needs(k)) { k.waitUntil = 0; return false; }
        int around = around(now);
        if (digest == null || !Pace.crowded(around)) enqueue(k, Long.MAX_VALUE);
        else if (k.queued) k.staleAt = now + FRESH;
        else if (k.waitUntil == 0) k.waitUntil = now + Pace.spread(around, dice.nextDouble());
        else if (now >= k.waitUntil) enqueue(k, now + FRESH);
        return digest != null && k.fails < 3;
    }

    /** This phone has something new: tell the others without waiting for them to notice. */
    void changed(long now) {
        List<Near<D>> near = new ArrayList<>();
        for (Iterator<Near<D>> it = known.values().iterator(); it.hasNext(); ) {
            Near<D> k = it.next();
            k.waitUntil = 0;
            if (now - k.seen < RECENT) near.add(k);
            else if (now - k.seen > FORGET && !k.queued) it.remove();
        }
        if (!Pace.crowded(around(now))) { for (Near<D> k : near) enqueue(k, Long.MAX_VALUE); return; }
        clearQueue();
        Collections.shuffle(near, dice);
        int told = 0;
        for (Near<D> k : near) {
            if (told >= Pace.FAN) break;
            if (k.digest == null || now - k.seen > AROUND) continue;
            enqueue(k, now + FRESH_FAN);
            told++;
        }
    }

    interface Busy { boolean with(String node); }

    /** The next phone to connect to, or null. A phone that failed waits longer each time. */
    Near<D> next(long now, Busy busy) {
        for (int i = queue.size(); i > 0; i--) {
            Near<D> k = queue.poll();
            k.queued = false;
            if (k.dev == null || now - k.seen > RECENT) continue;
            if (k.digest != null && !needs(k)) continue;
            if (now > k.staleAt) { k.waitUntil = now; continue; } // look again first
            if (now < k.nextTry || busy.with(k.node)) { enqueue(k, k.staleAt); continue; }
            k.nextTry = now + (k.digest == null ? RESYNC_BLIND : AGAIN);
            return k;
        }
        return null;
    }

    /** A meeting with this phone ended (whoever started it). */
    void met(String node, boolean ok, long now) {
        if (node == null || node.isEmpty()) return;
        Near<D> k = known(node);
        if (ok) { k.fails = 0; k.nextTry = now + AGAIN; k.digest = mine.digest(); }
        else { k.fails = Math.min(k.fails + 1, 5); k.nextTry = now + Math.min(60_000L, 4_000L << k.fails); }
    }
}
