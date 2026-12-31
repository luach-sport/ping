package com.luachsport.ping;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Everything this phone holds: one numbered chain per user. "max" is how far this phone has followed a person, so two
 * phones only need to swap "how far do you have each person" to know what to send each other. What was deleted or
 * got too old (Keep) is really thrown away; max stays, so nobody sends it again, and a phone that asks for it is
 * simply told to go on from the next one. Checks every envelope before keeping it.
 */
final class Store {
    /** The phone's file: a new envelope, or "this person's chain reached max". */
    interface Sink {
        void appended(Env e);
        void jumped(String a, int max, String k);
    }

    private static final class Chain {
        final String id, k;
        int max;
        final ArrayList<Env> kept = new ArrayList<>(); // by seq, with holes where something was deleted
        Chain(String id, String k) { this.id = id; this.k = k; }
    }

    static final int OK = 0, OLD = 1, GAP = 2, BAD_SIG = 3, BANNED = 4, TOO_BIG = 5, GONE = 6;
    /** No honest chain jumps further than this. */
    private static final int FAR = 200_000;

    final Net net;
    private final Map<String, Chain> chains = new LinkedHashMap<>();
    private final Set<String> banned = new HashSet<>(), wiped = new HashSet<>();
    private final List<Env> order = new ArrayList<>();
    /** Deleted messages: by their author, and by the admin (he may only delete in the main chat and statuses). */
    private final Set<String> delByAuthor = new HashSet<>(), delByAdmin = new HashSet<>();
    private String adminId;
    private Sink sink;
    private Env.Pics pics;
    private int rev;
    private boolean dirty;
    private byte[] digest;
    private int digestRev;

    Store(Net net) { this.net = net; }

    void setSink(Sink s) { sink = s; }

    void setPics(Env.Pics p) { pics = p; }

    synchronized String adminId() { return adminId; }

    synchronized boolean isBanned(String id) { return id != null && banned.contains(id) && !id.equals(adminId); }

    /** Deleted from the network by the admin: nothing of theirs is kept, only the groups they opened. */
    synchronized boolean isWiped(String id) { return id != null && wiped.contains(id) && isBanned(id); }

    private boolean ofWiped(Env e) {
        if (wiped.isEmpty() || "grp".equals(e.y) || "gl".equals(e.y) || "gen".equals(e.y)) return false;
        return isWiped(e.a) || isWiped(e.o);
    }

    private void wipe() {
        Set<Env> g = new HashSet<>();
        for (Env e : order) if (ofWiped(e)) g.add(e);
        if (g.isEmpty()) return;
        order.removeAll(g);
        for (Chain c : chains.values()) c.kept.removeAll(g);
        for (Env e : g) e.erase();
        dirty = true;
        rev++;
    }

    synchronized int max(String a) { Chain c = chains.get(a); return c == null ? 0 : c.max; }

    /** How many envelopes are kept here now. */
    synchronized int count() { return order.size(); }

    /** Goes up with every change (also when something is deleted). */
    synchronized int rev() { return rev; }

    /** Something was deleted since the phone's file was last written anew. */
    synchronized boolean dirty() { return dirty; }

    synchronized void clean() { dirty = false; }

    synchronized byte[] pubOf(String a) {
        Chain c = chains.get(a);
        return c == null ? null : U.unb64(c.k);
    }

    synchronized Env get(String a, int s) {
        Chain c = chains.get(a);
        int i = c == null ? -1 : find(c, s);
        return i < 0 ? null : c.kept.get(i);
    }

    private static int find(Chain c, int s) {
        int lo = 0, hi = c.kept.size() - 1;
        while (lo <= hi) {
            int m = (lo + hi) >>> 1, v = c.kept.get(m).s;
            if (v == s) return m;
            if (v < s) lo = m + 1; else hi = m - 1;
        }
        return -1;
    }

    private Env byKey(String key) {
        int c = key == null ? -1 : key.lastIndexOf(':');
        if (c < 0) return null;
        try { return get(key.substring(0, c), Integer.parseInt(key.substring(c + 1))); } catch (Exception e) { return null; }
    }

    /** All envelopes in the order this phone got them. */
    synchronized List<Env> all() { return new ArrayList<>(order); }

    /** trusted = read back from this phone's own file (already checked once, skip the slow signature check). */
    synchronized int add(Env e, boolean trusted) { return add(e, trusted, trusted ? 0 : -1); }

    /** prev = the number before it that the sender still had: what is between them no longer exists (-1 = not said). */
    synchronized int add(Env e, boolean trusted, int prev) {
        if (e == null || e.size() > Env.MAX_BYTES) return TOO_BIG;
        Chain c = chains.get(e.a);
        int have = c == null ? 0 : c.max;
        if (e.s <= have) return OLD;
        if (e.s != have + 1 && (prev < 0 || prev > have)) return GAP;
        if (c != null && !c.k.equals(e.k)) return BAD_SIG;
        if (!trusted && !e.sigOk(net.tag)) return BAD_SIG;
        if (isBanned(e.a)) return BANNED;
        if (c == null) { c = new Chain(e.a, e.k); chains.put(e.a, c); }
        c.max = e.s;
        rev++;
        e.a = c.id; // one copy in memory of what repeats in every envelope
        e.k = c.k;
        e.y = e.y.intern();
        if (!trusted) e.r = System.currentTimeMillis();
        if (!trusted && (deletes(e) || ofWiped(e))) { // deleted before it got here
            if (sink != null) sink.jumped(c.id, c.max, c.k);
            return GONE;
        }
        e.store(pics);
        c.kept.add(e);
        order.add(e);
        if (!trusted && sink != null) sink.appended(e);
        apply(e);
        return OK;
    }

    /** The sender has nothing more of this person up to max (it was deleted): go on from there. */
    synchronized void jump(String a, int prev, int max, String k) {
        Chain c = chains.get(a);
        if (c == null) {
            byte[] pub = U.unb64(k);
            if (prev != 0 || pub == null || !Keys.idOf(pub).equals(a)) return;
            c = new Chain(a, k);
            chains.put(a, c);
        }
        if (prev > c.max || max <= c.max || max > c.max + FAR || isBanned(a)) return;
        c.max = max;
        rev++;
        if (sink != null) sink.jumped(c.id, c.max, c.k);
    }

    private boolean deletes(Env e) {
        return delByAuthor.contains(e.key()) || (delByAdmin.contains(e.key()) && ("post".equals(e.y) || "st".equals(e.y) || "cal".equals(e.y)));
    }

    /** What the store itself must do: know the admin and the blocked, delete what was deleted, keep one profile. */
    private void apply(Env e) {
        if ("gen".equals(e.y) && adminId == null && net.isAdminKey(U.unb64(e.k))) adminId = e.a;
        else if (e.a.equals(adminId) && ("ban".equals(e.y) || "unban".equals(e.y))) {
            JSONObject c = e.content(net.key);
            String u = c == null ? "" : c.optString("u", "");
            if (u.isEmpty() || u.equals(adminId)) return;
            if ("ban".equals(e.y)) { banned.add(u); if (c.optBoolean("del")) { wiped.add(u); wipe(); } }
            else { banned.remove(u); wiped.remove(u); }
        } else if ("prof".equals(e.y) || "bk".equals(e.y) || "pb".equals(e.y) || "prem".equals(e.y)) { // only the newest profile, backup, phone book… of each person
            for (Env old : new ArrayList<>(chains.get(e.a).kept)) if (old != e && e.y.equals(old.y)) drop(old);
        } else if ("gph".equals(e.y)) { // only the newest picture of each group from each admin
            JSONObject c = e.content(net.key);
            String g = c == null ? "" : c.optString("g");
            for (Env old : new ArrayList<>(chains.get(e.a).kept)) {
                if (old == e || !"gph".equals(old.y)) continue;
                JSONObject oc = old.content(net.key);
                if (oc != null && g.equals(oc.optString("g"))) drop(old);
            }
        } else if ("del".equals(e.y)) {
            JSONObject c = e.content(net.key);
            String key = c == null ? "" : c.optString("r", "");
            if (key.startsWith(e.a + ":")) delByAuthor.add(key);
            else if (e.a.equals(adminId)) delByAdmin.add(key);
            Env target = byKey(key);
            if (target == null || target.cut || !deletes(target)) return;
            if ("st".equals(target.y) || "cal".equals(target.y)) drop(target);
            else { target.erase(); dirty = true; rev++; } // the chat still shows "a message was deleted"
        }
    }

    /** Erases what one envelope says (it stays as a line in its chain): a picture that opens once, after it was opened. */
    synchronized boolean erase(String key) {
        Env t = byKey(key);
        if (t == null || t.cut) return false;
        t.erase();
        dirty = true;
        rev++;
        return true;
    }

    /** Throws one envelope away. */
    synchronized void drop(Env e) {
        Chain c = chains.get(e.a);
        int i = c == null ? -1 : find(c, e.s);
        if (i < 0 || c.kept.get(i) != e) return;
        c.kept.remove(i);
        order.remove(e);
        e.erase();
        dirty = true;
        rev++;
    }

    // ---------- getting rid of what is old ----------
    /**
     * Deletes everything whose time has passed, and the oldest when there is too much. Returns how many.
     * A phone whose own clock jumped ahead must not delete everything, so "now" is never much later than the newest
     * messages of two different people.
     */
    synchronized int tidy(long clock) {
        if (clock < Keep.EPOCH || order.isEmpty()) return 0;
        long first = 0, second = 0;
        for (Chain c : chains.values()) {
            long newest = 0;
            for (Env e : c.kept) newest = Math.max(newest, Keep.time(e));
            if (newest > first) { second = first; first = newest; } else if (newest > second) second = newest;
        }
        long now = Math.min(clock, (second > 0 ? second : first) + 2 * Keep.DAY);
        List<Env> mortal = new ArrayList<>(), gone = new ArrayList<>();
        long picBytes = 0;
        for (Env e : order) {
            long life = Keep.life(e);
            if (life == 0) continue;
            long t = Keep.time(e);
            if (t < Keep.EPOCH || t > clock + Keep.DAY) { e.r = clock; dirty = true; mortal.add(e); picBytes += e.picLen; continue; } // the clock was wrong: count from today
            if (now - t > life) { gone.add(e); continue; }
            mortal.add(e);
            picBytes += e.picLen;
        }
        // one person can't push everyone else's messages out (a phone with a changed app that writes thousands)
        Map<String, List<Env>> byPerson = new HashMap<>();
        Set<Env> capped = new HashSet<>();
        for (Env e : mortal) { List<Env> l = byPerson.get(e.a); if (l == null) { l = new ArrayList<>(); byPerson.put(e.a, l); } l.add(e); }
        for (List<Env> l : byPerson.values()) {
            long bytes = 0;
            for (Env e : l) bytes += e.picLen;
            if (l.size() <= Keep.PER_PERSON && bytes <= Keep.PER_PERSON_PIC_BYTES) continue;
            Collections.sort(l, (x, y) -> Long.compare(Keep.time(x), Keep.time(y)));
            int extra = l.size() - Keep.PER_PERSON;
            for (Env e : l) {
                if (extra <= 0 && bytes <= Keep.PER_PERSON_PIC_BYTES) break;
                if (extra <= 0 && !e.hasPic()) continue;
                gone.add(e);
                capped.add(e);
                extra--;
                bytes -= e.picLen;
                picBytes -= e.picLen;
            }
        }
        if (!capped.isEmpty()) mortal.removeAll(capped);
        int over = order.size() - gone.size() - Keep.MAX_ITEMS;
        if (over > 0 || picBytes > Keep.MAX_PIC_BYTES) {
            Collections.sort(mortal, (x, y) -> Long.compare(Keep.time(x), Keep.time(y)));
            for (Env e : mortal) {
                boolean tooMany = over > 0, tooHeavy = picBytes > Keep.MAX_PIC_BYTES && e.hasPic();
                if (!tooMany && !tooHeavy) { if (picBytes <= Keep.MAX_PIC_BYTES) break; continue; }
                gone.add(e);
                over--;
                picBytes -= e.picLen;
            }
        }
        if (gone.isEmpty()) return 0;
        Set<Env> g = new HashSet<>(gone);
        order.removeAll(g);
        for (Chain c : chains.values()) c.kept.removeAll(g);
        for (Env e : gone) {
            delByAuthor.remove(e.key());
            delByAdmin.remove(e.key());
            e.erase();
        }
        dirty = true;
        rev++;
        return gone.size();
    }

    // ---------- swapping with another phone ----------
    /** How far this phone has every person: {"id": max, …}. */
    synchronized JSONObject vector() {
        JSONObject v = new JSONObject();
        try { for (Chain c : chains.values()) v.put(c.id, c.max); } catch (Exception ignored) { }
        return v;
    }

    /** What to give the other phone: envelopes, for each the number before it, and how far to jump at the end. */
    static final class Give {
        final List<Env> envs = new ArrayList<>();
        final List<Integer> prevs = new ArrayList<>();
        final JSONObject jumps = new JSONObject();
    }

    /**
     * What the other phone is missing, in order inside each chain; nothing from people this phone has blocked.
     * First the texts that don't wait behind a picture, then the rest. At most about `budget` bytes in one meeting
     * (the next meeting goes on from there), so a new phone doesn't get weeks of pictures in one piece.
     */
    synchronized Give missingFor(JSONObject peer, int budget) {
        Give out = new Give();
        Map<Chain, int[]> at = new LinkedHashMap<>(); // chain → {next index, last number given}
        for (Chain c : chains.values()) {
            int theirs = peer == null ? 0 : Math.max(0, peer.optInt(c.id, 0));
            if (isBanned(c.id) || theirs >= c.max) continue;
            int i = 0;
            while (i < c.kept.size() && c.kept.get(i).s <= theirs) i++;
            at.put(c, new int[] { i, theirs });
        }
        for (int round = 0; round < 2; round++) {
            for (Map.Entry<Chain, int[]> x : at.entrySet()) {
                Chain c = x.getKey();
                int[] p = x.getValue();
                for (; p[0] < c.kept.size() && budget > 0; p[0]++) {
                    Env e = c.kept.get(p[0]);
                    if (e.cut || (e.hasPic() && e.body() == null)) continue;
                    if (round == 0 && e.hasPic()) break;
                    out.envs.add(e);
                    out.prevs.add(p[1]);
                    p[1] = e.s;
                    budget -= e.size();
                }
            }
        }
        for (Map.Entry<Chain, int[]> x : at.entrySet()) {
            Chain c = x.getKey();
            int[] p = x.getValue();
            if (p[0] < c.kept.size() || p[1] >= c.max) continue;
            try { out.jumps.put(c.id, new JSONArray().put(p[1]).put(c.max).put(c.k)); } catch (Exception ignored) { }
        }
        return out;
    }

    /** 4 bytes that change whenever anything is added: equal digests = nothing to swap (no need to connect). */
    synchronized byte[] digest() {
        if (digest != null && digestRev == rev) return digest; // asked for every phone the search hears
        List<String> parts = new ArrayList<>();
        for (Chain c : chains.values()) if (!isBanned(c.id)) parts.add(c.id + ":" + c.max);
        Collections.sort(parts);
        StringBuilder s = new StringBuilder();
        for (String p : parts) s.append(p).append(';');
        byte[] h = U.sha(U.utf(s.toString()));
        digestRev = rev;
        return digest = new byte[] { h[0], h[1], h[2], h[3] };
    }

    // ---------- the phone's file ----------
    /** Every line of the file, written anew: what is kept, then how far each chain goes. */
    interface Lines { void line(JSONObject j) throws Exception; }

    synchronized void write(Lines out) throws Exception {
        for (Env e : order) out.line(e.line());
        chainLines(out);
    }

    /** How far each chain goes. */
    synchronized void chainLines(Lines out) throws Exception {
        for (Chain c : chains.values()) out.line(new JSONObject().put("to", c.id).put("max", c.max).put("k", c.k));
    }

    /** One line of the file, read back when the app starts. */
    synchronized void read(JSONObject j) {
        if (j.has("to")) {
            String a = j.optString("to");
            jump(a, 0, Math.min(j.optInt("max"), max(a) + FAR), j.optString("k"));
            return;
        }
        Env e = Env.fromLine(j, pics);
        if (e != null) add(e, true);
    }

    static JSONObject jumpLine(String a, int max, String k) {
        try { return new JSONObject().put("to", a).put("max", max).put("k", k); } catch (Exception e) { return new JSONObject(); }
    }
}
