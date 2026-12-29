package dev.aqua.client.cosmetic.model;

import dev.aqua.client.cosmetic.Grain;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;

/**
 * Swords, tools, bows and shields in several styles for every material tier. They keep the place and
 * size of the game's own items:
 *
 * <ul>
 *   <li>swords, tools, maces, spears and tridents: +Y from the butt (0) to the tip (about 22), axes cut
 *       towards -X;</li>
 *   <li>bows and crossbows: +X is the way the arrow flies, +Y the upper limb;</li>
 *   <li>shields: +Z is the front, the board is 12 x 22 around the origin.</li>
 * </ul>
 */
public final class WeaponModels {
    private WeaponModels() {}

    public enum Kind { SWORD, AXE, PICKAXE, SHOVEL, HOE, MACE, SPEAR, TRIDENT, BOW, CROSSBOW, SHIELD, STAR_WAND }

    public enum Style { CLASSIC, KATANA, ROYAL, NEON, CRYSTAL, RUNIC }

    public enum Tier { WOOD, STONE, COPPER, IRON, GOLD, DIAMOND, NETHERITE, PRISMARINE, CORE }

    /** Colours and materials of one style and tier. */
    record Kit(Style style, Tier tier, int main, Material mainMat, int edge, Material edgeMat, int dark, Material darkMat, int grip, Material gripMat,
               int trim, Material trimMat, int gem, Material gemMat) {
        Mesh.Paint paint(float lift) {
            return (u, v) -> lift >= 0 ? Colors.brighten(main, lift) : Colors.darken(main, -lift);
        }
    }

    static Kit kit(Style s, Tier t) {
        int base = switch (t) {
            case WOOD -> 0xFFB07B45;
            case STONE -> 0xFF969CA3;
            case COPPER -> 0xFFE08B5E;
            case IRON -> 0xFFC9D0D8;
            case GOLD -> 0xFFFFC640;
            case DIAMOND -> 0xFF45D9CE;
            case NETHERITE -> 0xFF544B55;
            case PRISMARINE -> 0xFF4FA893;
            case CORE -> 0xFF7C8494;
        };
        Material mat = switch (t) {
            case WOOD -> new Material(0f, 0.45f, 0f, 0.12f, Grain.WOOD, 1.1f);
            case STONE -> new Material(0f, 0.22f, 0f, 0.1f, Grain.STONE, 1f);
            case COPPER -> new Material(0.95f, 0.70f, 0f, 0.15f, Grain.HAMMERED, 0.9f);
            case IRON -> new Material(1f, 0.72f, 0f, 0.1f, Grain.BRUSHED, 1f);
            case GOLD -> Material.GOLD;
            case DIAMOND -> new Material(0.55f, 0.95f, 0.05f, 0.45f, Grain.CRYSTAL, 1.6f);
            case NETHERITE -> new Material(0.85f, 0.62f, 0f, 0.3f, Grain.DAMASCUS, 1.2f);
            case PRISMARINE -> new Material(0.45f, 0.80f, 0f, 0.35f, Grain.SCALES, 0.55f);
            case CORE -> new Material(0.85f, 0.55f, 0f, 0.15f, Grain.HAMMERED, 1f);
        };
        int edge = switch (t) {
            case WOOD -> 0xFFD9A668;
            case STONE -> 0xFFC2C8CE;
            case COPPER -> 0xFFFFC9A0;
            case GOLD -> 0xFFFFF0B8;
            case DIAMOND -> 0xFFD6FFFA;
            case NETHERITE -> 0xFFB9A9B4;
            case PRISMARINE -> 0xFFC9F5E6;
            default -> 0xFFFFFFFF;
        };
        Material edgeMat = t == Tier.WOOD || t == Tier.STONE ? new Material(0f, 0.45f, 0f, 0.15f) : Material.CHROME;
        int gem = switch (t) {
            case WOOD -> 0xFF6BC04B;
            case STONE -> 0xFF5C8DFF;
            case COPPER -> 0xFF2FCB9C;
            case IRON -> 0xFFE0344A;
            case GOLD -> 0xFFE0304F;
            case DIAMOND -> 0xFF2C7BFF;
            case NETHERITE -> 0xFFFF7A22;
            case PRISMARINE -> 0xFF62FFE1;
            case CORE -> 0xFF7FB6FF;
        };
        int neon = switch (t) {
            case WOOD -> 0xFFFFA63D;
            case STONE -> 0xFF9DB8E8;
            case COPPER -> 0xFFFF6E3A;
            case IRON -> 0xFFBFEBFF;
            case GOLD -> 0xFFFFD02E;
            case DIAMOND -> 0xFF22F0E2;
            case NETHERITE -> 0xFFC04BFF;
            case PRISMARINE -> 0xFF35FFB0;
            case CORE -> 0xFF5C8DFF;
        };
        Material gemMat = Material.GEM.withEmissive(0.35f);
        Material leather = new Material(0f, 0.34f, 0f, 0.15f, Grain.LEATHER, 0.9f);
        Material wood = new Material(0f, 0.48f, 0f, 0.12f, Grain.WOOD, 1f);
        Material cloth = new Material(0f, 0.18f, 0f, 0.3f, Grain.CLOTH, 0.5f);
        boolean dull = t == Tier.WOOD || t == Tier.STONE;
        return switch (s) {
            case CLASSIC -> new Kit(s, t, base, mat, edge, edgeMat, t == Tier.WOOD ? 0xFF6E4724 : t == Tier.STONE ? 0xFF6B7077 : 0xFF6A7280, dull ? mat : Material.STEEL,
                    0xFF7A4C2A, wood, t == Tier.NETHERITE ? 0xFFD9A441 : t == Tier.GOLD ? 0xFFB0432F : 0xFF8A5A34, t == Tier.NETHERITE ? Material.GOLD : leather, gem, gemMat);
            case KATANA -> new Kit(s, t, base, mat, edge, edgeMat, 0xFF23252B, new Material(0.85f, 0.55f, 0f, 0.15f, Grain.HAMMERED, 0.7f),
                    switch (t) {
                        case WOOD -> 0xFF4B6B3A;
                        case STONE -> 0xFF3B4454;
                        case COPPER -> 0xFF1F5A54;
                        case IRON -> 0xFF23314F;
                        case GOLD -> 0xFF8C1F2C;
                        case DIAMOND -> 0xFF1C4C78;
                        case NETHERITE -> 0xFF3A1519;
                        default -> 0xFF1F4A48;
                    }, cloth, 0xFFE3B24C, Material.GOLD.withGloss(0.75f), gem, gemMat);
            case ROYAL -> new Kit(s, t, base, mat, edge, edgeMat, dull ? 0xFFB98A3C : 0xFFE2A93A, Material.GOLD.withGloss(0.72f),
                    switch (t) {
                        case WOOD -> 0xFF2F5C36;
                        case STONE, IRON -> 0xFF1E3A8A;
                        case COPPER -> 0xFF14595A;
                        case GOLD -> 0xFF7A1530;
                        case DIAMOND -> 0xFF3B2380;
                        case NETHERITE -> 0xFF5A1020;
                        default -> 0xFF1E3A8A;
                    }, cloth.withRim(0.6f), 0xFFFFCF5E, Material.GOLD, gem, gemMat);
            case NEON -> new Kit(s, t, 0xFF2A2F3B, new Material(0.7f, 0.70f, 0f, 0.25f, Grain.CARBON, 0.8f), neon, new Material(0f, 0.2f, 0.95f, 0f),
                    0xFF181B22, new Material(0.5f, 0.55f, 0f, 0.2f), 0xFF20242D, Material.RUBBER.grain(Grain.KNURL), neon, new Material(0f, 0.2f, 0.95f, 0f), neon,
                    new Material(0f, 0.4f, 0.9f, 0.3f));
            case CRYSTAL -> {
                int c = switch (t) {
                    case WOOD -> 0xFFF0A24A;
                    case STONE -> 0xFFA9A3B8;
                    case COPPER -> 0xFFFF8A5C;
                    case IRON -> 0xFFB4CCE8;
                    case GOLD -> 0xFFFFD040;
                    case DIAMOND -> 0xFF52E6EE;
                    case NETHERITE -> 0xFF7B4FC9;
                    case PRISMARINE -> 0xFF5FE8BE;
                    case CORE -> 0xFF8FB4FF;
                };
                yield new Kit(s, t, c, new Material(0.22f, 0.98f, 0.10f, 0.5f, Grain.CRYSTAL, 1.4f), Colors.brighten(c, 0.75f), new Material(0.2f, 1f, 0.25f, 0.4f),
                        0xFFDDE5EE, Material.CHROME, Colors.darken(c, 0.62f), leather, 0xFFE6EDF5, Material.CHROME, Colors.brighten(c, 0.2f), Material.GEM.withEmissive(0.6f));
            }
            case RUNIC -> new Kit(s, t, Colors.lerp(base, 0xFF3C424E, dull ? 0.35f : 0.42f), dull ? mat : new Material(0.9f, 0.62f, 0f, 0.2f, Grain.DAMASCUS, 1.1f), edge, edgeMat,
                    0xFF3A3F4B, new Material(0.85f, 0.55f, 0f, 0.15f, Grain.HAMMERED, 0.8f), 0xFF4A3226, leather, neon, new Material(0f, 0.2f, 0.9f, 0f), neon, Material.GEM.withEmissive(0.42f));
        };
    }

    public static void build(Mesh m, Kind kind, Style style, Tier tier) {
        Kit k = kit(style, tier);
        switch (kind) {
            case SWORD -> sword(m, k);
            case AXE -> axe(m, k);
            case PICKAXE -> pickaxe(m, k);
            case STAR_WAND -> StarWand.build(m);
            case SHOVEL -> shovel(m, k);
            case HOE -> hoe(m, k);
            case MACE -> mace(m, k);
            case SPEAR -> spear(m, k);
            case TRIDENT -> trident(m, k);
            case BOW -> bowFrame(m, k);
            case CROSSBOW -> crossbowStock(m, k);
            case SHIELD -> shield(m, k);
        }
    }

    // ------------------------------------------------------------------ shared parts

    private static final Material HALO = Material.GLOW.grain(Grain.HALO);

    static void glowLine(Mesh m, float[][] path, int along, int color, float haloWidth) {
        m.mat(new Material(0f, 0.2f, 1f, 0f)).tube(path, along, 8, Colors.brighten(color, 0.30f));
        float[][] h = new float[path.length][];
        for (int i = 0; i < path.length; i++) {
            h[i] = new float[]{path[i][0], path[i][1], path[i][2], path[i][3] + haloWidth};
        }
        m.mat(HALO).tube(h, along, 12, 0x58000000 | color & 0xFFFFFF);
    }

    static void glowLine(Mesh m, float x0, float y0, float x1, float y1, float z, float r, int color) {
        for (int s = -1; s <= 1; s += 2) {
            glowLine(m, new float[][]{{x0, y0, s * z, r}, {x1, y1, s * z, r}}, 4, color, 0.42f);
        }
    }

    static void collar(Mesh m, Material mat, int color, float y, float r, float bulge, float h) {
        m.mat(mat).lathe(0, 0, new float[][]{{r, y - h}, {r + bulge, y - h * 0.55f}, {r + bulge, y + h * 0.55f}, {r, y + h}}, 26, color);
    }

    static void gem(Mesh m, Kit k, float x, float y, float z, float rx, float ry) {
        for (int s = -1; s <= 1; s += 2) {
            m.mat(k.trimMat).torusZ(x, y, s * z, (rx + ry) / 2 + 0.06f, 0.10f, 26, 8, k.style == Style.NEON ? k.dark : k.trim);
            m.mat(k.gemMat).ellipsoid(x, y, s * z, rx, ry, Math.min(rx, ry) * 0.55f, 22, k.gem);
        }
    }

    /** A handle between two heights in the style's way of binding. */
    static void grip(Mesh m, Kit k, float y0, float y1, float r) {
        float len = y1 - y0;
        switch (k.style) {
            case CLASSIC, RUNIC -> {
                Shapes.body(m.mat(k.gripMat), new float[][]{Shapes.row(y0, r * 0.92f, r * 0.9f), Shapes.row(y0 + len * 0.45f, r * 1.12f, r * 1.05f), Shapes.row(y1, r * 0.95f, r * 0.92f)}, 8, 24, k.grip);
                if (k.style == Style.CLASSIC) {
                    Shapes.wrap(m.mat(new Material(0f, 0.32f, 0f, 0.15f, Grain.LEATHER, 0.8f)), y0 + len * 0.12f, y1 - len * 0.12f, r * 1.08f, r * 1.04f, Math.max(3, Math.round(len / 0.72f)), r * 0.14f,
                            i -> Colors.darken(0xFF6B3F22, 0.06f * (i % 2)));
                } else {
                    Shapes.coil(m.mat(k.darkMat), y0 + 0.2f, y1 - 0.2f, r * 1.12f, r * 1.06f, r * 0.13f, len / 1.25f, k.dark);
                }
            }
            case KATANA -> {
                Shapes.body(m.mat(new Material(0f, 0.35f, 0f, 0.1f, Grain.RAYSKIN, 0.8f)), new float[][]{Shapes.row(y0, r * 0.95f, r), Shapes.row((y0 + y1) / 2, r * 0.9f, r * 0.96f), Shapes.row(y1, r * 0.95f, r)}, 6, 24, 0xFFE8E0CE);
                Shapes.diamondWrap(m.mat(k.gripMat), y0 + 0.1f, y1 - 0.1f, r, r * 1.06f, Math.max(4, Math.round(len * 1.35f)), 0.62f, r * 0.26f, k.grip);
            }
            case ROYAL -> {
                Shapes.body(m.mat(k.gripMat), new float[][]{Shapes.row(y0, r * 0.95f, r * 0.95f), Shapes.row((y0 + y1) / 2, r * 1.15f, r * 1.12f), Shapes.row(y1, r * 0.95f, r * 0.95f)}, 8, 24, k.grip);
                Shapes.coil(m.mat(k.trimMat), y0 + 0.15f, y1 - 0.15f, r * 1.12f, r * 1.1f, r * 0.10f, len / 1.0f, k.trim);
            }
            case NEON -> {
                Shapes.body(m.mat(k.gripMat), new float[][]{Shapes.row(y0, 0, 0, r, r, 3f), Shapes.row((y0 + y1) / 2, 0, 0, r * 1.08f, r * 1.08f, 3f), Shapes.row(y1, 0, 0, r, r, 3f)}, 6, 28, k.grip);
                for (float y = y0 + 0.6f; y < y1 - 0.3f; y += 1.5f) {
                    m.mat(k.trimMat).lathe(0, 0, new float[][]{{r * 1.06f, y - 0.09f}, {r * 1.18f, y}, {r * 1.06f, y + 0.09f}}, 24, k.trim);
                }
            }
            case CRYSTAL -> {
                Shapes.body(m.mat(k.gripMat), new float[][]{Shapes.row(y0, r * 0.95f, r * 0.95f), Shapes.row((y0 + y1) / 2, r * 1.1f, r * 1.06f), Shapes.row(y1, r * 0.95f, r * 0.95f)}, 8, 24, k.grip);
                Shapes.coil(m.mat(k.trimMat), y0 + 0.15f, y1 - 0.15f, r * 1.08f, r * 1.05f, r * 0.12f, len / 1.5f, k.trim);
            }
        }
    }

    /** A long tool handle from y0 to y1: bare shaft with a bound grip near the bottom. */
    static void shaft(Mesh m, Kit k, float y0, float y1, float r, float gripFrom, float gripTo) {
        Material mat = switch (k.style) {
            case NEON -> k.darkMat;
            case CRYSTAL -> Material.CHROME.withGloss(0.9f);
            case ROYAL -> new Material(0f, 0.8f, 0f, 0.15f, Grain.WOOD, 1.2f);
            default -> new Material(0f, 0.45f, 0f, 0.12f, Grain.WOOD, 1f);
        };
        int c = switch (k.style) {
            case NEON -> k.dark;
            case CRYSTAL -> 0xFFC6D0DB;
            case ROYAL -> 0xFF5A2D1C;
            case KATANA -> 0xFF3A2A22;
            case RUNIC -> 0xFF4C3A31;
            default -> 0xFF865631;
        };
        float bend = k.style == Style.CLASSIC || k.style == Style.RUNIC ? 0.10f : 0f;
        Shapes.body(m.mat(mat), new float[][]{Shapes.row(y0, 0, 0, r * 1.12f, r * 1.05f, 2.3f), Shapes.row(y0 + (y1 - y0) * 0.3f, bend, 0, r * 0.94f, r * 0.9f, 2.3f),
                Shapes.row(y0 + (y1 - y0) * 0.7f, -bend, 0, r * 0.94f, r * 0.9f, 2.3f), Shapes.row(y1, 0, 0, r, r * 0.95f, 2.3f)}, 8, 22, c);
        grip(m, k, gripFrom, gripTo, r * 1.02f);
        collar(m, k.style == Style.NEON ? k.darkMat : k.style == Style.CLASSIC ? k.darkMat : k.trimMat, k.style == Style.NEON ? 0xFF3A404E : k.style == Style.CLASSIC ? k.dark : k.trim, gripTo + 0.1f, r, r * 0.35f, 0.22f);
        // Butt cap.
        Material capMat = k.style == Style.CLASSIC || k.style == Style.RUNIC || k.style == Style.KATANA ? k.darkMat : k.trimMat;
        int cap = capMat == k.darkMat ? k.dark : k.trim;
        if (k.style == Style.CRYSTAL) {
            KnifeModels.shard(m.mat(k.mainMat), 0, y0 + 0.5f, 0, r * 1.25f, -2.0f, 0, 0, 6, k.main);
        }
        m.mat(capMat).lathe(0, 0, new float[][]{{0.02f, y0 - 0.45f}, {r * 0.8f, y0 - 0.38f}, {r * 1.32f, y0 - 0.05f}, {r * 1.32f, y0 + 0.5f}, {r * 1.05f, y0 + 0.7f}}, 24, cap);
    }

    /** A faceted spike along a path of {x, y, half width, half thickness} in the XY plane. */
    static void beak(Mesh m, float[][] path, int steps, Material mat, Mesh.Paint paint) {
        Material keep = m.mat();
        m.mat(mat);
        // Eight-sided section with a flat face, so it shows a crisp bevel on both sides.
        float[][] sec = {{1f, 0.28f}, {0.52f, 1f}, {-0.52f, 1f}, {-1f, 0.28f}, {-1f, -0.28f}, {-0.52f, -1f}, {0.52f, -1f}, {1f, -0.28f}};
        for (int f = 0; f < 8; f++) {
            float[] a = sec[f], b = sec[(f + 1) % 8];
            m.surface(1, steps, paint, (u, v, o) -> {
                float t = Math.max(0f, Math.min(1f, v));
                float[] p = Mesh.spline(path, t), q = Mesh.spline(path, Math.min(1f, t + 0.01f)), r = Mesh.spline(path, Math.max(0f, t - 0.01f));
                float dx = q[0] - r[0], dy = q[1] - r[1], l = Math.max(1e-6f, (float) Math.sqrt(dx * dx + dy * dy));
                float w = (a[0] + (b[0] - a[0]) * u) * Math.max(0.004f, p[2]), z = (a[1] + (b[1] - a[1]) * u) * Math.max(0.004f, p[3]);
                o.set(p[0] - dy / l * w, p[1] + dx / l * w, z);
            });
        }
        m.mat(keep);
    }

    /** A cord knot with a skirt of fine threads hanging towards the butt. */
    static void tassel(Mesh m, float y, float r, float len, int color) {
        Material cord = new Material(0f, 0.25f, 0f, 0.35f, Grain.CLOTH, 0.4f);
        m.mat(cord).lathe(0, 0, new float[][]{{r, y + 0.4f}, {r + 0.26f, y + 0.12f}, {r + 0.26f, y - 0.14f}, {r + 0.02f, y - 0.4f}}, 20, Colors.brighten(color, 0.12f));
        m.mat(cord).lathe(0, 0, new float[][]{{r + 0.04f, y - 0.3f}, {r + 0.12f, y - len * 0.5f}, {r + 0.22f, y - len * 0.86f}}, 20, Colors.darken(color, 0.25f));
        int n = 20;
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            float c = (float) Math.cos(a), s = (float) Math.sin(a), l = len * (0.88f + 0.14f * (float) Math.sin(i * 2.7f)), e = r + 0.34f + 0.12f * (float) Math.sin(i * 1.9f + 1);
            m.mat(cord).tube(new float[][]{{c * (r + 0.05f), y - 0.3f, s * (r + 0.05f), 0.10f}, {c * (r + 0.24f), y - l * 0.5f, s * (r + 0.24f), 0.13f}, {c * e, y - l, s * e, 0.05f}}, 7, 6,
                    i % 2 == 0 ? color : Colors.darken(color, 0.10f));
        }
    }

    static Finish finish(Kit k) {
        return new Finish(k.paint(0f), k.mainMat, k.edge, k.grip, k.gripMat, k.trim, k.trimMat, k.dark, k.darkMat);
    }

    /** Glowing angular letters along the middle of a blade. */
    static void runes(Mesh m, Kit k, float x, float y0, float y1, float z, float size) {
        float[][][] shapes = {
                {{0, 0, 0, 1}, {0, 1, 0.5f, 0.65f}, {0, 0.55f, 0.5f, 0.2f}},
                {{-0.3f, 0, 0, 1}, {0, 1, 0.3f, 0}, {-0.15f, 0.4f, 0.15f, 0.4f}},
                {{0, 0, 0, 1}, {-0.35f, 0.7f, 0.35f, 0.3f}},
                {{-0.25f, 0, -0.25f, 1}, {-0.25f, 1, 0.25f, 0.5f}, {0.25f, 0.5f, 0.25f, 0}},
                {{0, 0, 0, 1}, {0, 1, 0.35f, 0.7f}, {0, 0.7f, -0.35f, 1f}}};
        int n = Math.max(1, Math.round((y1 - y0) / (size * 1.5f)));
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < n; i++) {
                float y = y0 + (y1 - y0) * i / n;
                for (float[] l : shapes[(i * 2 + 1) % shapes.length]) {
                    m.mat(new Material(0f, 0.2f, 1f, 0f)).capsule(x + l[0] * size, y + l[1] * size, s * z, x + l[2] * size, y + l[3] * size, s * z, 0.085f, 6, Colors.brighten(k.gem, 0.25f));
                }
            }
            m.mat(HALO).tube(new float[][]{{x, y0 - 0.3f, s * z * 0.6f, 0.3f}, {x, (y0 + y1) / 2, s * z * 0.6f, size * 0.95f}, {x, y1, s * z * 0.6f, 0.3f}}, 14, 12, 0x38000000 | k.gem & 0xFFFFFF);
        }
    }

    // ------------------------------------------------------------------ sword

    static void sword(Mesh m, Kit k) {
        Finish f = finish(k);
        switch (k.style) {
            case CLASSIC -> {
                grip(m, k, 2.0f, 5.9f, 0.62f);
                m.mat(k.darkMat).lathe(0, 0, new float[][]{{0.02f, 0.35f}, {0.7f, 0.5f}, {1.02f, 1.05f}, {0.86f, 1.6f}, {0.6f, 1.95f}, {0.6f, 2.15f}}, 26, k.dark);
                float[][] half = {{0, 5.7f}, {1.2f, 5.75f}, {2.6f, 5.5f}, {3.6f, 5.75f}, {3.9f, 6.35f}, {3.4f, 6.85f}, {2.4f, 6.75f}, {1.2f, 6.95f}, {0, 7.3f}};
                KnifeModels.plate(m, k.darkMat, Shapes.smooth(Shapes.mirrored(half), 3), -0.62f, 0.62f, 0.22f, k.dark);
                gem(m, k, 0, 6.4f, 0.62f, 0.42f, 0.42f);
                KnifeModels.doubleEdged(m, up(6.9f, 15.2f), side(6.9f, 15.2f, t -> (1.55f - 0.25f * t) * tip(t, 0.80f, 1.25f)), 0.56f, 0.62f, 0.24f, 0.60f, 56, f);
            }
            case KATANA -> {
                grip(m, k, 1.4f, 6.0f, 0.60f);
                m.mat(k.trimMat).lathe(0, 0, new float[][]{{0.05f, 0.5f}, {0.55f, 0.6f}, {0.80f, 0.95f}, {0.80f, 1.5f}, {0.68f, 1.62f}}, 26, k.trim);
                Mesh g = m.transformed(q -> q.translate(0, 6.25f, 0).rotateX((float) Math.PI / 2));
                float[][] disc = new float[56][];
                for (int i = 0; i < 56; i++) {
                    double a = Math.PI * 2 * i / 56;
                    float r = 1.72f + 0.14f * (float) Math.pow(Math.abs(Math.cos(a * 2)), 0.7);
                    disc[i] = new float[]{(float) Math.cos(a) * r, (float) Math.sin(a) * r};
                }
                KnifeModels.plate(g, k.darkMat, disc, -0.20f, 0.20f, 0.12f, k.dark);
                g.mat(k.trimMat).torusZ(0, 0, 0, 1.66f, 0.13f, 44, 8, k.trim);
                m.mat(k.trimMat).roundedBox(-0.60f, 6.4f, -0.42f, 0.60f, 7.45f, 0.42f, 0.12f, 3, k.trim);
                Blade.Curve spine = (t, o) -> {
                    o[0] = 0.62f - 1.35f * t * t + 0.35f * t;
                    o[1] = 7.2f + 15.4f * t;
                };
                Blade.Curve edge = (t, o) -> {
                    float w = 1.24f - 0.22f * t;
                    o[0] = 0.62f - 1.35f * t * t + 0.35f * t - w * (1 - (float) Math.pow(Math.max(0f, (t - 0.90f) / 0.10f), 1.7));
                    o[1] = 7.2f + 15.4f * t;
                };
                Blade.Along wave = t -> 0.68f + 0.05f * (float) Math.sin(t * 60) + 0.03f * (float) Math.sin(t * 27 + 1);
                new Blade(spine, edge, t -> 0.36f * (1 - 0.25f * t) * (1 - 0.7f * KnifeModels.smooth(0.93f, 1f, t))).steps(96)
                        .start(0f, 0.35f).to(0.10f, 0.86f, k.mainMat, k.paint(0.12f)).to(0.34f, 1f, k.mainMat, k.paint(0f))
                        .to(wave, t -> 1f - (wave.at(t) - 0.34f) * 1.36f, k.mainMat, 2, k.paint(-0.08f))
                        .to(1f, 0f, k.edgeMat.withGloss(Math.min(0.78f, k.edgeMat.gloss())), (u, v) -> Colors.lerp(Colors.lerp(k.edge, k.main, 0.35f), k.edge, u)).draw(m);
            }
            case ROYAL -> {
                grip(m, k, 2.2f, 5.6f, 0.60f);
                m.mat(k.trimMat).lathe(0, 0, new float[][]{{0.62f, 1.95f}, {0.9f, 2.05f}, {0.9f, 2.3f}, {0.6f, 2.45f}}, 26, k.trim);
                m.mat(k.gemMat).ellipsoid(0, 1.05f, 0, 0.78f, 0.86f, 0.72f, 26, k.gem);
                for (int i = 0; i < 4; i++) {
                    m.rotatedY(i * 90f + 45f, 0, 0).mat(k.trimMat).tube(new float[][]{{0.55f, 2.0f, 0, 0.15f}, {0.92f, 1.2f, 0, 0.13f}, {0.62f, 0.35f, 0, 0.12f}, {0f, 0.08f, 0, 0.12f}}, 14, 8, k.trim);
                }
                for (int s = -1; s <= 1; s += 2) {
                    // Swept quillons that curl over, with feathers behind them.
                    m.mat(k.trimMat).tube(new float[][]{{0, 6.2f, 0, 0.62f}, {s * 1.4f, 5.95f, 0, 0.46f}, {s * 2.9f, 6.5f, 0, 0.36f}, {s * 3.7f, 7.7f, 0, 0.28f}, {s * 3.1f, 8.5f, 0, 0.20f}, {s * 2.5f, 8.0f, 0, 0.17f}}, 34, 14, k.trim);
                    m.mat(k.trimMat).sphere(s * 2.5f, 7.95f, 0, 0.30f, 16, k.trim);
                    for (int i = 0; i < 3; i++) {
                        beak(m, new float[][]{{s * (0.9f + i * 0.65f), 6.3f, 0.36f, 0.22f}, {s * (1.2f + i * 0.75f), 7.3f + i * 0.1f, 0.42f, 0.18f}, {s * (1.35f + i * 0.85f), 8.6f - i * 0.42f, 0.02f, 0.03f}}, 10, k.darkMat, (u, v) -> k.dark);
                    }
                }
                KnifeModels.plate(m, k.trimMat, Shapes.smooth(Shapes.mirrored(new float[][]{{0, 5.3f}, {0.9f, 5.6f}, {1.15f, 6.5f}, {0.8f, 7.6f}, {0, 8.8f}}), 4), -0.68f, 0.68f, 0.22f, k.trim);
                gem(m, k, 0, 6.55f, 0.66f, 0.56f, 0.74f);
                KnifeModels.doubleEdged(m, up(6.8f, 15.6f), side(6.8f, 15.6f, t -> (1.45f + 0.45f * (float) Math.sin(t * Math.PI * 1.15f) - 0.25f * t) * tip(t, 0.74f, 1.4f)), 0.58f, 0.64f, 0.26f, 0.66f, 64, f);
                // Gold inlay up the fuller.
                for (int s = -1; s <= 1; s += 2) {
                    m.mat(k.trimMat).tube(new float[][]{{0, 8.2f, s * 0.36f, 0.16f}, {0, 12.5f, s * 0.34f, 0.12f}, {0, 16.6f, s * 0.30f, 0.03f}}, 20, 8, k.trim);
                    for (int i = 0; i < 3; i++) {
                        float y = 9.6f + i * 1.7f;
                        for (int q = -1; q <= 1; q += 2) {
                            m.tube(new float[][]{{0, y, s * 0.45f, 0.10f}, {q * 0.5f, y + 0.35f, s * 0.60f, 0.09f}, {q * 0.55f, y + 0.9f, s * 0.58f, 0.03f}}, 10, 7, k.trim);
                        }
                    }
                }
            }
            case NEON -> {
                grip(m, k, 1.6f, 5.7f, 0.62f);
                KnifeModels.plate(m, k.darkMat, Shapes.rounded(new float[][]{{-0.8f, 0.4f}, {0.8f, 0.4f}, {1.0f, 1.1f}, {0.7f, 1.8f}, {-0.7f, 1.8f}, {-1.0f, 1.1f}}, 0.15f, 2), -0.75f, 0.75f, 0.18f, 0xFF343A48);
                glowLine(m, -0.45f, 1.1f, 0.45f, 1.1f, 0.76f, 0.12f, k.trim);
                float[][] guard = Shapes.mirrored(new float[][]{{0, 5.4f}, {1.6f, 5.5f}, {3.5f, 6.6f}, {3.2f, 7.4f}, {1.9f, 7.0f}, {1.3f, 7.6f}, {0, 7.6f}});
                m.mat(k.darkMat).extrudeBevel(guard, -0.70f, 0.70f, 0.18f, 0xFF2E3441, 0xFF596176, k.dark);
                for (int q = -1; q <= 1; q += 2) {
                    glowLine(m, q * 1.1f, 6.15f, q * 3.0f, 6.95f, 0.70f, 0.10f, k.trim);
                }
                // Split blade: two dark rails around a core of light.
                for (int q = -1; q <= 1; q += 2) {
                    int d = q;
                    Blade.Curve in = (t, o) -> {
                        o[0] = d * 0.42f * tip(t, 0.86f, 1f);
                        o[1] = 7.3f + 14.6f * t + 0.6f * t;
                    };
                    Blade.Curve out = (t, o) -> {
                        o[0] = d * (1.62f - 0.25f * t) * tip(t, 0.82f, 1.1f);
                        o[1] = 7.3f + 14.6f * t + 0.6f * t;
                    };
                    new Blade(in, out, t -> 0.46f * (1 - 0.25f * t)).steps(48).start(0f, 0.8f).to(0.14f, 1f, k.mainMat, k.paint(0.1f)).to(0.60f, 1f, k.mainMat, k.paint(0f))
                            .to(0.82f, 0.45f, k.darkMat, 0xFF4A5266).to(1f, 0f, k.edgeMat, k.edge).draw(m);
                }
                m.mat(new Material(0f, 0.2f, 1f, 0f, Grain.FLOW, 1f)).tube(new float[][]{{0, 7.3f, 0, 0.34f}, {0, 14f, 0, 0.30f}, {0, 20.2f, 0, 0.12f}}, 30, 12, k.edge);
                m.mat(HALO).tube(new float[][]{{0, 7f, 0, 1.3f}, {0, 14f, 0, 2.0f}, {0, 21f, 0, 0.7f}}, 24, 16, 0x40000000 | k.edge & 0xFFFFFF);
            }
            case CRYSTAL -> {
                grip(m, k, 1.9f, 5.7f, 0.58f);
                KnifeModels.shard(m.mat(k.mainMat), 0, 1.7f, 0, 0.72f, -1.6f, 0, 0, 6, k.main);
                collar(m, k.trimMat, k.trim, 1.85f, 0.62f, 0.26f, 0.32f);
                m.mat(k.trimMat).lathe(0, 0, new float[][]{{0.6f, 5.4f}, {1.0f, 5.75f}, {1.12f, 6.3f}, {0.95f, 6.9f}, {0.6f, 7.2f}}, 26, k.trim);
                for (int s = -1; s <= 1; s += 2) {
                    KnifeModels.shard(m.mat(k.mainMat), s * 0.5f, 6.2f, 0, 0.60f, 3.4f, -s * 1.15f, 0, 6, k.main);
                    KnifeModels.shard(m, s * 0.5f, 6.0f, 0, 0.42f, 2.1f, -s * 1.85f, 0, 5, Colors.darken(k.main, 0.15f));
                    KnifeModels.shard(m, s * 0.5f, 6.7f, 0.1f, 0.38f, 2.5f, -s * 0.6f, 0.08f, 5, Colors.brighten(k.main, 0.25f));
                }
                KnifeModels.doubleEdged(m, up(6.9f, 15.4f), side(6.9f, 15.4f, t -> (1.75f - 0.5f * t - 0.26f * ((t * 4.2f) % 1f) + 0.1f) * tip(t, 0.80f, 1.2f)), 0.64f, 0.58f, 0f, 0f, 90, f);
                m.mat(HALO).tube(new float[][]{{0, 7f, 0, 1.1f}, {0, 14f, 0, 1.5f}, {0, 21f, 0, 0.5f}}, 20, 14, 0x26000000 | k.main & 0xFFFFFF);
            }
            case RUNIC -> {
                grip(m, k, 2.0f, 5.7f, 0.64f);
                KnifeModels.plate(m, k.darkMat, Shapes.circle(0, 1.05f, 1.05f, 1.05f, 6), -0.66f, 0.66f, 0.22f, k.dark);
                gem(m, k, 0, 1.05f, 0.64f, 0.44f, 0.44f);
                float[][] guard = Shapes.mirrored(new float[][]{{0, 5.4f}, {1.4f, 5.5f}, {3.2f, 5.1f}, {4.0f, 5.7f}, {3.7f, 7.2f}, {2.7f, 6.7f}, {1.6f, 7.0f}, {0.8f, 7.9f}, {0, 8.3f}});
                m.mat(k.darkMat).extrudeBevel(guard, -0.72f, 0.72f, 0.18f, k.dark, Colors.brighten(k.dark, 0.35f), Colors.darken(k.dark, 0.2f));
                gem(m, k, 0, 6.5f, 0.70f, 0.42f, 0.52f);
                KnifeModels.doubleEdged(m, up(7.2f, 15.2f), side(7.2f, 15.2f, t -> (1.95f - 0.35f * t) * tip(t, 0.82f, 1.05f)), 0.62f, 0.68f, 0.42f, 0.70f, 60, f);
                runes(m, k, 0, 8.8f, 16.6f, 0.36f, 0.85f);
            }
        }
    }

    static Blade.Curve up(float y0, float len) {
        return (t, o) -> {
            o[0] = 0;
            o[1] = y0 + len * t;
        };
    }

    static Blade.Curve side(float y0, float len, Blade.Along w) {
        return (t, o) -> {
            o[0] = w.at(t);
            o[1] = y0 + len * t;
        };
    }

    /** Width factor that runs to a point from t = a on. */
    static float tip(float t, float a, float round) {
        return t <= a ? 1f : 1f - (float) Math.pow((t - a) / (1 - a), round);
    }

    // ------------------------------------------------------------------ axe

    static Blade axeBlade(Kit k, Blade.Curve back, Blade.Curve edge, float thick, float bevelFrom) {
        return new Blade(back, edge, t -> thick).steps(28).ends()
                .start(0f, 1f)
                .to(0.30f, 0.82f, k.mainMat, k.paint(-0.10f))
                .to(bevelFrom, 0.62f, k.mainMat, k.paint(0f))
                .to(0.88f, 0.20f, k.mainMat, k.paint(0.14f))
                .to(1f, 0f, k.edgeMat, k.edge);
    }

    static void axe(Mesh m, Kit k) {
        float hy = 15.6f;
        shaft(m, k, 1.2f, 18.0f, 0.56f, 1.9f, 6.2f);
        Blade.Curve back = KnifeModels.curve(new float[]{-0.5f, hy - 1.55f}, new float[]{-0.5f, hy}, new float[]{-0.5f, hy + 1.55f});
        switch (k.style) {
            case CLASSIC, RUNIC -> {
                boolean runic = k.style == Style.RUNIC;
                Blade.Curve edge = runic ? KnifeModels.curve(new float[]{-4.4f, hy - 5.0f}, new float[]{-5.9f, hy - 2.4f}, new float[]{-6.5f, hy}, new float[]{-6.1f, hy + 2.0f}, new float[]{-4.9f, hy + 3.8f})
                        : KnifeModels.curve(new float[]{-4.9f, hy - 3.6f}, new float[]{-6.0f, hy - 1.7f}, new float[]{-6.2f, hy + 0.2f}, new float[]{-5.8f, hy + 1.9f}, new float[]{-4.7f, hy + 3.2f});
                axeBlade(k, back, edge, 0.72f, 0.58f).draw(m);
                KnifeModels.plate(m, k.mainMat, Shapes.rounded(new float[][]{{-0.9f, hy - 1.7f}, {1.0f, hy - 1.5f}, {1.0f, hy + 1.5f}, {-0.9f, hy + 1.7f}}, 0.3f, 3), -0.86f, 0.86f, 0.20f, Colors.darken(k.main, 0.12f));
                KnifeModels.plate(m, k.mainMat, Shapes.rounded(new float[][]{{0.8f, hy - 1.0f}, {2.4f, hy - 1.15f}, {2.6f, hy}, {2.4f, hy + 1.15f}, {0.8f, hy + 1.0f}}, 0.25f, 3), -0.70f, 0.70f, 0.20f, k.main);
                collar(m, k.darkMat, k.dark, hy - 2.1f, 0.6f, 0.28f, 0.35f);
                m.mat(k.darkMat).lathe(0, 0, new float[][]{{0.6f, hy + 1.6f}, {0.72f, hy + 2.0f}, {0.6f, hy + 2.5f}, {0.02f, hy + 2.8f}}, 22, k.dark);
                Shapes.pin(m.mat(k.darkMat), 0, hy, 0.88f, 0.26f, k.dark);
                if (runic) {
                    gem(m, k, 0, hy, 0.86f, 0.52f, 0.62f);
                    runes(m.moved(-3.0f, 0, 0), k, 0, hy - 1.3f, hy + 1.6f, 0.52f, 0.95f);
                }
            }
            case KATANA -> {
                // A crescent held by a pierced neck, with a red cord.
                Blade.Curve b2 = KnifeModels.curve(new float[]{-2.9f, hy - 3.9f}, new float[]{-2.5f, hy - 1.6f}, new float[]{-2.4f, hy}, new float[]{-2.7f, hy + 1.6f}, new float[]{-3.4f, hy + 3.6f});
                Blade.Curve edge = KnifeModels.curve(new float[]{-3.6f, hy - 5.0f}, new float[]{-5.6f, hy - 2.5f}, new float[]{-6.2f, hy}, new float[]{-5.8f, hy + 2.2f}, new float[]{-4.2f, hy + 4.6f});
                axeBlade(k, b2, edge, 0.46f, 0.5f).draw(m);
                KnifeModels.plate(m, k.darkMat, Shapes.smooth(new float[][]{{-3.3f, hy + 1.2f}, {-3.3f, hy - 1.2f}, {-1.6f, hy - 0.7f}, {0.6f, hy - 1.3f}, {0.6f, hy + 1.3f}, {-1.6f, hy + 0.7f}}, 5), -0.52f, 0.52f, 0.18f, k.dark);
                m.mat(k.trimMat).lathe(0, 0, new float[][]{{0.6f, hy - 1.9f}, {0.95f, hy - 1.6f}, {0.95f, hy + 1.6f}, {0.6f, hy + 1.9f}, {0.5f, hy + 2.6f}, {0.02f, hy + 3.2f}}, 24, k.trim);
                beak(m, new float[][]{{0.7f, hy, 0.5f, 0.42f}, {1.8f, hy + 0.1f, 0.34f, 0.3f}, {3.1f, hy - 0.6f, 0.01f, 0.01f}}, 12, k.mainMat, k.paint(0f));
                tassel(m, hy - 2.1f, 0.62f, 2.6f, 0xFFC22F36);
            }
            case ROYAL -> {
                Blade.Curve edge = KnifeModels.curve(new float[]{-3.4f, hy - 4.3f}, new float[]{-5.6f, hy - 2.4f}, new float[]{-6.3f, hy}, new float[]{-5.6f, hy + 2.4f}, new float[]{-3.4f, hy + 4.3f});
                Blade.Curve b2 = KnifeModels.curve(new float[]{-1.4f, hy - 1.7f}, new float[]{-0.8f, hy - 0.9f}, new float[]{-0.6f, hy}, new float[]{-0.8f, hy + 0.9f}, new float[]{-1.4f, hy + 1.7f});
                axeBlade(k, b2, edge, 0.66f, 0.56f).draw(m);
                Mesh back2 = m.scaled(-0.62f, 0.62f, 0.9f, 0, hy, 0);
                axeBlade(k, b2, edge, 0.66f, 0.56f).draw(back2);
                m.mat(k.trimMat).lathe(0, 0, new float[][]{{0.62f, hy - 2.7f}, {1.0f, hy - 2.3f}, {0.86f, hy - 1.5f}, {1.15f, hy}, {0.86f, hy + 1.5f}, {1.0f, hy + 2.2f}, {0.55f, hy + 2.8f}, {0.5f, hy + 3.3f}, {0.02f, hy + 5.0f}}, 26, k.trim);
                gem(m, k, 0, hy, 1.05f, 0.60f, 0.72f);
                for (int s = -1; s <= 1; s += 2) {
                    for (int q = -1; q <= 1; q += 2) {
                        m.mat(k.trimMat).tube(new float[][]{{-1.2f, hy + q * 0.5f, s * 0.58f, 0.13f}, {-2.6f, hy + q * 1.2f, s * 0.50f, 0.13f}, {-3.8f, hy + q * 0.9f, s * 0.42f, 0.11f}, {-3.5f, hy + q * 0.2f, s * 0.46f, 0.09f}, {-2.9f, hy + q * 0.45f, s * 0.5f, 0.05f}}, 26, 8, k.trim);
                    }
                }
            }
            case NEON -> {
                float[][] head = {{1.6f, hy - 1.3f}, {1.9f, hy}, {1.6f, hy + 1.3f}, {-0.6f, hy + 1.6f}, {-3.6f, hy + 3.9f}, {-4.4f, hy + 3.7f}, {-3.2f, hy + 1.2f}, {-3.0f, hy - 0.6f}, {-4.6f, hy - 3.8f}, {-3.8f, hy - 4.1f}, {-0.6f, hy - 1.6f}};
                m.mat(k.mainMat).extrudeBevel(head, -0.66f, 0.66f, 0.18f, k.main, 0xFF5A6278, k.dark);
                // The cutting edge is a sheet of light held between the horns.
                Blade.Curve b2 = KnifeModels.curve(new float[]{-4.0f, hy + 3.6f}, new float[]{-3.4f, hy + 1.4f}, new float[]{-3.1f, hy - 0.3f}, new float[]{-3.5f, hy - 1.8f}, new float[]{-4.2f, hy - 3.8f});
                Blade.Curve edge = KnifeModels.curve(new float[]{-4.5f, hy + 4.2f}, new float[]{-6.0f, hy + 2.2f}, new float[]{-6.4f, hy}, new float[]{-6.0f, hy - 2.3f}, new float[]{-4.7f, hy - 4.5f});
                new Blade(b2, edge, t -> 0.26f).steps(24).ends().start(0f, 1f).to(0.6f, 0.7f, new Material(0f, 0.3f, 0.9f, 0.2f), Colors.darken(k.edge, 0.15f)).to(1f, 0f, new Material(0f, 0.2f, 1f, 0f), Colors.brighten(k.edge, 0.45f)).draw(m);
                float[][] h = new float[7][];
                for (int i = 0; i < 7; i++) {
                    float[] o = new float[2];
                    edge.at(i / 6f, o);
                    h[i] = new float[]{o[0] + 0.5f, o[1], 0, 1.2f - Math.abs(i - 3) * 0.22f};
                }
                m.mat(HALO).tube(h, 24, 14, 0x50000000 | k.edge & 0xFFFFFF);
                glowLine(m, 0.9f, hy - 0.9f, 0.9f, hy + 0.9f, 0.68f, 0.13f, k.trim);
                glowLine(m, -0.4f, hy + 0.7f, -2.7f, hy + 2.4f, 0.66f, 0.10f, k.trim);
                glowLine(m, -0.4f, hy - 0.7f, -2.7f, hy - 2.4f, 0.66f, 0.10f, k.trim);
                m.mat(k.darkMat).lathe(0, 0, new float[][]{{0.7f, hy - 2.0f}, {0.95f, hy - 1.7f}, {0.95f, hy + 1.7f}, {0.6f, hy + 2.2f}, {0.02f, hy + 2.4f}}, 24, 0xFF343A48);
            }
            case CRYSTAL -> {
                m.mat(k.trimMat).lathe(0, 0, new float[][]{{0.6f, hy - 2.3f}, {1.0f, hy - 1.9f}, {0.9f, hy}, {1.0f, hy + 1.9f}, {0.5f, hy + 2.4f}, {0.02f, hy + 2.6f}}, 26, k.trim);
                Blade.Curve edge = KnifeModels.lines(new float[]{-3.9f, hy - 4.6f, 0f}, new float[]{-5.7f, hy - 1.9f, 0.32f}, new float[]{-6.4f, hy + 0.4f, 0.55f}, new float[]{-5.7f, hy + 2.3f, 0.76f}, new float[]{-3.9f, hy + 4.4f, 1f});
                axeBlade(k, back, edge, 0.80f, 0.5f).steps(40).draw(m);
                m.mat(k.mainMat);
                KnifeModels.shard(m, 0.6f, hy, 0, 0.75f, 3.0f, -1.57f, 0, 6, k.main);
                KnifeModels.shard(m, 0.6f, hy + 0.7f, 0, 0.45f, 2.2f, -1.05f, 0, 5, Colors.brighten(k.main, 0.2f));
                KnifeModels.shard(m, 0.6f, hy - 0.7f, 0, 0.45f, 2.0f, -2.1f, 0, 5, Colors.darken(k.main, 0.12f));
                KnifeModels.shard(m, 0, hy + 2.0f, 0, 0.5f, 2.6f, 0, 0, 6, k.main);
                m.mat(HALO).ellipsoid(-3.0f, hy, 0, 3.6f, 4.2f, 1.6f, 22, 0x22000000 | k.main & 0xFFFFFF);
            }
        }
    }

    // ------------------------------------------------------------------ pickaxe, shovel, hoe

    static void socket(Mesh m, Kit k, float y, float h) {
        switch (k.style) {
            case NEON -> {
                m.mat(k.darkMat).roundedBox(-1.05f, y - h, -1.0f, 1.05f, y + h, 1.0f, 0.22f, 3, 0xFF343A48);
                glowLine(m, 0, y - h * 0.55f, 0, y + h * 0.55f, 1.0f, 0.15f, k.trim);
            }
            case CLASSIC -> {
                m.mat(k.darkMat).roundedBox(-0.95f, y - h, -0.95f, 0.95f, y + h, 0.95f, 0.25f, 3, k.dark);
                Shapes.pin(m.mat(k.mainMat), 0, y, 0.95f, 0.32f, k.main);
            }
            default -> {
                m.mat(k.style == Style.RUNIC ? k.darkMat : k.trimMat).lathe(0, 0, new float[][]{{0.6f, y - h * 1.2f}, {1.0f, y - h}, {0.92f, y - h * 0.4f}, {1.08f, y}, {0.92f, y + h * 0.4f}, {1.0f, y + h}, {0.5f, y + h * 1.35f}, {0.02f, y + h * 1.6f}}, 26,
                        k.style == Style.RUNIC ? k.dark : k.trim);
                gem(m, k, 0, y, 0.98f, 0.48f, 0.54f);
            }
        }
    }

    static void pickaxe(Mesh m, Kit k) {
        float hy = 16.6f;
        shaft(m, k, 1.2f, 18.2f, 0.54f, 1.9f, 6.2f);
        for (int s = -1; s <= 1; s += 2) {
            float end = k.style == Style.ROYAL ? 8.1f : 7.7f;
            float drop = k.style == Style.KATANA ? 4.6f : k.style == Style.NEON ? 3.4f : 3.9f;
            float[][] path = {{s * 0.3f, hy, 1.15f, 0.74f}, {s * 2.6f, hy - 0.10f, 0.98f, 0.62f}, {s * 5.2f, hy - 1.2f, 0.78f, 0.46f}, {s * (end - 0.5f), hy - drop * 0.72f, 0.46f, 0.30f}, {s * end, hy - drop, 0.02f, 0.02f}};
            if (k.style == Style.CRYSTAL) {
                m.mat(k.mainMat);
                KnifeModels.shard(m, s * 0.5f, hy, 0, 0.95f, 4.4f, -s * 1.72f, 0, 6, k.main);
                KnifeModels.shard(m, s * 3.4f, hy - 0.5f, 0, 0.78f, 5.4f, -s * 2.12f, 0, 6, Colors.brighten(k.main, 0.08f));
                KnifeModels.shard(m, s * 1.2f, hy + 0.3f, 0.15f, 0.42f, 2.2f, -s * 0.85f, 0.1f, 5, Colors.brighten(k.main, 0.3f));
            } else {
                int tipCol = k.style == Style.NEON ? k.main : k.edge;
                beak(m, path, 30, k.mainMat, (u, v) -> v > 0.80f ? Colors.lerp(k.main, tipCol, (v - 0.80f) / 0.12f) : Colors.darken(k.main, 0.10f * (1 - v)));
            }
            if (k.style == Style.NEON) {
                float[][] line = new float[8][];
                for (int i = 0; i < 8; i++) {
                    float[] p = Mesh.spline(path, 0.12f + i * 0.125f);
                    line[i] = new float[]{p[0], p[1] - p[2] - 0.02f, 0, 0.16f * (1 - i / 9f)};
                }
                glowLine(m, line, 26, k.edge, 0.5f);
                KnifeModels.shard(m.mat(new Material(0f, 0.2f, 1f, 0f)), s * (end - 1.0f), hy - drop * 0.80f, 0, 0.30f, 1.9f, -s * 2.35f, 0, 4, Colors.brighten(k.edge, 0.3f));
            }
            if (k.style == Style.ROYAL) {
                for (int z = -1; z <= 1; z += 2) {
                    m.mat(k.trimMat).tube(new float[][]{{s * 1.0f, hy, z * 0.72f, 0.15f}, {s * 3.0f, hy - 0.1f, z * 0.60f, 0.13f}, {s * 4.9f, hy - 1.0f, z * 0.50f, 0.10f}, {s * 6.0f, hy - 1.9f, z * 0.42f, 0.03f}}, 22, 8, k.trim);
                }
                m.mat(k.trimMat).tube(new float[][]{{s * 0.7f, hy - 1.2f, 0, 0.24f}, {s * 1.9f, hy - 1.9f, 0, 0.18f}, {s * 1.6f, hy - 3.0f, 0, 0.14f}, {s * 0.8f, hy - 2.8f, 0, 0.05f}}, 20, 10, k.trim);
            }
            if (k.style == Style.RUNIC) {
                for (int i = 0; i < 3; i++) {
                    float[] p = Mesh.spline(path, 0.24f + i * 0.17f);
                    Mesh r = m.rotatedZ(-s * (8 + i * 16f), p[0], p[1]);
                    for (int z = -1; z <= 1; z += 2) {
                        r.mat(new Material(0f, 0.2f, 1f, 0f)).capsule(p[0], p[1] - 0.34f, z * (p[3] + 0.02f), p[0], p[1] + 0.34f, z * (p[3] + 0.02f), 0.08f, 6, Colors.brighten(k.gem, 0.25f));
                        r.capsule(p[0], p[1] + 0.34f, z * (p[3] + 0.02f), p[0] + s * 0.3f, p[1], z * (p[3] + 0.02f), 0.08f, 6, Colors.brighten(k.gem, 0.25f));
                    }
                }
            }
        }
        socket(m, k, hy, 1.35f);
    }

    static void shovel(Mesh m, Kit k) {
        shaft(m, k, 1.2f, 14.6f, 0.54f, 1.9f, 6.2f);
        float y0 = 13.6f;
        float point = k.style == Style.CLASSIC || k.style == Style.ROYAL ? 1.6f : 1.05f;
        // Dished blade, wider at the shoulders.
        for (int s = -1; s <= 1; s += 2) {
            int d = s;
            Blade.Curve edge = (t, o) -> {
                o[0] = d * (0.7f + 1.95f * KnifeModels.smooth(0f, 0.22f, t)) * tip(t, 0.52f, point);
                o[1] = y0 + 7.6f * t;
            };
            new Blade(up(y0, 7.6f), edge, t -> 0.52f * (1 - 0.35f * t)).steps(40).start(0f, 1f).to(0.20f, 0.72f, k.mainMat, k.paint(0.08f)).to(0.72f, 0.60f, k.mainMat, k.paint(-0.06f))
                    .to(0.86f, 0.85f, k.mainMat, k.paint(0.12f)).to(1f, 0f, k.edgeMat, k.edge).draw(m);
        }
        if (k.style == Style.NEON) {
            for (int q = -1; q <= 1; q += 2) {
                glowLine(m, q * 0.95f, 15.4f, q * 0.95f, 18.2f, 0.42f, 0.11f, k.trim);
            }
        } else if (k.style == Style.RUNIC) {
            runes(m, k, 0, 15.2f, 18.4f, 0.48f, 0.9f);
        } else if (k.style == Style.ROYAL) {
            gem(m, k, 0, 16.4f, 0.46f, 0.5f, 0.66f);
        }
        m.mat(k.style == Style.CLASSIC || k.style == Style.RUNIC || k.style == Style.NEON ? k.darkMat : k.trimMat).lathe(0, 0, new float[][]{{0.62f, 11.9f}, {0.86f, 12.2f}, {0.80f, 13.4f}, {0.70f, 14.4f}, {0.30f, 15.6f}, {0.02f, 16.2f}}, 24,
                k.style == Style.CLASSIC || k.style == Style.RUNIC || k.style == Style.NEON ? k.dark : k.trim);
    }

    static void hoe(Mesh m, Kit k) {
        float hy = 17.0f;
        shaft(m, k, 1.2f, 18.4f, 0.54f, 1.9f, 6.2f);
        Blade.Curve back = KnifeModels.curve(new float[]{-0.4f, hy + 0.9f}, new float[]{-3.0f, hy + 1.0f}, new float[]{-5.4f, hy - 0.1f}, new float[]{-6.8f, hy - 2.2f});
        Blade.Curve edge = KnifeModels.curve(new float[]{-0.4f, hy - 0.9f}, new float[]{-2.6f, hy - 0.8f}, new float[]{-4.1f, hy - 2.0f}, new float[]{-5.0f, hy - 4.3f});
        if (k.style == Style.CRYSTAL) {
            m.mat(k.mainMat);
            KnifeModels.shard(m, -0.5f, hy, 0, 0.9f, 4.2f, 1.72f, 0, 6, k.main);
            KnifeModels.shard(m, -3.4f, hy - 0.5f, 0, 0.72f, 4.6f, 2.35f, 0, 6, Colors.brighten(k.main, 0.1f));
            KnifeModels.shard(m, 0.5f, hy, 0, 0.6f, 2.0f, -1.6f, 0, 5, k.main);
        } else {
            new Blade(back, edge, t -> 0.62f * (1 - 0.6f * t)).steps(32).ends().start(0f, 0.8f).to(0.12f, 1f, k.mainMat, k.paint(0.08f)).to(0.55f, 0.85f, k.mainMat, k.paint(-0.05f)).to(0.86f, 0.3f, k.mainMat, k.paint(0.1f)).to(1f, 0f, k.edgeMat, k.edge).draw(m);
            KnifeModels.plate(m, k.style == Style.CLASSIC ? k.mainMat : k.darkMat, Shapes.rounded(new float[][]{{0.5f, hy - 0.8f}, {1.9f, hy - 0.6f}, {1.9f, hy + 0.6f}, {0.5f, hy + 0.8f}}, 0.2f, 3), -0.6f, 0.6f, 0.2f, k.style == Style.CLASSIC ? k.main : k.dark);
        }
        if (k.style == Style.NEON) {
            glowLine(m, new float[][]{{-1.3f, hy - 0.95f, 0, 0.14f}, {-2.7f, hy - 0.95f, 0, 0.14f}, {-4.2f, hy - 2.2f, 0, 0.13f}, {-5.05f, hy - 4.4f, 0, 0.08f}}, 22, k.edge, 0.5f);
        }
        socket(m, k, hy, 1.2f);
    }

    // ------------------------------------------------------------------ mace

    static void mace(Mesh m, Kit k) {
        shaft(m, k, 1.2f, 13.5f, 0.66f, 1.9f, 6.6f);
        float hy = 16.4f;
        Material body = k.mainMat;
        switch (k.style) {
            case CLASSIC, RUNIC -> {
                // The heavy core: a block with cut corners and four faces, banded in dark steel.
                m.mat(body).roundedBox(-3.0f, hy - 3.0f, -3.0f, 3.0f, hy + 3.0f, 3.0f, 0.55f, 4, k.main);
                for (int i = 0; i < 4; i++) {
                    Mesh r = m.rotatedY(i * 90f, 0, 0);
                    KnifeModels.plate(r, k.darkMat, Shapes.rounded(new float[][]{{-1.9f, hy - 1.9f}, {1.9f, hy - 1.9f}, {1.9f, hy + 1.9f}, {-1.9f, hy + 1.9f}}, 0.5f, 4), 2.8f, 3.45f, 0.18f, k.dark);
                    KnifeModels.plate(r, body, Shapes.rounded(new float[][]{{-1.2f, hy - 1.2f}, {1.2f, hy - 1.2f}, {1.2f, hy + 1.2f}, {-1.2f, hy + 1.2f}}, 0.35f, 4), 3.2f, 3.75f, 0.18f, Colors.brighten(k.main, 0.12f));
                    if (k.style == Style.RUNIC) {
                        r.mat(k.gemMat).ellipsoid(0, hy, 3.7f, 0.62f, 0.62f, 0.34f, 20, k.gem);
                        r.mat(HALO).ellipsoid(0, hy, 3.7f, 1.3f, 1.3f, 0.8f, 18, 0x50000000 | k.gem & 0xFFFFFF);
                    }
                    Mesh c = m.rotatedY(i * 90f + 45f, 0, 0);
                    beak(c, new float[][]{{3.4f, hy - 2.6f, 0.45f, 0.45f}, {4.1f, hy, 0.62f, 0.55f}, {3.4f, hy + 2.6f, 0.45f, 0.45f}}, 12, k.darkMat, (u, v) -> k.dark);
                }
                m.mat(k.darkMat).lathe(0, 0, new float[][]{{0.7f, hy - 4.4f}, {1.2f, hy - 4.0f}, {1.9f, hy - 3.1f}, {1.9f, hy - 2.7f}}, 28, k.dark);
                m.mat(k.darkMat).lathe(0, 0, new float[][]{{1.9f, hy + 2.7f}, {1.7f, hy + 3.3f}, {0.9f, hy + 3.7f}, {0.02f, hy + 4.0f}}, 28, k.dark);
            }
            case KATANA -> {
                // A studded war club: eight-sided, swelling upwards.
                float[][] prof = {{0.75f, 11.6f}, {1.1f, 12.4f}, {1.5f, 14.4f}, {1.95f, 17.4f}, {2.15f, 19.6f}, {1.9f, 20.5f}, {1.1f, 20.9f}, {0.02f, 21.0f}};
                m.mat(new Material(0f, 0.5f, 0f, 0.15f, Grain.WOOD, 1.2f)).lathe(0, 0, prof, 32, 0xFF4B2E22);
                for (int row = 0; row < 5; row++) {
                    float y = 13.4f + row * 1.45f, rr = 1.25f + (y - 12.4f) * 0.125f;
                    for (int i = 0; i < 8; i++) {
                        double a = Math.PI * 2 * (i + (row % 2) * 0.5) / 8;
                        Mesh q = m.transformed(x -> x.translate((float) Math.cos(a) * rr, y, (float) Math.sin(a) * rr).rotateY((float) -a).rotateZ(-(float) Math.PI / 2));
                        q.mat(k.mainMat).lathe(0, 0, new float[][]{{0.40f, -0.1f}, {0.36f, 0.18f}, {0.16f, 0.45f}, {0.01f, 0.9f}}, 12, k.main);
                    }
                }
                for (float y : new float[]{12.3f, 20.35f}) {
                    collar(m, k.trimMat, k.trim, y, y < 15 ? 1.05f : 1.85f, 0.25f, 0.4f);
                }
                tassel(m, 11.4f, 0.7f, 2.6f, 0xFFC22F36);
            }
            case ROYAL -> {
                m.mat(k.trimMat).lathe(0, 0, new float[][]{{0.72f, 11.6f}, {1.3f, 12.0f}, {1.1f, 12.6f}, {1.6f, 13.2f}, {1.6f, 19.4f}, {1.1f, 20.0f}, {0.7f, 20.5f}}, 30, k.trim);
                for (int i = 0; i < 8; i++) {
                    Mesh r = m.rotatedY(i * 45f, 0, 0);
                    Blade.Curve in = KnifeModels.curve(new float[]{1.2f, 12.9f}, new float[]{1.2f, 16.4f}, new float[]{1.2f, 19.7f});
                    Blade.Curve out = KnifeModels.curve(new float[]{1.7f, 12.7f}, new float[]{3.3f, 14.4f}, new float[]{4.1f, 16.9f}, new float[]{3.4f, 18.8f}, new float[]{1.6f, 19.9f});
                    new Blade(in, out, t -> 0.36f).steps(22).ends().start(0f, 1f).to(0.7f, 0.85f, k.mainMat, k.paint(0f)).to(1f, 0f, k.edgeMat, k.edge).draw(r);
                }
                m.mat(k.gemMat).ellipsoid(0, 21.0f, 0, 0.9f, 1.1f, 0.9f, 26, k.gem);
                for (int i = 0; i < 5; i++) {
                    m.rotatedY(i * 72f, 0, 0).mat(k.trimMat).tube(new float[][]{{0.7f, 20.1f, 0, 0.18f}, {1.0f, 20.9f, 0, 0.15f}, {0.72f, 21.8f, 0, 0.05f}}, 12, 8, k.trim);
                }
            }
            case NEON -> {
                m.mat(new Material(0f, 0.3f, 1f, 0f, Grain.FLOW, 0.6f)).sphere(0, hy, 0, 2.15f, 32, k.edge);
                m.mat(HALO).sphere(0, hy, 0, 4.6f, 28, 0x48000000 | k.edge & 0xFFFFFF);
                for (int i = 0; i < 4; i++) {
                    Mesh r = m.rotatedY(i * 90f + 45f, 0, 0);
                    float[][] fin = {{1.0f, hy - 4.0f}, {2.9f, hy - 2.6f}, {3.9f, hy}, {2.9f, hy + 2.6f}, {1.0f, hy + 4.0f}, {0.6f, hy + 3.2f}, {2.1f, hy + 1.9f}, {2.7f, hy}, {2.1f, hy - 1.9f}, {0.6f, hy - 3.2f}};
                    r.mat(k.mainMat).extrudeBevel(fin, -0.55f, 0.55f, 0.16f, k.main, 0xFF5A6278, k.dark);
                    glowLine(r, new float[][]{{2.6f, hy - 2.7f, 0, 0.12f}, {3.95f, hy, 0, 0.15f}, {2.6f, hy + 2.7f, 0, 0.12f}}, 16, k.edge, 0.4f);
                }
                m.mat(k.darkMat).lathe(0, 0, new float[][]{{0.7f, hy - 4.6f}, {1.4f, hy - 4.1f}, {1.4f, hy - 3.2f}, {0.9f, hy - 2.4f}}, 28, 0xFF343A48);
                m.mat(k.darkMat).lathe(0, 0, new float[][]{{0.9f, hy + 2.4f}, {1.4f, hy + 3.2f}, {1.3f, hy + 4.1f}, {0.02f, hy + 4.7f}}, 28, 0xFF343A48);
            }
            case CRYSTAL -> {
                m.mat(k.trimMat).lathe(0, 0, new float[][]{{0.7f, 11.8f}, {1.4f, 12.3f}, {1.7f, 13.0f}, {1.2f, 13.6f}}, 28, k.trim);
                m.mat(k.mainMat).ellipsoid(0, hy, 0, 1.9f, 2.1f, 1.9f, 8, k.main);
                java.util.Random r = new java.util.Random(7);
                for (int i = 0; i < 22; i++) {
                    double y = 1 - 2 * (i + 0.5) / 22, rad = Math.sqrt(1 - y * y), a = i * 2.39996;
                    if (y < -0.75) {
                        continue;
                    }
                    org.joml.Vector3f d = new org.joml.Vector3f((float) (Math.cos(a) * rad), (float) y, (float) (Math.sin(a) * rad));
                    float len = 2.6f + r.nextFloat() * 1.9f + (float) Math.max(0, y) * 0.8f;
                    Mesh q = m.transformed(x -> x.translate(0, hy, 0).rotate(new org.joml.Quaternionf().rotationTo(new org.joml.Vector3f(0, 1, 0), d)));
                    KnifeModels.shard(q.mat(k.mainMat), 0, 0.8f, 0, 0.55f + r.nextFloat() * 0.35f, len, 0, 0, 6, Colors.lerp(k.main, Colors.brighten(k.main, 0.4f), r.nextFloat()));
                }
                m.mat(HALO).sphere(0, hy, 0, 5.2f, 26, 0x26000000 | k.main & 0xFFFFFF);
            }
        }
    }

    // ------------------------------------------------------------------ spear and trident

    /** Long shaft for spears: slimmer, with bindings where the hands go. */
    static void pole(Mesh m, Kit k, float y0, float y1, float r) {
        shaft(m, k, y0, y1, r, y0 + (y1 - y0) * 0.36f, y0 + (y1 - y0) * 0.56f);
        collar(m, k.style == Style.CLASSIC || k.style == Style.NEON ? k.darkMat : k.trimMat, k.style == Style.CLASSIC ? k.dark : k.style == Style.NEON ? 0xFF3A404E : k.trim, y0 + (y1 - y0) * 0.355f, r, r * 0.35f, 0.22f);
    }

    static void spear(Mesh m, Kit k) {
        pole(m, k, 0.6f, 17.6f, 0.36f);
        Finish f = finish(k);
        float y0 = 16.6f;
        switch (k.style) {
            case CLASSIC -> {
                KnifeModels.doubleEdged(m, up(y0, 5.9f), side(y0, 5.9f, t -> (0.42f + 1.0f * KnifeModels.smooth(0f, 0.3f, t)) * tip(t, 0.32f, 1.25f)), 0.46f, 0.6f, 0f, 0f, 40, f);
                m.mat(k.darkMat).lathe(0, 0, new float[][]{{0.40f, 15.2f}, {0.62f, 15.45f}, {0.55f, 16.8f}, {0.2f, 17.9f}, {0.02f, 18.3f}}, 22, k.dark);
                Shapes.wrap(m.mat(new Material(0f, 0.3f, 0f, 0.15f, Grain.LEATHER, 0.7f)), 13.6f, 15.3f, 0.40f, 0.40f, 4, 0.09f, i -> 0xFFA83C2C);
            }
            case KATANA -> {
                Blade.Curve spine = KnifeModels.curve(new float[]{0.42f, y0 - 0.4f}, new float[]{0.52f, y0 + 1.6f}, new float[]{0.35f, y0 + 3.8f}, new float[]{-0.7f, y0 + 6.0f});
                Blade.Curve edge = KnifeModels.curve(new float[]{-0.42f, y0 - 0.4f}, new float[]{-0.85f, y0 + 1.6f}, new float[]{-1.15f, y0 + 3.8f}, new float[]{-0.7f, y0 + 6.0f});
                KnifeModels.flatGround(spine, edge, 0.30f, 0.42f, f).steps(36).draw(m);
                Mesh g = m.transformed(q -> q.translate(0, y0 - 0.5f, 0).rotateX((float) Math.PI / 2));
                KnifeModels.plate(g, k.trimMat, Shapes.circle(0, 0, 0.95f, 0.95f, 28), -0.13f, 0.13f, 0.08f, k.trim);
                m.mat(k.darkMat).lathe(0, 0, new float[][]{{0.40f, 14.4f}, {0.52f, 14.6f}, {0.50f, 16.0f}}, 22, k.dark);
                tassel(m, 14.5f, 0.42f, 2.6f, 0xFFC22F36);
            }
            case ROYAL -> {
                KnifeModels.doubleEdged(m, up(y0, 6.0f), side(y0, 6.0f, t -> (0.3f + 0.95f * KnifeModels.smooth(0.05f, 0.4f, t)) * tip(t, 0.42f, 1.5f)), 0.48f, 0.6f, 0f, 0f, 44, f);
                for (int s = -1; s <= 1; s += 2) {
                    beak(m, new float[][]{{s * 0.2f, y0 - 0.2f, 0.42f, 0.34f}, {s * 1.4f, y0 + 0.1f, 0.34f, 0.28f}, {s * 2.2f, y0 + 1.2f, 0.24f, 0.2f}, {s * 2.0f, y0 + 2.3f, 0.01f, 0.01f}}, 18, k.trimMat, (u, v) -> k.trim);
                    m.mat(k.trimMat).tube(new float[][]{{s * 0.3f, y0 - 0.6f, 0, 0.22f}, {s * 1.2f, y0 - 1.2f, 0, 0.16f}, {s * 1.0f, y0 - 2.1f, 0, 0.12f}, {s * 0.6f, y0 - 1.8f, 0, 0.04f}}, 18, 10, k.trim);
                }
                m.mat(k.trimMat).lathe(0, 0, new float[][]{{0.40f, 14.0f}, {0.7f, 14.3f}, {0.5f, 14.9f}, {0.85f, 16.2f}, {0.6f, 17.2f}, {0.3f, 17.8f}}, 24, k.trim);
                gem(m, k, 0, y0 - 0.2f, 0.80f, 0.34f, 0.42f);
            }
            case NEON -> {
                for (int q = -1; q <= 1; q += 2) {
                    float[][] rail = {{q * 0.28f, y0 - 0.8f}, {q * 1.15f, y0 + 0.2f}, {q * 1.0f, y0 + 1.3f}, {q * 0.72f, y0 + 3.6f}, {q * 0.42f, y0 + 4.2f}, {q * 0.36f, y0 + 0.6f}};
                    m.mat(k.mainMat).extrudeBevel(rail, -0.36f, 0.36f, 0.10f, k.main, 0xFF5A6278, k.dark);
                    glowLine(m, new float[][]{{q * 1.12f, y0 + 0.3f, 0, 0.08f}, {q * 1.0f, y0 + 1.6f, 0, 0.09f}, {q * 0.74f, y0 + 3.7f, 0, 0.05f}}, 12, k.edge, 0.3f);
                }
                KnifeModels.shard(m.mat(new Material(0f, 0.2f, 1f, 0f)), 0, y0 - 0.2f, 0, 0.36f, 6.2f, 0, 0, 4, Colors.brighten(k.edge, 0.25f));
                m.mat(HALO).tube(new float[][]{{0, y0, 0, 0.8f}, {0, y0 + 3f, 0, 1.2f}, {0, y0 + 6f, 0, 0.3f}}, 14, 14, 0x55000000 | k.edge & 0xFFFFFF);
                m.mat(k.darkMat).lathe(0, 0, new float[][]{{0.40f, 14.6f}, {0.66f, 14.9f}, {0.66f, 16.2f}, {0.4f, 16.7f}}, 22, 0xFF343A48);
            }
            case CRYSTAL -> {
                KnifeModels.shard(m.mat(k.mainMat), 0, y0 - 0.4f, 0, 0.92f, 6.3f, 0, 0, 6, k.main);
                for (int i = 0; i < 5; i++) {
                    double a = i * Math.PI * 2 / 5;
                    KnifeModels.shard(m, (float) Math.cos(a) * 0.35f, y0 - 0.4f, (float) Math.sin(a) * 0.35f, 0.32f, 2.4f + (i % 2) * 0.7f, -(float) Math.cos(a) * 0.55f, (float) Math.sin(a) * 0.55f, 5, Colors.brighten(k.main, 0.12f * (i % 3)));
                }
                m.mat(k.trimMat).lathe(0, 0, new float[][]{{0.40f, 14.4f}, {0.8f, 14.9f}, {0.95f, 15.7f}, {0.7f, 16.4f}}, 24, k.trim);
                m.mat(HALO).tube(new float[][]{{0, y0, 0, 0.9f}, {0, y0 + 2.5f, 0, 1.5f}, {0, y0 + 6f, 0, 0.3f}}, 14, 14, 0x2C000000 | k.main & 0xFFFFFF);
            }
            case RUNIC -> {
                KnifeModels.doubleEdged(m, up(y0, 5.9f), side(y0, 5.9f, t -> (0.45f + 1.15f * KnifeModels.smooth(0f, 0.18f, t)) * tip(t, 0.20f, 1.05f)), 0.50f, 0.66f, 0.42f, 0.42f, 44, f);
                runes(m, k, 0, y0 + 0.9f, y0 + 3.3f, 0.30f, 0.62f);
                m.mat(k.darkMat).lathe(0, 0, new float[][]{{0.40f, 14.4f}, {0.7f, 14.8f}, {0.62f, 16.6f}, {0.2f, 17.5f}}, 22, k.dark);
                gem(m, k, 0, 15.6f, 0.62f, 0.24f, 0.34f);
            }
        }
    }

    static void trident(Mesh m, Kit k) {
        // Total length 31 to match the thrown and held trident: butt at 0, points at 31.
        pole(m, k, 0.4f, 24.6f, 0.50f);
        float y = 24.2f;
        for (int s = -1; s <= 1; s++) {
            float len = s == 0 ? 6.8f : 5.6f, x = s * 2.25f;
            if (k.style == Style.CRYSTAL) {
                KnifeModels.shard(m.mat(k.mainMat), x, y + (s == 0 ? 0 : 0.9f), 0, s == 0 ? 0.72f : 0.58f, len, s * -0.04f, 0, 6, k.main);
                continue;
            }
            int col = k.main;
            float base = y + (s == 0 ? 0f : 0.9f);
            beak(m, new float[][]{{x, base, 0.42f, 0.40f}, {x * 1.04f, base + len * 0.45f, 0.36f, 0.34f}, {x * 1.02f, base + len * 0.62f, 0.34f, 0.32f}}, 12, k.mainMat, (u, v) -> Colors.lerp(col, Colors.brighten(col, 0.15f), v));
            // Barbed head.
            float[][] head = {{x, base + len}, {x + 0.86f, base + len * 0.60f}, {x + 0.34f, base + len * 0.66f}, {x + 0.30f, base + len * 0.55f}, {x - 0.30f, base + len * 0.55f}, {x - 0.34f, base + len * 0.66f}, {x - 0.86f, base + len * 0.60f}};
            m.mat(k.edgeMat).extrudeBevel(head, -0.34f, 0.34f, 0.13f, k.style == Style.NEON ? Colors.brighten(k.edge, 0.2f) : Colors.lerp(k.main, k.edge, 0.55f), k.edge, k.main);
            if (k.style == Style.NEON) {
                m.mat(HALO).tube(new float[][]{{x, base + 1f, 0, 0.5f}, {x, base + len * 0.75f, 0, 1.0f}, {x, base + len, 0, 0.2f}}, 12, 12, 0x50000000 | k.edge & 0xFFFFFF);
            }
        }
        if (k.style != Style.CRYSTAL) {
            for (int s = -1; s <= 1; s += 2) {
                m.mat(k.style == Style.ROYAL ? k.trimMat : k.mainMat).tube(new float[][]{{0, y - 0.2f, 0, 0.62f}, {s * 1.3f, y - 0.25f, 0, 0.52f}, {s * 2.15f, y + 0.4f, 0, 0.46f}, {s * 2.25f, y + 1.6f, 0, 0.42f}}, 22, 14, k.style == Style.ROYAL ? k.trim : k.main);
            }
        } else {
            m.mat(k.trimMat).tube(new float[][]{{-2.35f, y + 1.3f, 0, 0.5f}, {-1.6f, y + 0.1f, 0, 0.5f}, {0, y - 0.3f, 0, 0.62f}, {1.6f, y + 0.1f, 0, 0.5f}, {2.35f, y + 1.3f, 0, 0.5f}}, 32, 14, k.trim);
        }
        Material ring = k.style == Style.CLASSIC || k.style == Style.NEON || k.style == Style.RUNIC ? k.darkMat : k.trimMat;
        m.mat(ring).lathe(0, 0, new float[][]{{0.52f, 21.6f}, {0.86f, 21.9f}, {0.7f, 22.6f}, {0.95f, 23.8f}, {0.8f, 24.8f}, {0.4f, 25.3f}}, 26, ring == k.darkMat ? k.dark : k.trim);
        gem(m, k, 0, 23.9f, 0.86f, 0.40f, 0.5f);
    }

    // ------------------------------------------------------------------ bow

    /** Where the string is tied on the upper limb (mirror for the lower), for a draw of 0..1. */
    public static float[] bowNock(Style s, float pull) {
        // Limbs bend back and inwards as the string is drawn.
        return new float[]{0.35f - 1.5f * pull, 8.9f - 0.75f * pull};
    }

    /** Riser (the still middle part) of the bow. */
    static void bowFrame(Mesh m, Kit k) {
        float gx = 4.4f;
        Mesh r = m.moved(gx, 0, 0);
        grip(r, k, -1.55f, 1.55f, 0.66f);
        Material mat = bowMat(k);
        int c = bowColor(k);
        for (int s = -1; s <= 1; s += 2) {
            // Riser horns joining the grip to the limbs.
            m.mat(mat).tube(new float[][]{{gx, s * 1.4f, 0, 0.62f}, {gx + 0.25f, s * 2.3f, 0, 0.66f}, {gx - 0.1f, s * 3.3f, 0, 0.56f}}, 14, 18, c);
            collar(r, k.style == Style.CLASSIC || k.style == Style.NEON || k.style == Style.RUNIC ? k.darkMat : k.trimMat, k.style == Style.NEON ? 0xFF3A404E : k.style == Style.CLASSIC || k.style == Style.RUNIC ? k.dark : k.trim, s * 1.6f, 0.62f, 0.24f, 0.24f);
        }
        switch (k.style) {
            case ROYAL -> {
                gem(m, k, gx + 0.2f, 2.4f, 0.66f, 0.36f, 0.42f);
                gem(m, k, gx + 0.2f, -2.4f, 0.66f, 0.36f, 0.42f);
            }
            case RUNIC -> {
                gem(m, k, gx + 0.2f, 2.4f, 0.62f, 0.32f, 0.42f);
                gem(m, k, gx + 0.2f, -2.4f, 0.62f, 0.32f, 0.42f);
            }
            case NEON -> {
                m.mat(k.mainMat).roundedBox(gx + 0.5f, -1.2f, -0.3f, gx + 1.1f, 1.2f, 0.3f, 0.12f, 3, k.main);
                glowLine(m, gx + 0.8f, -0.9f, gx + 0.8f, 0.9f, 0.32f, 0.09f, k.trim);
            }
            case CRYSTAL -> {
                for (int s = -1; s <= 1; s += 2) {
                    KnifeModels.shard(m.mat(k.mainMat), gx + 0.3f, s * 2.0f, 0, 0.42f, 1.9f, s > 0 ? -0.9f : -2.24f, 0, 5, k.main);
                }
            }
            default -> {
            }
        }
        // Arrow rest.
        m.mat(k.darkMat).capsule(gx + 0.2f, 0.75f, -0.75f, gx + 0.2f, 0.75f, 0.75f, 0.12f, 8, k.dark);
    }

    static Material bowMat(Kit k) {
        return switch (k.style) {
            case CLASSIC -> new Material(0f, 0.55f, 0f, 0.12f, Grain.WOOD, 1f);
            case KATANA -> new Material(0f, 0.88f, 0f, 0.2f);
            case ROYAL -> new Material(0f, 0.85f, 0f, 0.2f, Grain.WOOD, 1.2f);
            case NEON -> k.mainMat;
            case CRYSTAL -> Material.CHROME;
            case RUNIC -> new Material(0f, 0.45f, 0f, 0.15f, Grain.WOOD, 1f);
        };
    }

    static int bowColor(Kit k) {
        return switch (k.style) {
            case CLASSIC -> 0xFF8E5A31;
            case KATANA -> 0xFF23191B;
            case ROYAL -> 0xFFF1E3CB;
            case NEON -> k.main;
            case CRYSTAL -> 0xFFDCE5EF;
            case RUNIC -> 0xFF4B3A33;
        };
    }

    /**
     * The upper limb of a bow drawn by {@code pull}; the lower one is its mirror image. Built for a few
     * steps of the draw, so the limbs really bend.
     */
    public static void bowLimb(Mesh m, Style style, Tier tier, float pull) {
        Kit k = kit(style, tier);
        float[] n = bowNock(style, pull);
        float gx = 4.4f;
        Material mat = bowMat(k);
        int c = bowColor(k);
        boolean recurve = style != Style.KATANA;
        float[][] p = recurve ? new float[][]{{gx - 0.05f, 3.0f}, {gx - 0.5f - 0.35f * pull, 5.2f}, {(gx + n[0]) / 2 - 0.1f - 0.35f * pull, 7.4f - 0.3f * pull}, {n[0] + 0.35f, 8.9f - 0.8f * pull}, {n[0] + 0.95f, 10.0f - 0.85f * pull}}
                : new float[][]{{gx - 0.05f, 3.0f}, {gx + 0.05f - 0.4f * pull, 5.4f}, {(gx + n[0]) / 2 + 0.5f - 0.4f * pull, 7.9f - 0.35f * pull}, {n[0] + 0.25f, 9.6f - 0.8f * pull}};
        // Flat limb: wide across Z, thin along the bend.
        m.mat(mat).surface(20, 26, (u, v) -> style == Style.KATANA && (v % 0.25f) < 0.035f ? k.trim : Colors.lerp(c, Colors.darken(c, 0.12f), v), (u, v, o) -> {
            float t = Math.max(0f, Math.min(1f, v));
            float[] a = Mesh.spline(p, t), b = Mesh.spline(p, Math.min(1f, t + 0.01f)), d = Mesh.spline(p, Math.max(0f, t - 0.01f));
            float dx = b[0] - d[0], dy = b[1] - d[1], l = Math.max(1e-6f, (float) Math.sqrt(dx * dx + dy * dy));
            double an = u * Math.PI * 2;
            float end = (float) Math.sqrt(Math.max(0, 1 - Math.pow(Math.max(0, (t - 0.94f) / 0.06f), 2)));
            float thin = (0.50f - 0.26f * t) * end, wide = (0.66f - 0.22f * t) * end;
            float ca = (float) Math.cos(an), sa = (float) Math.sin(an);
            o.set(a[0] - dy / l * ca * thin, a[1] + dx / l * ca * thin, sa * wide);
        });
        float[] tipP = p[p.length - 1], mid = Mesh.spline(p, 0.5f), nockP = {n[0], n[1]};
        switch (style) {
            case CLASSIC -> {
                m.mat(new Material(0f, 0.3f, 0f, 0.15f, Grain.LEATHER, 0.7f)).tube(new float[][]{{Mesh.spline(p, 0.02f)[0], Mesh.spline(p, 0.02f)[1], 0, 0.66f}, {Mesh.spline(p, 0.13f)[0], Mesh.spline(p, 0.13f)[1], 0, 0.68f}}, 4, 16, 0xFF6B3F22);
                m.mat(new Material(0f, 0.7f, 0f, 0.3f)).tube(new float[][]{{nockP[0] + 0.25f, nockP[1] - 0.15f, 0, 0.32f}, {(nockP[0] + tipP[0]) / 2 + 0.05f, (nockP[1] + tipP[1]) / 2, 0, 0.32f}, {tipP[0] + 0.15f, tipP[1] + 0.15f, 0, 0.10f}}, 10, 12, 0xFFEFE3CB);
            }
            case ROYAL -> {
                m.mat(k.trimMat).tube(new float[][]{{nockP[0] + 0.2f, nockP[1] - 0.4f, 0, 0.36f}, {tipP[0], tipP[1], 0, 0.30f}, {tipP[0] + 0.9f, tipP[1] + 0.1f, 0, 0.20f}, {tipP[0] + 0.8f, tipP[1] - 0.8f, 0, 0.14f}}, 20, 12, k.trim);
                for (int s = -1; s <= 1; s += 2) {
                    float[][] v = new float[6][];
                    for (int i = 0; i < 6; i++) {
                        float[] a = Mesh.spline(p, 0.12f + i * 0.12f);
                        v[i] = new float[]{a[0] + 0.12f * (float) Math.sin(i * 2.1f), a[1], s * (0.62f - 0.02f * i * 1.4f), 0.10f * (1 - i / 8f)};
                    }
                    m.tube(v, 30, 8, k.trim);
                }
            }
            case NEON -> {
                float[][] v = new float[7][];
                for (int i = 0; i < 7; i++) {
                    float[] a = Mesh.spline(p, 0.05f + i * 0.15f), b = Mesh.spline(p, Math.min(1f, 0.07f + i * 0.15f));
                    float dx = b[0] - a[0], dy = b[1] - a[1], l = Math.max(1e-6f, (float) Math.sqrt(dx * dx + dy * dy));
                    v[i] = new float[]{a[0] + dy / l * 0.46f, a[1] - dx / l * 0.46f, 0, 0.13f};
                }
                glowLine(m, v, 28, k.edge, 0.45f);
            }
            case CRYSTAL -> {
                KnifeModels.shard(m.mat(k.mainMat), tipP[0] - 0.2f, tipP[1] - 0.6f, 0, 0.42f, 2.0f, -0.55f, 0, 6, k.main);
                KnifeModels.shard(m, mid[0] + 0.2f, mid[1] - 0.8f, 0, 0.42f, 2.6f, 0.15f, 0, 5, Colors.brighten(k.main, 0.1f));
                KnifeModels.shard(m, mid[0] + 0.4f, mid[1] - 1.4f, 0, 0.36f, 2.0f, -0.55f, 0, 5, k.main);
            }
            case RUNIC -> {
                for (int s = -1; s <= 1; s += 2) {
                    for (int i = 0; i < 4; i++) {
                        float[] a = Mesh.spline(p, 0.15f + i * 0.17f);
                        m.mat(new Material(0f, 0.2f, 1f, 0f)).capsule(a[0] - 0.18f, a[1] - 0.2f, s * 0.56f, a[0] + 0.18f, a[1] + 0.2f, s * 0.54f, 0.08f, 6, Colors.brighten(k.gem, 0.25f));
                    }
                }
                m.mat(k.darkMat).tube(new float[][]{{nockP[0] + 0.25f, nockP[1] - 0.3f, 0, 0.36f}, {tipP[0], tipP[1], 0, 0.30f}, {tipP[0] + 0.7f, tipP[1] + 0.35f, 0, 0.02f}}, 14, 12, k.dark);
            }
            case KATANA -> m.mat(k.trimMat).tube(new float[][]{{nockP[0] + 0.2f, nockP[1] - 0.3f, 0, 0.34f}, {tipP[0], tipP[1], 0, 0.28f}, {tipP[0] - 0.15f, tipP[1] + 0.5f, 0, 0.08f}}, 12, 12, k.trim);
        }
    }

    /** A straight piece of bowstring one unit long along +Y; stretched into place. */
    public static void string(Mesh m, Style style, Tier tier) {
        Kit k = kit(style, tier);
        boolean lit = style == Style.NEON || style == Style.CRYSTAL || style == Style.RUNIC;
        m.mat(lit ? new Material(0f, 0.2f, 0.9f, 0f) : new Material(0f, 0.25f, 0f, 0.2f)).cylinder(0, 0, 1, 0, 0.085f, 8, lit ? Colors.brighten(k.gem, 0.35f) : 0xFFEDE8DC);
    }

    /** An arrow flying along +X with its nock at the origin, 9.6 long. */
    public static void arrow(Mesh m, Style style, Tier tier) {
        Kit k = kit(style, tier);
        Mesh a = m.rotatedZ(-90f, 0, 0);
        boolean neon = style == Style.NEON;
        a.mat(neon ? k.darkMat : new Material(0f, 0.45f, 0f, 0.1f, Grain.WOOD, 0.7f)).cylinder(0, 0, 8.2f, 0, 0.17f, 12, neon ? 0xFF2A2F3B : 0xFFC79B63);
        Material hm = style == Style.CRYSTAL ? k.mainMat : neon ? new Material(0f, 0.2f, 1f, 0f) : Material.STEEL;
        int hc = style == Style.CRYSTAL ? k.main : neon ? k.edge : style == Style.ROYAL ? 0xFFFFCF5E : 0xFFC9D0D8;
        a.mat(hm).extrudeBevel(new float[][]{{0, 10f}, {0.62f, 8.3f}, {0.2f, 8.0f}, {-0.2f, 8.0f}, {-0.62f, 8.3f}}, -0.2f, 0.2f, 0.08f, hc, Colors.brighten(hc, 0.4f), hc);
        int[] feather = {switch (style) {
            case KATANA -> 0xFFB02A33;
            case ROYAL -> k.grip;
            case NEON, CRYSTAL, RUNIC -> k.gem;
            default -> 0xFFE9E6DF;
        }, 0xFFF4F1EA};
        for (int i = 0; i < 3; i++) {
            Mesh f = a.rotatedY(i * 120f + 90f, 0, 0);
            f.mat(neon ? new Material(0f, 0.2f, 0.8f, 0.2f) : new Material(0f, 0.2f, 0f, 0.4f)).extrude(new float[][]{{0.14f, 0.5f}, {0.72f, 0.15f}, {0.78f, 1.4f}, {0.14f, 2.7f}}, -0.03f, 0.03f, i == 0 ? feather[0] : Colors.lerp(feather[0], feather[1], 0.35f), feather[0]);
        }
        a.mat(k.darkMat).lathe(0, 0, new float[][]{{0.08f, -0.25f}, {0.22f, -0.1f}, {0.22f, 0.35f}, {0.17f, 0.45f}}, 12, 0xFF2B2D33);
    }

    /** A firework rocket lying along +X, for a crossbow loaded with one. */
    public static void rocket(Mesh m) {
        Mesh a = m.rotatedZ(-90f, 0, 0);
        a.mat(new Material(0f, 0.4f, 0f, 0.1f, Grain.WOOD, 0.7f)).cylinder(0, 0, 5f, 0, 0.16f, 10, 0xFFC79B63);
        a.mat(Material.PLASTIC).lathe(0, 0, new float[][]{{0.75f, 3.6f}, {0.95f, 3.8f}, {0.95f, 7.4f}, {0.75f, 7.6f}}, 24, 0xFFD8323A);
        for (float y : new float[]{4.4f, 5.6f, 6.8f}) {
            a.mat(Material.PLASTIC).lathe(0, 0, new float[][]{{0.96f, y - 0.22f}, {1.0f, y - 0.18f}, {1.0f, y + 0.18f}, {0.96f, y + 0.22f}}, 24, 0xFFF6F3EC);
        }
        a.mat(Material.LACQUER).lathe(0, 0, new float[][]{{1.15f, 7.4f}, {1.05f, 7.6f}, {0.02f, 9.6f}}, 24, 0xFFE8E4DA);
    }

    // ------------------------------------------------------------------ crossbow

    static void crossbowStock(Mesh m, Kit k) {
        Material bm = bowMat(k);
        Material mat = bm.pattern() == Grain.WOOD ? bm.grain(Grain.WOOD_X) : bm;
        int c = style2(k);
        // Stock: a long body along X with a butt at the back and a groove on top (towards +Z).
        Mesh s = m.transformed(q -> q.rotateZ((float) -Math.PI / 2)); // now +Y runs along the arrow's path
        Shapes.body(s.mat(mat), new float[][]{Shapes.row(-10.2f, 0, -0.55f, 0.86f, 1.45f, 3f), Shapes.row(-9.4f, 0, -0.5f, 0.98f, 1.5f, 3f), Shapes.row(-7.0f, 0, -0.15f, 0.86f, 1.0f, 3f), Shapes.row(-4.2f, 0, 0, 0.90f, 0.92f, 3f),
                Shapes.row(0f, 0, 0, 0.92f, 0.92f, 3f), Shapes.row(4.6f, 0, 0, 0.86f, 0.86f, 3f), Shapes.row(6.4f, 0, 0, 0.78f, 0.78f, 3f)}, 6, 28, c);
        s.mat(k.darkMat).roundedBox(-0.95f, 5.0f, -1.0f, 0.95f, 6.9f, 0.95f, 0.25f, 3, k.style == Style.NEON ? 0xFF343A48 : k.dark);
        s.mat(k.darkMat).roundedBox(-1.05f, -10.6f, -2.0f, 1.05f, -9.8f, 0.95f, 0.25f, 3, k.style == Style.NEON ? 0xFF343A48 : k.dark);
        // Rail and nut on top.
        s.mat(k.style == Style.NEON ? k.darkMat : Material.STEEL).roundedBox(-0.34f, -5.4f, 0.75f, 0.34f, 6.3f, 1.06f, 0.10f, 2, k.style == Style.NEON ? 0xFF434A5C : 0xFFB6BEC8);
        s.mat(k.trimMat).roundedBox(-0.62f, -6.4f, 0.7f, 0.62f, -5.5f, 1.5f, 0.2f, 3, k.trim);
        // Trigger and guard underneath.
        s.mat(k.darkMat).tube(new float[][]{{0, -3.2f, -0.8f, 0.14f}, {0, -3.6f, -2.0f, 0.14f}, {0, -5.4f, -2.1f, 0.14f}, {0, -6.2f, -0.9f, 0.14f}}, 20, 8, k.dark);
        s.mat(k.trimMat).tube(new float[][]{{0, -4.7f, -0.8f, 0.14f}, {0, -4.8f, -1.3f, 0.12f}, {0, -4.4f, -1.75f, 0.08f}}, 10, 8, k.trim);
        // Stirrup in front.
        s.mat(k.style == Style.NEON ? k.trimMat : Material.STEEL).tube(new float[][]{{-0.8f, 6.6f, 0, 0.17f}, {-1.0f, 8.2f, 0, 0.17f}, {0, 9.0f, 0, 0.17f}, {1.0f, 8.2f, 0, 0.17f}, {0.8f, 6.6f, 0, 0.17f}}, 26, 10, k.style == Style.NEON ? k.trim : 0xFFB6BEC8);
        switch (k.style) {
            case ROYAL -> {
                gem(s, k, 0, 2.0f, 0.90f, 0.40f, 0.6f);
                for (int q = -1; q <= 1; q += 2) {
                    s.mat(k.trimMat).tube(new float[][]{{q * 0.9f, 4.6f, 0.1f, 0.12f}, {q * 0.98f, 2.0f, 0.35f, 0.12f}, {q * 0.98f, -1.0f, -0.2f, 0.12f}, {q * 0.92f, -4.0f, 0.2f, 0.12f}}, 30, 8, k.trim);
                }
            }
            case NEON -> {
                for (int q = -1; q <= 1; q += 2) {
                    glowLine(s, new float[][]{{q * 0.94f, 4.4f, 0.2f, 0.10f}, {q * 0.96f, -4.2f, 0.2f, 0.10f}, {q * 0.92f, -8.6f, -0.2f, 0.10f}}, 16, k.trim, 0.32f);
                }
            }
            case RUNIC -> {
                for (int q = -1; q <= 1; q += 2) {
                    for (int i = 0; i < 5; i++) {
                        s.mat(new Material(0f, 0.2f, 1f, 0f)).capsule(q * 0.94f, 3.4f - i * 1.5f, -0.3f, q * 0.94f, 3.9f - i * 1.5f, 0.35f, 0.08f, 6, Colors.brighten(k.gem, 0.25f));
                    }
                }
            }
            case CRYSTAL -> {
                KnifeModels.shard(s.mat(k.mainMat), 0, 5.6f, -0.9f, 0.5f, 2.4f, 0, 0.9f, 6, k.main);
                KnifeModels.shard(s, 0, -9.6f, -0.6f, 0.62f, -2.2f, 0, 0, 6, k.main);
            }
            default -> {
            }
        }
    }

    private static int style2(Kit k) {
        return k.style == Style.ROYAL ? 0xFF6A2E1E : k.style == Style.CRYSTAL ? 0xFFC9D3DE : bowColor(k);
    }

    /** Where the crossbow string is tied on the +Y limb for a draw of 0..1. */
    public static float[] crossbowNock(float pull) {
        return new float[]{3.0f - 1.35f * pull, 7.2f - 0.75f * pull};
    }

    /** The +Y limb of the crossbow. */
    public static void crossbowLimb(Mesh m, Style style, Tier tier, float pull) {
        Kit k = kit(style, tier);
        float[] n = crossbowNock(pull);
        Material mat = style == Style.CLASSIC || style == Style.RUNIC ? new Material(0.95f, 0.6f, 0f, 0.1f, Grain.BRUSHED, 1f) : style == Style.CRYSTAL ? k.mainMat : bowMat(k);
        int c = style == Style.CLASSIC ? 0xFF8D959F : style == Style.RUNIC ? 0xFF4A505C : style == Style.CRYSTAL ? k.main : style == Style.ROYAL ? 0xFFFFCF5E : bowColor(k);
        if (style == Style.ROYAL) {
            mat = Material.GOLD;
        }
        float[][] p = {{5.7f, 0.6f, 0.62f, 0.52f}, {5.9f - 0.2f * pull, 2.8f, 0.55f, 0.50f}, {5.2f - 0.7f * pull, 5.2f - 0.2f * pull, 0.44f, 0.46f}, {n[0] + 0.25f, n[1] + 0.05f, 0.32f, 0.40f}, {n[0] + 0.1f, n[1] + 0.75f, 0.16f, 0.26f}};
        beak(m, p, 26, mat, (u, v) -> Colors.lerp(c, Colors.brighten(c, 0.12f), v));
        m.mat(k.trimMat).tube(new float[][]{{n[0] + 0.28f, n[1] - 0.2f, 0, 0.42f}, {n[0] + 0.2f, n[1] + 0.25f, 0, 0.40f}}, 4, 14, k.trim);
        if (style == Style.NEON) {
            glowLine(m, new float[][]{{6.25f, 1.0f, 0, 0.12f}, {6.4f - 0.2f * pull, 2.9f, 0, 0.12f}, {5.65f - 0.7f * pull, 5.4f - 0.2f * pull, 0, 0.11f}, {n[0] + 0.55f, n[1] + 0.2f, 0, 0.09f}}, 22, k.edge, 0.4f);
        }
    }

    // ------------------------------------------------------------------ shield

    static void shield(Mesh m, Kit k) {
        // Arm strap and handle at the back, the same place as the game's shield handle.
        m.mat(new Material(0f, 0.3f, 0f, 0.15f, Grain.LEATHER, 0.8f)).tube(new float[][]{{0, -3.0f, 0.9f, 0.55f}, {0, -2.6f, -2.6f, 0.62f}, {0, 0f, -4.0f, 0.68f}, {0, 2.6f, -2.6f, 0.62f}, {0, 3.0f, 0.9f, 0.55f}}, 26, 14, 0xFF5A3A24);
        float[][] outline = switch (k.style) {
            case CLASSIC, RUNIC -> Shapes.smooth(Shapes.mirrored(new float[][]{{0, 11.4f}, {3.2f, 10.9f}, {6.0f, 10.4f}, {6.3f, 5.0f}, {6.1f, -1.5f}, {4.4f, -7.2f}, {1.6f, -10.6f}, {0, -11.6f}}), 5);
            case KATANA -> Shapes.circle(0, 0, 6.6f, 10.2f, 64);
            case ROYAL -> Shapes.smooth(Shapes.mirrored(new float[][]{{0, 11.8f}, {1.7f, 10.4f}, {4.0f, 10.8f}, {6.3f, 11.4f}, {6.0f, 8.0f}, {6.6f, 3.0f}, {6.0f, -3.4f}, {3.2f, -8.6f}, {0, -12.0f}}), 5);
            case NEON -> Shapes.mirrored(new float[][]{{0, 10.4f}, {4.4f, 10.9f}, {6.4f, 8.6f}, {6.4f, 2.4f}, {5.6f, 1.2f}, {6.2f, -1.4f}, {4.0f, -9.0f}, {0, -11.4f}});
            case CRYSTAL -> Shapes.mirrored(new float[][]{{0, 11.6f}, {3.6f, 9.6f}, {6.4f, 5.6f}, {6.2f, -1.6f}, {4.0f, -7.6f}, {0, -11.8f}});
        };
        int face = switch (k.style) {
            case CLASSIC -> 0xFF8A5A34;
            case RUNIC -> 0xFF4F3B31;
            case KATANA -> 0xFF7A1B22;
            case ROYAL -> 0xFF1E3A8A;
            case NEON -> 0xFF232833;
            case CRYSTAL -> k.main;
        };
        Material faceMat = switch (k.style) {
            case CLASSIC, RUNIC -> new Material(0f, 0.42f, 0f, 0.12f, Grain.WOOD, 1.6f);
            case KATANA -> new Material(0f, 0.92f, 0f, 0.25f);
            case ROYAL -> new Material(0.35f, 0.9f, 0f, 0.25f, Grain.BRUSHED, 2f);
            case NEON -> new Material(0.5f, 0.7f, 0f, 0.2f, Grain.CARBON, 1.6f);
            case CRYSTAL -> k.mainMat.grain(Grain.CRYSTAL, 3f);
        };
        // Curved board: bulges forward in the middle.
        bowl(m.mat(faceMat), KnifeModels.inset(outline, 0.5f), 1.15f, 1.0f, face);
        bowl(m.mat(new Material(0f, 0.3f, 0f, 0.1f, Grain.WOOD, 1.6f)), KnifeModels.inset(outline, 0.5f), 0.45f, 0.5f, k.style == Style.NEON || k.style == Style.CRYSTAL ? 0xFF3A404E : 0xFF6E4527);
        Material rimMat = k.style == Style.KATANA || k.style == Style.ROYAL ? k.trimMat : k.style == Style.CRYSTAL ? Material.CHROME : k.style == Style.CLASSIC ? new Material(0.95f, 0.6f, 0f, 0.1f, Grain.BRUSHED, 1.5f) : k.darkMat;
        int rim = k.style == Style.KATANA || k.style == Style.ROYAL ? k.trim : k.style == Style.CRYSTAL ? 0xFFDDE5EE : k.style == Style.CLASSIC ? 0xFFAEB6C0 : k.style == Style.NEON ? 0xFF3A4152 : k.dark;
        // Rim: a rounded band following the outline.
        int n = outline.length;
        float[][] inner = KnifeModels.inset(outline, 0.95f);
        for (int i = 0; i < n; i++) {
            float[] a = outline[i], b = outline[(i + 1) % n], c = inner[(i + 1) % n], d = inner[i];
            for (int q = 0; q < 6; q++) {
                float t0 = q / 6f, t1 = (q + 1) / 6f;
                m.mat(rimMat).smoothQuad(rimPoint(a, d, t0), rimPoint(b, c, t0), rimPoint(b, c, t1), rimPoint(a, d, t1), rim);
            }
        }
        switch (k.style) {
            case CLASSIC -> {
                for (float x : new float[]{-3.4f, 3.4f}) {
                    m.mat(Material.MATTE).capsule(x * 0.98f, -6.2f, 1.62f, x, 9.6f, 1.62f, 0.09f, 6, 0xFF4A2D18);
                }
                m.mat(Material.MATTE).capsule(0, -10.4f, 1.9f, 0, 10.4f, 1.9f, 0.09f, 6, 0xFF4A2D18);
                m.mat(rimMat).roundedBox(-5.8f, 0.0f, 1.45f, 5.8f, 2.4f, 2.45f, 0.3f, 3, rim);
                front(m, 1.2f, 1.9f).mat(rimMat).lathe(0, 0, new float[][]{{2.5f, 0}, {2.5f, 0.35f}, {2.1f, 0.75f}, {1.5f, 0.85f}, {1.5f, 0.85f}, {1.3f, 1.4f}, {0.7f, 1.85f}, {0, 2.0f}}, 32, Colors.brighten(rim, 0.15f));
                rivets(m, outline, 0.48f, 1.55f, 14, 0.24f, Material.STEEL, 0xFFE2E7EC);
            }
            case RUNIC -> {
                front(m, 0.8f, 1.7f).mat(rimMat).lathe(0, 0, new float[][]{{2.9f, 0}, {2.9f, 0.45f}, {2.4f, 0.8f}, {2.0f, 0.8f}, {2.0f, 0.5f}}, 8, rim);
                m.mat(k.gemMat).ellipsoid(0, 0.8f, 2.0f, 1.7f, 1.7f, 1.0f, 28, k.gem);
                m.mat(HALO).ellipsoid(0, 0.8f, 2.2f, 3.4f, 3.4f, 1.8f, 24, 0x40000000 | k.gem & 0xFFFFFF);
                for (int i = 0; i < 6; i++) {
                    double a = Math.PI / 6 + i * Math.PI / 3;
                    float x = (float) Math.cos(a) * 3.9f, y = 0.8f + (float) Math.sin(a) * 5.4f;
                    Mesh r = m.rotatedZ((float) Math.toDegrees(a) - 90, x, y);
                    float z = 1.95f;
                    r.mat(new Material(0f, 0.2f, 1f, 0f)).capsule(x, y - 0.8f, z, x, y + 0.8f, z, 0.13f, 6, Colors.brighten(k.gem, 0.25f));
                    r.capsule(x, y + 0.8f, z, x + 0.55f, y + 0.25f, z, 0.13f, 6, Colors.brighten(k.gem, 0.25f));
                    r.capsule(x, y + 0.1f, z, x + 0.55f, y - 0.4f, z, 0.13f, 6, Colors.brighten(k.gem, 0.25f));
                }
                rivets(m, outline, 0.48f, 1.55f, 12, 0.26f, Material.STEEL, 0xFF9BA3AF);
            }
            case KATANA -> {
                // Lacquer with a gold crest: five petals in a ring.
                m.mat(k.trimMat).torusZ(0, 0, 2.05f, 3.5f, 0.24f, 48, 10, k.trim);
                for (int i = 0; i < 5; i++) {
                    double a = Math.PI / 2 + i * Math.PI * 2 / 5;
                    m.mat(k.trimMat).ellipsoid((float) Math.cos(a) * 1.75f, (float) Math.sin(a) * 1.75f, 2.1f, 1.02f, 1.02f, 0.34f, 22, k.trim);
                }
                m.mat(k.trimMat).ellipsoid(0, 0, 2.25f, 0.62f, 0.62f, 0.4f, 20, 0xFFFFE6A0);
                rivets(m, outline, 0.48f, 1.55f, 16, 0.22f, k.trimMat, k.trim);
            }
            case ROYAL -> {
                // Quartered field with a crest of our own: a star, scrolls and a crown.
                m.mat(k.trimMat);
                float[][] star = new float[16][];
                for (int i = 0; i < 16; i++) {
                    double a = Math.PI * 2 * i / 16 + Math.PI / 2;
                    float r = i % 4 == 0 ? 3.9f : i % 2 == 0 ? 2.5f : 1.15f;
                    star[i] = new float[]{(float) Math.cos(a) * r, 0.6f + (float) Math.sin(a) * r * 1.15f};
                }
                m.extrudeBevel(star, 1.75f, 2.65f, 0.28f, k.trim, 0xFFFFF0BE, k.dark);
                m.mat(k.gemMat).ellipsoid(0, 0.6f, 2.6f, 0.85f, 0.95f, 0.5f, 26, k.gem);
                float[][] crown = {{-1.8f, 6.0f}, {1.8f, 6.0f}, {2.2f, 8.4f}, {1.1f, 7.3f}, {0, 8.9f}, {-1.1f, 7.3f}, {-2.2f, 8.4f}};
                m.mat(k.trimMat).extrudeBevel(crown, 1.6f, 2.35f, 0.18f, k.trim, 0xFFFFF0BE, k.dark);
                for (int q = -1; q <= 1; q += 2) {
                    m.mat(k.trimMat).tube(new float[][]{{q * 0.6f, -4.6f, 1.95f, 0.26f}, {q * 2.6f, -4.2f, 1.75f, 0.24f}, {q * 3.9f, -1.6f, 1.6f, 0.22f}, {q * 3.6f, 0.2f, 1.7f, 0.18f}, {q * 3.0f, -0.6f, 1.8f, 0.10f}}, 28, 10, k.trim);
                    m.tube(new float[][]{{q * 0.4f, -5.4f, 1.9f, 0.22f}, {q * 1.3f, -7.0f, 1.75f, 0.18f}, {q * 0.6f, -8.2f, 1.75f, 0.08f}}, 16, 10, k.trim);
                }
                rivets(m, outline, 0.48f, 1.55f, 16, 0.24f, k.trimMat, 0xFFFFE6A0);
            }
            case NEON -> {
                float[][] mid = KnifeModels.inset(outline, 1.9f);
                for (int i = 0; i < mid.length; i++) {
                    float[] a = mid[i], b = mid[(i + 1) % mid.length];
                    glowLine(m, new float[][]{{a[0], a[1], 1.72f, 0.12f}, {b[0], b[1], 1.72f, 0.12f}}, 2, k.edge, 0.45f);
                }
                for (int ring = 0; ring < 3; ring++) {
                    float[][] hex = Shapes.circle(0, 0.6f, 1.1f + ring * 1.0f, 1.1f + ring * 1.0f, 6);
                    for (int i = 0; i < 6; i++) {
                        float[] a = hex[i], b = hex[(i + 1) % 6];
                        if (ring == 1 && i % 3 == 0) {
                            continue;
                        }
                        glowLine(m, new float[][]{{a[0], a[1], 2.15f - ring * 0.12f, 0.10f}, {b[0], b[1], 2.15f - ring * 0.12f, 0.10f}}, 2, k.edge, 0.35f);
                    }
                }
                m.mat(new Material(0f, 0.3f, 1f, 0f)).ellipsoid(0, 0.6f, 2.0f, 0.55f, 0.55f, 0.35f, 6, Colors.brighten(k.edge, 0.4f));
            }
            case CRYSTAL -> {
                for (int i = 0; i < 8; i++) {
                    double a = i * Math.PI / 4;
                    float x = (float) Math.cos(a), y = (float) Math.sin(a);
                    Mesh r = m.transformed(q -> q.translate(x * 0.9f, 0.4f + y * 1.2f, 1.7f).rotateZ((float) a - (float) Math.PI / 2).rotateX(0.42f));
                    KnifeModels.shard(r.mat(k.mainMat.grain(Grain.CRYSTAL, 1.4f)), 0, 0, 0, i % 2 == 0 ? 1.0f : 0.72f, i % 2 == 0 ? 6.0f : 3.6f, 0, 0, 6, i % 2 == 0 ? Colors.brighten(k.main, 0.18f) : Colors.brighten(k.main, 0.35f));
                }
                m.mat(k.gemMat).ellipsoid(0, 0.4f, 2.3f, 1.3f, 1.3f, 0.9f, 12, Colors.brighten(k.gem, 0.3f));
                m.mat(k.trimMat).torusZ(0, 0.4f, 2.1f, 1.45f, 0.24f, 32, 10, k.trim);
            }
        }
    }

    /** A mesh whose +Y points out of the shield's face at height y, depth z. */
    private static Mesh front(Mesh m, float y, float z) {
        return m.transformed(q -> q.translate(0, y, z).rotateX((float) Math.PI / 2));
    }

    private static float[] rimPoint(float[] out, float[] in, float t) {
        // Half round band from the back edge over the front to the inside.
        double a = Math.PI * (t * 1.15 - 0.15);
        float mx = (out[0] + in[0]) / 2, my = (out[1] + in[1]) / 2, hx = (out[0] - in[0]) / 2, hy = (out[1] - in[1]) / 2;
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        float l = Math.max(1e-5f, (float) Math.sqrt(hx * hx + hy * hy));
        return new float[]{mx + hx * c, my + hy * c, 1.15f + 0.75f * s, hx / l * c, hy / l * c, s};
    }

    private static void rivets(Mesh m, float[][] outline, float in, float z, int count, float r, Material mat, int color) {
        float[][] p = KnifeModels.inset(outline, in);
        for (int i = 0; i < count; i++) {
            float[] a = p[i * p.length / count];
            m.mat(mat).ellipsoid(a[0], a[1], z + 0.32f, r, r, r * 0.8f, 12, color);
        }
    }

    /** A domed face over an outline: flat at the rim, {@code bulge} forward in the middle, at depth z. */
    private static void bowl(Mesh m, float[][] p, float z, float bulge, int color) {
        int n = p.length, rings = 7;
        for (int r = 0; r < rings; r++) {
            float a = r / (float) rings, b = (r + 1f) / rings;
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                m.smoothQuad(bowlPoint(p[i], a, z, bulge), bowlPoint(p[j], a, z, bulge), bowlPoint(p[j], b, z, bulge), bowlPoint(p[i], b, z, bulge), color);
            }
        }
    }

    private static float[] bowlPoint(float[] p, float t, float z, float bulge) {
        float k = 1 - t; // distance from the middle
        float x = p[0] * k, y = p[1] * k, l = Math.max(0.5f, (float) Math.sqrt(p[0] * p[0] + p[1] * p[1]));
        float slope = 2 * bulge * k / l, nx = p[0] / l * slope, ny = p[1] / l * slope, nl = (float) Math.sqrt(1 + slope * slope);
        return new float[]{x, y, z + bulge * (1 - k * k), nx / nl, ny / nl, 1 / nl};
    }
}
