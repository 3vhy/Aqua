package dev.aqua.client.season;

import dev.aqua.client.Aqua;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.AbstractSoundInstance;
import net.minecraft.client.sound.AudioStream;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundLoader;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CompletableFuture;

/**
 * Small bells, computed rather than recorded: every note is a handful of decaying tones in the
 * proportions of a real bell. The tune is "Jingle Bells" (James Pierpont, 1857, public domain).
 */
public final class Bells {
    private static final int RATE = 44100;
    private static final Identifier ID = Identifier.of("aqua", "season.bells");
    /** Semitones above C6 and lengths in beats. */
    private static final float[][] TUNE = {{4, 1}, {4, 1}, {4, 2}, {4, 1}, {4, 1}, {4, 2}, {4, 1}, {7, 1}, {0, 1.5f}, {2, 0.5f}, {4, 4},
            {5, 1}, {5, 1}, {5, 1.5f}, {5, 0.5f}, {5, 1}, {4, 1}, {4, 1.5f}, {4, 0.5f}, {4, 1}, {2, 1}, {2, 1}, {4, 1}, {2, 2}, {7, 2},
            {4, 1}, {4, 1}, {4, 2}, {4, 1}, {4, 1}, {4, 2}, {4, 1}, {7, 1}, {0, 1.5f}, {2, 0.5f}, {4, 4},
            {5, 1}, {5, 1}, {5, 1.5f}, {5, 0.5f}, {5, 1}, {4, 1}, {4, 1}, {4, 0.5f}, {4, 0.5f}, {7, 1}, {7, 1}, {5, 1}, {2, 1}, {0, 4}};
    private static final float[][] CHIME = {{7, 0.5f}, {4, 0.5f}, {12, 1.4f}, {7, 2.4f}};
    private static CompletableFuture<short[]> tune;
    private static CompletableFuture<short[]> chime;
    private static Sound playing;

    private Bells() {}

    public static void chime(float volume) {
        if (chime == null) {
            chime = CompletableFuture.supplyAsync(() -> ring(CHIME, 0.30f, false), Util.getMainWorkerExecutor());
        }
        play(chime, volume);
    }

    public static void jingle(float volume) {
        play(tune(), volume);
    }

    /** The tune's samples, computed off the client thread the first time. */
    public static CompletableFuture<short[]> tune() {
        if (tune == null) {
            tune = CompletableFuture.supplyAsync(() -> ring(TUNE, 0.29f, true), Util.getMainWorkerExecutor());
        }
        return tune;
    }

    public static void stop() {
        if (playing != null) {
            MinecraftClient.getInstance().getSoundManager().stop(playing);
            playing = null;
        }
    }

    private static void play(CompletableFuture<short[]> pcm, float volume) {
        if (Aqua.ui() == null || volume <= 0.01f) {
            return;
        }
        stop();
        playing = new Sound(pcm, volume);
        MinecraftClient.getInstance().getSoundManager().play(playing);
    }

    /** Renders notes to samples; {@code sleigh} adds a quiet shake of small bells on every beat. */
    static short[] ring(float[][] notes, float beat, boolean sleigh) {
        float total = 0;
        for (float[] n : notes) {
            total += n[1];
        }
        float[] mix = new float[(int) ((total * beat + 2.2f) * RATE)];
        // Partials of a small bell: proportion to the note, loudness, seconds to fade.
        float[][] parts = {{0.5f, 0.18f, 1.5f}, {1f, 1f, 1.2f}, {2f, 0.35f, 0.8f}, {2.76f, 0.38f, 0.55f}, {5.4f, 0.16f, 0.25f}, {8.93f, 0.07f, 0.12f}};
        float at = 0;
        for (float[] n : notes) {
            double f = 1046.5 * Math.pow(2, n[0] / 12.0);
            int from = (int) (at * beat * RATE), len = Math.min(mix.length - from, (int) (2.1f * RATE));
            for (float[] p : parts) {
                double w = 2 * Math.PI * f * p[0] / RATE;
                double fade = Math.exp(-1.0 / (p[2] * 0.42 * RATE)), level = p[1] * 0.16;
                for (int i = 0; i < len; i++) {
                    double attack = Math.min(1.0, i / 90.0);
                    mix[from + i] += (float) (Math.sin(w * i) * level * attack);
                    level *= fade;
                }
            }
            at += n[1];
        }
        if (sleigh) {
            for (int b = 0; b < (int) total; b++) {
                int from = (int) (b * beat * RATE), len = (int) (0.11f * RATE);
                float loud = b % 2 == 0 ? 0.030f : 0.018f;
                for (int i = 0; i < len && from + i < mix.length; i++) {
                    float env = (float) Math.exp(-i / (0.028 * RATE)) * Math.min(1f, i / 60f);
                    double s = Math.sin(i * 0.93) + Math.sin(i * 1.17 + 1) + Math.sin(i * 1.41 + 2) + (Decor.rnd(i, b) - 0.5);
                    mix[from + i] += (float) s * env * loud;
                }
            }
        }
        // A touch of room.
        for (int i = (int) (0.071f * RATE); i < mix.length; i++) {
            mix[i] += mix[i - (int) (0.071f * RATE)] * 0.16f;
        }
        short[] out = new short[mix.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = (short) Math.round(Math.tanh(mix[i] * 1.2) * 26000);
        }
        return out;
    }

    private static final class Sound extends AbstractSoundInstance {
        private final CompletableFuture<short[]> pcm;

        Sound(CompletableFuture<short[]> pcm, float volume) {
            super(ID, SoundCategory.MASTER, SoundInstance.createRandom());
            this.pcm = pcm;
            this.volume = volume;
            this.relative = true;
            this.attenuationType = AttenuationType.NONE;
        }

        @Override
        public CompletableFuture<AudioStream> getAudioStream(SoundLoader loader, Identifier id, boolean repeat) {
            return pcm.thenApply(Pcm::new);
        }
    }

    private static final class Pcm implements AudioStream {
        private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 1, true, false);
        private final short[] data;
        private int at;

        Pcm(short[] data) {
            this.data = data;
        }

        @Override
        public AudioFormat getFormat() {
            return FORMAT;
        }

        @Override
        public ByteBuffer read(int size) {
            int n = Math.min(size / 2, data.length - at);
            ByteBuffer b = BufferUtils.createByteBuffer(Math.max(0, n) * 2).order(ByteOrder.nativeOrder());
            for (int i = 0; i < n; i++) {
                b.putShort(data[at++]);
            }
            b.flip();
            return b;
        }

        @Override
        public void close() {
        }
    }
}
