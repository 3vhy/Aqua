package dev.aqua.client.music;

import net.minecraft.client.sound.AbstractSoundInstance;
import net.minecraft.client.sound.AudioStream;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundLoader;
import net.minecraft.client.sound.TickableSoundInstance;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.concurrent.CompletableFuture;

/** Samples made in memory (44.1 kHz, one channel), played in your ears; can go round without a seam and fade away. */
public final class PcmSound extends AbstractSoundInstance implements TickableSoundInstance {
    public static final int RATE = 44100;
    private final CompletableFuture<short[]> pcm;
    private final boolean loop;
    private final float full;
    private boolean fading, done;

    /** @param id a sound from Aqua's sounds.json, only there so that Minecraft accepts it */
    public PcmSound(Identifier id, CompletableFuture<short[]> pcm, float volume, boolean loop) {
        super(id, SoundCategory.MASTER, SoundInstance.createRandom());
        this.pcm = pcm;
        this.volume = full = volume;
        this.loop = loop;
        this.relative = true;
        this.attenuationType = AttenuationType.NONE;
    }

    /** Dies away within a third of a second. */
    public void fade() {
        fading = true;
    }

    private int age;

    /** Changes pitch and loudness while it plays. */
    public void voice(float newPitch, float newVolume) {
        if (!fading) {
            pitch = Math.max(0.5f, Math.min(2f, newPitch));
            volume = Math.max(0.001f, Math.min(1f, newVolume));
        }
    }

    /** Ticks since it began. */
    public int age() {
        return age;
    }

    @Override
    public boolean isDone() {
        return done;
    }

    @Override
    public void tick() {
        age++;
        if (fading) {
            volume -= full / 7f;
            done = volume <= 0.005f;
            volume = Math.max(0.001f, volume);
        }
    }

    @Override
    public CompletableFuture<AudioStream> getAudioStream(SoundLoader loader, Identifier id, boolean repeat) {
        return pcm.thenApply(d -> new Stream(d, loop));
    }

    private static final class Stream implements AudioStream {
        private static final AudioFormat FORMAT = new AudioFormat(RATE, 16, 1, true, false);
        private final short[] data;
        private final boolean loop;
        private int at;

        Stream(short[] data, boolean loop) {
            this.data = data;
            this.loop = loop;
        }

        @Override
        public AudioFormat getFormat() {
            return FORMAT;
        }

        @Override
        public ByteBuffer read(int size) {
            int n = loop ? size / 2 : Math.min(size / 2, data.length - at);
            ByteBuffer b = BufferUtils.createByteBuffer(Math.max(0, n) * 2).order(ByteOrder.nativeOrder());
            for (int i = 0; i < n; i++) {
                b.putShort(data[at++]);
                if (loop && at == data.length) {
                    at = 0;
                }
            }
            b.flip();
            return b;
        }

        @Override
        public void close() {
        }
    }
}
