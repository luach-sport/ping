package com.luachsport.ping;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Who read my message in a group, and who listened to my voice message ("gr": r = read, h = heard).
 * Each one is locked with the key the reader and the writer share, so only the writer knows. Not in the yeshiva's
 * chat: there every message would bring an envelope from everyone. Plain Java.
 */
final class Reads {
    private Reads() { }

    /** Only messages that got here in the last two days are told (an update must not tell about months at once). */
    static final long RECENT = 2 * Keep.DAY;
    private static final int AT_ONCE = 100;

    /** Tells the writers which of their group messages I read. Returns how many envelopes were written. */
    static int tell(Node n, long now) throws Exception {
        if (n.waiting || n.store.isBanned(n.id())) return 0;
        Set<String> told = mine(n, "r");
        Map<String, List<String>> by = new LinkedHashMap<>();
        for (Env e : n.store.all()) {
            if (!"gm".equals(e.y) || e.cut || e.a.equals(n.id()) || now - Node.arrived(e) > RECENT || told.contains(e.key())) continue;
            String chat = n.chatOf(e);
            if (chat == null || !n.seenAt.containsKey(chat) || n.isNew(e, chat)) continue;
            Node.Group g = n.groups().get(chat.substring(2));
            if (g == null || !g.members.contains(n.id()) || !g.members.contains(e.a)) continue;
            List<String> l = by.get(e.a);
            if (l == null) { l = new ArrayList<>(); by.put(e.a, l); }
            if (l.size() < AT_ONCE) l.add(e.key());
        }
        int w = 0;
        for (Map.Entry<String, List<String>> x : by.entrySet()) if (write(n, x.getKey(), "r", x.getValue())) w++;
        return w;
    }

    /** I listened to this voice message (in a group or a private chat), once. */
    static boolean heard(Node n, String key) throws Exception {
        Env e = n.byKey(key);
        if (e == null || e.a.equals(n.id()) || !("dm".equals(e.y) || "gm".equals(e.y))) return false;
        JSONObject c = n.decode(e);
        if (c == null || c.optInt("vo") <= 0 || mine(n, "h").contains(key)) return false;
        List<String> l = new ArrayList<>();
        l.add(key);
        return write(n, e.a, "h", l);
    }

    private static boolean write(Node n, String to, String kind, List<String> keys) throws Exception {
        byte[] pub = n.store.pubOf(to);
        if (pub == null) return false;
        n.write("gr", to, n.keys.dmKey(pub, n.net.key), new JSONObject().put(kind, new JSONArray(keys)));
        return true;
    }

    private static Set<String> mine(Node n, String kind) {
        Set<String> s = new HashSet<>();
        for (Env e : n.store.all()) {
            if (!"gr".equals(e.y) || !e.a.equals(n.id())) continue;
            add(n, e, kind, s);
        }
        return s;
    }

    private static void add(Node n, Env e, String kind, Set<String> to) {
        JSONObject c = n.decode(e);
        JSONArray a = c == null ? null : c.optJSONArray(kind);
        for (int i = 0; a != null && i < a.length(); i++) to.add(a.optString(i));
    }

    /** My messages → who read them ("r") or heard them ("h"), with the time. */
    static Map<String, Map<String, Long>> of(Node n, String kind) {
        Map<String, Map<String, Long>> out = new HashMap<>();
        for (Env e : n.store.all()) {
            if (!"gr".equals(e.y) || !n.id().equals(e.o) || n.store.isBanned(e.a)) continue;
            Set<String> ks = new HashSet<>();
            add(n, e, kind, ks);
            for (String k : ks) {
                if (!k.startsWith(n.id() + ":")) continue;
                Map<String, Long> m = out.get(k);
                if (m == null) { m = new LinkedHashMap<>(); out.put(k, m); }
                if (!m.containsKey(e.a)) m.put(e.a, Node.place(e));
            }
        }
        return out;
    }

    /** [{u, t}] of one message, only people who are in the group now ("in" null = no such check). */
    static JSONArray list(Map<String, Long> m, Set<String> in) throws Exception {
        JSONArray a = new JSONArray();
        if (m != null) for (Map.Entry<String, Long> x : m.entrySet())
            if (in == null || in.contains(x.getKey())) a.put(new JSONObject().put("u", x.getKey()).put("t", x.getValue()));
        return a;
    }
}
