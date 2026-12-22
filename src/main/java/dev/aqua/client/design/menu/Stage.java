package dev.aqua.client.design.menu;

import dev.aqua.client.cosmetic.Look;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.entity.LivingEntity;
import org.joml.Matrix3x2f;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3f;

/**
 * Draws the local player as a small 3D model inside a logical-pixel rectangle, turned to any
 * angle (the vanilla inventory preview can only look towards the mouse). The model is a special
 * GUI element placed in GUI coordinates, so the rectangle is carried through the current pose.
 */
public final class Stage {
    private Stage() {}

    /**
     * @param yaw   degrees the body is turned from facing the viewer
     * @param size  model scale in logical px per block
     */
    public static void player(DrawContext ctx, Look look, float x, float y, float w, float h, float size, float yaw, float headYaw) {
        MinecraftClient mc = MinecraftClient.getInstance();
        LivingEntity entity = mc.player;
        if (entity == null) {
            return;
        }
        Matrix3x2f m = new Matrix3x2f(ctx.getMatrices());
        Vector2f p0 = m.transformPosition(new Vector2f(x, y));
        Vector2f p1 = m.transformPosition(new Vector2f(x + w, y + h));
        float scale = (float) Math.sqrt(m.m00 * m.m00 + m.m01 * m.m01);
        int x1 = Math.round(Math.min(p0.x, p1.x));
        int y1 = Math.round(Math.min(p0.y, p1.y));
        int x2 = Math.round(Math.max(p0.x, p1.x));
        int y2 = Math.round(Math.max(p0.y, p1.y));
        if (x2 - x1 < 2 || y2 - y1 < 2) {
            return;
        }
        Look.preview(look, () -> draw(ctx, entity, x1, y1, x2, y2, size * scale, yaw, headYaw));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void draw(DrawContext ctx, LivingEntity entity, int x1, int y1, int x2, int y2, float size, float yaw, float headYaw) {
        EntityRenderer renderer = MinecraftClient.getInstance().getEntityRenderDispatcher().getRenderer(entity);
        EntityRenderState state = renderer.getAndUpdateRenderState(entity, 1.0f);
        state.light = 0xF000F0;
        state.shadowPieces.clear();
        state.outlineColor = 0;
        if (state instanceof LivingEntityRenderState ls) {
            ls.bodyYaw = 180f + yaw;
            ls.relativeHeadYaw = headYaw;
            ls.pitch = 0f;
            ls.width /= ls.baseScale;
            ls.height /= ls.baseScale;
            ls.baseScale = 1f;
        }
        Quaternionf camera = new Quaternionf().rotateX((float) Math.toRadians(8));
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).mul(camera);
        Vector3f offset = new Vector3f(0f, state.height / 2f + 0.0625f, 0f);
        ctx.addEntity(state, size, offset, rotation, camera, x1, y1, x2, y2);
    }
}
