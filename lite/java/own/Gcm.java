package com.luachsport.ping;

import java.security.InvalidAlgorithmParameterException;
import java.security.spec.AlgorithmParameterSpec;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * How this phone wants to be told the nonce of AES-GCM. Android 4.4 has the class GCMParameterSpec, but its own cipher
 * usually doesn't know it and takes a plain IvParameterSpec (always with the full 16-byte tag, as Ping uses).
 */
final class Gcm {
    private Gcm() { }

    private static final boolean MODERN = modern();

    private static boolean modern() {
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(new byte[32], "AES"), new GCMParameterSpec(128, new byte[12]));
            return true;
        } catch (InvalidAlgorithmParameterException e) { return false; }
        catch (Exception | LinkageError e) { return false; }
    }

    static AlgorithmParameterSpec spec(byte[] from) {
        byte[] nonce = Arrays.copyOf(from, 12);
        return MODERN ? new GCMParameterSpec(128, nonce) : new IvParameterSpec(nonce);
    }
}
