package com.luachsport.ping;

/**
 * How hard this phone works: when it searches, how long it waits before approaching others, when receipts go out.
 * Only the rules (plain Java, tested on a PC); Ble, Approach and Mesh follow them.
 */
final class Pace {
    private Pace() { }

    private static final long MINUTE = 60_000;

    // ---------- searching ----------
    /** Nothing new for this long with the screen off: the search rests longer. */
    static final long QUIET_AFTER = 5 * MINUTE;

    static long searchFor(boolean open) { return open ? 12_000 : 8_000; }

    static long restFor(boolean open, boolean quiet) { return open ? 3_000 : quiet ? 42_000 : 14_000; }

    /** A phone that can't announce itself is found by nobody, so it must keep searching as usual. */
    static boolean quiet(boolean screenOn, boolean announces, long sinceNews) {
        return !screenOn && announces && sinceNews > QUIET_AFTER;
    }

    // ---------- many phones in one room ----------
    /** Up to this many phones around, everything is immediate. */
    static final int FEW = 3;
    /** In a crowd, new things go at once to this many phones; they pass it on, and the rest is found by the search. */
    static final int FAN = 2;

    static boolean crowded(int around) { return around > FEW; }

    /** In a crowd each phone waits a different while, then looks again: usually somebody else already did it. */
    static long spread(int around, double dice) { return (long) (dice * 300 * Math.min(around, 40)); }

    // ---------- receipts (✓✓) ----------
    /** In a crowd they wait a little and go out together; every one of them makes all the phones meet again. */
    static long deliveredWait(boolean crowded) { return crowded ? 8_000 : 0; }

    static long readWait(boolean crowded) { return crowded ? 8_000 : 2_000; }

    // ---------- was the app closed by the phone? ----------
    /** A shorter gap is not worth a word (the phone also rests between two signs of life). */
    static final long CLOSED_MIN = 45 * MINUTE;

    /** For how long nothing ran although it should have; 0 = all is well. The time the phone itself was off doesn't count. */
    static long closedFor(long lastAlive, long phoneOnSince, long now) {
        if (lastAlive <= 0 || lastAlive > now) return 0;
        long gap = now - Math.max(lastAlive, Math.min(phoneOnSince, now));
        return gap >= CLOSED_MIN ? gap : 0;
    }
}
