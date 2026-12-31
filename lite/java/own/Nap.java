package com.luachsport.ping;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;
import android.os.SystemClock;

/** Wakes a sleeping phone for the next search, keeps it awake while something passes, and restarts a closed service. */
public class Nap extends BroadcastReceiver {
    private static PowerManager.WakeLock lock;

    static void set(Context c, long ms) {
        try {
            PendingIntent p = PendingIntent.getBroadcast(c, 7, new Intent(c, Nap.class), PendingIntent.FLAG_UPDATE_CURRENT);
            ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).setExact(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + ms, p);
        } catch (Exception e) { android.util.Log.w("Ping", "nap", e); }
    }

    /** Awake for this long at most (0 = may sleep now). */
    static synchronized void awake(Context c, long ms) {
        try {
            if (lock == null) {
                lock = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ping-lite");
                lock.setReferenceCounted(false);
            }
            if (ms > 0) lock.acquire(ms); else if (lock.isHeld()) lock.release();
        } catch (Exception e) { android.util.Log.w("Ping", "awake", e); }
    }

    @Override
    public void onReceive(Context c, Intent i) {
        Mesh m = Mesh.get(c);
        if (Morning.ACTION.equals(i.getAction())) m.morning();
        if (!m.joined() || !m.wantsRunning()) return;
        awake(c, 5_000);
        if (!MeshService.running()) MeshService.start(c);
        else m.wake();
    }
}
