package com.luachsport.ping;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;

/** Pictures in and out of the phone's gallery: saving a picture from Ping, and a picture shared into Ping. */
final class Gallery {
    private Gallery() { }

    /** Android 10+ needs no permission to add a picture; older phones need "storage". */
    static boolean needsPermission() { return Build.VERSION.SDK_INT < 29; }

    /** Saves a JPEG (Base64) into Pictures/Ping. */
    static boolean save(Context c, String b64, String name) {
        byte[] data = U.unb64(b64);
        if (data == null || data.length == 0) return false;
        String file = safe(name) + ".jpg";
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentResolver r = c.getContentResolver();
                ContentValues v = new ContentValues();
                v.put(MediaStore.Images.Media.DISPLAY_NAME, file);
                v.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
                v.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Ping");
                v.put(MediaStore.Images.Media.IS_PENDING, 1);
                Uri u = r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
                if (u == null) return false;
                try (OutputStream o = r.openOutputStream(u)) { if (o == null) return false; o.write(data); }
                v.clear();
                v.put(MediaStore.Images.Media.IS_PENDING, 0);
                r.update(u, v, null, null);
                return true;
            }
            @SuppressWarnings("deprecation")
            File dir = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Ping");
            if (!dir.isDirectory() && !dir.mkdirs()) return false;
            File f = new File(dir, file);
            try (FileOutputStream o = new FileOutputStream(f)) { o.write(data); }
            android.media.MediaScannerConnection.scanFile(c, new String[] { f.getAbsolutePath() }, new String[] { "image/jpeg" }, null);
            return true;
        } catch (Exception e) {
            android.util.Log.w("Ping", "gallery", e);
            return false;
        }
    }

    private static String safe(String name) {
        String s = name == null ? "" : name.replaceAll("[^\\p{L}\\p{N} _-]", "").trim();
        if (s.isEmpty()) s = "ping";
        return (s.length() > 40 ? s.substring(0, 40) : s) + "-" + System.currentTimeMillis() / 1000;
    }

    /** A picture another app shared into Ping, made no bigger than 1600px (the screen makes it small for Bluetooth). */
    static String read(Context c, Uri u) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try (InputStream in = c.getContentResolver().openInputStream(u)) { BitmapFactory.decodeStream(in, null, o); }
            if (o.outWidth <= 0 || o.outHeight <= 0) return null;
            int sample = 1;
            while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= 1600) sample *= 2;
            BitmapFactory.Options d = new BitmapFactory.Options();
            d.inSampleSize = sample;
            Bitmap b;
            try (InputStream in = c.getContentResolver().openInputStream(u)) { b = BitmapFactory.decodeStream(in, null, d); }
            if (b == null) return null;
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.JPEG, 85, out);
            b.recycle();
            return U.b64(out.toByteArray());
        } catch (Exception | OutOfMemoryError e) {
            android.util.Log.w("Ping", "shared picture", e);
            return null;
        }
    }

    /** A round picture for a notification, from a profile photo (Base64 JPEG). */
    static Bitmap round(String b64) {
        try {
            byte[] d = U.unb64(b64);
            Bitmap src = d == null ? null : BitmapFactory.decodeByteArray(d, 0, d.length);
            if (src == null) return null;
            int s = Math.min(src.getWidth(), src.getHeight());
            Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
            android.graphics.Canvas cv = new android.graphics.Canvas(out);
            android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            p.setShader(new android.graphics.BitmapShader(src, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP));
            android.graphics.Matrix m = new android.graphics.Matrix();
            m.setTranslate(-(src.getWidth() - s) / 2f, -(src.getHeight() - s) / 2f);
            p.getShader().setLocalMatrix(m);
            cv.drawCircle(s / 2f, s / 2f, s / 2f, p);
            return out;
        } catch (Exception | OutOfMemoryError e) { return null; }
    }
}
