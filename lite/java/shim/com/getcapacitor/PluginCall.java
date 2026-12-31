package com.getcapacitor;

import org.json.JSONArray;
import org.json.JSONObject;

/** One call from the screens: its arguments, and the answer (once). */
public class PluginCall {
    interface Answer { void done(boolean ok, String json); }

    private final JSONObject args;
    private final Answer answer;
    private boolean over;

    PluginCall(JSONObject args, Answer answer) {
        this.args = args;
        this.answer = answer;
    }

    private boolean has(String k) { return args.has(k) && !args.isNull(k); }

    public String getString(String k, String d) { return has(k) && args.opt(k) instanceof String ? args.optString(k) : d; }

    public Integer getInt(String k, Integer d) { return has(k) && args.opt(k) instanceof Number ? Integer.valueOf(((Number) args.opt(k)).intValue()) : d; }

    public Long getLong(String k, Long d) { return has(k) && args.opt(k) instanceof Number ? Long.valueOf(((Number) args.opt(k)).longValue()) : d; }

    public Boolean getBoolean(String k, Boolean d) { return has(k) && args.opt(k) instanceof Boolean ? (Boolean) args.opt(k) : d; }

    public JSArray getArray(String k) {
        JSONArray a = args.optJSONArray(k);
        try { return a == null ? null : new JSArray(a.toString()); } catch (Exception e) { return null; }
    }

    public JSObject getObject(String k) {
        JSONObject o = args.optJSONObject(k);
        return o == null ? null : JSObject.of(o);
    }

    public void resolve() { end(true, "{}"); }

    public void resolve(JSObject o) { end(true, o == null ? "{}" : o.toString()); }

    public void reject(String why) { end(false, JSONObject.quote(why == null ? "error" : why)); }

    private void end(boolean ok, String json) {
        synchronized (this) { if (over) return; over = true; }
        answer.done(ok, json);
    }
}
