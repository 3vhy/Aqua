package dev.aqua.client.stream.show;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.AbstractSoundInstance;
import net.minecraft.client.sound.Sound;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.client.sound.StaticSound;
import net.minecraft.client.sound.WeightedSoundSet;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.floatprovider.ConstantFloatProvider;
import net.minecraft.util.math.random.Random;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * The show's sounds, made from sine waves and noise when first needed: no sound files. They play
 * through the game's own sound engine (namespace {@code aqua_synth}, see SynthSoundMixin).
 */
public final class Synth {
    public static final String NAMESPACE = "aqua_synth";
    private static final int RATE = 44_100;

    public enum Sfx {
        TICK(0.05f), WOOD(0.12f), WHOOSH(0.45f), CARD(0.12f), POP(0.16f), BUBBLE(0.14f), SPLASH(0.7f), CLANG(1.1f), THUD(0.4f), ROLL(2.4f),
        FANFARE(2.6f), DING(1.4f), COIN(0.55f), CLUCK(0.24f), BAWK(1.05f), STEAM(1.2f), CREAK(0.8f), SPARKLE(1.1f), BOING(0.6f),
        FALL(0.8f), APPLAUSE(3.2f), REEL(0.4f), JOIN(0.35f), BEEP(0.14f);

        final float seconds;

        Sfx(float seconds) {
            this.seconds = seconds;
        }
    }

    /** 0..1, from the giveaway's settings. */
    private static float volume = 0.7f;
    private static final Map<Sfx, Long> LAST = new EnumMap<>(Sfx.class);
    private static long played;

    private Synth() {}

    public static void volume(float v) {
        volume = Math.max(0f, Math.min(1f, v));
    }

    /** Sounds started so far (for the in-game tests). */
    public static long played() {
        return played;
    }

    /** Plays a sound; the same one at most every 28 ms, so a fast wheel does not become a buzz. */
    public static void play(Sfx s, float pitch, float loudness) {
        float v = volume * loudness;
        if (v < 0.01f) {
            return;
        }
        long now = System.currentTimeMillis();
        Long last = LAST.get(s);
        if (last != null && now - last < 28) {
            return;
        }
        LAST.put(s, now);
        played++;
        MinecraftClient.getInstance().getSoundManager().play(new Instance(s, Math.max(0.5f, Math.min(2f, pitch)), Math.min(1f, v)));
    }

    private static final class Instance extends AbstractSoundInstance {
        Instance(Sfx s, float pitch, float volume) {
            super(Identifier.of(NAMESPACE, s.name().toLowerCase(Locale.ROOT)), SoundCategory.MASTER, Random.create());
            this.volume = volume;
            this.pitch = pitch;
            this.relative = true;
            this.attenuationType = SoundInstance.AttenuationType.NONE;
        }

        @Override
        public WeightedSoundSet getSoundSet(SoundManager soundManager) {
            this.sound = new Sound(this.id, ConstantFloatProvider.create(1f), ConstantFloatProvider.create(1f), 1,
                    Sound.RegistrationType.FILE, false, false, 16);
            return new WeightedSoundSet(this.id, null);
        }
    }

    /** The finished sound for the game's sound loader; {@code path} is "sounds/tick.ogg". */
    public static StaticSound load(String path) {
        String n = path.substring(path.lastIndexOf('/') + 1).replace(".ogg", "").toUpperCase(Locale.ROOT);
        short[] pcm = render(Sfx.valueOf(n));
        ByteBuffer b = ByteBuffer.allocateDirect(pcm.length * 2).order(ByteOrder.LITTLE_ENDIAN);
        for (short s : pcm) {
            b.putShort(s);
        }
        b.flip();
        return new StaticSound(b, new AudioFormat(RATE, 16, 1, true, false));
    }

    // ------------------------------------------------------------------ making the sounds

    public static short[] render(Sfx s) {
        int n = (int) (s.seconds * RATE);
        double[] o = new double[n];
        java.util.Random r = new java.util.Random(s.ordinal() * 7919L + 3);
        switch (s) {
            case TICK -> {
                ring(o, 0, 2350, 0.006, 0.8);
                ring(o, 0, 3900, 0.003, 0.35);
                noise(o, r, 0, 0.004, 0.3, 0.6);
            }
            case WOOD -> {
                ring(o, 0, 820, 0.018, 0.8);
                ring(o, 0, 1310, 0.011, 0.4);
                noise(o, r, 0, 0.006, 0.25, 0.4);
            }
            case WHOOSH -> sweepNoise(o, r, 0, s.seconds, 350, 2600, 700, 0.9);
            case CARD -> {
                sweepNoise(o, r, 0, 0.1, 2400, 5200, 3000, 0.7);
                ring(o, 0.055, 1500, 0.008, 0.25);
            }
            case POP -> chirp(o, 0, 0.12, 760, 170, 0.03, 0.9);
            case BUBBLE -> chirp(o, 0, 0.12, 300, 950, 0.035, 0.7);
            case SPLASH -> {
                sweepNoise(o, r, 0, 0.65, 1600, 700, 420, 0.95);
                for (int i = 0; i < 7; i++) {
                    chirp(o, 0.12 + r.nextDouble() * 0.4, 0.09, 420 + r.nextInt(500), 900 + r.nextInt(700), 0.025, 0.16);
                }
            }
            case CLANG -> {
                double[] f = {523, 1187, 1543, 2217, 2960, 4310};
                double[] a = {0.5, 0.34, 0.3, 0.2, 0.14, 0.08};
                for (int i = 0; i < f.length; i++) {
                    ring(o, 0, f[i], 0.32 / (1 + i * 0.35), a[i]);
                }
                noise(o, r, 0, 0.008, 0.4, 0.7);
            }
            case THUD -> {
                chirp(o, 0, 0.35, 135, 42, 0.09, 1.0);
                noise(o, r, 0, 0.03, 0.35, 0.12);
            }
            case ROLL -> {
                // Two sticks getting faster and louder.
                double t = 0;
                int k = 0;
                while (t < s.seconds - 0.05) {
                    double g = 0.16 + 0.6 * Math.pow(t / s.seconds, 1.6);
                    noise(o, r, t, 0.022, g, 0.5);
                    ring(o, t, k % 2 == 0 ? 188 : 176, 0.03, g * 0.7);
                    t += 0.062 - 0.02 * t / s.seconds;
                    k++;
                }
            }
            case FANFARE -> {
                double[][] notes = {{0, 392, 0.17}, {0.17, 523.25, 0.17}, {0.34, 659.25, 0.17}, {0.51, 783.99, 0.34}, {0.85, 659.25, 0.16}, {1.01, 783.99, 1.4}};
                for (double[] x : notes) {
                    brass(o, x[0], x[2], x[1], 0.3);
                }
                brass(o, 1.01, 1.4, 523.25, 0.18);
                brass(o, 1.01, 1.4, 1046.5, 0.13);
                brass(o, 1.01, 1.4, 261.63, 0.18);
            }
            case DING -> {
                ring(o, 0, 1318.5, 0.42, 0.55);
                ring(o, 0, 2637, 0.25, 0.25);
                ring(o, 0, 3955, 0.12, 0.1);
            }
            case COIN -> {
                ring(o, 0, 1975.5, 0.05, 0.45);
                ring(o, 0.07, 2637, 0.16, 0.55);
                ring(o, 0.07, 5274, 0.07, 0.14);
            }
            case CLUCK -> voice(o, 0, 0.16, 330, 520, 380, 0.8);
            case BAWK -> {
                voice(o, 0, 0.1, 340, 480, 360, 0.55);
                voice(o, 0.17, 0.1, 350, 500, 370, 0.6);
                voice(o, 0.36, 0.62, 420, 980, 560, 1.0);
            }
            case STEAM -> sweepNoise(o, r, 0, s.seconds, 3200, 6200, 4200, 0.65);
            case CREAK -> {
                double t = 0;
                while (t < s.seconds - 0.04) {
                    double x = t / s.seconds;
                    ring(o, t, 420 + 300 * x + 40 * r.nextDouble(), 0.012, 0.5 * Math.sin(Math.PI * Math.min(1, x + 0.1)));
                    t += 0.026 - 0.013 * x;
                }
            }
            case SPARKLE -> {
                double[] scale = {1567.98, 1760, 2093, 2349.3, 2637, 3136, 3520, 4186};
                for (int i = 0; i < 12; i++) {
                    ring(o, i * 0.06 + r.nextDouble() * 0.02, scale[Math.min(7, i * 8 / 12 + r.nextInt(2))], 0.12, 0.24);
                }
            }
            case BOING -> {
                double ph = 0;
                for (int i = 0; i < n; i++) {
                    double t = (double) i / RATE;
                    ph += 2 * Math.PI * (210 + 120 * Math.exp(-t * 3) * Math.sin(2 * Math.PI * 13 * t)) / RATE;
                    o[i] += Math.exp(-t * 6) * (Math.sin(ph) + 0.35 * Math.sin(2 * ph)) * 0.7;
                }
            }
            case FALL -> {
                double ph = 0;
                for (int i = 0; i < n; i++) {
                    double x = (double) i / n;
                    double f = 1900 * Math.pow(0.22, x) * (1 + 0.02 * Math.sin(2 * Math.PI * 7 * x));
                    ph += 2 * Math.PI * f / RATE;
                    o[i] += Math.sin(ph) * 0.5 * Math.min(1, x * 20) * (1 - x);
                }
            }
            case APPLAUSE -> {
                for (int i = 0; i < 620; i++) {
                    double t = Math.pow(r.nextDouble(), 0.8) * (s.seconds - 0.05);
                    double env = Math.min(1, t * 4) * Math.min(1, (s.seconds - t) / 1.4);
                    clap(o, r, t, 0.13 * env * (0.4 + r.nextDouble()));
                }
            }
            case REEL -> {
                for (double t = 0; t < s.seconds - 0.03; t += 0.028) {
                    ring(o, t, 2900 + r.nextInt(300), 0.004, 0.45);
                }
            }
            case JOIN -> {
                ring(o, 0, 880, 0.07, 0.4);
                ring(o, 0.075, 1318.5, 0.1, 0.45);
            }
            case BEEP -> ring(o, 0, 987.8, 0.05, 0.6);
        }
        double peak = 1e-6;
        for (double v : o) {
            peak = Math.max(peak, Math.abs(v));
        }
        double gain = 0.82 / peak;
        short[] out = new short[n];
        int fade = Math.min(n, 220);
        for (int i = 0; i < n; i++) {
            double e = Math.min(1, (n - i) / (double) fade) * Math.min(1, (i + 1) / 24.0);
            out[i] = (short) Math.round(o[i] * gain * e * 32_000);
        }
        return out;
    }

    /** A struck, ringing tone: {@code tau} is how long it takes to fade to a third. */
    private static void ring(double[] o, double at, double f, double tau, double a) {
        int s = (int) (at * RATE);
        int len = Math.min(o.length - s, (int) (tau * 9 * RATE));
        for (int i = 0; i < len; i++) {
            double t = (double) i / RATE;
            o[s + i] += a * Math.exp(-t / tau) * Math.sin(2 * Math.PI * f * t);
        }
    }

    private static void chirp(double[] o, double at, double len, double f0, double f1, double tau, double a) {
        int s = (int) (at * RATE);
        int n = Math.min(o.length - s, (int) (len * RATE));
        double ph = 0;
        for (int i = 0; i < n; i++) {
            double t = (double) i / RATE;
            ph += 2 * Math.PI * f0 * Math.pow(f1 / f0, t / len) / RATE;
            o[s + i] += a * Math.exp(-t / tau) * Math.sin(ph);
        }
    }

    /** A burst of noise; {@code bright} 0..1 is how much of the top is kept. */
    private static void noise(double[] o, java.util.Random r, double at, double tau, double a, double bright) {
        int s = (int) (at * RATE);
        int n = Math.min(o.length - s, (int) (tau * 8 * RATE));
        double lp = 0;
        for (int i = 0; i < n; i++) {
            lp += (r.nextDouble() * 2 - 1 - lp) * bright;
            o[s + i] += a * Math.exp(-i / (tau * RATE)) * lp;
        }
    }

    /** Noise through a moving resonant filter (whoosh, steam, splash): f0 up to f1 in the middle, down to f2. */
    private static void sweepNoise(double[] o, java.util.Random r, double at, double len, double f0, double f1, double f2, double a) {
        int s = (int) (at * RATE);
        int n = Math.min(o.length - s, (int) (len * RATE));
        double low = 0, band = 0;
        for (int i = 0; i < n; i++) {
            double x = (double) i / n;
            double f = x < 0.35 ? f0 + (f1 - f0) * x / 0.35 : f1 + (f2 - f1) * (x - 0.35) / 0.65;
            double g = 2 * Math.sin(Math.PI * Math.min(f, RATE / 6.5) / RATE);
            double in = r.nextDouble() * 2 - 1;
            low += g * band;
            band += g * (in - low - 0.7 * band);
            double env = Math.min(1, x / 0.12) * Math.pow(1 - x, 1.5);
            o[s + i] += a * env * band;
        }
    }

    private static void brass(double[] o, double at, double len, double f, double a) {
        int s = (int) (at * RATE);
        int n = Math.min(o.length - s, (int) ((len + 0.12) * RATE));
        for (int i = 0; i < n; i++) {
            double t = (double) i / RATE;
            double env = Math.min(1, t / 0.025) * (t < len ? 0.75 + 0.25 * Math.exp(-t * 6) : Math.exp(-(t - len) / 0.035));
            env *= Math.exp(-Math.max(0, t - 0.3) * 1.1);
            double vib = 1 + 0.004 * Math.sin(2 * Math.PI * 5.5 * t) * Math.min(1, t * 2);
            double v = 0;
            double bright = 0.55 + 0.35 * Math.exp(-t * 5);
            for (int h = 1; h <= 9 && f * h < 15_000; h++) {
                v += Math.pow(bright, h - 1) * Math.sin(2 * Math.PI * f * vib * h * t) / Math.sqrt(h);
            }
            o[s + i] += a * env * v;
        }
    }

    /** A chicken: a buzzy throat (pitch f0 to f1 to f2) through two mouth resonances. */
    private static void voice(double[] o, double at, double len, double f0, double f1, double f2, double a) {
        int s = (int) (at * RATE);
        int n = Math.min(o.length - s, (int) (len * RATE));
        double ph = 0, l1 = 0, b1 = 0, l2 = 0, b2 = 0;
        for (int i = 0; i < n; i++) {
            double x = (double) i / n;
            double f = x < 0.3 ? f0 + (f1 - f0) * x / 0.3 : f1 + (f2 - f1) * (x - 0.3) / 0.7;
            ph += f * (1 + 0.03 * Math.sin(2 * Math.PI * 31 * x)) / RATE;
            ph -= Math.floor(ph);
            double saw = 2 * ph - 1;
            double open = 1 + 0.5 * Math.sin(Math.PI * x);
            double g1 = 2 * Math.sin(Math.PI * 950 * open / RATE), g2 = 2 * Math.sin(Math.PI * 2300 * open / RATE);
            l1 += g1 * b1;
            b1 += g1 * (saw - l1 - 0.18 * b1);
            l2 += g2 * b2;
            b2 += g2 * (saw - l2 - 0.2 * b2);
            double env = Math.min(1, x / 0.06) * Math.pow(1 - x, 0.6);
            o[s + i] += a * env * (b1 * 0.5 + b2 * 0.32 + saw * 0.08);
        }
    }

    private static void clap(double[] o, java.util.Random r, double at, double a) {
        int s = (int) (at * RATE);
        int n = Math.min(o.length - s, (int) (0.03 * RATE));
        double low = 0, band = 0;
        double g = 2 * Math.sin(Math.PI * (900 + r.nextInt(1300)) / RATE);
        for (int i = 0; i < n; i++) {
            low += g * band;
            band += g * (r.nextDouble() * 2 - 1 - low - 0.5 * band);
            o[s + i] += a * Math.exp(-i / (0.006 * RATE)) * band;
        }
    }
}
