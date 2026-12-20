package com.luachsport.ping;

import android.app.Notification;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

/**
 * Keeps the phone passing messages while the app is closed or the screen is off (Android's rule: a visible
 * notification). Started by the app, and again after the phone restarts (BootReceiver).
 */
public class MeshService extends Service {
    private static volatile MeshService me;
    private volatile String shown = "";

    static boolean running() { return me != null; }

    static void start(Context c) {
        Intent i = new Intent(c, MeshService.class);
        try {
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i);
        } catch (Exception e) { android.util.Log.w("Ping", "service", e); }
    }

    static void stop(Context c) {
        try { c.stopService(new Intent(c, MeshService.class)); } catch (Exception ignored) { }
    }

    static void refresh(Context c) {
        MeshService s = me;
        if (s == null) return;
        try {
            String[] w = s.words();
            String now = w[0] + "|" + w[1];
            if (now.equals(s.shown)) return; // it already says that
            ((android.app.NotificationManager) c.getSystemService(NOTIFICATION_SERVICE)).notify(Alerts.ID_RUN, s.build());
        } catch (Exception ignored) { }
    }

    @Override public void onCreate() { super.onCreate(); me = this; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Mesh m = Mesh.get(this);
        try {
            if (Build.VERSION.SDK_INT >= 29) startForeground(Alerts.ID_RUN, build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE);
            else startForeground(Alerts.ID_RUN, build());
        } catch (Exception e) {
            // Android 14 refuses without the Bluetooth permissions: the app asks for them and starts again
            android.util.Log.w("Ping", "foreground", e);
            m.status = "perms";
            m.changed();
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!m.joined() || !m.wantsRunning()) { stopSelf(); return START_NOT_STICKY; }
        m.startBle();
        return START_STICKY;
    }

    /** What the notification says now: title, text. */
    private String[] words() {
        Mesh m = Mesh.get(this);
        int near = m.nearCount();
        String title, text;
        switch (m.status) {
            case "btoff": title = "הבלוטות' כבוי"; text = "פינג לא מעביר הודעות עד שמדליקים אותו"; break;
            case "perms": title = "חסרה הרשאה"; text = "פותחים את פינג כדי לאשר"; break;
            case "nobt": title = "אין בלוטות' בטלפון הזה"; text = ""; break;
            default:
                title = "פינג פעיל";
                text = near == 0 ? "מחפש טלפונים בסביבה" : near == 1 ? "טלפון אחד בסביבה" : near + " טלפונים בסביבה";
        }
        return new String[] { title, text };
    }

    @SuppressWarnings("deprecation")
    private Notification build() {
        String[] w = words();
        shown = w[0] + "|" + w[1];
        return Alerts.builder(this, Alerts.CH_RUN).setContentTitle(w[0]).setContentText(w[1]).setOngoing(true)
            .setOnlyAlertOnce(true).setShowWhen(false).build();
    }

    @Override
    public void onDestroy() {
        me = null;
        Mesh.get(this).stopBle();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
