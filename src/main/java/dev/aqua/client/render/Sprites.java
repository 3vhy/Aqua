package dev.aqua.client.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;

/**
 * Many small pictures in one draw: snowflakes, stars, specks of dust, fairy lights. Adding each as
 * its own GUI element would make Minecraft compare it with everything already on the screen and often
 * open a new layer for it; here a whole snowfall is one element.
 *
 * <pre>{@code
 * Sprites s = Sprites.begin(ctx);
 * s.add(Sprites.DOT, x, y, 3, 0xFFFFFFFF);
 * s.end();
 * }</pre>
 */
public final class Sprites implements SimpleGuiElementRenderState {
    /** Soft round glow. */
    public static final int GLOW = 0;
    /** Round disc with a clean edge. */
    public static final int DOT = 1;
    public static final int FLAKE = 2;
    public static final int FLAKE_FINE = 3;
    /** Four-pointed glint. */
    public static final int STAR = 4;
    public static final int BAT = 5;
    public static final int LEAF = 6;
    /** Plain square. */
    public static final int SQUARE = 7;

    private static final int CELL = 64;
    private static final int COLS = 4;
    private static final int SIZE = 256;
    private static final Identifier ID = Identifier.of("aqua", "dynamic/sprites");
    @Nullable private static TextureSetup setup;

    private final DrawContext ctx;
    private final Matrix3x2f pose;
    @Nullable private final ScreenRect scissor;
    private float[] data = new float[6 * 64];
    private int[] colors = new int[64];
    private int count;
    private float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
    @Nullable private ScreenRect bounds;

    private Sprites(DrawContext ctx) {
        this.ctx = ctx;
        this.pose = new Matrix3x2f(ctx.getMatrices());
        this.scissor = ctx.scissorStack.peekLast();
    }

    public static Sprites begin(DrawContext ctx) {
        return new Sprites(ctx);
    }

    /** Adds a sprite centred on (x, y) that reaches {@code r} in every direction. */
    public void add(int sprite, float x, float y, float r, int color) {
        add(sprite, x, y, r, r, 0f, color);
    }

    public void add(int sprite, float x, float y, float rx, float ry, float angle, int color) {
        if ((color >>> 24) == 0 || rx <= 0f || ry <= 0f) {
            return;
        }
        if (count == colors.length) {
            data = Arrays.copyOf(data, data.length * 2);
            colors = Arrays.copyOf(colors, colors.length * 2);
        }
        int o = count * 6;
        data[o] = sprite;
        data[o + 1] = x;
        data[o + 2] = y;
        data[o + 3] = rx;
        data[o + 4] = ry;
        data[o + 5] = angle;
        colors[count++] = color;
        float reach = angle == 0f ? 0f : Math.max(rx, ry) * 1.42f;
        float ex = Math.max(rx, reach), ey = Math.max(ry, reach);
        minX = Math.min(minX, x - ex);
        minY = Math.min(minY, y - ey);
        maxX = Math.max(maxX, x + ex);
        maxY = Math.max(maxY, y + ey);
    }

    public int count() {
        return count;
    }

    /** Hands everything added to the screen as one element. */
    public void end() {
        if (count == 0) {
            return;
        }
        ScreenRect r = new ScreenRect((int) Math.floor(minX), (int) Math.floor(minY), Math.max(1, (int) Math.ceil(maxX - minX) + 1),
                Math.max(1, (int) Math.ceil(maxY - minY) + 1)).transformEachVertex(pose);
        bounds = scissor != null ? scissor.intersection(r) : r;
        ctx.state.addSimpleElement(this);
    }

    @Override
    public void setupVertices(VertexConsumer v) {
        for (int i = 0; i < count; i++) {
            int o = i * 6;
            int s = (int) data[o];
            float x = data[o + 1], y = data[o + 2], rx = data[o + 3], ry = data[o + 4], a = data[o + 5];
            float cos = 1f, sin = 0f;
            if (a != 0f) {
                cos = (float) Math.cos(a);
                sin = (float) Math.sin(a);
            }
            float u0 = ((s % COLS) * CELL + 1f) / SIZE, v0 = ((s / COLS) * CELL + 1f) / SIZE;
            float u1 = u0 + (CELL - 2f) / SIZE, v1 = v0 + (CELL - 2f) / SIZE;
            int c = colors[i];
            corner(v, x, y, -rx, -ry, cos, sin, u0, v0, c);
            corner(v, x, y, -rx, ry, cos, sin, u0, v1, c);
            corner(v, x, y, rx, ry, cos, sin, u1, v1, c);
            corner(v, x, y, rx, -ry, cos, sin, u1, v0, c);
        }
    }

    private void corner(VertexConsumer v, float x, float y, float dx, float dy, float cos, float sin, float u, float w, int c) {
        v.vertex(pose, x + dx * cos - dy * sin, y + dx * sin + dy * cos).texture(u, w).color(c);
    }

    @Override
    public RenderPipeline pipeline() {
        return RenderPipelines.GUI_TEXTURED;
    }

    @Override
    public TextureSetup textureSetup() {
        if (setup == null) {
            NativeImageBackedTexture t = new NativeImageBackedTexture(() -> "aqua_sprites", paint());
            MinecraftClient.getInstance().getTextureManager().registerTexture(ID, t);
            setup = TextureSetup.of(t.getGlTextureView(), RenderSystem.getSamplerCache()
                    .get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false));
        }
        return setup;
    }

    @Override
    @Nullable
    public ScreenRect scissorArea() {
        return scissor;
    }

    @Override
    @Nullable
    public ScreenRect bounds() {
        return bounds;
    }

    // ------------------------------------------------------------------ the pictures

    private static NativeImage paint() {
        BufferedImage img = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < CELL; y++) {
            for (int x = 0; x < CELL; x++) {
                double d = Math.hypot(x - 31.5, y - 31.5) / 31.5;
                double k = Math.max(0, 1 - d);
                img.setRGB(x, y, alpha(k * k * (3 - 2 * k)));
                img.setRGB(CELL + x, y, alpha((1 - d) * 11));
            }
        }
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(Color.WHITE);
        flake(g, 2, 5.5f, false);
        flake(g, 3, 3.4f, true);
        // Glint: four long points.
        Path2D star = new Path2D.Double();
        for (int i = 0; i < 8; i++) {
            double r = i % 2 == 0 ? 30 : 4.6, a = Math.PI * i / 4;
            double x = 32 + Math.sin(a) * r, y = CELL + 32 - Math.cos(a) * r;
            if (i == 0) {
                star.moveTo(x, y);
            } else {
                star.lineTo(x, y);
            }
        }
        star.closePath();
        g.fill(star);
        g.fill(bat(CELL + 32, CELL + 32));
        // Leaf with a stem.
        Path2D leaf = new Path2D.Double();
        double lx = CELL * 2 + 32, ly = CELL + 32;
        leaf.moveTo(lx, ly - 28);
        leaf.curveTo(lx + 24, ly - 12, lx + 18, ly + 14, lx, ly + 18);
        leaf.curveTo(lx - 18, ly + 14, lx - 24, ly - 12, lx, ly - 28);
        g.fill(leaf);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new java.awt.geom.Line2D.Double(lx, ly + 16, lx + 3, ly + 28));
        g.fillRect(CELL * 3, CELL, CELL, CELL);
        g.dispose();
        NativeImage out = new NativeImage(NativeImage.Format.RGBA, SIZE, SIZE, true);
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                out.setColorArgb(x, y, (img.getRGB(x, y) & 0xFF000000) | 0xFFFFFF);
            }
        }
        return out;
    }

    private static int alpha(double a) {
        return (int) Math.round(Math.max(0, Math.min(1, a)) * 255) << 24 | 0xFFFFFF;
    }

    private static void flake(Graphics2D g, int cell, float width, boolean fine) {
        double cx = (cell % COLS) * CELL + 32, cy = (cell / COLS) * CELL + 32;
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 6; i++) {
            double a = Math.PI * i / 3, c = Math.cos(a), s = Math.sin(a);
            g.draw(new java.awt.geom.Line2D.Double(cx, cy, cx + s * 27, cy - c * 27));
            for (int k = 0; k < (fine ? 2 : 1); k++) {
                double at = fine ? 11 + k * 8 : 15, len = fine ? 9 - k * 2 : 9;
                for (int side = -1; side <= 1; side += 2) {
                    double b = a + side * Math.PI / 3.4;
                    g.draw(new java.awt.geom.Line2D.Double(cx + s * at, cy - c * at,
                            cx + s * at + Math.sin(b) * len, cy - c * at - Math.cos(b) * len));
                }
            }
        }
    }

    private static Path2D bat(double x, double y) {
        double[][] half = {{0, -7}, {3, -13}, {5, -6}, {12, -12}, {24, -15}, {30, -6}, {27, 3}, {22, 0}, {17, 6}, {12, 3}, {6, 10}, {0, 14}};
        Path2D p = new Path2D.Double();
        p.moveTo(x + half[0][0], y + half[0][1]);
        for (int i = 1; i < half.length; i++) {
            p.lineTo(x + half[i][0], y + half[i][1]);
        }
        for (int i = half.length - 2; i > 0; i--) {
            p.lineTo(x - half[i][0], y + half[i][1]);
        }
        p.closePath();
        return p;
    }
}
