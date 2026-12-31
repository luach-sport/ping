package com.luachsport.ping;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/** 1.9: long texts, last activity, reads in groups, frozen accounts, premium, the info tab, backup file, a shared phone. */
final class Nineteen {
    private static PingTests.Phone phone(String code, String name) throws Exception {
        PingTests.Phone p = new PingTests.Phone(Keys.create(), code);
        p.node.profile(name, "");
        return p;
    }

    private static void ok(boolean b, String what) { PingTests.check(b, what); }

    private static boolean refuses(java.util.concurrent.Callable<?> c, String why) {
        try { c.call(); return false; } catch (Exception e) { return why.equals(e.getMessage()); }
    }

    private static String text(int n) { StringBuilder s = new StringBuilder(); while (s.length() < n) s.append("שלום "); return s.substring(0, n - 1) + "ף"; }

    private static JSONObject person(PingTests.Phone p, String id) throws Exception {
        JSONArray a = p.node.view().getJSONArray("people");
        for (int i = 0; i < a.length(); i++) if (id.equals(a.getJSONObject(i).getString("id"))) return a.getJSONObject(i);
        return null;
    }

    /** An envelope written at another time (as if long ago). */
    private static Env at(PingTests.Phone p, String type, long t, JSONObject c) {
        Env e = Env.make(p.node.keys, p.node.net, p.node.store.max(p.node.id()) + 1, t, type, "", p.node.net.key, c);
        p.node.store.add(e, false);
        return e;
    }

    static void run(String code, Keys adminK) throws Exception {
        texts(code);
        activity(code);
        groups(code);
        frozen(code, adminK);
        wiped(code, adminK);
        statuses(code);
        premium(code, adminK);
        info(code, adminK);
        files(code);
        backup(code);
        accounts(code);
    }

    private static void texts(String code) throws Exception {
        PingTests.Phone a = phone(code, "א"), b = phone(code, "ב");
        PingTests.meet(a, b, 400);
        String t = text(50_000);
        Env m = a.node.send(Node.MAIN, t, null, null), s = a.node.status(t, null, 1), d = a.node.send(b.node.id(), t, null, null);
        PingTests.meet(a, b, 400);
        PingTests.meet(a, b, 400);
        ok(t.equals(PingTests.find(PingTests.main(b), m.key()).getString("x")) && t.equals(b.node.decode(b.node.byKey(s.key())).getString("x"))
            && t.equals(PingTests.find(b.node.chat(a.node.id(), 9), d.key()).getString("x")), "טקסט של 50,000 תווים מגיע שלם: ישיבה, סטטוס ופרטי");
        a.node.edit(m.key(), text(30_000));
        PingTests.meet(a, b, 400);
        ok(PingTests.find(PingTests.main(b), m.key()).getString("x").length() == 30_000, "גם עריכה ארוכה לא נחתכת");
        ok(refuses(() -> a.node.post(text(50_001), null), "text too long"), "טקסט ארוך מדי: הודעה ברורה, ושום דבר לא נחתך בשקט");
    }

    private static void activity(String code) throws Exception {
        PingTests.Phone a = phone(code, "א"), b = phone(code, "ב");
        PingTests.meet(a, b, 400);
        long before = person(a, b.node.id()).getLong("t");
        Thread.sleep(30);
        a.node.dm(b.node.id(), "ער?", null);
        PingTests.meet(a, b, 400);
        ok(b.node.receipts() != null, "הטלפון של הישן שולח לבד אישור שההודעה נמסרה");
        PingTests.meet(a, b, 400);
        ok(person(a, b.node.id()).getLong("t") == before, "אישור \"נמסר\" לא נחשב לפעילות של מי שישן");
        b.node.dm(a.node.id(), "עכשיו כן", null);
        PingTests.meet(a, b, 400);
        ok(person(a, b.node.id()).getLong("t") > before, "הודעה שהוא כתב כן נחשבת");
        at(b, "post", System.currentTimeMillis() + 20 * Keep.HOUR, new JSONObject().put("x", "שעון מקדים"));
        PingTests.meet(a, b, 400);
        ok(person(a, b.node.id()).getLong("t") <= System.currentTimeMillis(), "שעון שמקדים לא מראה \"מחובר עכשיו\" בעתיד");
    }

    private static void groups(String code) throws Exception {
        PingTests.Phone a = phone(code, "א"), b = phone(code, "ב"), c = phone(code, "ג");
        PingTests.meet(a, b, 400); PingTests.meet(b, c, 400); PingTests.meet(a, b, 400); PingTests.meet(a, c, 400);
        String g = "g:" + a.node.createGroup("קבוצה", Arrays.asList(b.node.id(), c.node.id())).content(a.node.net.key).getString("g");
        Env m = a.node.send(g, "מי קורא?", null, null);
        Env v = a.node.voice(g, U.b64(new byte[4000]), 5, "0123456789", "");
        PingTests.meet(a, b, 400); PingTests.meet(a, c, 400);
        long now = System.currentTimeMillis();
        ok(Reads.tell(b.node, now) == 0, "לפני שפתח את הקבוצה לא נשלח כלום");
        b.node.markRead(g, now + 5);
        ok(Reads.tell(b.node, now) == 1 && Reads.tell(b.node, now) == 0, "מי שקרא שולח אישור אחד, פעם אחת");
        ok(Reads.heard(b.node, v.key()) && !Reads.heard(b.node, v.key()), "האזנה להודעה קולית נשלחת פעם אחת");
        PingTests.meet(b, c, 400); PingTests.meet(c, a, 400); // through another phone
        JSONObject ma = PingTests.find(a.node.chat(g, 50), m.key()), va = PingTests.find(a.node.chat(g, 50), v.key());
        ok(ma.getJSONArray("rds").length() == 1 && b.node.id().equals(ma.getJSONArray("rds").getJSONObject(0).getString("u")), "השולח רואה מי קרא בקבוצה");
        ok(va.getJSONArray("hrd").length() == 1 && "0123456789".equals(va.getString("wv")), "השולח רואה מי שמע, וגלי הקול עוברים");
        boolean leak = PingTests.find(c.node.chat(g, 50), m.key()).has("rds");
        for (Env e : c.node.store.all()) if ("gr".equals(e.y) && c.node.decode(e) != null) leak = true;
        ok(!leak, "מי שלא שלח לא רואה, והטלפון שמעביר לא יכול לפתוח את זה");
        a.node.post("לכולם", null);
        PingTests.meet(a, b, 400);
        b.node.markRead(Node.MAIN, now + 9999);
        ok(Reads.tell(b.node, now) == 0, "בצ'אט של כל הישיבה לא נשלחים אישורי קריאה");
    }

    private static void frozen(String code, Keys adminK) throws Exception {
        PingTests.Phone adm = new PingTests.Phone(adminK, code), a = phone(code, "א"), old = phone(code, "ישן"), nw = phone(code, "חדש");
        adm.node.open("ישיבה"); adm.node.profile("מנהל", "");
        for (PingTests.Phone p : Arrays.asList(a, old, nw)) PingTests.meet(adm, p, 400);
        PingTests.meet(adm, a, 400); PingTests.meet(adm, old, 400);
        old.node.dm(a.node.id(), "לשמור", null);
        PingTests.meet(old, a, 400);
        ok(refuses(() -> Frozen.set(a.node, old.node.id(), nw.node.id(), true), "not admin"), "רק המנהל מקפיא");
        Env fake = at(a, "frz", System.currentTimeMillis(), new JSONObject().put("u", nw.node.id()).put("to", "").put("on", true));
        Frozen.set(adm.node, old.node.id(), nw.node.id(), true);
        PingTests.meet(adm, a, 400); PingTests.meet(adm, old, 400);
        JSONObject p = person(a, old.node.id());
        ok(p.optBoolean("frz") && nw.node.id().equals(p.optString("to")) && !person(a, nw.node.id()).optBoolean("frz") && fake != null, "כולם רואים שהוחלף ומה החדש, והקפאה מזויפת לא עובדת");
        ok(refuses(() -> a.node.dm(old.node.id(), "?", null), "frozen") && refuses(() -> old.node.post("אני", null), "frozen"), "אי אפשר לשלוח למוקפא, והוא לא יכול לשלוח");
        ok(a.node.chat(old.node.id(), 9).length() == 1, "ההודעות הישנות נשארו");
        Frozen.set(adm.node, old.node.id(), "", false);
        PingTests.meet(adm, a, 400);
        ok(!person(a, old.node.id()).optBoolean("frz") && a.node.dm(old.node.id(), "חזרת", null) != null, "המנהל יכול לבטל");
    }

    private static void statuses(String code) throws Exception {
        PingTests.Phone a = phone(code, "א"), b = phone(code, "ב");
        long now = System.currentTimeMillis();
        Env fresh = a.node.status("עכשיו", null, 2, new JSONObject().put("c", 3).put("z", 99).put("zz", 5));
        Env ending = at(a, "st", now - Node.STATUS_LIFE + 3 * 60_000, new JSONObject().put("x", "עוד רגע נגמר").put("bg", 1));
        Env over = at(a, "st", now - 2 * Keep.DAY, new JSONObject().put("x", "שלשום").put("bg", 1));
        Env ancient = at(a, "st", now - 9 * Keep.DAY, new JSONObject().put("x", "ישן מאוד").put("bg", 1));
        PingTests.meet(a, b, 400);
        b.node.tidy(now);
        JSONObject v = b.node.view();
        String st = v.getJSONArray("statuses").toString(), old = v.getJSONArray("old").toString();
        ok(st.contains(fresh.key()) && !old.contains(fresh.key()), "סטטוס חדש לא מופיע בקבוצת סטטוס");
        ok(st.contains(ending.key()) && old.contains(ending.key()), "5 דקות לפני הסוף הוא מופיע גם בקבוצה");
        ok(!st.contains(over.key()) && old.contains(over.key()), "אחרי 24 שעות הוא רק בקבוצה, גם אצל מי שקיבל אותו באיחור");
        ok(!old.contains(ancient.key()) && b.node.byKey(ancient.key()) == null, "אחרי שבוע הוא נמחק באמת");
        JSONObject sty = b.node.view().getJSONArray("statuses").getJSONObject(0).getJSONArray("items").getJSONObject(0).getJSONObject("sty");
        ok(sty.getInt("c") == 3 && sty.getInt("z") == 4 && !sty.has("zz"), "עיצוב הטקסט עובר, וערך משונה נחתך לתחום");
        ok(refuses(() -> b.node.like(over.key(), true), "no status"), "אין לייקים אחרי 24 שעות");
        a.node.delete(over.key());
        PingTests.meet(a, b, 400);
        ok(!b.node.view().getJSONArray("old").toString().contains(over.key()), "סטטוס שנמחק יורד גם מהקבוצה");
        Env snd = a.node.soundStatus("", U.b64(new byte[9000]), 12, "11112222", "שיר.mp3", 0);
        PingTests.meet(a, b, 400);
        ok(b.node.view().getJSONArray("statuses").toString().contains("\"vo\":12") && b.node.image(snd.key()) != null, "סטטוס עם שמע מגיע");
    }

    private static void wiped(String code, Keys adminK) throws Exception {
        PingTests.Phone adm = new PingTests.Phone(adminK, code), a = phone(code, "א"), x = phone(code, "נמחק");
        adm.node.open("ישיבה"); adm.node.profile("מנהל", "");
        PingTests.meet(adm, a, 400); PingTests.meet(adm, x, 400); PingTests.meet(a, x, 400);
        Env g = x.node.createGroup("קבוצה", Arrays.asList(a.node.id()));
        Env m = x.node.post("בישיבה", null), d = x.node.dm(a.node.id(), "פרטי", null);
        PingTests.meet(a, x, 400);
        a.node.dm(x.node.id(), "תשובה", null);
        ok(refuses(() -> a.node.wipe(x.node.id()), "not admin") && refuses(() -> adm.node.wipe(adm.node.id()), "not this one"), "רק המנהל מוחק משתמש, ולא את עצמו");
        adm.node.wipe(x.node.id());
        PingTests.meet(adm, a, 400);
        JSONArray chats = a.node.view().getJSONArray("chats");
        boolean dm = false, grp = false;
        for (int i = 0; i < chats.length(); i++) { String id = chats.getJSONObject(i).getString("id"); dm |= id.equals(x.node.id()); grp |= id.startsWith("g:"); }
        ok(person(a, x.node.id()) == null && a.node.byKey(m.key()) == null && a.node.byKey(d.key()) == null && !dm && a.node.chat(x.node.id(), 9).length() == 0, "משתמש שנמחק: ההודעות והצ'אט נמחקו באמת");
        ok(grp && a.node.byKey(g.key()) != null && a.node.view().getJSONArray("groups").getJSONObject(0).getJSONArray("m").length() == 1, "קבוצה שהוא פתח נשארת, והוא לא ברשימה");
        x.node.post("אחרי", null);
        PingTests.meet(x, a, 400);
        ok(PingTests.main(a).length() == 0, "ומה שהוא כותב אחר כך לא מתקבל");
    }

    private static void premium(String code, Keys adminK) throws Exception {
        PingTests.Phone adm = new PingTests.Phone(adminK, code), star = phone(code, "כוכב");
        adm.node.open("ישיבה"); adm.node.profile("מנהל", "");
        adm.node.premium = new Premium(null);
        PingTests.meet(adm, star, 400);
        Env st = star.node.status("שלום", null, 0);
        star.node.like(st.key(), true); // for himself
        PingTests.Phone[] f = { phone(code, "1"), phone(code, "2"), phone(code, "3") };
        for (PingTests.Phone p : f) { PingTests.meet(star, p, 400); p.node.like(st.key(), true); PingTests.meet(star, p, 400); }
        f[2].node.like(st.key(), false);
        PingTests.meet(star, f[2], 400);
        // the status itself is long gone when the admin's phone meets anyone
        Env gone = star.node.byKey(st.key());
        star.node.store.drop(gone);
        PingTests.meet(star, adm, 400);
        long now = System.currentTimeMillis();
        ok(adm.node.byKey(st.key()) == null && adm.node.premium.count(adm.node, now) && adm.node.premium.counts().optInt(star.node.id()) == 2, "לבבות נספרים גם כשהסטטוס לא הגיע למנהל; לב לעצמי ולב שבוטל לא");
        ok(!adm.node.premium.count(adm.node, now) && adm.node.premium.counts().optInt(star.node.id()) == 2, "ספירה חוזרת לא סופרת פעמיים");
        ok(adm.node.premium.from(star.node.id()).length() == 2, "המנהל רואה ממי הגיעו");
        adm.node.premium.set(2, new JSONObject().put("pins", false));
        ok(adm.node.premium.tell(adm.node, now, true) != null && adm.node.premium.tell(adm.node, now, false) == null, "המספרים נשלחים פעם אחת");
        at(f[0], "prem", now, new JSONObject().put("need", 1).put("v", new JSONArray().put(f[0].node.id())).put("c", new JSONObject()));
        PingTests.meet(adm, f[0], 400);
        JSONObject v = f[0].node.view().getJSONObject("premium");
        ok(v.getJSONArray("v").length() == 2 && adm.node.id().equals(v.getJSONArray("v").getString(0)) && star.node.id().equals(v.getJSONArray("v").getString(1)) && v.getInt("need") == 2 && !v.getJSONObject("ex").getBoolean("pins"), "כולם רואים את הווי הכחול (למנהל מייד), ומי שמזייף לא מקבל אותו");
        PingTests.meet(adm, star, 400);
        ok(star.node.view().getJSONObject("premium").getInt("mine") == 2, "כל אחד רואה כמה לייקים יש לו");
        // two months later the hearts are gone from the phones, and the number stays
        for (Env e : adm.node.store.all()) if ("lk".equals(e.y)) adm.node.store.drop(e);
        adm.node.premium.count(adm.node, now + 70 * Keep.DAY);
        ok(adm.node.premium.counts().optInt(star.node.id()) == 2 && adm.node.premium.saved().getJSONObject("live").length() == 0, "הסכום נשאר גם אחרי שהלייקים עצמם נמחקו");
        Premium again = new Premium(null); // the admin on a new phone, from his backup
        adm.node.premium = again;
        again.count(adm.node, now);
        ok(again.counts().optInt(star.node.id()) == 2 && again.need() == 2, "מנהל שהחזיר את החשבון ממשיך מאותו מספר");
        again.mark(star.node.id(), -1);
        ok(again.tell(adm.node, now, false) != null && adm.node.view().getJSONObject("premium").getJSONArray("v").length() == 1, "המנהל יכול לבטל וי כחול");
        Env st2 = star.node.status("עוד", null, 0);
        PingTests.meet(star, f[0], 400);
        f[0].node.like(st2.key(), true);
        PingTests.meet(f[0], adm, 400);
        again.count(adm.node, now + 5000);
        boolean had = again.counts().optInt(star.node.id()) == 3;
        again.cancel(star.node.id(), f[0].node.id());
        again.count(adm.node, now + 6000);
        boolean one = again.counts().optInt(star.node.id()) == 2;
        again.cancel(star.node.id(), "");
        again.count(adm.node, now + 7000);
        ok(had && one && again.counts().optInt(star.node.id()) == 0, "המנהל מבטל לייקים, של אחד או את כולם, והם לא חוזרים");
    }

    private static void info(String code, Keys adminK) throws Exception {
        PingTests.Phone adm = new PingTests.Phone(adminK, code), a = phone(code, "א"), b = phone(code, "ב");
        adm.node.open("ישיבה");
        PingTests.meet(adm, a, 400);
        ok(refuses(() -> Info.book(a.node, new JSONArray()), "not admin"), "רק המנהל עורך את האלפון");
        Info.book(adm.node, new JSONArray().put(new JSONObject().put("n", "ישן").put("p", "1")));
        Info.book(adm.node, new JSONArray().put(new JSONObject().put("n", "פיצה").put("p", "03-123<b>4567").put("c", "אוכל")).put(new JSONObject().put("n", "בלי מספר")));
        Env ev = Info.event(a.node, "2027-01-20", "חתונה של משה");
        ok(refuses(() -> Info.event(a.node, "2027-13-20", "x"), "bad date"), "תאריך לא אפשרי נדחה");
        PingTests.meet(adm, a, 400); PingTests.meet(a, b, 400);
        JSONObject v = b.node.view().getJSONObject("info");
        ok(v.getJSONArray("book").length() == 1 && "03-1234567".equals(v.getJSONArray("book").getJSONObject(0).getString("p")), "האלפון החדש מחליף את הישן, והמספר נקי");
        ok(v.getJSONArray("cal").length() == 1 && "2027-01-20".equals(v.getJSONArray("cal").getJSONObject(0).getString("d")), "אירוע מגיע לכולם");
        ok(refuses(() -> b.node.delete(ev.key()), "not allowed"), "מי שלא הוסיף לא יכול למחוק אירוע");
        adm.node.delete(ev.key());
        PingTests.meet(adm, b, 400);
        ok(b.node.view().getJSONObject("info").getJSONArray("cal").length() == 0, "המנהל מוחק אירוע אצל כולם");
    }

    private static void files(String code) throws Exception {
        PingTests.Phone a = phone(code, "א"), b = phone(code, "ב");
        PingTests.meet(a, b, 400);
        String data = U.b64(U.rnd(100 * 1024));
        Env f = a.node.file(b.node.id(), data, "../סיכום.pdf", "");
        PingTests.meet(a, b, 400);
        JSONObject m = PingTests.find(b.node.chat(a.node.id(), 9), f.key());
        ok(".._סיכום.pdf".equals(m.getString("fn")) && !m.getBoolean("img") && data.equals(b.node.image(f.key())), "מסמך של 100KB מגיע שלם, ובשם אין נתיב");
        ok(refuses(() -> a.node.file(b.node.id(), U.b64(new byte[103 * 1024]), "a.pdf", ""), "file too big"), "מסמך גדול מדי נדחה");
        ok(refuses(() -> a.node.file(b.node.id(), "AAAA", "game.APK", ""), "bad file"), "אפליקציות לא נשלחות כמסמך");
    }

    private static Env.Pics memory() {
        final Map<String, String> m = new HashMap<>();
        return new Env.Pics() {
            public void put(String k, String p) { m.put(k, p); }
            public String get(String k) { return m.get(k); }
            public void drop(String k) { m.remove(k); }
        };
    }

    private static void backup(String code) throws Exception {
        PingTests.Phone a = phone(code, "א"), b = phone(code, "ב");
        a.node.store.setPics(memory());
        PingTests.meet(a, b, 400);
        String img = U.b64(U.rnd(30_000));
        Env pic = a.node.send(b.node.id(), "תמונה", img, null);
        for (int i = 0; i < 40; i++) a.node.post("הודעה " + i + " " + text(4000), null);
        final int[] has = { -1 };
        // who holds my backup: from what the phones tell each other anyway
        int seq = a.node.backup(Backup.lock("סיסמה123", a.node.net)).s;
        java.util.ArrayDeque<Object[]> wire = new java.util.ArrayDeque<>();
        Sync[] s = new Sync[2];
        for (int i = 0; i < 2; i++) {
            final int me = i;
            Node n = i == 0 ? a.node : b.node;
            s[i] = new Sync(n.store, n.id(), "n" + i, i == 0, new Sync.Out() {
                public void send(byte[] m) { wire.add(new Object[] { 1 - me, m }); }
                public void finished(boolean ok, String why) { }
            }, new Sync.Arrived() {
                public void got(java.util.List<Env> f, String from) { }
                public void has(String user, int upTo) { if (me == 0 && user.equals(b.node.id())) has[0] = upTo; }
            });
        }
        s[0].start();
        while (!wire.isEmpty()) { Object[] w = wire.poll(); s[(Integer) w[0]].onMessage((byte[]) w[1]); }
        ok(has[0] >= seq && a.node.backupSeq() == seq && b.node.store.max(a.node.id()) >= seq, "הטלפון יודע שהחבר קיבל את הגיבוי");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        BackupFile.write(out, "סיסמה123", a.node, new JSONObject().put(b.node.id(), 5L));
        byte[] f = out.toByteArray();
        ok(BackupFile.read(new ByteArrayInputStream(f), "לא נכון", memory()) == null, "קובץ גיבוי לא נפתח בסיסמה שגויה");
        ok(BackupFile.read(new ByteArrayInputStream(new byte[500]), "סיסמה123", memory()) == null, "קובץ אחר לא נחשב לגיבוי");
        boolean broken = false;
        try { BackupFile.read(new ByteArrayInputStream(Arrays.copyOf(f, f.length - 100)), "סיסמה123", memory()); } catch (Exception e) { broken = true; }
        ok(broken, "קובץ חתוך לא נפתח חלקית");
        BackupFile.Opened o = BackupFile.read(new ByteArrayInputStream(f), " סיסמה123", memory());
        Node n = new Node(o.keys, o.net, o.store);
        ok(n.id().equals(a.node.id()) && n.chat(Node.MAIN, 500).length() == 40 && img.equals(n.image(pic.key())) && o.read.getLong(b.node.id()) == 5, "קובץ הגיבוי מחזיר חשבון, צ'אטים ותמונות (" + f.length / 1024 + "KB)");
        ok(!new String(f, "ISO-8859-1").contains(a.node.keys.privB64()), "המפתח לא גלוי בקובץ");
        Env after = n.post("אחרי ההחזרה", null);
        PingTests.Phone back = new PingTests.Phone(o.keys, o.store);
        PingTests.meet(back, b, 400);
        ok(PingTests.has(PingTests.main(b), after.key()), "אחרי ההחזרה הודעות חדשות מגיעות לחברים");
    }

    private static void accounts(String code) throws Exception {
        PingTests.Phone a = phone(code, "א"), friend = phone(code, "חבר");
        Accounts acc = new Accounts(null);
        Keys k2 = Keys.create();
        acc.add(a.node.keys, "א", "1234");
        acc.add(k2, "ב", "5678");
        ok(refuses(() -> { acc.add(Keys.create(), "ג", "12"); return null; }, "short code"), "קוד קצר נדחה");
        ok(!acc.saved().toString().contains(k2.privB64()), "המפתח של כל חשבון נעול");
        Accounts saved = new Accounts(new JSONArray(acc.saved().toString()));
        long now = 1_000_000;
        ok(saved.open(k2.id, "1234", now) == null && saved.open(k2.id, "5678", now).id.equals(k2.id), "כל אחד נכנס רק עם הקוד שלו");
        Node second = new Node(k2, a.node.net, a.node.store); // the same phone, the same store
        second.profile("ב", "");
        PingTests.meet(a, friend, 400);
        friend.node.dm(k2.id, "רק לב", null);
        PingTests.meet(a, friend, 400);
        ok(second.chat(friend.node.id(), 9).length() == 1 && a.node.chat(friend.node.id(), 9).length() == 0, "הטלפון אוסף לכולם, וכל אחד רואה רק את שלו");
        for (int i = 0; i < 5; i++) saved.open(k2.id, "0000", now);
        ok(refuses(() -> saved.open(k2.id, "5678", now + 10), "wait") && saved.open(k2.id, "5678", now + 61_000) != null, "אחרי 5 קודים שגויים מחכים דקה");
        saved.changeCode(k2, "9999");
        ok(saved.open(k2.id, "5678", now + 70_000) == null && saved.open(k2.id, "9999", now + 70_000) != null, "החלפת קוד");
    }
}
