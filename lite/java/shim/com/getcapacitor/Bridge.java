package com.getcapacitor;

import android.app.Activity;
import android.content.Intent;
import android.os.Handler;
import android.os.HandlerThread;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;
import androidx.activity.result.ActivityResult;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Carries calls from the screens (lite/web/js/native.js) to the plugin and answers back. Calls run one after another
 * on their own thread, like in Capacitor; answers go to the screen on the main thread.
 */
final class Bridge {
    final Activity activity;
    private final WebView web;
    private final Plugin plugin;
    private final Handler work;
    private final Map<String, Method> methods = new HashMap<>();
    private boolean closed;

    // the call that waits for another app's screen (one at a time)
    private PluginCall waiting;
    private String waitingBack;
    private static final int CODE = 71;

    Bridge(Activity a, WebView w, Plugin p) {
        activity = a;
        web = w;
        plugin = p;
        HandlerThread t = new HandlerThread("ping-calls");
        t.start();
        work = new Handler(t.getLooper());
        for (Method m : p.getClass().getMethods()) if (m.isAnnotationPresent(PluginMethod.class)) methods.put(m.getName(), m);
        p.bridge = this;
    }

    void start() { work.post(new Runnable() { @Override public void run() { plugin.load(); } }); }

    /** The names of everything the screens may call. */
    @JavascriptInterface public String methods() { return new JSONArray(methods.keySet()).toString(); }

    @JavascriptInterface public void call(final int id, final String name, final String args) {
        work.post(new Runnable() { @Override public void run() { go(id, name, args); } });
    }

    private void go(final int id, String name, String args) {
        PluginCall call;
        try {
            call = new PluginCall(new JSONObject(args), new PluginCall.Answer() {
                @Override public void done(boolean ok, String json) { js("PingLite.answer(" + id + "," + ok + "," + safe(json) + ")"); }
            });
        } catch (Exception e) { js("PingLite.answer(" + id + ",false,\"bad call\")"); return; }
        Method m = methods.get(name);
        if (m == null) { call.reject("no " + name); return; }
        try { m.invoke(plugin, call); } catch (Exception e) { failed(call, e); }
    }

    static void failed(PluginCall call, Exception e) {
        Throwable t = e instanceof InvocationTargetException && e.getCause() != null ? e.getCause() : e;
        android.util.Log.w("Ping", "call", t);
        if (call != null) call.reject(t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage());
    }

    void event(String name, JSObject data) { js("PingLite.event(" + JSONObject.quote(name) + "," + safe(data.toString()) + ")"); }

    /** JSON may hold two line separators that a script of those years may not. */
    static String safe(String json) { return json.replace("\u2028", "\\u2028").replace("\u2029", "\\u2029"); }

    void js(final String code) {
        activity.runOnUiThread(new Runnable() {
            @Override public void run() {
                if (closed) return;
                try { web.evaluateJavascript("window.PingLite&&" + code, null); } catch (Exception e) { android.util.Log.w("Ping", "js", e); }
            }
        });
    }

    void close() { closed = true; }

    // ---------- another app's screen, with an answer ----------
    void open(final PluginCall call, final Intent i, final String back) {
        activity.runOnUiThread(new Runnable() {
            @Override public void run() {
                if (waiting != null) waiting.resolve(new JSObject());
                waiting = call;
                waitingBack = back;
                try { activity.startActivityForResult(i, CODE); } catch (Exception e) { waiting = null; call.reject("no app"); }
            }
        });
    }

    void result(int code, final int result, final Intent data) {
        if (code != CODE || waiting == null) return;
        final PluginCall call = waiting;
        final String back = waitingBack;
        waiting = null;
        work.post(new Runnable() { @Override public void run() { plugin.back(back, call, new ActivityResult(result, data)); } });
    }
}
