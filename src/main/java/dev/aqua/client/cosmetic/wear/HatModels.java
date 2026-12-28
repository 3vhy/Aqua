package dev.aqua.client.cosmetic.wear;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Hats, in head space (pixels; the head is x and z -4..4, y -8..0, the face looks towards -z). Crowns are
 * rounded squares, so they really fit a square head. Parts that do not move are built once and kept.
 */
public final class HatModels {
    private HatModels() {}

    public enum Design {
        GLOW_CONE, TOP_HAT, CROWN, WITCH, HORNS, CAT_EARS, STRAW, BEANIE, TRICORN, COWBOY, FLOWERS, HEADPHONES, VIKING, BUNNY, ANTLERS, PROPELLER, KABUTO
    }

    private static final int[] SIDES = {-1, 1};
    private static final float TAU = (float) (Math.PI * 2);
    private static final Material FELT = new Material(0, 0.08f, 0, 0.55f);
    private static final Material SATIN = new Material(0, 0.62f, 0, 0.35f);
    private static final Material GOLD = Material.GOLD;
    private static final int GOLDEN = 0xFFF0BE4A, STEEL = 0xFFB9C3CF, BONE = 0xFFEFE3C8;

    private static final Map<String, BakedMesh> KEPT = new ConcurrentHashMap<>();

    private static void kept(Mesh m, String key, Consumer<Mesh> build) {
        if (KEPT.size() > 64) {
            KEPT.clear(); // someone is dragging a colour slider
        }
        KEPT.computeIfAbsent(key, k -> BakedMesh.of(build)).draw(m);
    }

    /** Distance from the middle of a rounded square of half width 1; n = 2 is a circle. */
    private static float square(float angle, float n) {
        if (n <= 2.01f) {
            return 1;
        }
        double c = Math.abs(Math.cos(angle)), s = Math.abs(Math.sin(angle));
        return (float) Math.pow(Math.pow(c, n) + Math.pow(s, n), -1 / n);
    }

    /** Where a point of a turned shape goes: angle, height along the profile. */
    @FunctionalInterface
    interface Bend {
        void at(float angle, float v, org.joml.Vector3f p);
    }

    /** A turned shape over a square-ish head: rows of {radius, y, squareness}, smoothly joined. */
    private static Mesh.Surface turned(float[][] rows, Bend bend) {
        return (u, v, o) -> {
            float a = u * TAU;
            float[] r = at(rows, v);
            float k = r[0] * square(a, r[2]);
            o.set((float) Math.cos(a) * k, r[1], (float) Math.sin(a) * k);
            if (bend != null) {
                bend.at(a, v, o);
            }
        };
    }

    private static float[] at(float[][] rows, float v) {
        float t = Math.max(0, Math.min(1, v)) * (rows.length - 1);
        int i = Math.min(rows.length - 2, (int) t);
        float f = t - i;
        float[] a = rows[Math.max(0, i - 1)], b = rows[i], c = rows[i + 1], d = rows[Math.min(rows.length - 1, i + 2)];
        float[] o = new float[3];
        for (int k = 0; k < 3; k++) {
            float m0 = (c[k] - a[k]) * 0.5f, m1 = (d[k] - b[k]) * 0.5f;
            // Keeps hard corners where two rows are the same.
            float f2 = f * f, f3 = f2 * f;
            o[k] = (2 * f3 - 3 * f2 + 1) * b[k] + (f3 - 2 * f2 + f) * m0 + (3 * f2 - 2 * f3) * c[k] + (f3 - f2) * m1;
        }
        return o;
    }

    private static float mirror(float u) {
        return Math.abs(2 * u - 1);
    }

    private static float twitch(float t, float seed) {
        float p = (t + seed) % 4.7f;
        return p < 0.32f ? (float) Math.sin(p / 0.32f * Math.PI * 2) * (1 - p / 0.32f) : 0;
    }

    /**
     * @param c    the chosen colour
     * @param glow whether trims shine
     */
    public static void draw(WearCanvas w, Design d, int c, boolean glow, WearMotion mo) {
        float t = mo.time();
        String k = d + "#" + Integer.toHexString(c) + glow;
        switch (d) {
            case GLOW_CONE -> cone(w, k, c, glow, t);
            case TOP_HAT -> w.solid(m -> kept(m, k, b -> topHat(b, c, glow)));
            case CROWN -> {
                w.solid(m -> kept(m, k, b -> crown(b, c)));
                if (glow) {
                    w.aura(m -> m.mat(new Material(0, 0.2f, 0, 0)).ellipsoid(0, -11.1f, -5.0f, 1.9f, 1.9f, 1.4f, 12, Colors.fade(c, 0.35f + 0.1f * (float) Math.sin(t * 2.2f))));
                }
            }
            case WITCH -> {
                w.solid(m -> kept(m, k, b -> witch(b, c, glow)));
                if (glow) {
                    w.aura(m -> {
                        for (int i = 0; i < 7; i++) {
                            float a = i * 0.9f + t * 0.35f, p = (t * 0.22f + i * 0.143f) % 1;
                            m.mat(new Material(0, 0.3f, 0, 0)).ellipsoid((float) Math.cos(a) * (6 - 3 * p), -9 - 8 * p, (float) Math.sin(a) * (6 - 3 * p), 0.42f, 0.42f, 0.42f, 8,
                                    Colors.fade(c, 0.9f * (float) Math.sin(p * Math.PI)));
                        }
                    });
                }
            }
            case HORNS -> {
                w.solid(m -> kept(m, k, b -> horns(b, c)));
                if (glow) {
                    w.aura(m -> {
                        for (int s : SIDES) {
                            m.mat(new Material(0, 0.2f, 0, 0)).tube(new float[][]{{s * 5.6f, -12.5f, 0.2f, 0.9f}, {s * 5.5f, -14.6f, -0.8f, 0.8f}, {s * 4.6f, -16.4f, -1.6f, 0.4f}}, 6, 8,
                                    Colors.fade(Colors.lerp(c, 0xFFFF5A2A, 0.6f), 0.30f + 0.08f * (float) Math.sin(t * 3)));
                        }
                    });
                }
            }
            case CAT_EARS -> ears(w, k, c, t, mo, false);
            case BUNNY -> ears(w, k, c, t, mo, true);
            case STRAW -> straw(w, k, c);
            case BEANIE -> beanie(w, k, c, t, mo);
            case TRICORN -> tricorn(w, k, c, t);
            case COWBOY -> cowboy(w, k, c);
            case FLOWERS -> flowers(w, k, c, t);
            case HEADPHONES -> headphones(w, k, c, glow, t);
            case VIKING -> viking(w, k, c);
            case ANTLERS -> antlers(w, k, c, glow, t);
            case PROPELLER -> propeller(w, k, c, t, mo);
            case KABUTO -> kabuto(w, k, c, glow);
        }
    }

    // ------------------------------------------------------------------ the original six

    private static void cone(WearCanvas w, String k, int c, boolean glow, float t) {
        int hot = Colors.lerp(c, 0xFFFFFFFF, 0.55f);
        w.solid(m -> kept(m, k, b -> {
            b.mat(glow ? Material.GLOW : Material.GEM);
            b.surface(56, 6, hot, (u, v, o) -> ring(o, u, v, 8.6f, -8.9f, 0.24f));
            b.surface(40, 5, Colors.lerp(c, 0xFFFFFFFF, 0.3f), (u, v, o) -> ring(o, u, v, 5.3f, -11.35f, 0.10f));
            b.surface(28, 5, Colors.lerp(c, 0xFFFFFFFF, 0.3f), (u, v, o) -> ring(o, u, v, 2.6f, -13.35f, 0.09f));
            for (int i = 0; i < 12; i++) {
                float a = TAU * i / 12, x = (float) Math.cos(a), z = (float) Math.sin(a);
                b.tube(new float[][]{{x * 8.5f, -8.95f, z * 8.5f, 0.10f}, {x * 5.3f, -11.35f, z * 5.3f, 0.09f}, {x * 2.6f, -13.35f, z * 2.6f, 0.08f}, {x * 0.2f, -14.9f, z * 0.2f, 0.07f}}, 6, 5, Colors.lerp(c, 0xFFFFFFFF, 0.2f));
            }
            b.mat(Material.GOLD).lathe(0, 0, new float[][]{{0, -16.6f}, {0.22f, -16.2f}, {0.5f, -15.6f}, {0.3f, -15.2f}, {0.75f, -14.75f}, {0.9f, -14.4f}}, 14, GOLDEN);
        }));
        w.glass(m -> m.mat(new Material(0, 0.9f, 0.45f, 0.9f)).surface(48, 8, (u, v) -> Colors.withAlpha(Colors.lerp(Colors.brighten(c, 0.25f), c, v), 0.42f + 0.22f * v),
                turned(new float[][]{{0.3f, -14.7f, 2}, {2.6f, -13.3f, 2}, {5.3f, -11.3f, 2}, {8.55f, -8.9f, 2}}, null)));
        if (glow) {
            w.aura(m -> {
                m.mat(new Material(0, 0.1f, 0, 0)).surface(48, 8, Colors.fade(c, 0.34f + 0.06f * (float) Math.sin(t * 2)), (u, v, o) -> ring(o, u, v, 8.6f, -8.9f, 1.15f));
                // Sparks running round the rim.
                for (int i = 0; i < 3; i++) {
                    float a = t * 1.1f + i * TAU / 3;
                    m.ellipsoid((float) Math.cos(a) * 8.6f, -8.9f, (float) Math.sin(a) * 8.6f, 0.9f, 0.9f, 0.9f, 10, Colors.fade(hot, 0.8f));
                }
            });
        }
    }

    private static void ring(org.joml.Vector3f o, float u, float v, float R, float y, float r) {
        float a = u * TAU, b = v * TAU, q = R + r * (float) Math.cos(b);
        o.set((float) Math.cos(a) * q, y + r * (float) Math.sin(b), (float) Math.sin(a) * q);
    }

    /** A brim with thickness: rolls up by {@code roll} at the sides (+x and -x). */
    private static void brim(Mesh m, float inner, float outer, float y, float thick, float roll, float dip, int c) {
        Bend bend = (a, v, p) -> {
            float r = (float) Math.hypot(p.x, p.z), f = Math.max(0, (r - inner) / (outer - inner));
            float side = (float) (Math.cos(a) * Math.cos(a));
            p.y += -roll * f * f * side + dip * f * f * (1 - side);
        };
        m.surface(56, 12, c, turned(new float[][]{{inner, y, 4}, {inner + (outer - inner) * 0.35f, y - 0.05f, 3}, {outer * 0.93f, y, 2.3f}, {outer, y + 0.02f, 2.1f}, {outer + 0.12f, y + thick * 0.5f, 2.1f}, {outer, y + thick, 2.1f}, {outer * 0.9f, y + thick, 2.3f}, {inner, y + thick, 4}}, bend));
    }

    private static void topHat(Mesh m, int c, boolean glow) {
        int silk = 0xFF17181D;
        m.mat(SATIN);
        m.surface(48, 26, silk, turned(new float[][]{{4.75f, -7.6f, 4}, {4.6f, -9.4f, 3.6f}, {4.45f, -12f, 3.0f}, {4.75f, -15f, 2.6f}, {5.15f, -16.9f, 2.4f}, {5.05f, -17.35f, 2.4f}, {4.4f, -17.4f, 2.4f}, {2.2f, -17.15f, 2.2f}, {0.01f, -17.1f, 2}}, null));
        brim(m, 4.6f, 7.4f, -7.95f, 0.38f, 1.35f, 0.25f, silk);
        m.surface(56, 6, 0xFF2A2C34, (u, v, o) -> {
            float a = u * TAU, side = (float) (Math.cos(a) * Math.cos(a)), b = v * TAU, R = 7.45f + 0.24f * (float) Math.cos(b);
            float s = square(a, 2.1f);
            o.set((float) Math.cos(a) * R * s, -7.76f - 1.35f * side + 0.25f * (1 - side) + 0.24f * (float) Math.sin(b), (float) Math.sin(a) * R * s);
        });
        // Ribbon, bow and a jewelled pin.
        m.mat(glow ? SATIN.withEmissive(0.35f) : SATIN);
        m.surface(48, 5, c, turned(new float[][]{{4.86f, -8.5f, 3.8f}, {4.92f, -8.65f, 3.7f}, {4.74f, -9.7f, 3.5f}, {4.64f, -10.6f, 3.3f}, {4.52f, -10.75f, 3.2f}}, null));
        for (int s : SIDES) {
            m.ellipsoid(-4.95f, -9.6f, s * 1.05f, 0.35f, 0.62f, 1.0f, 12, c);
            m.tube(new float[][]{{-4.95f, -9.4f, s * 0.3f, 0.3f}, {-5.15f, -8.6f, s * 0.9f, 0.34f}, {-5.1f, -8.0f, s * 1.3f, 0.2f}}, 5, 7, Colors.darken(c, 0.12f));
        }
        m.ellipsoid(-5.05f, -9.6f, 0, 0.42f, 0.5f, 0.42f, 10, Colors.darken(c, 0.15f));
        m.mat(GOLD).ellipsoid(2.0f, -9.65f, -4.78f, 0.72f, 0.72f, 0.3f, 16, GOLDEN);
        m.mat(Material.GEM).ellipsoid(2.0f, -9.65f, -5.0f, 0.46f, 0.46f, 0.28f, 14, c);
    }

    private static void crown(Mesh m, int c) {
        // Velvet cap, seen between the points.
        m.mat(FELT).surface(32, 8, Colors.darken(Colors.lerp(c, 0xFF7A1030, 0.35f), 0.35f), turned(new float[][]{{4.5f, -8.2f, 4}, {4.45f, -9.8f, 3.6f}, {3.6f, -11.0f, 3}, {0.01f, -11.4f, 2}}, null));
        m.mat(GOLD);
        int points = 8;
        for (int side = 0; side < 2; side++) {
            float off = side == 0 ? 0.16f : -0.16f;
            m.surface(128, 9, (u, v) -> Colors.lerp(0xFFD9982C, 0xFFFFD873, v), (u, v, o) -> {
                float a = u * TAU, p = u * points;
                float f = Math.abs(p - Math.round(p)) * 2; // 0 at a point, 1 between
                boolean tall = Math.floorMod(Math.round(p), 2) == 0;
                float top = 10.4f + (tall ? 3.3f : 2.1f) * (float) Math.pow(1 - f, 1.35) + 0.35f * (float) Math.exp(-f * f * 60);
                float y = 7.6f + (top - 7.6f) * v, r = 4.75f + off + 0.55f * v * v + (v < 0.1f ? 0.05f : 0);
                float q = square(a, 4 - 1.4f * v);
                o.set((float) Math.cos(a) * r * q, -y, (float) Math.sin(a) * r * q);
            });
        }
        for (float[] e : new float[][]{{7.65f, 0.30f}, {10.25f, 0.16f}}) {
            m.surface(56, 7, GOLDEN, (u, v, o) -> {
                float a = u * TAU, b = v * TAU, R = 4.88f + (e[0] > 8 ? 0.1f : 0) + e[1] * (float) Math.cos(b), q = square(a, 3.9f);
                o.set((float) Math.cos(a) * R * q, -e[0] + e[1] * (float) Math.sin(b), (float) Math.sin(a) * R * q);
            });
        }
        int[] gems = {c, 0xFFF4F8FF, 0xFFD8203F, 0xFFF4F8FF};
        for (int i = 0; i < points; i++) {
            float a = TAU * i / points;
            boolean tall = i % 2 == 0;
            float top = tall ? 13.95f : 12.75f, R = 5.35f * square(a, 2.6f), x = (float) Math.cos(a), z = (float) Math.sin(a);
            m.mat(tall ? new Material(0.2f, 1, 0.05f, 0.7f) : GOLD).sphere(x * R, -top - 0.35f, z * R, tall ? 0.55f : 0.42f, 12, tall ? 0xFFFDF8F0 : GOLDEN);
            float q = 5.0f * square(a, 3.8f);
            m.mat(GOLD).ellipsoid(x * q, -8.95f, z * q, 0.78f, 0.78f, 0.78f, 12, 0xFFC98A22);
            m.mat(Material.GEM).ellipsoid(x * (q + 0.32f), -8.95f, z * (q + 0.32f), 0.58f, 0.62f, 0.58f, 14, gems[i % 4]);
        }
        // The great stone at the front.
        m.mat(GOLD).ellipsoid(0, -11.1f, -4.98f, 1.05f, 1.35f, 0.4f, 20, 0xFFD9982C);
        m.mat(Material.GEM).surface(8, 5, (u, v) -> Colors.lerp(Colors.brighten(c, 0.45f), Colors.darken(c, 0.2f), v), (u, v, o) -> {
            float a = u * TAU, r = (float) Math.sin(Math.min(1, v) * Math.PI / 2);
            o.set((float) Math.cos(a) * 0.82f * r, -11.1f + (float) Math.sin(a) * 1.1f * r, -5.75f + 0.55f * r * r);
        });
    }

    private static void witch(Mesh m, int c, boolean glow) {
        int cloth = 0xFF2C2146, dark = 0xFF1C1430;
        m.mat(FELT);
        Bend slouch = (a, v, p) -> {
            // Crumpled folds, then the tip bends back and to the side.
            float h = Math.max(0, (-p.y - 8.5f) / 11f);
            float fold = 0.20f * (float) Math.sin(h * 26 + a) * Math.max(0, Math.min(1, h * 5 - 0.9f)) * (1 - h * 0.6f);
            float r = 1 + fold * 0.35f;
            p.x = p.x * r + 3.4f * h * h * h;
            p.z = p.z * r + 4.6f * h * h;
            p.y += 2.8f * (float) Math.pow(h, 4) + 0.25f * (float) Math.sin(a * 2 + h * 9) * h;
        };
        m.surface(44, 40, (u, v) -> Colors.lerp(cloth, dark, 0.5f + 0.5f * (float) Math.sin(v * 24 + u * 6)), turned(new float[][]{{4.9f, -7.6f, 3.6f}, {4.65f, -9.6f, 3.0f}, {3.7f, -12.4f, 2.2f}, {2.6f, -15.4f, 2}, {1.5f, -18.2f, 2}, {0.6f, -20.4f, 2}, {0.01f, -21.2f, 2}}, slouch));
        for (float th : new float[]{0, 0.34f}) {
            m.surface(72, 9, th == 0 ? cloth : dark, (u, v, o) -> {
                float a = u * TAU, r = 4.6f + 5.4f * v, q = square(a, 4 - 1.9f * v);
                float wave = v * v * (0.75f * (float) Math.sin(a * 3 + 0.6f) + 0.35f * (float) Math.sin(a * 5 + 2));
                o.set((float) Math.cos(a) * r * q, -7.95f + th + wave + 0.35f * v, (float) Math.sin(a) * r * q);
            });
        }
        m.mat(new Material(0, 0.3f, 0, 0.3f)).surface(90, 6, 0xFF4A3A70, (u, v, o) -> {
            float a = u * TAU, b = v * TAU, R = 10.0f + 0.24f * (float) Math.cos(b), q = square(a, 2.1f);
            float wave = 0.75f * (float) Math.sin(a * 3 + 0.6f) + 0.35f * (float) Math.sin(a * 5 + 2);
            o.set((float) Math.cos(a) * R * q, -7.45f + wave + 0.24f * (float) Math.sin(b), (float) Math.sin(a) * R * q);
        });
        m.mat(glow ? SATIN.withEmissive(0.4f) : SATIN).surface(44, 5, c, turned(new float[][]{{4.98f, -8.2f, 3.6f}, {5.05f, -8.4f, 3.5f}, {4.85f, -9.3f, 3.2f}, {4.62f, -10.2f, 3}, {4.5f, -10.3f, 2.9f}}, (a, v, p) -> p.z += 0.12f));
        float[][] buckle = {{-1.25f, -10.5f}, {1.25f, -10.5f}, {1.25f, -8.1f}, {-1.25f, -8.1f}};
        m.mat(GOLD);
        for (int i = 0; i < 4; i++) {
            float[] p = buckle[i], q = buckle[(i + 1) % 4];
            m.capsule(p[0], p[1], -5.12f + (p[1] < -9 ? 0.35f : 0), q[0], q[1], -5.12f + (q[1] < -9 ? 0.35f : 0), 0.27f, 7, GOLDEN);
        }
        m.capsule(-1.2f, -9.3f, -5.05f, 0.5f, -9.3f, -5.1f, 0.18f, 6, GOLDEN);
        // A sewn patch and a hanging star.
        m.mat(FELT).ellipsoid(3.3f, -12.0f, -1.7f, 0.5f, 1.0f, 1.0f, 10, 0xFF6A4A8C);
        m.mat(GOLD).tube(new float[][]{{3.4f, -18.0f, 4.7f, 0.06f}, {3.6f, -16.9f, 5.2f, 0.06f}, {3.6f, -15.9f, 5.2f, 0.06f}}, 4, 4, GOLDEN);
        m.transformed(x -> x.translate(3.6f, -15.2f, 5.2f)).extrudeBevel(starShape(0.95f, 5), -0.18f, 0.18f, 0.12f, GOLDEN, 0xFFFFE08A, 0xFFB57A1E);
    }

    static float[][] starShape(float r, int n) {
        float[][] o = new float[n * 2][];
        for (int i = 0; i < n * 2; i++) {
            double a = Math.PI * i / n;
            float q = i % 2 == 0 ? r : r * 0.48f;
            o[i] = new float[]{(float) Math.sin(a) * q, -(float) Math.cos(a) * q};
        }
        return o;
    }

    private static void horns(Mesh m, int c) {
        int base = Colors.lerp(c, 0xFF6A1020, 0.75f), tip = 0xFF1C0A0E;
        for (int s : SIDES) {
            float[][] path = {{s * 2.7f, -7.2f, -1.6f, 1.45f}, {s * 3.6f, -9.0f, -1.2f, 1.35f}, {s * 5.1f, -10.9f, -0.3f, 1.12f}, {s * 5.75f, -13.0f, 0.1f, 0.82f}, {s * 5.4f, -15.1f, -0.8f, 0.45f}, {s * 4.5f, -16.7f, -1.9f, 0.06f}};
            // Growth rings: the radius swells and pinches along the horn.
            int n = 40;
            float[][] fine = new float[n + 1][];
            for (int i = 0; i <= n; i++) {
                float v = (float) i / n;
                fine[i] = Mesh.spline(path, v);
                float saw = (v * 12) % 1;
                fine[i][3] *= 1 + 0.13f * (0.5f - saw) * (1 - v * v);
            }
            m.mat(new Material(0, 0.6f, 0, 0.35f)).tube(fine, n, 14, (u, v) -> Colors.lerp(Colors.lerp(Colors.darken(base, 0.35f), base, Math.min(1, v * 3)), tip, (float) Math.pow(v, 1.7)));
            m.mat(Material.SKIN).ellipsoid(s * 2.75f, -7.9f, -1.6f, 1.9f, 0.55f, 1.8f, 16, Colors.darken(base, 0.45f));
        }
    }

    private static void ears(WearCanvas w, String k, int c, float t, WearMotion mo, boolean bunny) {
        int fur = c, in = Colors.lerp(0xFFF7A8C6, c, 0.12f);
        w.solid(m -> kept(m, k, b -> {
            // Headband.
            b.mat(FELT).surface(28, 8, Colors.darken(fur, 0.12f), (u, v, o) -> {
                float a = (float) Math.PI * (0.02f + 0.96f * u), q = square(a, 8f), z = (v - 0.5f) * 2;
                float bulge = 0.35f * (float) Math.sqrt(Math.max(0, 1 - z * z));
                o.set((float) Math.cos(a) * (4.5f + bulge) * q, -4.1f - (float) Math.sin(a) * (4.5f + bulge) * q, 0.2f + z * 0.7f);
            });
        }));
        float run = Math.min(1, Math.abs(mo.forward) / 6f);
        for (int s : SIDES) {
            float tw = twitch(t, s * 1.3f + 2);
            float lean = bunny ? s * (9 + 4 * tw) : s * (14 + 10 * tw);
            float back = bunny ? 6 + 26 * run + 2 * (float) Math.sin(t * 1.7f + s) : 4 + 16 * run;
            Consumer<org.joml.Matrix4f> place = x -> x.translate(s * (bunny ? 1.9f : 2.75f), -8.3f, 0.2f)
                    .rotateZ((float) Math.toRadians(lean)).rotateX((float) Math.toRadians(-back)).rotateY((float) Math.toRadians(-s * 12));
            float h = bunny ? 9.2f : 4.9f, wide = bunny ? 1.75f : 2.45f;
            Mesh.Surface outer = (u, v, o) -> earShape(o, u, v, h, wide, bunny, 0, mo.up, s);
            w.cutout(WearTex.FUR, m -> m.transformed(place).surface(false, 0.1f, 0, 0.6f).sheet(18, 16, 0, 0, 1, 2, (u, v) -> Colors.brighten(fur, 0.1f + 0.15f * v), outer));
            w.solid(m -> m.transformed(place).mat(new Material(0, 0.25f, 0.08f, 0.5f)).surface(10, 12, (u, v) -> Colors.lerp(Colors.darken(in, 0.25f), Colors.brighten(in, 0.15f), v),
                    (u, v, o) -> {
                        float q = earWidth(v, bunny) * wide * 0.66f, x = (u - 0.5f) * 2;
                        float vv = 0.06f + 0.80f * v;
                        earBend(o.set(x * q, -vv * h, -0.66f + 0.10f * (1 - x * x)), vv, bunny, mo.up, s);
                    }));
        }
    }

    private static float earWidth(float v, boolean bunny) {
        v = Math.max(0, Math.min(1, v));
        return bunny ? (float) Math.pow(Math.max(0, Math.sin(Math.PI * Math.min(1, 0.13 + 0.87 * v))), 0.6) * (0.72f + 0.35f * v)
                : (float) (Math.pow(1 - v, 0.72) * (1 + 0.35 * v));
    }

    /** A closed, rounded ear, hollowed at the front. */
    private static void earShape(org.joml.Vector3f o, float u, float v, float h, float wide, boolean bunny, float grow, float up, int s) {
        float a = u * TAU, q = earWidth(v, bunny) * wide;
        float x = (float) Math.cos(a) * q, z = (float) Math.sin(a) * Math.min(0.75f, q * 0.55f + 0.02f);
        if (z < 0) {
            z *= 0.62f;
        }
        earBend(o.set(x, -v * h, z), v, bunny, up, s);
    }

    private static void earBend(org.joml.Vector3f o, float v, boolean bunny, float up, int s) {
        if (bunny) {
            o.z += 1.5f * v * v;
            if (s > 0 && v > 0.55f) {
                // One ear flops over.
                float f = (v - 0.55f) / 0.45f;
                o.y += 3.4f * f * f;
                o.z -= 3.0f * f * (1.1f - 0.4f * f);
            }
            o.y -= Math.max(-1.5f, Math.min(1.5f, -up * 0.12f)) * v * v;
        } else {
            o.z += 0.7f * v * v;
        }
    }

    // ------------------------------------------------------------------ new hats

    private static void straw(WearCanvas w, String k, int c) {
        int straw = 0xFFF0CE86;
        w.cutout(WearTex.STRAW, m -> {
            m.surface(false, 0.25f, 0, 0.3f);
            m.sheet(40, 16, 0, 0, 3, 1.5f, (u, v) -> straw, turned(new float[][]{{4.95f, -7.4f, 4}, {4.8f, -9.2f, 3.4f}, {4.35f, -11.0f, 2.7f}, {3.1f, -12.2f, 2.3f}, {0.01f, -12.5f, 2}}, null));
            for (float th : new float[]{0, 0.3f}) {
                m.sheet(60, 8, 0, 0, 5, 1f, (u, v) -> Colors.lerp(Colors.darken(straw, 0.10f), straw, v), (u, v, o) -> {
                    float a = u * TAU, r = 4.7f + 4.9f * v, q = square(a, 4 - 1.9f * Math.min(1, v * 1.3f));
                    o.set((float) Math.cos(a) * r * q, -7.9f + th + v * v * (0.35f + 0.55f * (float) Math.sin(a * 2 + 0.8f) + 0.2f * (float) Math.sin(a * 5)), (float) Math.sin(a) * r * q);
                });
            }
        });
        w.solid(m -> kept(m, k, b -> {
            b.mat(new Material(0, 0.2f, 0, 0.3f)).surface(80, 6, 0xFFD9B066, (u, v, o) -> {
                float a = u * TAU, e = v * TAU, R = 9.62f + 0.24f * (float) Math.cos(e), q = square(a, 2.1f);
                o.set((float) Math.cos(a) * R * q, -7.4f + 0.55f * (float) Math.sin(a * 2 + 0.8f) + 0.2f * (float) Math.sin(a * 5) + 0.24f * (float) Math.sin(e), (float) Math.sin(a) * R * q);
            });
            b.mat(SATIN).surface(40, 5, c, turned(new float[][]{{5.02f, -8.0f, 3.9f}, {5.06f, -8.15f, 3.8f}, {4.98f, -8.9f, 3.6f}, {4.9f, -9.6f, 3.4f}, {4.78f, -9.72f, 3.3f}}, null));
            for (int s : SIDES) {
                b.tube(new float[][]{{0.2f * s, -8.8f, 5.0f, 0.3f}, {1.0f * s, -8.2f, 5.7f, 0.5f}, {1.5f * s, -6.6f, 7.0f, 0.55f}, {1.9f * s, -5.2f, 8.2f, 0.3f}}, 8, 8, Colors.darken(c, 0.08f));
            }
            b.ellipsoid(0, -8.8f, 5.15f, 0.65f, 0.6f, 0.5f, 12, c);
        }));
    }

    private static void beanie(WearCanvas w, String k, int c, float t, WearMotion mo) {
        int fold = Colors.brighten(c, 0.14f), light = 0xFFF6F1E8;
        w.cutout(WearTex.KNIT, m -> {
            m.surface(false, 0.05f, 0, 0.55f);
            m.sheet(40, 14, 0, 0, 6, 2.4f, (u, v) -> v > 0.32f && v < 0.44f ? light : c, turned(new float[][]{{4.72f, -5.6f, 7f}, {4.9f, -8.6f, 6.5f}, {4.6f, -10.2f, 3.3f}, {3.3f, -11.7f, 2.5f}, {0.01f, -12.5f, 2}}, null));
            m.sheet(40, 8, 0, 0, 7, 1.2f, (u, v) -> fold, turned(new float[][]{{4.9f, -7.9f, 7}, {5.35f, -7.8f, 6.5f}, {5.5f, -6.6f, 6f}, {5.35f, -5.35f, 6.5f}, {4.75f, -5.3f, 7f}}, null));
        });
        // The bobble has a life of its own.
        float sx = Math.max(-0.8f, Math.min(0.8f, -mo.turn * 0.003f)) + 0.06f * (float) Math.sin(t * 2), sz = Math.max(-0.9f, Math.min(0.9f, mo.forward * 0.09f)), sy = Math.max(-0.5f, Math.min(0.7f, -mo.up * 0.06f));
        w.cutout(WearTex.FUR, m -> {
            m.surface(false, 0.02f, 0, 0.75f);
            m.sheet(26, 18, 0, 0, 1.5f, 1, (u, v) -> light, (u, v, o) -> {
                float a = u * TAU, b = v * (float) Math.PI, r = 1.8f + 0.2f * (float) (Math.sin(a * 13 + b * 5) * Math.sin(b * 17 - a * 6) * Math.sin(b));
                o.set(sx + r * (float) (Math.sin(b) * Math.cos(a)), -13.5f - sy - r * (float) Math.cos(b), sz + r * (float) (Math.sin(b) * Math.sin(a)));
            });
        });
    }

    private static void tricorn(WearCanvas w, String k, int c, float t) {
        int felt = 0xFF2B2320;
        w.solid(m -> kept(m, k, b -> {
            b.mat(FELT).surface(40, 14, felt, turned(new float[][]{{4.8f, -7.4f, 4}, {4.7f, -9.2f, 3.4f}, {4.2f, -10.9f, 2.7f}, {2.8f, -11.9f, 2.2f}, {0.01f, -12.1f, 2}}, null));
            for (float th : new float[]{0, 0.4f}) {
                b.surface(96, 10, (u, v) -> Colors.lerp(felt, Colors.brighten(felt, 0.10f), v), (u, v, o) -> cocked(o, u, v, th));
            }
            // Gold braid along the edge.
            b.mat(GOLD).surface(120, 6, GOLDEN, (u, v, o) -> {
                cocked(o, u, 1, 0.2f);
                float e = v * TAU, a = u * TAU;
                float cx = o.x, cz = o.z, cy = o.y;
                float l = (float) Math.hypot(cx, cz);
                o.set(cx + cx / l * 0.26f * (float) Math.cos(e), cy + 0.26f * (float) Math.sin(e), cz + cz / l * 0.26f * (float) Math.cos(e));
            });
            // Cockade.
            b.transformed(x -> x.translate(3.9f, -10.6f, -5.2f).rotateY(-0.55f).rotateX(0.25f)).mat(SATIN).extrudeBevel(starShape(1.35f, 12), -0.12f, 0.12f, 0.08f, c, Colors.brighten(c, 0.2f), Colors.darken(c, 0.3f));
            b.mat(GOLD).ellipsoid(3.85f, -10.6f, -5.4f, 0.5f, 0.5f, 0.35f, 12, GOLDEN);
        }));
        float sway = 0.35f * (float) Math.sin(t * 1.6f);
        w.cutout(WearTex.PLUME, m -> {
            for (int i = 0; i < 3; i++) {
                float f = i - 1;
                m.surface(false, 0.15f, 0, 0.5f);
                m.sheet(4, 12, 0, 0, 1, 1, (u, v) -> Colors.lerp(Colors.lerp(c, 0xFFFFFFFF, 0.55f), 0xFFFFFFFF, v * 0.6f), (u, v, o) -> {
                    float x = (u - 0.42f) * (1.9f + 0.5f * v);
                    float reach = v * (8.5f - Math.abs(f)), arch = (float) Math.sin(v * 2.4f);
                    o.set(4.0f + 0.5f * f + x * 0.75f + sway * v * v, -10.4f - 4.6f * arch + 0.5f * f + Math.abs(x) * 0.25f, -4.8f + reach + x * 0.35f + f * 0.4f);
                });
            }
        });
    }

    /** The three-cornered brim: folded up on three sides. */
    private static void cocked(org.joml.Vector3f o, float u, float v, float th) {
        float a = u * TAU;
        // Corners at the front and the two back quarters.
        float k = (float) Math.cos(1.5f * (a + Math.PI / 2));
        float corner = k * k; // 1 at a corner, 0 in the middle of a fold
        float out = 4.6f + (2.0f + 3.6f * (float) Math.pow(corner, 1.6)) * v;
        float up = 4.1f * (1 - (float) Math.pow(corner, 0.9)) * (float) Math.pow(v, 1.3) + 0.5f * corner * v;
        float q = square(a, 4 - 2 * v);
        float r = out * q - 0.9f * (1 - corner) * v * v + (1 - corner) * th * v;
        o.set((float) Math.cos(a) * r, -7.9f - up + th * (1 - (1 - corner) * v), (float) Math.sin(a) * r);
    }

    private static void cowboy(WearCanvas w, String k, int c) {
        int hide = 0xFFA8713F;
        Mesh.Surface crown = (u, v, o) -> {
            float[] r = at(new float[][]{{4.8f, -7.6f, 4}, {4.65f, -9.4f, 3.4f}, {4.3f, -11.6f, 2.8f}, {3.6f, -13.2f, 2.5f}, {2.2f, -13.7f, 2.3f}, {0.01f, -13.6f, 2}}, v);
            float a = u * TAU, q = r[0] * square(a, r[2]);
            o.set((float) Math.cos(a) * q, r[1], (float) Math.sin(a) * q);
            float h = Math.max(0, (-o.y - 9) / 4.7f);
            // The crease along the top and two pinches at the front.
            o.y += 1.7f * h * (float) Math.exp(-o.x * o.x * 0.55f) * Math.min(1, (o.z + 5.5f) / 3);
            o.x *= 1 - 0.30f * h * h * Math.max(0, Math.min(1, (0.5f - o.z) / 4));
        };
        w.cutout(WearTex.LEATHER, m -> {
            m.surface(false, 0.28f, 0, 0.35f);
            m.sheet(48, 18, 0, 0, 2, 1, (u, v) -> hide, crown);
            for (float th : new float[]{0, 0.36f}) {
                m.sheet(72, 9, 0, 0, 4, 1, (u, v) -> Colors.lerp(hide, Colors.darken(hide, 0.2f), th > 0 ? 0.8f : 0.3f * v), (u, v, o) -> range(o, u, v, th));
            }
        });
        w.solid(m -> kept(m, k, b -> {
            b.mat(new Material(0, 0.35f, 0, 0.25f)).surface(96, 6, 0xFF6E4524, (u, v, o) -> {
                range(o, u, 1, 0.18f);
                float e = v * TAU, l = (float) Math.hypot(o.x, o.z), cx = o.x, cz = o.z;
                o.set(cx + cx / l * 0.25f * (float) Math.cos(e), o.y + 0.25f * (float) Math.sin(e), cz + cz / l * 0.25f * (float) Math.cos(e));
            });
            b.surface(44, 5, 0xFF3A2416, turned(new float[][]{{4.95f, -8.1f, 3.9f}, {5.0f, -8.25f, 3.8f}, {4.9f, -8.9f, 3.6f}, {4.8f, -9.5f, 3.4f}, {4.65f, -9.6f, 3.3f}}, null));
            for (int i = 0; i < 14; i++) {
                float a = TAU * (i + 0.5f) / 14, q = 4.95f * square(a, 3.6f);
                b.mat(Material.STEEL).ellipsoid((float) Math.cos(a) * q, -8.85f, (float) Math.sin(a) * q, 0.32f, 0.32f, 0.32f, 8, STEEL);
            }
            b.transformed(x -> x.translate(0, -8.95f, -5.1f)).mat(Material.STEEL).extrudeBevel(starShape(1.15f, 6), -0.16f, 0.16f, 0.12f, STEEL, 0xFFE4EAF0, 0xFF707A86);
            b.mat(Material.GEM).ellipsoid(0, -8.95f, -5.3f, 0.36f, 0.36f, 0.25f, 10, c);
        }));
    }

    private static void range(org.joml.Vector3f o, float u, float v, float th) {
        float a = u * TAU, side = (float) (Math.cos(a) * Math.cos(a));
        float r = 4.65f + (4.3f + 1.3f * (1 - side)) * v, q = square(a, 4 - 1.9f * v);
        o.set((float) Math.cos(a) * r * q, -7.9f + th - 3.1f * side * (float) Math.pow(v, 2.1) + 0.9f * (1 - side) * v * v, (float) Math.sin(a) * r * q);
        o.x *= 1 - 0.13f * side * v * v;
    }

    private static void flowers(WearCanvas w, String k, int c, float t) {
        w.solid(m -> kept(m, k, b -> {
            // Two twisted vines.
            for (int s = 0; s < 2; s++) {
                float ph = s * (float) Math.PI;
                b.mat(new Material(0, 0.3f, 0, 0.3f)).surface(120, 5, s == 0 ? 0xFF4F7A35 : 0xFF6B8E3E, (u, v, o) -> {
                    float a = u * TAU, tw = a * 11 + ph, e = v * TAU, R = 5.0f + 0.30f * (float) Math.cos(tw) + 0.24f * (float) Math.cos(e), q = square(a, 3.6f);
                    o.set((float) Math.cos(a) * R * q, -7.2f + 0.30f * (float) Math.sin(tw) + 0.24f * (float) Math.sin(e), (float) Math.sin(a) * R * q);
                });
            }
            for (int i = 0; i < 9; i++) {
                float a = TAU * (i + 0.45f) / 9 + 0.1f, q = 5.55f * square(a, 3.4f);
                b.mat(new Material(0, 0.4f, 0, 0.4f)).ellipsoid((float) Math.cos(a) * q, -7.6f - 0.4f * (i % 2), (float) Math.sin(a) * q, 0.4f, 0.4f, 0.4f, 9, i % 3 == 0 ? 0xFFD9304A : 0xFFE8788A);
            }
        }));
        w.cutout(WearTex.PETAL, m -> {
            for (int i = 0; i < 26; i++) {
                // Leaves.
                float a = TAU * i / 26 + 0.11f, q = 5.1f * square(a, 3.6f), out = i % 2 == 0 ? 0.9f : 0.35f;
                m.surface(false, 0.3f, 0, 0.35f);
                TexMesh l = m.transformed(x -> x.translate((float) Math.cos(a) * q, -7.2f, (float) Math.sin(a) * q).rotateY(-a + (float) Math.PI / 2).rotateX((float) Math.toRadians(20 + 45 * out)).rotateZ(0.8f * (float) Math.sin(a * 5)));
                l.sheet(2, 3, 0, 0, 1, 1, (u, v) -> Colors.lerp(0xFF3C6B2C, 0xFF7FB04A, v), (u, v, o) -> o.set((u - 0.5f) * 1.25f, -2.1f * v, 0.35f * v * v - 0.5f * Math.abs(u - 0.5f)));
            }
            int[] tones = {c, 0xFFFFFFFF, Colors.lerp(c, 0xFFFFFFFF, 0.45f), 0xFFFFC2D6, 0xFFFFE08A};
            for (int i = 0; i < 9; i++) {
                float a = TAU * i / 9 - TAU / 4, q = 5.55f * square(a, 3.4f);
                float size = i == 0 ? 1.55f : 1.05f + 0.3f * ((i * 7) % 3) / 2f;
                int tone = tones[(i * 2) % 5];
                float nod = 0.05f * (float) Math.sin(t * 1.5f + i);
                float up = -7.6f - 0.35f * (i % 2);
                TexMesh f = m.transformed(x -> x.translate((float) Math.cos(a) * q, up, (float) Math.sin(a) * q).rotateY(-a + (float) Math.PI / 2 + (float) Math.PI).rotateX(-0.35f + nod));
                f.surface(false, 0.2f, 0, 0.6f);
                for (int layer = 0; layer < 2; layer++) {
                    int n = layer == 0 ? 6 : 5;
                    for (int p = 0; p < n; p++) {
                        float deep = layer == 0 ? 0.28f : 0.12f, turn = TAU * p / n + layer * 0.5f, open = layer == 0 ? 0.25f : 0.75f, len = size * (layer == 0 ? 1.35f : 0.95f);
                        f.transformed(x -> x.rotateZ(turn)).sheet(3, 3, 0, 0, 1, 1, (u, v) -> Colors.lerp(Colors.darken(tone, deep), tone, Math.min(1, v * 1.5f)),
                                (u, v, o) -> o.set((u - 0.5f) * len * 1.15f, -len * v * (1 - open * 0.35f * v), -0.15f - open * len * v * 0.75f + 0.9f * (u - 0.5f) * (u - 0.5f) * -len));
                    }
                }
            }
        });
        w.solid(m -> kept(m, k + "hearts", b -> {
            for (int i = 0; i < 9; i++) {
                float a = TAU * i / 9 - TAU / 4, q = 5.85f * square(a, 3.4f);
                b.mat(new Material(0, 0.3f, 0.15f, 0.4f)).ellipsoid((float) Math.cos(a) * q, -7.65f - 0.35f * (i % 2), (float) Math.sin(a) * q, 0.42f, 0.42f, 0.42f, 9, 0xFFFFC93A);
            }
        }));
    }

    private static void headphones(WearCanvas w, String k, int c, boolean glow, float t) {
        w.solid(m -> kept(m, k, b -> {
            Mesh.Surface band = (u, v, o) -> {
                float a = (float) Math.PI * (0.03f + 0.94f * u), q = square(a, 3.4f), e = v * TAU;
                float R = 5.0f + 0.34f * (float) Math.sin(e);
                o.set((float) Math.cos(a) * R * q, -4.2f - (float) Math.sin(a) * R * q * 0.98f, 1.05f * (float) Math.cos(e) * (1 - 0.35f * Math.abs((float) Math.cos(a))));
            };
            b.mat(new Material(0, 0.55f, 0, 0.25f)).surface(40, 14, 0xFF22262E, band);
            b.mat(Material.SATIN).surface(24, 8, 0xFF3A404B, (u, v, o) -> {
                float a = (float) Math.PI * (0.22f + 0.56f * u), q = square(a, 3.4f), e = v * (float) Math.PI;
                float R = 4.75f - 0.35f * (float) Math.sin(e);
                o.set((float) Math.cos(a) * R * q, -4.2f - (float) Math.sin(a) * R * q * 0.98f, 1.1f * (float) Math.cos(e));
            });
            for (int s : SIDES) {
                b.mat(Material.STEEL).roundedBox(s * 5.0f - 0.3f, -6.4f, -0.45f, s * 5.0f + 0.3f, -4.4f, 0.45f, 0.2f, 2, STEEL);
                Mesh cup = b.transformed(x -> x.translate(s * 4.35f, -3.9f, 0).rotateZ((float) Math.toRadians(s * 90)));
                // Turned around the ear: cushion, shell, lit ring, cap (y runs outwards after the turn).
                cup.mat(new Material(0, 0.35f, 0, 0.35f)).lathe(0, 0, new float[][]{{1.3f, 0.1f}, {2.2f, 0.0f}, {2.65f, -0.35f}, {2.7f, -0.7f}, {2.4f, -1.0f}}, 28, 0xFF1A1D23);
                cup.mat(Material.LACQUER).lathe(0, 0, new float[][]{{2.45f, -0.9f}, {2.6f, -1.2f}, {2.5f, -1.75f}, {2.15f, -2.05f}, {2.15f, -2.05f}}, 28, c);
                cup.mat(glow ? Material.GLOW : Material.CHROME).lathe(0, 0, new float[][]{{2.15f, -2.0f}, {2.15f, -2.16f}, {1.75f, -2.16f}, {1.75f, -2.0f}}, 28, Colors.lerp(c, 0xFFFFFFFF, 0.6f));
                cup.mat(Material.STEEL).lathe(0, 0, new float[][]{{1.72f, -2.0f}, {1.6f, -2.2f}, {0.9f, -2.32f}, {0.01f, -2.34f}}, 24, 0xFF8E98A6);
                cup.mat(Material.CHROME).lathe(0, 0, new float[][]{{0.62f, -2.3f}, {0.5f, -2.46f}, {0.01f, -2.48f}}, 14, 0xFFE6ECF2);
            }
            // Microphone.
            b.mat(new Material(0, 0.5f, 0, 0.2f)).tube(new float[][]{{5.6f, -3.0f, -1.6f, 0.2f}, {5.6f, -1.6f, -3.6f, 0.17f}, {4.0f, -0.9f, -5.4f, 0.16f}, {2.6f, -0.9f, -5.7f, 0.16f}}, 12, 7, 0xFF22262E);
            b.mat(Material.RUBBER).ellipsoid(2.2f, -0.9f, -5.7f, 0.75f, 0.45f, 0.45f, 12, 0xFF14161A);
        }));
        if (glow) {
            // The rings pulse with a beat.
            float beat = (float) Math.pow(0.5 + 0.5 * Math.sin(t * 6), 3);
            w.aura(m -> {
                for (int s : SIDES) {
                    m.mat(new Material(0, 0.3f, 0, 0)).ellipsoid(s * 6.4f, -3.9f, 0, 0.8f, 3.1f, 3.1f, 18, Colors.fade(c, 0.22f + 0.30f * beat));
                }
            });
        }
    }

    private static void viking(WearCanvas w, String k, int c) {
        w.solid(m -> kept(m, k, b -> {
            b.mat(Material.BRUSHED).surface(44, 14, (u, v) -> Colors.lerp(0xFF8D98A5, 0xFFB4BEC9, v), turned(new float[][]{{5.0f, -5.6f, 7f}, {5.0f, -7.8f, 8f}, {4.95f, -8.8f, 6f}, {4.5f, -10.2f, 3.3f}, {3.3f, -11.5f, 2.5f}, {0.01f, -12.4f, 2}}, null));
            b.mat(GOLD).surface(56, 7, 0xFFC98F35, (u, v, o) -> {
                float a = u * TAU, e = v * TAU, R = 5.08f + 0.28f * (float) Math.cos(e), q = square(a, 7f);
                o.set((float) Math.cos(a) * R * q, -5.9f + 0.62f * (float) Math.sin(e), (float) Math.sin(a) * R * q);
            });
            // Ridge from front to back, a rib across, rivets and a nose guard.
            b.surface(28, 6, 0xFFC98F35, (u, v, o) -> {
                float a = (float) Math.PI * u, e = v * TAU, q = square(a, 3.0f);
                o.set(0.62f * (float) Math.cos(e), -5.9f - 6.6f * (float) Math.sin(a) * q * 0.98f - 0.2f * (float) Math.sin(e), -5.05f * (float) Math.cos(a) * q);
            });
            b.surface(28, 6, 0xFFC98F35, (u, v, o) -> {
                float a = (float) Math.PI * u, e = v * TAU, q = square(a, 3.0f);
                o.set(-5.05f * (float) Math.cos(a) * q, -5.9f - 6.6f * (float) Math.sin(a) * q * 0.98f - 0.2f * (float) Math.sin(e), 0.55f * (float) Math.cos(e));
            });
            for (int i = 0; i < 16; i++) {
                float a = TAU * (i + 0.5f) / 16, q = 5.35f * square(a, 7f);
                b.ellipsoid((float) Math.cos(a) * q, -5.9f, (float) Math.sin(a) * q, 0.27f, 0.27f, 0.27f, 8, 0xFFFFD98A);
            }
            b.mat(Material.STEEL).loft(new float[][][]{slab(1.05f, 0.35f, -6.4f, -5.15f), slab(0.85f, 0.35f, -4.6f, -5.2f), slab(1.0f, 0.32f, -2.9f, -5.25f), slab(0.35f, 0.2f, -2.3f, -5.2f)}, 0xFFAAB5C2);
            b.mat(Material.GEM).ellipsoid(0, -7.6f, -5.35f, 0.62f, 0.75f, 0.35f, 12, c);
            for (int s : SIDES) {
                float[][] horn = {{s * 4.6f, -7.6f, 0, 1.45f}, {s * 6.6f, -7.9f, 0, 1.3f}, {s * 8.5f, -9.4f, -0.2f, 1.02f}, {s * 9.2f, -11.6f, -0.6f, 0.68f}, {s * 8.6f, -13.8f, -1.3f, 0.08f}};
                b.mat(new Material(0, 0.5f, 0, 0.3f)).tube(horn, 24, 14, (u, v) -> Colors.lerp(Colors.lerp(0xFFCDB68C, BONE, Math.min(1, v * 2) + 0.12f * (float) Math.sin(v * 60)), 0xFF4A3A2A, (float) Math.pow(v, 4)));
                b.mat(GOLD).tube(new float[][]{{s * 4.7f, -7.6f, 0, 1.62f}, {s * 5.5f, -7.65f, 0, 1.58f}}, 1, 16, 0xFFC98F35);
                b.tube(new float[][]{{s * 8.9f, -10.4f, -0.35f, 0.98f}, {s * 9.12f, -11.0f, -0.45f, 0.90f}}, 1, 14, 0xFFC98F35);
            }
        }));
    }

    private static float[][] slab(float w, float d, float y, float z) {
        int n = 12;
        float[][] o = new float[n][];
        for (int i = 0; i < n; i++) {
            float a = TAU * i / n, q = square(a, 4);
            o[i] = new float[]{(float) Math.cos(a) * w * q, y, z + (float) Math.sin(a) * d * q};
        }
        return o;
    }

    private static void antlers(WearCanvas w, String k, int c, boolean glow, float t) {
        float[][] flowers = {{1, 3.6f, -10.2f, -0.6f, 0.85f}, {1, 6.6f, -13.6f, 0.4f, 0.6f}, {-1, 2.6f, -8.6f, -1.4f, 0.8f}, {-1, 5.6f, -12.4f, 0.4f, 0.75f}, {-1, 8.3f, -15.6f, 1.2f, 0.5f}};
        w.solid(m -> kept(m, k, b -> {
            int bark = 0xFF8A6A48, tip = 0xFFE9D8B4;
            Mesh.Paint wood = (u, v) -> Colors.lerp(Colors.darken(bark, 0.15f * (float) Math.max(0, Math.sin(u * TAU * 5 + v * 3))), tip, v * v * 0.9f);
            b.mat(new Material(0, 0.25f, 0, 0.35f));
            for (int s : SIDES) {
                b.tube(new float[][]{{s * 2.4f, -7.4f, -0.4f, 0.85f}, {s * 3.2f, -9.4f, 0.3f, 0.72f}, {s * 5.0f, -11.4f, 1.1f, 0.62f}, {s * 6.9f, -13.8f, 1.0f, 0.48f}, {s * 7.6f, -16.8f, 0.2f, 0.30f}, {s * 7.0f, -19.4f, -0.8f, 0.05f}}, 26, 10, wood);
                b.tube(new float[][]{{s * 2.9f, -8.7f, 0, 0.55f}, {s * 3.1f, -9.9f, -1.9f, 0.42f}, {s * 3.0f, -12.0f, -3.0f, 0.05f}}, 12, 8, wood);
                b.tube(new float[][]{{s * 4.8f, -11.2f, 1.0f, 0.5f}, {s * 4.7f, -13.2f, 0.4f, 0.38f}, {s * 4.1f, -15.9f, -0.4f, 0.05f}}, 12, 8, wood);
                b.tube(new float[][]{{s * 6.8f, -13.7f, 1.0f, 0.45f}, {s * 8.6f, -14.9f, 1.4f, 0.32f}, {s * 10.4f, -17.0f, 1.0f, 0.05f}}, 12, 8, wood);
                b.tube(new float[][]{{s * 7.5f, -16.4f, 0.4f, 0.32f}, {s * 8.6f, -17.8f, 0.5f, 0.22f}, {s * 9.2f, -19.6f, 0.2f, 0.04f}}, 10, 7, wood);
                b.ellipsoid(s * 2.35f, -7.9f, -0.4f, 1.2f, 0.5f, 1.2f, 12, Colors.darken(bark, 0.3f));
                b.mat(new Material(0, 0.1f, 0, 0.6f)).ellipsoid(s * 4.9f, -11.9f, 1.1f, 0.85f, 0.35f, 0.7f, 10, 0xFF6F9A45);
                b.mat(new Material(0, 0.25f, 0, 0.35f));
            }
            for (float[] f : flowers) {
                b.mat(new Material(0, 0.3f, glow ? 0.6f : 0.1f, 0.4f)).ellipsoid(f[0] * f[1], f[2], f[3] - 0.55f, 0.3f * f[4] + 0.05f, 0.3f * f[4] + 0.05f, 0.25f, 8, 0xFFFFD75A);
            }
        }));
        w.cutout(WearTex.PETAL, m -> {
            for (float[] f : flowers) {
                TexMesh q = m.transformed(x -> x.translate(f[0] * f[1], f[2], f[3] - 0.4f).rotateY(f[0] * 0.4f));
                q.surface(false, 0.2f, glow ? 0.35f : 0, 0.6f);
                for (int p = 0; p < 6; p++) {
                    float a = TAU * p / 6;
                    q.transformed(x -> x.rotateZ(a)).sheet(2, 3, 0, 0, 1, 1, (u, v) -> Colors.lerp(c, 0xFFFFFFFF, v * 0.45f), (u, v, o) -> o.set((u - 0.5f) * 1.2f * f[4], -1.35f * f[4] * v, -0.1f - 0.45f * f[4] * v * v - 0.8f * (u - 0.5f) * (u - 0.5f)));
                }
            }
        });
        if (glow) {
            w.aura(m -> {
                for (int i = 0; i < 6; i++) {
                    float p = (t * 0.18f + i / 6f) % 1, a = i * 2.4f + t * 0.5f;
                    m.mat(new Material(0, 0.3f, 0, 0)).sphere((i % 2 == 0 ? 6 : -6) + 2 * (float) Math.cos(a), -9 - 11 * p, 1.5f * (float) Math.sin(a), 0.38f, 8, Colors.fade(Colors.lerp(c, 0xFFFFFFFF, 0.4f), (float) Math.sin(p * Math.PI)));
                }
            });
        }
    }

    private static void propeller(WearCanvas w, String k, int c, float t, WearMotion mo) {
        int[] panels = {c, 0xFFF7C948, 0xFFF3F1EA, 0xFFE4483E};
        w.solid(m -> {
            kept(m, k, b -> {
                b.mat(FELT.withGloss(0.2f)).surface(64, 14, (u, v) -> panels[Math.floorMod((int) (u * 8), 4)], turned(new float[][]{{4.75f, -7.0f, 8f}, {4.9f, -8.7f, 6.5f}, {4.4f, -10.5f, 3.0f}, {2.7f, -11.6f, 2.3f}, {0.01f, -12.0f, 2}}, null));
                b.mat(FELT).surface(48, 6, Colors.darken(c, 0.2f), (u, v, o) -> {
                    float a = u * TAU, e = v * TAU, R = 4.82f + 0.2f * (float) Math.cos(e), q = square(a, 8f);
                    o.set((float) Math.cos(a) * R * q, -7.1f + 0.35f * (float) Math.sin(e), (float) Math.sin(a) * R * q);
                });
                for (int i = 0; i < 8; i++) {
                    float a = TAU * i / 8;
                    float[][] seam = new float[8][];
                    for (int j = 0; j < 8; j++) {
                        float[] r = at(new float[][]{{4.75f, -7.0f, 8f}, {4.9f, -8.7f, 6.5f}, {4.4f, -10.5f, 3.0f}, {2.7f, -11.6f, 2.3f}, {0.01f, -12.0f, 2}}, j / 7f);
                        float q = r[0] * square(a, r[2]);
                        seam[j] = new float[]{(float) Math.cos(a) * q, r[1], (float) Math.sin(a) * q, 0.09f};
                    }
                    b.tube(seam, 14, 5, 0xFF3A3540);
                }
                // Peak.
                for (float th : new float[]{0, 0.35f}) {
                    b.surface(24, 6, Colors.darken(c, th > 0 ? 0.35f : 0.1f), (u, v, o) -> {
                        float a = (float) Math.PI * (1.08f + 0.84f * u), r = 4.6f + 3.4f * v * (float) Math.pow(Math.sin(u * Math.PI), 0.5), q = square(a, 4 - 1.7f * v);
                        o.set((float) Math.cos(a) * Math.min(r, 6) * q * (1 - 0.12f * v), -7.1f + th + 0.9f * v * v + 0.5f * (float) Math.cos(a) * (float) Math.cos(a) * v, (float) Math.sin(a) * r * q);
                    });
                }
                b.mat(Material.STEEL).lathe(0, 0, new float[][]{{0.7f, -11.9f}, {0.55f, -12.4f}, {0.28f, -12.5f}, {0.24f, -14.2f}, {0.01f, -14.3f}}, 14, STEEL);
            });
            // Faster when you run or fall.
            float spin = t * 5 + 0.0f, boost = Math.min(1, (Math.abs(mo.forward) + Math.abs(mo.up)) / 8f);
            float angle = spin * (1 + 3 * boost);
            m.transformed(x -> x.translate(0, -13.9f, 0).rotateY(angle)).mat(Material.LACQUER).surface(40, 6, (u, v) -> u < 0.5f ? 0xFFE4483E : 0xFFF7C948, (u, v, o) -> {
                float a = u * TAU, r = 5.2f * (float) Math.pow(Math.abs(Math.cos(a)), 0.7) + 0.35f;
                float x = (float) Math.cos(a) * r, z = (float) Math.sin(a) * 1.35f * (0.4f + Math.abs((float) Math.cos(a)));
                float e = (v - 0.5f) * 2;
                o.set(x * (1 - e * e * 0.0f) * (1 - Math.abs(e)), 0.18f * (float) Math.signum(e) * (1 - Math.abs(e)) + z * Math.signum(x) * 0.35f * (1 - Math.abs(e)), z * (1 - Math.abs(e)));
            });
            m.mat(Material.GOLD).sphere(0, -14.35f, 0, 0.55f, 12, GOLDEN);
        });
    }

    private static void kabuto(WearCanvas w, String k, int c, boolean glow) {
        int lacquer = 0xFF1B1D26, cord = c;
        w.solid(m -> kept(m, k, b -> {
            // The bowl: many plates with ridges between them.
            b.mat(Material.LACQUER).surface(128, 14, lacquer, (u, v, o) -> {
                float[] r = at(new float[][]{{5.0f, -6.2f, 7}, {5.0f, -8.4f, 7f}, {4.7f, -10.0f, 3.4f}, {3.2f, -11.6f, 2.4f}, {0.01f, -12.2f, 2}}, v);
                float a = u * TAU, p = u * 16, f = Math.abs(p - Math.round(p)) * 2, q = (r[0] + 0.17f * (1 - v) * (float) Math.exp(-f * f * 40)) * square(a, r[2]);
                o.set((float) Math.cos(a) * q, r[1], (float) Math.sin(a) * q);
            });
            b.mat(GOLD).lathe(0, 0, new float[][]{{1.3f, -11.75f}, {1.05f, -12.3f}, {0.75f, -12.35f}, {0.75f, -12.9f}, {0.45f, -13.0f}, {0.01f, -13.0f}}, 18, GOLDEN);
            // Neck guard: four flaring rows of lacquered plates laced with cord, open at the face.
            for (int row = 0; row < 4; row++) {
                float y = -6.3f + row * 1.45f, r = 5.1f + row * 0.85f;
                b.mat(Material.LACQUER).surface(64, 4, lacquer, (u, v, o) -> neck(o, u, y + 1.5f * v, r + 0.85f * v + 0.12f * (float) Math.sin(v * Math.PI)));
                b.mat(new Material(0, 0.25f, 0, 0.4f)).surface(64, 5, cord, (u, v, o) -> {
                    float e = v * TAU;
                    neck(o, u, y + 1.42f + 0.17f * (float) Math.sin(e), r + 0.92f + 0.17f * (float) Math.cos(e));
                });
                for (int i = 0; i <= 14; i++) {
                    float u = (i + 0.5f * (row & 1)) / 14.5f;
                    org.joml.Vector3f p0 = new org.joml.Vector3f(), p1 = new org.joml.Vector3f();
                    neck(p0, u, y + 0.25f, r + 0.32f);
                    neck(p1, u, y + 1.3f, r + 0.95f);
                    b.capsule(p0.x, p0.y, p0.z, p1.x, p1.y, p1.z, 0.13f, 5, cord);
                }
            }
            // Turned-back wings beside the face.
            for (int s : SIDES) {
                b.mat(Material.LACQUER).surface(10, 8, lacquer, (u, v, o) -> o.set(s * (4.9f + 2.6f * v), -6.4f + 2.1f * u - 0.8f * v * v, -3.6f - 0.8f * (float) Math.sin(v * 2.6f)));
                b.mat(GOLD).tube(new float[][]{{s * 4.9f, -4.3f, -3.65f, 0.14f}, {s * 6.2f, -4.5f, -4.4f, 0.14f}, {s * 7.5f, -5.1f, -4.05f, 0.14f}, {s * 7.5f, -7.2f, -4.05f, 0.14f}, {s * 6.2f, -6.6f, -4.4f, 0.14f}, {s * 4.9f, -6.4f, -3.65f, 0.14f}}, 20, 6, GOLDEN);
            }
            // Peak with a gold edge.
            for (float th : new float[]{0, 0.3f}) {
                b.mat(Material.LACQUER).surface(24, 6, lacquer, (u, v, o) -> peak(o, u, v, th));
            }
            b.mat(GOLD).surface(30, 6, GOLDEN, (u, v, o) -> {
                peak(o, u, 1, 0.15f);
                float e = v * TAU;
                o.y += 0.2f * (float) Math.sin(e);
                o.z -= 0.2f * (float) Math.cos(e);
            });
            // The crest: a rising crescent with a sun between its horns.
            int n = 28;
            float[][] moon = new float[n * 2][];
            for (int i = 0; i < n; i++) {
                double a = Math.toRadians(-38 + (180 + 76) * i / (n - 1.0));
                moon[i] = new float[]{(float) Math.cos(a) * 6.0f, -12.2f + (float) Math.sin(a) * 6.0f * 0.86f};
                double q = Math.toRadians(180 + 38 - (180 + 76) * i / (n - 1.0));
                moon[n + i] = new float[]{(float) Math.cos(q) * 5.75f * 0.86f, -13.0f + (float) Math.sin(q) * 5.6f * 0.76f - 0.35f};
            }
            b.transformed(x -> x.translate(0, 0, -5.6f).rotateX(0.12f)).mat(GOLD).extrudeBevel(moon, -0.14f, 0.14f, 0.08f, GOLDEN, 0xFFFFE29A, 0xFFB57A1E);
            b.mat(glow ? new Material(0.2f, 0.9f, 0.5f, 0.6f) : Material.GEM).ellipsoid(0, -10.0f, -6.1f, 1.25f, 1.25f, 0.4f, 24, c);
            b.mat(GOLD).ellipsoid(0, -10.0f, -5.95f, 1.5f, 1.5f, 0.3f, 24, GOLDEN);
        }));
    }

    private static void neck(org.joml.Vector3f o, float u, float y, float r) {
        // From one cheek around the back to the other.
        float a = (float) Math.toRadians(-52 + 284 * u), q = square(a, 3.2f);
        o.set((float) Math.cos(a) * r * q, y, (float) Math.sin(a) * r * q);
    }

    private static void peak(org.joml.Vector3f o, float u, float v, float th) {
        float a = (float) Math.PI * (1.12f + 0.76f * u), out = 4.8f + 2.3f * v * (0.55f + 0.45f * (float) Math.sin(u * Math.PI)), q = square(a, 3.8f - 1.2f * v);
        o.set((float) Math.cos(a) * Math.min(out, 5.7f) * q, -6.6f + th + 0.9f * v, (float) Math.sin(a) * out * q);
    }

    // ------------------------------------------------------------------ pharaoh headdress

    /** A striped royal headcloth with lappets, a gold brow band, a rearing cobra and a bound tail. */
    public static void pharaoh(WearCanvas w, int stripe, int gold, boolean emblem, float t) {
        w.solid(m -> kept(m, "pharaoh#" + stripe + "#" + gold + emblem, b -> {
            Material cloth = new Material(0, 0.4f, 0, 0.35f), leaf = new Material(0.85f, 0.8f, 0.03f, 0.25f);
            // The cloth over the skull: pleats running from the brow over the top.
            int bands = 21;
            for (int i = 0; i < bands; i++) {
                float v0 = (float) i / bands, step = 1f / bands;
                boolean golden = i % 2 == 0;
                b.mat(golden ? leaf : cloth);
                b.surface(56, 3, golden ? gold : stripe, (u, f, o) -> {
                    // Top (v = 0) to the shoulders (v = 1), open at the face below the band.
                    float v = v0 + step * Math.max(0, Math.min(1, f));
                    float dome = Math.min(1, v * 3.1f), y = v < 0.323f ? -10.2f + 3.7f * (1 - (float) Math.sqrt(Math.max(0, 1 - dome * dome))) : -6.5f + 7.6f * (v - 0.323f) / 0.677f;
                    float flare = Math.max(0, v - 0.30f) / 0.70f;
                    float r = 5.1f * (float) Math.sqrt(Math.max(0, 1 - (1 - dome) * (1 - dome))) + 3.0f * (float) Math.sin(Math.min(1, flare * 1.05f) * 1.75f) * flare;
                    float open = Math.max(0, Math.min(1, (v - 0.33f) * 14));
                    float a = (float) Math.toRadians(-90 + 40 * open + (360 - 80 * open) * u);
                    float q = square(a, 5.5f - 2.0f * v), back = (float) Math.max(0, Math.sin(a));
                    float pleat = 0.13f * (float) Math.sin(Math.max(0, Math.min(1, f)) * Math.PI) * Math.min(1, v * 6);
                    o.set((float) Math.cos(a) * (r + pleat) * q, y + 1.0f * flare * back, (float) Math.sin(a) * (r - 1.6f * flare * back + pleat) * q);
                });
            }
            for (int s : SIDES) {
                // Rolled edges beside the face and the lappets over the chest.
                b.mat(leaf).tube(new float[][]{{s * 3.5f, -6.4f, -5.0f, 0.22f}, {s * 4.6f, -4.5f, -4.4f, 0.24f}, {s * 5.1f, -2.0f, -4.2f, 0.26f}, {s * 5.0f, 0.8f, -4.0f, 0.24f}}, 14, 7, gold);
                int n = 13;
                for (int i = 0; i < n; i++) {
                    float f = i / (n - 1f), y = -1.2f + 8.2f * f, x = s * (4.35f - 0.75f * f), wide = 1.15f + 0.35f * f;
                    boolean g = i % 2 == 1;
                    b.mat(g ? leaf : cloth).roundedBox(x - wide, y, -4.1f - 0.25f * (float) Math.sin(f * 3), x + wide, y + 0.72f, -3.0f, 0.26f, 2, g ? gold : stripe);
                }
                b.mat(leaf).roundedBox(s * 3.6f - 1.65f, 7.5f, -4.2f, s * 3.6f + 1.65f, 8.1f, -2.9f, 0.25f, 2, gold);
            }
            // Brow band.
            b.surface(48, 8, gold, (u, v, o) -> {
                float a = (float) Math.toRadians(-90 - 118 + 236 * u), e = v * TAU, R = 5.05f + 0.22f * (float) Math.cos(e), q = square(a, 6);
                o.set((float) Math.cos(a) * R * q, -6.75f + 0.62f * (float) Math.sin(e), (float) Math.sin(a) * R * q);
            });
            for (int i = -4; i <= 4; i++) {
                if (i != 0) {
                    b.mat(Material.GEM).ellipsoid(i * 1.0f, -6.75f, -5.2f, 0.34f, 0.34f, 0.2f, 10, i % 2 == 0 ? 0xFF17A2A0 : 0xFFC23B2A);
                    b.mat(leaf);
                }
            }
            // The tail at the back, bound with gold rings.
            float[][] tail = {{0, -0.6f, 5.2f, 1.5f}, {0, 1.6f, 4.9f, 1.15f}, {0, 4.5f, 4.4f, 0.9f}, {0, 7.4f, 4.2f, 0.75f}};
            b.mat(cloth).tube(tail, 30, 14, (u, v) -> Math.floorMod((int) (v * 15), 2) == 0 ? stripe : Colors.darken(stripe, 0.35f));
            for (int i = 0; i < 5; i++) {
                float[] p = Mesh.spline(tail, 0.2f + i * 0.19f), q = Mesh.spline(tail, 0.24f + i * 0.19f);
                p[3] += 0.12f;
                q[3] += 0.12f;
                b.mat(leaf).tube(new float[][]{p, q}, 1, 14, gold);
            }
            if (emblem) {
                // The cobra: a coiled body, a spread hood and a raised head.
                Mesh cobra = b.scaled(0.78f, 0.78f, 0.82f, 0, -7.2f, -5.0f);
                cobra.mat(leaf).tube(new float[][]{{0, -9.7f, -1.2f, 0.28f}, {0.8f, -9.9f, -2.3f, 0.36f}, {-0.7f, -9.7f, -3.5f, 0.42f}, {0, -8.9f, -4.9f, 0.5f}, {0, -7.6f, -5.55f, 0.52f}, {0, -7.2f, -5.9f, 0.4f}}, 26, 9, gold);
                cobra.surface(18, 12, (u, v) -> {
                    float x = Math.abs(u * 2 - 1);
                    return x < 0.28f ? (int) (v * 11) % 2 == 0 ? 0xFF17A2A0 : gold : x < 0.62f ? 0xFFC23B2A : gold;
                }, (u, v, o) -> {
                    float x = u * 2 - 1, half = 1.75f * (float) Math.pow(Math.sin(Math.PI * (0.1 + 0.85 * v)), 0.8);
                    o.set(x * half, -6.6f - 4.6f * v, -5.75f - 0.55f * (1 - x * x) + 0.9f * (float) Math.sin(v * 2.6f) * 0.35f - 0.35f * v);
                });
                cobra.surface(18, 12, Colors.darken(gold, 0.15f), (u, v, o) -> {
                    float x = u * 2 - 1, half = 1.75f * (float) Math.pow(Math.sin(Math.PI * (0.1 + 0.85 * v)), 0.8);
                    o.set(x * half, -6.6f - 4.6f * v, -5.55f + 0.25f * (1 - x * x) + 0.9f * (float) Math.sin(v * 2.6f) * 0.35f - 0.35f * v);
                });
                cobra.ellipsoid(0, -11.5f, -6.35f, 0.62f, 0.55f, 0.95f, 14, gold);
                for (int s : SIDES) {
                    cobra.mat(Material.GEM.withEmissive(0.6f)).sphere(s * 0.45f, -11.7f, -6.85f, 0.19f, 8, 0xFFFF3B30);
                    cobra.mat(leaf);
                }
            }
        }));
    }

    // ------------------------------------------------------------------ halo

    public enum Ring { TILTED, CLASSIC, TWIN, ECLIPSE, CROWN, HELIX }

    /**
     * A ring of light over the head.
     *
     * @param lift extra height in pixels, size 1 is a ring a little wider than the head
     */
    public static void halo(WearCanvas w, Ring s, int c, float size, float lift, float tilt, float t) {
        int core = Colors.lerp(c, 0xFFFFFFFF, 0.6f);
        float R = 4.9f * size, y = -10.4f - lift + 0.27f * (float) Math.sin(t * 2.1);
        Consumer<org.joml.Matrix4f> place = x -> {
            x.translate(0, y, 0);
            if (s != Ring.CLASSIC) {
                x.rotateY(0.19f * (float) Math.sin(t * 0.94f)).rotateX((float) Math.toRadians(tilt));
            }
        };
        float breathe = 0.9f + 0.1f * (float) Math.sin(t * 1.7);
        int strands = s == Ring.HELIX ? 2 : 1;
        w.solid(m -> {
            Mesh q = m.transformed(place).mat(Material.GLOW);
            if (s == Ring.ECLIPSE) {
                // A dark ring with fire behind it.
                q.mat(new Material(1, 0.9f, 0, 1)).surface(72, 9, 0xFF0C0D14, (u, v, o) -> ring(o, u, v, R, 0, 0.42f * size));
                return;
            }
            for (int k = 0; k < strands; k++) {
                float ph = k * (float) Math.PI;
                q.surface(s == Ring.CROWN || s == Ring.HELIX ? 120 : 72, 7, core, (u, v, o) -> strand(o, u, v, s, R, 0.17f * size, ph, t));
            }
            if (s == Ring.TWIN) {
                q.transformed(x -> x.translate(0, -1.0f * size, 0).rotateX(0.10f * (float) Math.sin(t * 1.3f)).rotateZ(0.10f * (float) Math.cos(t * 1.1f)))
                        .surface(60, 7, core, (u, v, o) -> ring(o, u, v, R * 0.74f, 0, 0.17f * size));
            }
        });
        w.aura(m -> {
            Mesh q = m.transformed(place);
            for (int k = 0; k < strands; k++) {
                float ph = k * (float) Math.PI;
                q.mat(new Material(0, 0.35f, 0, 0)).surface(s == Ring.CROWN || s == Ring.HELIX ? 96 : 60, 8, Colors.fade(c, 0.26f * breathe), (u, v, o) -> strand(o, u, v, s, R, 0.62f * size, ph, t));
                q.mat(new Material(0, 0.2f, 0, 0)).surface(s == Ring.CROWN || s == Ring.HELIX ? 96 : 48, 8, Colors.fade(c, 0.075f * breathe), (u, v, o) -> strand(o, u, v, s, R, 1.5f * size, ph, t));
            }
            if (s == Ring.TWIN) {
                q.transformed(x -> x.translate(0, -1.0f * size, 0)).mat(new Material(0, 0.2f, 0, 0)).surface(48, 8, Colors.fade(c, 0.22f * breathe), (u, v, o) -> ring(o, u, v, R * 0.74f, 0, 0.5f * size));
            }
            if (s == Ring.ECLIPSE) {
                // Flares that wander around the ring.
                for (int i = 0; i < 9; i++) {
                    float a = TAU * i / 9 + t * 0.25f + 0.3f * (float) Math.sin(t + i * 2), l = (1.3f + 0.9f * (float) Math.sin(t * 1.9f + i * 2.6f)) * size;
                    float x = (float) Math.cos(a), z = (float) Math.sin(a), tx = -z, tz = x;
                    q.mat(new Material(0, 0.3f, 0, 0)).tube(new float[][]{{x * R, 0, z * R, 0.55f * size}, {x * (R + l * 0.6f) + tx * 0.6f, 0, z * (R + l * 0.6f) + tz * 0.6f, 0.4f * size}, {x * (R + l) + tx * 1.7f, 0, z * (R + l) + tz * 1.7f, 0.05f}}, 7, 7,
                            Colors.fade(Colors.lerp(c, 0xFFFFFFFF, 0.25f), 0.75f));
                }
            } else {
                // A glint travelling along the ring.
                float a = t * 0.9f;
                q.mat(new Material(0, 0.4f, 0, 0)).ellipsoid((float) Math.cos(a) * R, 0, (float) Math.sin(a) * R, 1.1f * size, 1.1f * size, 1.1f * size, 12, Colors.fade(core, 0.4f));
                // Small sparkles that run along it and twinkle.
                for (int i = 0; i < 14; i++) {
                    float b = TAU * i / 14 + t * (0.35f + 0.09f * (i % 5)) * (i % 2 == 0 ? 1 : -0.7f);
                    float shine = Math.max(0, (float) Math.sin(t * (2.1f + 0.37f * (i % 4)) + i * 2.4f));
                    float d = R + 0.5f * (float) Math.sin(i * 1.7f + t * 0.8f), up = 0.5f * (float) Math.sin(i * 2.9f + t);
                    float big = (0.10f + 0.17f * shine) * size;
                    q.mat(new Material(0, 0.9f, 1, 0)).ellipsoid((float) Math.cos(b) * d, up, (float) Math.sin(b) * d, big, big, big, 5, Colors.fade(0xFFFFFFFF, 0.95f * shine));
                }
            }
        });
    }

    private static void strand(org.joml.Vector3f o, float u, float v, Ring s, float R, float r, float phase, float t) {
        float a = u * TAU, y = 0, rr = R;
        if (s == Ring.HELIX) {
            y = 0.62f * (float) Math.sin(a * 5 - t * 2.2f + phase);
            rr += 0.62f * (float) Math.cos(a * 5 - t * 2.2f + phase);
        } else if (s == Ring.CROWN) {
            y = -1.7f * (float) Math.pow(0.5 + 0.5 * Math.cos(a * 7), 3);
        }
        ring(o, u, v, rr, y, r);
    }
}
