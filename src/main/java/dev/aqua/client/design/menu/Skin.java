package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.GlassBlur;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.DrawContext;

/**
 * What the menu is made of: panes of liquid glass that bend the world behind them, quieter layers
 * that sit on the glass, coloured icon tiles, segmented controls and headings. Everything takes its
 * colours from the chosen theme and its glass from the glass settings; the Solid style draws the
 * same shapes without any blur.
 */
final class Skin {
    private Skin() {}

    static final int WHITE = 0xFFFFFFFF;
    static final int BLACK = 0xFF000000;
    static final float WINDOW_R = 22;
    static final float GROUP_R = 13;

    static final int RED = 0xFFFF5F57;
    static final int YELLOW = 0xFFFEBC2E;
    static final int GREEN = 0xFF28C840;

    // ------------------------------------------------------------------ glass

    /** A window: the glass itself, its tint, light from above and the lit rim. */
    static void window(DrawContext ctx, float x, float y, float w, float h, float r, float a, float focus) {
        Paint.shadow(ctx, x, y, w, h, r, 52, 20, (0.26f + 0.20f * focus) * a);
        glass(ctx, x, y, w, h, r, a, 0.40f, 0.60f);
    }

    /** Dock, control centre and other small floating panes: clearer than a window. */
    static void pane(DrawContext ctx, float x, float y, float w, float h, float r, float a) {
        Paint.shadow(ctx, x, y, w, h, r, 34, 12, 0.32f * a);
        glass(ctx, x, y, w, h, r, a, 0.26f, 0.55f);
    }

    /** A settings panel: glass so deep that the page under it is only a glimmer. */
    static void panel(DrawContext ctx, float x, float y, float w, float h, float r, float a) {
        if (a <= 0.003f) {
            return;
        }
        Paint.shadow(ctx, x, y, w, h, r, 60, 22, 0.55f * a);
        int base = Tokens.bgPanel();
        if (Aqua.ui().glass()) {
            R2D.glass(ctx, x, y, w, h, r, R2D.ALL, 0.22f, Colors.fade(WHITE, a), Colors.withAlpha(base, a));
        }
        float t = Aqua.ui().glass() ? 0.80f : 0.985f;
        Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.lerp(base, Tokens.accent(), 0.10f), t * a), Colors.withAlpha(Colors.lerp(base, Tokens.accent(), 0.03f), (t + 0.06f) * a));
        Paint.borderV(ctx, x, y, w, h, r, 1f, Colors.withAlpha(Colors.lerp(WHITE, Tokens.accent(), 0.25f), 0.34f * a), Colors.withAlpha(WHITE, 0.09f * a));
    }

    /** Lists and dialogs that float over other content: nearly solid, because text lies under them. */
    static void popup(DrawContext ctx, float x, float y, float w, float h, float r, float a) {
        Paint.shadow(ctx, x, y, w, h, r, 34, 12, 0.45f * a);
        int top = Colors.lerp(Tokens.bgPanel(), Tokens.cardTop(), 0.9f);
        Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.lerp(top, WHITE, 0.03f), 0.97f * a), Colors.withAlpha(Tokens.bgPanel(), 0.97f * a));
        rim(ctx, x, y, w, h, r, 0.26f, a);
    }

    private static void glass(DrawContext ctx, float x, float y, float w, float h, float r, float a, float tintFrom, float tintRange) {
        if (a <= 0.003f) {
            return;
        }
        int base = Colors.lerp(Tokens.bgBase(), Tokens.bgPanel(), 0.6f);
        if (Aqua.ui().glass()) {
            float t = Math.min(0.96f, tintFrom + tintRange * Aqua.ui().glassTint.f());
            GlassBlur.setPasses(Math.round(Aqua.ui().glassBlur.f()));
            R2D.glass(ctx, x, y, w, h, r, R2D.ALL, 0.22f, Colors.fade(WHITE, a), Colors.withAlpha(base, a));
            Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.lerp(base, WHITE, 0.07f), t * 0.94f * a), Colors.withAlpha(base, t * a));
            // Light falls from above and pools along the top edge.
            Paint.gradientV(ctx, x, y, w, Math.min(h, 90), r, Colors.withAlpha(WHITE, 0.07f * a), Colors.withAlpha(WHITE, 0f));
            rim(ctx, x, y, w, h, r, 0.42f, a);
        } else {
            Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.lerp(Tokens.bgPanel(), Tokens.cardTop(), 0.35f), 0.985f * a),
                    Colors.withAlpha(Tokens.bgPanel(), 0.985f * a));
            rim(ctx, x, y, w, h, r, 0.20f, a);
        }
    }

    /** The edge of the glass: a dark line outside and a bright one inside that fades downwards. */
    private static void rim(DrawContext ctx, float x, float y, float w, float h, float r, float light, float a) {
        Paint.border(ctx, x - 0.8f, y - 0.8f, w + 1.6f, h + 1.6f, r + 0.8f, 1f, Colors.withAlpha(BLACK, 0.34f * a));
        Paint.borderV(ctx, x, y, w, h, r, 1f, Colors.withAlpha(WHITE, light * a), Colors.withAlpha(WHITE, light * 0.32f * a));
    }

    /** The ground of a grouped inset list. */
    static void group(DrawContext ctx, float x, float y, float w, float h, float a) {
        Paint.fill(ctx, x, y, w, h, GROUP_R, Colors.withAlpha(WHITE, 0.055f * a));
        Paint.borderV(ctx, x, y, w, h, GROUP_R, 1f, Colors.withAlpha(WHITE, 0.10f * a), Colors.withAlpha(WHITE, 0.045f * a));
    }

    /** A card on the glass; {@code hover} lifts it, {@code on} lights its edge in {@code tone}. */
    static void card(DrawContext ctx, float x, float y, float w, float h, float r, float hover, float on, int tone, float a) {
        if (hover > 0.01f) {
            Paint.shadow(ctx, x, y, w, h, r, 16, 5, 0.20f * hover * a);
        }
        Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(WHITE, (0.075f + 0.045f * hover) * a), Colors.withAlpha(WHITE, (0.045f + 0.035f * hover) * a));
        if (on > 0.01f) {
            Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(tone, 0.13f * on * a), Colors.withAlpha(tone, 0.04f * on * a));
        }
        Paint.borderV(ctx, x, y, w, h, r, 1f, Colors.withAlpha(Colors.lerp(WHITE, tone, 0.45f * on), (0.13f + 0.09f * hover + 0.16f * on) * a),
                Colors.withAlpha(WHITE, (0.05f + 0.04f * hover) * a));
        dev.aqua.client.season.SnowyMenus.settle(ctx, x, y, w, r, 0.85f, a);
    }

    // ------------------------------------------------------------------ icons

    /** A quiet icon tile of glass. */
    static void tile(DrawContext ctx, Icon icon, float x, float y, float size, float a) {
        float r = size * 0.29f;
        Paint.fill(ctx, x, y, size, size, r, Colors.withAlpha(WHITE, 0.075f * a));
        Paint.borderV(ctx, x, y, size, size, r, 1f, Colors.withAlpha(WHITE, 0.14f * a), Colors.withAlpha(WHITE, 0.05f * a));
        float is = size * 0.54f;
        Paint.icon(ctx, icon, x + (size - is) / 2f, y + (size - is) / 2f, is, Colors.withAlpha(Colors.lerp(Tokens.textSecondary(), Tokens.textPrimary(), 0.35f), a));
    }

    /** A module's tile: grey glass while off, the lit accent while on. */
    static void moduleTile(DrawContext ctx, Icon icon, float x, float y, float size, float on, float a) {
        Paint.iconTile(ctx, icon, x, y, size, on, a);
    }

    // ------------------------------------------------------------------ text

    /** The name above a group. */
    static void heading(DrawContext ctx, String text, float x, float y, float a) {
        Type.BUTTON.draw(ctx, text, x, y, Colors.withAlpha(Tokens.textPrimary(), 0.92f * a));
    }

    // ------------------------------------------------------------------ controls

    static final float SEGMENT_H = 34;

    static float segmentedWidth(String[] labels) {
        float w = 6;
        for (String l : labels) {
            w += Type.BODY_MEDIUM.width(l) + 28;
        }
        return w;
    }

    /** A segmented control centred on {@code cy}, {@code w} wide; returns the picked index. */
    static int segmented(Gui g, String id, float x, float cy, float w, String[] labels, int index) {
        DrawContext ctx = g.ctx;
        float a = g.alpha;
        float h = SEGMENT_H;
        float y = cy - h / 2f;
        Paint.gradientV(ctx, x, y, w, h, h / 2f, Colors.withAlpha(WHITE, 0.085f * a), Colors.withAlpha(WHITE, 0.06f * a));
        Paint.borderV(ctx, x, y, w, h, h / 2f, 1f, Colors.withAlpha(WHITE, 0.13f * a), Colors.withAlpha(WHITE, 0.07f * a));
        float natural = segmentedWidth(labels) - 6;
        float spare = (w - 6 - natural) / labels.length;
        float[] left = new float[labels.length + 1];
        left[0] = x + 3;
        for (int i = 0; i < labels.length; i++) {
            left[i + 1] = left[i] + Type.BODY_MEDIUM.width(labels[i]) + 28 + spare;
        }
        int shown = Math.max(0, Math.min(labels.length - 1, index));
        float px = g.spring(id + "#x", left[shown] - x, Motion.SNAPPY).target(left[shown] - x).get() + x;
        float pw = g.spring(id + "#w", left[shown + 1] - left[shown], Motion.SNAPPY).target(left[shown + 1] - left[shown]).get();
        Paint.glow(ctx, px, y + 3, pw, h - 6, (h - 6) / 2f, 9, Tokens.glow(0.30f * a));
        Paint.gradientH(ctx, px, y + 3, pw, h - 6, (h - 6) / 2f, Colors.withAlpha(Tokens.gradientEnd(), a), Colors.withAlpha(Tokens.gradientStart(), a));
        Paint.borderV(ctx, px, y + 3, pw, h - 6, (h - 6) / 2f, 1f, Colors.withAlpha(WHITE, 0.30f * a), Colors.withAlpha(WHITE, 0.08f * a));
        int out = index;
        for (int i = 0; i < labels.length; i++) {
            float lw = left[i + 1] - left[i];
            boolean over = g.hover(left[i], y, lw, h);
            g.place(id + "#" + i, left[i], y, lw, h);
            Type.BODY_MEDIUM.drawCentered(ctx, Type.BODY_MEDIUM.fit(labels[i], lw - 6), left[i] + lw / 2f, cy,
                    Colors.withAlpha(i == shown ? Tokens.onAccent() : over ? Tokens.textPrimary() : Tokens.textSecondary(), a));
            if (g.click(left[i], y, lw, h) && i != index) {
                UiSounds.click(1.05f);
                out = i;
            }
        }
        return out;
    }

    /** A filter chip; returns true when clicked. */
    static boolean chip(Gui g, String id, float x, float cy, float w, String label, boolean on) {
        float h = 28;
        float y = cy - h / 2f;
        g.place(id, x, y, w, h);
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over);
        float s = g.spring(id + "#on", on ? 1f : 0f, Motion.SNAPPY).target(on).get01();
        float a = g.alpha;
        Paint.fill(g.ctx, x, y, w, h, h / 2f, Colors.withAlpha(WHITE, (0.07f + 0.05f * hov) * (1f - s) * a));
        if (s > 0.01f) {
            Paint.gradientH(g.ctx, x, y, w, h, h / 2f, Colors.withAlpha(Tokens.gradientStart(), s * a), Colors.withAlpha(Tokens.gradientEnd(), s * a));
        }
        Paint.borderV(g.ctx, x, y, w, h, h / 2f, 1f, Colors.withAlpha(WHITE, 0.18f * a), Colors.withAlpha(WHITE, 0.05f * a));
        Type.BODY_MEDIUM.drawCentered(g.ctx, label, x + w / 2f, cy,
                Colors.withAlpha(Colors.lerp(Tokens.textSecondary(), Tokens.onAccent(), s), a));
        if (g.click(x, y, w, h)) {
            UiSounds.click(1.05f);
            return true;
        }
        return false;
    }

    static float chipWidth(String label) {
        return Type.BODY_MEDIUM.width(label) + 28;
    }

    /** A flat icon button of a title bar: no ground until the mouse is over it. */
    static boolean toolButton(Gui g, String id, float x, float cy, Icon icon, String tip, boolean on) {
        g.place(id, x, cy - 15, 30, 30);
        float s = 30;
        boolean over = g.hover(x, cy - s / 2f, s, s);
        float hov = Math.max(g.hoverFade(id, over), on ? 0.9f : 0f);
        if (hov > 0.01f) {
            Paint.fill(g.ctx, x, cy - s / 2f, s, s, 9, Colors.withAlpha(WHITE, 0.12f * hov * g.alpha));
        }
        Paint.icon(g.ctx, icon, x + s / 2f - 8, cy - 8, 16, Colors.withAlpha(Colors.lerp(Tokens.textSecondary(), Tokens.textPrimary(), hov), g.alpha));
        if (over) {
            g.tooltip(tip);
        }
        if (g.click(x, cy - s / 2f, s, s)) {
            UiSounds.click(1f);
            return true;
        }
        return false;
    }

    /** A thin scrollbar inside the right edge of a view. */
    static void scrollbar(DrawContext ctx, float x, float y, float h, float content, float scroll, float a) {
        float max = content - h;
        if (max <= 1 || a <= 0.01f) {
            return;
        }
        float th = Math.max(34, h * h / content);
        float ty = y + (h - th) * Math.max(0f, Math.min(1f, scroll / max));
        Paint.fill(ctx, x, ty, 3.5f, th, 1.75f, Colors.withAlpha(WHITE, 0.24f * a));
    }
}
