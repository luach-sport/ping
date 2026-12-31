package com.luachsport.ping;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * This phone's user in the network: writes new envelopes and turns the store into what the screens show.
 * Chats: "main" (the whole yeshiva – type post), a person's id (type dm), "g:" + group id (type gm).
 * Plain Java, no Android (tested on a PC).
 */
final class Node {
    static final int MAX_TEXT = 50_000, MAX_IMAGE_B64 = 110_000, MAX_PHOTO_B64 = 40_000;
    /** A voice message (up to a minute) or a GIF: a bit more than a picture, still one envelope. */
    static final int MAX_MEDIA_B64 = 150_000;
    /** A document: 100KB. */
    static final int MAX_FILE_B64 = 136_600;
    /** Pictures that open once that I already opened (their content is gone from this phone). */
    final Set<String> onceOpened = new HashSet<>();
    static final long STATUS_LIFE = 24L * 3600 * 1000;
    /** This long before it ends, a status also shows in the "סטטוס" group (not sooner: there are no hearts there). */
    static final long TO_GROUP = 5 * 60_000L;
    static final String MAIN = "main";

    final Keys keys;
    final Net net;
    final Store store;
    /** chat → the time of the newest message the user has seen there (kept by Mesh in the phone's settings). */
    /** Read up to this sender time (versions up to 1.6). Used only for chats not opened since. */
    final Map<String, Long> readAt = new HashMap<>();
    /** Read up to this arrival time on this phone: a message that comes late is still new. */
    final Map<String, Long> seenAt = new HashMap<>();
    /** While a phone waits for its backup it has a stand-in identity, which must not write anything. */
    volatile boolean waiting;
    /** Only on the admin's phone: the hearts he counts. */
    Premium premium;
    private final Map<String, JSONObject> seen = new HashMap<>();
    private final Set<String> undecodable = new HashSet<>();
    private Groups groups;
    private Map<String, String> lastEdits = new HashMap<>();
    private Set<String> atMe = new HashSet<>();
    private int groupsAt = -1;

    Node(Keys keys, Net net, Store store) {
        this.keys = keys;
        this.net = net;
        this.store = store;
    }

    String id() { return keys.id; }

    boolean amAdmin() { return keys.id.equals(store.adminId()) || (store.adminId() == null && net.isAdminKey(keys.pubDer)); }

    // =====================================================================================================
    // writing
    // =====================================================================================================
    synchronized Env write(String type, String to, byte[] bodyKey, JSONObject content) {
        if (store.isBanned(keys.id)) throw new IllegalStateException("blocked");
        if (waiting) throw new IllegalStateException("restoring");
        Env e = Env.make(keys, net, store.max(keys.id) + 1, System.currentTimeMillis(), type, to, bodyKey, content);
        if (store.add(e, false) != Store.OK) throw new IllegalStateException("too big");
        return e;
    }

    Env open(String netName) throws Exception {
        if (!net.isAdminKey(keys.pubDer)) throw new IllegalStateException("not admin");
        return write("gen", "", net.key, new JSONObject().put("n", clip(netName, 60)));
    }

    /** Name, shiur, "about" line and a small photo (null photo = keep the one I had, "" = remove it). */
    Env profile(String name, String shiur, String about, String photo) throws Exception {
        JSONObject c = new JSONObject().put("n", clip(name, 40)).put("c", clip(shiur, 40)).put("ab", clip(about, 140));
        if (photo == null) photo = myPhoto();
        if (photo != null && !photo.isEmpty()) {
            if (photo.length() > MAX_PHOTO_B64) throw new IllegalStateException("photo too big");
            c.put("i", photo);
        }
        return write("prof", "", net.key, c);
    }

    Env profile(String name, String shiur) throws Exception { return profile(name, shiur, "", ""); }

    /** A backup of this phone's identity, locked with the user's password (Backup). */
    Env backup(Backup.Lock l) throws Exception { return write("bk", "", net.key, Backup.content(keys, l)); }

    /** When I last saved a backup (0 = never). */
    synchronized long backupAt() {
        long t = 0;
        for (Env e : store.all()) if ("bk".equals(e.y) && e.a.equals(keys.id)) t = Math.max(t, e.t);
        return t;
    }

    /** The number of my last backup in my chain (0 = none): a phone that has my chain up to it, has the backup. */
    synchronized int backupSeq() {
        int s = 0;
        for (Env e : store.all()) if ("bk".equals(e.y) && e.a.equals(keys.id)) s = Math.max(s, e.s);
        return s;
    }

    /** After a restore: everything that was already there counts as read. */
    synchronized void allRead(long now) throws Exception {
        org.json.JSONArray cs = view().getJSONArray("chats");
        for (int i = 0; i < cs.length(); i++) markRead(cs.getJSONObject(i).getString("id"), now);
    }

    /** A person's profile photo (Base64 JPEG), or null. */
    synchronized String photoOf(String user) {
        Env last = null;
        for (Env e : store.all()) if ("prof".equals(e.y) && e.a.equals(user)) last = e;
        if (last == null) return null;
        JSONObject c = decode(last);
        return c != null && c.optBoolean("img") ? image(last.key()) : null;
    }

    private String myPhoto() {
        Env last = null;
        for (Env e : store.all()) if ("prof".equals(e.y) && e.a.equals(keys.id)) last = e;
        return last == null ? null : image(last.key());
    }

    /** A message in a chat: "main", a person's id, or "g:<group>". quote = the message it answers; mentions = tagged user ids. */
    Env send(String chat, String text, String img, String quote, List<String> mentions) throws Exception {
        checkCanSend(chat);
        JSONObject c = content(text, img, MAX_IMAGE_B64);
        if (quote != null && !quote.isEmpty()) c.put("q", quote);
        if (mentions != null && !mentions.isEmpty()) c.put("mn", new JSONArray(mentions));
        return writeInChat(chat, "post", "dm", "gm", c);
    }

    Env send(String chat, String text, String img, String quote) throws Exception { return send(chat, text, img, quote, null); }

    /** A message moved on from another chat: marked "הועברה". */
    Env forward(String chat, String text, String img) throws Exception {
        checkCanSend(chat);
        return writeInChat(chat, "post", "dm", "gm", content(text, img, MAX_IMAGE_B64).put("fw", true));
    }

    /** A sticker from the pack inside the app: only its name goes over Bluetooth. */
    Env sticker(String chat, String id) throws Exception {
        if (id == null || !id.matches("[a-z0-9-]{1,24}")) throw new IllegalStateException("bad sticker");
        checkCanSend(chat);
        return writeInChat(chat, "post", "dm", "gm", new JSONObject().put("x", "").put("sk", id));
    }

    /** A voice message: AAC (m4a) in Base64, up to a minute. */
    Env voice(String chat, String audio, int seconds) throws Exception { return voice(chat, audio, seconds, "", ""); }

    /** wave = how loud it is along the way (one digit 0-9 for each bar); name = the name of a sound file ("" = recorded here). */
    Env voice(String chat, String audio, int seconds, String wave, String name) throws Exception {
        checkCanSend(chat);
        return writeInChat(chat, "post", "dm", "gm", sound(audio, seconds, wave, name));
    }

    private static JSONObject sound(String audio, int seconds, String wave, String name) throws Exception {
        if (audio == null || audio.isEmpty() || audio.length() > MAX_MEDIA_B64) throw new IllegalStateException("voice too big");
        JSONObject c = new JSONObject().put("x", "").put("i", audio).put("vo", Math.max(1, Math.min(seconds, 60)));
        if (wave(wave).length() > 0) c.put("wv", wave);
        if (name != null && !clip(name, 80).isEmpty()) c.put("nm", clip(name, 80));
        return c;
    }

    private static String wave(String w) { return w != null && w.matches("[0-9]{8,64}") ? w : ""; }

    /** A small document (PDF, Word…), as it is. Only in a chat. */
    Env file(String chat, String data, String name, String text) throws Exception {
        if (data == null || data.isEmpty() || data.length() > MAX_FILE_B64) throw new IllegalStateException("file too big");
        String n = clip(name, 80).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_");
        if (n.isEmpty() || n.toLowerCase(java.util.Locale.ROOT).endsWith(".apk")) throw new IllegalStateException("bad file");
        checkCanSend(chat);
        String x = whole(text);
        return writeInChat(chat, "post", "dm", "gm", new JSONObject().put("x", x.isEmpty() ? "📄 " + n : x).put("i", data).put("fn", n).put("fs", data.length() / 4 * 3));
    }

    /** A moving GIF, as it is (small ones only). */
    Env gif(String chat, String gif, String caption) throws Exception {
        if (gif == null || gif.isEmpty() || gif.length() > MAX_MEDIA_B64) throw new IllegalStateException("gif too big");
        checkCanSend(chat);
        return writeInChat(chat, "post", "dm", "gm", new JSONObject().put("x", whole(caption)).put("i", gif).put("gif", true));
    }

    /** A picture that opens once (for each one who gets it). */
    Env once(String chat, String img) throws Exception {
        if (img == null || img.isEmpty() || img.length() > MAX_IMAGE_B64) throw new IllegalStateException("bad picture");
        checkCanSend(chat);
        return writeInChat(chat, "post", "dm", "gm", new JSONObject().put("x", "").put("i", img).put("once", true));
    }

    /**
     * I opened a picture that opens once: it shows "נפתחה" and doesn't open again. A private one is erased from this
     * phone; one of a group stays locked in the file, because others may still get it from this phone.
     */
    synchronized boolean openedOnce(String key) {
        Env e = byKey(key);
        JSONObject c = e == null ? null : decode(e);
        if (e == null || e.a.equals(keys.id) || !("dm".equals(e.y) || "gm".equals(e.y) || "post".equals(e.y)) || (c != null && !c.optBoolean("once")) || (c == null && !e.cut)) return false;
        onceOpened.add(key);
        if ("dm".equals(e.y)) store.erase(key);
        return true;
    }

    /** Pins a message on top of its chat ("" = unpin): the admins in a group or in the yeshiva's chat, both people in a private one. */
    Env pin(String chat, String key) throws Exception {
        if (!mayPin(keys.id, chat)) throw new IllegalStateException("not allowed");
        if (key != null && !key.isEmpty()) {
            Env t = byKey(key);
            if (t == null || !chat.equals(chatOf(t))) throw new IllegalStateException("not in this chat");
        }
        return writeInChat(chat, "pin", "pin", "pin", new JSONObject().put("r", key == null ? "" : key));
    }

    private boolean mayPin(String who, String chat) {
        if (MAIN.equals(chat)) return who.equals(store.adminId());
        if (chat.startsWith("g:")) { Group g = groups().get(chat.substring(2)); return g != null && g.admins.contains(who); }
        return true; // a private chat: either of the two (only they can open it)
    }

    /** What a message without text is, for the chats list and notifications ("" = a plain picture or text). */
    static String kindOf(JSONObject c) {
        if (c == null) return "";
        if (c.has("sk")) return "🐧 מדבקה";
        if (c.optInt("vo") > 0) return (c.has("nm") ? "🎵 " + clip(c.optString("nm"), 40) : "🎤 הודעה קולית") + " (" + c.optInt("vo") + " שניות)";
        if (c.optBoolean("once")) return "📷 תמונה חד-פעמית";
        if (c.optBoolean("gif")) return "GIF";
        return "";
    }

    /** The chat of any envelope written into one (by its "o"): pins and the like. */
    private String chatByTo(Env e) {
        if (e.o == null || e.o.isEmpty()) return MAIN;
        if (e.o.startsWith("g") && e.o.indexOf(':') > 0) return "g:" + e.o.substring(1, e.o.indexOf(':'));
        return e.a.equals(keys.id) ? e.o : keys.id.equals(e.o) ? e.a : null;
    }

    /** Writes into a chat with the chat's own lock: everyone, the two people, or the group's current key. */
    private Env writeInChat(String chat, String mainType, String dmType, String gmType, JSONObject c) throws Exception {
        if (MAIN.equals(chat)) return write(mainType, "", net.key, c);
        if (chat.startsWith("g:")) {
            String g = chat.substring(2);
            Group gr = groups().get(g);
            if (gr == null || !gr.members.contains(keys.id) || gr.myKey == null) throw new IllegalStateException("not in group");
            return write(gmType, "g" + g + ":" + gr.version, gr.myKey, c);
        }
        byte[] pub = store.pubOf(chat);
        if (pub == null) throw new IllegalStateException("unknown person");
        return write(dmType, chat, keys.dmKey(pub, net.key), c);
    }

    /** Changes the text of my own message (everyone in that chat sees "נערך"). */
    Env edit(String key, String text) throws Exception {
        Env target = byKey(key);
        if (target == null || !target.a.equals(keys.id)) throw new IllegalStateException("not my message");
        String chat = chatOf(target);
        if (chat == null) throw new IllegalStateException("not a chat message");
        String x = whole(text);
        if (x.isEmpty()) throw new IllegalStateException("empty");
        return writeInChat(chat, "ed", "ed", "ed", new JSONObject().put("r", key).put("x", x));
    }

    Env post(String text, String img) throws Exception { return send(MAIN, text, img, null); }

    Env dm(String to, String text, String img) throws Exception { return send(to, text, img, null); }

    /** A status for 24 hours: text on a coloured background, or a picture with a caption. */
    /** A reaction (an emoji) to a message in a chat, like in WhatsApp; "" takes mine away. Each person has one per message. */
    Env react(String key, String emoji) throws Exception {
        Env target = byKey(key);
        String chat = target == null ? null : chatOf(target);
        if (chat == null) throw new IllegalStateException("not a chat message");
        String em = emoji == null ? "" : emoji.trim();
        if (em.length() > 16) throw new IllegalStateException("not one emoji");
        return writeInChat(chat, "rx", "rx", "rx", new JSONObject().put("r", key).put("e", em));
    }

    Env status(String text, String img, int bg) throws Exception { return status(text, img, bg, null); }

    /** style: how the text looks (Style); null = the usual. */
    Env status(String text, String img, int bg, JSONObject style) throws Exception {
        JSONObject c = content(text, img, MAX_IMAGE_B64).put("bg", bg), s = Style.clean(style);
        if (s != null) c.put("sty", s);
        return write("st", "", net.key, c);
    }

    /** A status that plays: a sound of up to a minute. */
    Env soundStatus(String text, String audio, int seconds, String wave, String name, int bg) throws Exception {
        String x = whole(text);
        return write("st", "", net.key, sound(audio, seconds, wave, name).put("x", x.isEmpty() ? "🎵 " + (clip(name, 80).isEmpty() ? "הקלטה" : clip(name, 80)) : x).put("bg", bg));
    }

    // ---------- "missing for a minyan" and the admin's board ----------
    static final long MINYAN_SHOWN_AFTER = 90 * 60_000L;

    /** Asks the yeshiva to come: which prayer, where, when (ms), how many are missing, and a short note. */
    Env minyan(String tefila, String place, long when, int need, String note) throws Exception {
        if (need < 1 || need > 10) throw new IllegalStateException("need 1-10");
        if (clip(place, 60).isEmpty()) throw new IllegalStateException("place");
        return write("mny", "", net.key, new JSONObject().put("tf", clip(tefila, 30)).put("pl", clip(place, 60)).put("w", when)
            .put("need", need).put("x", clip(note, 200)));
    }

    /** "I'm coming" (on) or "not coming after all" (off). */
    Env joinMinyan(String key, boolean on) throws Exception {
        Env m = byKey(key);
        if (m == null || !"mny".equals(m.y)) throw new IllegalStateException("no such minyan");
        return write("mnj", "", net.key, new JSONObject().put("r", key).put("on", on));
    }

    /** The admin's board: sections of a title and text (times of the day, the schedule, announcements). The newest wins. */
    Env board(JSONArray sections) throws Exception {
        if (!amAdmin()) throw new IllegalStateException("not admin");
        JSONArray s = new JSONArray();
        for (int i = 0; sections != null && i < sections.length() && i < 12; i++) {
            JSONObject in = sections.optJSONObject(i);
            if (in == null) continue;
            String ti = clip(in.optString("ti"), 60), x = clip(in.optString("x"), 1500);
            if (ti.isEmpty() && x.isEmpty()) continue;
            s.put(new JSONObject().put("ti", ti).put("x", x));
        }
        return write("brd", "", net.key, new JSONObject().put("s", s));
    }

    /** The board (newest from the admin) and the minyans still worth showing, soonest first. */
    private JSONObject boardAndMinyans(Set<String> deleted, long now) throws Exception {
        String admin = store.adminId();
        Env board = null;
        Map<String, Map<String, Boolean>> coming = new HashMap<>();
        List<Env> minyans = new ArrayList<>();
        for (Env e : store.all()) {
            if ("brd".equals(e.y) && e.a.equals(admin) && (board == null || e.t >= board.t)) board = e;
            else if ("mny".equals(e.y) && !deleted.contains(e.key()) && !store.isBanned(e.a)) minyans.add(e);
            else if ("mnj".equals(e.y) && !store.isBanned(e.a)) {
                JSONObject c = decode(e);
                if (c == null) continue;
                Map<String, Boolean> m = coming.get(c.optString("r"));
                if (m == null) { m = new java.util.LinkedHashMap<>(); coming.put(c.optString("r"), m); }
                m.put(e.a, c.optBoolean("on"));
            }
        }
        JSONArray ms = new JSONArray();
        for (Env e : minyans) {
            JSONObject c = decode(e);
            if (c == null || c.optLong("w") < now - MINYAN_SHOWN_AFTER) continue;
            JSONArray joined = new JSONArray();
            Map<String, Boolean> m = coming.get(e.key());
            boolean meIn = false;
            if (m != null) for (Map.Entry<String, Boolean> j : m.entrySet()) if (j.getValue()) { joined.put(j.getKey()); if (j.getKey().equals(keys.id)) meIn = true; }
            int need = c.optInt("need");
            ms.put(new JSONObject().put("k", e.key()).put("a", e.a).put("t", e.t).put("tf", c.optString("tf")).put("pl", c.optString("pl"))
                .put("w", c.optLong("w")).put("need", need).put("x", c.optString("x")).put("joined", joined).put("in", meIn)
                .put("left", Math.max(0, need - joined.length())).put("mine", e.a.equals(keys.id)));
        }
        JSONObject out = new JSONObject().put("minyans", ms);
        if (board != null) { JSONObject c = decode(board); if (c != null) out.put("board", new JSONObject().put("s", c.optJSONArray("s")).put("t", board.t)); }
        return out;
    }

    /** Deletes my own message (any kind), or – the admin – anything in the main chat and any status. */
    Env delete(String key) throws Exception {
        Env target = byKey(key);
        if (target == null) throw new IllegalStateException("no such message");
        boolean mine = target.a.equals(keys.id);
        boolean adminCan = amAdmin() && ("post".equals(target.y) || "st".equals(target.y) || "cal".equals(target.y));
        if (!mine && !adminCan) throw new IllegalStateException("not allowed");
        return write("del", "", net.key, new JSONObject().put("r", key));
    }

    Env ban(String user, boolean on) throws Exception {
        if (!amAdmin()) throw new IllegalStateException("not admin");
        return write(on ? "ban" : "unban", "", net.key, new JSONObject().put("u", user));
    }

    /** Deletes a person from the network, with their messages and chats on every phone. There is no way back. */
    Env wipe(String user) throws Exception {
        if (!amAdmin()) throw new IllegalStateException("not admin");
        if (user == null || user.isEmpty() || user.equals(keys.id)) throw new IllegalStateException("not this one");
        return write("ban", "", net.key, new JSONObject().put("u", user).put("del", true));
    }

    /** A red heart on a status (on = false takes it back). Everyone can count them; its owner sees who. */
    Env like(String statusKey, boolean on) throws Exception {
        Env st = byKey(statusKey);
        if (st == null || !"st".equals(st.y) || System.currentTimeMillis() - st.t > STATUS_LIFE) throw new IllegalStateException("no status");
        return write("lk", "", net.key, new JSONObject().put("r", statusKey).put("on", on));
    }

    /** A poll: a question and 2-10 answers; multi = more than one answer may be chosen. */
    Env poll(String chat, String question, List<String> options, boolean multi) throws Exception {
        JSONArray po = new JSONArray();
        for (String o : options) { String x = clip(o, 80); if (!x.isEmpty()) po.put(x); }
        if (po.length() < 2 || po.length() > 10) throw new IllegalStateException("2-10 options");
        String q = clip(question, 300);
        if (q.isEmpty()) throw new IllegalStateException("empty");
        StringBuilder x = new StringBuilder("📊 ").append(q); // what phones with version 1.6 show
        for (int i = 0; i < po.length(); i++) x.append("\n").append(i + 1).append(". ").append(po.getString(i));
        JSONObject c = content(x.toString(), null, 0).put("pq", q).put("po", po).put("pm", multi);
        checkCanSend(chat);
        return writeInChat(chat, "post", "dm", "gm", c);
    }

    /** My answers to a poll. Once: a vote is final, so nobody sees the results and then changes it. */
    Env vote(String pollKey, List<Integer> choices) throws Exception {
        Env p = byKey(pollKey);
        JSONObject pc = p == null ? null : decode(p);
        String chat = p == null ? null : chatOf(p);
        if (pc == null || chat == null || !pc.has("po")) throw new IllegalStateException("no poll");
        JSONArray c = new JSONArray();
        int n = pc.getJSONArray("po").length();
        for (Integer i : choices) if (i != null && i >= 0 && i < n) c.put(i.intValue());
        if (c.length() == 0) throw new IllegalStateException("empty");
        if (c.length() > 1 && !pc.optBoolean("pm")) throw new IllegalStateException("one answer");
        for (Env e : store.all()) {
            if (!"vt".equals(e.y) || !e.a.equals(keys.id)) continue;
            JSONObject v = decode(e);
            if (v != null && pollKey.equals(v.optString("r")) && v.optJSONArray("c") != null && v.optJSONArray("c").length() > 0) throw new IllegalStateException("voted");
        }
        return writeInChat(chat, "vt", "vt", "vt", new JSONObject().put("r", pollKey).put("c", c));
    }

    /** In a group where only the admins write, the others can't send (they can still react, vote and read). */
    private void checkCanSend(String chat) {
        if (chat == null) return;
        Map<String, String> frozen = Frozen.of(this);
        if (frozen.containsKey(keys.id) || frozen.containsKey(chat)) throw new IllegalStateException("frozen");
        if (!chat.startsWith("g:")) return;
        Group gr = groups().get(chat.substring(2));
        if (gr != null && gr.onlyAdmins && !gr.admins.contains(keys.id)) throw new IllegalStateException("only admins");
    }

    // ---------- groups ----------
    /** The group's picture (only its admins). "" = no picture. */
    Env groupPhoto(String g, String photo) throws Exception {
        Group gr = groups().get(g);
        if (gr == null || !gr.admins.contains(keys.id)) throw new IllegalStateException("not group admin");
        if (photo != null && photo.length() > MAX_PHOTO_B64) throw new IllegalStateException("photo too big");
        JSONObject c = new JSONObject().put("g", g);
        if (photo != null && !photo.isEmpty()) c.put("i", photo);
        return write("gph", "", net.key, c);
    }

    /** Who may write in the group: everyone, or only its admins. */
    Env groupRules(String g, boolean onlyAdmins) throws Exception {
        Group gr = groups().get(g);
        if (gr == null || !gr.admins.contains(keys.id)) throw new IllegalStateException("not group admin");
        if (gr.myKey == null) throw new IllegalStateException("no key");
        return writeGroup(g, gr.name, gr.members, gr.admins, gr.version + 1, gr.myKey, onlyAdmins);
    }

    /** A new group: I am its admin; every member gets the group's key, locked with the key we two share. */
    Env createGroup(String name, List<String> members) throws Exception {
        String g = U.hex(U.rnd(8), 8);
        Set<String> m = new java.util.LinkedHashSet<>(members);
        m.add(keys.id);
        Set<String> ad = new HashSet<>();
        ad.add(keys.id);
        return writeGroup(g, clip(name, 50), m, ad, 1, U.rnd(32), false);
    }

    /** Changes a group (only its admins): name, members (adding keeps the key, removing makes a new one), admins. */
    Env editGroup(String g, String name, List<String> members, List<String> admins) throws Exception {
        Group gr = groups().get(g);
        if (gr == null || !gr.admins.contains(keys.id)) throw new IllegalStateException("not group admin");
        Set<String> m = new java.util.LinkedHashSet<>(members == null ? gr.members : members);
        m.add(keys.id);
        Set<String> ad = new HashSet<>(admins == null ? gr.admins : admins);
        ad.retainAll(m);
        if (ad.isEmpty()) ad.add(keys.id);
        boolean removed = gr.someoneLeft;
        for (String old : gr.members) if (!m.contains(old)) removed = true;
        byte[] key = removed || gr.myKey == null ? U.rnd(32) : gr.myKey;
        return writeGroup(g, name == null ? gr.name : clip(name, 50), m, ad, gr.version + 1, key, gr.onlyAdmins);
    }

    private Env writeGroup(String g, String name, Set<String> members, Set<String> admins, int version, byte[] gkey, boolean onlyAdmins) throws Exception {
        JSONObject wrapped = new JSONObject();
        for (String id : members) {
            byte[] pub = id.equals(keys.id) ? keys.pubDer : store.pubOf(id);
            if (pub == null) continue;
            wrapped.put(id, U.b64(U.seal(keys.dmKey(pub, net.key), gkey)));
        }
        JSONObject c = new JSONObject().put("g", g).put("n", name).put("v", version)
            .put("m", new JSONArray(members)).put("ad", new JSONArray(admins)).put("k", wrapped);
        if (onlyAdmins) c.put("w", "ad");
        return write("grp", "", net.key, c);
    }

    /** Leaving a group (members see "left"); the admins make a new key the next time they change it. */
    Env leaveGroup(String g) throws Exception {
        Group gr = groups().get(g);
        if (gr == null || !gr.members.contains(keys.id)) throw new IllegalStateException("not in group");
        if (gr.admins.contains(keys.id) && gr.admins.size() == 1 && gr.members.size() > 1) {
            List<String> m = new ArrayList<>(gr.members);
            m.remove(keys.id);
            List<String> ad = new ArrayList<>();
            ad.add(m.get(0));
            editGroup(g, null, new ArrayList<>(gr.members), ad); // hand the group over first
        }
        return write("gl", "", net.key, new JSONObject().put("g", g));
    }

    // ---------- who watched my status ----------
    /**
     * I watched these statuses: tell each one's author (only him – locked with the key we two share), once per status.
     * Returns how many "sv" envelopes were written.
     */
    synchronized int statusViewed(List<String> statusKeys) throws Exception {
        Set<String> told = new HashSet<>();
        for (Env e : store.all()) {
            if (!"sv".equals(e.y) || !e.a.equals(keys.id)) continue;
            JSONObject c = decode(e);
            JSONArray r = c == null ? null : c.optJSONArray("r");
            for (int i = 0; r != null && i < r.length(); i++) told.add(r.optString(i));
        }
        Map<String, JSONArray> byAuthor = new HashMap<>();
        for (String k : statusKeys) {
            Env st = byKey(k);
            if (st == null || !"st".equals(st.y) || st.a.equals(keys.id) || told.contains(k)) continue;
            JSONArray a = byAuthor.get(st.a);
            if (a == null) { a = new JSONArray(); byAuthor.put(st.a, a); }
            a.put(k);
        }
        int n = 0;
        for (Map.Entry<String, JSONArray> b : byAuthor.entrySet()) {
            byte[] pub = store.pubOf(b.getKey());
            if (pub == null) continue;
            write("sv", b.getKey(), keys.dmKey(pub, net.key), new JSONObject().put("r", b.getValue()));
            n++;
        }
        return n;
    }

    // ---------- receipts ----------
    /** One "rc" that says which private messages reached me (✓✓). Null when nothing is new. */
    synchronized Env receipts() throws Exception {
        Set<String> acked = myReceipts("rc");
        List<String> todo = new ArrayList<>();
        for (Env e : store.all()) if ("dm".equals(e.y) && keys.id.equals(e.o) && !acked.contains(e.key())) todo.add(e.key());
        return todo.isEmpty() ? null : write("rc", "", net.key, new JSONObject().put("r", last(todo, 200)));
    }

    /** The user opened a chat and saw it up to this time. */
    synchronized void markRead(String chat, long upTo) {
        Long had = seenAt.get(chat);
        if (had == null || upTo > had) seenAt.put(chat, upTo);
    }

    /** When it got to this phone (old lines without it: when it was written). */
    static long arrived(Env e) { return e.r > 0 ? e.r : e.t; }

    /** Its place in a chat: when it was written, but never later than when it got here (a phone with a clock in the future). */
    static long place(Env e) { return e.r > 0 ? Math.min(e.t, e.r) : e.t; }

    /** Not seen yet in this chat: it got here after the user last looked. */
    boolean isNew(Env e, String chat) {
        Long s = seenAt.get(chat);
        if (s != null) return arrived(e) > s;
        Long old = readAt.get(chat);
        return old == null || e.t > old;
    }

    /** One "rd" that tells the others which of their private messages I read (blue ✓✓). Null when nothing is new. */
    synchronized Env readReceipts() throws Exception {
        Set<String> done = myReceipts("rd");
        List<String> todo = new ArrayList<>();
        for (Env e : store.all()) {
            if (!"dm".equals(e.y) || !keys.id.equals(e.o) || done.contains(e.key())) continue;
            if ((seenAt.containsKey(e.a) || readAt.containsKey(e.a)) && !isNew(e, e.a)) todo.add(e.key());
        }
        return todo.isEmpty() ? null : write("rd", "", net.key, new JSONObject().put("r", last(todo, 200)));
    }

    private Set<String> myReceipts(String type) {
        Set<String> s = new HashSet<>();
        for (Env e : store.all()) {
            if (!type.equals(e.y) || !e.a.equals(keys.id)) continue;
            JSONObject c = decode(e);
            JSONArray r = c == null ? null : c.optJSONArray("r");
            for (int i = 0; r != null && i < r.length(); i++) s.add(r.optString(i));
        }
        return s;
    }

    private static JSONArray last(List<String> l, int n) {
        JSONArray r = new JSONArray();
        for (int i = Math.max(0, l.size() - n); i < l.size(); i++) r.put(l.get(i));
        return r;
    }

    private static JSONObject content(String text, String img, int maxImg) throws Exception {
        String x = whole(text);
        if (img != null && !img.isEmpty() && img.length() > maxImg) throw new IllegalStateException("image too big");
        if (x.isEmpty() && (img == null || img.isEmpty())) throw new IllegalStateException("empty");
        JSONObject c = new JSONObject().put("x", x);
        if (img != null && !img.isEmpty()) c.put("i", img);
        return c;
    }

    /** The whole text, or a clear "too long": never a silent cut. */
    static String whole(String s) {
        String x = s == null ? "" : s.trim();
        if (x.length() > MAX_TEXT) throw new IllegalStateException("text too long");
        return x;
    }

    static String clip(String s, int n) {
        s = s == null ? "" : s.trim();
        return s.length() > n ? s.substring(0, n) : s;
    }

    // =====================================================================================================
    // groups, rebuilt from the "grp" and "gl" envelopes whenever the store grew
    // =====================================================================================================
    static final class Group {
        String id, name = "", by = "";
        int version;
        long created, changed;
        Set<String> members = new java.util.LinkedHashSet<>(), admins = new HashSet<>(), left = new HashSet<>();
        boolean someoneLeft, onlyAdmins;
        long onlySince;
        String ph = "";
        byte[] myKey;
        final Map<Integer, byte[]> keysByVersion = new HashMap<>();
    }

    private static final class Groups extends HashMap<String, Group> { }

    synchronized Map<String, Group> groups() {
        if (groups != null && groupsAt == store.rev()) return groups;
        Groups gs = new Groups();
        List<Env> photos = new ArrayList<>();
        for (Env e : store.all()) {
            if (!"grp".equals(e.y) && !"gl".equals(e.y) && !"gph".equals(e.y)) continue;
            JSONObject c = e.content(net.key);
            if (c == null) continue;
            String g = c.optString("g");
            Group gr = gs.get(g);
            if ("gph".equals(e.y)) { photos.add(e); continue; } // after all the groups: it may come before its group

            if ("gl".equals(e.y)) {
                if (gr != null && gr.members.remove(e.a)) { gr.admins.remove(e.a); gr.left.add(e.a); gr.someoneLeft = true; gr.changed = Math.max(gr.changed, e.t); }
                continue;
            }
            int v = c.optInt("v");
            if (gr == null) {
                if (v != 1) continue;
                gr = new Group();
                gr.id = g;
                gr.by = e.a;
                gr.created = e.t;
                gs.put(g, gr);
            } else if (!gr.admins.contains(e.a) || v <= gr.version) continue;
            gr.version = v;
            gr.name = c.optString("n");
            gr.changed = Math.max(gr.changed, e.t);
            gr.members = toSet(c.optJSONArray("m"));
            gr.admins = toSet(c.optJSONArray("ad"));
            gr.left.removeAll(gr.members);
            gr.someoneLeft = false;
            boolean only = "ad".equals(c.optString("w"));
            if (only && !gr.onlyAdmins) gr.onlySince = e.t;
            gr.onlyAdmins = only;
            JSONObject k = c.optJSONObject("k");
            String mine = k == null ? null : k.optString(keys.id, null);
            if (mine != null) {
                byte[] pub = U.unb64(e.k);
                byte[] key = U.open(keys.dmKey(pub, net.key), U.unb64(mine));
                if (key != null) { gr.keysByVersion.put(v, key); gr.myKey = key; }
            } else gr.myKey = null;
        }
        Map<String, Long> photoAt = new HashMap<>(); // the newest picture of each group, from any of its admins
        for (Env e : photos) {
            JSONObject c = e.content(net.key);
            Group gr = c == null ? null : gs.get(c.optString("g"));
            if (gr == null || !gr.admins.contains(e.a)) continue;
            Long at = photoAt.get(gr.id);
            if (at != null && at > e.t) continue;
            photoAt.put(gr.id, e.t);
            gr.ph = c.optBoolean("img") ? e.key() : "";
        }
        groups = gs;
        groupsAt = store.rev();
        return gs;
    }

    private static Set<String> toSet(JSONArray a) {
        Set<String> s = new java.util.LinkedHashSet<>();
        for (int i = 0; a != null && i < a.length(); i++) s.add(a.optString(i));
        return s;
    }

    /** "g<id>:<version>" → [id, version] */
    private static String[] groupOf(Env e) {
        if (e.o == null || !e.o.startsWith("g")) return null;
        int c = e.o.indexOf(':');
        return c < 0 ? null : new String[] { e.o.substring(1, c), e.o.substring(c + 1) };
    }

    // =====================================================================================================
    // reading
    // =====================================================================================================
    Env byKey(String key) {
        int c = key == null ? -1 : key.lastIndexOf(':');
        if (c < 0) return null;
        try { return store.get(key.substring(0, c), Integer.parseInt(key.substring(c + 1))); } catch (Exception e) { return null; }
    }

    /** A message from a non-admin, written after the group became "only admins write" (a changed app could still send it). */
    private boolean silenced(Env e) {
        if (!"gm".equals(e.y)) return false;
        String[] g = groupOf(e);
        Group gr = g == null ? null : groups().get(g[0]);
        return gr != null && gr.onlyAdmins && !gr.admins.contains(e.a) && e.t > gr.onlySince;
    }

    /** Messages to a group have o = "g<group>:<version>" (user ids are hex, they never start with "g"). */
    private static boolean toGroup(Env e) { return e.o != null && e.o.startsWith("g") && e.o.indexOf(':') > 0; }

    /** The key an envelope should open with: by whom it is for – everyone (o empty), a person, or a group. */
    private byte[] likelyKey(Env e) {
        if (e.o == null || e.o.isEmpty()) return net.key;
        if (toGroup(e)) {
            String[] g = groupOf(e);
            Group gr = g == null ? null : groups().get(g[0]);
            try { return gr == null ? null : gr.keysByVersion.get(Integer.parseInt(g[1])); } catch (Exception x) { return null; }
        }
        String other = e.a.equals(keys.id) ? e.o : keys.id.equals(e.o) ? e.a : null;
        byte[] pub = other == null ? null : store.pubOf(other);
        return pub == null ? null : keys.dmKey(pub, net.key);
    }

    /** The key that really opens it (null = not for me); for group messages every key of the group is tried. */
    byte[] keyOf(Env e) {
        byte[] exact = likelyKey(e);
        if (!toGroup(e) || (exact != null && e.content(exact) != null)) return exact;
        String[] g = groupOf(e);
        Group gr = g == null ? null : groups().get(g[0]);
        if (gr == null) return null;
        for (byte[] k : gr.keysByVersion.values()) if (e.content(k) != null) return k;
        return null;
    }

    /** The content without its picture (null: deleted, or this phone has no key for it), remembered after the first time. */
    synchronized JSONObject decode(Env e) {
        if (e.cut) return null;
        String k = e.key();
        JSONObject c = seen.get(k);
        if (c != null || undecodable.contains(k)) return c;
        c = e.content(keyOf(e));
        if (c == null) {
            if (!toGroup(e)) undecodable.add(k); // a group key may still arrive
            return null;
        }
        seen.put(k, c);
        return c;
    }

    /**
     * Really deletes what is old (Keep), and the edits of messages that were deleted (an edit holds the text again).
     * Returns whether anything went away.
     */
    synchronized boolean tidy(long now) {
        boolean any = store.tidy(now) > 0;
        for (Env e : store.all()) {
            if (!"ed".equals(e.y)) continue;
            JSONObject c = decode(e);
            Env target = c == null ? null : byKey(c.optString("r"));
            if (target != null && target.cut) { store.drop(e); any = true; }
        }
        Set<String> here = new HashSet<>();
        for (Env e : store.all()) if (!e.cut) here.add(e.key());
        seen.keySet().retainAll(here);
        undecodable.retainAll(here);
        return any;
    }

    /** The picture of a message, status or profile (Base64 JPEG), read only when a screen shows it. */
    String image(String key) {
        Env e = byKey(key);
        return e == null || onceOpened.contains(key) ? null : e.picture(keyOf(e));
    }

    /** Which chat an envelope belongs to, from my point of view (null = not a chat message, or not for me). */
    String chatOf(Env e) {
        switch (e.y) {
            case "post": return MAIN;
            case "dm": return e.a.equals(keys.id) ? e.o : keys.id.equals(e.o) ? e.a : null;
            case "gm": { String[] g = groupOf(e); return g == null ? null : "g:" + g[0]; }
            default: return null;
        }
    }

    /** A chat's name for notifications: the yeshiva, the group, or the person. */
    synchronized String chatTitle(String chat) {
        if (MAIN.equals(chat)) {
            String admin = store.adminId();
            for (Env e : store.all()) if ("gen".equals(e.y) && e.a.equals(admin)) { JSONObject c = decode(e); if (c != null) return c.optString("n", "הישיבה"); }
            return "הישיבה";
        }
        if (chat.startsWith("g:")) { Group g = groups().get(chat.substring(2)); return g == null ? "קבוצה" : g.name; }
        return nameOf(chat);
    }

    synchronized String nameOf(String user) {
        String n = "";
        for (Env e : store.all()) if ("prof".equals(e.y) && e.a.equals(user)) { JSONObject c = decode(e); if (c != null) n = c.optString("n"); }
        return n.isEmpty() ? "מישהו" : n;
    }

    /** Everything the screens need except pictures and the messages inside each chat. */
    synchronized JSONObject view() throws Exception {
        String admin = store.adminId();
        boolean iAmAdmin = amAdmin();
        long now = System.currentTimeMillis();
        Map<String, JSONObject> people = new HashMap<>();
        Set<String> deleted = new HashSet<>(), got = new HashSet<>(), read = new HashSet<>();
        String netName = "";
        Map<String, Env> lastIn = new HashMap<>();
        Map<String, Integer> unread = new HashMap<>();
        Map<String, JSONArray> statuses = new HashMap<>();
        Map<String, JSONObject> views = new HashMap<>(); // my status → {viewer: time}
        Map<String, Map<String, Object[]>> likes = new HashMap<>(); // status → person → [on, time]
        Map<String, String> edits = edits();
        List<Env> chatMsgs = new ArrayList<>();
        Map<String, Group> gs = groups();
        for (Env e : store.all()) {
            JSONObject p = people.get(e.a);
            if (p == null) { p = new JSONObject().put("id", e.a).put("n", "").put("c", "").put("ab", "").put("t", 0L).put("ph", ""); people.put(e.a, p); }
            // "last active": only what the person did. What a phone sends by itself (✓✓ that a message arrived, the hearts the
            // admin's phone counts) also happens while its owner sleeps; and a clock that runs ahead must not say "now".
            if (!"rc".equals(e.y) && !"prem".equals(e.y) && place(e) > p.optLong("t")) p.put("t", place(e));
            JSONObject c = decode(e);
            if (c == null) continue;
            switch (e.y) {
                case "gen": if (e.a.equals(admin)) netName = c.optString("n"); break;
                case "prof": p.put("n", c.optString("n")).put("c", c.optString("c")).put("ab", c.optString("ab")).put("ph", c.optBoolean("img") ? e.key() : ""); break;
                case "del": {
                    Env target = byKey(c.optString("r"));
                    if (target != null && (target.a.equals(e.a) || (e.a.equals(admin) && ("post".equals(target.y) || "st".equals(target.y))))) deleted.add(target.key());
                    break;
                }
                case "rc": case "rd": {
                    JSONArray r = c.optJSONArray("r");
                    for (int i = 0; r != null && i < r.length(); i++) { got.add(r.optString(i)); if ("rd".equals(e.y)) read.add(r.optString(i)); }
                    break;
                }
                case "post": case "dm": case "gm": if (!silenced(e)) chatMsgs.add(e); break;
                case "lk": {
                    String r = c.optString("r");
                    Map<String, Object[]> m = likes.get(r);
                    if (m == null) { m = new HashMap<>(); likes.put(r, m); }
                    Object[] was = m.get(e.a);
                    if (was == null || (Long) was[1] <= e.t) m.put(e.a, new Object[] { c.optBoolean("on"), e.t });
                    break;
                }
                case "sv": {
                    if (!keys.id.equals(e.o)) break;
                    JSONArray r = c.optJSONArray("r");
                    for (int i = 0; r != null && i < r.length(); i++) {
                        JSONObject v = views.get(r.optString(i));
                        if (v == null) { v = new JSONObject(); views.put(r.optString(i), v); }
                        if (!v.has(e.a)) v.put(e.a, e.t);
                    }
                    break;
                }
                default: break;
            }
        }
        JSONArray old = new JSONArray();
        for (Env e : store.all()) {
            if (!"st".equals(e.y) || deleted.contains(e.key())) continue;
            if (store.isBanned(e.a) && !iAmAdmin) continue;
            JSONObject c = decode(e);
            if (c == null) continue;
            if (now - e.t > STATUS_LIFE - TO_GROUP) old.put(statusItem(e, c).put("a", e.a)); // the "סטטוס" group
            if (now - e.t > STATUS_LIFE) continue;
            JSONArray l = statuses.get(e.a);
            if (l == null) { l = new JSONArray(); statuses.put(e.a, l); }
            JSONObject item = statusItem(e, c);
            Map<String, Object[]> lm0 = likes.get(e.key());
            JSONArray likers = new JSONArray();
            if (lm0 != null) for (Map.Entry<String, Object[]> lk : lm0.entrySet()) if ((Boolean) lk.getValue()[0] && !store.isBanned(lk.getKey())) likers.put(lk.getKey());
            item.put("lk", likers.length()).put("liked", lm0 != null && lm0.containsKey(keys.id) && (Boolean) lm0.get(keys.id)[0]);
            if (e.a.equals(keys.id)) item.put("likers", likers);
            if (e.a.equals(keys.id)) {
                JSONArray vs = new JSONArray();
                JSONObject v = views.get(e.key());
                if (v != null) for (Iterator<String> it = v.keys(); it.hasNext(); ) { String who = it.next(); if (!store.isBanned(who)) vs.put(new JSONObject().put("u", who).put("t", v.getLong(who))); }
                item.put("views", vs);
            }
            l.put(item);
        }
        Map<String, Env> last = new HashMap<>();
        Set<String> mentioned = new HashSet<>();
        for (Env e : chatMsgs) {
            String chat = chatOf(e);
            if (chat == null) continue;
            if (store.isBanned(e.a) && !iAmAdmin) continue;
            Env was = last.get(chat);
            if (was == null || place(e) >= place(was)) last.put(chat, e);
            if (!e.a.equals(keys.id) && !deleted.contains(e.key()) && isNew(e, chat)) {
                Integer n = unread.get(chat);
                unread.put(chat, n == null ? 1 : n + 1);
                if (mentionsMe(decode(e))) mentioned.add(chat);
            }
        }

        Map<String, String> frozen = Frozen.of(this);
        JSONArray pl = new JSONArray();
        for (JSONObject p : people.values()) {
            String id = p.getString("id");
            if (p.optString("n").isEmpty() && !id.equals(keys.id)) continue;
            if (store.isWiped(id) && !id.equals(keys.id)) continue;
            if (store.isBanned(id) && !iAmAdmin) continue;
            p.put("ban", store.isBanned(id)).put("adm", id.equals(admin)).put("me", id.equals(keys.id));
            if (frozen.containsKey(id)) p.put("frz", true).put("to", frozen.get(id));
            pl.put(p);
        }

        lastEdits = edits;
        atMe = mentioned;
        JSONArray chats = new JSONArray();
        Env lm = last.get(MAIN);
        chats.put(chatRow(MAIN, netName.isEmpty() ? "הישיבה" : netName, lm, deleted, got, read, unread).put("main", true));
        for (Group gr : gs.values()) {
            if (!gr.members.contains(keys.id)) continue;
            String id = "g:" + gr.id;
            chats.put(chatRow(id, gr.name, last.get(id), deleted, got, read, unread).put("group", true).put("created", gr.created).put("ph", gr.ph));
        }
        for (Map.Entry<String, Env> d : last.entrySet()) {
            if (MAIN.equals(d.getKey()) || d.getKey().startsWith("g:")) continue;
            chats.put(chatRow(d.getKey(), "", d.getValue(), deleted, got, read, unread));
        }

        JSONArray groupsOut = new JSONArray();
        for (Group gr : gs.values()) {
            if (!gr.members.contains(keys.id)) continue;
            JSONArray members = new JSONArray();
            for (String m : gr.members) if (!store.isWiped(m)) members.put(m);
            groupsOut.put(new JSONObject().put("id", "g:" + gr.id).put("n", gr.name).put("m", members).put("ad", new JSONArray(gr.admins))
                .put("by", gr.by).put("created", gr.created).put("left", new JSONArray(gr.left)).put("ph", gr.ph).put("w", gr.onlyAdmins ? "ad" : ""));
        }

        JSONArray st = new JSONArray();
        for (Map.Entry<String, JSONArray> s : statuses.entrySet()) st.put(new JSONObject().put("a", s.getKey()).put("items", s.getValue()));

        return new JSONObject().put("me", keys.id).put("admin", admin == null ? (iAmAdmin ? keys.id : "") : admin)
            .put("amAdmin", iAmAdmin).put("banned", store.isBanned(keys.id)).put("netName", netName)
            .put("backupAt", backupAt()).put("people", pl).put("chats", chats).put("groups", groupsOut).put("statuses", st).put("count", store.count())
            .put("old", old).put("info", Info.view(this)).put("premium", Premium.view(this)).put("backupSeq", backupSeq())
            .put("extra", boardAndMinyans(deleted, now));
    }

    private static JSONObject statusItem(Env e, JSONObject c) throws Exception {
        JSONObject o = new JSONObject().put("k", e.key()).put("t", e.t).put("x", c.optString("x")).put("img", c.optBoolean("img")).put("bg", c.optInt("bg"));
        JSONObject s = Style.clean(c.optJSONObject("sty"));
        if (s != null) o.put("sty", s);
        if (c.optBoolean("img") && c.optInt("vo") > 0) o.put("img", false).put("vo", Math.min(60, c.optInt("vo"))).put("wv", wave(c.optString("wv"))).put("nm", clip(c.optString("nm"), 80));
        return o;
    }

    /** message key → its latest text, from its author's edits ("ed"). */
    private Map<String, String> edits() {
        Map<String, String> ed = new HashMap<>();
        for (Env e : store.all()) {
            if (!"ed".equals(e.y)) continue;
            JSONObject c = decode(e);
            Env target = c == null ? null : byKey(c.optString("r"));
            if (target != null && target.a.equals(e.a)) ed.put(target.key(), c.optString("x"));
        }
        return ed;
    }

    boolean mentionsMe(JSONObject c) {
        JSONArray mn = c == null ? null : c.optJSONArray("mn");
        for (int i = 0; mn != null && i < mn.length(); i++) if (keys.id.equals(mn.optString(i))) return true;
        return false;
    }

    private JSONObject chatRow(String id, String name, Env e, Set<String> deleted, Set<String> got, Set<String> read, Map<String, Integer> unread) throws Exception {
        JSONObject r = new JSONObject().put("id", id).put("n", name).put("unread", unread.containsKey(id) ? unread.get(id) : 0)
            .put("at", atMe.contains(id));
        if (e == null) return r.put("t", 0L);
        JSONObject c = decode(e);
        boolean del = deleted.contains(e.key());
        String x = c == null ? "" : lastEdits.containsKey(e.key()) ? lastEdits.get(e.key()) : c.optString("x");
        if (c != null && x.isEmpty()) x = kindOf(c);
        if (onceOpened.contains(e.key())) x = "📷 תמונה חד-פעמית";
        return r.put("t", place(e)).put("from", e.a).put("mine", e.a.equals(keys.id)).put("del", del)
            .put("x", del ? "" : x).put("img", !del && c != null && c.optBoolean("img") && kindOf(c).isEmpty())
            .put("got", got.contains(e.key())).put("read", read.contains(e.key()));
    }

    /** Messages in my chats whose text has q (newest first, at most `max`): {k, chat, a, t, x}. */
    synchronized JSONArray search(String q, int max) throws Exception {
        JSONArray out = new JSONArray();
        String needle = q == null ? "" : q.trim().toLowerCase(java.util.Locale.ROOT);
        if (needle.length() < 2) return out;
        boolean iAmAdmin = amAdmin();
        Map<String, String> ed = edits();
        Set<String> deleted = new HashSet<>();
        for (Env e : store.all()) if ("del".equals(e.y)) { JSONObject c = decode(e); if (c != null) deleted.add(c.optString("r")); }
        List<Env> all = store.all();
        for (int i = all.size() - 1; i >= 0 && out.length() < max; i--) {
            Env e = all.get(i);
            if (!"post".equals(e.y) && !"dm".equals(e.y) && !"gm".equals(e.y)) continue;
            if (deleted.contains(e.key()) || silenced(e) || (store.isBanned(e.a) && !iAmAdmin)) continue;
            String chat = chatOf(e);
            if (chat == null) continue;
            if (chat.startsWith("g:")) { Group g = groups().get(chat.substring(2)); if (g == null || !g.members.contains(keys.id)) continue; }
            JSONObject c = decode(e);
            if (c == null) continue;
            String x = ed.containsKey(e.key()) ? ed.get(e.key()) : c.optString("x");
            if (!x.toLowerCase(java.util.Locale.ROOT).contains(needle)) continue;
            out.put(new JSONObject().put("k", e.key()).put("chat", chat).put("a", e.a).put("t", e.t).put("x", x.length() > 200 ? x.substring(0, 200) : x));
        }
        return out;
    }

    /** The messages of one chat, oldest first (the newest `max`). */
    synchronized JSONArray chat(String chat, int max) throws Exception {
        String admin = store.adminId();
        boolean iAmAdmin = amAdmin();
        Set<String> deleted = new HashSet<>(), got = new HashSet<>(), read = new HashSet<>();
        Map<String, Map<String, Object[]>> reactions = new HashMap<>(); // message → person → [emoji, time]
        Map<String, Map<String, Object[]>> votes = new HashMap<>(); // poll → person → [answers, time]
        String pinned = "";
        long pinAt = 0;
        List<Env> msgs = new ArrayList<>();
        for (Env e : store.all()) {
            if ("del".equals(e.y)) {
                JSONObject c = decode(e);
                Env target = c == null ? null : byKey(c.optString("r"));
                if (target != null && (target.a.equals(e.a) || (e.a.equals(admin) && "post".equals(target.y)))) deleted.add(target.key());
            } else if ("rc".equals(e.y) || "rd".equals(e.y)) {
                if (MAIN.equals(chat) || chat.startsWith("g:") || !e.a.equals(chat)) continue;
                JSONObject c = decode(e);
                JSONArray r = c == null ? null : c.optJSONArray("r");
                for (int i = 0; r != null && i < r.length(); i++) { got.add(r.optString(i)); if ("rd".equals(e.y)) read.add(r.optString(i)); }
            } else if ("rx".equals(e.y)) {
                JSONObject c = decode(e);
                String r = c == null ? "" : c.optString("r");
                Env target = r.isEmpty() ? null : byKey(r);
                if (target == null || !chat.equals(chatOf(target)) || store.isBanned(e.a)) continue;
                Map<String, Object[]> byPerson = reactions.get(r);
                if (byPerson == null) { byPerson = new HashMap<>(); reactions.put(r, byPerson); }
                Object[] was = byPerson.get(e.a);
                if (was == null || (Long) was[1] <= e.t) byPerson.put(e.a, new Object[] { c.optString("e"), e.t });
            } else if ("pin".equals(e.y)) {
                if (!chat.equals(chatByTo(e)) || !mayPin(e.a, chat) || e.t < pinAt) continue;
                JSONObject c = decode(e);
                if (c == null) continue;
                pinAt = e.t;
                pinned = c.optString("r");
            } else if ("vt".equals(e.y)) {
                JSONObject c = decode(e);
                String r = c == null ? "" : c.optString("r");
                Env target = r.isEmpty() ? null : byKey(r);
                if (target == null || !chat.equals(chatOf(target)) || store.isBanned(e.a)) continue;
                Map<String, Object[]> byPerson = votes.get(r);
                if (byPerson == null) { byPerson = new HashMap<>(); votes.put(r, byPerson); }
                JSONArray ch = c.optJSONArray("c");
                if (ch == null || ch.length() == 0) continue; // phones before 1.9 could take a vote back: the first one stays
                Object[] was = byPerson.get(e.a);
                if (was == null || (Integer) was[1] > e.s) byPerson.put(e.a, new Object[] { ch, e.s }); // the first vote counts, by the writer's own order
            } else if (chat.equals(chatOf(e)) && !silenced(e)) msgs.add(e);
        }
        Set<String> in = null;
        if (chat.startsWith("g:")) { Group g = groups().get(chat.substring(2)); in = g == null ? new HashSet<String>() : g.members; }
        Map<String, Map<String, Long>> readers = in == null ? new HashMap<String, Map<String, Long>>() : Reads.of(this, "r"), hearers = MAIN.equals(chat) ? new HashMap<String, Map<String, Long>>() : Reads.of(this, "h");
        java.util.Collections.sort(msgs, (x, y) -> Long.compare(place(x), place(y))); // by time, also what came late
        Map<String, String> ed = edits();
        JSONArray out = new JSONArray();
        for (int i = Math.max(0, msgs.size() - max); i < msgs.size(); i++) {
            Env e = msgs.get(i);
            if (store.isBanned(e.a) && !iAmAdmin) continue;
            JSONObject c = decode(e);
            boolean del = deleted.contains(e.key()), opened = onceOpened.contains(e.key());
            if (c == null && !del && !opened) continue;
            JSONObject m = new JSONObject().put("k", e.key()).put("a", e.a).put("t", e.t).put("r", arrived(e)).put("mine", e.a.equals(keys.id)).put("del", del)
                .put("nw", !e.a.equals(keys.id) && isNew(e, chat))
                .put("ban", store.isBanned(e.a)).put("got", got.contains(e.key())).put("read", read.contains(e.key()));
            if (e.key().equals(pinned)) m.put("pin", true);
            if (e.a.equals(keys.id) && in != null) m.put("rds", Reads.list(readers.get(e.key()), in));
            if (opened) { out.put(m.put("once", true).put("opened", true).put("x", "").put("img", false)); continue; }
            if (!del && c != null) {
                m.put("x", ed.containsKey(e.key()) ? ed.get(e.key()) : c.optString("x")).put("img", c.optBoolean("img")).put("ed", ed.containsKey(e.key()));
                if (c.has("mn")) m.put("mn", c.optJSONArray("mn"));
                if (c.optBoolean("fw")) m.put("fw", true);
                String sk = c.optString("sk", "");
                if (sk.matches("[a-z0-9-]{1,24}")) m.put("sk", sk);
                if (c.optBoolean("img") && c.optInt("vo") > 0) {
                    m.put("vo", Math.min(60, c.optInt("vo"))).put("img", false).put("wv", wave(c.optString("wv")));
                    if (c.has("nm")) m.put("nm", clip(c.optString("nm"), 80));
                    if (e.a.equals(keys.id)) m.put("hrd", Reads.list(hearers.get(e.key()), in));
                }
                if (c.optBoolean("img") && c.has("fn")) m.put("img", false).put("fn", clip(c.optString("fn"), 80)).put("fs", c.optInt("fs"));
                if (c.optBoolean("img") && c.optBoolean("gif")) m.put("gif", true);
                if (c.optBoolean("img") && c.optBoolean("once")) m.put("once", true).put("img", false);
                if (c.optJSONArray("po") != null) {
                    JSONArray po0 = c.optJSONArray("po"), po = new JSONArray();
                    for (int j = 0; j < po0.length() && j < 10; j++) po.put(clip(po0.optString(j), 80)); // a changed app can't make the screen heavy
                    boolean pm = c.optBoolean("pm");
                    m.put("po", po).put("pm", pm).put("pq", clip(c.optString("pq"), 300));
                    JSONArray vs = new JSONArray();
                    Map<String, Object[]> pv = votes.get(e.key());
                    if (pv != null) for (Map.Entry<String, Object[]> v : pv.entrySet()) {
                        JSONArray ch = (JSONArray) v.getValue()[0], ok = new JSONArray();
                        Set<Integer> had = new HashSet<>();
                        for (int j = 0; ch != null && j < ch.length(); j++) {
                            int x = ch.optInt(j, -1);
                            if (x >= 0 && x < po.length() && had.add(x) && (pm || ok.length() == 0)) ok.put(x);
                        }
                        if (ok.length() > 0) vs.put(new JSONObject().put("u", v.getKey()).put("c", ok));
                    }
                    m.put("votes", vs);
                }
                String q = c.optString("q", "");
                Env qe = q.isEmpty() ? null : byKey(q);
                JSONObject qc = qe == null ? null : decode(qe);
                if (qc != null && !deleted.contains(q)) m.put("q", new JSONObject().put("k", q).put("a", qe.a).put("x", ed.containsKey(q) ? ed.get(q) : qc.optString("x")).put("img", qc.optBoolean("img") && !qc.has("vo") && !qc.has("fn"))
                    .put("st", "st".equals(qe.y)).put("bg", qc.optInt("bg")).put("t", qe.t));
                Map<String, Object[]> rs = reactions.get(e.key());
                if (rs != null) {
                    JSONArray rx = new JSONArray();
                    for (Map.Entry<String, Object[]> r : rs.entrySet()) {
                        String em = (String) r.getValue()[0];
                        if (!em.isEmpty()) rx.put(new JSONObject().put("u", r.getKey()).put("e", em).put("t", r.getValue()[1]));
                    }
                    if (rx.length() > 0) m.put("rx", rx);
                }
            }
            out.put(m);
        }
        return out;
    }
}
