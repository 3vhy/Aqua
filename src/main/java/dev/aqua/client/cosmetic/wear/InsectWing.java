package dev.aqua.client.cosmetic.wear;

import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;

/** Butterfly, fairy and stained-glass wings: painted sheets, fore and hind, that bend as they beat. */
final class InsectWing {
    private final int[] c;
    private final WingPose pose;

    InsectWing(int[] colours, WingPose pose) {
        this.c = colours;
        this.pose = pose;
    }

    private float bend(float u, float v) {
        float r = Math.max(0, u) / 12f;
        return pose.flex() * r * r * 3f;
    }

    /** Butterfly outline: the fore wing above, the hind wing below and slightly behind. */
    void butterfly(TexMesh m, int layer, float lift) {
        sheets(m, null, lift, layer);
    }

    private void sheets(TexMesh m, Mesh.Paint paint, float lift) {
        sheets(m, paint, lift, 0);
    }

    private void sheets(TexMesh m, Mesh.Paint paint, float lift, int layer) {
        float f = pose.fold();
        for (int hind = 0; hind < 2; hind++) {
            boolean h = hind == 1;
            float size = h ? 14.5f : 17f, y0 = h ? -0.95f : -0.42f;
            // At rest the fore wing slides down over the hind wing.
            float turn = (float) Math.toRadians(h ? 4 - 6 * f : 12 - 20 * f);
            float ct = (float) Math.cos(turn), st = (float) Math.sin(turn);
            float z = (h ? 0.35f : 0f) + lift;
            m.sheet(10, 10, h ? 0.5f : 0f, 0, h ? 1f : 0.5f, 1, (u, v) -> {
                if (paint != null) {
                    return paint.at(u, v);
                }
                if (layer == 1) {
                    return 0xFFFFFFFF;
                }
                float y = (1 - v) * 1.25f + y0;
                float r = (float) Math.sqrt(u * u + y * y);
                return Colors.lerp(c[0], c[1], WearPainter.smooth(0.15f, 0.85f, r + 0.12f * (float) Math.sin(y * 5)));
            }, (u, v, o) -> {
                float x = u * size, y = ((1 - v) * 1.25f + y0) * size;
                float px = x * ct - y * st, py = x * st + y * ct;
                float cup = -0.035f * (y - 2) * (y - 2) * 0.35f * (u + 0.2f);
                o.set(px, py - (h ? 1.2f : 0f), z + cup + bend(px, py) + 0.25f * (float) Math.sin(u * 7 + v * 3 + pose.time() * 3) * u);
            });
        }
    }

    void lead(TexMesh m) {
        m.surface(true, 0.55f, 0.03f, 0.1f);
        sheets(m, (u, v) -> Colors.lerp(c[2], 0xFF9098A8, 0.35f), 0.06f);
        sheets(m, (u, v) -> Colors.lerp(c[2], 0xFF9098A8, 0.35f), -0.06f);
    }

    void panes(TexMesh m) {
        m.surface(false, 1f, 0.42f, 0.6f);
        sheets(m, (u, v) -> Colors.lerp(c[0], c[1], WearPainter.smooth(0.1f, 0.9f, u * 0.8f + 0.35f * (float) Math.sin(v * 4))), 0);
    }

    /** Four long clear wings. */
    void fairy(TexMesh m) {
        float f = pose.fold();
        for (int k = 0; k < 2; k++) {
            boolean hind = k == 1;
            float ang = (float) Math.toRadians(hind ? mix(-26, -58, f) : mix(38, 12, f));
            float len = hind ? 15.5f : 19f, half = hind ? 5.2f : 5.0f;
            float ca = (float) Math.cos(ang), sa = (float) Math.sin(ang);
            float beat = 0.35f * (float) Math.sin(pose.time() * 9 + k * 1.3f) * (0.4f + pose.power());
            float z = hind ? 0.3f : 0f;
            m.sheet(12, 6, hind ? 0.5f : 0f, 0, hind ? 1f : 0.5f, 1, (u, v) -> Colors.lerp(c[0], c[1], u), (u, v, o) -> {
                float x = u * len, y = (0.5f - v) * 2 * half;
                float px = x * ca - y * sa, py = x * sa + y * ca;
                o.set(px, py, z + bend(px, py) * 1.3f + beat * u * u * 3 + 0.25f * (float) Math.cos(v * Math.PI * 2) * u);
            });
        }
    }

    void fairyFrame(Mesh m) {
        // The strong front rib of each wing, and a bright bead at the shoulder.
        m.mat(new Material(0.3f, 0.95f, 0.25f, 0.6f)).sphere(0.2f, 0, 0, 0.8f, 10, c[0]);
    }

    /** Sparkles running along the wings. */
    void dust(Mesh m, int count) {
        m.mat(new Material(0, 0.35f, 0, 0));
        for (int i = 0; i < count; i++) {
            float t = WearPainter.hash(i, 1), a = -0.7f + 1.6f * WearPainter.hash(i, 2);
            float life = (pose.time() * (0.35f + 0.3f * t) + WearPainter.hash(i, 3)) % 1f;
            float r = 6 + 11 * t;
            float u = (float) Math.cos(a) * r, v = (float) Math.sin(a) * r - life * 5;
            float s = (float) Math.sin(life * Math.PI);
            m.sphere(u, v, bend(u, v) + 0.6f + life, 0.55f * s + 0.05f, 6, Colors.fade(Colors.lerp(c[0], 0xFFFFFFFF, 0.5f), 0.8f * s));
        }
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    /** The insect's thorax: a small fitting where the wings meet the back. */
    void hinge(Mesh m, int colour) {
        m.mat(new Material(0, 0.75f, 0, 0.4f)).ellipsoid(-0.2f, -0.4f, 0, 0.9f, 2.4f, 0.8f, 10, colour);
    }
}
