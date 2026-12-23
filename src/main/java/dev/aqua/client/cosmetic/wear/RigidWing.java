package dev.aqua.client.cosmetic.wear;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;

import java.util.HashMap;
import java.util.Map;

/** Wings made of separate rigid or luminous pieces: crystal shards, machine blades, pure light. */
final class RigidWing {
    private static final float RAD = (float) Math.PI / 180f;
    private final int[] c;
    private final WingPose pose;

    RigidWing(int[] colours, WingPose pose) {
        this.c = colours;
        this.pose = pose;
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private float bend(float u) {
        float r = Math.max(0, u) / 12f;
        return pose.flex() * r * r * 3.2f;
    }

    // ------------------------------------------------------------------ crystal

    /** A long six-sided gem along +u from the origin, one unit long. Flat facets. */
    static void shard(Mesh m, float x, float y, float z, float ang, float len, float w, float thick, int base, int tip) {
        float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang);
        float[] at = {0f, 0.22f, 0.74f, 1f}, wide = {0.10f, 1f, 0.62f, 0.0f};
        float[][][] ring = new float[4][6][];
        for (int r = 0; r < 4; r++) {
            for (int k = 0; k < 6; k++) {
                double a = Math.PI / 3 * k + Math.PI / 6;
                float s = (float) Math.cos(a) * w * wide[r], d = (float) Math.sin(a) * thick * wide[r];
                // Tilt the shoulder ring so the facets are not all alike.
                float t = at[r] * len + (r == 1 ? 0.10f : r == 2 ? -0.07f : 0) * s * 1.6f;
                ring[r][k] = new float[]{x + ca * t - sa * s, y + sa * t + ca * s, z + d};
            }
        }
        for (int r = 0; r < 3; r++) {
            int col = Colors.lerp(base, tip, r * 0.42f);
            for (int k = 0; k < 6; k++) {
                float[] a = ring[r][k], b = ring[r][(k + 1) % 6], p = ring[r + 1][(k + 1) % 6], q = ring[r + 1][k];
                int f = k % 2 == 0 ? col : Colors.brighten(col, 0.16f);
                m.quad(a[0], a[1], a[2], b[0], b[1], b[2], p[0], p[1], p[2], q[0], q[1], q[2], f, 1f);
            }
        }
    }

    private static final int SHARDS = 9;

    private void eachShard(Mesh m, float grow, int mode) {
        float f = pose.fold();
        m.mat(mode == 0 ? new Material(0.25f, 1f, 0.22f, 0.9f) : new Material(0, 0.2f, 0, 0));
        for (int row = 0; row < 2; row++) {
            int n = row == 0 ? SHARDS : 6;
            for (int i = 0; i < n; i++) {
                float t = i / (float) (n - 1);
                float ang = mix(mix(40, 22, f), mix(-74, -86, f), (float) Math.pow(t, 0.85));
                float len = (row == 0 ? 12.5f + 6f * (float) Math.sin(0.7f + t * 1.7f) - 6.5f * t : 7.6f - 3.0f * t);
                float hover = 0.35f * (float) Math.sin(pose.time() * 1.6f + i * 1.1f + row * 2);
                float gap = (row == 0 ? 3.2f + 0.8f * pose.power() : 1.9f) + hover;
                float a = ang * RAD;
                // The shards float in an arc around a point just off the shoulder.
                float x = 2.4f + (float) Math.cos(a) * gap, y = 1.0f + (float) Math.sin(a) * gap * 1.15f;
                float z = (row == 0 ? 0 : 0.9f) + 0.08f * i + bend(x + (float) Math.cos(a) * len * 0.6f);
                float w = (row == 0 ? 1.55f : 1.05f) * grow;
                int base = Colors.lerp(c[2], c[0], 0.35f + 0.5f * t), tip = Colors.lerp(c[0], c[1], 0.45f + 0.5f * (float) Math.sin(t * 3));
                if (mode == 0) {
                    shard(m, x, y, z, a, len, w, w * 0.62f, base, tip);
                } else {
                    float pulse = 0.55f + 0.45f * (float) Math.sin(pose.time() * 2.4f - i * 0.6f);
                    m.tube(new float[][]{{x, y, z, 0.2f}, {x + (float) Math.cos(a) * len * 0.3f, y + (float) Math.sin(a) * len * 0.3f, z, w * 1.7f},
                            {x + (float) Math.cos(a) * len * 1.05f, y + (float) Math.sin(a) * len * 1.05f, z, 0.1f}}, 8, 8, Colors.fade(c[0], (0.05f + 0.06f * pulse) * (1 + pose.power())));
                }
            }
        }
    }

    void crystals(Mesh m) {
        eachShard(m, 1f, 0);
        // The heart they hang from.
        m.mat(new Material(0.2f, 1f, 0.45f, 0.8f));
        float s = 1 + 0.06f * (float) Math.sin(pose.time() * 3);
        Mesh h = m.transformed(x -> x.translate(1.6f, 0.6f, 0.2f).rotateY(pose.time() * 0.9f).scale(s));
        shard(h, 0, -1.9f, 0, 90 * RAD, 3.8f, 1.15f, 1.15f, c[0], c[1]);
    }

    void crystalLight(Mesh m) {
        eachShard(m, 1f, 1);
        m.mat(new Material(0, 0.3f, 0, 0)).sphere(1.6f, 0.6f, 0.2f, 3.4f, 14, Colors.fade(c[0], 0.3f));
    }

    // ------------------------------------------------------------------ machine

    private static final Map<Integer, BakedMesh> PARTS = new HashMap<>();
    private static final int BLADES = 8;

    private static BakedMesh part(int key, java.util.function.Consumer<Mesh> build) {
        if (PARTS.size() > 64) {
            PARTS.clear(); // colours were changed many times
        }
        return PARTS.computeIfAbsent(key, k -> BakedMesh.of(build));
    }

    /** One blade, root at the origin, pointing along +u. Lengths are baked at 1:1 and stretched a little. */
    private static void blade(Mesh m, int steel, int dark, float len) {
        m.mat(Material.STEEL);
        m.extrudeBevel(new float[][]{{0, 1.0f}, {len * 0.16f, 1.45f}, {len * 0.80f, 1.05f}, {len, -0.55f}, {len * 0.86f, -0.85f}, {len * 0.24f, -0.95f}, {len * 0.18f, -0.55f}, {0, -0.55f}},
                -0.24f, 0.24f, 0.2f, steel, Colors.brighten(steel, 0.35f), dark);
        // A darker inset panel with two fixings.
        m.mat(new Material(0.7f, 0.4f, 0, 0.1f)).extrudeBevel(new float[][]{{len * 0.2f, 0.75f}, {len * 0.62f, 0.55f}, {len * 0.70f, 0f}, {len * 0.26f, -0.25f}},
                -0.33f, 0.33f, 0.07f, dark, Colors.brighten(dark, 0.2f), dark);
        m.mat(Material.CHROME).cylinderZ(len * 0.27f, 0.22f, -0.4f, 0.4f, 0.2f, 8, 0xFFE8EEF6);
        m.cylinderZ(len * 0.6f, 0.2f, -0.4f, 0.4f, 0.16f, 8, 0xFFE8EEF6);
    }

    private void bladePlace(org.joml.Matrix4f x, int i) {
        float t = i / (float) (BLADES - 1), f = pose.fold();
        float s = 1 - t;
        float px = mix(1.2f, mix(11.2f, 6.6f, f), s), py = mix(0.4f, mix(6.0f, 6.6f, f), (float) Math.pow(s, 0.8)) + 0.4f * (float) Math.sin(s * Math.PI);
        float ang = mix(mix(-102, -8, s), mix(-100, -80, s), f) + 1.2f * (float) Math.sin(pose.time() * 2 + i) * (0.3f + pose.power());
        x.translate(px, py, bend(px) + 0.5f * (i % 2) - 0.1f + 0.05f * i).rotateZ(ang * RAD);
    }

    private static float bladeLength(int i) {
        return 15.5f - 1.05f * i;
    }

    void machine(Mesh m) {
        int steel = c[0], dark = c[2];
        for (int i = 0; i < BLADES; i++) {
            int k = i;
            part(31 * (31 * steel + dark) + i, r -> blade(r, k % 2 == 0 ? steel : Colors.darken(steel, 0.12f), dark, bladeLength(k))).draw(m.transformed(x -> bladePlace(x, k)));
        }
        // Arm: two spars, a joint, a piston beside them.
        float f = pose.fold();
        float wx = mix(11.2f, 6.6f, f), wy = mix(6.0f, 6.6f, f), ex = mix(5.6f, 4.4f, f), ey = mix(1.9f, 1.8f, f), bz = bend(wx);
        m.mat(Material.BRUSHED);
        for (int face = -1; face <= 1; face += 2) {
            m.capsule(0.4f, 0.2f, face * 0.62f, ex, ey, face * 0.62f, 0.5f, 8, dark);
            m.capsule(ex, ey, face * 0.62f, wx, wy, bz + face * 0.62f, 0.42f, 8, dark);
        }
        m.mat(Material.CHROME).capsule(0.9f, -0.5f, 0.9f, ex + 0.6f, ey - 0.9f, 0.9f, 0.24f, 8, 0xFFE4EAF2);
        m.mat(Material.STEEL);
        for (float[] j : new float[][]{{0.4f, 0.2f, 1.35f, 0}, {ex, ey, 1.05f, 0}, {wx, wy, 0.9f, bz}}) {
            m.cylinderZ(j[0], j[1], j[3] - 1.15f, j[3] + 1.15f, j[2], 18, steel);
            m.cylinderZ(j[0], j[1], j[3] - 1.3f, j[3] + 1.3f, j[2] * 0.6f, 14, dark);
            m.mat(Material.CHROME).cylinderZ(j[0], j[1], j[3] - 1.42f, j[3] + 1.42f, j[2] * 0.28f, 10, 0xFFE8EEF6);
            m.mat(Material.STEEL);
        }
        m.mat(Material.GLOW);
        m.torusZ(ex, ey, 1.2f, 0.8f, 0.12f, 18, 6, c[1]);
        m.torusZ(ex, ey, -1.2f, 0.8f, 0.12f, 18, 6, c[1]);
        for (int i = 0; i < BLADES; i++) {
            float l = bladeLength(i);
            Mesh b = m.transformed(blade(i));
            for (int face = -1; face <= 1; face += 2) {
                b.capsule(l * 0.3f, 0.95f, face * 0.24f, l * 0.76f, 0.82f, face * 0.24f, 0.11f, 5, c[1]);
            }
        }
    }

    private java.util.function.Consumer<org.joml.Matrix4f> blade(int i) {
        return x -> bladePlace(x, i);
    }

    void machineLight(Mesh m) {
        m.mat(new Material(0, 0.3f, 0, 0));
        for (int i = 0; i < BLADES; i++) {
            float l = bladeLength(i);
            float run = (pose.time() * 0.8f + i * 0.13f) % 1f;
            Mesh b = m.transformed(blade(i));
            float glow = 0.30f + 0.5f * pose.power();
            b.tube(new float[][]{{l * 0.26f, 0.95f, 0, 0.55f}, {l * 0.8f, 0.8f, 0, 0.55f}}, 2, 7, Colors.fade(c[1], glow));
            b.sphere(mix(l * 0.28f, l * 0.78f, run), 0.9f, 0, 0.9f, 8, Colors.fade(c[1], 0.6f * (float) Math.sin(run * Math.PI)));
            // Flying hard, the tips burn.
            if (pose.power() > 0.05f) {
                b.tube(new float[][]{{l * 0.9f, -0.4f, 0, 0.7f}, {l * (1.15f + 0.2f * pose.power()), -0.6f, 0, 0.05f}}, 3, 7, Colors.fade(c[1], 0.7f * pose.power()));
            }
        }
    }

    // ------------------------------------------------------------------ light

    /** Wings of light: streams that leave the shoulder, arch over and trail away, brightness running along them. */
    void spirit(Mesh m) {
        float f = pose.fold(), t = pose.time();
        int n = 11;
        for (int i = 0; i < n; i++) {
            float s = i / (float) (n - 1);
            float ang = mix(mix(46, 48, f), mix(-62, -34, f), (float) Math.pow(s, 0.85));
            float len = 20.5f - 9.5f * s + 0.8f * (float) Math.sin(t * 1.3f + i);
            float fall = mix(4f, 13f, f) + 5f * (1 - s);
            float a = ang * RAD;
            float sway = 0.7f * (float) Math.sin(t * 1.9f + i * 0.55f) * (1 + pose.power());
            float x1 = (float) Math.cos(a) * len * 0.42f * mix(1, 0.62f, f), y1 = 1 + (float) Math.sin(a) * len * 0.5f;
            float x2 = (float) Math.cos(a) * len * 0.82f * mix(1, 0.6f, f), y2 = 1 + (float) Math.sin(a) * len * 0.58f - fall * 0.2f;
            float x3 = (float) Math.cos(a) * len * 1.12f * mix(1, 0.58f, f), y3 = 1 + (float) Math.sin(a) * len * 0.34f - fall - sway;
            float w = 1.35f - 0.5f * s;
            int id = i;
            m.mat(new Material(0, 0.35f, 0, 0));
            m.tube(new float[][]{{0.2f, 0.2f, 0, 0.35f}, {x1, y1, bend(x1), w}, {x2, y2, bend(x2) + 0.2f, w * 0.92f}, {x3, y3, bend(x3) + 0.6f + sway * 0.3f, 0.04f}}, 14, 7, (u, v) -> {
                float run = 0.5f + 0.5f * (float) Math.sin(v * 7 - t * 4.2f + id * 0.9f);
                return Colors.fade(Colors.lerp(c[1], c[0], Math.min(1, v * 1.3f)), (0.10f + 0.16f * run) * (1 - v * 0.7f) * Math.min(1, v * 4));
            });
            m.mat(new Material(0, 0.05f, 0, 0));
            m.tube(new float[][]{{0.2f, 0.2f, 0, 0.12f}, {x1, y1, bend(x1), w * 0.24f}, {x2, y2, bend(x2) + 0.2f, w * 0.20f}, {x3, y3, bend(x3) + 0.6f + sway * 0.3f, 0.02f}}, 12, 5,
                    (u, v) -> Colors.fade(Colors.lerp(0xFFFFFFFF, c[1], v), 0.55f * (1 - v * 0.75f) * Math.min(1, 0.15f + v * 2.6f)));
        }
        m.mat(new Material(0, 0.35f, 0, 0)).sphere(0.4f, 0.2f, 0.2f, 2.6f, 12, Colors.fade(c[0], 0.35f));
    }
}
