package dev.aqua.client.stream.show;

import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.giveaway.Entry;

import java.util.ArrayList;
import java.util.List;

/** Pillow fight on a floating island: everyone hops about until one bean is left standing. */
final class BattleScene extends Scene {
    private static final int MOST = 12;
    private static final float START = 1.5f, END = 11.0f, FLOOR = 1.15f, RADIUS = 3.1f;

    private static final class Bean {
        Entry who;
        float x, z, vx, vz, face, hop, swing = 9, out = -1, outX, outZ, spin, hit;
        /** When it is knocked off, or never. */
        float at = Float.MAX_VALUE;
        Bean by;
    }

    private final List<Bean> beans = new ArrayList<>();
    private final List<float[]> fluff = new ArrayList<>();
    private Bean winner;
    private final float shrinkEnd = END;

    BattleScene(Cast cast, long seed) {
        super(cast, seed);
        List<Entry> people = cast.sample(MOST, rnd);
        int n = people.size();
        for (int i = 0; i < n; i++) {
            Bean b = new Bean();
            b.who = people.get(i);
            float a = 2 * PI * i / n;
            b.x = cos(a) * 2.2f;
            b.z = sin(a) * 1.7f;
            b.face = rnd.nextFloat() * 6;
            b.hop = rnd.nextFloat() * 6;
            beans.add(b);
            if (b.who.key().equals(cast.winner.key())) {
                winner = b;
            }
        }
        List<Bean> losers = new ArrayList<>(beans);
        losers.remove(winner);
        java.util.Collections.shuffle(losers, rnd);
        // Quick at first; the last two take their time.
        int k = losers.size();
        for (int i = 0; i < k; i++) {
            float x = k == 1 ? 1 : (float) i / (k - 1);
            losers.get(i).at = START + 0.7f + (END - START - 0.7f) * (float) Math.pow(x, 1.25);
        }
    }

    @Override
    public float revealAt() {
        return END + 0.9f;
    }

    @Override
    public float halfWidth() {
        return 4.2f;
    }

    @Override
    public float height() {
        return 5.4f;
    }

    @Override
    protected float pictureAt() {
        return 3.2f;
    }

    @Override
    public String caption() {
        return sampleCaption(MOST, MOST + " of them fight; the winner was drawn from everyone.");
    }

    private int standing() {
        int n = 0;
        for (Bean b : beans) {
            if (b.out < 0) {
                n++;
            }
        }
        return n;
    }

    /** The island gets smaller as people leave. */
    private float radius() {
        return mix(RADIUS, 2.0f, smooth(phase(START + 1, shrinkEnd)));
    }

    @Override
    protected void update(float dt) {
        float r = radius();
        for (Bean b : beans) {
            b.swing += dt;
            b.hit = Math.max(0, b.hit - dt * 3);
            b.hop += dt * (b.out < 0 ? 7 + 1.5f * sin(b.face) : 0);
            if (b.out >= 0) {
                b.out += dt;
                continue;
            }
            // Whoever is next gets a hitter who runs up to them.
            if (b.by == null && t > b.at - 0.8f) {
                float best = Float.MAX_VALUE;
                for (Bean o : beans) {
                    if (o != b && o.out < 0 && (o == winner || o.at > b.at)) {
                        float d = (o.x - b.x) * (o.x - b.x) + (o.z - b.z) * (o.z - b.z);
                        if (d < best) {
                            best = d;
                            b.by = o;
                        }
                    }
                }
            }
            float tx = cos(t * 0.5f + b.hop * 0.05f + beans.indexOf(b)) * r * 0.62f, tz = sin(t * 0.63f + beans.indexOf(b) * 1.7f) * r * 0.5f;
            if (t < START) {
                tx = b.x;
                tz = b.z;
            }
            for (Bean o : beans) {
                if (o.by == b && o.out < 0) {
                    // Close in on the target, a pillow's length away.
                    float dx = o.x - b.x, dz = o.z - b.z, d = Math.max(0.01f, (float) Math.hypot(dx, dz));
                    tx = o.x - dx / d * 0.62f;
                    tz = o.z - dz / d * 0.62f;
                    b.face = turn(b.face, (float) Math.atan2(dx, dz), dt * 12);
                    if (t > o.at - 0.16f && b.swing > 0.5f) {
                        b.swing = 0;
                    }
                }
            }
            if (b == winner && standing() == 1) {
                tx = 0;
                tz = 0.3f;
                b.face = turn(b.face, 0, dt * 8);
            }
            float quick = b.by != null || hunting(b) ? 9 : 2.2f;
            b.vx += ((tx - b.x) * quick - b.vx * 4) * dt * 2.2f;
            b.vz += ((tz - b.z) * quick - b.vz * 4) * dt * 2.2f;
            for (Bean o : beans) {
                if (o != b && o.out < 0) {
                    float dx = b.x - o.x, dz = b.z - o.z, d = (float) Math.hypot(dx, dz);
                    if (d < 0.6f && d > 0.001f) {
                        b.vx += dx / d * (0.6f - d) * 40 * dt;
                        b.vz += dz / d * (0.6f - d) * 40 * dt;
                    }
                }
            }
            b.x += b.vx * dt;
            b.z += b.vz * dt;
            float far = (float) Math.hypot(b.x, b.z);
            if (far > r - 0.35f) {
                b.x *= (r - 0.35f) / far;
                b.z *= (r - 0.35f) / far;
            }
            if (!hunting(b) && Math.hypot(b.vx, b.vz) > 0.15 && !(b == winner && standing() == 1)) {
                b.face = turn(b.face, (float) Math.atan2(b.vx, b.vz), dt * 5);
            }
            if (t >= b.at) {
                knock(b);
            }
        }
        for (float[] f : fluff) {
            f[3] *= 1 - 2.2f * dt;
            f[5] *= 1 - 2.2f * dt;
            f[4] = Math.max(-0.7f, f[4] - 4 * dt);
            f[0] += (f[3] + 0.3f * sin(t * 3 + f[6])) * dt;
            f[1] += f[4] * dt;
            f[2] += f[5] * dt;
            f[7] -= dt;
        }
        fluff.removeIf(f -> f[7] <= 0);
        if (passed(START - 0.05f)) {
            sound(Synth.Sfx.DING, 1.4f, 0.8f);
        }
        if (passed(END + 0.35f)) {
            sound(Synth.Sfx.BOING, 1.2f, 0.6f);
        }
    }

    private boolean hunting(Bean b) {
        for (Bean o : beans) {
            if (o.by == b && o.out < 0) {
                return true;
            }
        }
        return false;
    }

    private void knock(Bean b) {
        float dx = b.by == null ? b.x : b.x - b.by.x, dz = b.by == null ? b.z : b.z - b.by.z, d = Math.max(0.05f, (float) Math.hypot(dx, dz));
        b.out = 0;
        b.outX = dx / d * 4.2f;
        b.outZ = dz / d * 2.2f + 0.8f;
        b.spin = rnd.nextBoolean() ? 9 : -9;
        for (int i = 0; i < 12; i++) {
            fluff.add(new float[]{b.x, FLOOR + 0.6f, b.z, (float) rnd.nextGaussian() * 1.6f, 1 + rnd.nextFloat() * 2, (float) rnd.nextGaussian(), rnd.nextFloat() * 6, 1.4f + rnd.nextFloat()});
        }
        sound(Synth.Sfx.THUD, 1.5f * vary(0.15f), 0.9f);
        sound(Synth.Sfx.FALL, 1.3f * vary(0.2f), 0.4f);
        sound(Synth.Sfx.BOING, 1.2f * vary(0.2f), 0.35f);
    }

    private static float turn(float a, float to, float k) {
        float d = (float) Math.IEEEremainder(to - a, 2 * PI);
        return a + d * Math.min(1, k);
    }

    @Override
    protected void camera(StageView.Camera c, float aspect) {
        frame(c, aspect, 0, 2.2f, halfWidth(), 2.6f, 2.1f);
        float in = smooth(phase(END - 1.8f, END + 0.6f));
        c.eye.lerp(new org.joml.Vector3f(0, 3.6f, c.eye.z * 0.68f), in);
        c.look.lerp(new org.joml.Vector3f(0, 2.0f, 0), in);
        c.eye.x += 1.4f * sin(t * 0.25f) * (1 - in);
    }

    @Override
    protected void draw(Stage s) {
        float r = radius();
        s.shadow(0, 0.012f, 0, r * 1.05f, r * 0.85f, 0.32f);
        // A cake of an island: grass, soil, pebbles.
        float bob = 0.05f * sin(t * 1.1f);
        s.push().move(0, bob, 0);
        Mesh m = s.solid();
        m.mat(Material.CLOTH).lathe(0, 0, new float[][]{{0, FLOOR}, {r * 0.93f, FLOOR}, {r * 0.985f, FLOOR - 0.04f}, {r, FLOOR - 0.12f}, {r * 0.98f, FLOOR - 0.24f}}, 60, 0xFF7ED36B);
        m.mat(Material.MATTE).lathe(0, 0, new float[][]{{r * 0.97f, FLOOR - 0.22f}, {r * 0.9f, FLOOR - 0.45f}, {r * 0.62f, FLOOR - 0.75f}, {r * 0.3f, FLOOR - 0.95f}, {0.02f, FLOOR - 1.02f}}, 40, 0xFFC68E5B);
        for (int i = 0; i < 24; i++) {
            float a = i * 2.4f, q = r * (0.35f + 0.55f * ((i * 7) % 10) / 10f);
            m.mat(Material.SATIN).cone(cos(a) * q, FLOOR, FLOOR + 0.12f, sin(a) * q, 0.025f, 5, 0xFF5DB850);
            if (i % 4 == 0) {
                m.mat(Material.SATIN).sphere(cos(a + 0.3f) * q, FLOOR + 0.05f, sin(a + 0.3f) * q, 0.04f, 8, i % 8 == 0 ? 0xFFFFFFFF : 0xFFFFD84D);
            }
        }
        boolean won = standing() == 1;
        if (won && t > END + 0.4f) {
            s.beam(winner.x, FLOOR, winner.z - 0.4f, 6.5f, 0.55f, 1.6f, 0x44FFE9A8, 0x00FFE9A8);
        }
        for (Bean b : beans) {
            bean(s, b, won);
        }
        for (float[] f : fluff) {
            s.push().move(f[0], f[1], f[2]).rotZ(f[6] + t * 2);
            s.solid().mat(Material.CLOTH).ellipsoid(0, 0, 0, 0.035f, 0.1f, 0.012f, 8, 0xFFFFFFFF);
            s.pop();
        }
        s.pop();
    }

    private void bean(Stage s, Bean b, boolean won) {
        float x = b.x, y = FLOOR, z = b.z, tip = 0;
        if (b.out >= 0) {
            if (b.out > 1.5f) {
                return;
            }
            x += b.outX * b.out;
            y += 4.6f * b.out - 6.5f * b.out * b.out;
            z += b.outZ * b.out;
            tip = b.spin * b.out;
        }
        boolean me = won && b == winner;
        float hop = b.out >= 0 ? 0 : me ? Math.abs(sin(t * 5.5f)) * 0.4f : t < START ? 0 : Math.abs(sin(b.hop)) * 0.16f;
        float in = back(phase(0.05f * beans.indexOf(b), 0.05f * beans.indexOf(b) + 0.45f));
        if (in <= 0.01f) {
            return;
        }
        int c = b.who.color(), dark = Colors.darken(c, 0.2f);
        float squash = b.out >= 0 ? 1 : 1 - 0.13f * (float) Math.pow(1 - Math.min(1, hop / 0.16f), 3) * (t < START ? 0.3f : 1);
        if (b.out < 0) {
            s.shadow(x, FLOOR + 0.012f, z, 0.32f, 0.28f, 0.42f - hop * 0.6f);
        }
        float big = me ? 1.25f : 1;
        s.push().move(x, y + hop + 0.02f, z).scale(in * big);
        s.push().move(0, 0.5f, 0).rotZ(tip).rotX(tip * 0.4f).move(0, -0.5f, 0).rotY(b.face).scale(1 / (float) Math.sqrt(squash), squash, 1 / (float) Math.sqrt(squash));
        Mesh m = s.solid();
        m.mat(Material.PLASTIC).capsule(0, 0.36f, 0, 0, 0.7f, 0, 0.27f, 24, c);
        m.mat(Material.PLASTIC).ellipsoid(0, 0.38f, 0.08f, 0.21f, 0.2f, 0.21f, 18, Colors.brighten(c, 0.35f));
        float step = b.out >= 0 ? t * 20 : b.hop;
        for (int k = -1; k <= 1; k += 2) {
            m.mat(Material.PLASTIC).ellipsoid(k * 0.12f, 0.06f + 0.04f * Math.max(0, sin(step + (k > 0 ? PI : 0))), 0.04f, 0.095f, 0.07f, 0.13f, 12, dark);
            m.mat(Material.PLASTIC).sphere(k * 0.095f, 0.77f, 0.215f, 0.068f, 12, 0xFFFFFFFF);
            if (b.out >= 0) {
                m.mat(Material.PLASTIC).sphere(k * 0.095f, 0.77f, 0.27f, 0.022f, 8, INK);
            } else {
                m.mat(Material.LACQUER).sphere(k * 0.095f, 0.77f, 0.255f, 0.036f, 10, INK);
            }
        }
        m.mat(Material.SATIN).ellipsoid(0, 0.65f, 0.255f, b.out >= 0 ? 0.045f : 0.05f, b.out >= 0 ? 0.05f : me ? 0.035f : 0.014f, 0.02f, 10, 0xFF7A2E2E);
        // Pillow in the right hand; the left arm balances.
        float sw = clamp(b.swing / 0.32f);
        float arm = me ? 2.6f + 0.25f * sin(t * 11) : b.swing < 0.32f ? mix(2.7f, 0.5f, smooth(sw)) : 0.95f + 0.1f * sin(b.hop);
        m.mat(Material.PLASTIC).capsule(-0.26f, 0.52f, 0, -0.38f, me ? 0.8f : 0.42f, 0.08f, 0.07f, 10, c);
        s.push().move(0.27f, 0.54f, 0).rotX(-arm);
        m = s.solid();
        m.mat(Material.PLASTIC).capsule(0, 0, 0, 0.04f, -0.2f, 0, 0.07f, 10, c);
        m.mat(Material.CLOTH).roundedBox(-0.13f, -0.72f, -0.09f, 0.21f, -0.22f, 0.09f, 0.085f, 4, 0xFFFDFEFF);
        m.mat(Material.CLOTH).box(-0.132f, -0.52f, -0.075f, 0.212f, -0.46f, 0.092f, palette(b.who.name().length()));
        s.pop();
        if (me) {
            m = s.solid();
            m.mat(Material.GOLD).lathe(0, 0, new float[][]{{0.17f, 0.95f}, {0.185f, 0.95f}, {0.2f, 1.06f}, {0.185f, 1.06f}}, 24, GOLD);
            for (int i = 0; i < 6; i++) {
                float a = i * PI / 3;
                m.mat(Material.GOLD).cone(cos(a) * 0.185f, 1.04f, 1.2f, sin(a) * 0.185f, 0.05f, 8, GOLD);
            }
        }
        s.pop();
        s.move(0, me ? 1.5f : 1.2f, 0);
        if (b.out < 0.5f) {
            float a = b.out < 0 ? 1 : 1 - b.out * 2;
            s.label(Stage.fit(b.who.name(), 0.115f, Weight.SEMIBOLD, 1.6f), 0.115f, Colors.fade(me ? 0xFF3A2500 : INK, a), Colors.fade(me ? 0xFFFFD66B : 0xF0FFFFFF, a));
        }
        s.pop();
    }
}
