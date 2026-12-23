package dev.aqua.client.donut.money.fx;

import java.util.Random;

/**
 * Makes every money sound from scratch: no samples, only sums of decaying partials, filtered noise
 * and a small echo. All results are 44.1 kHz stereo with peaks under full scale.
 */
final class Synth {
    static final int RATE = 44100;
    private final float[] l, r;
    private final Random rnd;

    private Synth(float seconds, long seed) {
        l = new float[(int) (seconds * RATE)];
        r = new float[l.length];
        rnd = new Random(seed);
    }

    /** Interleaved stereo samples for a sound. */
    static short[] render(MoneySound s) {
        return switch (s) {
            case COIN -> new Synth(1.6f, 1).coin().finish(0.62f);
            case SILVER -> new Synth(2.8f, 2).silver().finish(0.66f);
            case GOLD -> new Synth(4.4f, 3).gold().finish(0.72f);
            case DIAMOND -> new Synth(5.0f, 4).diamond().finish(0.70f);
            case NEBULA -> new Synth(7.0f, 5).nebula().finish(0.74f);
            case MYTHIC -> new Synth(9.0f, 6).mythic().finish(0.82f);
            case GAVEL -> new Synth(1.6f, 7).gavel().finish(0.8f);
            case BID -> new Synth(0.8f, 8).bid().finish(0.5f);
            case TICK -> new Synth(0.12f, 9).tick().finish(0.3f);
            case FLIP -> new Synth(1.1f, 10).flip().finish(0.42f);
            case CARD -> new Synth(0.22f, 11).card().finish(0.4f);
            case WIN -> new Synth(1.8f, 12).win().finish(0.6f);
            case LOSE -> new Synth(1.0f, 13).lose().finish(0.45f);
            case REEL -> new Synth(0.3f, 14).reel().finish(0.45f);
        };
    }

    // ------------------------------------------------------------------ building blocks

    private void put(int i, float v, float pan) {
        if (i >= 0 && i < l.length) {
            l[i] += v * (float) Math.cos((pan + 1) * Math.PI / 4);
            r[i] += v * (float) Math.sin((pan + 1) * Math.PI / 4);
        }
    }

    /** A sine that starts quickly and dies away; {@code decay} is the time to a third. */
    private void partial(float at, float freq, float amp, float attack, float decay, float pan) {
        int from = (int) (at * RATE), n = (int) (decay * 6 * RATE);
        double w = Math.PI * 2 * freq / RATE, p = 0;
        for (int i = 0; i < n && from + i < l.length; i++) {
            float t = i / (float) RATE;
            float e = Math.min(1f, t / Math.max(0.0005f, attack)) * (float) Math.exp(-t / decay);
            put(from + i, (float) Math.sin(p) * amp * e, pan);
            p += w;
        }
    }

    private static final float[] METAL = {1f, 2.76f, 5.40f, 8.93f, 11.34f};

    /** A struck disc of metal. */
    private void ping(float at, float freq, float amp, float decay, float pan) {
        for (int i = 0; i < METAL.length; i++) {
            float f = freq * METAL[i];
            if (f < 17000) {
                partial(at, f * (1 + (rnd.nextFloat() - 0.5f) * 0.004f), amp / (1 + i * 1.3f), 0.001f, decay / (1 + i * 0.9f), pan);
            }
        }
        noise(at, 0.006f, amp * 0.25f, 0.7f, pan);
    }

    /** A bell with a soft body. */
    private void bell(float at, float freq, float amp, float decay, float pan) {
        partial(at, freq, amp, 0.002f, decay, pan);
        partial(at, freq * 2.003f, amp * 0.45f, 0.002f, decay * 0.6f, -pan);
        partial(at, freq * 3.01f, amp * 0.22f, 0.001f, decay * 0.35f, pan);
        partial(at, freq * 4.17f, amp * 0.12f, 0.001f, decay * 0.2f, pan);
        partial(at, freq * 0.5f, amp * 0.2f, 0.004f, decay * 0.9f, 0);
    }

    /** Filtered noise that dies away; {@code bright} 0..1. */
    private void noise(float at, float decay, float amp, float bright, float pan) {
        int from = (int) (at * RATE), n = (int) (decay * 7 * RATE);
        float low = 0;
        for (int i = 0; i < n && from + i < l.length; i++) {
            low += (rnd.nextFloat() * 2 - 1 - low) * bright;
            put(from + i, low * amp * (float) Math.exp(-i / (float) RATE / decay), pan);
        }
    }

    /** A swept rush of air: rises to {@code peak} seconds, then falls. */
    private void whoosh(float at, float len, float peak, float amp, float from, float to) {
        int s = (int) (at * RATE), n = (int) (len * RATE);
        float a = 0, b = 0;
        for (int i = 0; i < n && s + i < l.length; i++) {
            float t = i / (float) RATE, k = t / len;
            float e = t < peak ? t / peak : Math.max(0, 1 - (t - peak) / (len - peak));
            float cut = from + (to - from) * k;
            a += (rnd.nextFloat() * 2 - 1 - a) * cut;
            b += (a - b) * cut;
            put(s + i, b * amp * e * e, (float) Math.sin(k * 5) * 0.6f);
        }
    }

    /** Several slightly detuned rounded saws: strings and brass. {@code open} brightens the attack. */
    private void swell(float at, float len, float freq, float amp, float attack, float release, float open, float pan) {
        int s = (int) (at * RATE), n = (int) (len * RATE);
        for (int v = 0; v < 4; v++) {
            double w = freq * (1 + (v - 1.5) * 0.0032) / RATE, p = rnd.nextDouble();
            float low = 0, pv = pan + (v - 1.5f) * 0.42f;
            for (int i = 0; i < n && s + i < l.length; i++) {
                float t = i / (float) RATE;
                float e = Math.min(1f, t / attack) * Math.min(1f, Math.max(0f, (len - t) / release));
                p += w;
                p -= Math.floor(p);
                float cut = Math.min(0.9f, (freq * (2f + open * 7f * e)) / RATE * 6.28f);
                low += ((float) (p * 2 - 1) - low) * cut;
                put(s + i, low * amp * 0.3f * e * e, Math.max(-1, Math.min(1, pv)));
            }
        }
    }

    /** A drum: a sine that drops in pitch. */
    private void drum(float at, float from, float to, float amp, float decay) {
        int s = (int) (at * RATE), n = (int) (decay * 6 * RATE);
        double p = 0;
        for (int i = 0; i < n && s + i < l.length; i++) {
            float t = i / (float) RATE;
            p += Math.PI * 2 * (to + (from - to) * Math.exp(-t * 24)) / RATE;
            put(s + i, (float) Math.sin(p) * amp * (float) Math.exp(-t / decay) * Math.min(1f, t * 500), 0);
        }
        noise(at, 0.012f, amp * 0.25f, 0.25f, 0);
    }

    private void shower(float at, float len, int count, float amp) {
        for (int i = 0; i < count; i++) {
            float k = rnd.nextFloat();
            ping(at + len * k * (0.35f + 0.65f * k), 1500 + rnd.nextFloat() * 2600, amp * (0.35f + 0.65f * rnd.nextFloat()), 0.10f + rnd.nextFloat() * 0.18f,
                    rnd.nextFloat() * 1.7f - 0.85f);
        }
    }

    private Synth echo(float delay, float feedback, float mix) {
        int d = (int) (delay * RATE), d2 = (int) (delay * 1.37f * RATE);
        float[] wl = new float[l.length], wr = new float[l.length];
        for (int i = 0; i < l.length; i++) {
            wl[i] = l[i] + (i >= d ? wr[i - d] * feedback : 0);
            wr[i] = r[i] + (i >= d2 ? wl[i - d2] * feedback : 0);
        }
        for (int i = 0; i < l.length; i++) {
            l[i] += (wl[i] - l[i]) * mix;
            r[i] += (wr[i] - r[i]) * mix;
        }
        return this;
    }

    private short[] finish(float peak) {
        float max = 1e-6f;
        for (int i = 0; i < l.length; i++) {
            // The last moment fades to silence, so nothing ends with a click.
            float tail = Math.min(1f, (l.length - i) / (0.25f * Math.min(RATE, l.length)));
            l[i] = (float) Math.tanh(l[i] * tail);
            r[i] = (float) Math.tanh(r[i] * tail);
            max = Math.max(max, Math.max(Math.abs(l[i]), Math.abs(r[i])));
        }
        short[] out = new short[l.length * 2];
        for (int i = 0; i < l.length; i++) {
            out[i * 2] = (short) (l[i] / max * peak * 32767);
            out[i * 2 + 1] = (short) (r[i] / max * peak * 32767);
        }
        return out;
    }

    // ------------------------------------------------------------------ the sounds

    private Synth coin() {
        ping(0, 1319, 0.5f, 0.12f, -0.2f);
        ping(0.075f, 1760, 0.6f, 0.34f, 0.2f);
        return echo(0.11f, 0.2f, 0.3f);
    }

    private Synth silver() {
        float[] n = {880, 1108.7f, 1318.5f, 1760};
        for (int i = 0; i < n.length; i++) {
            bell(i * 0.085f, n[i], 0.34f, 0.55f + i * 0.12f, i % 2 == 0 ? -0.4f : 0.4f);
        }
        shower(0.15f, 0.8f, 9, 0.12f);
        return echo(0.17f, 0.32f, 0.4f);
    }

    private Synth gold() {
        for (float f : new float[]{146.8f, 220, 293.7f, 370, 440}) {
            swell(0, 3.4f, f, 0.20f, 0.35f, 1.8f, 0.7f, 0);
        }
        float[] n = {587.3f, 740, 880, 1174.7f, 1480};
        for (int i = 0; i < n.length; i++) {
            bell(0.05f + i * 0.09f, n[i], 0.26f, 0.8f, i % 2 == 0 ? -0.5f : 0.5f);
        }
        shower(0.35f, 2.6f, 42, 0.17f);
        drum(0, 150, 58, 0.6f, 0.28f);
        return echo(0.19f, 0.34f, 0.4f);
    }

    private Synth diamond() {
        float[] n = {1046.5f, 1318.5f, 1568, 1975.5f, 2093, 2637, 3136, 3951};
        for (int i = 0; i < n.length; i++) {
            bell(i * 0.10f, n[i], 0.24f, 0.9f, (float) Math.sin(i * 1.7f) * 0.8f);
            bell(1.5f + i * 0.13f, n[n.length - 1 - i], 0.12f, 0.8f, (float) Math.cos(i * 1.3f) * 0.8f);
        }
        for (float f : new float[]{261.6f, 392, 493.9f, 659.3f}) {
            swell(0.1f, 4.2f, f, 0.12f, 0.9f, 2.2f, 0.25f, 0);
        }
        whoosh(0, 1.4f, 0.5f, 0.35f, 0.25f, 0.8f);
        return echo(0.23f, 0.46f, 0.55f);
    }

    private Synth nebula() {
        float[][] chords = {{110, 164.8f, 220, 329.6f, 493.9f}, {87.3f, 174.6f, 261.6f, 349.2f, 440}, {130.8f, 196, 329.6f, 392, 587.3f}};
        for (int c = 0; c < chords.length; c++) {
            for (float f : chords[c]) {
                swell(c * 1.7f, 3.1f, f, 0.17f, 0.9f, 1.4f, 0.35f, 0);
            }
        }
        float[] n = {659.3f, 987.8f, 880, 1318.5f, 1174.7f, 1760, 1568, 1975.5f};
        for (int i = 0; i < 16; i++) {
            bell(0.5f + i * 0.31f, n[i % n.length] * (i > 7 ? 2 : 1), 0.10f, 0.9f, (float) Math.sin(i * 2.1f) * 0.9f);
        }
        whoosh(0, 2.6f, 1.4f, 0.55f, 0.02f, 0.30f);
        drum(0.05f, 90, 36, 0.7f, 0.7f);
        return echo(0.29f, 0.5f, 0.55f);
    }

    private Synth mythic() {
        whoosh(0, 1.2f, 1.0f, 0.6f, 0.02f, 0.5f);
        float[] hits = {0.55f, 1.75f, 2.95f};
        float[][] chords = {{73.4f, 146.8f, 220, 293.7f, 370}, {98, 196, 246.9f, 293.7f, 392}, {73.4f, 146.8f, 293.7f, 370, 440, 587.3f}};
        for (int c = 0; c < 3; c++) {
            float len = c == 2 ? 4.6f : 1.35f;
            for (float f : chords[c]) {
                swell(hits[c], len, f, 0.26f, 0.06f, c == 2 ? 2.6f : 0.35f, 1f, 0);
            }
            drum(hits[c], 130, 41, 1.0f, 0.55f);
            drum(hits[c] + 0.16f, 110, 49, 0.35f, 0.25f);
        }
        float[] n = {587.3f, 740, 880, 1174.7f, 1480, 1760, 2349.3f, 2960};
        for (int i = 0; i < n.length; i++) {
            bell(2.95f + i * 0.075f, n[i], 0.20f, 1.3f, i % 2 == 0 ? -0.6f : 0.6f);
        }
        shower(3.0f, 3.6f, 60, 0.13f);
        return echo(0.24f, 0.42f, 0.45f);
    }

    private void knock(float at, float amp) {
        partial(at, 188, amp, 0.0006f, 0.055f, 0);
        partial(at, 421, amp * 0.7f, 0.0005f, 0.035f, -0.1f);
        partial(at, 873, amp * 0.45f, 0.0005f, 0.02f, 0.1f);
        partial(at, 1490, amp * 0.25f, 0.0005f, 0.012f, 0);
        noise(at, 0.007f, amp * 0.7f, 0.5f, 0);
    }

    private Synth gavel() {
        knock(0, 1f);
        knock(0.30f, 0.8f);
        return echo(0.06f, 0.3f, 0.35f);
    }

    private Synth bid() {
        bell(0, 784, 0.4f, 0.2f, -0.2f);
        bell(0.08f, 1174.7f, 0.4f, 0.26f, 0.2f);
        return this;
    }

    private Synth tick() {
        partial(0, 1900, 0.5f, 0.0005f, 0.008f, 0);
        partial(0, 940, 0.4f, 0.0005f, 0.012f, 0);
        return this;
    }

    private Synth flip() {
        ping(0, 2350, 0.5f, 0.35f, 0);
        for (int i = 0; i < 12; i++) {
            whoosh(0.05f + i * 0.06f, 0.05f, 0.02f, 0.22f, 0.3f, 0.5f);
        }
        return this;
    }

    private Synth card() {
        whoosh(0, 0.13f, 0.03f, 0.9f, 0.6f, 0.2f);
        noise(0.05f, 0.008f, 0.4f, 0.5f, 0);
        return this;
    }

    private Synth win() {
        float[] n = {659.3f, 830.6f, 987.8f, 1318.5f};
        for (int i = 0; i < n.length; i++) {
            bell(i * 0.09f, n[i], 0.4f, 0.4f, i % 2 == 0 ? -0.3f : 0.3f);
        }
        return echo(0.15f, 0.3f, 0.3f);
    }

    private Synth lose() {
        partial(0, 311, 0.4f, 0.01f, 0.18f, 0);
        partial(0.17f, 233, 0.45f, 0.01f, 0.28f, 0);
        return this;
    }

    private Synth reel() {
        knock(0, 0.5f);
        ping(0.01f, 1200, 0.2f, 0.05f, 0);
        return this;
    }
}
