package dev.aqua.client.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;

/**
 * GUI render state for an ellipse ring drawn by {@link AquaPipelines#RING}: a thin anti-aliased
 * line (or, with softness, its glow) whose back half fades. The colour runs from {@code left} to
 * {@code right} across the ellipse, for an accent gradient.
 */
public final class RingState implements SimpleGuiElementRenderState {
    private final Matrix3x2f pose;
    private final float cx;
    private final float cy;
    private final float rx;
    private final float ry;
    private final float width;
    private final float softness;
    private final float back;
    private final int left;
    private final int right;
    @Nullable private final ScreenRect scissor;
    @Nullable private final ScreenRect bounds;

    public RingState(Matrix3x2f pose, float cx, float cy, float rx, float ry, float width, float softness, float back,
                     int left, int right, @Nullable ScreenRect scissor) {
        this.pose = pose;
        this.cx = cx;
        this.cy = cy;
        this.rx = rx;
        this.ry = ry;
        this.width = width;
        this.softness = Math.min(64f, softness);
        this.back = Math.max(0f, Math.min(1f, back));
        this.left = left;
        this.right = right;
        this.scissor = scissor;
        float pad = pad();
        ScreenRect r = new ScreenRect((int) Math.floor(cx - rx - pad), (int) Math.floor(cy - ry - pad),
                (int) Math.ceil((rx + pad) * 2) + 1, (int) Math.ceil((ry + pad) * 2) + 1).transformEachVertex(pose);
        this.bounds = scissor != null ? scissor.intersection(r) : r;
    }

    private float pad() {
        return width + softness + 1.5f;
    }

    @Override
    public void setupVertices(VertexConsumer v) {
        float pad = pad();
        float x0 = cx - rx - pad;
        float y0 = cy - ry - pad;
        float x1 = cx + rx + pad;
        float y1 = cy + ry + pad;
        int erx = clampShort(rx * 8f);
        int ery = clampShort(ry * 8f);
        int ew = clampShort(width * 8f);
        float nSoft = softness / 64f;
        float nBack = Math.round(back * 127f) / 127f;
        put(v, x0, y0, left, erx, ery, ew, nSoft, nBack);
        put(v, x0, y1, left, erx, ery, ew, nSoft, nBack);
        put(v, x1, y1, right, erx, ery, ew, nSoft, nBack);
        put(v, x1, y0, right, erx, ery, ew, nSoft, nBack);
    }

    private void put(VertexConsumer v, float px, float py, int color, int erx, int ery, int ew, float nSoft, float nBack) {
        v.vertex(pose, px, py)
                .color(color)
                .texture(px - cx, py - cy)
                .overlay(erx, ery)
                .light(ew, 0)
                .normal(nSoft, nBack, 0f);
    }

    private static int clampShort(float v) {
        return (int) Math.max(0, Math.min(32767, Math.round(v)));
    }

    @Override
    public RenderPipeline pipeline() {
        return AquaPipelines.RING;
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
