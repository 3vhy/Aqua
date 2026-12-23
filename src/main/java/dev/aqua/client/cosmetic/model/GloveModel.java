package dev.aqua.client.cosmetic.model;

import dev.aqua.client.cosmetic.Grain;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;

/**
 * The gloved right hand that holds the knives, in the knives' own space: the grip runs along y through
 * the origin's axis and the fist sits around y = 0. The palm is on the +x side, the thumb faces the viewer
 * (+z), the wrist leaves down to the right.
 */
public final class GloveModel {
    private GloveModel() {}

    /** How many steps there are between a closed fist (0) and an open hand. */
    public static final int STEPS = 6;

    /**
     * @param open   0 = fist round the grip, 1 = fingers stretched
     * @param accent colour of the straps and knuckle plates
     */
    public static void hand(Mesh m, float open, int accent) {
        int cloth = 0xFF23262C, pad = 0xFF15171B, seam = 0xFF3A3F48;
        Material fabric = new Material(0f, 0.22f, 0f, 0.22f, Grain.CLOTH, 0.45f), leather = new Material(0f, 0.42f, 0f, 0.2f, Grain.LEATHER, 0.7f);
        Material plate = new Material(0.15f, 0.7f, 0f, 0.2f);
        // Fingers: index at the top (towards the blade), little finger at the bottom.
        float[] ys = {2.05f, 0.72f, -0.62f, -1.86f}, thick = {0.70f, 0.74f, 0.71f, 0.62f}, len = {0.95f, 1.03f, 1f, 0.84f};
        for (int i = 0; i < 4; i++) {
            // Three bones that turn around the grip; straightening them opens the hand.
            float bend = 1 - open * (0.80f - 0.07f * i);
            float a = (float) Math.toRadians(-62 - 6 * open);
            float x = 1.62f, z = -0.55f, y = ys[i];
            float[][] path = new float[7][];
            float[] bones = {1.62f, 1.36f, 1.12f}, turns = {62, 78, 58};
            path[0] = new float[]{x + 0.35f, y, z + 0.35f, thick[i] * 0.98f};
            int n = 1;
            for (int b = 0; b < 3; b++) {
                double dir = a - Math.toRadians(turns[b] * bend * (b == 0 ? 0.55f : 1f));
                float l = bones[b] * len[i];
                path[n++] = new float[]{x + (float) Math.cos(dir) * l * 0.5f, y - 0.04f * b, z + (float) Math.sin(dir) * l * 0.5f, thick[i] * (1.0f - 0.05f * b)};
                x += (float) Math.cos(dir) * l;
                z += (float) Math.sin(dir) * l;
                a = (float) dir - (float) Math.toRadians(turns[b] * bend * 0.35f);
                path[n++] = new float[]{x, y - 0.08f * (b + 1), z, thick[i] * (0.97f - 0.06f * b)};
            }
            m.mat(fabric).tube(path, 30, 14, (u, v) -> v > 0.72f ? pad : cloth);
            m.mat(leather).ellipsoid(path[6][0], path[6][1], path[6][2], thick[i] * 0.86f, thick[i] * 0.84f, thick[i] * 0.86f, 14, pad);
            // Knuckle plate and finger strap.
            m.mat(plate).ellipsoid(1.98f, y, -0.62f, 0.52f, 0.52f, 0.62f, 14, Colors.lerp(accent, 0xFF1A1C20, 0.25f));
            float[] q = path[2];
            m.mat(leather).ellipsoid(q[0], q[1], q[2], thick[i] * 1.06f, thick[i] * 0.40f, thick[i] * 1.06f, 14, seam);
        }
        // Back of the hand and palm.
        Shapes.body(m.mat(fabric), new float[][]{Shapes.row(-2.75f, 2.05f, 0.55f, 0.85f, 1.35f, 2.6f), Shapes.row(-1.6f, 1.95f, 0.45f, 0.98f, 1.75f, 2.8f), Shapes.row(0.4f, 1.92f, 0.38f, 1.0f, 1.80f, 2.8f),
                Shapes.row(1.9f, 1.95f, 0.30f, 0.95f, 1.60f, 2.8f), Shapes.row(2.65f, 1.95f, 0.30f, 0.70f, 1.10f, 2.4f)}, 5, 26, cloth);
        Shapes.body(m.mat(leather), new float[][]{Shapes.row(-1.7f, 2.72f, 0.42f, 0.30f, 1.05f, 3f), Shapes.row(0f, 2.80f, 0.36f, 0.32f, 1.20f, 3f), Shapes.row(1.6f, 2.74f, 0.30f, 0.28f, 1.0f, 3f)}, 4, 20, pad);
        m.mat(plate).capsule(3.02f, -1.1f, 0.40f, 3.06f, 1.0f, 0.34f, 0.13f, 8, accent);
        // Thumb: across the front of the fist, or out of the way.
        float o = open;
        float[][] thumb = {{1.85f, -1.0f, 1.55f, 0.86f}, {1.55f - 0.0f * o, 0.25f + 0.2f * o, 1.95f + 0.25f * o, 0.80f}, {0.65f + 0.95f * o, 1.35f + 0.75f * o, 1.72f + 0.45f * o, 0.70f}, {-0.45f + 1.85f * o, 1.95f + 1.35f * o, 1.32f + 0.75f * o, 0.62f}};
        m.mat(fabric).tube(thumb, 24, 14, (u, v) -> v > 0.66f ? pad : cloth);
        m.mat(leather).ellipsoid(thumb[3][0], thumb[3][1], thumb[3][2], 0.58f, 0.56f, 0.56f, 14, pad);
        m.mat(leather).ellipsoid(thumb[2][0], thumb[2][1], thumb[2][2] + 0.06f, 0.74f, 0.40f, 0.74f, 14, seam);
        m.mat(fabric).tube(new float[][]{{2.05f, -0.6f, 0.3f, 1.25f}, {2.25f, -1.7f, 1.0f, 1.36f}, {2.4f, -2.2f, 1.4f, 1.30f}}, 10, 22, cloth);
    }

    /** Where the wrist is, in the hand's space. */
    public static final float[] WRIST = {2.35f, -2.0f, 1.25f};

    /** The forearm: starts in the wrist at the origin and runs along +y. A part of its own, so the wrist can turn. */
    public static void arm(Mesh m, int accent) {
        Material fabric = new Material(0f, 0.22f, 0f, 0.22f, Grain.CLOTH, 0.45f), leather = new Material(0f, 0.42f, 0f, 0.2f, Grain.LEATHER, 0.7f);
        Material plate = new Material(0.15f, 0.7f, 0f, 0.2f);
        float[] o = {0, 0, 0}, d = {0, 1, 0};
        m.mat(fabric).sphere(0, 0, 0, 1.38f, 20, 0xFF23262C);
        m.mat(fabric).tube(new float[][]{at(o, d, 0, 1.38f), at(o, d, 1.6f, 1.42f), at(o, d, 3.6f, 1.6f)}, 12, 22, 0xFF23262C);
        m.mat(leather).tube(new float[][]{at(o, d, 0.9f, 1.46f), at(o, d, 1.2f, 1.58f), at(o, d, 2.0f, 1.60f), at(o, d, 2.4f, 1.52f)}, 10, 24, 0xFF15171B);
        m.mat(plate).tube(new float[][]{at(o, d, 1.40f, 1.64f), at(o, d, 1.80f, 1.64f)}, 3, 24, accent);
        Material sleeve = new Material(0f, 0.14f, 0f, 0.3f, Grain.CLOTH, 0.9f);
        m.mat(sleeve).tube(new float[][]{at(o, d, 3.0f, 1.72f), at(o, d, 3.5f, 2.02f), at(o, d, 5.5f, 2.10f), at(o, d, 8f, 2.35f), at(o, d, 13f, 2.7f), at(o, d, 21f, 3.1f), at(o, d, 33f, 3.5f)}, 46, 26,
                (u, v) -> Colors.darken(0xFF3B4250, 0.10f * (float) (0.5 + 0.5 * Math.sin(v * 70 + Math.sin(u * 12)))));
        m.mat(sleeve).tube(new float[][]{at(o, d, 3.1f, 1.98f), at(o, d, 3.35f, 2.12f), at(o, d, 3.7f, 2.12f)}, 6, 26, 0xFF2C313B);
    }

    private static float[] at(float[] p, float[] d, float k, float r) {
        return new float[]{p[0] + d[0] * k, p[1] + d[1] * k, p[2] + d[2] * k, r};
    }
}
