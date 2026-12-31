package com.luachsport.ping;

import java.util.Random;
import org.json.JSONArray;
import org.json.JSONObject;

/** 1.8: a phone with a changed app (root) sends broken or strange messages: no other phone falls, and nothing false is shown. */
final class Eighteen {
    static void run(String code) throws Exception {
        strange(code);
        garbage(code);
        kinds(code);
        pins(code);
        once(code);
        pollsEverywhere(code);
    }

    /** A poll in the yeshiva's chat (anyone) and in a private chat, with votes from both sides. */
    private static void pollsEverywhere(String code) throws Exception {
        PingTests.Phone a = new PingTests.Phone(Keys.create(), code), b = new PingTests.Phone(Keys.create(), code);
        a.node.profile("א", ""); b.node.profile("ב", "");
        PingTests.meet(a, b, 400);
        Env pm = b.node.poll(Node.MAIN, "מתי שיעור?", java.util.Arrays.asList("בבוקר", "בערב"), false);
        Env pd = a.node.poll(b.node.id(), "באים?", java.util.Arrays.asList("כן", "לא", "אולי"), true);
        PingTests.meet(a, b, 400);
        a.node.vote(pm.key(), java.util.Arrays.asList(1));
        b.node.vote(pd.key(), java.util.Arrays.asList(0, 2));
        PingTests.meet(a, b, 400);
        JSONObject m1 = item(b, Node.MAIN, pm.key()), m2 = item(a, b.node.id(), pd.key());
        PingTests.check(m1 != null && m1.getJSONArray("votes").length() == 1 && m1.getJSONArray("votes").getJSONObject(0).getJSONArray("c").getInt(0) == 1, "סקר בצ'אט של הישיבה (כל אחד פותח) עם הצבעה");
        PingTests.check(m2 != null && m2.getJSONArray("votes").getJSONObject(0).getJSONArray("c").length() == 2, "סקר בפרטי, עם כמה תשובות");
    }

    private static JSONObject item(PingTests.Phone p, String chat, String k) throws Exception {
        JSONArray a = p.node.chat(chat, 200);
        for (int i = 0; i < a.length(); i++) if (k.equals(a.getJSONObject(i).getString("k"))) return a.getJSONObject(i);
        return null;
    }

    /** A sticker, a voice message, a GIF and a forwarded message reach the other phone as what they are. */
    private static void kinds(String code) throws Exception {
        PingTests.Phone a = new PingTests.Phone(Keys.create(), code), b = new PingTests.Phone(Keys.create(), code);
        a.node.profile("א", ""); b.node.profile("ב", "");
        PingTests.meet(a, b, 400);
        Env sk = a.node.sticker(b.node.id(), "penguin-wave");
        String audio = U.b64(new byte[90_000]); // a minute of speech
        Env vo = a.node.voice(b.node.id(), audio, 58);
        Env gf = a.node.gif(Node.MAIN, U.b64(new byte[70_000]), "");
        Env fw = a.node.forward(b.node.id(), "הודעה שהועברה", null);
        PingTests.meet(a, b, 400);
        PingTests.meet(a, b, 400);
        JSONObject s1 = item(b, a.node.id(), sk.key()), v1 = item(b, a.node.id(), vo.key()), g1 = item(b, Node.MAIN, gf.key()), f1 = item(b, a.node.id(), fw.key());
        PingTests.check(s1 != null && "penguin-wave".equals(s1.optString("sk")), "מדבקה מגיעה (רק השם שלה)");
        PingTests.check(sk.json().toString().length() < 1200, "מדבקה שוקלת כמעט כלום בבלוטות' (" + sk.json().toString().length() + " בתים)");
        PingTests.check(v1 != null && v1.optInt("vo") == 58 && !v1.optBoolean("img") && audio.equals(b.node.image(vo.key())), "הודעה קולית של דקה מגיעה שלמה");
        PingTests.check(g1 != null && g1.optBoolean("gif"), "GIF מגיע");
        PingTests.check(f1 != null && f1.optBoolean("fw"), "הודעה שהועברה מסומנת \"הועברה\"");
        boolean big = false;
        try { a.node.voice(b.node.id(), U.b64(new byte[200_000]), 60); } catch (IllegalStateException e) { big = true; }
        PingTests.check(big, "הודעה קולית ארוכה מדי לא נשלחת");
        boolean bad = false;
        try { a.node.sticker(b.node.id(), "../x"); } catch (IllegalStateException e) { bad = true; }
        PingTests.check(bad, "שם מדבקה משונה נדחה");
        JSONObject row = null;
        JSONArray cs = b.node.view().getJSONArray("chats");
        for (int i = 0; i < cs.length(); i++) if (a.node.id().equals(cs.getJSONObject(i).getString("id"))) row = cs.getJSONObject(i);
        PingTests.check(row != null && row.optString("x").length() > 0, "ברשימת הצ'אטים כתוב מה זה (" + (row == null ? "" : row.optString("x")) + ")");
    }

    /** Pinning: the group's admin (not a member), both in a private chat, only the admin in the yeshiva's chat. */
    private static void pins(String code) throws Exception {
        PingTests.Phone adm = new PingTests.Phone(Keys.create(), code), m = new PingTests.Phone(Keys.create(), code);
        adm.node.profile("מנהל", ""); m.node.profile("חבר", "");
        PingTests.meet(adm, m, 400);
        adm.node.createGroup("קבוצה", java.util.Arrays.asList(m.node.id()));
        PingTests.meet(adm, m, 400);
        String g = m.node.view().getJSONArray("groups").getJSONObject(0).getString("id");
        Env msg = m.node.send(g, "חשוב", null, null);
        boolean refused = false;
        try { m.node.pin(g, msg.key()); } catch (IllegalStateException e) { refused = true; }
        PingTests.check(refused, "נעיצה: חבר רגיל בקבוצה לא נועץ");
        PingTests.meet(m, adm, 400);
        adm.node.pin(g, msg.key());
        PingTests.meet(adm, m, 400);
        PingTests.check(item(m, g, msg.key()).optBoolean("pin"), "נעיצה: המנהל נעץ, וזה מגיע לכולם");
        Thread.sleep(3);
        adm.node.pin(g, "");
        PingTests.meet(adm, m, 400);
        PingTests.check(!item(m, g, msg.key()).optBoolean("pin"), "נעיצה: ביטול");
        Env d = adm.node.dm(m.node.id(), "פרטי", null);
        PingTests.meet(adm, m, 400);
        m.node.pin(adm.node.id(), d.key());
        PingTests.meet(m, adm, 400);
        PingTests.check(item(adm, m.node.id(), d.key()).optBoolean("pin"), "נעיצה: בפרטי שניהם יכולים");
    }

    /** A picture that opens once: opened once, then gone from the phone that opened it (in a group: others still get it from there). */
    private static void once(String code) throws Exception {
        PingTests.Phone a = new PingTests.Phone(Keys.create(), code), b = new PingTests.Phone(Keys.create(), code);
        a.node.profile("א", ""); b.node.profile("ב", "");
        PingTests.meet(a, b, 400);
        PingTests.Phone far = new PingTests.Phone(Keys.create(), code);
        far.node.profile("ג", "");
        Env all = a.node.once(Node.MAIN, U.b64(new byte[3000]));
        PingTests.meet(a, b, 400);
        boolean had = b.node.image(all.key()) != null && b.node.openedOnce(all.key()) && b.node.image(all.key()) == null;
        PingTests.meet(b, far, 400);
        PingTests.check(had && far.node.image(all.key()) != null, "חד-פעמית בקבוצה: כל אחד פותח פעם אחת, ומי שפתח עדיין מעביר הלאה");
        Env o = a.node.once(b.node.id(), U.b64(new byte[3000]));
        PingTests.meet(a, b, 400);
        JSONObject got = item(b, a.node.id(), o.key());
        PingTests.check(got.optBoolean("once") && !got.optBoolean("img") && b.node.image(o.key()) != null, "חד-פעמית הגיעה (לא מוצגת כתמונה רגילה)");
        PingTests.check(!a.node.openedOnce(o.key()), "השולח לא יכול לסמן אותה כנפתחה");
        PingTests.check(b.node.openedOnce(o.key()), "הנמען פותח");
        JSONObject after = item(b, a.node.id(), o.key());
        PingTests.check(after != null && after.optBoolean("opened") && b.node.image(o.key()) == null, "אחרי שנפתחה: התמונה נמחקה מהטלפון, ונשאר \"נפתחה\"");
        PingTests.check(!b.node.openedOnce(o.key()) || b.node.image(o.key()) == null, "ואי אפשר לפתוח שוב");
    }

    /** Signed envelopes with every field of the wrong kind. */
    private static void strange(String code) throws Exception {
        PingTests.Phone bad = new PingTests.Phone(Keys.create(), code), good = new PingTests.Phone(Keys.create(), code);
        good.node.profile("טוב", "");
        PingTests.meet(good, bad, 400);
        Object[] junk = { 123, "x", new JSONArray().put(-5).put("a").put(99999), new JSONObject().put("x", 1), JSONObject.NULL, true, "" };
        String[] fields = { "x", "po", "pm", "pq", "mn", "q", "r", "e", "c", "g", "m", "ad", "k", "n", "on", "i", "img", "s", "ti", "tf", "pl", "w", "need", "bg", "ab", "fw", "vo", "sk", "once", "d", "wv", "nm", "fn", "fs", "sty", "u", "to", "l", "h", "ex", "v" };
        String[] types = { "prof", "post", "dm", "gm", "st", "del", "ban", "rc", "rd", "ed", "mny", "mnj", "brd", "rx", "lk", "gph", "vt", "grp", "gl", "sv", "pin", "bk", "gr", "frz", "pb", "cal", "prem", "zz" };
        Random rnd = new Random(7);
        int seq = 1;
        for (int round = 0; round < 6; round++) {
            for (String y : types) {
                JSONObject c = new JSONObject();
                for (String f : fields) if (rnd.nextInt(3) == 0) c.put(f, junk[rnd.nextInt(junk.length)]);
                String to = "dm".equals(y) || "sv".equals(y) ? good.node.id() : rnd.nextInt(4) == 0 ? "g1234:1" : "";
                byte[] key = to.equals(good.node.id()) ? bad.node.keys.dmKey(good.node.keys.pubDer, bad.node.net.key) : bad.node.net.key;
                Env e = Env.make(bad.node.keys, bad.node.net, seq++, System.currentTimeMillis(), y, to, key, c);
                if (e != null) bad.node.store.add(e, false);
            }
        }
        PingTests.meet(bad, good, 400);
        boolean ok = true;
        try {
            good.node.view();
            good.node.chat(Node.MAIN, 400);
            good.node.chat(bad.node.id(), 400);
            good.node.search("x", 50);
            good.node.tidy(System.currentTimeMillis());
        } catch (Exception e) { ok = false; e.printStackTrace(); }
        PingTests.check(ok, "הודעות משונות מאפליקציה ששונתה לא מפילות טלפון אחר");
        PingTests.check(!good.node.amAdmin() && !good.node.view().optBoolean("banned"), "ולא הופכות אף אחד למנהל או לחסום");
        good.node.post("עדיין עובד", null);
        PingTests.Phone third = new PingTests.Phone(Keys.create(), code);
        PingTests.check("done".equals(PingTests.meet(good, third, 400)), "והטלפון ממשיך להיפגש ולהעביר הלאה");
    }

    /** Random bytes in the middle of a meeting, and broken lines in the file. */
    private static void garbage(String code) throws Exception {
        PingTests.Phone a = new PingTests.Phone(Keys.create(), code);
        Random rnd = new Random(11);
        boolean ok = true;
        try {
            Sync s = new Sync(a.node.store, a.node.id(), a.nodeId, false, new Sync.Out() {
                @Override public void send(byte[] m) { }
                @Override public void send(byte[] m, Runnable arrived) { }
                @Override public void finished(boolean done, String why) { }
            }, (fresh, from) -> { });
            for (int i = 0; i < 300; i++) { byte[] b = new byte[rnd.nextInt(600)]; rnd.nextBytes(b); s.onMessage(b); }
            for (int i = 0; i < 300; i++) {
                JSONObject j = new JSONObject().put("a", Long.toHexString(rnd.nextLong())).put("s", rnd.nextInt()).put("b", "x.y").put("g", "zz").put("y", "post").put("t", rnd.nextLong());
                Env e = Env.fromLine(j, null);
                if (e != null && a.node.store.add(e, false) == Store.OK) ok = false;
            }
        } catch (Exception e) { ok = false; e.printStackTrace(); }
        PingTests.check(ok, "זבל בבלוטות' או בקובץ לא מתקבל ולא מפיל את הטלפון");
    }
}
