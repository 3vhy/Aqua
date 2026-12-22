package dev.aqua.client.gui.home;

import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.render.entity.model.BipedEntityModel;

/** Extra posing for the title screen's character (see WalkPoseMixin): each part is a weight from 0 to 1. */
public final class WalkPose {
    public static final RenderStateDataKey<WalkPose> KEY = RenderStateDataKey.create(() -> "aqua:walk_pose");

    public float wave;
    public float sit;
    public float air;
    /** Seconds, for the parts that swing. */
    public float t;

    public void apply(BipedEntityModel<?> m) {
        if (sit > 0f) {
            m.rightLeg.pitch = lerp(m.rightLeg.pitch, -1.45f, sit);
            m.rightLeg.yaw = lerp(m.rightLeg.yaw, 0.22f, sit);
            m.leftLeg.pitch = lerp(m.leftLeg.pitch, -1.40f + (float) Math.sin(t * 2.2f) * 0.10f, sit);
            m.leftLeg.yaw = lerp(m.leftLeg.yaw, -0.22f, sit);
            m.rightArm.pitch = lerp(m.rightArm.pitch, -0.55f, sit);
            m.leftArm.pitch = lerp(m.leftArm.pitch, -0.55f, sit);
        }
        if (air > 0f) {
            m.rightArm.pitch = lerp(m.rightArm.pitch, -2.75f, air);
            m.leftArm.pitch = lerp(m.leftArm.pitch, -2.75f, air);
            m.rightArm.roll = lerp(m.rightArm.roll, -0.32f, air);
            m.leftArm.roll = lerp(m.leftArm.roll, 0.32f, air);
            m.rightLeg.pitch = lerp(m.rightLeg.pitch, 0.35f, air);
            m.leftLeg.pitch = lerp(m.leftLeg.pitch, -0.25f, air);
        }
        if (wave > 0f) {
            m.rightArm.pitch = lerp(m.rightArm.pitch, -2.75f, wave);
            m.rightArm.yaw = lerp(m.rightArm.yaw, 0f, wave);
            m.rightArm.roll = lerp(m.rightArm.roll, -0.32f + (float) Math.sin(t * 9f) * 0.34f, wave);
            m.head.roll = lerp(m.head.roll, (float) Math.sin(t * 4.5f) * 0.08f, wave);
        }
    }

    private static float lerp(float a, float b, float w) {
        return a + (b - a) * w;
    }
}
