package com.luachsport.ping;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;
import org.json.JSONObject;

/**
 * Notices that the phone closed פינג in the background (Xiaomi and others do): a sign of life is written every few
 * minutes while the network runs, and when it starts again after a long silence the "network" screen says so.
 */
final class Alive {
    private Alive() { }

    private static final long EVERY = 2 * 60_000, SHOW = 3L * 24 * 3600_000;
    private static long last = 0;

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("ping", Context.MODE_PRIVATE); }

    /** The network runs now. */
    static void beat(Context c) {
        long up = SystemClock.elapsedRealtime();
        if (last != 0 && up - last < EVERY) return;
        last = up;
        prefs(c).edit().putLong("alive", System.currentTimeMillis()).apply();
    }

    /** The network starts: was it closed although nobody asked? */
    static void started(Context c) {
        long now = System.currentTimeMillis(), was = prefs(c).getLong("alive", 0);
        long gap = Pace.closedFor(was, now - SystemClock.elapsedRealtime(), now);
        if (gap > 0) prefs(c).edit().putLong("closedAt", now - gap).putLong("closedTo", now).apply();
        last = 0;
        beat(c);
    }

    /** Stopped on purpose (the user's switch, Bluetooth turned off, leaving the network): no silence to report. */
    static void stopped(Context c) {
        last = 0;
        prefs(c).edit().remove("alive").apply();
    }

    static void seen(Context c) { prefs(c).edit().remove("closedAt").remove("closedTo").apply(); }

    /** {from, to}, for three days; null = nothing to say. */
    static JSONObject report(Context c) {
        long from = prefs(c).getLong("closedAt", 0), to = prefs(c).getLong("closedTo", 0), now = System.currentTimeMillis();
        if (from <= 0 || now - to > SHOW || to > now) return null;
        try { return new JSONObject().put("from", from).put("to", to); } catch (Exception e) { return null; }
    }
}
