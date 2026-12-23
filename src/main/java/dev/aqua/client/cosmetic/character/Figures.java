package dev.aqua.client.cosmetic.character;

import dev.aqua.client.cosmetic.Grain;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.cosmetic.model.Shapes;
import dev.aqua.client.render.Colors;
import org.joml.Vector3f;

/** Building blocks shared by the 3D characters: soft volumes, faces, hands, shoes, cloth. */
final class Figures {
    private Figures() {}

    static final Material PLUSH = new Material(0f, 0.24f, 0f, 0.42f);
    static final Material FUR = new Material(0f, 0.16f, 0f, 0.55f, Grain.FUR, 1f);
    static final Material CLOTH = new Material(0f, 0.16f, 0f, 0.38f, Grain.CLOTH, 0.55f);
    static final Material SILK = new Material(0.10f, 0.52f, 0f, 0.45f);
    static final Material LEATHER = new Material(0f, 0.40f, 0f, 0.18f, Grain.LEATHER, 0.9f);
    static final Material SKIN = new Material(0f, 0.30f, 0.16f, 0.45f);
    static final Material CERAMIC = new Material(0f, 0.86f, 0f, 0.22f);
    static final Material SLIME = new Material(0f, 0.97f, 0.10f, 0.55f);
    static final Material HAIR = new Material(0.12f, 0.58f, 0f, 0.42f);
    static final Material EYE = new Material(0f, 1f, 0f, 0.1f);
    static final Material SHINE = new Material(0f, 1f, 1f, 0f);
    static final Material HALO = Material.GLOW.grain(Grain.HALO);
    static final Material BLUSH = new Material(0f, 0.1f, 0.25f, 0f);

    static Mesh.Paint fade(int from, int to) {
        return (u, v) -> Colors.lerp(from, to, Math.max(0f, Math.min(1f, v)));
    }

    /** A rounded volume; power 2 is an ellipsoid, higher is boxier. Colour runs from top to bottom. */
    static void soft(Mesh m, float cx, float cy, float cz, float rx, float ry, float rz, float power, int seg, int top, int bottom) {
        float e = 2f / power;
        m.surface(seg, Math.max(8, seg / 2), fade(top, bottom), (u, v, o) -> {
            double a = u * Math.PI * 2, b = v * Math.PI;
            float s = pow((float) Math.sin(b), e), c = pow((float) Math.cos(b), e);
            o.set(cx + rx * s * pow((float) Math.cos(a), e), cy - ry * c, cz + rz * s * pow((float) Math.sin(a), e));
        });
    }

    private static float pow(float x, float e) {
        return Math.signum(x) * (float) Math.pow(Math.abs(x), e);
    }

    static void ball(Mesh m, float cx, float cy, float cz, float rx, float ry, float rz, int seg, int color) {
        m.ellipsoid(cx, cy, cz, rx, ry, rz, seg, color);
    }

    static void ball(Mesh m, float cx, float cy, float cz, float rx, float ry, float rz, int seg, int top, int bottom) {
        m.ellipsoid(cx, cy, cz, rx, ry, rz, seg, fade(top, bottom));
    }

    /** An ellipsoid head (or body) that faces are placed on: angles in degrees from the front, + is the wearer's left (+x). */
    record Head(float cy, float cz, float rx, float ry, float rz) {
        private float ring(float y) {
            float k = (y - cy) / ry;
            return (float) Math.sqrt(Math.max(0.02f, 1 - k * k));
        }

        Vector3f at(float yaw, float y, float lift) {
            double a = Math.toRadians(yaw);
            float k = ring(y);
            Vector3f p = new Vector3f(rx * k * (float) Math.sin(a), y, cz - rz * k * (float) Math.cos(a));
            Vector3f n = new Vector3f(p.x / (rx * rx), (y - cy) / (ry * ry), (p.z - cz) / (rz * rz)).normalize();
            return p.fma(lift, n);
        }

        /** Drawing here faces out of the skin: -z points away from the head, x to its left, y down. */
        Mesh on(Mesh m, float yaw, float y, float lift) {
            Vector3f p = at(yaw, y, lift);
            Vector3f n = new Vector3f(p.x / (rx * rx), (y - cy) / (ry * ry), (p.z - cz) / (rz * rz)).normalize();
            float turn = (float) Math.atan2(n.x, -n.z), tilt = (float) Math.asin(n.y);
            return m.transformed(q -> q.translate(p.x, p.y, p.z).rotateY(-turn).rotateX(tilt));
        }

        void skin(Mesh m, Material mat, int seg, int top, int bottom) {
            m.mat(mat).ellipsoid(0, cy, cz, rx, ry, rz, seg, fade(top, bottom));
        }

        /** A line drawn on the skin through {yaw, y, radius} points. */
        void line(Mesh m, float[][] pts, float lift, int along, int color) {
            float[][] path = new float[pts.length][];
            for (int i = 0; i < pts.length; i++) {
                Vector3f p = at(pts[i][0], pts[i][1], lift);
                path[i] = new float[]{p.x, p.y, p.z, pts[i][2]};
            }
            m.tube(path, along, 8, color);
        }

        /** A smile of the given width in degrees; negative curve frowns. */
        void smile(Mesh m, float y, float width, float curve, float r, int color) {
            float[][] p = new float[7][];
            for (int i = 0; i < 7; i++) {
                float k = i / 3f - 1;
                p[i] = new float[]{k * width, y + curve * (1 - k * k), r * (1 - 0.45f * k * k)};
            }
            line(m, p, 0.02f, 18, color);
        }

        void blush(Mesh m, float yaw, float y, float w, float h, int color) {
            for (int s = -1; s <= 1; s += 2) {
                on(m, s * yaw, y, -0.04f).mat(BLUSH).ellipsoid(0, 0, 0, w, h, 0.10f, 18, 0x90000000 | color & 0xFFFFFF);
            }
        }

        /** Big glossy plush eyes with a coloured glow in the lower half. */
        void eyes(Mesh m, float yaw, float y, float w, float h, int dark, int glow) {
            for (int s = -1; s <= 1; s += 2) {
                Mesh e = on(m, s * yaw, y, 0f);
                e.mat(EYE).ellipsoid(0, 0, 0, w, h, 0.34f, 30, fade(dark, Colors.lerp(dark, glow, 0.35f)));
                e.mat(EYE.withEmissive(0.45f)).ellipsoid(0, h * 0.40f, -0.10f, w * 0.68f, h * 0.44f, 0.27f, 22, fade(Colors.lerp(dark, glow, 0.55f), glow));
                e.mat(SHINE).ellipsoid(-w * 0.30f, -h * 0.40f, -0.24f, w * 0.34f, h * 0.27f, 0.16f, 16, 0xFFFFFFFF);
                e.mat(SHINE).ellipsoid(w * 0.36f, h * 0.30f, -0.22f, w * 0.15f, h * 0.12f, 0.14f, 12, 0xFFFFFFFF);
            }
        }

        /** Cartoon eyes: white, a coloured iris, pupil and highlights, with a dark upper lash line. */
        void irisEyes(Mesh m, float yaw, float y, float w, float h, int iris, int lash) {
            for (int s = -1; s <= 1; s += 2) {
                Mesh e = on(m, s * yaw, y, 0f);
                float in = -s * w * 0.10f;
                e.mat(EYE.withEmissive(0.25f)).ellipsoid(0, 0, 0, w, h, 0.26f, 30, 0xFFFFFFFF);
                e.mat(EYE).ellipsoid(in, h * 0.06f, -0.06f, w * 0.72f, h * 0.84f, 0.27f, 26, fade(Colors.darken(iris, 0.55f), Colors.darken(iris, 0.25f)));
                e.mat(EYE.withEmissive(0.55f)).ellipsoid(in, h * 0.36f, -0.12f, w * 0.52f, h * 0.46f, 0.26f, 20, fade(iris, Colors.brighten(iris, 0.45f)));
                e.mat(EYE).ellipsoid(in, h * 0.02f, -0.16f, w * 0.30f, h * 0.42f, 0.24f, 18, 0xFF120D18);
                e.mat(SHINE).ellipsoid(in - w * 0.26f, -h * 0.38f, -0.26f, w * 0.27f, h * 0.23f, 0.16f, 14, 0xFFFFFFFF);
                e.mat(SHINE).ellipsoid(in + w * 0.28f, h * 0.44f, -0.25f, w * 0.13f, h * 0.11f, 0.13f, 10, 0xFFFFFFFF);
                e.mat(new Material(0f, 0.3f, 0f, 0f)).tube(new float[][]{{-s * w * 0.98f, -h * 0.30f, -0.06f, 0.09f}, {-s * w * 0.55f, -h * 0.90f, -0.10f, 0.17f}, {s * w * 0.35f, -h * 1.02f, -0.12f, 0.22f},
                        {s * w * 1.02f, -h * 0.52f, -0.08f, 0.20f}, {s * w * 1.35f, -h * 0.42f, -0.02f, 0.03f}}, 16, 8, lash);
            }
        }

        void brows(Mesh m, float yaw, float y, float w, float tilt, float r, int color) {
            for (int s = -1; s <= 1; s += 2) {
                line(m, new float[][]{{s * (yaw - w), y + tilt, r * 0.6f}, {s * yaw, y - 0.12f, r}, {s * (yaw + w), y - tilt * 0.4f, r * 0.35f}}, 0.10f, 8, color);
            }
        }
    }

    /** Shuts a pair of eyes by squeezing them flat, and lets them wander a little. */
    static Rig.Motion eyeMotion(float wander) {
        return (m, p) -> {
            m.translate(p.lookX * wander, p.lookY * wander * 0.7f, 0);
            m.scale(1f, 1f - 0.90f * p.blink, 1f);
        };
    }

    /** A closed hand that holds things at y 9-10 of the arm. s is -1 for the right arm, 1 for the left. */
    static void hand(Mesh m, int s, float r, int color) {
        int low = Colors.darken(color, 0.10f);
        ball(m, s * 0.8f, 9.0f, -0.1f, r, r * 1.08f, r * 1.05f, 24, color, low);
        m.tube(new float[][]{{s * 0.45f, 8.1f, -r * 0.72f, r * 0.34f}, {s * 0.12f, 8.9f, -r * 1.06f, r * 0.36f}, {s * 0.30f, 9.6f, -r * 1.02f, r * 0.30f}}, 8, 12, color);
        // Finger creases on the outside of the fist.
        for (int i = 0; i < 3; i++) {
            float z = -r * 0.45f + i * r * 0.42f;
            m.tube(new float[][]{{s * (0.8f + r * 0.93f), 8.9f, z, 0.03f}, {s * (0.8f + r * 0.86f), 9.6f, z, 0.07f}, {s * (0.8f + r * 0.45f), 9.0f + r * 0.98f, z, 0.03f}}, 7, 6, Colors.darken(color, 0.28f));
        }
    }

    /** A flat-lying ring around a limb. */
    static void hoop(Mesh m, float x, float y, float z, float r, float thick, int color) {
        m.transformed(q -> q.translate(x, y, z).rotateX((float) Math.PI / 2)).torusZ(0, 0, 0, r, thick, 32, 8, color);
    }

    /** A sleeve or bare arm from the shoulder to the wrist through {y, radius} rows. */
    static void arm(Mesh m, int s, int around, int top, int bottom, float... yr) {
        int n = yr.length / 2;
        float[][] rows = new float[n + 2][];
        for (int i = 0; i < n; i++) {
            float y = yr[i * 2], r = yr[i * 2 + 1];
            float x = s * Math.min(0.8f, 0.1f + Math.max(0f, y + 1.5f) * 0.12f);
            rows[i + 1] = new float[]{y, x, 0, r, r, 2f};
        }
        float[] a = rows[1], b = rows[n];
        rows[0] = new float[]{a[0] - 0.02f, a[1], 0, 0.02f, 0.02f, 2f};
        rows[n + 1] = new float[]{b[0] + 0.02f, b[1], 0, 0.02f, 0.02f, 2f};
        Shapes.body(m, rows, 4, around, fade(top, bottom));
    }

    /** A leg from the hip to the ankle; round at the hip so sitting and walking never open a gap. */
    static void leg(Mesh m, float hip, float knee, float ankle, int top, int bottom) {
        ball(m, 0, 0.1f, 0, hip, hip, hip * 1.02f, 24, top);
        Shapes.body(m, new float[][]{Shapes.row(0f, hip, hip), Shapes.row(3.5f, hip * 0.96f, hip * 0.98f), Shapes.row(6f, knee, knee * 1.02f), Shapes.row(9f, ankle, ankle), Shapes.row(10.6f, ankle, ankle)}, 4, 24, fade(top, bottom));
    }

    /** A rounded shoe with a sole; the toe points to -z. */
    static void shoe(Mesh m, Material mat, int color, int sole, float w, float len) {
        m.mat(mat).surface(30, 18, fade(color, Colors.darken(color, 0.12f)), (u, v, o) -> {
            double a = u * Math.PI * 2, b = v * Math.PI;
            float sn = (float) Math.sin(b), x = w * sn * (float) Math.cos(a), z = sn * (float) Math.sin(a);
            float y = 10.55f - 1.75f * (float) Math.cos(b);
            // The toe is lower than the ankle.
            float front = Math.max(0f, -z);
            y = y < 10.55f ? 10.55f - (10.55f - y) * (1f - 0.38f * front) : Math.min(11.75f, y);
            o.set(x * (1f + 0.10f * front), y, z < 0 ? z * len : z * w * 0.98f);
        });
        m.mat(new Material(0f, 0.25f, 0f, 0.1f));
        soft(m, 0, 11.62f, (w * 0.98f - len) / 2, w * 1.02f, 0.36f, (len + w) / 2 * 1.01f, 2.3f, 32, sole, Colors.darken(sole, 0.2f));
    }

    /** A cloth ring around the neck: soft folds. */
    static void scarf(Mesh m, float y, float r, float thick, int color, int stripe) {
        for (int i = 0; i < 2; i++) {
            float yy = y + i * thick * 1.05f, rr = r + (1 - i) * 0.15f;
            int k = i;
            float[][] p = new float[13][];
            for (int j = 0; j < 13; j++) {
                double a = Math.PI * 2 * j / 12;
                p[j] = new float[]{(float) Math.sin(a) * rr, yy + 0.22f * (float) Math.sin(a * 2 + k * 2), -(float) Math.cos(a) * rr * 0.92f, thick * (0.95f + 0.12f * (float) Math.sin(a * 3 + k))};
            }
            m.mat(CLOTH).tube(p, 48, 12, (u, v) -> stripe != 0 && ((int) (v * 24) & 3) == 0 ? stripe : color);
        }
    }

    /** A flat strip of cloth hanging down from {x, y, z} between y0 and y1 with waves, for chains of joints. */
    static void strip(Mesh m, float x, float z, float y0, float y1, float w0, float w1, float thick, int top, int bottom) {
        Shapes.body(m, new float[][]{{y0 - 0.02f, x, z, 0.02f, 0.02f, 3f}, {y0, x, z, w0, thick, 3f}, {(y0 + y1) / 2, x, z, (w0 + w1) / 2, thick, 3f}, {y1, x, z, w1, thick, 3f}, {y1 + 0.02f, x, z, 0.02f, 0.02f, 3f}},
                4, 20, fade(top, bottom));
    }

    /** One segment of a cape: a curved sheet around the back between two heights, with hem width factors. */
    static void cape(Mesh m, float y0, float y1, float w0, float w1, float z0, float z1, float curl, int out, int in, int hem) {
        int seg = 22;
        for (int side = 0; side < 2; side++) {
            float off = side == 0 ? 0.13f : -0.13f;
            int c = side == 0 ? out : in;
            m.surface(seg, 10, (u, v) -> hem != 0 && (v > 0.90f || u < 0.045f || u > 0.955f) ? hem : c, (u, v, o) -> {
                float k = u * 2 - 1, w = w0 + (w1 - w0) * v, z = z0 + (z1 - z0) * v;
                float fold = 0.28f * v * (float) Math.sin(k * 9f);
                o.set(k * w, y0 + (y1 - y0) * v, z + off + fold - curl * k * k);
            });
        }
    }

    /** Joint of the i-th segment of something hanging (cape, scarf end, hair): lags behind and sways. */
    static Rig.Motion hang(int i, float rest, float give, float side) {
        return (m, p) -> {
            float air = p.glide * 0.5f + p.swim * 0.4f;
            float back = rest + (i == 0 ? 1f : 0.55f) * give * (p.dragBack * 34f + p.dragUp * 26f) * (1 - air) + 1.6f * p.wave(0.32f, -i * 0.14f) * give;
            float swing = p.dragSide * 22f * side + p.dragTurn * 0.35f * side + 1.8f * p.wave(0.23f, 0.3f - i * 0.16f) * side;
            if (p.sit > 0 && i > 0) {
                back += 26f * p.sit;
            }
            m.rotateX((float) Math.toRadians(Math.max(i == 0 ? -4f : -14f, Math.min(80f, back + p.stride * 5f * p.wave(1.4f, -i * 0.2f)))));
            m.rotateZ((float) Math.toRadians(-swing));
        };
    }

    /** Joint of the i-th segment of a tail sticking out backwards: wags, and curls after turns. */
    static Rig.Motion tail(int i, float wag, float lift) {
        return (m, p) -> {
            float a = wag * (0.5f + 0.18f * i) * p.wave(0.42f + 0.35f * p.stride, -i * 0.13f) * (1f + 0.6f * p.stride) + p.dragTurn * 0.30f - p.dragSide * 14f;
            m.rotateY((float) Math.toRadians(a));
            m.rotateX((float) Math.toRadians(lift + 1.6f * wag * 0.12f * p.wave(0.27f, 0.2f - i * 0.12f) + p.dragUp * 14f - p.dragBack * 8f - p.sit * (i == 0 ? -22f : 0f)));
        };
    }

    /** Follows the head's turn with a body that has no separate head. */
    static void face(org.joml.Matrix4f m, RigPose p, float yaw, float pitch) {
        m.rotateY((float) Math.toRadians(Math.max(-yaw, Math.min(yaw, p.headYaw))));
        m.translate(0, Math.max(-1f, Math.min(1f, p.headPitch / 60f)) * pitch, 0);
    }
}
