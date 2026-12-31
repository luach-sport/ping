package com.luachsport.ping;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.MediaStore;
import androidx.activity.result.ActivityResult;
import com.getcapacitor.JSObject;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.ActivityCallback;
import java.io.File;

/** What the old WebView can't do by itself: choosing a picture, the camera, playing sound, copying text, going back. */
public class LitePlugin extends MeshPlugin {
    private final Sound sound = new Sound(id -> {
        JSObject r = new JSObject();
        r.put("id", id);
        notifyListeners("soundEnd", r, false);
    });

    // ---------- pictures ----------
    @PluginMethod public void litePicture(PluginCall call) {
        startActivityForResult(call, Intent.createChooser(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), "בחירת תמונה"), "liteChosen");
    }

    private File shot() {
        File d = getContext().getExternalCacheDir();
        return d == null ? null : new File(d, "camera.jpg");
    }

    @PluginMethod public void liteCamera(PluginCall call) {
        File f = shot();
        if (f == null) { call.reject("no camera"); return; }
        f.delete();
        startActivityForResult(call, new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, Uri.fromFile(f)), "liteChosen");
    }

    /** {b64, gif}; {} = nothing was chosen. */
    @ActivityCallback
    private void liteChosen(PluginCall call, ActivityResult r) {
        Uri u = r.getData() == null ? null : r.getData().getData();
        File f = shot();
        boolean mine = f != null && f.length() > 0;
        if (mine) u = Uri.fromFile(f);
        if (r.getResultCode() != -1 || u == null) { if (f != null) f.delete(); call.resolve(new JSObject()); return; }
        if (!mine && !FileOut.allowed(getContext(), u)) { call.reject("bad file"); return; }
        try {
            JSObject o = new JSObject();
            byte[] gif = mine ? null : Pictures.gif(getContext(), u);
            o.put("b64", U.b64(gif != null ? gif : Pictures.small(getContext(), u)));
            o.put("gif", gif != null);
            call.resolve(o);
        } catch (Exception | OutOfMemoryError e) { android.util.Log.w("Ping", "picture", e); call.reject("bad file"); }
        finally { if (f != null) f.delete(); }
    }

    // ---------- sound ----------
    @PluginMethod public void soundLoad(PluginCall call) {
        try {
            byte[] b = U.unb64(call.getString("b64", ""));
            if (b == null || b.length == 0) { call.reject("no sound"); return; }
            JSObject r = new JSObject();
            r.put("ms", sound.load(getContext(), call.getInt("id", 0), b));
            call.resolve(r);
        } catch (Exception e) { call.reject("no sound"); }
    }

    @PluginMethod public void soundPlay(PluginCall call) { sound.play(call.getInt("id", 0)); call.resolve(); }
    @PluginMethod public void soundPause(PluginCall call) { sound.pause(call.getInt("id", 0)); call.resolve(); }
    @PluginMethod public void soundSeek(PluginCall call) { sound.seek(call.getInt("id", 0), call.getInt("ms", 0)); call.resolve(); }
    @PluginMethod public void soundAt(PluginCall call) {
        JSObject r = new JSObject();
        r.put("ms", sound.at(call.getInt("id", 0)));
        call.resolve(r);
    }

    // ---------- the rest ----------
    @PluginMethod public void copyText(PluginCall call) {
        String x = call.getString("x", "");
        getActivity().runOnUiThread(() -> {
            ((ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Ping", x));
            call.resolve();
        });
    }

    @PluginMethod public void toBack(PluginCall call) {
        getActivity().runOnUiThread(() -> getActivity().moveTaskToBack(true));
        call.resolve();
    }

}
