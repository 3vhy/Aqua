package dev.aqua.client.cosmetic;

import org.jetbrains.annotations.Nullable;

/** The emote you are playing. Only you see it: nothing is sent to the server. */
public final class Emotes {
    public enum Emote {
        WAVE("Wave", 2600), CHEER("Cheer", 2600), DANCE("Dance", 6000), CLAP("Clap", 2600), BOW("Bow", 2400), POINT("Point", 2400),
        SALUTE("Salute", 2400), DAB("Dab", 1900), FLOSS("Floss", 6000), SPIN("Spin", 2200), FACEPALM("Facepalm", 2800),
        /** Lasts until you move. */
        SIT("Sit", 0);

        public final String label;
        public final long durationMs;

        Emote(String label, long durationMs) {
            this.label = label;
            this.durationMs = durationMs;
        }

        /** Held until you move, instead of ending by itself. */
        public boolean held() {
            return durationMs == 0 || dance() && loopDances;
        }

        /** Goes round and round, so it can last as long as you like. */
        public boolean dance() {
            return this == DANCE || this == FLOSS;
        }
    }

    private static final long BLEND_MS = 280;
    /** Dances go on until you move, and how loud the songs are (from the Emotes module). */
    public static boolean loopDances = true;
    public static float songs = 0.5f;

    @Nullable private static Emote current;
    private static long started;
    /** The emote being left, so one flows into the next (or back to standing) without a jump. */
    @Nullable private static Emote leaving;
    private static long leavingStarted;
    private static long leftAt;
    private static float leftWeight;

    private Emotes() {}

    private static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    public static void play(Emote e) {
        stop();
        current = e;
        started = now();
        EmoteSongs.play(e, songs);
    }

    /** Ends the emote; the body eases back. */
    public static void stop() {
        if (current() != null) {
            leftWeight = weight();
            leaving = current;
            leavingStarted = started;
            leftAt = now();
        }
        current = null;
        EmoteSongs.stop();
    }

    /** Ends it at once (leaving a world). */
    public static void clear() {
        EmoteSongs.stop();
        current = null;
        leaving = null;
    }

    @Nullable
    public static Emote current() {
        if (current != null && !current.held() && now() - started > current.durationMs) {
            current = null;
        }
        return current;
    }

    /** Seconds since the emote started. */
    public static float time() {
        return (now() - started) / 1000f;
    }

    /** 0..1 blend in/out, eased. */
    public static float weight() {
        Emote e = current();
        if (e == null) {
            return 0f;
        }
        float t = now() - started;
        float in = Math.min(1f, t / BLEND_MS);
        float out = e.held() ? 1f : Math.min(1f, (e.durationMs - t) / BLEND_MS);
        return ease(Math.max(0f, Math.min(in, out)));
    }

    @Nullable
    public static Emote leaving() {
        if (leaving != null && now() - leftAt > BLEND_MS) {
            leaving = null;
        }
        return leaving;
    }

    public static float leavingTime() {
        return (now() - leavingStarted) / 1000f;
    }

    public static float leavingWeight() {
        return leaving() == null ? 0f : leftWeight * ease(1f - Math.min(1f, (now() - leftAt) / (float) BLEND_MS));
    }

    private static float ease(float t) {
        return t * t * (3f - 2f * t);
    }
}
