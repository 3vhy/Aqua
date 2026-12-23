package dev.aqua.arcade;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Steer the ship, it fires by itself. Big rocks break into smaller ones. */
final class Meteors extends ArcadeGame {
    private static final float SHIP_Y = 500;
    private static final float[] SIZE = {0, 11, 19, 29};
    private static final int[] ROCK = {0, 0xFFC9A98A, 0xFFA88BC4, 0xFF7F93C9};

    private static final class Rock {
        float x, y, vx, vy, turn, spin, flash;
        int size, hp;
    }

    private final List<Rock> rocks = new ArrayList<>();
    /** Shots as x, y pairs, and stars that double the fire. */
    private final List<float[]> shots = new ArrayList<>(), stars = new ArrayList<>();
    private final float[] sky = new float[120];
    private int lives;
    private float time, next, fire, safe, twin;

    Meteors() {
        super("arcade_meteors", "Meteors", Icon.STAR, 0xFF33407F, 0xFF0B0F2B);
        for (int i = 0; i < sky.length; i += 3) {
            sky[i] = random.nextFloat() * W;
            sky[i + 1] = random.nextFloat() * H;
            sky[i + 2] = 0.3f + random.nextFloat();
        }
    }

    @Override
    public void drawIcon(DrawContext c, float x, float y, float s, float a) {
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.withAlpha(0x3B4A92, a), Colors.withAlpha(0x0B0F2B, a));
        float[][] st = {{0.2f, 0.25f}, {0.35f, 0.6f}, {0.82f, 0.62f}, {0.55f, 0.16f}, {0.16f, 0.8f}};
        for (float[] p : st) {
            R2D.circle(c, x + s * p[0], y + s * p[1], s * 0.013f, Colors.withAlpha(0xFFFFFF, 0.8f * a));
        }
        R2D.circle(c, x + s * 0.70f, y + s * 0.30f, s * 0.155f, Colors.withAlpha(0xA88BC4, a));
        R2D.circle(c, x + s * 0.65f, y + s * 0.26f, s * 0.04f, Colors.withAlpha(0x8468A3, a));
        R2D.circle(c, x + s * 0.75f, y + s * 0.35f, s * 0.03f, Colors.withAlpha(0x8468A3, a));
        R2D.round(c, x + s * 0.385f, y + s * 0.44f, s * 0.03f, s * 0.09f, s * 0.015f, Colors.withAlpha(0x7FE9FF, a));
        ship(c, x + s * 0.40f, y + s * 0.70f, s * 0.0115f, a, 0.7f);
    }

    /** The ship points up; one unit is one field unit times {@code k}. */
    private static void ship(DrawContext c, float x, float y, float k, float a, float flame) {
        R2D.circle(c, x, y + 11 * k, 4.5f * k * flame, Colors.withAlpha(0xFF9A3C, a));
        R2D.circle(c, x, y + 10 * k, 2.6f * k * flame, Colors.withAlpha(0xFFE9A0, a));
        int wing = Colors.withAlpha(0x3FA9F5, a), body = Colors.withAlpha(0xF2F6FF, a);
        R2D.line(c, x - 2 * k, y - 1 * k, x - 11 * k, y + 9 * k, 5 * k, wing);
        R2D.line(c, x + 2 * k, y - 1 * k, x + 11 * k, y + 9 * k, 5 * k, wing);
        for (int i = 0; i < 9; i++) {
            float t = i / 8f, w = 1.3f + 4.2f * (float) Math.sqrt(t);
            R2D.circle(c, x, y + (-13 + 20 * t) * k, w * k, body);
        }
        R2D.circle(c, x, y - 2 * k, 2.7f * k, Colors.withAlpha(0x2A5FC0, a));
    }

    @Override
    protected int back(boolean bottom) {
        return bottom ? 0xFF070A1E : 0xFF1C2452;
    }

    @Override
    protected String hint() {
        return "Move to steer. The ship fires by itself";
    }

    @Override
    protected void reset() {
        rocks.clear();
        shots.clear();
        stars.clear();
        clearSparks();
        at = W / 2;
        lives = 3;
        time = 0;
        next = 0.5f;
        fire = safe = twin = 0;
    }

    private Rock rock(float x, float y, int size) {
        Rock r = new Rock();
        r.x = x;
        r.y = y;
        r.size = size;
        r.hp = size;
        r.vy = (62 + random.nextFloat() * 50) * (1 + time * 0.010f) * (1.35f - size * 0.12f);
        r.vx = (random.nextFloat() - 0.5f) * 70;
        r.spin = (random.nextFloat() - 0.5f) * 3;
        rocks.add(r);
        return r;
    }

    @Override
    void tick(float dt) {
        time += dt;
        at = Math.max(16, Math.min(W - 16, at));
        safe = Math.max(0, safe - dt);
        twin = Math.max(0, twin - dt);
        for (int i = 0; i < sky.length; i += 3) {
            sky[i + 1] += sky[i + 2] * 34 * dt;
            if (sky[i + 1] > H) {
                sky[i + 1] = 0;
                sky[i] = random.nextFloat() * W;
            }
        }
        if ((next -= dt) <= 0 && rocks.size() < 26) {
            next = Math.max(0.34f, 1.15f - time * 0.0085f) * (0.7f + 0.6f * random.nextFloat());
            int p = random.nextInt(10);
            int size = p < 3 ? 1 : p < 7 ? 2 : 3;
            rock(SIZE[size] + random.nextFloat() * (W - 2 * SIZE[size]), -SIZE[size], size);
        }
        if ((fire -= dt) <= 0) {
            fire = 0.19f;
            if (twin > 0) {
                shots.add(new float[]{at - 9, SHIP_Y - 8});
                shots.add(new float[]{at + 9, SHIP_Y - 8});
            } else {
                shots.add(new float[]{at, SHIP_Y - 16});
            }
        }
        for (Iterator<float[]> it = shots.iterator(); it.hasNext(); ) {
            float[] s = it.next();
            s[1] -= 520 * dt;
            if (s[1] < -10 || struck(s)) {
                it.remove();
            }
        }
        for (Iterator<float[]> it = stars.iterator(); it.hasNext(); ) {
            float[] s = it.next();
            s[1] += 110 * dt;
            if (Math.hypot(s[0] - at, s[1] - SHIP_Y) < 24) {
                twin = 9;
                score += 25;
                beep(1.9f);
                burst(s[0], s[1], 0xFFFFE066, 12, 130);
                it.remove();
            } else if (s[1] > H + 14) {
                it.remove();
            }
        }
        for (Iterator<Rock> it = rocks.iterator(); it.hasNext(); ) {
            Rock r = it.next();
            float rad = SIZE[r.size];
            r.x += r.vx * dt;
            r.y += r.vy * dt;
            r.turn += r.spin * dt;
            r.flash = Math.max(0, r.flash - dt * 7);
            if (r.x < rad && r.vx < 0 || r.x > W - rad && r.vx > 0) {
                r.vx = -r.vx;
            }
            if (safe <= 0 && Math.hypot(r.x - at, r.y - SHIP_Y) < rad + 9) {
                it.remove();
                burst(at, SHIP_Y, 0xFFFF9A3C, 34, 230);
                shake();
                beep(0.5f);
                safe = 2;
                if (--lives <= 0) {
                    over();
                    return;
                }
            } else if (r.y > H + rad) {
                it.remove();
            }
        }
    }

    private boolean struck(float[] s) {
        for (int i = 0; i < rocks.size(); i++) {
            Rock r = rocks.get(i);
            if (Math.hypot(s[0] - r.x, s[1] - r.y) > SIZE[r.size] + 3) {
                continue;
            }
            r.flash = 1;
            if (--r.hp <= 0) {
                rocks.remove(i);
                score += 40 - r.size * 10L;
                beep(1.6f - r.size * 0.2f);
                burst(r.x, r.y, ROCK[r.size], 6 + r.size * 5, 90 + r.size * 30);
                if (r.size > 1) {
                    for (int d = -1; d <= 1; d += 2) {
                        Rock q = rock(r.x + d * 8, r.y, r.size - 1);
                        q.vx = d * (30 + random.nextFloat() * 45);
                    }
                }
                if (random.nextInt(16) == 0 && stars.isEmpty()) {
                    stars.add(new float[]{r.x, r.y});
                }
            }
            return true;
        }
        return false;
    }

    @Override
    void paint() {
        for (int i = 0; i < sky.length; i += 3) {
            dot(sky[i], sky[i + 1], 0.6f + sky[i + 2] * 0.7f, Colors.withAlpha(0xFFFFFF, 0.25f + 0.4f * Math.min(1, sky[i + 2])));
        }
        for (float[] s : shots) {
            box(s[0] - 1.6f, s[1] - 7, 3.2f, 14, 1.6f, 0xFFD8FBFF, 0xFF45CFFF);
        }
        for (float[] s : stars) {
            dot(s[0], s[1], 17, 0x33FFE066);
            dot(s[0], s[1], 11, 0xFFFFC93C);
            label("2", s[0], s[1], 14, 0xFF5A3A00);
        }
        for (Rock r : rocks) {
            float rad = SIZE[r.size];
            int c = Colors.lerp(ROCK[r.size], 0xFFFFFFFF, r.flash * 0.7f), dark = Colors.darken(c, 0.25f);
            // A lumpy rock: a few circles around a big one, turning.
            for (int i = 0; i < 6; i++) {
                double a = r.turn + i * Math.PI / 3;
                dot(r.x + (float) Math.cos(a) * rad * 0.42f, r.y + (float) Math.sin(a) * rad * 0.42f, rad * (0.55f + (i * 7 % 3) * 0.045f), c);
            }
            for (int i = 0; i < 3; i++) {
                double a = r.turn + 0.5 + i * 2.2;
                dot(r.x + (float) Math.cos(a) * rad * 0.45f, r.y + (float) Math.sin(a) * rad * 0.45f, rad * (0.14f + i * 0.04f), dark);
            }
        }
        if (state != State.OVER && (safe <= 0 || (int) (safe * 9) % 2 == 0)) {
            float[] p = place(at, SHIP_Y);
            ship(ctx(), p[0], p[1], p[2], 1, 0.8f + 0.25f * (float) Math.sin(time * 34));
        }
        hearts(lives);
    }

    @Override
    protected String result() {
        return "Out of ships";
    }
}
