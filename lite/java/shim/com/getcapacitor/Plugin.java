package com.getcapacitor;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import androidx.activity.result.ActivityResult;
import java.lang.reflect.Method;

/** What MeshPlugin stands on in the regular app is Capacitor; here it is this small class and Bridge. */
public class Plugin {
    Bridge bridge;

    public void load() { }

    public Context getContext() { return bridge.activity.getApplicationContext(); }

    public Activity getActivity() { return bridge.activity; }

    protected void notifyListeners(String event, JSObject data, boolean keep) { bridge.event(event, data); }

    protected PermissionState getPermissionState(String alias) { return PermissionState.GRANTED; }

    protected void requestPermissionForAlias(String alias, PluginCall call, String back) { back(back, call, null); }

    protected void requestPermissionForAliases(String[] aliases, PluginCall call, String back) { back(back, call, null); }

    protected void startActivityForResult(PluginCall call, Intent i, String back) { bridge.open(call, i, back); }

    /** Runs a method of this plugin that waits for an answer, by its name. */
    void back(String name, PluginCall call, ActivityResult r) {
        for (Class<?> c = getClass(); c != null && c != Plugin.class; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name)) continue;
                m.setAccessible(true);
                try {
                    if (m.getParameterTypes().length == 2) m.invoke(this, call, r); else m.invoke(this, call);
                } catch (Exception e) { Bridge.failed(call, e); }
                return;
            }
        }
        if (call != null) call.reject("no " + name);
    }
}
