package dev.aqua.client.social.audio;

import dev.aqua.client.social.SocialClient;
import dev.aqua.client.social.core.Call;
import dev.aqua.client.social.core.SocialCore;
import dev.aqua.client.util.Problems;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The sound of a call: ringing, the friend's voice and this player's microphone. A thread exists only
 * while there is something to play or say; the microphone is open only in an answered call and closed
 * while muted.
 */
public final class Voice implements SocialClient.Media {
    private static final Voice INSTANCE = new Voice();

    /** Replaced by the tests, which have no microphone. */
    public static volatile AudioInput.Factory microphones = Microphone::open;
    /** Gets a copy of everything that is played, for the tests. */
    @Nullable public static volatile Consumer<short[]> tap;

    /** What the player set; read on the voice thread. */
    public record Sound(Tones.Ringtone ringtone, float ringVolume, String speaker) {}

    public static volatile Supplier<Sound> settings = () -> new Sound(Tones.Ringtone.DROPLETS, 0.7f, "");

    private final JitterBuffer jitter = new JitterBuffer();
    @Nullable private Thread thread;
    @Nullable private volatile Call call;
    private volatile boolean muted;
    private volatile boolean preview;
    private volatile long previewUntil;
    private volatile String trouble = "";
    private volatile float mine;
    private volatile float theirs;

    private Voice() {}

    public static Voice get() {
        return INSTANCE;
    }

    /** Client thread, every tick: starts and stops with the call. */
    public void update(@Nullable Call now) {
        Call was = call;
        if (now != null && (was == null || !was.id().equals(now.id()))) {
            muted = false;
            trouble = "";
            jitter.reset();
        }
        call = now;
        if (thread == null && (now != null && now.live() || preview)) {
            Thread t = new Thread(this::work, "Aqua Voice");
            t.setDaemon(true);
            thread = t;
            t.start();
        }
    }

    public boolean muted() {
        return muted;
    }

    public void setMuted(boolean on) {
        muted = on;
    }

    /** Plays the chosen ringtone for a moment. */
    public void previewRingtone() {
        previewUntil = System.currentTimeMillis() + 3200;
        preview = true;
    }

    /** Why the microphone or the speaker does not work, in words; empty if they do. */
    public String trouble() {
        return trouble;
    }

    /** Loudness of this player's voice, 0 to 1. */
    public float mine() {
        return mine;
    }

    /** Loudness of the friend's voice, 0 to 1. */
    public float theirs() {
        return theirs;
    }

    /** True while the voice thread runs (used by the in-game tests). */
    public boolean running() {
        return thread != null;
    }

    @Override
    public void sound(int sequence, int flags, byte[] frame) {
        jitter.put(sequence, flags, frame, System.currentTimeMillis());
    }

    private void work() {
        Speaker speaker = null;
        AudioInput mic = null;
        boolean micFailed = false;
        VoiceCodec.Encoder encoder = null;
        VoiceCodec.Decoder decoder = new VoiceCodec.Decoder();
        VoiceGate gate = new VoiceGate();
        short[] in = new short[VoiceCodec.FRAME];
        int sequence = 0;
        boolean sending = false;
        Call.Phase phase = null;
        double t = 0;
        double chime = -1;
        boolean chimeUp = false;
        try {
            try {
                speaker = new Speaker(settings.get().speaker());
            } catch (IOException | RuntimeException e) {
                trouble = e instanceof IOException ? e.getMessage() : "The sound output could not be opened";
            }
            long silentClock = System.nanoTime();
            while (true) {
                Call c = call;
                Call.Phase p = c == null ? null : c.phase();
                if (p != phase) {
                    if (p == Call.Phase.ACTIVE || p == Call.Phase.ENDED && phase != null || p == null && phase != null && phase != Call.Phase.ENDED) {
                        chime = 0;
                        chimeUp = p == Call.Phase.ACTIVE;
                    }
                    phase = p;
                    t = 0;
                }
                boolean live = p != null && p != Call.Phase.ENDED;
                if (preview && System.currentTimeMillis() > previewUntil) {
                    preview = false;
                }
                if (!live && !preview && (chime < 0 || chime > 0.5 || speaker == null)) {
                    break;
                }

                // ---- microphone
                boolean want = p == Call.Phase.ACTIVE && !muted;
                if (want && mic == null && !micFailed) {
                    try {
                        mic = microphones.open(SocialClient.core() == null ? "" : SocialClient.core().prefs().microphone);
                        encoder = new VoiceCodec.Encoder();
                    } catch (IOException e) {
                        micFailed = true;
                        trouble = e.getMessage();
                    }
                }
                if (!want && mic != null) {
                    mic.close();
                    mic = null;
                    mine = 0;
                    if (sending) {
                        send(sequence++, JitterBuffer.LAST, encoder.encode(new short[VoiceCodec.FRAME]));
                        sending = false;
                    }
                }
                while (mic != null && mic.read(in)) {
                    float gain = SocialClient.core() == null ? 1 : (float) SocialClient.core().prefs().micGain;
                    if (gain != 1) {
                        for (int i = 0; i < in.length; i++) {
                            in[i] = clip(in[i] * gain);
                        }
                    }
                    boolean speech = gate.open(in);
                    mine = speech ? Math.max(gate.level(), mine * 0.85f) : mine * 0.8f;
                    if (speech || sending) {
                        send(sequence++, speech ? 0 : JitterBuffer.LAST, encoder.encode(in));
                    }
                    sending = speech;
                }

                // ---- speaker
                boolean due = speaker != null ? speaker.hungry() : System.nanoTime() - silentClock > 20_000_000L;
                if (due) {
                    silentClock = System.nanoTime();
                    float[] mix = new float[VoiceCodec.FRAME];
                    Sound s = settings.get();
                    double step = 1.0 / VoiceCodec.RATE;
                    if (p == Call.Phase.ACTIVE) {
                        JitterBuffer.Next n = jitter.pull(System.currentTimeMillis());
                        double sum = 0;
                        if (n != JitterBuffer.Next.NOTHING) {
                            float volume = SocialClient.core() == null ? 1 : (float) SocialClient.core().prefs().callVolume;
                            short[] pcm = decoder.decode(n == JitterBuffer.Next.FRAME ? jitter.frame() : null);
                            for (int i = 0; i < pcm.length; i++) {
                                sum += (double) pcm[i] * pcm[i];
                                mix[i] = pcm[i] * volume;
                            }
                        }
                        theirs = Math.max((float) Math.min(1, Math.sqrt(sum / mix.length) / 6000), theirs * 0.8f);
                    } else {
                        theirs = 0;
                        if (preview || p == Call.Phase.INCOMING) {
                            for (int i = 0; i < mix.length; i++) {
                                mix[i] = Tones.ring(s.ringtone(), t + i * step) * 26000 * s.ringVolume();
                            }
                        } else if (p == Call.Phase.CALLING || p == Call.Phase.RINGING) {
                            for (int i = 0; i < mix.length; i++) {
                                mix[i] = Tones.ringback(t + i * step) * 26000 * s.ringVolume();
                            }
                        }
                    }
                    if (chime >= 0) {
                        for (int i = 0; i < mix.length; i++) {
                            mix[i] += Tones.chime(chime + i * step, chimeUp) * 24000 * s.ringVolume();
                        }
                        chime = chime > 0.6 ? -1 : chime + mix.length * step;
                        if (chime < 0 && !live) {
                            chime = 1;
                        }
                    }
                    t += mix.length * step;
                    short[] out = new short[mix.length];
                    for (int i = 0; i < out.length; i++) {
                        out[i] = clip(mix[i]);
                    }
                    if (speaker != null) {
                        speaker.play(out);
                    }
                    Consumer<short[]> listen = tap;
                    if (listen != null) {
                        listen.accept(out);
                    }
                    if (speaker != null && speaker.hungry()) {
                        continue;
                    }
                }
                Thread.sleep(4);
            }
        } catch (InterruptedException e) {
            // The game is closing.
        } catch (Throwable e) {
            trouble = "The sound of the call stopped working";
            Problems.report("The sound of a call stopped", e);
        } finally {
            mine = theirs = 0;
            if (mic != null) {
                mic.close();
            }
            if (speaker != null) {
                speaker.close();
            }
            thread = null;
        }
    }

    private static void send(int sequence, int flags, byte[] frame) {
        SocialCore core = SocialClient.core();
        if (core != null) {
            core.calls().sendSound(sequence, flags, frame);
        }
    }

    private static short clip(float v) {
        // Soft above -3 dB, so that loud voices do not crackle.
        float a = Math.abs(v);
        if (a > 23000) {
            v = Math.signum(v) * (23000 + 9700 * (float) Math.tanh((a - 23000) / 9700));
        }
        return (short) v;
    }
}
