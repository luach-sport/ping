package com.luachsport.ping;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

/**
 * Ends the longer rest of the search (Ble) also when the phone itself is asleep: a timer inside the app stands still
 * then, this one doesn't. If the phone closed the service meanwhile, it is started again.
 */
public class Nap extends BroadcastReceiver {
    static void set(Context c, long ms) {
        try {
            PendingIntent p = PendingIntent.getBroadcast(c, 7, new Intent(c, Nap.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + ms, p);
        } catch (Exception e) { android.util.Log.w("Ping", "nap", e); }
    }

    @Override
    public void onReceive(Context c, Intent i) {
        Mesh m = Mesh.get(c);
        if (Morning.ACTION.equals(i.getAction())) m.morning();
        if (!m.joined() || !m.wantsRunning() || !Phone.blePermsOk(c)) return;
        if (!MeshService.running()) MeshService.start(c);
        else m.wake();
    }
}
