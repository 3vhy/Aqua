package dev.aqua.client.cosmetic.model;

import dev.aqua.client.cosmetic.Mesh;

import java.util.ArrayList;
import java.util.List;

/** Building blocks for detailed models: rounded plates, smooth grips, blades with real bevels. */
public final class Shapes {
    private Shapes() {}

    // ------------------------------------------------------------------ outlines

    /** A smooth closed curve through the points, {@code per} steps between two of them. */
    public static float[][] smooth(float[][] p, int per) {
        int n = p.length;
        float[][] out = new float[n * per][];
        for (int i = 0; i < n; i++) {
            float[] a = p[(i + n - 1) % n], b = p[i], c = p[(i + 1) % n], d = p[(i + 2) % n];
            for (int k = 0; k < per; k++) {
                float u = k / (float) per;
                out[i * per + k] = new float[]{cr(a[0], b[0], c[0], d[0], u), cr(a[1], b[1], c[1], d[1], u)};
            }
        }
        return out;
    }

    private static float cr(float a, float b, float c, float d, float u) {
        return 0.5f * (2 * b + (c - a) * u + (2 * a - 5 * b + 4 * c - d) * u * u + (3 * b - a - 3 * c + d) * u * u * u);
    }

    /** The outline with its corners cut into arcs of about radius r (give a third number per point to override r). */
    public static float[][] rounded(float[][] p, float r, int steps) {
        List<float[]> out = new ArrayList<>();
        int n = p.length;
        for (int i = 0; i < n; i++) {
            float[] a = p[(i + n - 1) % n], b = p[i], c = p[(i + 1) % n];
            float rr = b.length > 2 ? b[2] : r;
            float ux = a[0] - b[0], uy = a[1] - b[1], vx = c[0] - b[0], vy = c[1] - b[1];
            float ul = len(ux, uy), vl = len(vx, vy);
            if (rr <= 0.001f || ul < 1e-4f || vl < 1e-4f) {
                out.add(new float[]{b[0], b[1]});
                continue;
            }
            float k = Math.min(rr, Math.min(ul, vl) * 0.48f);
            for (int s = 0; s <= steps; s++) {
                float t = s / (float) steps, q = 1 - t;
                float x = q * q * (b[0] + ux / ul * k) + 2 * q * t * b[0] + t * t * (b[0] + vx / vl * k);
                float y = q * q * (b[1] + uy / ul * k) + 2 * q * t * b[1] + t * t * (b[1] + vy / vl * k);
                out.add(new float[]{x, y});
            }
        }
        return out.toArray(new float[0][]);
    }

    public static float[][] circle(float cx, float cy, float rx, float ry, int n) {
        float[][] p = new float[n][];
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            p[i] = new float[]{cx + (float) Math.cos(a) * rx, cy + (float) Math.sin(a) * ry};
        }
        return p;
    }

    /** Mirrors an open outline (from the axis out and back to the axis) across x = 0 into a closed one. */
    public static float[][] mirrored(float[][] half) {
        List<float[]> out = new ArrayList<>(List.of(half));
        for (int i = half.length - 1; i >= 0; i--) {
            if (Math.abs(half[i][0]) > 1e-4f) {
                float[] q = half[i].clone();
                q[0] = -q[0];
                out.add(q);
            }
        }
        return out.toArray(new float[0][]);
    }

    private static float len(float x, float y) {
        return (float) Math.sqrt(x * x + y * y);
    }

    // ------------------------------------------------------------------ plates

    /**
     * An outline in the XY plane made solid between z0 and z1 with rounded rims of radius r. Curved parts
     * of the outline are shaded smoothly, corners sharper than about 40 degrees stay crisp.
     */
    public static void plate(Mesh m, float[][] outline, float z0, float z1, float r, int steps, int face, int side) {
        plate(m, outline, z0, z1, r, steps, 0f, face, side);
    }

    /** {@link #plate} whose faces swell by {@code dome} towards the middle, like carved grip scales. */
    public static void plate(Mesh m, float[][] outline, float z0, float z1, float r, int steps, float dome, int face, int side) {
        int n = outline.length;
        float area = 0;
        for (int i = 0; i < n; i++) {
            float[] a = outline[i], b = outline[(i + 1) % n];
            area += a[0] * b[1] - b[0] * a[1];
        }
        float dir = area > 0 ? 1 : -1;
        // Outward normal of each edge, then of each corner (one per side of it).
        float[][] en = new float[n][];
        for (int i = 0; i < n; i++) {
            float[] a = outline[i], b = outline[(i + 1) % n];
            float dx = b[0] - a[0], dy = b[1] - a[1], l = Math.max(1e-6f, len(dx, dy));
            en[i] = new float[]{dy / l * dir, -dx / l * dir};
        }
        float[][] miter = new float[n][], in = new float[n][], outN = new float[n][];
        for (int i = 0; i < n; i++) {
            float[] p = en[(i + n - 1) % n], q = en[i];
            float mx = p[0] + q[0], my = p[1] + q[1], l = Math.max(1e-5f, len(mx, my));
            mx /= l;
            my /= l;
            float cos = Math.max(0.45f, mx * q[0] + my * q[1]);
            miter[i] = new float[]{mx / cos, my / cos};
            boolean crisp = p[0] * q[0] + p[1] * q[1] < 0.77f;
            in[i] = crisp ? p : new float[]{mx, my};
            outN[i] = crisp ? q : new float[]{mx, my};
        }
        float half = Math.abs(z1 - z0) / 2f, mid = (z0 + z1) / 2f;
        float rz = Math.min(r, half);
        steps = Math.max(1, steps);
        for (int side2 = -1; side2 <= 1; side2 += 2) {
            for (int k = 0; k < steps; k++) {
                double a0 = Math.PI / 2 * k / steps, a1 = Math.PI / 2 * (k + 1) / steps;
                rim(m, outline, miter, in, outN, mid, half, side2, r, rz, a0, a1, side, face, k / (float) steps, (k + 1f) / steps);
            }
            float[][] cap = new float[n][];
            for (int i = 0; i < n; i++) {
                cap[i] = new float[]{outline[i][0] - miter[i][0] * r, outline[i][1] - miter[i][1] * r};
            }
            float z = mid + side2 * half;
            if (dome <= 0f) {
                cap(m, cap, z, side2, face);
            } else {
                dome(m, cap, z, side2, dome, face);
            }
        }
        if (half - rz > 1e-4f) {
            float a = mid - (half - rz), b = mid + (half - rz);
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                float[] p = outline[i], q = outline[j], np = outN[i], nq = in[j];
                m.smoothQuad(new float[]{p[0], p[1], a, np[0], np[1], 0}, new float[]{q[0], q[1], a, nq[0], nq[1], 0},
                        new float[]{q[0], q[1], b, nq[0], nq[1], 0}, new float[]{p[0], p[1], b, np[0], np[1], 0}, side);
            }
        }
    }

    private static void rim(Mesh m, float[][] o, float[][] miter, float[][] in, float[][] outN, float mid, float half, int s, float r, float rz,
                            double a0, double a1, int side, int face, float t0, float t1) {
        int n = o.length;
        float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
        float d0 = r * (1 - c0), d1 = r * (1 - c1);
        float za = mid + s * (half - rz + rz * s0), zb = mid + s * (half - rz + rz * s1);
        int col = t0 + t1 > 1f ? face : side;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float[] p = o[i], q = o[j], np = outN[i], nq = in[j];
            m.smoothQuad(new float[]{p[0] - miter[i][0] * d0, p[1] - miter[i][1] * d0, za, np[0] * c0, np[1] * c0, s * s0},
                    new float[]{q[0] - miter[j][0] * d0, q[1] - miter[j][1] * d0, za, nq[0] * c0, nq[1] * c0, s * s0},
                    new float[]{q[0] - miter[j][0] * d1, q[1] - miter[j][1] * d1, zb, nq[0] * c1, nq[1] * c1, s * s1},
                    new float[]{p[0] - miter[i][0] * d1, p[1] - miter[i][1] * d1, zb, np[0] * c1, np[1] * c1, s * s1}, col);
        }
    }

    private static void cap(Mesh m, float[][] p, float z, int s, int color) {
        for (int[] t : Mesh.triangulate(p)) {
            float[] a = v(p[t[0]], z, s), b = v(p[t[1]], z, s), c = v(p[t[2]], z, s);
            m.smoothQuad(a, b, c, c, color);
        }
    }

    private static float[] v(float[] p, float z, int s) {
        return new float[]{p[0], p[1], z, 0, 0, s};
    }

    /** Cap that swells towards the centre line of the outline: rings shrinking towards the middle of each point's opposite. */
    private static void dome(Mesh m, float[][] p, float z, int s, float dome, int color) {
        // Works for outlines whose points can be paired left/right along their length (grips, scales):
        // each point moves towards the middle of the outline at its own height.
        int n = p.length, rings = 5;
        float[] midX = new float[n];
        for (int i = 0; i < n; i++) {
            float lo = 1e9f, hi = -1e9f;
            for (int j = 0; j < n; j++) {
                float[] a = p[j], b = p[(j + 1) % n];
                float y0 = Math.min(a[1], b[1]), y1 = Math.max(a[1], b[1]);
                if (p[i][1] >= y0 - 1e-5f && p[i][1] <= y1 + 1e-5f) {
                    float t = Math.abs(b[1] - a[1]) < 1e-6f ? 0 : (p[i][1] - a[1]) / (b[1] - a[1]);
                    float x = a[0] + (b[0] - a[0]) * t;
                    lo = Math.min(lo, x);
                    hi = Math.max(hi, x);
                }
            }
            midX[i] = (lo + hi) / 2f;
        }
        for (int k = 0; k < rings; k++) {
            float t0 = k / (float) rings, t1 = (k + 1f) / rings;
            for (int i = 0; i < n; i++) {
                int j = (i + 1) % n;
                m.smoothQuad(dv(p[i], midX[i], t0, z, s, dome), dv(p[j], midX[j], t0, z, s, dome), dv(p[j], midX[j], t1, z, s, dome), dv(p[i], midX[i], t1, z, s, dome), color);
            }
        }
    }

    private static float[] dv(float[] p, float mx, float t, float z, int s, float dome) {
        float x = p[0] + (mx - p[0]) * t;
        float w = p[0] - mx, h = dome * (1 - (1 - t) * (1 - t));
        // Slope of the dome across x.
        float slope = Math.abs(w) < 1e-3f ? 0 : 2 * dome * (1 - t) / w;
        float l = (float) Math.sqrt(1 + slope * slope);
        return new float[]{x, p[1], z + s * h, slope / l, 0, s / l};
    }

    /** A flat ring between two outlines with the same number of points, rounded a little on its rims. */
    public static void ringPlate(Mesh m, float[][] outer, float[][] inner, float z0, float z1, int face, int side) {
        int n = outer.length;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float[] a = outer[i], b = outer[j], c = inner[j], d = inner[i];
            m.smoothQuad(v(a, z0, -1), v(b, z0, -1), v(c, z0, -1), v(d, z0, -1), face);
            m.smoothQuad(v(a, z1, 1), v(b, z1, 1), v(c, z1, 1), v(d, z1, 1), face);
            wall(m, outer, i, j, z0, z1, side);
            wall(m, inner, i, j, z0, z1, side);
        }
    }

    private static void wall(Mesh m, float[][] o, int i, int j, float z0, float z1, int c) {
        int n = o.length;
        float[] a = o[i], b = o[j], p = o[(i + n - 1) % n], q = o[(j + 1) % n];
        float[] na = normal(p, b), nb = normal(a, q);
        m.smoothQuad(new float[]{a[0], a[1], z0, na[0], na[1], 0}, new float[]{b[0], b[1], z0, nb[0], nb[1], 0},
                new float[]{b[0], b[1], z1, nb[0], nb[1], 0}, new float[]{a[0], a[1], z1, na[0], na[1], 0}, c);
    }

    private static float[] normal(float[] a, float[] b) {
        float dx = b[0] - a[0], dy = b[1] - a[1], l = Math.max(1e-6f, len(dx, dy));
        return new float[]{dy / l, -dx / l};
    }

    // ------------------------------------------------------------------ lofted bodies

    /** One cross section of {@link #body}: height y, centre (cx, cz), half sizes and squareness (2 = ellipse, 4 = soft box). */
    public static float[] row(float y, float cx, float cz, float rx, float rz, float power) {
        return new float[]{y, cx, cz, rx, rz, power};
    }

    public static float[] row(float y, float rx, float rz) {
        return new float[]{y, 0, 0, rx, rz, 2f};
    }

    public static float[] row(float y, float cz, float rx, float rz) {
        return new float[]{y, 0, cz, rx, rz, 2f};
    }

    /**
     * A smooth closed body through cross sections stacked along Y, with rounded ends. {@code per} is the
     * number of steps between two rows, {@code around} the number of points of a section. The paint gets
     * u around the body (0 = +x, 0.25 = +z, 0.75 = the front) and v along it.
     */
    public static void body(Mesh m, float[][] rows, int per, int around, Mesh.Paint paint) {
        m.surface(around, per * (rows.length - 1), paint, (u, v, o) -> section(rows, u, v, o));
    }

    public static void body(Mesh m, float[][] rows, int per, int around, int color) {
        body(m, rows, per, around, (u, v) -> color);
    }

    /** The point of a {@link #body} at u, v, for placing details on its skin. */
    public static void section(float[][] rows, float u, float v, org.joml.Vector3f o) {
        float[] r = Mesh.spline(rows, Math.max(0f, Math.min(1f, v)));
        double a = u * Math.PI * 2;
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        float e = 2f / Math.max(1f, r[5]);
        float x = Math.signum(c) * (float) Math.pow(Math.abs(c), e), z = Math.signum(s) * (float) Math.pow(Math.abs(s), e);
        o.set(r[1] + x * Math.max(0f, r[3]), r[0], r[2] + z * Math.max(0f, r[4]));
    }

    /** Rows of an egg between y0 and y1; {@code fat} moves the widest point (0 = top, 1 = bottom). */
    public static float[][] egg(float y0, float y1, float rx, float rz, float fat, float cz) {
        int n = 11;
        float[][] rows = new float[n][];
        for (int i = 0; i < n; i++) {
            double a = Math.PI * i / (n - 1);
            float t = (float) (0.5 - 0.5 * Math.cos(a));
            float w = (float) Math.sin(a);
            // Skew the widest point.
            float k = (float) Math.pow(t, Math.log(0.5) / Math.log(Math.max(0.05, Math.min(0.95, fat))));
            float ww = (float) Math.sqrt(Math.max(0, 1 - (2 * k - 1) * (2 * k - 1)));
            rows[i] = row(y0 + (y1 - y0) * t, 0, cz, rx * (0.35f * w + 0.65f * ww), rz * (0.35f * w + 0.65f * ww), 2f);
        }
        rows[0][3] = rows[0][4] = rows[n - 1][3] = rows[n - 1][4] = 0f;
        return rows;
    }

    /** A disc-like rivet or pin across Z with a domed head on both sides. */
    public static void pin(Mesh m, float x, float y, float half, float r, int color) {
        for (int s = -1; s <= 1; s += 2) {
            Mesh k = m.transformed(q -> q.translate(x, y, 0).rotateX((float) Math.PI / 2));
            float h = half * s;
            k.lathe(0, 0, new float[][]{{r, 0}, {r, h}, {r, h}, {r * 0.86f, h + s * r * 0.18f}, {r * 0.5f, h + s * r * 0.34f}, {0, h + s * r * 0.4f}}, 16, color);
        }
    }

    /** A cord wound around a grip between y0 and y1 (elliptic cross section rx, rz). */
    public static void coil(Mesh m, float y0, float y1, float rx, float rz, float thick, float turns, int color) {
        int n = Math.max(12, Math.round(turns * 14));
        float[][] p = new float[n + 1][];
        for (int i = 0; i <= n; i++) {
            float t = i / (float) n;
            double a = t * turns * Math.PI * 2;
            p[i] = new float[]{(float) Math.cos(a) * rx, y0 + (y1 - y0) * t, (float) Math.sin(a) * rz, thick};
        }
        m.tube(p, n, 7, color);
    }

    /** Rings wound tightly around a grip, touching each other. */
    public static void wrap(Mesh m, float y0, float y1, float rx, float rz, int rings, float bulge, java.util.function.IntUnaryOperator color) {
        float h = (y1 - y0) / rings;
        for (int i = 0; i < rings; i++) {
            float a = y0 + i * h;
            int c = color.applyAsInt(i);
            m.surface(20, 5, c, (u, v, o) -> {
                double an = u * Math.PI * 2;
                float k = bulge * (float) Math.sin(Math.PI * Math.max(0, Math.min(1, v)));
                // A slight slant, so it reads as winding rather than stacked rings.
                float slant = (float) Math.cos(an) * h * 0.35f;
                o.set((rx + k) * (float) Math.cos(an), a + v * h + slant, (rz + k) * (float) Math.sin(an));
            });
        }
    }

    /** A diamond-wrapped grip: two crossing ribbons over a base, as on Japanese swords. */
    public static void diamondWrap(Mesh m, float y0, float y1, float rx, float rz, int crossings, float width, float lift, int ribbon) {
        for (int s = -1; s <= 1; s += 2) {
            int dir = s;
            float turns = crossings / 2f;
            m.surface(Math.round(turns * 28), 4, ribbon, (u, v, o) -> {
                double a = dir * u * turns * Math.PI * 2;
                float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
                // Over and under: lift where this ribbon is on top (alternates at every crossing).
                float over = lift * (0.75f + 0.35f * dir * (float) Math.cos(u * turns * Math.PI * 4));
                float edge = 1 - (2 * v - 1) * (2 * v - 1);
                float k = over * (0.45f + 0.55f * edge);
                o.set(ca * (rx + k), y0 + (y1 - y0) * u + (v - 0.5f) * width, sa * (rz + k));
            });
        }
    }
}
