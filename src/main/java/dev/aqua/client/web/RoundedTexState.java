package dev.aqua.client.web;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;

/** A picture with rounded, smooth corners (top and bottom radius can differ), as one small mesh. */
record RoundedTexState(RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2f pose, float x, float y, float w, float h,
                       float top, float bottom, float feather, float u0, float v0, float u1, float v1, int color,
                       @Nullable ScreenRect scissorArea, @Nullable ScreenRect bounds) implements SimpleGuiElementRenderState {
    private static final int STEPS = 9;

    static RoundedTexState of(RenderPipeline p, TextureSetup t, Matrix3x2f pose, float x, float y, float w, float h, float top, float bottom,
                              float feather, float u0, float v0, float u1, float v1, int color, @Nullable ScreenRect scissor) {
        ScreenRect r = new ScreenRect((int) Math.floor(x) - 1, (int) Math.floor(y) - 1, (int) Math.ceil(w) + 3, (int) Math.ceil(h) + 3).transformEachVertex(pose);
        return new RoundedTexState(p, t, pose, x, y, w, h, top, bottom, feather, u0, v0, u1, v1, color, scissor,
                scissor != null ? scissor.intersection(r) : r);
    }

    private void put(VertexConsumer c, float px, float py, int col) {
        float u = Math.max(0f, Math.min(1f, (px - x) / w)), v = Math.max(0f, Math.min(1f, (py - y) / h));
        c.vertex(pose, px, py).texture(u0 + (u1 - u0) * u, v0 + (v1 - v0) * v).color(col);
    }

    @Override
    public void setupVertices(VertexConsumer c) {
        int clear = color & 0xFFFFFF;
        float cx = x + w / 2f, cy = y + h / 2f, f = feather / 2f;
        float ix = 0, iy = 0, ox = 0, oy = 0, fix = 0, fiy = 0, fox = 0, foy = 0;
        int n = 4 * (STEPS + 1);
        for (int i = 0; i <= n; i++) {
            float ax, ay, bx, by;
            if (i == n) {
                ax = fix;
                ay = fiy;
                bx = fox;
                by = foy;
            } else {
                // Corners in the order top left, bottom left, bottom right, top right.
                int corner = i / (STEPS + 1);
                float r = corner == 0 || corner == 3 ? top : bottom;
                float ccx = corner == 0 || corner == 1 ? x + r : x + w - r;
                float ccy = corner == 0 || corner == 3 ? y + r : y + h - r;
                double a = Math.toRadians(-90 - 90.0 * corner - 90.0 * (i % (STEPS + 1)) / STEPS);
                float dx = (float) Math.cos(a), dy = (float) Math.sin(a);
                ax = ccx + dx * (r - f);
                ay = ccy + dy * (r - f);
                bx = ccx + dx * (r + f);
                by = ccy + dy * (r + f);
            }
            if (i == 0) {
                fix = ax;
                fiy = ay;
                fox = bx;
                foy = by;
            } else {
                put(c, cx, cy, color);
                put(c, ix, iy, color);
                put(c, ax, ay, color);
                put(c, ax, ay, color);
                put(c, ix, iy, color);
                put(c, ox, oy, clear);
                put(c, bx, by, clear);
                put(c, ax, ay, color);
            }
            ix = ax;
            iy = ay;
            ox = bx;
            oy = by;
        }
    }
}
