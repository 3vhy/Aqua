package dev.aqua.client.stream.show;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.giveaway.Entry;
import org.joml.Vector3f;

import java.util.List;

/** Glass marbles with names race down a winding toy track. The lead changes all the way; the winner's marble is first over the line. */
final class MarbleScene extends Scene {
    private static final int MOST = 12;
    private static final float GO = 1.6f, FINISH = 12.2f, WIDE = 0.62f, BALL = 0.17f;
    /** Seven sweeping bends from the top left to the finish. */
    private static final float[][] PATH = {{-3.3f, 6.35f, -1.6f, 0}, {-1.4f, 6.1f, -1.6f, 0}, {1.6f, 5.55f, -1.5f, 0}, {3.1f, 5.1f, -0.9f, 0}, {2.4f, 4.6f, -0.2f, 0}, {-0.4f, 4.15f, -0.35f, 0},
            {-2.8f, 3.7f, -0.2f, 0}, {-3.2f, 3.2f, 0.5f, 0}, {-1.6f, 2.8f, 0.95f, 0}, {1.2f, 2.4f, 0.8f, 0}, {3.0f, 2.0f, 1.1f, 0}, {3.0f, 1.55f, 1.95f, 0}, {1.0f, 1.2f, 2.2f, 0},
            {-1.6f, 0.86f, 2.2f, 0}, {-3.4f, 0.62f, 2.25f, 0}};

    private static final int CUTS = 220;
    private static final float[][] LINE = new float[CUTS + 1][];
    private static final float[][] SIDE = new float[CUTS + 1][];
    private static final BakedMesh TRACK;

    static {
        // Even steps along the curve, whatever the distance between its points.
        int fine = 3000;
        float[] len = new float[fine + 1];
        float[] last = Mesh.spline(PATH, 0);
        float[][] pts = new float[fine + 1][];
        pts[0] = last.clone();
        for (int i = 1; i <= fine; i++) {
            float[] p = Mesh.spline(PATH, (float) i / fine).clone();
            len[i] = len[i - 1] + (float) Math.sqrt((p[0] - last[0]) * (p[0] - last[0]) + (p[1] - last[1]) * (p[1] - last[1]) + (p[2] - last[2]) * (p[2] - last[2]));
            pts[i] = p;
            last = p;
        }
        int j = 0;
        for (int i = 0; i <= CUTS; i++) {
            float want = len[fine] * i / CUTS;
            while (j < fine && len[j] < want) {
                j++;
            }
            LINE[i] = new float[]{pts[j][0], pts[j][1], pts[j][2]};
        }
        for (int i = 0; i <= CUTS; i++) {
            float[] a = LINE[Math.max(0, i - 2)], b = LINE[Math.min(CUTS, i + 2)];
            Vector3f d = new Vector3f(b[0] - a[0], 0, b[2] - a[2]).normalize();
            SIDE[i] = new float[]{-d.z, 0, d.x};
        }
        TRACK = BakedMesh.of(MarbleScene::track);
    }

    private final List<Entry> people;
    /** Per marble: finishing time, three wobbles (size, waves, start), lane. */
    private final float[][] run;
    private final float[] lane;
    private final int winner;

    MarbleScene(Cast cast, long seed) {
        super(cast, seed);
        people = cast.sample(MOST, rnd);
        int n = people.size(), w = 0;
        run = new float[n][];
        lane = new float[n];
        for (int i = 0; i < n; i++) {
            if (people.get(i).key().equals(cast.winner.key())) {
                w = i;
            }
        }
        winner = w;
        for (int i = 0; i < n; i++) {
            // The winner's lead at the line is a hair's breadth over the next one.
            float finish = i == w ? FINISH : FINISH + 0.22f + rnd.nextFloat() * 1.3f;
            run[i] = new float[]{finish, 0.045f + rnd.nextFloat() * 0.03f, 1 + rnd.nextInt(3), rnd.nextFloat() * 2 * PI, 0.03f + rnd.nextFloat() * 0.02f, 3 + rnd.nextInt(3), rnd.nextFloat() * 2 * PI};
            lane[i] = (i % 4 - 1.5f) * 0.3f;
        }
    }

    private static void track(Mesh m) {
        int in = 0xFFF7FBFE;
        int seg = CUTS, across = 10;
        // A shallow gutter with raised, coloured edges.
        m.mat(Material.PLASTIC).surface(seg, across, (u, v) -> v < 0.12f || v > 0.88f ? Colors.lerp(palette(0), palette(3), u) : ((int) (u * 44) % 2 == 0 ? in : 0xFFE6F1F8), (u, v, o) -> {
            int i = Math.min(CUTS, Math.round(u * CUTS));
            float x = (v * 2 - 1), h = (float) Math.pow(Math.abs(x), 4) * 0.24f;
            o.set(LINE[i][0] + SIDE[i][0] * x * WIDE, LINE[i][1] - BALL + h, LINE[i][2] + SIDE[i][2] * x * WIDE);
        });
        m.mat(Material.PLASTIC).surface(seg, across, (u, v) -> Colors.lerp(palette(0), palette(3), u), (u, v, o) -> {
            int i = Math.min(CUTS, Math.round(u * CUTS));
            float x = (1 - v * 2) * 1.04f, h = (float) Math.pow(Math.abs(x), 4) * 0.24f - 0.075f;
            o.set(LINE[i][0] + SIDE[i][0] * x * WIDE, LINE[i][1] - BALL + h, LINE[i][2] + SIDE[i][2] * x * WIDE);
        });
        for (int k = -1; k <= 1; k += 2) {
            float[][] rail = new float[56][];
            for (int j = 0; j < rail.length; j++) {
                int i = Math.round((float) j / (rail.length - 1) * CUTS);
                rail[j] = new float[]{LINE[i][0] + SIDE[i][0] * k * WIDE, LINE[i][1] - BALL + 0.235f, LINE[i][2] + SIDE[i][2] * k * WIDE, 0.05f};
            }
            m.mat(Material.LACQUER).tube(rail, 200, 8, 0xFFFFFFFF);
        }
        // Posts.
        for (int i = 6; i < CUTS; i += 15) {
            float x = LINE[i][0], y = LINE[i][1] - BALL - 0.08f, z = LINE[i][2];
            boolean clear = true;
            for (int j = i + 12; j <= CUTS; j++) {
                float dx = LINE[j][0] - x, dz = LINE[j][2] - z;
                clear &= dx * dx + dz * dz > (WIDE + 0.12f) * (WIDE + 0.12f);
            }
            if (clear) {
                m.mat(Material.SATIN).cylinder(x, 0.1f, y, z, 0.055f, 12, 0xFFFFD98A);
                m.mat(Material.SATIN).cylinder(x, 0.0f, 0.12f, z, 0.17f, 18, 0xFFFFC04A);
            }
        }
        // Start gate posts and the finish arch.
        int f = CUTS - 14;
        for (int[] g : new int[][]{{8, 0xFF3ED6A3}, {f, 0xFFFF6F61}}) {
            int i = g[0];
            float ax = LINE[i][0] + SIDE[i][0] * (WIDE + 0.1f), az = LINE[i][2] + SIDE[i][2] * (WIDE + 0.1f), bx = LINE[i][0] - SIDE[i][0] * (WIDE + 0.1f), bz = LINE[i][2] - SIDE[i][2] * (WIDE + 0.1f), y = LINE[i][1];
            m.mat(Material.LACQUER).tube(new float[][]{{ax, y - 0.2f, az, 0.06f}, {ax, y + 0.6f, az, 0.06f}, {(ax + bx) / 2, y + 0.98f, (az + bz) / 2, 0.06f}, {bx, y + 0.6f, bz, 0.06f}, {bx, y - 0.2f, bz, 0.06f}}, 40, 10, g[1]);
        }
        for (int r = 0; r < 2; r++) {
            for (int c = 0; c < 8; c++) {
                float v0 = (c / 8f * 2 - 1) * 0.86f, v1 = ((c + 1) / 8f * 2 - 1) * 0.86f;
                float[] a = LINE[f + r * 2], b = LINE[f + r * 2 + 2], sa = SIDE[f + r * 2], sb = SIDE[f + r * 2 + 2];
                float y0 = a[1] - BALL + 0.012f, y1 = b[1] - BALL + 0.012f;
                m.mat(Material.SATIN).quad(a[0] + sa[0] * v0 * WIDE, y0 + lip(v0), a[2] + sa[2] * v0 * WIDE, a[0] + sa[0] * v1 * WIDE, y0 + lip(v1), a[2] + sa[2] * v1 * WIDE,
                        b[0] + sb[0] * v1 * WIDE, y1 + lip(v1), b[2] + sb[2] * v1 * WIDE, b[0] + sb[0] * v0 * WIDE, y1 + lip(v0), b[2] + sb[2] * v0 * WIDE, (r + c) % 2 == 0 ? INK : 0xFFFFFFFF, 1f);
            }
        }
    }

    private static float lip(float x) {
        return (float) Math.pow(Math.abs(x), 4) * 0.24f;
    }

    @Override
    public float revealAt() {
        return FINISH + 0.25f;
    }

    @Override
    public float halfWidth() {
        return 4.3f;
    }

    @Override
    public float height() {
        return 7.0f;
    }

    @Override
    protected float pictureAt() {
        return 6.2f;
    }

    @Override
    public String caption() {
        return sampleCaption(MOST, MOST + " of them race; the winner was drawn from everyone.");
    }

    /** Share of the way to the finish line (1) and a little beyond. */
    private float progress(int i) {
        float x = (t - GO) / (run[i][0] - GO);
        if (x <= 0) {
            return 0;
        }
        if (x >= 1) {
            // Rolls out behind the line and stops against the others.
            return 1 + 0.05f * (1 - (float) Math.exp(-(t - run[i][0]) * 3)) * (1 - rank(i) * 0.075f);
        }
        float e = 0.78f * x + 0.22f * x * x;
        float hump = x * (1 - x) * 4;
        float[] r = run[i];
        float close = clamp((1 - x) * 5);
        return clamp(e + hump * close * (r[1] * sin(x * r[2] * 2 * PI + r[3]) + r[4] * sin(x * r[5] * 2 * PI + r[6])));
    }

    private int rank(int i) {
        int n = 0;
        for (float[] r : run) {
            if (r[0] < run[i][0]) {
                n++;
            }
        }
        return n;
    }

    /** Distance along the track, 0 to CUTS, including the start grid. */
    private float place(int i) {
        float p = progress(i);
        float line = CUTS - 12;
        float grid = 6 - (i / 4) * 2.6f;
        return Math.min(CUTS - 1, grid + (line - grid) * p);
    }

    private static void point(float at, float across, Vector3f o) {
        at = Math.max(0, Math.min(CUTS - 0.001f, at));
        int i = (int) at;
        float f = at - i;
        o.set(mix(LINE[i][0], LINE[i + 1][0], f) + mix(SIDE[i][0], SIDE[i + 1][0], f) * across, mix(LINE[i][1], LINE[i + 1][1], f) + lip(across / WIDE) * 0.8f,
                mix(LINE[i][2], LINE[i + 1][2], f) + mix(SIDE[i][2], SIDE[i + 1][2], f) * across);
    }

    private float lead() {
        float b = 0;
        for (int i = 0; i < run.length; i++) {
            b = Math.max(b, place(i));
        }
        return b;
    }

    private final Vector3f focus = new Vector3f(-2.5f, 6.1f, -1.5f);

    @Override
    protected void update(float dt) {
        // Marbles that would touch slide apart sideways.
        int n = run.length;
        for (int i = 0; i < n; i++) {
            float push = -lane[i] * 0.6f;
            for (int j = 0; j < n; j++) {
                if (j == i) {
                    continue;
                }
                float along = (place(i) - place(j)) * 0.127f, side = lane[i] - lane[j];
                float d = (float) Math.sqrt(along * along + side * side);
                if (d < BALL * 2.1f) {
                    push += (side == 0 ? (i < j ? -1 : 1) : Math.signum(side)) * (BALL * 2.1f - d) * 26;
                }
            }
            lane[i] = Math.max(-0.42f, Math.min(0.42f, lane[i] + push * dt));
        }
        Vector3f l = new Vector3f();
        point(Math.max(0, lead() - 7), 0, l);
        focus.lerp(l, 1 - (float) Math.exp(-dt * 3.2f));
        for (int k = 0; k < 3; k++) {
            if (passed(GO - 1.35f + k * 0.45f)) {
                sound(Synth.Sfx.BEEP, 1f, 0.6f);
            }
        }
        if (passed(GO)) {
            sound(Synth.Sfx.BEEP, 1.6f, 0.9f);
        }
        if (t > GO && t < FINISH && (int) (t * 7) != (int) ((t - dt) * 7)) {
            sound(Synth.Sfx.WOOD, 1.5f * vary(0.25f), 0.28f);
        }
        if (passed(FINISH - 2.6f)) {
            sound(Synth.Sfx.ROLL, 1.15f, 0.5f);
        }
    }

    @Override
    protected void camera(StageView.Camera c, float aspect) {
        frame(c, aspect, 0, 3.2f, halfWidth(), 3.4f, 1.5f);
        float in = smooth(phase(GO - 0.6f, GO + 1.2f)) * (1 - smooth(phase(FINISH + 0.8f, FINISH + 2.2f)));
        float near = Math.max(1, 1.5f / aspect);
        c.eye.lerp(new Vector3f(focus.x * 0.55f, focus.y + 2.6f * near, focus.z + 6.4f * near), in * 0.94f);
        c.look.lerp(focus, in * 0.94f);
    }

    @Override
    protected void draw(Stage s) {
        s.shadow(0, 0.012f, 0.4f, 4.4f, 3.0f, 0.26f);
        TRACK.draw(s.solid());
        Vector3f p = new Vector3f();
        // The gate drops at the start.
        if (t < GO + 0.35f) {
            float down = smooth(phase(GO, GO + 0.3f));
            point(9.5f, 0, p);
            s.solid().mat(Material.LACQUER).box(p.x - 0.03f, p.y - 0.14f - down * 0.5f, p.z - WIDE * 0.92f, p.x + 0.03f, p.y + 0.24f - down * 0.42f, p.z + WIDE * 0.92f, 0xFF3ED6A3);
        }
        boolean won = revealed();
        int lead = 0;
        for (int i = 0; i < run.length; i++) {
            if (place(i) > place(lead)) {
                lead = i;
            }
        }
        for (int i = 0; i < run.length; i++) {
            Entry e = people.get(i);
            float at = place(i);
            point(at, lane[i], p);
            float drop = 1.6f * (1 - bounce(phase(0.05f * i, 0.05f * i + 0.7f)));
            int c = e.color();
            s.push().move(p.x, p.y + drop, p.z);
            s.push().rotZ(-at * 0.75f).rotX(at * 0.2f);
            // A swirl inside clear glass.
            s.solid().mat(Material.GEM).ellipsoid(0, 0, 0, BALL, BALL, BALL, 20, (u, v) -> {
                float w = sin((u * 3 + v * 2) * 2 * PI);
                return w > 0.45f ? 0xFFFFFFFF : w < -0.5f ? Colors.darken(c, 0.25f) : c;
            });
            s.pop();
            s.spark(-BALL * 0.35f, BALL * 0.45f, BALL * 0.9f, BALL * 0.35f, 0xAAFFFFFF);
            if (won && i == winner) {
                s.spark(0, 0, 0, 0.75f + 0.12f * sin(t * 7), 0x77FFE08A);
            }
            // Labels fan out upwards so that a tight pack stays readable.
            float up = 0.36f + 0.24f * (i % 3);
            boolean gold = i == (won ? winner : lead);
            float a = won && i != winner ? 0.45f : 1;
            s.move(0, up, 0).scale(gold ? 1.15f : 1);
            s.push().faceCamera();
            s.plate(-0.008f, -up + BALL, 0.016f, up - BALL, 0.008f, -0.01f, Colors.withAlpha(0xFFFFFFFF, 0.7f * a));
            s.pop();
            s.label(Stage.fit(e.name(), 0.1f, Weight.SEMIBOLD, 1.5f), 0.1f, Colors.fade(gold ? 0xFF3A2500 : INK, a), Colors.fade(gold ? 0xFFFFD66B : 0xF0FFFFFF, a));
            s.pop();
        }
        if (t < GO + 0.7f) {
            String n = t < GO - 0.9f ? "3" : t < GO - 0.45f ? "2" : t < GO ? "1" : "Go!";
            float k = t < GO ? ((t - (GO - 1.35f)) % 0.45f) / 0.45f : phase(GO, GO + 0.7f);
            if (t > GO - 1.35f) {
                s.push().move(0.3f, 6.3f, 1.2f).scale(1.3f - 0.3f * out(k));
                s.label(n, 0.4f, INK, Colors.withAlpha(0xFFFFFFFF, t > GO ? 1 - k : 1));
                s.pop();
            }
        }
    }
}
