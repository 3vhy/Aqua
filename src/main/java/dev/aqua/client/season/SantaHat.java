package dev.aqua.client.season;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;

/** A soft red hat with a fur brim that flops over to one side, and a bobble that swings. */
final class SantaHat {
    private static final int RED = 0xFFC8141F, DARK = 0xFF8E0A15, FUR = 0xFFF6F3EE, FUR_SHADE = 0xFFDCE0E8;
    private static final int AROUND = 36;
    /** Middle of the cloth from the head to the tip, with the radius there: {x, y, z, radius}. */
    private static final float[][] BONE = {{0f, -7.4f, 0f, 4.9f}, {0f, -9.2f, 0.1f, 4.75f}, {0.15f, -11.2f, 0.4f, 4.2f}, {0.7f, -13.2f, 0.8f, 3.45f},
            {1.8f, -14.8f, 1.2f, 2.7f}, {3.4f, -15.6f, 1.5f, 2.0f}, {5.0f, -15.1f, 1.7f, 1.45f}, {6.2f, -13.7f, 1.8f, 1.05f}, {6.8f, -12.0f, 1.8f, 0.8f}};

    private static final BakedMesh CLOTH = BakedMesh.of(m -> m.mat(Material.CLOTH)
            .loft(cloth(BONE), (u, v) -> v > 0.04f && Math.sin(v * 34 + u * 6.28f) > 0.93 ? DARK : RED));

    private static final BakedMesh BRIM = BakedMesh.of(m -> m.mat(Material.CLOTH.withRim(0.5f)).surface(56, 14, (u, v) -> {
        float n = Decor.rnd((int) (u * 56) * 31 + (int) (v * 14), 3);
        return n > 0.55f ? FUR : FUR_SHADE;
    }, (u, v, out) -> {
        double a = Math.PI * 2 * u, b = Math.PI * 2 * v;
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        float tuft = 1f + 0.10f * (float) (Math.sin(a * 17 + b * 2) * Math.sin(b * 3 + a * 5)) + 0.06f * (float) Math.sin(a * 41 + b);
        float R = 4.85f * box(c, s) + (float) Math.cos(b) * 1.15f * tuft;
        out.set(c * R, -7.7f - (float) Math.sin(b) * 1.45f * tuft, s * R);
    }));

    private static final BakedMesh BOBBLE = BakedMesh.of(m -> m.mat(Material.CLOTH.withRim(0.5f)).surface(22, 14,
            (u, v) -> Decor.rnd((int) (u * 22) * 17 + (int) (v * 14), 5) > 0.5f ? FUR : FUR_SHADE, (u, v, out) -> {
                double a = Math.PI * 2 * u, b = Math.PI * v;
                float r = 1.75f * (1f + 0.08f * (float) (Math.sin(a * 7 + b * 5) * Math.sin(b * 9)));
                out.set((float) (Math.cos(a) * Math.sin(b)) * r, (float) Math.cos(b) * r + 1.2f, (float) (Math.sin(a) * Math.sin(b)) * r);
            }));

    private SantaHat() {}

    /** Distance to the edge of a rounded square in direction (c, s): the brim hugs Minecraft's square head. */
    static float box(float c, float s) {
        double n = 5;
        return (float) Math.pow(Math.pow(Math.abs(c), n) + Math.pow(Math.abs(s), n), -1 / n);
    }

    /** Rings of a soft pointed hat along a bent line of {x, y, z, radius}; square at the head, round higher up. */
    static float[][][] cloth(float[][] bone) {
        int n = 26;
        float[][][] rings = new float[n][AROUND][];
        for (int i = 0; i < n; i++) {
            float t = i / (float) (n - 1);
            float[] p = Mesh.spline(bone, t), q = Mesh.spline(bone, Math.min(1f, t + 0.02f)), o = Mesh.spline(bone, Math.max(0f, t - 0.02f));
            float tx = q[0] - o[0], ty = q[1] - o[1], tl = (float) Math.sqrt(tx * tx + ty * ty);
            tx /= tl;
            ty /= tl;
            float square = Math.max(0f, 1f - t * 3.2f);
            for (int j = 0; j < AROUND; j++) {
                double a = Math.PI * 2 * j / AROUND;
                float c = (float) Math.cos(a), s = (float) Math.sin(a);
                // Wide folds in the cloth where it bends over.
                float fold = 1f + 0.05f * (float) Math.sin(a * 3 + t * 9) * Math.min(1f, t * 3f) + 0.03f * (float) Math.sin(t * 34);
                float r = p[3] * fold * (1f + square * (box(c, s) - 1f));
                // The ring lies across the bone: its x runs along the bend's normal.
                rings[i][j] = new float[]{p[0] + c * r * -ty, p[1] + c * r * tx, p[2] + s * r};
            }
        }
        return rings;
    }

    static void draw(Mesh m, float seconds) {
        CLOTH.draw(m);
        BRIM.draw(m);
        float[] tip = BONE[BONE.length - 1];
        float swing = (float) Math.sin(seconds * 2.1f) * 7f;
        BOBBLE.draw(m.moved(tip[0], tip[1], tip[2]).rotatedZ(swing, 0f, 0f));
    }
}
