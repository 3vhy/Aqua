package dev.aqua.client.cosmetic.wear;

import dev.aqua.client.cosmetic.Mesh;

/**
 * A cape as real cloth: a net of points held at the shoulders, pulled by gravity and the air you move
 * through, that cannot stretch, cannot pass through your back and lands on your legs. Simulated in the
 * body's own space (pixels, y down, +z behind you) with a fixed step, so it looks the same at any frame rate.
 */
public final class CapeCloth {
    public static final int NX = 9, NY = 13;
    private static final float WIDTH = 11.4f, LENGTH = 16.4f, STEP = 1f / 60f, GRAVITY = 200f;
    private static final CapeCloth ME = new CapeCloth();

    private final float[] x = new float[NX * NY], y = new float[NX * NY], z = new float[NX * NY];
    private final float[] px = new float[NX * NY], py = new float[NX * NY], pz = new float[NX * NY];
    /** Where the points were a step ago: the cloth is drawn between its last two steps, so it moves in every frame. */
    private final float[] ox = new float[NX * NY], oy = new float[NX * NY], oz = new float[NX * NY];
    private float carry, clock;
    private long last;
    private int age;

    public CapeCloth() {
        for (int j = 0; j < NY; j++) {
            for (int i = 0; i < NX; i++) {
                int k = j * NX + i;
                x[k] = px[k] = ((float) i / (NX - 1) - 0.5f) * 10.4f;
                y[k] = py[k] = LENGTH * j / (NY - 1);
                z[k] = pz[k] = 2.8f + 0.12f * j;
            }
        }
    }

    /** The cape you wear. */
    public static CapeCloth me(WearMotion m, float wave, float legs) {
        long now = System.nanoTime();
        float dt = ME.last == 0 ? 0.5f : (now - ME.last) / 1e9f;
        if (dt >= 0.002f) {
            ME.last = now;
            ME.advance(Math.min(dt, 0.1f), m, wave, legs);
        }
        return ME;
    }

    /** Moves the cloth on. legs is how far a leg swings back behind the body (0..1). */
    public void advance(float dt, WearMotion m, float wave, float legs) {
        carry += dt;
        while (carry >= STEP) {
            carry -= STEP;
            System.arraycopy(x, 0, ox, 0, x.length);
            System.arraycopy(y, 0, oy, 0, y.length);
            System.arraycopy(z, 0, oz, 0, z.length);
            step(m.forward, m.up, m.right, m.turn, m.prone(), m.sneaking && m.ground, m.ground, wave, legs);
        }
    }

    private void step(float forward, float up, float right, float turn, float prone, boolean sneak, boolean ground, float wave, float legs) {
        clock += STEP;
        age++;
        float speed = Math.max(0, forward);
        float back = GRAVITY * (float) Math.tan(Math.toRadians(58 * (1 - Math.exp(-speed / 8.5f)))) - GRAVITY * 0.25f * Math.max(0, -forward) / 5f;
        float side = GRAVITY * Math.max(-0.7f, Math.min(0.7f, right * 0.07f - turn * 0.0016f));
        float lift = ground ? 0 : Math.max(-0.5f, Math.min(0.92f, -up / 11f));
        float flutter = Math.min(1.6f, 0.10f + speed * 0.055f + Math.max(0, lift) * 0.8f) * wave;
        // Lying flat (gliding, swimming): the air runs along the body and gravity presses the cloth to it.
        float stream = GRAVITY * Math.min(3f, 0.6f + Math.abs(forward) * 0.12f);
        for (int j = 0; j < NY; j++) {
            float v = (float) j / (NY - 1);
            for (int i = 0; i < NX; i++) {
                int k = j * NX + i;
                float u = (float) i / (NX - 1) - 0.5f;
                if (j == 0) {
                    // Gathered around the neck: a shallow curve with a few folds.
                    x[k] = u * 9.4f;
                    y[k] = 0.15f + 1.1f * u * u;
                    z[k] = 2.75f - 1.2f * u * u + 0.18f * (float) Math.cos(u * 19);
                    px[k] = x[k];
                    py[k] = y[k];
                    pz[k] = z[k];
                    continue;
                }
                float ripple = (float) (Math.sin(clock * (7 + speed) - v * 6.5f + u * 3.2f) + 0.55 * Math.sin(clock * 3.1f - v * 3 - u * 5.5f + 1.7f));
                float ax = side * v + GRAVITY * 0.05f * wave * (float) Math.sin(clock * 1.3f + v * 2.5f);
                float ay = GRAVITY * (1 - Math.max(0, lift) * (0.6f + 0.7f * v));
                float az = back + GRAVITY * (0.05f + 0.42f * flutter * ripple * (0.35f + 0.65f * v)) + GRAVITY * 0.30f * Math.max(0, lift);
                if (prone > 0.01f) {
                    ay += (stream - ay) * prone;
                    az += (GRAVITY * (-0.05f + 0.75f * wave * ripple * v) - az) * prone;
                }
                if (sneak) {
                    az -= GRAVITY * 0.18f;
                }
                float vx = (x[k] - px[k]) * 0.972f, vy = (y[k] - py[k]) * 0.972f, vz = (z[k] - pz[k]) * 0.972f;
                px[k] = x[k];
                py[k] = y[k];
                pz[k] = z[k];
                x[k] += clamp(vx) + ax * STEP * STEP;
                y[k] += clamp(vy) + ay * STEP * STEP;
                z[k] += clamp(vz) + az * STEP * STEP;
            }
        }
        float rx = WIDTH / (NX - 1), ry = LENGTH / (NY - 1), rd = (float) Math.sqrt(rx * rx + ry * ry);
        for (int it = 0; it < 5; it++) {
            for (int j = 1; j < NY; j++) {
                for (int i = 0; i < NX; i++) {
                    int k = j * NX + i;
                    link(k - NX, k, ry, 1f, j == 1);
                    if (i > 0) {
                        link(k - 1, k, rx, 0.9f, false);
                        link(k - NX - 1, k, rd, 0.35f, j == 1);
                        link(k - NX, k - 1, rd, 0.35f, j == 1);
                    }
                    if (j > 1) {
                        link(k - 2 * NX, k, ry * 2, 0.12f, j == 2);
                    }
                    if (i > 1) {
                        link(k - 2, k, rx * 2, 0.10f, false);
                    }
                }
            }
            for (int k = NX; k < NX * NY; k++) {
                // Your back, and the legs swinging under it.
                float floor = y[k] < -0.5f ? 4.6f : y[k] > 11 ? 2.5f + 3.6f * legs * Math.min(1, (y[k] - 11) / 6f) : 2.5f;
                if (z[k] < floor) {
                    z[k] = floor;
                    // Cloth on cloth: it does not slide freely.
                    px[k] += (x[k] - px[k]) * 0.3f;
                }
            }
        }
    }

    private static float clamp(float v) {
        return Math.max(-3f, Math.min(3f, v));
    }

    private void link(int a, int b, float rest, float stiff, boolean aFixed) {
        float dx = x[b] - x[a], dy = y[b] - y[a], dz = z[b] - z[a];
        float d = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (d < 1e-5f) {
            return;
        }
        float f = (d - rest) / d * stiff;
        float wa = aFixed ? 0 : 0.5f, wb = aFixed ? 1 : 0.5f;
        x[a] += dx * f * wa;
        y[a] += dy * f * wa;
        z[a] += dz * f * wa;
        x[b] -= dx * f * wb;
        y[b] -= dy * f * wb;
        z[b] -= dz * f * wb;
    }

    // ------------------------------------------------------------------ drawing

    private static final int SX = 20, SY = 26, W = SX + 1, H = SY + 1;
    private final float[] g = new float[W * H * 6];
    private int meshAge = -1;
    private float meshCarry = -1;

    /** How far the middle of the hem stands off the back, as drawn (used by the in-game tests). */
    public float hem() {
        mesh();
        return g[(SY * W + SX / 2) * 6 + 2];
    }

    /** The smooth surface through the points, with pleats that open towards the hem. */
    private void mesh() {
        if (meshAge == age && meshCarry == carry) {
            return;
        }
        meshAge = age;
        meshCarry = carry;
        float now = age == 0 ? 1 : Math.min(1, carry / STEP), old = 1 - now;
        float[] wu = new float[4], wv = new float[4];
        for (int j = 0; j < H; j++) {
            float v = (float) j / SY * (NY - 1);
            int j0 = Math.min(NY - 2, (int) v);
            weights(v - j0, wv);
            for (int i = 0; i < W; i++) {
                float u = (float) i / SX * (NX - 1);
                int i0 = Math.min(NX - 2, (int) u);
                weights(u - i0, wu);
                float a = 0, b = 0, c = 0;
                for (int q = 0; q < 4; q++) {
                    int jj = Math.max(0, Math.min(NY - 1, j0 + q - 1));
                    for (int p = 0; p < 4; p++) {
                        int k = jj * NX + Math.max(0, Math.min(NX - 1, i0 + p - 1));
                        float w = wu[p] * wv[q];
                        a += (x[k] * now + ox[k] * old) * w;
                        b += (y[k] * now + oy[k] * old) * w;
                        c += (z[k] * now + oz[k] * old) * w;
                    }
                }
                int o = (j * W + i) * 6;
                float uu = (float) i / SX, vv = (float) j / SY;
                g[o] = a;
                g[o + 1] = b;
                g[o + 2] = c + (0.12f + 0.26f * vv) * (float) Math.sin(uu * 21 + 0.7 * Math.sin(vv * 3.3)) + 0.12f;
            }
        }
        for (int j = 0; j < H; j++) {
            for (int i = 0; i < W; i++) {
                int o = (j * W + i) * 6;
                int l = (j * W + Math.max(0, i - 1)) * 6, r = (j * W + Math.min(SX, i + 1)) * 6;
                int t = (Math.max(0, j - 1) * W + i) * 6, d = (Math.min(SY, j + 1) * W + i) * 6;
                float ax = g[r] - g[l], ay = g[r + 1] - g[l + 1], az = g[r + 2] - g[l + 2];
                float bx = g[d] - g[t], by = g[d + 1] - g[t + 1], bz = g[d + 2] - g[t + 2];
                float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
                float n = (float) Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-6f;
                g[o + 3] = nx / n;
                g[o + 4] = ny / n;
                g[o + 5] = nz / n;
            }
        }
    }

    private static void weights(float t, float[] w) {
        float t2 = t * t, t3 = t2 * t;
        w[0] = -0.5f * t3 + t2 - 0.5f * t;
        w[1] = 1.5f * t3 - 2.5f * t2 + 1;
        w[2] = -1.5f * t3 + 2 * t2 + 0.5f * t;
        w[3] = 0.5f * t3 - 0.5f * t2;
    }

    /** Colour multiplier (ARGB) and glow of a point of the outer side; glow goes in {@code out[0]}. */
    @FunctionalInterface
    public interface Dye {
        int at(float u, float v, float[] out);
    }

    /** The outer side: the design, read from behind the wearer. */
    public void outside(TexMesh m, float gloss, float rim, Dye dye) {
        side(m, 0.13f, 0, 1, gloss, rim, dye);
    }

    /** The lining, a little inside of it. */
    public void inside(TexMesh m, int color) {
        side(m, -0.13f, 0, 2.4f, 0.45f, 0.25f, (u, v, e) -> color);
    }

    private void side(TexMesh m, float off, float v0, float vScale, float gloss, float rim, Dye dye) {
        mesh();
        int[] col = new int[W * H];
        float[] glow = new float[W * H], e = new float[1];
        for (int j = 0; j < H; j++) {
            for (int i = 0; i < W; i++) {
                e[0] = 0;
                col[j * W + i] = dye.at((float) i / SX, (float) j / SY, e);
                glow[j * W + i] = e[0];
            }
        }
        for (int j = 0; j < SY; j++) {
            for (int i = 0; i < SX; i++) {
                put(m, i, j, off, vScale, gloss, rim, col, glow);
                put(m, i + 1, j, off, vScale, gloss, rim, col, glow);
                put(m, i + 1, j + 1, off, vScale, gloss, rim, col, glow);
                put(m, i, j + 1, off, vScale, gloss, rim, col, glow);
            }
        }
    }

    private void put(TexMesh m, int i, int j, float off, float vScale, float gloss, float rim, int[] col, float[] glow) {
        int k = j * W + i, o = k * 6;
        m.surface(false, gloss, glow[k], rim);
        // +x is the wearer's left, which is on the left seen from behind.
        m.vertex(g[o] + g[o + 3] * off, g[o + 1] + g[o + 4] * off, g[o + 2] + g[o + 5] * off, g[o + 3], g[o + 4], g[o + 5],
                1 - (float) i / SX, (float) j / SY * vScale, col[k]);
    }

    /** The stitched edge around the cloth, which gives it its thickness, and the rolled collar. */
    public void trim(Mesh m, int hem, int collar) {
        mesh();
        float[][] path = new float[SY + SX + SY + 1][];
        int n = 0;
        for (int j = 0; j <= SY; j++) {
            path[n++] = edge(0, j, 0.2f);
        }
        for (int i = 1; i <= SX; i++) {
            path[n++] = edge(i, SY, 0.2f);
        }
        for (int j = SY - 1; j >= 0; j--) {
            path[n++] = edge(SX, j, 0.2f);
        }
        m.tube(path, path.length - 1, 5, hem);
        float[][] roll = new float[SX / 2 + 1][];
        for (int i = 0; i <= SX / 2; i++) {
            float u = (float) i / (SX / 2) - 0.5f;
            roll[i] = edge(i * 2, 0, 0.62f - 0.5f * u * u);
            roll[i][1] -= 0.1f;
        }
        m.tube(roll, 20, 8, collar);
    }

    private float[] edge(int i, int j, float r) {
        int o = (j * W + i) * 6;
        return new float[]{g[o], g[o + 1], g[o + 2], r};
    }
}
