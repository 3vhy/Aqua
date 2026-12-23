package dev.aqua.client.season;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Sprites;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/** The decorated tree on the title screen: five tiers of branches, baubles, a garland, lamps that twinkle, a star and presents. */
final class Tree {
    private static final int TIERS = 5;
    private static final int[] BAUBLES = {0xFFD21F2B, 0xFFF0B52E, 0xFF2C6FE0, 0xFFE9EDF4, 0xFFB01E6A};
    private static final int[] LAMPS = {0xFFFFC863, 0xFFFF5B4D, 0xFF6BC2FF, 0xFF7DF08C};
    /** x, y, z of every lamp. */
    private static final List<float[]> SPOTS = new ArrayList<>();
    private static final float TOP = -61f;

    private final Prop prop = new Prop("tree", 4.4f, 4.9f, 24f, Tree::build);

    private static float radius(int tier) {
        return 20.5f - tier * 3.7f;
    }

    private static float base(int tier) {
        return -8f - tier * 9.6f;
    }

    static BakedMesh build() {
        SPOTS.clear();
        return BakedMesh.of(m -> {
            m.mat(Material.MATTE).cylinder(0, -10f, 0, 0, 2.6f, 14, 0xFF6B4426);
            for (int i = 0; i < TIERS; i++) {
                int tier = i;
                float r0 = radius(i), y0 = base(i), high = 16.5f - i * 0.6f;
                m.mat(Material.MATTE.withRim(0.25f)).surface(84, 12, (u, v) -> {
                    float n = Decor.rnd((int) (u * 84) * 13 + (int) (v * 12), 7 + tier);
                    int green = Colors.lerp(0xFF0E3B22, 0xFF2E7A41, Math.min(1f, (1f - v) * 1.05f) * (0.65f + 0.35f * n));
                    // Snow on the tips of the branches.
                    boolean tip = Math.cos(u * Math.PI * 2 * 14 + tier) > 0.45 && v < 0.20f;
                    return tip ? Colors.lerp(green, 0xFFF2F7FF, 0.62f + 0.3f * n) : green;
                }, (u, v, out) -> {
                    double a = Math.PI * 2 * u;
                    float lobe = (float) Math.cos(a * 14 + tier);
                    float k = (float) Math.pow(1f - v, 0.86);
                    float r = r0 * k * (1f + 0.085f * lobe * (1f - v)) + 0.25f;
                    float y = y0 - high * v + (lobe > 0 ? 1.7f * lobe : 0f) * (1f - v) * (1f - v) + 1.2f * (1f - v) * (1f - v);
                    out.set((float) Math.cos(a) * r, y, (float) Math.sin(a) * r);
                });
                int n = 11 - i * 2;
                for (int k = 0; k < n; k++) {
                    double a = Math.PI * 2 * (k + 0.37 * i) / n;
                    float c = (float) Math.cos(a), s = (float) Math.sin(a), r = r0 * 0.99f;
                    float x = c * r, y = y0 + 2.9f, z = s * r;
                    m.mat(k % 3 == 1 ? Material.CHROME : Material.LACQUER).sphere(x, y, z, 1.75f - i * 0.1f, 14, BAUBLES[(k + i * 2) % BAUBLES.length]);
                    m.mat(Material.GOLD).cylinder(x, y - 2.3f, y - 1.5f, z, 0.45f, 8, 0xFFE8C35A);
                    // A lamp higher on the same tier, between two baubles.
                    double b = a + Math.PI / n;
                    float up = 0.34f + 0.12f * (k % 2), lr = r0 * (float) Math.pow(1f - up, 0.86) * 1.07f + 0.5f;
                    float[] spot = {(float) Math.cos(b) * lr, y0 - high * up, (float) Math.sin(b) * lr};
                    m.mat(Material.GLOW).sphere(spot[0], spot[1], spot[2], 0.72f, 8, LAMPS[SPOTS.size() % LAMPS.length]);
                    SPOTS.add(spot);
                }
            }
            // The garland winds up the tree just outside the branches.
            float[][] path = new float[150][];
            for (int i = 0; i < path.length; i++) {
                float t = i / (float) (path.length - 1), y = -9f - t * 43f;
                double a = t * Math.PI * 2 * 4.6;
                float at = (-8f - y) / 9.6f;
                int tier = Math.max(0, Math.min(TIERS - 1, (int) at));
                float in = Math.max(0f, Math.min(1f, (base(tier) - y) / (16.5f - tier * 0.6f)));
                float r = Math.max(radius(tier) * (float) Math.pow(1f - in, 0.86), tier + 1 < TIERS && in > 0.55f ? radius(tier + 1) * 0.6f : 0f) + 0.8f;
                path[i] = new float[]{(float) Math.cos(a) * r, y, (float) Math.sin(a) * r, 0.42f};
            }
            m.mat(Material.GOLD).tube(path, 260, 6, 0xFFF1C95A);
            // The star.
            float[][] star = new float[10][];
            for (int i = 0; i < 10; i++) {
                double a = Math.PI * i / 5;
                float r = i % 2 == 0 ? 5f : 2.1f;
                star[i] = new float[]{(float) Math.sin(a) * r, TOP - (float) Math.cos(a) * r};
            }
            m.mat(new Material(0.6f, 0.9f, 0.55f, 0.4f)).rotatedY(-24f, 0f, 0f).extrudeBevel(star, -1.1f, 1.1f, 0.6f, 0xFFFFD75E, 0xFFFFEBA0, 0xFFE5A92A);
            gift(m, -19f, -15f, 9f, 7.5f, 0xFFC4202C, 0xFFF4D27A, 14f);
            gift(m, 17f, -17f, 11f, 6f, 0xFF1F5FBF, 0xFFF2F5FA, -20f);
            gift(m, 25f, -10f, 6.5f, 8.5f, 0xFF1E8A56, 0xFFD8232F, 32f);
            gift(m, -28f, -9f, 6f, 5f, 0xFFF0EDE6, 0xFF2C6FE0, -8f);
        });
    }

    private static void gift(Mesh all, float x, float z, float size, float high, int paper, int ribbon, float turn) {
        Mesh m = all.moved(x, 0f, z).rotatedY(turn, 0f, 0f);
        float s = size / 2f, l = s + 0.35f, w = size * 0.10f;
        m.mat(Material.SATIN).roundedBox(-s, -high * 0.80f, -s, s, 0f, s, 0.35f, 3, paper);
        m.mat(Material.SATIN).roundedBox(-l, -high, -l, l, -high * 0.74f, l, 0.35f, 3, Colors.brighten(paper, 0.08f));
        m.mat(Material.LACQUER);
        m.box(-w, -high - 0.12f, -l - 0.12f, w, 0f, l + 0.12f, ribbon);
        m.box(-l - 0.12f, -high - 0.12f, -w, l + 0.12f, 0f, w, ribbon);
        // The bow: two loops and a knot.
        for (int side = -1; side <= 1; side += 2) {
            Mesh loop = m.rotatedZ(side * 24f, 0f, -high);
            loop.mat(Material.LACQUER).torusZ(side * size * 0.21f, -high - size * 0.10f, 0f, size * 0.15f, size * 0.055f, 18, 8, ribbon);
        }
        m.mat(Material.LACQUER).sphere(0f, -high - size * 0.06f, 0f, size * 0.085f, 10, ribbon);
    }

    void draw(DrawContext ctx, float x, float h, float block, float parX, float pixel, float alpha) {
        float y = prop.draw(ctx, x, h, block, parX, pixel, 2.0f, alpha);
        if (y < 0f) {
            return;
        }
        x -= parX * 0.03f * h;
        float t = Decor.seconds();
        Sprites s = Sprites.begin(ctx);
        for (int i = 0; i < SPOTS.size(); i++) {
            float[] p = SPOTS.get(i);
            // Only lamps on the near side shine at the viewer.
            double a = Math.toRadians(24);
            double depth = -p[0] * Math.sin(a) + p[2] * Math.cos(a);
            if (depth > 2) {
                continue;
            }
            float[] at = prop.project(p[0], p[1], p[2]);
            float tw = 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(t * (1.1f + Decor.rnd(i, 1) * 1.6f) + Decor.rnd(i, 2) * 6.28f));
            int c = LAMPS[i % LAMPS.length];
            s.add(Sprites.GLOW, x + at[0] * block, y + at[1] * block, block * 0.20f, Colors.withAlpha(c, 0.75f * tw * alpha));
            s.add(Sprites.GLOW, x + at[0] * block, y + at[1] * block, block * 0.07f, Colors.withAlpha(0xFFFFFF, 0.9f * tw * alpha));
        }
        float[] top = prop.project(0f, TOP, 0f);
        float pulse = 0.8f + 0.2f * (float) Math.sin(t * 1.6f);
        s.add(Sprites.GLOW, x + top[0] * block, y + top[1] * block, block * 0.85f, Colors.withAlpha(0xFFE39A, 0.42f * pulse * alpha));
        s.add(Sprites.STAR, x + top[0] * block, y + top[1] * block, block * 0.62f * pulse, Colors.withAlpha(0xFFF6DA, 0.55f * alpha));
        s.end();
    }

    void close() {
        prop.close();
    }
}
