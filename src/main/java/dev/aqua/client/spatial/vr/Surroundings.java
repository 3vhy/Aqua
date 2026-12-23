package dev.aqua.client.spatial.vr;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.render.world.FxBuffers;
import dev.aqua.client.spatial.SpatialLayers;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * What is around the home when it is not the player's own world: a picture drawn round the camera.
 * It is only a picture. The world goes on behind it, so it opens again at once when the player is
 * hurt, a monster comes into view, or they walk away from the middle.
 */
final class Surroundings {
    private static final Spring open = new Spring(0, new Motion(1.1f, 1f));
    private static VrMode.Place shown = VrMode.Place.WORLD;
    private static boolean dismissed;
    private static float near = 1;
    private static float alpha;
    private static long nextLook;

    private Surroundings() {}

    static void reset() {
        dismissed = false;
    }

    static boolean dismissed() {
        return dismissed;
    }

    /** The world is not visible at all. */
    static boolean closed() {
        return alpha > 0.985f && open.peek() > 0.97f;
    }

    /** Brings the world back until the player picks the surroundings again. */
    static void dismiss(String why) {
        VrMode m = VrMode.get();
        if (!dismissed && m != null && !m.place.is(VrMode.Place.WORLD)) {
            dismissed = true;
            open.snap(Math.min(open.peek(), 0.5f));
            Aqua.notifications().warn("Your world is back", why);
        }
    }

    private static void watch() {
        MinecraftClient mc = MinecraftClient.getInstance();
        long now = System.nanoTime();
        if (now < nextLook || mc.player == null || mc.world == null) {
            return;
        }
        nextLook = now + 200_000_000L;
        Vec3d look = mc.player.getRotationVec(1);
        for (Entity e : mc.world.getEntities()) {
            // Only what the player would see on the screen without the surroundings.
            if (e instanceof Monster && e.isAlive() && !e.isInvisible() && e.squaredDistanceTo(mc.player) < 144) {
                Vec3d d = e.getEyePos().subtract(mc.player.getEyePos());
                if (d.normalize().dotProduct(look) > 0.55 && mc.player.canSee(e)) {
                    dismiss("A monster is close");
                    return;
                }
            }
        }
    }

    static void render(MatrixStack ms, Vec3d cam, boolean active) {
        VrMode m = VrMode.get();
        VrMode.Place want = active && m != null && !dismissed ? m.place.get() : VrMode.Place.WORLD;
        if (want != VrMode.Place.WORLD) {
            watch();
            if (shown != want && open.peek() > 0.03f && shown != VrMode.Place.WORLD) {
                open.target(0); // close the old one first
            } else {
                shown = want;
                open.target(dismissed ? 0 : 1);
            }
        } else {
            open.target(0);
        }
        float o = Math.max(0, Math.min(1, open.get()));
        if (o < 0.01f || shown == VrMode.Place.WORLD) {
            alpha = 0;
            if (want == VrMode.Place.WORLD) {
                shown = VrMode.Place.WORLD;
            }
            return;
        }
        float edge = m == null ? 3 : m.edge.f(), away = VrHome.near(cam);
        near = 1 - Math.max(0, Math.min(1, (away - edge) / 1.2f));
        near = near * near * (3 - 2 * near);
        alpha = near;
        if (alpha < 0.01f) {
            return;
        }
        double h = Math.toRadians(VrHome.yaw());
        float hx = (float) -Math.sin(h), hz = (float) Math.cos(h);
        Vec3d home = VrHome.eye();
        float px = (float) (cam.x - home.x), pz = (float) (cam.z - home.z);
        int height = (int) Math.max(300, Math.min(30000, (cam.y - VrHome.floor()) * 1000)), place = shown == VrMode.Place.LAKE ? 0 : 1;
        int time = (int) (System.nanoTime() / 50_000_000L % 32000);
        // The far plane is four times the view distance; stay well inside.
        float far = Math.max(96, MinecraftClient.getInstance().options.getClampedViewDistance() * 16 * 2f);
        VertexConsumer vc = FxBuffers.provider().getBuffer(SpatialLayers.HOME);
        Matrix4f mat = ms.peek().getPositionMatrix();
        float open01 = o, a = alpha;
        box(far * 0.5f, (x, y, z) -> vc.vertex(mat, x, y, z).color(open01, 1f, 1f, a).texture(px, pz).overlay(height, place).light(time, 0).normal(hx, 0, hz));
        FxBuffers.flush();
        if (closed()) {
            depth(SpatialLayers.HOME_FAR, mat, far);
        }
    }

    /** After everything of the home is drawn: nothing the game adds later may show through a closed home. */
    static void seal(MatrixStack ms) {
        if (closed()) {
            depth(SpatialLayers.HOME_SEAL, ms.peek().getPositionMatrix(), 0.13f);
        }
    }

    private static void depth(RenderLayer layer, Matrix4f mat, float r) {
        VertexConsumer vc = FxBuffers.provider().getBuffer(layer);
        box(r, (x, y, z) -> vc.vertex(mat, x, y, z).color(0));
        FxBuffers.flush();
    }

    private interface Put {
        void at(float x, float y, float z);
    }

    private static void box(float r, Put p) {
        float[][] f = {{-1, -1, -1, 1, -1, -1, 1, 1, -1, -1, 1, -1}, {1, -1, 1, -1, -1, 1, -1, 1, 1, 1, 1, 1}, {-1, -1, 1, -1, -1, -1, -1, 1, -1, -1, 1, 1},
                {1, -1, -1, 1, -1, 1, 1, 1, 1, 1, 1, -1}, {-1, 1, -1, 1, 1, -1, 1, 1, 1, -1, 1, 1}, {-1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1}};
        for (float[] q : f) {
            for (int i = 0; i < 12; i += 3) {
                p.at(q[i] * r, q[i + 1] * r, q[i + 2] * r);
            }
        }
    }
}
