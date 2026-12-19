package com.luachsport.ping;

import java.util.HashMap;
import java.util.Map;

/**
 * The yeshiva's network, made from its 12-digit join code: 6 secret digits + 6 digits that come from the admin's
 * public key. Only phones with the code can sync or read posts, and only the key that matches the code can act as
 * admin (delete anything, block people). Digits only, so it is easy to type on keypad phones.
 * The network key is made from the code slowly (about a second, once, when joining): the code stays short for the
 * user, but someone nearby with a strong computer can't just try every code. The phone keeps the finished key.
 */
final class Net {
    final String code;
    final byte[] key;
    final byte[] tag;
    private final String adminDigits;

    static final int ROUNDS = 200_000;
    private static final Map<String, byte[]> made = new HashMap<>();

    private static synchronized byte[] keyOf(String code) {
        byte[] k = made.get(code);
        if (k == null) { k = U.slow(U.utf(code), U.utf("ping-net-2"), ROUNDS); made.put(code, k); }
        return k;
    }

    private Net(String code, byte[] key) {
        this.code = code;
        this.key = key;
        byte[] t = U.sha(U.utf("ping-net-tag"), key);
        this.tag = new byte[] { t[0], t[1], t[2], t[3] };
        this.adminDigits = code.substring(6);
    }

    /** The code with any spaces or dashes; null if it isn't 12 digits. */
    static Net of(String raw) {
        String c = clean(raw);
        return c == null ? null : new Net(c, keyOf(c));
    }

    /** From this phone's own file: the key was already made when joining. */
    static Net saved(String code, String keyB64) {
        byte[] k = U.unb64(keyB64);
        return k == null || k.length != 32 ? of(code) : new Net(code, k);
    }

    static String clean(String raw) {
        if (raw == null) return null;
        StringBuilder s = new StringBuilder();
        for (char ch : raw.toCharArray()) {
            if (ch >= '0' && ch <= '9') s.append(ch);
            else if (ch >= '٠' && ch <= '٩') s.append((char) ('0' + (ch - '٠')));
            else if (ch != ' ' && ch != '-') return null;
        }
        return s.length() == 12 ? s.toString() : null;
    }

    /** A new network for this admin. */
    static String newCode(byte[] adminPub) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < 6; i++) s.append(U.RND.nextInt(10));
        return s + digitsOf(adminPub);
    }

    static String digitsOf(byte[] pub) {
        byte[] h = U.sha(U.utf("ping-admin"), pub);
        long v = 0;
        for (int i = 0; i < 7; i++) v = v << 8 | (h[i] & 0xFF);
        return String.format("%06d", v % 1000000L);
    }

    boolean isAdminKey(byte[] pub) { return pub != null && digitsOf(pub).equals(adminDigits); }

    static String pretty(String c) { return c.substring(0, 4) + "-" + c.substring(4, 8) + "-" + c.substring(8); }
}
