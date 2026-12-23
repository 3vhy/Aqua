package dev.aqua.client.social.audio;

import org.lwjgl.openal.ALC10;
import org.lwjgl.openal.ALC11;
import org.lwjgl.openal.ALUtil;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.util.List;

/** The real microphone, through OpenAL. It is open only while it is needed. */
public final class Microphone implements AudioInput {
    private final long device;

    private Microphone(long device) {
        this.device = device;
    }

    public static AudioInput open(String name) throws IOException {
        // AL_FORMAT_MONO16
        long d = ALC11.alcCaptureOpenDevice(name.isEmpty() ? null : name, VoiceCodec.RATE, 0x1101, VoiceCodec.FRAME * 10);
        if (d == MemoryUtil.NULL && !name.isEmpty()) {
            d = ALC11.alcCaptureOpenDevice((CharSequence) null, VoiceCodec.RATE, 0x1101, VoiceCodec.FRAME * 10);
        }
        if (d == MemoryUtil.NULL) {
            throw new IOException("No microphone was found, or the system does not let Minecraft use it");
        }
        ALC11.alcCaptureStart(d);
        return new Microphone(d);
    }

    /** Names of the microphones, the system's first choice included. */
    public static List<String> names() {
        try {
            List<String> l = ALUtil.getStringList(MemoryUtil.NULL, ALC11.ALC_CAPTURE_DEVICE_SPECIFIER);
            return l == null ? List.of() : List.copyOf(l);
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    @Override
    public boolean read(short[] frame) {
        if (ALC10.alcGetInteger(device, ALC11.ALC_CAPTURE_SAMPLES) < frame.length) {
            return false;
        }
        ALC11.alcCaptureSamples(device, frame, frame.length);
        return true;
    }

    @Override
    public void close() {
        ALC11.alcCaptureStop(device);
        ALC11.alcCaptureCloseDevice(device);
    }
}
