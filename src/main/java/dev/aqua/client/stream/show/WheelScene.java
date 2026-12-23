package dev.aqua.client.stream.show;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.giveaway.Entry;

import java.util.ArrayList;
import java.util.List;

/**
 * A big prize wheel. Up to 40 people each get a slice of the same size; with more, the names on the
 * slices change on the far side as the wheel turns, so everyone streams past the pointer.
 */
final class WheelScene extends Scene {
    private static final int MOST = 40;
    private static final float R = 2.45f, CY = 3.25f, STOP = 8.6f, START = 0.7f;

    private final int slices;
    private final boolean streaming;
    /** Slice to person when all fit; the order they stream past otherwise. */
    private final List<Entry> order;
    private final int winSlice;
    private final float end;
    private final BakedMesh face;
    private float angle;
    private float flap;
    private float flapV;
    private int lastPeg;

    WheelScene(Cast cast, long seed) {
        super(cast, seed);
        streaming = cast.count() > MOST;
        List<Entry> people = cast.sample(streaming ? 1500 : MOST, rnd);
        if (streaming) {
            people.removeIf(e -> e.key().equals(cast.winner.key()));
            order = people;
            slices = 32;
            winSlice = rnd.nextInt(slices);
        } else {
            // A handful of people go round more than once: everyone equally often.
            order = new ArrayList<>(people);
            while (order.size() < 6) {
                order.addAll(people);
            }
            slices = order.size();
            List<Integer> mine = new ArrayList<>();
            for (int i = 0; i < slices; i++) {
                if (order.get(i).key().equals(cast.winner.key())) {
                    mine.add(i);
                }
            }
            winSlice = mine.get(rnd.nextInt(mine.size()));
        }
        float step = 2 * PI / slices;
        // Slice i is centred at angle i * step; the pointer is at the top. Never stops closer than 12% to a line.
        end = 2 * PI * 7 - winSlice * step + (rnd.nextFloat() - 0.5f) * step * 0.76f;
        face = BakedMesh.of(this::build);
    }

    private void build(Mesh m) {
        float step = 2 * PI / slices;
        int arc = Math.max(2, 96 / slices);
        for (int i = 0; i < slices; i++) {
            int c = color(i);
            float a0 = PI / 2 - (i + 0.5f) * step;
            m.mat(Material.PLASTIC).surface(1, arc, (u, v) -> u < 0.5f ? Colors.brighten(c, 0.12f) : c, (u, v, o) -> {
                float a = a0 + v * step, r = 0.5f + (R - 0.5f) * u;
                o.set(cos(a) * r, sin(a) * r, 0.02f + 0.05f * (1 - u));
            });
        }
        for (int i = 0; i < slices; i++) {
            float a = PI / 2 - (i + 0.5f) * step;
            float w = slices > 24 ? 0.008f : 0.014f;
            m.mat(Material.SATIN).transformed(x -> x.rotateZ(a)).box(0.5f, -w, 0.03f, R, w, 0.085f, WHITE);
            m.mat(Material.CHROME).sphere(cos(a) * (R + 0.14f), sin(a) * (R + 0.14f), 0.16f, slices > 24 ? 0.035f : 0.05f, 8, SILVER);
        }
        // Back plate and rim.
        m.mat(Material.SATIN).cylinderZ(0, 0, -0.16f, 0.0f, R + 0.1f, 72, 0xFFE4EBF1);
        m.mat(Material.LACQUER).torusZ(0, 0, 0.02f, R + 0.14f, 0.15f, 88, 16, 0xFFF9FBFD);
        m.mat(Material.GOLD).torusZ(0, 0, 0.12f, R + 0.005f, 0.035f, 88, 10, GOLD);
        m.mat(Material.GOLD).torusZ(0, 0, 0.11f, 0.54f, 0.05f, 48, 10, GOLD);
    }

    private int color(int i) {
        int c = i % PALETTE.length;
        // The last slice must not match the first.
        if (i == slices - 1 && c == 0) {
            c = 3;
        }
        return PALETTE[c];
    }

    @Override
    public float revealAt() {
        return STOP + 0.35f;
    }

    @Override
    public float halfWidth() {
        return 3.1f;
    }

    @Override
    public float height() {
        return 6.3f;
    }

    @Override
    public String caption() {
        return streaming ? sampleCaption(slices, "New names come round as the wheel turns.") : "";
    }

    private float angleAt(float time) {
        float x = clamp((time - START) / (STOP - START));
        if (time < START) {
            // A small swing back before it goes.
            return -0.10f * sin(clamp(time / START) * PI);
        }
        float e = 1 - (float) Math.pow(1 - x, 3.1);
        // Starts from rest rather than with a jerk.
        float soft = x < 0.08f ? x / 0.08f : 1;
        return end * e * (0.6f + 0.4f * soft);
    }

    @Override
    protected void update(float dt) {
        angle = angleAt(t);
        float step = 2 * PI / slices;
        int peg = (int) Math.floor(angle / step + 0.5f);
        if (peg != lastPeg) {
            lastPeg = peg;
            flapV = -9f;
            float slow = clamp((t - 3) / 5);
            sound(Synth.Sfx.WOOD, 1.25f - 0.35f * slow, 0.35f + 0.5f * slow);
        }
        flapV += (-260 * flap - 17 * flapV) * dt;
        flap = Math.max(-0.75f, Math.min(0.3f, flap + flapV * dt * 1.6f));
        if (passed(0.35f)) {
            sound(Synth.Sfx.WHOOSH, 0.8f, 0.7f);
        }
    }

    private Entry at(int slice) {
        if (!streaming) {
            return order.get(slice);
        }
        float step = 2 * PI / slices;
        // How often this slice has been at the bottom, now and by the end.
        int pass = (int) Math.floor((angle + slice * step + PI) / (2 * PI));
        int last = (int) Math.floor((end + slice * step + PI) / (2 * PI));
        if (slice == winSlice && pass >= last) {
            return cast.winner;
        }
        return order.get(Math.floorMod(slice + pass * slices, order.size()));
    }

    @Override
    protected void camera(StageView.Camera c, float aspect) {
        frame(c, aspect, 0, 3.2f, halfWidth(), 3.2f, 0.25f);
        // Leans in on the pointer for the last, slow clicks, then back out for the winner.
        float in = smooth(phase(4.8f, 8.2f)) * (1 - smooth(phase(STOP + 0.3f, STOP + 1.3f)));
        c.eye.lerp(new org.joml.Vector3f(0.5f, 4.9f, c.eye.z * 0.56f), in);
        c.look.lerp(new org.joml.Vector3f(0, 4.5f, 0), in);
        c.eye.x += 0.5f * sin(t * 0.35f) * (1 - in);
    }

    @Override
    protected void draw(Stage s) {
        float step = 2 * PI / slices;
        s.shadow(0, 0.012f, 0.1f, 2.3f, 0.9f, 0.34f);
        Mesh m = s.solid();
        // Stand: two legs, a foot and the axle.
        for (int k = -1; k <= 1; k += 2) {
            m.mat(Material.LACQUER).capsule(k * 1.55f, 0.16f, -0.55f, k * 0.12f, CY, -0.42f, 0.13f, 14, 0xFFF4F8FB);
        }
        m.mat(Material.LACQUER).capsule(-1.9f, 0.14f, -0.5f, 1.9f, 0.14f, -0.5f, 0.14f, 14, 0xFFF4F8FB);
        for (int k = -1; k <= 1; k += 2) {
            m.mat(Material.LACQUER).capsule(k * 1.75f, 0.14f, -0.9f, k * 1.75f, 0.14f, 0.55f, 0.13f, 14, palette(0));
        }
        m.mat(Material.STEEL).cylinderZ(0, CY, -0.6f, 0.05f, 0.16f, 20, SILVER);

        s.push().move(0, CY, 0).rotZ(-angle);
        face.draw(s.solid());
        // Names, along each slice from the rim inwards.
        float cap = Math.min(0.2f, step * R * 0.42f);
        boolean won = revealed();
        float pulse = won ? 0.5f + 0.5f * sin((t - revealAt()) * 6) : 0;
        for (int i = 0; i < slices; i++) {
            Entry e = at(i);
            s.push().rotZ(PI / 2 - i * step);
            boolean me = won && i == winSlice;
            float room = R - 0.72f;
            float size = Stage.fitSize(e.name(), cap, Weight.BOLD, room * 1.5f);
            String name = Stage.fit(e.name(), size, Weight.BOLD, room);
            int ink = color(i) == PALETTE[2] ? 0xFF4A3300 : 0xFFFFFFFF;
            s.text(name, R - 0.13f, 0, 0.075f, size, Weight.BOLD, won && !me ? Colors.fade(ink, 0.55f) : ink, 1f);
            s.pop();
        }
        // Bulbs round the rim chase each other and all flash at the end.
        int bulbs = 28;
        for (int i = 0; i < bulbs; i++) {
            float a = 2 * PI * (i + 0.5f) / bulbs + angle;
            boolean on = won ? ((int) (t * 7) + i) % 2 == 0 : Math.floorMod(i - (int) (t * 9), 4) == 0;
            float x = cos(a) * (R + 0.14f), y = sin(a) * (R + 0.14f);
            // Drawn in the turning space but standing still.
            s.solid().mat(on ? Material.GLOW : Material.PLASTIC).sphere(x, y, 0.15f, 0.055f, 8, on ? 0xFFFFE9A8 : 0xFFFFDFA0);
            if (on) {
                s.spark(x, y, 0.24f, 0.2f, 0x88FFD98A);
            }
        }
        // Hub with the prize, or a star of gold.
        s.solid().mat(Material.LACQUER).ellipsoid(0, 0, 0.05f, 0.5f, 0.5f, 0.2f, 28, WHITE);
        s.pop();
        s.push().move(0, CY, 0.36f);
        if (!cast.prize.isEmpty()) {
            s.rotY(sin(t * 1.3f) * 0.5f).scale(0.62f);
            s.item(cast.prize);
        } else {
            s.solid().mat(Material.GOLD).extrudeBevel(star(0.3f, 0.14f, 5), -0.06f, 0.06f, 0.025f, GOLD, Colors.brighten(GOLD, 0.3f), Colors.darken(GOLD, 0.2f));
        }
        s.pop();
        if (won) {
            float a0 = -step / 2, a1 = step / 2;
            s.push().move(0, CY, 0.11f).rotZ(-angle - winSlice * step + PI / 2);
            Mesh g = s.glow();
            int seg = 10;
            for (int i = 0; i < seg; i++) {
                float b0 = mix(a0, a1, (float) i / seg), b1 = mix(a0, a1, (i + 1f) / seg);
                int c = Colors.withAlpha(0xFFFFF2C4, 0.10f + 0.22f * pulse);
                g.quad(cos(b0) * 0.55f, sin(b0) * 0.55f, 0, cos(b0) * R, sin(b0) * R, 0, cos(b1) * R, sin(b1) * R, 0, cos(b1) * 0.55f, sin(b1) * 0.55f, 0, c, 1f);
            }
            s.pop();
        }
        // Pointer: a springy flapper the pegs push aside.
        s.push().move(0, CY + R + 0.62f, 0.2f).rotZ(flap);
        s.solid().mat(Material.LACQUER).extrudeBevel(new float[][]{{0, -0.66f}, {0.075f, -0.5f}, {0.2f, -0.05f}, {0.21f, 0.06f}, {0.13f, 0.18f}, {0, 0.22f}, {-0.13f, 0.18f},
                {-0.21f, 0.06f}, {-0.2f, -0.05f}, {-0.075f, -0.5f}}, -0.06f, 0.08f, 0.03f, 0xFFFF4D4D, 0xFFFF8A80, 0xFFD93636);
        s.solid().mat(Material.CHROME).sphere(0, 0.02f, 0.09f, 0.075f, 14, SILVER);
        s.pop();
        s.solid().mat(Material.LACQUER).capsule(0, CY + R + 0.62f, -0.28f, 0, CY + R + 0.62f, 0.12f, 0.09f, 12, 0xFFF4F8FB);
        s.solid().mat(Material.LACQUER).capsule(0, CY, -0.42f, 0, CY + R + 0.62f, -0.3f, 0.1f, 12, 0xFFF4F8FB);
    }

    static float[][] star(float r, float inner, int points) {
        float[][] o = new float[points * 2][];
        for (int i = 0; i < points * 2; i++) {
            float a = PI / 2 + PI * i / points, k = i % 2 == 0 ? r : inner;
            o[i] = new float[]{cos(a) * k, sin(a) * k};
        }
        return o;
    }
}
