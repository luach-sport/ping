package com.luachsport.ping;

import java.util.ArrayList;
import java.util.List;

/** What is special about Lite: 20-byte pieces, letting go in the middle, and reading announcements by hand. */
public final class LiteTests {
    private static long clock;
    private static int hangUps;

    /** Lite connects to a regular phone. One piece each way every "step" ms, and Lite lets go by the rule of Turns. */
    private static String meet(PingTests.Phone lite, PingTests.Phone other, int step) {
        final Outbox[] box = { new Outbox(), new Outbox() };
        final Sync[] s = new Sync[2];
        final Chunks.Joiner[] join = { new Chunks.Joiner(), new Chunks.Joiner() };
        final int[] left = { 0 };
        final String[] end = { null };
        for (int i = 0; i < 2; i++) {
            final int me = i;
            PingTests.Phone p = i == 0 ? lite : other;
            s[i] = new Sync(p.node.store, p.node.id(), p.nodeId, i == 0, new Sync.Out() {
                @Override public void send(byte[] m) { send(m, null); }
                @Override public void send(byte[] m, Runnable arrived) { List<byte[]> l = Chunks.split(m, 20); if (me == 0) left[0] += l.size(); box[me].add(l, arrived); }
                @Override public void finished(boolean ok, String why) { if (me == 0) box[0].whenEmpty(() -> end[0] = why); }
            }, (fresh, from) -> p.got.addAll(fresh));
        }
        long started = clock;
        s[0].start();
        while (end[0] == null && clock - started < Turns.SESSION_MAX) {
            clock += step;
            for (int i = 0; i < 2 && end[0] == null; i++) {
                byte[] c = box[i].next();
                if (c == null) continue;
                box[i].took();
                int to = 1 - i;
                byte[] whole = s[to].isOver() ? null : join[to].feed(c);
                if (whole != null) s[to].onMessage(whole);
                if (i == 0) left[0]--;
                box[i].arrived();
                if (to == 0 && whole != null && !s[0].isOver() && Turns.letGo(started, clock, true, left[0] == 0)) { end[0] = "more later"; hangUps++; }
            }
        }
        for (Sync x : s) if (!x.isOver()) x.stop(false, "hung up");
        return end[0];
    }

    private static byte[] ad(String hex) { byte[] b = U.unhex(hex.replace(" ", "")), r = new byte[62]; System.arraycopy(b, 0, r, 0, b.length); return r; }

    static void run() throws Exception {
        System.out.println("פינג לייט");
        byte[] key = U.rnd(32), plain = U.rnd(500);
        PingTests.check(java.util.Arrays.equals(plain, U.open(key, U.seal(key, plain))), "הצפנה AES-GCM הלוך וחזור (" + Gcm.spec(new byte[40]).getClass().getSimpleName() + ")");

        String srv = "cbb80da5d50fdfa27d4f79c00100f6ee";
        AdRecord a = AdRecord.read(ad("020102 1107" + srv));
        PingTests.check(a.ping && a.details == null, "מזהה טלפון עם פינג גם בלי הפרטים");
        a = AdRecord.read(ad("020102 1107" + srv + " 11ff 7e0f 0102030405060708090a0b0c000c"));
        PingTests.check(a.ping && a.details != null && a.details.length == 14 && a.details[0] == 1 && a.details[13] == 12, "קורא את הפרטים (רשת, טלפון, מה יש בו)");
        byte[] two = new byte[62];
        System.arraycopy(U.unhex("0201021107" + srv), 0, two, 0, 21);
        System.arraycopy(U.unhex("11ff7e0f0102030405060708090a0b0c000c"), 0, two, 31, 18);
        a = AdRecord.read(two);
        PingTests.check(a.ping && a.details != null, "קורא גם כשהחלק השני מתחיל אחרי 31 בתים");
        a = AdRecord.read(ad("020102 11ff 4c00 0102030405060708090a0b0c000c"));
        PingTests.check(!a.ping && a.details == null, "מכשיר אחר לא מתבלבל עם פינג");
        java.util.Random rnd = new java.util.Random(7);
        for (int i = 0; i < 20_000; i++) { byte[] b = new byte[rnd.nextInt(70)]; rnd.nextBytes(b); AdRecord.read(b); }
        AdRecord.read(null);
        PingTests.check(true, "20,000 שידורים של זבל לא מפילים");

        Keys admin = Keys.create();
        String code = Net.newCode(admin.pubDer);
        PingTests.Phone reg = new PingTests.Phone(admin, code), lite = new PingTests.Phone(Keys.create(), code), lite2 = new PingTests.Phone(Keys.create(), code);
        reg.node.profile("מנהל", "");
        lite.node.profile("לייט", "");
        lite2.node.profile("לייט ב", "");
        for (int i = 0; i < 60; i++) reg.node.post("הודעה מספר " + i, null);
        lite.node.post("שלום מלייט", null);
        clock = 0;
        String end = meet(lite, reg, 15);
        PingTests.check("done".equals(end) || "more later".equals(end), "מפגש בחתיכות של 20 בייט: " + end + " (" + clock / 1000 + " שניות)");
        for (int i = 0; i < 20 && !java.util.Arrays.equals(lite.node.store.digest(), reg.node.store.digest()); i++) { clock += Turns.BREATHE; meet(lite, reg, 15); }
        PingTests.check(java.util.Arrays.equals(lite.node.store.digest(), reg.node.store.digest()), "60 הודעות עברו, ולשניהם יש אותו הדבר");
        PingTests.check(PingTests.main(reg).toString().contains("שלום מלייט"), "הודעה מלייט הגיעה לטלפון רגיל");

        reg.node.post("תמונה", U.b64(U.rnd(60_000)));
        reg.node.post("ואחריה טקסט", null);
        long from = clock;
        hangUps = 0;
        int n = 0;
        while (!java.util.Arrays.equals(lite.node.store.digest(), reg.node.store.digest()) && n++ < 30) { meet(lite, reg, 15); clock += Turns.BREATHE; }
        PingTests.check(java.util.Arrays.equals(lite.node.store.digest(), reg.node.store.digest()), "תמונה של 60KB עוברת ללייט (" + (clock - from) / 1000 + " שניות, ניתוקים באמצע: " + hangUps + ")");

        for (int i = 0; i < 4; i++) reg.node.post("עוד תמונה", U.b64(U.rnd(60_000)));
        n = 0;
        hangUps = 0;
        while (!java.util.Arrays.equals(lite.node.store.digest(), reg.node.store.digest()) && n++ < 30) { meet(lite, reg, 15); clock += Turns.BREATHE; }
        PingTests.check(hangUps > 0 && java.util.Arrays.equals(lite.node.store.digest(), reg.node.store.digest()), "4 תמונות: לייט מנתק באמצע (" + hangUps + " פעמים), חוזר, והכול מגיע");

        lite.node.post("מלייט ללייט", null);
        meet(lite, reg, 15);
        for (int i = 0; i < 10 && !java.util.Arrays.equals(lite2.node.store.digest(), reg.node.store.digest()); i++) { meet(lite2, reg, 15); clock += Turns.BREATHE; }
        PingTests.check(PingTests.main(lite2).toString().contains("מלייט ללייט"), "מלייט ללייט, דרך טלפון רגיל באמצע");

        PingTests.Phone stranger = new PingTests.Phone(Keys.create(), Net.newCode(Keys.create().pubDer));
        PingTests.check(!"done".equals(meet(stranger, reg, 15)) && stranger.got.isEmpty(), "רשת אחרת: כלום לא עובר");

        PingTests.check(!Turns.letGo(0, 80_000, true, false) && !Turns.letGo(0, 80_000, false, true) && !Turns.letGo(0, 70_000, true, true) && Turns.letGo(0, 80_000, true, true), "מנתק בנימוס רק בין הודעות, ורק כשהכול שלי הגיע");
        PingTests.check(Turns.restFor(true, true, 0) < Turns.restFor(false, true, 0) && Turns.restFor(false, true, 0) < Turns.restFor(false, false, 0), "פחות חיפוש כשהמסך כבוי");
    }

    public static void main(String[] args) throws Exception {
        run();
        System.out.println(PingTests.passed + " עברו, " + PingTests.failed + " נכשלו");
        System.exit(PingTests.failed == 0 ? 0 : 1);
    }
}
