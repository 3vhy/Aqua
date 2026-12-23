package dev.aqua.client.cosmetic.model;

import dev.aqua.client.cosmetic.Grain;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;

/**
 * Aqua's own knife and sword models. Local frame in pixels: +Y runs from the grip to the tip, +X is the
 * cutting side, Z the thickness; the blade starts near the origin and the grip fills y = -8..0.
 */
public final class KnifeModels {
    private KnifeModels() {}

    static final int BLACK = 0xFF121418;

    // ------------------------------------------------------------------ helpers

    /** A smooth curve through points, t spread evenly over them. */
    static Blade.Curve curve(float[]... p) {
        return (t, o) -> {
            float[] r = Mesh.spline(p, t);
            o[0] = r[0];
            o[1] = r[1];
        };
    }

    /** Straight lines through points {x, y, t}. */
    static Blade.Curve lines(float[]... p) {
        return (t, o) -> {
            int i = 0;
            while (i < p.length - 2 && t > p[i + 1][2]) {
                i++;
            }
            float k = Math.max(0f, Math.min(1f, (t - p[i][2]) / (p[i + 1][2] - p[i][2])));
            o[0] = p[i][0] + (p[i + 1][0] - p[i][0]) * k;
            o[1] = p[i][1] + (p[i + 1][1] - p[i][1]) * k;
        };
    }

    static float smooth(float a, float b, float t) {
        float k = Math.max(0f, Math.min(1f, (t - a) / (b - a)));
        return k * k * (3 - 2 * k);
    }

    /** 1 between a and b, easing in and out over s. */
    static float window(float a, float b, float s, float t) {
        return smooth(a - s, a + s, t) * (1 - smooth(b - s, b + s, t));
    }

    static Mesh.Paint lit(Mesh.Paint p, float brighten) {
        return (u, v) -> brighten >= 0 ? Colors.brighten(p.at(u, v), brighten) : Colors.darken(p.at(u, v), -brighten);
    }

    /** Flat-ground blade: spine chamfer, flat, hollow bevel and a polished cutting edge. */
    static Blade flatGround(Blade.Curve spine, Blade.Curve edge, float thick, float grindFrom, Finish f) {
        return new Blade(spine, edge, t -> thick * (1 - 0.35f * t) * (1 - 0.72f * smooth(0.86f, 1f, t)))
                .start(0f, 0.72f)
                .to(0.05f, 1f, f.bladeMat, lit(f.blade, 0.10f))
                .to(grindFrom, 1f, f.bladeMat, lit(f.blade, -0.06f))
                .to(grindFrom + 0.025f, 0.90f, Material.CHROME, lit(f.blade, 0.35f))
                .to(t -> 0.87f, t -> 0.22f, polished(f), 3, lit(f.blade, 0.20f))
                .to(1f, 0f, f.edgeMat, f.edge);
    }

    /** Both halves of a double-edged blade with a centre ridge; {@code fuller} is its half width (0 = none), up to {@code fullerEnd}. */
    static void doubleEdged(Mesh m, Blade.Curve centre, Blade.Curve right, float thick, float bevel, float fuller, float fullerEnd, int steps, Finish f) {
        for (int s = -1; s <= 1; s += 2) {
            int side = s;
            Blade.Curve edge = (t, o) -> {
                float[] c = new float[2];
                centre.at(t, c);
                right.at(t, o);
                o[0] = c[0] + (o[0] - c[0]) * side;
            };
            Blade b = new Blade(centre, edge, t -> thick * (1 - 0.3f * t) * (1 - 0.8f * smooth(0.9f, 1f, t))).steps(steps);
            if (fuller > 0) {
                Blade.Along floor = t -> 1 - 0.55f * window(0.02f, fullerEnd, 0.035f, t);
                b.start(t -> 0f, floor)
                        .to(t -> fuller * 0.62f, floor, f.bladeMat, 1, lit(f.blade, -0.16f))
                        .to(t -> fuller, t -> 1f, f.bladeMat, 2, lit(f.blade, -0.06f))
                        .to(bevel, 0.62f, f.bladeMat, f.blade);
            } else {
                b.start(0f, 1f).to(bevel, 0.5f, f.bladeMat, f.blade);
            }
            b.to(0.88f, 0.20f, polished(f), lit(f.blade, 0.20f)).to(1f, 0f, f.edgeMat, f.edge);
            b.draw(m);
        }
    }

    static void plate(Mesh m, Material mat, float[][] outline, float z0, float z1, float r, int color) {
        Shapes.plate(m.mat(mat), outline, z0, z1, r, 3, color, color);
    }

    /** Two domed scales on a tang: {@code outline} is shared, the tang shows as a bright line between them. */
    static void scales(Mesh m, float[][] outline, float tang, float thick, float dome, Finish f) {
        plate(m, f.metalMat, outline, -tang, tang, 0.05f, f.metal);
        for (int s = -1; s <= 1; s += 2) {
            Shapes.plate(m.mat(f.gripMat), inset(outline, 0.07f), s * tang, s * thick, 0.24f, 4, dome, f.grip, f.grip);
        }
    }

    static float[][] inset(float[][] p, float d) {
        int n = p.length;
        float area = 0;
        for (int i = 0; i < n; i++) {
            float[] a = p[i], b = p[(i + 1) % n];
            area += a[0] * b[1] - b[0] * a[1];
        }
        float dir = area > 0 ? 1 : -1;
        float[][] o = new float[n][];
        for (int i = 0; i < n; i++) {
            float[] a = p[(i + n - 1) % n], b = p[(i + 1) % n];
            float dx = b[0] - a[0], dy = b[1] - a[1], l = Math.max(1e-5f, (float) Math.sqrt(dx * dx + dy * dy));
            o[i] = new float[]{p[i][0] - dy / l * dir * d, p[i][1] + dx / l * dir * d};
        }
        return o;
    }

    /** A screw or pin with a hex socket. */
    static void screw(Mesh m, float x, float y, float half, float r, int color, Material mat) {
        Shapes.pin(m.mat(mat), x, y, half, r, color);
        for (int s = -1; s <= 1; s += 2) {
            float z = s * (half + r * 0.36f);
            float[][] hex = Shapes.circle(x, y, r * 0.42f, r * 0.42f, 6);
            Shapes.plate(m.mat(Material.MATTE), hex, z, z + s * r * 0.08f, 0.001f, 1, BLACK, BLACK);
        }
    }

    // ------------------------------------------------------------------ knives

    /** Karambit: a hooked claw, a grip with finger grooves and a ring at the butt. */
    public static void karambit(Mesh m, Finish f) {
        float[][] handle = Shapes.smooth(new float[][]{
                {-0.55f, 1.55f}, {-1.12f, 0.9f}, {-1.22f, -1.2f}, {-0.95f, -3.4f}, {-0.35f, -5.4f}, {0.35f, -6.55f}, {1.25f, -6.5f}, {1.42f, -5.7f},
                {1.02f, -4.75f}, {1.22f, -3.95f}, {0.82f, -3.0f}, {1.12f, -2.05f}, {0.78f, -1.1f}, {1.12f, -0.1f}, {1.55f, 0.55f}, {1.2f, 1.35f}, {0.4f, 1.75f}}, 5);
        scales(m, handle, 0.24f, 0.74f, 0.16f, f);
        // Finger ring, forged from the tang.
        m.mat(f.metalMat).torusZ(1.15f, -8.0f, 0, 1.72f, 0.40f, 44, 16, f.metal);
        m.mat(f.accentMat).torusZ(1.15f, -8.0f, 0, 1.40f, 0.20f, 40, 12, f.accent);
        plate(m, f.metalMat, Shapes.rounded(new float[][]{{0.1f, -6.3f}, {1.6f, -6.2f}, {1.9f, -6.9f}, {0.2f, -7.1f}}, 0.2f, 3), -0.4f, 0.4f, 0.15f, f.metal);
        for (float[] p : new float[][]{{0.55f, -5.35f}, {-0.1f, -2.6f}, {0.1f, 0.35f}}) {
            screw(m, p[0], p[1], 0.86f, 0.26f, f.metal, f.metalMat);
        }
        Blade.Curve spine = curve(new float[]{-0.98f, 0.6f}, new float[]{-1.42f, 2.6f}, new float[]{-1.28f, 4.8f}, new float[]{-0.35f, 7.0f}, new float[]{1.6f, 8.9f},
                new float[]{4.6f, 9.9f});
        Blade.Curve edge = curve(new float[]{1.25f, 0.9f}, new float[]{1.12f, 2.6f}, new float[]{1.18f, 4.1f}, new float[]{1.75f, 5.9f}, new float[]{2.85f, 7.8f},
                new float[]{4.6f, 9.9f});
        flatGround(spine, edge, 0.36f, 0.42f, f).steps(48).draw(m);
        // Thumb ramp: rounded notches along the spine.
        for (int k = 0; k < 6; k++) {
            float[] p = new float[2];
            spine.at(0.10f + k * 0.045f, p);
            m.mat(f.metalMat).capsule(p[0] + 0.02f, p[1], -0.30f, p[0] + 0.02f, p[1], 0.30f, 0.13f, 8, f.metal);
        }
        // Hole that lightens the blade.
        eyelet(m, -0.02f, 3.0f, 0.42f, 0.36f, f);
    }

    /** A dark hole with a polished rim, set in both sides of a blade of half thickness {@code half}. */
    static void eyelet(Mesh m, float x, float y, float r, float half, Finish f) {
        m.mat(f.metalMat).torusZ(x, y, half * 0.86f, r, 0.09f, 24, 8, f.metal);
        m.mat(f.metalMat).torusZ(x, y, -half * 0.86f, r, 0.09f, 24, 8, f.metal);
        float[][] c = Shapes.circle(x, y, r, r, 24);
        Shapes.plate(m.mat(Material.MATTE), c, -half * 1.02f, half * 1.02f, 0.01f, 1, 0xFF0A0B0E, 0xFF0A0B0E);
    }

    /** Butterfly knife blade with its tang, kicker pins and pivots. */
    public static void butterflyBlade(Mesh m, Finish f) {
        Blade.Curve spine = curve(new float[]{-0.62f, 1.1f}, new float[]{-0.64f, 3.0f}, new float[]{-0.62f, 5.2f}, new float[]{-0.60f, 7.2f}, new float[]{-0.36f, 9.2f},
                new float[]{0.62f, 12.0f});
        Blade.Curve edge = curve(new float[]{1.02f, 1.1f}, new float[]{1.12f, 3.2f}, new float[]{1.18f, 5.6f}, new float[]{1.22f, 7.8f}, new float[]{1.14f, 10.0f},
                new float[]{0.62f, 12.0f});
        new Blade(spine, edge, t -> 0.33f * (1 - 0.3f * t) * (1 - 0.75f * smooth(0.88f, 1f, t))).steps(44)
                .start(0f, 0.6f)
                .to(0.07f, 1f, f.bladeMat, lit(f.blade, 0.12f))
                .to(t -> 0.16f, t -> 1f, f.bladeMat, 1, f.blade)
                .to(t -> 0.22f, t -> 1 - 0.55f * window(0.06f, 0.62f, 0.045f, t), f.bladeMat, 1, lit(f.blade, -0.1f))
                .to(t -> 0.36f, t -> 1 - 0.55f * window(0.06f, 0.62f, 0.045f, t), f.bladeMat, 1, lit(f.blade, -0.16f))
                .to(t -> 0.42f, t -> 1f, f.bladeMat, 1, lit(f.blade, 0.05f))
                .to(0.50f, 1f, f.bladeMat, f.blade)
                .to(t -> 0.87f, t -> 0.25f, f.bladeMat, 3, lit(f.blade, 0.07f))
                .to(1f, 0f, f.edgeMat, f.edge).draw(m);
        plate(m, f.metalMat, Shapes.rounded(new float[][]{{-0.72f, -0.45f}, {0.72f, -0.45f}, {1.3f, 0.35f}, {1.12f, 1.2f}, {-0.64f, 1.25f}, {-1.0f, 0.4f}}, 0.25f, 4), -0.30f, 0.30f, 0.06f, f.metal);
        for (int s = -1; s <= 1; s += 2) {
            m.mat(Material.CHROME).capsule(s * 0.72f + 0.1f, 0.78f, -0.52f, s * 0.72f + 0.1f, 0.78f, 0.52f, 0.14f, 10, 0xFFE8ECF2);
        }
    }

    /** One handle of the butterfly knife, hanging down from its pivot at the origin; {@code latch} is the bite side. */
    public static void butterflyHandle(Mesh m, Finish f, boolean latch) {
        float w = 0.60f, y0 = -10.4f, y1 = 0.35f;
        for (int s = -1; s <= 1; s += 2) {
            float z0 = s * 0.40f, z1 = s * 0.74f;
            float[][] outer = Shapes.rounded(new float[][]{{-w, y1}, {w, y1}, {w + 0.06f, -3.0f}, {w, y0 + 0.4f}, {w - 0.3f, y0}, {-w + 0.3f, y0}, {-w, y0 + 0.4f}, {-w - 0.06f, -3.0f}}, 0.18f, 3);
            Shapes.plate(m.mat(f.gripMat), outer, z0, z1, 0.10f, 3, f.grip, f.grip);
            // Slots milled through the scale, with a coloured lining.
            for (int k = 0; k < 4; k++) {
                float a = -1.75f - k * 2.15f;
                float[][] slot = Shapes.rounded(new float[][]{{-0.24f, a}, {0.24f, a + 0.2f}, {0.24f, a - 1.35f}, {-0.24f, a - 1.55f}}, 0.22f, 4);
                Shapes.plate(m.mat(f.accentMat), Shapes.rounded(new float[][]{{-0.33f, a + 0.07f}, {0.33f, a + 0.30f}, {0.33f, a - 1.42f}, {-0.33f, a - 1.65f}}, 0.28f, 4),
                        z0 - s * 0.02f, z1 + s * 0.02f, 0.03f, 2, f.accent, f.accent);
                Shapes.plate(m.mat(Material.MATTE), slot, z0 - s * 0.035f, z1 + s * 0.035f, 0.005f, 1, 0xFF0C0D10, 0xFF0C0D10);
            }
        }
        // Spacer and end.
        plate(m, f.metalMat, Shapes.rounded(new float[][]{{-w * 0.8f, y0 + 0.05f}, {w * 0.8f, y0 + 0.05f}, {w * 0.8f, y0 + 1.1f}, {-w * 0.8f, y0 + 1.1f}}, 0.2f, 3), -0.42f, 0.42f, 0.05f, f.metal);
        screw(m, 0, 0, 0.76f, 0.30f, f.metal, f.metalMat);
        screw(m, 0, y0 + 0.62f, 0.76f, 0.20f, f.metal, f.metalMat);
        if (latch) {
            float[][] l = Shapes.rounded(new float[][]{{-0.22f, y0 + 0.2f}, {-0.22f, y0 - 0.32f}, {1.45f, y0 - 0.32f}, {1.55f, y0 + 0.35f}, {1.22f, y0 + 0.35f}, {1.14f, y0 + 0.02f}, {0.22f, y0 + 0.02f}, {0.22f, y0 + 0.2f}}, 0.12f, 3);
            plate(m, Material.CHROME, l, -0.17f, 0.17f, 0.06f, 0xFFD8DEE6);
        }
    }

    /** Bayonet: ribbed grip, ringed crossguard, clip point, saw back and a cutter hole. */
    public static void bayonet(Mesh m, Finish f) {
        // Pommel with its latch.
        m.mat(f.metalMat).lathe(0, 0, new float[][]{{0.55f, -8.1f}, {0.92f, -7.95f}, {1.08f, -7.6f}, {1.08f, -7.0f}, {1.08f, -7.0f}, {0.92f, -6.85f}}, 28, f.metal);
        m.mat(Material.CHROME).roundedBox(-0.32f, -7.75f, -1.22f, 0.32f, -7.15f, 1.22f, 0.12f, 3, 0xFFCAD0D8);
        // Ribbed round grip.
        float[][] prof = new float[61][];
        for (int i = 0; i <= 60; i++) {
            float t = i / 60f;
            float rib = (float) Math.pow(Math.abs(Math.sin(t * Math.PI * 9)), 0.55);
            prof[i] = new float[]{0.80f + 0.13f * (float) Math.sin(Math.PI * t) + 0.13f * rib, -6.85f + t * 6.55f};
        }
        m.mat(Material.RUBBER.withGloss(0.42f)).lathe(0, 0, prof, 28, f.grip);
        // Guard with the muzzle ring.
        float[][] guard = Shapes.smooth(new float[][]{{-2.0f, 0.62f}, {-2.1f, -0.18f}, {-0.9f, -0.36f}, {0.8f, -0.36f}, {2.1f, -0.28f}, {2.75f, 0.1f}, {2.55f, 0.55f}, {1.6f, 0.62f}, {0f, 0.7f}}, 5);
        plate(m, f.metalMat, guard, -0.46f, 0.46f, 0.14f, f.metal);
        m.mat(f.metalMat).torusZ(-2.75f, 0.22f, 0, 0.66f, 0.25f, 32, 12, f.metal);
        // Blade.
        Blade.Curve spine = curve(new float[]{-0.86f, 0.6f}, new float[]{-0.86f, 4.6f}, new float[]{-0.86f, 8.6f}, new float[]{-0.84f, 12.2f}, new float[]{-0.18f, 15.6f}, new float[]{0.95f, 18.6f});
        Blade.Curve edge = curve(new float[]{1.30f, 0.6f}, new float[]{1.36f, 4.6f}, new float[]{1.40f, 8.8f}, new float[]{1.44f, 12.8f}, new float[]{1.42f, 16.2f}, new float[]{0.95f, 18.6f});
        new Blade(spine, edge, t -> 0.42f * (1 - 0.3f * t) * (1 - 0.75f * smooth(0.90f, 1f, t))).steps(56)
                .start(0f, 0.55f)
                .to(0.05f, 1f, f.bladeMat, lit(f.blade, 0.10f))
                .to(0.24f, 1f, f.bladeMat, f.blade)
                .to(t -> 0.29f, t -> 1 - 0.55f * window(0.28f, 0.70f, 0.04f, t), f.bladeMat, 1, lit(f.blade, -0.1f))
                .to(t -> 0.42f, t -> 1 - 0.55f * window(0.28f, 0.70f, 0.04f, t), f.bladeMat, 1, lit(f.blade, -0.18f))
                .to(t -> 0.47f, t -> 1f, f.bladeMat, 1, lit(f.blade, 0.05f))
                .to(0.55f, 1f, f.bladeMat, f.blade)
                .to(t -> 0.89f, t -> 0.24f, f.bladeMat, 3, lit(f.blade, 0.07f))
                .to(1f, 0f, f.edgeMat, f.edge).draw(m);
        // Saw back: a row of raked teeth, cut to points.
        for (int k = 0; k < 12; k++) {
            float y = 2.6f + k * 0.72f;
            float[][] tooth = {{-0.78f, y}, {-1.34f, y + 0.50f}, {-1.28f, y + 0.60f}, {-0.78f, y + 0.72f}};
            m.mat(f.bladeMat).extrudeBevel(tooth, -0.27f, 0.27f, 0.06f, f.bladeAt(0.15f + k * 0.04f), 0xFFEFF3F7, f.bladeAt(0.2f));
        }
        // Wire-cutter hole.
        float[][] hole = Shapes.rounded(new float[][]{{0.02f, 2.2f}, {0.75f, 2.2f}, {0.75f, 3.9f}, {0.02f, 3.5f}}, 0.34f, 5);
        Shapes.plate(m.mat(f.metalMat), inset(hole, -0.09f), -0.405f, 0.405f, 0.04f, 2, f.metal, f.metal);
        Shapes.plate(m.mat(Material.MATTE), hole, -0.42f, 0.42f, 0.005f, 1, 0xFF0A0B0E, 0xFF0A0B0E);
    }

    /** Stiletto: a slender dagger with a swept guard, bolsters and a slim faceted grip. */
    public static void stiletto(Mesh m, Finish f) {
        m.mat(f.metalMat).lathe(0, 0, new float[][]{{0.02f, -8.3f}, {0.34f, -8.15f}, {0.44f, -7.8f}, {0.26f, -7.45f}, {0.26f, -7.45f}, {0.66f, -7.25f}, {0.80f, -6.85f}, {0.72f, -6.4f}, {0.60f, -6.2f}}, 28, f.metal);
        Shapes.body(m.mat(f.gripMat), new float[][]{Shapes.row(-6.3f, 0, 0, 0.62f, 0.55f, 2.6f), Shapes.row(-5.0f, 0, 0, 0.78f, 0.66f, 2.6f), Shapes.row(-3.2f, 0, 0, 0.84f, 0.70f, 2.6f),
                Shapes.row(-1.6f, 0, 0, 0.70f, 0.60f, 2.6f), Shapes.row(-0.7f, 0, 0, 0.62f, 0.55f, 2.6f)}, 6, 32, f.grip);
        for (float y : new float[]{-6.15f, -0.72f}) {
            m.mat(f.metalMat).lathe(0, 0, new float[][]{{0.62f, y - 0.28f}, {0.80f, y - 0.2f}, {0.80f, y + 0.2f}, {0.62f, y + 0.28f}}, 28, f.metal);
        }
        m.mat(f.accentMat).torusZ(0, 0, 0, 0.01f, 0.01f, 6, 6, f.accent);
        for (int s = -1; s <= 1; s += 2) {
            // Inlaid diamond on each side of the grip.
            float[][] d = {{0, -4.6f}, {0.26f, -3.4f}, {0, -2.2f}, {-0.26f, -3.4f}};
            Shapes.plate(m.mat(f.accentMat), d, s * 0.5f, s * 0.78f, 0.06f, 2, f.accent, f.accent);
            // Swept guard arms, thickening into buds.
            m.mat(f.metalMat).tube(new float[][]{{0, 0.05f, 0, 0.42f}, {s * 0.9f, 0.02f, 0, 0.34f}, {s * 1.7f, 0.28f, 0, 0.24f}, {s * 2.25f, 0.95f, 0, 0.20f}}, 20, 14, f.metal);
            m.mat(f.metalMat).sphere(s * 2.28f, 1.05f, 0, 0.34f, 18, f.metal);
        }
        m.mat(f.metalMat).lathe(0, 0, new float[][]{{0.62f, -0.46f}, {0.86f, -0.2f}, {0.86f, 0.35f}, {0.55f, 0.85f}, {0.40f, 0.95f}}, 28, f.metal);
        doubleEdged(m, (t, o) -> {
            o[0] = 0;
            o[1] = 0.8f + t * 16.4f;
        }, (t, o) -> {
            o[0] = 0.74f * (1 - 0.25f * t) * (1 - (float) Math.pow(smooth(0.5f, 1f, t), 1.3));
            o[1] = 0.8f + t * 16.4f;
        }, 0.40f, 0.55f, 0.22f, 0.55f, 48, f);
    }

    // ------------------------------------------------------------------ fantasy swords

    private static Finish metalFinish(Mesh.Paint blade, Material mat, int edge, int metal, Material metalMat, int grip, Material gripMat) {
        return new Finish(blade, mat, edge, grip, gripMat, metal, metalMat, metal, metalMat);
    }

    /** A cut crystal: a prism with a pointed top, facing along {@code dir}. */
    static void shard(Mesh m, float x, float y, float z, float r, float len, float leanX, float leanZ, int sides, int color) {
        Mesh k = m.transformed(q -> q.translate(x, y, z).rotateZ(leanX).rotateX(leanZ));
        float[] rr = {0.62f, 1f, 0.92f, 0f}, hh = {0f, 0.22f, 0.70f, 1f};
        for (int j = 0; j < 3; j++) {
            for (int i = 0; i < sides; i++) {
                double a = Math.PI * 2 * i / sides, b = Math.PI * 2 * (i + 1) / sides;
                float r0 = r * rr[j], r1 = r * rr[j + 1], y0 = len * hh[j], y1 = len * hh[j + 1];
                k.quad((float) Math.cos(a) * r0, y0, (float) Math.sin(a) * r0, (float) Math.cos(b) * r0, y0, (float) Math.sin(b) * r0,
                        (float) Math.cos(b) * r1, y1, (float) Math.sin(b) * r1, (float) Math.cos(a) * r1, y1, (float) Math.sin(a) * r1, color, 1f);
            }
        }
    }

    /** A soft glow around a line. */
    static void halo(Mesh m, float[][] path, int along, int color) {
        m.mat(Material.GLOW.grain(Grain.HALO)).tube(path, along, 14, color);
    }

    /** Void sword: a hooked black blade split by violet light, horned guard. */
    public static void voidrend(Mesh m) {
        int dark = 0xFF2A2140, rim = 0xFF5D4591, rune = 0xFFB55CFF;
        Material shell = new Material(0.80f, 0.72f, 0f, 0.55f, Grain.SMOKE, 1f);
        Material wrap = new Material(0f, 0.35f, 0f, 0.3f, Grain.LEATHER, 0.9f);
        Shapes.body(m.mat(wrap), new float[][]{Shapes.row(-6.4f, 0.62f, 0.62f), Shapes.row(-3.4f, 0.80f, 0.74f), Shapes.row(-0.3f, 0.66f, 0.62f)}, 8, 28, 0xFF33214F);
        Shapes.coil(m.mat(Material.STEEL), -6.1f, -0.5f, 0.78f, 0.73f, 0.10f, 5, rim);
        // Pommel: claws holding an eye of light.
        m.mat(new Material(0.1f, 0.9f, 0.85f, 0.5f)).sphere(0, -7.55f, 0, 0.72f, 28, rune);
        for (int i = 0; i < 4; i++) {
            Mesh r = m.rotatedY(i * 90f + 45f, 0, 0);
            r.mat(Material.STEEL).tube(new float[][]{{0.5f, -6.4f, 0, 0.26f}, {0.98f, -7.0f, 0, 0.22f}, {0.95f, -7.8f, 0, 0.16f}, {0.35f, -8.55f, 0, 0.02f}}, 14, 10, rim);
        }
        m.mat(Material.STEEL).lathe(0, 0, new float[][]{{0.55f, -6.75f}, {0.9f, -6.55f}, {0.9f, -6.2f}, {0.65f, -5.95f}}, 28, rim);
        for (int s = -1; s <= 1; s += 2) {
            // Horns sweeping up, with a smaller pair below.
            m.mat(shell.withGloss(0.8f)).tube(new float[][]{{0, 0.1f, 0, 0.75f}, {s * 1.6f, -0.2f, 0, 0.62f}, {s * 3.3f, 0.6f, 0, 0.42f}, {s * 4.1f, 2.4f, 0, 0.22f}, {s * 3.7f, 4.1f, 0, 0.01f}}, 30, 16, rim);
            m.mat(shell.withGloss(0.8f)).tube(new float[][]{{0, 0f, 0, 0.5f}, {s * 1.4f, -0.8f, 0, 0.36f}, {s * 2.3f, -2.0f, 0, 0.01f}}, 18, 12, dark);
            m.mat(Material.GEM.withEmissive(0.7f)).ellipsoid(0, 0.25f, s * 0.6f, 0.42f, 0.62f, 0.32f, 22, rune);
        }
        m.mat(shell).ellipsoid(0, 0.2f, 0, 1.15f, 1.0f, 0.72f, 28, dark);
        Blade.Curve spine = curve(new float[]{-1.15f, 0.6f}, new float[]{-1.35f, 5f}, new float[]{-1.15f, 10f}, new float[]{-1.2f, 15f}, new float[]{-1.9f, 19.0f}, new float[]{-4.1f, 22.2f});
        Blade.Curve edge = curve(new float[]{1.2f, 0.6f}, new float[]{1.55f, 5f}, new float[]{1.35f, 10f}, new float[]{1.6f, 15f}, new float[]{0.9f, 19.6f}, new float[]{-4.1f, 22.2f});
        new Blade(spine, edge, t -> 0.52f * (1 - 0.3f * t) * (1 - 0.8f * smooth(0.88f, 1f, t))).steps(64)
                .start(0f, 0.3f)
                .to(0.12f, 0.85f, shell, 0xFF54408A)
                .to(0.42f, 1f, shell, (u, v) -> Colors.lerp(dark, 0xFF3A2B5E, v))
                .to(t -> 0.86f, t -> 0.26f, shell, 3, (u, v) -> Colors.lerp(0xFF3A2B5E, 0xFF55408C, u))
                .to(1f, 0f, new Material(0.4f, 1f, 0.55f, 0.5f), 0xFFC98CFF).draw(m);
        // Cracks of light running up the blade.
        float[][] path = new float[9][];
        for (int i = 0; i < 9; i++) {
            float t = 0.06f + i * 0.098f;
            org.joml.Vector3f o = new org.joml.Vector3f();
            new Blade(spine, edge, x -> 0f).point(t, 0.42f + (i % 2 == 0 ? -0.13f : 0.13f), 0, o);
            path[i] = new float[]{o.x, o.y, 0, 0.13f * (1 - 0.6f * i / 8f)};
        }
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 8; i++) {
                float z = s * 0.50f * (1 - 0.3f * i / 8f);
                m.mat(Material.GLOW).capsule(path[i][0], path[i][1], z, path[i + 1][0], path[i + 1][1], z * 0.97f, path[i][3], 8, rune);
                if (i % 2 == 1) {
                    m.capsule(path[i][0], path[i][1], z, path[i][0] - 0.75f, path[i][1] + 1.0f, z * 0.9f, path[i][3] * 0.6f, 6, rune);
                }
            }
        }
        halo(m, new float[][]{{0.1f, 1f, 0, 1.4f}, {0.1f, 10f, 0, 1.7f}, {0f, 17f, 0, 1.2f}, {-1.6f, 20f, 0, 0.4f}}, 20, 0x2E9A3CFF);
    }

    /** A pointed leaf growing along +x from (x, y), folded a little along its rib. */
    static void leafShape(Mesh m, float x, float y, float z, float len, float wide, float fold, int color, Material mat) {
        for (int s = -1; s <= 1; s += 2) {
            int side = s;
            m.mat(mat).surface(14, 5, (u, v) -> Colors.lerp(Colors.brighten(color, 0.18f), Colors.darken(color, 0.22f), v * 0.9f), (u, v, o) -> {
                float w = wide * (float) Math.pow(Math.sin(Math.PI * Math.min(1f, Math.pow(Math.max(0f, u), 0.8f))), 0.85f);
                float lift = 0.5f * len * 0.32f * u * u;
                o.set(x + len * u, y + lift + v * w, z + side * (0.10f + fold * (1 - v) * w * 0.9f) * (1 - u * u));
            });
            m.surface(14, 5, (u, v) -> Colors.lerp(Colors.brighten(color, 0.18f), Colors.darken(color, 0.22f), v * 0.9f), (u, v, o) -> {
                float w = wide * (float) Math.pow(Math.sin(Math.PI * Math.min(1f, Math.pow(Math.max(0f, u), 0.8f))), 0.85f);
                float lift = 0.5f * len * 0.32f * u * u;
                o.set(x + len * u, y + lift - v * w, z + side * (0.10f + fold * (1 - v) * w * 0.9f) * (1 - u * u));
            });
        }
    }

    // ------------------------------------------------------------------ long blades

    /** Katana: a long curved blade with a temper line, a pierced round guard and a diamond-wrapped grip. */
    public static void katana(Mesh m, Finish f) {
        Shapes.body(m.mat(new Material(0f, 0.35f, 0f, 0.1f, Grain.RAYSKIN, 0.8f)), new float[][]{Shapes.row(-8.4f, 0, 0, 0.60f, 0.70f, 2.4f), Shapes.row(-4.6f, 0, 0, 0.56f, 0.64f, 2.4f), Shapes.row(-0.7f, 0, 0, 0.62f, 0.72f, 2.4f)}, 8, 28,
                Colors.lerp(0xFFE9E3D4, f.accent, 0.18f));
        Shapes.diamondWrap(m.mat(new Material(0f, 0.22f, 0f, 0.25f, Grain.CLOTH, 0.5f)), -8.25f, -0.95f, 0.60f, 0.70f, 10, 0.60f, 0.15f, f.grip);
        m.mat(f.metalMat).lathe(0, 0, new float[][]{{0.05f, -9.15f}, {0.55f, -9.05f}, {0.82f, -8.7f}, {0.84f, -8.2f}, {0.72f, -8.05f}}, 28, f.metal);
        m.mat(f.metalMat).lathe(0, 0, new float[][]{{0.72f, -1.1f}, {0.84f, -1.0f}, {0.86f, -0.45f}}, 28, f.metal);
        // Guard: a shaped disc lying across the blade, with a darker plate and a bright rim.
        Mesh g = m.transformed(q -> q.translate(0, -0.22f, 0).rotateX((float) Math.PI / 2));
        float[][] petals = new float[64][];
        for (int i = 0; i < 64; i++) {
            double a = Math.PI * 2 * i / 64;
            float r = 2.05f + 0.16f * (float) Math.pow(Math.abs(Math.cos(a * 2)), 0.6);
            petals[i] = new float[]{(float) Math.cos(a) * r, (float) Math.sin(a) * r};
        }
        plate(g, f.metalMat, petals, -0.19f, 0.19f, 0.12f, f.metal);
        plate(g, f.accentMat, Shapes.circle(0, 0, 1.72f, 1.72f, 40), -0.23f, 0.23f, 0.05f, Colors.darken(f.accent, 0.25f));
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4 + Math.PI / 2 * i;
            plate(g, f.metalMat, Shapes.circle((float) Math.cos(a) * 1.18f, (float) Math.sin(a) * 1.18f, 0.32f, 0.32f, 16), -0.27f, 0.27f, 0.08f, f.metal);
        }
        // Blade collar.
        m.mat(Material.GOLD).roundedBox(-0.62f, -0.05f, -0.40f, 0.62f, 1.15f, 0.40f, 0.12f, 3, 0xFFE9B84E);
        Blade.Curve spine = (t, o) -> {
            o[0] = -0.56f - 1.9f * t * t;
            o[1] = 0.9f + 24.4f * t;
        };
        Blade.Curve edge = (t, o) -> {
            float w = 1.16f - 0.22f * t;
            float k = smooth(0.93f, 1f, t);
            o[0] = -0.56f - 1.9f * t * t + w * (1 - (float) Math.pow(Math.max(0f, (t - 0.93f) / 0.07f), 1.6));
            o[1] = 0.9f + 24.4f * t - 0.55f * k * (1 - k);
        };
        // Temper line: a wavy border between the dark body and the pale edge.
        Blade.Along wave = t -> 0.70f + 0.045f * (float) Math.sin(t * 85) + 0.03f * (float) Math.sin(t * 38 + 1);
        new Blade(spine, edge, t -> 0.33f * (1 - 0.28f * t) * (1 - 0.7f * smooth(0.95f, 1f, t))).steps(120)
                .start(0f, 0.35f)
                .to(0.10f, 0.86f, f.bladeMat, lit(f.blade, 0.12f))
                .to(0.34f, 1f, f.bladeMat, f.blade)
                .to(wave, t -> 1f - (wave.at(t) - 0.34f) * 1.36f, f.bladeMat, 2, lit(f.blade, -0.04f))
                .to(1f, 0f, Material.STEEL.withGloss(0.72f), (u, v) -> Colors.lerp(Colors.lerp(f.edge, f.bladeAt(v), 0.35f), 0xFFFFFFFF, u)).draw(m);
        // Cord with a small charm at the pommel.
        m.mat(new Material(0f, 0.2f, 0f, 0.3f, Grain.CLOTH, 0.4f)).tube(new float[][]{{0.6f, -8.6f, 0, 0.13f}, {1.3f, -9.2f, 0.1f, 0.13f}, {1.5f, -10.4f, 0, 0.13f}, {1.3f, -11.4f, 0, 0.13f}}, 20, 8, f.accent);
        m.mat(Material.GEM).sphere(1.28f, -11.6f, 0, 0.36f, 18, f.accent);
        m.mat(Material.CLOTH).lathe(1.26f, 0, new float[][]{{0.12f, -11.8f}, {0.26f, -12.2f}, {0.34f, -13.4f}}, 14, f.accent);
    }

    // ------------------------------------------------------------------ newer knives

    /** Bowie: a broad clip-point hunting knife with a brass guard and a stag-coloured grip. */
    public static void bowie(Mesh m, Finish f) {
        float[][] handle = Shapes.smooth(new float[][]{{-0.9f, 0f}, {-0.95f, -2f}, {-0.8f, -4.2f}, {-1.0f, -6.4f}, {-0.6f, -7.7f}, {0.9f, -7.9f}, {1.5f, -7.2f}, {1.05f, -5.6f}, {0.85f, -4f}, {1.15f, -2.4f}, {0.85f, -1f}, {0.95f, 0f}}, 5);
        scales(m, handle, 0.26f, 0.82f, 0.18f, f);
        for (float[] p : new float[][]{{0.05f, -1.3f}, {0.02f, -3.9f}, {0.1f, -6.4f}}) {
            Shapes.pin(m.mat(f.accentMat), p[0], p[1], 0.98f, 0.24f, f.accent);
        }
        float[][] guard = Shapes.smooth(new float[][]{{-2.0f, 0.75f}, {-2.35f, 0.35f}, {-1.9f, -0.12f}, {0, 0.02f}, {1.9f, -0.12f}, {2.7f, -0.5f}, {3.0f, -0.05f}, {2.1f, 0.62f}, {0, 0.62f}}, 6);
        plate(m, f.accentMat, guard, -0.62f, 0.62f, 0.18f, f.accent);
        Blade.Curve spine = curve(new float[]{-1.05f, 0.5f}, new float[]{-1.05f, 4.0f}, new float[]{-1.05f, 8.0f}, new float[]{-0.72f, 10.6f}, new float[]{0.28f, 12.6f}, new float[]{1.0f, 15.4f});
        Blade.Curve edge = curve(new float[]{1.35f, 0.5f}, new float[]{1.62f, 4.0f}, new float[]{1.78f, 8.0f}, new float[]{1.95f, 10.8f}, new float[]{1.85f, 13.4f}, new float[]{1.0f, 15.4f});
        flatGround(spine, edge, 0.44f, 0.40f, f).steps(56).draw(m);
        // Brass strip let into the spine.
        float[][] strip = new float[12][];
        for (int i = 0; i < 12; i++) {
            float[] p = new float[2];
            spine.at(0.06f + 0.48f * i / 11f, p);
            strip[i] = new float[]{p[0] + 0.02f, p[1], 0, 0.27f};
        }
        m.mat(f.accentMat).tube(strip, 30, 10, f.accent);
        for (int k = 0; k < 4; k++) {
            float y = 1.5f + k * 0.62f;
            m.mat(f.accentMat).torusZ(0.1f, 2.2f + k * 1.25f, 0.35f, 0.24f, 0.07f, 18, 8, f.accent);
            m.torusZ(0.1f, 2.2f + k * 1.25f, -0.35f, 0.24f, 0.07f, 18, 8, f.accent);
        }
    }

    /** The ground part of a blade shines more than its flats: the two tones make the shape readable. */
    private static Material polished(Finish f) {
        return f.bladeMat.withGloss(Math.min(1f, f.bladeMat.gloss() + 0.14f));
    }

    private static final Material CORD = new Material(0f, 0.2f, 0f, 0.3f, Grain.CLOTH, 0.45f);

    // ------------------------------------------------------------------ large weapons

    /** Greatsword: a long tapering blade with parrying hooks, a swept guard and a leather-bound two-hand grip. */
    public static void greatsword(Mesh m, Finish f) {
        Shapes.wrap(m.mat(new Material(0f, 0.34f, 0f, 0.15f, Grain.LEATHER, 0.8f)), -10.3f, -0.9f, 0.70f, 0.64f, 17, 0.10f, i -> i % 2 == 0 ? f.grip : Colors.brighten(f.grip, 0.05f));
        for (float y : new float[]{-10.35f, -5.6f, -1.0f}) {
            m.mat(f.metalMat).lathe(0, 0, new float[][]{{0.72f, y - 0.34f}, {0.94f, y - 0.2f}, {0.86f, y}, {0.94f, y + 0.2f}, {0.72f, y + 0.34f}}, 28, f.metal);
        }
        // Pommel: a flared, fluted stopper with a stud.
        m.mat(f.metalMat).lathe(0, 0, new float[][]{{0.02f, -13.5f}, {0.26f, -13.4f}, {0.32f, -13.05f}, {0.55f, -12.9f}, {1.12f, -12.55f}, {1.24f, -12.1f}, {1.05f, -11.4f}, {0.74f, -10.8f}, {0.66f, -10.5f}}, 32, f.metal);
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * 2 * i / 8;
            float c = (float) Math.cos(a), s = (float) Math.sin(a);
            m.mat(f.metalMat).tube(new float[][]{{c * 0.72f, -10.8f, s * 0.72f, 0.06f}, {c * 1.05f, -11.4f, s * 1.05f, 0.11f}, {c * 1.22f, -12.1f, s * 1.22f, 0.13f}, {c * 0.9f, -12.7f, s * 0.9f, 0.05f}}, 10, 8,
                    Colors.brighten(f.metal, 0.12f));
        }
        // Guard: slim arms that rise towards the blade and end in little scrolls.
        float[][] half = {{0, -1.0f}, {0.9f, -0.86f}, {2.4f, -0.52f}, {4.3f, -0.06f}, {5.8f, 0.72f}, {6.7f, 1.75f}, {6.35f, 1.95f}, {5.4f, 1.35f}, {4.1f, 0.72f}, {2.5f, 0.45f}, {1.5f, 0.75f}, {0.85f, 1.65f}, {0, 2.7f}};
        plate(m, f.metalMat, Shapes.smooth(Shapes.mirrored(half), 4), -0.52f, 0.52f, 0.30f, f.metal);
        for (int s = -1; s <= 1; s += 2) {
            m.mat(f.metalMat).torusZ(s * 6.55f, 2.2f, 0, 0.34f, 0.20f, 24, 10, f.metal);
            int k = s;
            Shapes.plate(m.mat(f.accentMat), Shapes.rounded(new float[][]{{0, -0.55f}, {0.62f, 0.25f}, {0, 1.9f}, {-0.62f, 0.25f}}, 0.08f, 3), k * 0.45f, k * 0.66f, 0.10f, 3, 0.06f, f.accent, f.accent);
        }
        Blade.Curve centre = (t, o) -> {
            o[0] = 0;
            o[1] = 0.9f + t * 31f;
        };
        doubleEdged(m, centre, (t, o) -> {
            float w = t < 0.12f ? 1.12f : 1.12f + 0.62f * smooth(0.12f, 0.155f, t);
            o[0] = (w - 0.62f * t) * (1 - (float) Math.pow(smooth(0.84f, 1f, t), 1.5));
            o[1] = 0.9f + t * 31f;
        }, 0.52f, 0.60f, 0.20f, 0.60f, 110, f);
        // Parrying hooks above the blunt part.
        for (int s = -1; s <= 1; s += 2) {
            float[][] hook = Shapes.smooth(new float[][]{{s * 0.7f, 4.3f}, {s * 1.6f, 4.4f}, {s * 2.75f, 5.9f}, {s * 1.95f, 5.75f}, {s * 1.35f, 6.4f}, {s * 0.7f, 6.7f}}, 4);
            plate(m, f.metalMat, hook, -0.24f, 0.24f, 0.14f, f.metal);
            // A fine inlay down the fuller.
            m.mat(f.accentMat).capsule(0, 3.2f, s * 0.27f, 0, 17.6f, s * 0.20f, 0.075f, 8, f.accent);
            for (int k = 0; k < 5; k++) {
                float y = 5.2f + k * 2.6f;
                Shapes.plate(m.mat(f.accentMat), new float[][]{{0, y - 0.5f}, {0.22f, y}, {0, y + 0.5f}, {-0.22f, y}}, s * 0.18f, s * 0.36f, 0.04f, 2, f.accent, f.accent);
            }
        }
    }

    /** Scythe: a reaper's scythe, taller than its owner, with a long hooked blade on a bent, bound shaft. */
    public static void scythe(Mesh m, Finish f) {
        float[][] pole = {{3.2f, -25f, 0, 0.50f}, {1.6f, -17f, 0, 0.60f}, {0.15f, -8f, 0, 0.66f}, {-0.1f, 0f, 0, 0.66f}, {0.8f, 9f, 0, 0.66f}, {1.5f, 17f, 0, 0.70f}, {0.7f, 25.5f, 0, 0.80f}};
        Material wood = f.gripMat.pattern() == Grain.WOOD ? f.gripMat : new Material(0f, 0.46f, 0f, 0.15f, Grain.WOOD, 1.2f);
        m.mat(wood).tube(pole, 110, 22, Colors.lerp(f.grip, 0xFF2E211A, 0.45f));
        // Bound grips, closed by rings.
        for (float[] b : new float[][]{{-10.5f, -5.5f}, {-3.6f, 1.6f}, {10.5f, 13.5f}}) {
            int n = 13;
            float[][] g = new float[n][];
            for (int i = 0; i < n; i++) {
                float y = b[0] + (b[1] - b[0]) * i / (n - 1f);
                g[i] = new float[]{poleX(pole, y), y, 0, 0.80f + (i % 2) * 0.09f};
            }
            m.mat(new Material(0f, 0.3f, 0f, 0.2f, Grain.LEATHER, 0.7f)).tube(g, 96, 20, Colors.lerp(Colors.darken(f.accent, 0.5f), 0xFF1A1614, 0.35f));
            for (float y : b) {
                m.mat(f.metalMat).lathe(poleX(pole, y), 0, new float[][]{{0.74f, y - 0.36f}, {1.06f, y - 0.22f}, {0.96f, y}, {1.06f, y + 0.22f}, {0.74f, y + 0.36f}}, 26, f.metal);
            }
        }
        // Spike at the foot.
        m.mat(f.metalMat).lathe(3.25f, 0, new float[][]{{0.02f, -30.6f}, {0.2f, -29.2f}, {0.46f, -27.2f}, {0.74f, -26.0f}, {0.82f, -25.2f}, {0.60f, -24.6f}}, 24, f.metal);
        // Head: a long socket with langets and a spear point.
        m.mat(f.metalMat).lathe(0.72f, 0, new float[][]{{0.80f, 20.6f}, {1.10f, 20.9f}, {1.0f, 21.5f}, {1.02f, 24.0f}, {1.26f, 24.6f}, {1.34f, 27.2f}, {1.05f, 28.4f}, {0.62f, 29.4f}, {0.74f, 29.9f}, {0.5f, 31.2f}, {0.02f, 34.2f}}, 30, f.metal);
        for (float y : new float[]{21.2f, 24.3f, 28.2f}) {
            m.mat(f.accentMat).lathe(0.72f, 0, new float[][]{{1.0f, y - 0.2f}, {1.22f, y}, {1.0f, y + 0.2f}}, 28, f.accent);
        }
        // Blade: a deep crescent, wide at the heel, with a rolled back and a wide polished bevel.
        Blade.Curve spine = curve(new float[]{0.9f, 28.0f}, new float[]{-4.6f, 30.6f}, new float[]{-11.2f, 30.8f}, new float[]{-17.8f, 27.6f}, new float[]{-23.0f, 21.2f}, new float[]{-25.8f, 11.2f});
        Blade.Curve edge = curve(new float[]{0.3f, 24.6f}, new float[]{-4.4f, 24.6f}, new float[]{-10.0f, 24.9f}, new float[]{-15.6f, 22.7f}, new float[]{-20.9f, 18.2f}, new float[]{-25.8f, 11.2f});
        new Blade(spine, edge, t -> 0.50f * (1 - 0.45f * t) * (1 - 0.7f * smooth(0.92f, 1f, t))).steps(96)
                .start(0f, 0.7f)
                .to(0.04f, 1.35f, f.metalMat, f.metal)
                .to(0.11f, 1.35f, f.metalMat, Colors.brighten(f.metal, 0.1f))
                .to(0.14f, 0.72f, f.metalMat, Colors.darken(f.metal, 0.3f))
                .to(0.46f, 0.72f, f.bladeMat, lit(f.blade, -0.10f))
                .to(0.48f, 0.80f, Material.CHROME, lit(f.blade, 0.35f))
                .to(t -> 0.90f, t -> 0.18f, polished(f), 4, lit(f.blade, 0.20f))
                .to(1f, 0f, f.edgeMat, f.edge).draw(m);
        // Barbs along the back.
        for (int k = 0; k < 4; k++) {
            float t = 0.16f + k * 0.15f;
            float[] a = new float[2], b = new float[2], c = new float[2];
            spine.at(t, a);
            spine.at(t + 0.075f, b);
            spine.at(t + 0.105f, c);
            float dx = b[0] - a[0], dy = b[1] - a[1], l = (float) Math.sqrt(dx * dx + dy * dy), h = 1.9f - 0.25f * k;
            float[][] barb = Shapes.smooth(new float[][]{{a[0], a[1] - 0.3f}, {b[0], b[1] - 0.3f}, {c[0] + dy / l * h, c[1] - dx / l * h}}, 1);
            m.mat(f.metalMat).extrudeBevel(barb, -0.26f, 0.26f, 0.12f, f.metal, Colors.brighten(f.metal, 0.3f), Colors.darken(f.metal, 0.1f));
        }
        // Counter-blade behind the head.
        Blade.Curve s2 = curve(new float[]{1.2f, 27.6f}, new float[]{4.4f, 28.4f}, new float[]{7.4f, 26.6f}, new float[]{9.2f, 22.4f});
        Blade.Curve e2 = curve(new float[]{1.2f, 24.8f}, new float[]{4.2f, 25.6f}, new float[]{6.6f, 24.8f}, new float[]{9.2f, 22.4f});
        new Blade(s2, e2, t -> 0.42f * (1 - 0.6f * t)).steps(40).start(0f, 0.6f).to(0.14f, 1.2f, f.metalMat, f.metal).to(0.5f, 0.8f, f.bladeMat, f.blade)
                .to(0.88f, 0.2f, polished(f), lit(f.blade, 0.2f)).to(1f, 0f, f.edgeMat, f.edge).draw(m);
        for (int s = -1; s <= 1; s += 2) {
            m.mat(f.metalMat).torusZ(0.72f, 26.1f, s * 1.18f, 0.72f, 0.17f, 28, 10, Colors.brighten(f.metal, 0.15f));
            m.mat(Material.GEM.withEmissive(0.35f)).ellipsoid(0.72f, 26.1f, s * 1.18f, 0.60f, 0.60f, 0.34f, 22, f.accent);
        }
    }

    private static float poleX(float[][] pole, float y) {
        float lo = 0, hi = 1;
        for (int i = 0; i < 18; i++) {
            float mid = (lo + hi) / 2;
            if (Mesh.spline(pole, mid)[1] < y) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return Mesh.spline(pole, lo)[0];
    }

    // ------------------------------------------------------------------ fantasy blades

    /** Thornheart: a serrated rose-leaf blade, a rose in full bloom for a guard and a grip bound in briar. */
    public static void thorn(Mesh m) {
        int stem = 0xFF2F5A2C, leaf = 0xFF3E8A45, rose = 0xFFD42347, deep = 0xFF6E0A22, gold = 0xFFE7B35A;
        Material bark = new Material(0f, 0.4f, 0f, 0.15f, Grain.WOOD, 0.9f), briar = new Material(0f, 0.5f, 0f, 0.35f);
        Material petal = new Material(0f, 0.42f, 0.05f, 0.75f);
        Shapes.body(m.mat(bark), new float[][]{Shapes.row(-7.6f, 0.56f, 0.54f), Shapes.row(-5.2f, 0.74f, 0.68f), Shapes.row(-2.8f, 0.66f, 0.62f), Shapes.row(-0.2f, 0.74f, 0.70f)}, 8, 28, 0xFF2C1A16);
        for (int dir = -1; dir <= 1; dir += 2) {
            float[][] vine = new float[36][];
            for (int i = 0; i < 36; i++) {
                float t = i / 35f;
                double a = dir * t * Math.PI * 5 + 0.6;
                vine[i] = new float[]{(float) Math.cos(a) * 0.80f, -7.3f + 6.7f * t, (float) Math.sin(a) * 0.76f, 0.13f};
                if (i % 4 == 2) {
                    float c = (float) Math.cos(a), s = (float) Math.sin(a);
                    m.mat(briar).tube(new float[][]{{c * 0.86f, vine[i][1], s * 0.82f, 0.11f}, {c * 1.02f, vine[i][1] + 0.1f, s * 0.98f, 0.06f}, {c * 1.22f, vine[i][1] + 0.3f, s * 1.16f, 0.005f}}, 4, 6, 0xFF7A2A2E);
                }
            }
            m.mat(briar).tube(vine, 90, 9, dir > 0 ? stem : Colors.brighten(stem, 0.10f));
        }
        // Pommel: a closed bud in its green cup.
        for (int i = 0; i < 5; i++) {
            float a = i * 72f;
            Mesh k = m.transformed(q -> q.translate(0, -8.6f, 0).rotateY((float) Math.toRadians(a)));
            k.mat(petal).transformed(q -> q.translate(0.28f, -0.1f, 0).rotateZ(0.16f)).ellipsoid(0, 0, 0, 0.50f, 1.15f, 0.62f, 16, (u, v) -> Colors.lerp(rose, deep, v));
            k.mat(briar).tube(new float[][]{{0.35f, 1.0f, 0, 0.24f}, {0.78f, 0.35f, 0, 0.20f}, {0.98f, -0.5f, 0, 0.02f}}, 8, 8, leaf);
        }
        m.mat(Material.GOLD).lathe(0, 0, new float[][]{{0.55f, -7.75f}, {0.84f, -7.55f}, {0.84f, -7.25f}, {0.6f, -7.1f}}, 26, gold);
        // Arms: two briars curling up beside the blade, each with a leaf.
        for (int s = -1; s <= 1; s += 2) {
            int k = s;
            m.mat(briar).tube(new float[][]{{0, 0.1f, 0, 0.46f}, {s * 1.7f, -0.35f, 0, 0.38f}, {s * 3.4f, 0.15f, 0, 0.30f}, {s * 4.3f, 1.5f, 0, 0.22f}, {s * 3.9f, 2.7f, 0, 0.14f}, {s * 3.1f, 2.6f, 0, 0.03f}}, 34, 10, stem);
            for (float[] t : new float[][]{{1.5f, -0.35f, 0.4f, -1.4f}, {2.9f, -0.1f, 0.9f, -1.0f}, {4.05f, 0.9f, 1.3f, 0f}}) {
                m.mat(briar).tube(new float[][]{{s * t[0], t[1], 0, 0.20f}, {s * (t[0] + t[2] * 0.4f), t[1] + t[3] * 0.4f, 0, 0.11f}, {s * (t[0] + t[2]), t[1] + t[3], 0, 0.005f}}, 5, 7, 0xFF8A2F33);
            }
            leaf(m.transformed(q -> q.translate(k * 2.3f, 0.2f, 0.25f).rotateZ(k * -0.62f).rotateX(0.35f)), 1.05f, 2.7f, leaf);
            leaf(m.transformed(q -> q.translate(k * 1.9f, -0.3f, -0.25f).rotateZ(k * -2.0f).rotateX(-0.3f)), 0.85f, 2.2f, Colors.darken(leaf, 0.15f));
        }
        // The rose, in three rings of petals on both sides.
        for (int s = -1; s <= 1; s += 2) {
            float side = s;
            float[][] rings = {{1.42f, 1.02f, 0.34f, 6, 0.30f}, {0.92f, 0.82f, 0.68f, 5, 0.62f}, {0.44f, 0.56f, 0.98f, 4, 0.95f}};
            for (int r = 0; r < 3; r++) {
                float[] g = rings[r];
                int ring = r;
                for (int i = 0; i < g[3]; i++) {
                    float a = (float) (Math.PI * 2 * (i + ring * 0.37f) / g[3]);
                    Mesh k = m.mat(petal).transformed(q -> q.translate(0, 0.55f, side * g[2]).rotateZ(a).translate(0, g[0], 0).rotateX(side * g[4]).rotateY(0.18f));
                    k.ellipsoid(0, 0, 0, g[1], g[1] * 0.86f, 0.13f, 18, (u, v) -> Colors.lerp(Colors.lerp(deep, rose, 0.35f + 0.22f * ring), 0xFFFF7C90, v * v * 0.55f));
                }
            }
            m.mat(petal).ellipsoid(0, 0.55f, s * 1.12f, 0.36f, 0.36f, 0.34f, 16, deep);
        }
        // Blade: dark wine at the midrib, bright at the saw-toothed edges.
        Material glass = new Material(0.55f, 0.95f, 0.04f, 0.5f);
        Finish f = new Finish((u, v) -> Colors.lerp(Colors.lerp(0xFF4A0618, 0xFFA3122F, u), 0xFFE8355A, 0.15f + 0.45f * v), glass, 0xFFFFC9D2, 0, bark, gold, Material.GOLD, gold, Material.GOLD);
        doubleEdged(m, (t, o) -> {
            o[0] = 0;
            o[1] = 0.8f + t * 21.5f;
        }, (t, o) -> {
            float w = 1.25f + 0.85f * (float) Math.sin(Math.PI * Math.min(1f, 0.12f + t * 0.80f));
            float saw = (t * 11f) % 1f;
            w += t < 0.86f ? 0.34f * (saw * saw) - 0.10f : 0.1f;
            o[0] = w * (1 - (float) Math.pow(smooth(0.72f, 1f, t), 1.25));
            o[1] = 0.8f + t * 21.5f;
        }, 0.52f, 0.55f, 0f, 0f, 176, f);
        for (int s = -1; s <= 1; s += 2) {
            m.mat(Material.GOLD).tube(new float[][]{{0, 1.4f, s * 0.50f, 0.17f}, {0, 10f, s * 0.44f, 0.12f}, {0, 20.4f, s * 0.24f, 0.02f}}, 20, 8, gold);
            for (int i = 0; i < 7; i++) {
                float y = 3.4f + i * 2.1f, len = 1.25f - 0.08f * i;
                for (int k = -1; k <= 1; k += 2) {
                    m.mat(Material.GOLD).tube(new float[][]{{0, y, s * 0.48f, 0.075f}, {k * len * 0.6f, y + 0.8f, s * 0.40f, 0.06f}, {k * len, y + 1.7f, s * 0.24f, 0.01f}}, 8, 6, gold);
                }
            }
        }
    }

    /** A pointed leaf growing along +y from the origin, folded a little along its midrib. */
    private static void leaf(Mesh m, float w, float len, int color) {
        m.mat(new Material(0f, 0.5f, 0f, 0.5f)).surface(14, 14, (u, v) -> {
            float d = Math.abs(u - 0.5f) * 2;
            return Colors.lerp(Colors.brighten(color, 0.22f), Colors.darken(color, 0.15f), Math.min(1f, d * 3f) * (0.65f + 0.35f * d));
        }, (u, v, o) -> {
            float x = (u - 0.5f) * 2, r = Math.max(0.03f, (float) Math.sin(Math.PI * Math.pow(v, 0.72)) * w);
            o.set(x * r, v * len, 0.30f * Math.abs(x) * r - 0.35f * v * v);
        });
    }

    /** Dragon Fang: a great curved tooth held by bronze talons, a grip of dark scales and an ember in the pommel. */
    public static void fang(Mesh m) {
        int bronze = 0xFFC58A45, dark = 0xFF7A4E24, scale = 0xFF1C4A47;
        Material metal = new Material(1f, 0.74f, 0f, 0.15f), hide = new Material(0.1f, 0.62f, 0f, 0.3f, Grain.SCALES, 0.62f);
        Shapes.body(m.mat(hide), new float[][]{Shapes.row(-7.3f, 0.35f, 0, 0.66f, 0.62f, 2.2f), Shapes.row(-5.2f, 0.10f, 0, 0.82f, 0.74f, 2.2f), Shapes.row(-2.8f, 0, 0, 0.74f, 0.68f, 2.2f), Shapes.row(-0.4f, 0, 0, 0.86f, 0.78f, 2.2f)}, 8, 30, scale);
        for (int i = 0; i < 6; i++) {
            float y = -6.6f + i * 1.05f;
            m.mat(metal).tube(new float[][]{{-0.62f, y, 0, 0.22f}, {-1.0f, y + 0.12f, 0, 0.14f}, {-1.35f, y + 0.55f, 0, 0.01f}}, 6, 8, i % 2 == 0 ? bronze : dark);
        }
        for (float y : new float[]{-7.3f, -0.45f}) {
            float x = y < -5 ? 0.35f : 0f;
            m.mat(metal).lathe(x, 0, new float[][]{{0.70f, y - 0.38f}, {1.0f, y - 0.2f}, {0.90f, y}, {1.0f, y + 0.2f}, {0.74f, y + 0.38f}}, 28, bronze);
        }
        // Pommel: three claws round an ember.
        m.mat(new Material(0.1f, 0.95f, 0.75f, 0.5f)).sphere(0.42f, -8.75f, 0, 0.72f, 22, 0xFFFF7A22);
        for (int i = 0; i < 4; i++) {
            float a = (float) (Math.PI / 2 * i + Math.PI / 4);
            Mesh k = m.transformed(q -> q.translate(0.4f, -8.7f, 0).rotateY(a));
            k.mat(metal).tube(new float[][]{{0.55f, 1.2f, 0, 0.26f}, {0.98f, 0.35f, 0, 0.22f}, {0.92f, -0.5f, 0, 0.15f}, {0.35f, -1.1f, 0, 0.02f}}, 12, 9, bronze);
        }
        // The fang.
        Material bone = new Material(0f, 0.72f, 0f, 0.35f);
        Mesh.Paint ivory = (u, v) -> {
            int c = v < 0.30f ? Colors.lerp(0xFF8A4A1E, 0xFFDDBE8A, smooth(0f, 1f, v / 0.30f)) : Colors.lerp(0xFFDDBE8A, 0xFFFBF3DF, smooth(0f, 1f, (v - 0.30f) / 0.5f));
            float streak = 0.5f + 0.5f * (float) Math.sin(u * 9 + v * 40 + 3 * Math.sin(v * 9));
            return Colors.darken(c, 0.10f * streak * (1 - v));
        };
        Blade.Curve spine = curve(new float[]{-1.35f, 0.4f}, new float[]{-1.85f, 5.0f}, new float[]{-1.45f, 10.0f}, new float[]{0.35f, 15.2f}, new float[]{4.6f, 20.6f});
        Blade.Curve edge = curve(new float[]{1.35f, 0.4f}, new float[]{1.35f, 5.0f}, new float[]{1.80f, 9.6f}, new float[]{2.95f, 14.6f}, new float[]{4.6f, 20.6f});
        new Blade(spine, edge, t -> 0.98f * (1 - 0.72f * t) * (1 - 0.6f * smooth(0.85f, 1f, t))).steps(80)
                .start(0f, 0.22f)
                .to(t -> 0.10f, t -> 0.66f, bone, 2, lit(ivory, -0.12f))
                .to(t -> 0.30f, t -> 1f, bone, 3, ivory)
                .to(t -> 0.36f, t -> 0.86f, bone, 1, lit(ivory, -0.35f))
                .to(t -> 0.42f, t -> 0.98f, bone, 1, lit(ivory, -0.10f))
                .to(t -> 0.86f, t -> 0.24f, bone, 5, lit(ivory, 0.10f))
                .to(1f, 0f, new Material(0.2f, 0.95f, 0f, 0.3f), 0xFFFFFDF4).draw(m);
        // Saw teeth on the inner edge, near the hilt.
        for (int k = 0; k < 7; k++) {
            float[] a = new float[2], b = new float[2];
            edge.at(0.20f + k * 0.055f, a);
            edge.at(0.25f + k * 0.055f, b);
            m.mat(bone).extrudeBevel(new float[][]{{a[0] - 0.25f, a[1]}, {b[0] + 0.42f, b[1] - 0.05f}, {b[0] - 0.25f, b[1] + 0.05f}}, -0.16f, 0.16f, 0.07f, 0xFFF3E4C2, 0xFFFFFBEE, 0xFFD8BE8E);
        }
        // Talons that hold it.
        for (int s = -1; s <= 1; s += 2) {
            for (int k = -1; k <= 1; k++) {
                float x = k * 1.05f, top = k == 0 ? 5.6f : 4.2f;
                m.mat(metal).tube(new float[][]{{x * 0.5f, -0.5f, s * 0.5f, 0.42f}, {x * 1.25f, 0.6f, s * 1.18f, 0.40f}, {x * 1.15f, top * 0.55f, s * (1.22f - 0.32f * Math.abs(k)), 0.27f}, {x * 0.95f, top, s * (0.80f - 0.36f * Math.abs(k)), 0.02f}}, 22, 10,
                        (u, v) -> Colors.lerp(bronze, 0xFFF0C987, v * 0.6f));
                m.mat(metal).torusZ(x * 1.22f, 0.95f, s * 1.18f, 0.01f, 0.01f, 4, 4, dark);
            }
            // Swept horns for a guard.
            m.mat(metal).tube(new float[][]{{0, -0.1f, 0, 0.55f}, {s * 1.9f, -0.2f, 0, 0.44f}, {s * 3.3f, 0.7f, 0, 0.30f}, {s * 3.9f, 2.3f, 0, 0.02f}}, 26, 12, (u, v) -> Colors.lerp(dark, bronze, 0.4f + v * 0.6f));
        }
    }

    /** Sunforge: a slender leaf blade of pale gold with a burning seam, and the rising sun for a guard. */
    public static void sun(Mesh m) {
        int gold = 0xFFFFC454, deepGold = 0xFFB9762A, pale = 0xFFF6E7C2;
        Material goldMat = Material.GOLD, enamel = new Material(0f, 0.92f, 0f, 0.3f);
        Shapes.wrap(m.mat(new Material(0f, 0.36f, 0f, 0.2f, Grain.LEATHER, 0.8f)), -7.4f, -0.9f, 0.62f, 0.58f, 12, 0.09f, i -> i % 2 == 0 ? 0xFF6A1418 : 0xFF7C1C1E);
        for (float y : new float[]{-7.5f, -4.2f, -0.9f}) {
            m.mat(goldMat).lathe(0, 0, new float[][]{{0.62f, y - 0.30f}, {0.86f, y - 0.16f}, {0.78f, y}, {0.86f, y + 0.16f}, {0.62f, y + 0.30f}}, 28, gold);
        }
        m.mat(goldMat).lathe(0, 0, new float[][]{{0.02f, -10.3f}, {0.24f, -10.1f}, {0.40f, -9.6f}, {0.98f, -9.1f}, {1.08f, -8.6f}, {0.86f, -8.1f}, {0.60f, -7.8f}}, 30, gold);
        for (int s = -1; s <= 1; s += 2) {
            m.mat(new Material(0.1f, 1f, 0.45f, 0.4f)).ellipsoid(0, -8.65f, s * 0.92f, 0.36f, 0.36f, 0.24f, 18, 0xFFFF6A24);
        }
        // Guard: a half sun - long flames that sweep up beside the blade, short ones between.
        for (int i = 0; i < 9; i++) {
            float k = i - 4;
            if (k == 0) {
                continue;
            }
            boolean big = i % 2 == 0;
            float a = (float) Math.toRadians(-k * 26f), len = big ? 4.3f : 2.9f, w = big ? 0.52f : 0.40f, lean = Math.signum(k) * -0.55f;
            Mesh r = m.transformed(q -> q.translate(0, 0.1f, 0).rotateZ(a));
            float[][] flame = Shapes.smooth(new float[][]{{-w, 0.6f}, {-w * 0.9f - lean * 0.3f, len * 0.5f}, {lean, len}, {w * 0.9f - lean * 0.3f, len * 0.5f}, {w, 0.6f}}, 4);
            plate(r, goldMat, flame, big ? -0.30f : -0.18f, big ? 0.30f : 0.18f, 0.14f, big ? gold : deepGold);
        }
        for (int s = -1; s <= 1; s += 2) {
            Shapes.pin(m.mat(goldMat), 0, 0.1f, 0.42f, 1.55f, gold);
            m.mat(goldMat).torusZ(0, 0.1f, s * 0.72f, 1.02f, 0.16f, 40, 10, Colors.brighten(gold, 0.15f));
            m.mat(enamel).ellipsoid(0, 0.1f, s * 0.70f, 0.94f, 0.94f, 0.26f, 26, 0xFF9E1C16);
            m.mat(new Material(0.1f, 1f, 0.55f, 0.4f)).ellipsoid(0, 0.1f, s * 0.92f, 0.46f, 0.46f, 0.26f, 20, 0xFFFFA02C);
        }
        // Blade: leaf shaped, pale flats, gold bevels.
        Blade.Curve centre = (t, o) -> {
            o[0] = 0;
            o[1] = 1.0f + t * 21.5f;
        };
        Blade.Curve right = (t, o) -> {
            float w = 1.15f + 0.95f * smooth(0.10f, 0.62f, t) - 0.25f * smooth(0f, 0.16f, t);
            o[0] = w * (1 - (float) Math.pow(smooth(0.62f, 1f, t), 1.55));
            o[1] = 1.0f + t * 21.5f;
        };
        for (int s = -1; s <= 1; s += 2) {
            int side = s;
            new Blade(centre, (t, o) -> {
                right.at(t, o);
                o[0] *= side;
            }, t -> 0.50f * (1 - 0.3f * t) * (1 - 0.8f * smooth(0.9f, 1f, t))).steps(80)
                    .start(t -> 0f, t -> 0.55f)
                    .to(t -> 0.10f, t -> 0.55f, Material.GLOW, 1, (u, v) -> Colors.lerp(0xFFFFE27A, 0xFFFF8A1E, u * 0.7f + v * 0.3f))
                    .to(t -> 0.13f, t -> 1f, goldMat, 1, (u, v) -> gold)
                    .to(t -> 0.22f, t -> 1f, goldMat, 1, (u, v) -> gold)
                    .to(t -> 0.60f, t -> 0.72f, new Material(0.92f, 0.86f, 0.03f, 0.2f), 2, (u, v) -> Colors.lerp(pale, 0xFFFFD98A, v * 0.5f))
                    .to(t -> 0.63f, t -> 0.60f, goldMat, 1, (u, v) -> deepGold)
                    .to(t -> 0.90f, t -> 0.16f, goldMat, 3, (u, v) -> Colors.lerp(gold, 0xFFFFE9B0, u))
                    .to(1f, 0f, Material.CHROME, 0xFFFFF8E4).draw(m);
        }
        halo(m, new float[][]{{0, 1.5f, 0, 0.9f}, {0, 11f, 0, 1.3f}, {0, 21f, 0, 0.3f}}, 18, 0x22FFA030);
    }

    /** Frostbite: one long splinter of clear ice, chipped along its edges, bursting out of a crown of crystals. */
    public static void frost(Mesh m) {
        int ice = 0xFFBFE9FB, deep = 0xFF2C7FC4, silver = 0xFFDCE8F2;
        Material crystal = new Material(0.30f, 1f, 0.10f, 0.65f);
        Material navy = new Material(0f, 0.4f, 0f, 0.2f, Grain.LEATHER, 0.8f);
        Shapes.wrap(m.mat(navy), -7.2f, -0.8f, 0.62f, 0.58f, 12, 0.09f, i -> i % 2 == 0 ? 0xFF1D3658 : 0xFF244269);
        for (float y : new float[]{-7.3f, -0.85f}) {
            m.mat(Material.CHROME).lathe(0, 0, new float[][]{{0.62f, y - 0.32f}, {0.90f, y - 0.16f}, {0.80f, y}, {0.90f, y + 0.16f}, {0.62f, y + 0.32f}}, 28, silver);
        }
        m.mat(crystal);
        shard(m, 0, -7.5f, 0, 0.74f, -2.9f, 0, 0, 6, 0xFF8FD2F2);
        shard(m, 0.2f, -7.5f, 0.1f, 0.42f, -1.9f, 0.5f, 0.2f, 5, ice);
        shard(m, -0.2f, -7.5f, -0.1f, 0.42f, -1.7f, -0.5f, -0.2f, 5, ice);
        // The crown.
        float[][] crown = {{0.35f, 0.62f, 4.6f, 1.25f, 0f, 0xFF9BD8F5}, {0.3f, 0.50f, 3.2f, 1.75f, 0.1f, 0xFF5FB2E4}, {0.5f, 0.50f, 4.4f, 0.80f, 0.14f, 0xFFD6F2FF}, {0.5f, 0.40f, 3.6f, 0.46f, -0.18f, 0xFF7CC6EE}, {0.2f, 0.36f, 2.3f, 2.2f, -0.1f, 0xFFB4E4FA}};
        for (int s = -1; s <= 1; s += 2) {
            for (float[] c : crown) {
                m.mat(crystal);
                shard(m, s * c[0], 0.1f, c[4], c[1], c[2], -s * c[3], c[4], 6, (int) c[5] | 0xFF000000);
            }
            m.mat(crystal);
            shard(m, 0, 0.0f, s * 0.35f, 0.62f, 3.4f, 0, s * 0.24f, 6, 0xFFE6F8FF);
        }
        // Blade: straight runs between chips, so every facet is a flat mirror.
        float[][] out = {{0.95f, 0.8f, 0f}, {1.75f, 4.4f, 0.16f}, {1.45f, 4.9f, 0.185f}, {1.95f, 10.2f, 0.42f}, {1.55f, 10.9f, 0.45f}, {1.70f, 16.2f, 0.68f}, {1.25f, 16.9f, 0.715f}, {0f, 23.2f, 1f}};
        float[][] out2 = {{0.95f, 0.8f, 0f}, {1.55f, 2.6f, 0.08f}, {1.90f, 7.4f, 0.295f}, {1.50f, 8.0f, 0.32f}, {1.85f, 13.4f, 0.56f}, {1.40f, 14.2f, 0.595f}, {0f, 23.2f, 1f}};
        for (int s = -1; s <= 1; s += 2) {
            float[][] o0 = s > 0 ? out : out2;
            Blade.Curve edge = lines(o0);
            int side = s;
            for (int i = 0; i < o0.length - 1; i++) {
                int id = i;
                new Blade((t, o) -> {
                    edge.at(t, o);
                    o[0] = 0.18f * (float) Math.sin(t * 9) * (1 - t);
                }, (t, o) -> {
                    edge.at(t, o);
                    o[0] *= side;
                }, t -> 0.66f * (1 - 0.35f * t) * (1 - 0.85f * smooth(0.72f, 1f, t))).range(o0[i][2], o0[i + 1][2]).steps(4)
                        .start(0f, 1f)
                        .to(t -> 0.50f, t -> 0.62f, crystal, 1, (u, v) -> Colors.lerp(Colors.lerp(deep, ice, 0.18f + 0.13f * ((id * 5 + side + 7) % 4)), 0xFFE9FAFF, u * 0.35f + v * 0.25f))
                        .to(t -> 0.90f, t -> 0.14f, crystal, 1, (u, v) -> Colors.lerp(Colors.lerp(deep, ice, 0.55f + 0.12f * ((id * 3 + side + 5) % 4)), 0xFFFFFFFF, u * 0.4f))
                        .to(1f, 0f, new Material(0.3f, 1f, 0.35f, 0.6f), 0xFFF7FEFF).draw(m);
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            // Cracks of light inside.
            m.mat(Material.GLOW).tube(new float[][]{{0, 2.6f, s * 0.60f, 0.10f}, {0.25f, 6.0f, s * 0.58f, 0.09f}, {-0.1f, 9.5f, s * 0.56f, 0.08f}, {0.12f, 13.5f, s * 0.50f, 0.06f}, {0, 18.5f, s * 0.32f, 0.01f}}, 26, 7, 0xFFC9F6FF);
        }
        halo(m, new float[][]{{0, 1.0f, 0, 1.3f}, {0, 10f, 0, 1.6f}, {0, 22.0f, 0, 0.4f}}, 20, 0x2455C8FF);
    }

    // ------------------------------------------------------------------ newer knives

    /** Kukri: a heavy forward-swept blade with a sharp ridge, on a waisted horn grip bound in metal. */
    public static void kukri(Mesh m, Finish f) {
        Shapes.body(m.mat(f.gripMat), new float[][]{Shapes.row(-7.3f, 0.42f, 0, 1.12f, 0.74f, 2.6f), Shapes.row(-6.2f, 0.20f, 0, 0.92f, 0.68f, 2.6f), Shapes.row(-4.6f, 0.02f, 0, 0.78f, 0.64f, 2.6f), Shapes.row(-3.0f, 0, 0, 0.86f, 0.70f, 2.6f),
                Shapes.row(-1.5f, 0, 0, 0.76f, 0.62f, 2.6f), Shapes.row(-0.3f, 0, 0, 0.80f, 0.64f, 2.6f)}, 6, 32, f.grip);
        for (float y : new float[]{-4.85f, -4.6f, -4.35f}) {
            m.mat(f.accentMat).lathe(0.02f, 0, new float[][]{{0.74f, y - 0.10f}, {0.86f, y}, {0.74f, y + 0.10f}}, 28, f.accent);
        }
        float[][] butt = Shapes.smooth(new float[][]{{-0.85f, -7.0f}, {-1.05f, -7.55f}, {0.3f, -8.1f}, {1.85f, -7.9f}, {1.75f, -7.2f}, {0.5f, -6.95f}}, 6);
        plate(m, f.metalMat, butt, -0.80f, 0.80f, 0.24f, f.metal);
        m.mat(f.accentMat).lathe(0.42f, 0, new float[][]{{0.02f, -8.75f}, {0.22f, -8.6f}, {0.30f, -8.3f}, {0.2f, -8.0f}}, 18, f.accent);
        m.mat(f.metalMat).lathe(0, 0, new float[][]{{0.70f, -1.1f}, {0.94f, -0.9f}, {0.86f, -0.5f}, {1.0f, 0.0f}, {1.0f, 0.4f}, {0.74f, 0.65f}}, 30, f.metal);
        Blade.Curve spine = curve(new float[]{-0.74f, 0.3f}, new float[]{-1.28f, 3.4f}, new float[]{-1.62f, 6.2f}, new float[]{-0.55f, 9.6f}, new float[]{1.95f, 13.2f}, new float[]{5.2f, 16.6f});
        Blade.Curve edge = curve(new float[]{0.78f, 0.3f}, new float[]{0.42f, 3.0f}, new float[]{0.72f, 5.6f}, new float[]{3.0f, 8.6f}, new float[]{5.55f, 12.4f}, new float[]{5.2f, 16.6f});
        new Blade(spine, edge, t -> 0.54f * (1 - 0.45f * t) * (1 - 0.75f * smooth(0.9f, 1f, t))).steps(80)
                .start(0f, 0.55f)
                .to(0.05f, 1f, f.metalMat, f.metal)
                .to(t -> 0.15f, t -> 1f, f.bladeMat, 1, f.blade)
                .to(t -> 0.18f, t -> 1 - 0.5f * window(0.10f, 0.72f, 0.03f, t), f.bladeMat, 1, lit(f.blade, -0.2f))
                .to(t -> 0.30f, t -> 1 - 0.5f * window(0.10f, 0.72f, 0.03f, t), f.bladeMat, 1, lit(f.blade, -0.25f))
                .to(t -> 0.33f, t -> 1f, f.bladeMat, 1, lit(f.blade, 0.05f))
                .to(0.52f, 0.96f, f.bladeMat, f.blade)
                .to(0.54f, 0.86f, Material.CHROME, lit(f.blade, 0.4f))
                .to(t -> 0.91f, t -> 0.18f, polished(f), 4, lit(f.blade, 0.20f))
                .to(1f, 0f, f.edgeMat, f.edge).draw(m);
    }

    /** Kunai: a long faceted point with cut-outs, a tightly bound grip, a ring and two cloth tails. */
    public static void kunai(Mesh m, Finish f) {
        m.mat(f.metalMat).torusZ(0, -8.1f, 0, 1.22f, 0.30f, 52, 16, f.metal);
        m.mat(f.metalMat).lathe(0, 0, new float[][]{{0.42f, -7.0f}, {0.70f, -6.75f}, {0.62f, -6.5f}, {0.72f, -6.2f}, {0.48f, -5.95f}}, 28, f.metal);
        Shapes.diamondWrap(m.mat(CORD), -6.1f, -0.6f, 0.52f, 0.50f, 8, 0.50f, 0.12f, f.grip);
        Shapes.body(m.mat(new Material(0f, 0.3f, 0f, 0.1f, Grain.RAYSKIN, 0.7f)), new float[][]{Shapes.row(-6.3f, 0.50f, 0.48f), Shapes.row(-3.3f, 0.52f, 0.50f), Shapes.row(-0.5f, 0.50f, 0.48f)}, 5, 26, Colors.darken(f.accent, 0.2f));
        m.mat(f.metalMat).lathe(0, 0, new float[][]{{0.48f, -0.95f}, {0.80f, -0.7f}, {0.70f, -0.4f}, {0.86f, 0.0f}, {0.56f, 0.55f}, {0.42f, 1.0f}, {0.40f, 2.2f}}, 28, f.metal);
        doubleEdged(m, (t, o) -> {
            o[0] = 0;
            o[1] = 1.7f + t * 14.2f;
        }, (t, o) -> {
            // Concave shoulders, then nearly straight to the point.
            o[0] = t < 0.24f ? 0.36f + 1.75f * (float) Math.pow(t / 0.24f, 2.1) : 2.11f * (1 - (t - 0.24f) / 0.76f) * (1 + 0.16f * (float) Math.sin(Math.PI * (t - 0.24f) / 0.76f));
            o[1] = 1.7f + t * 14.2f;
        }, 0.62f, 0.50f, 0f, 0f, 70, f);
        for (int s = -1; s <= 1; s += 2) {
            // Dark cut-outs beside the ridge, rimmed in the accent colour.
            for (int k = -1; k <= 1; k += 2) {
                float[][] cut = {{k * 0.30f, 5.4f}, {k * 1.12f, 5.9f}, {k * 0.34f, 9.4f}};
                Shapes.plate(m.mat(f.accentMat), Shapes.rounded(cut, 0.10f, 3), s * 0.18f, s * 0.55f, 0.03f, 1, f.accent, f.accent);
                Shapes.plate(m.mat(Material.MATTE), Shapes.rounded(inset(cut, 0.09f), 0.08f, 3), s * 0.18f, s * 0.565f, 0.01f, 1, 0xFF0B0C10, 0xFF0B0C10);
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            int k = s;
            m.mat(new Material(0f, 0.12f, 0f, 0.4f, Grain.CLOTH, 0.4f)).surface(28, 6, (u, v) -> Colors.darken(f.accent, 0.12f + 0.22f * u + (v > 0.85f || v < 0.15f ? 0.1f : 0f)), (u, v, o) -> {
                float x = k * (0.15f + 1.1f * u + 0.35f * (float) Math.sin(u * 5 + k));
                float y = -9.1f - 6.6f * u - k * 0.5f * u;
                float w = 0.42f + 0.34f * u;
                float cut = u > 0.96f ? Math.abs(v - 0.5f) * 1.2f : 0f;
                o.set(x + (v - 0.5f) * w, y + cut, 0.35f * (float) Math.sin(u * 6.5f + v * 1.2f + k) * u + k * 0.10f);
            });
        }
        m.mat(CORD).ellipsoid(0, -9.3f, 0, 0.40f, 0.34f, 0.36f, 20, f.accent);
    }

    /** Tanto: an armour-piercing point, milled flats, sculpted scales with grip grooves and a pry pommel. */
    public static void tanto(Mesh m, Finish f) {
        float[][] tang = Shapes.rounded(new float[][]{{-0.92f, 0.45f}, {-1.02f, -1.0f}, {-0.82f, -3.2f}, {-1.0f, -5.8f}, {-0.80f, -7.7f}, {-0.35f, -8.3f}, {0.55f, -8.3f}, {1.18f, -7.3f}, {0.98f, -6.2f}, {0.78f, -4.4f}, {1.06f, -2.4f}, {0.92f, -0.6f}, {1.12f, 0.45f}}, 0.34f, 5);
        plate(m, f.metalMat, tang, -0.24f, 0.24f, 0.07f, f.metal);
        float[][] scale = Shapes.smooth(new float[][]{{-0.80f, 0.05f}, {-0.92f, -1.1f}, {-0.72f, -3.2f}, {-0.90f, -5.7f}, {-0.70f, -6.9f}, {0f, -7.25f}, {0.92f, -6.9f}, {0.86f, -6.1f}, {0.66f, -4.4f}, {0.94f, -2.4f}, {0.80f, -0.6f}, {0.92f, 0.05f}}, 5);
        for (int s = -1; s <= 1; s += 2) {
            Shapes.plate(m.mat(f.accentMat), scale, s * 0.24f, s * 0.36f, 0.04f, 2, f.accent, f.accent);
            Shapes.plate(m.mat(f.gripMat), inset(scale, 0.05f), s * 0.36f, s * 0.74f, 0.24f, 4, 0.14f, f.grip, f.grip);
            // Slanted grip grooves.
            for (int k = 0; k < 6; k++) {
                float y = -1.5f - k * 0.78f;
                m.mat(Material.MATTE).capsule(-0.52f, y - 0.22f, s * 0.835f, 0.50f, y + 0.22f, s * 0.835f, 0.085f, 8, Colors.darken(f.grip, 0.45f));
            }
            for (float y : new float[]{-0.55f, -6.5f}) {
                Mesh k = m.transformed(q -> q.translate(0.02f, y, 0));
                k.mat(f.metalMat).cylinderZ(0, 0, s * 0.6f, s * 0.90f, 0.27f, 22, f.metal);
                k.mat(Material.MATTE).cylinderZ(0, 0, s * 0.9f, s * 0.915f, 0.13f, 6, BLACK);
            }
        }
        eyelet(m, 0.18f, -7.75f, 0.20f, 0.26f, f);
        float[][] guard = Shapes.smooth(new float[][]{{-1.25f, 0.25f}, {0.2f, 0.12f}, {1.5f, 0.05f}, {2.15f, -0.35f}, {2.25f, 0.15f}, {1.6f, 0.95f}, {-1.05f, 1.0f}, {-1.45f, 0.65f}}, 5);
        plate(m, f.metalMat, guard, -0.50f, 0.50f, 0.20f, f.metal);
        Blade.Curve spine = lines(new float[]{-0.92f, 0.9f, 0f}, new float[]{-0.98f, 10.2f, 0.70f}, new float[]{-0.70f, 12.2f, 0.84f}, new float[]{0.42f, 15.0f, 1f});
        Blade.Curve edge = lines(new float[]{1.10f, 0.9f, 0f}, new float[]{1.34f, 12.0f, 0.84f}, new float[]{0.42f, 15.0f, 1f});
        for (float[] r : new float[][]{{0f, 0.70f}, {0.70f, 0.84f}, {0.84f, 1f}}) {
            boolean body = r[0] == 0;
            new Blade(spine, edge, t -> 0.42f * (1 - 0.30f * t) * (1 - 0.8f * smooth(0.88f, 1f, t))).range(r[0], r[1]).steps(body ? 60 : 10)
                    .start(0f, 0.62f)
                    .to(0.06f, 1f, f.metalMat, f.metal)
                    .to(t -> 0.17f, t -> 1f, f.bladeMat, 1, f.blade)
                    .to(t -> 0.20f, t -> 1 - 0.5f * window(0.10f, 0.62f, 0.02f, t), f.bladeMat, 1, lit(f.blade, -0.22f))
                    .to(t -> 0.36f, t -> 1 - 0.5f * window(0.10f, 0.62f, 0.02f, t), f.bladeMat, 1, lit(f.blade, -0.28f))
                    .to(t -> 0.39f, t -> 1f, f.bladeMat, 1, lit(f.blade, 0.05f))
                    .to(0.54f, 1f, f.bladeMat, f.blade)
                    .to(0.56f, 0.90f, Material.CHROME, lit(f.blade, 0.4f))
                    .to(t -> 0.90f, t -> 0.18f, polished(f), 3, lit(f.blade, 0.20f))
                    .to(1f, 0f, f.edgeMat, f.edge).draw(m);
        }
        for (int k = 0; k < 6; k++) {
            m.mat(f.metalMat).capsule(-0.97f, 1.4f + k * 0.32f, -0.27f, -0.97f, 1.4f + k * 0.32f, 0.27f, 0.11f, 8, f.metal);
        }
    }

    /** Blade of the switchblade, pivoting at the origin and pointing up when open: a slim bayonet grind. */
    public static void switchBlade(Mesh m, Finish f) {
        doubleEdged(m, (t, o) -> {
            o[0] = 0.02f;
            o[1] = 0.2f + t * 10.6f;
        }, (t, o) -> {
            o[0] = 0.02f + (0.60f + 0.12f * (float) Math.sin(Math.PI * t)) * (1 - (float) Math.pow(smooth(0.50f, 1f, t), 1.5));
            o[1] = 0.2f + t * 10.6f;
        }, 0.24f, 0.44f, 0.17f, 0.62f, 56, f);
        plate(m, f.metalMat, Shapes.circle(0, 0, 0.62f, 0.62f, 28), -0.22f, 0.22f, 0.05f, f.metal);
    }

    /** Handle of the switchblade: long scales between two bolsters, small quillons, a button and a slide. The pivot is the origin. */
    public static void switchHandle(Mesh m, Finish f) {
        float[][] frame = Shapes.smooth(new float[][]{{-0.74f, 0.75f}, {-0.86f, -0.4f}, {-0.78f, -3.5f}, {-0.92f, -7.0f}, {-0.86f, -10.2f}, {-0.45f, -11.3f}, {0.45f, -11.3f}, {0.86f, -10.2f}, {0.92f, -7.0f}, {0.78f, -3.5f}, {0.86f, -0.4f}, {0.74f, 0.75f}}, 5);
        float[][] scale = Shapes.smooth(new float[][]{{-0.80f, -1.9f}, {-0.74f, -3.6f}, {-0.88f, -7.0f}, {-0.84f, -9.3f}, {0f, -9.45f}, {0.84f, -9.3f}, {0.88f, -7.0f}, {0.74f, -3.6f}, {0.80f, -1.9f}, {0f, -1.75f}}, 5);
        float[][] top = Shapes.smooth(new float[][]{{-0.70f, 0.72f}, {-0.88f, -0.4f}, {-0.82f, -1.75f}, {0f, -1.6f}, {0.82f, -1.75f}, {0.88f, -0.4f}, {0.70f, 0.72f}, {0f, 0.95f}}, 5);
        float[][] end = Shapes.smooth(new float[][]{{-0.86f, -9.5f}, {-0.84f, -10.3f}, {-0.44f, -11.3f}, {0.44f, -11.3f}, {0.84f, -10.3f}, {0.86f, -9.5f}, {0f, -9.62f}}, 5);
        for (int s = -1; s <= 1; s += 2) {
            plate(m, f.metalMat, frame, s * 0.28f, s * 0.42f, 0.04f, f.metal);
            Shapes.plate(m.mat(f.gripMat), scale, s * 0.42f, s * 0.72f, 0.18f, 4, 0.16f, f.grip, f.grip);
            Shapes.plate(m.mat(f.metalMat), top, s * 0.42f, s * 0.74f, 0.18f, 4, 0.12f, f.metal, f.metal);
            Shapes.plate(m.mat(f.metalMat), end, s * 0.42f, s * 0.74f, 0.18f, 4, 0.12f, f.metal, f.metal);
            Shapes.pin(m.mat(f.metalMat), 0, 0, s * 0.82f, 0.26f, Colors.brighten(f.metal, 0.2f));
            for (float y : new float[]{-4.6f, -8.6f}) {
                Shapes.pin(m.mat(f.accentMat), 0, y, s * 0.84f, 0.13f, f.accent);
            }
            // Quillons that fold out with the blade.
            m.mat(f.metalMat).tube(new float[][]{{s * 0.5f, 0.35f, 0, 0.30f}, {s * 1.2f, 0.42f, 0, 0.24f}, {s * 1.75f, 0.70f, 0, 0.17f}}, 12, 12, f.metal);
            m.mat(f.metalMat).sphere(s * 1.80f, 0.74f, 0, 0.25f, 16, f.metal);
        }
        // Button in its ring, and the safety slide.
        m.mat(f.metalMat).torusZ(0, -2.65f, 0.86f, 0.30f, 0.08f, 24, 10, f.metal);
        m.mat(f.accentMat).cylinderZ(0, -2.65f, 0.7f, 1.0f, 0.24f, 22, f.accent);
        m.mat(f.metalMat).roundedBox(-0.14f, -3.75f, 0.80f, 0.14f, -3.25f, 0.98f, 0.06f, 3, f.metal);
    }
}
