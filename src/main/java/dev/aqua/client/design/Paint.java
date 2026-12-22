package dev.aqua.client.design;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.RingState;
import dev.aqua.client.render.RoundedRectState;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2f;

/**
 * The design system's drawing primitives and surfaces. Every shape is a signed-distance rounded
 * rectangle or ellipse, anti-aliased by the GPU at any scale; glows and shadows are soft
 * falloffs of the same shapes. Coordinates are logical pixels when drawn inside
 * {@link Logical#push}.
 *
 * <p>The surfaces (card, modal, glass button, accent pill, icon tile, toggle, slider, key cap)
 * take their colours from {@link Tokens} and their state as 0..1 values from {@link Spring}s, so
 * hover and on/off changes animate by simply passing the spring's value.
 */
public final class Paint {
    private Paint() {}

    private static final int WHITE = 0xFFFFFFFF;
    private static final int BLACK = 0xFF000000;

    // ------------------------------------------------------------------ shapes

    private static void shape(DrawContext ctx, float x, float y, float w, float h, float r, float border, float softness,
                              int tl, int tr, int br, int bl) {
        if (w <= 0 || h <= 0) {
            return;
        }
        if (Colors.alpha(tl) == 0 && Colors.alpha(tr) == 0 && Colors.alpha(br) == 0 && Colors.alpha(bl) == 0) {
            return;
        }
        ctx.state.addSimpleElement(new RoundedRectState(new Matrix3x2f(ctx.getMatrices()), x, y, w, h, r, border, softness,
                R2D.ALL, tl, tr, br, bl, ctx.scissorStack.peekLast()));
    }

    public static void fill(DrawContext ctx, float x, float y, float w, float h, float r, int color) {
        shape(ctx, x, y, w, h, r, 0, 0, color, color, color, color);
    }

    public static void gradientH(DrawContext ctx, float x, float y, float w, float h, float r, int left, int right) {
        shape(ctx, x, y, w, h, r, 0, 0, left, right, right, left);
    }

    public static void gradientV(DrawContext ctx, float x, float y, float w, float h, float r, int top, int bottom) {
        shape(ctx, x, y, w, h, r, 0, 0, top, top, bottom, bottom);
    }

    /** Rounded outline of {@code width} drawn inside the shape's edge. */
    public static void border(DrawContext ctx, float x, float y, float w, float h, float r, float width, int color) {
        shape(ctx, x, y, w, h, r, Math.max(0.05f, width), 0, color, color, color, color);
    }

    public static void borderV(DrawContext ctx, float x, float y, float w, float h, float r, float width, int top, int bottom) {
        shape(ctx, x, y, w, h, r, Math.max(0.05f, width), 0, top, top, bottom, bottom);
    }

    public static void borderH(DrawContext ctx, float x, float y, float w, float h, float r, float width, int left, int right) {
        shape(ctx, x, y, w, h, r, Math.max(0.05f, width), 0, left, right, right, left);
    }

    /** Soft halo around a rounded rectangle: {@code spread} logical px of falloff. */
    public static void glow(DrawContext ctx, float x, float y, float w, float h, float r, float spread, int color) {
        if (spread <= 0) {
            return;
        }
        if (spread > 60) {
            // The shader keeps up to 64 units of softness; draw larger glows at a smaller scale.
            float k = spread / 60f;
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().translate(x + w / 2f, y + h / 2f);
            ctx.getMatrices().scale(k, k);
            shape(ctx, -w / 2f / k, -h / 2f / k, w / k, h / k, r / k, 0, 60f, color, color, color, color);
            ctx.getMatrices().popMatrix();
            return;
        }
        shape(ctx, x, y, w, h, r, 0, spread, color, color, color, color);
    }

    /** Soft dark drop shadow, offset down by {@code dy}. */
    public static void shadow(DrawContext ctx, float x, float y, float w, float h, float r, float spread, float dy, float alpha) {
        glow(ctx, x, y + dy, w, h, r, spread, Colors.withAlpha(BLACK, alpha));
    }

    /** Large radial glow centred at (cx, cy) that fades to nothing at {@code radius}. */
    public static void radial(DrawContext ctx, float cx, float cy, float radius, int color) {
        if (radius <= 0 || Colors.alpha(color) == 0) {
            return;
        }
        float k = radius / 48f;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(cx, cy);
        ctx.getMatrices().scale(k, k);
        shape(ctx, -0.5f, -0.5f, 1f, 1f, 0.5f, 0, 48f, color, color, color, color);
        ctx.getMatrices().popMatrix();
    }

    public static void circle(DrawContext ctx, float cx, float cy, float radius, int color) {
        fill(ctx, cx - radius, cy - radius, radius * 2, radius * 2, radius, color);
    }

    /**
     * Ellipse ring (a thin line) centred at (cx, cy); the colour runs from {@code left} to
     * {@code right} and the back half (top) fades to {@code back} of its strength.
     */
    public static void ring(DrawContext ctx, float cx, float cy, float rx, float ry, float width, float back, int left, int right) {
        ctx.state.addSimpleElement(new RingState(new Matrix3x2f(ctx.getMatrices()), cx, cy, rx, ry, width, 0f, back, left, right,
                ctx.scissorStack.peekLast()));
    }

    /** The glow of an ellipse ring ({@code spread} logical px of falloff each side of the line). */
    public static void ringGlow(DrawContext ctx, float cx, float cy, float rx, float ry, float width, float spread, float back,
                                int left, int right) {
        ctx.state.addSimpleElement(new RingState(new Matrix3x2f(ctx.getMatrices()), cx, cy, rx, ry, width, spread, back, left, right,
                ctx.scissorStack.peekLast()));
    }

    public static void icon(DrawContext ctx, Icon icon, float x, float y, float size, int color) {
        R2D.icon(ctx, icon, x, y, size, color);
    }

    /** A hairline divider (white at 6%), one physical pixel thick. */
    public static void hairline(DrawContext ctx, float x, float y, float w, float alpha) {
        fill(ctx, x, y, w, Logical.hairline(), 0, Colors.withAlpha(WHITE, 0.06f * alpha));
    }

    // ------------------------------------------------------------------ surfaces

    /**
     * Module card: a dark glass gradient in the theme's colours, 1 px border, a faint lit top edge and a soft
     * shadow. {@code hover} brightens fill and border; {@code on} adds a faint accent glow along
     * the border.
     */
    public static void card(DrawContext ctx, float x, float y, float w, float h, float hover, float on, float alpha) {
        if (alpha <= 0.003f) {
            return;
        }
        // As in the reference: a dark, nearly solid card; being on shows in the icon and switch, so the
        // card itself only takes a faint violet edge.
        float r = 18;
        shadow(ctx, x, y, w, h, r, 20, 7, 0.32f * alpha);
        boolean violet = Tokens.violet();
        int top = Colors.lerp(violet ? 0xFF1A1426 : Colors.lerp(Tokens.bgPanel(), Tokens.cardTop(), 0.55f), WHITE, 0.03f * hover);
        int bottom = Colors.lerp(violet ? 0xFF110C1A : Colors.lerp(Tokens.bgPanel(), Tokens.bgBase(), 0.35f), WHITE, 0.015f * hover);
        if (on > 0.003f) {
            top = Colors.lerp(top, Tokens.accent(), 0.035f * on);
        }
        gradientV(ctx, x, y, w, h, r, Colors.withAlpha(top, 0.9f * alpha), Colors.withAlpha(bottom, 0.9f * alpha));
        // Lit top edge, inside the border.
        borderV(ctx, x + 1, y + 1, w - 2, h - 2, r - 1, 1f, Colors.fade(Tokens.CARD_HIGHLIGHT, alpha * (1f + hover)), 0);
        int edge = Colors.withAlpha(WHITE, (0.075f + 0.05f * hover) * alpha);
        if (on > 0.003f) {
            border(ctx, x, y, w, h, r, 1f, Colors.lerp(edge, Colors.withAlpha(Tokens.gradientEnd(), 0.22f * alpha), on));
        } else {
            border(ctx, x, y, w, h, r, 1f, edge);
        }
    }

    /** Modal sheet: the panel colour at 92%, 1 px border, big soft shadow. */
    public static void modal(DrawContext ctx, float x, float y, float w, float h, float alpha) {
        if (alpha <= 0.003f) {
            return;
        }
        float r = Tokens.RADIUS_MODAL;
        shadow(ctx, x, y, w, h, r, 48, 16, 0.55f * alpha);
        gradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.lerp(Tokens.bgPanel(), Tokens.cardTop(), 0.35f), 0.94f * alpha),
                Colors.withAlpha(Tokens.bgPanel(), 0.92f * alpha));
        borderV(ctx, x + 1, y + 1, w - 2, h - 2, r - 1, 1f, Colors.withAlpha(WHITE, 0.06f * alpha), 0);
        border(ctx, x, y, w, h, r, 1f, Colors.withAlpha(WHITE, 0.08f * alpha));
    }

    /** Round or pill-shaped glass button (tab icons, search pill, secondary buttons). */
    public static void glassButton(DrawContext ctx, float x, float y, float w, float h, float hover, float alpha) {
        float r = Math.min(w, h) / 2f;
        shadow(ctx, x, y, w, h, r, 10, 3, 0.25f * alpha);
        gradientV(ctx, x, y, w, h, r, Colors.withAlpha(WHITE, (0.075f + 0.045f * hover) * alpha),
                Colors.withAlpha(WHITE, (0.04f + 0.035f * hover) * alpha));
        borderV(ctx, x, y, w, h, r, 1f, Colors.withAlpha(WHITE, (0.13f + 0.08f * hover) * alpha),
                Colors.withAlpha(WHITE, (0.05f + 0.04f * hover) * alpha));
    }

    /** Accent-gradient pill with its glow (active tab, primary buttons, selected orbit node). */
    public static void accentPill(DrawContext ctx, float x, float y, float w, float h, float glow, float alpha) {
        float r = Math.min(w, h) / 2f;
        if (glow > 0.003f) {
            glow(ctx, x, y, w, h, r, 18, Tokens.glow(0.45f * glow * alpha));
        }
        gradientH(ctx, x, y, w, h, r, Colors.withAlpha(Tokens.gradientStart(), alpha), Colors.withAlpha(Tokens.gradientEnd(), alpha));
        borderV(ctx, x, y, w, h, r, 1f, Colors.withAlpha(WHITE, 0.28f * alpha), Colors.withAlpha(WHITE, 0.04f * alpha));
    }

    /**
     * Icon tile at the top-left of a card: dim glass with a grey icon when off, the accent gradient
     * with a white icon and a soft glow when on ({@code on} 0..1 crossfades).
     */
    public static void iconTile(DrawContext ctx, Icon icon, float x, float y, float size, float on, float alpha) {
        float r = size >= 40 ? Tokens.RADIUS_TILE_LARGE : Tokens.RADIUS_TILE;
        float off = 1f - on;
        if (off > 0.003f) {
            fill(ctx, x, y, size, size, r, Colors.fade(Tokens.ICON_TILE_OFF, off * alpha));
            border(ctx, x, y, size, size, r, 1f, Colors.withAlpha(WHITE, 0.05f * off * alpha));
        }
        if (on > 0.003f) {
            glow(ctx, x, y, size, size, r, 12, Tokens.glow(0.40f * on * alpha));
            gradientV(ctx, x, y, size, size, r, Colors.withAlpha(Tokens.gradientEnd(), on * alpha),
                    Colors.withAlpha(Tokens.gradientStart(), on * alpha));
            borderV(ctx, x, y, size, size, r, 1f, Colors.withAlpha(WHITE, 0.30f * on * alpha), Colors.withAlpha(WHITE, 0.05f * on * alpha));
        }
        float is = size * 0.54f;
        int color = Colors.lerp(Tokens.iconOff(), WHITE, on);
        icon(ctx, icon, x + (size - is) / 2f, y + (size - is) / 2f, is, Colors.fade(color, alpha));
    }

    /** Toggle switch (36x20): grey track off, accent gradient on, white knob that slides. */
    public static void toggle(DrawContext ctx, float x, float y, float on, float hover, float alpha) {
        float w = Tokens.TOGGLE_W;
        float h = Tokens.TOGGLE_H;
        float r = h / 2f;
        float t = Math.max(0f, Math.min(1f, on));
        fill(ctx, x, y, w, h, r, Colors.fade(Colors.lerp(Tokens.toggleOff(), WHITE, hover * 0.08f), (1f - t * 0.999f) * alpha));
        if (t > 0.003f) {
            glow(ctx, x, y, w, h, r, 10, Tokens.glow(0.35f * t * alpha));
            gradientH(ctx, x, y, w, h, r, Colors.withAlpha(Tokens.gradientStart(), t * alpha), Colors.withAlpha(Tokens.gradientEnd(), t * alpha));
        }
        border(ctx, x, y, w, h, r, 1f, Colors.withAlpha(WHITE, (0.06f + 0.06f * hover) * alpha));
        float knob = h - 6f;
        // The knob may overshoot a little with a bouncy spring; keep it inside the track.
        float kx = x + 3f + (w - 6f - knob) * Math.max(-0.04f, Math.min(1.04f, on));
        shadow(ctx, kx, y + 3f, knob, knob, knob / 2f, 4, 1, 0.35f * alpha);
        circle(ctx, kx + knob / 2f, y + h / 2f, knob / 2f, Colors.withAlpha(Tokens.KNOB, alpha));
    }

    /** Slider: thin track, accent-gradient fill up to {@code t}, white round knob. */
    public static void slider(DrawContext ctx, float x, float cy, float w, float t, float hover, float alpha) {
        float th = 4f;
        t = Math.max(0f, Math.min(1f, t));
        fill(ctx, x, cy - th / 2f, w, th, th / 2f, Colors.withAlpha(WHITE, 0.10f * alpha));
        float fw = w * t;
        if (fw > 0.5f) {
            gradientH(ctx, x, cy - th / 2f, fw, th, th / 2f, Colors.withAlpha(Tokens.gradientStart(), alpha),
                    Colors.withAlpha(Tokens.gradientEnd(), alpha));
        }
        float kr = 7f + hover;
        float kx = x + fw;
        glow(ctx, kx - kr, cy - kr, kr * 2, kr * 2, kr, 8, Tokens.glow(0.25f * hover * alpha));
        shadow(ctx, kx - kr, cy - kr, kr * 2, kr * 2, kr, 5, 1, 0.4f * alpha);
        circle(ctx, kx, cy, kr, Colors.withAlpha(Tokens.KNOB, alpha));
    }

    /**
     * Key cap chip (a keybind like "R" or "Right Shift"), vertically centred on {@code cy}.
     * Returns its width.
     */
    public static float keycap(DrawContext ctx, String text, Icon icon, float x, float cy, float hover, float alpha) {
        Type t = Type.CHIP;
        float h = 18f;
        float is = icon != null ? 10f : 0f;
        float w = Math.max(h, t.width(text) + 12f + (icon != null ? is + 4f : 0f));
        float y = cy - h / 2f;
        fill(ctx, x, y, w, h, 6f, Colors.withAlpha(WHITE, (0.07f + 0.04f * hover) * alpha));
        borderV(ctx, x, y, w, h, 6f, 1f, Colors.withAlpha(WHITE, 0.14f * alpha), Colors.withAlpha(WHITE, 0.05f * alpha));
        float tx = x + (w - t.width(text) - (icon != null ? is + 4f : 0f)) / 2f;
        if (icon != null) {
            icon(ctx, icon, tx, cy - is / 2f, is, Colors.withAlpha(Tokens.textSecondary(), alpha));
            tx += is + 4f;
        }
        t.drawMid(ctx, text, tx, cy, Colors.withAlpha(Tokens.textSecondary(), alpha));
        return w;
    }

    /** Small-caps section label with an accent dot ("• LOOK"). */
    public static void sectionLabel(DrawContext ctx, String text, float x, float cy, float alpha) {
        circle(ctx, x + 2.5f, cy, 2.5f, Colors.withAlpha(Tokens.accent(), alpha));
        glow(ctx, x, cy - 2.5f, 5, 5, 2.5f, 5, Tokens.glow(0.5f * alpha));
        Type.LABEL.drawMid(ctx, text, x + 11f, cy, Colors.withAlpha(Tokens.textSecondary(), 0.85f * alpha));
    }

    /** Status dot with a soft glow (online, active). */
    public static void dot(DrawContext ctx, float cx, float cy, float r, int color, float alpha) {
        glow(ctx, cx - r, cy - r, r * 2, r * 2, r, r * 2.5f, Colors.fade(Colors.withAlpha(color, 0.55f), alpha));
        circle(ctx, cx, cy, r, Colors.fade(color, alpha));
    }

    // ------------------------------------------------------------------ atmosphere

    /**
     * A few slowly drifting, twinkling star dots over an area (menu backgrounds). Positions come from
     * a fixed hash, so the field is the same every time and costs nothing to keep.
     */
    public static void stars(DrawContext ctx, float x, float y, float w, float h, float seconds, float alpha) {
        int count = Math.max(12, Math.min(140, Math.round(w * h / 10000f)));
        for (int i = 0; i < count; i++) {
            float hx = hash(i * 3 + 1);
            float hy = hash(i * 3 + 2);
            float hs = hash(i * 3 + 3);
            float speed = 2f + hs * 5f;
            float px = x + wrap(hx * w - seconds * speed * 0.6f, w);
            float py = y + wrap(hy * h - seconds * speed, h);
            float size = 0.6f + hs * hs * 0.89f;
            float tw = 0.55f + 0.45f * (float) Math.sin(seconds * (0.6f + hs * 1.7f) + i * 1.7f);
            float a = (0.25f + 0.55f * hs) * tw * alpha;
            int c = Colors.lerp(0xFFFFFFFF, Tokens.gradientEnd(), hash(i * 7 + 5) * 0.5f);
            if (size > 1.4f) {
                glow(ctx, px - size, py - size, size * 2, size * 2, size, size * 3f, Colors.withAlpha(c, 0.25f * a));
            }
            circle(ctx, px, py, size, Colors.withAlpha(c, a));
        }
    }

    private static float wrap(float v, float range) {
        float m = v % range;
        return m < 0 ? m + range : m;
    }

    private static float hash(int n) {
        int x = n * 0x27d4eb2d;
        x ^= x >>> 15;
        x *= 0x2c1b3c6d;
        x ^= x >>> 12;
        x *= 0x297a2d39;
        x ^= x >>> 15;
        return (x & 0xFFFFFF) / (float) 0x1000000;
    }
}
