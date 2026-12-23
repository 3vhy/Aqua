package dev.aqua.client.social.audio;

import org.lwjgl.openal.AL;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALCCapabilities;
import org.lwjgl.openal.EXTThreadLocalContext;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;

/**
 * Plays sound on a device and context of its own. The context belongs to the calling thread only, so
 * Minecraft's sound engine never notices it.
 */
final class Speaker implements AutoCloseable {
    private static final int BUFFERS = 4;

    private final long device;
    private final long context;
    private final int source;
    private final int[] free = new int[BUFFERS];
    private int freeCount = BUFFERS;

    Speaker(String name) throws IOException {
        long d = name.isEmpty() ? MemoryUtil.NULL : ALC10.alcOpenDevice(name);
        if (d == MemoryUtil.NULL) {
            d = ALC10.alcOpenDevice((CharSequence) null);
        }
        if (d == MemoryUtil.NULL) {
            throw new IOException("No sound output was found");
        }
        device = d;
        ALCCapabilities caps = ALC.createCapabilities(device);
        if (!caps.ALC_EXT_thread_local_context) {
            ALC10.alcCloseDevice(device);
            throw new IOException("This sound driver cannot play calls beside the game");
        }
        context = ALC10.alcCreateContext(device, (int[]) null);
        if (context == MemoryUtil.NULL || !EXTThreadLocalContext.alcSetThreadContext(context)) {
            ALC10.alcCloseDevice(device);
            throw new IOException("The sound output could not be opened");
        }
        AL.createCapabilities(caps);
        source = AL10.alGenSources();
        for (int i = 0; i < BUFFERS; i++) {
            free[i] = AL10.alGenBuffers();
        }
    }

    /** True if the next frame is needed now. */
    boolean hungry() {
        int done = AL10.alGetSourcei(source, AL10.AL_BUFFERS_PROCESSED);
        while (done-- > 0) {
            free[freeCount++] = AL10.alSourceUnqueueBuffers(source);
        }
        return freeCount > 0;
    }

    void play(short[] frame) {
        int b = free[--freeCount];
        AL10.alBufferData(b, AL10.AL_FORMAT_MONO16, frame, VoiceCodec.RATE);
        AL10.alSourceQueueBuffers(source, b);
        if (AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) {
            AL10.alSourcePlay(source);
        }
    }

    @Override
    public void close() {
        AL10.alSourceStop(source);
        AL10.alDeleteSources(source);
        EXTThreadLocalContext.alcSetThreadContext(MemoryUtil.NULL);
        AL.setCurrentThread(null);
        ALC10.alcDestroyContext(context);
        ALC10.alcCloseDevice(device);
    }
}
