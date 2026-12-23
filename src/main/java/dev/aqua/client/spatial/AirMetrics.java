package dev.aqua.client.spatial;

import dev.aqua.client.render.surface.GuiSurface;

/**
 * The size "the window" has for code that runs inside a panel in the air. While a surface is drawn, or
 * a screen in the air handles a click, the game's Window reports the panel's size and scale (see
 * {@code AirWindowSizeMixin}), so layouts, tooltips and text sharpness are right without the screen
 * knowing where it is shown.
 */
public final class AirMetrics {
    private static boolean on;
    private static int w, h, scale;

    private AirMetrics() {}

    static void with(int width, int height, int s, Runnable body) {
        boolean wasOn = on;
        int ow = w, oh = h, os = scale;
        on = true;
        w = width;
        h = height;
        scale = Math.max(1, s);
        try {
            body.run();
        } finally {
            on = wasOn;
            w = ow;
            h = oh;
            scale = os;
        }
    }

    /** Runs {@code body} with the real window's size again. */
    static void real(Runnable body) {
        boolean wasOn = on;
        on = false;
        try {
            body.run();
        } finally {
            on = wasOn;
        }
    }

    public static boolean active() {
        return on || GuiSurface.current() != null;
    }

    public static int width() {
        GuiSurface s = GuiSurface.current();
        return s != null ? s.width() : w;
    }

    public static int height() {
        GuiSurface s = GuiSurface.current();
        return s != null ? s.height() : h;
    }

    public static int scale() {
        GuiSurface s = GuiSurface.current();
        return s != null ? s.scale() : scale;
    }
}
