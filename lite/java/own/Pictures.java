package com.luachsport.ping;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.media.ExifInterface;
import android.net.Uri;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;

/** A picture for the screens, small enough for an old phone's memory (the screens make it smaller still for Bluetooth). */
final class Pictures {
    private Pictures() { }

    static final int SIDE = 1024, GIF_MAX = 80 * 1024;

    /** A small GIF as it is, or null. */
    static byte[] gif(Context c, Uri u) {
        try {
            byte[] b = FileOut.read(c, u, GIF_MAX);
            return b != null && b.length > 6 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' ? b : null;
        } catch (Exception e) { return null; }
    }

    /** JPEG, up to 1024 pixels, turned the right way up. */
    static byte[] small(Context c, Uri u) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = c.getContentResolver().openInputStream(u)) { BitmapFactory.decodeStream(in, null, o); }
        if (o.outWidth <= 0 || o.outHeight <= 0) throw new IllegalStateException("bad file");
        BitmapFactory.Options d = new BitmapFactory.Options();
        d.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / (d.inSampleSize * 2) >= SIDE) d.inSampleSize *= 2;
        Bitmap b;
        try (InputStream in = c.getContentResolver().openInputStream(u)) { b = BitmapFactory.decodeStream(in, null, d); }
        if (b == null) throw new IllegalStateException("bad file");
        float k = Math.min(1f, SIDE / (float) Math.max(b.getWidth(), b.getHeight()));
        Matrix m = new Matrix();
        m.postScale(k, k);
        m.postRotate(turned(c, u));
        Bitmap out = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        ByteArrayOutputStream j = new ByteArrayOutputStream();
        out.compress(Bitmap.CompressFormat.JPEG, 85, j);
        if (out != b) b.recycle();
        out.recycle();
        return j.toByteArray();
    }

    /** Cameras write "held sideways" inside the file. Android 4.4 reads that only from a file, so the start is copied out. */
    private static int turned(Context c, Uri u) {
        File f = new File(c.getCacheDir(), "exif.jpg");
        try (InputStream in = c.getContentResolver().openInputStream(u); java.io.FileOutputStream out = new java.io.FileOutputStream(f)) {
            byte[] b = new byte[64 * 1024];
            int left = 256 * 1024;
            for (int r; left > 0 && (r = in.read(b)) > 0; left -= r) out.write(b, 0, r);
            out.close();
            int o = new ExifInterface(f.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
            return o == 6 ? 90 : o == 3 ? 180 : o == 8 ? 270 : 0;
        } catch (Exception e) { return 0; } finally { f.delete(); }
    }
}
