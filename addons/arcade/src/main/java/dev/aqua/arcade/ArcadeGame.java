package dev.aqua.arcade;

import dev.aqua.client.phone.games.GameApp;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.DrawContext;

import java.util.Random;

/** A game on a field of 360 x 560 units, scaled to the phone, with sparks and a paddle or ship steered by finger, mouse or keys. */
abstract class ArcadeGame extends GameApp {
    static final float W = 360, H = 560;
    private static final int SPARKS = 140;

    final Random random = new Random();
    /** Where the player is, in field units. */
    float at = W / 2;
    private Ui ui2d;
    private float ox, oy, k = 1, pointer = -1;
    private final float[] sx = new float[SPARKS], sy = new float[SPARKS], vx = new float[SPARKS], vy = new float[SPARKS], life = new float[SPARKS];
    private final int[] tint = new int[SPARKS];
    private int spark;
    private float shake;

    ArcadeGame(String id, String name, Icon icon, int top, int bottom) {
        super(id, name, icon, top, bottom);
    }

    abstract void paint();

    abstract void tick(float dt);

    @Override
    protected final void step(float dt) {
        for (int i = 0; i < SPARKS; i++) {
            if (life[i] > 0) {
                life[i] -= dt * 1.8f;
                sx[i] += vx[i] * dt;
                sy[i] += vy[i] * dt;
                vy[i] += 260 * dt;
            }
        }
        shake = Math.max(0, shake - dt * 4);
        int s = steer();
        if (s != 0) {
            at += s * 400 * dt;
        }
        tick(dt);
    }

    @Override
    protected final void board(Ui u, float x, float y, float w, float h) {
        ui2d = u;
        k = Math.min((w - 12) / W, h / H);
        ox = x + (w - W * k) / 2;
        oy = y + (h - H * k) / 2;
        // The pointer steers whenever it moves, also without pressing.
        if (u.mx >= 0 && u.my > y && Math.abs(u.mx - pointer) > 0.3f) {
            pointer = u.mx;
            if (state == State.PLAY) {
                at = (u.mx - ox) / k;
            }
        }
        u.round(ox, oy, W * k, H * k, 18, field());
        if (shake > 0) {
            ox += (float) Math.sin(shake * 40) * shake * 4;
        }
        u.clip(ox, oy, W * k, H * k);
        paint();
        for (int i = 0; i < SPARKS; i++) {
            if (life[i] > 0) {
                dot(sx[i], sy[i], 1 + 2.2f * life[i], Colors.fade(tint[i], Math.min(1, life[i] * 1.5f)));
            }
        }
        u.unclip();
    }

    int field() {
        return 0x40000000;
    }

    void clearSparks() {
        java.util.Arrays.fill(life, 0);
        shake = 0;
    }

    void burst(float x, float y, int color, int count, float speed) {
        for (int i = 0; i < count; i++) {
            int n = spark = (spark + 1) % SPARKS;
            double a = random.nextDouble() * Math.PI * 2;
            float v = speed * (0.3f + 0.7f * random.nextFloat());
            sx[n] = x;
            sy[n] = y;
            vx[n] = (float) Math.cos(a) * v;
            vy[n] = (float) Math.sin(a) * v;
            life[n] = 0.6f + 0.4f * random.nextFloat();
            tint[n] = color;
        }
    }

    void shake() {
        shake = 1;
    }

    // Drawing in field units.

    void dot(float x, float y, float r, int color) {
        R2D.circle(ui2d.ctx, ox + x * k, oy + y * k, r * k, color);
    }

    void box(float x, float y, float w, float h, float r, int top, int bottom) {
        R2D.roundGradientV(ui2d.ctx, ox + x * k, oy + y * k, w * k, h * k, r * k, top, bottom);
    }

    void line(float x0, float y0, float x1, float y1, float w, int color) {
        R2D.line(ui2d.ctx, ox + x0 * k, oy + y0 * k, ox + x1 * k, oy + y1 * k, w * k, color);
    }

    void label(String s, float x, float y, float size, int color) {
        ui2d.center(s, ox + x * k, oy + y * k, size, Ui.B, color);
    }

    /** A field position on the screen, and the size of one unit there. */
    float[] place(float x, float y) {
        return new float[]{ox + x * k, oy + y * k, k};
    }

    DrawContext ctx() {
        return ui2d.ctx;
    }

    void hearts(int n) {
        for (int i = 0; i < n; i++) {
            ui2d.icon(Icon.HEART, ox + (W - 18 - i * 20) * k, oy + 18 * k, 15 * k, 0xFFFF5470);
        }
    }

    /** A capsule with a light edge: paddles. */
    void paddle(float x, float y, float w, float h, int color) {
        box(x - w / 2, y - h / 2 + 3, w, h, h / 2, 0x40000000, 0x40000000);
        box(x - w / 2, y - h / 2, w, h, h / 2, Colors.brighten(color, 0.25f), color);
        box(x - w / 2 + h * 0.4f, y - h * 0.32f, w - h * 0.8f, h * 0.2f, h * 0.1f, 0x80FFFFFF, 0x80FFFFFF);
    }

    void ball(float x, float y, float r) {
        dot(x, y, r * 1.9f, 0x22FFFFFF);
        dot(x, y, r, 0xFFFFFFFF);
    }
}
