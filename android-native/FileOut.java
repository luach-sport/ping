package com.luachsport.ping;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;
import androidx.core.content.FileProvider;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Files between Ping and the phone: saving to Downloads/Ping, opening one in another app, and reading a chosen one. */
final class FileOut {
    private FileOut() { }

    static String mime(String name) {
        int i = name.lastIndexOf('.');
        String e = i < 0 ? "" : name.substring(i + 1).toLowerCase(java.util.Locale.ROOT);
        String m = MimeTypeMap.getSingleton().getMimeTypeFromExtension(e);
        return m == null ? "application/octet-stream" : m;
    }

    static String clean(String name) {
        String s = name == null ? "" : name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        while (s.startsWith(".")) s = s.substring(1);
        if (s.length() > 90) s = s.substring(s.length() - 90);
        return s.isEmpty() ? "ping" : s;
    }

    private static void copy(InputStream in, OutputStream out) throws Exception {
        byte[] b = new byte[64 * 1024];
        for (int r; (r = in.read(b)) > 0; ) out.write(b, 0, r);
    }

    static boolean save(Context c, byte[] data, String name) { return save(c, new ByteArrayInputStream(data), name); }

    static boolean save(Context c, File f, String name) {
        try (FileInputStream in = new FileInputStream(f)) { return save(c, in, name); } catch (Exception e) { return false; }
    }

    /** Into Downloads/Ping. Older phones (Android 9 and down) need the "storage" permission first. */
    @SuppressWarnings("deprecation")
    static boolean save(Context c, InputStream in, String name) {
        String file = clean(name);
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentResolver r = c.getContentResolver();
                ContentValues v = new ContentValues();
                v.put(MediaStore.MediaColumns.DISPLAY_NAME, file);
                v.put(MediaStore.MediaColumns.MIME_TYPE, mime(file));
                v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Ping");
                v.put(MediaStore.MediaColumns.IS_PENDING, 1);
                Uri u = r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
                if (u == null) return false;
                try (OutputStream o = r.openOutputStream(u)) { if (o == null) return false; copy(in, o); }
                catch (Exception e) { r.delete(u, null, null); throw e; }
                v.clear();
                v.put(MediaStore.MediaColumns.IS_PENDING, 0);
                r.update(u, v, null, null);
                return true;
            }
            File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Ping");
            if (!dir.isDirectory() && !dir.mkdirs()) return false;
            File f = new File(dir, file);
            int dot = file.lastIndexOf('.');
            for (int i = 2; f.exists() && i < 1000; i++) f = new File(dir, (dot < 0 ? file : file.substring(0, dot)) + "-" + i + (dot < 0 ? "" : file.substring(dot)));
            try (FileOutputStream o = new FileOutputStream(f)) { copy(in, o); }
            android.media.MediaScannerConnection.scanFile(c, new String[] { f.getAbsolutePath() }, null, null);
            return true;
        } catch (Exception e) { android.util.Log.w("Ping", "save file", e); return false; }
    }

    /** Opens it in whatever app the phone has for it. */
    static boolean open(Activity a, byte[] data, String name) {
        try {
            File dir = new File(a.getCacheDir(), "share/open");
            dir.mkdirs();
            File[] old = dir.listFiles();
            if (old != null) for (File f : old) f.delete();
            File f = new File(dir, clean(name));
            try (FileOutputStream o = new FileOutputStream(f)) { o.write(data); }
            Uri u = FileProvider.getUriForFile(a, a.getPackageName() + ".fileprovider", f);
            a.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(u, mime(name)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
            return true;
        } catch (Exception e) { android.util.Log.w("Ping", "open file", e); return false; } // no app for it
    }

    // ---------- a file the user chose ----------
    static String nameOf(Context c, Uri u) {
        try (Cursor q = c.getContentResolver().query(u, new String[] { OpenableColumns.DISPLAY_NAME }, null, null, null)) {
            if (q != null && q.moveToFirst() && q.getString(0) != null) return q.getString(0);
        } catch (Exception ignored) { }
        String s = u.getLastPathSegment();
        return s == null ? "" : s.substring(s.lastIndexOf('/') + 1);
    }

    /** Only what another app offers, never a path into Ping's own files. */
    static boolean allowed(Context c, Uri u) {
        return u != null && "content".equals(u.getScheme()) && !String.valueOf(u.getAuthority()).startsWith(c.getPackageName());
    }

    /** The whole file, or null when it is bigger than max. */
    static byte[] read(Context c, Uri u, int max) throws Exception {
        try (InputStream in = c.getContentResolver().openInputStream(u)) {
            if (in == null) throw new IllegalStateException("bad file");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[16 * 1024];
            for (int r; (r = in.read(b)) > 0; ) { out.write(b, 0, r); if (out.size() > max) return null; }
            return out.toByteArray();
        }
    }
}
