package dev.aqua.client.gui.home;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.GlassBlur;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.DrawContext;

/** Neutral liquid glass for the title and pause screens; {@link #pill} takes on the accent. */
public final class HomeGlass {
    public static final int TEXT = 0xFFFFFFFF;
    public static final int SOFT = 0xFFD5DAE4;
    private static final int SMOKE = 0xFF14171E;

    private HomeGlass() {}

    /** A floating piece of glass with a shadow. {@code body} 0..1 is how much it darkens what is behind it. */
    public static void panel(DrawContext ctx, float x, float y, float w, float h, float r, float body, float a) {
        Paint.shadow(ctx, x, y, w, h, r, 26, 8, 0.30f * a);
        sheet(ctx, x, y, w, h, r, body, a);
    }

    public static void sheet(DrawContext ctx, float x, float y, float w, float h, float r, float body, float a) {
        if (a <= 0.003f) {
            return;
        }
        if (Glass.on()) {
            GlassBlur.setPasses(Math.round(Aqua.ui().glassBlur.f()));
            float tint = Math.min(0.92f, body * (0.45f + 1.35f * Aqua.ui().glassTint.f()));
            R2D.glass(ctx, x, y, w, h, r, R2D.ALL, 0.35f, Colors.withAlpha(0xFFFFFF, a), Colors.withAlpha(SMOKE, 0.86f * a));
            R2D.roundGradientV(ctx, x, y, w, h, r, Colors.withAlpha(0xFF262B36, tint * 0.8f * a), Colors.withAlpha(SMOKE, tint * a));
            R2D.outlineGradientV(ctx, x, y, w, h, r, 1f, R2D.ALL, Colors.withAlpha(0xFFFFFF, 0.34f * a), Colors.withAlpha(0xFFFFFF, 0.10f * a));
        } else {
            R2D.round(ctx, x, y, w, h, r, Colors.withAlpha(0xFF1D2028, 0.97f * a));
            R2D.outline(ctx, x, y, w, h, r, 1f, Colors.withAlpha(0xFFFFFF, 0.14f * a));
        }
    }

    /** A wide or round button: glass tinted with the accent, light along its upper edge. */
    public static void pill(DrawContext ctx, float x, float y, float w, float h, float hover, float a) {
        if (a <= 0.003f) {
            return;
        }
        float r = h / 2f;
        Paint.shadow(ctx, x, y, w, h, r, 16, 5, 0.22f * a);
        if (hover > 0.01f) {
            Paint.glow(ctx, x, y, w, h, r, 14, Tokens.glow(0.28f * hover * a));
        }
        int tone = Colors.lerp(Colors.lerp(accent(), 0xFFFFFFFF, 0.22f), 0xFF454070, 0.52f);
        float body = 0.62f;
        if (Glass.on()) {
            GlassBlur.setPasses(Math.round(Aqua.ui().glassBlur.f()));
            R2D.glass(ctx, x, y, w, h, r, R2D.ALL, 0.25f, Colors.withAlpha(0xFFFFFF, a), Colors.withAlpha(SMOKE, 0.8f * a));
        } else {
            body = 0.94f;
        }
        R2D.roundGradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.lerp(tone, 0xFFFFFFFF, 0.10f + 0.12f * hover), body * a),
                Colors.withAlpha(Colors.lerp(tone, 0xFF120C26, 0.24f - 0.20f * hover), body * a));
        R2D.outlineGradientV(ctx, x, y, w, h, r, 1.2f, R2D.ALL, Colors.withAlpha(0xFFFFFF, (0.46f + 0.24f * hover) * a), Colors.withAlpha(0xFFFFFF, (0.10f + 0.12f * hover) * a));
        dev.aqua.client.season.SnowyMenus.settle(ctx, x, y, w, h / 2f, 0.9f, a);
    }

    /** A row, chip or button on top of glass; {@code on} fills it with the accent. */
    public static void chip(DrawContext ctx, float x, float y, float w, float h, float r, float hover, float on, float a) {
        R2D.round(ctx, x, y, w, h, r, Colors.withAlpha(0xFFFFFF, (0.10f + 0.10f * hover) * a * (1f - on)));
        if (on > 0.01f) {
            R2D.roundGradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.brighten(accent(), 0.12f + 0.1f * hover), on * a),
                    Colors.withAlpha(accent(), on * a));
        }
        R2D.outlineGradientV(ctx, x, y, w, h, r, 0.8f, R2D.ALL, Colors.withAlpha(0xFFFFFF, (0.20f + 0.12f * hover + 0.15f * on) * a),
                Colors.withAlpha(0xFFFFFF, 0.05f * a));
    }

    public static int accent() {
        return Tokens.accent();
    }

    /** A coloured app tile: rounded square, light from above, white picture. */
    public static void tile(DrawContext ctx, Icon icon, float x, float y, float size, int atlasPx, int top, int bottom, int glyph, float hover, float a) {
        float r = size * 0.235f;
        Paint.shadow(ctx, x, y, size, size, r, size * 0.14f, size * 0.05f, 0.30f * a);
        R2D.roundGradientV(ctx, x, y, size, size, r, Colors.withAlpha(Colors.brighten(top, 0.10f * hover), a), Colors.withAlpha(Colors.brighten(bottom, 0.06f * hover), a));
        R2D.outlineGradientV(ctx, x, y, size, size, r, Math.max(0.8f, size * 0.018f), R2D.ALL, Colors.withAlpha(0xFFFFFF, 0.55f * a), Colors.withAlpha(0xFFFFFF, 0.06f * a));
        float is = size * 0.54f;
        R2D.iconScaled(ctx, icon, x + (size - is) / 2f, y + (size - is) / 2f, is, atlasPx, Colors.withAlpha(glyph, a));
    }

    /** Text straight on the wallpaper, with a soft shade behind it so it reads on a bright one. */
    public static void onPicture(DrawContext ctx, String s, float cx, float cy, float size, Weight w, float a) {
        float tw = AquaFont.width(s, size, w);
        Paint.glow(ctx, cx - tw / 2f, cy - size * 0.2f, tw, size * 0.4f, size * 0.2f, size * 1.1f, Colors.withAlpha(0xFF0A1024, 0.30f * a));
        R2D.textCentered(ctx, s, cx, cy, size, w, Colors.withAlpha(TEXT, a));
    }
}
