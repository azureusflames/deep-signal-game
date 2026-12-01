package deepsignal.gui;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import java.util.EnumMap;
import java.util.Map;

/**
 * Tiny synthesized sound effects: no audio files, just generated waveforms.
 * Fails silently if there's no audio device.
 */
final class SoundFx {
    enum Sfx { BLIP, BUMP, DRILL, ANOMALY, SCAN, TRANSMIT, SUCCESS, FAIL, BUY, UPLOAD, SLIDE, STEAM }

    private static final float RATE = 22050f;
    private static final int VOICES = 3;
    private static final Map<Sfx, Clip[]> CLIPS = new EnumMap<>(Sfx.class);
    private static final Map<Sfx, Integer> NEXT = new EnumMap<>(Sfx.class);
    private static boolean enabled = true, broken;
    private static long lastPlay;

    private SoundFx() {}

    /** Turning sound off also closes the audio clips, so no audio device or threads stay open. */
    static void setEnabled(boolean on) {
        enabled = on;
        if (!on) closeAll();
    }

    private static synchronized void closeAll() {
        for (Clip[] voices : CLIPS.values()) {
            if (voices == null) continue;
            for (Clip c : voices) {
                try {
                    c.stop();
                    c.close();
                } catch (Throwable ignored) {
                    // already gone
                }
            }
        }
        CLIPS.clear();
        NEXT.clear();
    }

    static boolean enabled() { return enabled; }

    /** Plays a sound. Throttled so very fast replays don't turn into noise. */
    static void play(Sfx s) {
        if (!enabled || broken) return;
        long now = System.currentTimeMillis();
        if (s != Sfx.SUCCESS && s != Sfx.FAIL && s != Sfx.BUY && now - lastPlay < 45) return;
        lastPlay = now;
        try {
            Clip[] voices = CLIPS.computeIfAbsent(s, SoundFx::build);
            if (voices == null) return;
            int i = NEXT.getOrDefault(s, 0);
            NEXT.put(s, (i + 1) % voices.length);
            Clip c = voices[i];
            c.stop();
            c.setFramePosition(0);
            c.start();
        } catch (Throwable t) {
            broken = true;      // no audio device, headless, etc.
        }
    }

    private static Clip[] build(Sfx s) {
        try {
            byte[] pcm = synth(s);
            AudioFormat fmt = new AudioFormat(RATE, 16, 1, true, false);
            Clip[] voices = new Clip[VOICES];
            for (int v = 0; v < VOICES; v++) {
                voices[v] = AudioSystem.getClip();
                voices[v].open(fmt, pcm, 0, pcm.length);
            }
            return voices;
        } catch (Throwable t) {
            broken = true;
            return null;
        }
    }

    // ------------------------------------------------------------------ synthesis

    private static byte[] synth(Sfx s) {
        return switch (s) {
            case BLIP -> tones(new double[]{880}, 0.05, 0.25, Wave.SQUARE);
            case UPLOAD -> tones(new double[]{440, 660, 880, 1320}, 0.06, 0.25, Wave.SQUARE);
            case BUMP -> noiseBurst(0.09, 0.45, 140);
            case DRILL -> drill();
            case ANOMALY -> tones(new double[]{988, 1319, 1568, 1976, 2637}, 0.07, 0.3, Wave.SINE);
            case SCAN -> sweep(300, 1800, 0.25, 0.25);
            case TRANSMIT -> tones(new double[]{1200, 1600, 1200, 1600, 2000}, 0.045, 0.25, Wave.SQUARE);
            case SUCCESS -> tones(new double[]{523, 659, 784, 1047, 784, 1047}, 0.11, 0.35, Wave.TRIANGLE);
            case FAIL -> tones(new double[]{392, 330, 262, 196}, 0.16, 0.35, Wave.TRIANGLE);
            case BUY -> tones(new double[]{1047, 1568, 2093}, 0.07, 0.3, Wave.SINE);
            case SLIDE -> sweep(900, 400, 0.18, 0.12);
            case STEAM -> noiseBurst(0.35, 0.25, 3000);
        };
    }

    private enum Wave { SINE, SQUARE, TRIANGLE }

    private static double wave(Wave w, double phase) {
        double s = Math.sin(phase);
        return switch (w) {
            case SINE -> s;
            case SQUARE -> s >= 0 ? 0.6 : -0.6;
            case TRIANGLE -> (2 / Math.PI) * Math.asin(s);
        };
    }

    private static byte[] tones(double[] freqs, double each, double vol, Wave w) {
        int per = (int) (RATE * each);
        short[] out = new short[per * freqs.length];
        for (int n = 0; n < freqs.length; n++)
            for (int i = 0; i < per; i++) {
                double env = Math.min(1, i / (RATE * 0.004)) * Math.max(0, 1 - (double) i / per);
                out[n * per + i] = (short) (wave(w, 2 * Math.PI * freqs[n] * i / RATE) * env * vol * Short.MAX_VALUE);
            }
        return pcm(out);
    }

    private static byte[] sweep(double f0, double f1, double dur, double vol) {
        int len = (int) (RATE * dur);
        short[] out = new short[len];
        double phase = 0;
        for (int i = 0; i < len; i++) {
            double t = (double) i / len;
            phase += 2 * Math.PI * (f0 + (f1 - f0) * t) / RATE;
            double env = Math.sin(Math.PI * t);
            out[i] = (short) (Math.sin(phase) * env * vol * Short.MAX_VALUE);
        }
        return pcm(out);
    }

    private static byte[] noiseBurst(double dur, double vol, double cutoff) {
        int len = (int) (RATE * dur);
        short[] out = new short[len];
        java.util.Random r = new java.util.Random(7);
        double y = 0, a = Math.min(1, 2 * Math.PI * cutoff / RATE);
        for (int i = 0; i < len; i++) {
            y += a * ((r.nextDouble() * 2 - 1) - y);        // one-pole low-pass
            double env = Math.max(0, 1 - (double) i / len);
            out[i] = (short) (Math.max(-1, Math.min(1, y * 2.5)) * env * vol * Short.MAX_VALUE);
        }
        return pcm(out);
    }

    private static byte[] drill() {
        int len = (int) (RATE * 0.28);
        short[] out = new short[len];
        java.util.Random r = new java.util.Random(3);
        for (int i = 0; i < len; i++) {
            double t = (double) i / len;
            double buzz = Math.sin(2 * Math.PI * 110 * i / RATE) > 0 ? 0.5 : -0.5;
            double grit = (r.nextDouble() * 2 - 1) * 0.3;
            out[i] = (short) ((buzz + grit) * Math.sin(Math.PI * t) * 0.22 * Short.MAX_VALUE);
        }
        return pcm(out);
    }

    private static byte[] pcm(short[] s) {
        byte[] b = new byte[s.length * 2];
        for (int i = 0; i < s.length; i++) {
            b[2 * i] = (byte) s[i];
            b[2 * i + 1] = (byte) (s[i] >> 8);
        }
        return b;
    }
}
