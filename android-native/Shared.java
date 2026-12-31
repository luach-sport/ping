package com.luachsport.ping;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * "טלפון משותף" (off until someone turns it on): several people, one phone, a code for each (Accounts). While nobody is
 * in, the phone goes on carrying everyone's messages under a stand-in identity that can't write or read private ones.
 * identity.json then holds only that stand-in, so no private key lies open in the phone's files.
 */
final class Shared {
    private static final String FILE = "accounts.json";
    /** What each account has of its own in the app's settings. */
    static final String[] OWN = { "readAt", "seenAt", "once", "holders", "muted" };

    private final Mesh m;
    private Accounts list;
    /** Whose account is open now (null = locked, or not a shared phone). */
    private volatile String open;

    Shared(Mesh m) { this.m = m; }

    void load() throws Exception {
        JSONObject j = m.readJson(FILE);
        list = j == null ? null : new Accounts(j.optJSONArray("l"));
    }

    boolean on() { return list != null; }

    boolean locked() { return list != null && open == null; }

    String openId() { return open; }

    private void save() throws Exception { m.writeJson(FILE, new JSONObject().put("l", list.saved())); }

    Set<String> closed() {
        Set<String> s = new HashSet<>();
        if (list != null) s.addAll(list.ids());
        s.remove(open);
        return s;
    }

    String name(String id) { return list == null ? "" : list.name(id); }

    JSONArray names() throws Exception { return list == null ? new JSONArray() : list.names(); }

    private void need(boolean ok, String why) { if (!ok) throw new IllegalStateException(why); }

    /** Turns it on: my own account is the first, with this code. */
    void start(String code) throws Exception {
        need(!on() && m.node != null && !m.restoring(), "not now");
        Accounts a = new Accounts(null);
        a.add(m.node.keys, m.node.nameOf(m.node.id()), code);
        Keys stand = Keys.create();
        list = a;
        open = m.node.id();
        m.moveOwn(null, open);
        try { save(); m.saveIdentity(stand); }
        catch (Exception e) { m.moveOwn(open, null); list = null; open = null; m.delete(FILE); throw e; }
    }

    /** Turns it off: only when the one account left is open. */
    void end() throws Exception {
        need(on() && open != null, "locked");
        need(list.size() == 1, "others");
        m.saveIdentity(m.node.keys);
        m.moveOwn(open, null);
        list = null;
        open = null;
        m.delete(FILE);
    }

    void enter(String id, String code) throws Exception {
        need(on(), "not shared");
        Keys k = list.open(id, code, System.currentTimeMillis());
        need(k != null, "wrong code");
        go(k);
    }

    private void go(Keys k) {
        open = k.id;
        m.become(new Node(k, m.node.net, m.node.store));
        Alerts.clearAccount(m.ctx, k.id);
    }

    void lock() throws Exception {
        if (!on() || open == null) return;
        String name = m.node.nameOf(open);
        if (!name.isEmpty() && !name.equals(list.name(open))) { list.rename(open, name); save(); }
        open = null;
        Node n = new Node(m.savedIdentity(), m.node.net, m.node.store);
        n.waiting = true;
        Alerts.clearNew(m.ctx);
        m.become(n);
    }

    /** A new person on this phone. */
    void add(String name, String shiur, String code) throws Exception {
        need(on(), "not shared");
        need(name != null && !name.trim().isEmpty(), "name");
        Keys k = Keys.create();
        list.add(k, name, code);
        save();
        go(k);
        m.node.profile(name, shiur);
    }

    /** Someone who already has an account: from the backup he made, by its password. */
    void addOld(String password, String code) throws Exception {
        need(on(), "not shared");
        Keys k = Backup.find(m.node.store, Backup.lock(password, m.node.net));
        need(k != null, "no backup");
        list.add(k, m.node.nameOf(k.id), code);
        save();
        Backup.goOn(m.node.store, k);
        go(k);
        m.node.allRead(System.currentTimeMillis());
        m.saveRead();
    }

    void changeCode(String code) throws Exception {
        need(on() && open != null, "locked");
        list.changeCode(m.node.keys, code);
        save();
    }

    /** Takes the open account off this phone. */
    void removeMine() throws Exception {
        need(on() && open != null, "locked");
        need(list.size() > 1, "last");
        String id = open;
        lock();
        list.remove(id);
        save();
        m.dropOwn(id);
    }

    void forget() {
        if (list != null) { List<String> ids = list.ids(); for (String id : ids) m.dropOwn(id); }
        list = null;
        open = null;
    }
}
