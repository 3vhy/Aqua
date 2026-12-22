package dev.aqua.client.donut.money.fx;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxLayers;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The part of an effect that happens in the air in front of you. Every coin's path is worked out
 * once when the effect starts (fall, one bounce, rest), so a frame only places models: nothing is
 * simulated, nothing is an entity, and the number of pieces is fixed and capped.
 */
final class ShowWorld {
    /** No effect ever uses more models than this. */
    private static final int MAX_PIECES = 130;

    private record Piece(BakedMesh mesh, float x, float y, float z, float vx, float vy, float vz, float g, float ground, float delay, float spins,
                         float ax, float az, float yaw, float scale, float hit, float bounce, float rest) {}

    private final MinecraftClient mc;
    private final Show show;
    private final Random rnd;
    /** Where the effect is centred: on the ground a few steps ahead. */
    private final Vec3d at;
    /** Unit vectors: ahead and to the right of the player when it started. */
    private final double fx, fz, rx, rz;
    private final float yaw;
    private final float height;
    private final float load;
    private final List<Piece> pieces = new ArrayList<>();

    ShowWorld(Show show, MinecraftClient mc, float amount) {
        this.show = show;
        this.mc = mc;
        rnd = new Random((long) (show.seed * 1e6));
        load = Math.max(0.15f, Math.min(1.5f, Aqua.ui().particleBudget() * amount));
        Vec3d eye = mc.gameRenderer.getCamera().getCameraPos();
        yaw = (float) Math.toRadians(mc.gameRenderer.getCamera().getYaw());
        fx = -Math.sin(yaw);
        fz = Math.cos(yaw);
        rx = -fz;
        rz = fx;
        double want = show.tier == Tier.COIN ? 2.6 : show.tier == Tier.MYTHIC ? 8.5 : 5.5;
        Vec3d to = eye.add(fx * want, 0, fz * want);
        HitResult wall = cast(eye, to);
        double d = wall.getType() == HitResult.Type.MISS ? want : Math.max(1.4, Math.sqrt(wall.getPos().squaredDistanceTo(eye)) - 0.7);
        double x = eye.x + fx * d, z = eye.z + fz * d;
        double ground = ground(x, eye.y, z, eye.y - 1.62);
        at = new Vec3d(x, ground, z);
        HitResult roof = cast(new Vec3d(x, eye.y, z), new Vec3d(x, eye.y + 9, z));
        height = (float) ((roof.getType() == HitResult.Type.MISS ? eye.y + 8 : roof.getPos().y - 0.4) - ground);
        build();
    }

    private HitResult cast(Vec3d a, Vec3d b) {
        return mc.world.raycast(new RaycastContext(a, b, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
    }

    /** The floor under a point, or {@code fallback} if there is none within reach. */
    private double ground(double x, double y, double z, double fallback) {
        HitResult h = cast(new Vec3d(x, y, z), new Vec3d(x, y - 14, z));
        return h.getType() == HitResult.Type.MISS ? fallback : h.getPos().y;
    }

    private float r(float a, float b) {
        return a + rnd.nextFloat() * (b - a);
    }

    private int count(int n) {
        return Math.min(Math.round(n * load), MAX_PIECES - pieces.size());
    }

    /** A piece starting at (side, up, ahead) of the centre. */
    private void piece(BakedMesh mesh, float side, float up, float ahead, float vs, float vy, float va, float g, float delay, float scale, float thick) {
        float x = (float) (rx * side + fx * ahead), z = (float) (rz * side + fz * ahead);
        float vx = (float) (rx * vs + fx * va), vz = (float) (rz * vs + fz * va);
        // Where it lands decides which floor it lands on.
        float floor = 0;
        float t = land(up, vy, g, 0);
        double gx = at.x + x + vx * t, gz = at.z + z + vz * t;
        floor = (float) (ground(gx, at.y + Math.min(height, Math.max(up, 1.2f)), gz, at.y) - at.y) + thick * scale / 16f;
        float hit = land(up, vy, g, floor);
        float speed = Math.min(3.4f, Math.abs(vy - g * hit) * r(0.28f, 0.42f));
        float bounce = 2 * speed / g;
        float a = r(0, 6.28f);
        pieces.add(new Piece(mesh, x, up, z, vx, vy, vz, g, floor, delay, Math.round(r(2, 5)) * 0.5f, (float) Math.cos(a), (float) Math.sin(a), r(0, 6.28f), scale,
                hit, bounce, hit + bounce));
    }

    private static float land(float y, float vy, float g, float floor) {
        return (vy + (float) Math.sqrt(Math.max(0.01f, vy * vy + 2 * g * (y - floor)))) / g;
    }

    private void build() {
        float top = Math.max(2.4f, height - 0.3f);
        switch (show.tier) {
            case COIN -> piece(MoneyMeshes.COPPER_COIN_FINE, 0, 1.0f, 0, 0, 4.4f, 0, 7.5f, 0.1f, 1.05f, 0.5f);
            case SILVER -> {
                for (int i = 0, n = count(40); i < n; i++) {
                    float a = r(0, 6.28f), v = r(0.5f, 2.1f);
                    piece(MoneyMeshes.SILVER_COIN, 0, 0.1f, 0, (float) Math.cos(a) * v, r(6.0f, 8.4f), (float) Math.sin(a) * v, 10.5f, 0.15f + i * 1.1f / n, r(0.42f, 0.62f), 0.7f);
                }
            }
            case GOLD -> {
                for (int i = 0, n = count(72); i < n; i++) {
                    piece(MoneyMeshes.GOLD_COIN, r(-5.5f, 5.5f), top + r(0, 0.4f), r(-3.2f, 5f), r(-0.4f, 0.4f), 0, r(-0.4f, 0.4f), 6.6f, 0.2f + 2.3f * i / n + r(0, 0.2f),
                            r(0.44f, 0.72f), 0.7f);
                }
                for (int i = 0, n = count(13); i < n; i++) {
                    piece(MoneyMeshes.BAR, r(-4.2f, 4.2f), top, r(-1.6f, 4.4f), 0, 0, 0, 7.2f, 0.35f + 2.1f * i / n, r(0.6f, 0.85f), 1.6f);
                }
            }
            case DIAMOND -> {
                for (int i = 0, n = count(46); i < n; i++) {
                    piece(MoneyMeshes.GEM, r(-5f, 5f), top + r(0, 0.4f), r(-2.6f, 5f), r(-0.3f, 0.3f), 0, r(-0.3f, 0.3f), 2.6f, 0.2f + 2.2f * i / n, r(0.42f, 0.95f), 2.4f);
                }
            }
            case NEBULA -> {
                for (int i = 0, n = count(22); i < n; i++) {
                    piece(MoneyMeshes.AMETHYST, r(-5f, 5f), top, r(-2f, 4.6f), 0, 0, 0, 2.2f, 1.2f + 3f * i / n, r(0.35f, 0.65f), 2.4f);
                }
            }
            case MYTHIC -> {
                for (int i = 0, n = count(62); i < n; i++) {
                    float a = r(0, 6.28f), v = r(1.0f, 4.6f);
                    piece(MoneyMeshes.GOLD_COIN, 0, 0.6f, 0, (float) Math.cos(a) * v, r(7.5f, 11.5f), (float) Math.sin(a) * v, 9.5f,
                            (i % 3 == 0 ? 0.55f : i % 3 == 1 ? 1.75f : 2.95f) + r(0, 0.5f), r(0.5f, 0.85f), 0.7f);
                }
                for (int i = 0, n = count(16); i < n; i++) {
                    piece(i % 2 == 0 ? MoneyMeshes.RUBY : MoneyMeshes.BAR, r(-6f, 6f), top, r(-3f, 5f), 0, 0, 0, 5.5f, 3f + 2.2f * i / n, r(0.6f, 0.9f), i % 2 == 0 ? 2.4f : 1.6f);
                }
            }
        }
    }

    // ------------------------------------------------------------------ drawing

    void render(Fx f, VertexConsumerProvider vcp, float t) {
        if (at.squaredDistanceTo(f.cam) > 64 * 64) {
            return;
        }
        float a = show.envelope();
        VertexConsumer solid = vcp.getBuffer(FxLayers.SOLID);
        float out = Show.smooth((show.tier.seconds - t) / 0.8f);
        MatrixStack ms = f.matrices;
        for (Piece p : pieces) {
            float q = t - p.delay;
            if (q <= 0) {
                continue;
            }
            float move = Math.min(q, p.hit), roll = Math.max(0, Math.min(q, p.rest) - p.hit);
            float y = q < p.hit ? p.y + p.vy * q - p.g * q * q / 2
                    : q < p.rest ? p.ground + p.g / 2 * p.bounce * roll - p.g * roll * roll / 2 : p.ground;
            float x = p.x + p.vx * (move + roll * 0.4f), z = p.z + p.vz * (move + roll * 0.4f);
            // The tumbling runs out exactly as it comes to rest, lying flat.
            float left = 1 - Math.min(1, q / p.rest);
            float s = p.scale * Math.min(1, q * 7) * out / 16f;
            if (s < 0.002f) {
                continue;
            }
            ms.push();
            ms.translate(at.x + x - f.cam.x, at.y + y - f.cam.y, at.z + z - f.cam.z);
            ms.multiply(new Quaternionf().rotateAxis(left * p.spins * 6.2832f, p.ax, 0, p.az).rotateY(p.yaw + left * 3));
            ms.scale(-s, -s, s);
            p.mesh.draw(new Mesh(ms.peek(), solid, 1f));
            ms.pop();
            if (q > p.hit && q < p.hit + 0.35f && load > 0.4f) {
                float k = (q - p.hit) / 0.35f;
                f.spark(at.x + x, at.y + y + 0.05, at.z + z, 0.10f + 0.10f * k, Colors.withAlpha(show.tier.light, 0.55f * (1 - k) * a));
            }
        }
        int c = show.tier.color, l = show.tier.light;
        switch (show.tier) {
            case COIN -> {
                wave(f, t - 1.35f, 1.0f, 1.3f, c, 0.5f * a);
                dust(f, t, 14, 1.2f, 1.6f, l, a);
            }
            case SILVER -> {
                wave(f, t - 0.12f, 1.5f, 4.5f, l, 0.55f * a);
                pillar(f, 0, 0, 0.5f, 4.2f * Show.smooth(t / 0.6f), c, 0.28f * a);
                dust(f, t, 26, 2.6f, 2.8f, l, a);
            }
            case GOLD -> {
                wave(f, t - 0.15f, 1.9f, 7f, c, 0.7f * a);
                pillar(f, 0, 1.2f, 1.9f, Math.max(4, height + 3), c, 0.22f * a);
                pillar(f, 0, 1.2f, 0.7f, Math.max(4, height + 3), l, 0.20f * a);
                dust(f, t, 60, 5f, 4.5f, l, a);
            }
            case DIAMOND -> {
                wave(f, t - 0.15f, 2.2f, 8f, l, 0.6f * a);
                wave(f, t - 1.0f, 2.4f, 8f, c, 0.45f * a);
                for (int i = -2; i <= 2; i++) {
                    float up = Show.smooth((t - 0.25f - Math.abs(i) * 0.22f) / 0.9f);
                    pillar(f, i * 2.3f, 3.2f - Math.abs(i) * 0.7f, 0.62f, (9f - Math.abs(i) * 1.6f) * up, i % 2 == 0 ? c : 0xFF9FB4FF, 0.36f * a);
                    pillar(f, i * 2.3f, 3.2f - Math.abs(i) * 0.7f, 0.18f, (9f - Math.abs(i) * 1.6f) * up, l, 0.5f * a);
                }
                dust(f, t, 80, 5.5f, 5.5f, l, a);
            }
            case NEBULA -> galaxy(f, solid, t, a, out);
            case MYTHIC -> mythic(f, solid, t, a, out);
        }
    }

    /** A soft ring running outwards over the ground. */
    private void wave(Fx f, float t, float len, float reach, int color, float a) {
        if (t <= 0 || t >= len) {
            return;
        }
        float k = t / len, r = reach * (1 - (1 - k) * (1 - k)), w = 0.35f + 0.5f * k;
        float s = a * Show.smooth(t / 0.18f) * (1 - k);
        band(f, 0.07f, Math.max(0, r - w * 1.8f), r, Colors.withAlpha(color, 0f), Colors.withAlpha(color, s));
        band(f, 0.07f, r, r + w * 0.4f, Colors.withAlpha(color, s), Colors.withAlpha(color, 0f));
    }

    private void band(Fx f, float y, float r0, float r1, int c0, int c1) {
        Matrix4f m = f.matrices.peek().getPositionMatrix();
        float ox = (float) (at.x - f.cam.x), oy = (float) (at.y - f.cam.y) + y, oz = (float) (at.z - f.cam.z);
        int n = 56;
        for (int i = 0; i < n; i++) {
            double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * (i + 1) / n;
            float x0 = (float) Math.cos(a0), z0 = (float) Math.sin(a0), x1 = (float) Math.cos(a1), z1 = (float) Math.sin(a1);
            f.glow.vertex(m, ox + x0 * r0, oy, oz + z0 * r0).color(c0);
            f.glow.vertex(m, ox + x0 * r1, oy, oz + z0 * r1).color(c1);
            f.glow.vertex(m, ox + x1 * r1, oy, oz + z1 * r1).color(c1);
            f.glow.vertex(m, ox + x1 * r0, oy, oz + z1 * r0).color(c0);
        }
    }

    /** An upright shaft of light: brightest along its core, fading out at the top. */
    private void pillar(Fx f, float side, float ahead, float width, float tall, int color, float a) {
        double x = at.x + rx * side + fx * ahead, z = at.z + rz * side + fz * ahead;
        shaft(f, x, at.y, z, width, tall, color, a);
    }

    static void shaft(Fx f, double x, double y, double z, float width, float tall, int color, float a) {
        if (tall < 0.05f || a < 0.004f) {
            return;
        }
        float px = (float) (x - f.cam.x), py = (float) (y - f.cam.y), pz = (float) (z - f.cam.z);
        float len = Math.max(0.001f, (float) Math.sqrt(px * px + pz * pz));
        float sx = -pz / len * width, sz = px / len * width;
        // Close up a shaft would fill the view: it thins out instead.
        a *= Math.min(1f, len / 2.2f);
        Matrix4f m = f.matrices.peek().getPositionMatrix();
        int core = Colors.withAlpha(color, a), none = Colors.withAlpha(color, 0f), mid = Colors.withAlpha(color, a * 0.55f);
        float h1 = tall * 0.45f;
        for (int s = -1; s <= 1; s += 2) {
            f.glow.vertex(m, px, py, pz).color(core);
            f.glow.vertex(m, px + sx * s, py, pz + sz * s).color(none);
            f.glow.vertex(m, px + sx * s, py + h1, pz + sz * s).color(none);
            f.glow.vertex(m, px, py + h1, pz).color(mid);
            f.glow.vertex(m, px, py + h1, pz).color(mid);
            f.glow.vertex(m, px + sx * s, py + h1, pz + sz * s).color(none);
            f.glow.vertex(m, px + sx * s, py + tall, pz + sz * s).color(none);
            f.glow.vertex(m, px, py + tall, pz).color(none);
        }
    }

    private static float hash(int i, int k) {
        double s = Math.sin(i * 127.1 + k * 311.7) * 43758.5453;
        return (float) (s - Math.floor(s));
    }

    /** Motes of light rising slowly around the centre. */
    private void dust(Fx f, float t, int n, float radius, float tall, int color, float a) {
        n = Math.round(n * Math.min(1f, load));
        for (int i = 0; i < n; i++) {
            float life = 1.6f + 1.8f * hash(i, 1), k = (t / life + hash(i, 2)) % 1f;
            float ang = hash(i, 3) * 6.28f + t * 0.25f, r = radius * (float) Math.sqrt(hash(i, 4));
            float s = (float) Math.sin(k * Math.PI);
            f.spark(at.x + Math.cos(ang) * r, at.y + 0.1 + k * tall * (0.4f + 0.6f * hash(i, 5)), at.z + Math.sin(ang) * r, 0.035f + 0.05f * hash(i, 6),
                    Colors.withAlpha(color, 0.8f * s * a));
        }
    }

    private void galaxy(Fx f, VertexConsumer solid, float t, float a, float out) {
        double cx = at.x + fx * 1.2, cy = at.y + Math.min(3.6f, height * 0.62f), cz = at.z + fz * 1.2;
        float open = Show.smooth(t / 2.2f) * out;
        // The disc leans towards the player, so its arms can be seen.
        Quaternionf tilt = new Quaternionf().rotateY(-yaw).rotateX(-0.62f).rotateZ(0.18f);
        org.joml.Vector3f v = new org.joml.Vector3f();
        int n = Math.round(620 * Math.min(1f, load));
        for (int i = 0; i < n; i++) {
            float q = (float) Math.sqrt(hash(i, 1)), r = 0.25f + 4.3f * q;
            float arm = (i % 3) * 2.0944f + r * 0.95f + (hash(i, 2) - 0.5f) * (0.35f + 0.9f * hash(i, 7) * hash(i, 7));
            float ang = arm - t * (1.5f / (0.7f + r * 0.55f));
            v.set((float) Math.cos(ang) * r * open, (hash(i, 3) - 0.5f) * 0.45f * (1.2f - q), (float) Math.sin(ang) * r * open).rotate(tilt);
            int col = q < 0.28f ? 0xFFFFE9D6 : hash(i, 4) < 0.45f ? 0xFFD48CFF : hash(i, 4) < 0.75f ? 0xFFFF86C8 : 0xFF7FB8FF;
            float tw = 0.7f + 0.3f * (float) Math.sin(t * (1 + hash(i, 5)) + i);
            f.spark(cx + v.x, cy + v.y, cz + v.z, (0.035f + 0.075f * hash(i, 6) * hash(i, 6)) * (q < 0.28f ? 1.4f : 1f), Colors.withAlpha(col, 0.85f * tw * a));
        }
        // Clouds of gas along the arms and a bright core.
        for (int i = 0; i < 42; i++) {
            float r = 0.6f + 3.4f * i / 42f, ang = (i % 3) * 2.0944f + r * 0.95f - t * (1.5f / (0.7f + r * 0.55f));
            v.set((float) Math.cos(ang) * r * open, 0, (float) Math.sin(ang) * r * open).rotate(tilt);
            f.spark(cx + v.x, cy + v.y, cz + v.z, 0.55f + 0.3f * hash(i, 9), Colors.withAlpha(i % 3 == 0 ? 0xFF8A3CFF : i % 3 == 1 ? 0xFFE0408F : 0xFF3F7BFF, 0.13f * a));
        }
        f.spark(cx, cy, cz, 0.95f * open + 0.05f, Colors.withAlpha(0xFFFFC9F0, 0.42f * a));
        f.spark(cx, cy, cz, 0.42f * open + 0.05f, Colors.withAlpha(0xFFFFF4E4, 0.75f * a));
        MatrixStack ms = f.matrices;
        for (int i = 0; i < MoneyMeshes.PLANETS.length; i++) {
            float r = 1.9f + i * 0.72f, ang = i * 2.4f + t * (1.05f - i * 0.13f), up = Show.smooth((t - 0.5f - i * 0.25f) / 0.9f) * out;
            if (up < 0.01f) {
                continue;
            }
            v.set((float) Math.cos(ang) * r * open, 0.1f * (float) Math.sin(ang * 2), (float) Math.sin(ang) * r * open).rotate(tilt);
            float s = up * new float[]{0.95f, 1.35f, 0.75f, 1.6f, 1.1f}[i] / 16f;
            ms.push();
            ms.translate(cx + v.x - f.cam.x, cy + v.y - f.cam.y, cz + v.z - f.cam.z);
            ms.multiply(new Quaternionf().rotateZ(0.35f).rotateY(t * 0.9f + i));
            ms.scale(-s, -s, s);
            MoneyMeshes.PLANETS[i].draw(new Mesh(ms.peek(), solid, 1f));
            ms.pop();
        }
        wave(f, t - 0.3f, 2.6f, 8f, 0xFFB06CFF, 0.5f * a);
        dust(f, t, 60, 6f, 5f, 0xFFE2C4FF, a);
    }

    private void mythic(Fx f, VertexConsumer solid, float t, float a, float out) {
        float[] beats = {0.55f, 1.75f, 2.95f};
        int[] cols = {0xFFFF8A3C, 0xFFFF3B6B, 0xFFB46BFF};
        for (int i = 0; i < 3; i++) {
            wave(f, t - beats[i], 2.2f, 11f + i * 2, cols[i], 0.75f * a);
            wave(f, t - beats[i] - 0.22f, 2.2f, 9f + i * 2, 0xFFFFE7B0, 0.4f * a);
        }
        // A colonnade of light that rises around the coin, one after another.
        for (int i = 0; i < 12; i++) {
            double ang = Math.PI * 2 * i / 12 + t * 0.12;
            float up = Show.smooth((t - 0.6f - i * 0.12f) / 1.1f), tall = 11f * up;
            double x = at.x + Math.cos(ang) * 5.2, z = at.z + Math.sin(ang) * 5.2;
            int c = i % 3 == 0 ? 0xFFFFB03C : i % 3 == 1 ? 0xFFFF4A6E : 0xFF9A5CFF;
            shaft(f, x, at.y, z, 0.55f, tall, c, 0.32f * a);
            shaft(f, x, at.y, z, 0.14f, tall, 0xFFFFF1CF, 0.42f * a);
        }
        shaft(f, at.x, at.y, at.z, 2.6f, 16f * Show.smooth((t - 0.4f) / 1.2f), 0xFFFFA63C, 0.26f * a);
        float rise = Show.smooth((t - 0.45f) / 2.4f);
        double cy = at.y - 1.6 + (Math.min(4.2f, height * 0.62f) + 1.6) * rise + 0.12 * Math.sin(t * 1.3);
        float s = (0.4f + 4.3f * rise) * out / 16f;
        if (rise > 0.005f && s > 0.002f) {
            MatrixStack ms = f.matrices;
            ms.push();
            ms.translate(at.x - f.cam.x, cy - f.cam.y, at.z - f.cam.z);
            ms.multiply(new Quaternionf().rotateY(-yaw + (float) Math.PI + t * 1.15f));
            ms.scale(-s, -s, s);
            Mesh m = new Mesh(ms.peek(), solid, 1f);
            MoneyMeshes.MYTHIC_COIN.draw(m.rotatedX(90, 0, 0));
            ms.pop();
            for (int i = 0; i < 2; i++) {
                float hs = s * (0.42f + i * 0.12f);
                ms.push();
                ms.translate(at.x - f.cam.x, cy - f.cam.y, at.z - f.cam.z);
                ms.multiply(new Quaternionf().rotateY(t * (i == 0 ? 0.6f : -0.45f)).rotateX(1.2f + i * 0.5f + 0.15f * (float) Math.sin(t)));
                ms.scale(-hs, -hs, hs);
                MoneyMeshes.HALO.draw(new Mesh(ms.peek(), solid, 1f));
                ms.pop();
            }
            f.spark(at.x, cy, at.z, 2.2f * rise, Colors.withAlpha(0xFFFF8A3C, 0.22f * a));
        }
        // Embers climbing in two spirals.
        int n = Math.round(150 * Math.min(1f, load));
        for (int i = 0; i < n; i++) {
            float k = (t * 0.22f + hash(i, 1)) % 1f, ang = k * 9f + (i % 2) * 3.14f + hash(i, 2) * 0.7f, r = 2.4f + 1.4f * hash(i, 3) + k * 1.2f;
            f.spark(at.x + Math.cos(ang) * r, at.y + k * 9, at.z + Math.sin(ang) * r, 0.05f + 0.07f * hash(i, 4),
                    Colors.withAlpha(hash(i, 5) < 0.5f ? 0xFFFFC46B : 0xFFFF6A5C, 0.85f * (float) Math.sin(k * Math.PI) * a));
        }
    }
}
