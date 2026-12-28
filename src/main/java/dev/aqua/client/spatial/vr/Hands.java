package dev.aqua.client.spatial.vr;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.world.FxBuffers;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.spatial.Headset;
import dev.aqua.client.spatial.SpatialLayers;
import dev.aqua.client.spatial.Windows;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The controllers or hands of the home and the beam to what is pointed at. Drawn only; they do nothing by themselves. */
final class Hands {
    private static final int SHELL = 0xFFE9ECF0, DARK = 0xFF23272D, STICK = 0xFF3A4048, SKIN = 0xFFDCE6F2, BLUE = 0xFF3FA2FF;

    /** Model space: 1/16 block, y down, front is -z. The beam leaves at (0, 0, -1.5). */
    private static final BakedMesh CONTROLLER = BakedMesh.of(m -> {
        // Grip, leaning back and down.
        m.mat(Material.PLASTIC).tube(new float[][]{{0, 0.25f, -0.15f, 0.46f}, {0, 0.75f, 0.35f, 0.44f}, {0, 1.45f, 0.75f, 0.40f}, {0, 2.1f, 0.95f, 0.42f}}, 16, 18, SHELL);
        m.mat(Material.PLASTIC).ellipsoid(0, 2.1f, 0.95f, 0.42f, 0.34f, 0.44f, 14, SHELL);
        // Head with a dark face.
        m.mat(Material.PLASTIC).ellipsoid(0, 0.05f, -0.45f, 0.86f, 0.42f, 1.02f, 22, SHELL);
        m.mat(Material.LACQUER).ellipsoid(0, -0.13f, -0.42f, 0.70f, 0.30f, 0.84f, 20, DARK);
        // Stick and two buttons.
        m.mat(Material.RUBBER).cylinder(-0.05f, -0.68f, -0.36f, -0.62f, 0.13f, 14, STICK);
        m.mat(Material.RUBBER).ellipsoid(-0.05f, -0.70f, -0.62f, 0.25f, 0.09f, 0.25f, 14, STICK);
        m.mat(Material.PLASTIC).ellipsoid(0.20f, -0.40f, -0.10f, 0.13f, 0.07f, 0.13f, 10, SHELL);
        m.mat(Material.PLASTIC).ellipsoid(-0.16f, -0.39f, -0.02f, 0.13f, 0.07f, 0.13f, 10, SHELL);
        m.mat(Material.GLOW).ellipsoid(0, -0.30f, 0.26f, 0.09f, 0.03f, 0.05f, 8, BLUE);
        // Trigger under the head.
        m.mat(Material.RUBBER).ellipsoid(0, 0.42f, -0.72f, 0.26f, 0.34f, 0.24f, 12, DARK);
    });

    private static final BakedMesh HAND = BakedMesh.of(m -> {
        m.mat(Material.SKIN);
        m.ellipsoid(0, 0.18f, 0.95f, 0.56f, 0.36f, 0.72f, 20, SKIN);
        limb(m, 0, 0.22f, 1.35f, 0, 0.32f, 2.5f, 0.35f);
        // Index finger points, the others are curled.
        limb(m, -0.36f, 0.02f, 0.45f, -0.33f, -0.02f, -0.35f, 0.155f);
        limb(m, -0.33f, -0.02f, -0.35f, -0.24f, 0.0f, -0.98f, 0.138f);
        float[] x = {-0.06f, 0.22f, 0.46f};
        for (int i = 0; i < 3; i++) {
            float z = 0.38f + i * 0.10f, r = 0.155f - i * 0.012f;
            limb(m, x[i], 0.08f, z, x[i], 0.24f, z - 0.42f, r);
            limb(m, x[i], 0.24f, z - 0.42f, x[i], 0.56f, z - 0.30f, r * 0.96f);
            limb(m, x[i], 0.56f, z - 0.30f, x[i], 0.58f, z + 0.10f, r * 0.9f);
        }
        // Thumb.
        limb(m, -0.50f, 0.26f, 0.95f, -0.62f, 0.34f, 0.42f, 0.17f);
        limb(m, -0.62f, 0.34f, 0.42f, -0.44f, 0.38f, 0.02f, 0.15f);
    });

    private static void limb(Mesh m, float x0, float y0, float z0, float x1, float y1, float z1, float r) {
        m.capsule(x0, y0, z0, x1, y1, z1, r, 14, SKIN);
        m.sphere(x0, y0, z0, r, 12, SKIN);
        m.sphere(x1, y1, z1, r, 12, SKIN);
    }

    private static final Vector3f sway = new Vector3f();
    private static float lastYaw, lastPitch;

    private Hands() {}

    static void render(MatrixStack ms, Vec3d cam) {
        VrMode m = VrMode.get();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (m == null || m.pointers.is(VrMode.Pointers.OFF) || !mc.options.getPerspective().isFirstPerson()) {
            return;
        }
        boolean hands = m.pointers.is(VrMode.Pointers.HANDS);
        Windows.Ray view = Windows.ray();
        if (view == null) {
            return;
        }
        Vec3d target = Windows.target();
        boolean real = Headset.active();
        if (!real) {
            swing(mc.player.getYaw(), mc.player.getPitch());
        }
        for (int side = 1; side >= -1; side -= 2) {
            Vec3d at;
            Quaternionf turn;
            if (real) {
                Windows.Ray h = Headset.hand(side > 0);
                if (h == null) {
                    continue;
                }
                at = h.from();
                turn = h.turn();
            } else {
                Vector3f o = new Vector3f(side * 0.36f, -0.30f, -0.56f).add(sway).rotate(view.turn());
                at = cam.add(o.x, o.y, o.z);
                Vec3d to = side > 0 && target != null ? target : side > 0 ? view.from().add(view.dir().multiply(3))
                        : at.add(rotated(view.turn(), -side * 0.12f, 0.02f, -1));
                turn = towards(at, to);
            }
            float press = side > 0 ? Windows.pressing() : 0;
            ms.push();
            ms.translate(at.x - cam.x, at.y - cam.y, at.z - cam.z);
            ms.multiply(turn);
            ms.translate(0, 0, 0.012f * press);
            float s = 1 / 16f * (hands ? 0.95f : 0.9f);
            ms.scale(-s * side, -s, s);
            draw(hands ? HAND : CONTROLLER, ms);
            ms.pop();
            FxBuffers.flush();
            if (side > 0) {
                Vec3d tip = at.add(rotated(turn, 0, hands ? 0.004f : 0, hands ? -0.07f : -0.095f));
                beam(ms, cam, tip, target, press);
            }
        }
    }

    private static void draw(BakedMesh mesh, MatrixStack ms) {
        mesh.draw(new Mesh(ms.peek(), FxBuffers.provider().getBuffer(FxLayers.solid()), 1f));
    }

    private static Vec3d rotated(Quaternionf q, float x, float y, float z) {
        Vector3f v = new Vector3f(x, y, z).rotate(q);
        return new Vec3d(v.x, v.y, v.z);
    }

    private static Quaternionf towards(Vec3d from, Vec3d to) {
        Vec3d d = to.subtract(from);
        float yaw = (float) Math.atan2(-d.x, d.z), pitch = (float) -Math.atan2(d.y, Math.hypot(d.x, d.z));
        return new Quaternionf().rotationYXZ((float) Math.PI - yaw, -pitch, 0);
    }

    /** The hands follow a turn of the head a moment later. */
    private static void swing(float yaw, float pitch) {
        float dt = Math.min(0.1f, Anim.delta());
        float dy = net.minecraft.util.math.MathHelper.wrapDegrees(yaw - lastYaw), dp = pitch - lastPitch;
        lastYaw = yaw;
        lastPitch = pitch;
        if (Math.abs(dy) > 40) {
            dy = 0;
        }
        float k = (float) Math.exp(-dt * 9);
        sway.x = Math.max(-0.05f, Math.min(0.05f, (sway.x - dy * 0.0012f) * k));
        sway.y = Math.max(-0.05f, Math.min(0.05f, (sway.y + dp * 0.0012f) * k));
    }

    /** A thin beam that fades towards its end; short when it points at nothing. */
    private static void beam(MatrixStack ms, Vec3d cam, Vec3d tip, @Nullable Vec3d target, float press) {
        Vec3d end = target != null ? target : tip.add(Windows.ray().from().add(Windows.ray().dir().multiply(3)).subtract(tip).normalize().multiply(0.6));
        Vec3d d = end.subtract(tip);
        double len = d.length();
        if (len < 0.05 || len > 60) {
            return;
        }
        Vec3d dir = d.multiply(1 / len);
        Vec3d side = dir.crossProduct(tip.add(end).multiply(0.5).subtract(cam)).normalize();
        // Units of the shape: small enough for a soft edge, large enough for the length.
        float unit = (float) Math.max(0.001, len / 3800);
        float half = (float) len / 2 / unit, w = 0.0016f / unit * (1 + 0.6f * press), soft = 0.004f / unit;
        float ew = w + soft;
        int from = 0xE6FFFFFF, to = target != null ? 0x59FFFFFF : 0x00FFFFFF;
        VertexConsumer vc = FxBuffers.provider().getBuffer(SpatialLayers.SHAPES);
        Matrix4f m = ms.peek().getPositionMatrix();
        float[][] c = {{-1, -1}, {-1, 1}, {1, 1}, {1, -1}};
        for (float[] q : c) {
            Vec3d p = (q[0] < 0 ? tip : end).add(side.multiply(q[1] * ew * unit)).subtract(cam);
            vc.vertex(m, (float) p.x, (float) p.y, (float) p.z).color(q[0] < 0 ? from : to).texture(q[0] * half, q[1] * ew)
                    .overlay((int) (half * 8), Math.max(1, Math.round(w * 8))).light(0, 0).normal(Math.min(1, soft / 64f), 15f / 127f, 0);
        }
        FxBuffers.flush();
    }
}
