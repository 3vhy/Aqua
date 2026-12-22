package dev.aqua.client.phone.ui;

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
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;

/** A picture with smooth rounded corners: photos, covers, web pages, the glass behind panels. */
public final class RoundTex implements SimpleGuiElementRenderState {
    private static final int SEG = 8;
    private final RenderPipeline pipeline;
    private final TextureSetup setup;
    private final Matrix3x2f pose;
    private final float x, y, w, h, r, u0, v0, u1, v1, feather;
    private final int color;
    private final boolean premultiplied;
    @Nullable private final ScreenRect scissor;
    @Nullable private final ScreenRect bounds;

    private RoundTex(boolean premultiplied, TextureSetup setup, Matrix3x2f pose, float x, float y, float w, float h, float r, float u0, float v0, float u1,
                     float v1, int color, @Nullable ScreenRect scissor) {
        this.premultiplied = premultiplied;
        this.pipeline = premultiplied ? RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA : RenderPipelines.GUI_TEXTURED;
        this.setup = setup;
        this.pose = pose;
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.r = Math.min(r, Math.min(w, h) / 2);
        this.u0 = u0;
        this.v0 = v0;
        this.u1 = u1;
        this.v1 = v1;
        this.color = color;
        this.scissor = scissor;
        float s = (float) Math.sqrt(pose.m00 * pose.m00 + pose.m01 * pose.m01);
        this.feather = r <= 0 ? 0 : Math.min(this.r, 1.1f / Math.max(0.01f, s * pixels()));
        ScreenRect b = new ScreenRect((int) Math.floor(x), (int) Math.floor(y), Math.max(1, (int) Math.ceil(w) + 1), Math.max(1, (int) Math.ceil(h) + 1))
                .transformEachVertex(pose);
        this.bounds = scissor != null ? scissor.intersection(b) : b;
    }

    private static int pixels() {
        var s = dev.aqua.client.render.surface.GuiSurface.current();
        return s != null ? s.scale() : Math.max(1, MinecraftClient.getInstance().getWindow().getScaleFactor());
    }

    /** Draws the whole texture (its first row on top). */
    public static void draw(DrawContext ctx, Identifier id, float x, float y, float w, float h, float r, float alpha) {
        region(ctx, id, false, x, y, w, h, r, 0, 0, 1, 1, alpha, 0xFFFFFFFF);
    }

    /** Draws the middle of a picture so that it fills the rectangle without being stretched. */
    public static void cover(DrawContext ctx, Identifier id, float picW, float picH, float x, float y, float w, float h, float r, float alpha) {
        float s = Math.max(w / picW, h / picH);
        float du = w / (picW * s) / 2, dv = h / (picH * s) / 2;
        region(ctx, id, false, x, y, w, h, r, 0.5f - du, 0.5f - dv, 0.5f + du, 0.5f + dv, alpha, 0xFFFFFFFF);
    }

    /** Draws a {@code GuiSurface} texture (premultiplied, first row at the bottom). */
    public static void surface(DrawContext ctx, Identifier id, float x, float y, float w, float h, float r, float alpha) {
        region(ctx, id, true, x, y, w, h, r, 0, 1, 1, 0, alpha, 0xFFFFFFFF);
    }

    public static void region(DrawContext ctx, Identifier id, boolean premultiplied, float x, float y, float w, float h, float r, float u0, float v0,
                              float u1, float v1, float alpha, int tint) {
        if (w <= 0 || h <= 0 || alpha <= 0.003f) {
            return;
        }
        var tex = MinecraftClient.getInstance().getTextureManager().getTexture(id);
        TextureSetup setup = TextureSetup.of(tex.getGlTextureView(), RenderSystem.getSamplerCache()
                .get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false));
        int a = Math.round(255 * Math.min(1, alpha));
        ctx.state.addSimpleElement(new RoundTex(premultiplied, setup, new Matrix3x2f(ctx.getMatrices()), x, y, w, h, r, u0, v0, u1, v1,
                a << 24 | tint & 0xFFFFFF, ctx.scissorStack.peekLast()));
    }

    private int shade(float k) {
        int a = Math.round((color >>> 24) * k);
        if (!premultiplied) {
            return a << 24 | color & 0xFFFFFF;
        }
        float f = a / 255f;
        return a << 24 | Math.round((color >> 16 & 255) * f) << 16 | Math.round((color >> 8 & 255) * f) << 8 | Math.round((color & 255) * f);
    }

    private void put(VertexConsumer v, float px, float py, int c) {
        float s = (px - x) / w, t = (py - y) / h;
        v.vertex(pose, px, py).texture(u0 + (u1 - u0) * s, v0 + (v1 - v0) * t).color(c);
    }

    @Override
    public void setupVertices(VertexConsumer v) {
        int full = shade(1);
        if (r <= 0.01f) {
            put(v, x, y, full);
            put(v, x, y + h, full);
            put(v, x + w, y + h, full);
            put(v, x + w, y, full);
            return;
        }
        int none = shade(0);
        int n = 4 * (SEG + 1);
        float cx = x + w / 2, cy = y + h / 2;
        float px = 0, py = 0, qx = 0, qy = 0;
        for (int k = 0; k <= n; k++) {
            int i = k % n;
            int q = i / (SEG + 1);
            double a = -Math.PI / 2 + Math.PI / 2 * (q + (double) (i % (SEG + 1)) / SEG);
            float ax = q < 2 ? x + w - r : x + r, ay = q == 1 || q == 2 ? y + h - r : y + r;
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
            float ix = ax + ca * (r - feather), iy = ay + sa * (r - feather);
            float ox = ax + ca * r, oy = ay + sa * r;
            if (k > 0) {
                // Counter-clockwise on screen, like vanilla's quads.
                put(v, cx, cy, full);
                put(v, ix, iy, full);
                put(v, px, py, full);
                put(v, px, py, full);
                put(v, px, py, full);
                put(v, ix, iy, full);
                put(v, ox, oy, none);
                put(v, qx, qy, none);
            }
            px = ix;
            py = iy;
            qx = ox;
            qy = oy;
        }
    }

    @Override
    public RenderPipeline pipeline() {
        return pipeline;
    }

    @Override
    public TextureSetup textureSetup() {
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
}
