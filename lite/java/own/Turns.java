package com.luachsport.ping;

/**
 * When Lite searches, rests and hangs up. Nobody can find a Lite phone (Android 4.4 can't announce itself), so
 * everything depends on its own search. Plain Java.
 */
final class Turns {
    private Turns() { }

    static final long IDLE_MAX = 25_000, SESSION_MAX = 580_000;
    /** After this long Lite lets go at the next whole message, so that others get to that phone too, and comes back. */
    static final long POLITE = 75_000, BREATHE = 10_000;

    static long searchFor(boolean open) { return open ? 6_000 : 8_000; }

    static long restFor(boolean open, boolean screenOn, long sinceNews) {
        if (open) return 2_000;
        if (screenOn) return 20_000;
        return sinceNews < 10 * 60_000 ? 60_000 : 120_000;
    }

    /** Time to let go: only between two messages, and only when everything of mine has arrived. */
    static boolean letGo(long started, long now, boolean between, boolean allSent) { return between && allSent && now - started >= POLITE; }
}
