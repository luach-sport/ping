package com.luachsport.ping;

import java.util.List;
import org.json.JSONObject;

/**
 * Account backup without internet: this phone's identity, locked with a password the user chooses, is written as a
 * small envelope ("bk") that passes to everyone in the network like any message. After deleting the app or on a new
 * phone: join with the same code and password, and as soon as the phone meets a friend it finds the backup, opens it
 * and goes on as the same person – the same name, chats and groups. Plain Java (tested on a PC).
 */
final class Backup {
    private Backup() { }

    /** Slow on purpose: everyone in the network holds the locked backup, so trying passwords must be slow. */
    static final int ROUNDS = 300_000;
    static final int MIN_LENGTH = 6;
    /** A restored phone goes on this far ahead in its numbering, so it never repeats a number the old phone used. */
    static final int AHEAD = 50_000;

    /** What a password gives: the key that locks the backup, and the label it is found by. */
    static final class Lock {
        final byte[] key;
        final String tag;
        Lock(byte[] key, String tag) { this.key = key; this.tag = tag; }
        String save() { return U.b64(key) + "." + tag; }
        static Lock saved(String s) {
            int i = s == null ? -1 : s.indexOf('.');
            byte[] k = i < 0 ? null : U.unb64(s.substring(0, i));
            return k == null || k.length != 32 ? null : new Lock(k, s.substring(i + 1));
        }
    }

    static String clean(String password) { return password == null ? "" : password.trim(); }

    static Lock lock(String password, Net net) {
        byte[] p = U.slow(U.utf(clean(password)), U.sha(U.utf("ping-backup-1"), net.key), ROUNDS);
        return new Lock(U.hmac(p, U.utf("lock")), U.hex(U.hmac(p, U.utf("tag")), 12));
    }

    /** The content of a backup envelope. */
    static JSONObject content(Keys k, Lock l) throws Exception {
        JSONObject id = new JSONObject().put("priv", k.privB64()).put("pub", k.pubB64());
        return new JSONObject().put("g", l.tag).put("d", U.b64(U.seal(l.key, U.utf(id.toString()))));
    }

    /** The newest backup in the store that this password opens, or null. It must be written by the identity it holds. */
    static Keys find(Store store, Lock l) {
        Keys best = null;
        long bestT = -1;
        List<Env> all = store.all();
        for (Env e : all) {
            if (!"bk".equals(e.y) || e.t <= bestT) continue;
            try {
                JSONObject c = e.content(store.net.key);
                if (c == null || !l.tag.equals(c.optString("g"))) continue;
                byte[] plain = U.open(l.key, U.unb64(c.optString("d")));
                if (plain == null) continue;
                JSONObject id = new JSONObject(U.str(plain));
                Keys k = Keys.load(id.getString("priv"), id.getString("pub"));
                if (k == null || !k.id.equals(e.a)) continue;
                best = k;
                bestT = e.t;
            } catch (Exception ignored) { }
        }
        return best;
    }

    /** The restored identity goes on far ahead of anything the old phone may still have written. */
    static void goOn(Store store, Keys k) {
        int at = store.max(k.id);
        // and further with time, so an old backup that is brought back twice doesn't repeat numbers either
        int more = (int) (Math.max(0, System.currentTimeMillis() - Keep.EPOCH) / 600_000 % 100_000);
        store.jump(k.id, at, at + AHEAD + more, k.pubB64());
    }
}
