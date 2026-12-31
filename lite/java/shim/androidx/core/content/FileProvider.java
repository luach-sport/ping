package androidx.core.content;

import android.content.Context;
import android.net.Uri;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

/**
 * Hands a file to another app. The apps of Android 4.4 expect a plain path (file://), also the installer, so the file is
 * copied to the app's folder on the phone's shared storage; without one, it is opened for reading where it is.
 */
public final class FileProvider {
    private FileProvider() { }

    public static Uri getUriForFile(Context c, String authority, File f) {
        File shared = c.getExternalCacheDir();
        if (shared != null) {
            File dir = new File(shared, "out");
            File[] old = dir.listFiles();
            if (old != null) for (File o : old) if (System.currentTimeMillis() - o.lastModified() > 3600_000L) o.delete();
            File to = new File(dir, f.getName());
            if ((dir.isDirectory() || dir.mkdirs()) && copy(f, to)) return Uri.fromFile(to);
        }
        f.setReadable(true, false);
        for (File d = f.getParentFile(); d != null && d.getPath().startsWith(c.getCacheDir().getPath()); d = d.getParentFile()) d.setExecutable(true, false);
        return Uri.fromFile(f);
    }

    private static boolean copy(File from, File to) {
        try (FileInputStream in = new FileInputStream(from); FileOutputStream out = new FileOutputStream(to)) {
            byte[] b = new byte[64 * 1024];
            for (int r; (r = in.read(b)) > 0; ) out.write(b, 0, r);
            return true;
        } catch (Exception e) { to.delete(); return false; }
    }
}
