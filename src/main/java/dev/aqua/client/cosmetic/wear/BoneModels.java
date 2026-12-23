package dev.aqua.client.cosmetic.wear;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The bones inside a player, one set per body part, in that part's own space (pixels, y down, front -z). */
public final class BoneModels {
    private BoneModels() {}

    public enum Part { HEAD, BODY, ARM, LEG }

    private static final int[] SIDES = {-1, 1};
    private static final Map<String, BakedMesh> KEPT = new ConcurrentHashMap<>();

    /** @param cx middle of the part's box (arms are not centred on their joint) */
    public static void draw(Mesh m, Part part, float cx, int bone, int glow) {
        if (KEPT.size() > 32) {
            KEPT.clear();
        }
        KEPT.computeIfAbsent(part + "#" + cx + "#" + bone + "#" + glow, k -> BakedMesh.of(b -> build(b, part, cx, bone, glow))).draw(m);
    }

    private static void build(Mesh m, Part part, float cx, int c, int glow) {
        Material bone = new Material(0, 0.35f, 0.42f, 0.7f);
        int shade = Colors.lerp(c, glow, 0.35f), dark = Colors.lerp(0xFF120A1C, glow, 0.12f);
        m.mat(bone);
        switch (part) {
            case HEAD -> {
                m.surface(28, 20, (u, v) -> Colors.lerp(c, shade, v * 0.6f), (u, v, o) -> {
                    double a = u * Math.PI * 2, e = v * Math.PI;
                    float s = (float) Math.sin(e), z = (float) Math.sin(a) * s, y = -(float) Math.cos(e);
                    float pinch = y > 0.2f ? 1 - (y - 0.2f) * 0.35f : 1;
                    o.set((float) Math.cos(a) * s * 3.15f * pinch, -4.75f + y * 2.75f, z * 3.35f * pinch - (y > 0 && z < 0 ? 0.25f * y : 0));
                });
                m.roundedBox(-1.75f, -2.75f, -3.35f, 1.75f, -1.55f, -0.4f, 0.55f, 3, c); // upper jaw
                m.surface(18, 7, shade, (u, v, o) -> { // lower jaw
                    double a = Math.PI * (1 + u), r = v * Math.PI * 2;
                    o.set((float) Math.cos(a) * (2.35f + 0.3f * (float) Math.cos(r)), -0.75f - 1.5f * (float) Math.pow(Math.abs(Math.cos(a)), 3) + 0.5f * (float) Math.sin(r), (float) Math.sin(a) * (3.1f + 0.3f * (float) Math.cos(r)));
                });
                for (int s : SIDES) {
                    m.mat(Material.MATTE).ellipsoid(s * 1.35f, -4.2f, -2.85f, 0.92f, 0.88f, 0.55f, 14, dark);
                    m.mat(Material.GLOW).sphere(s * 1.35f, -4.2f, -3.3f, 0.26f, 8, Colors.lerp(glow, 0xFFFFFFFF, 0.5f));
                    m.mat(bone).tube(new float[][]{{s * 1.9f, -3.3f, -2.9f, 0.3f}, {s * 2.75f, -3.35f, -1.8f, 0.3f}, {s * 2.95f, -3.7f, -0.3f, 0.22f}}, 8, 7, c); // cheekbone
                    m.tube(new float[][]{{s * 0.5f, -5.05f, -3.25f, 0.2f}, {s * 1.4f, -5.35f, -3.1f, 0.3f}, {s * 2.3f, -4.9f, -2.5f, 0.2f}}, 8, 7, c); // brow
                }
                m.mat(Material.MATTE).tri(0, -3.75f, -3.5f, -0.42f, -2.85f, -3.55f, 0.42f, -2.85f, -3.55f, dark, 1);
                m.mat(bone);
                for (int i = 0; i < 6; i++) {
                    float x = -1.35f + i * 0.54f, z = -3.25f + 0.12f * (i - 2.5f) * (i - 2.5f) * 0.4f;
                    m.roundedBox(x - 0.22f, -1.75f, z - 0.2f, x + 0.22f, -1.2f, z + 0.15f, 0.1f, 1, 0xFFFFFFFF);
                    m.roundedBox(x - 0.2f, -1.15f, z - 0.1f, x + 0.2f, -0.75f, z + 0.2f, 0.1f, 1, 0xFFF2EEFA);
                }
            }
            case BODY -> {
                for (int i = 0; i < 11; i++) { // spine
                    float y = 0.35f + i * 0.92f, z = 0.85f - 0.35f * (float) Math.sin(i / 10f * Math.PI * 1.6);
                    m.ellipsoid(0, y, z, 0.62f, 0.38f, 0.5f, 10, c);
                    m.capsule(0, y, z + 0.3f, 0, y + 0.25f, z + 0.85f, 0.16f, 5, shade);
                    for (int s : SIDES) {
                        m.capsule(s * 0.4f, y, z + 0.1f, s * 0.95f, y + 0.08f, z + 0.25f, 0.13f, 5, shade);
                    }
                }
                m.roundedBox(-0.42f, 1.5f, -1.75f, 0.42f, 5.6f, -1.4f, 0.16f, 2, c); // breastbone
                for (int s : SIDES) {
                    for (int i = 0; i < 6; i++) { // ribs, from the spine round to the front
                        float y = 1.15f + i * 0.98f, w = 2.75f + 0.55f * (float) Math.sin((i + 1) / 6f * Math.PI) - (i == 5 ? 0.2f : 0);
                        float front = i < 5 ? 0.45f : 1.7f;
                        m.tube(new float[][]{{s * 0.5f, y - 0.2f, 0.9f, 0.2f}, {s * w * 0.78f, y + 0.1f, 1.25f, 0.23f}, {s * w, y + 0.6f, 0f, 0.23f}, {s * w * 0.72f, y + 0.85f, -1.35f, 0.21f}, {s * front, y + 0.45f, -1.6f, 0.17f}}, 24, 7, i % 2 == 0 ? c : Colors.lerp(c, shade, 0.4f));
                    }
                    m.tube(new float[][]{{s * 0.4f, 1.35f, -1.55f, 0.24f}, {s * 2.0f, 0.7f, -1.2f, 0.22f}, {s * 3.6f, 0.8f, -0.2f, 0.28f}}, 9, 7, c); // collarbone
                    m.loft(new float[][][]{{{s * 1.3f, 1.2f, 1.6f}, {s * 3.4f, 1.1f, 1.3f}, {s * 3.0f, 2.4f, 1.6f}, {s * 1.9f, 4.4f, 1.7f}}, {{s * 1.3f, 1.3f, 1.85f}, {s * 3.4f, 1.2f, 1.6f}, {s * 3.0f, 2.4f, 1.9f}, {s * 1.9f, 4.4f, 1.9f}}}, shade);
                    m.surface(12, 8, (u, v) -> Colors.lerp(c, shade, v), (u, v, o) -> { // hip
                        double a = -0.4 + u * 3.3;
                        float r = 1.0f + 0.95f * v;
                        o.set(s * (0.55f + (float) Math.sin(a) * r * 1.45f), 10.6f - (float) Math.cos(a) * r * 0.85f, 0.75f - 1.3f * v + 0.5f * (float) Math.cos(a));
                    });
                    m.ellipsoid(s * 1.9f, 11.4f, -0.1f, 0.6f, 0.55f, 0.6f, 10, c);
                    m.tube(new float[][]{{s * 2.1f, 11.2f, -0.3f, 0.38f}, {s * 1.2f, 11.2f, -1.0f, 0.3f}, {0, 11.35f, -1.15f, 0.34f}}, 7, 8, c);
                }
                m.surface(10, 6, shade, (u, v, o) -> o.set((u - 0.5f) * 2.3f * (1 - v * 0.85f), 9.55f + 1.9f * v, 0.95f + 0.25f * (float) Math.sin(u * Math.PI)));
            }
            case ARM -> {
                long_(m, cx, -1.0f, 0, cx, 3.9f, 0, 0.42f, 0.8f, c, shade);
                long_(m, cx - 0.42f, 4.6f, -0.1f, cx - 0.4f, 8.2f, 0, 0.26f, 0.42f, c, shade);
                long_(m, cx + 0.42f, 4.6f, 0.1f, cx + 0.4f, 8.2f, 0, 0.28f, 0.45f, c, shade);
                for (int i = 0; i < 4; i++) {
                    float z = -0.75f + i * 0.5f;
                    m.sphere(cx, 8.6f, z * 0.8f, 0.3f, 7, shade);
                    m.capsule(cx, 8.8f, z * 0.85f, cx, 9.45f, z, 0.15f, 5, c);
                    m.capsule(cx, 9.6f, z, cx + 0.05f, 10.1f, z * 1.1f, 0.14f, 5, c);
                }
                m.capsule(cx, 8.8f, -0.8f, cx - 0.1f, 9.5f, -1.45f, 0.16f, 5, c);
            }
            case LEG -> {
                long_(m, 0, 0.4f, 0, 0, 5.3f, -0.1f, 0.48f, 0.85f, c, shade);
                m.ellipsoid(0, 5.75f, -0.85f, 0.5f, 0.55f, 0.32f, 10, c);
                long_(m, -0.12f, 6.4f, 0, 0, 10.7f, 0.2f, 0.38f, 0.7f, c, shade);
                long_(m, 0.75f, 6.7f, 0.25f, 0.6f, 10.5f, 0.3f, 0.2f, 0.34f, shade, shade);
                m.ellipsoid(0, 11.35f, 0.9f, 0.6f, 0.5f, 0.75f, 10, shade);
                for (int i = 0; i < 4; i++) {
                    float x = -0.9f + i * 0.6f;
                    m.capsule(x * 0.6f, 11.2f, 0.3f, x, 11.55f, -1.3f, 0.22f, 6, c);
                    m.capsule(x, 11.6f, -1.55f, x * 1.05f, 11.7f, -2.1f, 0.18f, 6, c);
                }
            }
        }
    }

    /** A long bone: slim shaft, knobs at both ends. */
    private static void long_(Mesh m, float x0, float y0, float z0, float x1, float y1, float z1, float r, float knob, int c, int shade) {
        m.tube(new float[][]{{x0, y0, z0, knob * 0.75f}, {x0 + (x1 - x0) * 0.2f, y0 + (y1 - y0) * 0.2f, z0 + (z1 - z0) * 0.2f, r}, {(x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2, r * 0.9f},
                {x0 + (x1 - x0) * 0.8f, y0 + (y1 - y0) * 0.8f, z0 + (z1 - z0) * 0.8f, r}, {x1, y1, z1, knob * 0.75f}}, 12, 9, c);
        for (int s : SIDES) {
            m.sphere(x0 + s * knob * 0.4f, y0, z0, knob * 0.72f, 9, Colors.lerp(c, shade, 0.45f));
            m.sphere(x1 + s * knob * 0.4f, y1, z1, knob * 0.72f, 9, Colors.lerp(c, shade, 0.45f));
        }
    }
}
