package com.luachsport.ping;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import java.util.Calendar;
import java.util.HashSet;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/** The yeshiva's calendar: in the morning of the day each phone alerts by itself, with nothing passing over Bluetooth. */
final class Morning {
    private Morning() { }

    static final int HOUR = 8;
    static final String ACTION = "com.luachsport.ping.MORNING";

    static String today() {
        Calendar c = Calendar.getInstance();
        return String.format(java.util.Locale.ROOT, "%04d-%02d-%02d", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    /** Wakes the phone at eight (the one after now). */
    static void set(Context c) {
        try {
            Calendar at = Calendar.getInstance();
            at.set(Calendar.HOUR_OF_DAY, HOUR); at.set(Calendar.MINUTE, 0); at.set(Calendar.SECOND, 5);
            if (at.getTimeInMillis() <= System.currentTimeMillis()) at.add(Calendar.DAY_OF_MONTH, 1);
            PendingIntent p = PendingIntent.getBroadcast(c, 8, new Intent(c, Nap.class).setAction(ACTION), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.getTimeInMillis(), p);
        } catch (Exception e) { android.util.Log.w("Ping", "morning", e); }
    }

    /** Alerts about today's events that weren't alerted yet (each one once). */
    static void check(Context c, Node n, SharedPreferences prefs) {
        if (n == null || Calendar.getInstance().get(Calendar.HOUR_OF_DAY) < HOUR) return;
        try {
            String day = today();
            JSONObject done = new JSONObject(prefs.getString("cal", "{}"));
            Set<String> told = new HashSet<>();
            JSONArray t = day.equals(done.optString("d")) ? done.optJSONArray("k") : null;
            for (int i = 0; t != null && i < t.length(); i++) told.add(t.optString(i));
            JSONArray cal = Info.view(n).getJSONArray("cal");
            StringBuilder s = new StringBuilder();
            boolean fresh = false;
            for (int i = 0; i < cal.length(); i++) {
                JSONObject e = cal.getJSONObject(i);
                if (!day.equals(e.getString("d"))) continue;
                fresh |= told.add(e.getString("k"));
                if (s.length() > 0) s.append('\n');
                s.append(e.getString("x"));
            }
            if (!fresh) return;
            prefs.edit().putString("cal", new JSONObject().put("d", day).put("k", new JSONArray(told)).toString()).apply();
            Alerts.calendar(c, s.toString());
        } catch (Exception e) { android.util.Log.w("Ping", "calendar", e); }
    }
}
