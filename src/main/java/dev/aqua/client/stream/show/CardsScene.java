package dev.aqua.client.stream.show;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.giveaway.Entry;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/** Name cards are laid out, gathered, shuffled and fanned; a light runs over the fan and one card is turned. */
final class CardsScene extends Scene {
    private static final int MOST = 24, FAN = 11;
    private static final float W = 0.86f, H = 1.22f;
    private static final float GATHER = 2.3f, SHUFFLE = 3.5f, SPREAD = 6.0f, HOP = 7.1f, CHOSEN = 9.9f, FLIP = 11.4f;

    private final List<Entry> people;
    private final int columns;
    /** The card in the fan that is turned over. */
    private final int pick;
    private final float[] hopAt;
    private int hop = -1;
    private int light;

    private static final BakedMesh CARD = BakedMesh.of(m -> {
        float[][] o = outline(W, H, 0.09f);
        m.mat(Material.SATIN).extrude(o, -0.008f, 0.008f, 0xFFFBFDFF, 0xFFE3EAF0);
    });
    private static final BakedMesh BACK = BakedMesh.of(m -> {
        // On -z, seen when the card is face down.
        m.mat(Material.PLASTIC).extrude(outline(W * 0.9f, H * 0.93f, 0.06f), -0.0105f, -0.006f, 0xFF2FA8F0, 0xFF2FA8F0);
        m.mat(Material.PLASTIC).extrude(outline(W * 0.8f, H * 0.86f, 0.05f), -0.0125f, -0.008f, 0xFF57BDF7, 0xFF57BDF7);
        for (int i = -2; i <= 2; i++) {
            for (int j = -3; j <= 3; j++) {
                if ((i + j & 1) == 0 && Math.abs(i) + Math.abs(j) > 1) {
                    float x = i * 0.145f, y = j * 0.15f, d = 0.04f;
                    m.mat(Material.SATIN).extrude(new float[][]{{x, y - d * 1.4f}, {x + d, y}, {x, y + d * 1.4f}, {x - d, y}}, -0.0145f, -0.0105f, 0xFFBFE6FF, 0xFFBFE6FF);
                }
            }
        }
        m.mat(Material.PLASTIC).cylinderZ(0, 0, -0.016f, -0.0105f, 0.17f, 28, 0xFFF7FBFE);
        m.mat(Material.GOLD).extrude(WheelScene.star(0.13f, 0.06f, 5), -0.02f, -0.0155f, GOLD, GOLD);
    });

    static float[][] outline(float w, float h, float r) {
        int seg = 5;
        float[][] o = new float[4 * (seg + 1)][];
        for (int i = 0; i < o.length; i++) {
            int q = i / (seg + 1);
            double a = Math.PI / 2 * (q + (double) (i % (seg + 1)) / seg);
            o[i] = new float[]{(q == 0 || q == 3 ? w / 2 - r : -w / 2 + r) + (float) Math.cos(a) * r, (q < 2 ? h / 2 - r : -h / 2 + r) + (float) Math.sin(a) * r};
        }
        return o;
    }

    CardsScene(Cast cast, long seed) {
        super(cast, seed);
        people = cast.sample(MOST, rnd);
        int n = people.size();
        columns = n <= 4 ? n : n <= 8 ? 4 : n <= 12 ? 6 : 8;
        pick = 2 + rnd.nextInt(FAN - 4);
        // The light's stops: quick at first, then slower and slower.
        int hops = 15;
        hopAt = new float[hops];
        float sum = 0;
        for (int i = 0; i < hops; i++) {
            sum += 0.07f + 0.33f * (float) Math.pow((double) i / hops, 2.4);
            hopAt[i] = sum;
        }
        for (int i = 0; i < hops; i++) {
            hopAt[i] = HOP + hopAt[i] / sum * (CHOSEN - 0.45f - HOP);
        }
    }

    @Override
    public float revealAt() {
        return FLIP + 0.35f;
    }

    @Override
    public float halfWidth() {
        return 4.2f;
    }

    @Override
    public float height() {
        return 5.2f;
    }

    @Override
    public String caption() {
        return sampleCaption(MOST, t < GATHER ? "These are " + MOST + " of them." : "");
    }

    @Override
    protected void camera(StageView.Camera c, float aspect) {
        frame(c, aspect, 0, 2.5f, halfWidth(), 2.5f, 0.75f);
        float in = smooth(phase(CHOSEN, FLIP));
        c.eye.lerp(new Vector3f(0, 2.9f, c.eye.z * 0.72f), in);
        c.look.lerp(new Vector3f(0, 2.75f, 0), in);
        c.eye.x += 0.4f * sin(t * 0.4f);
    }

    @Override
    protected void update(float dt) {
        int n = people.size();
        for (int i = 0; i < n; i++) {
            if (passed(0.1f + i * 0.045f)) {
                sound(Synth.Sfx.CARD, 1.1f + 0.02f * i, 0.4f);
            }
            if (passed(GATHER + i * 0.025f)) {
                sound(Synth.Sfx.CARD, 0.8f + 0.02f * i, 0.4f);
            }
        }
        for (int k = 0; k < 3; k++) {
            for (int i = 0; i < 9; i++) {
                if (passed(SHUFFLE + k * 0.8f + 0.28f + i * 0.035f)) {
                    sound(Synth.Sfx.CARD, 1.3f + 0.05f * i, 0.45f);
                }
            }
        }
        if (passed(SPREAD)) {
            sound(Synth.Sfx.WHOOSH, 1.15f, 0.6f);
        }
        for (int i = 0; i < hopAt.length; i++) {
            if (passed(hopAt[i])) {
                hop = i;
                // Never the same card twice in a row; the last stop is the chosen one.
                int next = i == hopAt.length - 1 ? pick : rnd.nextInt(FAN);
                if (next == light && i < hopAt.length - 1) {
                    next = (next + 3) % FAN;
                }
                if (i == hopAt.length - 2 && next == pick) {
                    next = pick + 1;
                }
                light = next;
                sound(Synth.Sfx.TICK, 1f, 0.7f);
            }
        }
        if (passed(CHOSEN)) {
            sound(Synth.Sfx.ROLL, 1.35f, 0.6f);
        }
        if (passed(FLIP)) {
            sound(Synth.Sfx.WHOOSH, 1.4f, 0.8f);
        }
    }

    private record Pose(Vector3f p, Quaternionf q, float s) {
        Pose to(Pose o, float k) {
            return new Pose(new Vector3f(p).lerp(o.p, k), new Quaternionf(q).slerp(o.q, k), s + (o.s - s) * k);
        }
    }

    private Pose grid(int i) {
        int n = people.size(), rows = (n + columns - 1) / columns;
        int row = i / columns, inRow = Math.min(columns, n - row * columns);
        float gap = 0.16f, k = Math.min(1.35f, Math.min(7.6f / (columns * (W + gap)), 4.6f / (rows * (H + gap))));
        float x = (i % columns - (inRow - 1) / 2f) * (W + gap) * k, y = 2.5f + ((rows - 1) / 2f - row) * (H + gap) * k;
        return new Pose(new Vector3f(x, y, 0), new Quaternionf().rotationY(sin(t * 1.4f + i) * 0.06f), k);
    }

    /** Place {@code i} of {@code n} in the deck: lying face down on the table, tilted to the audience. */
    private static Pose deck(float x, float level) {
        Quaternionf q = new Quaternionf().rotationX(-1.02f).rotateY(PI);
        return new Pose(new Vector3f(x, 1.25f, 0.6f).add(new Vector3f(0, 0, -1).rotate(q).mul(level * 0.03f)), q, 1.35f);
    }

    private Pose shuffle(int i, int n) {
        float k = (t - SHUFFLE) / 0.8f;
        float x = k - (float) Math.floor(k);
        if (k < 0 || k >= 3) {
            return deck(0, i);
        }
        boolean left = i % 2 == 0;
        float side = (left ? -1 : 1) * 1.05f;
        float apart = smooth(x / 0.28f), fall = smooth((x - 0.35f - 0.3f * i / n) / 0.22f);
        Pose half = deck(side, i / 2f);
        half.q.rotateZ((left ? 1 : -1) * 0.12f).rotateY((left ? 1 : -1) * 0.24f * (1 - fall));
        half.p.y += 0.25f * sin(clamp((x - 0.3f) / 0.5f) * PI);
        return deck(0, i).to(half, apart).to(deck(0, i), fall);
    }

    private Pose fan(int i, float lift) {
        float a = (i - (FAN - 1) / 2f) * 0.155f;
        float r = 4.5f + lift * 0.45f;
        Vector3f p = new Vector3f(sin(a) * r, -1.9f + cos(a) * r, 0.2f + i * -0.022f + lift * 0.12f);
        // The backs face the audience.
        return new Pose(p, new Quaternionf().rotationZ(-a).rotateX(-0.12f).rotateY(PI), 1.45f);
    }

    @Override
    protected void draw(Stage s) {
        // The table. Turned shapes close themselves with flat lids: those stay below the cloth.
        Mesh m = s.solid();
        m.mat(Material.CLOTH).lathe(0, 0.2f, new float[][]{{3.75f, 0.3f}, {0, 0.3f}}, 64, 0xFF39B98F);
        m.mat(Material.LACQUER).lathe(0, 0.2f, new float[][]{{3.72f, 0.24f}, {3.72f, 0.3f}, {3.78f, 0.38f}, {3.9f, 0.4f}, {4.02f, 0.36f}, {4.06f, 0.26f}, {4.0f, 0.12f}, {3.8f, 0.06f}, {0, 0.06f}}, 64, 0xFFF3E6D2);
        m.mat(Material.GOLD).lathe(0, 0.2f, new float[][]{{4.0f, 0.23f}, {4.04f, 0.3f}, {4.09f, 0.26f}, {4.04f, 0.22f}}, 64, GOLD);
        s.shadow(0, 0.012f, 0.3f, 3.6f, 3.0f, 0.3f);
        int n = people.size();
        if (t < SPREAD) {
            s.shadow(0, 0.51f, 0.9f, 1.2f, 0.9f, 0.5f * smooth(phase(GATHER, GATHER + 0.8f)));
            for (int i = 0; i < n; i++) {
                float in = phase(0.1f + i * 0.045f, 0.55f + i * 0.045f);
                float go = smooth(phase(GATHER + i * 0.025f, GATHER + 0.55f + i * 0.025f));
                Pose g = grid(i);
                Pose p = go <= 0 ? g : t < SHUFFLE ? g.to(deck(0, i), go) : shuffle(i, n);
                if (go > 0 && go < 1) {
                    p.p.z += 1.1f * sin(go * PI);
                }
                float pop = back(in);
                if (in <= 0) {
                    continue;
                }
                card(s, p, pop, go < 0.6f ? people.get(i) : null, 0);
            }
            // A deck is thicker than two dozen cards.
            if (t >= SHUFFLE && t < SPREAD && (t - SHUFFLE) / 0.8f >= 3) {
                for (int i = n; i < 24; i++) {
                    card(s, deck(0, i), 1, null, 0);
                }
            }
            return;
        }
        float spread = smooth(phase(SPREAD, SPREAD + 0.9f));
        float up = smooth(phase(CHOSEN, CHOSEN + 0.9f));
        float flip = smooth(phase(FLIP, FLIP + 0.7f));
        float away = smooth(phase(CHOSEN + 0.2f, CHOSEN + 1.2f));
        for (int i = 0; i < FAN; i++) {
            boolean me = i == pick;
            float lift = hop >= 0 && light == i ? 1 : 0;
            if (hop >= 0 && lift == 0) {
                lift = 0;
            }
            Pose p = deck(0, i).to(fan(i, me ? Math.max(lift, up) : lift * (1 - up)), spread);
            if (!me) {
                // The others sink back towards the table.
                p.p.y -= away * 1.5f;
                p.p.z -= away * 1.6f;
                card(s, p, 1, null, 0);
                continue;
            }
            Quaternionf q = new Quaternionf().rotationY(PI * (1 - flip) + 0.12f * sin(t * 1.7f)).rotateZ(0.03f * sin(t * 1.1f));
            Pose front = new Pose(new Vector3f(0, 2.75f + 0.05f * sin(t * 2), 2.2f), q, 2.0f + 0.35f * sin(flip * PI));
            Pose now = p.to(front, up);
            if (up >= 1) {
                now = front;
            }
            card(s, now, 1, cast.winner, up);
            if (up > 0) {
                s.spark(now.p.x, now.p.y, now.p.z - 0.3f, 3.0f * up, Colors.withAlpha(0xFFFFE6A0, 0.30f + 0.25f * flip));
            }
        }
        if (hop >= 0 && up <= 0) {
            Pose p = fan(light, 1);
            s.spark(p.p.x, p.p.y, 0.8f, 1.5f, 0x66FFF0B8);
        }
    }

    private void card(Stage s, Pose p, float pop, Entry e, float gold) {
        s.push().move(p.p.x, p.p.y, p.p.z);
        s.ms.multiply(p.q);
        s.scale(p.s * pop);
        CARD.draw(s.solid());
        BACK.draw(s.solid());
        if (e != null) {
            if (gold > 0) {
                s.solid().mat(Material.GOLD).extrude(outline(W * 0.93f, H * 0.95f, 0.07f), 0.0082f, 0.0092f, GOLD, GOLD);
                s.solid().mat(Material.SATIN).extrude(outline(W * 0.88f, H * 0.915f, 0.055f), 0.0092f, 0.0102f, WHITE, WHITE);
            }
            token(s, e, 0, 0.16f, 0.013f, 0.24f, true);
            float size = Stage.fitSize(e.name(), 0.085f, Weight.BOLD, W * 1.15f);
            s.text(Stage.fit(e.name(), size, Weight.BOLD, W * 0.84f), 0, -0.24f, 0.013f, size, Weight.BOLD, INK, 0.5f);
            s.text(e.platform().label, 0, -0.38f, 0.013f, 0.045f, Weight.MEDIUM, 0xFF6B7B8D, 0.5f);
            int c = e.color();
            for (int k = -1; k <= 1; k += 2) {
                s.push().move(k * -W * 0.36f, k * H * 0.40f, 0.013f).rotZ(k < 0 ? PI : 0);
                s.text(e.initial(), 0, 0, 0, 0.075f, Weight.BOLD, c, 0.5f);
                s.pop();
            }
        }
        s.pop();
    }
}
