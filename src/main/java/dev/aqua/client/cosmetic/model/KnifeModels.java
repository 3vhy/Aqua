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
                .to(t -> 0.87f, t -> 0.22f, f.bladeMat, 3, lit(f.blade, 0.10f))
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
            b.to(0.90f, 0.20f, f.bladeMat, lit(f.blade, 0.10f)).to(1f, 0f, f.edgeMat, f.edge);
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

    /** Frost sword: a blade of cut ice with a cold light in its heart and a guard of icicles. */
    public static void frost(Mesh m) {
        int ice = 0xFFA9DDF7, deep = 0xFF4FA3DC, silver = 0xFFDCE8F2;
        Material crystal = new Material(0.22f, 0.98f, 0.10f, 0.55f, Grain.CRYSTAL, 1.3f);
        Material navy = new Material(0f, 0.4f, 0f, 0.2f, Grain.LEATHER, 0.9f);
        Shapes.body(m.mat(navy), new float[][]{Shapes.row(-6.4f, 0.62f, 0.62f), Shapes.row(-3.4f, 0.80f, 0.74f), Shapes.row(-0.3f, 0.66f, 0.62f)}, 8, 28, 0xFF27476E);
        Shapes.coil(m.mat(Material.CHROME), -6.1f, -0.5f, 0.78f, 0.74f, 0.09f, 6, silver);
        m.mat(Material.CHROME).lathe(0, 0, new float[][]{{0.55f, -7.05f}, {0.95f, -6.8f}, {0.95f, -6.45f}, {0.6f, -6.2f}}, 28, silver);
        m.mat(crystal);
        shard(m, 0, -6.9f, 0, 0.72f, -2.5f, 0, 0, 6, ice);
        for (int s = -1; s <= 1; s += 2) {
            m.mat(crystal);
            shard(m, s * 0.4f, 0.55f, 0, 0.72f, 3.6f, -s * 1.12f, 0, 6, ice);
            shard(m, s * 0.5f, 0.35f, 0, 0.52f, 2.6f, -s * 1.75f, 0, 5, 0xFF7CC4EE);
            shard(m, s * 0.4f, 0.9f, 0.15f, 0.42f, 2.7f, -s * 0.62f, 0.12f, 5, 0xFFD3F0FF);
        }
        m.mat(Material.CHROME).lathe(0, 0, new float[][]{{0.6f, -0.7f}, {1.0f, -0.35f}, {1.18f, 0.2f}, {1.0f, 0.75f}, {0.7f, 1.1f}}, 28, silver);
        // The blade: a jagged silhouette, bright edges and a core that shines through.
        Finish f = new Finish((u, v) -> Colors.lerp(deep, ice, 0.25f + 0.75f * v), crystal, 0xFFF5FDFF, 0, navy, 0, navy, silver, Material.CHROME);
        doubleEdged(m, (t, o) -> {
            o[0] = 0;
            o[1] = 0.8f + t * 21.4f;
        }, (t, o) -> {
            float step = 1.95f - 0.75f * t;
            float jag = 0.30f * ((t * 5.2f) % 1f);
            o[0] = (step - jag + 0.12f) * (1 - (float) Math.pow(smooth(0.80f, 1f, t), 1.2)) ;
            o[1] = 0.8f + t * 21.4f;
        }, 0.62f, 0.58f, 0.13f, 0.86f, 110, f);
        m.mat(Material.GLOW).capsule(0, 1.8f, 0, 0, 18.3f, 0, 0.33f, 10, 0xFF8FF3FF);
        halo(m, new float[][]{{0, 1.0f, 0, 1.5f}, {0, 10f, 0, 1.7f}, {0, 20.6f, 0, 0.5f}}, 20, 0x3055C8FF);
    }

    /** Sun greatblade: a broad ivory-and-gold blade, a sunburst guard and a burning seam. */
    public static void sun(Mesh m) {
        int gold = 0xFFFFC24A, deepGold = 0xFFC9852A, ember = 0xFFFF9A2E;
        Material red = new Material(0f, 0.4f, 0f, 0.2f, Grain.LEATHER, 0.9f);
        Shapes.body(m.mat(red), new float[][]{Shapes.row(-6.3f, 0.70f, 0.68f), Shapes.row(-3.2f, 0.90f, 0.84f), Shapes.row(-0.3f, 0.76f, 0.72f)}, 8, 28, 0xFF7E1F18);
        Shapes.coil(m.mat(Material.GOLD), -6.0f, -0.9f, 0.88f, 0.83f, 0.10f, 5, gold);
        m.mat(Material.GOLD).lathe(0, 0, new float[][]{{0.6f, -6.9f}, {0.98f, -6.65f}, {0.98f, -6.3f}, {0.7f, -6.05f}}, 28, gold);
        // Pommel: a small sun with a ruby heart.
        m.mat(Material.GOLD).torusZ(0, -7.95f, 0, 1.0f, 0.30f, 36, 14, gold);
        for (int i = 0; i < 8; i++) {
            Mesh r = m.rotatedZ(i * 45f + 22.5f, 0, -7.95f);
            plate(r, Material.GOLD, new float[][]{{-0.24f, -6.85f}, {0.24f, -6.85f}, {0, -6.15f}}, -0.16f, 0.16f, 0.05f, i % 2 == 0 ? gold : deepGold);
        }
        m.mat(Material.GEM.withEmissive(0.45f)).ellipsoid(0, -7.95f, 0, 0.78f, 0.78f, 0.5f, 28, 0xFFFF5A20);
        // Guard: rays of two lengths fanning out behind a domed disc.
        for (int i = 0; i < 16; i++) {
            float a = i * 22.5f;
            boolean big = i % 2 == 0;
            double up = Math.abs(Math.cos(Math.toRadians(a)));
            float len = (big ? 4.6f : 3.1f) * (float) (1 - 0.42 * up);
            Mesh r = m.rotatedZ(a, 0, 0.2f);
            float[][] ray = {{-0.42f, 1.2f}, {0.42f, 1.2f}, {0.16f, 0.2f + len * 0.72f}, {0, 0.2f + len}, {-0.16f, 0.2f + len * 0.72f}};
            r.mat(Material.GOLD).extrudeBevel(ray, big ? -0.42f : -0.3f, big ? 0.42f : 0.3f, 0.14f, big ? gold : deepGold, 0xFFFFE9A8, deepGold);
        }
        m.mat(Material.GOLD).ellipsoid(0, 0.2f, 0, 1.75f, 1.75f, 0.78f, 36, gold);
        m.mat(Material.GOLD).torusZ(0, 0.2f, 0, 1.62f, 0.2f, 40, 12, deepGold);
        for (int s = -1; s <= 1; s += 2) {
            m.mat(Material.GEM.withEmissive(0.4f)).ellipsoid(0, 0.2f, s * 0.62f, 0.72f, 0.72f, 0.34f, 26, 0xFFFF6A22);
        }
        Finish f = new Finish((u, v) -> Colors.lerp(0xFFEBD9B4, 0xFFFFC760, v), Material.STEEL.withGloss(0.84f), 0xFFFFFFFF, 0, red, 0, red, gold, Material.GOLD);
        doubleEdged(m, (t, o) -> {
            o[0] = 0;
            o[1] = 1.4f + t * 20.4f;
        }, (t, o) -> {
            o[0] = (2.05f + 0.55f * (float) Math.sin(Math.PI * Math.min(1f, t * 1.05f)) - 0.35f * t) * (1 - (float) Math.pow(smooth(0.76f, 1f, t), 1.5));
            o[1] = 1.4f + t * 20.4f;
        }, 0.62f, 0.66f, 0.20f, 0.82f, 64, f);
        m.mat(new Material(0f, 0.3f, 0.95f, 0f, Grain.FLOW, 1f)).capsule(0, 2.0f, 0, 0, 17.3f, 0, 0.36f, 12, ember);
        halo(m, new float[][]{{0, 1.5f, 0, 1.6f}, {0, 9f, 0, 1.8f}, {0, 19.0f, 0, 0.6f}}, 18, 0x24FF8A1E);
        // Gold collar at the foot of the blade.
        float[][] collar = Shapes.mirrored(new float[][]{{0, 1.0f}, {1.75f, 1.2f}, {1.7f, 2.2f}, {1.1f, 2.3f}, {0.75f, 3.2f}, {0, 4.6f}});
        m.mat(Material.GOLD).extrudeBevel(collar, -0.68f, 0.68f, 0.12f, gold, 0xFFFFE9A8, deepGold);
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

    /** Thorn sword: a petal-red blade, a guard of leaves, a vine around the grip and a rose for a pommel. */
    public static void thorn(Mesh m) {
        int crimson = 0xFFC01B43, petal = 0xFFF0567E, vine = 0xFF3C8A45, leaf = 0xFF55B35C, wood = 0xFF6A4128;
        Material leafy = new Material(0f, 0.55f, 0f, 0.35f);
        Shapes.body(m.mat(new Material(0f, 0.4f, 0f, 0.1f, Grain.WOOD, 0.8f)), new float[][]{Shapes.row(-6.3f, 0.60f, 0.60f), Shapes.row(-3.2f, 0.76f, 0.72f), Shapes.row(-0.2f, 0.66f, 0.62f)}, 8, 26, wood);
        Shapes.coil(m.mat(leafy), -6.2f, 0.1f, 0.78f, 0.74f, 0.17f, 4.5f, vine);
        for (int i = 0; i < 6; i++) {
            double a = i * 1.7;
            float y = -5.6f + i * 0.95f, x = (float) Math.cos(a), z = (float) Math.sin(a);
            m.mat(leafy).tube(new float[][]{{x * 0.8f, y, z * 0.8f, 0.13f}, {x * 1.3f, y + 0.22f, z * 1.25f, 0.005f}}, 6, 8, leaf);
        }
        // Rose: petals curling around each other.
        Mesh rose = m.transformed(q -> q.translate(0, -7.35f, 0).rotateX((float) Math.PI));
        for (int ring = 0; ring < 4; ring++) {
            int count = ring == 0 ? 3 : 5;
            float r = 0.30f + ring * 0.27f, h = 1.25f - ring * 0.13f;
            for (int i = 0; i < count; i++) {
                float a0 = (i + ring * 0.37f) / count * 6.2832f, wide = 6.2832f / count * 0.82f;
                int col = Colors.lerp(crimson, petal, ring / 3f);
                float rr = r;
                rose.mat(new Material(0f, 0.45f, 0f, 0.5f)).surface(10, 7, (u, v) -> Colors.lerp(Colors.darken(col, 0.35f), Colors.brighten(col, 0.12f), v), (u, v, o) -> {
                    float a = a0 + (u - 0.5f) * wide * 1.35f;
                    float lip = (float) Math.sqrt(Math.max(0, 1 - Math.pow(2 * u - 1, 2) * 0.55));
                    float rad = rr * (0.45f + 0.62f * v) + 0.34f * v * v * v * (0.4f + rr);
                    o.set((float) Math.cos(a) * rad, -0.35f + v * h * lip, (float) Math.sin(a) * rad);
                });
            }
        }
        for (int i = 0; i < 5; i++) {
            Mesh s = rose.rotatedY(i * 72f, 0, 0);
            leafShape(s, 0.3f, -0.45f, 0, 1.4f, 0.42f, 0.2f, leaf, leafy);
        }
        // Guard: two big leaves and two small ones, folded along their ribs.
        for (int s = -1; s <= 1; s += 2) {
            Mesh k = s > 0 ? m : m.scaled(-1, 1, 1, 0, 0, 0);
            leafShape(k, 0.3f, 0.15f, 0, 4.4f, 1.1f, 0.35f, leaf, leafy);
            leafShape(k.rotatedZ(-34f, 0.3f, 0.1f), 0.3f, 0.1f, 0, 2.9f, 0.75f, 0.3f, vine, leafy);
        }
        m.mat(leafy).ellipsoid(0, 0.15f, 0, 1.0f, 0.8f, 0.85f, 26, vine);
        Finish f = new Finish((u, v) -> Colors.lerp(0xFF8E1034, 0xFFF26A8D, v), new Material(0.62f, 0.86f, 0f, 0.3f, Grain.BRUSHED, 1.4f), 0xFFFFE3EA, 0, leafy, 0, leafy, crimson, leafy);
        Blade.Curve spine = curve(new float[]{-0.85f, 0.6f}, new float[]{-1.05f, 5f}, new float[]{-0.85f, 10f}, new float[]{-0.45f, 15f}, new float[]{0.05f, 18.4f}, new float[]{0.95f, 21.2f});
        Blade.Curve edge = curve(new float[]{1.0f, 0.6f}, new float[]{1.25f, 5f}, new float[]{1.45f, 10f}, new float[]{1.75f, 15f}, new float[]{1.75f, 18.6f}, new float[]{0.95f, 21.2f});
        flatGround(spine, edge, 0.46f, 0.38f, f).steps(56).draw(m);
        for (int k = 0; k < 6; k++) {
            float[] p = new float[2];
            spine.at(0.13f + k * 0.125f, p);
            float s = 1f - k * 0.09f;
            m.mat(new Material(0.3f, 0.75f, 0f, 0.3f)).tube(new float[][]{{p[0] + 0.25f, p[1] - 0.35f, 0, 0.30f * s}, {p[0] - 0.45f * s, p[1] + 0.15f, 0, 0.20f * s}, {p[0] - 1.15f * s, p[1] + 1.05f * s, 0, 0.005f}}, 14, 12, 0xFF6E0E2B);
        }
        // A vine climbing the blade.
        float[][] climb = new float[14][];
        for (int i = 0; i < 14; i++) {
            float t = i / 13f;
            climb[i] = new float[]{0.15f + 0.05f * i * 0.4f + 0.75f * (float) Math.sin(t * 10), 0.8f + t * 9.5f, 0.55f * (float) Math.cos(t * 10), 0.13f * (1 - 0.7f * t)};
        }
        m.mat(leafy).tube(climb, 60, 9, vine);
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

    /** Greatsword: a wide blade with a lit fuller, a heavy winged guard and a jewelled pommel. */
    public static void greatsword(Mesh m, Finish f) {
        Shapes.body(m.mat(f.gripMat), new float[][]{Shapes.row(-8.3f, 0.74f, 0.70f), Shapes.row(-6.4f, 0.86f, 0.80f), Shapes.row(-4.7f, 0.78f, 0.74f), Shapes.row(-2.8f, 0.90f, 0.84f), Shapes.row(-0.8f, 0.80f, 0.76f)}, 6, 28, f.grip);
        for (float y : new float[]{-8.15f, -4.7f, -1.15f}) {
            m.mat(f.metalMat).lathe(0, 0, new float[][]{{0.8f, y - 0.26f}, {1.02f, y - 0.14f}, {1.02f, y + 0.14f}, {0.8f, y + 0.26f}}, 28, f.metal);
        }
        // Pommel: a faceted wheel with a stone on each side.
        plate(m, f.metalMat, Shapes.circle(0, -9.55f, 1.42f, 1.42f, 8), -0.62f, 0.62f, 0.26f, f.metal);
        m.mat(f.metalMat).torusZ(0, -9.55f, 0, 0.86f, 0.70f, 36, 12, f.metal);
        for (int s = -1; s <= 1; s += 2) {
            m.mat(Material.GEM.withEmissive(0.3f)).ellipsoid(0, -9.55f, s * 0.55f, 0.66f, 0.66f, 0.34f, 24, f.accent);
        }
        float[][] half = {{0, -1.05f}, {1.1f, -0.95f}, {2.4f, -0.55f}, {4.0f, -0.75f}, {5.3f, -1.7f}, {5.75f, -1.2f}, {5.2f, 0.4f}, {3.9f, 1.05f}, {2.5f, 0.75f}, {1.7f, 1.2f}, {0.9f, 2.3f}, {0, 3.2f}};
        m.mat(f.metalMat).extrudeBevel(Shapes.mirrored(Shapes.rounded(half, 0.02f, 1)), -0.78f, 0.78f, 0.20f, f.metal, Colors.brighten(f.metal, 0.35f), Colors.darken(f.metal, 0.2f));
        for (int s = -1; s <= 1; s += 2) {
            m.mat(f.metalMat).torusZ(0, 0.35f, s * 0.72f, 0.88f, 0.17f, 30, 10, Colors.brighten(f.metal, 0.2f));
            m.mat(Material.GEM.withEmissive(0.35f)).ellipsoid(0, 0.35f, s * 0.74f, 0.74f, 0.74f, 0.36f, 26, f.accent);
            for (int k = -1; k <= 1; k += 2) {
                m.mat(f.accentMat).capsule(k * 1.8f, 0.1f, s * 0.80f, k * 4.6f, -0.35f, s * 0.80f, 0.11f, 8, f.accent);
            }
        }
        doubleEdged(m, (t, o) -> {
            o[0] = 0;
            o[1] = 0.9f + t * 27f;
        }, (t, o) -> {
            // Parrying flare near the guard, straight run, long point.
            float flare = 0.55f * (float) Math.exp(-Math.pow((t - 0.10f) / 0.035f, 2));
            o[0] = (2.45f - 0.45f * t + flare) * (1 - (float) Math.pow(smooth(0.80f, 1f, t), 1.35));
            o[1] = 0.9f + t * 27f;
        }, 0.62f, 0.68f, 0.24f, 0.72f, 90, f);
        m.mat(f.accentMat.withEmissive(0.75f)).capsule(0, 3.0f, 0, 0, 20.0f, 0, 0.35f, 12, f.accent);
        halo(m, new float[][]{{0, 2.5f, 0, 1.1f}, {0, 11f, 0, 1.25f}, {0, 20.8f, 0, 0.4f}}, 14, 0x26000000 | f.accent & 0xFFFFFF);
    }

    /** Scythe: a bent snath with bound grips and a wide crescent blade. */
    public static void scythe(Mesh m, Finish f) {
        float[][] pole = {{0.9f, -12.6f, 0, 0.44f}, {0.35f, -8f, 0, 0.52f}, {-0.05f, -2f, 0, 0.56f}, {0.1f, 4f, 0, 0.56f}, {0.35f, 10f, 0, 0.60f}, {0.1f, 14.6f, 0, 0.66f}};
        Material wood = f.gripMat.pattern() == Grain.WOOD ? f.gripMat : new Material(0f, 0.42f, 0f, 0.15f, Grain.WOOD, 1f);
        m.mat(wood).tube(pole, 60, 20, Colors.lerp(f.grip, 0xFF5A4030, 0.35f));
        for (float[] b : new float[][]{{-7.4f, -4.2f}, {1.6f, 4.6f}}) {
            float[][] g = new float[9][];
            for (int i = 0; i < 9; i++) {
                float y = b[0] + (b[1] - b[0]) * i / 8f;
                float[] p = Mesh.spline(pole, (y + 12.6f) / 27.2f);
                g[i] = new float[]{p[0], y, 0, 0.68f + (i % 2) * 0.07f};
            }
            m.mat(new Material(0f, 0.3f, 0f, 0.15f, Grain.LEATHER, 0.8f)).tube(g, 48, 18, Colors.darken(f.accent, 0.45f));
            for (float y : new float[]{b[0], b[1]}) {
                float[] p = Mesh.spline(pole, (y + 12.6f) / 27.2f);
                m.mat(f.metalMat).lathe(p[0], 0, new float[][]{{0.62f, y - 0.24f}, {0.86f, y - 0.14f}, {0.86f, y + 0.14f}, {0.62f, y + 0.24f}}, 24, f.metal);
            }
        }
        m.mat(f.metalMat).lathe(0.9f, 0, new float[][]{{0.02f, -14.4f}, {0.24f, -13.6f}, {0.56f, -12.9f}, {0.62f, -12.3f}, {0.46f, -12.1f}}, 22, f.metal);
        // Socket and heel.
        m.mat(f.metalMat).lathe(0.15f, 0, new float[][]{{0.7f, 12.4f}, {0.98f, 12.7f}, {0.98f, 15.6f}, {0.72f, 16.2f}, {0.2f, 17.4f}, {0.02f, 17.9f}}, 24, f.metal);
        m.mat(f.accentMat).lathe(0.15f, 0, new float[][]{{0.98f, 13.4f}, {1.12f, 13.55f}, {1.12f, 14.0f}, {0.98f, 14.15f}}, 24, f.accent);
        for (int s = -1; s <= 1; s += 2) {
            m.mat(Material.GEM.withEmissive(0.4f)).ellipsoid(0.15f, 14.9f, s * 0.9f, 0.42f, 0.42f, 0.26f, 20, f.accent);
        }
        Blade.Curve spine = curve(new float[]{0.6f, 16.0f}, new float[]{-3.0f, 17.6f}, new float[]{-6.9f, 17.7f}, new float[]{-10.6f, 15.9f}, new float[]{-13.6f, 12.4f}, new float[]{-15.2f, 7.6f});
        Blade.Curve edge = curve(new float[]{0.2f, 13.2f}, new float[]{-3.2f, 14.0f}, new float[]{-6.6f, 14.0f}, new float[]{-9.8f, 12.9f}, new float[]{-12.8f, 10.6f}, new float[]{-15.2f, 7.6f});
        new Blade(spine, edge, t -> 0.44f * (1 - 0.45f * t) * (1 - 0.7f * smooth(0.9f, 1f, t))).steps(64)
                .start(0f, 0.7f)
                .to(0.06f, 1.25f, f.metalMat, f.metal)
                .to(0.17f, 1.25f, f.metalMat, Colors.brighten(f.metal, 0.1f))
                .to(0.21f, 0.80f, f.metalMat, Colors.darken(f.metal, 0.3f))
                .to(0.52f, 0.80f, f.bladeMat, f.blade)
                .to(t -> 0.88f, t -> 0.22f, f.bladeMat, 3, lit(f.blade, 0.07f))
                .to(1f, 0f, f.edgeMat, f.edge).draw(m);
        // Back spike.
        m.mat(f.metalMat).tube(new float[][]{{0.6f, 14.6f, 0, 0.6f}, {2.2f, 15.0f, 0, 0.42f}, {4.0f, 14.2f, 0, 0.01f}}, 16, 14, f.metal);
    }

    // ------------------------------------------------------------------ newer knives

    /** Kukri: a heavy forward-swept blade, a horn grip with a flared butt. */
    public static void kukri(Mesh m, Finish f) {
        Shapes.body(m.mat(f.gripMat), new float[][]{Shapes.row(-7.5f, 0.35f, 0, 1.30f, 0.80f, 2.4f), Shapes.row(-6.6f, 0.15f, 0, 1.06f, 0.74f, 2.4f), Shapes.row(-5.0f, 0, 0, 0.80f, 0.68f, 2.4f), Shapes.row(-3.2f, 0, 0, 0.92f, 0.76f, 2.4f),
                Shapes.row(-1.5f, 0, 0, 0.82f, 0.68f, 2.4f), Shapes.row(-0.3f, 0, 0, 0.90f, 0.70f, 2.4f)}, 6, 30, f.grip);
        for (float y : new float[]{-3.5f, -3.1f}) {
            m.mat(f.accentMat).lathe(0, 0, new float[][]{{0.90f, y - 0.10f}, {1.0f, y}, {0.90f, y + 0.10f}}, 28, f.accent);
        }
        float[][] butt = Shapes.smooth(new float[][]{{-1.1f, -7.4f}, {-1.25f, -7.8f}, {0.3f, -8.25f}, {1.9f, -7.95f}, {1.85f, -7.4f}, {0.4f, -7.2f}}, 5);
        plate(m, f.metalMat, butt, -0.86f, 0.86f, 0.16f, f.metal);
        m.mat(f.metalMat).lathe(0, 0, new float[][]{{0.86f, -0.55f}, {1.08f, -0.35f}, {1.08f, 0.3f}, {0.8f, 0.5f}}, 28, f.metal);
        Blade.Curve spine = curve(new float[]{-0.72f, 0.2f}, new float[]{-1.35f, 3.6f}, new float[]{-1.30f, 6.6f}, new float[]{0.1f, 9.6f}, new float[]{2.4f, 12.6f}, new float[]{4.9f, 15.2f});
        Blade.Curve edge = curve(new float[]{0.72f, 0.2f}, new float[]{0.62f, 3.2f}, new float[]{1.35f, 5.9f}, new float[]{3.5f, 8.6f}, new float[]{5.5f, 11.9f}, new float[]{4.9f, 15.2f});
        new Blade(spine, edge, t -> 0.52f * (1 - 0.4f * t) * (1 - 0.75f * smooth(0.9f, 1f, t))).steps(56)
                .start(0f, 0.7f)
                .to(0.05f, 1f, f.bladeMat, lit(f.blade, 0.1f))
                .to(t -> 0.13f, t -> 1f, f.bladeMat, 1, f.blade)
                .to(t -> 0.18f, t -> 1 - 0.45f * window(0.06f, 0.60f, 0.03f, t), f.bladeMat, 1, lit(f.blade, -0.12f))
                .to(t -> 0.27f, t -> 1 - 0.45f * window(0.06f, 0.60f, 0.03f, t), f.bladeMat, 1, lit(f.blade, -0.18f))
                .to(t -> 0.32f, t -> 1f, f.bladeMat, 1, f.blade)
                .to(0.52f, 0.94f, f.bladeMat, f.blade)
                .to(t -> 0.90f, t -> 0.22f, f.bladeMat, 4, lit(f.blade, 0.07f))
                .to(1f, 0f, f.edgeMat, f.edge).draw(m);
        // Notch at the heel.
        float[] heel = new float[2];
        edge.at(0.075f, heel);
        m.mat(Material.MATTE).cylinderZ(heel[0] - 0.02f, heel[1], -0.42f, 0.42f, 0.26f, 18, 0xFF0A0B0E);
        for (int s = -1; s <= 1; s += 2) {
            m.mat(f.metalMat).torusZ(heel[0] - 0.02f, heel[1], s * 0.40f, 0.27f, 0.08f, 22, 8, f.metal);
        }
    }

    /** Kunai: a leaf-shaped point, a bound grip, a ring and two cloth tails. */
    public static void kunai(Mesh m, Finish f) {
        m.mat(f.metalMat).torusZ(0, -7.9f, 0, 1.38f, 0.34f, 44, 14, f.metal);
        m.mat(f.metalMat).lathe(0, 0, new float[][]{{0.52f, -6.75f}, {0.78f, -6.5f}, {0.78f, -6.0f}, {0.5f, -5.75f}}, 26, f.metal);
        Shapes.wrap(m.mat(new Material(0f, 0.16f, 0f, 0.3f, Grain.CLOTH, 0.5f)), -5.95f, -0.55f, 0.56f, 0.54f, 9, 0.14f, i -> i % 2 == 0 ? f.grip : Colors.brighten(f.grip, 0.06f));
        m.mat(f.metalMat).lathe(0, 0, new float[][]{{0.5f, -0.75f}, {0.82f, -0.45f}, {0.82f, 0.05f}, {0.42f, 0.55f}, {0.38f, 1.4f}}, 26, f.metal);
        doubleEdged(m, (t, o) -> {
            o[0] = 0;
            o[1] = 1.0f + t * 11.6f;
        }, (t, o) -> {
            o[0] = t < 0.26f ? 0.35f + 1.75f * smooth(0f, 0.27f, t) : 2.1f * (1 - (float) Math.pow((t - 0.26f) / 0.74f, 1.12));
            o[1] = 1.0f + t * 11.6f;
        }, 0.66f, 0.55f, 0f, 0f, 54, f);
        // Cloth tails tied behind the ring.
        for (int s = -1; s <= 1; s += 2) {
            int k = s;
            m.mat(new Material(0f, 0.12f, 0f, 0.4f, Grain.CLOTH, 0.5f)).surface(22, 4, (u, v) -> Colors.darken(f.accent, 0.22f * u + (v > 0.85f || v < 0.15f ? 0.1f : 0f)), (u, v, o) -> {
                float x = k * (0.25f + 1.5f * u + 0.35f * (float) Math.sin(u * 5 + k));
                float y = -8.9f - 5.2f * u - k * 0.45f * u;
                float w = 0.62f + 0.28f * u;
                float cut = u > 0.97f ? Math.abs(v - 0.5f) * 0.9f : 0f;
                o.set(x + (v - 0.5f) * w, y - cut, 0.35f * (float) Math.sin(u * 6.5f + v * 1.2f + k) * u + k * 0.12f);
            });
        }
        m.mat(new Material(0f, 0.12f, 0f, 0.4f, Grain.CLOTH, 0.5f)).ellipsoid(0, -9.1f, 0, 0.52f, 0.42f, 0.42f, 20, f.accent);
    }

    /** Tanto: a chisel-pointed blade, a full tang wrapped in cord and a lanyard. */
    public static void tanto(Mesh m, Finish f) {
        float[][] tang = Shapes.rounded(new float[][]{{-0.95f, 0.35f}, {-1.0f, -5.8f}, {-0.75f, -7.3f}, {0.75f, -7.3f}, {1.05f, -5.8f}, {0.92f, 0.35f}}, 0.4f, 5);
        plate(m, f.metalMat, tang, -0.26f, 0.26f, 0.07f, f.metal);
        Shapes.body(m.mat(new Material(0f, 0.3f, 0f, 0.1f, Grain.RAYSKIN, 0.7f)), new float[][]{Shapes.row(-5.7f, 0.02f, 0, 0.92f, 0.52f, 3f), Shapes.row(-3f, 0, 0, 0.88f, 0.56f, 3f), Shapes.row(-0.3f, 0, 0, 0.86f, 0.52f, 3f)}, 5, 28, Colors.darken(f.accent, 0.35f));
        Shapes.diamondWrap(m.mat(new Material(0f, 0.2f, 0f, 0.3f, Grain.CLOTH, 0.45f)), -5.7f, -0.25f, 0.90f, 0.54f, 7, 0.62f, 0.15f, f.grip);
        eyelet(m, 0, -6.55f, 0.30f, 0.27f, f);
        m.mat(new Material(0f, 0.2f, 0f, 0.3f, Grain.CLOTH, 0.4f)).tube(new float[][]{{0, -6.55f, -0.4f, 0.15f}, {0.05f, -7.5f, -0.35f, 0.15f}, {0.3f, -8.7f, 0, 0.15f}, {0.05f, -7.5f, 0.35f, 0.15f}, {0, -6.55f, 0.4f, 0.15f}}, 30, 9, f.accent);
        m.mat(f.metalMat).ellipsoid(0.26f, -8.9f, 0, 0.36f, 0.46f, 0.36f, 18, f.metal);
        m.mat(new Material(0f, 0.2f, 0f, 0.3f, Grain.CLOTH, 0.4f)).tube(new float[][]{{0.3f, -9.2f, 0, 0.17f}, {0.55f, -10.6f, 0.1f, 0.17f}, {0.3f, -11.8f, 0, 0.17f}}, 14, 9, f.accent);
        float[][] guard = Shapes.rounded(new float[][]{{-1.35f, 0.15f}, {1.75f, 0.15f}, {1.95f, 0.5f}, {1.55f, 0.95f}, {-1.15f, 0.95f}, {-1.5f, 0.6f}}, 0.22f, 4);
        plate(m, f.metalMat, guard, -0.55f, 0.55f, 0.13f, f.metal);
        Blade.Curve spine = lines(new float[]{-0.95f, 0.9f, 0f}, new float[]{-0.95f, 9.6f, 0.70f}, new float[]{-0.62f, 11.1f, 0.84f}, new float[]{0.05f, 13.5f, 1f});
        Blade.Curve edge = lines(new float[]{1.18f, 0.9f, 0f}, new float[]{1.32f, 11.0f, 0.84f}, new float[]{0.05f, 13.5f, 1f});
        for (float[] r : new float[][]{{0f, 0.70f}, {0.70f, 0.84f}, {0.84f, 1f}}) {
            flatGround(spine, edge, 0.40f, 0.46f, f).range(r[0], r[1]).steps(r[0] == 0 ? 24 : 6).draw(m);
        }
        for (int k = 0; k < 5; k++) {
            m.mat(f.metalMat).capsule(-0.95f, 1.5f + k * 0.36f, -0.3f, -0.95f, 1.5f + k * 0.36f, 0.3f, 0.12f, 8, f.metal);
        }
    }

    /** Blade of the switchblade, pivoting at the origin and pointing up when open. */
    public static void switchBlade(Mesh m, Finish f) {
        Blade.Curve spine = curve(new float[]{-0.55f, 0.1f}, new float[]{-0.60f, 2.4f}, new float[]{-0.58f, 4.8f}, new float[]{-0.42f, 6.8f}, new float[]{0.30f, 9.4f});
        Blade.Curve edge = curve(new float[]{0.58f, 0.1f}, new float[]{0.78f, 2.4f}, new float[]{0.84f, 4.8f}, new float[]{0.82f, 7.0f}, new float[]{0.30f, 9.4f});
        flatGround(spine, edge, 0.27f, 0.44f, f).steps(40).draw(m);
        plate(m, f.metalMat, Shapes.circle(0, 0, 0.72f, 0.72f, 28), -0.27f, 0.27f, 0.05f, f.metal);
        // Thumb stud.
        m.mat(f.metalMat).capsule(-0.12f, 1.25f, -0.5f, -0.12f, 1.25f, 0.5f, 0.17f, 12, f.accent);
    }

    /** Handle of the switchblade: bolsters, scales, button and clip. The pivot is the origin. */
    public static void switchHandle(Mesh m, Finish f) {
        float[][] frame = Shapes.smooth(new float[][]{{-0.95f, 0.7f}, {-1.05f, -1f}, {-0.95f, -4f}, {-1.05f, -7f}, {-0.6f, -8.9f}, {0.6f, -8.9f}, {1.05f, -7f}, {0.9f, -4.4f}, {1.15f, -1.6f}, {1.5f, -0.5f}, {1.05f, 0.7f}, {0, 0.95f}}, 5);
        for (int s = -1; s <= 1; s += 2) {
            plate(m, f.metalMat, frame, s * 0.34f, s * 0.50f, 0.05f, f.metal);
            float[][] scale = Shapes.smooth(new float[][]{{-0.92f, -1.6f}, {-0.86f, -4f}, {-0.98f, -7f}, {-0.55f, -8.72f}, {0.55f, -8.72f}, {0.98f, -7f}, {0.82f, -4.4f}, {1.0f, -1.9f}, {0, -1.45f}}, 5);
            Shapes.plate(m.mat(f.gripMat), scale, s * 0.5f, s * 0.84f, 0.16f, 3, 0.14f, f.grip, f.grip);
            float[][] bolster = Shapes.smooth(new float[][]{{-0.92f, 0.62f}, {-1.0f, -1.3f}, {0, -1.2f}, {1.05f, -1.6f}, {1.4f, -0.5f}, {1.0f, 0.62f}, {0, 0.86f}}, 5);
            Shapes.plate(m.mat(f.metalMat), bolster, s * 0.5f, s * 0.84f, 0.16f, 3, 0.10f, f.metal, f.metal);
        }
        plate(m, f.metalMat, Shapes.rounded(new float[][]{{-0.95f, -2f}, {-0.6f, -2f}, {-0.6f, -8.4f}, {0.5f, -8.4f}, {0.4f, -8.8f}, {-0.6f, -8.8f}, {-1.0f, -7f}}, 0.05f, 2), -0.35f, 0.35f, 0.03f, Colors.darken(f.metal, 0.3f));
        screw(m, 0, 0, 0.92f, 0.30f, f.accent, f.accentMat);
        screw(m, 0, -7.2f, 0.94f, 0.18f, f.metal, f.metalMat);
        Shapes.pin(m.mat(f.accentMat), 0.05f, -2.6f, 0.96f, 0.30f, f.accent);
        // Pocket clip on one side.
        m.mat(Material.CHROME).tube(new float[][]{{0, -8.0f, 0.95f, 0.14f}, {0, -7.0f, 1.25f, 0.16f}, {0, -5.4f, 1.18f, 0.16f}, {0, -4.4f, 1.05f, 0.13f}, {0, -4.0f, 1.25f, 0.10f}}, 26, 10, 0xFFD5DBE3);
    }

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

    /** Dragon Fang: a curved tooth set in scaled gold jaws, with an ember glow at its root. */
    public static void fang(Mesh m) {
        int bone = 0xFFF1E6CC, gold = 0xFFF2B548, scale = 0xFF1F7F73;
        Material scales = new Material(0.35f, 0.72f, 0f, 0.3f, Grain.SCALES, 0.42f);
        Shapes.body(m.mat(scales), new float[][]{Shapes.row(-7.2f, 0.3f, 0, 0.62f, 0.60f, 2f), Shapes.row(-5.2f, 0.05f, 0, 0.82f, 0.76f, 2f), Shapes.row(-2.8f, -0.08f, 0, 0.94f, 0.86f, 2f), Shapes.row(-0.4f, 0, 0, 0.86f, 0.80f, 2f)}, 8, 30, scale);
        // Tail curling round into the pommel.
        m.mat(scales).tube(new float[][]{{0.3f, -7.0f, 0, 0.62f}, {0.6f, -8.3f, 0, 0.52f}, {1.6f, -9.0f, 0, 0.42f}, {2.5f, -8.4f, 0, 0.30f}, {2.3f, -7.4f, 0, 0.18f}, {1.6f, -7.4f, 0, 0.03f}}, 40, 16, scale);
        for (int i = 0; i < 6; i++) {
            float y = -6.4f + i * 0.98f;
            m.mat(Material.GOLD).tube(new float[][]{{-0.62f, y, 0, 0.22f}, {-1.12f, y + 0.12f, 0, 0.13f}, {-1.5f, y + 0.5f, 0, 0.01f}}, 10, 10, gold);
        }
        // Jaws: upper and lower, teeth pointing at the fang.
        for (int s = -1; s <= 1; s += 2) {
            m.mat(scales).tube(new float[][]{{0, -0.6f, 0, 0.95f}, {s * 1.35f, 0.4f, 0, 0.86f}, {s * 2.05f, 1.9f, 0, 0.62f}, {s * 1.75f, 3.5f, 0, 0.38f}}, 28, 18, scale);
            m.mat(Material.GOLD).tube(new float[][]{{s * 0.7f, 0.5f, 0, 0.30f}, {s * 1.35f, 1.6f, 0, 0.26f}, {s * 1.35f, 3.4f, 0, 0.16f}}, 20, 12, gold);
            for (int z = -1; z <= 1; z += 2) {
                m.mat(new Material(0f, 0.7f, 0f, 0.3f)).tube(new float[][]{{s * 1.75f, 3.1f, z * 0.22f, 0.22f}, {s * 1.35f, 4.1f, z * 0.26f, 0.13f}, {s * 1.35f, 4.9f, z * 0.24f, 0.01f}}, 10, 10, bone);
                m.mat(new Material(0.1f, 1f, 0.75f, 0.4f)).ellipsoid(s * 1.35f, 0.75f, z * 0.74f, 0.30f, 0.24f, 0.18f, 16, 0xFFFFB02E);
            }
        }
        // The fang, ivory at the point and burning at the root.
        Material ivory = new Material(0.05f, 0.78f, 0f, 0.35f, Grain.BRUSHED, 1.4f);
        m.mat(ivory).surface(30, 60, (u, v) -> v < 0.22f ? Colors.lerp(0xFFB4642C, 0xFFE4C79A, v / 0.22f) : Colors.lerp(0xFFE4C79A, 0xFFFFFAEE, (v - 0.22f) / 0.78f), (u, v, o) -> {
            float t = Math.max(0f, Math.min(1f, v));
            double a = u * Math.PI * 2;
            float r = 1.42f * (float) Math.pow(1 - t, 0.62) + 0.002f;
            float cx = -0.15f - 1.1f * (float) Math.sin(t * 2.4f) + 3.6f * t * t;
            float x = (float) Math.cos(a);
            // Flattened, with a keel on the cutting side.
            float keel = x > 0 ? 1 + 0.35f * x * x : 1f;
            o.set(cx + x * r * keel, -0.1f + 18.3f * t - 2.2f * t * t, (float) Math.sin(a) * r * 0.55f * (x > 0 ? 1 - 0.55f * x * x : 1f));
        });
        halo(m, new float[][]{{0, 0.4f, 0, 1.6f}, {-0.4f, 3f, 0, 1.7f}, {-0.9f, 6.5f, 0, 0.5f}}, 14, 0x3AFF8A28);
    }
}
