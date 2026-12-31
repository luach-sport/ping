package com.luachsport.ping;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.List;
import org.json.JSONObject;

/**
 * A backup kept as a file on the phone: the account and the chats, locked with a password. The file is
 * "PINGBK1", 16 random bytes, and then sealed pieces, each with its number, so a cut or mixed file doesn't open.
 * Inside: one line of JSON for the identity and the network, then the lines of the phone's own file. Plain Java.
 */
final class BackupFile {
    private BackupFile() { }

    static final byte[] MAGIC = U.utf("PINGBK1");
    private static final int PIECE = 256 * 1024;
    /** The newest pictures and voice messages, up to this much. */
    static final long MAX_PICS = 40_000_000L;

    static final class Opened {
        Keys keys;
        Net net;
        JSONObject read;
        Store store;
    }

    private static byte[] keyOf(String password, byte[] salt) { return U.slow(U.utf(Backup.clean(password)), salt, Backup.ROUNDS); }

    /** Collects lines and writes them out in sealed pieces. */
    private static final class Pieces {
        final DataOutputStream out;
        final byte[] key;
        final ByteArrayOutputStream buf = new ByteArrayOutputStream();
        int no = 0;
        Pieces(OutputStream o, byte[] k) { out = new DataOutputStream(o); key = k; }
        void line(JSONObject j) throws Exception {
            buf.write(U.utf(j.toString() + "\n"));
            if (buf.size() >= PIECE) flush(false);
        }
        void flush(boolean last) throws Exception {
            ByteArrayOutputStream p = new ByteArrayOutputStream(buf.size() + 5);
            DataOutputStream d = new DataOutputStream(p);
            d.writeInt(no++);
            d.writeByte(last ? 1 : 0);
            buf.writeTo(d);
            buf.reset();
            byte[] c = U.seal(key, p.toByteArray());
            out.writeInt(c.length);
            out.write(c);
        }
    }

    /** read = up to where each chat was read. */
    static void write(OutputStream to, String password, Node n, JSONObject read) throws Exception {
        if (Backup.clean(password).length() < Backup.MIN_LENGTH) throw new IllegalArgumentException("short");
        byte[] salt = U.rnd(16);
        to.write(MAGIC);
        to.write(salt);
        Pieces p = new Pieces(to, keyOf(password, salt));
        p.line(new JSONObject().put("priv", n.keys.privB64()).put("pub", n.keys.pubB64()).put("code", n.net.code).put("key", U.b64(n.net.key))
            .put("read", read == null ? new JSONObject() : read).put("t", System.currentTimeMillis()));
        List<Env> all = n.store.all();
        long pics = 0;
        java.util.Set<Env> without = new java.util.HashSet<>();
        for (int i = all.size() - 1; i >= 0; i--) {
            Env e = all.get(i);
            if (!e.hasPic()) continue;
            pics += e.picLen;
            if (pics > MAX_PICS && !"prof".equals(e.y)) without.add(e);
        }
        // the order this phone got them; a chain only needs its own order
        for (Env e : all) {
            if (without.contains(e)) continue;
            JSONObject j = e.line();
            if (e.hasPic()) {
                String b = e.body();
                if (b == null) continue; // its file is gone
                j.remove("pl");
                j.put("b", b);
            }
            p.line(j);
        }
        n.store.chainLines(p::line);
        p.flush(true);
        p.out.flush();
    }

    /** Null = not such a file, or a wrong password. pics: where the pictures go. */
    static Opened read(InputStream from, String password, Env.Pics pics) throws Exception {
        DataInputStream in = new DataInputStream(from);
        byte[] magic = new byte[MAGIC.length], salt = new byte[16];
        try { in.readFully(magic); in.readFully(salt); } catch (java.io.EOFException e) { return null; }
        if (!java.util.Arrays.equals(magic, MAGIC)) return null;
        byte[] key = keyOf(password, salt);
        Opened o = null;
        ByteArrayOutputStream rest = new ByteArrayOutputStream();
        for (int no = 0; ; no++) {
            int len = in.readInt();
            if (len < 0 || len > 4_000_000) throw new IllegalStateException("broken file");
            byte[] c = new byte[len];
            in.readFully(c);
            byte[] plain = U.open(key, c);
            if (plain == null) { if (no == 0) return null; throw new IllegalStateException("broken file"); }
            DataInputStream d = new DataInputStream(new ByteArrayInputStream(plain));
            if (d.readInt() != no) throw new IllegalStateException("broken file");
            boolean last = d.readByte() == 1;
            int start = 5;
            for (int i = 5; i < plain.length; i++) {
                if (plain[i] != '\n') continue;
                rest.write(plain, start, i - start);
                start = i + 1;
                String line = U.str(rest.toByteArray());
                rest.reset();
                if (line.isEmpty()) continue;
                JSONObject j = new JSONObject(line);
                if (o == null) {
                    o = new Opened();
                    o.keys = Keys.load(j.getString("priv"), j.getString("pub"));
                    o.net = Net.saved(j.getString("code"), j.optString("key"));
                    o.read = j.optJSONObject("read");
                    if (o.keys == null || o.net == null) throw new IllegalStateException("broken file");
                    o.store = new Store(o.net);
                    o.store.setPics(pics);
                } else o.store.read(j);
            }
            rest.write(plain, start, plain.length - start);
            if (last) break;
        }
        if (o != null) Backup.goOn(o.store, o.keys);
        return o;
    }
}
