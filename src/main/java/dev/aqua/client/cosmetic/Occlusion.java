package dev.aqua.client.cosmetic;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Baked ambient occlusion: how much of the sky each vertex of a still model sees past the rest of the
 * model. It darkens creases and joints, which is what makes separate shapes read as one solid object.
 * Worked out once per model on a background thread.
 */
public final class Occlusion {
    private static final int RAYS = 20;
    private static final float[][] DIRS = directions();

    private final float[] tri; // 9 floats per triangle: corner, edge 1, edge 2
    private final int[] order;
    private float[] box = new float[6 * 64]; // node bounds
    private int[] node = new int[2 * 64]; // first child or first triangle, triangle count (0 = inner)
    private int nodes;

    private static float[][] directions() {
        float[][] d = new float[RAYS][];
        for (int i = 0; i < RAYS; i++) {
            // Cosine-weighted spiral over the half sphere around +z.
            double r = Math.sqrt((i + 0.5) / RAYS), a = i * 2.399963;
            d[i] = new float[]{(float) (r * Math.cos(a)), (float) (r * Math.sin(a)), (float) Math.sqrt(1 - r * r)};
        }
        return d;
    }

    /** Results by shape: another finish on the same model has the same shade. */
    private static final Map<Long, float[]> KNOWN = java.util.Collections.synchronizedMap(new java.util.LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, float[]> e) {
            return size() > 64;
        }
    });

    /** Light per vertex, 0 (buried) to 1 (open). */
    public static float[] bake(BakedMesh mesh) {
        long k = 1125899906842597L * mesh.quads();
        for (float f : mesh.data()) {
            k = k * 1_000_003L + Float.floatToIntBits(f);
        }
        for (int q = 0; q < mesh.quads(); q++) {
            k = k * 31 + (casts(mesh, q) ? 1 : 0);
        }
        float[] known = KNOWN.get(k);
        if (known == null) {
            known = work(mesh);
            KNOWN.put(k, known);
        }
        return known;
    }

    private static float[] work(BakedMesh mesh) {
        int n = mesh.quads() * 4;
        float[] out = new float[n];
        Arrays.fill(out, 1f);
        float[] d = mesh.data();
        float[] lo = {1e9f, 1e9f, 1e9f}, hi = {-1e9f, -1e9f, -1e9f};
        int solid = 0;
        for (int q = 0; q < n / 4; q++) {
            if (casts(mesh, q)) {
                solid++;
                for (int v = q * 4; v < q * 4 + 4; v++) {
                    for (int k = 0; k < 3; k++) {
                        lo[k] = Math.min(lo[k], d[v * 6 + k]);
                        hi[k] = Math.max(hi[k], d[v * 6 + k]);
                    }
                }
            }
        }
        if (solid == 0) {
            return out;
        }
        float dx = hi[0] - lo[0], dy = hi[1] - lo[1], dz = hi[2] - lo[2];
        float mid = Math.max(Math.min(dx, dy), Math.min(Math.max(dx, dy), dz)); // the middle extent
        float reach = Math.max(1.2f, Math.min(5f, mid * 0.55f));
        Occlusion tree = new Occlusion(mesh, solid);
        Map<Long, Float> seen = new HashMap<>(n / 2);
        for (int v = 0; v < n; v++) {
            if (!casts(mesh, v / 4)) {
                continue;
            }
            int i = v * 6;
            long key = key(d, i);
            Float known = seen.get(key);
            if (known == null) {
                known = tree.open(d[i], d[i + 1], d[i + 2], d[i + 3], d[i + 4], d[i + 5], reach);
                seen.put(key, known);
            }
            out[v] = known;
        }
        return out;
    }

    private static boolean casts(BakedMesh m, int quad) {
        return (m.colors()[quad * 4] >>> 24) == 255 && m.materials()[quad * 4].pattern() != Grain.HALO;
    }

    private static long key(float[] d, int i) {
        long k = 17;
        for (int j = 0; j < 6; j++) {
            k = k * 1_000_003L + Math.round(d[i + j] * (j < 3 ? 400f : 12f));
        }
        return k;
    }

    private Occlusion(BakedMesh mesh, int solidQuads) {
        tri = new float[solidQuads * 18];
        float[] d = mesh.data();
        int t = 0;
        for (int q = 0; q < mesh.quads(); q++) {
            if (!casts(mesh, q)) {
                continue;
            }
            int a = q * 24;
            t = put(d, a, a + 6, a + 12, t);
            t = put(d, a, a + 12, a + 18, t);
        }
        order = new int[t / 9];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
        }
        if (order.length > 0) {
            newNode();
            build(0, 0, order.length, 0);
        }
    }

    private int put(float[] d, int a, int b, int c, int t) {
        float ux = d[b] - d[a], uy = d[b + 1] - d[a + 1], uz = d[b + 2] - d[a + 2];
        float vx = d[c] - d[a], vy = d[c + 1] - d[a + 1], vz = d[c + 2] - d[a + 2];
        float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
        if (nx * nx + ny * ny + nz * nz < 1e-12f) {
            return t;
        }
        System.arraycopy(new float[]{d[a], d[a + 1], d[a + 2], ux, uy, uz, vx, vy, vz}, 0, tri, t, 9);
        return t + 9;
    }

    private int newNode() {
        if (nodes * 6 + 6 > box.length) {
            box = Arrays.copyOf(box, box.length * 2);
            node = Arrays.copyOf(node, node.length * 2);
        }
        return nodes++;
    }

    private float centre(int t, int axis) {
        int i = t * 9 + axis;
        return tri[i] + (tri[i + 3] + tri[i + 6]) / 3f;
    }

    private void build(int at, int from, int to, int depth) {
        float[] b = {1e9f, 1e9f, 1e9f, -1e9f, -1e9f, -1e9f};
        for (int i = from; i < to; i++) {
            int t = order[i] * 9;
            for (int k = 0; k < 3; k++) {
                float p = tri[t + k], q = p + tri[t + 3 + k], r = p + tri[t + 6 + k];
                b[k] = Math.min(b[k], Math.min(p, Math.min(q, r)));
                b[k + 3] = Math.max(b[k + 3], Math.max(p, Math.max(q, r)));
            }
        }
        System.arraycopy(b, 0, box, at * 6, 6);
        int count = to - from;
        // Split where the triangles are, not where their boxes reach: flat plates are made of long
        // slivers whose boxes all overlap.
        float[] c = {1e9f, 1e9f, 1e9f, -1e9f, -1e9f, -1e9f};
        for (int i = from; i < to; i++) {
            for (int k = 0; k < 3; k++) {
                float p = centre(order[i], k);
                c[k] = Math.min(c[k], p);
                c[k + 3] = Math.max(c[k + 3], p);
            }
        }
        int axis = 0;
        for (int k = 1; k < 3; k++) {
            if (c[k + 3] - c[k] > c[axis + 3] - c[axis]) {
                axis = k;
            }
        }
        float split = (c[axis] + c[axis + 3]) / 2f;
        int m = from;
        for (int i = from; i < to; i++) {
            if (centre(order[i], axis) < split) {
                int s = order[i];
                order[i] = order[m];
                order[m++] = s;
            }
        }
        if (m == from || m == to) {
            m = from + count / 2;
        }
        if (count <= 4 || depth > 40) {
            node[at * 2] = from;
            node[at * 2 + 1] = count;
            return;
        }
        int left = newNode();
        newNode();
        node[at * 2] = left;
        node[at * 2 + 1] = 0;
        build(left, from, m, depth + 1);
        build(left + 1, m, to, depth + 1);
    }

    private float open(float x, float y, float z, float nx, float ny, float nz, float reach) {
        // Which way a face points is not fixed, so look both ways and keep the open side.
        float a = side(x, y, z, nx, ny, nz, reach);
        return a > 0.92f ? a : Math.max(a, side(x, y, z, -nx, -ny, -nz, reach));
    }

    private float side(float x, float y, float z, float nx, float ny, float nz, float reach) {
        float ax = Math.abs(nx) > 0.8f ? 0 : 1, ay = 1 - ax;
        float tx = ay * nz, ty = -ax * nz, tz = ax * ny - ay * nx;
        float l = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
        if (l < 1e-6f) {
            return 1f;
        }
        tx /= l;
        ty /= l;
        tz /= l;
        float bx = ny * tz - nz * ty, by = nz * tx - nx * tz, bz = nx * ty - ny * tx;
        float off = 0.012f * reach;
        x += nx * off;
        y += ny * off;
        z += nz * off;
        float sum = 0;
        for (float[] d : DIRS) {
            float hit = trace(x, y, z, tx * d[0] + bx * d[1] + nx * d[2], ty * d[0] + by * d[1] + ny * d[2], tz * d[0] + bz * d[1] + nz * d[2], reach);
            float k = hit / reach;
            sum += k * (2 - k);
        }
        return sum / RAYS;
    }

    private final int[] stack = new int[128];

    private float trace(float x, float y, float z, float dx, float dy, float dz, float max) {
        float best = max;
        float ix = 1f / (Math.abs(dx) < 1e-7f ? 1e-7f : dx), iy = 1f / (Math.abs(dy) < 1e-7f ? 1e-7f : dy), iz = 1f / (Math.abs(dz) < 1e-7f ? 1e-7f : dz);
        int sp = 0;
        stack[sp++] = 0;
        while (sp > 0) {
            int at = stack[--sp];
            int b = at * 6;
            float x0 = (box[b] - x) * ix, x1 = (box[b + 3] - x) * ix;
            float y0 = (box[b + 1] - y) * iy, y1 = (box[b + 4] - y) * iy;
            float z0 = (box[b + 2] - z) * iz, z1 = (box[b + 5] - z) * iz;
            float near = Math.max(Math.max(Math.min(x0, x1), Math.min(y0, y1)), Math.min(z0, z1));
            float far = Math.min(Math.min(Math.max(x0, x1), Math.max(y0, y1)), Math.max(z0, z1));
            if (far < 0 || near > far || near > best) {
                continue;
            }
            int count = node[at * 2 + 1], first = node[at * 2];
            if (count == 0) {
                stack[sp++] = first;
                stack[sp++] = first + 1;
                continue;
            }
            for (int i = first; i < first + count; i++) {
                int t = order[i] * 9;
                float ux = tri[t + 3], uy = tri[t + 4], uz = tri[t + 5], vx = tri[t + 6], vy = tri[t + 7], vz = tri[t + 8];
                float px = dy * vz - dz * vy, py = dz * vx - dx * vz, pz = dx * vy - dy * vx;
                float det = ux * px + uy * py + uz * pz;
                if (Math.abs(det) < 1e-9f) {
                    continue;
                }
                float inv = 1f / det;
                float sx = x - tri[t], sy = y - tri[t + 1], sz = z - tri[t + 2];
                float u = (sx * px + sy * py + sz * pz) * inv;
                if (u < 0 || u > 1) {
                    continue;
                }
                float qx = sy * uz - sz * uy, qy = sz * ux - sx * uz, qz = sx * uy - sy * ux;
                float v = (dx * qx + dy * qy + dz * qz) * inv;
                if (v < 0 || u + v > 1) {
                    continue;
                }
                float h = (vx * qx + vy * qy + vz * qz) * inv;
                if (h > 0 && h < best) {
                    best = h;
                }
            }
        }
        return best;
    }
}
