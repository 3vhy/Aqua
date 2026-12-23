package dev.aqua.client.stream.show;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.giveaway.Entry;

import java.util.ArrayList;
import java.util.List;

/** A seaside fruit machine with one wide reel of names. The lever is pulled, the reel runs, and coins pour out. */
final class ReelScene extends Scene {
    private static final int PANELS = 12;
    private static final float CY = 3.1f, R = 1.32f, HALF = 1.62f, START = 1.0f, STOP = 8.0f;

    private final List<Entry> strip;
    private final int endStep;
    private float turn;
    private int lastStep;
    private final List<float[]> coins = new ArrayList<>();

    private static final BakedMesh CABINET = BakedMesh.of(ReelScene::cabinet);

    ReelScene(Cast cast, long seed) {
        super(cast, seed);
        strip = cast.sample(600, rnd);
        strip.removeIf(e -> e.key().equals(cast.winner.key()));
        endStep = PANELS * 5 + rnd.nextInt(PANELS);
    }

    private static void cabinet(Mesh m) {
        int red = 0xFFFF6257, cream = 0xFFFFF6E6;
        m.mat(Material.LACQUER).roundedBox(-2.35f, 0, -1.35f, 2.35f, 0.42f, 1.55f, 0.12f, 4, cream);
        m.mat(Material.LACQUER).roundedBox(-2.15f, 0.34f, -1.25f, 2.15f, 1.75f, 1.35f, 0.16f, 4, red);
        // Two cheeks and a back leave the reel open to the front.
        for (int k = -1; k <= 1; k += 2) {
            m.mat(Material.LACQUER).roundedBox(k * 1.93f - 0.24f, 1.4f, -1.2f, k * 1.93f + 0.24f, 4.75f, 1.35f, 0.14f, 4, red);
            m.mat(Material.GOLD).roundedBox(k * 1.69f - 0.05f, 1.72f, 1.18f, k * 1.69f + 0.05f, 4.5f, 1.42f, 0.03f, 2, GOLD);
        }
        m.mat(Material.SATIN).box(-1.7f, 1.6f, -1.2f, 1.7f, 4.7f, -1.1f, 0xFFB9473F);
        m.mat(Material.LACQUER).roundedBox(-2.17f, 4.42f, -1.2f, 2.17f, 4.78f, 1.38f, 0.12f, 4, red);
        m.mat(Material.GOLD).roundedBox(-1.72f, 4.36f, 1.2f, 1.72f, 4.46f, 1.42f, 0.03f, 2, GOLD);
        m.mat(Material.GOLD).roundedBox(-1.72f, 1.7f, 1.2f, 1.72f, 1.8f, 1.42f, 0.03f, 2, GOLD);
        // The crown: an arch with room for the title.
        m.mat(Material.LACQUER).transformed(x -> x.translate(0, 4.7f, 0)).extrudeBevel(arch(1.85f, 1.0f), -0.55f, 0.95f, 0.07f, cream, 0xFFFFFFFF, red);
        // Coin tray.
        m.mat(Material.CHROME).roundedBox(-1.25f, 0.42f, 1.3f, 1.25f, 0.56f, 2.05f, 0.06f, 3, SILVER);
        m.mat(Material.CHROME).roundedBox(-1.25f, 0.42f, 1.97f, 1.25f, 0.78f, 2.07f, 0.045f, 3, SILVER);
        m.mat(Material.MATTE).roundedBox(-0.75f, 0.72f, 1.3f, 0.75f, 1.22f, 1.375f, 0.05f, 3, 0xFF7E2A25);
        m.mat(Material.CHROME).torusZ(1.45f, 1.0f, 1.37f, 0.16f, 0.035f, 24, 8, SILVER);
        m.mat(Material.CHROME).roundedBox(1.43f, 0.9f, 1.35f, 1.47f, 1.1f, 1.4f, 0.01f, 1, 0xFF6B7683);
        // Lever socket.
        m.mat(Material.CHROME).transformed(x -> x.translate(2.18f, 2.6f, 0.2f).rotateY(PI / 2)).cylinderZ(0, 0, 0, 0.22f, 0.26f, 28, SILVER);
    }

    private static float[][] arch(float w, float h) {
        int n = 22;
        float[][] o = new float[n + 3][];
        for (int i = 0; i <= n; i++) {
            float a = PI * i / n;
            o[i] = new float[]{cos(a) * w, 0.25f + sin(a) * h};
        }
        o[n + 1] = new float[]{-w, 0};
        o[n + 2] = new float[]{w, 0};
        return o;
    }

    @Override
    public float revealAt() {
        return STOP + 0.45f;
    }

    @Override
    public float halfWidth() {
        return 3.0f;
    }

    @Override
    public float height() {
        return 6.0f;
    }

    @Override
    public String caption() {
        return cast.count() > PANELS ? sampleCaption(0, "The names run past on the reel.") : "";
    }

    @Override
    protected void camera(StageView.Camera c, float aspect) {
        frame(c, aspect, 0.15f, 3.0f, halfWidth(), 3.0f, 0.35f);
        float in = smooth(phase(4.5f, STOP)) * (1 - smooth(phase(STOP + 0.4f, STOP + 1.3f)));
        c.eye.lerp(new org.joml.Vector3f(0.2f, 3.4f, c.eye.z * 0.66f), in);
        c.look.lerp(new org.joml.Vector3f(0, CY, 0), in);
        c.eye.x += 0.9f * sin(t * 0.3f) * (1 - in);
    }

    /** Panels gone past by {@code time}. The last one falls just over the line and settles back. */
    private float at(float time) {
        float x = clamp((time - START) / (STOP - START));
        float e = 1 - (float) Math.pow(1 - x, 3.0);
        float over = time > STOP - 0.1f ? 0.16f * (float) Math.exp(-(time - STOP + 0.1f) * 9) * sin((time - STOP + 0.1f) * 22) : 0;
        return endStep * e + over;
    }

    @Override
    protected void update(float dt) {
        turn = at(t);
        int step = (int) Math.floor(turn + 0.5f);
        if (step != lastStep) {
            lastStep = step;
            sound(Synth.Sfx.TICK, 0.75f + 0.5f * clamp((STOP - t) / 7), 0.8f);
        }
        if (passed(0.45f)) {
            sound(Synth.Sfx.CREAK, 1.3f, 0.5f);
        }
        if (passed(0.95f)) {
            sound(Synth.Sfx.THUD, 1.5f, 0.6f);
            sound(Synth.Sfx.REEL, 1f, 0.6f);
        }
        if (passed(STOP)) {
            sound(Synth.Sfx.THUD, 1.8f, 0.7f);
        }
        if (t > STOP + 0.6f && t < STOP + 4.2f && coins.size() < 90 && (int) (t * 26) != (int) ((t - dt) * 26)) {
            coins.add(new float[]{(rnd.nextFloat() - 0.5f) * 0.9f, 0.98f, 1.4f, (rnd.nextFloat() - 0.5f) * 1.5f, 0.6f + rnd.nextFloat(), 1.0f + rnd.nextFloat() * 1.8f, rnd.nextFloat() * 6, 9 + rnd.nextFloat() * 8, 0});
            if (coins.size() % 3 == 0) {
                sound(Synth.Sfx.COIN, vary(0.15f), 0.45f);
            }
        }
        for (float[] c : coins) {
            if (c[8] > 0) {
                continue;
            }
            c[4] -= 9 * dt;
            c[0] += c[3] * dt;
            c[1] += c[4] * dt;
            c[2] += c[5] * dt;
            c[6] += c[7] * dt;
            boolean tray = Math.abs(c[0]) < 1.2f && c[2] < 1.95f;
            float floor = tray ? 0.6f : 0.03f;
            if (c[1] < floor && c[4] < 0) {
                c[1] = floor;
                c[4] *= -0.42f;
                c[3] *= 0.6f;
                c[5] *= 0.6f;
                if (Math.abs(c[4]) < 0.5f) {
                    c[8] = 1;
                    c[6] = 0;
                }
            }
        }
    }

    private Entry entry(int panel) {
        if (panel == endStep) {
            return cast.winner;
        }
        return strip.isEmpty() ? cast.winner : strip.get(Math.floorMod(panel, strip.size()));
    }

    @Override
    protected void draw(Stage s) {
        s.shadow(0, 0.012f, 0.2f, 2.9f, 1.9f, 0.36f);
        CABINET.draw(s.solid());
        boolean won = revealed();
        // The reel turns down towards us: panel k faces front when turn == k.
        float each = 2 * PI / PANELS;
        int near = Math.round(turn);
        for (int k = near - 4; k <= near + 4; k++) {
            float a = (k - turn) * each;
            if (Math.abs(a) > PI * 0.62f) {
                continue;
            }
            Entry e = entry(k);
            boolean me = won && k == endStep;
            s.push().move(0, CY, 0).rotX(-a).move(0, 0, R);
            float half = R * (float) Math.tan(each / 2);
            int base = Math.floorMod(k, 2) == 0 ? 0xFFFFFDF7 : 0xFFEAF6FF;
            float glow = me ? 0.5f + 0.5f * sin((t - revealAt()) * 7) : 0;
            s.solid().mat(Material.SATIN).roundedBox(-HALF, -half * 0.985f, -0.1f, HALF, half * 0.985f, 0, 0.035f, 2, me ? Colors.lerp(0xFFFFE08A, 0xFFFFF3C8, glow) : base);
            token(s, e, -HALF + 0.38f, 0, 0.004f, 0.22f, true);
            float size = Stage.fitSize(e.name(), 0.2f, Weight.BOLD, HALF * 2 - 1.0f);
            s.text(e.name(), -HALF + 0.74f, 0, 0.004f, size, Weight.BOLD, INK, 0);
            s.pop();
        }
        // The axle.
        s.solid().mat(Material.STEEL).transformed(x -> x.translate(0, CY, 0).rotateY(PI / 2)).cylinderZ(0, 0, -1.7f, 1.7f, 0.2f, 20, SILVER);
        // Pointers on both sides of the winning line.
        for (int k = -1; k <= 1; k += 2) {
            float push = won ? 0.05f * sin((t - revealAt()) * 9) : 0;
            s.solid().mat(Material.LACQUER).extrudeBevel(new float[][]{{k * (1.74f - push), CY + 0.2f}, {k * (1.74f - push), CY - 0.2f}, {k * (1.42f - push), CY}}, 1.42f, 1.54f, 0.03f,
                    palette(0), Colors.brighten(palette(0), 0.35f), Colors.darken(palette(0), 0.15f));
        }
        s.clear().mat(Material.GEM).box(-1.66f, 1.78f, 1.40f, 1.66f, 4.4f, 1.41f, 0x12FFFFFF);
        s.text("GIVEAWAY", 0, 5.14f, 0.955f, 0.27f, Weight.BOLD, 0xFFFF6257, 0.5f);
        for (int i = 0; i < 13; i++) {
            float a = PI * (i + 0.5f) / 13, x = cos(a) * 1.72f, y = 4.95f + sin(a) * 0.88f;
            boolean on = won ? ((int) (t * 8) + i) % 2 == 0 : Math.floorMod(i - (int) (t * (t > START && t < STOP ? 14 : 5)), 4) == 0;
            s.solid().mat(on ? Material.GLOW : Material.PLASTIC).sphere(x, y, 0.97f, 0.062f, 8, on ? 0xFFFFE9A8 : 0xFFFFCB7A);
            if (on) {
                s.spark(x, y, 1.05f, 0.22f, 0x88FFD98A);
            }
        }
        // The lever.
        float pull = smooth(phase(0.35f, 0.95f)) * (1 - back(phase(1.0f, 1.5f)));
        s.push().move(2.44f, 2.6f, 0.2f).rotX(pull * 1.35f);
        s.solid().mat(Material.CHROME).capsule(0, 0, 0, 0, 1.35f, 0, 0.07f, 14, SILVER);
        s.solid().mat(Material.LACQUER).sphere(0, 1.5f, 0, 0.23f, 22, 0xFFFFC83D);
        s.pop();
        for (float[] c : coins) {
            s.push().move(c[0], c[1], c[2]).rotX(c[8] > 0 ? 0 : c[6]).rotZ(c[8] > 0 ? 0 : c[6] * 0.4f);
            s.solid().mat(Material.GOLD).cylinder(0, -0.022f, 0.022f, 0, 0.13f, 18, GOLD);
            s.pop();
        }
    }
}
