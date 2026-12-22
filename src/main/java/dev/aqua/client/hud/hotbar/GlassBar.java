package dev.aqua.client.hud.hotbar;

import dev.aqua.client.design.Paint;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.DrawContext;

/**
 * One smooth status bar (health, hunger, armour, air, mount): a glass capsule with a liquid fill,
 * an icon and a number. A loss leaves a pale trail that drains after it and flashes the rim; an
 * extra amount (absorption) follows the fill in its own colour; a preview (food you hold) pulses
 * where the fill will reach.
 */
final class GlassBar {
    private static final int WHITE = 0xFFFFFFFF;

    private final Anim fill = new Anim(0f, 180f);
    private final Anim trail = new Anim(0f, 620f);
    private final Anim extra = new Anim(0f, 180f);
    private final Anim flash = new Anim(0f, 420f);
    /** Shown or hidden (air and mount bars come and go). */
    final Anim shown = new Anim(0f, 200f);
    private float last = Float.NaN;
    private int color;
    private boolean started;

    /** What to draw this frame. */
    float value;
    float bonus;
    float max = 20f;
    int tone;
    int bonusTone = 0xFFFFC83D;
    Icon icon = Icon.HEART;
    String label = "";
    String bonusLabel = "";
    /** Fill the bar would gain (0..max), shown pulsing. */
    float preview;
    /** Thin lighter line along the top of the fill, 0..max (saturation), and its preview. */
    float under;
    float underPreview;
    boolean urgent;
    boolean numbers = true;

    void reset() {
        started = false;
    }

    /** How flashed the bar is right now (for the tests). */
    float flashLevel() {
        return flash.get();
    }

    float fillLevel() {
        return fill.get();
    }

    void draw(DrawContext ctx, float x, float y, float w, float h, float k, float strength, float alpha) {
        float capacity = Math.max(1f, max + bonus);
        float target = Math.max(0f, value / capacity);
        float extraTarget = Math.max(0f, bonus / capacity);
        if (!started) {
            started = true;
            fill.snap(target);
            trail.snap(target);
            extra.snap(extraTarget);
            flash.snap(0f);
            color = tone;
            last = value + bonus;
        }
        if (value + bonus < last - 0.01f) {
            flash.snap(1f);
        }
        last = value + bonus;
        float f = fill.target(target).get();
        float e = extra.target(extraTarget).get();
        float hit = flash.target(0f).get();
        float tr = trail.target(target).get();
        if (tr < f) {
            trail.snap(f);
            tr = f;
        }
        color = Colors.lerp(color, tone, Math.min(1f, Anim.delta() * 9f));
        float px = 0.5f * k;
        HudKit.glass(ctx, x, y, w, h, h / 2f, alpha, strength, px);
        float in = 1.1f * k;
        float iw = w - in * 2;
        float ih = h - in * 2;
        float ix = x + in;
        float iy = y + in;
        float r = ih / 2f;
        Paint.fill(ctx, ix, iy, iw, ih, r, Colors.withAlpha(0xFF000000, 0.22f * alpha));
        if (tr > f + 0.002f) {
            Paint.fill(ctx, ix, iy, Math.max(ih, iw * Math.min(1f, tr + e)), ih, r, Colors.withAlpha(0xFFFFE3DC, 0.55f * alpha));
        }
        if (e > 0.002f) {
            capsule(ctx, ix, iy, Math.max(ih, iw * Math.min(1f, f + e)), ih, r, bonusTone, alpha);
        }
        if (preview > 0.01f) {
            float p = 0.35f + 0.3f * (float) Math.sin((System.currentTimeMillis() % 100000L) / 210.0);
            Paint.fill(ctx, ix, iy, Math.max(ih, iw * Math.min(1f, f + preview / capacity)), ih, r, Colors.withAlpha(Colors.lerp(tone, WHITE, 0.35f), p * alpha));
        }
        if (f > 0.002f) {
            float pulse = urgent ? 0.5f + 0.5f * (float) Math.sin((System.currentTimeMillis() % 100000L) / 140.0) : 0f;
            capsule(ctx, ix, iy, Math.max(ih, iw * Math.min(1f, f)), ih, r, Colors.lerp(color, WHITE, 0.30f * pulse), alpha);
        }
        float uh = 0.9f * k;
        if (underPreview > 0.01f) {
            float p = 0.4f + 0.25f * (float) Math.sin((System.currentTimeMillis() % 100000L) / 210.0);
            Paint.fill(ctx, ix + r, iy + ih - uh * 1.5f, (iw - r * 2) * Math.min(1f, (under + underPreview) / max), uh, uh / 2f, Colors.withAlpha(0xFFFFF2B8, p * alpha));
        }
        if (under > 0.01f) {
            Paint.fill(ctx, ix + r, iy + ih - uh * 1.5f, (iw - r * 2) * Math.min(1f, under / max), uh, uh / 2f, Colors.withAlpha(0xFFFFF2B8, 0.85f * alpha));
        }
        if (hit > 0.01f) {
            Paint.fill(ctx, ix, iy, iw, ih, r, Colors.withAlpha(WHITE, 0.45f * hit * alpha));
            Paint.border(ctx, x, y, w, h, h / 2f, 0.9f * k, Colors.withAlpha(0xFFFF5A5A, 0.9f * hit * alpha));
        }
        float size = h * 0.74f;
        float is = h * 0.62f;
        float cy = y + h / 2f;
        shaded(ctx, icon, x + h * 0.36f, cy - is / 2f, is, k, alpha);
        if (numbers) {
            float right = x + w - h * 0.5f;
            if (!bonusLabel.isEmpty()) {
                float bw = HudKit.width(bonusLabel, size, Weight.BOLD);
                number(ctx, bonusLabel, right - bw, cy, size, k, 0xFFFFE9A8, alpha);
                right -= bw + 1.6f * k;
            }
            number(ctx, label, right - HudKit.width(label, size, Weight.BOLD), cy, size, k, WHITE, alpha);
        }
    }

    /** The liquid: a gradient capsule with a soft light along its top. */
    private static void capsule(DrawContext ctx, float x, float y, float w, float h, float r, int tone, float alpha) {
        Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.lerp(tone, WHITE, 0.16f), alpha), Colors.withAlpha(Colors.darken(tone, 0.14f), alpha));
        float in = h * 0.16f;
        if (w > r * 2) {
            Paint.gradientV(ctx, x + r * 0.7f, y + in, w - r * 1.4f, h * 0.34f, h * 0.17f, Colors.withAlpha(WHITE, 0.34f * alpha), Colors.withAlpha(WHITE, 0.05f * alpha));
        }
    }

    private static void shaded(DrawContext ctx, Icon icon, float x, float y, float s, float k, float alpha) {
        R2D.icon(ctx, icon, x, y + 0.35f * k, s, Colors.withAlpha(0xFF000000, 0.45f * alpha));
        R2D.icon(ctx, icon, x, y, s, Colors.withAlpha(WHITE, alpha));
    }

    private static void number(DrawContext ctx, String s, float x, float cy, float size, float k, int color, float alpha) {
        HudKit.text(ctx, null, s, x + 0.25f * k, cy + 0.45f * k, size, Weight.BOLD, Colors.withAlpha(0xFF000000, 0.55f * alpha));
        HudKit.text(ctx, null, s, x, cy, size, Weight.BOLD, Colors.withAlpha(color, alpha));
    }
}
