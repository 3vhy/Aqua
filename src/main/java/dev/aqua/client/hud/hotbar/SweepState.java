package dev.aqua.client.hud.hotbar;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;

/**
 * A clock-hand sweep: the part of a rounded square that is still on cooldown, unwinding clockwise
 * from the top ({@link #square}), or the same as a ring ({@link #ring}).
 */
public final class SweepState implements SimpleGuiElementRenderState {
    private static final int STEPS = 48;

    private final Matrix3x2f pose;
    private final float cx;
    private final float cy;
    private final float outer;
    private final float inner;
    private final float corner;
    private final float left;
    private final int color;
    @Nullable private final ScreenRect scissor;
    @Nullable private final ScreenRect bounds;

    private SweepState(Matrix3x2f pose, float cx, float cy, float outer, float inner, float corner, float left, int color, @Nullable ScreenRect scissor) {
        this.pose = pose;
        this.cx = cx;
        this.cy = cy;
        this.outer = outer;
        this.inner = inner;
        this.corner = corner;
        this.left = left;
        this.color = color;
        this.scissor = scissor;
        ScreenRect r = new ScreenRect((int) Math.floor(cx - outer), (int) Math.floor(cy - outer), (int) Math.ceil(outer * 2) + 1,
                (int) Math.ceil(outer * 2) + 1).transformEachVertex(pose);
        this.bounds = scissor != null ? scissor.intersection(r) : r;
    }

    /** Covers {@code left} (0..1) of a rounded square of half-size {@code half}. */
    public static void square(DrawContext ctx, float cx, float cy, float half, float corner, float left, int color) {
        add(ctx, cx, cy, half, 0f, corner, left, color);
    }

    /** {@code left} (0..1) of a ring. */
    public static void ring(DrawContext ctx, float cx, float cy, float radius, float width, float left, int color) {
        add(ctx, cx, cy, radius, radius - width, radius, left, color);
    }

    private static void add(DrawContext ctx, float cx, float cy, float outer, float inner, float corner, float left, int color) {
        if (left <= 0.001f || outer <= 0 || (color >>> 24) == 0) {
            return;
        }
        ctx.state.addSimpleElement(new SweepState(new Matrix3x2f(ctx.getMatrices()), cx, cy, outer, inner, corner, Math.min(1f, left), color,
                ctx.scissorStack.peekLast()));
    }

    /** Distance from the centre to the edge of the rounded square in a direction. */
    private float reach(float dx, float dy) {
        float ax = Math.abs(dx);
        float ay = Math.abs(dy);
        float flat = outer / Math.max(ax, ay);
        float c = Math.min(corner, outer);
        float k = outer - c;
        if (flat * Math.min(ax, ay) <= k) {
            return flat;
        }
        // The corner's circle, centred at (k, k).
        float b = (ax + ay) * k;
        return b + (float) Math.sqrt(Math.max(0f, b * b - 2 * k * k + c * c));
    }

    @Override
    public void setupVertices(VertexConsumer v) {
        double from = Math.PI * 2 * (1f - left);
        int n = Math.max(1, Math.round(STEPS * left));
        double step = (Math.PI * 2 - from) / n;
        float px = 0;
        float py = 0;
        float qx = 0;
        float qy = 0;
        for (int i = 0; i <= n; i++) {
            double a = from + step * i;
            float dx = (float) Math.sin(a);
            float dy = (float) -Math.cos(a);
            float r = reach(dx, dy);
            float ox = cx + dx * r;
            float oy = cy + dy * r;
            float ix = cx + dx * inner;
            float iy = cy + dy * inner;
            if (i > 0) {
                v.vertex(pose, ix, iy).color(color);
                v.vertex(pose, ox, oy).color(color);
                v.vertex(pose, px, py).color(color);
                v.vertex(pose, qx, qy).color(color);
            }
            px = ox;
            py = oy;
            qx = ix;
            qy = iy;
        }
    }

    @Override
    public RenderPipeline pipeline() {
        return RenderPipelines.GUI;
    }

    @Override
    public TextureSetup textureSetup() {
        return TextureSetup.empty();
    }

    @Override
    public @Nullable ScreenRect scissorArea() {
        return scissor;
    }

    @Override
    public @Nullable ScreenRect bounds() {
        return bounds;
    }
}
