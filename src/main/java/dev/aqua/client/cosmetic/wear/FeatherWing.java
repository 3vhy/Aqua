package dev.aqua.client.cosmetic.wear;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;

/**
 * A bird's wing: an arm of three bones carrying primaries, secondaries and tertials, with three rows of
 * coverts over their roots on both faces. Folding bends the arm and gathers the feathers like a fan.
 *
 * <p>Wing space: u points away from the body, v up, w backwards; the shoulder is the origin.
 */
final class FeatherWing {
    /** What makes one kind of bird different from another. */
    record Kind(WearTex flight, WearTex covert, float length, float width, float gloss, float emissive, float rim, boolean fire) {}

    static final Kind ANGEL = new Kind(WearTex.FEATHER, WearTex.PLUME, 1.08f, 1.04f, 0.3f, 0.26f, 0.35f, false);
    static final Kind AQUA = new Kind(WearTex.FEATHER, WearTex.FEATHER, 0.96f, 0.96f, 0.75f, 0.20f, 0.6f, false);
    static final Kind RAVEN = new Kind(WearTex.FEATHER, WearTex.FEATHER, 1.08f, 0.92f, 0.85f, 0f, 0.8f, false);
    static final Kind PHOENIX = new Kind(WearTex.FLAME, WearTex.FEATHER, 1.12f, 1.05f, 0.3f, 0.75f, 0.3f, true);

    private static final float RAD = (float) Math.PI / 180f;
    private static final int PRIMARIES = 10, SECONDARIES = 8, TERTIALS = 5;

    private final Kind kind;
    /** Colours: near the body, tips, shadow at the roots. */
    private final int[] c;
    private final WingPose pose;
    // The arm.
    private final float[] ju = new float[4], jv = new float[4];

    FeatherWing(Kind kind, int[] colours, WingPose pose) {
        this.kind = kind;
        this.c = colours;
        this.pose = pose;
        float f = pose.fold();
        // Out from the back first, then up: seen from any side the wing leaves the shoulder blade, not the neck.
        float a1 = mix(10, 26, f), a2 = mix(44, 74, f), a3 = mix(4, -62, f);
        float[] len = {5.0f, 6.4f, 5.2f};
        float[] ang = {a1, a2, a3};
        for (int i = 0; i < 3; i++) {
            ju[i + 1] = ju[i] + (float) Math.cos(ang[i] * RAD) * len[i];
            jv[i + 1] = jv[i] + (float) Math.sin(ang[i] * RAD) * len[i];
        }
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /** A point along the arm: s = 0 shoulder, 1 elbow, 2 wrist, 3 tip. */
    private void arm(float s, float[] out) {
        s = Math.max(0, Math.min(3, s));
        int i = Math.min(2, (int) s);
        float t = s - i;
        // Soften the corners a little.
        float[] p0 = {ju[Math.max(0, i - 1)], jv[Math.max(0, i - 1)]}, p3 = {ju[Math.min(3, i + 2)], jv[Math.min(3, i + 2)]};
        float u = cr(p0[0], ju[i], ju[i + 1], p3[0], t), v = cr(p0[1], jv[i], jv[i + 1], p3[1], t);
        out[0] = mix(mix(ju[i], ju[i + 1], t), u, 0.8f);
        out[1] = mix(mix(jv[i], jv[i + 1], t), v, 0.8f);
    }

    private static float cr(float a, float b, float c, float d, float t) {
        return 0.5f * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
    }

    /** Direction (degrees from u, up positive) of a flight feather rooted at arm position s. */
    private float angle(float s) {
        float f = pose.fold();
        float spread, folded;
        if (s >= 2) {
            float t = s - 2;
            spread = mix(-74, -4, (float) Math.pow(t, 0.9));
            folded = mix(-97, -84, t);
        } else if (s >= 1) {
            spread = mix(-98, -74, s - 1);
            folded = mix(-101, -97, s - 1);
        } else {
            spread = mix(-116, -98, s);
            folded = mix(-104, -101, s);
        }
        return mix(spread, folded, f);
    }

    private float length(float s) {
        float l = s >= 2 ? 13.2f + 3.2f * (float) Math.sin((s - 2) * 2.4f) - 1.0f * (s - 2) : s >= 1 ? mix(10.4f, 13.2f, s - 1) : mix(7.2f, 10.4f, s);
        // Folded, the long feathers slide over each other instead of reaching the ground.
        return l * kind.length() * (1 - 0.10f * pose.fold());
    }

    /** Bend of the whole wing out of its plane, more towards the tip. */
    private float bend(float u, float v) {
        float r = Math.max(0, u) / 12f;
        return pose.flex() * r * r * 3.2f;
    }

    void feathers(TexMesh m, boolean coverts) {
        m.surface(false, kind.gloss(), kind.emissive(), kind.rim());
        if (!coverts) {
            int k = 0;
            for (int i = 0; i < PRIMARIES; i++) {
                float s = 3f - 0.98f * i / (PRIMARIES - 1);
                flight(m, s, k++, 2.35f, 4, 7);
            }
            for (int i = 0; i < SECONDARIES; i++) {
                flight(m, 2f - 0.1f - 0.9f * i / (SECONDARIES - 1), k++, 2.6f, 4, 6);
            }
            for (int i = 0; i < TERTIALS; i++) {
                flight(m, 0.9f - 0.85f * i / (TERTIALS - 1), k++, 2.7f, 4, 5);
            }
            return;
        }
        // Coverts: rows from the longest (next to the flight feathers) to the scales on the arm, on both faces.
        float[][] rows = {
                // count, length share, width, distance from the arm, lift off the wing
                {18, 0.54f, 2.25f, 0.2f, 0.42f},
                {17, 0.36f, 1.9f, 0.75f, 0.74f},
                {17, 0.225f, 1.55f, 1.2f, 1.02f},
                {15, 0.14f, 1.35f, 1.65f, 1.22f}};
        for (int face = -1; face <= 1; face += 2) {
            for (int r = 0; r < rows.length; r++) {
                if (face < 0 && r == 0) {
                    continue; // the inside of a wing shows more of its long feathers
                }
                float[] row = rows[r];
                int n = (int) row[0];
                for (int i = 0; i < n; i++) {
                    float s = 2.98f - 2.86f * (i + (r % 2) * 0.5f) / n;
                    covert(m, s, i, r, row, face);
                }
            }
        }
    }

    private final float[] tmp = new float[2];

    private void flight(TexMesh m, float s, int index, float width, int across, int along) {
        arm(s, tmp);
        float len = length(s);
        float j = WearPainter.hash(index, 5) - 0.5f;
        float flutter = (float) Math.sin(pose.time() * (kind.fire() ? 7 : 2.1f) + index * 0.7f) * (0.5f + 1.6f * pose.power()) * (kind.fire() ? 1.6f : 0.7f);
        float ang = angle(s) + j * 2.4f + flutter;
        float shade = 0.9f + 0.1f * WearPainter.hash(index, 9);
        float along0 = s / 3f;
        int root = Colors.lerp(c[2], c[0], 0.55f), mid = Colors.lerp(c[0], c[1], 0.30f + 0.2f * along0), tip = c[1];
        feather(m, tmp[0], tmp[1], -0.35f + 0.055f * index, ang, len, width * kind.width() * (0.8f + 0.2f * (float) Math.sin(s)), -0.055f - 0.03f * along0,
                0.35f, 0.045f, across, along, root, mid, tip, shade);
    }

    private void covert(TexMesh m, float s, int i, int r, float[] row, int face) {
        arm(s, tmp);
        float len = Math.max(1.9f, length(s) * row[1]);
        float j = WearPainter.hash(i + r * 31, face + 3) - 0.5f;
        float ang = angle(s) + j * 7 + (s > 2 ? 6 * r : 2 * r);
        float a = (ang + 90) * RAD;
        // Rows start further up, over the leading edge.
        float bu = tmp[0] - (float) Math.sin(a) * row[3], bv = tmp[1] + (float) Math.cos(a) * row[3];
        float k = r / 3f;
        int root = Colors.lerp(c[2], c[0], 0.35f + 0.3f * k), mid = Colors.lerp(c[0], c[1], 0.12f * r), tip = Colors.lerp(c[0], c[1], 0.55f + 0.14f * r);
        float shade = 0.90f + 0.10f * WearPainter.hash(i, r + 20);
        feather(m, bu, bv, face * row[4] + 0.012f * i * face, ang, len, row[2] * kind.width(), -0.03f, face * 0.5f, face * -0.05f, 2, 3, root, mid, tip, shade);
    }

    /**
     * One feather: a cambered strip along {@code ang} from its root. The outline comes from the texture.
     *
     * @param sweep  sideways curve towards the tip, as a share of the length
     * @param camber arch across the vane
     * @param droop  curve out of the wing's plane towards the tip, as a share of the length
     */
    private void feather(TexMesh m, float bu, float bv, float bw, float ang, float len, float width, float sweep, float camber, float droop, int across,
                         int along, int root, int mid, int tip, float shade) {
        float ca = (float) Math.cos(ang * RAD), sa = (float) Math.sin(ang * RAD);
        int nv = along + 1, nu = across + 1;
        float[] pu = new float[nv * nu], pv = new float[nv * nu], pw = new float[nv * nu];
        for (int j = 0; j < nv; j++) {
            float t = (float) j / along;
            float curve = sweep * len * t * t, dr = droop * len * t * t;
            for (int i = 0; i < nu; i++) {
                float q = (float) i / across * 2 - 1;
                float side = q * width + curve;
                float x = bu + ca * len * t - sa * side, y = bv + sa * len * t + ca * side;
                int k = j * nu + i;
                pu[k] = x;
                pv[k] = y;
                pw[k] = bw + camber * (1 - q * q) * 0.7f + dr + bend(x, y);
            }
        }
        for (int j = 0; j < along; j++) {
            for (int i = 0; i < across; i++) {
                corner(m, pu, pv, pw, nu, nv, i, j, root, mid, tip, shade);
                corner(m, pu, pv, pw, nu, nv, i + 1, j, root, mid, tip, shade);
                corner(m, pu, pv, pw, nu, nv, i + 1, j + 1, root, mid, tip, shade);
                corner(m, pu, pv, pw, nu, nv, i, j + 1, root, mid, tip, shade);
            }
        }
    }

    private void corner(TexMesh m, float[] pu, float[] pv, float[] pw, int nu, int nv, int i, int j, int root, int mid, int tip, float shade) {
        int k = j * nu + i;
        int l = j * nu + Math.max(0, i - 1), r = j * nu + Math.min(nu - 1, i + 1), d = Math.max(0, j - 1) * nu + i, u = Math.min(nv - 1, j + 1) * nu + i;
        float ax = pu[r] - pu[l], ay = pv[r] - pv[l], az = pw[r] - pw[l], bx = pu[u] - pu[d], by = pv[u] - pv[d], bz = pw[u] - pw[d];
        float t = (float) j / (nv - 1);
        int col = t < 0.4f ? Colors.lerp(root, mid, t / 0.4f) : Colors.lerp(mid, tip, (t - 0.4f) / 0.6f);
        if (shade < 1) {
            col = Colors.darken(col, 1 - shade);
        }
        m.vertex(pu[k], pv[k], pw[k], ay * bz - az * by, az * bx - ax * bz, ax * by - ay * bx, (float) i / (nu - 1), t, col);
    }

    /** The arm under the feathers. */
    void arm(Mesh m) {
        float[][] path = new float[7][];
        for (int i = 0; i < 7; i++) {
            float s = i / 6f * 2.98f;
            arm(s, tmp);
            path[i] = new float[]{tmp[0], tmp[1], bend(tmp[0], tmp[1]), 1.15f - 0.75f * i / 6f};
        }
        m.mat(new Material(0, kind.gloss() * 0.4f, kind.emissive() * 0.8f, 0.4f)).tube(path, 14, 8, Colors.lerp(c[0], c[1], 0.4f));
    }

    /** Fire: a glow over the feathers and tongues licking off their tips. */
    void light(Mesh m) {
        if (!kind.fire()) {
            return;
        }
        float t = pose.time();
        m.mat(new Material(0, 0.25f, 0, 0));
        for (int i = 0; i < 14; i++) {
            float s = 2.95f - 2.7f * i / 13;
            arm(s, tmp);
            float a = (angle(s) + 4 * (float) Math.sin(t * 5 + i)) * RAD, l = length(s);
            float lick = l * (0.18f + 0.12f * (float) Math.sin(t * 6.3f + i * 2.1f)) * (1 + 0.6f * pose.power());
            float x0 = tmp[0] + (float) Math.cos(a) * l * 0.55f, y0 = tmp[1] + (float) Math.sin(a) * l * 0.55f;
            float x1 = tmp[0] + (float) Math.cos(a) * l * 0.95f, y1 = tmp[1] + (float) Math.sin(a) * l * 0.95f;
            float x2 = x1 + (float) Math.cos(a + 0.35f * Math.sin(t * 4 + i)) * lick, y2 = y1 + (float) Math.sin(a + 0.35f * Math.sin(t * 4 + i)) * lick;
            m.tube(new float[][]{{x0, y0, bend(x0, y0), 0.5f}, {x1, y1, bend(x1, y1), 1.5f}, {x2, y2, bend(x2, y2), 0.02f}}, 6, 7,
                    (u, v) -> Colors.fade(Colors.lerp(c[1], c[0], v), 0.34f * (1 - v * 0.6f)));
        }
    }
}
