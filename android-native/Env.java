package com.luachsport.ping;

import java.util.Iterator;
import org.json.JSONObject;

/**
 * One message in the mesh ("envelope"). Every user has a numbered chain: seq 1, 2, 3… Phones pass envelopes on
 * exactly as they got them; nobody can change one (signed) or read one without the code (encrypted).
 *
 * a  author id (hash of k)      s  number in the author's chain     k  author's public key
 * t  time (ms)                  y  type                             o  to whom (private messages), else ""
 * b  body: AES-GCM with the network key, or with the two people's / the group's key; a picture is a second sealed
 *    part after a dot ("text.picture")                              g  signature
 *
 * On the phone the picture part lives in its own file (Pics), not in memory: lists and chats only need the text part.
 *
 * Types: gen (the admin opened the network), prof (name, shiur), post, dm, del (delete a post),
 * ban / unban (admin), rc (private messages that arrived)… (all of them: CLAUDE.md)
 */
final class Env {
    static final int MAX_BYTES = 160_000;

    /** Where this phone keeps the pictures (files on Android, memory in the tests). */
    interface Pics {
        void put(String key, String pic) throws Exception;
        String get(String key);
        void drop(String key);
    }

    String a, k, y, o, g;
    /** The text part of the body ("" once the content was deleted). */
    String b;
    /** The picture part: in memory until the store moves it to its file. */
    private String pic;
    private Pics pics;
    int picLen;
    int s;
    long t;
    /** When this phone got it (only on this phone, never sent). */
    long r;
    /** The content was deleted: only "a message was deleted" stays, and only on this phone. */
    boolean cut;

    String key() { return a + ":" + s; }

    boolean hasPic() { return picLen > 0; }

    /** The whole body as it was signed; null when it isn't here any more. */
    String body() {
        if (cut) return null;
        if (picLen == 0) return b;
        String p = pic();
        return p == null ? null : b + "." + p;
    }

    private String pic() {
        if (pic != null) return pic;
        String p = pics == null ? null : pics.get(key());
        return p == null || p.length() != picLen ? null : p;
    }

    /** Moves the picture out of memory into its file. */
    void store(Pics to) {
        if (pic == null || to == null) return;
        try { to.put(key(), pic); pics = to; pic = null; } catch (Exception ignored) { /* stays in memory */ }
    }

    /** Throws the content away for good. */
    void erase() {
        if (pics != null && picLen > 0) pics.drop(key());
        pic = null;
        picLen = 0;
        b = "";
        g = "";
        cut = true;
    }

    private void setBody(String body) {
        int dot = body.indexOf('.');
        b = dot < 0 ? body : body.substring(0, dot);
        pic = dot < 0 ? null : body.substring(dot + 1);
        picLen = pic == null ? 0 : pic.length();
    }

    static byte[] signed(byte[] tag, String a, int s, long t, String y, String o, String b) {
        return U.utf("ping2|" + U.hex(tag, 4) + "|" + a + "|" + s + "|" + t + "|" + y + "|" + o + "|" + b);
    }

    boolean sigOk(byte[] tag) {
        byte[] pub = U.unb64(k);
        String body = body();
        if (pub == null || body == null || !Keys.idOf(pub).equals(a)) return false;
        return Keys.verify(pub, signed(tag, a, s, t, y, o, body), U.unb64(g));
    }

    int size() { return a.length() + k.length() + y.length() + o.length() + b.length() + picLen + g.length() + 40; }

    /** content "i" = a picture (Base64): sealed separately, and the text part only says that there is one ("img"). */
    static Env make(Keys me, Net net, int seq, long time, String type, String to, byte[] bodyKey, JSONObject content) {
        Env e = new Env();
        e.a = me.id;
        e.s = seq;
        e.k = me.pubB64();
        e.t = time;
        e.y = type;
        e.o = to == null ? "" : to;
        byte[] raw = content.has("i") ? U.unb64(content.optString("i")) : null;
        JSONObject text = raw == null ? content : withoutPicture(content);
        String body = U.b64(U.seal(bodyKey, U.utf(text.toString())));
        if (raw != null) body += "." + U.b64(U.seal(bodyKey, raw));
        e.setBody(body);
        e.g = U.b64(me.sign(signed(net.tag, e.a, e.s, e.t, e.y, e.o, body)));
        return e;
    }

    private static JSONObject withoutPicture(JSONObject c) {
        JSONObject o = new JSONObject();
        try {
            for (Iterator<String> it = c.keys(); it.hasNext(); ) { String n = it.next(); if (!n.equals("i")) o.put(n, c.get(n)); }
            o.put("img", true);
        } catch (Exception ignored) { }
        return o;
    }

    /** The text part, or null when this phone has no key for it (someone else's private message). */
    JSONObject content(byte[] bodyKey) {
        if (bodyKey == null || cut) return null;
        byte[] p = U.open(bodyKey, U.unb64(b));
        if (p == null) return null;
        try { return new JSONObject(U.str(p)); } catch (Exception e) { return null; }
    }

    /** The picture (Base64 JPEG), or null. */
    String picture(byte[] bodyKey) {
        if (bodyKey == null || cut || picLen == 0) return null;
        byte[] p = U.open(bodyKey, U.unb64(pic()));
        return p == null ? null : U.b64(p);
    }

    /** As it goes to other phones. */
    JSONObject json() {
        JSONObject j = new JSONObject();
        try {
            j.put("a", a).put("s", s).put("k", k).put("t", t).put("y", y).put("o", o).put("b", body()).put("g", g);
        } catch (Exception ignored) { }
        return j;
    }

    static Env from(JSONObject j) {
        try {
            Env e = new Env();
            e.read(j);
            e.setBody(j.getString("b"));
            if (e.a.length() != 32 || e.s < 1 || e.y.length() > 8 || e.o.length() > 32 || e.size() > MAX_BYTES) return null;
            return e;
        } catch (Exception ex) { return null; }
    }

    private void read(JSONObject j) throws Exception {
        a = j.getString("a");
        s = j.getInt("s");
        k = j.getString("k");
        t = j.getLong("t");
        y = j.getString("y");
        o = j.optString("o", "");
        g = j.getString("g");
    }

    /** As it is kept in this phone's own file: the picture is in its own file, and "r" is when it arrived. */
    JSONObject line() {
        JSONObject j = new JSONObject();
        try {
            if (pic != null) { j = json(); j.put("r", r); return j; }
            j.put("a", a).put("s", s).put("k", k).put("t", t).put("y", y).put("o", o).put("b", b).put("g", g).put("r", r);
            if (picLen > 0) j.put("pl", picLen);
            if (cut) j.put("cut", true);
        } catch (Exception ignored) { }
        return j;
    }

    static Env fromLine(JSONObject j, Pics pics) {
        try {
            Env e = new Env();
            e.read(j);
            e.setBody(j.getString("b"));
            e.r = j.optLong("r");
            e.cut = j.optBoolean("cut");
            if (j.has("pl")) { e.picLen = j.getInt("pl"); e.pics = pics; }
            return e;
        } catch (Exception ex) { return null; }
    }
}
