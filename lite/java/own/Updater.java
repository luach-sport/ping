package com.luachsport.ping;

import android.app.Activity;
import android.content.Context;
import java.io.File;
import org.json.JSONObject;

/**
 * Lite doesn't update itself: Android 4.4 can't open GitHub any more, and the versions that pass over Bluetooth are of
 * the regular app. A new Lite is a file that is installed over the old one. This class only says which version this is.
 */
final class Updater {
    private final Context ctx;

    Updater(Mesh m) { ctx = m.ctx; }

    JSONObject state() {
        JSONObject s = new JSONObject();
        try {
            int v = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionCode;
            s.put("installed", v).put("ready", 0).put("online", "").put("progress", 0).put("shareName", shareName()).put("size", shareSize());
        } catch (Exception ignored) { }
        return s;
    }

    private long shareSize() { return new File(ctx.getApplicationInfo().sourceDir).length(); }

    File shareFile() { return Trial.ON ? null : new File(ctx.getApplicationInfo().sourceDir); }

    String shareName() {
        try { return ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).versionName; } catch (Exception e) { return ""; }
    }

    void checkOnline(boolean manual) { }

    boolean install(Activity a) { return false; }
}
