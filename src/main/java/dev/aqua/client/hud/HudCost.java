package dev.aqua.client.hud;

/**
 * How long Aqua's HUD takes to build each frame on the render thread, measured where it is drawn:
 * the elements ({@link HudManager#render}) and the custom hotbar. Used by the in-game tests and
 * cheap enough (two clock reads a frame) to stay on.
 */
public final class HudCost {
    private HudCost() {}

    public static final int ELEMENTS = 0;
    public static final int HOTBAR = 1;

    private static final long[] SUM = new long[2];
    private static final long[] COUNT = new long[2];

    public static void add(int part, long nanos) {
        SUM[part] += nanos;
        COUNT[part]++;
    }

    public static void reset() {
        SUM[0] = SUM[1] = 0;
        COUNT[0] = COUNT[1] = 0;
    }

    /** Average microseconds per frame since {@link #reset()}. */
    public static double micros(int part) {
        return COUNT[part] == 0 ? 0 : SUM[part] / 1000.0 / COUNT[part];
    }

    public static long frames(int part) {
        return COUNT[part];
    }
}
