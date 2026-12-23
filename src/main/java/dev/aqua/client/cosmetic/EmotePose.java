package dev.aqua.client.cosmetic;

import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;

/** Poses the player model for an emote. Armour, sleeves, capes and held items follow, as they use the same model. */
public final class EmotePose {
    private static final float PI = (float) Math.PI;

    private EmotePose() {}

    /** Moves {@code m} towards the emote's pose at {@code t} seconds by {@code w} (0..1). */
    public static void apply(BipedEntityModel<?> m, Emotes.Emote e, float t, float w) {
        if (w <= 0f) {
            return;
        }
        ModelPart ra = m.rightArm, la = m.leftArm, rl = m.rightLeg, ll = m.leftLeg, head = m.head, body = m.body;
        switch (e) {
            case WAVE -> {
                float s = sin(t * 9f);
                turn(ra, w, -2.75f, 0f, -0.30f + s * 0.34f);
                turn(la, w, 0.05f, 0f, -0.08f);
                head.roll = mix(head.roll, 0.07f + s * 0.05f, w);
                lean(m, w, 0f, 0.03f);
            }
            case CHEER -> {
                float s = sin(t * 11f), up = Math.abs(sin(t * 5.5f));
                turn(ra, w, -2.85f + s * 0.16f, 0f, -0.38f - up * 0.12f);
                turn(la, w, -2.85f - s * 0.16f, 0f, 0.38f + up * 0.12f);
                head.pitch = mix(head.pitch, -0.32f, w);
                hop(m, w, up * 2.4f);
                rl.pitch = mix(rl.pitch, up * 0.22f, w);
                ll.pitch = mix(ll.pitch, up * 0.10f, w);
            }
            case DANCE -> {
                float b = t * 7.5f, s = sin(b), c = (float) Math.cos(b);
                turn(ra, w, -0.75f + s * 0.95f, -0.25f, 0.18f + c * 0.18f);
                turn(la, w, -0.75f - s * 0.95f, 0.25f, -0.18f + c * 0.18f);
                rl.pitch = mix(rl.pitch, Math.max(0f, s) * -0.62f, w);
                ll.pitch = mix(ll.pitch, Math.max(0f, -s) * -0.62f, w);
                head.roll = mix(head.roll, c * 0.15f, w);
                twist(m, w, s * 0.24f);
                hop(m, w, Math.abs(c) * 0.9f);
                sway(m, w, s * 0.9f);
            }
            case CLAP -> {
                // Quick to close, slower to open, like real hands.
                float s = 1f - Math.abs(sin(t * 7f));
                s = 1f - s * s;
                turn(ra, w, -1.32f, -0.22f - (1f - s) * 0.42f, 0f);
                turn(la, w, -1.32f, 0.22f + (1f - s) * 0.42f, 0f);
                head.pitch = mix(head.pitch, 0.10f + (1f - s) * 0.05f, w);
            }
            case BOW -> {
                float d = smooth(t / 0.55f) * (1f - smooth((t - 1.55f) / 0.6f));
                bend(m, w, 0.95f * d);
                head.pitch = mix(head.pitch, 0.85f * d, w);
                turn(ra, w, -0.55f * d, -0.55f * d, 0f);
                turn(la, w, 0.75f * d, 0f, -0.18f * d);
            }
            case POINT -> {
                float out = smooth(t / 0.25f);
                turn(ra, w, (-1.57f + head.pitch) * out, head.yaw, 0f);
                turn(la, w, 0.1f, 0f, -0.12f);
                twist(m, w, 0.12f);
            }
            case SALUTE -> {
                // Up in a snap, held still, down in a snap.
                float d = smooth(t / 0.22f) * (1f - smooth((t - 1.8f) / 0.25f));
                turn(ra, w, -2.18f * d, -0.62f * d, -0.42f * d);
                turn(la, w, 0f, 0f, -0.02f);
                head.pitch = mix(head.pitch, -0.05f, w);
            }
            case DAB -> {
                float d = smooth(t / 0.18f);
                turn(ra, w, -1.95f * d, -0.95f * d, 0f);
                turn(la, w, -1.75f * d, -0.75f * d, -0.28f * d);
                head.pitch = mix(head.pitch, 0.62f * d, w);
                head.yaw = mix(head.yaw, 0.55f * d, w);
                twist(m, w, 0.18f * d);
                bend(m, w, 0.14f * d);
            }
            case FLOSS -> {
                float b = t * 8.2f, s = sin(b);
                // Both arms swing across while the hips go the other way; every other swing passes behind the back.
                float front = sin(b * 0.5f + PI / 4f) > 0f ? -0.34f : 0.34f;
                turn(ra, w, front, 0f, 0.05f + s * 0.72f);
                turn(la, w, front, 0f, -0.05f + s * 0.72f);
                rl.roll = mix(rl.roll, -0.05f + s * 0.13f, w);
                ll.roll = mix(ll.roll, 0.05f + s * 0.13f, w);
                sway(m, w, -s * 1.5f);
                head.roll = mix(head.roll, 0f, w);
            }
            case SPIN -> {
                float k = smooth(t / 2.0f);
                float open = sin(Math.min(1f, t / 2.0f) * PI);
                m.getRootPart().yaw += k * PI * 4f * (w > 0.999f || k > 0.5f ? 1f : w);
                turn(ra, w, -0.15f, 0f, 1.45f * open);
                turn(la, w, -0.15f, 0f, -1.45f * open);
                rl.pitch = mix(rl.pitch, -0.55f * open, w);
                ll.pitch = mix(ll.pitch, 0f, w);
                hop(m, w, open * 1.6f);
            }
            case FACEPALM -> {
                float d = smooth(t / 0.4f);
                float shake = sin(t * 5f) * 0.10f * smooth((t - 0.7f) / 0.4f);
                turn(ra, w, -2.15f * d, -0.62f * d, 0f);
                turn(la, w, 0.05f, 0f, -0.05f);
                head.pitch = mix(head.pitch, 0.50f * d, w);
                head.yaw = mix(head.yaw, shake, w);
                bend(m, w, 0.10f * d);
            }
            case SIT -> {
                float d = smooth(t / 0.45f);
                float breathe = sin(t * 1.6f);
                turn(rl, w, -1.42f * d, 0.30f * d, 0f);
                turn(ll, w, -1.42f * d, -0.30f * d, 0f);
                turn(ra, w, (0.42f + breathe * 0.015f) * d, 0f, 0.16f * d);
                turn(la, w, (0.42f + breathe * 0.015f) * d, 0f, -0.16f * d);
                hop(m, w, -9.6f * d);
            }
        }
    }

    private static void turn(ModelPart p, float w, float pitch, float yaw, float roll) {
        p.pitch = mix(p.pitch, pitch, w);
        p.yaw = mix(p.yaw, yaw, w);
        p.roll = mix(p.roll, roll, w);
    }

    /** Lifts (or lowers) the whole player by so many model pixels. */
    private static void hop(BipedEntityModel<?> m, float w, float px) {
        m.getRootPart().originY -= px * w;
    }

    /** Moves the hips sideways while the shoulders stay. */
    private static void sway(BipedEntityModel<?> m, float w, float px) {
        float a = px * w / 12f;
        m.body.roll += -a;
        m.rightLeg.originX += px * w;
        m.leftLeg.originX += px * w;
    }

    /** Turns the shoulders: the arms go round with the body. */
    private static void twist(BipedEntityModel<?> m, float w, float yaw) {
        float a = yaw * w;
        m.body.yaw += a;
        for (ModelPart arm : new ModelPart[]{m.rightArm, m.leftArm}) {
            float x = arm.originX, z = arm.originZ;
            arm.originX = x * (float) Math.cos(a) + z * sin(a);
            arm.originZ = z * (float) Math.cos(a) - x * sin(a);
            arm.yaw += a * 0.5f;
        }
    }

    /** Leans the upper body sideways a little. */
    private static void lean(BipedEntityModel<?> m, float w, float pitch, float roll) {
        m.body.roll += roll * w;
        m.body.pitch += pitch * w;
    }

    /** Bends forwards at the hips: the hips stay on the legs, head and shoulders come forward and down. */
    private static void bend(BipedEntityModel<?> m, float w, float angle) {
        float a = angle * w;
        float cos = (float) Math.cos(a), sin = sin(a);
        float dy = 12f * (1f - cos), dz = -12f * sin;
        m.body.pitch += a;
        m.body.originY += dy;
        m.body.originZ += dz;
        m.head.originY += dy;
        m.head.originZ += dz;
        for (ModelPart arm : new ModelPart[]{m.rightArm, m.leftArm}) {
            arm.originY += dy + 2f * (cos - 1f);
            arm.originZ += dz + 2f * sin;
        }
    }

    private static float sin(float v) {
        return (float) Math.sin(v);
    }

    private static float smooth(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }
}
