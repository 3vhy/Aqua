package dev.aqua.client.phone.games;

import dev.aqua.client.phone.ui.Digits;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** A bee that only flies while you tap. */
public final class HopperGame extends GameApp {
    /** Everything is in units of the board's height. */
    private static final float GAP = 0.27f, BEE = 0.036f, WALL = 0.13f, GROUND = 0.92f;

    private static final class Wall {
        float x, gap;
        boolean done;
    }

    private final List<Wall> walls = new ArrayList<>();
    private final Random random = new Random();
    private float y, v, way, flap, wide = 0.6f;

    public HopperGame() {
        super("ghopper", "Busy Bee", Icon.WING, 0xFF8ADCF5, 0xFF4FB3E6);
    }

    @Override
    public void drawIcon(DrawContext c, float x, float y, float s, float a) {
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.withAlpha(0x8ADCF5, a), Colors.withAlpha(0x3FA4DF, a));
        R2D.round(c, x + s * 0.68f, y + s * 0.56f, s * 0.20f, s * 0.44f, s * 0.03f, Colors.withAlpha(0xF2A33A, a));
        R2D.round(c, x + s * 0.68f, y, s * 0.20f, s * 0.20f, s * 0.03f, Colors.withAlpha(0xF2A33A, a));
        bee(c, x + s * 0.40f, y + s * 0.46f, s * 0.19f, 0.6f, a);
    }

    private static void bee(DrawContext c, float x, float y, float r, float wing, float a) {
        float w = (float) Math.sin(wing * Math.PI * 2) * r * 0.35f;
        R2D.circle(c, x - r * 0.35f, y - r * 1.05f + w, r * 0.62f, Colors.withAlpha(0xFFFFFF, 0.75f * a));
        R2D.circle(c, x + r * 0.25f, y - r * 1.1f + w, r * 0.55f, Colors.withAlpha(0xFFFFFF, 0.85f * a));
        R2D.round(c, x - r * 1.25f, y - r * 0.86f, r * 2.5f, r * 1.72f, r * 0.86f, Colors.withAlpha(0xFFCB2E, a));
        R2D.round(c, x - r * 0.62f, y - r * 0.84f, r * 0.34f, r * 1.68f, r * 0.1f, Colors.withAlpha(0x3A2A12, a));
        R2D.round(c, x + r * 0.02f, y - r * 0.86f, r * 0.34f, r * 1.72f, r * 0.1f, Colors.withAlpha(0x3A2A12, a));
        R2D.circle(c, x + r * 0.78f, y - r * 0.18f, r * 0.24f, Colors.withAlpha(0xFFFFFF, a));
        R2D.circle(c, x + r * 0.85f, y - r * 0.16f, r * 0.13f, Colors.withAlpha(0x22180A, a));
    }

    @Override
    protected int back(boolean bottom) {
        return bottom ? 0xFFCDF1FB : 0xFF6CC9EE;
    }

    @Override
    protected String hint() {
        return "Tap or press Space to fly";
    }

    @Override
    protected void reset() {
        walls.clear();
        y = 0.42f;
        v = 0;
        way = 0;
    }

    @Override
    protected void pressed(float x, float yy) {
        if (state == State.PLAY) {
            action();
        }
    }

    @Override
    protected void action() {
        v = -0.74f;
        flap = 1;
        beep(1.6f);
    }

    @Override
    protected void step(float dt) {
        v += 2.35f * dt;
        y += v * dt;
        flap = Math.max(0, flap - dt * 3);
        float speed = 0.33f + Math.min(0.14f, score * 0.004f);
        way += speed * dt;
        if (walls.isEmpty() || walls.get(walls.size() - 1).x < wide - 0.44f) {
            Wall n = new Wall();
            n.x = wide + 0.08f;
            n.gap = 0.10f + GAP / 2 + random.nextFloat() * (GROUND - 0.20f - GAP);
            walls.add(n);
        }
        float bx = wide * 0.3f;
        for (Iterator<Wall> it = walls.iterator(); it.hasNext(); ) {
            Wall q = it.next();
            q.x -= speed * dt;
            if (!q.done && q.x + WALL < bx) {
                q.done = true;
                score++;
                beep(2f);
            }
            if (q.x < -WALL - 0.05f) {
                it.remove();
            } else if (bx + BEE * 0.9f > q.x && bx - BEE * 0.9f < q.x + WALL && (y - BEE * 0.75f < q.gap - GAP / 2 || y + BEE * 0.75f > q.gap + GAP / 2)) {
                over();
            }
        }
        if (y > GROUND - BEE || y < -0.1f) {
            y = Math.min(y, GROUND - BEE);
            over();
        }
    }

    @Override
    protected void board(Ui u, float x, float by, float w, float h) {
        h = u.h - by;
        wide = w / h;
        float s = h;
        for (int i = 0; i < 5; i++) {
            float cx = ((i * 0.31f - way * 0.10f) % 1.4f + 1.4f) % 1.4f - 0.2f, cy = 0.10f + (i * 37 % 50) / 100f * 0.7f;
            float r = 0.030f + i % 3 * 0.010f;
            int c = 0x73FFFFFF;
            u.round(x + (cx - r * 2) * s, by + cy * s, r * 4.6f * s, r * 1.5f * s, r * 0.75f * s, c);
            R2D.circle(u.ctx, x + cx * s, by + cy * s, r * s, c);
        }
        for (int i = 0; i < 9; i++) {
            float cx = ((i * 0.22f - way * 0.3f) % 1.98f + 1.98f) % 1.98f - 0.3f;
            R2D.circle(u.ctx, x + cx * s, by + (GROUND + 0.05f) * s, (0.13f + i % 3 * 0.02f) * s, i % 2 == 0 ? 0xFF9ADB8A : 0xFF86CF7B);
        }
        for (Wall q : walls) {
            pipe(u, x + q.x * s, by - 4, WALL * s, (q.gap - GAP / 2) * s + 4, true);
            pipe(u, x + q.x * s, by + (q.gap + GAP / 2) * s, WALL * s, (GROUND - q.gap - GAP / 2) * s, false);
        }
        R2D.rect(u.ctx, 0, by + GROUND * s, u.w, (1 - GROUND) * s, 0xFFE9C97F);
        R2D.rect(u.ctx, 0, by + GROUND * s, u.w, 0.016f * s, 0xFF6CC05B);
        for (int i = 0; i < 14; i++) {
            float gx = ((i * 0.09f - way) % 1.26f + 1.26f) % 1.26f - 0.1f;
            u.round(x + gx * s, by + (GROUND + 0.034f) * s, 0.04f * s, 0.008f * s, 2, 0xFFD6B061);
        }
        float bob = state == State.READY ? (float) Math.sin(System.currentTimeMillis() % 100000 / 220.0) * 0.012f : 0;
        bee(u.ctx, x + w * 0.3f, by + (y + bob) * s, BEE * s, state == State.OVER ? 0 : System.currentTimeMillis() % 160 / 160f, 1);
        if (state == State.PLAY) {
            Digits.center(u.ctx, String.valueOf(score), x + w / 2 + 2, by + 0.07f * s + 3, 58, true, 0x33000000);
            Digits.center(u.ctx, String.valueOf(score), x + w / 2, by + 0.07f * s, 58, true, 0xFFFFFFFF);
        }
    }

    private static void pipe(Ui u, float x, float y, float w, float h, boolean top) {
        if (h < 2) {
            return;
        }
        R2D.roundGradientH(u.ctx, x + w * 0.06f, y, w * 0.88f, h, 0, 0xFFFFC04A, 0xFFE8892B);
        R2D.rect(u.ctx, x + w * 0.16f, y, w * 0.10f, h, 0x55FFFFFF);
        float ch = w * 0.34f, cy = top ? y + h - ch : y;
        R2D.roundGradientH(u.ctx, x, cy, w, ch, 5, 0xFFFFCB62, 0xFFE07E22);
        u.round(x + w * 0.12f, cy + ch * 0.2f, w * 0.10f, ch * 0.6f, 3, 0x66FFFFFF);
    }

    @Override
    protected String result() {
        return "Bump!";
    }
}
