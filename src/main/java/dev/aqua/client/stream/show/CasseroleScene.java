package dev.aqua.client.stream.show;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.giveaway.Entry;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Chicken casserole: everybody goes into the pot, the names bubble, something in there keeps looking
 * out, and when the timer rings the chicken climbs out with the winner's name on a sign.
 */
final class CasseroleScene extends Scene {
    private static final float TOP = 1.72f, STEW = 2.62f, RIM = 2.86f, POT = 1.42f;
    private static final float PEEK1 = 3.2f, PEEK2 = 5.0f, LID = 6.5f, SHAKE = 6.8f, DING = 8.5f, HUSH = 8.65f, BURST = 9.7f, TURN = 10.35f, BONK = 12.4f;
    private static final String[] AFTER = {"I was having a bath!", "Dinner? I'm the host!", "Who added the carrots?", "Five stars. Bit salty.", "Not chicken. Never chicken.",
            "My compliments to me."};

    private final List<Entry> fallers;
    private final List<Entry> bubbling;
    private final float[][] veg = new float[16][];
    private final List<float[]> bubbles = new ArrayList<>();
    private final List<float[]> drops = new ArrayList<>();
    private final List<float[]> steam = new ArrayList<>();
    private final List<float[]> feathers = new ArrayList<>();
    private final Chicken chicken = new Chicken();
    private final String line;
    private float nextBubble = 1.2f;
    private float nextSteam;
    private int served;

    private static final BakedMesh STOVE = BakedMesh.of(CasseroleScene::stove);
    private static final BakedMesh POT_MESH = BakedMesh.of(CasseroleScene::pot);
    private static final BakedMesh LID_MESH = BakedMesh.of(m -> {
        m.mat(Material.LACQUER).lathe(0, 0, new float[][]{{0.02f, 0.5f}, {0.35f, 0.47f}, {0.85f, 0.34f}, {1.25f, 0.15f}, {1.44f, 0.05f}, {1.5f, 0.02f}, {1.5f, -0.04f}, {1.4f, -0.05f}, {0, -0.04f}}, 48,
                i -> i < 4 ? 0xFFF2593B : 0xFFE24A30);
        m.mat(Material.GOLD).lathe(0, 0, new float[][]{{0.02f, 0.74f}, {0.14f, 0.72f}, {0.18f, 0.65f}, {0.12f, 0.58f}, {0.07f, 0.5f}, {0.07f, 0.44f}}, 24, GOLD);
    });

    CasseroleScene(Cast cast, long seed) {
        super(cast, seed);
        fallers = cast.sample(14, rnd);
        bubbling = cast.sample(400, rnd);
        line = AFTER[rnd.nextInt(AFTER.length)];
        for (int i = 0; i < veg.length; i++) {
            float a = rnd.nextFloat() * 2 * PI, r = 0.25f + rnd.nextFloat() * 0.95f;
            veg[i] = new float[]{a, r, i % 4, rnd.nextFloat() * 6};
        }
    }

    private static void stove(Mesh m) {
        int body = 0xFFA9E3DC, trim = 0xFFF8FBFC;
        for (int x = -1; x <= 1; x += 2) {
            for (int z = -1; z <= 1; z += 2) {
                m.mat(Material.CHROME).capsule(x * 1.55f, 0.06f, z * 0.8f, x * 1.5f, 0.28f, z * 0.78f, 0.075f, 12, SILVER);
            }
        }
        m.mat(Material.LACQUER).roundedBox(-1.85f, 0.2f, -1.1f, 1.85f, 1.6f, 1.1f, 0.16f, 5, body);
        m.mat(Material.LACQUER).roundedBox(-1.95f, 1.5f, -1.18f, 1.95f, 1.68f, 1.2f, 0.08f, 4, trim);
        // Oven door with a window.
        m.mat(Material.LACQUER).roundedBox(-1.2f, 0.32f, 1.04f, 1.2f, 1.2f, 1.2f, 0.09f, 4, trim);
        m.mat(Material.CHROME).roundedBox(-0.86f, 0.42f, 1.17f, 0.86f, 0.94f, 1.215f, 0.02f, 2, SILVER);
        m.mat(Material.EMBER).roundedBox(-0.8f, 0.46f, 1.18f, 0.8f, 0.9f, 1.225f, 0.015f, 2, 0xFF8A3A1C);
        m.mat(Material.CHROME).tube(new float[][]{{-0.75f, 1.06f, 1.2f, 0.035f}, {-0.72f, 1.07f, 1.34f, 0.04f}, {0, 1.08f, 1.37f, 0.042f}, {0.72f, 1.07f, 1.34f, 0.04f}, {0.75f, 1.06f, 1.2f, 0.035f}},
                22, 10, SILVER);
        for (int i = 0; i < 4; i++) {
            float x = i > 1 ? 1.5f : -1.5f;
            float y = i % 2 == 0 ? 0.6f : 1.05f;
            m.mat(Material.PLASTIC).cylinderZ(x, y, 1.08f, 1.24f, 0.13f, 24, 0xFFF8FBFC);
            m.mat(Material.PLASTIC).roundedBox(x - 0.03f, y - 0.11f, 1.23f, x + 0.03f, y + 0.11f, 1.29f, 0.02f, 2, 0xFFFF6F61);
        }
        m.mat(Material.RUBBER).lathe(0, 0, new float[][]{{1.2f, 1.74f}, {1.28f, 1.72f}, {1.28f, 1.66f}, {0, 1.66f}}, 40, 0xFF4A5663);
    }

    private static void pot(Mesh m) {
        m.mat(Material.LACQUER).lathe(0, 0, new float[][]{{1.44f, RIM}, {1.48f, RIM - 0.03f}, {1.47f, RIM - 0.1f}, {1.43f, 2.55f}, {1.4f, 2.1f}, {1.3f, 1.86f}, {1.12f, 1.77f}, {0, 1.76f}}, 56,
                i -> i < 3 ? 0xFFFBE9D2 : i < 5 ? 0xFFF2593B : 0xFFD9402A);
        m.mat(Material.SATIN).lathe(0, 0, new float[][]{{1.3f, 2.2f}, {1.37f, 2.6f}, {1.4f, RIM - 0.02f}, {1.44f, RIM}}, 56, 0xFFFBE9D2);
        for (int k = -1; k <= 1; k += 2) {
            m.mat(Material.LACQUER).tube(new float[][]{{k * 1.42f, 2.62f, -0.3f, 0.07f}, {k * 1.72f, 2.66f, -0.24f, 0.085f}, {k * 1.8f, 2.66f, 0, 0.09f}, {k * 1.72f, 2.66f, 0.24f, 0.085f},
                    {k * 1.42f, 2.62f, 0.3f, 0.07f}}, 20, 12, 0xFFF2593B);
        }
        // A daisy on the front, as on every casserole dish of a certain age.
        for (int i = 0; i < 8; i++) {
            float a = i * PI / 4;
            m.mat(Material.SATIN).transformed(x -> x.translate(0, 2.2f, 1.415f).rotateX(-0.06f)).ellipsoid(cos(a) * 0.17f, sin(a) * 0.17f, 0, 0.085f, 0.085f, 0.02f, 10, 0xFFFFF7E8);
        }
        m.mat(Material.SATIN).ellipsoid(0, 2.2f, 1.43f, 0.095f, 0.095f, 0.03f, 12, GOLD);
    }

    @Override
    public float revealAt() {
        return TURN + 0.35f;
    }

    @Override
    public float halfWidth() {
        return 3.4f;
    }

    @Override
    public float height() {
        return 6.4f;
    }

    @Override
    public String caption() {
        return t < LID ? sampleCaption(fallers.size(), "They are all in the pot.") : "";
    }

    @Override
    protected void camera(StageView.Camera c, float aspect) {
        frame(c, aspect, 0, 3.0f, halfWidth(), 3.05f, 1.35f);
        float near = smooth(phase(HUSH, HUSH + 0.35f)) * (1 - smooth(phase(BURST - 0.05f, BURST + 0.35f)));
        c.eye.lerp(new org.joml.Vector3f(0.3f, 3.7f, c.eye.z * 0.6f), near);
        c.look.lerp(new org.joml.Vector3f(0, 2.9f, 0), near);
        float shake = 0.06f * phase(SHAKE, DING) * (t < DING ? 1 : 0) + 0.22f * Math.max(0, 1 - (t - BURST) * 2.5f) * (t > BURST ? 1 : 0) + 0.1f * Math.max(0, 1 - (t - BONK) * 4) * (t > BONK ? 1 : 0);
        c.look.x += sin(t * 61) * shake * 0.5f;
        c.look.y += sin(t * 73) * shake * 0.5f;
        c.eye.x += 0.6f * sin(t * 0.32f);
    }

    /** The chicken's height out of the stew for the two peeks: 0 hidden to 1. */
    private static float peek(float t, float at, float len) {
        float x = t - at;
        return x < 0 || x > len ? 0 : Math.min(smooth(x / 0.45f), smooth((len - x) / 0.22f));
    }

    private float fallAt(int i) {
        return 0.35f + i * 0.17f;
    }

    private void splash(float x, float z, int n, float power) {
        for (int i = 0; i < n; i++) {
            float a = rnd.nextFloat() * 2 * PI, v = power * (0.4f + rnd.nextFloat() * 0.8f);
            drops.add(new float[]{x, STEW + 0.05f, z, cos(a) * v * 0.45f, v * 1.5f, sin(a) * v * 0.45f, 0.035f + rnd.nextFloat() * 0.05f});
        }
    }

    @Override
    protected void update(float dt) {
        for (int i = 0; i < fallers.size(); i++) {
            if (passed(fallAt(i) + 0.55f)) {
                splash(landX(i), 0.1f, 7, 1.7f);
                sound(Synth.Sfx.BUBBLE, 0.7f + 0.05f * i, 0.8f);
            }
        }
        // Bubbles with names in them.
        if (t > nextBubble && t < LID - 0.5f) {
            nextBubble = t + 0.20f * vary(0.4f);
            float a = rnd.nextFloat() * 2 * PI, r = rnd.nextFloat() * 0.95f;
            bubbles.add(new float[]{cos(a) * r, STEW, sin(a) * r * 0.7f, 0, 1.5f + rnd.nextFloat() * 0.9f, rnd.nextFloat() * 6, served++, 0.2f + rnd.nextFloat() * 0.09f});
            if (rnd.nextInt(2) == 0) {
                sound(Synth.Sfx.BUBBLE, vary(0.35f) + 0.1f, 0.35f);
            }
        }
        for (Iterator<float[]> it = bubbles.iterator(); it.hasNext(); ) {
            float[] b = it.next();
            b[3] += dt;
            b[1] += (0.75f + 0.5f * b[3]) * dt;
            b[0] += sin(b[3] * 3 + b[5]) * 0.28f * dt + b[0] * 0.28f * dt;
            if (b[3] > b[4]) {
                it.remove();
                sound(Synth.Sfx.POP, 1.3f * vary(0.2f), 0.4f);
                for (int i = 0; i < 6; i++) {
                    float a = i * PI / 3;
                    drops.add(new float[]{b[0] + cos(a) * b[7], b[1] + sin(a) * b[7], b[2], cos(a) * 1.1f, sin(a) * 1.1f + 0.5f, 0, 0.025f});
                }
            }
        }
        for (Iterator<float[]> it = drops.iterator(); it.hasNext(); ) {
            float[] d = it.next();
            d[4] -= 7.5f * dt;
            d[0] += d[3] * dt;
            d[1] += d[4] * dt;
            d[2] += d[5] * dt;
            if (d[4] < 0 && (d[1] < STEW && Math.hypot(d[0], d[2]) < POT || d[1] < 0)) {
                it.remove();
            }
        }
        if (t > nextSteam) {
            boolean shut = t > LID && t < BURST;
            nextSteam = t + (shut ? 0.05f : 0.16f);
            float a = rnd.nextFloat() * 2 * PI;
            if (shut) {
                steam.add(new float[]{cos(a) * 1.5f, RIM + 0.05f, sin(a) * 1.2f, cos(a) * 1.5f, 0.55f, 0, 0.9f, 0.3f});
            } else {
                steam.add(new float[]{cos(a) * 0.8f, STEW + 0.2f, sin(a) * 0.5f, 0, 0.65f, 0, 2.1f, 0.55f});
            }
        }
        for (Iterator<float[]> it = steam.iterator(); it.hasNext(); ) {
            float[] p = it.next();
            p[5] += dt;
            p[0] += p[3] * dt;
            p[1] += p[4] * dt;
            p[3] *= 1 - 1.8f * dt;
            if (p[5] > p[6]) {
                it.remove();
            }
        }
        for (float[] f : feathers) {
            f[3] *= 1 - 1.6f * dt;
            f[4] = Math.max(-0.75f, f[4] - 5 * dt);
            f[0] += (f[3] + (f[4] < 0 ? sin(t * 2.6f + f[6]) * 0.6f : 0)) * dt;
            f[1] += f[4] * dt;
            f[2] += f[5] * dt;
        }
        feathers.removeIf(f -> f[1] < 0.03f);
        if (passed(PEEK1 + 0.75f) || passed(PEEK2 + 0.7f)) {
            sound(Synth.Sfx.CLUCK, 1f, 0.8f);
        }
        if (passed(PEEK1 + 1.3f) || passed(PEEK2 + 1.2f)) {
            splash(t < 5 ? -0.55f : 0.55f, 0.35f, 9, 1.4f);
            sound(Synth.Sfx.SPLASH, 1.3f, 0.4f);
        }
        if (passed(LID)) {
            sound(Synth.Sfx.CLANG, 0.8f, 0.9f);
        }
        if (passed(SHAKE)) {
            sound(Synth.Sfx.STEAM, 0.9f, 0.6f);
            sound(Synth.Sfx.ROLL, 1.3f, 0.7f);
        }
        if (passed(SHAKE + 0.8f)) {
            sound(Synth.Sfx.STEAM, 1.2f, 0.7f);
        }
        if (passed(DING)) {
            sound(Synth.Sfx.DING, 1.2f, 1f);
        }
        if (passed(HUSH + 0.3f)) {
            sound(Synth.Sfx.CREAK, 1.1f, 0.6f);
        }
        if (passed(HUSH + 0.65f)) {
            sound(Synth.Sfx.CLUCK, 1.35f, 0.5f);
        }
        if (passed(BURST)) {
            splash(0, 0, 60, 3.2f);
            for (int i = 0; i < 26; i++) {
                float a = rnd.nextFloat() * 2 * PI, v = 1 + rnd.nextFloat() * 2.4f;
                feathers.add(new float[]{0, RIM + 0.5f, 0, cos(a) * v, 2 + rnd.nextFloat() * 3, sin(a) * v * 0.6f, rnd.nextFloat() * 6});
            }
            sound(Synth.Sfx.THUD, 0.9f, 1f);
            sound(Synth.Sfx.SPLASH, 0.85f, 0.9f);
            sound(Synth.Sfx.BAWK, 1f, 1f);
        }
        if (passed(TURN)) {
            sound(Synth.Sfx.WHOOSH, 1.3f, 0.6f);
        }
        if (passed(BONK - 0.75f)) {
            sound(Synth.Sfx.FALL, 1.1f, 0.4f);
        }
        if (passed(BONK)) {
            sound(Synth.Sfx.CLANG, 1.05f, 1f);
            sound(Synth.Sfx.BOING, 1f, 0.6f);
        }
        if (passed(BONK + 2.9f)) {
            sound(Synth.Sfx.CLANG, 1.3f, 0.3f);
        }
        if (passed(BONK + 1.0f)) {
            sound(Synth.Sfx.CLUCK, 0.8f, 0.7f);
        }
        // Chicken acting.
        chicken.time = t;
        chicken.blink = (t % 2.7f) < 0.13f ? 1 : 0;
        chicken.dizzy = t > BONK && t < BONK + 2.2f;
        chicken.hatSquash = t > BONK ? 1 - 0.75f * back(clamp((t - BONK - 2.4f) / 0.5f)) : 0;
    }

    private float landX(int i) {
        return ((i * 37) % 11 / 10f - 0.5f) * 1.5f;
    }

    @Override
    protected void draw(Stage s) {
        float rumble = t > SHAKE && t < DING ? phase(SHAKE, DING) : 0;
        float jolt = rumble * 0.05f;
        s.shadow(0, 0.012f, 0.15f, 2.5f, 1.7f, 0.36f);
        s.push();
        if (rumble > 0) {
            s.rotZ(sin(t * 47) * 0.012f * rumble).move(0, Math.abs(sin(t * 31)) * jolt, 0);
        }
        STOVE.draw(s.solid());
        // Fire behind the oven window and round the burner.
        for (int i = 0; i < 9; i++) {
            float x = -0.66f + i * 0.165f, h = 0.2f + 0.12f * sin(t * 9 + i * 2.1f) + 0.1f * rumble;
            s.beam(x, 0.48f, 1.235f, 0.48f + h, 0.09f, 0.01f, 0xCCFFB030, 0x22FF5020);
        }
        s.spark(0, 0.66f, 1.3f, 0.95f, Colors.withAlpha(0xFFFF8A3A, 0.28f + 0.06f * sin(t * 11)));
        for (int i = 0; i < 22; i++) {
            float a = i * 2 * PI / 22, h = 0.16f + 0.05f * sin(t * 13 + i * 1.7f) + 0.16f * rumble;
            s.beam(cos(a) * 1.22f, 1.72f, sin(a) * 1.22f, 1.72f + h, 0.09f, 0.005f, rumble > 0.5f ? 0xCCFFA040 : 0xB04AA8FF, 0x104A80FF);
        }
        timer(s);
        POT_MESH.draw(s.solid());
        stew(s);
        lid(s, rumble);
        s.pop();

        for (int i = 0; i < fallers.size(); i++) {
            float x = (t - fallAt(i)) / 0.55f;
            if (x <= 0 || x >= 1) {
                continue;
            }
            float side = i % 2 == 0 ? -1 : 1;
            Entry e = fallers.get(i);
            s.push().move(mix(side * 3.0f, landX(i), x), mix(4.3f, STEW, x * x) + 1.4f * sin(x * PI) * (1 - x * 0.4f), 0.4f).rotZ(side * (1 - x) * 0.9f);
            token(s, e, 0, 0, 0, 0.3f, true);
            s.move(0, 0.5f, 0);
            nameTag(s, e.name(), 0.13f, false);
            s.pop();
        }
        for (float[] b : bubbles) {
            float in = back(clamp(b[3] / 0.3f)), r = b[7] * in * (1 + 0.04f * sin(b[3] * 9));
            Entry e = bubbling.get((int) b[6] % bubbling.size());
            s.push().move(b[0], b[1], b[2] + 0.3f);
            token(s, e, 0, 0, 0, r * 0.62f, false);
            s.clear().mat(Material.GEM).ellipsoid(0, 0, 0, r, r, r, 18, 0x4CFFFFFF);
            s.spark(-r * 0.4f, r * 0.45f, r * 0.8f, r * 0.24f, 0xAAFFFFFF);
            s.move(0, r + 0.15f, 0);
            s.label(Stage.fit(e.name(), 0.12f, Weight.SEMIBOLD, 1.6f), 0.12f * Math.min(1, in), INK, 0xF2FFFFFF);
            s.pop();
        }
        for (float[] d : drops) {
            s.solid().mat(Material.LACQUER).sphere(d[0], d[1], d[2], d[6], 8, 0xFFF6A84B);
        }
        for (float[] f : feathers) {
            s.push().move(f[0], f[1], f[2]).rotZ(sin(t * 2.6f + f[6]) * 0.8f).rotY(f[6]);
            s.solid().mat(Material.CLOTH).ellipsoid(0, 0, 0, 0.05f, 0.16f, 0.012f, 10, 0xFFFFFDF8);
            s.pop();
        }
        for (float[] p : steam) {
            float x = p[5] / p[6];
            s.spark(p[0], p[1], p[2] + 0.2f, p[7] * (0.5f + x), Colors.withAlpha(0xFFFFFFFF, 0.13f * sin(x * PI)));
        }
        // The little drama in the pot.
        float p1 = peek(t, PEEK1, 1.5f), p2 = peek(t, PEEK2, 1.4f);
        if (p1 > 0.01f) {
            peeker(s, -0.55f, p1, false, sin((t - PEEK1) * 5));
            say(s, -1.75f, 4.75f, "Is it ready yet?", phase(PEEK1 + 0.35f, PEEK1 + 0.5f) * (1 - phase(PEEK1 + 1.25f, PEEK1 + 1.4f)));
        }
        if (p2 > 0.01f) {
            peeker(s, 0.55f, p2, true, -sin((t - PEEK2) * 5));
            say(s, 1.8f, 5.1f, "Water's lovely.", phase(PEEK2 + 0.35f, PEEK2 + 0.5f) * (1 - phase(PEEK2 + 1.15f, PEEK2 + 1.3f)));
        }
        if (t > HUSH + 0.25f && t < BURST) {
            peeker(s, 0, 0.55f * smooth(phase(HUSH + 0.25f, HUSH + 0.5f)), false, sin((t - HUSH) * 8));
        }
        if (t >= BURST) {
            hero(s);
        }
    }

    private void timer(Stage s) {
        // An egg timer, naturally.
        float ring = t > DING && t < DING + 1.2f ? sin(t * 70) * 0.12f : 0;
        s.push().move(1.62f, 1.68f, 0.75f).rotZ(ring).scale(0.9f);
        Mesh m = s.solid();
        m.mat(Material.LACQUER).lathe(0, 0, new float[][]{{0.1f, 0f}, {0.2f, 0.03f}, {0.255f, 0.15f}, {0.25f, 0.27f}}, 28, 0xFFFFC83D);
        s.push().rotY(-2 * PI * clamp(1 - t / DING));
        m = s.solid();
        m.mat(Material.LACQUER).lathe(0, 0, new float[][]{{0.25f, 0.285f}, {0.22f, 0.4f}, {0.15f, 0.51f}, {0.02f, 0.57f}}, 28, 0xFFFFFBF0);
        m.mat(Material.PLASTIC).box(-0.018f, 0.29f, 0.215f, 0.018f, 0.38f, 0.255f, 0xFFFF6F61);
        s.pop();
        s.pop();
    }

    private void stew(Stage s) {
        float boil = t > SHAKE && t < BURST ? 1.8f : 1;
        s.solid().mat(Material.LACQUER).surface(22, 40, (u, v) -> Colors.lerp(0xFFF7B254, 0xFFE98A32, u), (u, v, o) -> {
            float r = u * 1.385f, a = -v * 2 * PI, x = cos(a) * r, z = sin(a) * r;
            float w = 0.028f * boil * (sin(x * 5 + t * 4.2f) + sin(z * 6.3f - t * 3.7f) + sin((x + z) * 4 + t * 5.1f)) * (1 - u * u * 0.8f);
            o.set(x, STEW + w, z);
        });
        for (float[] v : veg) {
            float a = v[0] + t * 0.18f, x = cos(a) * v[1], z = sin(a) * v[1];
            float y = STEW + 0.03f + 0.035f * sin(t * 3.4f + v[3]) * boil;
            s.push().move(x, y, z).rotX(0.35f * sin(t * 2.1f + v[3])).rotZ(0.35f * cos(t * 1.8f + v[3]));
            Mesh m = s.solid();
            switch ((int) v[2]) {
                case 0 -> m.mat(Material.SATIN).cylinder(0, -0.03f, 0.03f, 0, 0.15f, 18, 0xFFFF8A2A);
                case 1 -> m.mat(Material.PLASTIC).sphere(0, 0, 0, 0.075f, 12, 0xFF6CC24A);
                case 2 -> {
                    m.mat(Material.SATIN).ellipsoid(0, 0.04f, 0, 0.14f, 0.08f, 0.14f, 14, 0xFFEAD7BC);
                    m.mat(Material.SATIN).capsule(0, -0.06f, 0, 0, 0.03f, 0, 0.045f, 8, 0xFFFAF1E2);
                }
                default -> m.mat(Material.SATIN).ellipsoid(0, 0, 0, 0.12f, 0.03f, 0.06f, 10, 0xFF3FA34D);
            }
            s.pop();
        }
    }

    private void lid(Stage s, float rumble) {
        if (t < LID - 0.45f) {
            return;
        }
        float y, x = 0, tilt = 0;
        if (t < BURST) {
            float in = phase(LID - 0.45f, LID);
            y = mix(7.5f, RIM + 0.02f, in * in);
            if (rumble > 0) {
                y += 0.13f * rumble * Math.abs(sin(t * 23));
                tilt = 0.07f * rumble * sin(t * 29);
            }
            if (t > HUSH + 0.25f) {
                float up = smooth(phase(HUSH + 0.25f, HUSH + 0.5f));
                y += 0.52f * up;
                tilt = 0.12f * up * sin((t - HUSH) * 8);
            }
        } else if (t < BONK) {
            // Up and out of the picture, then down where nobody expects it.
            float k = (t - BURST) / 0.6f;
            y = RIM + 0.5f + k * 6;
            tilt = k * 5;
            float down = (t - (BONK - 0.45f)) / 0.45f;
            if (down > 0) {
                y = mix(9, headTop() - 0.12f, down * down);
                tilt = (1 - down) * 2;
            } else if (k > 1) {
                return;
            }
        } else {
            float slide = phase(BONK + 2.2f, BONK + 2.9f);
            // Slips off again and lands beside the stove.
            y = mix(headTop() - 0.12f, 1.0f, slide * slide) + 0.8f * sin(slide * PI);
            x = slide * 2.75f;
            tilt = 0.1f * sin((t - BONK) * 16) * Math.max(0, 1 - (t - BONK)) - 1.45f * slide;
        }
        float size = t > BURST ? mix(1, 0.62f, smooth(phase(BURST, BURST + 0.5f))) : 1;
        s.push().move(x, y, 0).rotZ(tilt).scale(size);
        LID_MESH.draw(s.solid());
        s.pop();
    }

    private void peeker(Stage s, float x, float up, boolean swim, float look) {
        chicken.hat = false;
        chicken.goggles = swim;
        chicken.lookX = look;
        chicken.lookY = 0.2f;
        chicken.beak = 0;
        chicken.wings = 0;
        chicken.squash = 1;
        s.push().move(x, STEW - 2.15f + 0.85f * up, 0.35f);
        // Only the head: the rest would stick out of the pot's bottom.
        chicken.head(s);
        s.pop();
    }

    private float headTop() {
        return RIM - 0.32f + 2.2f;
    }

    private void hero(Stage s) {
        float k = phase(BURST, BURST + 0.55f);
        float rise = back(k);
        float hop = t > TURN + 0.6f && t < BONK ? Math.abs(sin((t - TURN) * 5.2f)) * 0.14f : 0;
        float hit = t > BONK ? (float) Math.exp(-(t - BONK) * 5) : 0;
        chicken.hat = true;
        chicken.goggles = false;
        chicken.lookX = t < TURN ? 0 : 0.8f * sin(t * 1.9f);
        chicken.lookY = t < TURN ? 0 : 0.3f;
        chicken.beak = t < BURST + 1f ? 0.5f + 0.5f * sin(t * 26) : t > TURN + 1.0f && t < TURN + 2.2f || t > BONK + 3 && t < BONK + 4 ? 0.5f + 0.5f * sin(t * 17) : 0;
        chicken.squash = 1 + 0.25f * (float) Math.exp(-(t - BURST) * 4) * sin((t - BURST) * 18) - 0.3f * hit * cos((t - BONK) * 22);
        chicken.wings = 0.92f + 0.08f * sin(t * (t < TURN ? 40 : 9));
        float y = RIM - 0.32f + mix(-2.1f, 0, rise) + 0.9f * sin(k * PI) + hop;
        s.push().move(0, y, 0.1f).rotZ(0.07f * sin(t * 5.2f) * (chicken.dizzy ? 2 : 1));
        chicken.draw(s);
        s.pop();
        // The sign, held high; it comes up with its back to us.
        float turn = smooth(phase(TURN, TURN + 0.55f));
        float up = back(phase(BURST + 0.15f, BURST + 0.6f));
        float sway = 0.05f * sin(t * 5.2f) + 0.12f * hit * sin(t * 40);
        s.push().move(0, y + 2.72f + 0.72f * smooth(phase(BONK - 0.6f, BONK - 0.2f)), 0.55f).rotZ(sway).rotY(PI * (1 - turn)).scale(Math.max(0.01f, up));
        Mesh m = s.solid();
        for (int side = -1; side <= 1; side += 2) {
            m.mat(Material.SATIN).capsule(side * 0.95f, -0.95f, -0.06f, side * 0.95f, 0.3f, -0.06f, 0.05f, 10, 0xFFC98F54);
        }
        m.mat(Material.SATIN).roundedBox(-1.75f, -0.36f, -0.05f, 1.75f, 0.42f, 0.05f, 0.05f, 3, 0xFFE0AC6C);
        m.mat(Material.SATIN).roundedBox(-1.66f, -0.28f, 0.03f, 1.66f, 0.34f, 0.062f, 0.03f, 2, 0xFFFFF6E6);
        for (int i = 0; i < 4; i++) {
            m.mat(Material.STEEL).sphere(i % 2 == 0 ? -1.7f : 1.7f, i < 2 ? -0.3f : 0.36f, 0.055f, 0.03f, 8, SILVER);
        }
        float size = Stage.fitSize(cast.winner.name(), 0.27f, Weight.BOLD, 2.95f);
        s.text(cast.winner.name(), 0, 0.03f, 0.066f, size, Weight.BOLD, 0xFF7A3414, 0.5f);
        s.pop();
        say(s, 2.0f, y + 1.55f, line, phase(TURN + 1.0f, TURN + 1.15f) * (1 - phase(BONK - 0.3f, BONK - 0.15f)));
        say(s, 2.0f, y + 1.55f, "Ow.", phase(BONK + 0.9f, BONK + 1.05f) * (1 - phase(BONK + 2.6f, BONK + 2.8f)));
        if (chicken.dizzy) {
            for (int i = 0; i < 5; i++) {
                float a = t * 4 + i * 2 * PI / 5;
                s.push().move(cos(a) * 0.75f, y + 1.95f + 0.05f * sin(t * 6 + i), sin(a) * 0.5f + 0.1f).rotY(t * 5);
                s.solid().mat(Material.GOLD).extrudeBevel(WheelScene.star(0.12f, 0.055f, 5), -0.02f, 0.02f, 0.01f, GOLD, GOLD, GOLD);
                s.pop();
            }
        }
    }

    /** A little speech bubble. */
    private void say(Stage s, float x, float y, String words, float a) {
        if (a <= 0.01f) {
            return;
        }
        s.push().move(x, y, 1.2f).scale(back(a));
        s.push().faceCamera();
        s.plate(x > 0 ? -0.62f : 0.42f, -0.42f, 0.2f, 0.2f, 0.1f, 0, 0xFFFFFFFF);
        s.plate(x > 0 ? -0.78f : 0.64f, -0.58f, 0.12f, 0.12f, 0.06f, 0, 0xFFFFFFFF);
        s.pop();
        s.label(words, 0.16f, INK, 0xFFFFFFFF);
        s.pop();
    }
}
