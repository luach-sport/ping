package com.luachsport.ping;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.HandlerThread;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The app's heart on Android: this phone's identity and network (files in the app's private folder), the store,
 * Bluetooth (Ble) and the alerts. One instance for the screen and the background service.
 */
final class Mesh {
    interface Listener { void changed(JSONObject state); }

    private static Mesh one;
    final Context ctx;
    final Handler h;
    private final File dir;
    private final SharedPreferences prefs;
    private Keys keys;
    Node node;
    Updater updater;
    private Ble ble;
    private Listener listener;
    private FileOutputStream log;
    private boolean pendingEmit = false;

    // what the screens show about the Bluetooth side
    final Map<String, Long> near = new HashMap<>();
    long lastSync = 0, lastNew = 0;
    String lastPeer = "", status = "off", refused = "";
    volatile String lastError = "";
    /** node → what the "network" screen shows about each nearby phone. */
    private final Map<String, JSONObject> peers = new HashMap<>();
    boolean canAdvertise = true;
    int syncs = 0;
    private final Shared shared = new Shared(this);
    /** What a meeting tells: new envelopes, and how much of my own the other phone has (who holds my backup). */
    final Sync.Arrived arrived = new Sync.Arrived() {
        @Override public void got(List<Env> fresh, String fromUser) { arrived(fresh, fromUser); }
        @Override public void has(String user, int upTo) { holds(user, upTo); }
    };

    static synchronized Mesh get(Context c) {
        if (one == null) one = new Mesh(c.getApplicationContext());
        return one;
    }

    private Mesh(Context c) {
        ctx = c;
        HandlerThread t = new HandlerThread("ping-mesh");
        t.start();
        h = new Handler(t.getLooper());
        dir = new File(c.getFilesDir(), "ping");
        dir.mkdirs();
        prefs = c.getSharedPreferences("ping", Context.MODE_PRIVATE);
        updater = new Updater(this);
        load();
    }

    void setListener(Listener l) { listener = l; }

    boolean joined() { return node != null; }

    boolean wantsRunning() { return prefs.getBoolean("run", true); }

    // ---------- files ----------
    private void load() {
        try {
            shared.load();
            JSONObject id = readJson("identity.json");
            if (id != null) keys = Keys.load(id.getString("priv"), id.getString("pub"));
            JSONObject n = readJson("net.json");
            if (keys != null && n != null) {
                Net net = Net.saved(n.getString("code"), n.optString("key"));
                Store st = newStore(net);
                File f = new File(dir, "log.jsonl");
                if (f.exists()) {
                    try (BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = r.readLine()) != null) {
                            if (line.isEmpty()) continue;
                            try { st.read(new JSONObject(line)); } catch (Exception ignored) { }
                        }
                    }
                }
                Node n1 = new Node(keys, net, st);
                n1.waiting = shared.on(); // a shared phone starts locked
                attach(n1);
                restoring = Backup.Lock.saved(prefs.getString("restore", null));
                if (restoring != null) node.waiting = true;
            }
        } catch (Exception e) { android.util.Log.w("Ping", "load", e); }
    }

    private void attach(Node n) {
        node = n;
        try {
            JSONObject r = new JSONObject(prefs.getString(own("readAt"), "{}"));
            for (Iterator<String> it = r.keys(); it.hasNext(); ) { String k = it.next(); n.readAt.put(k, r.getLong(k)); }
            org.json.JSONArray once = new org.json.JSONArray(prefs.getString(own("once"), "[]"));
            for (int i = 0; i < once.length(); i++) n.onceOpened.add(once.optString(i));
            JSONObject s = new JSONObject(prefs.getString(own("seenAt"), "{}"));
            for (Iterator<String> it = s.keys(); it.hasNext(); ) { String k = it.next(); n.seenAt.put(k, s.getLong(k)); }
        } catch (Exception ignored) { }
        n.premium = new Premium(readJson("prem.json"));
        Morning.set(ctx);
        n.store.setSink(new Store.Sink() {
            @Override public void appended(Env e) { append(e.line()); }
            @Override public void jumped(String a, int max, String k) { append(Store.jumpLine(a, max, k)); }
        });
        h.removeCallbacks(tidy);
        h.postDelayed(tidy, 20_000);
        receiptsSoon(15_000); // any that were still waiting when the app was closed
    }

    private Store newStore(Net net) {
        Store s = new Store(net);
        s.setPics(new PicFiles(new File(dir, "pics")));
        return s;
    }

    private void append(JSONObject line) {
        try {
            if (log == null) log = new FileOutputStream(new File(dir, "log.jsonl"), true);
            log.write((line.toString() + "\n").getBytes(StandardCharsets.UTF_8));
            log.flush();
        } catch (Exception ex) { android.util.Log.w("Ping", "log", ex); }
    }

    /** Every hour: really delete what is old, and write the file anew without it. */
    private final Runnable tidy = new Runnable() {
        @Override public void run() {
            Node n = node;
            if (n == null) return;
            try {
                if (n.tidy(System.currentTimeMillis())) changed();
                if (n.store.dirty()) rewrite(n.store);
                premium(false);
                Morning.check(ctx, n, prefs);
            } catch (Exception e) { android.util.Log.w("Ping", "tidy", e); }
            h.postDelayed(this, Keep.HOUR);
        }
    };

    private void rewrite(Store st) throws Exception {
        synchronized (st) { // nothing may be added while the file is replaced
            if (node == null || node.store != st) return;
            File tmp = new File(dir, "log.tmp");
            try (java.io.BufferedOutputStream out = new java.io.BufferedOutputStream(new FileOutputStream(tmp), 64 * 1024)) {
                st.write(j -> out.write((j.toString() + "\n").getBytes(StandardCharsets.UTF_8)));
            }
            if (log != null) { log.close(); log = null; }
            if (!tmp.renameTo(new File(dir, "log.jsonl"))) throw new IllegalStateException("rename failed");
            st.clean();
        }
    }

    JSONObject readJson(String name) {
        File f = new File(dir, name);
        if (!f.exists()) return null;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int off = 0;
            while (off < b.length) { int r = in.read(b, off, b.length - off); if (r < 0) break; off += r; }
            return new JSONObject(new String(b, 0, off, StandardCharsets.UTF_8));
        } catch (Exception e) { return null; }
    }

    void writeJson(String name, JSONObject j) throws Exception {
        File tmp = new File(dir, name + ".tmp");
        try (FileOutputStream out = new FileOutputStream(tmp)) { out.write(j.toString().getBytes(StandardCharsets.UTF_8)); }
        if (!tmp.renameTo(new File(dir, name))) throw new IllegalStateException("save failed");
    }

    private Keys identity() throws Exception {
        if (keys == null) {
            keys = Keys.create();
            saveIdentity(keys);
        }
        return keys;
    }

    void saveIdentity(Keys k) throws Exception {
        writeJson("identity.json", new JSONObject().put("priv", k.privB64()).put("pub", k.pubB64()));
        keys = k;
    }

    Keys savedIdentity() { return keys; }

    void delete(String name) { new File(dir, name).delete(); }

    // ---------- a shared phone (Shared) ----------
    boolean locked() { return shared.locked(); }
    java.util.Set<String> closedAccounts() { return shared.closed(); }
    String accountName(String id) { return shared.name(id); }

    /** Does something with the shared phone's accounts, one thing at a time. */
    synchronized void accounts(java.util.concurrent.Callable<?> c) throws Exception { c.call(); changed(); }

    Shared shared() { return shared; }

    /** The settings that belong to one account carry its id on a shared phone. */
    private String own(String key) { return own(key, shared.openId()); }
    private static String own(String key, String id) { return id == null ? key : key + "." + id; }

    void moveOwn(String from, String to) {
        SharedPreferences.Editor e = prefs.edit();
        for (String k : Shared.OWN) {
            String v = prefs.getString(own(k, from), null);
            e.remove(own(k, from));
            if (v != null) e.putString(own(k, to), v);
        }
        e.apply();
    }

    void dropOwn(String id) {
        SharedPreferences.Editor e = prefs.edit();
        for (String k : Shared.OWN) e.remove(own(k, id));
        e.apply();
    }

    /** From now on the phone is this account. */
    void become(Node n) { attach(n); }

    private final Runnable lockNow = () -> {
        try { accounts(() -> { shared.lock(); return null; }); } catch (Exception e) { android.util.Log.w("Ping", "lock", e); }
    };

    /** The app went out of sight: a shared phone locks itself after two minutes. */
    void lockSoon(boolean hidden) {
        h.removeCallbacks(lockNow);
        long now = android.os.SystemClock.elapsedRealtime();
        if (hidden) {
            hiddenAt = now;
            if (shared.on() && !shared.locked()) h.postDelayed(lockNow, LOCK_AFTER);
        } else if (hiddenAt > 0 && now - hiddenAt >= LOCK_AFTER && shared.on() && !shared.locked()) lockNow.run(); // the phone slept, and the timer with it
    }
    private static final long LOCK_AFTER = 120_000;
    private long hiddenAt;

    // ---------- the admin's count of hearts (Premium) ----------
    void premium(boolean atOnce) {
        Node n = node;
        if (n == null || n.waiting || n.premium == null || !n.amAdmin()) return;
        try {
            long now = System.currentTimeMillis();
            boolean moved = n.premium.count(n, now);
            boolean told = n.premium.tell(n, now, atOnce) != null;
            if (moved || told || atOnce) { writeJson("prem.json", n.premium.saved()); changed(); }
        } catch (Exception e) { android.util.Log.w("Ping", "premium", e); }
    }

    /** Eight in the morning. */
    void morning() {
        h.post(() -> { Morning.check(ctx, node, prefs); Morning.set(ctx); });
    }

    // ---------- who holds my backup ----------
    private void holds(String user, int upTo) {
        Node n = node;
        if (n == null || n.waiting || user == null || user.equals(n.id()) || upTo <= 0) return;
        try {
            int seq = n.backupSeq();
            if (seq == 0 || upTo < seq) return;
            JSONObject j = new JSONObject(prefs.getString(own("holders"), "{}"));
            if (j.optInt("s") != seq) j = new JSONObject().put("s", seq).put("u", new JSONObject());
            if (j.getJSONObject("u").has(user)) return;
            j.getJSONObject("u").put(user, System.currentTimeMillis());
            prefs.edit().putString(own("holders"), j.toString()).apply();
            changed();
        } catch (Exception e) { android.util.Log.w("Ping", "holders", e); }
    }

    /** {person: when} of the newest backup. */
    private JSONObject holders() {
        try {
            JSONObject j = new JSONObject(prefs.getString(own("holders"), "{}"));
            if (j.optInt("s") == node.backupSeq() && j.optJSONObject("u") != null) return j.getJSONObject("u");
        } catch (Exception ignored) { }
        return new JSONObject();
    }

    // ---------- a backup file on the phone (BackupFile) ----------
    /** Writes the account and the chats into a file, locked with the password. */
    File backupFile(String password) throws Exception {
        Node n = node;
        if (n == null || n.waiting) throw new IllegalStateException("not joined");
        JSONObject read = new JSONObject();
        for (Map.Entry<String, Long> e : n.seenAt.entrySet()) read.put(e.getKey(), e.getValue());
        File f = new File(ctx.getCacheDir(), "backup.ping");
        try (java.io.BufferedOutputStream out = new java.io.BufferedOutputStream(new FileOutputStream(f), 64 * 1024)) {
            BackupFile.write(out, password, n, read);
        } catch (Exception e) { f.delete(); throw e; }
        return f;
    }

    /** A phone that isn't in a network yet goes on from the file. */
    synchronized void fromFile(java.io.InputStream in, String password) throws Exception {
        if (node != null) throw new IllegalStateException("already in a network");
        BackupFile.Opened o = BackupFile.read(new java.io.BufferedInputStream(in, 64 * 1024), password, new PicFiles(new File(dir, "pics")));
        if (o == null) throw new IllegalArgumentException("wrong password");
        saveIdentity(o.keys);
        saveNet(o.net);
        Node n = new Node(o.keys, o.net, o.store);
        attach(n);
        n.allRead(System.currentTimeMillis());
        if (o.read != null) for (Iterator<String> it = o.read.keys(); it.hasNext(); ) { String k = it.next(); n.seenAt.put(k, o.read.optLong(k)); }
        saveRead();
        rewrite(o.store);
        changed();
    }

    // ---------- joining ----------
    synchronized void create(String netName, String name, String shiur) throws Exception {
        if (node != null) throw new IllegalStateException("already in a network");
        Keys k = identity();
        Net net = Net.of(Net.newCode(k.pubDer));
        saveNet(net);
        attach(new Node(k, net, newStore(net)));
        node.open(netName);
        node.profile(name, shiur);
        changed();
    }

    private void saveNet(Net net) throws Exception { writeJson("net.json", new JSONObject().put("code", net.code).put("key", U.b64(net.key))); }

    // ---------- account backup ----------
    /** While set: this phone joined to get its old account back, and looks for its backup in what it receives. */
    private volatile Backup.Lock restoring;

    boolean restoring() { return restoring != null; }

    /** Saves a backup of this account (locked with the password) that passes to the whole network. */
    synchronized long backup(String password) throws Exception {
        if (node == null || restoring != null) throw new IllegalStateException("not joined");
        if (Backup.clean(password).length() < Backup.MIN_LENGTH) throw new IllegalArgumentException("short");
        Env e = node.backup(Backup.lock(password, node.net));
        changed();
        return e.t;
    }

    /** Joins the network with a stand-in identity, and waits to meet a phone that holds this password's backup. */
    synchronized void restore(String rawCode, String password) throws Exception {
        if (node != null) throw new IllegalStateException("already in a network");
        Net net = Net.of(rawCode);
        if (net == null) throw new IllegalArgumentException("code");
        if (Backup.clean(password).length() < Backup.MIN_LENGTH) throw new IllegalArgumentException("short");
        Backup.Lock l = Backup.lock(password, net);
        Keys k = identity();
        saveNet(net);
        prefs.edit().putString("restore", l.save()).apply();
        attach(new Node(k, net, newStore(net)));
        node.waiting = true;
        restoring = l;
        changed();
    }

    /** Is the backup here yet? Then this phone becomes the old account again. */
    private synchronized void tryRestore() {
        Backup.Lock l = restoring;
        Node n = node;
        if (l == null || n == null) return;
        Keys k = Backup.find(n.store, l);
        if (k == null) return;
        try {
            saveIdentity(k);
            Backup.goOn(n.store, k);
            Node again = new Node(k, n.net, n.store);
            restoring = null;
            prefs.edit().remove("restore").remove("readAt").remove("seenAt").remove("once").apply();
            attach(again);
            again.allRead(System.currentTimeMillis());
            saveRead();
            changed();
        } catch (Exception e) { android.util.Log.w("Ping", "restore", e); }
    }

    synchronized void join(String rawCode, String name, String shiur) throws Exception {
        if (node != null) throw new IllegalStateException("already in a network");
        Net net = Net.of(rawCode);
        if (net == null) throw new IllegalArgumentException("code");
        Keys k = identity();
        saveNet(net);
        attach(new Node(k, net, newStore(net)));
        node.profile(name, shiur);
        changed();
    }

    /** Leaves the network and forgets everything on this phone (a new identity next time). */
    synchronized void leave() {
        stopBle();
        h.removeCallbacks(tidy);
        Alive.stopped(ctx);
        Alive.seen(ctx);
        node = null;
        try { if (log != null) log.close(); } catch (Exception ignored) { }
        log = null;
        keys = null;
        restoring = null;
        shared.forget();
        prefs.edit().remove("readAt").remove("seenAt").remove("once").remove("restore").remove("holders").remove("cal").apply();
        new PicFiles(new File(dir, "pics")).clear();
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) f.delete();
        near.clear();
        lastSync = 0;
        refused = "";
        changed();
    }

    /** The user saw a chat up to this time (kept for the unread counts, and "read" receipts for private chats). */
    void read(String chat, long upTo) throws Exception {
        if (node == null || node.waiting) return;
        node.markRead(chat, upTo);
        if (!Node.MAIN.equals(chat)) receiptsSoon(Pace.readWait(crowded()));
        Alerts.clearChat(ctx, chat);
        saveRead();
        changed();
    }

    /** A picture that opens once was opened: erase it here and remember. */
    void openedOnce(String key) throws Exception {
        if (node != null && node.openedOnce(key)) { saveRead(); rewrite(node.store); changed(); }
    }

    /** Chats with no notifications (a tag still comes through). */
    void setMuted(java.util.List<String> chats) {
        prefs.edit().putString(own("muted"), new org.json.JSONArray(chats).toString()).apply();
    }

    boolean isMuted(String chat) {
        try {
            org.json.JSONArray a = new org.json.JSONArray(prefs.getString(own("muted"), "[]"));
            for (int i = 0; i < a.length(); i++) if (chat.equals(a.optString(i))) return true;
        } catch (Exception ignored) { }
        return false;
    }

    void saveRead() throws Exception {
        JSONObject r = new JSONObject();
        for (Map.Entry<String, Long> e : node.seenAt.entrySet()) r.put(e.getKey(), e.getValue());
        prefs.edit().putString(own("seenAt"), r.toString()).putString(own("once"), new org.json.JSONArray(node.onceOpened).toString()).apply();
    }

    void setRunning(boolean on) {
        prefs.edit().putBoolean("run", on).apply();
        if (!on) Alive.stopped(ctx);
    }

    // ---------- receipts ----------
    private boolean crowded() { Ble b = ble; return b != null && b.crowded; }

    private long receiptsAt = 0;

    /** ✓✓ go out together (delivered and read), not one by one: each makes all the phones around meet again. */
    private void receiptsSoon(long wait) {
        h.post(() -> {
            long at = android.os.SystemClock.uptimeMillis() + wait;
            if (receiptsAt != 0 && receiptsAt <= at) return; // already on its way
            h.removeCallbacks(receipts);
            receiptsAt = at;
            h.postAtTime(receipts, at);
        });
    }

    private final Runnable receipts = new Runnable() {
        @Override public void run() {
            receiptsAt = 0;
            Node n = node;
            if (n == null || n.waiting) return;
            try {
                boolean sent = n.receipts() != null;
                sent |= n.readReceipts() != null;
                sent |= Reads.tell(n, System.currentTimeMillis()) > 0;
                if (sent) changed();
            } catch (Exception e) { android.util.Log.w("Ping", "receipts", e); }
        }
    };

    // ---------- Bluetooth ----------
    void startBle() {
        h.post(() -> {
            if (node == null) return;
            if (ble == null) ble = new Ble(this);
            ble.start();
        });
    }

    void stopBle() {
        h.post(() -> { if (ble != null) ble.stop(); status = "off"; changed(); });
    }

    /** Somebody looks at the app, or it is time to search again. */
    void wake() { h.post(() -> { if (ble != null) ble.wake(); }); }

    /** New envelopes from another phone: confirm private messages that reached me, and alert. */
    void arrived(List<Env> fresh, String fromUser) {
        lastNew = System.currentTimeMillis();
        boolean dmToMe = false, hearts = false, events = false;
        for (Env e : fresh) {
            if ("dm".equals(e.y) && node != null && node.id().equals(e.o)) dmToMe = true;
            hearts |= "lk".equals(e.y);
            events |= "cal".equals(e.y);
        }
        if (restoring != null) { tryRestore(); changed(); return; } // a stand-in identity: no alerts for other people's news
        if (dmToMe) receiptsSoon(Pace.deliveredWait(crowded()));
        Alerts.arrived(ctx, this, fresh);
        if (hearts) premium(false);
        if (events) Morning.check(ctx, node, prefs);
        changed();
    }

    void synced(String peerNode, String peerUser, boolean ok, String why) {
        if (ok) { lastSync = System.currentTimeMillis(); syncs++; lastPeer = peerUser; refused = ""; }
        else if (why != null && why.startsWith("refused")) refused = why;
        if (peerNode != null && !peerNode.isEmpty()) {
            JSONObject p = peer(peerNode);
            try {
                if (peerUser != null && !peerUser.isEmpty()) p.put("u", peerUser);
                if (ok) p.put("ok", System.currentTimeMillis()).put("err", ""); else p.put("err", why == null ? "" : why);
            } catch (Exception ignored) { }
        }
        if (!ok && why != null) lastError = why;
        changed();
    }

    private JSONObject peer(String node) {
        synchronized (peers) {
            JSONObject p = peers.get(node);
            if (p == null) {
                p = new JSONObject();
                try { p.put("node", node).put("u", "").put("seen", 0L).put("ok", 0L).put("err", "").put("rssi", 0); } catch (Exception ignored) { }
                peers.put(node, p);
            }
            return p;
        }
    }

    void peerSeen(String node, int rssi) {
        try { peer(node).put("seen", System.currentTimeMillis()).put("rssi", rssi); } catch (Exception ignored) { }
    }

    void peerFailed(String node, String why) {
        try { peer(node).put("err", why == null ? "" : why); } catch (Exception ignored) { }
        lastError = why == null ? "" : why;
    }

    JSONArray peersList() {
        JSONArray a = new JSONArray();
        long cut = System.currentTimeMillis() - 30 * 60_000L;
        synchronized (peers) { for (JSONObject p : peers.values()) if (p.optLong("seen") > cut || p.optLong("ok") > cut) a.put(p); }
        return a;
    }

    /** For "מצב הרשת": every phone with פינג the scan heard (any network), and those of another network (another code). */
    private final Map<String, Long> heard = new HashMap<>(), otherNet = new HashMap<>();
    long scanStarted;
    volatile boolean advBusy;
    void sawAny(String addr) { synchronized (heard) { heard.put(addr, System.currentTimeMillis()); } }
    private final Map<String, String> otherNetIds = new HashMap<>();
    void sawOtherNet(String addr, byte[] tag) {
        synchronized (otherNet) { otherNet.put(addr, System.currentTimeMillis()); otherNetIds.put(addr, netId(tag)); }
    }
    /** A short number for a network (from its tag), to compare on two phones: the same code gives the same number. */
    static String netId(byte[] tag) { return String.format(java.util.Locale.ROOT, "%04d", ((tag[0] & 0xFF) << 8 | (tag[1] & 0xFF)) % 10000); }
    private org.json.JSONArray otherIds() {
        org.json.JSONArray a = new org.json.JSONArray();
        long cut = System.currentTimeMillis() - 120_000;
        synchronized (otherNet) {
            java.util.Set<String> ids = new java.util.TreeSet<>();
            for (Map.Entry<String, Long> e : otherNet.entrySet()) if (e.getValue() > cut && otherNetIds.containsKey(e.getKey())) ids.add(otherNetIds.get(e.getKey()));
            for (String id : ids) a.put(id);
        }
        return a;
    }
    private static int recent(Map<String, Long> m) {
        long cut = System.currentTimeMillis() - 120_000;
        int n = 0;
        synchronized (m) { for (Long t : m.values()) if (t > cut) n++; }
        return n;
    }

    int nearCount() {
        long cut = System.currentTimeMillis() - 120_000;
        int n = 0;
        synchronized (near) {
            for (Iterator<Map.Entry<String, Long>> it = near.entrySet().iterator(); it.hasNext(); ) {
                if (it.next().getValue() < cut) it.remove(); else n++;
            }
        }
        return n;
    }

    // ---------- to the screens ----------
    JSONObject state() {
        JSONObject s = new JSONObject();
        try {
            s.put("trial", Trial.ON).put("shared", shared.on()).put("locked", shared.locked()).put("accounts", shared.names());
            s.put("joined", node != null).put("restoring", restoring != null).put("run", wantsRunning()).put("status", status).put("near", nearCount())
                .put("lastSync", lastSync).put("lastNew", lastNew).put("syncs", syncs).put("canAdvertise", canAdvertise)
                .put("refused", refused).put("update", updater.state()).put("peers", peersList()).put("lastError", lastError)
                .put("advBusy", advBusy).put("heard", recent(heard)).put("otherNet", recent(otherNet)).put("otherIds", otherIds()).put("scanFor", scanStarted > 0 ? System.currentTimeMillis() - scanStarted : 0L);
            s.put("closed", Alive.report(ctx));
            if (node != null) {
                s.put("me", node.id()).put("netId", netId(node.net.tag)).put("amAdmin", node.amAdmin()).put("count", node.store.count())
                    .put("banned", node.store.isBanned(node.id()));
                s.put("holders", holders());
                if (node.amAdmin()) s.put("code", Net.pretty(node.net.code));
            }
        } catch (Exception ignored) { }
        return s;
    }

    /** Tells the screen something changed (at most ~3 times a second). */
    void changed() {
        if (pendingEmit) return;
        pendingEmit = true;
        h.postDelayed(() -> {
            pendingEmit = false;
            Listener l = listener;
            if (l != null && MainActivity.visible) l.changed(state()); // a hidden screen asks for everything when it is back
            MeshService.refresh(ctx);
            if (ble != null) ble.digestMaybeChanged();
        }, 300);
    }

    JSONArray names() {
        try { return node == null ? new JSONArray() : node.view().getJSONArray("people"); } catch (Exception e) { return new JSONArray(); }
    }
}
