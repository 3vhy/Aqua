package dev.aqua.client.donut.money.ui;

import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.donut.money.Money;
import dev.aqua.client.donut.money.fx.MoneyGlass;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.DrawContext;

/** The running profit as one line over a zero line. */
public final class ProfitChart {
    private ProfitChart() {}

    private static final int POINTS = 160;

    /** Fewer points for a long history: evenly spaced, always with the first and the last. */
    private static int index(int i, int shown, int all) {
        return shown <= 1 ? 0 : (int) Math.round((double) i * (all - 1) / (shown - 1));
    }

    private static long[] range(long[] v) {
        long lo = 0, hi = 0;
        for (long x : v) {
            lo = Math.min(lo, x);
            hi = Math.max(hi, x);
        }
        if (lo == hi) {
            hi = lo + 1;
        }
        return new long[]{lo, hi};
    }

    /** The small version without labels. */
    public static void spark(DrawContext ctx, long[] v, float x, float y, float w, float h, int color) {
        long[] r = range(v);
        float zero = y + h * (float) ((double) r[1] / ((double) r[1] - r[0]));
        Paint.fill(ctx, x, zero - 0.5f, w, 1, 0, Colors.withAlpha(0xFFFFFFFF, 0.22f * Colors.a(color)));
        line(ctx, v, r, x, y, w, h, color, 2f);
    }

    private static void line(DrawContext ctx, long[] v, long[] r, float x, float y, float w, float h, int color, float width) {
        int n = Math.min(POINTS, v.length);
        if (n < 2) {
            return;
        }
        double span = (double) r[1] - r[0];
        float px = 0, py = 0;
        for (int i = 0; i < n; i++) {
            float cx = x + w * i / (n - 1), cy = y + h * (float) (((double) r[1] - v[index(i, n, v.length)]) / span);
            if (i > 0) {
                R2D.line(ctx, px, py, cx, cy, width, color);
            }
            px = cx;
            py = cy;
        }
    }

    /** A round number at or above a value: 1, 2 or 5 times a power of ten. */
    private static long nice(long v) {
        long p = 1;
        while (p <= Long.MAX_VALUE / 100 && p * 10 <= v) {
            p *= 10;
        }
        return v <= p ? p : v <= p * 2 ? p * 2 : v <= p * 5 ? p * 5 : p * 10;
    }

    static void draw(Kit k, long[] v, float x, float y, float w, float h) {
        k.group(x, y, w, h);
        k.text("Profit after each bet", x + 18, y + 22, 14, Weight.SEMIBOLD, Kit.TEXT);
        if (v.length < 2) {
            k.textCentre("The line starts with your first bet", x + w / 2f, y + h / 2f, 14, Weight.REGULAR, Kit.FAINT);
            return;
        }
        long[] r = range(v);
        long step = nice(Math.max(1, (r[1] - r[0]) / 3));
        r[0] = Math.floorDiv(r[0], step) * step;
        r[1] = -Math.floorDiv(-r[1], step) * step;
        float px = x + 72, py = y + 46, pw = w - 72 - 24, ph = h - 46 - 34;
        double span = (double) r[1] - r[0];
        for (long g = r[0]; g <= r[1]; g += step) {
            float gy = py + ph * (float) ((r[1] - g) / span);
            Paint.fill(k.ctx, px, gy - 0.5f, pw, 1, 0, g == 0 ? 0x59FFFFFF : 0x17FFFFFF);
            k.textRight(Money.brief(g), px - 10, gy, 12, Weight.MEDIUM, g == 0 ? Kit.SOFT : Kit.FAINT);
        }
        k.text("First", px, py + ph + 17, 12, Weight.MEDIUM, Kit.FAINT);
        k.textRight(v.length - 1 + (v.length == 2 ? " bet" : " bets"), px + pw, py + ph + 17, 12, Weight.MEDIUM, Kit.FAINT);
        int color = Colors.lerp(Tokens.accent(), 0xFFFFFFFF, 0.18f);
        line(k.ctx, v, r, px, py, pw, ph, color, 2f);
        boolean over = k.over(px - 6, py - 8, pw + 12, ph + 16);
        int n = Math.min(POINTS, v.length);
        int at = over ? index(Math.round(Math.max(0, Math.min(1, (k.mx - px) / pw)) * (n - 1)), n, v.length) : v.length - 1;
        float cx = px + pw * at / (v.length - 1), cy = py + ph * (float) ((r[1] - v[at]) / span);
        if (over) {
            Paint.fill(k.ctx, cx - 0.5f, py, 1, ph, 0, 0x59FFFFFF);
        }
        Paint.circle(k.ctx, cx, cy, 6, 0xFF1A212C);
        Paint.circle(k.ctx, cx, cy, 4, color);
        if (over) {
            String a = at == 0 ? "Start" : "Bet " + at + ": " + Money.signed(v[at] - v[at - 1]), b = Money.signed(v[at]);
            float tw = Math.max(Kit.width(a, 12.5f, Weight.MEDIUM), Kit.width(b, 16, Weight.BOLD)) + 26, tx = cx + 12 + tw > px + pw ? cx - 12 - tw : cx + 12, ty = Math.max(py, Math.min(py + ph - 50, cy - 25));
            MoneyGlass.panel(k.ctx, tx, ty, tw, 50, 12, 1f, 0.92f);
            k.text(b, tx + 13, ty + 18, 16, Weight.BOLD, Kit.TEXT);
            k.text(a, tx + 13, ty + 36, 12.5f, Weight.MEDIUM, Kit.SOFT);
        } else {
            float lw = Kit.width(Money.signed(v[at]), 14, Weight.BOLD);
            // On the side the line does not come from, unless there is no room there.
            boolean below = v[at] < v[at - 1] ? cy + 26 < py + ph : cy < py + 22;
            k.text(Money.signed(v[at]), Math.min(px + pw - lw, cx), below ? cy + 18 : cy - 16, 14, Weight.BOLD, Kit.TEXT);
        }
    }
}
