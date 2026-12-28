package dev.aqua.client.garage;

import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import org.joml.Vector3f;

/** Models the superbike, the quad and the bicycle. Same axes as {@link CarBuilder}. */
final class CycleBuilder {
    private static final int W = CarBuilder.WHITE, DARK = CarBuilder.DARK, COAL = CarBuilder.COAL, CHROME = CarBuilder.CHROME, STEEL = 0xFF8B909A;
    private static final Material PAINT = CarBuilder.PAINT, BLACK = CarBuilder.BLACK, MATTE = CarBuilder.MATTE, RED = new Material(0f, 0.95f, 0.30f, 0f);

    private CycleBuilder() {
    }

    /**
     * A body drawn through stations {z, lower edge, upper edge, half width}.
     *
     * @param p roundness of its cross-section (2 = oval, 5 = nearly a box)
     */
    private static void hull(Mesh m, int c, float p, float x0, float[]... st) {
        m.surface(28, 30, c, (u, v, o) -> {
            float[] q = Mesh.spline(st, v);
            double a = u * Math.PI * 2;
            o.set(x0 + CarBuilder.shape(Math.cos(a), p) * q[3], (q[1] + q[2]) / 2 + CarBuilder.shape(Math.sin(a), p) * (q[2] - q[1]) / 2, q[0]);
        });
    }

    private static float sq(float x) {
        return x * x;
    }

    private static void rod(Mesh m, float x0, float y0, float z0, float x1, float y1, float z1, float r, int c) {
        m.capsule(x0, y0, z0, x1, y1, z1, r, 10, c);
    }

    private static void both(Mesh m, float x0, float y0, float z0, float x1, float y1, float z1, float r, int c) {
        rod(m, x0, y0, z0, x1, y1, z1, r, c);
        rod(m, -x0, y0, z0, -x1, y1, z1, r, c);
    }

    /** A strip bent over a wheel. */
    private static void guard(Mesh m, int c, float y, float z, float r, float half, float from, float to) {
        m.surface(30, 10, c, (u, v, o) -> {
            double a = Math.toRadians(from + (to - from) * u);
            float x = v * 2 - 1, k = r - 0.05f * x * x * x * x;
            o.set(x * half, y + (float) Math.sin(a) * k, z + (float) Math.cos(a) * k);
        });
    }

    // ------------------------------------------------------------------ superbike

    static void bikePaint(Mesh m) {
        m.mat(PAINT);
        // Nose: a sharp beak that widens towards the bars; flanks; tank; tail.
        m.surface(40, 22, W, (u, v, o) -> {
            // u around from the left under-edge over the top to the right one, v from the tip back.
            float a = (u * 2 - 1), z = 1.02f - 0.60f * v, w = 0.015f + 0.235f * (float) Math.pow(v, 0.62), top = 0.965f + 0.205f * (float) Math.pow(v, 0.80), low = 0.925f - 0.13f * (float) Math.pow(v, 0.7);
            float x = (float) Math.sin(a * Math.PI * 0.5) , y = (float) Math.pow(Math.max(0, Math.cos(a * Math.PI * 0.5)), 0.72);
            float crease = 0.03f * v * (float) Math.exp(-sq((Math.abs(a) - 0.62f) / 0.10f));
            o.set(x * (w + crease), low + (top - low) * y, z + 0.05f * v * (1 - y));
        });
        for (int sign : new int[]{-1, 1}) {
            m.surface(34, 20, W, (u, v, o) -> {
                // A flank that sweeps from the bars down to a pointed belly.
                float front = 0.60f - 0.26f * v + 0.10f * v * v, back = -0.02f - 0.34f * v * v, z = front + (back - front) * u;
                float high = 0.99f - 0.20f * u, low = 0.33f + 0.05f * u;
                float y = high + (low - high) * v, in = v > 0.75f ? (v - 0.75f) / 0.25f : 0;
                float crease = 0.028f * (float) Math.exp(-sq((v - 0.36f - 0.14f * u) / 0.09f));
                o.set(sign * (0.205f + 0.035f * (float) Math.sin(v * Math.PI) + crease - 0.15f * in * in - 0.035f * u * u), y, z);
            });
        }
        hull(m, W, 2.5f, 0, new float[]{0.46f, 0.90f, 0.95f, 0.05f}, new float[]{0.40f, 0.86f, 1.05f, 0.13f}, new float[]{0.24f, 0.84f, 1.125f, 0.175f}, new float[]{0.04f, 0.83f, 1.10f, 0.165f}, new float[]{-0.10f, 0.82f, 1.00f, 0.115f}, new float[]{-0.17f, 0.84f, 0.92f, 0.07f});
        hull(m, W, 3.0f, 0, new float[]{-0.30f, 0.82f, 0.93f, 0.10f}, new float[]{-0.48f, 0.86f, 0.985f, 0.145f}, new float[]{-0.70f, 0.94f, 1.09f, 0.125f}, new float[]{-0.92f, 1.04f, 1.135f, 0.075f}, new float[]{-1.04f, 1.10f, 1.13f, 0.02f});
    }

    static void bikeTrim(Mesh m) {
        Material metal = new Material(0.85f, 0.7f, 0f, 0.1f);
        // Engine with fins, frame beams, swing arm.
        m.mat(metal);
        hull(m, 0xFF3A3D45, 4f, 0, new float[]{0.42f, 0.44f, 0.72f, 0.13f}, new float[]{0.30f, 0.36f, 0.80f, 0.155f}, new float[]{0.0f, 0.34f, 0.78f, 0.16f}, new float[]{-0.22f, 0.36f, 0.66f, 0.13f});
        for (int i = 0; i < 6; i++) {
            m.roundedBox(-0.166f, 0.50f + i * 0.042f, -0.02f, 0.166f, 0.514f + i * 0.042f, 0.34f, 0.005f, 2, STEEL);
        }
        for (int sign : new int[]{-1, 1}) {
            m.tube(new float[][]{{sign * 0.07f, 1.0f, 0.50f, 0.040f}, {sign * 0.165f, 0.90f, 0.28f, 0.044f}, {sign * 0.16f, 0.74f, -0.06f, 0.044f}, {sign * 0.12f, 0.50f, -0.22f, 0.040f}}, 24, 10, STEEL);
            m.tube(new float[][]{{sign * 0.10f, 0.50f, -0.20f, 0.040f}, {sign * 0.145f, 0.47f, -0.50f, 0.038f}, {sign * 0.145f, 0.36f, -0.84f, 0.034f}}, 20, 10, STEEL);
            // Pegs and heel plates.
            m.capsule(sign * 0.13f, 0.52f, -0.34f, sign * 0.27f, 0.52f, -0.34f, 0.016f, 8, STEEL);
            m.mat(MATTE).tube(new float[][]{{sign * 0.10f, 0.84f, -0.36f, 0.016f}, {sign * 0.12f, 0.96f, -0.80f, 0.014f}}, 10, 8, DARK);
            m.mat(metal);
        }
        m.capsule(-0.16f, 0.36f, -0.82f, 0.16f, 0.36f, -0.82f, 0.024f, 12, STEEL);
        // Chain and its wheels on the left.
        m.mat(Material.STEEL);
        m.tube(new float[][]{{0.105f, 0.545f, -0.16f, 0.011f}, {0.105f, 0.49f, -0.80f, 0.011f}}, 12, 6, 0xFF6C6455);
        m.tube(new float[][]{{0.105f, 0.44f, -0.16f, 0.011f}, {0.105f, 0.24f, -0.80f, 0.011f}}, 12, 6, 0xFF6C6455);
        // Exhaust: four pipes into one, and a can on the right.
        m.mat(metal);
        for (int i = 0; i < 4; i++) {
            float x = (i - 1.5f) * 0.07f;
            m.tube(new float[][]{{x, 0.62f, 0.42f, 0.021f}, {x, 0.46f, 0.50f, 0.021f}, {x * 0.7f, 0.33f, 0.36f, 0.021f}, {x * 0.3f, 0.30f, 0.06f, 0.021f}}, 18, 8, 0xFFB08E6A);
        }
        m.tube(new float[][]{{0, 0.30f, 0.08f, 0.034f}, {-0.05f, 0.31f, -0.16f, 0.034f}, {-0.16f, 0.42f, -0.36f, 0.034f}, {-0.205f, 0.55f, -0.50f, 0.040f}}, 20, 10, 0xFFA9ADB6);
        m.mat(CarBuilder.CARBON);
        m.tube(new float[][]{{-0.205f, 0.54f, -0.48f, 0.055f}, {-0.215f, 0.60f, -0.62f, 0.066f}, {-0.225f, 0.70f, -0.90f, 0.062f}}, 16, 14, 0xFF23252C);
        m.mat(Material.CHROME).ellipsoid(-0.227f, 0.715f, -0.93f, 0.050f, 0.050f, 0.030f, 16, CHROME);
        m.mat(MATTE).ellipsoid(-0.227f, 0.722f, -0.955f, 0.034f, 0.034f, 0.014f, 14, 0xFF050506);
        // Seat, nose vents, dash holder, mirrors.
        m.mat(CarBuilder.LEATHER);
        hull(m, 0xFF1B1C22, 2.6f, 0, new float[]{-0.08f, 0.90f, 0.95f, 0.07f}, new float[]{-0.20f, 0.86f, 0.955f, 0.13f}, new float[]{-0.42f, 0.87f, 0.96f, 0.15f}, new float[]{-0.50f, 0.90f, 1.01f, 0.13f});
        hull(m, 0xFF1B1C22, 2.6f, 0, new float[]{-0.52f, 0.96f, 1.02f, 0.08f}, new float[]{-0.60f, 0.97f, 1.075f, 0.11f}, new float[]{-0.80f, 1.05f, 1.135f, 0.09f}, new float[]{-0.86f, 1.08f, 1.12f, 0.05f});
        m.mat(BLACK);
        for (int sign : new int[]{-1, 1}) {
            m.capsule(sign * 0.17f, 1.10f, 0.70f, sign * 0.33f, 1.22f, 0.66f, 0.012f, 8, DARK);
            m.surface(20, 12, DARK, (u, v, o) -> {
                double t = u * Math.PI * 2, b = v * Math.PI;
                float fwd = -(float) Math.cos(b), k = (float) Math.pow(Math.max(0, Math.sin(b)), 0.6);
                o.set(sign * 0.35f + CarBuilder.shape(Math.cos(t), 3f) * 0.085f * k, 1.235f + CarBuilder.shape(Math.sin(t), 3f) * 0.05f * k, 0.67f + (fwd > 0 ? fwd * 0.07f : fwd * 0.012f));
            });
            // Lamps: two narrow eyes in dark sockets, an air duct under each.
            m.mat(BLACK).tube(new float[][]{{sign * 0.030f, 0.968f, 1.000f, 0.012f}, {sign * 0.090f, 0.992f, 0.925f, 0.034f}, {sign * 0.165f, 1.030f, 0.800f, 0.012f}}, 18, 10, DARK);
            m.mat(CarBuilder.LAMP.withEmissive(0.6f)).tube(new float[][]{{sign * 0.036f, 0.970f, 1.008f, 0.006f}, {sign * 0.096f, 0.998f, 0.936f, 0.028f}, {sign * 0.158f, 1.032f, 0.822f, 0.006f}}, 18, 10, 0xFFF4F8FF);
            m.mat(MATTE).tube(new float[][]{{sign * 0.035f, 0.925f, 1.000f, 0.006f}, {sign * 0.105f, 0.905f, 0.910f, 0.026f}, {sign * 0.185f, 0.900f, 0.760f, 0.006f}}, 16, 9, 0xFF050506);
            // Openings in the flank with a bright blade across.
            m.mat(MATTE).tube(new float[][]{{sign * 0.246f, 0.74f, 0.42f, 0.010f}, {sign * 0.243f, 0.68f, 0.28f, 0.040f}, {sign * 0.232f, 0.60f, 0.08f, 0.010f}}, 16, 9, 0xFF08080A);
            m.mat(PAINT).tube(new float[][]{{sign * 0.262f, 0.62f, 0.44f, 0.006f}, {sign * 0.262f, 0.54f, 0.24f, 0.014f}, {sign * 0.228f, 0.46f, -0.06f, 0.006f}}, 16, 8, 0xFFF4F6FA);
            m.mat(BLACK);
        }
        // Tail light, plate on its arm.
        m.mat(RED).tube(new float[][]{{-0.05f, 1.095f, -1.00f, 0.012f}, {0, 1.105f, -1.035f, 0.014f}, {0.05f, 1.095f, -1.00f, 0.012f}}, 12, 8, 0xFFC4141C);
        m.mat(MATTE);
        rod(m, 0, 1.05f, -0.92f, 0, 0.80f, -1.07f, 0.018f, DARK);
        CarBuilder.plate(m.transformed(q -> q.translate(0, 0.78f, -1.08f).scale(0.62f)), false, new Vector3f());
    }

    static void bikeGlass(Mesh m) {
        m.mat(CarBuilder.GLASS).surface(20, 14, 0x6010151C, (u, v, o) -> {
            float a = (u * 2 - 1) * 1.35f, w = 0.155f - 0.035f * v;
            o.set((float) Math.sin(a) * w, 1.07f + 0.23f * v - 0.05f * (1 - (float) Math.cos(a)), 0.58f - 0.18f * v + (float) Math.cos(a) * (0.20f - 0.07f * v));
        });
    }

    /** What turns with the bars, around the foot of the steering head (0, 1.0, 0.5). */
    static void bikeFork(Mesh m, boolean paint) {
        if (paint) {
            m.mat(PAINT);
            guard(m, W, 0.36f, 0.88f, 0.392f, 0.080f, 38, 158);
            return;
        }
        m.mat(new Material(0.9f, 0.85f, 0f, 0.1f));
        both(m, 0.112f, 1.00f, 0.515f, 0.112f, 0.62f, 0.735f, 0.026f, 0xFFD8A24A);
        both(m, 0.112f, 0.66f, 0.712f, 0.112f, 0.36f, 0.885f, 0.032f, STEEL);
        m.capsule(-0.11f, 0.36f, 0.88f, 0.11f, 0.36f, 0.88f, 0.018f, 10, STEEL);
        m.mat(BLACK).roundedBox(-0.145f, 0.975f, 0.465f, 0.145f, 1.005f, 0.555f, 0.012f, 3, COAL);
        for (int sign : new int[]{-1, 1}) {
            m.mat(MATTE);
            rod(m, sign * 0.11f, 1.01f, 0.50f, sign * 0.36f, 0.985f, 0.41f, 0.017f, DARK);
            rod(m, sign * 0.24f, 0.998f, 0.453f, sign * 0.37f, 0.984f, 0.406f, 0.024f, 0xFF17181C);
            m.mat(Material.STEEL).tube(new float[][]{{sign * 0.20f, 1.0f, 0.51f, 0.008f}, {sign * 0.27f, 0.99f, 0.53f, 0.007f}, {sign * 0.37f, 0.98f, 0.475f, 0.008f}}, 12, 7, STEEL);
            // Brake calipers.
            m.mat(new Material(0f, 0.8f, 0f, 0.1f)).roundedBox(sign * 0.09f - 0.02f, 0.40f, 0.73f, sign * 0.09f + 0.02f, 0.52f, 0.79f, 0.012f, 3, 0xFFD22A2A);
        }
    }

    // ------------------------------------------------------------------ quad

    static void quadPaint(Mesh m) {
        m.mat(PAINT);
        // Nose and tank.
        hull(m, W, 3.2f, 0, new float[]{0.98f, 0.66f, 0.76f, 0.16f}, new float[]{0.90f, 0.60f, 0.90f, 0.22f}, new float[]{0.66f, 0.62f, 1.00f, 0.21f}, new float[]{0.40f, 0.66f, 1.06f, 0.17f}, new float[]{0.16f, 0.70f, 1.03f, 0.145f}, new float[]{-0.02f, 0.74f, 0.94f, 0.10f});
        for (int sign : new int[]{-1, 1}) {
            for (int k = 0; k < 2; k++) {
                float z0 = k == 0 ? 0.70f : -0.70f;
                m.surface(28, 12, W, (u, v, o) -> {
                    double a = Math.toRadians(12 + 158 * u);
                    float r = 0.44f + 0.03f * (float) Math.sin(u * Math.PI);
                    float x = 0.10f + 0.56f * v, drop = 0.07f * (float) Math.pow(v, 5);
                    o.set(sign * x, 0.40f + (float) Math.sin(a) * (r - drop) + 0.05f * (1 - v), z0 + (float) Math.cos(a) * (r + 0.02f - drop));
                });
            }
        }
        hull(m, W, 3.4f, 0, new float[]{-0.45f, 0.72f, 0.88f, 0.15f}, new float[]{-0.70f, 0.74f, 0.96f, 0.20f}, new float[]{-1.02f, 0.80f, 0.94f, 0.18f}, new float[]{-1.08f, 0.84f, 0.90f, 0.12f});
    }

    static void quadTrim(Mesh m) {
        Material steel = new Material(0.8f, 0.5f, 0f, 0.1f);
        m.mat(MATTE);
        hull(m, 0xFF24262C, 4.5f, 0, new float[]{0.62f, 0.34f, 0.70f, 0.13f}, new float[]{0.30f, 0.30f, 0.76f, 0.17f}, new float[]{-0.30f, 0.30f, 0.76f, 0.17f}, new float[]{-0.66f, 0.36f, 0.74f, 0.12f});
        for (int sign : new int[]{-1, 1}) {
            // Foot wells.
            m.roundedBox(sign > 0 ? 0.16f : -0.52f, 0.40f, -0.32f, sign > 0 ? 0.52f : -0.16f, 0.44f, 0.36f, 0.015f, 3, DARK);
            for (int i = 0; i < 5; i++) {
                m.box(sign > 0 ? 0.20f : -0.48f, 0.44f, -0.24f + i * 0.12f, sign > 0 ? 0.48f : -0.20f, 0.452f, -0.21f + i * 0.12f, 0xFF2B2D33);
            }
            for (int k = -1; k <= 1; k += 2) {
                float z = k * 0.70f;
                m.mat(steel);
                rod(m, sign * 0.10f, 0.42f, z - 0.12f, sign * 0.44f, 0.36f, z, 0.022f, STEEL);
                rod(m, sign * 0.10f, 0.42f, z + 0.12f, sign * 0.44f, 0.36f, z, 0.022f, STEEL);
                spring(m, sign * 0.16f, 0.78f, z, sign * 0.38f, 0.40f, z, 0.035f, 0xFFD8A23A);
                m.mat(MATTE);
            }
            CarBuilder.roundLamp(m, sign * 0.24f, 0.86f, 0.945f, 0.085f, 0xFF2B2D33);
            m.mat(RED).roundedBox(sign * 0.13f - 0.045f, 0.845f, -1.10f, sign * 0.13f + 0.045f, 0.895f, -1.06f, 0.014f, 3, 0xFFC4141C);
            m.mat(MATTE);
        }
        // Racks and the bumper bar.
        m.mat(new Material(0.4f, 0.6f, 0f, 0.1f));
        for (int k = -1; k <= 1; k += 2) {
            float z0 = k > 0 ? 0.46f : -1.10f, z1 = k > 0 ? 1.02f : -0.52f, y = 1.05f;
            m.tube(new float[][]{{-0.36f, y, z0, 0.017f}, {-0.42f, y, (z0 + z1) / 2, 0.017f}, {-0.36f, y, z1, 0.017f}}, 14, 8, DARK);
            m.tube(new float[][]{{0.36f, y, z0, 0.017f}, {0.42f, y, (z0 + z1) / 2, 0.017f}, {0.36f, y, z1, 0.017f}}, 14, 8, DARK);
            for (int i = 0; i < 6; i++) {
                float z = z0 + (z1 - z0) * i / 5f;
                if (k > 0 && z < 0.60f) {
                    continue;
                }
                rod(m, -0.37f, y, z, 0.37f, y, z, 0.013f, DARK);
            }
            both(m, 0.22f, y, z0 + 0.1f, 0.18f, 0.88f, z0 + 0.12f, 0.014f, DARK);
            both(m, 0.22f, y, z1 - 0.1f, 0.18f, 0.88f, z1 - 0.12f, 0.014f, DARK);
        }
        m.tube(new float[][]{{-0.26f, 0.44f, 0.92f, 0.024f}, {-0.28f, 0.66f, 1.10f, 0.024f}, {-0.20f, 0.80f, 1.12f, 0.024f}, {0.20f, 0.80f, 1.12f, 0.024f}, {0.28f, 0.66f, 1.10f, 0.024f}, {0.26f, 0.44f, 0.92f, 0.024f}}, 36, 9, DARK);
        rod(m, -0.28f, 0.62f, 1.08f, 0.28f, 0.62f, 1.08f, 0.018f, DARK);
        // Seat, exhaust, plate.
        m.mat(CarBuilder.LEATHER);
        hull(m, 0xFF1B1C22, 3f, 0, new float[]{0.10f, 0.86f, 0.98f, 0.10f}, new float[]{-0.06f, 0.84f, 0.965f, 0.16f}, new float[]{-0.36f, 0.84f, 0.965f, 0.19f}, new float[]{-0.60f, 0.86f, 1.02f, 0.18f}, new float[]{-0.66f, 0.90f, 0.98f, 0.14f});
        m.mat(steel).tube(new float[][]{{-0.18f, 0.52f, -0.30f, 0.028f}, {-0.26f, 0.60f, -0.60f, 0.055f}, {-0.27f, 0.64f, -1.00f, 0.055f}, {-0.27f, 0.645f, -1.06f, 0.030f}}, 24, 12, STEEL);
        CarBuilder.plate(m.transformed(q -> q.translate(0, 0.74f, -1.10f).scale(0.75f)), false, new Vector3f());
    }

    private static void spring(Mesh m, float x0, float y0, float z0, float x1, float y1, float z1, float r, int c) {
        float[][] p = new float[60][];
        for (int i = 0; i < p.length; i++) {
            float t = i / (p.length - 1f);
            double a = t * Math.PI * 2 * 6;
            p[i] = new float[]{x0 + (x1 - x0) * t + (float) Math.cos(a) * r * 0.8f, y0 + (y1 - y0) * t, z0 + (z1 - z0) * t + (float) Math.sin(a) * r, 0.0085f};
        }
        m.tube(p, 140, 6, c);
        m.capsule(x0, y0, z0, x1, y1, z1, 0.014f, 8, STEEL);
    }

    /** The quad's handlebar, around (0, 1.0, 0.40). */
    static void quadBars(Mesh m) {
        m.mat(new Material(0.4f, 0.6f, 0f, 0.1f));
        rod(m, 0, 0.80f, 0.48f, 0, 1.16f, 0.36f, 0.026f, DARK);
        m.tube(new float[][]{{-0.42f, 1.22f, 0.22f, 0.016f}, {-0.24f, 1.235f, 0.30f, 0.016f}, {-0.10f, 1.17f, 0.36f, 0.016f}, {0.10f, 1.17f, 0.36f, 0.016f}, {0.24f, 1.235f, 0.30f, 0.016f}, {0.42f, 1.22f, 0.22f, 0.016f}}, 36, 9, DARK);
        for (int sign : new int[]{-1, 1}) {
            m.mat(MATTE);
            rod(m, sign * 0.30f, 1.231f, 0.273f, sign * 0.43f, 1.219f, 0.215f, 0.025f, 0xFF17181C);
            m.mat(Material.STEEL).tube(new float[][]{{sign * 0.25f, 1.23f, 0.33f, 0.008f}, {sign * 0.33f, 1.225f, 0.345f, 0.007f}, {sign * 0.42f, 1.215f, 0.29f, 0.007f}}, 12, 7, STEEL);
        }
        m.mat(BLACK).roundedBox(-0.11f, 1.175f, 0.33f, 0.11f, 1.20f, 0.41f, 0.012f, 3, COAL);
    }

    // ------------------------------------------------------------------ bicycle

    static void cyclePaint(Mesh m) {
        m.mat(PAINT);
        // Frame.
        m.tube(new float[][]{{0, 1.00f, 0.40f, 0.026f}, {0, 0.76f, 0.47f, 0.026f}}, 8, 12, W);
        m.tube(new float[][]{{0, 0.80f, 0.455f, 0.024f}, {0, 0.60f, 0.22f, 0.025f}, {0, 0.40f, -0.04f, 0.026f}}, 16, 12, W);
        m.tube(new float[][]{{0, 0.95f, 0.41f, 0.020f}, {0, 0.78f, 0.16f, 0.021f}, {0, 0.66f, -0.12f, 0.021f}}, 16, 12, W);
        m.tube(new float[][]{{0, 0.38f, -0.04f, 0.024f}, {0, 0.92f, -0.21f, 0.023f}}, 8, 12, W);
        for (int sign : new int[]{-1, 1}) {
            m.tube(new float[][]{{sign * 0.018f, 0.38f, -0.06f, 0.013f}, {sign * 0.055f, 0.40f, -0.62f, 0.012f}}, 10, 9, W);
            m.tube(new float[][]{{sign * 0.018f, 0.82f, -0.18f, 0.012f}, {sign * 0.055f, 0.40f, -0.62f, 0.011f}}, 10, 9, W);
        }
        guard(m, W, 0.40f, -0.62f, 0.435f, 0.040f, 35, 200);
        // Chain cover.
        m.surface(30, 8, W, (u, v, o) -> {
            double a = u * Math.PI * 2;
            float z = (float) Math.cos(a), y = (float) Math.sin(a);
            o.set(-0.062f - 0.012f * (1 - v * v), 0.40f + y * v * (0.085f + 0.02f * z), -0.30f + z * v * 0.36f);
        });
    }

    static void cycleTrim(Mesh m) {
        // Seat with springs, carrier, stand, lamp at the back.
        m.mat(Material.CHROME);
        rod(m, 0, 0.90f, -0.205f, 0, 1.02f, -0.24f, 0.015f, CHROME);
        for (int sign : new int[]{-1, 1}) {
            spring(m, sign * 0.055f, 0.985f, -0.33f, sign * 0.055f, 1.045f, -0.335f, 0.022f, CHROME);
            m.mat(Material.CHROME);
            rod(m, sign * 0.075f, 0.875f, -0.36f, sign * 0.085f, 0.875f, -0.98f, 0.009f, CHROME);
            rod(m, sign * 0.085f, 0.875f, -0.90f, sign * 0.06f, 0.42f, -0.63f, 0.007f, CHROME);
        }
        for (int i = 0; i < 5; i++) {
            rod(m, -0.08f, 0.875f, -0.42f - i * 0.135f, 0.08f, 0.875f, -0.42f - i * 0.135f, 0.007f, CHROME);
        }
        rod(m, 0.04f, 0.36f, -0.10f, 0.12f, 0.10f, -0.42f, 0.010f, CHROME);
        m.mat(CarBuilder.LEATHER).surface(26, 14, 0xFF7A4526, (u, v, o) -> {
            double a = u * Math.PI * 2;
            float z = 0.16f - 0.40f * v, w = 0.030f + 0.085f * (float) Math.pow(v, 1.8), round = (float) Math.sqrt(Math.max(0, 1 - Math.pow(Math.abs(v * 2 - 1), 8)));
            o.set((float) Math.cos(a) * w * round, 1.065f + 0.015f * v * v + (float) Math.sin(a) * 0.026f * round, z - 0.18f);
        });
        m.mat(RED).ellipsoid(0, 0.80f, -1.035f, 0.026f, 0.026f, 0.018f, 12, 0xFFC4141C);
        // Chain.
        m.mat(Material.STEEL);
        m.tube(new float[][]{{-0.05f, 0.46f, -0.05f, 0.006f}, {-0.05f, 0.435f, -0.62f, 0.006f}}, 10, 6, 0xFF55585F);
        m.tube(new float[][]{{-0.05f, 0.31f, -0.05f, 0.006f}, {-0.05f, 0.365f, -0.62f, 0.006f}}, 10, 6, 0xFF55585F);
        CarBuilder.disc(m.transformed(q -> q.translate(-0.05f, 0.40f, -0.62f)), 0.036f, 0, STEEL);
    }

    /** Fork, bars, basket and lamp: they turn around (0, 1.0, 0.40). */
    static void cycleFork(Mesh m, boolean paint) {
        if (paint) {
            m.mat(PAINT);
            for (int sign : new int[]{-1, 1}) {
                m.tube(new float[][]{{sign * 0.02f, 0.78f, 0.465f, 0.016f}, {sign * 0.05f, 0.72f, 0.485f, 0.015f}, {sign * 0.052f, 0.52f, 0.545f, 0.014f}, {sign * 0.052f, 0.40f, 0.62f, 0.012f}}, 18, 9, W);
            }
            guard(m, W, 0.40f, 0.62f, 0.435f, 0.040f, 10, 165);
            return;
        }
        m.mat(Material.CHROME);
        rod(m, 0, 0.98f, 0.405f, 0, 1.13f, 0.36f, 0.013f, CHROME);
        m.tube(new float[][]{{-0.28f, 1.14f, 0.13f, 0.012f}, {-0.27f, 1.17f, 0.26f, 0.012f}, {-0.12f, 1.145f, 0.37f, 0.012f}, {0.12f, 1.145f, 0.37f, 0.012f}, {0.27f, 1.17f, 0.26f, 0.012f}, {0.28f, 1.14f, 0.13f, 0.012f}}, 40, 9, CHROME);
        for (int sign : new int[]{-1, 1}) {
            m.mat(CarBuilder.LEATHER);
            rod(m, sign * 0.279f, 1.148f, 0.165f, sign * 0.281f, 1.138f, 0.055f, 0.020f, 0xFF7A4526);
        }
        // The little holder of the screen, on the stem.
        m.mat(CarBuilder.MATTE);
        rod(m, 0, 1.10f, 0.372f, 0, 1.185f, 0.392f, 0.011f, 0xFF15161B);
        m.surface(2, 2, 0xFF0C0D12, (u, v, o) -> o.set(-0.069f + 0.138f * u, 1.160f + 0.069f * v, 0.369f + 0.042f * v));
        // Bell, lamp and wicker basket.
        m.mat(Material.CHROME).ellipsoid(0.17f, 1.185f, 0.345f, 0.026f, 0.020f, 0.026f, 16, CHROME);
        CarBuilder.roundLamp(m, 0, 0.90f, 0.53f, 0.045f, CHROME);
        Material wicker = new Material(0f, 0.25f, 0f, 0.2f);
        m.mat(wicker);
        for (int i = 0; i < 8; i++) {
            float y = 0.95f + i * 0.027f, w = 0.135f + 0.035f * i / 7f, d = 0.095f + 0.025f * i / 7f;
            float[][] p = new float[25][];
            for (int k = 0; k < 25; k++) {
                double a = Math.PI * 2 * k / 24;
                p[k] = new float[]{CarBuilder.shape(Math.cos(a), 4f) * w, y + ((k + i) % 2 == 0 ? 0.004f : -0.004f), 0.62f + CarBuilder.shape(Math.sin(a), 4f) * d, i == 7 ? 0.013f : 0.0095f};
            }
            m.tube(p, 60, 6, i % 2 == 0 ? 0xFFB98A50 : 0xFFA67840);
        }
        m.surface(20, 4, 0xFF8E6636, (u, v, o) -> {
            double a = u * Math.PI * 2;
            o.set(CarBuilder.shape(Math.cos(a), 4f) * 0.135f * v, 0.95f, 0.62f + CarBuilder.shape(Math.sin(a), 4f) * 0.095f * v);
        });
        // A few flowers.
        int[] petals = {0xFFFF7FB8, 0xFFFFD84A, 0xFFB98CFF, 0xFFFFFFFF, 0xFFFF8A5A};
        for (int i = 0; i < 9; i++) {
            float x = -0.10f + 0.10f * (i % 3) + 0.013f * (i / 3), z = 0.565f + 0.05f * (i / 3), y = 1.17f + 0.02f * ((i * 7) % 4);
            m.mat(CarBuilder.FELT);
            rod(m, x * 0.6f, 0.97f, 0.62f, x, y, z, 0.004f, 0xFF4C8A3C);
            for (int k = 0; k < 5; k++) {
                double a = Math.PI * 2 * k / 5 + i;
                m.ellipsoid(x + (float) Math.cos(a) * 0.017f, y, z + (float) Math.sin(a) * 0.017f, 0.012f, 0.006f, 0.012f, 7, petals[i % petals.length]);
            }
            m.ellipsoid(x, y + 0.004f, z, 0.009f, 0.007f, 0.009f, 7, 0xFFFFC52E);
        }
    }

    /** Pedals and crank around the bottom bracket. */
    static void crank(Mesh m) {
        m.mat(Material.CHROME);
        CarBuilder.disc(m.transformed(q -> q.translate(-0.05f, 0, 0)), 0.075f, 0, CHROME);
        rod(m, -0.075f, 0, 0, 0.075f, 0, 0, 0.015f, CHROME);
        for (int sign : new int[]{-1, 1}) {
            rod(m, sign * 0.078f, 0, 0, sign * 0.086f, sign * 0.15f, 0, 0.011f, CHROME);
            m.mat(MATTE).roundedBox(sign > 0 ? 0.095f : -0.185f, sign * 0.15f - 0.012f, -0.035f, sign > 0 ? 0.185f : -0.095f, sign * 0.15f + 0.012f, 0.035f, 0.006f, 2, DARK);
            m.mat(Material.CHROME);
        }
    }

    // ------------------------------------------------------------------ wheels

    static void bikeWheel(Mesh m, boolean front) {
        float w = front ? 0.062f : 0.098f, R = 0.36f, r = 0.255f;
        m.mat(CarBuilder.RUBBER).surface(64, 16, 0xFF141519, (u, v, o) -> {
            double a = u * Math.PI * 2, b = (v - 0.5) * Math.PI * 1.16;
            float k = r + (R - r) * (float) Math.pow(Math.max(0, Math.cos(b * 0.86)), 0.55);
            o.set((float) Math.sin(b) * w, (float) Math.sin(a) * k, (float) Math.cos(a) * k);
        });
        CarBuilder.rim(m, 1, 5, r, w * 0.95f, 0xFF25272E);
        CarBuilder.rim(m.transformed(q -> q.rotateY((float) Math.PI)), 1, 5, r, w * 0.95f, 0xFF25272E);
        m.mat(new Material(0f, 0.8f, 0f, 0.1f)).torusZ(0, 0, 0, 0.001f, 0.0005f, 8, 4, 0xFFD22A2A);
    }

    static void quadWheel(Mesh m) {
        CarBuilder.tyre(m, 0.36f, 0.19f, 0.135f, 1, false);
        CarBuilder.rim(m, 3, 5, 0.19f, 0.135f, 0xFF9BA0AA);
    }

    static void cycleWheel(Mesh m) {
        m.mat(CarBuilder.RUBBER);
        ring(m, 0.40f - 0.020f, 0.021f, 0xFF1A1B1F);
        m.mat(Material.CHROME);
        ring(m, 0.352f, 0.012f, CHROME);
        for (int i = 0; i < 28; i++) {
            double a = Math.PI * 2 * i / 28, b = a + (i % 2 == 0 ? 0.35 : -0.35);
            float x = i % 4 < 2 ? 0.028f : -0.028f;
            m.capsule(x, (float) Math.sin(b) * 0.022f, (float) Math.cos(b) * 0.022f, 0, (float) Math.sin(a) * 0.35f, (float) Math.cos(a) * 0.35f, 0.0024f, 4, 0xFFD6DAE2);
        }
        rod(m, -0.05f, 0, 0, 0.05f, 0, 0, 0.020f, CHROME);
    }

    private static void ring(Mesh m, float r, float t, int c) {
        m.surface(64, 10, c, (u, v, o) -> {
            double a = u * Math.PI * 2, b = v * Math.PI * 2;
            float k = r + (float) Math.cos(b) * t;
            o.set((float) Math.sin(b) * t, (float) Math.sin(a) * k, (float) Math.cos(a) * k);
        });
    }
}
