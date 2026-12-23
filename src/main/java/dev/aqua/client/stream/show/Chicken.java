package dev.aqua.client.stream.show;

import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;

/** The casserole's cook, or its main ingredient; nobody is quite sure. Stands on the origin, about 2 units tall, facing +z. */
final class Chicken {
    private static final int BODY = 0xFFFFFBF3, SHADE = 0xFFF1E6D6, RED = 0xFFE8433F, BEAK = 0xFFFFA62B, LEG = 0xFFF79421;

    /** Where it looks (-1..1), eyelids (0 open, 1 shut), beak (0..1), wings (0 folded, 1 straight up). */
    float lookX, lookY, blink, beak, wings, squash = 1f;
    boolean hat, goggles, dizzy;
    float hatSquash;
    float time;

    void draw(Stage s) {
        s.push().scale(1 / (float) Math.sqrt(squash), squash, 1 / (float) Math.sqrt(squash));
        Mesh m = s.solid();
        for (int k = -1; k <= 1; k += 2) {
            m.mat(Material.PLASTIC).capsule(k * 0.22f, 0.06f, 0.05f, k * 0.2f, 0.45f, 0, 0.045f, 10, LEG);
            for (int j = -1; j <= 1; j++) {
                m.mat(Material.PLASTIC).capsule(k * 0.22f, 0.05f, 0.05f, k * 0.22f + j * 0.13f, 0.035f, 0.27f - Math.abs(j) * 0.04f, 0.038f, 8, LEG);
            }
            m.mat(Material.PLASTIC).capsule(k * 0.22f, 0.05f, 0.05f, k * 0.22f, 0.035f, -0.12f, 0.035f, 8, LEG);
        }
        // A pear of feathers.
        m.mat(Material.CLOTH).lathe(0, 0, new float[][]{{0.02f, 0.3f}, {0.34f, 0.36f}, {0.58f, 0.58f}, {0.64f, 0.82f}, {0.56f, 1.08f}, {0.42f, 1.28f}, {0.36f, 1.45f}, {0.37f, 1.62f},
                {0.33f, 1.8f}, {0.2f, 1.93f}, {0.02f, 1.97f}}, 30, BODY);
        m.mat(Material.CLOTH).ellipsoid(0, 0.78f, 0.2f, 0.5f, 0.42f, 0.48f, 22, BODY);
        for (int i = 0; i < 5; i++) {
            float a = (i - 2) * 0.36f;
            m.mat(Material.CLOTH).ellipsoid(Scene.sin(a) * 0.24f, 0.98f + Scene.cos(a) * 0.1f - 0.12f * (i % 2), 0.55f - Math.abs(a) * 0.12f, 0.14f, 0.12f, 0.1f, 10, i % 2 == 0 ? SHADE : BODY);
        }
        for (int i = -1; i <= 1; i++) {
            int j = i;
            m.mat(Material.CLOTH).transformed(x -> x.translate(0, 0.85f, -0.5f).rotateZ(j * 0.55f).rotateX(-0.6f)).ellipsoid(0, 0.32f, 0, 0.13f, 0.38f, 0.07f, 12, i == 0 ? BODY : SHADE);
        }
        // Wings turn at the shoulder.
        for (int k = -1; k <= 1; k += 2) {
            float a = k * (0.28f + wings * 2.45f);
            int side = k;
            for (int f = 0; f < 3; f++) {
                float ff = f;
                m.mat(Material.CLOTH).transformed(x -> x.translate(side * 0.5f, 1.12f, 0.02f).rotateZ(a - side * ff * 0.2f)).ellipsoid(0, -0.36f + f * 0.03f, -f * 0.05f,
                        0.17f - f * 0.02f, 0.42f - f * 0.05f, 0.09f, 14, f == 1 ? SHADE : BODY);
            }
        }
        head(s, m);
        s.pop();
    }

    /** Head and neck only, for looking out of a pot. */
    void head(Stage s) {
        Mesh m = s.solid();
        m.mat(Material.CLOTH).lathe(0, 0, new float[][]{{0.42f, 1.28f}, {0.36f, 1.45f}, {0.37f, 1.62f}, {0.33f, 1.8f}, {0.2f, 1.93f}, {0.02f, 1.97f}}, 30, BODY);
        head(s, m);
    }

    private void head(Stage s, Mesh m) {
        for (int k = -1; k <= 1; k += 2) {
            float ex = k * 0.155f, ey = 1.68f, ez = 0.27f;
            m.mat(Material.PLASTIC).sphere(ex, ey, ez, 0.145f, 18, 0xFFFFFFFF);
            if (dizzy) {
                float a = time * 7 * k;
                m.mat(Material.PLASTIC).sphere(ex + Scene.cos(a) * 0.045f, ey + Scene.sin(a) * 0.045f, ez + 0.115f, 0.045f, 10, Scene.INK);
            } else {
                m.mat(Material.LACQUER).sphere(ex + lookX * 0.055f, ey + lookY * 0.05f, ez + 0.088f, 0.072f, 14, Scene.INK);
                m.mat(Material.GLOW).sphere(ex + lookX * 0.055f - 0.022f, ey + lookY * 0.05f + 0.03f, ez + 0.15f, 0.016f, 6, 0xFFFFFFFF);
            }
            if (blink > 0.02f) {
                float b = blink;
                m.mat(Material.CLOTH).transformed(x -> x.translate(ex, ey, ez).rotateX(-1.5f + 1.45f * b)).ellipsoid(0, 0.03f, 0, 0.152f, 0.14f, 0.152f, 14, SHADE);
            }
            m.mat(Material.SKIN).ellipsoid(k * 0.27f, 1.53f, 0.245f, 0.06f, 0.045f, 0.04f, 10, 0xFFFFB3A8);
        }
        m.mat(Material.PLASTIC).transformed(x -> x.translate(0, 1.565f, 0.34f).rotateX(-beak * 0.35f)).ellipsoid(0, 0.02f, 0.13f, 0.1f, 0.06f, 0.2f, 14, BEAK);
        m.mat(Material.PLASTIC).transformed(x -> x.translate(0, 1.54f, 0.33f).rotateX(beak * 0.75f)).ellipsoid(0, -0.02f, 0.1f, 0.08f, 0.035f, 0.16f, 12, 0xFFF08C1E);
        for (int k = -1; k <= 1; k += 2) {
            m.mat(Material.SKIN).ellipsoid(k * 0.045f, 1.4f, 0.4f, 0.05f, 0.095f, 0.045f, 10, RED);
        }
        if (goggles) {
            m.mat(Material.RUBBER).torusZ(-0.155f, 1.68f, 0.36f, 0.165f, 0.034f, 24, 8, 0xFF27B7D9);
            m.mat(Material.RUBBER).torusZ(0.155f, 1.68f, 0.36f, 0.165f, 0.034f, 24, 8, 0xFF27B7D9);
            m.mat(Material.RUBBER).tube(new float[][]{{0.35f, 1.5f, 0.3f, 0.04f}, {0.44f, 1.75f, 0.24f, 0.045f}, {0.44f, 2.15f, 0.2f, 0.045f}, {0.42f, 2.35f, 0.2f, 0.05f}}, 14, 10, 0xFFFF7043);
        }
        if (hat) {
            float h = 1 - 0.6f * hatSquash;
            m.mat(Material.CLOTH).lathe(0, 0, new float[][]{{0.3f, 1.84f}, {0.31f, 1.84f}, {0.3f, 1.84f + 0.24f * h}, {0.26f, 1.84f + 0.26f * h}, {0.02f, 1.84f + 0.27f * h}}, 24, 0xFFFFFFFF);
            for (int i = 0; i < 6; i++) {
                float a = i * Scene.PI / 3;
                m.mat(Material.CLOTH).ellipsoid(Scene.cos(a) * 0.23f, 1.84f + 0.4f * h, Scene.sin(a) * 0.23f, 0.2f, 0.19f * h, 0.2f, 14, i % 2 == 0 ? 0xFFFFFFFF : 0xFFF2F5F8);
            }
            m.mat(Material.CLOTH).ellipsoid(0, 1.84f + 0.5f * h, 0, 0.28f, 0.2f * h, 0.28f, 16, 0xFFFFFFFF);
        } else {
            m.mat(Material.SKIN).ellipsoid(0, 1.99f, 0.14f, 0.055f, 0.11f, 0.1f, 12, RED);
            m.mat(Material.SKIN).ellipsoid(0, 2.05f, 0f, 0.06f, 0.15f, 0.11f, 12, RED);
            m.mat(Material.SKIN).ellipsoid(0, 1.99f, -0.14f, 0.055f, 0.12f, 0.1f, 12, RED);
        }
    }
}
