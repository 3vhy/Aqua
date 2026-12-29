package dev.aqua.client.cosmetic.model;

import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;

/** Aqua's Star Wand, a look for pickaxes: a smiling golden star on a pink staff with a ribbon round it. */
final class StarWand {
    private StarWand() {}

    private static final int PINK = 0xFFF0609F, DEEP = 0xFFC93A7C, GOLD = 0xFFFFC21F, INK = 0xFF43331F;
    private static final int BLUE = 0xFF3F6BF2, MINT = 0xFF48E3CB, LILAC = 0xFFD58BFF;
    private static final Material LACQUER = new Material(0f, 0.82f, 0f, 0.3f);
    private static final Material SILK = new Material(0f, 0.55f, 0.06f, 0.45f);
    private static final Material PEARL = new Material(0.15f, 0.92f, 0.05f, 0.6f);
    private static final Material STAR = new Material(0.72f, 0.80f, 0.10f, 0.25f);

    private static final float UP = 11f, CY = 16.7f + UP;

    static void build(Mesh m) {
        staff(m);
        ribbon(m);
        bow(m);
        // The star leans a little, as if it looked at you.
        star(m.rotatedZ(-11f, 0, CY).scaled(0.70f, 0.70f, 0.70f, 0, CY, 0));
    }

    private static void staff(Mesh m) {
        m.mat(LACQUER).lathe(0, 0, new float[][]{{0.02f, -1.40f}, {0.75f, -1.38f}, {1.12f, -1.08f}, {1.16f, -0.70f}, {0.98f, -0.34f}, {0.72f, 0.12f}, {0.60f, 0.9f}, {0.55f, 4.2f}, {0.52f, 9f}, {0.52f, 8.6f + UP},
                {0.60f, 10.2f + UP}, {0.84f, 11.3f + UP}, {1.06f, 11.8f + UP}, {1.02f, 12.12f + UP}, {0.70f, 12.32f + UP}, {0.46f, 12.7f + UP}, {0.42f, 15.6f + UP}, {0.02f, 15.7f + UP}}, 36, PINK);
        // Two darker rings where the staff widens.
        for (float[] r : new float[][]{{0.98f, -0.34f}, {0.88f, 11.35f + UP}}) {
            m.mat(LACQUER).lathe(0, 0, new float[][]{{r[0] - 0.05f, r[1] - 0.16f}, {r[0] + 0.09f, r[1]}, {r[0] - 0.05f, r[1] + 0.16f}, {r[0] - 0.12f, r[1]}, {r[0] - 0.05f, r[1] - 0.16f}}, 32, DEEP);
        }
        // The pearl ring floats round the neck, tipped to one side.
        Mesh ring = m.rotatedZ(14f, 0, 12.7f + UP);
        ring.mat(PEARL).lathe(0, 0, circle(1.62f, 12.7f + UP, 0.25f), 48, 0xFFFFF1FA);
    }

    private static float[][] circle(float x, float y, float r) {
        float[][] p = new float[17][];
        for (int i = 0; i <= 16; i++) {
            double a = Math.PI * 2 * (i % 16) / 16;
            p[i] = new float[]{x + r * (float) Math.cos(a), y + r * (float) Math.sin(a)};
        }
        return p;
    }

    private static int silk(float t) {
        float f = t * 3 % 3;
        return f < 1 ? Colors.lerp(BLUE, MINT, f) : f < 2 ? Colors.lerp(MINT, LILAC, f - 1) : Colors.lerp(LILAC, BLUE, f - 2);
    }

    /** A flat ribbon that climbs the staff, tight below and loose at the top, where its end waves free. */
    private static void ribbon(Mesh m) {
        for (int side = -1; side <= 1; side += 2) {
            int d = side;
            m.mat(SILK).surface(260, 4, (u, v) -> v < 0.13f || v > 0.87f ? Colors.brighten(silk(u), 0.35f) : silk(u), (u, v, o) -> {
                float loose = KnifeModels.smooth(0.72f, 1f, u);
                double a = 0.6 + u * Math.PI * 2 * 9;
                float r = 0.67f + 0.62f * loose + 0.05f * (float) Math.sin(u * 40);
                float wide = (0.30f + 0.14f * loose) * (u > 0.96f ? Math.max(0.05f, (1 - u) / 0.04f) : 1f);
                float w = (v - 0.5f) * 2 * wide * d;
                o.set((float) Math.cos(a) * (r + 0.012f * d), 0.6f + 19.5f * u + 0.5f * loose * (float) Math.sin(a) + w, (float) Math.sin(a) * (r + 0.012f * d));
            });
        }
    }

    private static void bow(Mesh m) {
        float y = 0.6f, z = 0.82f;
        for (int s = -1; s <= 1; s += 2) {
            // A loop, then a tail that hangs down.
            m.mat(SILK).tube(new float[][]{{s * 0.05f, y, z, 0.13f}, {s * 0.85f, y + 0.75f, z + 0.25f, 0.19f}, {s * 1.65f, y + 0.55f, z + 0.12f, 0.21f}, {s * 1.45f, y - 0.10f, z + 0.10f, 0.19f},
                    {s * 0.05f, y, z, 0.13f}}, 30, 10, s < 0 ? BLUE : Colors.lerp(BLUE, MINT, 0.35f));
            m.mat(SILK).tube(new float[][]{{0, y, z, 0.13f}, {s * 0.55f, y - 0.75f, z + 0.18f, 0.15f}, {s * 0.95f, y - 1.35f, z + 0.10f, 0.15f}, {s * 1.55f, y - 1.95f, z + 0.25f, 0.03f}}, 20, 10,
                    (u, v) -> Colors.lerp(BLUE, MINT, 0.2f + 0.6f * v));
        }
        m.mat(SILK).ellipsoid(0, y, z + 0.06f, 0.30f, 0.32f, 0.26f, 18, Colors.brighten(BLUE, 0.12f));
    }

    private static void star(Mesh m) {
        float[][] p = new float[10][];
        for (int i = 0; i < 10; i++) {
            double a = Math.PI / 2 + Math.PI * i / 5;
            float r = i % 2 == 0 ? 5.6f : 2.5f;
            p[i] = new float[]{(float) Math.cos(a) * r, CY + (float) Math.sin(a) * r, i % 2 == 0 ? 0.85f : 0.55f};
        }
        float[][] edge = Shapes.rounded(p, 0.8f, 8);
        // Side wall, then on each side a cut edge up to a flat inner star, like a polished medal.
        band(m, edge, 1f, -0.62f, 1f, 0.62f, 0xFFF2A412, 0xFFF2A412);
        half(m, edge);
        half(m.rotatedY(180f, 0, 0), edge);
        // Both sides smile, so it looks at you in either hand.
        face(m);
        face(m.rotatedY(180f, 0, 0));
        // Two twinkles at a tip.
        twinkle(m, 4.3f, CY + 5.1f, 0.95f);
        twinkle(m, 5.5f, CY + 3.9f, 0.48f);
    }

    private static void half(Mesh m, float[][] edge) {
        band(m, edge, 1f, 0.62f, 0.97f, 0.76f, 0xFFFFD75A, 0xFFFFE07A);
        band(m, edge, 0.97f, 0.76f, 0.74f, 1.26f, GOLD, 0xFFFFCE3A);
        band(m, edge, 0.74f, 1.26f, 0f, 1.34f, 0xFFFFC92E, GOLD);
    }

    /** A strip between two copies of the outline, each scaled about the star's middle and at its own depth. */
    private static void band(Mesh m, float[][] edge, float s0, float z0, float s1, float z1, int c0, int c1) {
        int n = edge.length;
        m.mat(STAR).surface(n, 5, (u, v) -> Colors.lerp(c0, c1, v), (u, v, o) -> {
            float f = (u - (float) Math.floor(u)) * n;
            int i = (int) f % n;
            float t = f - (int) f, s = s0 + (s1 - s0) * v;
            float[] a = edge[i], b = edge[(i + 1) % n];
            o.set((a[0] + (b[0] - a[0]) * t) * s, CY + (a[1] + (b[1] - a[1]) * t - CY) * s, z0 + (z1 - z0) * v);
        });
    }

    private static void face(Mesh m) {
        float z = 1.33f;
        for (int s = -1; s <= 1; s += 2) {
            m.mat(LACQUER).ellipsoid(s * 1.05f, CY + 0.55f, z, 0.30f, 0.46f, 0.12f, 18, INK);
            m.mat(Material.GLOW).ellipsoid(s * 1.05f + 0.10f, CY + 0.74f, z + 0.10f, 0.09f, 0.11f, 0.04f, 10, 0xFFFFFFFF);
            m.mat(Material.SATIN).ellipsoid(s * 1.72f, CY - 0.22f, z - 0.05f, 0.36f, 0.22f, 0.07f, 16, 0xFFFF7E8E);
        }
        // An open smile with a tongue.
        float[][] mouth = {{-0.78f, CY - 0.18f, 0.12f}, {0.78f, CY - 0.18f, 0.12f}, {0.62f, CY - 0.78f, 0.3f}, {0f, CY - 1.12f, 0.4f}, {-0.62f, CY - 0.78f, 0.3f}};
        Shapes.plate(m.mat(LACQUER), Shapes.rounded(mouth, 0.2f, 5), z - 0.25f, z + 0.06f, 0.05f, 2, INK, INK);
        m.mat(Material.SATIN).ellipsoid(0, CY - 0.80f, z + 0.04f, 0.34f, 0.19f, 0.06f, 14, 0xFFFF6B81);
    }

    private static void twinkle(Mesh m, float x, float y, float r) {
        float[][] p = new float[8][];
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * i / 4;
            float q = i % 2 == 0 ? r : r * 0.22f;
            p[i] = new float[]{x + (float) Math.cos(a) * q, y + (float) Math.sin(a) * q};
        }
        Shapes.plate(m.mat(Material.GLOW), p, -0.05f, 0.05f, 0.02f, 1, 0xFFFFF6D0, 0xFFFFF6D0);
    }
}
