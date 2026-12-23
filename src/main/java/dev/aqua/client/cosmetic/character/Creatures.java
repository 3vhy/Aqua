package dev.aqua.client.cosmetic.character;

import dev.aqua.client.cosmetic.Grain;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.cosmetic.character.Figures.Head;
import dev.aqua.client.cosmetic.character.Rig.Bone;
import dev.aqua.client.cosmetic.model.Shapes;
import dev.aqua.client.render.Colors;

/** Animals, blobs and other creatures among the 3D characters. */
final class Creatures {
    private Creatures() {}

    private static final int[] SIDES = {-1, 1};

    private static final int INK = 0xFF17131F;

    // ------------------------------------------------------------------ droplet

    static Rig droplet() {
        Rig r = new Rig();
        int light = 0xFFB9F3FF, mid = 0xFF35B9F2, deep = 0xFF1469D8;
        Head face = new Head(2.2f, 0f, 6.9f, 8.2f, 6.7f);
        Rig.Motion turn = (m, p) -> {
            m.translate(0, 4.4f, 0);
            float b = 0.02f * p.wave(0.45f, 0f) + 0.05f * p.dragUp;
            m.rotateZ((float) Math.toRadians(-p.dragSide * 9f));
            m.rotateX((float) Math.toRadians(p.dragBack * 9f));
            Figures.face(m, p, 38f, 0.9f);
            m.scale(1f - b, 1f + b, 1f - b);
        };
        // The skin of water: a tall drop with a tip that leans back.
        float[][] skin = {{-11.4f, 0.9f, 1.5f, 0.02f, 0.02f, 2f}, {-10.4f, 0.6f, 1.1f, 0.62f, 0.62f, 2f}, {-8.6f, 0.25f, 0.6f, 1.7f, 1.7f, 2f}, {-6.2f, 0f, 0.2f, 3.5f, 3.4f, 2f}, {-3.2f, 0, 0, 5.5f, 5.3f, 2f},
                {0f, 0, 0, 6.65f, 6.45f, 2f}, {3.2f, 0, 0, 6.9f, 6.7f, 2f}, {6.4f, 0, 0, 6.0f, 5.85f, 2f}, {8.8f, 0, 0, 4.1f, 4.0f, 2f}, {10.1f, 0, 0, 1.9f, 1.85f, 2f}, {10.45f, 0, 0, 0.02f, 0.02f, 2f}};
        Rig.Node body = r.joint(Bone.BODY, 0, 10f, 0, turn, m -> {
            Shapes.body(m.mat(Figures.SLIME.withEmissive(0.16f)), skin, 5, 44, (u, v) -> 0xC8000000 | (v < 0.45f ? Colors.lerp(light, mid, v / 0.45f) : Colors.lerp(mid, deep, (v - 0.45f) / 0.55f)) & 0xFFFFFF);
            // A brighter heart and bubbles, seen through the water.
            Figures.ball(m.mat(new Material(0f, 0.6f, 0.55f, 0.2f)), 0, 3.4f, 0.8f, 5.0f, 5.2f, 4.6f, 28, 0xFF49CBFA, 0xFF1D7BE4);
            float[][] bubbles = {{3.6f, -3.4f, -2.6f, 0.62f}, {-3.9f, -2.2f, -1.6f, 0.42f}, {2.0f, -6.2f, -0.6f, 0.36f}, {-1.2f, -7.4f, 0.4f, 0.26f}, {5.2f, 1.2f, -1.6f, 0.34f}, {-5.2f, 4.8f, 0.8f, 0.4f}, {4.0f, 6.0f, 2.0f, 0.5f}};
            for (float[] b : bubbles) {
                m.mat(new Material(0f, 1f, 0.75f, 0.4f)).sphere(b[0], b[1], b[2], b[3], 14, 0xFFE4FBFF);
            }
            // Painted highlights.
            face.on(m, -40, -2.6f, 0.02f).rotatedZ(24, 0, 0).mat(Figures.SHINE).ellipsoid(0, 0, 0, 0.72f, 1.9f, 0.12f, 18, 0xFFFFFFFF);
            face.on(m, -47, 0.8f, 0.02f).mat(Figures.SHINE).ellipsoid(0, 0, 0, 0.42f, 0.55f, 0.10f, 14, 0xFFFFFFFF);
        });
        r.joint(body, 0, 2.6f, 0, Figures.eyeMotion(0.22f), m -> face.eyes(m, 23, 2.6f, 1.45f, 1.95f, 0xFF0B1B4A, 0xFF2AA8FF));
        r.joint(body, 0, 0, 0, null, m -> {
            face.blush(m, 40, 5.0f, 1.15f, 0.72f, 0xFFFF7FB0);
            m.mat(Material.SATIN);
            face.smile(m, 5.0f, 8f, 0.75f, 0.20f, 0xFF0B1B4A);
        });
        for (int s : SIDES) {
            int d = s;
            r.on(s < 0 ? Bone.RIGHT_ARM : Bone.LEFT_ARM, m -> {
                m.mat(Figures.SLIME);
                Figures.arm(m, d, 24, mid, 0xFF2A9BEA, -0.9f, 0.9f, 0.6f, 1.15f, 4f, 1.05f, 7.6f, 1.15f);
                Figures.ball(m, d * 0.8f, 8.9f, 0, 1.75f, 1.9f, 1.8f, 26, 0xFF59CDFB, 0xFF1F7DE6);
                m.mat(Figures.SHINE).ellipsoid(d * 0.8f - 0.7f, 8.0f, -1.35f, 0.36f, 0.46f, 0.18f, 12, 0xFFFFFFFF);
            });
            r.on(s < 0 ? Bone.RIGHT_LEG : Bone.LEFT_LEG, m -> {
                m.mat(Figures.SLIME);
                Figures.leg(m, 1.7f, 1.45f, 1.3f, deep, 0xFF2C8DEB);
                Figures.shoe(m, Figures.CERAMIC, 0xFFF4FBFF, 0xFF2AB4F4, 2.15f, 3.5f);
            });
        }
        return r;
    }

    // ------------------------------------------------------------------ blob

    static Rig blob() {
        Rig r = new Rig();
        Head face = new Head(17.6f, 0f, 10.3f, 9.6f, 9.75f);
        float[][] skin = {{8.1f, 0, 0, 0.02f, 0.02f, 2f}, {8.35f, 0, 0, 2.6f, 2.4f, 2f}, {9.6f, 0, 0, 5.7f, 5.3f, 2f}, {12.2f, 0, 0, 8.2f, 7.6f, 2.1f}, {15.6f, 0, 0, 9.4f, 8.8f, 2.2f}, {19.2f, 0, 0, 9.9f, 9.3f, 2.3f}, {22.2f, 0, 0, 9.6f, 9.0f, 2.4f},
                {23.7f, 0, 0, 7.9f, 7.4f, 2.4f}, {24f, 0, 0, 0.02f, 0.02f, 2f}};
        Rig.Node body = r.joint(Bone.ROOT, 0, 24f, 0, (m, p) -> {
            // Squash and stretch: idle breathing, a hop with every step, flattening on landings.
            float hop = Math.abs((float) Math.sin(p.walk * 0.6662f)) * p.stride;
            float s = 0.035f * p.wave(0.55f, 0f) + 0.22f * hop - 0.10f * p.stride - 0.20f * p.sneak + 0.16f * p.dragUp;
            s = Math.max(-0.35f, Math.min(0.35f, s));
            m.translate(0, -3.4f * hop, 0);
            m.rotateX((float) Math.toRadians(p.dragBack * 8f));
            m.rotateZ((float) Math.toRadians(-p.dragSide * 8f));
            m.rotateY((float) Math.toRadians(Math.max(-50, Math.min(50, p.headYaw)) * 0.8f));
            m.scale(1 - s * 0.55f, 1 + s, 1 - s * 0.55f);
        }, m -> {
            Shapes.body(m.mat(Figures.SLIME.withEmissive(0.24f)), skin, 6, 52, (u, v) -> 0xD4000000 | Colors.lerp(0xFFA8FBDD, v < 0.5f ? 0xFF3FDDAB : 0xFF1DB38F, v) & 0xFFFFFF);
            Figures.ball(m.mat(new Material(0f, 0.7f, 0.5f, 0.2f)), 0, 18.6f, 1.2f, 5.6f, 4.4f, 5.0f, 28, 0xFF4BE6B5, 0xFF0F9C80);
            float[][] bubbles = {{5.6f, 13.2f, -3.2f, 0.75f}, {-6.0f, 14.6f, -2.6f, 0.5f}, {-3.4f, 11.0f, -1.2f, 0.45f}, {2.0f, 10.6f, 1.6f, 0.38f}, {7.2f, 18.6f, 1.6f, 0.6f}, {-7.6f, 19.4f, 0.6f, 0.42f}, {0.6f, 12.2f, 4.4f, 0.8f}, {-4.6f, 16.0f, 5.6f, 0.6f}};
            for (float[] b : bubbles) {
                m.mat(new Material(0f, 1f, 0.7f, 0.4f)).sphere(b[0], b[1], b[2], b[3], 14, 0xFFE2FFF4);
            }
            face.on(m, -38, 11.2f, 0.02f).rotatedZ(38, 0, 0).mat(Figures.SHINE).ellipsoid(0, 0, 0, 0.95f, 2.1f, 0.14f, 20, 0xFFFFFFFF);
            face.on(m, -53, 13.8f, 0.02f).mat(Figures.SHINE).ellipsoid(0, 0, 0, 0.5f, 0.62f, 0.12f, 14, 0xFFFFFFFF);
        });
        r.joint(body, 0, 17f, 0, Figures.eyeMotion(0.3f), m -> face.eyes(m, 21, 17f, 1.75f, 2.35f, 0xFF0A2B2B, 0xFF2BE0A8));
        r.joint(body, 0, 0, 0, null, m -> {
            face.blush(m, 39, 19.9f, 1.5f, 0.85f, 0xFFFF8FA8);
            // An open, happy mouth with a little tongue.
            Mesh q = face.on(m, 0, 20.0f, 0.03f);
            q.mat(Material.SATIN).ellipsoid(0, 0, 0, 1.25f, 0.95f, 0.22f, 22, 0xFF0A3A38);
            q.mat(Figures.PLUSH).ellipsoid(0, 0.42f, -0.10f, 0.74f, 0.42f, 0.18f, 16, 0xFFFF7C93);
        });
        // A sprout on top that flops about.
        Rig.Node stem = r.joint(body, 0, 8.4f, 0, Figures.hang(0, 0f, -0.6f, -0.6f), m -> m.mat(Figures.SLIME).tube(new float[][]{{0, 8.9f, 0, 0.42f}, {0.1f, 7.4f, 0, 0.30f}, {0.1f, 6.0f, 0.1f, 0.26f}}, 8, 12, 0xFF1FA77A));
        for (int s : SIDES) {
            int d = s;
            r.joint(stem, 0.1f, 6.0f, 0.1f, (m, p) -> m.rotateZ((float) Math.toRadians(d * (6f * p.wave(0.6f, 0f) - 24f * p.dragUp))), m -> {
                m.mat(new Material(0f, 0.6f, 0.1f, 0.5f));
                Mesh q = m.transformed(x -> x.translate(0.1f, 6.0f, 0.1f).rotateZ(-d * 0.35f));
                Figures.soft(q, d * 1.7f, -0.25f, 0, 1.75f, 0.32f, 0.95f, 2f, 22, 0xFF8AF5A9, 0xFF2FBF77);
            });
        }
        return r;
    }

    // ------------------------------------------------------------------ ghost

    static Rig ghost() {
        Rig r = new Rig().whole((m, p) -> m.translate(0, -2.2f + 1.1f * p.wave(0.34f, 0), 0));
        int top = 0xFFFFFFFF, low = 0xFFB9C6F2;
        Head face = new Head(-3.6f, 0f, 5.9f, 6.2f, 5.7f);
        Rig.Motion lean = (m, p) -> {
            m.rotateX((float) Math.toRadians(p.dragBack * 13f));
            m.rotateZ((float) Math.toRadians(-p.dragSide * 13f));
            m.rotateY((float) Math.toRadians(p.dragTurn * 0.2f));
        };
        Material sheet = new Material(0f, 0.30f, 0.16f, 0.75f);
        // The sheet: smooth over the head, falling into folds.
        Rig.Node body = r.joint(Bone.BODY, 0, -4f, 0, lean, m -> {
            m.mat(sheet).surface(72, 40, (u, v) -> Colors.lerp(top, low, Math.max(0, v - 0.35f) / 0.65f), (u, v, o) -> {
                double a = u * Math.PI * 2;
                float y, rr;
                if (v < 0.34f) {
                    double b = v / 0.34f * Math.PI / 2;
                    y = -3.6f - 6.2f * (float) Math.cos(b);
                    rr = 5.9f * (float) Math.sin(b);
                } else {
                    float k = (v - 0.34f) / 0.66f;
                    y = -3.6f + 15.6f * k;
                    rr = 5.9f + 0.9f * k * k - 0.5f * (float) Math.sin(k * Math.PI);
                }
                float k = Math.max(0f, (v - 0.45f) / 0.55f);
                float fold = k * k * (0.62f * (float) Math.sin(a * 7) + 0.30f * (float) Math.sin(a * 3 + 1));
                o.set((rr + fold) * (float) Math.cos(a), y, (rr * 0.95f + fold) * (float) Math.sin(a));
            });
            m.mat(Figures.HALO).ellipsoid(0, 1.5f, 0, 9.5f, 13.5f, 9.0f, 26, 0x1CB4C8FF);
        });
        // Two hems turning against each other make the edge ripple.
        for (int i = 0; i < 2; i++) {
            int k = i;
            r.joint(body, 0, 10f, 0, (m, p) -> {
                m.rotateX((float) Math.toRadians(p.dragBack * 16f - 6f * p.dragUp));
                m.rotateZ((float) Math.toRadians(-p.dragSide * 14f));
                m.rotateY((float) Math.toRadians((k == 0 ? 9f : -9f) * p.wave(0.30f, k * 0.25f)));
                m.scale(1f, 1f + 0.10f * p.wave(0.4f, k * 0.5f), 1f);
            }, m -> m.mat(sheet).surface(84, 10, (u, v) -> Colors.lerp(k == 0 ? low : Colors.darken(low, 0.12f), 0xFF8E9FE6, v), (u, v, o) -> {
                double a = u * Math.PI * 2;
                float lobe = (float) Math.pow(Math.abs(Math.sin(a * 4 + k * 1.2)), 0.7);
                float fold = 0.62f * (float) Math.sin(a * 7) + 0.30f * (float) Math.sin(a * 3 + 1);
                float rr = 6.75f + fold * (1 - 0.3f * v) - k * 0.55f + v * 0.35f;
                o.set(rr * (float) Math.cos(a), 11.3f + v * (2.0f + 4.4f * lobe), rr * 0.95f * (float) Math.sin(a));
            }));
        }
        Rig.Motion turn = (m, p) -> Figures.face(m, p, 45f, 1.0f);
        Rig.Node look = r.joint(body, 0, -4f, 0, turn, m -> {
            face.blush(m, 40, -2.1f, 1.1f, 0.65f, 0xFFFF9CC8);
            Mesh q = face.on(m, 0, -1.4f, 0.02f);
            q.mat(Material.SATIN).ellipsoid(0, 0, 0, 0.78f, 0.95f, 0.18f, 20, 0xFF231B3B);
            q.mat(Figures.PLUSH).ellipsoid(0, 0.45f, -0.09f, 0.46f, 0.36f, 0.12f, 14, 0xFFFF86A6);
        });
        r.joint(look, 0, -4.2f, 0, Figures.eyeMotion(0.25f), m -> face.eyes(m, 22, -4.2f, 1.25f, 1.75f, 0xFF1A1433, 0xFF8C7BFF));
        for (int s : SIDES) {
            int d = s;
            r.on(s < 0 ? Bone.RIGHT_ARM : Bone.LEFT_ARM, m -> {
                m.mat(sheet);
                Figures.arm(m, d, 24, 0xFFF3F5FF, 0xFFDDE4FF, -1.4f, 1.5f, 1f, 1.9f, 4.5f, 1.75f, 7.6f, 1.65f);
                Figures.ball(m, d * 0.8f, 8.8f, -0.1f, 1.75f, 1.9f, 1.8f, 24, 0xFFE6EBFF, 0xFFC4CFF6);
                m.tube(new float[][]{{d * 0.4f, 8.0f, -1.2f, 0.55f}, {d * 0.2f, 8.8f, -1.75f, 0.5f}}, 4, 12, 0xFFE0E6FF);
            });
        }
        return r;
    }

    // ------------------------------------------------------------------ penguin

    static Rig penguin() {
        Rig r = new Rig();
        int coat = 0xFF2A3350, dark = 0xFF1A2038, white = 0xFFFDFCF8, orange = 0xFFFF9D2E;
        Head h = new Head(-3.9f, 0f, 5.7f, 5.3f, 5.3f);
        r.on(Bone.HEAD, m -> {
            h.skin(m, Figures.PLUSH, 44, 0xFF35406A, coat);
            // The white face: two round cheeks meeting under a widow's peak.
            for (int s : SIDES) {
                h.on(m, s * 21, -3.3f, -0.20f).mat(Figures.PLUSH).ellipsoid(0, 0, 0, 2.35f, 2.95f, 0.42f, 30, white);
            }
            h.on(m, 0, -1.6f, -0.18f).mat(Figures.PLUSH).ellipsoid(0, 0, 0, 2.6f, 1.75f, 0.42f, 28, white);
            h.blush(m, 38, -1.7f, 0.95f, 0.6f, 0xFFFF8E9E);
            // Beak.
            Mesh b = h.on(m, 0, -2.2f, 0f);
            b.mat(Figures.CERAMIC);
            Figures.soft(b, 0, -0.18f, -0.75f, 1.15f, 0.52f, 1.35f, 2f, 24, 0xFFFFB648, orange);
            Figures.soft(b, 0, 0.32f, -0.45f, 0.85f, 0.36f, 0.95f, 2f, 20, 0xFFE97F1C, 0xFFD96F12);
        });
        r.joint(Bone.HEAD, 0, -4.2f, 0, Figures.eyeMotion(0.12f), m -> h.eyes(m, 24, -4.2f, 0.98f, 1.32f, 0xFF11131F, 0xFF5A78D8));
        r.joint(Bone.HEAD, 0, -9f, 0, Figures.hang(0, 0f, -0.8f, -0.8f), m -> {
            m.mat(Figures.PLUSH);
            m.tube(new float[][]{{0, -8.8f, 0, 0.55f}, {0.1f, -10.2f, 0.5f, 0.42f}, {0.2f, -11.0f, 1.6f, 0.04f}}, 10, 12, coat);
            m.tube(new float[][]{{-0.4f, -8.8f, 0.2f, 0.45f}, {-0.9f, -9.8f, 0.7f, 0.32f}, {-1.3f, -10.1f, 1.6f, 0.04f}}, 10, 12, dark);
        });
        r.on(Bone.BODY, m -> {
            float[][] rows = {{-0.4f, 0, 0, 0.02f, 0.02f, 2f}, {-0.2f, 0, 0, 3.0f, 2.9f, 2f}, {2.0f, 0, 0, 4.7f, 4.4f, 2f}, {7f, 0, -0.2f, 6.1f, 5.7f, 2f}, {12.5f, 0, -0.4f, 6.9f, 6.5f, 2f}, {17.5f, 0, -0.1f, 6.0f, 5.7f, 2f}, {20.2f, 0, 0, 3.4f, 3.2f, 2f}, {20.7f, 0, 0, 0.02f, 0.02f, 2f}};
            Shapes.body(m.mat(Figures.PLUSH), rows, 8, 96, (u, v) -> {
                float side = Math.abs((u + 0.25f) % 1f), q = Math.min(side, 1f - side) / 0.185f, w = (v - 0.50f) / 0.36f;
                float in = 1f - (q * q + w * w * Math.abs(w));
                return Colors.lerp(Colors.lerp(coat, dark, v), Colors.lerp(white, 0xFFEFE6DA, v), Math.max(0f, Math.min(1f, in * 6f + 0.5f)));
            });
            m.mat(Figures.PLUSH);
            Figures.soft(m, 0, 17.0f, 6.0f, 1.8f, 0.8f, 2.4f, 2f, 20, dark, dark);
            Figures.scarf(m, 0.3f, 4.35f, 0.85f, 0xFF29C5C7, 0xFFE9FFFB);
        });
        Rig.Node end = r.joint(Bone.BODY, 2.6f, 1.4f, -3.9f, (m, p) -> {
            m.rotateX((float) Math.toRadians(-6f + p.dragBack * 26f + p.dragUp * -40f));
            m.rotateZ((float) Math.toRadians(-8f - p.dragSide * 20f + 3f * p.wave(0.3f, 0)));
        }, m -> {
            m.mat(Figures.CLOTH);
            Figures.strip(m, 2.6f, -4.75f, 1.2f, 5.0f, 0.95f, 1.15f, 0.32f, 0xFF29C5C7, 0xFF1FA9AE);
        });
        r.joint(end, 2.6f, 5.0f, -4.7f, Figures.hang(1, 0f, 0.8f, 1f), m -> {
            m.mat(Figures.CLOTH);
            Figures.strip(m, 2.6f, -4.75f, 4.8f, 7.6f, 1.15f, 1.25f, 0.32f, 0xFFE9FFFB, 0xFF29C5C7);
            for (int i = 0; i < 5; i++) {
                m.capsule(1.6f + i * 0.5f, 7.5f, -4.75f, 1.55f + i * 0.52f, 8.5f, -4.75f, 0.17f, 8, 0xFF1C9CA2);
            }
        });
        for (int s : SIDES) {
            int d = s;
            r.on(s < 0 ? Bone.RIGHT_ARM : Bone.LEFT_ARM, m -> {
                // Flippers: flat, curved, white on the inside.
                m.mat(Figures.PLUSH);
                Shapes.body(m, new float[][]{{-1.7f, d * 0.1f, 0, 0.02f, 0.02f, 2f}, {-1.3f, d * 0.15f, 0, 0.8f, 1.2f, 2f}, {1.5f, d * 0.55f, 0, 1.05f, 2.15f, 2f}, {5.5f, d * 1.05f, 0, 0.85f, 2.3f, 2f}, {9.2f, d * 1.2f, -0.2f, 0.62f, 1.6f, 2f}, {10.9f, d * 0.9f, -0.3f, 0.02f, 0.02f, 2f}},
                        5, 28, Figures.fade(coat, dark));
                m.ellipsoid(d * 0.55f, 5.2f, -0.05f, 0.62f, 4.3f, 1.55f, 24, Figures.fade(white, 0xFFECE6DE));
            });
            r.on(s < 0 ? Bone.RIGHT_LEG : Bone.LEFT_LEG, m -> {
                m.mat(Figures.PLUSH);
                Figures.ball(m, 0, 4.6f, 0, 2.6f, 3.0f, 2.6f, 24, dark);
                m.mat(Figures.CERAMIC.withGloss(0.6f));
                m.capsule(0, 6f, 0, 0, 10.6f, 0, 1.15f, 16, 0xFFE98A1E);
                // Webbed foot: three toes.
                for (int i = -1; i <= 1; i++) {
                    m.tube(new float[][]{{0, 10.7f, 0.5f, 1.0f}, {i * 0.9f, 11.0f, -1.6f, 0.85f}, {i * 1.7f, 11.3f, -3.7f, 0.62f}}, 9, 14, orange);
                }
                Figures.soft(m, 0, 11.45f, -1.5f, 1.9f, 0.40f, 2.1f, 2.4f, 24, 0xFFFFAE45, 0xFFE07F14);
            });
        }
        return r;
    }

    // ------------------------------------------------------------------ sea dragon

    static Rig seaDragon() {
        Rig r = new Rig();
        int teal = 0xFF22B8AE, deep = 0xFF0E6E86, belly = 0xFFF2EBC4, horn = 0xFFFFE9B8, fin = 0xFF6BE6E0, coral = 0xFFFF7F6B;
        Material scale = new Material(0.10f, 0.58f, 0f, 0.45f, Grain.SCALES, 0.62f);
        Material skin = new Material(0f, 0.50f, 0f, 0.45f);
        Material web = new Material(0f, 0.75f, 0.12f, 0.6f);
        Head h = new Head(-4.8f, 0.2f, 5.2f, 5.0f, 5.0f);
        r.on(Bone.HEAD, m -> {
            h.skin(m, scale, 44, teal, 0xFF18979B);
            // Muzzle with cream chin, nostrils and two small teeth.
            m.mat(skin);
            Figures.soft(m, 0, -2.7f, -4.7f, 3.1f, 2.0f, 2.6f, 2.3f, 34, 0xFF2CC6B8, 0xFF1EA5A4);
            Figures.soft(m, 0, -1.45f, -4.3f, 2.85f, 1.15f, 2.6f, 2.3f, 30, belly, 0xFFE5D8A4);
            for (int s : SIDES) {
                Figures.ball(m.mat(skin), s * 1.15f, -4.15f, -6.35f, 0.52f, 0.42f, 0.42f, 16, 0xFF34D0C0);
                m.mat(Material.MATTE).ellipsoid(s * 1.2f, -4.1f, -6.72f, 0.20f, 0.16f, 0.12f, 10, 0xFF07434C);
                m.mat(Figures.CERAMIC).lathe(s * 1.6f, -6.35f, new float[][]{{0.32f, -2.15f}, {0.22f, -1.7f}, {0.02f, -1.2f}}, 12, 0xFFFFFFFF);
                // Horns.
                m.mat(new Material(0f, 0.6f, 0f, 0.2f)).tube(new float[][]{{s * 2.4f, -8.6f, 0.6f, 0.92f}, {s * 3.1f, -10.6f, 1.6f, 0.72f}, {s * 3.4f, -12.2f, 3.3f, 0.40f}, {s * 2.9f, -13.2f, 4.9f, 0.05f}}, 22, 16, (u, v) -> Colors.lerp(0xFFD8A766, horn, Math.min(1f, v * 1.6f)));
                for (int i = 0; i < 3; i++) {
                    float[] c = Mesh.spline(new float[][]{{s * 2.4f, -8.6f, 0.6f, 0.92f}, {s * 3.1f, -10.6f, 1.6f, 0.72f}, {s * 3.4f, -12.2f, 3.3f, 0.40f}, {s * 2.9f, -13.2f, 4.9f, 0.05f}}, 0.10f + i * 0.17f);
                    Mesh q = m.transformed(x -> x.translate(c[0], c[1], c[2]).rotateX(-0.45f).rotateZ(s2(c[0]) * 0.25f));
                    q.lathe(0, 0, new float[][]{{c[3] * 0.98f, -0.16f}, {c[3] * 1.12f, 0f}, {c[3] * 0.98f, 0.16f}}, 16, 0xFFC99757);
                }
            }
            h.blush(m, 52, -2.6f, 0.9f, 0.55f, coral);
            // Crest of soft spikes.
            m.mat(skin);
            for (int i = 0; i < 4; i++) {
                float a = -0.25f + i * 0.52f;
                float y = -4.8f - 5.0f * (float) Math.cos(a), z = 0.2f + 5.0f * (float) Math.sin(a);
                Mesh q = m.transformed(x -> x.translate(0, y, z).rotateX(-a - 0.35f));
                Figures.soft(q, 0, -0.55f, 0, 0.42f, 1.45f - i * 0.13f, 0.85f, 1.8f, 18, coral, 0xFFE85F55);
            }
        });
        r.joint(Bone.HEAD, 0, -5.4f, 0, Figures.eyeMotion(0.12f), m -> h.irisEyes(m, 32, -5.5f, 1.25f, 1.55f, 0xFFFFB02E, 0xFF0B4A55));
        for (int s : SIDES) {
            int d = s;
            // Ear fins that fan out.
            r.joint(Bone.HEAD, d * 4.7f, -5f, 1.2f, (m, p) -> m.rotateY((float) Math.toRadians(d * (6f * p.wave(0.3f, 0) + 16f * p.dragBack))).rotateZ((float) Math.toRadians(d * 14f * p.dragUp)),
                    m -> fan(m, d * 4.5f, -5f, 1.2f, d, 4, 5.2f, 0.95f, fin, coral, web, skin));
        }
        r.on(Bone.BODY, m -> {
            float[][] rows = {{-0.8f, 0, 0, 0.02f, 0.02f, 2f}, {-0.6f, 0, 0, 2.5f, 2.4f, 2f}, {1.2f, 0, 0, 3.7f, 3.3f, 2f}, {4.5f, 0, 0, 4.4f, 3.9f, 2f}, {8.5f, 0, -0.2f, 4.9f, 4.4f, 2f}, {11.6f, 0, 0, 4.4f, 4.0f, 2f}, {13.2f, 0, 0, 2.4f, 2.2f, 2f}, {13.5f, 0, 0, 0.02f, 0.02f, 2f}};
            Shapes.body(m.mat(scale), rows, 5, 40, Figures.fade(teal, 0xFF17939B));
            // Belly plates.
            for (int i = 0; i < 6; i++) {
                float y = 1.4f + i * 1.95f, w = 2.35f + 0.85f * (float) Math.sin((i + 0.6f) / 6f * Math.PI);
                org.joml.Vector3f p = new org.joml.Vector3f();
                Shapes.section(rows, 0.75f, (y + 0.8f) / 14.3f, p);
                m.mat(skin);
                Figures.soft(m, 0, y, p.z + 1.45f, w * 1.15f, 1.75f, 2.0f, 2.2f, 32, Colors.lerp(belly, 0xFFFFFFFF, 0.25f), 0xFFDCCB92);
            }
            for (int i = 0; i < 4; i++) {
                float y = 1.4f + i * 2.8f;
                org.joml.Vector3f p = new org.joml.Vector3f();
                Shapes.section(rows, 0.25f, (y + 0.8f) / 14.3f, p);
                Mesh q = m.transformed(x -> x.translate(0, y, p.z).rotateX(-1.15f));
                Figures.soft(q.mat(skin), 0, -0.5f, 0, 0.40f, 1.5f, 0.95f, 1.8f, 18, coral, 0xFFE85F55);
            }
        });
        // Wings: they beat faster in the air and fold while standing.
        for (int s : SIDES) {
            int d = s;
            Rig.Node arm = r.joint(Bone.BODY, d * 1.8f, 2.6f, 3.4f, (m, p) -> {
                float beat = p.glide > 0.5f ? 5f * p.wave(0.5f, 0) : 9f * p.wave(0.4f, 0) * (1f + 0.8f * p.stride) + 26f * p.dragUp * p.wave(2.2f, 0);
                float open = -26f + 30f * p.glide + beat;
                m.rotateY((float) Math.toRadians(d * (24f - 18f * p.glide + 0.5f * beat)));
                m.rotateZ((float) Math.toRadians(d * -open * 0.6f));
            }, m -> wing(m, d, teal, deep, fin, web, skin));
        }
        // Tail: five pieces, each hanging on the last.
        Rig.Node last = null;
        float[] zs = {3.0f, 5.6f, 8.4f, 11.2f, 13.8f, 16.2f}, ys = {10.6f, 12.0f, 13.2f, 13.9f, 13.9f, 13.2f}, rs = {2.75f, 2.15f, 1.62f, 1.15f, 0.72f, 0.30f};
        for (int i = 0; i < 5; i++) {
            int k = i;
            Rig.Motion mo = Figures.tail(i, 8f, i == 0 ? 2f : 0f);
            java.util.function.Consumer<Mesh> b = m -> {
                float[][] p = new float[6][];
                for (int j = 0; j < 6; j++) {
                    p[j] = new float[]{0, ys[j], zs[j], rs[j]};
                }
                float[][] part = new float[5][];
                for (int j = 0; j < 5; j++) {
                    part[j] = Mesh.spline(p, (k + j / 4f) / 5f);
                }
                m.mat(scale).tube(part, 8, 26, Colors.lerp(teal, deep, k / 5f));
                float[] c = Mesh.spline(p, (k + 0.5f) / 5f);
                if (k < 4) {
                    Mesh q = m.transformed(x -> x.translate(0, c[1] - c[3], c[2]).rotateX(-0.5f));
                    Figures.soft(q.mat(skin), 0, -0.35f, 0, 0.32f, 1.15f - k * 0.13f, 0.72f, 1.8f, 16, coral, 0xFFE85F55);
                } else {
                    fan(m.transformed(x -> x.translate(0, 13.2f, 15.8f).rotateY(-(float) Math.PI / 2)), 0, 0, 0, 1, 5, 4.6f, 1.2f, fin, coral, web, skin);
                }
            };
            last = i == 0 ? r.joint(Bone.BODY, 0, ys[0], zs[0], mo, b) : r.joint(last, 0, ys[i], zs[i], mo, b);
        }
        for (int s : SIDES) {
            int d = s;
            r.on(s < 0 ? Bone.RIGHT_ARM : Bone.LEFT_ARM, m -> {
                m.mat(scale);
                Figures.arm(m, d, 26, teal, 0xFF1794A0, -1.7f, 1.4f, 0.4f, 1.95f, 4f, 1.65f, 7.8f, 1.55f);
                m.mat(skin);
                Figures.hand(m, d, 1.7f, 0xFF1FA9A6);
                for (int i = 0; i < 3; i++) {
                    m.mat(Figures.CERAMIC).tube(new float[][]{{d * (1.5f - i * 0.75f), 10.1f, -1.15f, 0.36f}, {d * (1.5f - i * 0.75f), 10.9f, -1.6f, 0.22f}, {d * (1.45f - i * 0.75f), 11.2f, -2.1f, 0.03f}}, 7, 10, horn);
                }
                fan(m.transformed(x -> x.translate(d * 2.0f, 3.6f, 0.6f)), 0, 0, 0, d, 3, 2.6f, 0.8f, fin, coral, web, skin);
            });
            r.on(s < 0 ? Bone.RIGHT_LEG : Bone.LEFT_LEG, m -> {
                m.mat(scale);
                Figures.leg(m, 2.35f, 1.75f, 1.6f, 0xFF17939B, deep);
                m.mat(skin);
                Figures.soft(m, 0, 10.7f, -0.9f, 2.2f, 1.35f, 3.0f, 2.3f, 28, 0xFF1FA9A6, 0xFF14808A);
                for (int i = -1; i <= 1; i++) {
                    m.mat(Figures.CERAMIC).tube(new float[][]{{i * 1.2f, 11.1f, -3.2f, 0.46f}, {i * 1.3f, 11.4f, -4.1f, 0.32f}, {i * 1.3f, 11.75f, -4.8f, 0.04f}}, 7, 10, horn);
                }
            });
        }
        return r;
    }

    private static float s2(float x) {
        return Math.signum(x);
    }

    /** A fan of skin between rays, sticking out along x. */
    private static void fan(Mesh m, float x, float y, float z, int s, int rays, float len, float spread, int skin, int ray, Material web, Material bone) {
        float a0 = -spread, step = 2 * spread / (rays - 1);
        int n = (rays - 1) * 6;
        for (int side = -1; side <= 1; side += 2) {
            float off = side * 0.05f;
            m.mat(web).surface(n, 6, (u, v) -> Colors.lerp(Colors.darken(skin, 0.25f), skin, v), (u, v, o) -> {
                float k = u * (rays - 1), f = k - (float) Math.floor(k);
                float a = a0 + step * k, l = len * (1f - 0.20f * (float) Math.sin(f * Math.PI)) * (1f - 0.16f * Math.abs(u - 0.4f) * 2);
                o.set(x + s * v * l * (float) Math.cos(a), y + v * l * (float) Math.sin(a), z + v * l * 0.35f + off);
            });
        }
        for (int i = 0; i < rays; i++) {
            float u = i / (float) (rays - 1), a = a0 + step * i, l = len * (1f - 0.16f * Math.abs(u - 0.4f) * 2) * 1.05f;
            m.mat(bone).tube(new float[][]{{x, y, z, 0.30f}, {x + s * l * 0.5f * (float) Math.cos(a), y + l * 0.5f * (float) Math.sin(a), z + l * 0.175f, 0.20f}, {x + s * l * (float) Math.cos(a), y + l * (float) Math.sin(a), z + l * 0.35f, 0.06f}}, 6, 8, ray);
        }
    }

    private static void wing(Mesh m, int s, int bone, int deep, int skin, Material web, Material hard) {
        float x0 = s * 1.8f, y0 = 2.6f, z0 = 3.4f;
        float[][] tips = {{11.6f, -8.6f}, {13.6f, -1.6f}, {10.6f, 4.2f}, {6.0f, 7.0f}, {1.6f, 6.2f}};
        float ex = 5.4f, ey = -5.4f; // the wrist, from which the fingers spread
        for (int side = -1; side <= 1; side += 2) {
            float off = side * 0.06f;
            m.mat(web).surface(32, 10, (u, v) -> Colors.lerp(deep, skin, 0.25f + 0.75f * v), (u, v, o) -> {
                float k = u * 4;
                int i = Math.min(3, (int) k);
                float f = k - i, sag = 1f - 0.17f * (float) Math.sin(f * Math.PI);
                float tx = tips[i][0] + (tips[i + 1][0] - tips[i][0]) * f, ty = tips[i][1] + (tips[i + 1][1] - tips[i][1]) * f;
                // The inner edge runs from the wrist back to the shoulder.
                float in = Math.max(0f, (k - 2.6f) / 1.4f), bx = ex * (1 - in), by = ey * (1 - in);
                float px = bx + (tx - bx) * v * sag, py = by + (ty - by) * v * sag;
                o.set(x0 + s * px, y0 + py, z0 + 0.9f * (float) Math.sin(Math.min(1f, px / 13f) * Math.PI) + off);
            });
        }
        m.mat(hard).tube(new float[][]{{x0, y0, z0, 0.72f}, {x0 + s * 2.8f, y0 - 3.8f, z0 + 0.5f, 0.60f}, {x0 + s * ex, y0 + ey, z0 + 0.85f, 0.55f}}, 12, 14, bone);
        for (int i = 0; i < 4; i++) {
            float[] t = tips[i];
            m.mat(hard).tube(new float[][]{{x0 + s * ex, y0 + ey, z0 + 0.85f, 0.42f}, {x0 + s * (ex + t[0]) / 2, y0 + (ey + t[1]) / 2, z0 + 0.95f, 0.30f}, {x0 + s * t[0] * 1.02f, y0 + t[1] * 1.02f, z0 + 0.25f, 0.06f}}, 10, 10, Colors.darken(bone, 0.12f));
        }
        m.mat(Figures.CERAMIC).tube(new float[][]{{x0 + s * ex, y0 + ey, z0 + 0.8f, 0.42f}, {x0 + s * (ex + 0.3f), y0 + ey - 1.2f, z0 + 0.5f, 0.24f}, {x0 + s * (ex + 0.9f), y0 + ey - 1.9f, z0 + 0.1f, 0.03f}}, 8, 10, 0xFFFFE9B8);
    }

    // ------------------------------------------------------------------ shark

    static Rig shark() {
        Rig r = new Rig();
        int blue = 0xFF5B8FC7, dark = 0xFF39649C, white = 0xFFF7FAFC, gum = 0xFFE96F7E, skin = 0xFFFFD9BF;
        Material hide = new Material(0f, 0.42f, 0f, 0.42f);
        Head h = new Head(-4.9f, 0.3f, 5.7f, 5.5f, 5.5f);
        Head face = new Head(-4.1f, -0.4f, 4.5f, 4.2f, 4.6f);
        r.on(Bone.HEAD, m -> {
            // The hood is a shark's head: a shell with an open mouth and a face inside.
            m.mat(hide).surface(60, 34, (u, v) -> Colors.lerp(0xFF74A6DA, blue, Math.min(1f, v * 1.6f)), (u, v, o) -> hood(h, u, v, 1f, o));
            m.mat(Material.SATIN).surface(60, 34, (u, v) -> gum, (u, v, o) -> hood(h, u, v, 0.93f, o));
            face.skin(m, Figures.SKIN, 34, skin, 0xFFFFC9AC);
            face.blush(m, 34, -2.6f, 0.85f, 0.5f, 0xFFFF7B8A);
            m.mat(Material.SATIN);
            face.smile(m, -2.3f, 9f, 0.6f, 0.15f, 0xFF7A2F35);
            Figures.ball(m.mat(Figures.SKIN), 0, -3.2f, -5.0f, 0.34f, 0.26f, 0.26f, 14, 0xFFFFC4A6);
            // Hair peeking out under the hood.
            m.mat(Figures.HAIR);
            for (int i = 0; i < 5; i++) {
                float x = -2.4f + i * 1.2f;
                m.tube(new float[][]{{x * 0.8f, -8.1f, -3.0f, 0.65f}, {x, -7.2f, -4.4f, 0.60f}, {x * 1.08f + 0.2f, -6.2f + (i % 2) * 0.35f, -4.75f, 0.05f}}, 9, 12, i % 2 == 0 ? 0xFF6B4130 : 0xFF7C4E39);
            }
            // Snout over the brow, with teeth along the lip.
            m.mat(hide);
            Figures.soft(m, 0, -8.95f, -2.9f, 4.35f, 2.15f, 4.9f, 2.1f, 40, 0xFF74A6DA, 0xFF6A9BD2);
            Figures.soft(m, 0, -8.05f, -3.0f, 3.95f, 1.35f, 4.55f, 2.1f, 36, white, white);
            for (int i = 0; i < 9; i++) {
                double a = Math.toRadians(-68 + i * 17);
                float x = 3.6f * (float) Math.sin(a), z = -3.0f - 4.05f * (float) Math.cos(a);
                tooth(m, x, -7.3f, z, (float) -a, 0.62f, 1.15f, 1);
            }
            // Lower jaw.
            for (int i = 0; i < 7; i++) {
                double a = Math.toRadians(-48 + i * 16);
                float x = 4.55f * (float) Math.sin(a), z = 0.1f - 5.15f * (float) Math.cos(a);
                tooth(m, x, -0.75f, z, (float) -a, 0.60f, 1.0f, -1);
            }
            for (int s : SIDES) {
                // The shark's own eyes and gills.
                Mesh e = m.transformed(q -> q.translate(s * 4.12f, -9.0f, -4.1f).rotateY(-s * 1.05f));
                e.mat(Figures.EYE).ellipsoid(0, 0, 0, 0.66f, 0.72f, 0.32f, 18, 0xFF10141F);
                e.mat(Figures.SHINE).ellipsoid(-0.2f, -0.26f, -0.26f, 0.2f, 0.18f, 0.1f, 10, 0xFFFFFFFF);
                m.mat(Material.SATIN);
                for (int i = 0; i < 3; i++) {
                    float yaw = s * (100 + i * 12);
                    h.line(m, new float[][]{{yaw, -5.6f, 0.05f}, {yaw + s * 3, -4.3f, 0.17f}, {yaw, -3.0f, 0.05f}}, -0.02f, 8, 0xFF2D5384);
                }
            }
            finPlate(m, new float[][]{{-2.4f, 0.4f}, {-0.6f, -3.2f}, {1.8f, -5.4f}, {2.6f, -5.1f}, {2.0f, -2.6f}, {2.6f, 0.6f}}, 0, -9.7f, 1.6f, 0.5f, hide, blue, dark);
        });
        r.joint(Bone.HEAD, 0, -4.3f, 0, Figures.eyeMotion(0.14f), m -> face.irisEyes(m, 24, -4.3f, 0.98f, 1.22f, 0xFF3FA2E8, 0xFF4A2C22));
        r.on(Bone.BODY, m -> {
            float[][] rows = {{-0.9f, 0, 0, 0.02f, 0.02f, 2f}, {-0.7f, 0, 0, 3.0f, 2.8f, 2f}, {1.2f, 0, 0, 4.0f, 3.4f, 2f}, {5f, 0, 0, 4.7f, 4.0f, 2f}, {9f, 0, 0, 5.0f, 4.3f, 2f}, {12f, 0, 0, 4.3f, 3.8f, 2f}, {13.4f, 0, 0, 2.4f, 2.2f, 2f}, {13.7f, 0, 0, 0.02f, 0.02f, 2f}};
            Shapes.body(m.mat(hide), rows, 6, 88, (u, v) -> {
                // A white front that ends in a soft wave down the sides.
                float side = Math.abs(((u + 0.25f) % 1f) - 0.0f);
                side = Math.min(side, 1f - side);
                float edge = 0.165f;
                return side < edge ? white : Colors.lerp(blue, 0xFF4B7DB6, v);
            });
            m.mat(Material.PLASTIC);
            for (int i = 0; i < 3; i++) {
                org.joml.Vector3f p = new org.joml.Vector3f();
                float y = 2.4f + i * 2.9f;
                Shapes.section(rows, 0.75f, (y + 0.9f) / 14.6f, p);
                m.ellipsoid(0, y, p.z, 0.55f, 0.55f, 0.26f, 18, dark);
            }
        });
        Rig.Node tail = r.joint(Bone.BODY, 0, 10.4f, 3.2f, Figures.tail(0, 14f, 0f), m -> m.mat(hide).tube(new float[][]{{0, 9.8f, 2.4f, 2.6f}, {0, 10.6f, 5.2f, 1.9f}, {0, 10.6f, 8.0f, 1.15f}}, 12, 26, 0xFF4F83BD));
        r.joint(tail, 0, 10.6f, 7.8f, Figures.tail(2, 15f, 0f), m -> {
            m.mat(hide).tube(new float[][]{{0, 10.6f, 7.6f, 1.2f}, {0, 10.4f, 9.8f, 0.75f}, {0, 10.2f, 11.2f, 0.4f}}, 8, 20, 0xFF4F83BD);
            finPlate(m, new float[][]{{-1.2f, 0.6f}, {1.2f, -2.4f}, {3.6f, -5.2f}, {4.4f, -4.9f}, {3.0f, -1.4f}, {2.6f, 0f}, {3.2f, 1.6f}, {4.0f, 3.6f}, {3.2f, 3.8f}, {0.8f, 1.6f}}, 0, 10.2f, 10.0f, 0.42f, hide, blue, dark);
        });
        for (int s : SIDES) {
            int d = s;
            r.on(s < 0 ? Bone.RIGHT_ARM : Bone.LEFT_ARM, m -> {
                m.mat(hide);
                Figures.arm(m, d, 26, blue, 0xFF4B7DB6, -1.8f, 1.5f, 0.4f, 2.05f, 4.4f, 1.95f, 7.9f, 2.0f);
                m.mat(new Material(0f, 0.2f, 0f, 0.4f)).lathe(d * 0.8f, 0, new float[][]{{1.6f, 7.5f}, {2.1f, 7.6f}, {2.15f, 8.1f}, {1.6f, 8.3f}}, 26, white);
                m.mat(Figures.SKIN);
                Figures.hand(m, d, 1.5f, skin);
                Mesh q = m.transformed(x -> x.translate(d * 2.0f, 3.0f, 0.4f).rotateY(-d * 1.2f).rotateX(0.2f));
                Figures.soft(q.mat(hide), 0, 1.4f, 1.4f, 0.32f, 1.5f, 2.3f, 1.7f, 20, blue, dark);
            });
            r.on(s < 0 ? Bone.RIGHT_LEG : Bone.LEFT_LEG, m -> {
                m.mat(hide);
                Figures.leg(m, 2.35f, 2.05f, 1.95f, 0xFF4F83BD, 0xFF4B7DB6);
                Figures.shoe(m, hide, white, dark, 2.25f, 3.6f);
            });
        }
        return r;
    }

    /** Hood shell: an ellipsoid opened in front, its rim pulled a little outwards. */
    private static void hood(Head h, float u, float v, float k, org.joml.Vector3f o) {
        // v runs from the back pole (0) to the rim of the opening (1); u goes around it.
        double open = Math.toRadians(180 - 52), b = v * open, a = u * Math.PI * 2;
        float s = (float) Math.sin(b), c = (float) Math.cos(b);
        float x = s * (float) Math.cos(a), y = s * (float) Math.sin(a);
        float flare = 1f + 0.05f * (float) Math.pow(v, 8);
        o.set(h.rx() * k * x * flare, h.cy() + h.ry() * k * y * flare, h.cz() + h.rz() * k * c);
    }

    private static void tooth(Mesh m, float x, float y, float z, float turn, float w, float len, int down) {
        Mesh q = m.transformed(t -> t.translate(x, y, z).rotateY(turn));
        q.mat(Figures.CERAMIC).surface(14, 8, (u, v) -> 0xFFFFFFFF, (u, v, o) -> {
            double a = u * Math.PI * 2;
            float r = (float) Math.pow(1 - v, 0.75);
            o.set(w * r * (float) Math.cos(a), down * len * v, 0.24f * r * (float) Math.sin(a));
        });
    }

    /** An upright fin in the YZ plane; outline points are {z, y}. */
    private static void finPlate(Mesh m, float[][] zy, float x, float y, float z, float half, Material mat, int top, int low) {
        float[][] p = Shapes.smooth(zy, 5);
        Mesh q = m.transformed(t -> t.translate(x, y, z).rotateY(-(float) Math.PI / 2));
        Shapes.plate(q.mat(mat), p, -half, half, half * 0.95f, 4, top, low);
    }

    // ------------------------------------------------------------------ snowman

    static Rig snowman() {
        Rig r = new Rig();
        Material snow = new Material(0f, 0.30f, 0f, 0.55f, Grain.SNOW, 1f);
        int white = 0xFFFFFFFF, shade = 0xFFD6E4F6, coal = 0xFF20222B, red = 0xFFD93A46;
        Head h = new Head(-4.4f, 0f, 5.0f, 4.8f, 4.9f);
        r.on(Bone.HEAD, m -> {
            h.skin(m, snow, 44, white, 0xFFEAF1FB);
            Mesh c = h.on(m, 0, -3.7f, 0f);
            c.mat(new Material(0f, 0.35f, 0f, 0.2f)).tube(new float[][]{{0, 0, 0.3f, 0.82f}, {0.05f, 0.05f, -1.6f, 0.62f}, {0.15f, 0.25f, -3.3f, 0.30f}, {0.2f, 0.4f, -4.2f, 0.05f}}, 18, 18, (u, v) -> (v * 9f) % 1f < 0.14f ? 0xFFD9650F : 0xFFFF8B2A);
            for (int i = 0; i < 6; i++) {
                float a = -25 + i * 10;
                float k = Math.abs(i - 2.5f) / 2.5f;
                h.on(m, a, -1.5f - 0.75f * k * k, 0.06f).mat(new Material(0f, 0.5f, 0f, 0.2f, Grain.STONE, 0.6f)).ellipsoid(0, 0, 0, 0.34f, 0.32f, 0.28f, 12, coal);
            }
            h.blush(m, 41, -2.5f, 0.95f, 0.6f, 0xFFFF93A8);
            // Top hat, tipped to one side.
            Mesh t = m.transformed(q -> q.translate(0.5f, -8.2f, 0.4f).rotateZ(0.13f).rotateX(0.08f));
            Material felt = new Material(0f, 0.30f, 0f, 0.45f, Grain.CLOTH, 0.35f);
            t.mat(felt).lathe(0, 0, new float[][]{{3.0f, 0.5f}, {5.2f, 0.15f}, {5.5f, -0.1f}, {5.2f, -0.35f}, {3.6f, -0.45f}, {3.35f, -1.0f}, {3.45f, -3.2f}, {3.85f, -5.3f}, {3.75f, -5.65f}, {3.2f, -5.75f}, {0.02f, -5.6f}}, 40, 0xFF2B2E3D);
            t.mat(Figures.SILK).lathe(0, 0, new float[][]{{3.45f, -0.45f}, {3.66f, -0.6f}, {3.62f, -1.9f}, {3.45f, -2.0f}}, 40, red);
            // Holly on the band.
            for (int s : SIDES) {
                Mesh l = t.transformed(q -> q.translate(1.9f, -1.3f, -3.2f).rotateY(-0.5f).rotateZ(s * 0.35f));
                l.mat(new Material(0f, 0.65f, 0f, 0.3f)).ellipsoid(s * 0.95f, 0, 0, 1.0f, 0.42f, 0.22f, 18, 0xFF2E9E57);
            }
            for (int i = 0; i < 3; i++) {
                t.mat(Figures.CERAMIC).sphere(1.75f + (i % 2) * 0.45f, -1.45f + i * 0.28f, -3.45f, 0.30f, 14, 0xFFFF4456);
            }
            t.mat(snow).ellipsoid(-1.6f, -5.55f, -0.6f, 2.3f, 0.55f, 2.2f, 22, white);
        });
        r.joint(Bone.HEAD, 0, -5.2f, 0, Figures.eyeMotion(0.10f), m -> h.eyes(m, 20, -5.2f, 0.88f, 1.12f, 0xFF15161E, 0xFF5D6F9E));
        r.on(Bone.BODY, m -> {
            Figures.ball(m.mat(snow), 0, 5.4f, 0, 5.5f, 5.3f, 5.3f, 44, white, 0xFFE4EDF9);
            for (int i = 0; i < 3; i++) {
                float y = 3.4f + i * 2.2f, k = (y - 5.4f) / 5.3f;
                m.mat(new Material(0f, 0.55f, 0f, 0.2f, Grain.STONE, 0.6f)).ellipsoid(0, y, -5.3f * (float) Math.sqrt(1 - k * k), 0.62f, 0.60f, 0.42f, 16, coal);
            }
            Figures.scarf(m, 0.0f, 4.2f, 0.95f, red, 0xFFFFF2E4);
        });
        Rig.Node end = r.joint(Bone.BODY, 2.4f, 1.0f, -4.2f, (m, p) -> {
            m.rotateX((float) Math.toRadians(-10f + p.dragBack * 26f - p.dragUp * 40f));
            m.rotateZ((float) Math.toRadians(-10f - p.dragSide * 20f + 3f * p.wave(0.3f, 0)));
        }, m -> {
            m.mat(Figures.CLOTH);
            Figures.strip(m, 2.4f, -4.95f, 0.8f, 4.6f, 1.0f, 1.25f, 0.36f, red, 0xFFC22F3C);
        });
        r.joint(end, 2.4f, 4.6f, -4.95f, Figures.hang(1, 0f, 0.8f, 1f), m -> {
            m.mat(Figures.CLOTH);
            Figures.strip(m, 2.4f, -4.95f, 4.4f, 5.6f, 1.25f, 1.28f, 0.36f, 0xFFFFF2E4, 0xFFFFF2E4);
            Figures.strip(m, 2.4f, -4.95f, 5.6f, 7.4f, 1.28f, 1.35f, 0.36f, red, 0xFFC22F3C);
            for (int i = 0; i < 5; i++) {
                m.capsule(1.3f + i * 0.55f, 7.3f, -4.95f, 1.25f + i * 0.57f, 8.4f, -4.95f, 0.18f, 8, 0xFFFFF2E4);
            }
        });
        // The big ball bounces along while walking.
        r.joint(Bone.ROOT, 0, 24f, 0, (m, p) -> {
            float hop = Math.abs((float) Math.sin(p.walk * 0.6662f)) * p.stride;
            m.translate(0, -1.3f * hop, 0);
            m.rotateZ((float) Math.toRadians(4f * p.stride * (float) Math.sin(p.walk * 0.6662f)));
            m.scale(1 - 0.03f * hop, 1 + 0.05f * hop, 1 - 0.03f * hop);
        }, m -> {
            float[][] rows = {{9.0f, 0, 0, 0.02f, 0.02f, 2f}, {9.3f, 0, 0, 2.7f, 2.6f, 2f}, {11f, 0, 0, 5.2f, 5.1f, 2f}, {14f, 0, 0, 6.9f, 6.8f, 2f}, {17.5f, 0, 0, 7.5f, 7.4f, 2f}, {21f, 0, 0, 6.7f, 6.6f, 2f}, {23.4f, 0, 0, 4.9f, 4.8f, 2f}, {24f, 0, 0, 0.02f, 0.02f, 2f}};
            Shapes.body(m.mat(snow), rows, 5, 48, Figures.fade(white, shade));
            Figures.soft(m, 1.2f, 23.6f, 1.6f, 6.4f, 0.65f, 5.6f, 2f, 28, white, shade);
            Figures.soft(m, -1.6f, 23.6f, -1.0f, 6.0f, 0.6f, 5.8f, 2f, 28, white, shade);
        });
        for (int s : SIDES) {
            int d = s;
            r.on(s < 0 ? Bone.RIGHT_ARM : Bone.LEFT_ARM, m -> {
                Material bark = new Material(0f, 0.25f, 0f, 0.15f, Grain.WOOD, 0.6f);
                m.mat(bark).tube(new float[][]{{-d * 1.2f, 0.2f, 0, 0.62f}, {d * 0.5f, 2.6f, 0.1f, 0.52f}, {d * 0.6f, 5.6f, -0.1f, 0.46f}, {d * 0.8f, 8.4f, 0, 0.42f}}, 14, 12, 0xFF6E4A34);
                m.tube(new float[][]{{d * 0.55f, 4.2f, 0, 0.30f}, {d * 1.7f, 5.4f, 0.4f, 0.22f}, {d * 2.3f, 5.2f, 0.7f, 0.05f}}, 8, 9, 0xFF6E4A34);
                // Knitted mittens.
                m.mat(Figures.CLOTH).lathe(d * 0.8f, 0, new float[][]{{0.9f, 7.0f}, {1.45f, 7.1f}, {1.5f, 7.9f}, {1.1f, 8.1f}}, 24, 0xFFFFF2E4);
                Figures.hand(m, d, 1.65f, red);
            });
        }
        return r;
    }

}
