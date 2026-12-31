package com.getcapacitor;

import org.json.JSONException;
import org.json.JSONObject;

/** The same small helper Capacitor has: a JSONObject whose put() doesn't complain. */
public class JSObject extends JSONObject {
    public JSObject() { }

    public JSObject(String json) throws JSONException { super(json); }

    static JSObject of(JSONObject o) {
        try { return new JSObject(o.toString()); } catch (JSONException e) { return new JSObject(); }
    }

    @Override public JSObject put(String k, boolean v) { return put(k, (Object) Boolean.valueOf(v)); }
    @Override public JSObject put(String k, int v) { return put(k, (Object) Integer.valueOf(v)); }
    @Override public JSObject put(String k, long v) { return put(k, (Object) Long.valueOf(v)); }
    @Override public JSObject put(String k, double v) { return put(k, (Object) Double.valueOf(v)); }
    @Override public JSObject put(String k, Object v) {
        try { super.put(k, v); } catch (JSONException ignored) { }
        return this;
    }
}
