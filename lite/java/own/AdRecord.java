package com.luachsport.ping;

import java.util.Arrays;

/** What a phone announces over Bluetooth, read by hand: Android 4.4 gives only the raw bytes. Plain Java. */
final class AdRecord {
    /** It is a phone with Ping. */
    boolean ping;
    /** Its details (network, phone, what it holds), or null when that part didn't arrive. */
    byte[] details;

    private static final byte[] SERVICE = service();

    private static byte[] service() { // backwards, as it goes on the air
        byte[] u = U.unhex("eef60001c0794f7da2df0fd5a50db8cb"), r = new byte[16];
        for (int i = 0; i < 16; i++) r[i] = u[15 - i];
        return r;
    }

    static final int MANUF = 0x0F7E;

    static AdRecord read(byte[] b) {
        AdRecord a = new AdRecord();
        int i = 0;
        while (b != null && i < b.length) {
            int len = b[i] & 0xFF;
            if (len == 0) { // the end of a part; the second one may start right after the first 31 bytes
                if (i >= 31) break;
                i = 31;
                continue;
            }
            if (i + 1 + len > b.length) break;
            int type = b[i + 1] & 0xFF, from = i + 2, to = i + 1 + len;
            if (type == 0x06 || type == 0x07) {
                for (int k = from; k + 16 <= to; k += 16) if (Arrays.equals(Arrays.copyOfRange(b, k, k + 16), SERVICE)) a.ping = true;
            } else if (type == 0xFF && to - from >= 14 && ((b[from] & 0xFF) | (b[from + 1] & 0xFF) << 8) == MANUF) a.details = Arrays.copyOfRange(b, from + 2, to);
            i = to;
        }
        return a;
    }
}
