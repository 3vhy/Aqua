package dev.aqua.client.cosmetic;

import dev.aqua.client.music.PcmSound;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.CompletableFuture;

/**
 * A song for every emote, written for Aqua and played by a small synthesiser: melody, bass, chords and
 * drums as rows of sixteenths. In a melody a character is a step of the scale (0-9, a-e), '-' holds the
 * note and '.' is a rest.
 */
public final class EmoteSongs {
    private static final int RATE = PcmSound.RATE;
    private static final Identifier ID = Identifier.of("aqua", "season.bells");
    private static final int[] MAJOR = {0, 2, 4, 5, 7, 9, 11}, MINOR = {0, 2, 3, 5, 7, 8, 10}, DORIAN = {0, 2, 3, 5, 7, 9, 10};

    private enum Voice { PLUCK, CHIP, BELL, FLUTE, KEYS, BRASS }

    /** @param chords one step of the scale for every four sixteenths  @param drums k, s, h or '.', repeated */
    private record Song(int bpm, int root, int[] scale, Voice voice, String lead, String bass, String chords, String drums) {}

    private static final Map<Emotes.Emote, Song> SONGS = new EnumMap<>(Emotes.Emote.class);
    private static final Map<Emotes.Emote, CompletableFuture<short[]>> READY = new EnumMap<>(Emotes.Emote.class);

    static {
        SONGS.put(Emotes.Emote.WAVE, new Song(126, 72, MAJOR, Voice.KEYS, "4-.24-7-9-7-4-2-4---....", "0---4---3---4---0---....", "030400", "h.h.h.h."));
        SONGS.put(Emotes.Emote.CHEER, new Song(148, 67, MAJOR, Voice.BRASS, "0.0.0-4.4.4-7.7.9-7-b-------", "0.0.0.0.3.3.3.3.4.4.4.4.0---", "0033440", "k.h.s.hhk.k.s.hh"));
        SONGS.put(Emotes.Emote.DANCE, new Song(122, 69, DORIAN, Voice.CHIP,
                "7.7-5.4.2-.45-4.7.7-9.7.5-.42---7.7-5.4.2-.45-7.9-b-9.7.5-4-2---4-.45.7-9-.97.5-4-.24.5-7---5---2-.24.5-7.5.4.2.0-.24-5-4---2---",
                "0.0.0..00.0.0.7.5.5.5..55.5.5.c.0.0.0..00.0.0.7.3.3.3..34.4.4.4.5.5.5..55.5.5.5.4.4.4..44.4.4.4.3.3.3..33.3.3.3.4.4.4..44.4.6.8.",
                "00005555000033445555444433334444", "k.hhs.h.k.hks.hh"));
        SONGS.put(Emotes.Emote.CLAP, new Song(136, 65, MAJOR, Voice.PLUCK, "4.4.2-4.7.7.4-7.9-7-4-2-0---", "0...4...0...4...3...4...0---", "0000340", "....s.......s.s."));
        SONGS.put(Emotes.Emote.BOW, new Song(92, 67, MAJOR, Voice.FLUTE, "b--97-4-2---0---", "0-------4---0---", "3040", "...."));
        SONGS.put(Emotes.Emote.POINT, new Song(138, 64, MINOR, Voice.BRASS, "0.00.0.4---.3.4.7-------", "0.00.0.0...00.3.4-------", "000034", "k..k..s.k.k.s..."));
        SONGS.put(Emotes.Emote.SALUTE, new Song(116, 65, MAJOR, Voice.BRASS, "0.004-4.7-4.7-------", "0-------4-------0---", "00440", "s.sss.s.s.sss.s."));
        SONGS.put(Emotes.Emote.DAB, new Song(140, 60, MINOR, Voice.CHIP, "7-7.....b-------....", "0-------0-......0---", "00000", "k..h..h.s..hhhhh"));
        SONGS.put(Emotes.Emote.FLOSS, new Song(132, 64, MAJOR, Voice.PLUCK,
                "0.24.2.45-4.2.0.0.24.2.47-5.4.2.0.24.2.45-4.7.9.b-9-7-5-4.5.4.2.4.42.4.75-5-4.2.3.31.3.54-4-2.1.4.42.4.75-7-9.b.b.9.7.5.4-2-0---",
                "0.7.0.7.0.7.0.7.4.b.4.b.4.b.4.b.5.c.5.c.5.c.5.c.3.a.3.a.4.b.4.b.0.7.0.7.5.c.5.c.3.a.3.a.4.b.4.b.0.7.0.7.5.c.5.c.3.a.4.b.0.7.0---",
                "00004444555533440055334400553400", "k.h.s.h.kkh.s.hh"));
        SONGS.put(Emotes.Emote.SPIN, new Song(150, 72, MAJOR, Voice.BELL, "0123456789abcdeedcba9876b---", "0.......4.......3...4...0---", "0044340", "h.h.h.h."));
        SONGS.put(Emotes.Emote.FACEPALM, new Song(96, 62, MINOR, Voice.BRASS, "4--.3--.2--.1-------....", "0--.0--.0--.0-------....", "000000", "........"));
        SONGS.put(Emotes.Emote.SIT, new Song(76, 65, MAJOR, Voice.KEYS,
                "4---7---9-7-4---2---4---5-4-2---0---4---7-9-b---9---7---5---4---5---9---b-9-7---4---7---9-7-5---4---2---0-2-4---2-------0-------",
                "0-------4-------3-------4-------5-------4-------3-------0-------3-------4-------0-------5-------3-------4-------3---4---0-------",
                "00443344554433003344005533443400", "h...h...h...h.h."));
    }

    @Nullable private static PcmSound playing;

    private EmoteSongs() {}

    static void play(Emotes.Emote e, float volume) {
        stop();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (volume <= 0.01f || mc.getSoundManager() == null) {
            return;
        }
        playing = new PcmSound(ID, samples(e), volume, e.held());
        mc.getSoundManager().play(playing);
    }

    static void stop() {
        if (playing != null) {
            playing.fade();
            playing = null;
        }
    }

    /** The emote's song; made off the client thread the first time it is wanted. */
    public static CompletableFuture<short[]> samples(Emotes.Emote e) {
        return READY.computeIfAbsent(e, k -> CompletableFuture.supplyAsync(() -> render(SONGS.get(k), k.dance() || k.held()), Util.getMainWorkerExecutor()));
    }

    private static int degree(char c) {
        return c >= '0' && c <= '9' ? c - '0' : c >= 'a' && c <= 'e' ? c - 'a' + 10 : -1;
    }

    private static double pitch(Song s, int degree, int octave) {
        int n = s.root + s.scale[degree % 7] + 12 * (degree / 7 + octave);
        return 440 * Math.pow(2, (n - 69) / 12.0);
    }

    private static short[] render(Song s, boolean round) {
        double step = 60.0 / s.bpm / 4;
        int steps = Math.max(s.lead.length(), s.chords.length() * 4), whole = (int) Math.round(steps * step * RATE);
        float[] mix = new float[round ? whole : whole + RATE * 6 / 5];
        row(mix, s, s.lead, step, 0, s.voice, 0.24f);
        row(mix, s, s.bass, step, -2, null, 0.30f);
        for (int i = 0; i < s.chords.length(); i++) {
            int d = degree(s.chords.charAt(i));
            for (int k = 0; k < 3; k++) {
                note(mix, (int) (i * 4 * step * RATE), step * 3.6, pitch(s, d + k * 2, -1), Voice.KEYS, 0.055f);
            }
        }
        Random r = new Random(7);
        for (int i = 0; i < steps; i++) {
            char c = s.drums.charAt(i % s.drums.length());
            int at = (int) (i * step * RATE);
            if (c == 'k') {
                double phase = 0;
                for (int n = 0; n < RATE / 5; n++) {
                    double t = n / (double) RATE;
                    phase += (46 + 120 * Math.exp(-t * 34)) / RATE;
                    add(mix, at + n, (float) (Math.sin(phase * 2 * Math.PI) * Math.exp(-t * 15) * 0.55));
                }
            } else if (c == 's' || c == 'h') {
                double fall = c == 's' ? 24 : 90, loud = c == 's' ? 0.17 : 0.055;
                float before = 0;
                for (int n = 0; n < RATE / (c == 's' ? 6 : 22); n++) {
                    double t = n / (double) RATE;
                    float white = r.nextFloat() * 2 - 1, high = white - before;
                    before = white;
                    double body = c == 's' ? Math.sin(2 * Math.PI * 190 * t) * Math.exp(-t * 32) * 0.13 : 0;
                    add(mix, at + n, (float) (high * loud * Math.exp(-t * fall) + body));
                }
            }
        }
        // A small room.
        int back = (int) (0.093 * RATE);
        for (int i = 0; i < mix.length; i++) {
            int from = i - back;
            if (from >= 0) {
                mix[i] += mix[from] * 0.14f;
            }
        }
        short[] out = new short[mix.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = (short) Math.round(Math.tanh(mix[i] * 1.15) * 24000);
        }
        return out;
    }

    /** Adds to the mix, going round at its end so that a song can repeat without a seam. */
    private static void add(float[] mix, int at, float v) {
        mix[at % mix.length] += v;
    }

    private static void row(float[] mix, Song s, String row, double step, int octave, @Nullable Voice voice, float loud) {
        for (int i = 0; i < row.length(); i++) {
            int d = degree(row.charAt(i));
            if (d < 0) {
                continue;
            }
            int len = 1;
            while (i + len < row.length() && row.charAt(i + len) == '-') {
                len++;
            }
            note(mix, (int) (i * step * RATE), len * step * 0.96, pitch(s, d, octave), voice, loud);
        }
    }

    private static void note(float[] mix, int at, double seconds, double f, @Nullable Voice voice, float loud) {
        double w = 2 * Math.PI * f;
        double after = voice == Voice.BELL ? 0.9 : voice == Voice.KEYS ? 0.30 : 0.09;
        int n = (int) ((seconds + after) * RATE);
        double soft = voice == Voice.FLUTE ? 0.05 : voice == Voice.BRASS ? 0.025 : 0.004;
        for (int i = 0; i < n; i++) {
            double t = i / (double) RATE, v;
            if (voice == null) {
                v = Math.sin(w * t) + 0.35 * Math.sin(2 * w * t) * Math.exp(-t * 7) + 0.12 * Math.sin(3 * w * t) * Math.exp(-t * 12);
            } else {
                v = switch (voice) {
                    case PLUCK -> {
                        double x = 0;
                        for (int k = 1; k <= 7 && f * k < 15000; k++) {
                            x += Math.sin(w * k * t) / k * Math.exp(-t * (3 + k * 2.2));
                        }
                        yield x;
                    }
                    case CHIP -> {
                        double x = 0, bend = 1 + 0.004 * Math.sin(t * 34) * Math.min(1, t * 6);
                        for (int k = 1; k <= 9 && f * k < 15000; k += 2) {
                            x += Math.sin(w * k * t * bend) / k;
                        }
                        yield x * 0.62 * (0.55 + 0.45 * Math.exp(-t * 6));
                    }
                    case BELL -> (Math.sin(w * t) + 0.4 * Math.sin(2 * w * t) * Math.exp(-t * 2) + 0.35 * Math.sin(2.76 * w * t) * Math.exp(-t * 5)) * Math.exp(-t * 3.4) * 0.8;
                    case FLUTE -> Math.sin(w * t + 0.10 * Math.sin(t * 32) * Math.min(1, t * 3)) + 0.16 * Math.sin(2 * w * t) + 0.05 * Math.sin(3 * w * t);
                    case KEYS -> Math.sin(w * t + 1.3 * Math.exp(-t * 6) * Math.sin(w * t)) * Math.exp(-t * 1.9);
                    case BRASS -> {
                        double x = 0, bright = 0.35 + 0.65 * Math.min(1, t * 14);
                        for (int k = 1; k <= 8 && f * k < 14000; k++) {
                            x += Math.sin(w * k * t) / k * Math.pow(bright, k - 1);
                        }
                        yield x * 0.62;
                    }
                };
            }
            double env = Math.min(1, t / soft) * (t < seconds ? 1 : Math.exp(-(t - seconds) * 5 / after));
            add(mix, at + i, (float) (v * env * loud));
        }
    }
}
