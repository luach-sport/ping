package com.luachsport.ping;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * "אושיית רשת": hearts on statuses, added up. Every heart is signed by whoever gave it, so nobody can make up hearts
 * for himself; phones keep hearts for two months, so one that reaches the admin's phone late still counts. The admin's
 * phone counts, and tells everyone the numbers and who has the blue check ("prem", the newest wins). Plain Java.
 */
final class Premium {
    static final int NEED = 100;
    static final long LIVE = 62 * Keep.DAY, EVERY = 3 * Keep.HOUR;
    static final String[] EXTRAS = { "check", "frame", "stickers", "colors", "pins" };

    /** base: {person: hearts already folded in}, live: {"status|who gave": time}, from, need, ex, give, take, at, sig. */
    private final JSONObject s;

    Premium(JSONObject saved) { s = saved == null ? new JSONObject() : saved; }

    JSONObject saved() { return s; }

    private JSONObject part(String k) throws Exception {
        JSONObject o = s.optJSONObject(k);
        if (o == null) { o = new JSONObject(); s.put(k, o); }
        return o;
    }

    int need() { return Math.max(1, s.optInt("need", NEED)); }

    /** This phone has no count of its own (the admin came back on a new phone): go on from the last one it told. */
    synchronized void begin(Node n) throws Exception {
        if (s.has("from")) return;
        JSONObject c = told(n);
        s.put("from", 0L);
        if (c == null) return;
        s.put("from", c.optLong("t")).put("need", c.optInt("need", NEED)).put("base", copy(c.optJSONObject("c")));
        if (c.optJSONObject("ex") != null) s.put("ex", copy(c.optJSONObject("ex")));
        s.put("give", copy(c.optJSONObject("give"))).put("take", copy(c.optJSONObject("take")));
    }

    private static JSONObject copy(JSONObject o) throws Exception { return o == null ? new JSONObject() : new JSONObject(o.toString()); }

    /** Adds the hearts that got here; returns whether the numbers changed. */
    synchronized boolean count(Node n, long now) throws Exception {
        begin(n);
        JSONObject live = part("live"), base = part("base"), gone = part("gone");
        long from = s.optLong("from");
        String was = counts().toString();
        Map<String, Env> last = new HashMap<>();
        for (Env e : n.store.all()) {
            if (!"lk".equals(e.y) || e.cut || n.store.isBanned(e.a) || Keep.time(e) <= from) continue;
            JSONObject c = n.decode(e);
            String st = c == null ? "" : c.optString("r");
            if (!st.matches("[0-9a-f]{32}:[0-9]{1,9}") || st.startsWith(e.a + ":")) continue; // a heart for myself doesn't count
            Env st0 = n.byKey(st);
            if (st0 != null && !"st".equals(st0.y)) continue;
            String k = st + "|" + e.a;
            if (gone.has(k)) continue; // the admin cancelled it
            Env l = last.get(k);
            if (l == null || l.t <= e.t) last.put(k, e);
        }
        for (Map.Entry<String, Env> x : last.entrySet()) {
            if (n.decode(x.getValue()).optBoolean("on")) { if (!live.has(x.getKey())) live.put(x.getKey(), Keep.time(x.getValue())); }
            else live.remove(x.getKey());
        }
        Set<String> old = new HashSet<>();
        for (Iterator<String> it = live.keys(); it.hasNext(); ) { String k = it.next(); if (now - live.optLong(k) > LIVE) old.add(k); }
        for (String k : old) { live.remove(k); String u = k.substring(0, 32); base.put(u, base.optInt(u) + 1); }
        old.clear();
        for (Iterator<String> it = gone.keys(); it.hasNext(); ) { String k = it.next(); if (now - gone.optLong(k) > LIVE + 30 * Keep.DAY) old.add(k); }
        for (String k : old) gone.remove(k);
        return !was.equals(counts().toString());
    }

    /** person → hearts. */
    synchronized JSONObject counts() throws Exception {
        TreeMap<String, Integer> m = new TreeMap<>();
        JSONObject live = part("live"), base = part("base");
        for (Iterator<String> it = base.keys(); it.hasNext(); ) { String u = it.next(); m.put(u, base.optInt(u)); }
        for (Iterator<String> it = live.keys(); it.hasNext(); ) { String u = it.next().substring(0, 32); Integer c = m.get(u); m.put(u, c == null ? 1 : c + 1); }
        JSONObject o = new JSONObject();
        for (Map.Entry<String, Integer> x : m.entrySet()) if (x.getValue() > 0) o.put(x.getKey(), x.getValue());
        return o;
    }

    /** From whom a person's hearts came (the last two months), for the admin: {giver: how many}. */
    synchronized JSONObject from(String user) throws Exception {
        JSONObject o = new JSONObject(), live = part("live");
        for (Iterator<String> it = live.keys(); it.hasNext(); ) {
            String k = it.next();
            if (k.startsWith(user + ":")) { String g = k.substring(k.indexOf('|') + 1); o.put(g, o.optInt(g) + 1); }
        }
        return o;
    }

    /** Cancels hearts a person got: those of one giver, or ("" ) all of them, also the old ones. */
    synchronized void cancel(String user, String giver) throws Exception {
        JSONObject live = part("live"), gone = part("gone");
        boolean all = giver == null || giver.isEmpty();
        Set<String> ks = new HashSet<>();
        for (Iterator<String> it = live.keys(); it.hasNext(); ) { String k = it.next(); if (k.startsWith(user + ":") && (all || k.endsWith("|" + giver))) ks.add(k); }
        for (String k : ks) { gone.put(k, live.optLong(k)); live.remove(k); }
        if (all) part("base").remove(user);
    }

    synchronized void set(int need, JSONObject extras) throws Exception {
        s.put("need", Math.max(1, Math.min(100_000, need)));
        JSONObject ex = new JSONObject();
        for (String k : EXTRAS) ex.put(k, extras == null || extras.optBoolean(k, true));
        s.put("ex", ex);
    }

    /** By hand: 1 = give the check, -1 = take it away, 0 = by the hearts. */
    synchronized void mark(String user, int how) throws Exception {
        part("give").remove(user);
        part("take").remove(user);
        if (how > 0) part("give").put(user, 1); else if (how < 0) part("take").put(user, 1);
    }

    /** What everyone gets; null = nothing new to tell yet. now0 = tell at once (the admin changed something). */
    synchronized Env tell(Node n, long now, boolean now0) throws Exception {
        if (!n.amAdmin() || n.waiting) return null;
        JSONObject ex = new JSONObject(), ex0 = s.optJSONObject("ex"), c = counts();
        for (String k : EXTRAS) ex.put(k, ex0 == null || ex0.optBoolean(k, true));
        JSONArray v = new JSONArray();
        Set<String> who = new java.util.TreeSet<>();
        for (Iterator<String> it = c.keys(); it.hasNext(); ) { String u = it.next(); if (c.optInt(u) >= need()) who.add(u); }
        for (Iterator<String> it = part("give").keys(); it.hasNext(); ) who.add(it.next());
        for (Iterator<String> it = part("take").keys(); it.hasNext(); ) who.remove(it.next());
        for (String u : who) v.put(u);
        String checks = need() + "|" + who + "|" + ex.optBoolean("check") + ex.optBoolean("frame") + ex.optBoolean("stickers") + ex.optBoolean("colors") + ex.optBoolean("pins");
        TreeMap<String, Integer> sorted = new TreeMap<>();
        for (Iterator<String> it = c.keys(); it.hasNext(); ) { String u = it.next(); sorted.put(u, c.optInt(u)); }
        String sig = checks + "|" + sorted;
        if (sig.equals(s.optString("sig")) || (c.length() == 0 && who.isEmpty() && !now0 && !s.has("sig"))) return null;
        // the numbers go out at most every few hours; a new blue check goes at once
        if (!now0 && checks.equals(s.optString("checks")) && now - s.optLong("at") < EVERY) return null;
        Env e = n.write("prem", "", n.net.key, new JSONObject().put("need", need()).put("ex", ex).put("c", c).put("v", v)
            .put("give", copy(part("give"))).put("take", copy(part("take"))));
        s.put("sig", sig).put("checks", checks).put("at", now);
        return e;
    }

    /** The admin's last word that this phone has (with "t"), or null. */
    static JSONObject told(Node n) throws Exception {
        String admin = n.store.adminId();
        Env last = null;
        for (Env e : n.store.all()) if ("prem".equals(e.y) && e.a.equals(admin)) last = e;
        JSONObject c = last == null ? null : n.decode(last);
        return c == null ? null : new JSONObject(c.toString()).put("t", last.t);
    }

    /** For the screens: {need, ex, v, t, mine} and, on the admin's phone, c = everybody's hearts right now. */
    static JSONObject view(Node n) throws Exception {
        JSONObject t = told(n), c = t == null ? null : t.optJSONObject("c");
        JSONObject ex = t == null ? null : t.optJSONObject("ex");
        if (ex == null) { ex = new JSONObject(); for (String k : EXTRAS) ex.put(k, true); }
        JSONArray v = new JSONArray(), v0 = t == null ? null : t.optJSONArray("v");
        String admin = n.store.adminId();
        if (admin != null) v.put(admin); // the network's admin has everything from the start
        for (int i = 0; v0 != null && i < v0.length(); i++) if (!v0.optString(i).equals(admin)) v.put(v0.optString(i));
        JSONObject o = new JSONObject().put("need", t == null ? NEED : Math.max(1, t.optInt("need", NEED))).put("ex", ex)
            .put("v", v).put("t", t == null ? 0L : t.optLong("t"));
        Premium p = n.premium;
        if (p != null && n.amAdmin()) {
            c = p.counts();
            o.put("c", c).put("need", p.need()).put("give", copy(p.part("give"))).put("take", copy(p.part("take")));
        }
        return o.put("mine", c == null ? 0 : c.optInt(n.id()));
    }
}
