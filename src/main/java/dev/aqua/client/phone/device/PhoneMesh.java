package dev.aqua.client.phone.device;

import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;

/** Shapes the phone is made of. Millimetres, y down, the screen looks along -z. */
final class PhoneMesh {
    private PhoneMesh() {}

    /** A rounded rectangle whose corners (top left, top right, bottom right, bottom left) have their own radius. */
    record Outline(float x0, float y0, float x1, float y1, float tl, float tr, float br, float bl) {
        static Outline centred(float w, float h, float r) {
            return new Outline(-w / 2, -h / 2, w / 2, h / 2, r, r, r, r);
        }

        Outline inset(float d) {
            return new Outline(x0 + d, y0 + d, x1 - d, y1 - d, shrink(tl, d), shrink(tr, d), shrink(br, d), shrink(bl, d));
        }

        private static float shrink(float r, float d) {
            return Math.max(0.05f, r - d);
        }

        /** Point k + f of 4 * (seg + 1): corner arcs joined by straight edges. */
        void at(int seg, float k, float[] out) {
            int n = seg + 1;
            int total = 4 * n;
            float t = ((k % total) + total) % total;
            int q = Math.min(3, (int) (t / n));
            float i = t - q * n;
            float r = q == 0 ? tr : q == 1 ? br : q == 2 ? bl : tl;
            float cx = q == 0 || q == 1 ? x1 - r : x0 + r;
            float cy = q == 1 || q == 2 ? y1 - r : y0 + r;
            if (i <= seg) {
                double a = -Math.PI / 2 + Math.PI / 2 * (q + i / seg);
                out[0] = cx + (float) Math.cos(a) * r;
                out[1] = cy + (float) Math.sin(a) * r;
                return;
            }
            float f = i - seg;
            float[] a = new float[2], b = new float[2];
            at(seg, q * n + seg, a);
            at(seg, (q + 1) * n, b);
            out[0] = a[0] + (b[0] - a[0]) * f;
            out[1] = a[1] + (b[1] - a[1]) * f;
        }

        float[][] points(int seg) {
            float[][] p = new float[4 * (seg + 1)][2];
            for (int i = 0; i < p.length; i++) {
                at(seg, i, p[i]);
            }
            return p;
        }
    }

    static final int SEG = 12;

    /** A band around the outline; {@code profile} holds {inset, z} points from front to back. */
    static void shell(Mesh m, Outline o, float[][] profile, int seg, int color) {
        int n = 4 * (seg + 1);
        float[] p = new float[2];
        m.surface(n, profile.length - 1, color, (u, v, out) -> {
            float vi = Math.max(0, Math.min(profile.length - 1, v * (profile.length - 1)));
            int i = Math.min(profile.length - 2, (int) vi);
            float f = vi - i;
            float inset = profile[i][0] + (profile[i + 1][0] - profile[i][0]) * f;
            float z = profile[i][1] + (profile[i + 1][1] - profile[i][1]) * f;
            o.inset(inset).at(seg, u * n, p);
            out.set(p[0], p[1], z);
        });
    }

    /** The rounded side of a slab between two z values: soft edges of radius e, flat in between. */
    static float[][] sideProfile(float z0, float z1, float e, int steps) {
        float[][] p = new float[2 * (steps + 1)][];
        for (int i = 0; i <= steps; i++) {
            double a = Math.PI / 2 * i / steps;
            float inset = e * (1 - (float) Math.sin(a)), dz = e * (1 - (float) Math.cos(a));
            p[i] = new float[]{inset, z0 + dz};
            p[2 * steps + 1 - i] = new float[]{inset, z1 - dz};
        }
        return p;
    }

    /** Flat filled outline facing along z. */
    static void face(Mesh m, Outline o, float z, int seg, int color) {
        float[][] p = o.points(seg);
        float cx = (o.x0 + o.x1) / 2, cy = (o.y0 + o.y1) / 2;
        for (int i = 0; i < p.length; i++) {
            float[] a = p[i], b = p[(i + 1) % p.length];
            m.tri(cx, cy, z, a[0], a[1], z, b[0], b[1], z, color, 0.95f);
        }
    }

    /** A solid slab with soft edges; {@code front} and {@code back} colour the flat faces (0 = none). */
    static void slab(Mesh m, Outline o, float z0, float z1, float edge, int seg, int side, int front, int back) {
        shell(m, o, sideProfile(z0, z1, edge, 5), seg, side);
        if (front != 0) {
            face(m, o.inset(edge), z0, seg, front);
        }
        if (back != 0) {
            face(m, o.inset(edge), z1, seg, back);
        }
    }

    /** A turned part along the z axis: {radius, z} points. */
    static void turned(Mesh m, float cx, float cy, float[][] profile, int seg, int color) {
        m.surface(seg, profile.length - 1, color, (u, v, out) -> {
            float vi = Math.max(0, Math.min(profile.length - 1, v * (profile.length - 1)));
            int i = Math.min(profile.length - 2, (int) vi);
            float f = vi - i;
            float r = profile[i][0] + (profile[i + 1][0] - profile[i][0]) * f;
            float z = profile[i][1] + (profile[i + 1][1] - profile[i][1]) * f;
            double a = u * Math.PI * 2;
            out.set(cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, z);
        });
    }

    static void disc(Mesh m, float cx, float cy, float z, float r, int seg, int color) {
        for (int i = 0; i < seg; i++) {
            double a = Math.PI * 2 * i / seg, b = Math.PI * 2 * (i + 1) / seg;
            m.tri(cx, cy, z, cx + (float) Math.cos(a) * r, cy + (float) Math.sin(a) * r, z, cx + (float) Math.cos(b) * r, cy + (float) Math.sin(b) * r, z,
                    color, 1f);
        }
    }

    /** A camera: metal ring, stepped black barrel, coated front element. The lens looks along +z. */
    static void lens(Mesh m, float cx, float cy, float z, float r, int metal) {
        m.mat(Material.CHROME.withGloss(0.9f));
        turned(m, cx, cy, new float[][]{{r, z}, {r, z + 0.7f}, {r - 0.15f, z + 1.0f}, {r - 0.55f, z + 1.1f}, {r - 0.95f, z + 0.95f}}, 40, Colors.brighten(metal, 0.15f));
        m.mat(Material.LACQUER);
        turned(m, cx, cy, new float[][]{{r - 0.95f, z + 0.95f}, {r - 1.6f, z + 0.92f}}, 40, 0xFF0B0C10);
        turned(m, cx, cy, new float[][]{{r - 1.6f, z + 0.92f}, {r * 0.62f, z + 0.35f}}, 40, 0xFF050507);
        m.mat(Material.STEEL);
        turned(m, cx, cy, new float[][]{{r * 0.62f, z + 0.35f}, {r * 0.56f, z + 0.42f}, {r * 0.52f, z + 0.34f}}, 36, 0xFF2A2C33);
        m.mat(Material.LACQUER);
        disc(m, cx, cy, z + 0.3f, r * 0.53f, 32, 0xFF07080D);
        // Coated glass: a dome that goes from deep violet to teal.
        m.mat(new Material(0.55f, 1f, 0.05f, 0.5f));
        m.surface(28, 6, (u, v) -> Colors.lerp(0xFF2A1E66, u < 0.5f ? 0xFF123E63 : 0xFF3A1B52, v), (u, v, o) -> {
            double a = u * Math.PI * 2, b = v * Math.PI / 2;
            float k = r * 0.42f * (float) Math.sin(b);
            o.set(cx + k * (float) Math.cos(a), cy + k * (float) Math.sin(a), z + 0.32f + 0.55f * (float) Math.cos(b));
        });
        m.mat(Material.GLOW);
        disc(m, cx - r * 0.16f, cy - r * 0.18f, z + 0.9f, r * 0.06f, 10, 0xFFBFD6FF);
    }

    static void flash(Mesh m, float cx, float cy, float z, float r) {
        m.mat(Material.STEEL);
        turned(m, cx, cy, new float[][]{{r, z}, {r, z + 0.2f}, {r * 0.86f, z + 0.25f}}, 28, 0xFFB9BDC5);
        m.mat(Material.GEM.withEmissive(0.35f));
        disc(m, cx, cy, z + 0.22f, r * 0.86f, 28, 0xFFFFF3D2);
        m.mat(Material.EMBER);
        disc(m, cx, cy, z + 0.26f, r * 0.45f, 20, 0xFFFFD98A);
    }

    /** Aqua's drop, lying on the back. */
    static void drop(Mesh m, float cx, float cy, float z, float s, int color) {
        int n = 36;
        float[][] p = new float[n][];
        for (int i = 0; i < n; i++) {
            double a = Math.PI * 2 * i / n;
            double x = Math.sin(a) * Math.pow(Math.sin(a / 2), 1.35);
            p[i] = new float[]{cx + (float) x * s * 0.66f, cy - (float) Math.cos(a) * s};
        }
        for (int i = 0; i < n; i++) {
            float[] a = p[i], b = p[(i + 1) % n];
            m.tri(cx, cy + s * 0.3f, z, a[0], a[1], z, b[0], b[1], z, color, 1f);
        }
    }
}
