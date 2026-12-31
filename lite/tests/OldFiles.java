package com.luachsport.ping;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

/** java.nio.file.Files for the tests: Android 4.4 doesn't have it (the app itself doesn't use it). */
final class OldFiles {
    private OldFiles() { }

    static File createTempDirectory(String name) throws IOException {
        File f = File.createTempFile(name, "");
        if (!f.delete() || !f.mkdir()) throw new IOException("no folder " + f);
        return f;
    }

    static void write(File f, byte[] b) throws IOException { try (FileOutputStream o = new FileOutputStream(f)) { o.write(b); } }

    static byte[] readAllBytes(File f) throws IOException {
        byte[] b = new byte[(int) f.length()];
        try (java.io.DataInputStream i = new java.io.DataInputStream(new FileInputStream(f))) { i.readFully(b); }
        return b;
    }
}
