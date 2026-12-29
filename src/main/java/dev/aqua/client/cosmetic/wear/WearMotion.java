package dev.aqua.client.cosmetic.wear;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * How your own player is moving, smoothed for cosmetics: wings beat, cloth swings and pets react from the
 * same numbers. Advanced by real time, once per frame however often it is asked for.
 */
public final class WearMotion {
    private static final WearMotion ME = new WearMotion();

    /** Speeds in blocks per second, in the direction the body faces: forward, up, to the right. */
    public float forward, up, right;
    /** Degrees per second the body turns. */
    public float turn;
    public boolean ground = true, gliding, swimming, sneaking, sprinting, flying;
    /** 0..1 blends. */
    private float glide, fall, sprint, swim, effort;
    private float fold = 0.62f, open = 24, raise, flex, beat, time;
    /** The same speeds as measured at the last tick; the public ones glide towards them every frame. */
    private float toForward, toUp, toRight, toTurn, step;
    private float lastYaw;
    private long last;
    private int age;
    private double x, y, z;

    private WearMotion() {}

    public static WearMotion me() {
        ME.advance();
        return ME;
    }

    /** Seconds, for idle movement. */
    public float time() {
        return time;
    }

    private static float toward(float from, float to, float rate, float dt) {
        return from + (to - from) * (1 - (float) Math.exp(-rate * dt));
    }

    private void advance() {
        long now = System.nanoTime();
        float dt = last == 0 ? 0 : (now - last) / 1e9f;
        if (last != 0 && dt < 0.002f) {
            return;
        }
        last = now;
        dt = Math.min(dt, 0.1f);
        time = (time + dt) % 3600f;
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p == null) {
            return;
        }
        if (p.age != age) {
            // Once per tick: measured movement, so it also works for knockback, minecarts and pistons.
            int ticks = MathHelper.clamp(p.age - age, 1, 20);
            age = p.age;
            Vec3d at = p.getEntityPos();
            double dx = (at.x - x) * 20 / ticks, dy = (at.y - y) * 20 / ticks, dz = (at.z - z) * 20 / ticks;
            x = at.x;
            y = at.y;
            z = at.z;
            if (dx * dx + dy * dy + dz * dz > 120 * 120) {
                dx = dy = dz = 0; // a teleport
            }
            double yaw = Math.toRadians(p.bodyYaw);
            float f = (float) (-Math.sin(yaw) * dx + Math.cos(yaw) * dz), r = (float) (-Math.cos(yaw) * dx - Math.sin(yaw) * dz);
            toForward += (f - toForward) * 0.5f;
            toRight += (r - toRight) * 0.5f;
            toUp += ((float) dy - toUp) * 0.6f;
            toTurn += (MathHelper.wrapDegrees(p.bodyYaw - lastYaw) * 20 / ticks - toTurn) * 0.4f;
            lastYaw = p.bodyYaw;
            ground = p.isOnGround();
            gliding = p.isGliding();
            swimming = p.isSwimming();
            sneaking = p.isInSneakingPose();
            sprinting = p.isSprinting();
            flying = p.getAbilities().flying;
        }
        forward = toward(forward, toForward, 22, dt);
        right = toward(right, toRight, 22, dt);
        up = toward(up, toUp, 22, dt);
        turn = toward(turn, toTurn, 22, dt);
        step = toward(step, ground ? MathHelper.clamp(Math.abs(toForward) / 5f, 0, 1) : 0, 14, dt);
        glide = toward(glide, gliding ? 1 : 0, 6, dt);
        swim = toward(swim, swimming ? 1 : 0, 6, dt);
        sprint = toward(sprint, sprinting && !swimming && !gliding ? 1 : 0, 5, dt);
        fall = toward(fall, !ground && !gliding && !swimming && !flying && up < -3 ? Math.min(1, -up / 14f) : 0, 7, dt);
        float hover = !ground && !gliding && !swimming && (flying || up > 1) ? 1 : 0;
        float rising = gliding ? MathHelper.clamp(up / 6f, 0, 1) : 0;
        effort = toward(effort, Math.max(hover * (0.55f + 0.45f * MathHelper.clamp(up / 6f, 0, 1)), Math.max(rising, Math.max(fall * 0.5f, sprint * 0.35f))), 5, dt);
        // Beats: slow breathing at rest, strong strokes in the air.
        beat += dt * (1.1f + 1.2f * sprint + 6.5f * hover + 1.4f * glide + 5.5f * rising);
        if (beat > Math.PI * 2000) {
            beat -= (float) Math.PI * 2000;
        }
    }

    /** The pose of a pair of wings. */
    public WingPose wings(WingModels.Design d, float speed) {
        boolean insect = d == WingModels.Design.BUTTERFLY || d == WingModels.Design.FAIRY || d == WingModels.Design.STAINED_GLASS;
        float walk = step;
        float air = Math.max(effort > 0.36f ? (effort - 0.35f) / 0.65f : 0, fall);
        float b = beat * speed;
        // A wing beats down fast and comes up slowly.
        float stroke = (float) Math.sin(b + 0.35 * Math.sin(b)), follow = (float) Math.sin(b - 0.9 + 0.35 * Math.sin(b - 0.9));
        float f = 0.62f - 0.10f * stroke * 0.35f;
        f = MathHelper.lerp(sprint, f, 0.72f);
        f = MathHelper.lerp(Math.min(1, air), f, 0.10f + 0.10f * Math.max(0, stroke));
        f = MathHelper.lerp(fall, f, 0.0f);
        f = MathHelper.lerp(swim, f, 0.92f);
        f = MathHelper.lerp(glide, f, 0.03f);
        float o = 24 + 5 * stroke + 5 * walk * (float) Math.sin(b * 2);
        o = MathHelper.lerp(sprint, o, 34 + 5 * stroke);
        o = MathHelper.lerp(Math.min(1, air), o, 20 + 26 * stroke);
        o = MathHelper.lerp(fall, o, 30 + 4 * (float) Math.sin(time * 17));
        o = MathHelper.lerp(swim, o, 12);
        o = MathHelper.lerp(glide, o, 4 + (6 + 22 * effort) * stroke);
        float r = 1.5f * follow;
        r = MathHelper.lerp(Math.min(1, air), r, 14 * stroke);
        r = MathHelper.lerp(fall, r, 26 + 2 * (float) Math.sin(time * 13));
        r = MathHelper.lerp(glide, r, 4 + 3 * follow);
        // Turning leans the wings a little: the bend trails the movement.
        float flexed = 0.10f * follow - MathHelper.clamp(forward / 40f, -0.3f, 0.3f);
        flexed = MathHelper.lerp(Math.min(1, air), flexed, -0.75f * (float) Math.cos(b + 0.35 * Math.sin(b)));
        flexed = MathHelper.lerp(fall, flexed, 0.8f);
        flexed = MathHelper.lerp(glide, flexed, 0.45f - 0.5f * effort * (float) Math.cos(b));
        if (insect) {
            // Insects open and close like a book and hum when they fly.
            float hum = effort > 0.36f ? (float) Math.sin(time * 34 * Math.max(0.2f, speed)) : 0;
            o = MathHelper.lerp(Math.min(1, air), 34 + 24 * (float) Math.sin(b * 1.25f), 32 + 26 * hum);
            o = MathHelper.lerp(glide, o, 8 + 5 * stroke);
            f = MathHelper.lerp(Math.max(glide, air), 0.45f, 0f);
            r = MathHelper.lerp(fall, 0, 12);
            flexed = 0.12f * follow + 0.25f * hum;
        }
        return new WingPose(MathHelper.clamp(f, 0, 1), o, r, flexed, time, MathHelper.clamp(Math.max(effort, glide * 0.35f), 0, 1));
    }

    // ------------------------------------------------------------------ for cloth and pets

    /** 0..1: how far the body is stretched out flat (gliding or swimming). */
    public float prone() {
        return Math.max(glide, swim);
    }
}
