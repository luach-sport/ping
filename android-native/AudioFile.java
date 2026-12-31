package com.luachsport.ping;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.media.MediaMuxer;
import android.net.Uri;
import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * A sound file from the phone (a song, a recording) made small enough for Bluetooth: up to a minute of it, one
 * channel, AAC at about 100KB a minute, with the phone's own decoder and encoder.
 */
final class AudioFile {
    private AudioFile() { }

    static final int MAX_MS = 60_000;
    private static final long WAIT = 10_000;
    /** {AAC kind, samples a second}: the first the phone can do. */
    private static final int[][] WAYS = {
        { MediaCodecInfo.CodecProfileLevel.AACObjectHE, 22050 },
        { MediaCodecInfo.CodecProfileLevel.AACObjectLC, 16000 },
        { MediaCodecInfo.CodecProfileLevel.AACObjectLC, 22050 },
    };

    static long length(Context c, Uri u) {
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(c, u);
            String d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            return d == null ? 0 : Long.parseLong(d);
        } catch (Exception e) { return 0; } finally { try { r.release(); } catch (Exception ignored) { } }
    }

    /** A minute (or less) from fromMs: {Base64, seconds, wave}. */
    static Object[] cut(Context c, Uri u, long fromMs, int most) throws Exception {
        Exception last = null;
        for (int[] way : WAYS) {
            File out = new File(c.getCacheDir(), "sound.m4a");
            try {
                short[] pcm = decode(c, u, Math.max(0, fromMs), way[1]);
                if (pcm.length < way[1] / 2) throw new IllegalStateException("no sound");
                // a little lower each time, until it fits
                for (int rate = 12_500; rate >= 8_000; rate -= 1_500) {
                    encode(pcm, way[1], way[0], rate, out);
                    byte[] b = Voice.read(out);
                    if (b.length > 0 && (b.length + 2) / 3 * 4 <= most)
                        return new Object[] { U.b64(b), (int) Math.max(1, Math.min(60, Math.round(pcm.length / (double) way[1]))), wave(pcm) };
                }
                last = new IllegalStateException("voice too big");
            } catch (Exception e) {
                android.util.Log.w("Ping", "sound " + way[0], e);
                last = e;
                if ("no sound".equals(e.getMessage())) break;
            } finally { out.delete(); }
        }
        throw last;
    }

    private static String wave(short[] pcm) {
        List<Integer> l = new ArrayList<>();
        int step = Math.max(1, pcm.length / 600);
        for (int i = 0; i < pcm.length; i += step) {
            int top = 0;
            for (int j = i; j < i + step && j < pcm.length; j++) top = Math.max(top, Math.abs((int) pcm[j]));
            l.add(top);
        }
        return Wave.of(l);
    }

    /** One channel, 16 bit, "rate" samples a second. */
    private static short[] decode(Context c, Uri u, long fromMs, int rate) throws Exception {
        MediaExtractor ex = new MediaExtractor();
        MediaCodec dec = null;
        try {
            ex.setDataSource(c, u, null);
            MediaFormat f = null;
            for (int i = 0; i < ex.getTrackCount(); i++) {
                MediaFormat t = ex.getTrackFormat(i);
                String m = t.getString(MediaFormat.KEY_MIME);
                if (m != null && m.startsWith("audio/")) { f = t; ex.selectTrack(i); break; }
            }
            if (f == null) throw new IllegalStateException("no sound");
            long from = fromMs * 1000, to = from + MAX_MS * 1000L;
            if (from > 0) ex.seekTo(from, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            dec = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
            dec.configure(f, null, null, 0);
            dec.start();
            Down down = new Down(rate, MAX_MS / 1000 * rate);
            int in = f.getInteger(MediaFormat.KEY_SAMPLE_RATE), ch = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            boolean floats = false, fed = false;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            long until = System.currentTimeMillis() + 90_000;
            while (!down.full()) {
                if (System.currentTimeMillis() > until) throw new IllegalStateException("too slow");
                if (!fed) {
                    int i = dec.dequeueInputBuffer(WAIT);
                    if (i >= 0) {
                        int n = ex.readSampleData(dec.getInputBuffer(i), 0);
                        long t = ex.getSampleTime();
                        if (n < 0 || t > to) { dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); fed = true; }
                        else { dec.queueInputBuffer(i, 0, n, t, 0); ex.advance(); }
                    }
                }
                int o = dec.dequeueOutputBuffer(info, WAIT);
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat g = dec.getOutputFormat();
                    in = g.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    ch = g.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    floats = g.containsKey("pcm-encoding") && g.getInteger("pcm-encoding") == 4; // AudioFormat.ENCODING_PCM_FLOAT
                } else if (o >= 0) {
                    ByteBuffer b = dec.getOutputBuffer(o);
                    if (b != null && info.size > 0) {
                        b.position(info.offset);
                        b.limit(info.offset + info.size);
                        b.order(ByteOrder.nativeOrder());
                        int frames = info.size / ((floats ? 4 : 2) * Math.max(1, ch));
                        // what is before the chosen start
                        int skip = info.presentationTimeUs >= from ? 0 : (int) Math.min(frames, (from - info.presentationTimeUs) * in / 1_000_000);
                        for (int i = 0; i < frames; i++) {
                            float sum = 0;
                            for (int k = 0; k < ch; k++) sum += floats ? b.getFloat() * 32767f : b.getShort();
                            if (i >= skip) down.add(sum / ch, in);
                        }
                    }
                    dec.releaseOutputBuffer(o, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
                }
            }
            return down.done();
        } finally {
            if (dec != null) { try { dec.stop(); } catch (Exception ignored) { } dec.release(); }
            ex.release();
        }
    }

    /** Turns any number of samples a second into "rate", by the average of what falls into each. */
    private static final class Down {
        final int rate;
        final short[] out;
        int n = 0;
        double at = 0, sum = 0;
        int in = 0;
        float last = 0;
        Down(int rate, int max) { this.rate = rate; out = new short[max]; }
        boolean full() { return n >= out.length; }
        void add(float s, int from) {
            sum += s;
            in++;
            last = s;
            at += rate;
            while (at >= from && !full()) {
                at -= from;
                float v = in > 0 ? (float) (sum / in) : last;
                sum = 0;
                in = 0;
                out[n++] = (short) Math.max(-32768, Math.min(32767, Math.round(v)));
            }
        }
        short[] done() { return n == out.length ? out : java.util.Arrays.copyOf(out, n); }
    }

    private static void encode(short[] pcm, int rate, int profile, int bits, File to) throws Exception {
        MediaCodec enc = null;
        MediaMuxer mux = null;
        boolean started = false;
        to.delete();
        try {
            MediaFormat f = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, rate, 1);
            f.setInteger(MediaFormat.KEY_AAC_PROFILE, profile);
            f.setInteger(MediaFormat.KEY_BIT_RATE, bits);
            f.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16 * 1024);
            enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC);
            enc.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            enc.start();
            mux = new MediaMuxer(to.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            int at = 0, track = -1;
            boolean fed = false;
            long until = System.currentTimeMillis() + 60_000;
            while (true) {
                if (System.currentTimeMillis() > until) throw new IllegalStateException("too slow");
                if (!fed) {
                    int i = enc.dequeueInputBuffer(WAIT);
                    if (i >= 0) {
                        ByteBuffer b = enc.getInputBuffer(i);
                        b.clear();
                        ShortBuffer s = b.order(ByteOrder.nativeOrder()).asShortBuffer();
                        int n = Math.min(s.remaining(), pcm.length - at);
                        s.put(pcm, at, n);
                        long t = at * 1_000_000L / rate;
                        at += n;
                        fed = at >= pcm.length;
                        enc.queueInputBuffer(i, 0, n * 2, t, fed ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
                    }
                }
                int o = enc.dequeueOutputBuffer(info, WAIT);
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { track = mux.addTrack(enc.getOutputFormat()); mux.start(); started = true; }
                else if (o >= 0) {
                    ByteBuffer b = enc.getOutputBuffer(o);
                    if (started && b != null && info.size > 0 && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        b.position(info.offset);
                        b.limit(info.offset + info.size);
                        mux.writeSampleData(track, b, info);
                    }
                    enc.releaseOutputBuffer(o, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
                }
            }
        } finally {
            if (enc != null) { try { enc.stop(); } catch (Exception ignored) { } enc.release(); }
            if (mux != null) { try { if (started) mux.stop(); } catch (Exception ignored) { } mux.release(); }
        }
    }
}
