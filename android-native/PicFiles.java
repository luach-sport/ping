package com.luachsport.ping;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

/** The pictures, each (still encrypted) in its own small file, so they don't fill the phone's memory. Plain Java. */
final class PicFiles implements Env.Pics {
    private final File dir;

    PicFiles(File dir) {
        this.dir = dir;
        dir.mkdirs();
    }

    private File file(String key) { return new File(dir, key.replace(':', '_')); }

    @Override public void put(String key, String pic) throws Exception {
        byte[] raw = U.unb64(pic);
        if (raw == null || !U.b64(raw).equals(pic)) throw new IllegalArgumentException("not base64"); // must come back exactly, it is signed
        try (FileOutputStream out = new FileOutputStream(file(key))) { out.write(raw); }
    }

    @Override public String get(String key) {
        File f = file(key);
        if (!f.exists()) return null;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int off = 0;
            while (off < b.length) { int r = in.read(b, off, b.length - off); if (r < 0) return null; off += r; }
            return U.b64(b);
        } catch (Exception e) { return null; }
    }

    @Override public void drop(String key) { file(key).delete(); }

    void clear() {
        File[] fs = dir.listFiles();
        if (fs != null) for (File f : fs) f.delete();
    }
}
