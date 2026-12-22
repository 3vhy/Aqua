package dev.aqua.client.cosmetic.wear;

import java.util.Random;

/** Paints the {@link WearTex} pictures. Pure code: no game classes, any thread. */
final class WearPainter {
    private WearPainter() {}

    /** A colour for a point; u and v in 0..1. */
    private interface Brush {
        int at(float u, float v);
    }

    static int[] paint(WearTex t) {
        Brush b = switch (t) {
            case FEATHER -> WearPainter::feather;
            case PLUME -> WearPainter::plume;
            case FLAME -> WearPainter::flame;
            case MEMBRANE -> WearPainter::membrane;
            case BUTTERFLY -> (u, v) -> butterfly(u, v, false);
            case BUTTERFLY_SPOTS -> (u, v) -> butterfly(u, v, true);
            case FAIRY -> WearPainter::fairy;
            case GLASS_PANES -> (u, v) -> stained(u, v, false);
            case GLASS_LEAD -> (u, v) -> stained(u, v, true);
            case PETAL -> WearPainter::petal;
            case KNIT -> WearPainter::knit;
            case STRAW -> WearPainter::straw;
            case WOVEN -> WearPainter::woven;
            case LEATHER -> WearPainter::leather;
            case FUR -> WearPainter::fur;
            case SCALES -> WearPainter::scales;
        };
        int w = t.width, h = t.height;
        int[] px = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                // Two samples each way keep thin lines smooth.
                float r = 0, g = 0, bl = 0, a = 0;
                for (int k = 0; k < 4; k++) {
                    int c = b.at((x + 0.25f + 0.5f * (k & 1)) / w, (y + 0.25f + 0.5f * (k >> 1)) / h);
                    float ca = (c >>> 24) / 255f;
                    r += ((c >> 16) & 255) * ca;
                    g += ((c >> 8) & 255) * ca;
                    bl += (c & 255) * ca;
                    a += ca;
                }
                if (a < 1e-4f) {
                    // Keep the edge colour under clear pixels, so filtering does not draw a dark line.
                    int c = b.at((x + 0.5f) / w, (y + 0.5f) / h);
                    px[y * w + x] = c & 0xFFFFFF;
                } else {
                    px[y * w + x] = (Math.round(a / 4 * 255) << 24) | (Math.round(r / a) << 16) | (Math.round(g / a) << 8) | Math.round(bl / a);
                }
            }
        }
        return px;
    }

    // ------------------------------------------------------------------ helpers

    static float clamp(float v) {
        return Math.max(0, Math.min(1, v));
    }

    static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    static float smooth(float a, float b, float x) {
        float t = clamp((x - a) / (b - a));
        return t * t * (3 - 2 * t);
    }

    static float hash(int x, int y) {
        int n = x * 374761393 + y * 668265263;
        n = (n ^ (n >> 13)) * 1274126177;
        return ((n ^ (n >> 16)) & 0xFFFFFF) / (float) 0xFFFFFF;
    }

    static float noise(float x, float y) {
        int i = (int) Math.floor(x), j = (int) Math.floor(y);
        float fx = x - i, fy = y - j;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        return mix(mix(hash(i, j), hash(i + 1, j), fx), mix(hash(i, j + 1), hash(i + 1, j + 1), fx), fy);
    }

    static float fbm(float x, float y, int octaves) {
        float s = 0, a = 0.5f, n = 0;
        for (int i = 0; i < octaves; i++) {
            s += a * noise(x, y);
            n += a;
            x = x * 2.03f + 17.1f;
            y = y * 2.03f + 5.3f;
            a *= 0.5f;
        }
        return s / n;
    }

    static int grey(float v, float a) {
        int g = Math.round(clamp(v) * 255);
        return (Math.round(clamp(a) * 255) << 24) | (g << 16) | (g << 8) | g;
    }

    static int rgb(float r, float g, float b, float a) {
        return (Math.round(clamp(a) * 255) << 24) | (Math.round(clamp(r) * 255) << 16) | (Math.round(clamp(g) * 255) << 8) | Math.round(clamp(b) * 255);
    }

    // ------------------------------------------------------------------ feathers (v: 0 quill, 1 tip; u across, shaft at 0.42)

    private static int featherShape(float u, float v, float tipStart, float point, float down, int seed) {
        float shaft = 0.42f + 0.03f * (float) Math.sin(v * 3);
        float s = u < shaft ? (shaft - u) / shaft : (u - shaft) / (1 - shaft);
        // Barbs run outwards and towards the tip: everything along one barb shares this coordinate.
        float barb = v - s * 0.10f;
        float line = barb * 74;
        int bi = (int) Math.floor(line);
        float width = smooth(0.02f, 0.2f, barb + 0.06f);
        if (barb > tipStart) {
            float k = clamp((barb - tipStart) / (1 - tipStart - 0.02f));
            width *= (float) Math.pow(1 - Math.pow(k, 2.2), point);
        }
        width *= 0.965f + 0.035f * hash(bi, seed);
        // A few splits in the vane, where barbs have parted.
        for (int k = 0; k < 4; k++) {
            float at = 0.28f + 0.17f * k + 0.05f * hash(k, seed + 7);
            boolean left = hash(k, seed + 3) > 0.5f;
            if (left == u < shaft) {
                float d = Math.abs(barb - at);
                float deep = 0.55f + 0.35f * hash(k, seed + 5);
                if (d < 0.012f * (s - deep) / (1 - deep)) {
                    width = Math.min(width, deep);
                }
            }
        }
        float fluff = 1 - smooth(0.05f, 0.24f, v);
        float a = s < width * 0.97f ? 1 : 0;
        if (fluff > 0 && s > 0.18f * width) {
            a *= hash((int) (barb * 150), seed + 11) > fluff * 0.55f * smooth(0.2f, 0.9f, s) ? 1 : 0;
        }
        float quill = Math.abs(u - shaft);
        float qw = 0.05f * (1 - v) + 0.012f;
        if (v < 0.97f && quill < qw) {
            float r = quill / qw;
            return grey(0.80f + 0.2f * (float) Math.sqrt(1 - r * r) - 0.1f, 1);
        }
        float f = line - bi;
        float g = 0.93f + 0.05f * (float) Math.sin(f * Math.PI) - 0.05f * hash(bi, seed + 1);
        g -= 0.16f * (1 - smooth(qw, qw + 0.07f, quill)); // the vane dips where it meets the shaft
        g -= 0.10f * smooth(0.75f, 1f, s / Math.max(0.05f, width)); // and is thinner at its edge
        g -= down * fluff;
        return grey(g, a);
    }

    private static int feather(float u, float v) {
        return featherShape(u, v, 0.62f, 0.62f, 0.12f, 21);
    }

    private static int plume(float u, float v) {
        return featherShape(u, v, 0.5f, 0.75f, 0.2f, 90);
    }

    /** A tongue of fire in feather form: brightest along the middle, licking edges. */
    private static int flame(float u, float v) {
        float s = Math.abs(u - 0.5f - 0.07f * (float) Math.sin(v * 9)) * 2;
        float w = (float) Math.pow(Math.sin(Math.PI * Math.pow(clamp(v), 0.62)), 0.7) * (0.86f + 0.14f * noise(u > 0.5f ? 9 : 3, v * 14));
        float lick = noise(u * 5, v * 9 + 4) * 0.35f * v;
        float d = s / Math.max(0.02f, w - lick);
        float g = 1f - 0.42f * smooth(0.1f, 0.95f, d) - 0.12f * noise(u * 7, v * 12);
        return grey(g, d < 1 ? 1 : 0);
    }

    // ------------------------------------------------------------------ membranes (v: 0 at the bone, 1 at the edge)

    private static int membrane(float u, float v) {
        float g = 0.9f - 0.16f * fbm(u * 6, v * 6, 4);
        // Veins: a few trunks along v that wander and split.
        float vein = 0;
        for (int k = 0; k < 4; k++) {
            float x0 = 0.14f + 0.24f * k;
            float x = x0 + 0.05f * (float) Math.sin(v * 6 + k * 2.1f) + (noise(k * 3.7f, v * 6) - 0.5f) * 0.05f;
            float wd = 0.011f * (1.15f - v);
            vein = Math.max(vein, 1 - smooth(wd, wd + 0.012f, Math.abs(u - x)));
            for (int b = 0; b < 4; b++) {
                float from = 0.12f + 0.2f * b;
                if (v > from) {
                    float dir = (b + k) % 2 == 0 ? 1 : -1;
                    float bx = x + dir * (float) Math.pow(v - from, 0.8) * 0.36f;
                    float bw = 0.006f * (1.1f - v);
                    vein = Math.max(vein, 0.75f * (1 - smooth(bw, bw + 0.01f, Math.abs(u - bx))));
                }
            }
        }
        g -= 0.34f * vein;
        // Fine creases across.
        g -= 0.05f * (float) Math.pow(Math.abs(Math.sin(v * 26 + noise(u * 5, v * 3) * 5)), 6);
        g -= 0.22f * smooth(0.93f, 1f, v);
        g -= 0.18f * (smooth(0.94f, 1f, u) + 1 - smooth(0f, 0.06f, u));
        return grey(g, 1);
    }

    // ------------------------------------------------------------------ insect wings: left half = fore wing, right half = hind wing
    // Local coordinates: root at (0, 0.5), x along the wing, y up the wing.

    /** Signed distance-like shape value of a wing outline: under 1 is inside. */
    private static float foreWing(float x, float y) {
        double a = Math.atan2(y, x);
        double r = Math.hypot(x, y);
        double k = (a + 0.62) / 1.85;
        if (k < 0 || k > 1) {
            return 9;
        }
        // A broad, slightly hooked upper wing.
        double R = 0.97 * Math.pow(Math.sin(Math.PI * Math.min(1, 0.06 + 0.9 * Math.pow(k, 0.72))), 0.42) * (0.78 + 0.24 * Math.exp(-Math.pow((k - 0.66) / 0.2, 2)))
                + 0.012 * Math.sin(k * 40);
        return (float) (r / R);
    }

    private static float hindWing(float x, float y) {
        double a = Math.atan2(y, x);
        double r = Math.hypot(x, y);
        double k = (a + 1.45) / 1.95;
        if (k < 0 || k > 1) {
            return 9;
        }
        double R = 0.80 * Math.pow(Math.sin(Math.PI * Math.min(1, 0.05 + 0.92 * k)), 0.4) + 0.24 * Math.exp(-Math.pow((k - 0.22) / 0.07, 2))
                + 0.022 * Math.abs(Math.sin(k * 17));
        return (float) (r / R);
    }

    private static int butterfly(float u, float v, boolean spots) {
        boolean fore = u < 0.5f;
        float x = (fore ? u * 2 : u * 2 - 1), y = fore ? (1 - v) * 1.25f - 0.42f : (1 - v) * 1.25f - 0.95f;
        float d = fore ? foreWing(x, y) : hindWing(x, y);
        double a = Math.atan2(y, x);
        float r = (float) Math.hypot(x, y);
        if (d > 1) {
            return spots ? 0x00FFFFFF : 0x00101010;
        }
        // Veins fan out from the root; a cross vein closes the middle cell.
        float n = fore ? 7.5f : 6.5f;
        float cell = (float) ((a + 1.6) * n / 1.9);
        float edge = Math.abs(cell - Math.round(cell));
        float vein = 1 - smooth(0.012f / Math.max(0.12f, r) * 0.55f, 0.012f / Math.max(0.12f, r) * 1.5f, edge * 0.26f);
        vein *= smooth(0.3f, 0.36f, d);
        float ring = 1 - smooth(0.006f, 0.018f, Math.abs(d - 0.36f - 0.05f * (float) Math.sin(a * 6)));
        float scallop = 0.78f + 0.075f * (float) Math.abs(Math.sin(cell * Math.PI));
        float border = smooth(scallop, scallop + 0.03f, d);
        if (spots) {
            // Pale dots in the dark border, one or two per cell, and a bright eye on each wing.
            float mid = cell - (float) Math.floor(cell) - 0.5f;
            float dots = Math.max(dot(mid * r * 0.27f, d - 0.925f, 0.026f), dot((Math.abs(mid) - 0.24f) * r * 0.27f, d - 0.875f, 0.013f));
            float ex = fore ? 0.62f : 0.50f, ey = fore ? 0.30f : -0.36f;
            float er = (float) Math.hypot(x - ex, y - ey);
            float eye = fore ? 0 : smooth(0.075f, 0.066f, er) * (1 - smooth(0.05f, 0.04f, er)) + smooth(0.022f, 0.016f, (float) Math.hypot(x - ex + 0.014, y - ey - 0.014));
            return grey(1f, Math.max(dots, eye));
        }
        float g = 0.96f - 0.12f * fbm(x * 9, y * 9, 3);
        g -= 0.10f * (float) Math.pow(Math.abs(Math.sin(r * 60)), 8) * (1 - border);
        if (!fore) {
            float er = (float) Math.hypot(x - 0.50f, y + 0.36f);
            g *= 1 - 0.88f * smooth(0.115f, 0.10f, er) * smooth(0.0f, 0.02f, er);
        }
        g *= 1 - 0.86f * Math.max(border, Math.max(vein, ring * 0.9f));
        g *= 1 - 0.55f * (1 - smooth(0.02f, 0.16f, r));
        return grey(g, 1);
    }

    private static float dot(float dx, float dy, float r) {
        return 1 - smooth(r * 0.75f, r, (float) Math.hypot(dx, dy));
    }

    /** Long clear wings with a net of fine veins; the alpha is the glass. */
    private static int fairy(float u, float v) {
        boolean fore = u < 0.5f;
        float x = fore ? u * 2 : u * 2 - 1, y = (v - 0.5f) * 2;
        float w = fore ? 0.86f * (float) Math.pow(Math.sin(Math.PI * Math.pow(clamp(x), 0.62) * 0.97 + 0.05), 0.55) : 0.95f * (float) Math.pow(Math.sin(Math.PI * Math.pow(clamp(x), 0.75) * 0.96 + 0.06), 0.6);
        w *= (0.36f + 0.64f * smooth(0, 0.65f, x)) * (float) Math.sqrt(Math.max(0, 1 - Math.pow(x / 0.985f, 9)));
        float mid = 0.12f * (float) Math.sin(x * 2.6f);
        float s = (y - mid) / Math.max(0.01f, w);
        if (Math.abs(s) > 1 || x > 0.985f) {
            return 0x00FFFFFF;
        }
        float vein = 0;
        for (int k = -3; k <= 3; k++) {
            float at = k / 3.6f * (0.55f + 0.45f * smooth(0.05f, 0.6f, x));
            float wd = (0.012f + (k == -3 ? 0.012f : 0)) / Math.max(0.15f, w);
            vein = Math.max(vein, 1 - smooth(wd, wd * 2.2f, Math.abs(s - at)));
        }
        // Cross veins, staggered between the long ones.
        float band = (s + 1) * 3.6f;
        int bi = (int) Math.floor(band);
        float cx = x * 15 + hash(bi, 3) * 1.0f + 0.35f * (float) Math.sin(band * 3);
        float cross = Math.abs(cx - Math.round(cx));
        vein = Math.max(vein, 0.7f * (1 - smooth(0.03f, 0.08f, cross)) * smooth(0.12f, 0.3f, x));
        float edge = smooth(0.93f, 0.97f, Math.abs(s)) + smooth(0.955f, 0.975f, x);
        float cellMark = !fore ? 0 : smooth(0.05f, 0.03f, (float) Math.hypot(x - 0.86, (y - mid + w * 0.55f) * 0.5)) * 0.9f;
        float line = Math.max(vein, Math.min(1, edge));
        float a = Math.max(0.22f + 0.13f * fbm(x * 5, y * 4, 3) + 0.16f * (1 - x), Math.max(line * 0.92f, cellMark));
        // Slow rainbow over the panes.
        float h = x * 1.4f + y * 0.35f + 0.25f * noise(x * 4, y * 4);
        float cr = 0.75f + 0.25f * (float) Math.cos(6.28f * h), cg = 0.78f + 0.22f * (float) Math.cos(6.28f * (h + 0.35f)), cb = 0.85f + 0.15f * (float) Math.cos(6.28f * (h + 0.65f));
        return rgb(mix(cr, 1, line * 0.8f), mix(cg, 1, line * 0.8f), mix(cb, 1, line * 0.8f), a);
    }

    // ------------------------------------------------------------------ stained glass (same outlines as the butterfly)

    private static int stained(float u, float v, boolean lead) {
        boolean fore = u < 0.5f;
        float x = (fore ? u * 2 : u * 2 - 1), y = fore ? (1 - v) * 1.25f - 0.42f : (1 - v) * 1.25f - 0.95f;
        float d = fore ? foreWing(x, y) : hindWing(x, y);
        if (d > 1) {
            return 0x00202020;
        }
        // Panes: cells around scattered points, denser towards the root.
        float best = 9, gap = 9, bx = 0, by = 0;
        int id = 0;
        float[] sx = new float[26], sy = new float[26];
        Random r = new Random(fore ? 5 : 12);
        for (int k = 0; k < 26; k++) {
            float pa = (fore ? -0.55f : -1.4f) + r.nextFloat() * 1.85f;
            float pr = 0.12f + (float) Math.pow(r.nextFloat(), 0.7) * 0.85f;
            sx[k] = (float) Math.cos(pa) * pr;
            sy[k] = (float) Math.sin(pa) * pr;
            float q = (float) Math.hypot(x - sx[k], y - sy[k]);
            if (q < best) {
                best = q;
                id = k;
                bx = sx[k];
                by = sy[k];
            }
        }
        for (int k = 0; k < 26; k++) {
            float ex = sx[k] - bx, ey = sy[k] - by, l = (float) Math.hypot(ex, ey);
            if (k != id && l > 0.02f) {
                gap = Math.min(gap, ((bx + sx[k]) / 2 - x) * ex / l + ((by + sy[k]) / 2 - y) * ey / l);
            }
        }
        float line = Math.max(1 - smooth(0.012f, 0.020f, gap), smooth(0.945f, 0.955f, d));
        if (lead) {
            float round = clamp(1 - gap / 0.02f);
            return grey(0.75f + 0.25f * round, line > 0.5f ? 1 : 0);
        }
        float t = hash(id, fore ? 1 : 2);
        float bright = 0.62f + 0.38f * hash(id, 9) + 0.10f * fbm(x * 14, y * 14, 3) - 0.05f;
        float[][] tones = {{1, 0.30f, 0.34f}, {0.35f, 0.75f, 1}, {1, 0.80f, 0.30f}, {0.40f, 0.95f, 0.62f}, {0.80f, 0.48f, 1}, {1, 1, 1}};
        float[] k = tones[Math.min(5, (int) (t * 6))];
        return rgb(bright * k[0], bright * k[1], bright * k[2], 0.74f + 0.12f * hash(id, 4));
    }

    // ------------------------------------------------------------------ cloth and skin

    private static int petal(float u, float v) {
        float s = Math.abs(u - 0.5f) * 2;
        float w = (float) Math.pow(Math.sin(Math.PI * Math.min(1, 0.08 + 0.86 * Math.pow(v, 0.8))), 0.6);
        if (v > 0.85f) {
            w = Math.min(w, 1f - 0.0f * v);
            if (s < 0.16f * (v - 0.85f) / 0.15f) {
                return 0x00FFFFFF;
            }
        }
        float g = 1 - 0.10f * (float) Math.pow(Math.abs(Math.sin(u * 28 + v * 2)), 4) - 0.18f * (1 - v);
        return grey(g, s < w ? 1 : 0);
    }

    private static int knit(float u, float v) {
        // Rows of V-shaped stitches, tiling.
        float x = u * 8, y = v * 10;
        float fx = x - (float) Math.floor(x);
        float slope = Math.abs(fx - 0.5f) * 1.5f;
        float yy = y - slope;
        float fy = yy - (float) Math.floor(yy);
        float side = Math.abs(Math.abs(fx - 0.5f) - 0.25f) * 4;
        float g = 0.62f + 0.38f * (float) Math.sqrt(Math.max(0, 1 - side * side)) * (0.55f + 0.45f * (float) Math.sin(fy * Math.PI));
        g += 0.05f * (float) Math.sin((fx + fy) * 28);
        return grey(g, 1);
    }

    private static int straw(float u, float v) {
        // Braided bands: v across the bands.
        float b = v * 8;
        int bi = (int) Math.floor(b);
        float fb = b - bi;
        float x = u * 24 + (bi % 2) * 0.5f;
        float dir = fb < 0.5f ? 1 : -1;
        float s = x + dir * fb * 1.2f;
        float fs = s - (float) Math.floor(s);
        float g = 0.66f + 0.30f * (float) Math.sin(fs * Math.PI) - 0.35f * (float) Math.pow(Math.abs(fb * 2 - 1), 6);
        g += 0.10f * (hash((int) Math.floor(s) & 31, bi) - 0.5f);
        return grey(g, 1);
    }

    private static int woven(float u, float v) {
        float x = u * 32, y = v * 32;
        int i = (int) Math.floor(x), j = (int) Math.floor(y);
        float fx = x - i, fy = y - j;
        boolean over = (i + j) % 2 == 0;
        float across = over ? fx : fy, along = over ? fy : fx;
        float g = 0.72f + 0.24f * (float) Math.sin(across * Math.PI) * (0.6f + 0.4f * (float) Math.sin(along * Math.PI));
        return grey(g + 0.06f * (hash(over ? i : j, over ? 1 : 2) - 0.5f), 1);
    }

    private static int leather(float u, float v) {
        float g = 0.88f - 0.20f * fbm(u * 4, v * 4, 4);
        float a = noise(u * 34, v * 34), b = noise(u * 34 + 40, v * 34 + 9);
        g -= 0.14f * (1 - smooth(0.02f, 0.10f, Math.abs(a - b)));
        return grey(g, 1);
    }

    private static int fur(float u, float v) {
        // Short tufts lying over each other.
        float g = 0.84f + 0.16f * noise(u * 60, v * 22 + noise(u * 9, v * 3) * 3) - 0.10f * noise(u * 90 + 5, v * 40);
        g -= 0.05f * noise(u * 9, v * 5);
        return grey(g, 1);
    }

    private static int scales(float u, float v) {
        float y = v * 10;
        float best = 0.4f;
        for (int k = 0; k < 2; k++) {
            int row = (int) Math.floor(y) + k;
            float x = u * 8 + (row & 1) * 0.5f;
            float fx = x - (float) Math.floor(x) - 0.5f, fy = row - y + 1;
            // Each scale hangs down from its row over the next one.
            float d = (float) Math.hypot(fx * 1.9f, Math.max(0, 0.55f - fy) * 1.6f);
            if (d < 0.95f && fy > -0.1f) {
                best = 0.98f - 0.42f * (float) Math.pow(d / 0.95f, 5) - 0.18f * clamp(fy) + 0.05f * hash((int) Math.floor(x), row);
                break;
            }
        }
        return grey(best, 1);
    }
}
