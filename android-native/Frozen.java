package com.luachsport.ping;

import java.util.HashMap;
import java.util.Map;
import org.json.JSONObject;

/**
 * An account that was replaced ("frz", only the network's admin): its chats stay to read, nobody can write to it, and
 * a button leads to the person's new account. The admin can undo it. Plain Java.
 */
final class Frozen {
    private Frozen() { }

    /** old account → the new one ("" = none was chosen). */
    static Map<String, String> of(Node n) {
        Map<String, String> m = new HashMap<>();
        String admin = n.store.adminId();
        for (Env e : n.store.all()) {
            if (!"frz".equals(e.y) || !e.a.equals(admin)) continue;
            JSONObject c = n.decode(e);
            String u = c == null ? "" : c.optString("u");
            if (u.isEmpty() || u.equals(admin)) continue;
            if (c.optBoolean("on")) m.put(u, c.optString("to")); else m.remove(u);
        }
        return m;
    }

    static Env set(Node n, String user, String to, boolean on) throws Exception {
        if (!n.amAdmin()) throw new IllegalStateException("not admin");
        if (user == null || user.isEmpty() || user.equals(n.store.adminId()) || user.equals(to)) throw new IllegalStateException("not this one");
        String t = to == null ? "" : to;
        if (on && !t.isEmpty() && of(n).containsKey(t)) throw new IllegalStateException("frozen too");
        return n.write("frz", "", n.net.key, new JSONObject().put("u", user).put("to", t).put("on", on));
    }
}
