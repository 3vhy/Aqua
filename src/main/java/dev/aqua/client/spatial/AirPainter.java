package dev.aqua.client.spatial;

import dev.aqua.client.render.Colors;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Draws on or just in front of a {@link Panel}: rounded shapes, soft shadows and pictures, all
 * following the panel's bend. Coordinates are the panel's units, {@code lift} is blocks in front of it.
 * Things are drawn in the order they are added.
 */
public final class AirPainter {
    public final Panel panel;
    public final Vec3d cam;
    public final MatrixStack matrices;
    public final VertexConsumerProvider buffers;
    /** Draw over the world instead of behind what is in front. */
    public final boolean onTop;
    /** The viewer sees the front. */
    public final boolean front;
    private final Matrix4f m;

    AirPainter(Panel panel, Vec3d cam, MatrixStack matrices, VertexConsumerProvider buffers, boolean onTop) {
        this.panel = panel;
        this.cam = cam;
        this.matrices = matrices;
        this.buffers = buffers;
        this.onTop = onTop;
        this.front = panel.frontFrom(cam);
        this.m = matrices.peek().getPositionMatrix();
    }

    /** The smallest lift that is safely in front at this distance. */
    public float hair() {
        return 0.003f + (float) panel.pos.distanceTo(cam) * 0.0012f;
    }

    public void flush() {
        dev.aqua.client.render.world.FxBuffers.flush();
    }

    private static int s16(float v) {
        return (int) Math.max(0, Math.min(32767, v * 8f + 0.5f));
    }

    public void fill(float x, float y, float w, float h, float r, float lift, int color) {
        shape(x, y, w, h, r, 0, 0, lift, color, color, x - 2, y - 2, x + w + 2, y + h + 2);
    }

    public void gradient(float x, float y, float w, float h, float r, float lift, int top, int bottom) {
        shape(x, y, w, h, r, 0, 0, lift, top, bottom, x - 2, y - 2, x + w + 2, y + h + 2);
    }

    public void border(float x, float y, float w, float h, float r, float width, float lift, int color) {
        shape(x, y, w, h, r, width, 0, lift, color, color, x - 2, y - 2, x + w + 2, y + h + 2);
    }

    /** Only the part of a border inside the given window (for corner handles). */
    public void borderPart(float x, float y, float w, float h, float r, float width, float lift, int color, float x0, float y0, float x1, float y1) {
        shape(x, y, w, h, r, width, 0, lift, color, color, x0, y0, x1, y1);
    }

    /** A soft halo or shadow; {@code soft} up to 64 units. */
    public void glow(float x, float y, float w, float h, float r, float soft, float lift, int color) {
        float s = Math.min(64, soft);
        shape(x, y, w, h, r, 0, s, lift, color, color, x - s, y - s, x + w + s, y + h + s);
    }

    private void shape(float x, float y, float w, float h, float r, float border, float soft, float lift, int top, int bottom,
                       float x0, float y0, float x1, float y1) {
        if (w <= 0 || h <= 0 || Colors.alpha(top) == 0 && Colors.alpha(bottom) == 0) {
            return;
        }
        VertexConsumer vc = buffers.getBuffer(onTop ? SpatialLayers.SHAPES_TOP : SpatialLayers.SHAPES);
        float mx = x + w / 2f, my = y + h / 2f;
        int hw = s16(w / 2f), hh = s16(h / 2f), er = s16(r), eb = s16(border);
        float ns = soft / 64f, mask = 15f / 127f;
        panel.emit(vc, m, cam, x0, y0, x1, y1, lift, (v, mat, p, px, py) -> v.vertex(mat, p.x, p.y, p.z)
                .color(py <= y0 + 0.001f ? top : bottom).texture(px - mx, py - my).overlay(hw, hh).light(er, eb).normal(ns, mask, 0));
    }

    /** A part (u0, v0)-(u1, v1) of a surface texture, v running down. {@code color} tints it and sets its opacity. */
    public void picture(Identifier texture, float x, float y, float w, float h, float u0, float v0, float u1, float v1, float lift, int color) {
        if (Colors.alpha(color) == 0) {
            return;
        }
        VertexConsumer vc = buffers.getBuffer(SpatialLayers.picture(texture, onTop));
        panel.emit(vc, m, cam, x, y, x + w, y + h, lift, (v, mat, p, px, py) -> v.vertex(mat, p.x, p.y, p.z)
                .color(color).texture(u0 + (u1 - u0) * (px - x) / w, v0 + (v1 - v0) * (py - y) / h).overlay(1, 1).light(0, 0).normal(1, 0, 0));
    }

    /**
     * The panel's own pane.
     *
     * @param tint  colour over the blurred world, alpha = how much it covers
     * @param glass 1 = glass pane under the picture, 0 = picture only
     */
    void pane(Identifier picture, float radius, float opacity, float rim, float glass, int tint, boolean blur) {
        RenderLayer layer = SpatialLayers.window(picture, onTop);
        VertexConsumer vc = buffers.getBuffer(layer);
        int w = Math.round(panel.w), h = Math.round(panel.h);
        int flags = (front ? 0 : 1) | (blur ? 0 : 2);
        float o = Math.max(0, Math.min(1, opacity)), g = Math.max(0, Math.min(1, glass)), e = Math.max(0, Math.min(1, rim));
        panel.emit(vc, m, cam, -1, -1, panel.w + 1, panel.h + 1, 0, (v, mat, p, px, py) -> v.vertex(mat, p.x, p.y, p.z)
                .color(tint).texture(px / panel.w, py / panel.h).overlay(w, h).light(s16(radius), flags).normal(o, e, g));
    }
}
