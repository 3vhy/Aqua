package dev.aqua.client.stream.show;

import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.giveaway.Entry;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * One draw animation. The winner is known before it starts ({@link Cast#winner}); a scene only decides
 * how to get there. Scenes stand on y = 0, centred on x = 0, and face +z.
 */
public abstract class Scene {
    /** Who is in the draw, and who won it. */
    public static final class Cast {
        public final Entry winner;
        public final List<Entry> pool;
        public final ItemStack prize;

        public Cast(Entry winner, List<Entry> pool, ItemStack prize) {
            this.winner = winner;
            this.pool = pool;
            this.prize = prize;
        }

        public int count() {
            return pool.size();
        }

        /** Up to {@code max} different people in random order, always including the winner. */
        public List<Entry> sample(int max, Random r) {
            List<Entry> out = new ArrayList<>(max);
            out.add(winner);
            if (pool.size() <= max) {
                for (Entry e : pool) {
                    if (!e.key().equals(winner.key())) {
                        out.add(e);
                    }
                }
            } else {
                java.util.Set<Integer> used = new java.util.HashSet<>();
                while (out.size() < max && used.size() < pool.size()) {
                    int i = r.nextInt(pool.size());
                    if (used.add(i) && !pool.get(i).key().equals(winner.key())) {
                        out.add(pool.get(i));
                    }
                }
            }
            Collections.shuffle(out, r);
            return out;
        }
    }

    /** Clear, cheerful colours that go with the glass: no purple, no black. */
    static final int[] PALETTE = {0xFF38B6FF, 0xFFFF6F61, 0xFFFFC83D, 0xFF3ED6A3, 0xFFFF9340, 0xFF5B8DEF, 0xFFFF7FAE, 0xFF22C7C7};
    static final int WHITE = 0xFFF7FAFD, INK = 0xFF1C2733, GOLD = 0xFFFFCF5A, SILVER = 0xFFD5DEE8;

    protected final Cast cast;
    protected final Random rnd;
    /** Seconds since the start (of the animation, not the clock). */
    protected float t;
    private float before;
    /** Sounds are off while an animation is skipped. */
    private boolean quiet;
    final Confetti confetti = new Confetti();

    protected Scene(Cast cast, long seed) {
        this.cast = cast;
        this.rnd = new Random(seed);
    }

    /** When the winner can be seen. */
    public abstract float revealAt();

    /** Half the width and the height of what must stay in view. */
    public abstract float halfWidth();

    public abstract float height();

    protected void update(float dt) {}

    protected abstract void draw(Stage s);

    /** What to say about the names on show, or "" when every one of them is visible. */
    public String caption() {
        return "";
    }

    protected final String sampleCaption(int shown, String what) {
        return cast.count() <= shown ? "" : "All " + dev.aqua.client.stream.giveaway.Giveaway.number(cast.count()) + " people are in the draw. " + what;
    }

    /** Frames the scene; override for moves. */
    protected void camera(StageView.Camera c, float aspect) {
        frame(c, aspect, 0, height() / 2f, halfWidth(), height() / 2f, 0.9f);
    }

    /** Looks at (x, y, 0) from far enough that a box of that half size fits, leaving room for the captions. */
    protected static void frame(StageView.Camera c, float aspect, float x, float y, float halfW, float halfH, float lift) {
        c.fov = 32f;
        float tan = (float) Math.tan(Math.toRadians(c.fov / 2));
        float dist = Math.max(halfH / (tan * 0.80f), halfW / (tan * aspect * 0.92f)) + 1.2f;
        c.look.set(x, y - halfH * 0.02f, 0);
        c.eye.set(x, y + lift * dist * 0.2f, dist);
    }

    public final float time() {
        return t;
    }

    public final boolean revealed() {
        return t >= revealAt();
    }

    /** Moves the animation on by {@code dt} seconds in small even steps, so it looks the same at any frame rate. */
    final void advance(float dt) {
        while (dt > 1e-5f) {
            float step = Math.min(dt, 1 / 60f);
            before = t;
            t += step;
            update(step);
            confetti.update(step);
            dt -= step;
        }
    }

    /** Jumps to just before the winner is shown. */
    final void skip() {
        quiet = true;
        try {
            advance(Math.max(0, revealAt() - 0.9f - t));
        } finally {
            quiet = false;
        }
    }

    /** Silently moves on to {@code seconds} (for thumbnails). */
    final void quietly(float seconds) {
        quiet = true;
        advance(Math.max(0, seconds - t));
        quiet = false;
    }

    /** A moment that shows well as a small picture. */
    protected float pictureAt() {
        return revealAt() * 0.55f;
    }

    // ------------------------------------------------------------------ helpers

    /** True in the one step in which the animation passes {@code at}. */
    protected final boolean passed(float at) {
        return before < at && t >= at;
    }

    protected final void sound(Synth.Sfx s, float pitch, float volume) {
        if (!quiet) {
            Synth.play(s, pitch, volume);
        }
    }

    protected final float vary(float amount) {
        return 1 + (rnd.nextFloat() * 2 - 1) * amount;
    }

    /** 0 before {@code from}, 1 after {@code to}. */
    protected final float phase(float from, float to) {
        return clamp((t - from) / (to - from));
    }

    static float clamp(float v) {
        return v < 0 ? 0 : Math.min(v, 1);
    }

    static float smooth(float x) {
        x = clamp(x);
        return x * x * (3 - 2 * x);
    }

    static float out(float x) {
        x = 1 - clamp(x);
        return 1 - x * x * x;
    }

    static float back(float x) {
        x = clamp(x) - 1;
        return 1 + 2.4f * x * x * x + 1.4f * x * x;
    }

    /** Lands and bounces a few times, 0 to 1. */
    static float bounce(float x) {
        x = clamp(x);
        float n = 7.5625f, d = 2.75f;
        if (x < 1 / d) {
            return n * x * x;
        }
        if (x < 2 / d) {
            x -= 1.5f / d;
            return n * x * x + 0.75f;
        }
        if (x < 2.5f / d) {
            x -= 2.25f / d;
            return n * x * x + 0.9375f;
        }
        x -= 2.625f / d;
        return n * x * x + 0.984375f;
    }

    static float mix(float a, float b, float k) {
        return a + (b - a) * k;
    }

    static float sin(float v) {
        return (float) Math.sin(v);
    }

    static float cos(float v) {
        return (float) Math.cos(v);
    }

    static final float PI = (float) Math.PI;

    static int palette(int i) {
        return PALETTE[Math.floorMod(i, PALETTE.length)];
    }

    /** A round token with an initial, facing +z of the current space, radius {@code r}. */
    static void token(Stage s, Entry e, float x, float y, float z, float r, boolean dot) {
        int c = e.color();
        s.plate(x - r, y - r, r * 2, r * 2, r, z, c);
        s.plate(x - r * 0.88f, y - r * 0.88f, r * 1.76f, r * 1.76f, r * 0.88f, z + 0.001f, Colors.brighten(c, 0.16f));
        s.text(e.initial(), x, y, z + 0.002f, r * 0.86f, Weight.BOLD, 0xFFFFFFFF, 0.5f);
        if (dot) {
            float d = r * 0.34f, dx = x + r * 0.72f, dy = y - r * 0.72f;
            s.plate(dx - d * 1.28f, dy - d * 1.28f, d * 2.56f, d * 2.56f, d * 1.28f, z + 0.003f, 0xFFFFFFFF);
            s.plate(dx - d, dy - d, d * 2, d * 2, d, z + 0.004f, e.platform().color);
        }
    }

    /** A name on its soft white label with dark ink: readable over anything. */
    static void nameTag(Stage s, String name, float cap, boolean winner) {
        s.label(Stage.fit(name, cap, Weight.SEMIBOLD, cap * 17), cap, winner ? 0xFF3A2500 : INK, winner ? 0xFFFFD66B : 0xF2FFFFFF);
    }

    /** A low round stand with a satin top and a coloured rim. */
    static void podium(Mesh m, float r, float h, int rim) {
        m.mat(Material.SATIN).lathe(0, 0, new float[][]{{0, h}, {r * 0.95f, h}, {r * 0.985f, h * 0.94f}, {r, h * 0.78f}, {r, h * 0.62f}}, 56, 0xFFF1F6FA);
        m.mat(Material.PLASTIC).lathe(0, 0, new float[][]{{r, h * 0.62f}, {r * 1.03f, h * 0.55f}, {r * 1.03f, h * 0.3f}, {r, h * 0.22f}}, 56, rim);
        m.mat(Material.SATIN).lathe(0, 0, new float[][]{{r, h * 0.22f}, {r * 1.06f, h * 0.12f}, {r * 1.06f, 0}, {0, 0}}, 56, 0xFFDCE5EC);
    }

    /** Paper confetti that tumbles down through the scene. */
    static final class Confetti {
        private static final int MAX = 360;
        private final float[][] p = new float[MAX][];
        private int n;
        private final Random r = new Random(5);

        void burst(float x, float y, float z, float dx, float dy, int count, float power) {
            for (int i = 0; i < count && n < MAX; i++) {
                float v = power * (0.45f + 0.75f * r.nextFloat());
                p[n++] = new float[]{x, y, z, dx * v + (float) r.nextGaussian() * power * 0.22f, dy * v + (float) r.nextGaussian() * power * 0.16f,
                        (float) r.nextGaussian() * power * 0.2f + 0.4f, r.nextFloat() * 6, r.nextFloat() * 6, (r.nextFloat() - 0.5f) * 14, (r.nextFloat() - 0.5f) * 14,
                        r.nextInt(PALETTE.length + 1), 0.045f + r.nextFloat() * 0.045f, 5.5f + r.nextFloat() * 2};
            }
        }

        void update(float dt) {
            for (int i = 0; i < n; i++) {
                float[] c = p[i];
                float drag = (float) Math.exp(-1.9f * dt);
                c[3] *= drag;
                c[4] = c[4] * drag - 3.6f * dt;
                c[5] *= drag;
                c[0] += (c[3] + 0.25f * sin(c[6] * 1.3f)) * dt;
                c[1] += c[4] * dt;
                c[2] += c[5] * dt;
                c[6] += c[8] * dt;
                c[7] += c[9] * dt;
                c[12] -= dt;
                if (c[12] <= 0 || c[1] < -6) {
                    p[i--] = p[--n];
                }
            }
        }

        boolean any() {
            return n > 0;
        }

        void draw(Stage s) {
            for (int i = 0; i < n; i++) {
                float[] c = p[i];
                float k = c[11] * Math.min(1, c[12]);
                s.push().move(c[0], c[1], c[2]).rotY(c[6]).rotX(c[7]);
                s.solid().mat(Material.SATIN).cbox(0, 0, 0, k * 2.2f, k * 0.12f, k * 1.3f, c[10] == PALETTE.length ? WHITE : palette((int) c[10]));
                s.pop();
            }
        }
    }
}
