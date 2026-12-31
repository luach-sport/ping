package com.luachsport.ping;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * One meeting of two phones. Works the same over Bluetooth or in tests (it only sees whole messages).
 *
 *   starter → hi  {n: nonce, id: user, nd: node}
 *   other   → hi  {n: nonce, id, nd, p: proof that it knows the code}
 *   starter → ok  {p: its proof}, then (encrypted from here) vec {v: how far it has everyone}
 *   other   → vec, then what the starter is missing (m: [envelopes…], p: the number before each), how far to
 *             jump over what was deleted at the end of a chain (jump), then end
 *   starter → what the other is missing, then end
 *
 * Nobody without the code gets past "hi"; blocked users are turned away; nothing is sent twice.
 */
final class Sync {
    interface Out {
        void send(byte[] message);
        /** arrived: when it reached the other phone (over Bluetooth that is later than handing it over). */
        default void send(byte[] message, Runnable arrived) { send(message); arrived.run(); }
        void finished(boolean ok, String why);
    }

    interface Arrived {
        void got(List<Env> fresh, String fromUser);
        /** That phone has my own chain up to this number (it said so, or everything up to it arrived there). */
        default void has(String user, int upTo) { }
    }

    /** New versions of the app (UpdateFiles); null = this meeting carries no updates. */
    interface Updates {
        int bestVersion();
        String bestHash();
        long bestSize();
        byte[] read(long off, int len);
        JSONObject getting();
        void got(int v, String h, long size, long off, byte[] data);
        /** `toUser` really has the new version up to byte `upTo` of `size` (he said so, or the piece arrived). */
        void sending(String toUser, int v, long upTo, long size);
    }

    static final int UPDATE_PIECE = 12 * 1024, UPDATE_PER_MEETING = 640 * 1024;

    private static final byte PLAIN = 1, SEALED = 2;
    private static final int BATCH = 18_000;
    /** About how much one meeting gives (more waits for the next one, a few seconds later). */
    static final int PER_MEETING = 800_000;

    private final Store store;
    private final String me, node;
    private final boolean starter;
    private final Out out;
    private final Arrived arrived;
    private Updates updates;
    int updateSent;
    private final byte[] myNonce = U.rnd(16);
    private byte[] theirNonce, sessionKey;
    private boolean authed, sentEnd, gotEnd, over;
    String peerUser = "", peerNode = "";
    int sent, received;

    Sync(Store store, String myUser, String myNode, boolean starter, Out out, Arrived arrived) {
        this.store = store;
        this.me = myUser;
        this.node = myNode;
        this.starter = starter;
        this.out = out;
        this.arrived = arrived;
    }

    boolean isOver() { return over; }

    Sync withUpdates(Updates u) { updates = u; return this; }

    private JSONObject vecMessage() throws Exception {
        JSONObject m = new JSONObject().put("t", "vec").put("v", store.vector());
        if (updates != null) {
            JSONObject u = new JSONObject().put("bv", updates.bestVersion());
            JSONObject g = updates.getting();
            if (g != null) u.put("g", g);
            m.put("u", u);
        }
        return m;
    }

    void start() {
        if (!starter) return;
        plain(obj("t", "hi", "n", U.b64(myNonce), "id", me, "nd", node));
    }

    void onMessage(byte[] m) {
        if (over || m == null || m.length < 2) return;
        try {
            JSONObject j;
            if (m[0] == PLAIN) j = new JSONObject(U.str(java.util.Arrays.copyOfRange(m, 1, m.length)));
            else if (m[0] == SEALED && authed) {
                byte[] p = U.open(sessionKey, java.util.Arrays.copyOfRange(m, 1, m.length));
                if (p == null) { stop(false, "bad seal"); return; }
                j = new JSONObject(U.str(p));
            } else { stop(false, "unexpected"); return; }
            handle(j, m[0] == SEALED);
        } catch (Exception e) { stop(false, "error " + e.getClass().getSimpleName()); }
    }

    private void handle(JSONObject j, boolean sealed) throws Exception {
        String t = j.optString("t");
        if (!sealed) {
            if ("hi".equals(t) && !starter && theirNonce == null) {
                theirNonce = U.unb64(j.getString("n"));
                peerUser = j.optString("id");
                peerNode = j.optString("nd");
                if (theirNonce == null || theirNonce.length != 16) { stop(false, "bad hi"); return; }
                if (store.isBanned(peerUser)) { plain(obj("t", "no", "why", "banned")); stop(false, "banned"); return; }
                plain(obj("t", "hi", "n", U.b64(myNonce), "id", me, "nd", node, "p", U.b64(proof("R", theirNonce, myNonce))));
                return;
            }
            if ("hi".equals(t) && starter && theirNonce == null) {
                theirNonce = U.unb64(j.getString("n"));
                peerUser = j.optString("id");
                peerNode = j.optString("nd");
                if (theirNonce == null || theirNonce.length != 16 || !U.same(proof("R", myNonce, theirNonce), U.unb64(j.optString("p")))) {
                    stop(false, "wrong code"); return;
                }
                if (store.isBanned(peerUser)) { stop(false, "banned"); return; }
                authed = true;
                sessionKey = U.sha(U.utf("ping-session"), store.net.key, myNonce, theirNonce);
                plain(obj("t", "ok", "p", U.b64(proof("I", myNonce, theirNonce))));
                sealed(vecMessage());
                return;
            }
            if ("ok".equals(t) && !starter && theirNonce != null && !authed) {
                if (!U.same(proof("I", theirNonce, myNonce), U.unb64(j.optString("p")))) { stop(false, "wrong code"); return; }
                authed = true;
                sessionKey = U.sha(U.utf("ping-session"), store.net.key, theirNonce, myNonce);
                return;
            }
            if ("no".equals(t)) { stop(false, "refused " + j.optString("why")); return; }
            stop(false, "unexpected " + t);
            return;
        }
        if ("vec".equals(t)) {
            JSONObject v = j.optJSONObject("v");
            if (!starter) sealed(vecMessage());
            if (arrived != null && v != null) arrived.has(peerUser, v.optInt(me));
            sendMissing(v, j.optJSONObject("u"));
        } else if ("m".equals(t)) {
            JSONArray a = j.optJSONArray("m"), p = j.optJSONArray("p");
            List<Env> fresh = new ArrayList<>();
            for (int i = 0; a != null && i < a.length(); i++) {
                Env e = Env.from(a.optJSONObject(i));
                if (e != null && store.add(e, false, p == null ? -1 : p.optInt(i, -1)) == Store.OK) fresh.add(e);
            }
            received += fresh.size();
            if (!fresh.isEmpty() && arrived != null) arrived.got(fresh, peerUser);
        } else if ("jump".equals(t)) {
            JSONObject k = j.optJSONObject("j");
            for (Iterator<String> it = k == null ? null : k.keys(); it != null && it.hasNext(); ) {
                String id = it.next();
                JSONArray x = k.optJSONArray(id);
                if (x != null && x.length() == 3) store.jump(id, x.optInt(0), x.optInt(1), x.optString(2));
            }
        } else if ("up".equals(t)) {
            if (updates != null) {
                byte[] d = U.unb64(j.optString("d"));
                updates.got(j.optInt("v"), j.optString("h"), j.optLong("s"), j.optLong("o"), d);
            }
        } else if ("end".equals(t)) {
            gotEnd = true;
            if (sentEnd) stop(true, "done");
        }
    }

    /** If the other phone has an older version: the next pieces of mine (it continues from where it stopped). */
    private void sendUpdate(JSONObject peerU) throws Exception {
        if (updates == null || peerU == null) return;
        int mine = updates.bestVersion();
        if (peerU.optInt("bv") >= mine) return;
        String h = updates.bestHash();
        long size = updates.bestSize();
        if (h == null || h.isEmpty() || size <= 0) return;
        JSONObject g = peerU.optJSONObject("g");
        long off = g != null && g.optInt("v") == mine && h.equals(g.optString("h")) ? g.optLong("o") : 0;
        updates.sending(peerUser, mine, off, size);
        int budget = UPDATE_PER_MEETING;
        while (off < size && budget > 0) {
            byte[] d = updates.read(off, UPDATE_PIECE);
            if (d == null || d.length == 0) break;
            JSONObject piece = new JSONObject().put("t", "up").put("v", mine).put("h", h).put("s", size).put("o", off).put("d", U.b64(d));
            off += d.length;
            final long upTo = off;
            out.send(frame(SEALED, U.seal(sessionKey, U.utf(piece.toString()))), () -> updates.sending(peerUser, mine, upTo, size));
            budget -= d.length;
            updateSent += d.length;
        }
    }

    private void sendMissing(JSONObject peerVec, JSONObject peerU) throws Exception {
        Store.Give give = store.missingFor(peerVec, PER_MEETING);
        JSONArray batch = new JSONArray(), prevs = new JSONArray();
        int size = 0;
        for (int i = 0; i < give.envs.size(); i++) {
            Env e = give.envs.get(i);
            batch.put(e.json());
            prevs.put(give.prevs.get(i));
            size += e.size();
            sent++;
            if (size >= BATCH) { sealed(new JSONObject().put("t", "m").put("m", batch).put("p", prevs)); batch = new JSONArray(); prevs = new JSONArray(); size = 0; }
        }
        if (batch.length() > 0) sealed(new JSONObject().put("t", "m").put("m", batch).put("p", prevs));
        if (give.jumps.length() > 0) sealed(new JSONObject().put("t", "jump").put("j", give.jumps));
        sendUpdate(peerU);
        int mine = peerVec == null ? 0 : peerVec.optInt(me);
        for (Env e : give.envs) if (e.a.equals(me)) mine = Math.max(mine, e.s);
        final int upTo = mine;
        out.send(frame(SEALED, U.seal(sessionKey, U.utf(new JSONObject().put("t", "end").toString()))), () -> { if (arrived != null) arrived.has(peerUser, upTo); });
        sentEnd = true;
        if (gotEnd) stop(true, "done");
    }

    private byte[] proof(String who, byte[] startNonce, byte[] otherNonce) {
        return U.hmac(store.net.key, U.utf("ping-proof-" + who), startNonce, otherNonce);
    }

    private void plain(JSONObject j) { out.send(frame(PLAIN, U.utf(j.toString()))); }

    private void sealed(JSONObject j) { out.send(frame(SEALED, U.seal(sessionKey, U.utf(j.toString())))); }

    private static byte[] frame(byte kind, byte[] body) {
        byte[] f = new byte[body.length + 1];
        f[0] = kind;
        System.arraycopy(body, 0, f, 1, body.length);
        return f;
    }

    void stop(boolean ok, String why) {
        if (over) return;
        over = true;
        out.finished(ok, why);
    }

    private static JSONObject obj(String... kv) {
        JSONObject j = new JSONObject();
        try { for (int i = 0; i + 1 < kv.length; i += 2) j.put(kv[i], kv[i + 1]); } catch (Exception ignored) { }
        return j;
    }
}
