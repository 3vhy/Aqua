package dev.aqua.client.stream.show;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.giveaway.Entry;

import java.util.List;

/** A treasure chest drops in, rattles, and bursts open; names whirl round in its light until one is left. */
final class ChestScene extends Scene {
    private static final int MOST = 16;
    private static final float LAND = 0.75f, UNLOCK = 4.0f, OPEN = 4.6f, PICK = 9.2f, SHOWN = 10.4f;
    private static final float[] RATTLES = {1.7f, 2.55f, 3.25f};

    private final List<Entry> people;
    private int me;

    private static final BakedMesh BASE = BakedMesh.of(m -> {
        int wood = 0xFFD98E4F, dark = 0xFFB9703A;
        for (int i = 0; i < 4; i++) {
            m.mat(Material.SATIN).roundedBox(-1.5f, 0.1f + i * 0.32f, -0.95f, 1.5f, 0.42f + i * 0.32f, 0.95f, 0.035f, 2, i % 2 == 0 ? wood : 0xFFCF8547);
        }
        m.mat(Material.MATTE).box(-1.36f, 1.2f, -0.82f, 1.36f, 1.385f, 0.82f, dark);
        bands(m, 0.06f, 1.4f, 0.98f);
        m.mat(Material.GOLD).roundedBox(-1.56f, 1.28f, -1.0f, 1.56f, 1.4f, 1.0f, 0.03f, 2, GOLD);
        m.mat(Material.GOLD).roundedBox(-1.56f, 0.05f, -1.0f, 1.56f, 0.17f, 1.0f, 0.03f, 2, GOLD);
    });
    /** The lid, hinged at the back edge: origin on the hinge, chest front at z = 2. */
    private static final BakedMesh LID = BakedMesh.of(m -> {
        m.mat(Material.SATIN).surface(1, 26, (u, v) -> ((int) (v * 8)) % 2 == 0 ? 0xFFD98E4F : 0xFFCF8547, (u, v, o) -> {
            float a = PI * (1 - v);
            o.set(-1.5f + 3 * u, sin(a) * 0.72f, 0.98f - cos(a) * -0.95f);
        });
        for (int k = -1; k <= 1; k += 2) {
            float[][] half = new float[20][];
            for (int i = 0; i < 20; i++) {
                float a = PI * i / 19;
                half[i] = new float[]{cos(a) * 0.95f, sin(a) * 0.72f};
            }
            int side = k;
            m.mat(Material.SATIN).transformed(x -> x.translate(side * 1.44f, 0, 0.98f).rotateY(PI / 2)).extrude(half, -0.05f, 0.05f, 0xFFCF8547, 0xFFCF8547);
        }
        for (float x : new float[]{-1.5f, -0.55f, 0.55f, 1.5f}) {
            float[][] p = new float[18][];
            for (int i = 0; i < 18; i++) {
                float a = PI * i / 17;
                p[i] = new float[]{x, sin(a) * 0.74f, 0.98f + cos(a) * 0.97f, 0.075f};
            }
            m.mat(Material.GOLD).tube(p, 34, 8, GOLD);
        }
        m.mat(Material.GOLD).roundedBox(-1.56f, -0.02f, -0.02f, 1.56f, 0.1f, 1.99f, 0.03f, 2, GOLD);
    });

    private static void bands(Mesh m, float y0, float y1, float z) {
        for (float x : new float[]{-1.5f, -0.55f, 0.55f, 1.5f}) {
            m.mat(Material.GOLD).roundedBox(x - 0.075f, y0, -z - 0.03f, x + 0.075f, y1, z + 0.03f, 0.025f, 2, GOLD);
            for (int i = 0; i < 3; i++) {
                m.mat(Material.GOLD).sphere(x, 0.3f + i * 0.42f, z + 0.035f, 0.035f, 8, Colors.brighten(GOLD, 0.3f));
            }
        }
    }

    ChestScene(Cast cast, long seed) {
        super(cast, seed);
        people = cast.sample(MOST, rnd);
        for (int i = 0; i < people.size(); i++) {
            if (people.get(i).key().equals(cast.winner.key())) {
                me = i;
            }
        }
    }

    @Override
    public float revealAt() {
        return SHOWN;
    }

    @Override
    public float halfWidth() {
        return 3.7f;
    }

    @Override
    public float height() {
        return 6.2f;
    }

    @Override
    protected float pictureAt() {
        return 7.2f;
    }

    @Override
    public String caption() {
        return t < OPEN ? "" : sampleCaption(MOST, "These are " + MOST + " of them.");
    }

    @Override
    protected void camera(StageView.Camera c, float aspect) {
        frame(c, aspect, 0, 2.9f, halfWidth(), 3.0f, 0.9f);
        float in = smooth(phase(1.0f, UNLOCK)) * (1 - smooth(phase(OPEN, OPEN + 0.9f)));
        c.eye.lerp(new org.joml.Vector3f(1.3f, 2.4f, c.eye.z * 0.62f), in);
        c.look.lerp(new org.joml.Vector3f(0, 1.1f, 0), in);
        float shake = Math.max(0, 0.16f * (1 - (t - LAND) * 4)) * (t > LAND ? 1 : 0) + 0.12f * Math.max(0, 1 - Math.abs(t - OPEN) * 3);
        c.look.y += sin(t * 70) * shake;
        c.eye.x += 0.5f * sin(t * 0.33f);
    }

    @Override
    protected void update(float dt) {
        if (passed(0.05f)) {
            sound(Synth.Sfx.FALL, 1.2f, 0.35f);
        }
        if (passed(LAND)) {
            sound(Synth.Sfx.THUD, 0.8f, 1f);
            sound(Synth.Sfx.COIN, 0.8f, 0.5f);
        }
        for (float r : RATTLES) {
            if (passed(r)) {
                sound(Synth.Sfx.WOOD, 0.8f, 0.8f);
                sound(Synth.Sfx.COIN, vary(0.2f), 0.5f);
            }
            if (passed(r + 0.12f)) {
                sound(Synth.Sfx.WOOD, 1.05f, 0.7f);
            }
        }
        if (passed(UNLOCK)) {
            sound(Synth.Sfx.CLANG, 1.7f, 0.5f);
        }
        if (passed(UNLOCK + 0.3f)) {
            sound(Synth.Sfx.CREAK, 0.85f, 0.7f);
        }
        if (passed(OPEN)) {
            sound(Synth.Sfx.WHOOSH, 0.7f, 1f);
            sound(Synth.Sfx.SPARKLE, 1f, 0.9f);
        }
        for (int i = 0; i < people.size(); i++) {
            if (i != me && passed(gone(i))) {
                sound(Synth.Sfx.POP, 0.9f + 0.05f * (i % 9), 0.55f);
            }
        }
        if (passed(PICK)) {
            sound(Synth.Sfx.WHOOSH, 1.3f, 0.7f);
        }
    }

    /** The names leave one by one, slower towards the end. */
    private float gone(int i) {
        int n = people.size() - 1, k = i > me ? i - 1 : i;
        // A fixed shuffle of who goes when.
        int turn = n <= 1 ? 0 : (k * 7 + 3) % n;
        if (n % 7 == 0) {
            turn = k;
        }
        float x = n <= 1 ? 1 : (float) turn / (n - 1);
        return OPEN + 1.7f + (PICK - OPEN - 2.0f) * (float) Math.pow(x, 0.8);
    }

    @Override
    protected void draw(Stage s) {
        float fall = phase(0.05f, LAND);
        float y = 7 * (1 - fall * fall);
        float squash = t > LAND ? 1 - 0.22f * (float) Math.exp(-(t - LAND) * 7) * cos((t - LAND) * 26) : 1.04f;
        s.shadow(0, 0.012f, 0.1f, 2.0f, 1.4f, 0.4f * fall);
        float tilt = 0, jump = 0;
        for (float r : RATTLES) {
            float x = t - r;
            if (x > 0 && x < 0.6f) {
                tilt += 0.10f * (float) Math.exp(-x * 6) * sin(x * 42);
                jump += 0.18f * Math.max(0, sin(clamp(x / 0.22f) * PI));
            }
        }
        float open = back(phase(OPEN - 0.05f, OPEN + 0.55f)) * 1.0f + 0.06f * smooth(phase(UNLOCK + 0.3f, OPEN - 0.1f)) * (t < OPEN - 0.05f ? 1 : 0);
        s.push().move(0, y + jump, 0).rotZ(tilt).scale(1 / squash, squash, 1 / squash);
        BASE.draw(s.solid());
        s.push().move(0, 1.4f, -0.98f).rotX(-open * 1.95f);
        LID.draw(s.solid());
        s.pop();
        // Padlock: pops off and falls.
        float off = t - UNLOCK;
        if (off < 1.0f) {
            float k = Math.max(0, off);
            s.push().move(k * 0.8f, 1.2f + (off > 0 ? 1.2f * k - 5 * k * k : 0), 1.12f + k * 1.2f).rotZ(k * 6);
            Mesh m = s.solid();
            m.mat(Material.STEEL).tube(new float[][]{{-0.13f, 0.02f, 0, 0.035f}, {-0.13f, 0.17f, 0, 0.035f}, {0, 0.28f, 0, 0.035f}, {0.13f, 0.17f, 0, 0.035f}, {0.13f, 0.02f, 0, 0.035f}}, 20, 8, SILVER);
            m.mat(Material.GOLD).roundedBox(-0.21f, -0.32f, -0.08f, 0.21f, 0.04f, 0.08f, 0.05f, 3, GOLD);
            m.mat(Material.MATTE).cylinderZ(0, -0.12f, 0.07f, 0.09f, 0.045f, 12, 0xFF6B4A12);
            m.mat(Material.MATTE).box(-0.018f, -0.23f, 0.075f, 0.018f, -0.12f, 0.09f, 0xFF6B4A12);
            s.pop();
        }
        // Treasure: a heap of coins and a few gems.
        if (open > 0.05f) {
            Mesh m = s.solid();
            m.mat(Material.GOLD).ellipsoid(0, 1.24f, 0, 1.25f, 0.34f, 0.74f, 26, GOLD);
            for (int i = 0; i < 46; i++) {
                float a = i * 2.39996f, q = (float) Math.sqrt((i + 0.5f) / 46), x = cos(a) * q * 1.18f, z = sin(a) * q * 0.68f;
                float h = 1.24f + 0.34f * (float) Math.sqrt(Math.max(0, 1 - q * q * 0.92f));
                float lean = i * 1.3f;
                m.mat(Material.GOLD).transformed(k -> k.translate(x, h, z).rotateX(0.35f * sin(lean)).rotateZ(0.35f * cos(lean))).cylinder(0, -0.02f, 0.02f, 0, 0.13f, 14, i % 3 == 0 ? 0xFFFFE08A : GOLD);
                if (i % 9 == 4) {
                    int c = palette(i / 9);
                    m.mat(Material.GEM).transformed(k -> k.translate(x, h + 0.08f, z).rotateY(lean).rotateX(0.4f)).ellipsoid(0, 0, 0, 0.1f, 0.12f, 0.1f, 5, c);
                }
            }
        }
        s.pop();
        // Light: through the crack first, then a column.
        float crack = smooth(phase(UNLOCK + 0.2f, OPEN)), blaze = smooth(phase(OPEN, OPEN + 0.5f));
        if (crack > 0) {
            s.spark(0, 1.45f, 1.0f, 1.6f * crack + 0.7f * blaze, Colors.withAlpha(0xFFFFD98A, 0.55f * crack));
        }
        if (blaze > 0) {
            for (int i = 0; i < 6; i++) {
                float a = i * 2.1f + t * 0.35f, sway = sin(a) * 0.8f;
                s.push().move(sway * 0.4f, 1.4f, -0.2f - 0.04f * i).rotZ(-sway * 0.42f);
                s.beam(0, 0, 0, 4.6f, 0.3f, 1.0f, Colors.withAlpha(0xFFFFE6A8, 0.20f * blaze), 0x00FFE6A8);
                s.pop();
            }
            for (int i = 0; i < 34; i++) {
                float life = (t * 0.45f + i * 0.0731f) % 1, a = i * 2.4f + t;
                s.spark(cos(a) * (0.4f + life * 1.5f), 1.5f + life * 4.2f, sin(a) * 0.6f, 0.05f + 0.05f * sin(i * 3f), Colors.withAlpha(0xFFFFF0C0, 0.8f * blaze * sin(life * PI)));
            }
        }
        if (t < OPEN) {
            return;
        }
        int n = people.size();
        float win = smooth(phase(PICK, SHOWN - 0.2f));
        for (int i = 0; i < n; i++) {
            boolean mine = i == me;
            float out = back(phase(OPEN + 0.04f * i, OPEN + 0.9f + 0.04f * i));
            float leave = mine ? 0 : phase(gone(i), gone(i) + 0.25f);
            if (leave >= 1 || out <= 0) {
                continue;
            }
            float a = i * 2 * PI / n + (t - OPEN) * 1.25f, level = i % 3;
            float x = cos(a) * (1.7f + level * 0.55f) * out, z = sin(a) * 1.25f * out, h = mix(1.5f, 3.2f + level * 0.85f + 0.18f * sin(t * 2 + i), out);
            float size = (0.27f + 0.05f * sin(a)) * out * (1 + leave * 0.8f);
            if (mine) {
                x = mix(x, 0, win);
                z = mix(z, 1.5f, win);
                h = mix(h, 4.0f + 0.06f * sin(t * 2.2f), win);
                size = mix(size, 0.72f, back(win));
            }
            Entry e = people.get(i);
            float fade = 1 - leave;
            s.push().move(x, h, z).faceCamera();
            if (mine && win > 0) {
                s.spark(0, 0, -0.4f, 2.4f * win, Colors.withAlpha(0xFFFFDE80, 0.5f * win));
                for (int j = 0; j < 12; j++) {
                    s.push().rotZ(j * PI / 6 + t * 0.4f);
                    s.beam(0, 0.7f, -0.5f, 2.2f, 0.05f, 0.22f, Colors.withAlpha(0xFFFFE6A0, 0.24f * win), 0x00FFE6A0);
                    s.pop();
                }
            }
            if (fade > 0.6f || mine) {
                token(s, e, 0, 0, 0, size, true);
            } else {
                s.spark(0, 0, 0, size * 1.6f, Colors.withAlpha(0xFFFFFFFF, fade));
            }
            s.move(0, -size - 0.2f - 0.1f * win * (mine ? 1 : 0), 0);
            if (fade > 0.6f) {
                boolean gold = mine && t >= SHOWN;
                s.label(Stage.fit(e.name(), 0.12f, Weight.SEMIBOLD, 1.7f), mine ? mix(0.12f, 0.26f, win) : 0.12f, gold ? 0xFF3A2500 : INK, gold ? 0xFFFFD66B : 0xF2FFFFFF);
            }
            s.pop();
        }
    }
}
