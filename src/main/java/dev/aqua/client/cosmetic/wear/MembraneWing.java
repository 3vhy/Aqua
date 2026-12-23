package dev.aqua.client.cosmetic.wear;

import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;
import org.joml.Vector3f;

/** Bat and dragon wings: an arm, long finger bones and skin stretched between them. Same space as {@link FeatherWing}. */
final class MembraneWing {
    private static final float RAD = (float) Math.PI / 180f;
    private final boolean dragon;
    private final int[] c;
    private final WingPose pose;
    private final float[][] joints = new float[3][];
    /** Every finger as a spline: {u, v, w, radius}. The last one is the line down the body. */
    private final float[][][] fingers;

    MembraneWing(boolean dragon, int[] colours, WingPose pose) {
        this.dragon = dragon;
        this.c = colours;
        this.pose = pose;
        float f = pose.fold();
        float k = dragon ? 1.12f : 1f;
        float a1 = mix(12, 26, f), a2 = mix(48, 80, f);
        joints[0] = new float[]{0, 0};
        joints[1] = new float[]{cos(a1) * 5.4f * k, sin(a1) * 5.4f * k};
        joints[2] = new float[]{joints[1][0] + cos(a2) * 6.6f * k, joints[1][1] + sin(a2) * 6.6f * k};
        float[] spread = dragon ? new float[]{16, -12, -38, -64, -90} : new float[]{8, -26, -58, -90};
        float[] folded = dragon ? new float[]{-68, -76, -83, -90, -97} : new float[]{-70, -79, -88, -97};
        float[] len = dragon ? new float[]{16, 17.5f, 16.5f, 14.5f, 12.5f} : new float[]{15.5f, 16.5f, 14.5f, 12};
        fingers = new float[len.length + 1][][];
        for (int i = 0; i < len.length; i++) {
            float sway = 1.6f * (float) Math.sin(pose.time() * 1.7f + i) * (0.4f + pose.power());
            float a = mix(spread[i], folded[i], f) + sway;
            float l = len[i] * k * (1 - 0.06f * f);
            float bow = (dragon ? 0.13f : 0.16f) * l * (1 - 0.6f * f) * (i == 0 ? 1.3f : 1f);
            float[][] p = new float[5][];
            for (int j = 0; j < 5; j++) {
                float t = j / 4f, arch = 4 * t * (1 - t) * bow;
                float u = joints[2][0] + cos(a) * l * t - sin(a) * arch, v = joints[2][1] + sin(a) * l * t + cos(a) * arch;
                p[j] = new float[]{u, v, bend(u, v) - 0.10f * i, (dragon ? 0.62f : 0.5f) * (1.05f - t)};
            }
            fingers[i] = p;
        }
        fingers[len.length] = new float[][]{{0, 0, 0.1f, 0.3f}, {0.1f, -2.6f, 0.2f, 0.3f}, {0.5f, -4.8f - 1.5f * k, 0.5f, 0.3f}};
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float cos(float deg) {
        return (float) Math.cos(deg * RAD);
    }

    private static float sin(float deg) {
        return (float) Math.sin(deg * RAD);
    }

    private float bend(float u, float v) {
        float r = Math.max(0, u) / 12f;
        return pose.flex() * r * r * 3.4f;
    }

    void skin(TexMesh m) {
        m.surface(false, 0.42f, 0.10f, 0.7f);
        int n = fingers.length - 1;
        for (int i = 0; i < n; i++) {
            float[][] a = fingers[i], b = fingers[i + 1];
            boolean last = i == n - 1;
            float scallop = last ? 0.16f : 0.24f, billow = (last ? 0.6f : 1.5f) * (1 - 0.75f * pose.fold());
            float ripple = (0.15f + 0.5f * pose.power());
            int k = i;
            Vector3f arm = new Vector3f();
            m.sheet(8, 9, 0, 0, 1, 1, (u, v) -> {
                float t = v * 0.85f + 0.15f * (float) Math.sin(u * Math.PI);
                int col = Colors.lerp(Colors.lerp(c[0], c[2], 0.35f), Colors.lerp(c[0], c[1], 0.9f), (float) Math.pow(t, 0.8));
                return Colors.darken(col, 0.05f * (k % 2));
            }, (u, v, o) -> {
                float s = v * (1 - scallop * (float) Math.sin(u * Math.PI));
                float[] p = Mesh.spline(a, s), q = Mesh.spline(b, s);
                float x = mix(p[0], q[0], u), y = mix(p[1], q[1], u), z = mix(p[2], q[2], u);
                if (last) {
                    // The inner panel starts along the arm, not at one point.
                    armAt(2 - 2 * u, arm);
                    float away = 1 - s;
                    x += (arm.x - mix(joints[2][0], 0, u)) * away;
                    y += (arm.y - mix(joints[2][1], 0, u)) * away;
                }
                z += billow * (float) (Math.sin(u * Math.PI) * Math.sin(Math.min(1, v * 1.1) * Math.PI * 0.75))
                        + ripple * 0.35f * (float) Math.sin(v * 7 - pose.time() * 5 + k) * v;
                o.set(x, y, z);
            });
        }
        // The small web in front of the elbow.
        m.sheet(4, 4, 0, 0.1f, 0.6f, 0.5f, (u, v) -> Colors.lerp(c[0], c[2], 0.3f), (u, v, o) -> {
            armAt(2 * u, o);
            o.lerp(new Vector3f(joints[2][0] * u, joints[2][1] * u, 0), v * (1 - 0.25f * (float) Math.sin(u * Math.PI)));
        });
    }

    private void armAt(float s, Vector3f o) {
        s = Math.max(0, Math.min(2, s));
        int i = Math.min(1, (int) s);
        float t = s - i;
        o.set(mix(joints[i][0], joints[i + 1][0], t), mix(joints[i][1], joints[i + 1][1], t), 0);
    }

    void bones(Mesh m) {
        Material hide = dragon ? new Material(0, 0.5f, 0, 0.4f) : new Material(0, 0.7f, 0, 0.35f);
        m.mat(hide);
        int bone = c[2], light = Colors.lerp(c[2], c[0], dragon ? 0.75f : 0.35f);
        float r = dragon ? 1.25f : 0.95f;
        float[] e = joints[1], w = joints[2];
        m.tube(new float[][]{{0, 0, 0, r * 1.05f}, {e[0] * 0.5f, e[1] * 0.5f, 0, r * 0.9f}, {e[0], e[1], 0, r * 0.95f}, {(e[0] + w[0]) / 2, (e[1] + w[1]) / 2, 0, r * 0.7f},
                {w[0], w[1], 0, r * 0.8f}}, 16, 9, (u, v) -> Colors.lerp(light, bone, Math.abs(u - 0.5f) * 1.2f));
        for (int i = 0; i < fingers.length - 1; i++) {
            float[][] p = fingers[i];
            m.tube(p, 12, 7, (u, v) -> Colors.lerp(light, bone, 0.3f + 0.7f * v));
            // Knuckles, and a claw where the bone leaves the skin.
            float[] k = Mesh.spline(p, 0.5f);
            m.sphere(k[0], k[1], k[2], k[3] * 1.45f, 8, light);
            float[] t = p[4], t0 = p[3];
            float dx = t[0] - t0[0], dy = t[1] - t0[1], dl = (float) Math.sqrt(dx * dx + dy * dy);
            claw(m, t[0], t[1], t[2], dx / dl, dy / dl, dragon ? 1.7f : 1.3f, 0.26f, i);
        }
        // Thumb claw.
        float ta = mix(80, 100, pose.fold());
        claw(m, w[0], w[1] + 0.4f, -0.1f, cos(ta), sin(ta), dragon ? 4.0f : 3.0f, dragon ? 0.75f : 0.55f, 9);
        if (dragon) {
            scales(m, bone, light);
        }
    }

    private void claw(Mesh m, float x, float y, float z, float dx, float dy, float len, float r, int seed) {
        Material keep = m.mat();
        m.mat(new Material(0, 0.9f, 0, 0.3f));
        int base = dragon ? 0xFFE8DCC0 : 0xFF3A3038, tip = dragon ? 0xFF8A7858 : 0xFF100C10;
        m.tube(new float[][]{{x, y, z, r}, {x + dx * len * 0.5f - dy * len * 0.12f, y + dy * len * 0.5f + dx * len * 0.12f, z, r * 0.75f},
                {x + dx * len - dy * len * -0.10f, y + dy * len + dx * len * -0.10f, z - 0.1f * len, 0.02f}}, 6, 7, (u, v) -> Colors.lerp(base, tip, v));
        m.mat(keep);
    }

    /** Overlapping plates along the arm, and a row of spines on its front edge. */
    private void scales(Mesh m, int bone, int light) {
        for (int face = -1; face <= 1; face += 2) {
            for (int i = 0; i < 11; i++) {
                float s = 1.95f - i * 0.18f;
                Vector3f p = new Vector3f(), q = new Vector3f();
                armAt(s, p);
                armAt(s - 0.05f, q);
                float dx = q.x - p.x, dy = q.y - p.y, l = (float) Math.sqrt(dx * dx + dy * dy) + 1e-4f;
                float a = (float) Math.atan2(dy / l, dx / l);
                float z = face * (0.62f + 0.1f * (i % 2));
                int col = Colors.lerp(bone, light, 0.35f + 0.6f * WearPainter.hash(i, face));
                float turn = face * -0.22f;
                Mesh t = m.transformed(x -> x.translate(p.x, p.y, z).rotateZ(a).rotateY(turn));
                t.ellipsoid(0, 0, 0, 1.35f, 1.0f, 0.42f, 9, col);
            }
        }
        m.mat(new Material(0, 0.8f, 0, 0.3f));
        for (int i = 0; i < 6; i++) {
            Vector3f p = new Vector3f();
            armAt(1.75f - i * 0.28f, p);
            float h = 1.9f - 0.16f * i;
            m.tube(new float[][]{{p.x, p.y, 0, 0.5f}, {p.x - 0.8f * h, p.y + 0.75f * h, 0.1f, 0.3f}, {p.x - 1.0f * h, p.y + 1.35f * h, 0.3f, 0.02f}}, 5, 6,
                    (u, v) -> Colors.lerp(light, 0xFFE8DCC0, v));
        }
    }
}
