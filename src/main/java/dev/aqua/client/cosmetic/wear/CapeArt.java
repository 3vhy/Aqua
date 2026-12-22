package dev.aqua.client.cosmetic.wear;

import dev.aqua.client.render.Colors;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;

import static dev.aqua.client.cosmetic.wear.WearPainter.clamp;
import static dev.aqua.client.cosmetic.wear.WearPainter.fbm;
import static dev.aqua.client.cosmetic.wear.WearPainter.hash;
import static dev.aqua.client.cosmetic.wear.WearPainter.mix;
import static dev.aqua.client.cosmetic.wear.WearPainter.noise;
import static dev.aqua.client.cosmetic.wear.WearPainter.smooth;

/**
 * Aqua's own cape designs, painted as woven and embroidered cloth. Each is painted once, off the render
 * thread; the alpha channel says which threads glow.
 */
public enum CapeArt {
    AQUA, THEME, TOPOGRAPHIC, GALAXY, FLAME, CREST, MOON, VEIL, HEART, WAVES, CIRCUIT, BLOSSOM, ROYAL, DRAGONSCALE, LINING;

    public static final int W = 400, H = 640;
    private CompletableFuture<int[]> job;
    private Identifier id;

    /** Null while it is still being painted. Render thread only. */
    @Nullable
    public Identifier id() {
        if (id != null) {
            return id;
        }
        if (job == null) {
            job = CompletableFuture.supplyAsync(this::pixels);
        }
        if (!job.isDone()) {
            return null;
        }
        id = WearTex.upload("cape_" + name().toLowerCase(Locale.ROOT), job.join(), W, H);
        job = null;
        return id;
    }

    public int[] pixels() {
        int[] out = new int[W * H];
        float[] s = new float[4];
        for (int py = 0; py < H; py++) {
            for (int px = 0; px < W; px++) {
                float r = 0, g = 0, b = 0, a = 0;
                for (int k = 0; k < 4; k++) {
                    paint((px + 0.25f + 0.5f * (k & 1)) / W, (py + 0.25f + 0.5f * (k >> 1)) / H, s);
                    r += s[0];
                    g += s[1];
                    b += s[2];
                    a += s[3];
                }
                float weave = this == LINING ? 1 : 0.955f + 0.045f * (((px >> 1) + (py >> 1) & 1) == 0 ? 1 : -1) * 0.6f + 0.03f * (hash(px >> 1, py >> 1) - 0.5f);
                weave = mix(weave, 1, clamp(a / 4));
                // Alpha: opaque is plain cloth, lower glows (see GLOW_MAP in lit.fsh).
                out[py * W + px] = WearPainter.rgb(r / 4 * weave, g / 4 * weave, b / 4 * weave, 1 - 0.8f * clamp(a / 4));
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ drawing helpers: x -5..5, y 0..16, in pixels of the model

    private static void set(float[] s, int c) {
        s[0] = Colors.r(c);
        s[1] = Colors.g(c);
        s[2] = Colors.b(c);
    }

    private static void over(float[] s, int c, float a) {
        a = clamp(a);
        s[0] = mix(s[0], Colors.r(c), a);
        s[1] = mix(s[1], Colors.g(c), a);
        s[2] = mix(s[2], Colors.b(c), a);
    }

    private static void lit(float[] s, int c, float a, float glow) {
        over(s, c, a);
        s[3] = Math.max(s[3] * (1 - clamp(a)), glow * clamp(a));
    }

    /** Coverage of a shape from its distance (negative inside). */
    private static float in(float d) {
        return clamp(0.5f - d / 0.05f);
    }

    private static float len(float x, float y) {
        return (float) Math.sqrt(x * x + y * y);
    }

    private static float line(float x, float y, float ax, float ay, float bx, float by, float r) {
        float dx = bx - ax, dy = by - ay;
        float t = clamp(((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy));
        return len(x - ax - dx * t, y - ay - dy * t) - r;
    }

    /** Raised satin stitch: threads across the shape catch the light. */
    private static void stitch(float[] s, int c, float a, float x, float y, float angle) {
        float t = (float) (x * Math.cos(angle) + y * Math.sin(angle)) * 9;
        float f = t - (float) Math.floor(t);
        over(s, Colors.lerp(Colors.darken(c, 0.22f), Colors.brighten(c, 0.18f), (float) Math.sin(f * Math.PI)), a);
    }

    /** A woven border: outer dark band, a gold or silver cord and a row of small diamonds. */
    private static void border(float[] s, float x, float y, int band, int cord, boolean diamonds) {
        float d = Math.min(5 - Math.abs(x), 16 - y);
        over(s, band, in(d - 0.95f));
        float cd = Math.abs(d - 0.95f) - 0.09f;
        float along = 16 - y < 5 - Math.abs(x) ? x : y;
        stitch(s, cord, in(cd), along, d, 0.6f);
        stitch(s, cord, in(Math.abs(d - 0.22f) - 0.05f), along, d, 0.6f);
        if (diamonds) {
            float p = along * 1.25f;
            p = Math.abs(p - Math.round(p)) / 1.25f;
            stitch(s, cord, in((p + Math.abs(d - 0.58f)) * 0.7f - 0.115f), along, d, 0.8f);
        }
    }

    private static float drop(float x, float y, float r) {
        // A water drop: circle below, drawn to a point above.
        float k = clamp(-y / (r * 2.1f));
        float w = r * (float) Math.sqrt(Math.max(0, 1 - k * k)) * (1 - 0.55f * k);
        return y > 0 ? len(x, y) - r : y < -r * 2.1f ? len(x, y + r * 2.1f) : (Math.abs(x) - w * (1 - 0.35f * k)) * 0.75f;
    }

    private void paint(float u, float v, float[] s) {
        float x = (u - 0.5f) * 10, y = v * 16;
        s[3] = 0;
        // Slow colour changes of dyed cloth.
        float dye = fbm(x * 0.35f + 3, y * 0.3f, 3) - 0.5f;
        switch (this) {
            case AQUA -> {
                set(s, Colors.lerp(0xFF0FB4D8, 0xFF073B74, smooth(0, 1, v + dye * 0.2f)));
                // Light through water.
                float c1 = Math.abs(noise(x * 0.8f + 0.5f * noise(y * 0.7f, x), y * 0.62f) - 0.5f), c2 = Math.abs(noise(x * 1.5f + 7, y * 1.25f + 0.6f * noise(x, y)) - 0.5f);
                float ca = (float) Math.pow(1 - clamp(c1 * 4.4f), 5) + 0.45f * (float) Math.pow(1 - clamp(c2 * 4.4f), 5);
                lit(s, 0xFF9DF4FF, ca * 0.7f * (1 - v * 0.65f), 0.55f);
                float bx = x, by = y - 6.2f;
                float ring = Math.abs(len(bx, by) - 2.75f) - 0.11f;
                lit(s, 0xFFE9FDFF, in(ring), 0.5f);
                float dr = drop(bx, by - 0.45f, 1.25f);
                lit(s, Colors.lerp(0xFFFFFFFF, 0xFF7DE8FF, clamp((by + 2) / 4)), in(dr), 0.75f);
                over(s, 0xFF0B5C95, in(Math.max(dr + 0.35f, -(len(bx - 0.5f, by - 0.25f) - 1.0f))) * 0.55f);
                for (int k = 0; k < 3; k++) {
                    float w = Math.abs(y - 12.2f - k * 0.95f - 0.28f * (float) Math.sin(x * 1.9f + k * 1.3f)) - 0.09f;
                    lit(s, 0xFFBDF6FF, in(w) * (0.9f - 0.25f * k), 0.35f);
                }
            }
            case THEME -> {
                // Grey: coloured by the theme on the vertices. A quiet lattice with a chevron.
                float g = 0.80f + dye * 0.10f;
                float d1 = Math.abs(((x + y) * 0.7f) % 1.6f), d2 = Math.abs(((x - y + 40) * 0.7f) % 1.6f);
                g += 0.07f * (in(Math.abs(d1 - 0.8f) - 0.03f) + in(Math.abs(d2 - 0.8f) - 0.03f));
                float ch = y - 9.5f + Math.abs(x) * 0.7f;
                for (int k = 0; k < 3; k++) {
                    g = mix(g, 1f - 0.1f * k, in(Math.abs(ch + 1.5f * k) - 0.38f + 0.09f * k));
                }
                float d = Math.min(5 - Math.abs(x), 16 - y);
                g = mix(g, 0.42f, in(d - 0.8f));
                g = mix(g, 1f, in(Math.abs(d - 0.8f) - 0.07f));
                s[0] = s[1] = s[2] = clamp(g);
            }
            case TOPOGRAPHIC -> {
                float h = fbm(x * 0.17f + 11.4f, y * 0.15f + 2.2f, 4) * 13;
                int k = (int) Math.floor(h);
                set(s, Colors.lerp(0xFF14343A, 0xFFE8D9B0, clamp((h - 3.2f) / 6.2f)));
                over(s, 0xFF0B2026, 0.10f * hash(k, 3));
                float slope = Math.max(0.35f, len(fbm((x + 0.05f) * 0.17f + 11.4f, y * 0.15f + 2.2f, 4) * 13 - h, fbm(x * 0.17f + 11.4f, (y + 0.05f) * 0.15f + 2.2f, 4) * 13 - h) / 0.05f);
                float near = Math.abs(h - Math.round(h)) / slope;
                boolean major = Math.round(h) % 3 == 0;
                stitch(s, major ? 0xFFE9A23B : 0xFF0E2A2F, in(near - (major ? 0.075f : 0.035f)), x, y, 0.8f);
                border(s, x, y, 0xFF10282E, 0xFFE0A446, false);
            }
            case GALAXY -> {
                set(s, Colors.lerp(0xFF141034, 0xFF05060F, v));
                // A spiral galaxy, tilted.
                float gx = x * 0.92f + (y - 6.6f) * 0.42f, gy = ((y - 6.6f) * 0.92f - x * 0.42f) * 1.75f;
                float r = len(gx, gy), a = (float) Math.atan2(gy, gx);
                float arm = 0.5f + 0.5f * (float) Math.cos(2 * a - 2.9 * Math.log(r + 0.35f) * 1.5 + 1.1f * (fbm(gx * 0.9f, gy * 0.9f, 3) - 0.5f) * 4);
                float disc = (float) Math.exp(-r * 0.48f), dust = fbm(gx * 1.7f + 20, gy * 1.7f, 4);
                lit(s, Colors.lerp(0xFF6A7CFF, 0xFFFF7BD0, clamp(dust * 1.5f - 0.2f)), clamp(disc * (0.22f + 1.1f * arm * arm) * (0.5f + dust)), 0.8f);
                lit(s, 0xFFFFE7C4, (float) Math.exp(-r * r * 1.1f), 1f);
                float neb = fbm(x * 0.42f + 40, y * 0.36f + 9, 4);
                lit(s, 0xFF3B6BE0, clamp((neb - 0.52f) * 2.2f) * 0.5f, 0.45f);
                stars(s, x, y, 1.15f, 1f);
                stars(s, x + 60, y, 2.3f, 0.65f);
            }
            case FLAME -> {
                float up = 1 - v;
                set(s, Colors.lerp(0xFF2A0A08, 0xFF120608, up));
                float turb = fbm(x * 0.55f, y * 0.34f + 5, 4) - 0.5f;
                for (int layer = 0; layer < 3; layer++) {
                    float cells = 1.1f + 0.55f * layer;
                    float fx = x * cells * 0.62f + layer * 2.7f + turb * 2.2f;
                    int cell = (int) Math.floor(fx);
                    float f = fx - cell - 0.5f;
                    float tall = (0.72f - 0.17f * layer) * (0.62f + 0.5f * hash(cell, 40 + layer));
                    float t = up / tall;
                    float lean = 0.24f * (float) Math.sin(t * 4.2f + cell * 2.1f);
                    float w = 0.62f * (float) Math.pow(clamp(1 - t), 0.75f);
                    float d = (Math.abs(f - lean) - w) * 1.1f;
                    int c = layer == 0 ? 0xFFB01E0C : layer == 1 ? 0xFFF4661A : 0xFFFFC23D;
                    float cover = clamp(0.5f - d / 0.09f) * (t < 1 ? 1 : 0);
                    lit(s, Colors.lerp(c, Colors.brighten(c, 0.25f), clamp(1 - t * 1.4f)), cover, 0.55f + 0.2f * layer);
                }
                lit(s, 0xFFFFF0B8, (float) Math.pow(clamp(v * 1.06f - 0.62f + turb * 0.25f), 1.3) * 1.2f, 1f);
                for (int k = 0; k < 26; k++) {
                    float ex = hash(k, 1) * 9 - 4.5f, ey = 1 + 9 * hash(k, 2), er = 0.05f + 0.07f * hash(k, 3);
                    lit(s, 0xFFFFB040, in(len(x - ex, y - ey) - er), 1f);
                }
            }
            case CREST -> {
                set(s, Colors.lerp(0xFF163B66, 0xFF0C1E3E, v + dye * 0.4f));
                damask(s, x, y, 0xFF2A5E94, 0.32f);
                border(s, x, y, 0xFF0A1730, 0xFFE8C777, true);
                float cx = x, cy = y - 6.7f;
                // Shield with a drop over waves, a laurel on either side and a star on top.
                float sh = cy < 0.4f ? Math.max(Math.abs(cx) - 2.05f, -cy - 2.35f) : len(Math.abs(cx) + 1.75f, cy - 0.4f) - 3.8f;
                stitch(s, 0xFFE8C777, in(sh - 0.22f), cx, cy, 0.7f);
                over(s, 0xFF0E2B4E, in(sh));
                float dr = drop(cx, cy + 0.05f, 0.82f);
                float sea = cy - 0.75f - 0.20f * (float) Math.sin(cx * 3.4f);
                if (sh < -0.12f) {
                    lit(s, 0xFF2BC4E4, in(-sea), 0.12f);
                    over(s, 0xFFDDF9FF, in(Math.abs(sea) - 0.07f));
                    over(s, 0xFF1186B4, in(-(sea - 0.75f + 0.12f * (float) Math.sin(cx * 3.4f + 2))));
                }
                lit(s, 0xFFF4FEFF, in(dr), 0.35f);
                over(s, 0xFF7FD9EE, 0.8f * in(Math.max(dr + 0.17f, -(len(cx - 0.32f, cy - 0.0f) - 0.62f))));
                for (int k = 0; k < 7; k++) {
                    float a = 0.35f + k * 0.33f;
                    float lx = 3.25f * (float) Math.sin(a), ly = 0.2f + 3.25f * (float) Math.cos(a);
                    float ox = Math.abs(cx) - lx, oy = cy - ly, dir = a + 0.55f * (k % 2 == 0 ? 1 : -1);
                    float al = ox * (float) Math.cos(dir) - oy * (float) Math.sin(dir), ac = ox * (float) Math.sin(dir) + oy * (float) Math.cos(dir);
                    stitch(s, 0xFFD9B766, in((len(al * 0.42f, ac) - 0.2f) * 1.2f), al, ac, 1.2f);
                }
                stitch(s, 0xFFFFE6A3, in(star(cx, cy + 3.35f, 0.62f, 5)), cx, cy, 0.3f);
                for (int k = 0; k < 3; k++) {
                    stitch(s, 0xFFE8C777, in(Math.max(Math.abs(y - 12.3f - 0.55f * k) - 0.07f, Math.abs(x) - 2.2f + 0.6f * k)), x, y, 0.5f);
                }
            }
            case MOON -> {
                set(s, Colors.lerp(0xFF0C1238, 0xFF5A3F86, smooth(0, 0.72f, v)));
                over(s, 0xFFE58A8E, smooth(0.45f, 0.75f, v) * 0.75f);
                over(s, 0xFFFFC994, smooth(0.6f, 0.78f, v) * 0.6f);
                stars(s, x, y, 1.05f, 0.85f * (1 - smooth(0.25f, 0.55f, v)));
                float mx = x - 0.4f, my = y - 5.4f, md = len(mx, my) - 2.35f;
                lit(s, 0xFFFFF1D2, 0.5f * (float) Math.exp(-Math.max(0, md) * 1.1f), 0.5f);
                lit(s, Colors.lerp(0xFFFFFBEE, 0xFFE9D7B8, clamp(fbm(mx * 1.3f + 8, my * 1.3f, 3) * 1.7f - 0.45f)), in(md), 0.75f);
                cloudBand(s, x, y, 6.9f, 0.55f, 0xFFB9A0D8, 2);
                cloudBand(s, x, y, 8.6f, 0.75f, 0xFFF3B9B4, 5);
                hills(s, x, y, 11.1f, 0.85f, 0xFF3D2E66, 1);
                hills(s, x, y, 12.5f, 0.75f, 0xFF271E4A, 2);
                hills(s, x, y, 13.9f, 0.55f, 0xFF130F2C, 3);
                for (int k = 0; k < 13; k++) {
                    float tx = -4.8f + k * 0.8f + 0.3f * hash(k, 6), th = 0.9f + 0.8f * hash(k, 7), ty = 14.4f;
                    float t = (y - (ty - th)) / th;
                    if (t > 0 && t < 1.1f) {
                        over(s, 0xFF0B091E, in(Math.abs(x - tx) - 0.27f * t * (0.7f + 0.3f * ((t * 4) % 1))));
                    }
                }
            }
            case VEIL -> {
                set(s, Colors.lerp(0xFF081226, 0xFF0B2A3A, v));
                stars(s, x, y, 1.4f, 0.8f * (1 - v * 0.7f));
                for (int k = 0; k < 3; k++) {
                    float fold = 0.75f * (float) Math.sin(x * (0.75f + 0.2f * k) + k * 2.1f) + 0.35f * (float) Math.sin(x * 1.9f + k);
                    float base = 7.6f + 1.9f * k + fold;
                    float t = (base - y) / (5.2f - 0.5f * k);
                    if (t > -0.06f && t < 1) {
                        float ray = 0.55f + 0.45f * noise(x * 4.5f + fold * 3 + k * 9, 1);
                        float a = (t < 0 ? 1 + t / 0.06f : (float) Math.pow(1 - t, 1.5)) * ray;
                        lit(s, Colors.lerp(0xFF6DFFC1, k == 1 ? 0xFF5B8CFF : 0xFFC36BFF, clamp(t * 1.5f)), a * 0.92f, 0.85f);
                    }
                }
                hills(s, x, y, 13.0f, 1.25f, 0xFF0A2030, 7);
                hills(s, x, y, 14.4f, 0.7f, 0xFF050F1A, 8);
            }
            case HEART -> {
                set(s, Colors.lerp(0xFF8E1238, 0xFF4B0A26, v + dye * 0.5f));
                float qx = x * 0.62f + y * 0.62f, qy = x * 0.62f - y * 0.62f;
                float q = Math.min(Math.abs(qx - Math.round(qx)), Math.abs(qy - Math.round(qy)));
                over(s, 0xFF3A071C, 0.55f * in(q - 0.035f));
                over(s, 0xFFC4335F, 0.22f * clamp(q * 2.4f));
                if (Math.floorMod(Math.round(qx) + Math.round(qy), 2) == 0) {
                    over(s, 0xFFE8B96A, in(len(qx - Math.round(qx), qy - Math.round(qy)) - 0.075f));
                }
                border(s, x, y, 0xFF35061B, 0xFFE8B96A, true);
                float hx = x / 2.5f, hy = (y - 6.9f) / 2.5f;
                float hd = heart(hx, hy) * 2.5f;
                stitch(s, 0xFFF0CB82, in(hd - 0.24f), x, y, 0.8f);
                lit(s, Colors.lerp(0xFFFF6F91, 0xFFC4123F, clamp((hy + 0.8f) / 1.8f)), in(hd), 0.25f);
                over(s, 0xFFFFD3DC, 0.8f * in((len((hx + 0.42f) * 1.0f, (hy + 0.42f) * 1.6f) - 0.2f) * 2.5f));
                // Two scrolls and a small heart under it.
                float sx = Math.abs(x) - 1.55f, sy = y - 11.6f, sr = len(sx, sy);
                float curl = Math.abs(sr - 0.35f - 0.115f * (float) (Math.atan2(sy, sx) + Math.PI)) - 0.075f;
                stitch(s, 0xFFE8B96A, in(curl), x, y, 1f);
                stitch(s, 0xFFE8B96A, in(heart(x / 0.55f, (y - 11.7f) / 0.55f) * 0.55f), x, y, 0.8f);
            }
            case WAVES -> {
                set(s, Colors.lerp(0xFFF2E6CC, 0xFFE3C9A0, v));
                float sun = len(x - 1.4f, y - 4.6f) - 1.9f;
                over(s, 0xFFD2452F, in(sun));
                // Overlapping scallops of water, each a set of rings, rising towards the hem.
                for (int row = 0; row < 11; row++) {
                    float cy = 6.4f + row * 1.02f + 1.1f * (float) Math.sin(row * 0.4f + x * 0.42f + 0.8f) * (1 - row / 12f);
                    float w = 2.05f, off = (row & 1) * w / 2;
                    float cx = Math.round((x - off) / w) * w + off;
                    float d = len(x - cx, y - cy - 0.35f);
                    if (d < 1.12f) {
                        float ring = d / 1.12f;
                        set(s, ring > 0.86f ? 0xFFF7F3E6 : ring > 0.62f ? 0xFF1F5F96 : ring > 0.52f ? 0xFFF7F3E6 : ring > 0.30f ? 0xFF123F70 : ring > 0.20f ? 0xFFF7F3E6 : 0xFF0B2A50);
                        over(s, 0xFF0B2A50, 0.08f * row * 0.6f);
                    }
                }
                border(s, x, y, 0xFF0B2A50, 0xFFD9B25F, false);
            }
            case CIRCUIT -> {
                set(s, Colors.lerp(0xFF0D141C, 0xFF070A10, v));
                float hx = Math.abs(x);
                over(s, 0xFF16222E, 0.6f * in(Math.abs((y * 2) % 1 - 0.5f) * 0.5f - 0.02f));
                float best = 9;
                for (int k = 0; k < 7; k++) {
                    float ax = 0.35f + k * 0.62f, bend = 6.0f + 1.05f * k, end = 15.4f - 0.9f * ((k * 3) % 4);
                    float x2 = 0.25f + k * 0.34f;
                    float d = Math.min(line(hx, y, x2, 0, x2, bend - 3, 0.05f), Math.min(line(hx, y, x2, bend - 3, ax, bend - 3 + (ax - x2), 0.05f), line(hx, y, ax, bend - 3 + (ax - x2), ax, end, 0.05f)));
                    d = Math.min(d, Math.abs(len(hx - ax, y - end) - 0.17f) - 0.05f);
                    best = Math.min(best, d);
                }
                lit(s, 0xFF19E0C8, 0.5f * (float) Math.exp(-Math.max(0, best) * 7), 0.5f);
                lit(s, 0xFFAFFFF2, in(best), 1f);
                float hex = Math.max(Math.abs(x) * 0.866f + Math.abs(y - 6.4f) * 0.5f, Math.abs(y - 6.4f)) - 1.7f;
                over(s, 0xFF0B1119, in(hex));
                lit(s, 0xFF19E0C8, in(Math.abs(hex) - 0.1f), 1f);
                lit(s, 0xFFFFB03A, in(Math.abs(hex + 0.55f) - 0.05f), 1f);
                lit(s, 0xFFD6FFF8, in(len(x, y - 6.4f) - 0.42f), 1f);
            }
            case BLOSSOM -> {
                set(s, Colors.lerp(0xFF27364F, 0xFF1A2338, v + dye * 0.5f));
                over(s, 0xFFF3E3D0, 0.92f * in(len(x + 1.2f, y - 5.2f) - 2.7f));
                float bough = Math.min(line(x, y, 5.2f, 1.2f, 1.6f, 4.2f, 0.26f), Math.min(line(x, y, 1.6f, 4.2f, -2.6f, 5.6f, 0.16f), Math.min(line(x, y, 1.6f, 4.2f, 0.4f, 8.6f, 0.13f),
                        Math.min(line(x, y, -0.6f, 4.95f, -2.2f, 3.0f, 0.09f), line(x, y, 0.9f, 6.6f, 2.6f, 9.0f, 0.09f)))));
                over(s, 0xFF3B2326, in(bough + 0.05f * (noise(x * 6, y * 6) - 0.5f)));
                float[][] f = {{2.2f, 3.3f, 0.9f}, {0.6f, 4.3f, 1.0f}, {-1.5f, 5.3f, 0.95f}, {-2.7f, 5.4f, 0.75f}, {-2.1f, 2.9f, 0.8f}, {0.6f, 7.4f, 0.85f}, {0.3f, 8.8f, 0.7f}, {2.5f, 9.0f, 0.8f}, {3.6f, 2.0f, 0.8f}, {1.8f, 7.6f, 0.55f}};
                for (int k = 0; k < f.length; k++) {
                    blossom(s, x - f[k][0], y - f[k][1], f[k][2], k * 0.7f);
                }
                for (int k = 0; k < 16; k++) {
                    float ox = x - (hash(k, 11) * 9 - 4.5f), oy = y - (9 + 6.4f * hash(k, 12)), a = hash(k, 13) * 6.3f;
                    float al = ox * (float) Math.cos(a) + oy * (float) Math.sin(a), ac = oy * (float) Math.cos(a) - ox * (float) Math.sin(a);
                    over(s, 0xFFF7B4C4, in(len(al * 0.55f, ac) - 0.17f));
                }
            }
            case ROYAL -> {
                set(s, Colors.lerp(0xFF5C1A86, 0xFF31104E, v + dye * 0.5f));
                damask(s, x, y, 0xFFE2B65A, 0.95f);
                // Ermine along the hem and sides.
                float d = Math.min(5 - Math.abs(x), 16 - y) + 0.09f * noise(x * 5, y * 5);
                float e = in(d - 1.25f);
                over(s, Colors.lerp(0xFFF7F3EA, 0xFFD9D2C6, noise(x * 9, y * 5) * 0.7f), e);
                float along = 16 - y < 5 - Math.abs(x) ? x : y;
                float ph = along / 1.5f - Math.round(along / 1.5f);
                over(s, 0xFF1A1518, e * in((len(ph * 1.5f, (d - 0.68f) * 0.45f) - 0.13f)));
                stitch(s, 0xFFE2B65A, in(Math.abs(d - 1.3f) - 0.09f), x, y, 0.7f);
            }
            case DRAGONSCALE -> {
                float w = 1.25f, h = 0.95f;
                int row = (int) Math.floor(y / h);
                set(s, 0xFF08110F);
                for (int r = row - 1; r <= row; r++) {
                    float off = (r & 1) * w / 2, cx = Math.round((x - off) / w) * w + off, top = r * h;
                    float ty = (y - top) / (h * 1.75f), tx = Math.abs(x - cx) / (w * 0.54f);
                    float shape = ty < 0 ? 2 : tx * tx + (float) Math.pow(ty, 2.2);
                    if (shape < 1) {
                        int c = Colors.lerp(0xFF1F9A72, 0xFF0B3B4A, clamp(v + 0.3f * (hash(Math.round(cx * 4), r) - 0.5f)));
                        set(s, Colors.darken(c, 0.5f * (1 - clamp(ty * 1.5f))));
                        over(s, 0xFFB9FFD9, 0.6f * smooth(0.72f, 0.97f, shape));
                        over(s, Colors.brighten(c, 0.35f), 0.5f * in((tx - 0.05f) * 0.4f));
                        break;
                    }
                }
                float spine = Math.abs(x) - 0.42f + 0.16f * ((y * 1.05f) % 1);
                stitch(s, 0xFFE0B458, in(spine), x, y, 1.57f);
                border(s, x, y, 0xFF0A201E, 0xFFE0B458, false);
            }
            case LINING -> {
                // Satin with a woven pinstripe; coloured by the vertices.
                float g = 0.82f + 0.10f * noise(x * 0.9f, y * 0.5f) + 0.06f * in(Math.abs((x * 1.6f) % 1 - 0.5f) * 0.6f - 0.04f);
                s[0] = s[1] = s[2] = g;
            }
        }
    }

    private static float star(float x, float y, float r, int n) {
        double a = Math.atan2(x, -y), seg = Math.PI * 2 / n;
        a = Math.abs(a - Math.round(a / seg) * seg);
        float d = len(x, y), px = d * (float) Math.sin(a), py = d * (float) Math.cos(a);
        // Distance to the line from the tip to the notch.
        float nx = r * 0.45f * (float) Math.sin(seg / 2), ny = r * 0.45f * (float) Math.cos(seg / 2);
        float ex = nx, ey = ny - r, l = len(ex, ey);
        return (px * -ey + (py - r) * ex) / l;
    }

    /** Roughly a distance, in the heart's own units. */
    private static float heart(float x, float y) {
        x = Math.abs(x) * 0.62f;
        y = 0.60f - y * 0.62f;
        if (y + x > 1) {
            return (len(x - 0.25f, y - 0.75f) - 0.35355f) / 0.62f;
        }
        float m = Math.max(x + y, 0) * 0.5f;
        return Math.min(len(x, y - 1), len(x - m, y - m)) * Math.signum(x - y) / 0.62f;
    }

    private static void stars(float[] s, float x, float y, float cell, float bright) {
        if (bright <= 0.01f) {
            return;
        }
        float gx = x * cell, gy = y * cell;
        int cx = (int) Math.floor(gx), cy = (int) Math.floor(gy);
        float h = hash(cx, cy + 77);
        if (h > 0.45f) {
            float ox = (gx - cx - 0.2f - 0.6f * hash(cx, cy)) / cell, oy = (gy - cy - 0.2f - 0.6f * hash(cy, cx + 9)) / cell;
            float r = 0.03f + 0.06f * hash(cx + 5, cy);
            float ray = Math.min(Math.abs(ox), Math.abs(oy)) < 0.018f && h > 0.85f ? in(len(ox, oy) - r * 3.5f) * 0.6f : 0;
            lit(s, Colors.lerp(0xFFFFFFFF, 0xFFBFD4FF, hash(cx, cy + 3)), Math.max(ray, in(len(ox, oy) - r)) * bright, 1f);
        }
    }

    private static void hills(float[] s, float x, float y, float at, float amp, int c, int seed) {
        float h = at - amp * (noise(x * 0.45f + seed * 7, seed) * 1.6f + 0.35f * noise(x * 1.6f, seed + 3) - 0.8f);
        over(s, Colors.lerp(Colors.brighten(c, 0.14f), c, clamp((y - h) * 1.2f)), in(h - y));
    }

    private static void cloudBand(float[] s, float x, float y, float at, float amp, int c, int seed) {
        float n = fbm(x * 0.42f + seed, seed * 3.1f, 3) - 0.35f;
        float t = amp * clamp(n * 2.4f);
        float dy = y - at;
        over(s, c, 0.75f * clamp((t - Math.abs(dy + (dy < 0 ? 0.25f * noise(x * 2.4f, seed) : 0))) * 5));
    }

    private static void damask(float[] s, float x, float y, int c, float a) {
        float w = 2.5f, h = 3.2f;
        int row = Math.round(y / h * 2);
        float off = (row & 1) * w / 2;
        float cx = Math.abs(x - off - Math.round((x - off) / w) * w), cy = y - row * h / 2;
        // A palmette: a pointed leaf, two curling side leaves and a bead.
        float leaf = (cx - 0.24f * (float) Math.sqrt(Math.max(0, 1 - (cy + 0.25f) * (cy + 0.25f) / 0.42f)) * (cy < -0.2f ? 0.8f : 1)) * 0.9f;
        float curl = Math.abs(len(cx - 0.46f, cy - 0.05f) - 0.30f) - 0.07f - 0.05f * clamp(cy + 0.2f);
        float bead = len(cx, cy - 0.72f) - 0.10f;
        float d = Math.min(Math.min(Math.abs(cy + 0.25f) < 0.64f ? leaf : 9, cx > 0.25f ? curl : 9), bead);
        stitch(s, c, in(d) * a, x, y, 0.9f);
    }

    private static void blossom(float[] s, float x, float y, float r, float turn) {
        float d = len(x, y);
        if (d > r * 1.2f) {
            return;
        }
        double a = Math.atan2(y, x) + turn, seg = Math.PI * 2 / 5;
        double w = a / seg - Math.round(a / seg);
        // Five petals, notched at the tip.
        float edge = r * (float) (0.98 * Math.pow(Math.cos(w * Math.PI), 0.55) - 0.16 * Math.exp(-w * w * 160));
        over(s, 0xFF5A2438, 0.35f * in(d - edge - 0.08f));
        float t = d / r;
        over(s, Colors.lerp(0xFFF27A9B, 0xFFFFE3EA, clamp(t * 1.35f)), in(d - edge));
        over(s, 0xFFE0708F, 0.35f * in(d - edge) * in((Math.abs((float) w) - 0.46f) * -1));
        for (int k = 0; k < 7; k++) {
            double q = k * Math.PI * 2 / 7;
            float ex = r * 0.34f * (float) Math.cos(q), ey = r * 0.34f * (float) Math.sin(q);
            over(s, 0xFFC23A5E, in(line(x, y, 0, 0, ex, ey, 0.012f)));
            over(s, 0xFFFFD667, in(len(x - ex, y - ey) - 0.055f));
        }
    }
}
