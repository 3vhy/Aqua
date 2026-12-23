package dev.aqua.arcade;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Clear the wall with a bouncing ball. */
final class Bricks extends ArcadeGame {
    private static final int COLS = 8, ROWS = 9;
    private static final float BW = 40, BH = 19, LEFT_EDGE = 20, TOP = 46, R = 6.5f, PADDLE_Y = 520;
    private static final int[] COLORS = {0xFFF0506A, 0xFFFF9A3C, 0xFFFFD23C, 0xFF52C86A, 0xFF3FC8E8, 0xFF5B7DF5, 0xFFB05CE8};
    private static final String[][] LEVELS = {
            {"", "11111111", "22222222", "33333333", "44444444", "55555555"},
            {"", "1......1", "22....22", "333..333", "44444444", ".555555.", "..6666..", "...77..."},
            {"", "1.1.1.1.", ".2.2.2.2", "3.3.3.3.", ".4.4.4.4", "5.5.5.5.", ".6.6.6.6"},
            {"", "77777777", "7......7", "7.3333.7", "7.3113.7", "7.3333.7", "7......7", "77777777"},
            {"", "...55...", "..5555..", ".55..55.", "55.11.55", ".55..55.", "..5555..", "...55..."}};

    private static final class Ball {
        float x, y, vx, vy;
        boolean held;
    }

    /** kind 0 = wider paddle, 1 = two more balls, 2 = a life. */
    private static final class Gift {
        float x, y;
        int kind;
    }

    private final int[][] wall = new int[ROWS][COLS];
    private final List<Ball> balls = new ArrayList<>();
    private final List<Gift> gifts = new ArrayList<>();
    private int level, lives, left;
    private float wide, width = 74;

    Bricks() {
        super("arcade_bricks", "Bricks", Icon.GRID, 0xFFFF7A5C, 0xFFC92E5E);
    }

    @Override
    public void drawIcon(DrawContext c, float x, float y, float s, float a) {
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.withAlpha(0x3B2A6E, a), Colors.withAlpha(0x171033, a));
        for (int i = 0; i < 9; i++) {
            if (i != 7) {
                R2D.round(c, x + s * (0.16f + i % 3 * 0.235f), y + s * (0.18f + i / 3 * 0.125f), s * 0.21f, s * 0.10f, s * 0.03f, Colors.fade(COLORS[i % 3 + i / 3], a));
            }
        }
        R2D.circle(c, x + s * 0.53f, y + s * 0.62f, s * 0.055f, Colors.withAlpha(0xFFFFFF, a));
        R2D.round(c, x + s * 0.30f, y + s * 0.77f, s * 0.40f, s * 0.075f, s * 0.037f, Colors.withAlpha(0xFFFFFF, a));
    }

    @Override
    protected int back(boolean bottom) {
        return bottom ? 0xFF150F2E : 0xFF35275F;
    }

    @Override
    protected String hint() {
        return "Move to steer, tap to serve";
    }

    @Override
    protected void reset() {
        level = 0;
        lives = 3;
        at = W / 2;
        clearSparks();
        build();
    }

    private void build() {
        String[] l = LEVELS[level % LEVELS.length];
        left = 0;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                char q = r < l.length && c < l[r].length() ? l[r].charAt(c) : '.';
                wall[r][c] = q == '.' ? 0 : q - '0';
                left += q == '.' ? 0 : 1;
            }
        }
        gifts.clear();
        wide = 0;
        serve();
    }

    private void serve() {
        balls.clear();
        Ball b = new Ball();
        b.held = true;
        balls.add(b);
    }

    private float speed() {
        return Math.min(430, 270 + level * 18);
    }

    @Override
    protected void action() {
        for (Ball b : balls) {
            if (b.held) {
                b.held = false;
                double a = -Math.PI / 2 + (random.nextFloat() - 0.5f) * 0.7f;
                b.vx = (float) Math.cos(a) * speed();
                b.vy = (float) Math.sin(a) * speed();
                beep(1.4f);
            }
        }
    }

    @Override
    protected void tapped(float x, float y) {
        action();
    }

    @Override
    void tick(float dt) {
        wide = Math.max(0, wide - dt);
        width += ((wide > 0 ? 116 : 74) - width) * Math.min(1, dt * 9);
        at = Math.max(width / 2 + 4, Math.min(W - width / 2 - 4, at));
        for (Ball b : balls) {
            int n = Math.max(1, (int) Math.ceil(speed() * dt / 4));
            for (int i = 0; i < n; i++) {
                move(b, dt / n);
            }
        }
        if (left == 0) {
            level++;
            score += 100;
            beep(2f);
            build();
            return;
        }
        balls.removeIf(b -> b.y > H + 12);
        if (balls.isEmpty()) {
            shake();
            if (--lives <= 0) {
                over();
            } else {
                beep(0.6f);
                serve();
            }
        }
        for (Iterator<Gift> it = gifts.iterator(); it.hasNext(); ) {
            Gift g = it.next();
            g.y += 130 * dt;
            if (g.y > H + 14) {
                it.remove();
            } else if (g.y > PADDLE_Y - 14 && g.y < PADDLE_Y + 14 && Math.abs(g.x - at) < width / 2 + 10) {
                it.remove();
                score += 25;
                beep(1.8f);
                burst(g.x, g.y, 0xFFFFFFFF, 10, 130);
                switch (g.kind) {
                    case 0 -> wide = 14;
                    case 1 -> split();
                    default -> lives = Math.min(5, lives + 1);
                }
            }
        }
    }

    private void split() {
        Ball from = balls.isEmpty() ? null : balls.get(0);
        if (from == null || from.held || balls.size() > 5) {
            return;
        }
        double a = Math.atan2(from.vy, from.vx);
        for (int s = -1; s <= 1; s += 2) {
            Ball b = new Ball();
            b.x = from.x;
            b.y = from.y;
            b.vx = (float) Math.cos(a + s * 0.35) * speed();
            b.vy = (float) Math.sin(a + s * 0.35) * speed();
            balls.add(b);
        }
    }

    private void move(Ball b, float dt) {
        if (b.held) {
            b.x = at;
            b.y = PADDLE_Y - 6 - R;
            return;
        }
        b.x += b.vx * dt;
        b.y += b.vy * dt;
        if (b.x < R && b.vx < 0 || b.x > W - R && b.vx > 0) {
            b.vx = -b.vx;
        }
        if (b.y < R && b.vy < 0) {
            b.vy = -b.vy;
        }
        if (b.vy > 0 && b.y > PADDLE_Y - 6 - R && b.y < PADDLE_Y + 8 && Math.abs(b.x - at) < width / 2 + R) {
            // Where it lands on the paddle decides where it goes.
            float k = Math.max(-1, Math.min(1, (b.x - at) / (width / 2)));
            double a = -Math.PI / 2 + k * 1.05;
            b.vx = (float) Math.cos(a) * speed();
            b.vy = (float) Math.sin(a) * speed();
            beep(1.1f);
        }
        int c0 = (int) ((b.x - R - LEFT_EDGE) / BW), c1 = (int) ((b.x + R - LEFT_EDGE) / BW), r0 = (int) ((b.y - R - TOP) / BH), r1 = (int) ((b.y + R - TOP) / BH);
        for (int r = Math.max(0, r0); r <= Math.min(ROWS - 1, r1); r++) {
            for (int c = Math.max(0, c0); c <= Math.min(COLS - 1, c1); c++) {
                if (wall[r][c] == 0) {
                    continue;
                }
                float x = LEFT_EDGE + c * BW, y = TOP + r * BH, nx = Math.max(x, Math.min(x + BW, b.x)), ny = Math.max(y, Math.min(y + BH, b.y));
                float dx = b.x - nx, dy = b.y - ny;
                if (dx * dx + dy * dy > R * R) {
                    continue;
                }
                if (Math.abs(dx) > Math.abs(dy)) {
                    b.vx = Math.copySign(b.vx, dx);
                } else {
                    b.vy = Math.copySign(b.vy, dy == 0 ? -b.vy : dy);
                }
                smash(r, c);
                return;
            }
        }
    }

    private void smash(int r, int c) {
        int v = wall[r][c];
        wall[r][c] = 0;
        left--;
        score += 10 + level * 2L;
        float x = LEFT_EDGE + (c + 0.5f) * BW, y = TOP + (r + 0.5f) * BH;
        burst(x, y, COLORS[v - 1], 9, 150);
        beep(1.2f + (ROWS - r) * 0.06f);
        if (random.nextInt(9) == 0 && gifts.size() < 3) {
            Gift g = new Gift();
            g.x = x;
            g.y = y;
            int k = random.nextInt(10);
            g.kind = k < 5 ? 0 : k < 9 ? 1 : 2;
            gifts.add(g);
        }
    }

    @Override
    void paint() {
        label("Level " + (level + 1), 46, 18, 14, 0xB3FFFFFF);
        hearts(lives);
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (wall[r][c] > 0) {
                    int col = COLORS[wall[r][c] - 1];
                    float x = LEFT_EDGE + c * BW + 1.5f, y = TOP + r * BH + 1.5f;
                    box(x, y, BW - 3, BH - 3, 4.5f, Colors.brighten(col, 0.2f), Colors.darken(col, 0.1f));
                    box(x + 4, y + 2, BW - 11, 2.2f, 1.1f, 0x66FFFFFF, 0x66FFFFFF);
                }
            }
        }
        for (Gift g : gifts) {
            int col = g.kind == 0 ? 0xFF3FC8E8 : g.kind == 1 ? 0xFFFFB63A : 0xFFFF5470;
            dot(g.x, g.y, 15, Colors.withAlpha(col, 0.25f));
            dot(g.x, g.y, 11, col);
            label(g.kind == 0 ? "W" : g.kind == 1 ? "3" : "+", g.x, g.y, 14, 0xFFFFFFFF);
        }
        paddle(at, PADDLE_Y, width, 12, wide > 0 && wide < 3 && (int) (wide * 6) % 2 == 0 ? 0xFFFFFFFF : 0xFF4FB8FF);
        for (Ball b : balls) {
            ball(b.held ? at : b.x, b.held ? PADDLE_Y - 6 - R : b.y, R);
        }
    }

    @Override
    protected String result() {
        return "Level " + (level + 1);
    }
}
