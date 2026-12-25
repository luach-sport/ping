package com.luachsport.ping;

import android.content.Context;
import android.media.MediaRecorder;
import android.os.Build;
import java.io.File;
import java.io.FileInputStream;

/** Records a voice message: AAC in m4a, low bitrate for speech (about 100KB a minute), at most one minute. */
final class Voice {
    static final int MAX_MS = 60_000;
    private MediaRecorder rec;
    private File file;
    private long started;

    synchronized void start(Context c) throws Exception {
        cancel();
        file = new File(c.getCacheDir(), "voice.m4a");
        MediaRecorder r = Build.VERSION.SDK_INT >= 31 ? new MediaRecorder(c) : new MediaRecorder();
        r.setAudioSource(MediaRecorder.AudioSource.MIC);
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        r.setAudioEncoder(MediaRecorder.AudioEncoder.HE_AAC);
        r.setAudioChannels(1);
        r.setAudioSamplingRate(22050);
        r.setAudioEncodingBitRate(12000);
        r.setMaxDuration(MAX_MS);
        r.setOutputFile(file.getAbsolutePath());
        r.prepare();
        r.start();
        rec = r;
        started = System.currentTimeMillis();
    }

    /** Stops and returns {Base64, seconds}, or null if too short / nothing. */
    synchronized Object[] stop() {
        if (rec == null) return null;
        long ms = Math.min(MAX_MS, System.currentTimeMillis() - started);
        try { rec.stop(); } catch (RuntimeException e) { release(); return null; } // stopped right away: no sound
        release();
        if (ms < 700 || file == null || !file.isFile()) return null;
        try (FileInputStream in = new FileInputStream(file)) {
            byte[] b = new byte[(int) file.length()];
            int n = 0;
            while (n < b.length) { int r = in.read(b, n, b.length - n); if (r < 0) break; n += r; }
            file.delete();
            return new Object[] { U.b64(b), (int) Math.max(1, Math.round(ms / 1000.0)) };
        } catch (Exception e) { return null; }
    }

    synchronized void cancel() {
        if (rec != null) { try { rec.stop(); } catch (RuntimeException ignored) { } release(); }
        if (file != null) file.delete();
    }

    synchronized boolean on() { return rec != null; }

    private void release() { try { rec.release(); } catch (Exception ignored) { } rec = null; }
}
