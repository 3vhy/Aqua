package dev.aqua.client.phone.games;

import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/** Eat, grow and do not bite yourself. */
public final class SnakeGame extends GameApp {
    private static final int W = 15, H = 19;
    private static final int[] DX = {-1, 1, 0, 0}, DY = {0, 0, -1, 1};

    /** Head first: cells as y * W + x. */
    private final List<Integer> body = new ArrayList<>();
    private final Deque<Integer> turns = new ArrayDeque<>();
    private final Random random = new Random();
    private int dir, food, tail, gold;
    private float t, goldLeft, eaten;

    public SnakeGame() {
        super("gsnake", "Snake", Icon.PULSE, 0xFF7BD857, 0xFF2F9B3F);
    }

    @Override
    public void drawIcon(DrawContext c, float x, float y, float s, float a) {
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.withAlpha(0x8BE066, a), Colors.withAlpha(0x2F9B3F, a));
        int g = Colors.withAlpha(0xFFFFFF, a);
        float[][] p = {{0.26f, 0.72f}, {0.26f, 0.48f}, {0.50f, 0.48f}, {0.50f, 0.28f}, {0.72f, 0.28f}};
        for (int i = 1; i < p.length; i++) {
            R2D.line(c, x + s * p[i - 1][0], y + s * p[i - 1][1], x + s * p[i][0], y + s * p[i][1], s * 0.15f, g);
            R2D.circle(c, x + s * p[i][0], y + s * p[i][1], s * 0.075f, g);
        }
        R2D.circle(c, x + s * 0.26f, y + s * 0.72f, s * 0.075f, g);
        R2D.circle(c, x + s * 0.72f, y + s * 0.28f, s * 0.10f, g);
        R2D.circle(c, x + s * 0.75f, y + s * 0.26f, s * 0.025f, Colors.withAlpha(0x1D4A20, a));
        R2D.circle(c, x + s * 0.72f, y + s * 0.66f, s * 0.085f, Colors.withAlpha(0xFF453A, a));
    }

    @Override
    protected int back(boolean bottom) {
        return bottom ? 0xFF0C2A1B : 0xFF14402A;
    }

    @Override
    protected String hint() {
        return "Swipe or use the arrow keys";
    }

    @Override
    protected void reset() {
        body.clear();
        turns.clear();
        dir = RIGHT;
        for (int i = 0; i < 4; i++) {
            body.add(9 * W + 5 - i);
        }
        tail = body.get(3);
        t = 0;
        gold = -1;
        place();
    }

    private int free() {
        int at;
        do {
            at = random.nextInt(W * H);
        } while (body.contains(at) || at == food || at == gold);
        return at;
    }

    private void place() {
        if (body.size() >= W * H - 2) {
            over();
            return;
        }
        food = free();
    }

    @Override
    protected void direction(int d) {
        int last = turns.isEmpty() ? dir : turns.peekLast();
        if (d != last && (d ^ 1) != last && turns.size() < 3) {
            turns.add(d);
        }
    }

    @Override
    protected void step(float dt) {
        eaten = Math.max(0, eaten - dt * 4);
        if (gold >= 0 && (goldLeft -= dt) <= 0) {
            gold = -1;
        }
        t += dt * Math.min(13, 6.2f + (body.size() - 4) * 0.11f);
        while (t >= 1 && state == State.PLAY) {
            t -= 1;
            if (!turns.isEmpty()) {
                dir = turns.poll();
            }
            int head = body.get(0), x = head % W + DX[dir], y = head / W + DY[dir];
            int to = y * W + x;
            if (x < 0 || y < 0 || x >= W || y >= H || body.subList(0, body.size() - 1).contains(to)) {
                t = 0;
                over();
                return;
            }
            body.add(0, to);
            tail = body.get(body.size() - 1);
            if (to == food) {
                score += 10;
                eaten = 1;
                beep(1.4f);
                place();
                if (score % 80 == 0) {
                    gold = free();
                    goldLeft = 6;
                }
            } else {
                body.remove(body.size() - 1);
                if (to == gold) {
                    score += 50;
                    gold = -1;
                    eaten = 1;
                    beep(1.8f);
                }
            }
        }
    }

    @Override
    protected void board(Ui u, float x, float y, float w, float h) {
        float c = Math.min((w - 24) / W, (h - 8) / H), bx = x + (w - c * W) / 2, by = y + (h - c * H) / 2;
        u.round(bx - 5, by - 5, c * W + 10, c * H + 10, 14, 0xFF0A2316);
        for (int i = 0; i < W * H; i++) {
            if ((i % W + i / W) % 2 == 0) {
                R2D.rect(u.ctx, bx + (i % W) * c, by + (i / W) * c, c, c, 0xFF1D5535);
            } else {
                R2D.rect(u.ctx, bx + (i % W) * c, by + (i / W) * c, c, c, 0xFF1A4D30);
            }
        }
        float pulse = 1 + 0.07f * (float) Math.sin(System.currentTimeMillis() % 100000 / 170.0);
        float fx = bx + (food % W + 0.5f) * c, fy = by + (food / W + 0.5f) * c;
        R2D.circle(u.ctx, fx, fy + c * 0.08f, c * 0.40f * pulse, 0x40000000);
        R2D.circle(u.ctx, fx, fy, c * 0.37f * pulse, 0xFFFF453A);
        R2D.circle(u.ctx, fx - c * 0.11f, fy - c * 0.12f, c * 0.09f, 0xB3FFFFFF);
        R2D.line(u.ctx, fx, fy - c * 0.32f, fx + c * 0.10f, fy - c * 0.50f, c * 0.09f, 0xFF8AD45A);
        if (gold >= 0) {
            float gx = bx + (gold % W + 0.5f) * c, gy = by + (gold / W + 0.5f) * c;
            R2D.circle(u.ctx, gx, gy, c * 0.62f * Math.min(1, goldLeft / 2), 0x33FFD60A);
            R2D.circle(u.ctx, gx, gy, c * 0.38f * pulse, 0xFFFFD60A);
            u.icon(Icon.STAR, gx, gy, c * 0.5f, 0xFFB36B00);
        }
        float k = state == State.PLAY || state == State.PAUSED ? t : 0;
        int n = body.size();
        // From tail to head, sliding along the path.
        float px = 0, py = 0;
        for (int i = n - 1; i >= 0; i--) {
            int at = body.get(i), was = i + 1 < n ? body.get(i + 1) : tail;
            float ax = was % W + (at % W - was % W) * k, ay = was / W + (at / W - was / W) * k;
            float sx = bx + (ax + 0.5f) * c, sy = by + (ay + 0.5f) * c, f = (float) i / n;
            int col = Colors.lerp(0xFFB8F06A, 0xFF3FB65A, f);
            float r = c * (0.42f - 0.12f * Math.max(0, f - 0.6f) / 0.4f);
            if (i < n - 1) {
                R2D.line(u.ctx, px, py, sx, sy, r * 2, col);
            }
            R2D.circle(u.ctx, sx, sy, r + (i == 0 ? c * (0.05f + 0.10f * eaten) : 0), col);
            px = sx;
            py = sy;
        }
        for (int s = -1; s <= 1; s += 2) {
            float ex = px + DX[dir] * c * 0.12f + DY[dir] * s * c * 0.20f, ey = py + DY[dir] * c * 0.12f + DX[dir] * s * c * 0.20f;
            R2D.circle(u.ctx, ex, ey, c * 0.125f, 0xFFFFFFFF);
            R2D.circle(u.ctx, ex + DX[dir] * c * 0.05f, ey + DY[dir] * c * 0.05f, c * 0.065f, 0xFF12301C);
        }
    }

    @Override
    protected String result() {
        return body.size() > 40 ? "Huge snake" : "Ouch";
    }
}
