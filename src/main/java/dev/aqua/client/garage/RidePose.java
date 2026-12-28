package dev.aqua.client.garage;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityPose;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/** How your own player model sits, seen from outside. */
public final class RidePose {
    private RidePose() {}

    @Nullable
    private static Garage of(PlayerEntityRenderState s) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Garage g = Garage.get();
        return g != null && Garage.riding() && mc.player != null && s.id == mc.player.getId() && mc.currentScreen == null | mc.world != null && g.modelReady() ? g : null;
    }

    private static float t() {
        return MinecraftClient.getInstance().getRenderTickCounter().getTickProgress(false);
    }

    /** How far the upper body leans forward. */
    private static float bent(Garage g) {
        return switch (g.ride().kind) {
            case BIKE -> 0.62f;
            case QUAD -> 0.12f;
            case CYCLE -> 0.16f;
            default -> 0;
        };
    }

    /** Faces ahead with the ride; the head still looks where you look. */
    public static void state(PlayerEntityRenderState s) {
        Garage g = of(s);
        if (g == null || g.sitting(t()) < 0.02f) {
            return;
        }
        float look = s.bodyYaw + s.relativeHeadYaw, body = MathHelper.lerpAngleDegrees(g.sitting(t()), s.bodyYaw, g.headingAt(t()));
        s.bodyYaw = body;
        s.relativeHeadYaw = MathHelper.clamp(MathHelper.wrapDegrees(look - body), -80, 80);
        s.limbSwingAmplitude = 0;
        s.isInSneakingPose = false;
        s.pose = EntityPose.STANDING;
        s.leftHandItemState.clear();
        s.rightHandItemState.clear();
    }

    @Nullable
    public static Vec3d shift(PlayerEntityRenderState s) {
        Garage g = of(s);
        return g == null ? null : g.playerShift(t(), bent(g) * g.sitting(t()));
    }

    /** Leans the model with a bike, around the ground below it. */
    public static void lean(PlayerEntityRenderState s, MatrixStack ms) {
        Garage g = of(s);
        if (g != null && Math.abs(g.leanAt(t())) > 0.001f) {
            float hip = 12 * SkinLimbs.PX;
            ms.translate(0, hip, 0);
            ms.multiply(new Quaternionf().rotateZ(g.leanAt(t()) * g.sitting(t())));
            ms.translate(0, -hip, 0);
        }
    }

    public static void pose(BipedEntityModel<?> m, PlayerEntityRenderState s) {
        Garage g = of(s);
        if (g == null) {
            return;
        }
        float k = g.sitting(t()), turn = g.steerAt(t()), b = bent(g);
        if (k < 0.02f) {
            return;
        }
        float legs, out, arms, in;
        switch (g.ride().kind) {
            case BIKE -> {
                legs = -0.95f;
                out = 0.42f;
                arms = -0.62f;
                in = 0.02f;
            }
            case QUAD -> {
                legs = -1.02f;
                out = 0.50f;
                arms = -1.02f;
                in = -0.06f;
            }
            case CYCLE -> {
                legs = -0.60f;
                out = 0.05f;
                arms = -0.78f;
                in = 0;
            }
            default -> {
                legs = -1.36f;
                out = 0.10f;
                arms = -1.36f;
                in = 0.18f;
            }
        }
        m.body.pitch = mix(m.body.pitch, b, k);
        float hz = 12 * (float) Math.sin(b), hy = 12 * (float) Math.cos(b);
        for (int i = 0; i < 2; i++) {
            float sgn = i == 0 ? 1 : -1;
            var leg = i == 0 ? m.leftLeg : m.rightLeg;
            var arm = i == 0 ? m.leftArm : m.rightArm;
            float swing = g.ride().kind == Ride.Kind.CYCLE ? 0.34f * (float) Math.sin(g.pedals(t()) + i * Math.PI) : 0;
            leg.pitch = mix(leg.pitch, legs + swing, k);
            leg.yaw = mix(leg.yaw, -sgn * out, k);
            leg.roll = mix(leg.roll, 0, k);
            leg.originZ = mix(leg.originZ, hz, k);
            leg.originY = mix(leg.originY, hy, k);
            arm.pitch = mix(arm.pitch, arms - sgn * turn * 0.35f, k);
            arm.yaw = mix(arm.yaw, sgn * in, k);
            arm.roll = mix(arm.roll, 0, k);
        }
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
