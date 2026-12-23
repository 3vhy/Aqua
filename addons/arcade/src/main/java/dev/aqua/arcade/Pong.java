package dev.aqua.arcade;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.DrawContext;

/** Table tennis against the phone, first to seven. */
final class Pong extends ArcadeGame {
    private static final float R = 8, PW = 78, MINE = 522, THEIRS = 38;
    private static final int GOAL = 7;

    private float x, y, vx, vy, speed, them, aim, wait, pulse;
    private int me, it;
    private final float[] trail = new float[24];

    Pong() {
        super("arcade_pong", "Pong", Icon.PULSE, 0xFF35C98F, 0xFF0E6F5A);
    }

    @Override
    public void drawIcon(DrawContext c, float x, float y, float s, float a) {
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.withAlpha(0x35C98F, a), Colors.withAlpha(0x0E6F5A, a));
        int w = Colors.withAlpha(0xFFFFFF, a);
        for (int i = 0; i < 5; i++) {
            R2D.round(c, x + s * (0.17f + i * 0.142f), y + s * 0.485f, s * 0.09f, s * 0.03f, s * 0.015f, Colors.withAlpha(0xFFFFFF, 0.45f * a));
        }
        R2D.round(c, x + s * 0.22f, y + s * 0.18f, s * 0.34f, s * 0.08f, s * 0.04f, w);
        R2D.round(c, x + s * 0.44f, y + s * 0.74f, s * 0.34f, s * 0.08f, s * 0.04f, w);
        R2D.circle(c, x + s * 0.62f, y + s * 0.60f, s * 0.07f, Colors.withAlpha(0xFFE066, a));
    }

    @Override
    protected int back(boolean bottom) {
        return bottom ? 0xFF0A3B33 : 0xFF14715A;
    }

    @Override
    protected String hint() {
        return "First to 7. Move to steer";
    }

    @Override
    protected void reset() {
        me = it = 0;
        at = them = aim = W / 2;
        clearSparks();
        serve(true);
    }

    private void serve(boolean down) {
        x = W / 2;
        y = H / 2;
        speed = 250 + me * 12;
        double a = (random.nextFloat() - 0.5f) * 1.1;
        vx = (float) Math.sin(a) * speed;
        vy = (float) Math.cos(a) * speed * (down ? 1 : -1);
        wait = 0.8f;
        java.util.Arrays.fill(trail, -100);
        aim = W / 2;
    }

    @Override
    void tick(float dt) {
        at = Math.max(PW / 2 + 4, Math.min(W - PW / 2 - 4, at));
        pulse = Math.max(0, pulse - dt * 4);
        // The phone aims where the ball will be, a little wrong, and is not faster than a person.
        float go = vy < 0 ? aim : W / 2, max = (150 + me * 17) * dt;
        them += Math.max(-max, Math.min(max, go - them));
        them = Math.max(PW / 2 + 4, Math.min(W - PW / 2 - 4, them));
        if ((wait -= dt) > 0) {
            return;
        }
        System.arraycopy(trail, 0, trail, 2, trail.length - 2);
        trail[0] = x;
        trail[1] = y;
        int n = Math.max(1, (int) Math.ceil(speed * dt / 5));
        for (int i = 0; i < n && wait <= 0; i++) {
            x += vx * dt / n;
            y += vy * dt / n;
            if (x < R && vx < 0 || x > W - R && vx > 0) {
                vx = -vx;
                beep(0.9f);
            }
            if (vy > 0 && y > MINE - 6 - R && y < MINE + 6 && Math.abs(x - at) < PW / 2 + R) {
                hit(at, -1);
                score++;
                // Where the ball will arrive, folded back at the walls.
                float t = (MINE - THEIRS) / -vy, to = x + vx * t, span = W - 2 * R;
                float f = ((to - R) % (2 * span) + 2 * span) % (2 * span);
                aim = R + (f > span ? 2 * span - f : f) + (random.nextFloat() - 0.5f) * (96 - me * 7);
            } else if (vy < 0 && y < THEIRS + 6 + R && y > THEIRS - 6 && Math.abs(x - them) < PW / 2 + R) {
                hit(them, 1);
            } else if (y < -20 || y > H + 20) {
                point(y < 0);
            }
        }
    }

    private void hit(float paddle, int dir) {
        speed = Math.min(560, speed * 1.045f);
        double a = Math.max(-1, Math.min(1, (x - paddle) / (PW / 2))) * 1.0;
        vx = (float) Math.sin(a) * speed;
        vy = (float) Math.cos(a) * speed * dir;
        burst(x, y, 0xFFFFFFFF, 6, 110);
        beep(dir < 0 ? 1.4f : 1.2f);
    }

    private void point(boolean mine) {
        pulse = 1;
        if (mine) {
            me++;
            score += 10;
            beep(1.9f);
        } else {
            it++;
            beep(0.6f);
            shake();
        }
        if (me >= GOAL || it >= GOAL) {
            score += me > it ? 50 : 0;
            over();
        } else {
            serve(mine);
            wait = 1;
        }
    }

    @Override
    void paint() {
        for (int i = 0; i < 12; i++) {
            box(12 + i * 28.5f, H / 2 - 1.5f, 16, 3, 1.5f, 0x40FFFFFF, 0x40FFFFFF);
        }
        dot(W / 2, H / 2, 44, 0x12FFFFFF);
        label(String.valueOf(it), W / 2, H / 2 - 82, 54 + 8 * pulse, 0x40FFFFFF);
        label(String.valueOf(me), W / 2, H / 2 + 82, 54 + 8 * pulse, 0x66FFFFFF);
        paddle(them, THEIRS, PW, 12, 0xFFFF7A6B);
        paddle(at, MINE, PW, 12, 0xFF4FC3FF);
        for (int i = trail.length - 2; i >= 0; i -= 2) {
            dot(trail[i], trail[i + 1], R * (1 - i / 30f), Colors.withAlpha(0xFFE066, 0.20f * (1 - i / 24f)));
        }
        dot(x, y, R * 1.7f, 0x26FFE066);
        dot(x, y, R, 0xFFFFE066);
        dot(x - 2.4f, y - 2.4f, 2.2f, 0xB3FFFFFF);
    }

    @Override
    protected String result() {
        return me > it ? "You win " + me + " to " + it : "The phone wins " + it + " to " + me;
    }
}
