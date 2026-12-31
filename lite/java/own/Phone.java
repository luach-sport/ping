package com.luachsport.ping;

import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import org.json.JSONObject;

/** What this phone has, and the settings screens to fix it. Android 4.4 grants everything when the app is installed. */
final class Phone {
    private Phone() { }

    static boolean blePermsOk(Context c) { return true; }

    /** Bluetooth of the kind Ping needs (4.0 and up). */
    static boolean hasBle(Context c) { return c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE); }

    static JSONObject env(Context c) {
        JSONObject j = new JSONObject();
        try {
            BluetoothManager bm = (BluetoothManager) c.getSystemService(Context.BLUETOOTH_SERVICE);
            BluetoothAdapter ad = bm == null ? null : bm.getAdapter();
            j.put("lite", true).put("sdk", Build.VERSION.SDK_INT).put("release", Build.VERSION.RELEASE)
                .put("model", Build.MANUFACTURER + " " + Build.MODEL).put("xiaomi", false)
                .put("bt", ad != null).put("ble", hasBle(c)).put("btOn", ad != null && ad.isEnabled())
                .put("locationNeeded", false).put("locationOn", true).put("perms", true).put("notifications", true).put("batteryFree", true)
                .put("version", c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName);
        } catch (Exception ignored) { }
        return j;
    }

    private static boolean open(Activity a, Intent i) {
        try { a.startActivity(i); return true; } catch (Exception e) { return false; }
    }

    static boolean enableBt(Activity a) { return open(a, new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) || open(a, new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)); }

    static boolean openLocation(Activity a) { return open(a, new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)); }

    static boolean openAppSettings(Activity a) {
        return open(a, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + a.getPackageName())));
    }

    static boolean openBattery(Activity a) { return openAppSettings(a); }

    static boolean openAutostart(Activity a) { return openAppSettings(a); }

    static boolean openNotifSettings(Activity a) { return openAppSettings(a); }

    /** False when the phone has no browser (many kosher phones). */
    static boolean openUrl(Activity a, String url) { return url != null && url.startsWith("https://") && open(a, new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }

    /** Lite itself, for another friend with Android 4.4. */
    static boolean shareApp(Activity a, File apk, String version) {
        try {
            File src = apk != null && apk.exists() ? apk : new File(a.getApplicationInfo().sourceDir);
            String v = version == null ? "" : version.replaceAll("[^0-9.]", "");
            File dir = new File(a.getCacheDir(), "share");
            dir.mkdirs();
            File dst = new File(dir, "ping-lite" + (v.isEmpty() ? "" : "-" + v) + ".apk");
            try (InputStream in = new FileInputStream(src); OutputStream out = new FileOutputStream(dst)) {
                byte[] b = new byte[64 * 1024];
                for (int r; (r = in.read(b)) > 0; ) out.write(b, 0, r);
            }
            Intent send = new Intent(Intent.ACTION_SEND).setType("application/vnd.android.package-archive")
                .putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(a, "", dst));
            boolean ok = open(a, Intent.createChooser(send, "שליחת פינג לייט לחבר"));
            dst.delete(); // the copy that goes out is FileProvider's
            return ok;
        } catch (Exception e) { android.util.Log.w("Ping", "share", e); return false; }
    }
}
