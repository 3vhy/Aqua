package dev.aqua.client.cosmetic.character;

import dev.aqua.client.cosmetic.Grain;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.cosmetic.character.Figures.Head;
import dev.aqua.client.cosmetic.character.Rig.Bone;
import dev.aqua.client.cosmetic.model.Shapes;
import dev.aqua.client.render.Colors;

/** People and machines among the 3D characters. */
final class Folk {
    private Folk() {}

    private static final int[] SIDES = {-1, 1};

    private static final Head HEAD = new Head(-4.6f, 0f, 4.7f, 4.7f, 4.5f);

    /** Follows the shape of a torso: shoulders, waist, hips. */
    private static final float[][] TORSO = {{-0.9f, 0, 0, 0.02f, 0.02f, 2f}, {-0.7f, 0, 0, 1.6f, 1.5f, 2f}, {0.2f, 0, 0, 3.2f, 2.1f, 2.2f}, {1.8f, 0, 0, 3.9f, 2.5f, 2.3f}, {5f, 0, 0, 3.7f, 2.5f, 2.3f}, {8.5f, 0, 0, 3.4f, 2.4f, 2.3f}, {11.4f, 0, 0, 3.9f, 2.6f, 2.3f},
            {13f, 0, 0, 2.6f, 2.0f, 2.2f}, {13.3f, 0, 0, 0.02f, 0.02f, 2f}};

    /** A ring around the torso between two heights that follows its shape. */
    private static void band(Mesh m, float y0, float y1, float out, int color) {
        band(m, TORSO, y0, y1, out, out, color, color);
    }

    private static void band(Mesh m, float[][] body, float y0, float y1, float out0, float out1, int top, int bottom) {
        float[] a = at(body, y0), b = at(body, y1), c = at(body, (y0 + y1) / 2);
        float half = (out0 + out1) / 2;
        Shapes.body(m, new float[][]{{y0 - 0.03f, 0, 0, a[3] * 0.6f, a[4] * 0.6f, 2.3f}, {y0, 0, 0, a[3] + out0, a[4] + out0, 2.3f}, {(y0 + y1) / 2, 0, 0, c[3] + half, c[4] + half, 2.3f}, {y1, 0, 0, b[3] + out1, b[4] + out1, 2.3f}, {y1 + 0.03f, 0, 0, b[3] * 0.6f, b[4] * 0.6f, 2.3f}},
                4, 40, Figures.fade(top, bottom));
    }

    private static float[] at(float[][] rows, float y) {
        for (int i = 0; i < rows.length - 1; i++) {
            if (y <= rows[i + 1][0]) {
                float k = Math.max(0f, (y - rows[i][0]) / (rows[i + 1][0] - rows[i][0]));
                float[] o = rows[i].clone();
                for (int j = 0; j < o.length; j++) {
                    o[j] += (rows[i + 1][j] - rows[i][j]) * k;
                }
                return o;
            }
        }
        return rows[rows.length - 1];
    }

    private static Bone arm(int s) {
        return s < 0 ? Bone.RIGHT_ARM : Bone.LEFT_ARM;
    }

    private static Bone leg(int s) {
        return s < 0 ? Bone.RIGHT_LEG : Bone.LEFT_LEG;
    }

    // ------------------------------------------------------------------ robo

    static Rig robo() {
        Rig r = new Rig();
        int shell = 0xFFF2F5F8, low = 0xFFCBD5E0, dark = 0xFF333B4C, aqua = 0xFF34E3F5, orange = 0xFFFF9A3C;
        Material white = Figures.CERAMIC, metal = new Material(0.85f, 0.62f, 0f, 0.15f, Grain.BRUSHED, 1f), rubber = Material.RUBBER;
        Material light = new Material(0f, 0.3f, 1f, 0f);
        r.on(Bone.HEAD, m -> {
            m.mat(white);
            Figures.soft(m, 0, -5.1f, 0, 5.5f, 4.7f, 4.8f, 3.0f, 52, shell, low);
            // Dark glass face with a soft rim.
            m.mat(new Material(0.2f, 1f, 0f, 0.35f));
            Figures.soft(m, 0, -5.0f, -2.35f, 4.5f, 3.45f, 2.85f, 3.0f, 44, 0xFF18202F, 0xFF0C111C);
            m.mat(metal);
            m.cylinder(0, -1.2f, 0.6f, 0, 2.1f, 28, dark);
            for (int s : SIDES) {
                Mesh e = m.transformed(q -> q.translate(s * 5.35f, -5.0f, 0.1f).rotateZ(s * (float) Math.PI / 2));
                e.mat(metal).lathe(0, 0, new float[][]{{1.9f, 0.3f}, {1.95f, -0.45f}, {1.6f, -0.8f}, {1.2f, -0.85f}}, 32, dark);
                e.mat(light).lathe(0, 0, new float[][]{{1.2f, -0.7f}, {1.15f, -0.95f}, {0.8f, -1.0f}, {0.02f, -1.0f}}, 28, aqua);
                e.mat(white).lathe(0, 0, new float[][]{{0.75f, -0.9f}, {0.7f, -1.2f}, {0.02f, -1.35f}}, 24, shell);
            }
            m.mat(metal).lathe(0, 0, new float[][]{{1.3f, -9.5f}, {1.25f, -10.0f}, {0.6f, -10.25f}, {0.02f, -10.3f}}, 28, dark);
        });
        r.joint(Bone.HEAD, 0, -5.2f, 0, (m, p) -> {
            m.translate(p.lookX * 0.45f, p.lookY * 0.35f, 0);
            m.scale(1f, 1f - 0.90f * p.blink, 1f);
        }, m -> {
            for (int s : SIDES) {
                m.mat(light);
                Figures.soft(m, s * 1.95f, -5.2f, -5.12f, 0.80f, 1.30f, 0.16f, 2.6f, 24, 0xFFB8FBFF, aqua);
                m.mat(Figures.HALO).ellipsoid(s * 1.95f, -5.2f, -5.0f, 1.6f, 2.1f, 0.7f, 18, 0x5034E3F5);
            }
        });
        r.on(Bone.HEAD, m -> {
            float[][] smile = new float[7][];
            for (int i = 0; i < 7; i++) {
                float k = i / 3f - 1;
                smile[i] = new float[]{k * 0.95f, -3.05f + 0.42f * (1 - k * k), -5.12f, 0.15f};
            }
            m.mat(light).tube(smile, 16, 8, aqua);
        });
        // Antenna on a spring.
        Rig.Node rod = r.joint(Bone.HEAD, 0, -10.2f, 0, Figures.hang(0, 0f, -0.9f, -0.9f), m -> m.mat(Material.CHROME).tube(new float[][]{{0, -10.1f, 0, 0.26f}, {0, -12.4f, 0.1f, 0.18f}}, 4, 10, 0xFFD5DCE6));
        r.joint(rod, 0, -12.4f, 0, Figures.hang(1, 0f, -0.7f, -0.7f), m -> {
            m.mat(new Material(0f, 0.9f, 0.55f, 0.3f)).sphere(0, -13.2f, 0.1f, 0.95f, 22, orange);
            m.mat(Figures.SHINE).ellipsoid(-0.3f, -13.6f, -0.65f, 0.22f, 0.18f, 0.12f, 10, 0xFFFFFFFF);
            m.mat(Figures.HALO).sphere(0, -13.2f, 0.1f, 2.0f, 18, 0x40FF9A3C);
        });
        r.on(Bone.BODY, m -> {
            m.mat(white);
            Figures.soft(m, 0, 4.0f, 0, 4.7f, 4.6f, 3.4f, 2.9f, 48, shell, low);
            m.mat(rubber);
            for (int i = 0; i < 3; i++) {
                m.lathe(0, 0, new float[][]{{2.6f, 8.0f + i * 0.9f}, {2.95f, 8.3f + i * 0.9f}, {2.6f, 8.6f + i * 0.9f}}, 32, dark);
            }
            m.mat(white);
            Figures.soft(m, 0, 11.6f, 0, 4.0f, 1.9f, 3.0f, 2.8f, 40, shell, low);
            // Chest light in a ring, vents and a small badge.
            Mesh c = m.transformed(q -> q.translate(0, 3.7f, -3.25f).rotateX(-(float) Math.PI / 2));
            c.mat(metal).lathe(0, 0, new float[][]{{1.95f, -0.2f}, {1.95f, 0.18f}, {1.65f, 0.36f}, {1.35f, 0.30f}, {1.3f, 0.1f}}, 40, dark);
            c.mat(light).lathe(0, 0, new float[][]{{1.3f, 0.12f}, {1.1f, 0.22f}, {0.02f, 0.28f}}, 32, i -> i == 0 ? aqua : 0xFFDDFDFF);
            m.mat(Figures.HALO).ellipsoid(0, 3.7f, -3.4f, 3.0f, 3.0f, 0.9f, 24, 0x4034E3F5);
            m.mat(metal);
            for (int i = 0; i < 3; i++) {
                m.capsule(-1.4f + 0.1f * i, 6.6f + i * 0.55f, -3.25f + 0.12f * i, 1.4f - 0.1f * i, 6.6f + i * 0.55f, -3.25f + 0.12f * i, 0.15f, 8, 0xFF7E8B9E);
            }
            m.mat(Material.PLASTIC).ellipsoid(3.1f, 1.4f, -2.9f, 0.42f, 0.42f, 0.35f, 14, orange);
            // Back pack.
            m.mat(metal).roundedBox(-2.6f, 1.0f, 2.8f, 2.6f, 7.0f, 4.6f, 0.7f, 4, dark);
            for (int s : SIDES) {
                m.mat(light).capsule(s * 1.3f, 2.4f, 4.6f, s * 1.3f, 5.6f, 4.6f, 0.22f, 10, aqua);
            }
        });
        for (int s : SIDES) {
            int d = s;
            r.on(arm(s), m -> {
                m.mat(metal).sphere(d * 0.0f, -0.1f, 0, 1.75f, 28, dark);
                m.mat(white);
                Figures.soft(m, d * 0.6f, -0.3f, 0, 2.05f, 1.75f, 2.0f, 2.4f, 32, shell, low);
                m.mat(rubber);
                for (int i = 0; i < 4; i++) {
                    m.lathe(d * 0.75f, 0, new float[][]{{0.95f, 1.4f + i * 0.85f}, {1.18f, 1.75f + i * 0.85f}, {0.95f, 2.1f + i * 0.85f}}, 22, 0xFF4A5468);
                }
                m.mat(white);
                Figures.soft(m, d * 0.8f, 6.5f, 0, 1.75f, 1.9f, 1.75f, 2.7f, 32, shell, low);
                Figures.hoop(m.mat(light), d * 0.8f, 6.6f, 0, 1.74f, 0.13f, aqua);
                // Hand: a dark palm with three soft fingers curled around what it holds.
                m.mat(metal);
                Figures.soft(m, d * 0.8f, 8.8f, 0, 1.25f, 0.95f, 1.25f, 2.6f, 24, dark, dark);
                m.mat(white);
                for (int i = 0; i < 2; i++) {
                    float z = -0.75f + i * 1.5f;
                    m.tube(new float[][]{{d * 1.9f, 8.7f, z, 0.46f}, {d * 2.05f, 9.8f, z, 0.46f}, {d * 1.3f, 10.6f, z, 0.40f}}, 9, 12, shell);
                }
                m.tube(new float[][]{{-d * 0.25f, 8.7f, -0.5f, 0.46f}, {-d * 0.5f, 9.7f, -0.6f, 0.46f}, {d * 0.2f, 10.5f, -0.6f, 0.40f}}, 9, 12, shell);
            });
            r.on(leg(s), m -> {
                m.mat(metal).sphere(0, 0.2f, 0, 1.8f, 26, dark);
                m.mat(rubber);
                for (int i = 0; i < 3; i++) {
                    m.lathe(0, 0, new float[][]{{1.2f, 1.6f + i * 0.9f}, {1.45f, 1.95f + i * 0.9f}, {1.2f, 2.3f + i * 0.9f}}, 24, 0xFF4A5468);
                }
                m.mat(white);
                Figures.soft(m, 0, 6.8f, 0, 1.95f, 2.6f, 2.0f, 2.7f, 32, shell, low);
                m.mat(Material.PLASTIC).ellipsoid(0, 5.6f, -1.85f, 0.85f, 0.95f, 0.4f, 20, orange);
                Figures.shoe(m, white, 0xFFE7ECF2, dark, 2.35f, 3.9f);
                m.mat(light).capsule(-0.9f, 10.9f, -3.55f, 0.9f, 10.9f, -3.55f, 0.16f, 8, aqua);
            });
        }
        return r;
    }

    // ------------------------------------------------------------------ knight

    static Rig knight() {
        Rig r = new Rig();
        int steel = 0xFFC6CFDA, low = 0xFF8E9AAA, dark = 0xFF39404E, gold = 0xFFF0B94A, blue = 0xFF2453B8, red = 0xFFDB2F3F;
        Material plate = new Material(1f, 0.74f, 0f, 0.12f, Grain.BRUSHED, 1.4f), trim = Material.GOLD.withGloss(0.75f), mail = new Material(0.8f, 0.5f, 0f, 0.1f, Grain.SCALES, 0.38f);
        Head h = new Head(-4.7f, 0f, 4.9f, 5.0f, 4.9f);
        r.on(Bone.HEAD, m -> {
            float[][] helm = {{-9.9f, 0, 0.2f, 0.02f, 0.02f, 2f}, {-9.6f, 0, 0.2f, 1.9f, 2.0f, 2f}, {-8.0f, 0, 0.1f, 4.1f, 4.2f, 2f}, {-5.2f, 0, 0, 4.9f, 5.0f, 2f}, {-2.4f, 0, 0, 4.8f, 4.8f, 2f}, {-0.2f, 0, 0, 4.1f, 4.1f, 2f}, {0.5f, 0, 0, 4.4f, 4.4f, 2f}, {0.55f, 0, 0, 0.02f, 0.02f, 2f}};
            Shapes.body(m.mat(plate), helm, 5, 52, Figures.fade(steel, low));
            // The dark slit, set in a raised visor.
            m.mat(Material.MATTE).surface(40, 8, (u, v) -> 0xFF0B0E15, (u, v, o) -> {
                double a = Math.toRadians(-62 + 124 * u);
                float y = -5.9f + 2.0f * v;
                o.set(5.02f * (float) Math.sin(a), y, -5.10f * (float) Math.cos(a));
            });
            visor(m.mat(plate), -7.4f, -5.75f, 5.35f, 5.15f, 66, steel, low);
            visor(m.mat(plate), -3.95f, -0.6f, 5.45f, 4.75f, 60, steel, low);
            m.mat(trim);
            ring(m, -5.72f, 5.24f, 67, 0.19f, gold);
            ring(m, -3.98f, 5.40f, 61, 0.19f, gold);
            // Nose ridge and breathing holes.
            m.mat(trim).tube(new float[][]{{0, -4.0f, -5.55f, 0.24f}, {0, -2.4f, -5.45f, 0.30f}, {0, -0.7f, -4.95f, 0.16f}}, 12, 10, gold);
            for (int s : SIDES) {
                for (int i = 0; i < 6; i++) {
                    double a = Math.toRadians(s * (16 + (i / 2) * 11));
                    float y = -2.9f + (i % 2) * 1.05f;
                    m.mat(Material.MATTE).ellipsoid(5.38f * (float) Math.sin(a), y, -5.38f * (float) Math.cos(a), 0.24f, 0.24f, 0.24f, 12, 0xFF10131B);
                }
                Mesh e = m.transformed(q -> q.translate(s * 4.95f, -4.9f, -0.2f).rotateZ(s * (float) Math.PI / 2));
                e.mat(trim).lathe(0, 0, new float[][]{{1.05f, 0.3f}, {1.05f, -0.35f}, {0.7f, -0.62f}, {0.02f, -0.7f}}, 26, gold);
            }
            m.mat(trim).lathe(0, 0, new float[][]{{4.35f, -0.25f}, {4.72f, 0.05f}, {4.75f, 0.45f}, {4.3f, 0.7f}}, 48, gold);
            // Crest rail for the plume.
            m.tube(new float[][]{{0, -8.0f, -3.4f, 0.10f}, {0, -9.9f, -0.8f, 0.36f}, {0, -9.4f, 2.6f, 0.30f}, {0, -7.0f, 4.4f, 0.10f}}, 22, 10, gold);
        });
        // Eyes glowing in the dark of the visor.
        r.joint(Bone.HEAD, 0, -4.9f, 0, Figures.eyeMotion(0.4f), m -> {
            for (int s : SIDES) {
                Mesh e = h.on(m, s * 20, -4.85f, 0.28f);
                e.mat(Figures.SHINE).ellipsoid(0, 0, 0, 0.72f, 0.62f, 0.12f, 20, 0xFFBFF1FF);
                e.mat(Figures.HALO).ellipsoid(0, 0, -0.1f, 1.5f, 1.2f, 0.4f, 16, 0x6048C8FF);
            }
        });
        // Plume in three parts.
        Rig.Node last = null;
        for (int i = 0; i < 3; i++) {
            int k = i;
            float[][] path = {{0, -9.8f, 0.4f, 0.4f}, {0, -12.4f, 1.0f, 1.25f}, {0, -12.9f, 3.6f, 1.45f}, {0, -10.8f, 6.4f, 1.35f}, {0, -7.4f, 7.7f, 1.05f}, {0, -4.6f, 7.7f, 0.10f}};
            float[] c = Mesh.spline(path, k / 3f);
            java.util.function.Consumer<Mesh> b = m -> {
                // Feather strands around the curve.
                m.mat(new Material(0f, 0.3f, 0f, 0.6f, Grain.FUR, 1f));
                float t0 = k / 3f - (k == 0 ? 0f : 0.04f), t1 = (k + 1) / 3f;
                for (int j = 0; j < 9; j++) {
                    double a = Math.PI * 2 * j / 9;
                    float[][] q = new float[6][];
                    for (int n = 0; n < 6; n++) {
                        float[] p = Mesh.spline(path, t0 + (t1 - t0) * n / 5f);
                        float o = j == 0 ? 0f : p[3] * 0.62f;
                        q[n] = new float[]{p[0] + o * (float) Math.cos(a) * 0.8f, p[1] + o * (float) Math.sin(a) * 0.8f, p[2] + o * (float) Math.sin(a) * 0.5f, Math.max(0.05f, p[3] * (j == 0 ? 0.72f : 0.46f))};
                    }
                    m.tube(q, 12, 10, j % 2 == 0 ? red : 0xFFB71F33);
                }
            };
            Rig.Motion mo = (m, p) -> {
                m.rotateX((float) Math.toRadians((k == 0 ? 0.6f : 1f) * (4f * p.wave(0.35f, -k * 0.15f) + p.dragBack * -12f + p.dragUp * 16f)));
                m.rotateZ((float) Math.toRadians(-p.dragSide * 12f + p.dragTurn * 0.15f));
            };
            last = i == 0 ? r.joint(Bone.HEAD, c[0], c[1], c[2], mo, b) : r.joint(last, c[0], c[1], c[2], mo, b);
        }
        r.on(Bone.BODY, m -> {
            Shapes.body(m.mat(mail), TORSO, 5, 44, Figures.fade(0xFF8F9AAA, 0xFF6F7988));
            // Breastplate with a ridge, gorget, tabard and belt.
            float[][] chest = {{-0.6f, 0, 0, 0.02f, 0.02f, 2f}, {-0.4f, 0, 0, 2.4f, 2.0f, 2f}, {0.8f, 0, -0.1f, 4.1f, 2.8f, 2.2f}, {3.4f, 0, -0.3f, 4.5f, 3.3f, 2.1f}, {6.4f, 0, -0.1f, 3.9f, 2.9f, 2.2f}, {7.6f, 0, 0, 3.7f, 2.7f, 2.2f}, {7.65f, 0, 0, 0.02f, 0.02f, 2f}};
            Shapes.body(m.mat(plate), chest, 5, 48, Figures.fade(steel, low));
            m.mat(trim);
            band(m, chest, 7.2f, 7.75f, 0.12f, 0.12f, gold, gold);
            m.lathe(0, 0, new float[][]{{2.5f, -0.9f}, {3.1f, -0.6f}, {3.5f, 0.1f}, {3.3f, 0.35f}}, 36, gold);
            band(m.mat(plate), chest, 7.8f, 9.0f, 0.10f, 0.35f, steel, low);
            m.mat(Figures.LEATHER);
            band(m, 9.0f, 10.4f, 0.55f, 0xFF6A4128);
            m.mat(trim).roundedBox(-1.1f, 8.95f, -3.55f, 1.1f, 10.45f, -2.9f, 0.25f, 3, gold);
            // Emblem: a star of our own.
            float[][] star = new float[8][];
            for (int i = 0; i < 8; i++) {
                double a = Math.PI * 2 * i / 8 - Math.PI / 2;
                float q = i % 2 == 0 ? 1.45f : 0.55f;
                star[i] = new float[]{(float) Math.cos(a) * q, 3.4f + (float) Math.sin(a) * q};
            }
            m.mat(trim).extrudeBevel(star, -3.95f, -3.45f, 0.16f, gold, 0xFFFFE9A8, 0xFFB17F27);
        });
        // Tabard front and back.
        for (int s : SIDES) {
            int d = s;
            r.joint(Bone.BODY, 0, 10f, d * 2.9f, (m, p) -> {
                float a = d < 0 ? -p.stride * 16f * Math.abs((float) Math.sin(p.walk * 0.6662f)) - 62f * p.sit : Math.max(0f, p.dragBack * 22f + p.dragUp * 20f) + p.stride * 6f;
                m.rotateX((float) Math.toRadians(a + d * 1.5f * p.wave(0.3f, 0)));
                m.rotateZ((float) Math.toRadians(-p.dragSide * 8f));
            }, m -> {
                m.mat(Figures.CLOTH);
                Figures.strip(m, 0, d * 3.05f, 10.0f, 15.6f, 2.1f, 2.5f, 0.17f, blue, 0xFF1C429A);
                m.mat(Figures.SILK);
                Figures.strip(m, 0, d * 3.05f, 15.6f, 16.3f, 2.5f, 2.55f, 0.20f, gold, gold);
            });
        }
        cape(r, 0xFFB22237, 0xFF7C1528, gold, 3.6f, 13.8f, 3);
        for (int s : SIDES) {
            int d = s;
            r.on(arm(s), m -> {
                m.mat(mail);
                Figures.arm(m, d, 26, 0xFF8F9AAA, 0xFF7C8797, -1.4f, 1.3f, 0.4f, 1.75f, 4.5f, 1.55f, 7f, 1.5f);
                // Pauldron: three lames.
                for (int i = 2; i >= 0; i--) {
                    float y = -0.9f + i * 1.15f, q = 2.45f - i * 0.16f;
                    m.mat(plate).surface(34, 10, (u, v) -> v > 0.86f ? gold : Colors.lerp(steel, low, v * 0.7f), (u, v, o) -> {
                        double a = u * Math.PI * 2, b = v * Math.PI * 0.56;
                        o.set(d * 0.45f + q * (float) Math.sin(b) * (float) Math.cos(a), y + 0.6f - q * 0.92f * (float) Math.cos(b), q * (float) Math.sin(b) * (float) Math.sin(a));
                    });
                }
                m.mat(plate).ellipsoid(d * 1.4f, 4.3f, 0.9f, 1.15f, 1.05f, 1.15f, 22, steel);
                m.lathe(d * 0.8f, 0, new float[][]{{1.6f, 5.0f}, {1.85f, 5.2f}, {1.75f, 7.0f}, {2.2f, 7.9f}, {2.1f, 8.1f}, {1.4f, 8.1f}}, 32, i -> i >= 3 ? gold : steel);
                m.mat(plate);
                Figures.hand(m, d, 1.6f, 0xFFAEB8C6);
            });
            r.on(leg(s), m -> {
                m.mat(mail);
                Figures.leg(m, 2.0f, 1.6f, 1.5f, 0xFF7C8797, 0xFF6A7484);
                m.mat(plate);
                Shapes.body(m, new float[][]{{0.8f, 0, 0, 0.5f, 0.5f, 2f}, {0.9f, 0, -0.1f, 2.15f, 2.2f, 2f}, {4.2f, 0, -0.1f, 1.95f, 2.0f, 2f}, {4.25f, 0, 0, 0.5f, 0.5f, 2f}}, 4, 32, Figures.fade(steel, low));
                m.ellipsoid(0, 5.4f, -0.9f, 1.6f, 1.35f, 1.55f, 26, steel);
                m.mat(trim).torusZ(0, 5.4f, -1.7f, 0.95f, 0.16f, 26, 8, gold);
                m.mat(plate).lathe(0, 0, new float[][]{{1.6f, 6.4f}, {1.98f, 6.6f}, {2.05f, 8.2f}, {1.75f, 10.4f}, {1.4f, 10.6f}}, 34, steel);
                Figures.shoe(m, plate, 0xFFB9C3D0, dark, 2.1f, 3.8f);
                for (int i = 0; i < 2; i++) {
                    m.mat(trim).tube(new float[][]{{-1.75f + i * 0.35f, 11.2f, -1.6f - i * 1.0f, 0.10f}, {0, 9.75f + i * 0.42f, -1.7f - i * 1.05f, 0.14f}, {1.75f - i * 0.35f, 11.2f, -1.6f - i * 1.0f, 0.10f}}, 14, 8, gold);
                }
            });
        }
        return r;
    }

    private static void visor(Mesh m, float y0, float y1, float r0, float r1, float half, int top, int bottom) {
        m.surface(44, 10, Figures.fade(top, bottom), (u, v, o) -> {
            double a = Math.toRadians(-half + 2 * half * u);
            float q = r0 + (r1 - r0) * v + 0.22f * (float) Math.sin(v * Math.PI), out = (float) Math.pow(Math.max(0, Math.cos(a)), 6) * 0.35f;
            o.set(q * (float) Math.sin(a), y0 + (y1 - y0) * v, -(q + out) * (float) Math.cos(a));
        });
    }

    private static void ring(Mesh m, float y, float r, float half, float thick, int color) {
        float[][] p = new float[9][];
        for (int i = 0; i < 9; i++) {
            double a = Math.toRadians(-half + 2 * half * i / 8);
            float out = (float) Math.pow(Math.max(0, Math.cos(a)), 6) * 0.35f;
            p[i] = new float[]{r * (float) Math.sin(a), y, -(r + out) * (float) Math.cos(a), thick};
        }
        m.tube(p, 32, 10, color);
    }

    /** A cape in parts from the shoulders down. */
    private static void cape(Rig r, int out, int in, int hem, float half, float len, int parts) {
        Rig.Node last = null;
        for (int i = 0; i < parts; i++) {
            float y0 = 0.4f + len * i / parts, y1 = 0.4f + len * (i + 1) / parts, w0 = half + 1.3f * i / parts, w1 = half + 1.3f * (i + 1) / parts;
            float z0 = 2.9f + 0.5f * i, z1 = 2.9f + 0.5f * (i + 1);
            int k = i;
            java.util.function.Consumer<Mesh> b = m -> {
                m.mat(new Material(0.05f, 0.30f, 0f, 0.5f, Grain.CLOTH, 0.7f));
                int seg = 26;
                for (int side = -1; side <= 1; side += 2) {
                    float off = side * 0.12f;
                    int c0 = side > 0 ? out : in;
                    m.surface(seg, 9, (u, v) -> hem != 0 && (k == parts - 1 && v > 0.86f || u < 0.05f || u > 0.95f) ? hem : Colors.darken(c0, 0.10f * (k + v) / parts), (u, v, o) -> {
                        float q = u * 2 - 1, w = w0 + (w1 - w0) * v, depth = (k + v) / parts;
                        o.set(q * w, y0 + (y1 - y0) * v + (v == 0 ? -0.05f : 0f), z0 + (z1 - z0) * v + off + 0.42f * depth * (float) Math.cos(q * 9.5f) - 1.3f * q * q);
                    });
                }
            };
            last = i == 0 ? r.joint(Bone.BODY, 0, y0, 2.6f, Figures.hang(0, 3f, 1f, 0.35f), b) : r.joint(last, 0, y0, z0, Figures.hang(i, 0f, 0.6f, 0.35f), b);
        }
    }

    // ------------------------------------------------------------------ astral

    static Rig astral() {
        Rig r = new Rig();
        int night = 0xFF232A5E, deep = 0xFF12163A, gold = 0xFFF2C25A, glow = 0xFFFFE9A6;
        Material cloth = new Material(0.05f, 0.30f, 0f, 0.55f, Grain.CLOTH, 0.7f), stars = new Material(0.1f, 0.5f, 0.2f, 0.5f, Grain.NEBULA, 2.2f), trim = Material.GOLD.withGloss(0.7f);
        r.on(Bone.HEAD, m -> {
            // A deep hood with a pointed top that falls back.
            for (int side = 0; side < 2; side++) {
                float k = side == 0 ? 1f : 0.90f;
                m.mat(side == 0 ? cloth : stars).surface(60, 32, side == 0 ? (u, v) -> v > 0.955f ? gold : Colors.lerp(0xFF2C3576, night, v) : (u, v) -> 0xFF1B1F52, (u, v, o) -> {
                    double open = Math.toRadians(180 - 50), b = v * open, a = u * Math.PI * 2;
                    float s = (float) Math.sin(b), c = (float) Math.cos(b), x = s * (float) Math.cos(a), y = s * (float) Math.sin(a);
                    // The opening is taller than wide and comes to a soft point at the top.
                    float up = Math.max(0f, -y), peak = (float) Math.pow(up, 3) * v * 1.5f, narrow = 1f - 0.16f * v * v * Math.abs(y);
                    o.set(5.7f * k * x * narrow, -4.7f + 5.6f * k * y - peak, 0.4f + 5.4f * k * c - 0.5f * v * v);
                });
            }
            m.mat(new Material(0f, 0.25f, 0f, 0.1f)).ellipsoid(0, -4.3f, -0.2f, 4.4f, 4.4f, 4.3f, 34, 0xFF0B0D22);
            // Clasp and collar.
            m.mat(cloth).lathe(0, 0, new float[][]{{3.4f, -0.4f}, {4.3f, 0.0f}, {4.6f, 0.9f}, {3.6f, 1.2f}}, 44, night);
            m.mat(trim).lathe(0, 0, new float[][]{{4.45f, 0.65f}, {4.78f, 0.85f}, {4.5f, 1.1f}}, 44, gold);
        });
        r.joint(Bone.HEAD, 0, -9.5f, 3.4f, Figures.tail(1, 7f, 0f), m -> m.mat(cloth).tube(new float[][]{{0, -7.6f, 1.6f, 3.1f}, {0, -8.1f, 4.4f, 2.45f}, {0, -6.6f, 7.2f, 1.35f}, {0, -4.4f, 8.6f, 0.1f}}, 16, 22, Colors.lerp(night, 0xFF2C3576, 0.5f)));
        Head face = new Head(-4.3f, -0.2f, 4.4f, 4.4f, 4.3f);
        r.joint(Bone.HEAD, 0, -4.4f, 0, Figures.eyeMotion(0.3f), m -> {
            for (int s : SIDES) {
                Mesh e = face.on(m, s * 22, -4.4f, 0.05f).rotatedZ(s * 9f, 0, 0);
                e.mat(Figures.SHINE).ellipsoid(0, 0, 0, 0.95f, 1.2f, 0.16f, 24, Figures.fade(0xFFFFFBE6, 0xFFFFC94F));
                e.mat(Figures.HALO).ellipsoid(0, 0, -0.05f, 2.0f, 2.2f, 0.5f, 18, 0x60FFCB55);
            }
        });
        r.on(Bone.BODY, m -> {
            Shapes.body(m.mat(cloth), TORSO, 5, 44, Figures.fade(night, night));
            // Robe that opens at the front over a starry lining.
            float[][] robe = {{8.6f, 0, 0, 3.0f, 2.0f, 2.2f}, {8.8f, 0, 0, 3.65f, 2.65f, 2.2f}, {12f, 0, 0, 4.4f, 3.3f, 2.2f}, {15.6f, 0, 0.1f, 5.1f, 4.0f, 2.2f}};
            for (int side = 0; side < 2; side++) {
                float k = side == 0 ? 0f : 0.14f;
                m.mat(side == 0 ? cloth : stars).surface(56, 14, (u, v) -> side0(u, v, gold, k == 0f ? Colors.lerp(night, deep, v * 0.6f) : 0xFF2A2F78), (u, v, o) -> {
                    float a = 0.79f + 0.92f * u;
                    Shapes.section(robe, a % 1f, v, o);
                    float fold = 0.22f * v * (float) Math.sin(u * 40);
                    o.x *= 1 - k / 5f + fold / 6f;
                    o.z *= 1 - k / 4f + fold / 5f;
                });
            }
            m.mat(trim);
            for (int s : SIDES) {
                m.tube(new float[][]{{s * 1.5f, 0.4f, -2.25f, 0.2f}, {s * 1.6f, 3f, -2.62f, 0.2f}, {s * 1.2f, 6f, -2.6f, 0.2f}, {s * 0.7f, 8.6f, -2.55f, 0.2f}}, 18, 10, gold);
            }
            m.mat(Figures.LEATHER);
            band(m, 8.2f, 9.5f, 0.42f, 0xFF3A2A5E);
            // Belt buckle: a sun disc.
            Mesh b = m.transformed(q -> q.translate(0, 8.85f, -2.95f).rotateX(-(float) Math.PI / 2));
            b.mat(trim).lathe(0, 0, new float[][]{{1.05f, 0f}, {1.05f, 0.3f}, {0.8f, 0.45f}, {0.6f, 0.4f}}, 30, gold);
            b.mat(Material.GEM.withEmissive(0.5f)).lathe(0, 0, new float[][]{{0.62f, 0.35f}, {0.45f, 0.6f}, {0.02f, 0.72f}}, 24, 0xFF7C6BFF);
            // Moon pendant.
            float[][] moon = new float[20][];
            for (int i = 0; i < 20; i++) {
                double a = i < 12 ? Math.toRadians(-125 + 250 * i / 11.0) : Math.toRadians(100 - 200 * (i - 12) / 7.0);
                float q = i < 12 ? 1.05f : 0.72f, ox = i < 12 ? 0f : 0.45f;
                moon[i] = new float[]{ox - q * (float) Math.cos(a), 3.0f + q * (float) Math.sin(a)};
            }
            m.mat(trim).extrudeBevel(moon, -3.05f, -2.6f, 0.12f, glow, 0xFFFFF3CC, gold);
        });
        cape(r, 0xFF1B2150, 0xFF3A2F86, gold, 3.8f, 14.6f, 3);
        // Little stars circling the shoulders.
        for (int i = 0; i < 3; i++) {
            int k = i;
            r.joint(Bone.BODY, 0, 1f, 0, (m, p) -> {
                double a = p.t * 0.9 + k * Math.PI * 2 / 3;
                m.translate(8.6f * (float) Math.cos(a), -2f + k * 1.6f + 0.9f * p.wave(0.25f, k * 0.33f), 7.6f * (float) Math.sin(a));
                m.rotateY((float) -a * 2f);
                m.rotateX(0.35f);
            }, m -> {
                float[][] star = new float[10][];
                for (int j = 0; j < 10; j++) {
                    double a = Math.PI * 2 * j / 10 - Math.PI / 2;
                    float q = j % 2 == 0 ? 0.95f : 0.42f;
                    star[j] = new float[]{(float) Math.cos(a) * q, 1f + (float) Math.sin(a) * q};
                }
                m.mat(new Material(0.6f, 0.8f, 0.55f, 0.3f)).extrudeBevel(star, -0.24f, 0.24f, 0.18f, glow, 0xFFFFF7D8, gold);
                m.mat(Figures.HALO).sphere(0, 1f, 0, 1.9f, 14, 0x48FFD978);
            });
        }
        for (int s : SIDES) {
            int d = s;
            r.on(arm(s), m -> {
                m.mat(cloth);
                Figures.arm(m, d, 28, night, 0xFF1D2350, -1.6f, 1.3f, 0.5f, 1.95f, 4f, 1.8f, 6.6f, 2.2f, 8.0f, 2.55f);
                m.mat(stars).ellipsoid(d * 0.8f, 8.0f, 0, 2.35f, 0.35f, 2.35f, 26, 0xFF2A2F78);
                Figures.hoop(m.mat(trim), d * 0.8f, 7.9f, 0, 2.55f, 0.22f, gold);
                Figures.hoop(m.mat(trim), d * 0.35f, 1.2f, 0, 1.98f, 0.14f, gold);
                m.mat(new Material(0f, 0.35f, 0f, 0.5f));
                Figures.hand(m, d, 1.45f, 0xFF4A4F9C);
            });
            r.on(leg(s), m -> {
                m.mat(cloth);
                Figures.leg(m, 2.0f, 1.65f, 1.55f, deep, 0xFF171B45);
                Figures.shoe(m, Figures.LEATHER, 0xFF3A2A5E, 0xFF1A1436, 2.05f, 3.5f);
                m.mat(trim).lathe(0, 0, new float[][]{{1.6f, 6.9f}, {1.95f, 7.1f}, {1.95f, 7.5f}, {1.6f, 7.7f}}, 30, gold);
                Shapes.body(m.mat(Figures.LEATHER), new float[][]{{7.4f, 0, 0, 1.0f, 1.0f, 2f}, {7.5f, 0, 0, 1.85f, 1.9f, 2f}, {10.6f, 0, 0, 1.75f, 1.8f, 2f}, {10.7f, 0, 0, 1f, 1f, 2f}}, 4, 28, 0xFF3A2A5E);
            });
        }
        return r;
    }

    private static int side0(float u, float v, int gold, int cloth) {
        return u < 0.03f || u > 0.97f || v > 0.93f ? gold : cloth;
    }

    // ------------------------------------------------------------------ sakura

    private static void lock(Mesh m, int c0, int c1, float[]... path) {
        m.tube(path, 14, 14, (u, v) -> Colors.lerp(c0, c1, v));
    }

    private static void blossom(Mesh m, float size, int petal) {
        for (int i = 0; i < 5; i++) {
            double a = Math.PI * 2 * i / 5 - Math.PI / 2;
            Mesh q = m.transformed(x -> x.rotateZ((float) a));
            q.mat(Figures.PLUSH).ellipsoid(size * 0.62f, 0, -0.05f, size * 0.55f, size * 0.42f, size * 0.16f, 18, petal);
        }
        m.mat(Material.PLASTIC).ellipsoid(0, 0, -0.15f, size * 0.26f, size * 0.26f, size * 0.2f, 12, 0xFFFFD35C);
    }

    static Rig sakura() {
        Rig r = new Rig();
        int hair = 0xFFFF9EC4, hairLow = 0xFFE86A9F, skin = 0xFFFFE2D0, robe = 0xFFFDF4F6, pink = 0xFFF47BA9, navy = 0xFF3A2D5C, red = 0xFFD8406E;
        r.on(Bone.HEAD, m -> {
            HEAD.skin(m, Figures.SKIN, 44, skin, 0xFFFFD2BC);
            HEAD.blush(m, 36, -2.7f, 0.9f, 0.5f, 0xFFFF7F98);
            m.mat(Material.SATIN);
            HEAD.smile(m, -2.35f, 6.5f, 0.42f, 0.13f, 0xFFA83A52);
            HEAD.on(m, 0, -3.3f, 0f).mat(Figures.SKIN).ellipsoid(0, 0, 0, 0.26f, 0.2f, 0.2f, 12, 0xFFFFCDB6);
            HEAD.brows(m.mat(Figures.HAIR), 23, -6.25f, 9, 0.12f, 0.16f, 0xFFC95385);
            for (int s : SIDES) {
                Figures.ball(m.mat(Figures.SKIN), s * 4.6f, -4.0f, 0.1f, 0.5f, 0.95f, 0.75f, 16, skin);
            }
            // Hair: a cap at the back, a parted fringe and long side locks.
            Figures.soft(m.mat(Figures.HAIR), 0, -5.5f, 0.85f, 5.15f, 5.0f, 4.75f, 2f, 48, 0xFFFFB4D2, hair);
            float[][] fringe = {{-4.4f, -4.4f, 0.95f}, {-3.1f, -5.6f, 1.05f}, {-1.6f, -6.0f, 1.05f}, {0.0f, -5.7f, 0.95f}, {1.5f, -6.2f, 1.05f}, {3.0f, -5.6f, 1.05f}, {4.4f, -4.4f, 0.95f}};
            for (int i = 0; i < fringe.length; i++) {
                float[] f = fringe[i];
                float zf = -(float) Math.sqrt(Math.max(0.2f, 1 - f[0] * f[0] / 27f)) * 4.75f;
                lock(m, 0xFFFFB9D6, i % 2 == 0 ? hair : 0xFFF98DB8, new float[]{f[0] * 0.18f + 0.6f, -10.3f, -0.6f, 0.75f}, new float[]{f[0] * 0.62f + 0.2f, -9.4f, zf * 0.72f, 1.15f}, new float[]{f[0] * 0.95f, -7.6f, zf * 1.03f, f[2]}, new float[]{f[0] * 1.05f - 0.2f, f[1], zf * 1.02f, 0.05f});
            }
            for (int s : SIDES) {
                lock(m, hair, hairLow, new float[]{s * 3.8f, -8.4f, -1.4f, 1.0f}, new float[]{s * 5.0f, -5.5f, -2.0f, 1.05f}, new float[]{s * 5.0f, -2.2f, -2.2f, 0.85f}, new float[]{s * 4.7f, 1.4f, -2.6f, 0.06f});
                lock(m, hair, hairLow, new float[]{s * 4.2f, -8.0f, 0.0f, 1.1f}, new float[]{s * 5.4f, -4.8f, -0.2f, 1.15f}, new float[]{s * 5.3f, -1.4f, 0.1f, 0.85f}, new float[]{s * 5.2f, 1.0f, 0.1f, 0.06f});
            }
            blossom(m.transformed(q -> q.translate(4.4f, -8.2f, -2.2f).rotateY(-1.0f).rotateX(-0.45f)), 1.65f, 0xFFFFE9F1);
            blossom(m.transformed(q -> q.translate(5.3f, -6.6f, -1.2f).rotateY(-1.25f).rotateX(-0.2f)), 1.0f, 0xFFFFC4DA);
        });
        r.joint(Bone.HEAD, 0, -4.3f, 0, Figures.eyeMotion(0.14f), m -> HEAD.irisEyes(m, 23, -4.2f, 1.05f, 1.38f, 0xFFE04F8E, 0xFF5B2440));
        // Long hair at the back in two moving parts.
        Rig.Node back = r.joint(Bone.HEAD, 0, -3.5f, 3.4f, Figures.hang(0, 2f, 0.6f, 0.6f), m -> {
            m.mat(Figures.HAIR);
            for (int i = 0; i < 7; i++) {
                float x = -3.9f + i * 1.3f, z = 3.9f - Math.abs(x) * 0.36f;
                lock(m, 0xFFFFB4D2, 0xFFF286B2, new float[]{x * 0.30f, -10.0f, 1.5f, 0.7f}, new float[]{x * 0.75f, -8.0f, z * 0.95f + 0.3f, 1.2f}, new float[]{x * 0.95f, -5.0f, z + 0.75f, 1.3f}, new float[]{x, -1.5f, z + 0.35f, 1.3f}, new float[]{x * 1.02f, 3.0f, z + 0.6f, 1.15f});
            }
        });
        r.joint(back, 0, 2.6f, 4.2f, Figures.hang(1, 0f, 0.7f, 0.8f), m -> {
            m.mat(Figures.HAIR);
            for (int i = 0; i < 7; i++) {
                float x = -3.9f + i * 1.3f, z = 3.9f - Math.abs(x) * 0.36f + 0.6f;
                lock(m, 0xFFF286B2, hairLow, new float[]{x * 1.02f, 2.4f, z, 1.15f}, new float[]{x * 1.0f, 5.4f, z + 0.3f, 0.95f}, new float[]{x * 0.9f + (i % 2 == 0 ? 0.3f : -0.3f), 8.6f + (i % 3) * 0.7f, z - 0.1f, 0.06f});
            }
        });
        r.on(Bone.BODY, m -> {
            Shapes.body(m.mat(Figures.CLOTH), TORSO, 5, 44, Figures.fade(robe, robe));
            Figures.ball(m.mat(Figures.SKIN), 0, -0.6f, -0.1f, 1.7f, 1.6f, 1.6f, 22, skin);
            // Crossed collar.
            for (int s : SIDES) {
                m.mat(Figures.SILK).tube(new float[][]{{s * 1.9f, -0.7f, 1.2f, 0.42f}, {s * 2.3f, 0.2f, -0.9f, 0.46f}, {s * 1.0f, 2.6f, -2.65f, 0.46f}, {-s * 0.9f, 5.4f, -2.7f, 0.40f}}, 20, 12, pink);
            }
            // Pleated skirt.
            float[][] skirt = {{8.2f, 0, 0, 3.2f, 2.2f, 2.2f}, {8.4f, 0, 0, 3.75f, 2.75f, 2.2f}, {11.5f, 0, 0, 4.9f, 3.7f, 2.1f}, {15.4f, 0, 0, 6.0f, 4.9f, 2f}};
            for (int side = 0; side < 2; side++) {
                float k = side == 0 ? 1f : 0.965f;
                m.mat(Figures.CLOTH).surface(120, 12, (u, v) -> v > 0.90f ? 0xFFFFD6E4 : Colors.lerp(pink, 0xFFE0588F, v), (u, v, o) -> {
                    Shapes.section(skirt, u, v, o);
                    float f = 1f + 0.045f * v * (float) Math.signum(Math.sin(u * Math.PI * 40)) * (float) Math.sqrt(Math.abs(Math.sin(u * Math.PI * 40)));
                    o.x *= k * f;
                    o.z *= k * f;
                });
            }
            // Sash and bow.
            m.mat(Figures.SILK);
            band(m, 6.3f, 8.9f, 0.32f, navy);
            m.mat(Material.GOLD).tube(new float[][]{{-3.6f, 7.6f, -1.7f, 0.17f}, {0, 7.6f, -2.95f, 0.2f}, {3.6f, 7.6f, -1.7f, 0.17f}}, 20, 9, 0xFFF2C25A);
            for (int s : SIDES) {
                Mesh q = m.transformed(x -> x.translate(0, 7.2f, 3.2f).rotateZ(s * -0.25f));
                Figures.soft(q.mat(Figures.SILK), s * 1.9f, 0, 0, 1.85f, 1.25f, 0.6f, 2.2f, 24, navy, 0xFF2B2147);
            }
            m.mat(Figures.SILK).ellipsoid(0, 7.2f, 3.4f, 0.75f, 0.85f, 0.6f, 18, 0xFF4B3B78);
            blossom(m.transformed(q -> q.translate(2.3f, 7.4f, -2.55f).rotateY(-0.55f)), 0.95f, 0xFFFFE9F1);
        });
        for (int s : SIDES) {
            int d = s;
            r.joint(Bone.BODY, d * 0.8f, 8f, 3.3f, Figures.hang(0, 4f, 0.7f, 0.7f), m -> {
                m.mat(Figures.SILK);
                Figures.strip(m.transformed(q -> q.rotateZ(-d * 0.10f)), d * 1.7f, 3.45f, 7.6f, 13.6f, 0.75f, 1.05f, 0.18f, navy, 0xFF2B2147);
            });
            r.on(arm(s), m -> {
                m.mat(Figures.CLOTH);
                // Wide sleeve with stripes at the cuff.
                Shapes.body(m, new float[][]{{-1.7f, d * 0.1f, 0, 0.02f, 0.02f, 2f}, {-1.2f, d * 0.1f, 0, 1.2f, 1.2f, 2f}, {0.6f, d * 0.3f, 0, 1.75f, 1.75f, 2f}, {4f, d * 0.7f, 0.2f, 1.7f, 2.0f, 2f}, {7.6f, d * 0.85f, 0.6f, 1.95f, 2.9f, 2f}, {7.65f, d * 0.85f, 0.6f, 0.02f, 0.02f, 2f}}, 6, 32,
                        (u, v) -> v > 0.56f && v < 0.62f || v > 0.67f && v < 0.80f ? pink : robe);
                m.mat(Figures.SKIN).capsule(d * 0.8f, 6.8f, 0, d * 0.8f, 8.6f, 0, 0.95f, 18, skin);
                Figures.hand(m, d, 1.25f, skin);
            });
            r.on(leg(s), m -> {
                m.mat(Figures.SKIN);
                Figures.leg(m, 1.75f, 1.35f, 1.25f, skin, 0xFFFFD6C2);
                Shapes.body(m.mat(Figures.CLOTH), new float[][]{{4.4f, 0, 0, 1.0f, 1.0f, 2f}, {4.5f, 0, 0, 1.62f, 1.62f, 2f}, {7f, 0, 0, 1.5f, 1.52f, 2f}, {10.7f, 0, 0, 1.45f, 1.45f, 2f}}, 5, 26, (u, v) -> v < 0.36f ? pink : 0xFFFFFFFF);
                Figures.shoe(m, Figures.CERAMIC, red, 0xFF6B2340, 1.85f, 3.2f);
                m.mat(Figures.CERAMIC).tube(new float[][]{{-1.6f, 10.2f, -0.9f, 0.18f}, {0, 9.3f, -1.5f, 0.2f}, {1.6f, 10.2f, -0.9f, 0.18f}}, 12, 8, 0xFFFFB9D0);
            });
        }
        return r;
    }

    // ------------------------------------------------------------------ shade

    static Rig shade() {
        Rig r = new Rig();
        int black = 0xFF2A2D3A, deep = 0xFF1A1C27, violet = 0xFF8E5BEA, light = 0xFFB78BFF, steel = 0xFF8C94A6, skin = 0xFFF0C8AC;
        Material wrap = new Material(0f, 0.22f, 0f, 0.45f, Grain.CLOTH, 0.5f);
        r.on(Bone.HEAD, m -> {
            HEAD.skin(m, Figures.SKIN, 40, skin, 0xFFE3B497);
            // Mask and hood leave a band free for the eyes.
            m.mat(wrap).surface(52, 16, (u, v) -> Colors.lerp(black, deep, v), (u, v, o) -> {
                double a = u * Math.PI * 2;
                float f = (float) Math.max(0, -Math.sin(a)), y0 = -3.55f + 0.35f * f * f, y = y0 + (0.35f - y0) * v;
                float k = (float) Math.sqrt(Math.max(0.02, 1 - Math.pow((y + 4.6f) / 5.0f, 2)));
                o.set(4.95f * k * (float) Math.cos(a), y, 4.75f * k * (float) Math.sin(a) * (1 + 0.05f * f));
            });
            Figures.soft(m.mat(wrap), 0, -5.2f, 0.75f, 5.1f, 5.05f, 4.75f, 2f, 48, 0xFF343848, black);
            for (int i = 0; i < 3; i++) {
                float y = -3.2f + i * 0.95f;
                HEAD.line(m, new float[][]{{-88, y - 0.5f, 0.15f}, {-40, y + 0.15f, 0.20f}, {0, y + 0.35f, 0.20f}, {40, y, 0.20f}, {88, y - 0.6f, 0.15f}}, 0.36f, 30, deep);
            }
            // Spiky dark hair above the band.
            m.mat(Figures.HAIR);
            float[][] spikes = {{-3.2f, -9.2f, -1.5f, -5.0f, -11.6f, -0.4f}, {-1.4f, -10.0f, -1.6f, -2.4f, -13.2f, 0.4f}, {0.6f, -10.2f, -1.4f, 0.9f, -13.8f, 1.0f}, {2.5f, -9.6f, -1.2f, 4.2f, -12.3f, 0.8f}, {-1.8f, -9.8f, 1.6f, -3.4f, -12.4f, 3.6f}, {1.4f, -9.9f, 1.8f, 2.6f, -12.8f, 4.0f}, {0f, -9.2f, 3.2f, -0.4f, -10.8f, 6.4f}};
            for (float[] p : spikes) {
                lock(m, 0xFF3A3352, 0xFF6C55A8, new float[]{p[0], p[1] + 1.2f, p[2], 1.55f}, new float[]{(p[0] + p[3]) / 2, (p[1] + p[4]) / 2, (p[2] + p[5]) / 2 - 0.3f, 1.0f}, new float[]{p[3], p[4], p[5], 0.05f});
            }
            // Headband with a metal plate.
            m.mat(Figures.SILK).surface(56, 8, (u, v) -> violet, (u, v, o) -> {
                double a = u * Math.PI * 2;
                float y = -7.7f + 1.75f * v, q = 5.34f + 0.16f * (float) Math.sin(v * Math.PI);
                float k = (float) Math.sqrt(1 - Math.pow((y + 4.9f) / 6.6f, 2));
                o.set(q * k * (float) Math.cos(a) * 1.02f, y, 0.35f + q * k * (float) Math.sin(a) * 0.99f);
            });
            m.mat(new Material(1f, 0.7f, 0f, 0.1f, Grain.BRUSHED, 1f)).surface(20, 10, (u, v) -> steel, (u, v, o) -> {
                double a = Math.toRadians(-27 + 54 * u);
                float y = -7.6f + 1.55f * v, edge = (float) Math.pow(Math.max(Math.abs(u * 2 - 1), Math.abs(v * 2 - 1)), 8);
                float k = (float) Math.sqrt(1 - Math.pow((y + 4.9f) / 6.6f, 2)) * (5.78f - 0.34f * edge);
                o.set(k * (float) Math.sin(a) * 1.02f, y, 0.35f - k * (float) Math.cos(a) * 0.99f);
            });
        });
        r.joint(Bone.HEAD, 0, -4.7f, 0, Figures.eyeMotion(0.18f), m -> HEAD.irisEyes(m, 22, -4.55f, 0.98f, 0.90f, violet, 0xFF15121F));
        // Band tails and scarf, streaming behind.
        for (int s : SIDES) {
            int d = s;
            Rig.Node a = r.joint(Bone.HEAD, d * 0.5f, -6.4f, 5.0f, Figures.hang(0, 34f, 0.8f, 1f), m -> {
                m.mat(Figures.SILK);
                if (d > 0) {
                    m.ellipsoid(0, -6.4f, 5.2f, 0.85f, 0.8f, 0.6f, 18, 0xFFA377F5);
                }
                Figures.strip(m, d * 0.75f, 5.35f, -6.2f, -1.6f, 0.62f, 0.8f, 0.15f, violet, violet);
            });
            r.joint(a, d * 0.75f, -1.8f, 5.35f, Figures.hang(1, -8f, 1f, 1.2f), m -> Figures.strip(m.mat(Figures.SILK), d * 0.75f, 5.35f, -1.8f, 2.8f - (d > 0 ? 0f : 0.8f), 0.8f, 0.95f, 0.15f, violet, 0xFF6B3CC4));
        }
        r.on(Bone.BODY, m -> {
            Shapes.body(m.mat(wrap), TORSO, 5, 44, Figures.fade(black, 0xFF232632));
            // Crossed jacket front, chest strap, sash.
            m.mat(wrap);
            for (int s : SIDES) {
                m.tube(new float[][]{{s * 2.4f, -0.4f, 0.8f, 0.45f}, {s * 2.7f, 0.6f, -1.4f, 0.5f}, {s * 0.8f, 3.4f, -2.65f, 0.48f}, {-s * 1.4f, 6.6f, -2.5f, 0.42f}}, 20, 12, deep);
            }
            m.mat(Figures.LEATHER).tube(new float[][]{{3.4f, 0.6f, -1.7f, 0.42f}, {1.2f, 3.6f, -2.95f, 0.45f}, {-1.4f, 6.4f, -2.9f, 0.45f}, {-3.6f, 8.8f, -1.6f, 0.42f}}, 22, 10, 0xFF5B4234);
            for (int i = 0; i < 3; i++) {
                float k = i - 1;
                Mesh q = m.transformed(x -> x.translate(-0.1f + k * -1.5f, 5.0f + k * 1.65f, -3.35f).rotateZ(0.72f));
                q.mat(Material.STEEL).extrudeBevel(new float[][]{{-0.26f, -1.0f}, {0.26f, -1.0f}, {0.34f, 0.5f}, {0, 1.35f}, {-0.34f, 0.5f}}, -0.14f, 0.14f, 0.10f, steel, 0xFFE3E8F0, steel);
            }
            m.mat(Figures.SILK);
            band(m, 8.4f, 10.2f, 0.40f, violet);
            m.mat(Figures.SILK).ellipsoid(-2.6f, 9.4f, -2.6f, 0.95f, 0.9f, 0.7f, 18, light);
            // Short jacket skirt.
            band(m.mat(wrap), TORSO, 10.0f, 13.2f, 0.35f, 2.1f, black, deep);
            Figures.scarf(m, -0.5f, 3.1f, 0.85f, violet, 0);
        });
        r.joint(Bone.BODY, -2.6f, 9.6f, -2.8f, (m, p) -> {
            m.rotateX((float) Math.toRadians(-8f - 40f * p.sit - 12f * p.stride + p.dragBack * 14f));
            m.rotateZ((float) Math.toRadians(5f - p.dragSide * 16f + 2.5f * p.wave(0.3f, 0)));
        }, m -> {
            m.mat(Figures.SILK);
            Figures.strip(m, -3.0f, -3.2f, 9.6f, 14.8f, 0.55f, 0.85f, 0.15f, violet, 0xFF6B3CC4);
            Figures.strip(m, -2.1f, -3.1f, 9.6f, 13.6f, 0.55f, 0.8f, 0.15f, light, violet);
        });
        Rig.Node sc = r.joint(Bone.BODY, 1.4f, 0.2f, 3.0f, Figures.hang(0, 22f, 1f, 1f), m -> Figures.strip(m.mat(wrap), 1.4f, 3.4f, 0f, 5.2f, 1.15f, 1.4f, 0.24f, violet, 0xFF7E4DD8));
        r.joint(sc, 1.4f, 5.0f, 3.4f, Figures.hang(1, -4f, 1f, 1.1f), m -> Figures.strip(m.mat(wrap), 1.4f, 3.4f, 4.9f, 10.4f, 1.4f, 1.6f, 0.24f, 0xFF7E4DD8, 0xFF5B31AE));
        for (int s : SIDES) {
            int d = s;
            r.on(arm(s), m -> {
                m.mat(wrap);
                Figures.arm(m, d, 28, black, 0xFF232632, -1.6f, 1.3f, 0.4f, 1.8f, 4.0f, 1.65f, 5.0f, 1.45f);
                // Bandaged forearm.
                for (int i = 0; i < 5; i++) {
                    int k = i;
                    Mesh q = m.transformed(x -> x.translate(d * 0.78f, 5.1f + k * 0.72f, 0).rotateZ(k % 2 == 0 ? 0.12f : -0.12f));
                    q.lathe(0, 0, new float[][]{{1.25f, -0.42f}, {1.52f, -0.22f}, {1.52f, 0.22f}, {1.25f, 0.42f}}, 26, i % 2 == 0 ? 0xFF4A4660 : 0xFF3C394F);
                }
                m.mat(new Material(1f, 0.7f, 0f, 0.1f, Grain.BRUSHED, 1f));
                Figures.soft(m, d * 1.75f, 6.3f, 0, 0.72f, 1.6f, 1.15f, 2.6f, 22, steel, 0xFF6F788A);
                m.mat(Figures.LEATHER);
                Figures.hand(m, d, 1.45f, 0xFF35323F);
            });
            r.on(leg(s), m -> {
                m.mat(wrap);
                Figures.leg(m, 2.05f, 1.85f, 1.35f, 0xFF232632, deep);
                for (int i = 0; i < 4; i++) {
                    int k = i;
                    Mesh q = m.transformed(x -> x.translate(0, 7.2f + k * 0.82f, 0).rotateZ(k % 2 == 0 ? 0.10f : -0.10f));
                    q.lathe(0, 0, new float[][]{{1.3f, -0.46f}, {1.68f - k * 0.04f, -0.25f}, {1.68f - k * 0.04f, 0.25f}, {1.3f, 0.46f}}, 26, i % 2 == 0 ? 0xFF4A4660 : 0xFF3C394F);
                }
                Figures.shoe(m, wrap, 0xFF2E3040, 0xFF12131B, 1.95f, 3.4f);
            });
        }
        return r;
    }
}
