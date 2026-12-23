package dev.aqua.client.cosmetic.wear;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Little companions. Space: pixels, y down, looking towards -z, the ground at y = 0. Each has a big
 * head, moving joints and a face; {@link Pose} says what it is doing.
 */
public final class PetModels {
    private PetModels() {}

    public enum Kind {
        CUBE(true, 6), CRYSTAL(true, 9), ORB(true, 8), FOX(false, 8.5f), CAT(false, 8), DRAGON(true, 9), OWL(true, 8), JELLYFISH(true, 9), DRONE(true, 7), AXOLOTL(true, 5), PENGUIN(false, 8.5f), SLIME(false, 6);

        /** Hovers beside you instead of walking. */
        public final boolean flies;
        public final float tall;

        Kind(boolean flies, float tall) {
            this.flies = flies;
            this.tall = tall;
        }
    }

    /**
     * @param t     seconds
     * @param step  walking phase in radians
     * @param speed 0..1 how fast it moves
     * @param yaw   head turned towards what it looks at, degrees, positive to its right
     * @param pitch head up (-) or down (+), degrees
     * @param sit   0..1
     * @param sleep 0..1
     * @param happy 0..1
     */
    public record Pose(float t, float step, float speed, float yaw, float pitch, float sit, float sleep, float happy) {
        public static final Pose STAND = new Pose(1, 0, 0, 0, 0, 0, 0, 0);
    }

    private static final float TAU = (float) (Math.PI * 2);
    private static final int[] SIDES = {-1, 1}, THREE = {0, 1, 2};
    private static final Material COAT = new Material(0, 0.14f, 0, 0.7f);
    private static final Material WET = new Material(0, 0.95f, 0, 0.2f);
    private static final Map<String, BakedMesh> KEPT = new ConcurrentHashMap<>();

    private static void kept(Mesh m, String key, Consumer<Mesh> build) {
        if (KEPT.size() > 96) {
            KEPT.clear();
        }
        KEPT.computeIfAbsent(key, k -> BakedMesh.of(build)).draw(m);
    }

    private static float sin(double a) {
        return (float) Math.sin(a);
    }

    private static float mix(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float rad(float deg) {
        return (float) Math.toRadians(deg);
    }

    /** 1 with eyes open; blinks now and then, stays shut when asleep. */
    private static float eyes(Pose p) {
        float b = p.t % 3.9f;
        float open = b < 0.16f ? Math.abs(b / 0.08f - 1) : 1;
        return Math.max(0.06f, Math.min(open, 1 - p.sleep * 1.3f));
    }

    public static void draw(WearCanvas w, Kind k, int c, Pose p) {
        switch (k) {
            case CUBE -> cube(w, c, p);
            case CRYSTAL -> crystal(w, c, p);
            case ORB -> orb(w, c, p);
            case FOX -> beast(w, c, p, true);
            case CAT -> beast(w, c, p, false);
            case DRAGON -> dragon(w, c, p);
            case OWL -> owl(w, c, p);
            case JELLYFISH -> jelly(w, c, p);
            case DRONE -> drone(w, c, p);
            case AXOLOTL -> axolotl(w, c, p);
            case PENGUIN -> penguin(w, c, p);
            case SLIME -> slime(w, c, p);
        }
    }

    /** A glossy eye with a highlight, looking along -z; closed it is a curved line. */
    private static void eye(Mesh m, float x, float y, float z, float r, float open, int iris) {
        if (open < 0.2f) {
            m.mat(COAT).tube(new float[][]{{x - r, y, z - r * 0.1f, r * 0.16f}, {x, y + r * 0.45f, z - r * 0.45f, r * 0.2f}, {x + r, y, z - r * 0.1f, r * 0.16f}}, 6, 5, 0xFF241A1A);
            return;
        }
        m.mat(WET).ellipsoid(x, y, z, r, r * 1.12f * open, r * 0.55f, 14, iris);
        m.ellipsoid(x, y + r * 0.05f, z - r * 0.26f, r * 0.68f, r * 0.82f * open, r * 0.45f, 12, 0xFF0C0A12);
        m.mat(Material.GLOW).ellipsoid(x + r * 0.32f, y - r * 0.42f * open, z - r * 0.62f, r * 0.26f, r * 0.28f * open, r * 0.12f, 8, 0xFFFFFFFF);
        m.ellipsoid(x - r * 0.28f, y + r * 0.36f * open, z - r * 0.62f, r * 0.13f, r * 0.14f * open, r * 0.08f, 6, 0xFFDDE8FF);
    }

    // ------------------------------------------------------------------ the first three

    private static void cube(WearCanvas w, int c, Pose p) {
        float squash = 1 + 0.07f * sin(p.t * 2.4f) + 0.16f * p.happy * sin(p.t * 12);
        w.solid(m0 -> {
            Mesh m = m0.transformed(x -> x.translate(0, -3.2f, 0).rotateY(-rad(p.yaw * 0.8f)).rotateX(rad(p.pitch * 0.5f)).rotateZ(rad(8 * p.happy * sin(p.t * 9))).scale(1 / (float) Math.sqrt(squash), squash, 1 / (float) Math.sqrt(squash)));
            kept(m, "cube" + c, b -> {
                b.mat(new Material(0, 0.55f, 0.05f, 0.45f)).roundedBox(-2.7f, -2.7f, -2.7f, 2.7f, 2.7f, 2.7f, 0.95f, 5, c);
                b.mat(new Material(0, 0.4f, 0, 0.4f)).ellipsoid(-1.75f, 0.85f, -2.62f, 0.55f, 0.32f, 0.14f, 10, Colors.lerp(c, 0xFFFF8FA8, 0.75f));
                b.ellipsoid(1.75f, 0.85f, -2.62f, 0.55f, 0.32f, 0.14f, 10, Colors.lerp(c, 0xFFFF8FA8, 0.75f));
                b.mat(COAT).tube(new float[][]{{-0.55f, 0.72f, -2.75f, 0.11f}, {0, 1.12f, -2.8f, 0.13f}, {0.55f, 0.72f, -2.75f, 0.11f}}, 8, 6, 0xFF2A1A20);
                for (int s : SIDES) {
                    b.mat(new Material(0, 0.5f, 0, 0.4f)).ellipsoid(s * 1.35f, 2.75f, -0.3f, 0.85f, 0.45f, 1.15f, 12, Colors.darken(c, 0.18f));
                }
                b.tube(new float[][]{{0, -2.6f, 0, 0.18f}, {0.25f, -3.5f, 0.1f, 0.15f}, {0.1f, -4.1f, 0, 0.13f}}, 8, 7, Colors.darken(c, 0.25f));
            });
            eye(m, -1.15f, -0.25f, -2.62f, 0.68f, eyes(p), 0xFFFFFFFF);
            eye(m, 1.15f, -0.25f, -2.62f, 0.68f, eyes(p), 0xFFFFFFFF);
            m.mat(Material.GLOW).sphere(0.1f, -4.35f, 0, 0.42f, 10, Colors.lerp(c, 0xFFFFFFFF, 0.6f));
        });
        w.aura(m -> m.mat(new Material(0, 0.3f, 0, 0)).sphere(0.1f, -7.6f, 0, 1.25f, 12, Colors.fade(c, 0.55f + 0.2f * sin(p.t * 3))));
    }

    private static void gem(Mesh m, float h, float low, float r, int sides, int c, float twist) {
        for (int i = 0; i < sides; i++) {
            float a0 = TAU * i / sides + twist, a1 = TAU * (i + 1) / sides + twist, y0 = -h * 0.16f, y1 = h * 0.14f;
            float x0 = (float) Math.cos(a0) * r, z0 = (float) Math.sin(a0) * r, x1 = (float) Math.cos(a1) * r, z1 = (float) Math.sin(a1) * r;
            int face = Colors.lerp(c, i % 2 == 0 ? 0xFFFFFFFF : Colors.darken(c, 0.4f), 0.16f + 0.12f * (i % 3));
            m.tri(0, -h, 0, x0, y0, z0, x1, y0, z1, Colors.brighten(face, 0.12f), 1);
            m.quad(x0, y0, z0, x0 * 0.92f, y1, z0 * 0.92f, x1 * 0.92f, y1, z1 * 0.92f, x1, y0, z1, face, 1);
            m.tri(0, low, 0, x1 * 0.92f, y1, z1 * 0.92f, x0 * 0.92f, y1, z0 * 0.92f, Colors.darken(face, 0.2f), 1);
        }
    }

    private static void crystal(WearCanvas w, int c, Pose p) {
        float spin = p.t * (0.9f + 3 * p.happy + 2 * p.speed);
        Consumer<Matrix4f> at = x -> x.translate(0, -5, 0).rotateY(spin).rotateZ(0.12f * sin(p.t));
        w.solid(m -> {
            // A bright heart and small shards that circle it.
            m.transformed(at).mat(Material.GLOW).transformed(x -> x.scale(0.42f)).ellipsoid(0, 0, 0, 1.6f, 3.4f, 1.6f, 10, Colors.lerp(c, 0xFFFFFFFF, 0.7f));
            for (int i = 0; i < 5; i++) {
                float a = p.t * 1.7f + TAU * i / 5, r = 4.3f + 0.5f * sin(p.t * 2 + i * 2), y = 1.3f * sin(p.t * 1.4f + i * 1.9f);
                Mesh s = m.transformed(x -> x.translate((float) Math.cos(a) * r, -5 + y, (float) Math.sin(a) * r).rotateY(a * 2).rotateZ(0.5f));
                s.mat(Material.GEM);
                gem(s, 0.95f, 0.8f, 0.42f, 5, c, 0);
            }
        });
        w.glass(m -> {
            Mesh q = m.transformed(at).mat(new Material(0.15f, 1, 0.22f, 0.95f));
            gem(q, 4.7f, 4.4f, 2.35f, 7, Colors.withAlpha(c, 0.78f), 0);
        });
        w.aura(m -> m.mat(new Material(0, 0.15f, 0, 0)).ellipsoid(0, -5, 0, 4.2f, 6.2f, 4.2f, 16, Colors.fade(c, 0.16f + 0.05f * sin(p.t * 2.3f) + 0.12f * p.happy)));
    }

    private static void orb(WearCanvas w, int c, Pose p) {
        int hot = Colors.lerp(c, 0xFFFFFFFF, 0.65f);
        w.solid(m -> {
            m.mat(Material.GLOW).sphere(0, -4.4f, 0, 0.95f + 0.12f * sin(p.t * 4), 14, hot);
            // Two engraved rings on a tilt, turning against each other.
            for (int i : new int[]{0, 1}) {
                float d = i == 0 ? 1 : -1;
                Mesh q = m.transformed(x -> x.translate(0, -4.4f, 0).rotateZ(d * 0.55f).rotateX(0.35f * d).rotateY(p.t * d * (0.8f + 2 * p.happy)));
                kept(q, "orbring" + i, b -> {
                    b.mat(Material.GOLD).surface(56, 8, 0xFFE9B94E, (u, v, o) -> {
                        float a = u * TAU, e = v * TAU, R = 4.0f + i * 0.75f + 0.13f * (float) Math.cos(e);
                        o.set((float) Math.cos(a) * R, 0.36f * sin(e), sin(a) * R);
                    });
                    for (int k = 0; k < 4; k++) {
                        float a = TAU * k / 4, R = 4.0f + i * 0.75f;
                        b.ellipsoid((float) Math.cos(a) * R, 0, sin(a) * R, 0.36f, 0.5f, 0.36f, 9, 0xFFFFDB8A);
                    }
                });
            }
        });
        w.aura(m -> {
            // A storm of light inside the glass.
            for (int i : THREE) {
                float f = i;
                m.mat(new Material(0, 0.35f, 0, 0)).surface(26, 6, (u, v) -> Colors.fade(i == 1 ? hot : c, 0.8f * sin(u * Math.PI)), (u, v, o) -> {
                    float a = u * 7 + p.t * 1.6f + f * 2.1f, y = (u - 0.5f) * 3.6f, r = 2.1f * (float) Math.sqrt(Math.max(0, 1 - y * y / 5.3f)), e = v * TAU, q = 0.30f * sin(u * Math.PI);
                    o.set((float) Math.cos(a) * (r + q * (float) Math.cos(e)), -4.4f + y + q * sin(e), sin(a) * (r + q * (float) Math.cos(e)));
                });
            }
            m.mat(new Material(0, 0.1f, 0, 0)).sphere(0, -4.4f, 0, 5.4f, 18, Colors.fade(c, 0.20f));
        });
        w.glass(m -> m.mat(new Material(0, 1, 0.08f, 1)).sphere(0, -4.4f, 0, 3.0f, 26, Colors.withAlpha(Colors.lerp(c, 0xFFFFFFFF, 0.35f), 0.20f)));
    }

    // ------------------------------------------------------------------ fox and cat

    private static void beast(WearCanvas w, int c, Pose p, boolean fox) {
        int coat = fox ? 0xFFE8803A : 0xFF8D93A3, pale = fox ? 0xFFFFF1DE : 0xFFF4F2F0, dark = fox ? 0xFF3A2320 : 0xFF565C6E;
        float sit = p.sit, nap = p.sleep, up = 1 - Math.max(sit * 0.0f, nap);
        float bounce = Math.abs(sin(p.step)) * 0.5f * p.speed, breath = 1 + 0.02f * sin(p.t * (nap > 0.5f ? 1.6f : 2.6f));
        float hip = -3.1f * (1 - nap) - 1.35f * nap - bounce;
        // Sitting tips the body up around the hips.
        float tip = 38 * sit * (1 - nap) + 4 * p.speed * sin(p.step * 2);
        Consumer<Matrix4f> body = x -> x.translate(0, hip + 0.9f * sit * (1 - nap), 0).translate(0, 0, 2).rotateX(rad(-tip)).translate(0, 0, -2);
        String k = fox ? "fox" : "cat";
        w.solid(m -> {
            Mesh b = m.transformed(body);
            kept(b.transformed(x -> x.scale(breath, breath, 1)), k + "body", q -> {
                q.mat(COAT).surface(22, 14, (u, v) -> {
                    float low = Math.max(0, sin(u * TAU));
                    int base = !fox && (int) (v * 9) % 2 == 1 && low < 0.3f ? dark : coat;
                    return low > 0.72f ? pale : Colors.lerp(base, pale, Math.max(0, low - 0.5f) * 1.6f);
                }, (u, v, o) -> {
                    float a = u * TAU, z = -2.9f + 6.1f * v, r = (float) Math.sqrt(Math.max(0, 1 - Math.pow(2 * v - 1, 4)));
                    float fat = 1.55f + 0.25f * v - 0.18f * sin(v * Math.PI);
                    o.set((float) Math.cos(a) * r * fat, sin(a) * r * fat * 0.98f, z);
                });
                // Chest ruff.
                q.ellipsoid(0, 0.15f, -2.6f, 1.35f, 1.5f, 1.05f, 16, pale);
            });
            // Legs.
            for (int i = 0; i < 4; i++) {
                int s = i % 2 == 0 ? -1 : 1;
                boolean front = i < 2;
                float ph = (i == 0 || i == 3) ? 0 : (float) Math.PI, swing = 32 * p.speed * sin(p.step + ph), lift = Math.max(0, sin(p.step + ph + 1.4f)) * 0.7f * p.speed;
                if (nap > 0.6f) {
                    m.mat(COAT).capsule(s * 1.15f, -0.55f, front ? -2.6f : 2.2f, s * 1.0f, -0.5f, front ? -4.1f : 0.6f, 0.55f, 9, fox ? dark : pale);
                    continue;
                }
                if (!front && sit > 0.5f) {
                    // Folded haunches and feet.
                    m.mat(COAT).ellipsoid(s * 1.35f, -1.35f, 1.6f, 0.95f, 1.45f, 1.55f, 14, coat);
                    m.capsule(s * 1.4f, -0.5f, 1.4f, s * 1.4f, -0.45f, -0.4f, 0.5f, 9, fox ? dark : pale);
                    continue;
                }
                float hz = front ? -1.9f + 0.5f * sit : 2.1f, hy = hip + 0.8f - (front ? 1.1f * sit : 0), len = -hy - 0.45f - lift;
                Mesh l = m.transformed(x -> x.translate(s * 0.95f, hy, hz).rotateX(rad(swing)));
                l.mat(COAT).tube(new float[][]{{0, 0, 0, 0.75f}, {0, len * 0.5f, 0.1f, 0.52f}, {0, len, 0, 0.5f}}, 8, 9, (u, v) -> v > 0.45f ? fox ? dark : v > 0.75f ? pale : coat : coat);
                l.ellipsoid(0, len + 0.05f, -0.28f, 0.56f, 0.42f, 0.74f, 10, fox ? dark : pale);
            }
            tail(m, p, fox, coat, pale, dark, hip + 0.9f * sit);
            // Collar in the chosen colour, with a bell.
            float hx = 0, hy = mix(mix(hip - 1.9f, hip - 2.9f, sit), -1.9f, nap), hz = mix(mix(-3.3f, -1.7f, sit), -3.6f, nap);
            Mesh h = m.transformed(x -> x.translate(hx, hy + 0.12f * sin(p.t * 2.6f), hz).rotateY(-rad(p.yaw * up)).rotateX(rad(p.pitch * up + 12 * nap)).rotateZ(rad(14 * p.happy * sin(p.t * 3) + 10 * nap)));
            Mesh col = m.transformed(x -> x.translate(0, hy + 1.35f, hz + 0.75f).rotateX(rad(-28 + 20 * nap)));
            kept(col, "collar" + c, q -> {
                q.mat(new Material(0, 0.5f, 0, 0.3f)).surface(26, 7, c, (u, v, o) -> {
                    float a = u * TAU, e = v * TAU, R = 1.28f + 0.2f * (float) Math.cos(e);
                    o.set((float) Math.cos(a) * R, 0.3f * sin(e), sin(a) * R);
                });
                q.mat(Material.GOLD).sphere(0, 0.45f, -1.5f, 0.4f, 12, 0xFFFFCB52);
                q.mat(COAT).capsule(-0.15f, 0.62f, -1.82f, 0.15f, 0.62f, -1.82f, 0.06f, 5, 0xFF4A3210);
            });
            kept(h, k + "head", q -> {
                q.mat(COAT);
                if (fox) {
                    q.ellipsoid(0, 0, 0, 2.35f, 1.95f, 1.9f, 24, (u, v) -> v > 0.62f ? pale : coat);
                    for (int s : SIDES) {
                        q.surface(12, 8, pale, (u, v, o) -> { // cheek ruffs, swept back to a point
                            float a = u * TAU, r = 0.95f * (float) Math.pow(Math.max(0, 1 - v), 0.6);
                            o.set(s * (1.25f + 1.75f * v), 0.62f + sin(a) * r - 0.1f * v, -0.35f + (float) Math.cos(a) * r * 0.8f + 0.7f * v);
                        });
                    }
                    q.surface(18, 10, (u, v) -> sin(u * TAU) > 0.25f ? pale : Colors.lerp(coat, pale, v * 0.35f), (u, v, o) -> {
                        float a = u * TAU, r = 1.15f - 0.72f * v;
                        o.set((float) Math.cos(a) * r, 0.62f + sin(a) * r * 0.78f + 0.12f * v, -1.1f - 2.3f * v);
                    });
                    q.mat(WET).ellipsoid(0, 0.55f, -3.42f, 0.42f, 0.34f, 0.34f, 10, 0xFF1A1214);
                } else {
                    q.ellipsoid(0, 0, 0, 2.3f, 1.95f, 1.85f, 24, (u, v) -> v < 0.32f && Math.abs(((u * 24 + 6) % 4) - 2) < 0.8f && sin(u * TAU) < 0 ? dark : v > 0.7f ? pale : coat);
                    for (int s : SIDES) {
                        q.ellipsoid(s * 0.5f, 0.78f, -1.65f, 0.68f, 0.52f, 0.5f, 12, pale);
                        for (int i = 0; i < 3; i++) {
                            q.tube(new float[][]{{s * 0.9f, 0.7f + i * 0.17f, -1.95f, 0.035f}, {s * 2.0f, 0.55f + i * 0.28f, -2.2f, 0.03f}, {s * 2.9f, 0.7f + i * 0.38f, -1.9f, 0.012f}}, 5, 4, 0xFFF8F8FF);
                        }
                    }
                    q.mat(WET).ellipsoid(0, 0.45f, -2.1f, 0.26f, 0.2f, 0.18f, 8, 0xFFE98AA0);
                }
                q.mat(COAT).tube(new float[][]{{-0.45f, 1.12f, fox ? -2.6f : -2.0f, 0.07f}, {0, 1.3f, fox ? -2.8f : -2.1f, 0.08f}, {0.45f, 1.12f, fox ? -2.6f : -2.0f, 0.07f}}, 6, 5, 0xFF2A1A1A);
            });
            for (int s : SIDES) {
                float tw = (p.t * 0.7f + s) % 3 < 0.2f ? sin(((p.t * 0.7f + s) % 3) / 0.2f * TAU) * 14 : 0;
                Mesh e = h.transformed(x -> x.translate(s * 1.35f, -1.35f, 0.1f).rotateZ(rad(s * (16 + 22 * nap) + tw)).rotateX(rad(-6)));
                kept(e, k + "ear", q -> {
                    float high = fox ? 2.7f : 2.15f, wide = fox ? 1.15f : 1.15f;
                    q.mat(COAT).surface(14, 9, (u, v) -> fox && v > 0.5f ? dark : coat, (u, v, o) -> {
                        float a = u * TAU, r = wide * (float) Math.pow(Math.max(0, 1 - v), 0.75);
                        o.set((float) Math.cos(a) * r, -high * v + 0.3f, sin(a) * r * 0.42f + 0.15f * v);
                    });
                    q.surface(6, 7, fox ? 0xFFFFE9D6 : 0xFFF0A9B8, (u, v, o) -> {
                        float r = wide * 0.62f * (float) Math.pow(Math.max(0, 1 - v), 0.75), x = u * 2 - 1;
                        o.set(x * r, -high * 0.82f * v + 0.05f, -0.50f * (float) Math.pow(Math.max(0, 1 - v), 0.75) - 0.04f + 0.15f * v + 0.1f * x * x);
                    });
                });
                float open = p.happy > 0.6f ? 0.1f : eyes(p);
                eye(h, s * 1.0f, -0.12f, fox ? -1.62f : -1.6f, 0.52f, open, fox ? 0xFFE0A030 : 0xFF7FD89A);
            }
        });
    }

    private static void tail(Mesh m, Pose p, boolean fox, int coat, int pale, int dark, float hip) {
        float wag = (0.35f + 1.3f * p.happy + 0.5f * p.speed) * sin(p.t * (1.6f + 7 * p.happy + 4 * p.speed));
        float nap = p.sleep, low = Math.max(p.sit * 0.75f, nap);
        // Curled around the body when it rests.
        float[][] up = fox ? new float[][]{{0, hip, 2.8f, 0.5f}, {0.5f * wag, hip - 0.3f, 4.6f, 1.15f}, {1.3f * wag, hip - 1.0f, 6.6f, 1.5f}, {2.1f * wag, hip - 2.3f, 8.4f, 0.12f}}
                : new float[][]{{0, hip, 2.9f, 0.42f}, {0.3f * wag, hip - 0.6f, 4.6f, 0.42f}, {0.9f * wag, hip - 2.8f, 5.6f, 0.44f}, {1.7f * wag, hip - 4.8f, 5.0f + 0.4f * wag, 0.40f}};
        float[][] rest = {{0, -0.8f, 3.0f, 0.5f}, {2.4f, -0.7f, 3.6f, fox ? 1.0f : 0.42f}, {3.3f, -0.7f, 1.0f, fox ? 1.2f : 0.42f}, {2.6f, -0.7f, -1.6f + 0.2f * wag, fox ? 0.15f : 0.38f}};
        float[][] q = new float[4][4];
        for (int i = 0; i < 4; i++) {
            for (int j = 0; j < 4; j++) {
                q[i][j] = mix(up[i][j], rest[i][j], low);
            }
        }
        m.mat(COAT).tube(q, 18, 12, (u, v) -> fox ? v > 0.72f ? pale : coat : (int) (v * 11) % 2 == 1 ? dark : coat);
    }

    // ------------------------------------------------------------------ flyers

    private static void dragon(WearCanvas w, int c, Pose p) {
        int belly = Colors.lerp(c, 0xFFFFF0C8, 0.72f), dark = Colors.darken(c, 0.35f);
        float beat = sin(p.t * (7 + 5 * p.speed)), rest = p.sit, y0 = 0.35f * beat * (1 - rest);
        Consumer<Matrix4f> body = x -> x.translate(0, -3.9f + y0 + 0.9f * rest, 0).rotateX(rad(18 * p.speed - 8 * rest));
        w.solid(m -> {
            Mesh b = m.transformed(body);
            kept(b, "dragon" + c, q -> {
                q.mat(new Material(0, 0.45f, 0, 0.55f)).ellipsoid(0, 0, 0, 1.75f, 2.15f, 1.6f, 22, c);
                q.ellipsoid(0, 0.18f, -0.42f, 1.32f, 1.82f, 1.35f, 20, (u, v) -> (int) (v * 14) % 2 == 0 ? belly : Colors.darken(belly, 0.14f));
                for (int s : SIDES) {
                    q.ellipsoid(s * 1.25f, 1.65f, -0.25f, 0.75f, 0.85f, 0.9f, 12, c);
                    q.ellipsoid(s * 1.3f, 2.35f, -0.75f, 0.62f, 0.4f, 0.95f, 12, Colors.darken(c, 0.1f));
                    q.tube(new float[][]{{s * 1.45f, -0.7f, -0.5f, 0.45f}, {s * 2.0f, 0.1f, -1.2f, 0.34f}, {s * 1.6f, 0.4f, -1.9f, 0.3f}}, 8, 9, c);
                    for (int i = -1; i <= 1; i++) {
                        q.mat(new Material(0, 0.7f, 0, 0.2f)).ellipsoid(s * 1.3f + i * 0.35f, 2.5f, -1.6f, 0.14f, 0.16f, 0.3f, 7, 0xFFFFF3D6);
                    }
                    q.mat(new Material(0, 0.45f, 0, 0.55f));
                }
            });
            float sway = sin(p.t * 1.7f), wag = sin(p.t * 9) * p.happy;
            float[][] tail = {{0, 1.2f, 1.0f, 0.95f}, {0.3f * sway, 2.0f, 2.8f, 0.68f}, {1.0f * sway + wag, 1.9f, 4.6f, 0.42f}, {1.7f * sway + 1.6f * wag, 1.0f, 6.0f, 0.18f}};
            b.mat(new Material(0, 0.45f, 0, 0.55f)).tube(tail, 18, 11, (u, v) -> sin(u * TAU) > 0.5f ? belly : c);
            Mesh spade = b.transformed(x -> x.translate(tail[3][0], tail[3][1] - 0.2f, tail[3][2] + 0.2f).rotateX(rad(55)).rotateZ(rad(-20 * sway)));
            spade.extrudeBevel(new float[][]{{0, -1.5f}, {0.95f, 0.1f}, {0.3f, 0.35f}, {0, 0.9f}, {-0.3f, 0.35f}, {-0.95f, 0.1f}}, -0.16f, 0.16f, 0.12f, dark, Colors.brighten(c, 0.15f), dark);
            for (int i = 0; i < 4; i++) {
                float[] s = Mesh.spline(tail, i * 0.24f);
                b.transformed(x -> x.translate(s[0], s[1] - s[3], s[2])).surface(8, 4, Colors.lerp(dark, belly, 0.3f), (u, v, o) -> o.set((float) Math.cos(u * TAU) * 0.22f * (1 - v), -0.75f * v, sin(u * TAU) * 0.42f * (1 - v) + 0.25f * v));
            }
            Mesh h = m.transformed(body).transformed(x -> x.translate(0, -3.0f, -0.65f).rotateX(rad(-18 * p.speed + 8 * rest)).rotateY(-rad(p.yaw)).rotateX(rad(p.pitch + 14 * p.sleep)).rotateZ(rad(12 * p.happy * sin(p.t * 3))));
            kept(h, "dragonhead" + c, q -> {
                q.mat(new Material(0, 0.45f, 0, 0.55f)).ellipsoid(0, 0, 0, 2.05f, 1.75f, 1.8f, 24, c);
                q.ellipsoid(0, 0.62f, -1.35f, 1.35f, 0.92f, 1.15f, 20, (u, v) -> v > 0.62f ? belly : c);
                for (int s : SIDES) {
                    q.mat(COAT).ellipsoid(s * 0.5f, 0.2f, -2.32f, 0.16f, 0.13f, 0.1f, 7, Colors.darken(c, 0.6f));
                    q.mat(new Material(0, 0.6f, 0, 0.3f)).tube(new float[][]{{s * 0.95f, -1.3f, 0.35f, 0.46f}, {s * 1.35f, -2.3f, 1.0f, 0.34f}, {s * 1.3f, -3.2f, 2.0f, 0.05f}}, 10, 9, (u, v) -> Colors.lerp(0xFFD9C08E, 0xFFFFF7E2, v));
                    q.mat(new Material(0, 0.45f, 0, 0.55f));
                    for (int i = 0; i < 3; i++) { // ear fins
                        q.tube(new float[][]{{s * 1.75f, -0.1f + 0.4f * i, 0.4f, 0.22f}, {s * (2.7f - 0.15f * i), -0.7f + 0.75f * i, 1.1f, 0.05f}}, 4, 6, dark);
                        q.tri(s * 1.8f, 0.0f, 0.45f, s * 2.7f, -0.7f, 1.1f, s * 2.4f, 0.75f, 1.1f, Colors.lerp(c, belly, 0.4f), 1);
                    }
                }
                q.mat(COAT).tube(new float[][]{{-0.75f, 0.95f, -2.15f, 0.07f}, {0, 1.12f, -2.42f, 0.08f}, {0.75f, 0.95f, -2.15f, 0.07f}}, 6, 5, 0xFF2A1A1A);
            });
            for (int s : SIDES) {
                eye(h, s * 0.95f, -0.32f, -1.42f, 0.6f, p.happy > 0.6f ? 0.1f : eyes(p), 0xFFFFC93A);
            }
        });
        // Wings with a thin skin between three fingers.
        w.solid(m -> {
            for (int s : SIDES) {
                float open = mix(38 * beat, 62, rest), sweep = mix(12 - 14 * sin(p.t * (7 + 5 * p.speed) - 0.9f), 55, rest);
                Mesh q = m.transformed(body).transformed(x -> x.translate(s * 0.75f, -0.9f, 1.15f).scale(s, 1, 1).rotateY(rad(-sweep)).rotateZ(rad(-14 - open * 0.75f)));
                kept(q, "dragonwing" + c, b -> {
                    float[][] tips = {{5.6f, -1.6f, 0.2f}, {5.4f, 0.9f, 0.6f}, {3.9f, 2.4f, 0.7f}, {0.6f, 1.6f, 0.2f}};
                    float[] wrist = {2.4f, -1.9f, 0};
                    b.mat(new Material(0, 0.4f, 0, 0.4f)).tube(new float[][]{{0, 0, 0, 0.36f}, {1.3f, -1.4f, 0, 0.27f}, {2.4f, -1.9f, 0, 0.25f}}, 8, 8, c);
                    b.ellipsoid(2.4f, -2.2f, 0, 0.16f, 0.42f, 0.16f, 7, 0xFFFFF3D6);
                    for (int i = 0; i < 3; i++) {
                        float[] e = tips[i];
                        b.tube(new float[][]{{wrist[0], wrist[1], wrist[2], 0.2f}, {(wrist[0] + e[0]) / 2, (wrist[1] + e[1]) / 2 - 0.25f, 0.3f, 0.15f}, {e[0], e[1], e[2], 0.05f}}, 8, 6, c);
                        float[] n = tips[i + 1];
                        b.mat(new Material(0, 0.3f, 0.12f, 0.7f)).surface(8, 8, (u, v) -> Colors.lerp(Colors.lerp(c, belly, 0.35f), Colors.lerp(c, belly, 0.75f), v), (u, v, o) -> {
                            float bow = 1 - 0.20f * sin(u * Math.PI) * v;
                            o.set(mix(wrist[0], mix(e[0], n[0], u), v * bow), mix(wrist[1], mix(e[1], n[1], u), v * bow), mix(0, mix(e[2], n[2], u), v) + 0.3f * sin(v * Math.PI) * sin(u * Math.PI));
                        });
                        b.mat(new Material(0, 0.4f, 0, 0.4f));
                    }
                });
            }
        });
    }

    private static void owl(WearCanvas w, int c, Pose p) {
        int brown = Colors.lerp(0xFF8A6242, c, 0.18f), cream = 0xFFF7E8CB, dark = Colors.darken(brown, 0.35f);
        float flap = sin(p.t * (8 + 5 * p.speed)), rest = p.sit, y0 = 0.4f * flap * (1 - rest);
        w.solid(m -> {
            Mesh b = m.transformed(x -> x.translate(0, -3.2f + y0, 0).rotateX(rad(24 * p.speed)));
            kept(b, "owl" + c, q -> {
                q.mat(COAT).surface(26, 18, (u, v) -> {
                    float front = -sin(u * TAU);
                    if (front > 0.35f) { // rows of small dark marks on the chest
                        boolean mark = Math.abs(((v * 9) % 1) - 0.5f) < 0.22f && Math.abs(((u * 24 + (int) (v * 9) % 2 * 0.5f) % 1) - 0.5f) < 0.3f;
                        return mark ? Colors.lerp(brown, cream, 0.35f) : cream;
                    }
                    return Colors.lerp(brown, dark, ((int) (v * 11) % 2) * 0.35f);
                }, (u, v, o) -> {
                    float a = u * TAU, t = v * (float) Math.PI, r = sin(t) * (2.15f + 0.35f * (float) Math.cos(t) * -1);
                    o.set((float) Math.cos(a) * r, -2.6f * (float) Math.cos(t), sin(a) * r * 0.9f);
                });
                for (int s : SIDES) {
                    for (int i = -1; i <= 1; i++) {
                        q.mat(new Material(0, 0.4f, 0, 0.2f)).capsule(s * 0.8f + i * 0.28f, 2.5f, -0.35f, s * 0.8f + i * 0.42f, 2.85f, -1.05f, 0.18f, 7, 0xFFF2A93B);
                    }
                }
                q.mat(COAT);
                for (int i = -2; i <= 2; i++) {
                    q.tube(new float[][]{{i * 0.3f, 1.2f, 1.4f, 0.4f}, {i * 0.55f, 2.6f, 2.4f, 0.42f}, {i * 0.7f, 3.4f, 2.9f, 0.1f}}, 6, 7, i % 2 == 0 ? brown : dark);
                }
            });
            // Layered wings.
            for (int s : SIDES) {
                float open = mix(28 + 44 * flap, -72, rest);
                Mesh q = b.transformed(x -> x.translate(s * 1.75f, -1.25f, 0.2f).scale(s, 1, 1).rotateZ(rad(-open)).rotateY(rad(mix(-10, -28, rest))));
                kept(q, "owlwing" + c, k -> {
                    k.mat(COAT);
                    for (int row = 0; row < 2; row++) {
                        int n = row == 0 ? 7 : 5;
                        for (int i = 0; i < n; i++) {
                            float f = i / (n - 1f), a = rad(mix(row == 0 ? 96 : 100, row == 0 ? 4 : 16, f)), len = (row == 0 ? 2.6f + 2.5f * f : 1.8f + 1.0f * f), bx = 0.3f + (row == 0 ? 1.6f : 1.0f) * f;
                            int col = row == 0 ? i % 2 == 0 ? dark : brown : Colors.lerp(brown, cream, 0.4f);
                            float z = row == 0 ? 0.12f + 0.03f * i : -0.12f + 0.02f * i;
                            k.surface(8, 6, (u, v) -> Colors.lerp(col, cream, v > 0.75f ? 0.35f : 0), (u, v, o) -> {
                                float e = u * TAU, r = 0.52f * (float) Math.sqrt(Math.max(0, 1 - Math.pow(2 * Math.max(0, Math.min(1, v)) - 1, 6)));
                                float x = (float) Math.cos(e) * r, d = v * len;
                                o.set(bx + (float) Math.cos(a) * d - sin(a) * x, sin(a) * d + (float) Math.cos(a) * x, z + sin(e) * r * 0.25f);
                            });
                        }
                    }
                    k.tube(new float[][]{{-0.1f, 0.1f, 0, 0.5f}, {1.2f, -0.2f, 0, 0.42f}, {2.2f, 0.0f, 0.05f, 0.2f}}, 6, 8, brown);
                });
            }
            Mesh h = b.transformed(x -> x.translate(0, -2.75f, -0.1f).rotateX(rad(-24 * p.speed)).rotateY(-rad(p.yaw * 1.2f)).rotateX(rad(p.pitch)).rotateZ(rad(24 * p.happy * sin(p.t * 2.2f) + 6 * sin(p.t * 0.6f))));
            kept(h, "owlhead" + c, q -> {
                q.mat(COAT).ellipsoid(0, 0, 0, 2.35f, 1.85f, 1.95f, 24, brown);
                for (int s : SIDES) {
                    q.ellipsoid(s * 0.98f, 0.05f, -1.35f, 1.18f, 1.22f, 0.62f, 20, (u, v) -> Colors.lerp(cream, brown, 0.15f + 0.15f * ((int) (u * 20) % 2)));
                    q.tube(new float[][]{{s * 1.0f, -1.2f, -0.8f, 0.55f}, {s * 1.7f, -2.0f, -0.4f, 0.4f}, {s * 2.3f, -2.8f, 0.1f, 0.05f}}, 7, 8, dark);
                }
                q.mat(new Material(0, 0.7f, 0, 0.2f)).tube(new float[][]{{0, 0.1f, -1.75f, 0.38f}, {0, 0.55f, -2.2f, 0.3f}, {0, 1.05f, -2.1f, 0.05f}}, 7, 8, 0xFFF2A93B);
            });
            for (int s : SIDES) {
                eye(h, s * 0.98f, -0.02f, -1.78f, 0.76f, eyes(p), 0xFFFFC62E);
            }
        });
    }

    private static void jelly(WearCanvas w, int c, Pose p) {
        int light = Colors.lerp(c, 0xFFFFFFFF, 0.55f);
        float beat = p.t * (2.2f + 2 * p.speed + 2 * p.happy), pump = sin(beat);
        float wide = 1 - 0.13f * pump, high = 1 + 0.12f * pump;
        w.solid(m -> {
            m.mat(new Material(0, 0.4f, 0.75f, 0.4f));
            for (int i = 0; i < 4; i++) {
                float a = TAU * i / 4 + 0.4f;
                m.ellipsoid((float) Math.cos(a) * 0.95f, -7.4f, sin(a) * 0.95f, 0.75f, 0.42f, 0.75f, 10, light);
            }
            eye(m, -0.95f, -6.65f, -2.75f * wide, 0.42f, eyes(p), 0xFF2A2140);
            eye(m, 0.95f, -6.65f, -2.75f * wide, 0.42f, eyes(p), 0xFF2A2140);
        });
        w.glass(m -> {
            m.mat(new Material(0, 0.9f, 0.35f, 1)).surface(40, 14, (u, v) -> Colors.withAlpha(Colors.lerp(light, c, v), 0.34f + 0.34f * v), (u, v, o) -> {
                float a = u * TAU, t = v * 1.85f, frill = Math.max(0, v - 0.75f) * 4;
                float r = 3.15f * sin(t) * wide * (1 + 0.07f * frill * sin(a * 10));
                o.set((float) Math.cos(a) * r, -5.6f - 3.4f * (float) Math.cos(t) * high + 0.18f * frill * sin(a * 10 + 1.5f), sin(a) * r);
            });
            for (int i : new int[]{0, 1, 2, 3}) { // frilly arms
                float a0 = TAU * i / 4 + 0.7f;
                m.mat(new Material(0, 0.5f, 0.4f, 0.8f)).surface(4, 18, (u, v) -> Colors.withAlpha(light, 0.75f * (1 - v * 0.8f)), (u, v, o) -> {
                    float l = v * 5.2f, wob = 0.8f * sin(v * 5 - beat + i) * v, x = (u - 0.5f) * (1.1f + 0.3f * sin(v * 22 + p.t * 2)) * (1 - v * 0.7f);
                    o.set((float) Math.cos(a0) * (0.7f + wob) - sin(a0) * x, -6.2f + l, sin(a0) * (0.7f + wob) + (float) Math.cos(a0) * x);
                });
            }
        });
        w.aura(m -> {
            for (int i = 0; i < 10; i++) {
                float a = TAU * i / 10, d = 2.7f * wide;
                float[][] path = new float[6][];
                for (int j = 0; j < 6; j++) {
                    float v = j / 5f, wob = 0.9f * v * sin(v * 6 - beat + i * 1.3f);
                    path[j] = new float[]{(float) Math.cos(a) * d * (1 - 0.35f * v) + wob * sin(a), -4.8f + 6.4f * v - 0.6f * pump * (1 - v), sin(a) * d * (1 - 0.35f * v) + wob * (float) Math.cos(a) + 1.3f * v * v * p.speed, 0.17f * (1 - v * 0.6f)};
                }
                m.mat(new Material(0, 0.05f, 0, 0)).tube(path, 12, 5, (u, v) -> Colors.fade(light, 0.75f * (1 - v)));
            }
            m.mat(new Material(0, 0.15f, 0, 0)).ellipsoid(0, -6, 0, 5.2f, 5.4f, 5.2f, 18, Colors.fade(c, 0.17f + 0.05f * pump));
        });
    }

    private static void drone(WearCanvas w, int c, Pose p) {
        float tilt = 16 * p.speed;
        w.solid(m0 -> {
            Mesh m = m0.transformed(x -> x.translate(0, -3.9f + 0.12f * sin(p.t * 3.1f), 0).rotateX(rad(tilt)).rotateZ(rad(3 * sin(p.t * 1.3f) + 20 * p.happy * sin(p.t * 6))));
            kept(m, "drone" + c, q -> {
                q.mat(Material.LACQUER).ellipsoid(0, 0, 0, 2.15f, 1.75f, 2.0f, 28, 0xFFEFF2F6);
                q.mat(Material.STEEL).surface(40, 6, 0xFF5B6472, (u, v, o) -> {
                    float a = u * TAU, e = v * TAU;
                    o.set((float) Math.cos(a) * (2.12f + 0.16f * (float) Math.cos(e)), 0.35f + 0.2f * sin(e), sin(a) * (1.98f + 0.16f * (float) Math.cos(e)));
                });
                q.mat(Material.LACQUER).ellipsoid(0, -1.55f, 0.2f, 0.95f, 0.4f, 1.1f, 14, c);
                for (int s : SIDES) {
                    q.mat(Material.STEEL).tube(new float[][]{{s * 1.8f, -0.5f, 0.1f, 0.3f}, {s * 3.0f, -1.0f, 0.1f, 0.24f}, {s * 3.9f, -0.95f, 0.1f, 0.26f}}, 6, 8, 0xFF6C7686);
                    q.mat(Material.LACQUER).surface(30, 8, c, (u, v, o) -> {
                        float a = u * TAU, e = v * TAU;
                        o.set(s * 4.1f + (float) Math.cos(a) * (1.75f + 0.2f * (float) Math.cos(e)), -1.0f + 0.42f * sin(e), 0.1f + sin(a) * (1.75f + 0.2f * (float) Math.cos(e)));
                    });
                    q.mat(Material.STEEL).lathe(s * 4.1f, 0.1f, new float[][]{{0.01f, -1.5f}, {0.3f, -1.4f}, {0.34f, -0.8f}, {0.01f, -0.6f}}, 10, 0xFF8A94A4);
                    q.capsule(s * 0.9f, 1.4f, 0.2f, s * 1.3f, 2.4f, -0.2f, 0.14f, 6, 0xFF6C7686);
                    q.capsule(s * 1.3f, 2.45f, -1.0f, s * 1.3f, 2.45f, 0.9f, 0.16f, 6, 0xFF3A414C);
                }
                q.mat(Material.STEEL).tube(new float[][]{{0.6f, -1.7f, 1.0f, 0.09f}, {0.8f, -3.0f, 1.5f, 0.06f}}, 3, 6, 0xFF8A94A4);
                q.mat(Material.GLOW).sphere(0.82f, -3.1f, 1.55f, 0.2f, 8, 0xFFFF5548);
            });
            for (int s : SIDES) { // rotors
                Mesh r = m.transformed(x -> x.translate(s * 4.1f, -1.2f, 0.1f).rotateY(s * p.t * 26));
                r.mat(new Material(0, 0.5f, 0, 0.2f));
                for (int i : THREE) {
                    r.transformed(x -> x.rotateY(TAU * i / 3).rotateX(0.35f)).box(0.2f, -0.03f, -0.24f, 1.5f, 0.03f, 0.24f, 0xFF2A2F38);
                }
            }
            // The eye: a lens that looks about and squints.
            Mesh e = m.transformed(x -> x.rotateY(-rad(p.yaw * 0.7f)).rotateX(rad(p.pitch * 0.7f - tilt)));
            kept(e, "lens", q -> {
                q.mat(Material.STEEL).surface(30, 6, 0xFF4A515E, (u, v, o) -> {
                    float a = u * TAU, b = v * TAU, R = 1.2f + 0.16f * (float) Math.cos(b);
                    o.set((float) Math.cos(a) * R, sin(a) * R, -1.85f + 0.2f * sin(b));
                });
                q.mat(Material.LACQUER).ellipsoid(0, 0, -1.55f, 1.15f, 1.15f, 0.62f, 20, 0xFF0E1218);
            });
            float open = eyes(p);
            e.mat(Material.GLOW).ellipsoid(0, 0, -2.08f, 0.62f, 0.62f * open, 0.14f, 18, Colors.lerp(c, 0xFFFFFFFF, 0.5f));
            e.ellipsoid(0.28f, -0.32f * open, -2.2f, 0.14f, 0.14f * open, 0.06f, 8, 0xFFFFFFFF);
        });
        w.aura(m -> {
            m.mat(new Material(0, 0.3f, 0, 0)).ellipsoid(0, -3.9f, -2.2f, 1.3f, 1.3f, 0.8f, 12, Colors.fade(c, 0.45f));
            for (int s : SIDES) {
                m.mat(new Material(0, 0.1f, 0, 0)).surface(16, 5, (u, v) -> Colors.fade(c, 0.28f * (1 - v)), (u, v, o) -> o.set(s * 4.1f + (float) Math.cos(u * TAU) * 1.4f * (1 - 0.7f * v), -4.3f + 3.0f * v, sin(u * TAU) * 1.4f * (1 - 0.7f * v)));
            }
        });
    }

    private static void axolotl(WearCanvas w, int c, Pose p) {
        int skin = Colors.lerp(c, 0xFFFFD2DC, 0.62f), gill = Colors.darken(c, 0.05f), belly = Colors.lerp(skin, 0xFFFFFFFF, 0.45f);
        float swim = p.t * (2.6f + 4 * p.speed + 3 * p.happy), amp = 0.35f + 0.5f * p.speed;
        // The spine swims in an S from the head to the tail.
        float[] bend = new float[8];
        for (int i = 0; i < 8; i++) {
            bend[i] = amp * i / 7f * sin(swim - i * 0.75f) * 1.6f;
        }
        w.solid(m0 -> {
            Mesh m = m0.transformed(x -> x.translate(0, -2.3f + 0.25f * sin(p.t * 2), 0));
            float[] rad = {1.35f, 1.5f, 1.45f, 1.25f, 0.95f, 0.65f, 0.4f, 0.14f};
            float[][] path = new float[8][];
            for (int i = 0; i < 8; i++) {
                path[i] = new float[]{bend[i], 0.1f + 0.04f * i, -0.6f + i * 1.25f, rad[i]};
            }
            m.mat(new Material(0, 0.75f, 0, 0.6f)).tube(path, 26, 14, (u, v) -> sin(u * TAU) > 0.4f ? belly : skin);
            m.mat(new Material(0, 0.5f, 0.15f, 0.7f)).surface(2, 22, (u, v) -> Colors.lerp(gill, skin, u), (u, v, o) -> {
                float[] s = Mesh.spline(path, 0.25f + 0.75f * v);
                float hi = 1.35f * (float) Math.pow(sin(Math.PI * Math.min(1, 0.08f + 0.9f * v)), 0.7);
                o.set(s[0], s[1] - s[3] * 0.8f - hi * (1 - u), s[2] + 0.5f * (1 - u) * v);
            });
            m.surface(2, 12, (u, v) -> Colors.lerp(skin, gill, u), (u, v, o) -> {
                float[] s = Mesh.spline(path, 0.6f + 0.4f * v);
                o.set(s[0], s[1] + s[3] * 0.7f + 0.9f * sin(v * Math.PI) * u, s[2]);
            });
            for (int i = 0; i < 4; i++) {
                int s = i % 2 == 0 ? -1 : 1;
                boolean front = i < 2;
                float z = front ? 0.6f : 3.7f, x0 = Mesh.spline(path, front ? 0.12f : 0.5f)[0], a = 0.5f * sin(swim + i * 1.7f);
                m.mat(new Material(0, 0.75f, 0, 0.6f)).tube(new float[][]{{x0 + s * 1.1f, 0.7f, z, 0.42f}, {x0 + s * 1.9f, 1.3f, z + 0.3f + a, 0.3f}, {x0 + s * 2.3f, 1.8f, z - 0.1f + a * 1.6f, 0.26f}}, 6, 8, skin);
                for (int f = -1; f <= 1; f++) {
                    m.ellipsoid(x0 + s * 2.4f + f * 0.22f, 1.95f, z - 0.35f + a * 1.6f, 0.13f, 0.13f, 0.3f, 6, gill);
                }
            }
            Mesh h = m.transformed(x -> x.translate(0, -0.1f, -1.3f).rotateY(-rad(p.yaw * 0.7f)).rotateX(rad(p.pitch * 0.6f)).rotateZ(rad(12 * p.happy * sin(p.t * 5))));
            kept(h, "axohead" + c, q -> {
                q.mat(new Material(0, 0.75f, 0, 0.6f)).surface(26, 16, (u, v) -> sin(u * TAU) > 0.45f ? belly : skin, (u, v, o) -> {
                    float a = u * TAU, t = v * (float) Math.PI, r = (float) Math.pow(Math.max(0, sin(t)), 0.75);
                    o.set((float) Math.cos(a) * r * 2.35f, sin(a) * r * 1.45f, -1.75f * (float) Math.cos(t));
                });
                q.mat(COAT).tube(new float[][]{{-1.25f, 0.35f, -1.45f, 0.06f}, {-0.5f, 0.68f, -1.78f, 0.08f}, {0.5f, 0.68f, -1.78f, 0.08f}, {1.25f, 0.35f, -1.45f, 0.06f}}, 10, 5, Colors.darken(c, 0.45f));
                for (int s : SIDES) {
                    q.mat(new Material(0, 0.4f, 0, 0.4f)).ellipsoid(s * 1.55f, 0.42f, -1.15f, 0.42f, 0.24f, 0.2f, 9, Colors.lerp(gill, 0xFFFF7F9C, 0.5f));
                }
            });
            for (int s : SIDES) {
                eye(h, s * 1.35f, -0.32f, -1.28f, 0.36f, eyes(p), 0xFF1A1420);
                for (int g = 0; g < 3; g++) { // feathery gills
                    float an = rad(-48 + 38 * g + 6 * sin(p.t * 2.4f + g)), len = 2.7f - 0.3f * Math.abs(g - 1);
                    float dx = (float) Math.cos(an) * s, dy = sin(an);
                    h.mat(new Material(0, 0.5f, 0.12f, 0.6f)).tube(new float[][]{{s * 1.8f, dy * 0.8f, 0.7f, 0.28f}, {s * 1.8f + dx * len * 0.6f, dy * (0.8f + len * 0.6f), 1.3f, 0.2f}, {s * 1.8f + dx * len, dy * (0.8f + len) - 0.3f, 1.5f, 0.06f}}, 7, 7, gill);
                    for (int k = 1; k < 7; k++) {
                        float f = k / 7f, bx = s * 1.8f + dx * len * f, by = dy * (0.8f + len * f) - 0.15f * f, bz = 0.7f + 0.8f * f, l = 0.75f * (1 - f * 0.6f);
                        h.tri(bx, by, bz, bx - dy * l * s + dx * 0.4f, by + Math.abs(dx) * l, bz + 0.35f, bx + dx * 0.35f, by + dy * 0.35f, bz, Colors.brighten(gill, 0.12f), 1);
                        h.tri(bx, by, bz, bx + dy * l * s + dx * 0.4f, by - Math.abs(dx) * l, bz + 0.35f, bx + dx * 0.35f, by + dy * 0.35f, bz, Colors.brighten(gill, 0.12f), 1);
                    }
                }
            }
        });
    }

    // ------------------------------------------------------------------ more walkers

    private static void penguin(WearCanvas w, int c, Pose p) {
        int black = 0xFF232833, white = 0xFFF9FAFC, orange = 0xFFF6A32E;
        float waddle = 13 * p.speed * sin(p.step), nap = p.sleep, low = Math.max(p.sit, nap) * 0.55f;
        w.solid(m -> {
            for (int s : SIDES) {
                float lift = Math.max(0, sin(p.step + (s > 0 ? Math.PI : 0))) * 0.7f * p.speed;
                m.mat(new Material(0, 0.45f, 0, 0.2f)).ellipsoid(s * 1.0f, -0.28f - lift, -0.65f - 0.6f * p.speed * sin(p.step + (s > 0 ? Math.PI : 0)), 0.75f, 0.3f, 1.15f, 12, orange);
            }
            Mesh b = m.transformed(x -> x.translate(0, -0.3f + low, 0).rotateZ(rad(waddle)).rotateX(rad(8 * p.speed)));
            kept(b, "penguin", q -> {
                q.mat(COAT.withGloss(0.3f)).surface(28, 18, (u, v) -> {
                    float a = Math.abs(((u + 0.25f) % 1) * 2 - 1); // 1 at the front
                    return a > 0.62f && v > 0.18f ? white : black;
                }, (u, v, o) -> {
                    float a = u * TAU, t = v * (float) Math.PI, r = sin(t) * (2.05f + 0.45f * -(float) Math.cos(t));
                    o.set((float) Math.cos(a) * r, -2.7f - 2.75f * (float) Math.cos(t), sin(a) * r * 0.93f);
                });
                q.tube(new float[][]{{0, -0.9f, 1.7f, 0.55f}, {0, -0.5f, 2.6f, 0.1f}}, 4, 8, black);
            });
            // A scarf in the chosen colour.
            kept(b, "scarf" + c, q -> {
                q.mat(COAT).surface(30, 8, (u, v) -> (int) (u * 14) % 2 == 0 ? c : Colors.brighten(c, 0.28f), (u, v, o) -> {
                    float a = u * TAU, e = v * TAU, R = 1.95f + 0.35f * (float) Math.cos(e);
                    o.set((float) Math.cos(a) * R, -4.75f + 0.42f * sin(e) + 0.15f * sin(a * 2), sin(a) * R * 0.95f);
                });
                q.tube(new float[][]{{1.1f, -4.6f, -1.75f, 0.42f}, {1.4f, -3.4f, -2.35f, 0.45f}, {1.35f, -2.3f, -2.55f, 0.4f}}, 6, 8, (u, v) -> (int) (v * 5) % 2 == 0 ? c : Colors.brighten(c, 0.28f));
            });
            for (int s : SIDES) {
                float flap = 14 + 10 * p.speed + 50 * p.happy * Math.abs(sin(p.t * 9)) + 3 * sin(p.t * 2);
                b.transformed(x -> x.translate(s * 2.05f, -4.1f, 0).rotateZ(rad(-s * flap))).mat(COAT.withGloss(0.3f)).ellipsoid(0, 1.35f, 0.1f, 0.34f, 1.65f, 0.85f, 14, black);
            }
            Mesh h = b.transformed(x -> x.translate(0, -6.05f + 0.6f * nap, -0.1f).rotateZ(rad(-waddle * 0.7f)).rotateY(-rad(p.yaw)).rotateX(rad(p.pitch + 20 * nap)).rotateZ(rad(12 * p.happy * sin(p.t * 4))));
            kept(h, "penguinhead", q -> {
                q.mat(COAT.withGloss(0.3f)).ellipsoid(0, 0, 0, 2.0f, 1.8f, 1.85f, 24, black);
                for (int s : SIDES) {
                    q.ellipsoid(s * 0.78f, 0.12f, -1.0f, 0.98f, 1.12f, 0.92f, 16, white);
                    q.mat(new Material(0, 0.3f, 0, 0.4f)).ellipsoid(s * 1.35f, 0.62f, -1.38f, 0.32f, 0.2f, 0.16f, 8, 0xFFFFB3B8);
                    q.mat(COAT.withGloss(0.3f));
                }
                q.mat(new Material(0, 0.55f, 0, 0.2f)).tube(new float[][]{{0, 0.38f, -1.6f, 0.52f}, {0, 0.5f, -2.3f, 0.34f}, {0, 0.62f, -2.8f, 0.08f}}, 6, 10, orange);
            });
            for (int s : SIDES) {
                eye(h, s * 0.85f, -0.18f, -1.78f, 0.42f, p.happy > 0.6f ? 0.1f : eyes(p), 0xFF1A1620);
            }
        });
    }

    private static void slime(WearCanvas w, int c, Pose p) {
        // Hops along: flat on the ground, tall in the air.
        float hop = Math.max(0, sin(p.step)) * p.speed + p.happy * Math.max(0, sin(p.t * 8)) * 0.8f, y = -3.2f * hop;
        float squash = 1 + 0.30f * hop - 0.26f * p.speed * Math.max(0, -sin(p.step)) + 0.04f * sin(p.t * 2.5f) - 0.22f * Math.max(p.sleep, p.sit * 0.5f);
        float wide = 1 / (float) Math.sqrt(squash);
        Consumer<Matrix4f> at = x -> x.translate(0, y, 0).scale(wide, squash, wide).rotateY(-rad(p.yaw * 0.6f));
        w.solid(m0 -> {
            Mesh m = m0.transformed(at);
            m.mat(new Material(0, 0.6f, 0.25f, 0.4f)).ellipsoid(0.2f, -2.2f + 0.2f * sin(p.t * 1.7f), 0.5f, 1.05f, 1.0f, 1.0f, 14, Colors.darken(c, 0.15f));
            eye(m, -1.05f, -2.7f, -2.45f, 0.6f, eyes(p), 0xFF10141C);
            eye(m, 1.05f, -2.7f, -2.45f, 0.6f, eyes(p), 0xFF10141C);
            m.mat(COAT).tube(new float[][]{{-0.5f, -1.75f, -2.75f, 0.09f}, {0, -1.4f, -2.85f, 0.11f}, {0.5f, -1.75f, -2.75f, 0.09f}}, 6, 5, Colors.darken(c, 0.7f));
            // A sprout on top.
            m.mat(new Material(0, 0.35f, 0, 0.4f)).tube(new float[][]{{0, -4.9f, 0, 0.16f}, {0.1f, -5.9f, 0.1f, 0.12f}}, 4, 6, 0xFF4E8A3A);
            for (int s : SIDES) {
                m.ellipsoid(s * 0.85f + 0.1f, -6.1f - 0.1f * sin(p.t * 3 + s), 0.1f, 0.95f, 0.18f, 0.5f, 12, 0xFF7CC24E);
            }
        });
        w.glass(m0 -> m0.transformed(at).mat(new Material(0, 1, 0.14f, 0.95f)).surface(30, 18, (u, v) -> Colors.withAlpha(Colors.lerp(Colors.brighten(c, 0.3f), c, v), 0.62f), (u, v, o) -> {
            float a = u * TAU, t = v * (float) Math.PI, r = (float) Math.pow(Math.max(0, sin(t)), 0.62) * (2.6f + 0.55f * v);
            o.set((float) Math.cos(a) * r, -2.5f - 2.5f * (float) Math.cos(t), sin(a) * r);
        }));
    }
}
