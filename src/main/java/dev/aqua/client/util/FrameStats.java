package dev.aqua.client.util;

/** Smoothed frame time, plus a short history of frame rates for the FPS element's bar graph. */
public final class FrameStats {
    private static long last = System.nanoTime();
    private static double avgMs = 16.6;
    /** Frame rate samples, one every {@link #SAMPLE_MS}, as a ring buffer. */
    private static final float[] HISTORY = new float[20];
    private static final long SAMPLE_MS = 150;
    private static int head;
    private static int filled;
    private static long lastSample;

    private FrameStats() {}

    public static void frame() {
        long now = System.nanoTime();
        double ms = (now - last) / 1.0e6;
        last = now;
        if (ms > 0 && ms < 1000) {
            avgMs = avgMs * 0.92 + ms * 0.08;
        }
        long nowMs = now / 1_000_000L;
        if (nowMs - lastSample >= SAMPLE_MS) {
            lastSample = nowMs;
            HISTORY[head] = (float) (1000.0 / Math.max(0.1, avgMs));
            head = (head + 1) % HISTORY.length;
            filled = Math.min(HISTORY.length, filled + 1);
        }
    }

    public static double frameTimeMs() {
        return avgMs;
    }

    /**
     * Recent frame rates scaled to 0..1 against the highest of them (oldest first), for a bar
     * graph {@code bars} wide. Missing samples read as the current rate.
     */
    public static float[] history(int bars) {
        float[] out = new float[bars];
        float max = 1f;
        for (int i = 0; i < filled; i++) {
            max = Math.max(max, HISTORY[i]);
        }
        float now = (float) (1000.0 / Math.max(0.1, avgMs));
        for (int i = 0; i < bars; i++) {
            int back = bars - i;
            float v;
            if (back <= filled && back <= HISTORY.length) {
                v = HISTORY[Math.floorMod(head - back, HISTORY.length)];
            } else {
                v = now;
            }
            out[i] = Math.max(0.15f, Math.min(1f, v / Math.max(max, now)));
        }
        return out;
    }
}
