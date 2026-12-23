package dev.aqua.client.phone.os;

import dev.aqua.client.phone.ui.RoundTex;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Wallpapers painted by formula (or taken from a photo), with a soft copy that shows through the phone's glass. */
public final class Wallpapers {
    public enum Style { SHEETS, ORBS, CURTAINS }

    /** Name, how it is painted, and its colours from top to bottom. */
    public enum Design {
        TIDE("Tide", Style.SHEETS, 0xFF041B3C, 0xFF0A4C8C, 0xFF1E8FD0, 0xFF69CDEB, 0xFFC9F1F7),
        CORAL("Coral", Style.SHEETS, 0xFF2B0B2E, 0xFF7A1F4C, 0xFFE4574F, 0xFFFF9A5E, 0xFFFFD9A0),
        MEADOW("Meadow", Style.SHEETS, 0xFF06231F, 0xFF0E5A48, 0xFF2FA36B, 0xFF9AD77A, 0xFFF0F3B0),
        GRAPHITE("Graphite", Style.SHEETS, 0xFF08090B, 0xFF17191E, 0xFF2C3038, 0xFF4B515D, 0xFF8D95A3),
        BLOOM("Bloom", Style.ORBS, 0xFF14123A, 0xFF5B4BE0, 0xFFFF7FB0, 0xFFFFC078, 0xFF5AD1F0),
        MINT("Mint", Style.ORBS, 0xFFDDF6F0, 0xFF7FE0D0, 0xFFA5D8FF, 0xFFF9F4C0, 0xFF5FC6E6),
        AURORA("Aurora", Style.CURTAINS, 0xFF030714, 0xFF0B1E3A, 0xFF1FE0A0, 0xFF35A8FF, 0xFF8E5BFF),
        EMBER("Ember", Style.CURTAINS, 0xFF0C0406, 0xFF2A0A10, 0xFFFF5A36, 0xFFFFB03A, 0xFFFF2D78);

        public final String title;
        final Style style;
        final int[] c;

        Design(String title, Style style, int... c) {
            this.title = title;
            this.style = style;
            this.c = c;
        }
    }

    private static final int W = 900, H = 1216, SW = 60, SH = 81;

    private static final class Pair {
        Identifier sharp, soft;
        float w, h;
    }

    private static final Map<String, Pair> READY = new HashMap<>();
    private static final Map<String, Boolean> ASKED = new HashMap<>();
    private static String photo = "";

    private Wallpapers() {}

    /** "TIDE" or "photo:<path>". */
    private static Pair pair(String key) {
        Pair p = READY.get(key);
        if (p == null && ASKED.putIfAbsent(key, true) == null) {
            Util.getMainWorkerExecutor().execute(() -> {
                try {
                    NativeImage img = key.startsWith("photo:") ? load(Path.of(key.substring(6))) : paint(design(key), W, H);
                    NativeImage soft = soften(img);
                    MinecraftClient.getInstance().execute(() -> register(key, img, soft));
                } catch (Exception e) {
                    MinecraftClient.getInstance().execute(() -> Problems.report("Wallpaper could not be made", e));
                }
            });
        }
        return p;
    }

    private static Design design(String key) {
        for (Design d : Design.values()) {
            if (d.name().equals(key)) {
                return d;
            }
        }
        return Design.TIDE;
    }

    private static void register(String key, NativeImage img, NativeImage soft) {
        String n = key.startsWith("photo:") ? "photo_" + Integer.toHexString(key.hashCode()) : key.toLowerCase(java.util.Locale.ROOT);
        Pair p = new Pair();
        p.w = img.getWidth();
        p.h = img.getHeight();
        p.sharp = Identifier.of("aqua", "dynamic/phone/wall_" + n);
        p.soft = Identifier.of("aqua", "dynamic/phone/wall_soft_" + n);
        var tm = MinecraftClient.getInstance().getTextureManager();
        tm.registerTexture(p.sharp, new NativeImageBackedTexture(() -> "aqua phone wallpaper", img));
        tm.registerTexture(p.soft, new NativeImageBackedTexture(() -> "aqua phone wallpaper soft", soft));
        if (key.startsWith("photo:") && !photo.isEmpty() && !photo.equals(key)) {
            Pair old = READY.remove(photo);
            ASKED.remove(photo);
            if (old != null) {
                tm.destroyTexture(old.sharp);
                tm.destroyTexture(old.soft);
            }
        }
        if (key.startsWith("photo:")) {
            photo = key;
        }
        READY.put(key, p);
    }

    /** Draws the wallpaper over a whole screen of size w x h. */
    static void draw(DrawContext ctx, String key, float w, float h, float zoom) {
        Pair p = pair(key);
        if (p == null) {
            Design d = design(key);
            R2D.roundGradientV(ctx, 0, 0, w, h, 0, d.c[1], d.c[2]);
            return;
        }
        float dx = w * (zoom - 1) / 2, dy = h * (zoom - 1) / 2;
        RoundTex.cover(ctx, p.sharp, p.w, p.h, -dx, -dy, w + 2 * dx, h + 2 * dy, 0, 1);
    }

    /** The soft wallpaper behind the rectangle: frosted glass without having to blur anything. */
    static void glass(DrawContext ctx, String key, float sw, float sh, float x, float y, float w, float h, float r, float absX, float absY, float alpha) {
        Pair p = pair(key);
        if (p == null) {
            R2D.round(ctx, x, y, w, h, r, Colors.withAlpha(0x30343C, 0.8f * alpha));
            return;
        }
        float s = Math.max(sw / p.w, sh / p.h);
        float du = sw / (p.w * s), dv = sh / (p.h * s);
        float u0 = 0.5f - du / 2 + absX / sw * du, v0 = 0.5f - dv / 2 + absY / sh * dv;
        RoundTex.region(ctx, p.soft, false, x, y, w, h, r, u0, v0, u0 + w / sw * du, v0 + h / sh * dv, alpha, 0xFFFFFF);
    }

    /** A small picture of a design for the settings app. */
    public static void thumb(DrawContext ctx, String key, float x, float y, float w, float h, float r) {
        Pair p = pair(key);
        if (p == null) {
            Design d = design(key);
            R2D.roundGradientV(ctx, x, y, w, h, r, d.c[1], d.c[2]);
            return;
        }
        RoundTex.cover(ctx, p.sharp, p.w, p.h, x, y, w, h, r, 1);
    }

    private static NativeImage load(Path file) throws Exception {
        try (InputStream in = Files.newInputStream(file); NativeImage full = NativeImage.read(in)) {
            float k = Math.min(1f, 1500f / Math.max(full.getWidth(), full.getHeight()));
            NativeImage out = new NativeImage(Math.max(1, Math.round(full.getWidth() * k)), Math.max(1, Math.round(full.getHeight() * k)), false);
            full.resizeSubRectTo(0, 0, full.getWidth(), full.getHeight(), out);
            return out;
        }
    }

    private static NativeImage soften(NativeImage src) {
        float[][] px = new float[SW * SH][3];
        for (int y = 0; y < SH; y++) {
            for (int x = 0; x < SW; x++) {
                int x0 = x * src.getWidth() / SW, x1 = Math.max(x0 + 1, (x + 1) * src.getWidth() / SW);
                int y0 = y * src.getHeight() / SH, y1 = Math.max(y0 + 1, (y + 1) * src.getHeight() / SH);
                float r = 0, g = 0, b = 0;
                int n = 0;
                for (int j = y0; j < y1; j += 3) {
                    for (int i = x0; i < x1; i += 3) {
                        int c = src.getColorArgb(i, j);
                        r += c >> 16 & 255;
                        g += c >> 8 & 255;
                        b += c & 255;
                        n++;
                    }
                }
                px[y * SW + x] = new float[]{r / n, g / n, b / n};
            }
        }
        for (int pass = 0; pass < 3; pass++) {
            px = box(px, 2, 0);
            px = box(px, 0, 2);
        }
        NativeImage out = new NativeImage(SW, SH, false);
        for (int i = 0; i < px.length; i++) {
            out.setColorArgb(i % SW, i / SW, Colors.argb(255, Math.round(px[i][0]), Math.round(px[i][1]), Math.round(px[i][2])));
        }
        return out;
    }

    private static float[][] box(float[][] s, int rx, int ry) {
        float[][] o = new float[s.length][3];
        for (int y = 0; y < SH; y++) {
            for (int x = 0; x < SW; x++) {
                int n = 0;
                float[] t = o[y * SW + x];
                for (int j = -ry; j <= ry; j++) {
                    for (int i = -rx; i <= rx; i++) {
                        float[] q = s[Math.max(0, Math.min(SH - 1, y + j)) * SW + Math.max(0, Math.min(SW - 1, x + i))];
                        t[0] += q[0];
                        t[1] += q[1];
                        t[2] += q[2];
                        n++;
                    }
                }
                t[0] /= n;
                t[1] /= n;
                t[2] /= n;
            }
        }
        return o;
    }

    private static NativeImage paint(Design d, int w, int h) {
        NativeImage img = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float u = (x + 0.5f) / w - 0.5f, v = (y + 0.5f) / h;
                int c = switch (d.style) {
                    case SHEETS -> sheets(d.c, u, v);
                    case ORBS -> orbs(d.c, u, v);
                    case CURTAINS -> curtains(d.c, u, v);
                };
                // A little noise hides banding.
                int n = (x * 7919 + y * 104729 ^ x * y * 31 >> 3) % 3 - 1;
                img.setColorArgb(x, y, Colors.argb(255, (c >> 16 & 255) + n, (c >> 8 & 255) + n, (c & 255) + n));
            }
        }
        return img;
    }

    private static float smooth(float a, float b, float x) {
        float t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    private static int sheets(int[] c, float u, float v) {
        int out = Colors.lerp(c[0], c[1], smooth(0, 0.55f, v + u * 0.2f));
        int n = 7;
        for (int i = 0; i < n; i++) {
            float t = (float) i / (n - 1);
            float edge = 0.20f + t * 0.70f + 0.085f * (float) Math.sin(u * 5.2f + i * 1.15f) + 0.05f * (float) Math.sin(u * 2.3f - i * 0.8f) - u * 0.22f * (1 - t);
            float d = v - edge;
            // The sheet above throws a soft shadow just before the edge.
            out = Colors.darken(out, 0.30f * smooth(-0.075f, 0f, d) * (d < 0 ? 1 : 0));
            float in = smooth(-0.0009f, 0.0009f, d);
            if (in <= 0) {
                continue;
            }
            float g = t * 3.0f + 0.9f;
            int k = Math.min(3, (int) g);
            int col = Colors.lerp(c[k], c[Math.min(4, k + 1)], g - k);
            col = Colors.darken(col, 0.42f * smooth(0.0f, 0.30f, d));
            col = Colors.brighten(col, 0.30f * (float) Math.exp(-d * 60) + 0.10f * (float) Math.exp(-d * 11) * (0.5f + 0.5f * (float) Math.sin(u * 4 + i)));
            out = Colors.lerp(out, col, in);
        }
        return out;
    }

    private static int orbs(int[] c, float u, float v) {
        float a = 1.35f;
        int out = c[0];
        float[][] o = {{-0.30f, 0.18f, 0.44f, 1}, {0.34f, 0.40f, 0.42f, 2}, {-0.22f, 0.70f, 0.46f, 4}, {0.28f, 0.92f, 0.44f, 3}, {0.06f, 0.52f, 0.24f, 1}};
        for (float[] q : o) {
            float du = u - q[0] + 0.05f * (float) Math.sin(v * 7 + q[2] * 20), dv = (v - q[1]) * a;
            float r = (float) Math.sqrt(du * du + dv * dv) / q[2];
            out = Colors.lerp(out, c[(int) q[3]], 0.92f * smooth(1f, 0.05f, r));
        }
        // One glassy bubble.
        float du = u + 0.02f, dv = (v - 0.47f) * a;
        float r = (float) Math.sqrt(du * du + dv * dv) / 0.27f;
        if (r < 1) {
            float rim = (float) Math.pow(r, 7);
            out = Colors.lerp(out, 0xFFFFFFFF, 0.06f + 0.34f * rim * (0.5f - 0.5f * dv / 0.27f));
            float hx = (du + 0.10f) / 0.10f, hy = (dv + 0.14f) / 0.055f;
            out = Colors.lerp(out, 0xFFFFFFFF, 0.5f * smooth(1, 0, (float) Math.sqrt(hx * hx + hy * hy)));
        } else {
            out = Colors.darken(out, 0.16f * smooth(1.28f, 1f, r) * smooth(-0.4f, 0.5f, dv));
        }
        return out;
    }

    private static int curtains(int[] c, float u, float v) {
        int out = Colors.lerp(c[1], c[0], smooth(0.15f, 1f, v));
        for (int i = 0; i < 3; i++) {
            float base = 0.34f + 0.16f * i + 0.09f * (float) Math.sin(u * (3.4f + i) + i * 2.1f) + 0.03f * (float) Math.sin(u * 11 + i * 5);
            float d = base - v;
            float ray = 0.62f + 0.38f * (float) Math.sin(u * 46 + 9 * Math.sin(u * 7 + i * 2) + i * 3);
            float a = d > 0 ? (float) Math.exp(-d * (4.2f + i)) * ray : (float) Math.exp(d * 55);
            out = Colors.lerp(out, Colors.lerp(c[2 + i], c[2 + (i + 1) % 3], smooth(0, 0.35f, Math.max(0, d))), 0.86f * a);
        }
        // Stars and a dark ridge at the bottom.
        int sx = (int) ((u + 0.5f) * 180), sy = (int) (v * 243);
        int hsh = (sx * 374761393 + sy * 668265263) * 1274126177;
        if ((hsh >>> 20) % 260 == 0 && v < 0.8f) {
            float fx = (u + 0.5f) * 180 - sx - 0.5f, fy = v * 243 - sy - 0.5f;
            out = Colors.lerp(out, 0xFFFFFFFF, 0.7f * smooth(0.4f, 0f, (float) Math.sqrt(fx * fx + fy * fy)));
        }
        float ridge = 0.86f + 0.035f * (float) Math.sin(u * 6 + 1) + 0.014f * (float) Math.sin(u * 19) + 0.006f * (float) Math.sin(u * 53);
        return Colors.lerp(out, Colors.darken(c[0], 0.35f), smooth(ridge - 0.0012f, ridge + 0.0012f, v));
    }
}
