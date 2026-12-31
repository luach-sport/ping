package com.luachsport.ping;

import android.content.Context;
import android.media.MediaPlayer;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

/** Plays sound for the screens (lite/web/js/sound.js): the old WebView can't play a sound it holds in memory. */
final class Sound {
    interface End { void ended(int id); }

    private final End end;
    private MediaPlayer p;
    private File file;
    private int id;

    Sound(End end) { this.end = end; }

    /** Gets it ready. Returns how long it is (ms). */
    synchronized int load(Context c, int id, byte[] data) throws Exception {
        stop();
        file = new File(c.getCacheDir(), "play.m4a");
        try (FileOutputStream out = new FileOutputStream(file)) { out.write(data); }
        MediaPlayer n = new MediaPlayer();
        try (FileInputStream in = new FileInputStream(file)) {
            n.setDataSource(in.getFD());
            n.prepare();
        } catch (Exception e) { n.release(); throw e; }
        n.setOnCompletionListener(x -> end.ended(id));
        this.id = id;
        p = n;
        return n.getDuration();
    }

    synchronized void play(int id) { if (p != null && id == this.id) p.start(); }

    synchronized void pause(int id) { if (p != null && id == this.id && p.isPlaying()) p.pause(); }

    synchronized void seek(int id, int ms) { if (p != null && id == this.id) p.seekTo(ms); }

    synchronized int at(int id) { return p != null && id == this.id ? p.getCurrentPosition() : 0; }

    synchronized void stop() {
        if (p != null) { p.release(); p = null; }
        if (file != null) file.delete();
    }
}
