package dev.aqua.client.season;

import dev.aqua.client.design.Motion;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Sprites;
import net.minecraft.client.gui.DrawContext;

/** Falling things, strings of lights and settled snow. Positions are formulas of the time: nothing to store or simulate. */
public final class Decor {
    private static final long START = System.nanoTime();

    private Decor() {}

    /** Seconds since the client started; stands still with reduced motion. */
    public static float seconds() {
        return Motion.reduced() ? 8f : (float) ((System.nanoTime() - START) / 1.0e9 % 36000.0);
    }

    /** A steady pseudo-random number 0..1 for (i, k). */
    public static float rnd(int i, int k) {
        int h = i * 0x27d4eb2d + k * 0x165667b1;
        h = (h ^ (h >>> 15)) * 0x85ebca6b;
        h = (h ^ (h >>> 13)) * 0xc2b2ae35;
        return ((h ^ (h >>> 16)) & 0xFFFFFF) / (float) 0x1000000;
    }

    static float wrap(float v, float m) {
        float r = v % m;
        return r < 0 ? r + m : r;
    }

    /** Snowfall over a w x h area: far flakes small, slow and faint, near ones large with their six arms showing. */
    public static void snow(DrawContext ctx, float w, float h, int count, float a) {
        float t = seconds();
        Sprites s = Sprites.begin(ctx);
        for (int i = 0; i < count; i++) {
            float near = (float) Math.pow(rnd(i, 1), 2.2);
            float r = 1.3f + near * 6.2f;
            float fall = 22f + near * 58f + rnd(i, 2) * 12f;
            float sway = (float) Math.sin(t * (0.35f + rnd(i, 3) * 0.6f) + rnd(i, 4) * 6.28f) * (8f + near * 22f);
            float x = wrap(rnd(i, 5) * (w + 60) + sway + t * (6f + near * 10f), w + 60) - 30;
            float y = wrap(rnd(i, 6) * (h + 40) + t * fall, h + 40) - 20;
            float op = (0.45f + 0.45f * rnd(i, 7)) * a;
            int kind = r < 3.2f ? Sprites.DOT : i % 2 == 0 ? Sprites.FLAKE : Sprites.FLAKE_FINE;
            s.add(kind, x, y, kind == Sprites.DOT ? r * 0.8f : r * 1.25f, kind == Sprites.DOT ? r * 0.8f : r * 1.25f,
                    kind == Sprites.DOT ? 0f : t * (rnd(i, 8) - 0.5f) * 1.4f + i, Colors.withAlpha(0xFFFFFF, op));
        }
        s.end();
    }

    /**
     * A string of lights hanging between even points from (x0, y) to (x1, y). {@code size} scales it all;
     * bulbs twinkle one by one.
     */
    public static void lights(DrawContext ctx, float x0, float x1, float y, float size, int[] colors, float a) {
        float t = seconds();
        int spans = Math.max(1, Math.round((x1 - x0) / (150f * size)));
        float span = (x1 - x0) / spans, sag = 15f * size;
        int per = 6;
        Sprites wire = Sprites.begin(ctx);
        int steps = 14;
        for (int i = 0; i < spans; i++) {
            for (int k = 0; k < steps; k++) {
                float u0 = k / (float) steps, u1 = (k + 1) / (float) steps;
                float ax = x0 + (i + u0) * span, bx = x0 + (i + u1) * span;
                float ay = y + hang(u0) * sag, by = y + hang(u1) * sag;
                float dx = bx - ax, dy = by - ay;
                float len = (float) Math.sqrt(dx * dx + dy * dy);
                wire.add(Sprites.SQUARE, (ax + bx) / 2f, (ay + by) / 2f, len / 2f + 0.3f * size, 0.75f * size, (float) Math.atan2(dy, dx), Colors.withAlpha(0xFF12301F, 0.95f * a));
            }
        }
        wire.end();
        Sprites s = Sprites.begin(ctx);
        for (int i = 0; i < spans * per; i++) {
            float u = (i % per + 0.5f) / per;
            float x = x0 + (i / per + u) * span, by = y + hang(u) * sag;
            int c = colors[i % colors.length];
            float tw = 0.5f + 0.5f * (float) Math.sin(t * (1.3f + rnd(i, 1) * 1.4f) + rnd(i, 2) * 6.28f);
            float on = 0.45f + 0.55f * tw * tw * (3 - 2 * tw);
            s.add(Sprites.GLOW, x, by + 6 * size, 17 * size, Colors.withAlpha(c, 0.50f * on * a));
            s.add(Sprites.SQUARE, x, by + 1.4f * size, 1.7f * size, 1.8f * size, 0f, Colors.withAlpha(0xFF1C2A22, a));
            s.add(Sprites.DOT, x, by + 6.4f * size, 3.3f * size, 4.5f * size, 0f, Colors.withAlpha(Colors.lerp(Colors.darken(c, 0.35f), c, on), a));
            s.add(Sprites.DOT, x - 0.9f * size, by + 5f * size, 1.1f * size, 1.6f * size, 0.3f, Colors.withAlpha(0xFFFFFF, (0.35f + 0.55f * on) * a));
        }
        s.end();
    }

    private static float hang(float u) {
        return 4f * u * (1f - u);
    }

    /** Snow lying on the top edge of a card with corner radius {@code r}. */
    public static void cap(DrawContext ctx, float x, float y, float w, float r, float size, float a) {
        float from = x + r * 0.55f, to = x + w - r * 0.55f;
        if (to - from < 8f * size) {
            return;
        }
        int seed = Math.round(x * 3.7f + w * 1.3f);
        Sprites s = Sprites.begin(ctx);
        int n = Math.max(3, Math.round((to - from) / (6.5f * size)));
        for (int pass = 0; pass < 2; pass++) {
            int c = Colors.withAlpha(pass == 0 ? 0xFFC3D6EE : 0xFFFFFFFF, a);
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n;
                // Thin at the ends, uneven in between.
                float edge = Math.min(1f, Math.min(u, 1f - u) * n / 2.5f + 0.35f);
                float high = (2.4f + 2.6f * rnd(seed + i / 3, 9) + 1.4f * rnd(seed + i, 4)) * edge * size;
                float cx = from + u * (to - from);
                s.add(Sprites.DOT, cx, y + (pass == 0 ? 1.1f : 0f) * size, 6.2f * size * edge + 1f, high, 0f, c);
            }
        }
        s.end();
    }
}
