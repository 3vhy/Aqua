package dev.aqua.client.cosmetic.wear;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/** Small treasures that float around you. Space: pixels, y down, centred on the origin, about 5 pixels tall. */
public final class RelicModels {
    private RelicModels() {}

    public enum Relic { CHALICE, TOME, HOURGLASS, SCARAB, COMPASS, TABLET, DAGGER, AMULET }

    private static final float TAU = (float) (Math.PI * 2);
    private static final int[] SIDES = {-1, 1};
    private static final int GOLDEN = 0xFFF0BE4A, OLD = 0xFFB8842E, SILVER = 0xFFC9D2DC;
    private static final Map<String, BakedMesh> KEPT = new ConcurrentHashMap<>();

    private static void kept(Mesh m, String key, Consumer<Mesh> build) {
        if (KEPT.size() > 64) {
            KEPT.clear();
        }
        KEPT.computeIfAbsent(key, k -> BakedMesh.of(build)).draw(m);
    }

    private static float sin(double a) {
        return (float) Math.sin(a);
    }

    private static float cos(double a) {
        return (float) Math.cos(a);
    }

    private static void torus(Mesh m, float R, float r, float y, int seg, int c) {
        m.surface(seg, 8, c, (u, v, o) -> o.set(cos(u * TAU) * (R + r * cos(v * TAU)), y + r * sin(v * TAU), sin(u * TAU) * (R + r * cos(v * TAU))));
    }

    private static void aura(WearCanvas w, int c, float r, float a) {
        w.aura(m -> m.mat(new Material(0, 0.2f, 0, 0)).sphere(0, 0, 0, r, 14, Colors.fade(c, a)));
    }

    public static void draw(WearCanvas w, Relic r, int c, float t) {
        String k = r + "#" + c;
        switch (r) {
            case CHALICE -> {
                w.solid(m -> {
                    kept(m, k, b -> {
                        b.mat(Material.GOLD).lathe(0, 0, new float[][]{{0.01f, 2.6f}, {1.35f, 2.6f}, {1.35f, 2.6f}, {1.3f, 2.35f}, {0.6f, 2.05f}, {0.28f, 1.6f}, {0.26f, 1.0f}, {0.52f, 0.75f}, {0.52f, 0.5f}, {0.24f, 0.3f}, {0.35f, 0.05f}, {1.2f, -0.45f}, {1.62f, -1.3f}, {1.72f, -2.4f}, {1.82f, -2.5f}, {1.7f, -2.58f}, {1.56f, -2.4f}, {1.45f, -1.3f}, {0.9f, -0.55f}, {0.01f, -0.4f}}, 30, GOLDEN);
                        torus(b, 1.72f, 0.09f, -1.15f, 30, OLD);
                        for (int i = 0; i < 6; i++) {
                            float a = TAU * i / 6;
                            b.mat(Material.GEM).ellipsoid(cos(a) * 1.62f, -1.6f, sin(a) * 1.62f, 0.27f, 0.34f, 0.27f, 10, i % 2 == 0 ? c : 0xFFE8364F);
                            b.mat(Material.GOLD).ellipsoid(cos(a) * 1.05f, 2.42f, sin(a) * 1.05f, 0.16f, 0.12f, 0.16f, 7, 0xFFFFE29A);
                        }
                    });
                    m.mat(new Material(0, 0.9f, 0.7f, 0.3f)).surface(20, 4, (u, v) -> Colors.lerp(Colors.lerp(c, 0xFFFFFFFF, 0.5f), c, v),
                            (u, v, o) -> o.set(cos(u * TAU) * 1.5f * v, -1.95f + 0.05f * sin(v * 8 - t * 4), sin(u * TAU) * 1.5f * v));
                });
                w.aura(m -> {
                    for (int i = 0; i < 4; i++) {
                        float p = (t * 0.45f + i / 4f) % 1, a = i * 2.4f + t;
                        m.mat(new Material(0, 0.3f, 0, 0)).sphere(cos(a) * 0.8f * (1 - p), -2.0f - 2.6f * p, sin(a) * 0.8f * (1 - p), 0.3f * (1 - p * 0.5f), 8, Colors.fade(c, sin(p * Math.PI)));
                    }
                });
            }
            case TOME -> {
                float open = 0.55f + 0.12f * sin(t * 1.4f), leaf = (t * 0.35f) % 1;
                w.solid(m0 -> {
                    Mesh m = m0.transformed(x -> x.rotateX(-0.5f));
                    for (int s : SIDES) {
                        Mesh q = m.transformed(x -> x.rotateY(-s * (0.35f + (1 - open) * 0.6f)).scale(s, 1, 1));
                        kept(q, k, b -> {
                            b.mat(new Material(0, 0.35f, 0, 0.25f)).roundedBox(0.05f, -2.3f, 0.22f, 3.3f, 2.3f, 0.52f, 0.14f, 2, Colors.lerp(0xFF5A2A20, c, 0.25f));
                            b.mat(new Material(0, 0.1f, 0, 0.1f));
                            for (int i = 0; i < 3; i++) {
                                b.surface(8, 1, i == 2 ? 0xFFF9EFD8 : 0xFFE6D5B0, pages(0.02f + 0.14f * (2 - i)));
                            }
                            for (int i = 0; i < 6; i++) { // writing
                                float y = -1.55f + i * 0.55f, l = 1.9f - 0.5f * ((i * 7) % 3) / 2f;
                                b.mat(Material.MATTE).box(0.7f, y, -0.43f, 0.7f + l, y + 0.12f, -0.36f, 0xFF7A5A3A);
                            }
                            for (int sy : SIDES) {
                                b.mat(Material.GOLD).tri(3.36f, sy * 2.36f, 0.55f, 2.4f, sy * 2.36f, 0.55f, 3.36f, sy * 1.4f, 0.55f, GOLDEN, 1);
                                b.sphere(3.2f, sy * 2.2f, 0.4f, 0.24f, 8, GOLDEN);
                            }
                        });
                    }
                    // A page that turns itself.
                    float a = leaf * (float) Math.PI;
                    m.mat(new Material(0, 0.1f, 0, 0.2f)).surface(8, 1, 0xFFF9EFD8, (u, v, o) -> {
                        float bend = 0.55f * sin(u * Math.PI) * sin(a);
                        o.set(cos(a + bend) * 2.9f * u, -2.1f + 4.2f * v, -0.12f - sin(a + bend) * 2.7f * u);
                    });
                });
                w.aura(m -> {
                    for (int i = 0; i < 5; i++) { // runes rising off the pages
                        float p = (t * 0.3f + i / 5f) % 1, x = -1.6f + 0.8f * i;
                        Mesh q = m.transformed(o -> o.translate(x + 0.4f * sin(t + p * 5), -0.5f - 3.2f * p, -1.2f - 0.8f * p));
                        rune(q.mat(new Material(0, 0.1f, 0, 0)), i, 0.42f, 0.09f, Colors.fade(c, sin(p * Math.PI)));
                    }
                });
                aura(w, c, 3.6f, 0.10f);
            }
            case HOURGLASS -> {
                float p = (t * 0.12f) % 1, flip = p < 0.12f ? p / 0.12f : 1, run = Math.max(0, (p - 0.12f) / 0.88f);
                Consumer<org.joml.Matrix4f> turn = x -> x.rotateZ((float) Math.PI * flip * flip * (3 - 2 * flip));
                w.solid(m0 -> {
                    Mesh m = m0.transformed(turn);
                    kept(m, k, b -> {
                        for (int s : SIDES) {
                            b.mat(Material.GOLD).lathe(0, 0, s < 0 ? new float[][]{{0.01f, -3.0f}, {0.5f, -3.0f}, {1.7f, -2.75f}, {1.75f, -2.5f}, {1.5f, -2.3f}, {0.01f, -2.3f}} : new float[][]{{0.01f, 2.3f}, {1.5f, 2.3f}, {1.75f, 2.5f}, {1.7f, 2.75f}, {0.5f, 3.0f}, {0.01f, 3.0f}}, 26, GOLDEN);
                            b.mat(Material.GEM).sphere(0, s * 3.05f, 0, 0.36f, 10, c);
                        }
                        for (int i = 0; i < 4; i++) {
                            float a = TAU * (i + 0.5f) / 4, x = cos(a) * 1.5f, z = sin(a) * 1.5f;
                            b.mat(Material.GOLD).tube(new float[][]{{x, -2.4f, z, 0.15f}, {x * 1.04f, -1.2f, z * 1.04f, 0.2f}, {x * 0.96f, 0, z * 0.96f, 0.13f}, {x * 1.04f, 1.2f, z * 1.04f, 0.2f}, {x, 2.4f, z, 0.15f}}, 14, 7, OLD);
                        }
                    });
                    // The sand: what is left above, the thread, the heap. Turned half way round, "above" swaps.
                    int sand = Colors.lerp(0xFFFFD98A, c, 0.35f);
                    float left = 1 - run;
                    m.mat(new Material(0, 0.25f, 0.25f, 0.2f));
                    cone(m, 1.0f * (float) Math.cbrt(left), 0.15f, 0.15f + 1.7f * (float) Math.cbrt(left), sand);
                    if (run > 0 && run < 0.99f) {
                        m.tube(new float[][]{{0, 0.2f, 0, 0.05f}, {0, -2.0f, 0, 0.06f}}, 2, 5, sand);
                    }
                    cone(m, 1.15f * (float) Math.cbrt(Math.max(0.02f, run)), -2.25f + 1.3f * (float) Math.cbrt(run), -2.28f, sand);
                });
                w.glass(m0 -> m0.transformed(turn).mat(new Material(0, 1, 0.05f, 0.9f)).surface(24, 20, 0x4CDDF2FF, (u, v, o) -> {
                    float y = -2.3f + 4.6f * v, q = y / 2.3f, rr = 0.13f + 1.12f * (float) Math.pow(Math.max(0, sin(Math.min(1, Math.abs(q)) * 2.6)), 0.8);
                    o.set(cos(u * TAU) * rr, y, sin(u * TAU) * rr);
                }));
            }
            case SCARAB -> {
                float beat = sin(t * 22), open = 0.35f + 0.15f * sin(t * 1.1f);
                w.solid(m0 -> {
                    Mesh m = m0.transformed(x -> x.rotateX(1.05f).rotateY((float) Math.PI));
                    kept(m, k, b -> {
                        b.mat(Material.GOLD).ellipsoid(0, 0, 0.35f, 1.35f, 0.62f, 1.75f, 20, OLD);
                        b.ellipsoid(0, -0.1f, -1.55f, 1.15f, 0.62f, 0.75f, 18, GOLDEN);
                        b.ellipsoid(0, -0.05f, -2.3f, 0.7f, 0.42f, 0.5f, 14, OLD);
                        b.mat(Material.GEM).ellipsoid(0, -0.62f, -1.5f, 0.42f, 0.25f, 0.36f, 12, 0xFFE8364F);
                        for (int s : SIDES) {
                            b.sphere(s * 0.45f, -0.25f, -2.55f, 0.17f, 8, 0xFF101820);
                            b.mat(Material.GOLD);
                            for (int i = 0; i < 3; i++) {
                                float z = -1.4f + i * 1.15f;
                                b.tube(new float[][]{{s * 0.9f, 0.25f, z, 0.17f}, {s * 1.9f, 0.05f, z - 0.35f + 0.35f * i, 0.14f}, {s * 2.35f, 0.85f, z - 0.7f + 0.65f * i, 0.07f}}, 7, 6, OLD);
                            }
                            b.tube(new float[][]{{s * 0.35f, -0.1f, -2.65f, 0.1f}, {s * 0.8f, -0.4f, -3.2f, 0.08f}, {s * 0.6f, -0.6f, -3.7f, 0.05f}}, 6, 5, GOLDEN);
                            b.mat(Material.GEM);
                        }
                    });
                    for (int s : SIDES) { // wing cases of enamel, parted
                        Mesh q = m.transformed(x -> x.translate(s * 0.1f, -0.35f, -0.95f).rotateY(-s * open).rotateZ(s * open * 0.5f));
                        q.mat(new Material(0.1f, 0.6f, 0.08f, 0.4f)).surface(10, 12, (u, v) -> v > 0.93f || u < 0.06f || u > 0.94f ? GOLDEN : (int) (v * 8) % 2 == 0 ? c : Colors.darken(c, 0.28f), (u, v, o) -> {
                            float wd = 1.35f * (float) Math.sqrt(Math.max(0, sin(Math.PI * Math.min(1, 0.22 + 0.78 * v)))), x = u * wd;
                            o.set(s * x, -0.55f * (float) Math.sqrt(Math.max(0, 1 - x * x / 2.2f)) + 0.2f, 3.0f * v);
                        });
                    }
                });
                w.glass(m0 -> {
                    Mesh m = m0.transformed(x -> x.rotateX(1.05f).rotateY((float) Math.PI));
                    for (int s : SIDES) {
                        m.transformed(x -> x.translate(s * 0.4f, -0.4f, -0.5f).rotateY(-s * 0.95f).rotateZ(-s * (0.35f + 0.35f * beat))).mat(new Material(0, 0.9f, 0.25f, 0.9f)).surface(6, 8, 0x66CFF4FF, (u, v, o) ->
                                o.set(s * v * 3.6f, 0, (u - 0.3f) * 1.5f * sin(Math.PI * Math.min(1, 0.12f + 0.85f * v))));
                    }
                });
            }
            case COMPASS -> {
                w.solid(m0 -> {
                    Mesh m = m0.transformed(x -> x.rotateX(1.0f));
                    kept(m, k, b -> {
                        b.mat(Material.GOLD).lathe(0, 0, new float[][]{{0.01f, 0.75f}, {1.6f, 0.7f}, {2.15f, 0.4f}, {2.25f, 0.0f}, {2.2f, -0.3f}, {2.0f, -0.42f}, {1.85f, -0.3f}, {1.85f, -0.05f}, {1.85f, -0.05f}}, 34, GOLDEN);
                        b.mat(new Material(0, 0.35f, 0, 0.1f)).lathe(0, 0, new float[][]{{1.86f, -0.06f}, {0.01f, -0.06f}}, 34, 0xFFF6ECD2);
                        for (int i = 0; i < 24; i++) {
                            float a = TAU * i / 24, l = i % 6 == 0 ? 0.5f : 0.22f;
                            b.mat(Material.MATTE).capsule(cos(a) * 1.68f, -0.09f, sin(a) * 1.68f, cos(a) * (1.68f - l), -0.09f, sin(a) * (1.68f - l), i % 6 == 0 ? 0.07f : 0.035f, 4, 0xFF3A2C20);
                        }
                        for (int i = 0; i < 8; i++) { // the rose
                            float a = TAU * i / 8, l = i % 2 == 0 ? 1.1f : 0.6f, n = TAU / 16;
                            b.tri(0, -0.1f, 0, cos(a) * l, -0.08f, sin(a) * l, cos(a + n) * 0.28f, -0.1f, sin(a + n) * 0.28f, c, 1);
                            b.tri(0, -0.1f, 0, cos(a) * l, -0.08f, sin(a) * l, cos(a - n) * 0.28f, -0.1f, sin(a - n) * 0.28f, Colors.darken(c, 0.35f), 1);
                        }
                        b.mat(Material.GOLD).ellipsoid(0, 0.2f, 2.55f, 0.42f, 0.38f, 0.38f, 10, OLD);
                        b.surface(20, 7, GOLDEN, (u, v, o) -> o.set(cos(u * TAU) * (0.5f + 0.1f * cos(v * TAU)), 0.2f + sin(v * TAU) * 0.1f, 3.3f + sin(u * TAU) * (0.5f + 0.1f * cos(v * TAU))));
                    });
                    float a = 0.8f * sin(t * 0.7f) + 0.35f * sin(t * 2.9f) + t * 0.2f;
                    Mesh n = m.transformed(x -> x.translate(0, -0.22f, 0).rotateY(a));
                    n.mat(Material.STEEL);
                    for (int s : SIDES) {
                        n.tri(0.2f, 0, 0, 0, -0.09f, 0, 0, 0, s * 1.5f, s < 0 ? 0xFFE0333F : SILVER, 1);
                        n.tri(-0.2f, 0, 0, 0, -0.09f, 0, 0, 0, s * 1.5f, s < 0 ? 0xFFB0222E : 0xFF97A2AF, 1);
                    }
                    n.mat(Material.GOLD).sphere(0, -0.06f, 0, 0.17f, 9, GOLDEN);
                });
                w.glass(m0 -> m0.transformed(x -> x.rotateX(1.0f)).mat(new Material(0, 1, 0, 0.8f)).surface(24, 5, 0x30E8F6FF, (u, v, o) -> o.set(cos(u * TAU) * 1.9f * v, -0.38f - 0.35f * (1 - v * v), sin(u * TAU) * 1.9f * v)));
                aura(w, c, 3.4f, 0.09f);
            }
            case TABLET -> {
                w.solid(m -> {
                    kept(m, k, b -> {
                        float[][] slab = {{-1.7f, 2.6f}, {-1.85f, 0.8f}, {-1.75f, -1.6f}, {-1.3f, -2.5f}, {-0.2f, -2.85f}, {0.9f, -2.6f}, {1.35f, -1.9f}, {1.9f, -1.3f}, {1.75f, 0.6f}, {1.85f, 1.7f}, {1.1f, 2.1f}, {0.9f, 2.7f}};
                        b.mat(new Material(0, 0.18f, 0, 0.25f)).extrudeBevel(slab, -0.45f, 0.45f, 0.22f, 0xFF6E7684, 0xFF9098A8, 0xFF4E5562);
                        for (int i = 0; i < 9; i++) {
                            b.ellipsoid(-1.5f + 3.1f * ((i * 0.618f) % 1), -2.2f + 4.4f * ((i * 0.37f) % 1), i % 2 == 0 ? 0.42f : -0.42f, 0.35f, 0.28f, 0.1f, 8, i % 3 == 0 ? 0xFF5F8A4A : 0xFF7C8494);
                        }
                    });
                    for (int i = 0; i < 6; i++) {
                        float on = 0.55f + 0.45f * sin(t * 1.8f - i * 0.9f);
                        Mesh q = m.transformed(x -> x.translate(0, 0, -0.5f));
                        rune(q.transformed(o(i)), i, 0.55f, 0.09f, Material.GLOW, Colors.lerp(Colors.darken(c, 0.45f), Colors.lerp(c, 0xFFFFFFFF, 0.55f), on));
                    }
                });
                w.aura(m -> {
                    for (int i = 0; i < 6; i++) {
                        float on = 0.55f + 0.45f * sin(t * 1.8f - i * 0.9f);
                        m.mat(new Material(0, 0.2f, 0, 0)).transformed(o(i)).sphere(0, 0, -0.55f, 0.95f, 10, Colors.fade(c, 0.35f * on));
                    }
                });
            }
            case DAGGER -> {
                w.solid(m0 -> {
                    Mesh m = m0.transformed(x -> x.rotateZ(0.5f));
                    kept(m, k, b -> {
                        // A leaf blade with a ridge.
                        b.mat(Material.CHROME);
                        float[][] edge = {{0, 3.6f}, {0.42f, 2.7f}, {0.62f, 1.4f}, {0.48f, 0.2f}, {0.55f, -0.7f}};
                        for (int i = 0; i < 4; i++) {
                            float[] p = edge[i], q = edge[i + 1];
                            for (int s : SIDES) {
                                for (int z : SIDES) {
                                    b.quad(0, p[1], z * (i == 0 ? 0 : 0.17f), s * p[0], p[1], 0, s * q[0], q[1], 0, 0, q[1], z * 0.17f, s * z > 0 ? 0xFFE6EDF5 : 0xFFAAB6C4, 1);
                                }
                            }
                        }
                        b.mat(Material.GOLD).tube(new float[][]{{-1.5f, -0.35f, 0, 0.12f}, {-0.9f, -0.85f, 0, 0.24f}, {0, -0.9f, 0, 0.36f}, {0.9f, -0.85f, 0, 0.24f}, {1.5f, -0.35f, 0, 0.12f}}, 14, 8, GOLDEN);
                        for (int s : SIDES) {
                            b.sphere(s * 1.5f, -0.35f, 0, 0.22f, 9, GOLDEN);
                        }
                        b.mat(new Material(0, 0.4f, 0, 0.3f)).tube(new float[][]{{0, -1.0f, 0, 0.27f}, {0, -1.8f, 0, 0.32f}, {0, -2.6f, 0, 0.26f}}, 12, 9, (u, v) -> (int) (v * 12 + u * 2) % 2 == 0 ? 0xFF3A2230 : 0xFF5E3A4A);
                        b.mat(Material.GOLD).lathe(0, 0, new float[][]{{0.28f, -2.55f}, {0.5f, -2.7f}, {0.45f, -2.95f}, {0.2f, -3.05f}, {0.01f, -3.05f}}, 14, GOLDEN);
                        b.mat(Material.GEM).ellipsoid(0, -0.9f, -0.33f, 0.3f, 0.3f, 0.16f, 12, c);
                        b.ellipsoid(0, -0.9f, 0.33f, 0.3f, 0.3f, 0.16f, 12, c);
                        b.ellipsoid(0, -3.15f, 0, 0.28f, 0.28f, 0.28f, 10, c);
                    });
                    // Light running down the fuller.
                    float p = (t * 0.5f) % 1;
                    m.mat(Material.GLOW).capsule(0, 0.0f + 2.4f * p, 0, 0, 0.7f + 2.4f * p, 0, 0.19f * sin(p * Math.PI), 6, Colors.lerp(c, 0xFFFFFFFF, 0.6f));
                });
                w.aura(m -> m.transformed(x -> x.rotateZ(0.5f)).mat(new Material(0, 0.1f, 0, 0)).ellipsoid(0, 1.4f, 0, 1.4f, 3.0f, 1.0f, 12, Colors.fade(c, 0.22f)));
            }
            case AMULET -> {
                w.solid(m -> {
                    kept(m, k, b -> {
                        b.mat(Material.GOLD).surface(36, 8, GOLDEN, (u, v, o) -> o.set(cos(u * TAU) * (1.75f + 0.24f * cos(v * TAU)), 0.7f + sin(u * TAU) * (1.75f + 0.24f * cos(v * TAU)), 0.24f * sin(v * TAU)));
                        for (int i = 0; i < 12; i++) { // rays
                            float a = TAU * i / 12, l = i % 3 == 0 ? 0.95f : 0.5f;
                            b.tube(new float[][]{{cos(a) * 1.9f, 0.7f + sin(a) * 1.9f, 0, 0.2f}, {cos(a) * (2.0f + l), 0.7f + sin(a) * (2.0f + l), 0, 0.03f}}, 3, 7, i % 3 == 0 ? GOLDEN : OLD);
                        }
                        for (int i = 0; i < 4; i++) {
                            float a = TAU * (i + 0.5f) / 4;
                            b.capsule(cos(a) * 1.7f, 0.7f + sin(a) * 1.7f, 0, cos(a) * 1.0f, 0.7f + sin(a) * 1.0f, 0, 0.13f, 6, OLD);
                        }
                        for (int z : SIDES) { // a cut stone, both sides
                            b.mat(Material.GEM);
                            for (int i = 0; i < 8; i++) {
                                float a0 = TAU * i / 8, a1 = TAU * (i + 1) / 8;
                                b.quad(cos(a0) * 1.15f, 0.7f + sin(a0) * 1.15f, 0, cos(a1) * 1.15f, 0.7f + sin(a1) * 1.15f, 0, cos(a1) * 0.62f, 0.7f + sin(a1) * 0.62f, z * 0.5f, cos(a0) * 0.62f, 0.7f + sin(a0) * 0.62f, z * 0.5f, i % 2 == 0 ? c : Colors.brighten(c, 0.25f), 1);
                                b.tri(0, 0.7f, z * 0.56f, cos(a0) * 0.62f, 0.7f + sin(a0) * 0.62f, z * 0.5f, cos(a1) * 0.62f, 0.7f + sin(a1) * 0.62f, z * 0.5f, Colors.brighten(c, 0.4f), 1);
                            }
                        }
                        b.mat(Material.GOLD).sphere(0, -1.35f, 0, 0.3f, 10, GOLDEN);
                        for (int s : SIDES) { // chain
                            for (int i = 0; i < 7; i++) {
                                int link = i;
                                float f = i / 6f, x = s * (0.25f + 1.9f * sin(f * 1.5f)), y = -1.6f - 2.0f * f;
                                b.transformed(x0 -> x0.translate(x, y, 0).rotateZ(-s * (0.95f - 0.6f * f)).rotateY(link % 2 * 1.4f)).surface(12, 5, SILVER, (u, v, o) -> o.set(cos(u * TAU) * (0.16f + 0.05f * cos(v * TAU)), sin(u * TAU) * (0.26f + 0.05f * cos(v * TAU)), 0.05f * sin(v * TAU)));
                            }
                        }
                    });
                });
                w.aura(m -> m.mat(new Material(0, 0.25f, 0, 0)).sphere(0, 0.7f, 0, 2.2f, 14, Colors.fade(c, 0.28f + 0.12f * sin(t * 2.4f))));
            }
        }
    }

    private static Mesh.Surface pages(float lift) {
        return (u, v, o) -> o.set(0.05f + 3.05f * u, -2.15f + 4.3f * v, 0.18f - lift - 0.28f * sin(Math.min(1, u * 1.1f) * Math.PI * 0.9f));
    }

    private static Consumer<org.joml.Matrix4f> o(int i) {
        return x -> x.translate(i % 2 == 0 ? -0.75f : 0.7f, -1.55f + 1.45f * (i / 2) + (i % 2) * 0.25f, 0);
    }

    private static void cone(Mesh m, float r, float yTip, float yBase, int c) {
        m.surface(18, 4, c, (u, v, o) -> o.set(cos(u * TAU) * r * v, yTip + (yBase - yTip) * v, sin(u * TAU) * r * v));
        m.surface(18, 2, c, (u, v, o) -> o.set(cos(u * TAU) * r * v, yBase, sin(u * TAU) * r * v));
    }

    /** Six invented signs made of a few strokes. */
    private static final float[][] STROKES = {
        {0, -1, 0, 1, 0, -0.6f, 0.7f, 0, 0, 0.2f, 0.7f, 0.8f}, {-0.6f, 1, 0, -1, 0, -1, 0.6f, 1, -0.4f, 0.3f, 0.4f, 0.3f}, {-0.6f, -1, 0.6f, 0, 0.6f, 0, -0.6f, 1, -0.6f, -1, -0.6f, 1},
        {0, -1, 0, 1, -0.6f, -0.4f, 0, -1, 0.6f, -0.4f, 0, -1}, {-0.6f, -1, -0.6f, 1, 0.6f, -1, 0.6f, 1, -0.6f, -0.3f, 0.6f, 0.3f}, {-0.6f, 0, 0, -1, 0, -1, 0.6f, 0, 0.6f, 0, -0.3f, 1}
    };

    private static void rune(Mesh m, int which, float size, float r, int c) {
        float[] s = STROKES[which % STROKES.length];
        for (int i = 0; i < s.length; i += 4) {
            m.capsule(s[i] * size, s[i + 1] * size, 0, s[i + 2] * size, s[i + 3] * size, 0, r, 5, c);
        }
    }

    private static void rune(Mesh m, int which, float size, float r, Material mat, int c) {
        rune(m.mat(mat), which, size, r, c);
    }

    // ------------------------------------------------------------------ the simple shapes

    /** A glass ball with light moving inside it. */
    public static void orb(WearCanvas w, int c, float t, int seed) {
        int hot = Colors.lerp(c, 0xFFFFFFFF, 0.65f);
        w.solid(m -> m.mat(Material.GLOW).sphere(0, 0, 0, 0.62f + 0.06f * sin(t * 3 + seed), 12, hot));
        w.aura(m -> {
            for (int i = 0; i < 2; i++) {
                float f = i * (float) Math.PI;
                m.mat(new Material(0, 0.3f, 0, 0)).surface(18, 5, (u, v) -> Colors.fade(Colors.lerp(c, 0xFFFFFFFF, 0.25f), 0.5f * sin(u * Math.PI)), (u, v, o) -> {
                    float a = u * 5 + t * 2 + f + seed, y = (u - 0.5f) * 2.4f, r = 1.25f * (float) Math.sqrt(Math.max(0, 1 - y * y / 2.2f)) + 0.16f * cos(v * TAU);
                    o.set(cos(a) * r, y + 0.16f * sin(v * TAU), sin(a) * r);
                });
            }
            m.mat(new Material(0, 0.15f, 0, 0)).sphere(0, 0, 0, 3.0f, 14, Colors.fade(c, 0.10f));
        });
        w.glass(m -> m.mat(new Material(0, 1, 0.05f, 1)).sphere(0, 0, 0, 1.75f, 20, Colors.withAlpha(c, 0.42f)));
    }

    /** A cut stone: table, crown and pavilion. */
    public static void gem(WearCanvas w, int c, float t, int seed) {
        int sides = 6 + seed % 3;
        w.solid(m -> kept(m, "gem#" + c + sides, b -> {
            b.mat(new Material(0.3f, 1, 0.14f, 0.6f));
            for (int i = 0; i < sides; i++) {
                float a0 = TAU * i / sides, a1 = TAU * (i + 1) / sides, am = (a0 + a1) / 2;
                float x0 = cos(a0), z0 = sin(a0), x1 = cos(a1), z1 = sin(a1), xm = cos(am), zm = sin(am);
                int f = Colors.lerp(c, 0xFFFFFFFF, 0.12f + 0.14f * (i % 3)), d = Colors.darken(c, 0.12f + 0.16f * (i % 2));
                b.tri(0, -1.25f, 0, x0 * 1.05f, -1.25f, z0 * 1.05f, x1 * 1.05f, -1.25f, z1 * 1.05f, Colors.brighten(c, 0.35f), 1);
                b.tri(x0 * 1.05f, -1.25f, z0 * 1.05f, x1 * 1.05f, -1.25f, z1 * 1.05f, xm * 1.75f, -0.5f, zm * 1.75f, Colors.brighten(f, 0.15f), 1);
                b.tri(x0 * 1.05f, -1.25f, z0 * 1.05f, xm * 1.75f, -0.5f, zm * 1.75f, cos(a0 - (a1 - a0) / 2) * 1.75f, -0.5f, sin(a0 - (a1 - a0) / 2) * 1.75f, f, 1);
                float ap = am + (a1 - a0);
                b.tri(xm * 1.75f, -0.5f, zm * 1.75f, cos(ap) * 1.75f, -0.5f, sin(ap) * 1.75f, 0, 2.0f, 0, d, 1);
            }
        }));
        w.aura(m -> m.mat(new Material(0, 0.2f, 0, 0)).sphere(0, 0, 0, 2.9f, 12, Colors.fade(c, 0.18f + 0.06f * sin(t * 2 + seed))));
    }

    /** A little world: 0 rocky, 1 banded with rings, 2 ocean, 3 lava, 4 ice, 5 desert, 6 gas, 7 moon. */
    public static void planet(WearCanvas w, int which, float t) {
        int[][] tones = {{0xFF8A6A54, 0xFF4F3A30}, {0xFFE8C48A, 0xFFB98452}, {0xFF2F7FD0, 0xFF4FA85A}, {0xFF2A1A1A, 0xFFFF7A2A}, {0xFFDDF3FF, 0xFF8FC4E8}, {0xFFE0A055, 0xFFB56A30}, {0xFF8C7BE8, 0xFFE09AE0}, {0xFFC9CCD2, 0xFF8D929C}};
        int[] c = tones[which % 8];
        boolean bands = which == 1 || which == 6;
        float r = which == 7 ? 1.3f : bands ? 1.9f : 1.6f;
        w.solid(m -> kept(m, "planet" + which, b -> {
            b.mat(new Material(0, which == 2 || which == 4 ? 0.6f : 0.15f, which == 3 ? 0.3f : 0, 0.8f)).ellipsoid(0, 0, 0, r, r, r, 40, (u, v) -> {
                float n = bands ? 0.5f + 0.5f * sin(v * 26 + 1.2 * sin(u * TAU * 2) + 2 * sin(v * 9)) : WearPainter.fbm(8 + 3.2f * cos(u * TAU), v * 6 + 3.2f * sin(u * TAU) + which * 9, 4) * 2.6f - 0.8f;
                n = Math.max(0, Math.min(1, which == 2 || which == 3 ? (n - 0.45f) * 5 : n));
                return which == 2 && (v < 0.13f || v > 0.88f) ? 0xFFF4FAFF : Colors.lerp(c[0], c[1], n);
            });
            if (bands) {
                b.mat(new Material(0, 0.3f, 0.05f, 0.2f)).transformed(x -> x.rotateZ(0.35f)).surface(48, 8, (u, v) -> Colors.lerp(c[1], c[0], (int) (v * 8) % 2 == 0 ? 0.2f : 0.9f), (u, v, o) -> o.set(cos(u * TAU) * (2.4f + 1.1f * v), 0, sin(u * TAU) * (2.4f + 1.1f * v)));
            }
        }));
        int air = which == 3 ? 0xFFFF6A2A : which == 2 ? 0xFF6FC0FF : c[0];
        w.aura(m -> m.mat(new Material(0, 0.35f, 0, 0)).sphere(0, 0, 0, r * 1.45f, 14, Colors.fade(air, which == 7 ? 0.05f : 0.20f)));
    }

    /** A sword made of light. */
    public static void blade(WearCanvas w, int c, float t, int seed) {
        int hot = Colors.lerp(c, 0xFFFFFFFF, 0.6f);
        w.solid(m -> kept(m, "blade#" + c, b -> {
            b.mat(new Material(0.4f, 1, 0.55f, 0.8f));
            float[][] e = {{0, 5.4f}, {0.42f, 4.3f}, {0.5f, 0.4f}};
            for (int i = 0; i < 2; i++) {
                for (int s : SIDES) {
                    for (int z : SIDES) {
                        b.quad(0, e[i][1], z * (i == 0 ? 0 : 0.16f), s * e[i][0], e[i][1], 0, s * e[i + 1][0], e[i + 1][1], 0, 0, e[i + 1][1], z * 0.16f, s * z > 0 ? hot : c, 1);
                    }
                }
            }
            b.mat(Material.GOLD).tube(new float[][]{{-1.3f, 0.55f, 0, 0.12f}, {-0.6f, 0.2f, 0, 0.2f}, {0, 0.15f, 0, 0.28f}, {0.6f, 0.2f, 0, 0.2f}, {1.3f, 0.55f, 0, 0.12f}}, 10, 7, GOLDEN);
            b.mat(new Material(0, 0.4f, 0, 0.2f)).capsule(0, 0, 0, 0, -1.3f, 0, 0.2f, 8, 0xFF2A2230);
            b.mat(Material.GEM).sphere(0, -1.55f, 0, 0.32f, 10, c);
        }));
        w.aura(m -> m.mat(new Material(0, 0.1f, 0, 0)).ellipsoid(0, 2.9f, 0, 1.1f, 3.4f, 0.8f, 12, Colors.fade(c, 0.32f + 0.08f * sin(t * 4 + seed))));
    }
}
