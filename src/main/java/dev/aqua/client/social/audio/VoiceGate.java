package dev.aqua.client.social.audio;

/** Tells speech from background noise, so that silence is not sent. */
public final class VoiceGate {
    private float noise = 200;
    private int hang;
    private float level;

    /** Returns true if this frame should be sent. */
    public boolean open(short[] pcm) {
        double sum = 0;
        for (short v : pcm) {
            sum += (double) v * v;
        }
        float rms = (float) Math.sqrt(sum / pcm.length);
        level = Math.min(1, rms / 6000f);
        // The noise floor sinks quickly and rises slowly.
        noise += (rms - noise) * (rms < noise ? 0.2f : 0.004f);
        noise = Math.max(20, Math.min(1500, noise));
        if (rms > Math.max(130, noise * 2.4f)) {
            hang = 18;
        } else if (hang > 0) {
            hang--;
        }
        return hang > 0;
    }

    /** Loudness of the last frame, 0 to 1. */
    public float level() {
        return level;
    }
}
