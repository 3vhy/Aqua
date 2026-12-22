package dev.aqua.client.donut.market;

import dev.aqua.client.design.Tokens;
import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.DoubleFunction;

/** One value over time: a thin line, a quiet grid, an optional reference line, and the exact point under the mouse. */
final class Chart {
    private Chart() {}

    record Dot(long at, double v, String note) {}

    /**
     * @param dots    oldest first
     * @param line    joins the points (a balance); without it they stand alone over a soft line (sales)
     * @param mark    a labelled reference value (the usual price), or NaN
     */
    static void draw(Kit k, float x, float y, float w, float h, List<Dot> dots, boolean line, double mark, @Nullable String markLabel,
                     DoubleFunction<String> format) {
        k.pane(x, y, w, h, 14);
        if (dots.isEmpty()) {
            return;
        }
        double lo = Double.MAX_VALUE;
        double hi = -Double.MAX_VALUE;
        double[] sorted = dots.stream().mapToDouble(Dot::v).sorted().toArray();
        // One silly price must not flatten everything else: the scale follows the middle 96 %.
        int cut = line ? 0 : (int) (sorted.length * 0.02);
        lo = sorted[cut];
        hi = sorted[sorted.length - 1 - cut];
        if (!Double.isNaN(mark)) {
            lo = Math.min(lo, mark);
            hi = Math.max(hi, mark);
        }
        double pad = hi > lo ? (hi - lo) * 0.12 : Math.max(1, Math.abs(hi) * 0.1);
        double bottom = lo >= 0 ? Math.max(0, lo - pad) : lo - pad;
        double top = hi + pad;
        double step = step((top - bottom) / 3);
        float left = 0;
        for (double v = Math.ceil(bottom / step) * step; v <= top; v += step) {
            left = Math.max(left, Kit.width(format.apply(v), 10.5f, Weight.MEDIUM));
        }
        float px = x + 12 + left + 8;
        float py = y + 14;
        float pw = x + w - 14 - px;
        float ph = h - 14 - 26;
        long t0 = dots.get(0).at();
        long t1 = dots.get(dots.size() - 1).at();
        long span = Math.max(1, t1 - t0);
        for (double v = Math.ceil(bottom / step) * step; v <= top; v += step) {
            float gy = py + ph - (float) ((v - bottom) / (top - bottom)) * ph;
            R2D.rect(k.ctx, px, gy, pw, 0.8f, k.white(0.08f));
            k.right(format.apply(v), px - 8, gy, 10.5f, Weight.MEDIUM, k.faint());
        }
        k.label(when(t0), px, y + h - 13, 10.5f, Weight.MEDIUM, k.faint());
        k.right(when(t1), px + pw, y + h - 13, 10.5f, Weight.MEDIUM, k.faint());
        int c = Colors.withAlpha(Colors.lerp(Tokens.accent(), Kit.WHITE, 0.32f), k.a);
        k.g.pushClip(px - 5, py - 6, pw + 10, ph + 12);
        float lastX = 0;
        float lastY = 0;
        Dot near = null;
        float nx = 0;
        float ny = 0;
        float best = 1e9f;
        boolean over = k.g.hover(px - 5, py - 6, pw + 10, ph + 12);
        for (int i = 0; i < dots.size(); i++) {
            Dot d = dots.get(i);
            float dx = dots.size() == 1 || t1 == t0 ? px + pw * (dots.size() == 1 ? 0.5f : i / (float) (dots.size() - 1)) : px + pw * (d.at() - t0) / span;
            float dy = py + ph - (float) ((Math.max(bottom, Math.min(top, d.v())) - bottom) / (top - bottom)) * ph;
            if (i > 0) {
                R2D.line(k.ctx, lastX, lastY, dx, dy, line ? 2f : 1.2f, line ? c : Colors.fade(c, 0.35f));
            }
            if (!line || dots.size() < 24) {
                R2D.circle(k.ctx, dx, dy, line ? 2.6f : 3f, c);
            }
            if (over && Math.abs(k.g.mx - dx) < best) {
                best = Math.abs(k.g.mx - dx);
                near = d;
                nx = dx;
                ny = dy;
            }
            lastX = dx;
            lastY = dy;
        }
        if (!Double.isNaN(mark)) {
            float my = py + ph - (float) ((mark - bottom) / (top - bottom)) * ph;
            for (float dx = px; dx < px + pw; dx += 8) {
                R2D.rect(k.ctx, dx, my - 0.6f, 4, 1.2f, k.white(0.55f));
            }
            if (markLabel != null) {
                float lw = Kit.width(markLabel, 10.5f, Weight.SEMIBOLD) + 14;
                float ly = my - 20 < py ? my + 4 : my - 20;
                R2D.round(k.ctx, px + 2, ly, lw, 16, 8, k.black(0.45f));
                k.label(markLabel, px + 9, ly + 8, 10.5f, Weight.SEMIBOLD, k.text());
            }
        }
        if (near != null) {
            R2D.rect(k.ctx, nx - 0.5f, py, 1, ph, k.white(0.25f));
            R2D.circle(k.ctx, nx, ny, 5.5f, k.white(1f));
            R2D.circle(k.ctx, nx, ny, 3.8f, c);
        }
        k.g.popClip();
        if (near != null) {
            String a = format.apply(near.v()) + (near.note().isEmpty() ? "" : "  " + near.note());
            String b = Amount.ago(System.currentTimeMillis() - near.at());
            float tw = Math.max(Kit.width(a, 12, Weight.SEMIBOLD), Kit.width(b, 10.5f, Weight.MEDIUM)) + 22;
            float tx = Math.max(x + 6, Math.min(x + w - tw - 6, nx + 12 + tw > x + w - 6 ? nx - tw - 12 : nx + 12));
            float ty = Math.max(y + 6, Math.min(y + h - 46, ny - 20));
            Glass.popup(k.ctx, tx, ty, tw, 40, 11, k.a);
            R2D.round(k.ctx, tx, ty, tw, 40, 11, k.black(0.4f));
            k.label(a, tx + 11, ty + 13, 12, Weight.SEMIBOLD, k.text());
            k.label(b, tx + 11, ty + 28, 10.5f, Weight.MEDIUM, k.soft());
        }
    }

    private static double step(double raw) {
        double p = Math.pow(10, Math.floor(Math.log10(Math.max(raw, 1e-9))));
        double m = raw / p;
        return (m <= 1 ? 1 : m <= 2 ? 2 : m <= 5 ? 5 : 10) * p;
    }

    private static String when(long at) {
        return Amount.ago(System.currentTimeMillis() - at);
    }
}
