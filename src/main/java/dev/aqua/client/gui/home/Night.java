package dev.aqua.client.gui.home;

import dev.aqua.client.design.Paint;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.Sprites;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.util.Random;

/**
 * The title screen's cinematic night: a black-and-white Minecraft landscape painted once into three
 * layers (far hills, voxel trees, the grass field), a starry sky, a glowing square moon, drifting
 * dust, a band of fog and a vignette. Each layer moves a little with the mouse and a slow camera
 * drift, so the picture has depth. Times are in seconds, so it moves the same at any frame rate.
 */
public final class Night {
    private static final Identifier FAR = Identifier.of("aqua", "dynamic/night_far");
    private static final Identifier TREES = Identifier.of("aqua", "dynamic/night_trees");
    private static final Identifier GROUND = Identifier.of("aqua", "dynamic/night_ground");
    private static final int LW = 480;
    private static boolean painted;

    private static final int STARS = 280;
    private static final float[] sx = new float[STARS], sy = new float[STARS], ss = new float[STARS], sp = new float[STARS];
    private static final int DUST = 36;
    private static final float[] dx = new float[DUST], dy = new float[DUST], ds = new float[DUST], dv = new float[DUST], dp = new float[DUST];

    static {
        Random r = new Random(4242);
        for (int i = 0; i < STARS; i++) {
            sx[i] = r.nextFloat();
            sy[i] = (float) Math.pow(r.nextFloat(), 1.4) * 0.66f;
            ss[i] = 0.35f + (float) Math.pow(r.nextFloat(), 3) * 1.2f;
            sp[i] = r.nextFloat() * 6.283f;
        }
        for (int i = 0; i < DUST; i++) {
            dx[i] = r.nextFloat();
            dy[i] = r.nextFloat();
            ds[i] = 0.8f + r.nextFloat() * 2.6f;
            dv[i] = 0.006f + r.nextFloat() * 0.018f;
            dp[i] = r.nextFloat() * 6.283f;
        }
    }

    private Night() {}

    /** Horizon height as a fraction of the screen (letters stand on it). */
    public static final float HORIZON = 0.6f;

    /** Draws the whole night. {@code px, py} is the mouse parallax in -1..1, {@code t} the time in seconds. */
    public static void draw(DrawContext ctx, float w, float h, float px, float py, float t, float alpha) {
        paint();
        int a = Math.round(alpha * 255) << 24;
        float drift = (float) Math.sin(t * 0.045f) * 0.012f * w;
        // Sky.
        R2D.roundGradientV(ctx, -2, -2, w + 4, h * HORIZON + 4, 0, 0x050506 | a, 0x2C2C33 | a);
        R2D.rect(ctx, -2, h * HORIZON, w + 4, h * (1 - HORIZON) + 2, 0x08080A | a);
        // Stars twinkle and drift very slowly.
        float sxo = -px * 0.004f * w + drift * 0.2f, syo = -py * 0.004f * h;
        Sprites stars = Sprites.begin(ctx);
        for (int i = 0; i < STARS; i++) {
            float x = ((sx[i] * w + sxo + t * 0.9f) % (w + 4) + w + 4) % (w + 4) - 2;
            float y = sy[i] * h + syo;
            float tw = 0.55f + 0.45f * (float) Math.sin(t * (0.8f + ss[i]) + sp[i]);
            float s = ss[i] * h / 576f;
            int c = Colors.withAlpha(0xFFFFFF, Math.min(1f, (0.25f + 0.75f * tw) * Math.min(1f, ss[i])) * alpha);
            stars.add(Sprites.SQUARE, x, y, s / 2f, c);
        }
        stars.end();
        // The moon: a white square with a wide soft halo.
        float mx = w * 0.8f - px * 0.008f * w + drift * 0.3f, my = h * 0.24f - py * 0.008f * h;
        float m = h * 0.084f;
        Paint.radial(ctx, mx, my, h * 0.34f, Colors.withAlpha(0xFFFFFF, 0.10f * alpha));
        Paint.radial(ctx, mx, my, h * 0.17f, Colors.withAlpha(0xFFFFFF, 0.22f * alpha));
        Paint.radial(ctx, mx, my, h * 0.09f, Colors.withAlpha(0xFFFFFF, 0.35f * alpha));
        R2D.rect(ctx, mx - m / 2f, my - m / 2f, m, m, Colors.withAlpha(0xFFF4F4F6, alpha));
        R2D.rect(ctx, mx - m / 2f + m * 0.12f, my - m / 2f + m * 0.12f, m * 0.3f, m * 0.22f, Colors.withAlpha(0xFFFFFFFF, 0.5f * alpha));
        // Landscape layers.
        layer(ctx, FAR, w, h, h * (HORIZON - 0.17f), h * 0.2f, -px * 0.012f * w + drift * 0.5f, -py * 0.006f * h, alpha * 0.95f);
        // Fog over the far layer.
        R2D.roundGradientV(ctx, -2, h * (HORIZON - 0.12f), w + 4, h * 0.14f, 0, Colors.withAlpha(0xFF3A3A42, 0f), Colors.withAlpha(0xFF3A3A42, 0.6f * alpha));
        layer(ctx, TREES, w, h, h * (HORIZON - 0.26f), h * 0.32f, -px * 0.022f * w + drift, -py * 0.01f * h, alpha);
        R2D.roundGradientV(ctx, -2, h * (HORIZON - 0.04f), w + 4, h * 0.07f, 0, Colors.withAlpha(0xFF303036, 0f), Colors.withAlpha(0xFF303036, 0.35f * alpha));
        layer(ctx, GROUND, w, h, h * (HORIZON - 0.012f), h * (1 - HORIZON) + 0.02f * h, -px * 0.034f * w + drift * 1.6f, -py * 0.016f * h, alpha);
    }

    /** Floating dust in front of everything (soft white specks rising slowly). */
    public static void dust(DrawContext ctx, float w, float h, float px, float py, float t, float alpha) {
        Sprites dust = Sprites.begin(ctx);
        for (int i = 0; i < DUST; i++) {
            float y = ((dy[i] - t * dv[i]) % 1f + 1f) % 1f;
            float x = dx[i] + (float) Math.sin(t * 0.3f + dp[i]) * 0.012f;
            float fade = Math.min(1f, Math.min(y * 6f, (1f - y) * 6f));
            float r = ds[i] * h / 576f;
            float cx = x * w - px * 0.05f * w * (ds[i] / 3f), cy = y * h - py * 0.03f * h;
            dust.add(Sprites.GLOW, cx, cy, r * 2.6f, Colors.withAlpha(0xFFFFFF, 0.10f * fade * alpha));
            dust.add(Sprites.DOT, cx, cy, r * 0.55f, Colors.withAlpha(0xFFFFFF, 0.55f * fade * alpha));
        }
        dust.end();
    }

    /** A dark vignette around the edges. */
    public static void vignette(DrawContext ctx, float w, float h, float alpha) {
        R2D.roundGradientH(ctx, -2, -2, w * 0.4f, h + 4, 0, Colors.withAlpha(0xFF000000, 0.55f * alpha), 0);
        R2D.roundGradientH(ctx, w * 0.7f, -2, w * 0.3f + 2, h + 4, 0, 0, Colors.withAlpha(0xFF000000, 0.35f * alpha));
        R2D.roundGradientV(ctx, -2, h * 0.78f, w + 4, h * 0.22f + 2, 0, 0, Colors.withAlpha(0xFF000000, 0.6f * alpha));
        R2D.roundGradientV(ctx, -2, -2, w + 4, h * 0.12f, 0, Colors.withAlpha(0xFF000000, 0.45f * alpha), 0);
    }

    private static void layer(DrawContext ctx, Identifier id, float w, float h, float y, float lh, float ox, float oy, float alpha) {
        // Slightly wider than the screen so parallax never shows an edge.
        float lw = w * 1.12f;
        R2D.texture(ctx, id, (w - lw) / 2f + ox, y + oy, lw, lh, Colors.withAlpha(0xFFFFFF, alpha));
    }

    // ------------------------------------------------------------------ painting

    private static void paint() {
        if (painted) {
            return;
        }
        painted = true;
        register(FAR, far());
        register(TREES, trees());
        register(GROUND, ground());
    }

    private static void register(Identifier id, NativeImage img) {
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(id::toString, img));
    }

    private static int grey(int v, int a) {
        v = Math.max(0, Math.min(255, v));
        return (a << 24) | (v << 16) | (v << 8) | v;
    }

    /** Far hills: a stepped voxel ridge with small tree tops, faint. */
    private static NativeImage far() {
        int H = 120;
        NativeImage img = new NativeImage(LW, H, true);
        Random r = new Random(11);
        int b = 4;
        float base = H * 0.55f;
        int[] top = new int[LW / b + 1];
        double ph = r.nextDouble() * 10;
        for (int i = 0; i < top.length; i++) {
            double n = Math.sin(i * 0.11 + ph) * 0.5 + Math.sin(i * 0.037 + ph * 2) * 0.8 + Math.sin(i * 0.23) * 0.2;
            top[i] = (int) (base - n * 14);
            if (r.nextFloat() < 0.12f) {
                top[i] -= 6 + r.nextInt(14); // a far tree
            }
        }
        for (int i = 0; i < top.length; i++) {
            for (int y = Math.max(0, top[i]); y < H; y++) {
                int v = 40 + (int) ((y - top[i]) * 0.05f) + r.nextInt(3);
                for (int x = i * b; x < Math.min(LW, i * b + b); x++) {
                    img.setColorArgb(x, y, grey(v, 255));
                }
            }
        }
        return img;
    }

    /** Voxel trees: dark trunks and blocky crowns, a lighter edge where the moon catches them. */
    private static NativeImage trees() {
        int H = 200;
        NativeImage img = new NativeImage(LW, H, true);
        Random r = new Random(23);
        int b = 6;
        int[] xs = {18, 70, 138, 196, 250, 318, 372, 430};
        for (int x0 : xs) {
            int cx = x0 + r.nextInt(16) - 8;
            int trunkTop = 90 + r.nextInt(30);
            int crown = 3 + r.nextInt(3);
            // trunk
            for (int y = trunkTop; y < H; y++) {
                for (int x = cx - b / 2; x < cx + b / 2; x++) {
                    put(img, x, y, grey(14, 255));
                }
            }
            // crown: rows of blocks, wider in the middle
            int cy0 = trunkTop - crown * b * 2 + 6;
            for (int row = 0; row < crown * 2; row++) {
                int half = (row == 0 || row == crown * 2 - 1) ? crown - 1 : crown;
                half += r.nextInt(2);
                for (int k = -half; k <= half; k++) {
                    if (r.nextFloat() < 0.12f && Math.abs(k) == half) {
                        continue;
                    }
                    int bx = cx + k * b - b / 2, by = cy0 + row * b;
                    int v = 12 + r.nextInt(5);
                    boolean rim = k == half || row == 0;
                    for (int y = by; y < by + b; y++) {
                        for (int x = bx; x < bx + b; x++) {
                            put(img, x, y, grey(rim ? v + 8 : v, 255));
                        }
                    }
                }
            }
        }
        // A low bush line along the bottom.
        for (int x = 0; x < LW; x += b) {
            int hgt = 3 + r.nextInt(4);
            for (int y = H - hgt * b / 2; y < H; y++) {
                for (int xx = x; xx < Math.min(LW, x + b); xx++) {
                    put(img, xx, y, grey(11 + r.nextInt(3), 255));
                }
            }
        }
        return img;
    }

    /** The grass field: pixel grass in greys, brighter blades along the top, darker towards you. */
    private static NativeImage ground() {
        int H = 200;
        NativeImage img = new NativeImage(LW, H, true);
        Random r = new Random(37);
        int b = 3;
        for (int by = 0; by < H; by += b) {
            for (int bx = 0; bx < LW; bx += b) {
                float depth = by / (float) H;
                int v = (int) (30 - depth * 20) + r.nextInt(9) - 4;
                if (r.nextFloat() < 0.05f) {
                    v += 18; // a blade catching moonlight
                }
                for (int y = by; y < Math.min(H, by + b); y++) {
                    for (int x = bx; x < Math.min(LW, bx + b); x++) {
                        img.setColorArgb(x, y, grey(v, 255));
                    }
                }
            }
        }
        // Grass tufts sticking up from the top edge, see-through between them.
        for (int bx = 0; bx < LW; bx += b) {
            int up = r.nextInt(5);
            for (int k = 0; k < 6 - up && k < 6; k++) {
                for (int y = k * b; y < k * b + b; y++) {
                    for (int x = bx; x < bx + b; x++) {
                        if (k < 3 - (up > 2 ? 1 : 0) && r.nextFloat() < 0.5f) {
                            img.setColorArgb(x, y, 0);
                        }
                    }
                }
            }
        }
        return img;
    }

    private static void put(NativeImage img, int x, int y, int c) {
        if (x >= 0 && y >= 0 && x < img.getWidth() && y < img.getHeight()) {
            img.setColorArgb(x, y, c);
        }
    }
}
