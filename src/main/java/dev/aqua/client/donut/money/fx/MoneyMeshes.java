package dev.aqua.client.donut.money.fx;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;

/**
 * The models money effects are made of, in pixels (1/16 block), centred on the origin. A coin's
 * axis is Y (it lies flat); y points down in a model, which for these symmetrical shapes only
 * matters for the bars and the pedestal.
 */
public final class MoneyMeshes {
    private MoneyMeshes() {}

    private static final Material COPPER = Material.GOLD.withGloss(0.7f);
    private static final Material SILVER = Material.CHROME.withGloss(0.88f);

    public static final BakedMesh COPPER_COIN = coin(COPPER, 0xFFF0A070, 0xFFD07A44, 14);
    public static final BakedMesh SILVER_COIN = coin(SILVER, 0xFFE6ECF4, 0xFFB4C0CE, 14);
    public static final BakedMesh GOLD_COIN = coin(Material.GOLD, 0xFFFFCB4E, 0xFFEFA52A, 14);
    /** For close-ups: the banner and the Mythic coin. */
    public static final BakedMesh COPPER_COIN_FINE = coin(COPPER, 0xFFF0A070, 0xFFD07A44, 56);
    public static final BakedMesh SILVER_COIN_FINE = coin(SILVER, 0xFFE6ECF4, 0xFFB4C0CE, 56);
    public static final BakedMesh GOLD_COIN_FINE = coin(Material.GOLD, 0xFFFFCB4E, 0xFFEFA52A, 56);
    public static final BakedMesh MYTHIC_COIN = mythicCoin();
    public static final BakedMesh BAR = bar();
    public static final BakedMesh GEM = gem(0xFFA8EDFF, 0xFF5CC6F4);
    public static final BakedMesh AMETHYST = gem(0xFFD9A8FF, 0xFF9A56EE);
    public static final BakedMesh RUBY = gem(0xFFFF8A9A, 0xFFE0284A);
    public static final BakedMesh[] PLANETS = {planet(0xFF7A5BFF, 0xFFC79BFF, false), planet(0xFFFF7FB6, 0xFFFFD0A8, true),
            planet(0xFF4FA8FF, 0xFFB8F0FF, false), planet(0xFFB04DFF, 0xFF4B2BC0, true), planet(0xFFFFC46B, 0xFFFF7A6B, false)};
    public static final BakedMesh HALO = BakedMesh.of(m -> m.mat(Material.GOLD).torusZ(0, 0, 0, 20, 0.5f, 72, 10, 0xFFFFCB4E));
    public static final BakedMesh THIN_RING = BakedMesh.of(m -> m.mat(Material.CHROME).torusZ(0, 0, 0, 16, 0.22f, 80, 8, 0xFFF2F6FC));
    public static final BakedMesh PEDESTAL = pedestal();
    public static final BakedMesh GAVEL = gavel();
    public static final BakedMesh BLOCK = BakedMesh.of(m -> {
        m.mat(Material.LACQUER).lathe(0, 0, new float[][]{{0, -1.6f}, {5.4f, -1.6f}, {6, -1.1f}, {6, 1.1f}, {5.4f, 1.6f}, {0, 1.6f}}, 40, 0xFF5A2E17);
        m.mat(Material.GOLD).lathe(0, 0, new float[][]{{6.1f, -0.35f}, {6.25f, -0.2f}, {6.25f, 0.2f}, {6.1f, 0.35f}}, 40, 0xFFFFCB4E);
    });

    /** Bakes everything (called off the first payment, so nothing hitches when money arrives). */
    public static void prepare() {
    }

    private static void face(Mesh m, float side, int rim, int field, int seg) {
        // A raised rim, a sunken field and a raised dollar sign, which reads the right way round on both faces.
        m.lathe(0, 0, new float[][]{{0, 0.42f * side}, {3.7f, 0.42f * side}, {3.95f, 0.72f * side}, {4.65f, 0.72f * side}, {5f, 0.45f * side}}, seg,
                i -> i < 2 ? field : rim);
        float y = 0.5f * side, r = 0.34f;
        int along = seg > 30 ? 30 : 10, around = seg > 30 ? 10 : 4;
        m.tube(new float[][]{{1.15f * side, y, -1.35f, r}, {0.55f * side, y, -1.95f, r}, {-0.5f * side, y, -1.95f, r}, {-1.15f * side, y, -1.3f, r}, {-0.85f * side, y, -0.5f, r}, {0 * side, y, 0, r},
                {0.85f * side, y, 0.5f, r}, {1.15f * side, y, 1.3f, r}, {0.5f * side, y, 1.95f, r}, {-0.55f * side, y, 1.95f, r}, {-1.15f * side, y, 1.35f, r}}, along, around, rim);
        m.capsule(0, y, -2.75f, 0, y, 2.75f, r * 0.85f, around, rim);
    }

    /** One gold face with the dollar sign ({@code side} 1 is towards +y), for the coin of the coin flip. */
    public static void dollarFace(Mesh m, float side, int rim, int field, int seg) {
        m.mat(Material.GOLD);
        face(m, side, rim, field, seg);
    }

    private static BakedMesh coin(Material mat, int rim, int field, int seg) {
        return BakedMesh.of(m -> {
            m.mat(mat);
            face(m, -1, rim, field, seg);
            face(m, 1, rim, field, seg);
            // The edge, with a reeded pattern in the colour.
            m.lathe(0, 0, new float[][]{{5f, -0.45f}, {5.05f, 0}, {5f, 0.45f}}, seg, i -> i == 1 ? field : rim);
        });
    }

    private static BakedMesh mythicCoin() {
        return BakedMesh.of(m -> {
            m.mat(Material.GOLD);
            face(m, -1, 0xFFFFD35A, 0xFFC2411E, 72);
            face(m, 1, 0xFFFFD35A, 0xFFC2411E, 72);
            m.lathe(0, 0, new float[][]{{5f, -0.45f}, {5.12f, 0}, {5f, 0.45f}}, 72, 0xFFFFD35A);
            // Stones around the rim.
            for (int i = 0; i < 12; i++) {
                double a = Math.PI * 2 * i / 12;
                float x = (float) Math.cos(a) * 4.3f, z = (float) Math.sin(a) * 4.3f;
                int c = i % 3 == 0 ? 0xFFFF3B5E : i % 3 == 1 ? 0xFFA45BFF : 0xFF5CE0FF;
                m.mat(Material.GEM).ellipsoid(x, -0.75f, z, 0.42f, 0.26f, 0.42f, 10, c);
                m.ellipsoid(x, 0.75f, z, 0.42f, 0.26f, 0.42f, 10, c);
            }
            // A crown standing on the rim.
            m.mat(Material.GOLD);
            for (int i = -2; i <= 2; i++) {
                float a = i * 0.24f, x = (float) Math.sin(a) * 5.1f, z = -(float) Math.cos(a) * 5.1f, tall = i % 2 == 0 ? 1.7f : 1.1f;
                m.tube(new float[][]{{x, 0, z, 0.42f}, {x * (1 + tall / 7), 0, z * (1 + tall / 7), 0.12f}}, 5, 10, 0xFFFFD35A);
                m.sphere(x * (1 + tall / 5.6f), 0, z * (1 + tall / 5.6f), 0.3f, 12, i % 2 == 0 ? 0xFFFF3B5E : 0xFFFFE9A0);
            }
        });
    }

    private static float[][] slab(float w, float d, float y, float r) {
        float[][] p = new float[20][];
        for (int c = 0; c < 4; c++) {
            for (int i = 0; i < 5; i++) {
                double a = Math.PI / 2 * (c + i / 4.0);
                float sx = c == 0 || c == 3 ? 1 : -1, sz = c < 2 ? 1 : -1;
                p[c * 5 + i] = new float[]{sx * (w - r) + (float) Math.cos(a) * r, y, sz * (d - r) + (float) Math.sin(a) * r};
            }
        }
        return p;
    }

    private static BakedMesh bar() {
        return BakedMesh.of(m -> {
            m.mat(Material.GOLD);
            int c = 0xFFFFC542;
            m.loft(new float[][][]{slab(0.05f, 0.05f, 1.6f, 0.02f), slab(5.6f, 2.6f, 1.6f, 0.4f), slab(5.6f, 2.6f, 1.6f, 0.4f), slab(5.8f, 2.8f, 1.3f, 0.5f),
                    slab(4.9f, 1.95f, -1.3f, 0.5f), slab(4.6f, 1.65f, -1.6f, 0.4f), slab(4.6f, 1.65f, -1.6f, 0.4f), slab(3.9f, 1.15f, -1.6f, 0.2f),
                    slab(3.8f, 1.05f, -1.35f, 0.2f), slab(3.8f, 1.05f, -1.35f, 0.2f), slab(0.05f, 0.05f, -1.35f, 0.02f)}, c);
        });
    }

    /** A brilliant cut: table, crown and pavilion with flat facets. */
    private static BakedMesh gem(int light, int dark) {
        return BakedMesh.of(m -> {
            m.mat(Material.GEM);
            int n = 8;
            float table = 2.0f, girdle = 3.7f, top = -1.7f, mid = -0.35f, tip = 3.4f;
            for (int i = 0; i < n; i++) {
                float a0 = (float) (Math.PI * 2 * i / n), a1 = (float) (Math.PI * 2 * (i + 1) / n), am = (a0 + a1) / 2;
                float cx0 = (float) Math.cos(a0), cz0 = (float) Math.sin(a0), cx1 = (float) Math.cos(a1), cz1 = (float) Math.sin(a1);
                float gx = (float) Math.cos(am) * girdle, gz = (float) Math.sin(am) * girdle;
                float px = (float) Math.cos(a0 - (a1 - am)) * girdle, pz = (float) Math.sin(a0 - (a1 - am)) * girdle;
                int c = i % 2 == 0 ? light : dark, c2 = i % 2 == 0 ? dark : light;
                m.tri(0, top, 0, cx0 * table, top, cz0 * table, cx1 * table, top, cz1 * table, light, 1f);
                m.tri(cx0 * table, top, cz0 * table, cx1 * table, top, cz1 * table, gx, mid, gz, c, 1f);
                m.tri(cx0 * table, top, cz0 * table, gx, mid, gz, px, mid, pz, c2, 1f);
                m.tri(px, mid + 0.35f, pz, gx, mid + 0.35f, gz, 0, tip, 0, c, 0.8f);
                m.quad(px, mid, pz, gx, mid, gz, gx, mid + 0.35f, gz, px, mid + 0.35f, pz, light, 1f);
            }
        });
    }

    private static BakedMesh planet(int a, int b, boolean rings) {
        return BakedMesh.of(m -> {
            m.mat(new Material(0f, 0.55f, 0.28f, 0.9f)).ellipsoid(0, 0, 0, 4, 4, 4, 30, (u, v) -> {
                float band = 0.5f + 0.5f * (float) Math.sin(v * 24 + Math.sin(u * Math.PI * 4 + v * 9) * 1.3);
                return dev.aqua.client.render.Colors.lerp(a, b, band * 0.8f);
            });
            if (rings) {
                m.mat(new Material(0.3f, 0.5f, 0.35f, 0.3f)).lathe(0, 0, new float[][]{{5.2f, 0}, {6f, 0.06f}, {6.6f, 0}, {6f, -0.06f}, {5.2f, 0}}, 48, b);
                m.lathe(0, 0, new float[][]{{6.9f, 0}, {7.3f, 0.05f}, {7.6f, 0}, {7.3f, -0.05f}, {6.9f, 0}}, 48, a);
            }
        });
    }

    private static BakedMesh pedestal() {
        return BakedMesh.of(m -> {
            int dark = 0xFF232A36, edge = 0xFF3A4454;
            m.mat(Material.LACQUER).lathe(0, 0, new float[][]{{0, -4.0f}, {8.6f, -4.0f}, {8.6f, -4.0f}, {9.2f, -3.6f}, {9.2f, -3.6f}, {8.4f, -2.2f}, {8.4f, -2.2f}, {11.2f, -2.0f},
                    {11.2f, -2.0f}, {11.8f, -1.6f}, {11.8f, -0.4f}, {12.2f, 0}}, 64, i -> i < 6 ? dark : edge);
            m.mat(Material.GOLD).lathe(0, 0, new float[][]{{8.9f, -4.1f}, {9.4f, -3.9f}, {9.4f, -3.5f}, {9.0f, -3.3f}}, 64, 0xFFFFCB4E);
            m.lathe(0, 0, new float[][]{{11.7f, -2.0f}, {12.1f, -1.8f}, {12.1f, -1.4f}, {11.8f, -1.2f}}, 64, 0xFFFFCB4E);
            m.mat(Material.GLOW).lathe(0, 0, new float[][]{{6.4f, -4.12f}, {7.0f, -4.16f}, {7.6f, -4.12f}}, 64, 0xFFFFE6A8);
        });
    }

    private static BakedMesh gavel() {
        return BakedMesh.of(m -> {
            int wood = 0xFF7A3F1E;
            // The head lies along Z, the handle along +X.
            m.mat(Material.LACQUER);
            Mesh head = m.rotatedX(90, 0, 0);
            head.mat(Material.LACQUER).lathe(0, 0, new float[][]{{0, -4.6f}, {2.5f, -4.6f}, {2.8f, -4.2f}, {2.8f, -3.2f}, {2.3f, -2.7f}, {2.3f, -2.7f}, {2.45f, 0}, {2.3f, 2.7f}, {2.3f, 2.7f},
                    {2.8f, 3.2f}, {2.8f, 4.2f}, {2.5f, 4.6f}, {0, 4.6f}}, 36, wood);
            head.mat(Material.GOLD).lathe(0, 0, new float[][]{{2.5f, -1.0f}, {2.62f, -0.8f}, {2.62f, 0.8f}, {2.5f, 1.0f}}, 36, 0xFFFFCB4E);
            m.mat(Material.LACQUER).tube(new float[][]{{2, 0, 0, 0.75f}, {6, 0, 0, 0.6f}, {11, 0, 0, 0.8f}, {14, 0, 0, 1.0f}, {15, 0, 0, 0.7f}}, 24, 16, wood);
        });
    }
}
