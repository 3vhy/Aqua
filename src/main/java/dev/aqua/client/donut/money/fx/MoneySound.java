package dev.aqua.client.donut.money.fx;

import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.AbstractSoundInstance;
import net.minecraft.client.sound.AudioStream;
import net.minecraft.client.sound.Sound;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.client.sound.SoundLoader;
import net.minecraft.client.sound.SoundManager;
import net.minecraft.client.sound.WeightedSoundSet;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.floatprovider.ConstantFloatProvider;
import net.minecraft.util.math.random.Random;
import org.lwjgl.BufferUtils;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.util.concurrent.CompletableFuture;

/** The money sounds. Each is synthesised once, off the game thread, and then replayed from memory. */
public enum MoneySound {
    COIN, SILVER, GOLD, DIAMOND, NEBULA, MYTHIC, GAVEL, BID, TICK, FLIP, CARD, WIN, LOSE, REEL;

    private CompletableFuture<short[]> samples;

    public static MoneySound of(Tier t) {
        return values()[t.ordinal()];
    }

    /** Interleaved 44.1 kHz stereo samples; made on first use. */
    public synchronized CompletableFuture<short[]> samples() {
        if (samples == null) {
            samples = CompletableFuture.supplyAsync(() -> Synth.render(this));
        }
        return samples;
    }

    public void play(float volume, float pitch) {
        if (volume <= 0.001f) {
            return;
        }
        try {
            MinecraftClient.getInstance().getSoundManager().play(new Instance(this, Math.min(1f, volume), pitch));
        } catch (RuntimeException e) {
            Problems.report("Money sound " + name() + " could not be played", e);
        }
    }

    /** Plays at the interface volume (0 when interface sounds are off). */
    public void ui(float volume) {
        var ui = dev.aqua.client.Aqua.ui();
        if (ui != null && ui.sounds.on()) {
            play(volume * ui.soundVolume.f() * 1.4f, 1f);
        }
    }

    private static final class Instance extends AbstractSoundInstance {
        private final MoneySound what;

        private Instance(MoneySound what, float volume, float pitch) {
            super(Identifier.of("aqua", "money/" + what.name().toLowerCase(java.util.Locale.ROOT)), SoundCategory.PLAYERS, Random.create());
            this.what = what;
            this.volume = volume;
            this.pitch = pitch;
            this.relative = true;
            this.attenuationType = SoundInstance.AttenuationType.NONE;
        }

        @Override
        public WeightedSoundSet getSoundSet(SoundManager manager) {
            sound = new Sound(id, ConstantFloatProvider.create(1f), ConstantFloatProvider.create(1f), 1, Sound.RegistrationType.FILE, true, false, 16);
            return new WeightedSoundSet(id, null);
        }

        @Override
        public CompletableFuture<AudioStream> getAudioStream(SoundLoader loader, Identifier file, boolean repeat) {
            return what.samples().thenApply(Memory::new);
        }
    }

    private static final class Memory implements AudioStream {
        private static final AudioFormat FORMAT = new AudioFormat(Synth.RATE, 16, 2, true, false);
        private final short[] data;
        private int at;

        private Memory(short[] data) {
            this.data = data;
        }

        @Override
        public AudioFormat getFormat() {
            return FORMAT;
        }

        @Override
        public ByteBuffer read(int size) {
            int n = Math.min((size / 4) * 2, data.length - at);
            if (n <= 0) {
                return null;
            }
            ByteBuffer b = BufferUtils.createByteBuffer(n * 2);
            b.asShortBuffer().put(data, at, n);
            at += n;
            return b;
        }

        @Override
        public void close() {
        }
    }
}
