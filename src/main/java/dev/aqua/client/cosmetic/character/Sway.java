package dev.aqua.client.cosmetic.character;

import net.minecraft.client.render.entity.state.PlayerEntityRenderState;

import java.util.HashMap;
import java.util.Map;

/** Follows a player's movement with springs, per player: what a figure's loose parts swing by. */
public final class Sway {
    private static final Map<Integer, Sway> ALL = new HashMap<>();
    private static final float STIFF = 62f, DAMP = 8.5f;

    private double x, y, z;
    private float yaw;
    private float at = Float.NaN;
    private final float[] value = new float[4];
    private final float[] speed = new float[4];
    private final float[] goal = new float[4];
    /** Sneaking, gliding and sitting, blended: the game switches them within one frame. */
    private float sneak, glide, sit;

    public static Sway of(int id) {
        if (ALL.size() > 64) {
            ALL.clear();
        }
        return ALL.computeIfAbsent(id, k -> new Sway());
    }

    /** Moves the springs on to this frame and writes them into the pose. */
    public void step(PlayerEntityRenderState s, RigPose p) {
        // Time as the game counts it for this very frame. The player is placed by the same clock, so the speed
        // comes out even; measured by the computer's clock it jitters with every frame that is a little late.
        float dt = Float.isNaN(at) ? 1f : (s.age - at) / 20f;
        if (dt < 0 && dt > -0.25f) {
            dt = 0;
        }
        if (dt == 0) {
            // Drawn again in the same frame (a menu's preview, a shader's shadows): nothing moves on.
            write(p);
            return;
        }
        float turn = net.minecraft.util.math.MathHelper.wrapDegrees(s.bodyYaw - yaw);
        double dx = s.x - x, dy = s.y - y, dz = s.z - z;
        boolean jump = dt < 0 || dt > 0.5f || Math.abs(turn) > 60f || dx * dx + dy * dy + dz * dz > 16;
        float blend = jump ? 1f : 1f - (float) Math.exp(-14f * dt);
        sneak += (p.sneak - sneak) * blend;
        glide += (p.glide - glide) * blend;
        sit += (p.sit - sit) * blend;
        if (jump) {
            java.util.Arrays.fill(value, 0f);
            java.util.Arrays.fill(speed, 0f);
        } else {
            double a = Math.toRadians(s.bodyYaw);
            float fx = (float) -Math.sin(a), fz = (float) Math.cos(a);
            float ahead = (float) (dx * fx + dz * fz) / dt, side = (float) (dx * fz - dz * fx) / dt;
            float ease = Math.min(1f, dt * 14f);
            // Blocks per second scaled so that sprinting is about 1.
            goal[0] += (clamp(ahead / 5.6f, 1.5f) - goal[0]) * ease;
            goal[1] += (clamp(side / 5.6f, 1.2f) - goal[1]) * ease;
            goal[2] += (clamp((float) -dy / dt / 9f, 1.4f) - goal[2]) * ease;
            goal[3] += (clamp(turn / dt / 6f, 60f) - goal[3]) * ease;
            float left = Math.min(dt, 0.1f);
            while (left > 0) {
                float h = Math.min(left, 1f / 120f);
                for (int i = 0; i < 4; i++) {
                    speed[i] += ((goal[i] - value[i]) * STIFF - speed[i] * DAMP) * h;
                    value[i] += speed[i] * h;
                }
                left -= h;
            }
        }
        x = s.x;
        y = s.y;
        z = s.z;
        yaw = s.bodyYaw;
        at = s.age;
        write(p);
    }

    private void write(RigPose p) {
        p.dragBack = value[0];
        p.dragSide = value[1];
        p.dragUp = value[2];
        p.dragTurn = value[3];
        p.sneak = sneak;
        p.glide = glide;
        p.sit = sit;
    }

    private static float clamp(float v, float m) {
        return Math.max(-m, Math.min(m, v));
    }
}
