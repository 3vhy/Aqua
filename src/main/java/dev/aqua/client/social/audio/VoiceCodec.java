package dev.aqua.client.social.audio;

import io.github.jaredmdobson.concentus.OpusApplication;
import io.github.jaredmdobson.concentus.OpusDecoder;
import io.github.jaredmdobson.concentus.OpusEncoder;
import io.github.jaredmdobson.concentus.OpusException;
import io.github.jaredmdobson.concentus.OpusSignal;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;

/** Opus speech at 48 kHz, mono, 20 ms at a time (about 3 KB a second). */
public final class VoiceCodec {
    public static final int RATE = 48000;
    public static final int FRAME = 960;

    private VoiceCodec() {}

    public static final class Encoder {
        private final OpusEncoder opus;
        private final byte[] out = new byte[1275];

        public Encoder() {
            try {
                opus = new OpusEncoder(RATE, 1, OpusApplication.OPUS_APPLICATION_VOIP);
            } catch (OpusException e) {
                throw new IllegalStateException(e);
            }
            opus.setBitrate(26000);
            opus.setSignalType(OpusSignal.OPUS_SIGNAL_VOICE);
            opus.setComplexity(5);
        }

        public byte[] encode(short[] frame) {
            try {
                return Arrays.copyOf(out, opus.encode(frame, 0, FRAME, out, 0, out.length));
            } catch (OpusException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    public static final class Decoder {
        private final OpusDecoder opus;

        public Decoder() {
            try {
                opus = new OpusDecoder(RATE, 1);
            } catch (OpusException e) {
                throw new IllegalStateException(e);
            }
        }

        /** Decodes one frame; null stands for a lost one, which is guessed from what came before. */
        public short[] decode(byte @Nullable [] data) {
            short[] pcm = new short[FRAME];
            try {
                opus.decode(data, 0, data == null ? 0 : data.length, pcm, 0, FRAME, false);
            } catch (OpusException | RuntimeException e) {
                // Not valid Opus: silence.
                Arrays.fill(pcm, (short) 0);
            }
            return pcm;
        }
    }
}
