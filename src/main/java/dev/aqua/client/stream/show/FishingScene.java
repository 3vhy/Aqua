package dev.aqua.client.stream.show;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.giveaway.Entry;

import java.util.ArrayList;
import java.util.List;

/** A little pond full of named fish. The first catch is an old boot; the second one is the winner. */
final class FishingScene extends Scene {
    private static final int MOST = 14;
    private static final float WATER = 1.2f, RX = 3.3f, RZ = 2.0f;
    private static final float CAST1 = 0.9f, BITE1 = 3.0f, PULL1 = 3.5f, CAST2 = 5.3f, NIBBLE = 7.2f, BITE2 = 8.7f, PULL2 = 9.3f, SHOWN = 10.3f;

    private final List<Entry> people;
    private final int me;
    private final List<float[]> drops = new ArrayList<>();
    private final List<float[]> rings = new ArrayList<>();

    private static final BakedMesh POND = BakedMesh.of(m -> {
        // Wooden tub cut like a slice of lake: bank, sand and the deep.
        m.mat(Material.CLOTH).surface(6, 64, (u, v) -> u < 0.35f ? 0xFFE9CFA0 : 0xFF86D672, (u, v, o) -> {
            float a = -v * 2 * PI, k = 0.93f + u * 0.32f, h = WATER - 0.12f + 0.34f * smooth(u * 1.6f) - 0.10f * u * u;
            o.set(cos(a) * RX * k, h, sin(a) * RZ * (k + 0.06f * u));
        });
        m.mat(Material.MATTE).surface(5, 64, (u, v) -> Colors.lerp(0xFF7CC868, 0xFFC08D5C, clamp(u * 4)), (u, v, o) -> {
            float a = -v * 2 * PI, k = 1.25f - 0.16f * u * u;
            o.set(cos(a) * RX * k, mix(WATER + 0.12f, 0.0f, u), sin(a) * RZ * (k + 0.06f));
        });
        m.mat(Material.SATIN).surface(8, 48, (u, v) -> Colors.lerp(0xFF2C86B8, 0xFFD9C08F, u * u), (u, v, o) -> {
            float a = -v * 2 * PI, k = u * 0.96f;
            o.set(cos(a) * RX * k, WATER - 0.95f + 0.85f * u * u * u, sin(a) * RZ * k);
        });
        for (int i = 0; i < 9; i++) {
            float a = 2.2f + i * 0.21f, x = cos(a) * RX * 1.04f, z = -Math.abs(sin(a)) * RZ * 1.0f, h = 0.7f + 0.35f * ((i * 5) % 4) / 4f;
            m.mat(Material.SATIN).capsule(x, WATER - 0.1f, z, x + 0.06f, WATER + h, z, 0.022f, 6, 0xFF6BB255);
            m.mat(Material.CLOTH).capsule(x + 0.065f, WATER + h, z, x + 0.08f, WATER + h + 0.2f, z, 0.05f, 8, 0xFFA06A3C);
        }
        for (int i = 0; i < 6; i++) {
            float a = 0.5f + i * 1.02f;
            m.mat(Material.SATIN).ellipsoid(cos(a) * RX * 1.1f, WATER + 0.12f, sin(a) * RZ * 1.12f, 0.2f + 0.05f * (i % 3), 0.12f, 0.16f, 12, i % 2 == 0 ? 0xFFC9D2DA : 0xFFB5C1CB);
        }
        // Jetty on the right.
        for (int i = 0; i < 6; i++) {
            m.mat(Material.SATIN).roundedBox(2.05f + i * 0.33f, WATER + 0.42f, -0.55f, 2.33f + i * 0.33f, WATER + 0.52f, 0.55f, 0.02f, 2, i % 2 == 0 ? 0xFFDDA768 : 0xFFD29A5A);
        }
        for (int k = -1; k <= 1; k += 2) {
            m.mat(Material.SATIN).capsule(2.15f, WATER - 0.8f, k * 0.45f, 2.15f, WATER + 0.62f, k * 0.45f, 0.075f, 10, 0xFFB57F45);
            m.mat(Material.SATIN).capsule(3.7f, 0.5f, k * 0.45f, 3.7f, WATER + 0.62f, k * 0.45f, 0.075f, 10, 0xFFB57F45);
        }
    });

    FishingScene(Cast cast, long seed) {
        super(cast, seed);
        people = cast.sample(MOST, rnd);
        int w = 0;
        for (int i = 0; i < people.size(); i++) {
            if (people.get(i).key().equals(cast.winner.key())) {
                w = i;
            }
        }
        me = w;
    }

    @Override
    public float revealAt() {
        return SHOWN;
    }

    @Override
    public float halfWidth() {
        return 4.5f;
    }

    @Override
    public float height() {
        return 5.8f;
    }

    @Override
    protected float pictureAt() {
        return 6.4f;
    }

    @Override
    public String caption() {
        return sampleCaption(MOST, "These are " + MOST + " of the fish.");
    }

    @Override
    protected void camera(StageView.Camera c, float aspect) {
        frame(c, aspect, 0, 2.5f, halfWidth(), 2.7f, 1.9f);
        float in = smooth(phase(NIBBLE, BITE2)) * (1 - smooth(phase(PULL2, PULL2 + 0.5f)));
        c.eye.lerp(new org.joml.Vector3f(-0.4f, 3.2f, c.eye.z * 0.62f), in);
        c.look.lerp(new org.joml.Vector3f(-0.4f, 1.2f, 0.3f), in);
        c.eye.x += 0.7f * sin(t * 0.3f);
    }

    private static final float FX = -0.4f, FZ = 0.35f;

    private void splash(int n, float power) {
        for (int i = 0; i < n; i++) {
            float a = rnd.nextFloat() * 2 * PI, v = power * (0.3f + rnd.nextFloat() * 0.7f);
            drops.add(new float[]{FX, WATER, FZ, cos(a) * v * 0.4f, v * 1.4f, sin(a) * v * 0.4f, 0.03f + rnd.nextFloat() * 0.045f});
        }
        rings.add(new float[]{0, 1});
        rings.add(new float[]{-0.2f, 1});
    }

    @Override
    protected void update(float dt) {
        for (float at : new float[]{CAST1, CAST2}) {
            if (passed(at)) {
                sound(Synth.Sfx.WHOOSH, 1.3f, 0.6f);
            }
            if (passed(at + 0.75f)) {
                splash(8, 1.8f);
                sound(Synth.Sfx.BUBBLE, 0.8f, 0.9f);
            }
        }
        if (passed(BITE1) || passed(BITE2)) {
            splash(12, 1.8f);
            sound(Synth.Sfx.SPLASH, 1.3f, 0.5f);
        }
        for (int i = 0; i < 3; i++) {
            if (passed(NIBBLE + i * 0.45f)) {
                rings.add(new float[]{0, 0.6f});
                sound(Synth.Sfx.BUBBLE, 1.2f + i * 0.12f, 0.6f);
            }
        }
        if (passed(PULL1) || passed(PULL2)) {
            splash(t < 6 ? 26 : 60, t < 6 ? 3 : 4.4f);
            sound(Synth.Sfx.SPLASH, 0.9f, 1f);
            sound(Synth.Sfx.REEL, 1.2f, 0.6f);
        }
        if (passed(PULL1 + 0.75f)) {
            sound(Synth.Sfx.BOING, 0.8f, 0.7f);
        }
        if (passed(PULL2 + 0.1f)) {
            sound(Synth.Sfx.ROLL, 1.8f, 0.5f);
        }
        for (float[] d : drops) {
            d[4] -= 8 * dt;
            d[0] += d[3] * dt;
            d[1] += d[4] * dt;
            d[2] += d[5] * dt;
        }
        drops.removeIf(d -> d[4] < 0 && d[1] < WATER);
        for (float[] r : rings) {
            r[0] += dt;
        }
        rings.removeIf(r -> r[0] > 1.6f);
    }

    @Override
    protected void draw(Stage s) {
        s.shadow(0, 0.012f, 0.1f, 4.4f, 2.8f, 0.34f);
        POND.draw(s.solid());
        // Lily pads and a duck who watches.
        for (int i = 0; i < 4; i++) {
            float x = -2.3f + i * 0.5f, z = -1.05f - 0.25f * (i % 2), y = WATER + 0.015f + 0.012f * sin(t * 2 + i);
            s.solid().mat(Material.SATIN).cylinder(x, y, y + 0.02f, z, 0.2f - 0.03f * (i % 2), 18, 0xFF4FBF6B);
            if (i == 1) {
                s.solid().mat(Material.SATIN).ellipsoid(x, y + 0.08f, z, 0.1f, 0.07f, 0.1f, 10, 0xFFFFB3CB);
            }
        }
        duck(s);
        for (int i = 0; i < people.size(); i++) {
            if (i != me || t < PULL2) {
                swimmer(s, i);
            }
        }
        float tipX = 1.2f, tipY = 3.7f, tipZ = 0.3f;
        float bend = t > BITE1 && t < PULL1 ? 0.5f : t > BITE2 && t < PULL2 ? 0.9f + 0.1f * sin(t * 40) : 0;
        float lift = Math.max(peak(PULL1, 0.4f), smooth(phase(PULL2, PULL2 + 0.35f)));
        float back = Math.max(swing(CAST1), swing(CAST2));
        rod(s, bend, lift, back);
        tipY += lift * 0.75f - bend * 0.7f;
        tipX += back * 1.1f - bend * 0.25f;

        // The float: flying out, resting, dipping, or lifted with a catch.
        float hx, hy, hz = FZ;
        float fly1 = phase(CAST1 + 0.12f, CAST1 + 0.75f), fly2 = phase(CAST2 + 0.12f, CAST2 + 0.75f);
        boolean first = t < CAST2;
        float fly = first ? fly1 : fly2;
        float up1 = smooth(phase(PULL1, PULL1 + 0.55f)), up2 = smooth(phase(PULL2, PULL2 + 0.6f));
        if (first && t >= PULL1) {
            hx = mix(FX, tipX - 0.1f, up1);
            hy = mix(WATER, tipY - 0.9f, up1) + 0.5f * sin(up1 * PI);
        } else if (t >= PULL2) {
            hx = mix(FX, 0, up2);
            hy = mix(WATER, 3.6f, back(up2)) + 0.08f * sin(t * 2.4f) * up2;
            hz = mix(FZ, 1.3f, up2);
        } else {
            hx = mix(tipX, FX, fly);
            hy = mix(tipY - 0.35f, WATER + 0.04f, fly) + 1.2f * sin(fly * PI);
            if (fly >= 1) {
                hy += 0.025f * sin(t * 3);
                for (int i = 0; i < 3; i++) {
                    hy -= 0.13f * peak(NIBBLE + i * 0.45f, 0.25f);
                }
                if (t > BITE1 && first || t > BITE2) {
                    hy -= 0.28f;
                }
            }
        }
        line(s, tipX, tipY, tipZ, hx, hy + 0.12f, hz, fly < 1 ? 0.1f : bend > 0 || t >= PULL2 ? 0 : 0.45f);
        s.push().move(hx, hy, hz);
        Mesh m = s.solid();
        m.mat(Material.LACQUER).lathe(0, 0, new float[][]{{0.02f, 0.2f}, {0.03f, 0.13f}, {0.085f, 0.06f}, {0.095f, 0f}}, 18, 0xFFFF5A4E);
        m.mat(Material.LACQUER).lathe(0, 0, new float[][]{{0.095f, 0f}, {0.07f, -0.07f}, {0.02f, -0.11f}}, 18, 0xFFFFFFFF);
        s.pop();
        if (first && t >= PULL1) {
            boot(s, hx, hy - 0.62f, hz, up1);
            float say = phase(PULL1 + 0.8f, PULL1 + 0.95f) * (1 - phase(CAST2 - 0.35f, CAST2 - 0.2f));
            if (say > 0) {
                s.push().move(hx - 1.5f, hy + 0.1f, 1).scale(Scene.back(say));
                s.label("Not that one.", 0.16f, INK, 0xFFFFFFFF);
                s.pop();
            }
        }
        if (t >= PULL2) {
            catchOfTheDay(s, hx, hy, hz, up2);
        }
        for (float[] d : drops) {
            s.solid().mat(Material.GEM).sphere(d[0], d[1], d[2], d[6], 8, 0xFF9ADCF7);
        }
        // Water last: it is clear.
        Mesh w = s.clear();
        w.mat(Material.GEM).surface(16, 40, (u, v) -> Colors.withAlpha(0xFF58BFEF, 0.42f + 0.16f * u), (u, v, o) -> {
            float a = -v * 2 * PI, x = cos(a) * RX * 0.985f * u, z = sin(a) * RZ * 0.985f * u;
            o.set(x, WATER + 0.016f * (sin(x * 4 + t * 2) + sin(z * 5 - t * 1.7f) + sin((x + z) * 3 + t * 2.6f)), z);
        });
        for (float[] r : rings) {
            if (r[0] <= 0) {
                continue;
            }
            float x = r[0] / 1.6f, q = 0.12f + x * 0.95f * r[1];
            Mesh g = s.clear();
            int c = Colors.withAlpha(0xFFFFFFFF, 0.55f * (1 - x));
            g.mat(Material.SATIN).transformed(k -> k.translate(FX, WATER + 0.045f, FZ).scale(1, 1, 0.75f)).ring(0, 0, 0, q, q + 0.035f, 36, c);
        }
    }

    private float peak(float at, float len) {
        float x = (t - at) / len;
        return x <= 0 || x >= 1 ? 0 : sin(x * PI);
    }

    /** The rod goes back, then whips forward. */
    private float swing(float at) {
        float x = t - at + 0.45f;
        return x < 0 || x > 0.7f ? 0 : x < 0.42f ? smooth(x / 0.42f) : 1 - smooth((x - 0.42f) / 0.2f);
    }

    private void rod(Stage s, float bend, float lift, float back) {
        float bx = 3.1f, by = WATER + 0.55f, bz = 0.25f, tx = 1.2f + back * 1.1f - bend * 0.25f, ty = 3.7f + lift * 0.75f - bend * 0.7f, tz = 0.3f;
        Mesh m = s.solid();
        m.mat(Material.LACQUER).tube(new float[][]{{bx + 0.35f, by - 0.25f, bz, 0.055f}, {bx, by + 0.15f, bz, 0.05f}, {mix(bx, tx, 0.45f) + 0.12f + bend * 0.18f, mix(by, ty, 0.6f) + 0.12f + bend * 0.32f, bz, 0.034f},
                {tx, ty, tz, 0.014f}}, 34, 10, 0xFFC97B3B);
        m.mat(Material.CLOTH).capsule(bx + 0.33f, by - 0.22f, bz, bx + 0.06f, by + 0.09f, bz, 0.075f, 12, 0xFFF1D9B0);
        m.mat(Material.CHROME).transformed(x -> x.translate(bx - 0.03f, by + 0.12f, bz + 0.12f)).cylinderZ(0, 0, -0.06f, 0.08f, 0.14f, 22, SILVER);
        float a = (t > PULL1 && t < PULL1 + 0.6f || t > PULL2 && t < PULL2 + 0.7f || t > BITE2) ? t * 14 : 0;
        m.mat(Material.CHROME).capsule(bx - 0.03f, by + 0.12f, bz + 0.22f, bx - 0.03f + cos(a) * 0.15f, by + 0.12f + sin(a) * 0.15f, bz + 0.22f, 0.02f, 8, SILVER);
        // A rod rest, since nobody is holding it.
        m.mat(Material.SATIN).capsule(bx + 0.02f, WATER + 0.5f, bz, bx + 0.02f, by + 0.06f, bz, 0.05f, 10, 0xFFB57F45);
    }

    private static void line(Stage s, float x0, float y0, float z0, float x1, float y1, float z1, float sag) {
        s.solid().mat(Material.SATIN).tube(new float[][]{{x0, y0, z0, 0.009f}, {mix(x0, x1, 0.35f), mix(y0, y1, 0.35f) - sag, mix(z0, z1, 0.35f), 0.009f},
                {mix(x0, x1, 0.7f), mix(y0, y1, 0.7f) - sag * 0.8f, mix(z0, z1, 0.7f), 0.009f}, {x1, y1, z1, 0.009f}}, 18, 5, 0xFFF4F8FB);
    }

    private void swimmer(Stage s, int i) {
        float a = t * (0.32f + 0.05f * (i % 4)) * (i % 2 == 0 ? 1 : -1) + i * 2.4f, q = 0.42f + 0.42f * ((i * 5) % 7) / 7f;
        float x = cos(a) * RX * q, z = sin(a) * RZ * q, y = WATER - 0.2f - 0.12f * (i % 3);
        float dir = i % 2 == 0 ? 1 : -1, dx = -sin(a) * RX * dir, dz = cos(a) * RZ * dir;
        if (i == me && t > CAST2 + 0.8f) {
            // Finds the bait.
            float k = smooth(phase(CAST2 + 0.8f, NIBBLE));
            dx = mix(dx, FX - x, k);
            dz = mix(dz, FZ - z + 0.001f, k);
            x = mix(x, FX - 0.42f, k);
            z = mix(z, FZ, k);
            y = mix(y, WATER - 0.16f, k);
        }
        Entry e = people.get(i);
        s.push().move(x, y, z);
        s.push().rotY((float) Math.atan2(-dz, dx)).scale(0.62f);
        fish(s, e.color(), t * 9 + i);
        s.pop();
        s.move(0, 0.42f + 0.1f * (i % 3), 0);
        s.label(Stage.fit(e.name(), 0.105f, Weight.SEMIBOLD, 1.5f), 0.105f, INK, 0xE8FFFFFF);
        s.pop();
    }

    /** A fish one unit long, nose towards +x. */
    static void fish(Stage s, int c, float beat) {
        Mesh m = s.solid();
        int belly = Colors.brighten(c, 0.5f), fin = Colors.darken(c, 0.12f);
        m.mat(Material.PLASTIC).ellipsoid(0, 0, 0, 0.42f, 0.24f, 0.15f, 24, (u, v) -> v < 0.4f ? belly : c);
        float w = sin(beat) * 0.5f;
        s.push().move(-0.38f, 0, 0).rotY(w);
        m = s.solid();
        m.mat(Material.PLASTIC).extrudeBevel(new float[][]{{0.05f, 0}, {-0.26f, 0.24f}, {-0.2f, 0}, {-0.26f, -0.24f}}, -0.022f, 0.022f, 0.012f, fin, fin, fin);
        s.pop();
        m = s.solid();
        m.mat(Material.PLASTIC).extrudeBevel(new float[][]{{0.16f, 0.2f}, {0f, 0.38f}, {-0.2f, 0.32f}, {-0.18f, 0.17f}}, -0.018f, 0.018f, 0.01f, fin, fin, fin);
        for (int k = -1; k <= 1; k += 2) {
            m.mat(Material.PLASTIC).ellipsoid(0.23f, 0.07f, k * 0.115f, 0.07f, 0.07f, 0.045f, 12, 0xFFFFFFFF);
            m.mat(Material.LACQUER).ellipsoid(0.25f, 0.07f, k * 0.148f, 0.035f, 0.035f, 0.02f, 10, INK);
            int side = k;
            m.mat(Material.PLASTIC).transformed(x -> x.translate(0.02f, -0.06f, side * 0.14f).rotateX(side * 0.6f).rotateZ(-0.5f + 0.2f * w)).ellipsoid(-0.08f, 0, 0, 0.12f, 0.06f, 0.015f, 10, fin);
        }
        m.mat(Material.PLASTIC).ellipsoid(0.41f, -0.02f, 0, 0.04f, 0.045f, 0.06f, 10, Colors.lerp(c, 0xFFFF9A8A, 0.6f));
    }

    private void boot(Stage s, float x, float y, float z, float k) {
        s.push().move(x, y, z).rotZ(0.25f * sin(t * 4) * k).rotY(-0.5f);
        Mesh m = s.solid();
        int leather = 0xFF9A6A43;
        m.mat(Material.RUBBER).loft(new float[][][]{ringOf(0.02f, 0.55f, 0.19f, 0.2f), ringOf(0.02f, 0.3f, 0.18f, 0.19f), ringOf(0.0f, 0.08f, 0.2f, 0.2f), ringOf(-0.08f, -0.08f, 0.3f, 0.2f), ringOf(-0.12f, -0.2f, 0.36f, 0.2f)}, leather);
        m.mat(Material.RUBBER).ellipsoid(-0.34f, -0.13f, 0, 0.22f, 0.15f, 0.19f, 14, leather);
        m.mat(Material.RUBBER).roundedBox(-0.56f, -0.28f, -0.2f, 0.26f, -0.19f, 0.2f, 0.04f, 3, 0xFF5D4632);
        for (int i = 0; i < 3; i++) {
            m.mat(Material.SATIN).capsule(-0.17f - i * 0.02f, 0.38f - i * 0.15f, -0.08f, -0.17f - i * 0.02f, 0.40f - i * 0.15f, 0.08f, 0.018f, 6, 0xFFF3E3C2);
        }
        // Weed, of course.
        m.mat(Material.SATIN).tube(new float[][]{{0.1f, 0.5f, 0.18f, 0.03f}, {0.2f, 0.3f, 0.24f, 0.035f}, {0.14f, 0.05f, 0.27f, 0.03f}, {0.22f, -0.25f, 0.24f, 0.015f}}, 16, 6, 0xFF58B05A);
        s.pop();
        if ((int) (t * 12) % 3 == 0 && t < PULL1 + 1.4f) {
            s.solid().mat(Material.GEM).sphere(x + 0.1f, y - 0.4f - (t * 2 % 0.6f), z, 0.03f, 6, 0xFF9ADCF7);
        }
    }

    private static float[][] ringOf(float cx, float y, float rx, float rz) {
        float[][] o = new float[18][];
        for (int i = 0; i < 18; i++) {
            float a = -i * 2 * PI / 18;
            o[i] = new float[]{cx + cos(a) * rx, y, sin(a) * rz};
        }
        return o;
    }

    private void catchOfTheDay(Stage s, float x, float y, float z, float k) {
        float shown = smooth(phase(SHOWN - 0.4f, SHOWN));
        s.spark(x, y - 0.5f, z - 0.6f, 2.4f * shown, Colors.withAlpha(0xFFFFE08A, 0.45f * shown));
        s.push().move(x, y - 0.62f, z).rotZ(mix(1.3f, 0.12f * sin(t * 3), shown)).rotY(-0.35f * (1 - shown) + 0.25f * sin(t * 1.4f)).scale(mix(0.62f, 2.3f, back(k)));
        fish(s, cast.winner.color(), t * (t < SHOWN ? 26 : 12));
        s.push().move(0, 0.27f, 0).scale(0.55f);
        for (int i = 0; i < 5; i++) {
            float a = i * 2 * PI / 5;
            s.solid().mat(Material.GOLD).cone(cos(a) * 0.17f, 0.1f, 0.3f, sin(a) * 0.17f, 0.055f, 8, GOLD);
        }
        s.solid().mat(Material.GOLD).lathe(0, 0, new float[][]{{0.2f, 0.16f}, {0.2f, 0f}, {0.17f, 0f}}, 22, GOLD);
        s.pop();
        s.pop();
        if (shown > 0.02f) {
            s.push().move(x, y - 1.65f, z + 0.5f).scale(back(shown));
            nameTag(s, cast.winner.name(), 0.27f, true);
            s.pop();
        }
    }

    private void duck(Stage s) {
        float x = -2.1f + 0.35f * sin(t * 0.4f), z = 0.85f, y = WATER + 0.02f + 0.02f * sin(t * 2.2f);
        s.push().move(x, y, z).rotY(-0.35f + 0.2f * sin(t * 0.7f)).scale(1.15f);
        Mesh m = s.solid();
        int yellow = 0xFFFFD23F;
        m.mat(Material.PLASTIC).ellipsoid(0, 0.1f, 0, 0.26f, 0.17f, 0.19f, 18, yellow);
        m.mat(Material.PLASTIC).ellipsoid(-0.22f, 0.2f, 0, 0.09f, 0.08f, 0.09f, 12, yellow);
        m.mat(Material.PLASTIC).sphere(0.14f, 0.36f, 0, 0.14f, 18, yellow);
        m.mat(Material.PLASTIC).ellipsoid(0.29f, 0.34f, 0, 0.08f, 0.028f, 0.065f, 12, 0xFFFF9330);
        for (int k = -1; k <= 1; k += 2) {
            m.mat(Material.LACQUER).sphere(0.22f, 0.4f, k * 0.085f, 0.024f, 8, INK);
            m.mat(Material.PLASTIC).ellipsoid(-0.03f, 0.13f, k * 0.17f, 0.14f, 0.09f, 0.045f, 12, 0xFFFFC21F);
        }
        s.pop();
    }
}
