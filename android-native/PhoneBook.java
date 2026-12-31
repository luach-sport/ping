package com.luachsport.ping;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.provider.ContactsContract;
import org.json.JSONArray;
import org.json.JSONObject;

/** The phone book of the "מידע" tab and the phone itself: dialling, and adding to the phone's own contacts. */
final class PhoneBook {
    private PhoneBook() { }

    /** Opens the dialler with the number (the user presses "call"). */
    static boolean dial(Activity a, String phone) {
        return go(a, new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", Info.phone(phone), null)));
    }

    /** The phone's own "new contact" screen, already filled in. */
    static boolean add(Activity a, String name, String phone) {
        return go(a, new Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI)
            .putExtra(ContactsContract.Intents.Insert.NAME, name).putExtra(ContactsContract.Intents.Insert.PHONE, Info.phone(phone)));
    }

    /** All of them as one contacts file, which the phone's contacts app takes in. */
    static boolean addAll(Activity a, JSONArray book) {
        return FileOut.open(a, U.utf(vcard(book)), "ping-contacts.vcf");
    }

    static String vcard(JSONArray book) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; book != null && i < book.length(); i++) {
            JSONObject x = book.optJSONObject(i);
            if (x == null) continue;
            String n = x.optString("n").replaceAll("[\\r\\n]", " ").replaceAll("([\\\\,;])", "\\\\$1");
            s.append("BEGIN:VCARD\r\nVERSION:3.0\r\nN:").append(n).append(";;;;\r\nFN:").append(n)
                .append("\r\nTEL;TYPE=CELL:").append(Info.phone(x.optString("p"))).append("\r\nEND:VCARD\r\n");
        }
        return s.toString();
    }

    private static boolean go(Activity a, Intent i) {
        try { a.startActivity(i); return true; } catch (Exception e) { android.util.Log.w("Ping", "phone book", e); return false; }
    }
}
