package dev.aqua.client.garage;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerModelPart;
import net.minecraft.entity.player.PlayerSkinType;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** Your own square Minecraft arms and legs, stretched from one point towards another, wearing your skin. */
final class SkinLimbs {
    /** One pixel of the player model in blocks. */
    static final float PX = 0.9375f / 16f;

    private SkinLimbs() {}

    /** @param from the shoulder or hip, {@code to} the hand or foot: the limb ends there, whatever the distance */
    static void draw(MatrixStack.Entry at, VertexConsumerProvider vcp, AbstractClientPlayerEntity player, boolean arm, boolean left, Vector3f from, Vector3f to, float size, int light) {
        var skin = player.getSkin();
        VertexConsumer vc = vcp.getBuffer(RenderLayers.entityCutoutNoCull(skin.body().texturePath()));
        int wide = arm && skin.model() == PlayerSkinType.SLIM ? 3 : 4;
        Vector3f down = new Vector3f(to).sub(from).normalize();
        // The palm faces the body; "front" is the side that looks ahead.
        Vector3f side = new Vector3f(1, 0, 0);
        Vector3f front = new Vector3f(side).cross(down).normalize();
        side.set(down).cross(front).normalize();
        Vector3f top = new Vector3f(to).sub(new Vector3f(down).mul(12 * PX * size));
        int u = arm ? left ? 32 : 40 : left ? 16 : 0, v = arm ? left ? 48 : 16 : left ? 48 : 16;
        box(at, vc, top, side, down, front, wide, 0, size, u, v, light);
        PlayerModelPart over = arm ? left ? PlayerModelPart.LEFT_SLEEVE : PlayerModelPart.RIGHT_SLEEVE : left ? PlayerModelPart.LEFT_PANTS_LEG : PlayerModelPart.RIGHT_PANTS_LEG;
        if (player.isModelPartVisible(over)) {
            int ou = arm ? left ? 48 : 40 : 0, ov = arm ? left ? 48 : 32 : left ? 48 : 32;
            box(at, vc, top, side, down, front, wide, 0.25f, size, ou, ov, light);
        }
    }

    private static void box(MatrixStack.Entry at, VertexConsumer vc, Vector3f top, Vector3f side, Vector3f down, Vector3f front, int w, float grow, float size, int u, int v, int light) {
        float k = PX * size, hx = (w / 2f + grow) * k, hz = (2 + grow) * k, y0 = -grow * k, y1 = (12 + grow) * k;
        Vector3f[] p = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            float sx = (i & 1) == 0 ? hx : -hx, sy = (i & 2) == 0 ? y0 : y1, sz = (i & 4) == 0 ? hz : -hz;
            p[i] = new Vector3f(top).add(new Vector3f(side).mul(sx)).add(new Vector3f(down).mul(sy)).add(new Vector3f(front).mul(sz));
        }
        int d = 4;
        // Seen from outside: +side is the player's left, +front ahead.
        quad(at, vc, p[1], p[0], p[2], p[3], u + d, v + d, w, 12, front, light);
        quad(at, vc, p[4], p[5], p[7], p[6], u + d + w + d, v + d, w, 12, new Vector3f(front).negate(), light);
        quad(at, vc, p[5], p[1], p[3], p[7], u, v + d, d, 12, new Vector3f(side).negate(), light);
        quad(at, vc, p[0], p[4], p[6], p[2], u + d + w, v + d, d, 12, side, light);
        quad(at, vc, p[5], p[4], p[0], p[1], u + d, v, w, d, new Vector3f(down).negate(), light);
        quad(at, vc, p[3], p[2], p[6], p[7], u + d + w, v, w, d, down, light);
    }

    private static void quad(MatrixStack.Entry at, VertexConsumer vc, Vector3f a, Vector3f b, Vector3f c, Vector3f d, float u, float v, float w, float h, Vector3f n, int light) {
        Matrix4f m = at.getPositionMatrix();
        float u0 = u / 64f, v0 = v / 64f, u1 = (u + w) / 64f, v1 = (v + h) / 64f;
        Vector3f[] p = {a, b, c, d};
        float[] uu = {u0, u1, u1, u0}, vv = {v0, v0, v1, v1};
        for (int i = 0; i < 4; i++) {
            vc.vertex(m, p[i].x, p[i].y, p[i].z).color(0xFFFFFFFF).texture(uu[i], vv[i]).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(at, n.x, n.y, n.z);
        }
    }
}
