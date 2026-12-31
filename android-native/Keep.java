package com.luachsport.ping;

/**
 * How long this phone keeps things, so it never fills up. After that they are really deleted, not only hidden.
 * A name, a group or a block is never deleted; everything else has an end.
 */
final class Keep {
    private Keep() { }

    static final long HOUR = 3600_000L, DAY = 24 * HOUR;
    /** A status is shown for 24 hours, and then stays in the "סטטוס" group until a week has passed. */
    static final long STATUS = 7 * DAY + HOUR, PICTURE = 30 * DAY, TEXT = 60 * DAY, VIEWS = 3 * DAY;
    /** "Missing for a minyan" is over within hours; the admin's board stays a year (a new one replaces it on screen). */
    static final long MINYAN = 2 * DAY, BOARD = 365 * DAY;
    /** Receipts and deletions outlive the messages they talk about. */
    static final long RECEIPT = TEXT + 3 * DAY;
    /** Hearts wait for the admin's phone to count them (Premium); "read in a group" is about new messages. */
    static final long HEART = 60 * DAY, GROUP_READ = 14 * DAY, EVENT = 400 * DAY;
    /** The most this phone holds, even when everything is new: the oldest goes first. */
    static final int MAX_ITEMS = 15_000;
    /** No more than this from one person (the oldest go first): one person can't push out everyone else. */
    static final int PER_PERSON = 2_500;
    static final long PER_PERSON_PIC_BYTES = 20_000_000L;
    static final long MAX_PIC_BYTES = 120_000_000L;
    /** Before the app existed (1 Sep 2026): a phone whose clock was reset. */
    static final long EPOCH = 1_788_220_800_000L;

    /** How long an envelope lives; 0 = for good. */
    static long life(Env e) {
        switch (e.y) {
            case "gen": case "prof": case "ban": case "unban": case "grp": case "gl": case "bk": case "gph":
            case "frz": case "pb": case "prem": return 0;
            case "st": return STATUS;
            case "lk": return HEART;
            case "gr": return GROUP_READ;
            case "cal": return EVENT;
            case "mny": case "mnj": return MINYAN;
            case "brd": return BOARD;
            case "sv": return VIEWS;
            case "rc": case "rd": case "del": return RECEIPT;
            default: return e.hasPic() ? PICTURE : TEXT;
        }
    }

    /** When it was written; if the writer's clock was clearly wrong, when it arrived here. */
    static long time(Env e) {
        return e.t < EPOCH || (e.r > 0 && e.t > e.r + DAY) ? e.r : e.t;
    }
}
