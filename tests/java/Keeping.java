package com.luachsport.ping;

import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Old and deleted things really go away, and phones still agree afterwards. */
final class Keeping {
    private static PingTests.Phone phone(String code, String name) throws Exception {
        PingTests.Phone p = new PingTests.Phone(Keys.create(), code);
        p.node.store.setPics(new PicFiles(Files.createTempDirectory("ping-pics").toFile()));
        p.node.profile(name, "");
        return p;
    }

    /** Writes as if it happened `ago` milliseconds ago. */
    private static Env old(PingTests.Phone p, String type, long ago, JSONObject c) {
        Env e = Env.make(p.node.keys, p.node.net, p.node.store.max(p.node.id()) + 1, System.currentTimeMillis() - ago, type, "", p.node.net.key, c);
        p.node.store.add(e, false);
        return e;
    }

    private static boolean same(PingTests.Phone a, PingTests.Phone b) { return java.util.Arrays.equals(a.node.store.digest(), b.node.store.digest()); }

    private static void check(boolean ok, String what) { PingTests.check(ok, what); }

    private static void meet(PingTests.Phone a, PingTests.Phone b) { PingTests.meet(a, b, 400); }

    static void run(String code, Keys adminK) throws Exception {
        long now = System.currentTimeMillis();
        PingTests.Phone a = phone(code, "א"), b = phone(code, "ב"), c = phone(code, "ג");
        String img = U.b64(U.rnd(45_000));

        // a picture: smaller on the way, in a file and not in memory
        Env pic = a.node.post("עם תמונה", img);
        check(pic.json().toString().length() < 62_000, "תמונה של 45KB עוברת ב-60KB (היה 80KB)");
        meet(a, b);
        meet(b, c);
        check(img.equals(c.node.image(pic.key())) && "עם תמונה".equals(c.node.decode(c.node.byKey(pic.key())).getString("x")), "תמונה ששמורה בקובץ עוברת הלאה שלמה דרך טלפון באמצע");

        // deleting: the content is gone from every phone, also from the one in the middle
        a.node.delete(pic.key());
        meet(a, b);
        meet(b, c);
        Env atC = c.node.byKey(pic.key());
        check(atC.cut && atC.b.isEmpty() && c.node.image(pic.key()) == null && atC.line().toString().length() < 600, "הודעה שנמחקה: התוכן והתמונה נמחקו באמת בכל הטלפונים");
        check(PingTests.find(PingTests.main(c), pic.key()).getBoolean("del"), "ובצ'אט עדיין כתוב \"הודעה נמחקה\"");
        PingTests.Phone d = phone(code, "ד");
        meet(d, c);
        check(d.node.byKey(pic.key()) == null && d.node.store.max(a.node.id()) == c.node.store.max(a.node.id()) && same(c, d), "טלפון חדש לא מקבל את מה שנמחק, והם מסונכרנים");
        Env typo = a.node.post("סוד בטעות", null);
        Env ed = a.node.edit(typo.key(), "סוד בטעות 2");
        a.node.delete(typo.key());
        a.node.tidy(now);
        check(a.node.byKey(ed.key()) == null, "גם העריכות של הודעה שנמחקה נמחקות");

        // a status after its week in the "סטטוס" group, an old picture, an old text
        Env st = old(a, "st", 7 * Keep.DAY + 2 * Keep.HOUR, new JSONObject().put("x", "סטטוס").put("i", img));
        Env fresh = old(a, "st", 2 * Keep.HOUR, new JSONObject().put("x", "סטטוס חדש"));
        Env p31 = old(a, "post", 31 * Keep.DAY, new JSONObject().put("x", "").put("i", img));
        Env p29 = old(a, "post", 29 * Keep.DAY, new JSONObject().put("x", "").put("i", img));
        Env t31 = old(a, "post", 31 * Keep.DAY, new JSONObject().put("x", "טקסט"));
        Env t61 = old(a, "post", 61 * Keep.DAY, new JSONObject().put("x", "ישן"));
        meet(a, b);
        check(b.node.byKey(st.key()) != null, "לפני הניקוי הכל עובר כרגיל");
        a.node.tidy(now);
        check(a.node.byKey(st.key()) == null && a.node.byKey(fresh.key()) != null, "סטטוס שעבר לו שבוע נמחק באמת, וחדש נשאר");
        check(a.node.byKey(p31.key()) == null && a.node.byKey(p29.key()) != null, "תמונה נמחקת אחרי 30 יום");
        check(a.node.byKey(t31.key()) != null && a.node.byKey(t61.key()) == null, "הודעת טקסט נמחקת אחרי 60 יום");
        check(a.node.nameOf(a.node.id()).equals("א"), "השם נשאר תמיד");
        check(same(a, b), "טלפון שכבר ניקה ואחד שעוד לא: מסונכרנים, לא מתחברים סתם שוב ושוב");
        b.node.tidy(now);
        int n = a.node.store.count();
        meet(b, a);
        check(a.node.store.count() == n, "מה שנמחק לא חוזר מטלפון אחר");

        // a phone that was away while the others wrote and cleaned
        for (int i = 0; i < 5; i++) old(a, "st", 30 * Keep.HOUR, new JSONObject().put("x", "עבר " + i));
        Env later = a.node.post("אחרי הסטטוסים", null);
        old(a, "st", 30 * Keep.HOUR, new JSONObject().put("x", "אחרון"));
        a.node.tidy(now);
        meet(c, a);
        check(c.node.byKey(later.key()) != null && same(a, c), "טלפון שחזר אחרי זמן מדלג על מה שנמחק ומקבל את השאר");
        check("done".equals(PingTests.meet(c, a, 400)) && same(a, c), "ומפגש נוסף לא משנה כלום");

        // the file on the phone
        List<String> lines = new ArrayList<>();
        a.node.store.write(x -> lines.add(x.toString()));
        Store back = new Store(a.node.net);
        for (String l : lines) back.read(new JSONObject(l));
        check(java.util.Arrays.equals(back.digest(), a.node.store.digest()) && back.count() == a.node.store.count(), "הקובץ שנכתב מחדש נטען בדיוק אותו דבר");
        Env next = a.node.post("ממשיכים", null);
        check(next.s == back.max(a.node.id()) + 1, "המספור ממשיך גם אחרי מחיקה");

        // clocks
        PingTests.Phone ahead = phone(code, "שעון קדימה");
        meet(ahead, a);
        int had = ahead.node.store.count();
        ahead.node.tidy(now + 3 * 365 * Keep.DAY);
        check(ahead.node.byKey(next.key()) != null && ahead.node.byKey(t31.key()) != null && had > 5, "טלפון שהשעון שלו קפץ קדימה לא מוחק הכל");
        Env e1970 = Env.make(b.node.keys, b.node.net, b.node.store.max(b.node.id()) + 1, 5_000, "post", "", b.node.net.key, new JSONObject().put("x", "שעון מאופס"));
        b.node.store.add(e1970, false);
        meet(b, a);
        a.node.tidy(now);
        check(a.node.byKey(e1970.key()) != null, "הודעה מטלפון שהשעון שלו התאפס לא נמחקת מיד");

        // a person far behind gets everything in a few meetings, texts first
        PingTests.Phone many = phone(code, "הרבה"), neu = phone(code, "חדש");
        Env before = many.node.post("לפני התמונות", null);
        for (int i = 0; i < 40; i++) many.node.post("", img);
        Env afterText = b.node.post("טקסט של מישהו אחר", null);
        meet(many, b);
        for (int i = 0; i < 6; i++) meet(many, b);
        PingTests.meet(neu, b, 400);
        check(neu.node.byKey(before.key()) != null && neu.node.byKey(afterText.key()) != null && neu.node.store.max(many.node.id()) < many.node.store.max(many.node.id()),
            "מפגש ראשון של טלפון חדש: קודם כל הטקסטים, והתמונות בהמשך");
        int meetings = 1;
        while (!same(neu, b) && meetings++ < 20) meet(neu, b);
        check(same(neu, b) && meetings < 10, "אחרי כמה מפגשים קצרים הכל הגיע (" + meetings + ")");

        // a full phone: many people (each under the cap of one person)
        Store full = new Store(b.node.net);
        Env model = b.node.post("מלא", null);
        int people = 8, each = (Keep.MAX_ITEMS + 500) / people;
        for (int j = 0; j < people; j++) {
            String who = String.format("%032x", j + 1);
            for (int i = 1; i <= each; i++) {
                Env e = Env.fromLine(model.line(), null);
                e.a = who;
                e.s = i;
                e.t = now - ((long) (each - i) * people + j) * 1000L;
                full.add(e, true);
            }
        }
        full.tidy(now);
        check(full.count() == Keep.MAX_ITEMS && full.get(String.format("%032x", 1), 62) == null && full.get(String.format("%032x", 1), each) != null, "טלפון מלא מוחק את הישנות ביותר קודם");

        // one person who writes thousands (a changed app) can't push everyone else out
        Store flood = new Store(b.node.net);
        Env other = b.node.post("של מישהו אחר", null);
        flood.add(Env.fromLine(other.line(), null), true);
        for (int i = 1; i <= Keep.PER_PERSON + 3000; i++) {
            Env e = Env.fromLine(model.line(), null);
            e.a = String.format("%032x", 99);
            e.s = i;
            e.t = now - (Keep.PER_PERSON + 3000 - i) * 1000L;
            flood.add(e, true);
        }
        flood.tidy(now);
        check(flood.get(other.a, other.s) != null && flood.count() == Keep.PER_PERSON + 1, "מי שמציף: נשמרות רק " + Keep.PER_PERSON + " האחרונות שלו, ומה שכתבו אחרים נשאר");

        check(Net.of(code).key.length == 32 && java.util.Arrays.equals(Net.saved(code, U.b64(Net.of(code).key)).tag, Net.of(code).tag), "המפתח של הרשת נשמר בטלפון ולא מחושב כל פעם");
        long t0 = System.nanoTime();
        U.slow(U.utf("1"), U.utf("2"), Net.ROUNDS);
        System.out.println("    (חישוב המפתח כאן: " + (System.nanoTime() - t0) / 1_000_000 + " מילישניות)");
    }
}
