package com.luachsport.ping;

import android.content.Context;
import android.media.MediaRecorder;
import android.os.Build;
import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Timer;
import java.util.TimerTask;

/** Records a voice message: AAC in m4a, low bitrate for speech (about 100KB a minute), at most one minute. */
final class Voice {
    static final int MAX_MS = 60_000;
    private MediaRecorder rec;
    private File file;
    private long started;
    private Timer timer;
    /** How loud it was, ten times a second. */
    private final List<Integer> levels = new ArrayList<>();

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
        levels.clear();
        timer = new Timer("ping-voice", true);
        timer.schedule(new TimerTask() { @Override public void run() { listen(); } }, 100, 100);
    }

    private synchronized void listen() {
        if (rec == null || System.currentTimeMillis() - started > MAX_MS) return;
        try { levels.add(rec.getMaxAmplitude()); } catch (RuntimeException ignored) { }
    }

    /** Stops and returns {Base64, seconds, wave}, or null if too short / nothing. */
    synchronized Object[] stop() {
        if (rec == null) return null;
        long ms = Math.min(MAX_MS, System.currentTimeMillis() - started);
        try { rec.stop(); } catch (RuntimeException e) { release(); return null; } // stopped right away: no sound
        release();
        if (ms < 700 || file == null || !file.isFile()) return null;
        try {
            byte[] b = read(file);
            file.delete();
            return new Object[] { U.b64(b), (int) Math.max(1, Math.round(ms / 1000.0)), Wave.of(levels) };
        } catch (Exception e) { return null; }
    }

    static byte[] read(File f) throws Exception {
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] b = new byte[(int) f.length()];
            int n = 0;
            while (n < b.length) { int r = in.read(b, n, b.length - n); if (r < 0) break; n += r; }
            return b;
        }
    }

    synchronized void cancel() {
        if (rec != null) { try { rec.stop(); } catch (RuntimeException ignored) { } release(); }
        if (file != null) file.delete();
    }

    synchronized boolean on() { return rec != null; }

    private void release() {
        if (timer != null) { timer.cancel(); timer = null; }
        try { rec.release(); } catch (Exception ignored) { }
        rec = null;
    }
}
