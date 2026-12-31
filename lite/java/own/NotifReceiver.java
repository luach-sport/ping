package com.luachsport.ping;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** The button of a message notification: "סימון כנקרא". Writing an answer inside a notification came in Android 7. */
public class NotifReceiver extends BroadcastReceiver {
    static final String READ = "com.luachsport.ping.READ";

    @Override
    public void onReceive(Context c, Intent i) {
        String chat = i.getStringExtra(Alerts.EXTRA_CHAT);
        if (chat == null || !READ.equals(i.getAction())) return;
        Mesh m = Mesh.get(c);
        PendingResult pr = goAsync();
        m.h.post(() -> {
            try {
                m.read(chat, System.currentTimeMillis());
                Alerts.clearChat(c, chat);
            } catch (Exception e) { android.util.Log.w("Ping", "notification action", e); }
            finally { pr.finish(); }
        });
    }
}
