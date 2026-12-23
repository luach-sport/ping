package com.luachsport.ping;

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.json.JSONObject;

/**
 * Meetings the way Bluetooth really does them: one piece at a time takes time, and the phone that started hangs up.
 * And a room full of phones, with the real rules of Approach and Pace.
 */
final class Meetings {
    private static long clock;

    /** a connects to b. patient = hang up only when everything arrived (Outbox); false = 300ms after the Sync ended (1.3). */
    private static void meet(PingTests.Phone a, PingTests.Phone b, boolean patient, int breakAfter) {
        final Outbox[] box = { new Outbox(), new Outbox() };
        final Sync[] s = new Sync[2];
        final long[] hangUp = { Long.MAX_VALUE };
        final Chunks.Joiner[] join = { new Chunks.Joiner(), new Chunks.Joiner() };
        for (int i = 0; i < 2; i++) {
            final int me = i;
            PingTests.Phone p = i == 0 ? a : b;
            s[i] = new Sync(p.node.store, p.node.id(), p.nodeId, i == 0, new Sync.Out() {
                @Override public void send(byte[] m) { send(m, null); }
                @Override public void send(byte[] m, Runnable arrived) { box[me].add(Chunks.split(m, 512), arrived); }
                @Override public void finished(boolean ok, String why) {
                    if (me != 0) return;
                    if (patient) box[0].whenEmpty(() -> hangUp[0] = clock + 300); else hangUp[0] = clock + 300;
                }
            }, (fresh, from) -> p.got.addAll(fresh)).withUpdates(p.upd);
        }
        s[0].start();
        for (int step = 0; clock < hangUp[0] && step != breakAfter && step < 200_000; step++) {
            clock += 15;
            for (int i = 0; i < 2; i++) {
                byte[] c = box[i].next();
                if (c == null) continue;
                box[i].took();
                int to = 1 - i;
                if (!s[to].isOver()) { byte[] whole = join[to].feed(c); if (whole != null) s[to].onMessage(whole); }
                box[i].arrived();
            }
        }
    }

    static void run(String code) throws Exception {
        File tmp = java.nio.file.Files.createTempDirectory("ping-meet").toFile();
        byte[] apk = U.rnd(3_100_000);
        File f5 = new File(tmp, "5.apk"), f3 = new File(tmp, "3.apk");
        java.nio.file.Files.write(f5.toPath(), apk);
        java.nio.file.Files.write(f3.toPath(), new byte[1000]);

        PingTests.Phone giver = new PingTests.Phone(Keys.create(), code), taker = new PingTests.Phone(Keys.create(), code);
        giver.upd = new UpdateFiles(new File(tmp, "g"), 5, f5, (f, v) -> true, null);
        taker.upd = new UpdateFiles(new File(tmp, "t"), 3, f3, (f, v) -> true, null);
        clock = 0;
        for (int i = 0; i < 30; i++) { meet(giver, taker, false, -1); clock += 4000; }
        PingTests.check(taker.upd.readyVersion() == 0 && taker.upd.getting() == null, "(כך זה נתקע ב-1.3: השולח מתחבר ומנתק מוקדם, ושום דבר לא מגיע)");
        PingTests.check(giver.upd.lastSent().getLong("o") == 0, "האחוז של השולח הוא מה שבאמת הגיע, לא מה שחיכה לצאת");

        clock = 0;
        meet(giver, taker, true, 600); // the phones walked apart in the middle
        JSONObject g = taker.upd.getting();
        PingTests.check(g != null && g.getLong("o") > 0 && giver.upd.lastSent().getLong("o") <= g.getLong("o") + Sync.UPDATE_PIECE, "נקטע באמצע: מה שהגיע נשמר, והאחוז אצל השולח אמיתי");
        int n = 1;
        while (taker.upd.readyVersion() < 5 && n < 40) { meet(giver, taker, true, -1); clock += 4000; n++; }
        PingTests.check(taker.upd.readyVersion() == 5 && n <= 7 && clock < 5 * 60_000, "עדכון של 3MB עובר גם כשהשולח הוא שמתחבר (" + clock / 1000 + " שניות)");
        PingTests.check(Arrays.equals(apk, java.nio.file.Files.readAllBytes(taker.upd.readyFile().toPath())), "והקובץ זהה למקור");
        PingTests.check(giver.upd.lastSent().getLong("o") == apk.length, "בסוף השולח רואה 100%");

        PingTests.Phone w = new PingTests.Phone(Keys.create(), code), r = new PingTests.Phone(Keys.create(), code);
        w.node.post("תמונה", U.b64(U.rnd(60_000)));
        meet(w, r, true, -1);
        PingTests.check(r.got.size() == 1, "תמונה עוברת במפגש אחד גם כשמי ששלח אותה הוא שמתחבר");

        receipts(code);
        rules();
        room();
    }

    /** ✓✓ wait and go out together. */
    private static void receipts(String code) throws Exception {
        PingTests.Phone a = new PingTests.Phone(Keys.create(), code), b = new PingTests.Phone(Keys.create(), code);
        a.node.profile("א", ""); b.node.profile("ב", "");
        PingTests.meet(a, b, 400);
        Env[] m = new Env[3];
        for (int i = 0; i < 2; i++) m[i] = a.node.dm(b.node.id(), "הודעה " + i, null);
        PingTests.meet(a, b, 400);
        b.node.markRead(a.node.id(), System.currentTimeMillis()); // saw what got here until now
        Thread.sleep(5);
        m[2] = a.node.dm(b.node.id(), "הודעה 2", null);
        PingTests.meet(a, b, 400);
        int before = b.node.store.max(b.node.id());
        b.node.receipts();
        b.node.readReceipts();
        PingTests.check(b.node.store.max(b.node.id()) == before + 2 && b.node.receipts() == null, "אישורים של כמה הודעות יוצאים יחד, פעם אחת");
        PingTests.meet(a, b, 400);
        JSONObject first = PingTests.find(a.node.chat(b.node.id(), 50), m[0].key()), last = PingTests.find(a.node.chat(b.node.id(), 50), m[2].key());
        PingTests.check(first.getBoolean("read") && last.getBoolean("got") && !last.getBoolean("read"), "כחול רק על מה שנקרא באמת");
        b.node.markRead(a.node.id(), System.currentTimeMillis() + 1000);
        PingTests.check(b.node.readReceipts() != null, "ומה שנקרא אחר כך מקבל אישור משלו");
        PingTests.check(b.node.readReceipts() == null, "אישור קריאה לא נשלח פעמיים");
    }

    private static void rules() {
        long h = 3600_000L, now = 100 * h;
        PingTests.check(Pace.restFor(false, true) > Pace.restFor(false, false) && !Pace.quiet(true, true, h) && !Pace.quiet(false, false, h)
            && !Pace.quiet(false, true, 1000) && Pace.quiet(false, true, h), "חיפוש חסכוני רק כשהמסך כבוי, אין חדש, והטלפון יודע להכריז על עצמו");
        PingTests.check(Pace.closedFor(now - 5 * h, 0, now) == 5 * h, "הטלפון סגר את פינג ל-5 שעות: מדווח");
        PingTests.check(Pace.closedFor(now - 600_000, 0, now) == 0 && Pace.closedFor(0, 0, now) == 0 && Pace.closedFor(now + h, 0, now) == 0, "הפסקה קצרה, התקנה ראשונה או שעון שזז: לא מדווח");
        PingTests.check(Pace.closedFor(now - 25 * h, now - 60_000, now) == 0, "הטלפון היה כבוי (שבת) ופינג עלה איתו: לא מדווח");
        PingTests.check(Pace.closedFor(now - 25 * h, now - 3 * h, now) == 3 * h, "הטלפון נדלק ופינג לא עלה איתו: מדווח");
    }

    // ---------- a room ----------
    private static final class P { byte[] d = { 0 }; Approach<Integer> a; int client = -1, serving; boolean fails; long end, pumpAt; double phase; }

    /** One message in a room of n phones, app closed. Returns {seconds until all have it, connections}. */
    private static double[] room(int n, long seed) {
        Random r = new Random(seed);
        P[] p = new P[n];
        for (int i = 0; i < n; i++) {
            P x = p[i] = new P();
            x.phase = r.nextDouble() * 22_000;
            x.a = new Approach<>(new Approach.Mine() { public byte[] digest() { return x.d; } public int version() { return 1; } }, r);
        }
        long t0 = 1_000_000;
        for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) if (i != j) p[i].a.seen("" + j, j, p[j].d, 1, t0 - 5_000);
        p[0].d = new byte[] { 1 };
        p[0].a.changed(t0);
        int conns = 0, left = n - 1;
        long all = 0;
        for (long t = t0; t < t0 + 600_000; t += 100) {
            for (int i = 0; i < n; i++) {
                final int me = i;
                P x = p[i];
                if ((t - t0 + x.phase) % 22_000 < 8_000) for (int j = 0; j < n; j++) if (j != i && r.nextDouble() < 0.05) x.a.seen("" + j, j, p[j].d, 1, t);
                if (x.client >= 0 && t >= x.end) {
                    P y = p[x.client];
                    y.serving--;
                    boolean gx = x.d[0] == 0 && y.d[0] == 1, gy = y.d[0] == 0 && x.d[0] == 1;
                    if (!x.fails && gx) x.d = y.d; else if (!x.fails && gy) y.d = x.d;
                    x.a.met("" + x.client, !x.fails, t);
                    y.a.met("" + i, !x.fails, t);
                    if (!x.fails && gx) { x.a.changed(t); left--; }
                    if (!x.fails && gy) { y.a.changed(t); left--; }
                    if (left == 0 && all == 0) all = t;
                    x.client = -1;
                    x.pumpAt = t + 300;
                }
                if (x.client < 0 && t >= x.pumpAt) {
                    Approach.Near<Integer> k = x.a.next(t, node -> p[Integer.parseInt(node)].client == me);
                    if (k == null) continue;
                    conns++;
                    x.client = k.dev;
                    P y = p[k.dev];
                    x.fails = r.nextDouble() < (++y.serving > 3 ? 0.6 : 0.08);
                    x.end = t + (x.fails ? 5_000 : 1_600 + 300 * y.serving);
                }
            }
            if (all > 0 && t > all + 60_000) break;
        }
        return new double[] { all == 0 ? 600 : (all - t0) / 1000.0, conns };
    }

    private static void room() {
        for (int n : new int[] { 2, 3, 10, 30 }) {
            double s = 0, c = 0, worst = 0;
            for (int i = 0; i < 40; i++) { double[] v = room(n, i * 31 + n); s += v[0] / 40; c += v[1] / 40; worst = Math.max(worst, v[0]); }
            PingTests.check(worst < 60 && c < n * 3.2, n + " טלפונים בחדר: הודעה אצל כולם תוך " + Math.round(s) + " שניות בממוצע (הכי לאט " + Math.round(worst) + "), " + Math.round(c) + " חיבורים");
        }
    }
}
