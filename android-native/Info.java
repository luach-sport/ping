package com.luachsport.ping;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The "מידע" tab: the phone book ("pb", only the admin; the whole book each time, the newest wins) and the yeshiva's
 * calendar ("cal", anyone; its writer or the admin can delete an event). Plain Java.
 */
final class Info {
    private Info() { }

    static final int MAX_ENTRIES = 600, MAX_EVENT = 500;

    static Env book(Node n, JSONArray entries) throws Exception {
        if (!n.amAdmin()) throw new IllegalStateException("not admin");
        JSONArray l = new JSONArray();
        for (int i = 0; entries != null && i < entries.length(); i++) {
            JSONObject x = entries.optJSONObject(i);
            if (x == null) continue;
            String name = Node.clip(x.optString("n"), 60), phone = phone(x.optString("p"));
            if (name.isEmpty() || phone.isEmpty()) continue;
            l.put(new JSONObject().put("n", name).put("p", phone).put("c", Node.clip(x.optString("c"), 30)));
        }
        if (l.length() > MAX_ENTRIES) throw new IllegalStateException("too many");
        return n.write("pb", "", n.net.key, new JSONObject().put("l", l));
    }

    /** Only what a phone number is made of: it goes to the dialler. */
    static String phone(String p) { return Node.clip((p == null ? "" : p).replaceAll("[^0-9+*#-]", ""), 24); }

    /** d = "2026-12-31". */
    static Env event(Node n, String d, String text) throws Exception {
        if (d == null || !d.matches("20[0-9]{2}-(0[1-9]|1[0-2])-(0[1-9]|[12][0-9]|3[01])")) throw new IllegalStateException("bad date");
        String x = Node.clip(text, MAX_EVENT);
        if (x.isEmpty()) throw new IllegalStateException("empty");
        return n.write("cal", "", n.net.key, new JSONObject().put("d", d).put("x", x));
    }

    /** {book: [{n, p, c}], bookAt, cal: [{k, a, t, d, x, mine}]} */
    static JSONObject view(Node n) throws Exception {
        String admin = n.store.adminId();
        Env book = null;
        JSONArray cal = new JSONArray();
        for (Env e : n.store.all()) {
            if ("pb".equals(e.y) && e.a.equals(admin)) book = e; // one chain, in order: the last is the newest
            else if ("cal".equals(e.y) && !e.cut && !n.store.isBanned(e.a)) {
                JSONObject c = n.decode(e);
                if (c == null || !c.optString("d").matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) continue;
                cal.put(new JSONObject().put("k", e.key()).put("a", e.a).put("t", e.t).put("d", c.optString("d")).put("x", Node.clip(c.optString("x"), MAX_EVENT)).put("mine", e.a.equals(n.id())));
            }
        }
        JSONObject o = new JSONObject().put("cal", cal).put("bookAt", book == null ? 0L : book.t);
        JSONObject c = book == null ? null : n.decode(book);
        JSONArray l = new JSONArray(), l0 = c == null ? null : c.optJSONArray("l");
        for (int i = 0; l0 != null && i < l0.length() && i < MAX_ENTRIES; i++) {
            JSONObject x = l0.optJSONObject(i);
            if (x != null) l.put(new JSONObject().put("n", Node.clip(x.optString("n"), 60)).put("p", phone(x.optString("p"))).put("c", Node.clip(x.optString("c"), 30)));
        }
        return o.put("book", l);
    }
}
