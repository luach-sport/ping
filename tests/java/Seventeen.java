package com.luachsport.ping;

import org.json.JSONArray;
import org.json.JSONObject;

/** What came in 1.7: order by time, "new" by arrival, likes, polls, group rules, a cap per person. */
final class Seventeen {
    private static JSONObject row(PingTests.Phone p, String chat) throws Exception {
        JSONArray cs = p.node.view().getJSONArray("chats");
        for (int i = 0; i < cs.length(); i++) if (chat.equals(cs.getJSONObject(i).getString("id"))) return cs.getJSONObject(i);
        return null;
    }

    private static long upTo(JSONArray items) {
        long u = 0;
        for (int i = 0; i < items.length(); i++) if (!items.getJSONObject(i).optBoolean("mine")) u = Math.max(u, items.getJSONObject(i).getLong("r"));
        return u;
    }

    static void run(String code) throws Exception {
        order(code);
        likes(code);
        groups(code);
        polls(code);
    }

    private static JSONObject status(PingTests.Phone p, String key) throws Exception {
        JSONArray st = p.node.view().getJSONArray("statuses");
        for (int i = 0; i < st.length(); i++) {
            JSONArray it = st.getJSONObject(i).getJSONArray("items");
            for (int j = 0; j < it.length(); j++) if (key.equals(it.getJSONObject(j).getString("k"))) return it.getJSONObject(j);
        }
        return null;
    }

    private static JSONObject group(PingTests.Phone p, String g) throws Exception {
        JSONArray gs = p.node.view().getJSONArray("groups");
        for (int i = 0; i < gs.length(); i++) if (g.equals(gs.getJSONObject(i).getString("id"))) return gs.getJSONObject(i);
        return null;
    }

    private static int count(JSONArray items, String text) throws Exception {
        int n = 0;
        for (int i = 0; i < items.length(); i++) if (text.equals(items.getJSONObject(i).optString("x"))) n++;
        return n;
    }

    /** ❤️ on a status: everyone sees how many, the owner sees who; a second tap takes it back. */
    private static void likes(String code) throws Exception {
        PingTests.Phone owner = new PingTests.Phone(Keys.create(), code), a = new PingTests.Phone(Keys.create(), code), b = new PingTests.Phone(Keys.create(), code);
        Env st = owner.node.status("שבת שלום", null, 2);
        PingTests.meet(owner, a, 400); PingTests.meet(owner, b, 400);
        a.node.like(st.key(), true);
        b.node.like(st.key(), true);
        PingTests.meet(a, owner, 400); PingTests.meet(b, owner, 400); PingTests.meet(owner, a, 400);
        JSONObject mine = status(owner, st.key()), seen = status(a, st.key());
        PingTests.check(mine.getInt("lk") == 2 && mine.getJSONArray("likers").length() == 2, "לב: בעל הסטטוס רואה 2 לבבות ומי שלח");
        PingTests.check(seen.getInt("lk") == 2 && seen.getBoolean("liked") && !seen.has("likers"), "לב: אחרים רואים כמה, לא מי");
        Thread.sleep(3);
        a.node.like(st.key(), false);
        PingTests.meet(a, owner, 400);
        PingTests.check(status(owner, st.key()).getInt("lk") == 1, "לב: לחיצה שנייה מבטלת");
        boolean bad = false;
        try { a.node.like(a.node.post("לא סטטוס", null).key(), true); } catch (IllegalStateException e) { bad = true; }
        PingTests.check(bad, "לב: רק על סטטוס");
    }

    /** A group picture and "only admins write". */
    private static void groups(String code) throws Exception {
        PingTests.Phone adm = new PingTests.Phone(Keys.create(), code), m = new PingTests.Phone(Keys.create(), code);
        adm.node.profile("מנהל", ""); m.node.profile("חבר", "");
        PingTests.meet(adm, m, 400);
        java.util.List<String> who = new java.util.ArrayList<>();
        who.add(m.node.id());
        adm.node.createGroup("חברותא", who);
        PingTests.meet(adm, m, 400);
        String g = m.node.view().getJSONArray("groups").getJSONObject(0).getString("id"), gid = g.substring(2);
        boolean refused = false;
        try { m.node.groupPhoto(gid, "AAAA"); } catch (IllegalStateException e) { refused = true; }
        PingTests.check(refused, "קבוצה: רק מנהל הקבוצה משנה תמונה");
        String photo = U.b64(new byte[3000]);
        adm.node.groupPhoto(gid, photo);
        adm.node.groupPhoto(gid, U.b64(new byte[2000]));
        PingTests.meet(adm, m, 400);
        String ph = group(m, g).getString("ph");
        PingTests.check(!ph.isEmpty() && m.node.image(ph) != null && m.node.image(ph).length() == U.b64(new byte[2000]).length(), "קבוצה: התמונה של הקבוצה הגיעה לחבר (האחרונה)");
        int gphs0 = 0;
        for (Env e : m.node.store.all()) if ("gph".equals(e.y)) gphs0++;
        PingTests.check(gphs0 == 1, "קבוצה: נשמרת רק התמונה האחרונה");
        // a second admin sets the picture; a new phone gets his envelopes before the group itself
        java.util.List<String> ads = new java.util.ArrayList<>();
        ads.add(adm.node.id()); ads.add(m.node.id());
        adm.node.editGroup(gid, null, null, ads);
        PingTests.meet(adm, m, 400);
        m.node.groupPhoto(gid, U.b64(new byte[1500]));
        PingTests.meet(adm, m, 400);
        Store only = new Store(m.node.net);
        for (Env e : m.node.store.all()) if (e.a.equals(m.node.id())) only.add(Env.fromLine(e.line(), null), true);
        for (Env e : m.node.store.all()) if (!e.a.equals(m.node.id())) only.add(Env.fromLine(e.line(), null), true);
        PingTests.Phone fresh = new PingTests.Phone(m.node.keys, only);
        JSONObject fg = group(fresh, g);
        PingTests.check(fg != null && !fg.getString("ph").isEmpty() && fresh.node.image(fg.getString("ph")).length() == U.b64(new byte[1500]).length(),
            "קבוצה: תמונה שהגיעה לפני הקבוצה עצמה עדיין מוצגת");
        adm.node.editGroup(gid, null, null, java.util.Arrays.asList(adm.node.id())); // back to one admin
        PingTests.meet(adm, m, 400);
        m.node.send(g, "לפני", null, null);
        Thread.sleep(3);
        adm.node.groupRules(gid, true);
        PingTests.meet(adm, m, 400);
        PingTests.check("ad".equals(group(m, g).getString("w")), "קבוצה: ההגדרה \"רק מנהלים שולחים\" הגיעה");
        boolean blocked = false;
        try { m.node.send(g, "אחרי", null, null); } catch (IllegalStateException e) { blocked = true; }
        PingTests.check(blocked, "קבוצה: חבר רגיל לא יכול לשלוח כשרק מנהלים שולחים");
        adm.node.send(g, "הודעת מנהל", null, null);
        PingTests.meet(adm, m, 400);
        JSONArray seen = adm.node.chat(g, 100);
        PingTests.check(count(seen, "לפני") == 1 && count(seen, "הודעת מנהל") == 1, "קבוצה: מה שנכתב לפני נשאר, והמנהל ממשיך לכתוב");
        adm.node.editGroup(gid, "חברותא חדשה", null, null);
        PingTests.meet(adm, m, 400);
        PingTests.check("ad".equals(group(m, g).getString("w")) && "חברותא חדשה".equals(group(m, g).getString("n")), "קבוצה: שינוי שם לא מבטל את ההגדרה");
        adm.node.groupRules(gid, false);
        PingTests.meet(adm, m, 400);
        m.node.send(g, "שוב כולם", null, null);
        PingTests.check(count(m.node.chat(g, 100), "שוב כולם") == 1, "קבוצה: אחרי שמחזירים, כולם כותבים");
    }

    /** A poll in a group: one answer or several, changing the vote, taking it back. */
    private static void polls(String code) throws Exception {
        PingTests.Phone a = new PingTests.Phone(Keys.create(), code), b = new PingTests.Phone(Keys.create(), code), c = new PingTests.Phone(Keys.create(), code);
        a.node.profile("א", ""); b.node.profile("ב", ""); c.node.profile("ג", "");
        PingTests.meet(a, b, 400); PingTests.meet(a, c, 400); PingTests.meet(b, c, 400);
        java.util.List<String> who = new java.util.ArrayList<>();
        who.add(b.node.id()); who.add(c.node.id());
        a.node.createGroup("שיעור", who);
        PingTests.meet(a, b, 400); PingTests.meet(a, c, 400);
        String g = b.node.view().getJSONArray("groups").getJSONObject(0).getString("id");
        Env p = a.node.poll(g, "מתי חזרה?", java.util.Arrays.asList("אחרי שחרית", "בצהריים", "בלילה"), false);
        PingTests.meet(a, b, 400); PingTests.meet(a, c, 400);
        b.node.vote(p.key(), java.util.Arrays.asList(0));
        c.node.vote(p.key(), java.util.Arrays.asList(2));
        Thread.sleep(3);
        boolean again = false;
        try { c.node.vote(p.key(), java.util.Arrays.asList(0)); } catch (IllegalStateException e) { again = "voted".equals(e.getMessage()); }
        PingTests.check(again, "סקר: אי אפשר לשנות הצבעה");
        // a phone with 1.8 can still send a changed vote, or take it back
        c.node.write("vt", p.o, c.node.keyOf(p), new JSONObject().put("r", p.key()).put("c", new JSONArray().put(0)));
        boolean two = false;
        try { b.node.vote(p.key(), java.util.Arrays.asList(0, 1)); } catch (IllegalStateException e) { two = true; }
        PingTests.check(two, "סקר: בסקר של תשובה אחת אי אפשר לבחור שתיים");
        PingTests.meet(b, a, 400); PingTests.meet(c, a, 400);
        JSONObject m = PingTests.find(a.node.chat(g, 50), p.key());
        JSONArray vs = m.getJSONArray("votes");
        int first = 0;
        for (int i = 0; i < vs.length(); i++) if (vs.getJSONObject(i).getJSONArray("c").getInt(0) == 0) first++;
        PingTests.check(m.getJSONArray("po").length() == 3 && vs.length() == 2 && first == 1, "סקר: ההצבעה הראשונה נשארת, גם כשטלפון ישן שולח שינוי");
        Thread.sleep(3);
        b.node.write("vt", p.o, b.node.keyOf(p), new JSONObject().put("r", p.key()).put("c", new JSONArray()));
        PingTests.meet(b, a, 400);
        PingTests.check(PingTests.find(a.node.chat(g, 50), p.key()).getJSONArray("votes").length() == 2, "סקר: ביטול הצבעה מטלפון ישן לא נספר");
        boolean outsider = false;
        PingTests.Phone d = new PingTests.Phone(Keys.create(), code);
        PingTests.meet(a, d, 400);
        try { d.node.vote(p.key(), java.util.Arrays.asList(1)); } catch (IllegalStateException e) { outsider = true; }
        PingTests.check(outsider, "סקר: מי שלא בקבוצה לא יכול להצביע");
    }

    /** Aharon wrote first but met nobody; Baruch wrote later. The late message goes in its place, and is still new. */
    private static void order(String code) throws Exception {
        PingTests.Phone a = new PingTests.Phone(Keys.create(), code), b = new PingTests.Phone(Keys.create(), code), c = new PingTests.Phone(Keys.create(), code);
        a.node.post("ישן", null);
        Thread.sleep(5);
        b.node.post("חדש", null);
        PingTests.meet(b, c, 400);
        JSONArray m = c.node.chat(Node.MAIN, 400);
        c.node.markRead(Node.MAIN, upTo(m));
        PingTests.check(row(c, Node.MAIN).getInt("unread") == 0, "סדר: אחרי קריאה אין חדשות");
        Thread.sleep(5);
        PingTests.meet(a, c, 400);
        m = c.node.chat(Node.MAIN, 400);
        PingTests.check(m.length() == 2 && "ישן".equals(m.getJSONObject(0).optString("x")) && "חדש".equals(m.getJSONObject(1).optString("x")), "סדר: הודעה שהגיעה באיחור נכנסת למקום שלה לפי השעה");
        PingTests.check(m.getJSONObject(0).optBoolean("nw") && !m.getJSONObject(1).optBoolean("nw"), "סדר: והיא מסומנת כחדשה, גם שהיא למעלה");
        PingTests.check(row(c, Node.MAIN).getInt("unread") == 1, "סדר: ויש הודעה אחת שלא נקראה");
        c.node.markRead(Node.MAIN, upTo(m));
        PingTests.check(row(c, Node.MAIN).getInt("unread") == 0, "סדר: \"לא נקרא\" לא נתקע אחרי שפותחים");
        c.node.readAt.put(b.node.id(), System.currentTimeMillis() + 60_000); // what 1.6 left in the phone: still counts until opened again
        PingTests.check(!c.node.isNew(c.node.store.all().get(0), b.node.id()), "סדר: מה שסומן כנקרא בגרסה הקודמת נשאר נקרא");
    }
}
