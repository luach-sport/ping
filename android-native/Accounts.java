package com.luachsport.ping;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * One phone for a few people without a phone of their own: every account's private key is locked with its own code, so
 * without the code nobody (not even the phone) can read its messages. The phone itself carries everyone's messages
 * like any phone in the network. Plain Java.
 */
final class Accounts {
    static final int MIN_CODE = 4, ROUNDS = 120_000, MAX = 30;
    private static final int TRIES = 5;
    private static final long REST = 60_000;

    private final JSONArray l;
    private int wrong;
    private long restUntil;

    Accounts(JSONArray saved) { l = saved == null ? new JSONArray() : saved; }

    JSONArray saved() { return l; }

    int size() { return l.length(); }

    private JSONObject at(String id) {
        for (int i = 0; i < l.length(); i++) if (id != null && id.equals(l.optJSONObject(i).optString("id"))) return l.optJSONObject(i);
        return null;
    }

    boolean has(String id) { return at(id) != null; }

    String name(String id) { JSONObject a = at(id); return a == null ? "" : a.optString("n"); }

    /** [{id, n}] */
    JSONArray names() throws Exception {
        JSONArray a = new JSONArray();
        for (int i = 0; i < l.length(); i++) a.put(new JSONObject().put("id", l.getJSONObject(i).getString("id")).put("n", l.getJSONObject(i).optString("n")));
        return a;
    }

    List<String> ids() {
        List<String> r = new ArrayList<>();
        for (int i = 0; i < l.length(); i++) r.add(l.optJSONObject(i).optString("id"));
        return r;
    }

    synchronized void add(Keys k, String name, String code) throws Exception {
        if (clean(code).length() < MIN_CODE) throw new IllegalArgumentException("short code");
        if (has(k.id)) throw new IllegalStateException("already here");
        if (l.length() >= MAX) throw new IllegalStateException("too many");
        l.put(lock(new JSONObject().put("id", k.id).put("n", Node.clip(name, 40)), k, code));
    }

    private static JSONObject lock(JSONObject a, Keys k, String code) throws Exception {
        byte[] salt = U.rnd(16);
        JSONObject id = new JSONObject().put("priv", k.privB64()).put("pub", k.pubB64());
        return a.put("s", U.b64(salt)).put("d", U.b64(U.seal(U.slow(U.utf(clean(code)), salt, ROUNDS), U.utf(id.toString()))));
    }

    /** The account's keys, or null for a wrong code. After a few wrong codes it waits a minute. */
    synchronized Keys open(String id, String code, long now) throws Exception {
        if (now < restUntil) throw new IllegalStateException("wait");
        JSONObject a = at(id);
        if (a == null) return null;
        byte[] p = U.open(U.slow(U.utf(clean(code)), U.unb64(a.getString("s")), ROUNDS), U.unb64(a.getString("d")));
        if (p == null) {
            if (++wrong >= TRIES) { wrong = 0; restUntil = now + REST; }
            return null;
        }
        wrong = 0;
        JSONObject j = new JSONObject(U.str(p));
        return Keys.load(j.getString("priv"), j.getString("pub"));
    }

    synchronized void changeCode(Keys k, String code) throws Exception {
        if (clean(code).length() < MIN_CODE) throw new IllegalArgumentException("short code");
        JSONObject a = at(k.id);
        if (a != null) lock(a, k, code);
    }

    void rename(String id, String name) throws Exception { JSONObject a = at(id); if (a != null) a.put("n", Node.clip(name, 40)); }

    synchronized void remove(String id) {
        for (int i = 0; i < l.length(); i++) if (id.equals(l.optJSONObject(i).optString("id"))) { l.remove(i); return; }
    }

    private static String clean(String c) { return c == null ? "" : c.trim(); }
}
