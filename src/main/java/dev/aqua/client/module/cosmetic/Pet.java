package dev.aqua.client.module.cosmetic;

import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.cosmetic.wear.PetModels;
import dev.aqua.client.cosmetic.wear.WearCanvas;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.Particles;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Pet: a small companion that follows you. Some walk, some hover. It looks at you, sits down when you stop,
 * falls asleep after a while, jumps when you get hurt and is happy when you crouch and look at it. It is a
 * picture on your screen only: it touches nothing in the world.
 */
public final class Pet extends Module implements WorldEffect {
    public enum Kind implements EnumSetting.Displayable {
        CUBE("Cube"), CRYSTAL("Crystal"), ORB("Orb"),
        FOX("Fox"), CAT("Cat"), DRAGON("Little dragon"), OWL("Owl"), JELLYFISH("Jellyfish"), DRONE("Drone"), AXOLOTL("Axolotl"), PENGUIN("Penguin"), SLIME("Jelly");
        final String l;

        Kind(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Kind> kind = add(new EnumSetting<>("kind", "Pet", Kind.CUBE));
    private final ColorSetting color = add(new ColorSetting("color", "Colour", 0xFFFF5A5F, false, true)
            .describe("The body of made-up creatures; the collar or scarf of animals"));
    private final NumberSetting size = add(new NumberSetting("size", "Size", 1.0, 0.6, 2.0, 0.1).unit("x"));

    private Vec3d pos;
    private Vec3d vel = Vec3d.ZERO;
    private long last;
    private float time, step, speed, yaw, headYaw, headPitch, sit, sleep, happy, still, joy, appear;
    private Kind shown;

    public Pet() {
        super("pet", "Pet", "Twelve little companions that follow you, sit, sleep and like being petted.", Category.COSMETICS, false, "pet", "companion", "cube", "buddy",
                "fox", "cat", "dragon", "owl", "penguin", "axolotl");
    }

    /** Where the pet is (used by the in-game tests). */
    public Vec3d position() {
        return pos;
    }

    /** 0..1: sitting, sleeping and happy (used by the in-game tests). */
    public float[] mood() {
        return new float[]{sit, sleep, happy};
    }

    private static float toward(float a, float b, float rate, float dt) {
        return a + (b - a) * (1 - (float) Math.exp(-rate * dt));
    }

    /** The floor under a point, or NaN. */
    private double floor(double x, double y, double z) {
        HitResult h = mc.world.raycast(new RaycastContext(new Vec3d(x, y + 1.3, z), new Vec3d(x, y - 3.5, z), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        return h.getType() == HitResult.Type.BLOCK ? h.getPos().y : Double.NaN;
    }

    private void puff(int c) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i < 10; i++) {
            Particles.spawn(pos.x, pos.y + 0.25, pos.z, r.nextFloat(-1.2f, 1.2f), r.nextFloat(0.2f, 1.4f), r.nextFloat(-1.2f, 1.2f), 0.6f, 0.07f, i % 2 == 0 ? 0xFFFFFFFF : Colors.brighten(c, 0.3f), 1.2f, 3f);
        }
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        if (mc.player == null || mc.world == null) {
            return;
        }
        long now = System.nanoTime();
        float dt = last == 0 ? 0.016f : Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        time = (time + dt) % 3600f;
        PetModels.Kind k = PetModels.Kind.valueOf(kind.get().name());
        int c = color.color();
        if (shown != kind.get()) {
            shown = kind.get();
            appear = 0;
        }
        Vec3d p = mc.player.getLerpedPos(fx.tickDelta);
        move(p, k, c, dt);
        feel(k, dt);
        appear = Math.min(1, appear + dt * 3);
        if (mc.options.getPerspective().isFirstPerson() && pos.add(0, 0.25, 0).squaredDistanceTo(fx.cam) < 0.8) {
            return;
        }
        float pop = appear < 1 ? (float) (1 - Math.pow(1 - appear, 3) + 0.25 * Math.sin(appear * Math.PI)) : 1;
        float s = size.f() * pop / 16f;
        BlockPos at = BlockPos.ofFloored(pos.x, pos.y + 0.4, pos.z);
        float light = Mesh.lightFactor(net.minecraft.client.render.WorldRenderer.getLightmapCoordinates(mc.world, at), mc.world.getAmbientDarkness() / 11f);
        if (!k.flies || pos.y - p.y < 1) {
            shadow(fx, k);
        }
        fx.matrices.push();
        fx.matrices.translate(pos.x - fx.cam.x, pos.y - fx.cam.y, pos.z - fx.cam.z);
        fx.matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180 - yaw));
        fx.matrices.scale(-s, -s, s);
        PetModels.draw(WearCanvas.buffers(vcp, fx.matrices, light), k, c, new PetModels.Pose(time, step, speed, headYaw, headPitch, sit, sleep, happy));
        fx.matrices.pop();
        particles(k, c, dt);
    }

    private void shadow(Fx fx, PetModels.Kind k) {
        double y = floor(pos.x, pos.y, pos.z);
        if (!Double.isNaN(y) && pos.y - y < 1.6) {
            float a = 0.30f * (1 - (float) Math.max(0, pos.y - y) / 1.6f), r = 0.26f * size.f();
            var vc = fx.color;
            if (vc == null) {
                return;
            }
            for (int ring = 1; ring <= 3; ring++) {
                float q = r * ring / 3f * 1.25f;
                fx.ring(vc, pos.x, y + 0.012 + 0.001 * ring, pos.z, q, q, Colors.withAlpha(0xFF000000, a / 3f), 16);
            }
        }
    }

    private void move(Vec3d p, PetModels.Kind k, int c, float dt) {
        double a = Math.toRadians(mc.player.getBodyYaw());
        Vec3d back = new Vec3d(Math.sin(a), 0, -Math.cos(a)), side = new Vec3d(-Math.cos(a), 0, -Math.sin(a));
        if (k.flies) {
            // Beside your right shoulder, a little ahead so you can see it.
            Vec3d target = p.add(side.multiply(1.05)).add(back.multiply(0.35)).add(0, mc.player.getHeight() * 0.62 + 0.07 * Math.sin(time * 2.2) - 0.35 * sleep, 0);
            if (pos == null || pos.squaredDistanceTo(target) > 100) {
                pos = target;
                vel = Vec3d.ZERO;
                appear = 0;
            }
            // Steps small enough that the spring stays calm at low frame rates.
            int n = Math.max(1, (int) Math.ceil(dt / 0.012f));
            for (int i = 0; i < n; i++) {
                vel = vel.add(target.subtract(pos).multiply(30).subtract(vel.multiply(9)).multiply(dt / n));
                pos = pos.add(vel.multiply(dt / n));
            }
        } else {
            Vec3d heel = p.add(side.multiply(1.25)).add(back.multiply(0.55));
            if (pos == null) {
                pos = heel;
                vel = Vec3d.ZERO;
                appear = 0;
            }
            double gap = Math.hypot(p.x - pos.x, p.z - pos.z);
            if (gap > 14 || Math.abs(p.y - pos.y) > 6 && mc.player.isOnGround()) {
                // Lost you: it is suddenly there again, as pets are.
                if (mc.player.isOnGround()) {
                    pos = heel;
                    vel = Vec3d.ZERO;
                    appear = 0;
                    puff(c);
                }
            }
            double dx = heel.x - pos.x, dz = heel.z - pos.z, d = Math.hypot(dx, dz);
            // Starts late and stops early, so it does not mirror every step you take.
            double want = d < (speed > 0.1f ? 0.35 : 1.3) ? 0 : Math.min(9.5, 1.2 + d * 2.6);
            double vx = d > 1e-3 ? dx / d * want : 0, vz = d > 1e-3 ? dz / d * want : 0;
            double nx = toward((float) vel.x, (float) vx, 9, dt), nz = toward((float) vel.z, (float) vz, 9, dt);
            double g = floor(pos.x + nx * dt, pos.y, pos.z + nz * dt), vy = vel.y;
            if (!Double.isNaN(g) && g > pos.y + 0.3) {
                vy = Math.max(vy, 7.2); // hops up a step
            }
            vy -= 26 * dt;
            double ny = pos.y + vy * dt;
            if (Double.isNaN(g) && gap < 14) {
                ny = Math.max(ny, p.y - 3);
            } else if (ny <= g) {
                ny = g;
                vy = joy > 0.6f && sleep < 0.3f && happy > 0.5f ? 0 : 0;
            }
            vel = new Vec3d(nx, vy, nz);
            pos = new Vec3d(pos.x + nx * dt, ny, pos.z + nz * dt);
        }
    }

    private void feel(PetModels.Kind k, float dt) {
        double v = Math.hypot(vel.x, vel.z);
        speed = toward(speed, (float) Math.min(1, v / 4.2), 8, dt);
        step += dt * (float) Math.min(22, 4 + v * 3.6) * (speed > 0.03f ? 1 : 0);
        if (step > 628) {
            step -= (float) (Math.PI * 200);
        }
        boolean calm = v < 0.35 && Math.hypot(mc.player.getVelocity().x, mc.player.getVelocity().z) < 0.02;
        still = calm ? still + dt : 0;
        Vec3d eye = mc.player.getEyePos(), to = pos.add(0, 0.25, 0).subtract(eye);
        double dist = to.length();
        boolean watched = dist < 5 && to.multiply(1 / Math.max(0.01, dist)).dotProduct(mc.player.getRotationVec(1)) > 0.965;
        // Crouching and looking at it: that is petting.
        joy = watched && mc.player.isSneaking() ? 1 : Math.max(0, joy - dt * 0.6f);
        happy = toward(happy, joy > 0.4f ? 1 : 0, 6, dt);
        if (joy > 0.9f || mc.player.hurtTime > 0 || watched && sleep > 0.5f && mc.player.isSneaking()) {
            still = Math.min(still, 5); // wakes up
        }
        if (mc.player.hurtTime == mc.player.maxHurtTime && mc.player.maxHurtTime > 0 && vel.y <= 0.01) {
            vel = new Vec3d(vel.x, 4.5, vel.z); // a fright
        }
        sit = toward(sit, still > 3.5f ? 1 : 0, 5, dt);
        sleep = toward(sleep, still > 25 ? 1 : 0, 2.5f, dt);
        // Turns where it goes; standing, it turns to you.
        float goal = v > 0.5 ? (float) Math.toDegrees(Math.atan2(-vel.x, vel.z)) : still < 3.5f || k.flies ? (float) Math.toDegrees(Math.atan2(to.x, -to.z)) : yaw;
        if (k.flies && v > 0.5 && v < 2.5) {
            goal = mc.player.getBodyYaw();
        }
        yaw += MathHelper.wrapDegrees(goal - yaw) * (1 - (float) Math.exp(-7 * dt));
        yaw = MathHelper.wrapDegrees(yaw);
        float lookYaw = v > 1.5 || sleep > 0.4f ? 0 : MathHelper.clamp(MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(to.x, -to.z)) - yaw), -75, 75);
        float lookPitch = v > 1.5 || sleep > 0.4f ? 0 : MathHelper.clamp((float) Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z))), -40, 25);
        // Now and then something else is interesting.
        if (joy < 0.1f && Math.sin(time * 0.37) > 0.6) {
            lookYaw = 45 * (float) Math.sin(time * 0.9);
            lookPitch = -5;
        }
        headYaw = toward(headYaw, lookYaw, 6, dt);
        headPitch = toward(headPitch, lookPitch, 6, dt);
    }

    private void particles(PetModels.Kind k, int c, float dt) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double top = pos.y + k.tall / 16.0 * size.f();
        if (happy > 0.5f && r.nextFloat() < dt * 5) {
            Particles.spawn(pos.x + r.nextDouble(-0.25, 0.25), top, pos.z + r.nextDouble(-0.25, 0.25), 0, 0.5f, 0, 1.1f, 0.055f, 0xFFFF7FA6, -0.1f, 1f);
        }
        if (sleep > 0.8f && r.nextFloat() < dt * 1.2f) {
            Particles.spawn(pos.x, top - 0.1, pos.z, 0.12f, 0.28f, 0, 1.8f, 0.045f, 0xFFBFD8FF, 0f, 0.6f);
        }
        boolean magic = k == PetModels.Kind.CUBE || k == PetModels.Kind.CRYSTAL || k == PetModels.Kind.ORB || k == PetModels.Kind.JELLYFISH;
        if (magic && speed > 0.15f && r.nextFloat() < dt * 26) {
            Particles.spawn(pos.x + r.nextDouble(-0.12, 0.12), pos.y + r.nextDouble(0.1, 0.45), pos.z + r.nextDouble(-0.12, 0.12), 0, -0.1f, 0, 0.8f, 0.045f,
                    r.nextBoolean() ? 0xFFFFFFFF : Colors.brighten(c, 0.3f), -0.3f, 2f);
        }
    }

    @Override
    protected void onDisable() {
        pos = null;
        last = 0;
        appear = 0;
    }
}
