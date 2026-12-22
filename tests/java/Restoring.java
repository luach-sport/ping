package com.luachsport.ping;

import org.json.JSONArray;
import org.json.JSONObject;

/** Account backup: the app is deleted (or a new phone), and the same person comes back with the code and password. */
final class Restoring {
    private static boolean shows(PingTests.Phone p, String chat, String text) throws Exception {
        JSONArray a = p.node.chat(chat, 400);
        for (int i = 0; i < a.length(); i++) if (text.equals(a.getJSONObject(i).optString("x"))) return true;
        return false;
    }

    static void run(String code) throws Exception {
        Keys mineK = Keys.create();
        PingTests.Phone me = new PingTests.Phone(mineK, code), friend = new PingTests.Phone(Keys.create(), code);
        me.node.profile("יוסי", "שיעור ג");
        friend.node.profile("דוד", "שיעור ג");
        PingTests.meet(me, friend, 400);
        me.node.dm(friend.node.id(), "סוד בינינו", null);
        friend.node.dm(me.node.id(), "גם אני", null);
        me.node.post("שלום לכולם", null);
        Net net = Net.of(code);
        long t0 = System.nanoTime();
        Backup.Lock lock = Backup.lock("פינגווין7", net);
        long ms = (System.nanoTime() - t0) / 1_000_000;
        me.node.backup(lock);
        me.node.backup(lock); // a second backup replaces the first
        PingTests.meet(me, friend, 400);
        int bks = 0;
        for (Env e : friend.node.store.all()) if ("bk".equals(e.y)) bks++;
        PingTests.check(bks == 1 && Keep.life(friend.node.store.all().get(friend.node.store.all().size() - 1)) >= 0, "הגיבוי עבר לחבר, ורק האחרון נשמר");
        PingTests.check(me.node.backupAt() > 0, "רואים מתי נשמר הגיבוי");
        boolean leaks = false;
        for (Env e : friend.node.store.all()) if ("bk".equals(e.y)) { JSONObject c = e.content(net.key); leaks = c == null || c.toString().contains(mineK.privB64()); }
        PingTests.check(!leaks, "בגיבוי שאצל החבר אין את המפתח הגלוי");
        me.node.post("אחרי הגיבוי", null); // written by the old phone after the backup, before the app was deleted
        PingTests.meet(me, friend, 400);
        int oldMax = friend.node.store.max(mineK.id);

        // the app is deleted: a new install, stand-in identity, waiting
        PingTests.Phone back = new PingTests.Phone(Keys.create(), code);
        back.node.waiting = true;
        boolean blocked = false;
        try { back.node.post("לא צריך לצאת", null); } catch (IllegalStateException e) { blocked = true; }
        PingTests.check(blocked, "בזמן ההמתנה לגיבוי אי אפשר לכתוב בשם הזמני");
        PingTests.check(Backup.find(back.node.store, Backup.lock("פינגווין7", net)) == null, "לפני שפוגשים חבר: עוד אין גיבוי");
        PingTests.meet(friend, back, 400);
        PingTests.check(Backup.find(back.node.store, Backup.lock("סיסמה שגויה", net)) == null, "סיסמה שגויה לא פותחת");
        PingTests.check(Backup.find(back.node.store, Backup.lock("פינגווין7", Net.of(Net.newCode(Keys.create().pubDer)))) == null, "אותה סיסמה ברשת אחרת לא פותחת");
        Keys found = Backup.find(back.node.store, Backup.lock("  פינגווין7 ", net));
        PingTests.check(found != null && found.id.equals(mineK.id), "החשבון נמצא אחרי מפגש אחד עם חבר (" + ms + " מילישניות להכנת הסיסמה במחשב)");

        Backup.goOn(back.node.store, found);
        PingTests.Phone again = new PingTests.Phone(found, back.node.store);
        PingTests.check(again.node.id().equals(mineK.id) && again.node.view().getJSONArray("people").toString().contains("יוסי"), "אותו אדם, עם אותו שם");
        PingTests.check(shows(again, friend.node.id(), "סוד בינינו") && shows(again, friend.node.id(), "גם אני"), "הצ'אט הפרטי הישן חזר וקריא");
        again.node.allRead(System.currentTimeMillis());
        JSONArray chats = again.node.view().getJSONArray("chats");
        int unread = 0;
        for (int i = 0; i < chats.length(); i++) unread += chats.getJSONObject(i).getInt("unread");
        PingTests.check(unread == 0, "מה שהיה קודם לא מסומן כחדש");
        again.node.dm(friend.node.id(), "חזרתי", null);
        again.node.post("חזרתי לכולם", null);
        PingTests.meet(again, friend, 400);
        PingTests.check(shows(friend, again.node.id(), "חזרתי") && shows(friend, Node.MAIN, "חזרתי לכולם") && shows(friend, again.node.id(), "סוד בינינו"),
            "החבר מקבל את ההודעות החדשות באותו צ'אט כמו קודם");
        PingTests.check(again.node.store.max(mineK.id) > oldMax + 1000, "המספור ממשיך רחוק קדימה, בלי להתנגש בהודעות ישנות");
        friend.node.dm(again.node.id(), "ברוך שובך", null);
        PingTests.meet(friend, again, 400);
        PingTests.check(shows(again, friend.node.id(), "ברוך שובך"), "ותשובה מגיעה אליו");
    }
}
