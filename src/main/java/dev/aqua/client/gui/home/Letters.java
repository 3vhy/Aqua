package dev.aqua.client.gui.home;

import dev.aqua.client.design.Paint;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Random;
import java.util.function.Supplier;

/**
 * The big extruded AQUA letters standing on the landscape. They drop into place one by one, breathe
 * a little, and a tiny player in your own skin runs along the ground, hops from letter to letter and
 * now and then kicks the last one away (Recall letters puts them back; clicking a letter flicks it
 * too). Everything runs on a seconds clock and loops without a visible reset: the runner leaves the
 * screen on the right and comes back from the left.
 */
public final class Letters {
    private static final String WORD = "AQUA";
    private static final float LOOP = 13f;

    private final float[] restX = new float[WORD.length()], widths = new float[WORD.length()];
    private final float[] ox = new float[WORD.length()], oy = new float[WORD.length()], rot = new float[WORD.length()];
    private final float[] vx = new float[WORD.length()], vy = new float[WORD.length()], vr = new float[WORD.length()];
    private final boolean[] flying = new boolean[WORD.length()];
    private final Anim[] recall = new Anim[WORD.length()];
    private final float[] recallFromX = new float[WORD.length()], recallFromY = new float[WORD.length()], recallFromR = new float[WORD.length()];
    private final long start = System.nanoTime();
    private float lastT;
    private int lastLoop = -1;
    private boolean kickedThisLoop;
    private final boolean runner;
    /** Grass at the letters' feet and a shadow on the ground (the title screen's landscape). */
    private final boolean ground;
    private final float scale;
    private float size, baseline, capH;
    private final Random random = new Random();
    @Nullable private Supplier<SkinTextures> skin;

    public Letters(boolean runner, float scale) {
        this.runner = runner;
        this.ground = runner;
        this.scale = scale;
        for (int i = 0; i < recall.length; i++) {
            recall[i] = new Anim(1f, 650f);
        }
    }

    public float time() {
        return (System.nanoTime() - start) / 1.0e9f;
    }

    /** Whether any letter is away (the screen shows a Recall letters button then). */
    public boolean anyAway() {
        for (boolean f : flying) {
            if (f) {
                return true;
            }
        }
        return false;
    }

    public void recallAll() {
        for (int i = 0; i < flying.length; i++) {
            if (flying[i]) {
                flying[i] = false;
                recallFromX[i] = ox[i];
                recallFromY[i] = oy[i];
                recallFromR[i] = rot[i];
                recall[i].snap(0f).target(1f);
            }
        }
    }

    private void kick(int i, float w, float h, float dirX) {
        if (flying[i]) {
            return;
        }
        flying[i] = true;
        vx[i] = dirX * (0.35f + random.nextFloat() * 0.3f) * w;
        vy[i] = -(0.9f + random.nextFloat() * 0.4f) * h;
        vr[i] = (random.nextFloat() - 0.5f) * 9f;
    }

    /** Flicks the letter under the mouse; true if there was one. */
    public boolean click(double mx, double my, float w, float h) {
        for (int i = 0; i < WORD.length(); i++) {
            float x = restX[i] + ox[i], y = baseline - capH + oy[i];
            if (!flying[i] && mx >= x && mx <= x + widths[i] && my >= y && my <= baseline + oy[i]) {
                kick(i, w, h, mx < x + widths[i] / 2f ? 1f : -1f);
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ layout and drawing

    private void layout(float w, float h, float cx) {
        size = h * 0.235f * scale;
        float tracking = size * 0.04f;
        float total = AquaFont.width(WORD, size, Weight.BOLD, tracking);
        float x = cx - total / 2f;
        for (int i = 0; i < WORD.length(); i++) {
            String c = String.valueOf(WORD.charAt(i));
            widths[i] = AquaFont.width(c, size, Weight.BOLD);
            restX[i] = x;
            x += widths[i] + tracking;
        }
        baseline = h * Night.HORIZON + h * 0.012f;
        capH = AquaFont.capHeight(size);
    }

    /**
     * Draws the letters (and the runner). {@code cx} is the word's centre, {@code px, py} the mouse
     * parallax in -1..1, {@code intro} 0..1 drops the letters in.
     */
    public void draw(DrawContext ctx, float w, float h, float cx, float px, float py, float alpha) {
        float t = time();
        float dt = Math.min(0.05f, Math.max(0f, t - lastT));
        lastT = t;
        layout(w, h, cx);
        float parX = -px * 0.045f * w, parY = -py * 0.02f * h;
        // Physics for letters that were kicked or flicked.
        for (int i = 0; i < WORD.length(); i++) {
            if (flying[i]) {
                vy[i] += 2.4f * h * dt;
                ox[i] += vx[i] * dt;
                oy[i] += vy[i] * dt;
                rot[i] += vr[i] * dt;
                if (oy[i] > h * 1.2f) {
                    vy[i] = 0;
                    vx[i] = 0;
                    vr[i] = 0;
                }
            } else {
                float k = Anim.easeOutBack(recall[i].get());
                ox[i] = recallFromX[i] * (1 - k);
                oy[i] = recallFromY[i] * (1 - k);
                rot[i] = recallFromR[i] * (1 - Math.min(1f, k));
            }
        }
        // Soft glow and a ground shadow behind the word.
        float wordW = restX[WORD.length() - 1] + widths[WORD.length() - 1] - restX[0];
        Paint.radial(ctx, cx + parX, baseline - capH * 0.45f + parY, wordW * 0.75f, Colors.withAlpha(0xFFFFFF, 0.075f * alpha));
        if (ground) {
            R2D.roundGradientV(ctx, restX[0] + parX - 6, baseline + parY - 2, wordW + 12, h * 0.05f, h * 0.02f,
                    Colors.withAlpha(0xFF000000, 0.55f * alpha), 0);
        }
        for (int i = 0; i < WORD.length(); i++) {
            float drop = 1f - Anim.easeOutBack(Math.max(0f, Math.min(1f, (t - 0.15f - i * 0.13f) / 0.75f)));
            float la = Math.max(0f, Math.min(1f, (t - 0.15f - i * 0.13f) / 0.25f)) * alpha;
            if (la <= 0.003f) {
                continue;
            }
            float breathe = (float) Math.sin(t * 1.3f + i * 0.9f) * h * 0.002f;
            float x = restX[i] + ox[i] + parX;
            float y = baseline - capH + oy[i] + parY + breathe - drop * h * 0.55f;
            letter(ctx, String.valueOf(WORD.charAt(i)), x, y, widths[i], rot[i] + drop * (i % 2 == 0 ? -0.5f : 0.4f), la, i);
        }
        if (runner) {
            runner(ctx, w, h, t, parX, parY, alpha);
        }
    }

    /** One extruded letter: dark side layers, then the lit face, then a bright rim on top. */
    private void letter(DrawContext ctx, String c, float x, float y, float lw, float rotation, float a, int index) {
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x + lw / 2f, y + capH / 2f);
        m.rotate(rotation);
        float lx = -lw / 2f, ly = -capH / 2f - (AquaFont.height(size, Weight.BOLD) - capH) * 0.62f;
        int depth = Math.max(4, Math.round(size * 0.07f));
        float step = size * 0.011f;
        for (int k = depth; k >= 1; k--) {
            int shade = Colors.lerp(0xFF5C5C64, 0xFF1C1C20, k / (float) depth);
            AquaFont.draw(ctx, c, lx + k * step * 0.55f, ly + k * step, size, Weight.BOLD, Colors.withAlpha(shade, a));
        }
        // Face: white, a touch cooler towards the bottom (drawn as two passes for a soft gradient).
        AquaFont.draw(ctx, c, lx, ly, size, Weight.BOLD, Colors.withAlpha(0xFFDCDCE2, a));
        m.pushMatrix();
        m.translate(0, -size * 0.008f);
        AquaFont.draw(ctx, c, lx, ly, size, Weight.BOLD, Colors.withAlpha(0xFFF7F7FA, 0.85f * a));
        m.popMatrix();
        if (!ground) {
            m.popMatrix();
            return;
        }
        // Grass and snow clinging to the foot of the letter.
        Random r = new Random(31L * index + 7);
        float px = Math.max(1f, size * 0.022f);
        float foot = capH / 2f - px * 0.5f;
        for (float gx = -lw / 2f; gx < lw / 2f; gx += px) {
            if (r.nextFloat() < 0.55f) {
                int g = 0xFF000000 | (r.nextBoolean() ? 0x1E1E22 : 0x34343A);
                float gh = px * (1 + r.nextInt(3));
                R2D.rect(ctx, gx, foot - gh + px, px, gh, Colors.withAlpha(g, a));
            }
        }
        m.popMatrix();
    }

    // ------------------------------------------------------------------ the runner

    private Identifier skinTexture() {
        MinecraftClient mc = MinecraftClient.getInstance();
        try {
            SkinTextures s;
            if (mc.player != null) {
                s = mc.player.getSkin();
            } else {
                if (skin == null) {
                    skin = mc.getSkinProvider().supplySkinTextures(mc.getGameProfile(), false);
                }
                s = skin.get();
            }
            if (s != null && s.body() != null) {
                return s.body().texturePath();
            }
        } catch (RuntimeException ignored) {
            // fall through to the default skin
        }
        return Identifier.ofVanilla("textures/entity/player/wide/steve.png");
    }

    private void runner(DrawContext ctx, float w, float h, float t, float parX, float parY, float alpha) {
        int loop = (int) (t / LOOP);
        float lt = t - loop * LOOP;
        if (loop != lastLoop) {
            lastLoop = loop;
            kickedThisLoop = false;
        }
        if (t < 1.4f) {
            return; // let the letters land first
        }
        float p = h * 0.0029f; // one skin pixel
        float speed = w * 0.16f;
        float ground = baseline + parY;
        // Path: run in from the left, hop onto each letter still in place, hop down, run out right.
        float x0 = -0.08f * w, xEnd = w * 1.08f;
        float hop = 0.42f;
        float x = x0, y = ground, tCursor = 0f;
        boolean air = false;
        float rx = x0, ry = ground;
        boolean found = false;
        float prevX = x0, prevY = ground;
        for (int i = 0; i <= WORD.length() && !found; i++) {
            boolean last = i == WORD.length();
            float tx, ty, tw;
            if (last) {
                tx = restX[WORD.length() - 1] + widths[WORD.length() - 1] + parX + w * 0.04f;
                ty = ground;
                tw = 0;
            } else {
                if (flying[i]) {
                    continue;
                }
                tx = restX[i] + parX + widths[i] * 0.12f;
                ty = baseline - capH + parY;
                tw = widths[i] * 0.76f;
            }
            // Run on the current surface up to the take-off point.
            float takeoff = tx - w * 0.035f;
            float runT = Math.max(0f, (takeoff - prevX) / speed);
            if (lt < tCursor + runT) {
                rx = prevX + (lt - tCursor) * speed;
                ry = prevY;
                found = true;
                break;
            }
            tCursor += runT;
            float sx = Math.max(prevX, takeoff);
            // Hop.
            if (lt < tCursor + hop) {
                float k = (lt - tCursor) / hop;
                rx = sx + (tx - sx) * k;
                float arcTop = Math.min(prevY, ty) - h * 0.07f;
                ry = (1 - k) * (1 - k) * prevY + 2 * (1 - k) * k * arcTop + k * k * ty;
                air = true;
                found = true;
                break;
            }
            tCursor += hop;
            if (!last && i == WORD.length() - 1 && loop % 2 == 1 && !kickedThisLoop) {
                kickedThisLoop = true;
                kick(i, w, h, 1f);
            }
            prevX = tx;
            prevY = ty;
            if (!last) {
                float acrossT = tw / speed;
                if (lt < tCursor + acrossT) {
                    rx = tx + (lt - tCursor) * speed;
                    ry = ty;
                    found = true;
                    break;
                }
                tCursor += acrossT;
                prevX = tx + tw;
            }
        }
        if (!found) {
            rx = prevX + (lt - tCursor) * speed;
            ry = ground;
            if (rx > xEnd) {
                return;
            }
        }
        drawRunner(ctx, rx, ry, p, t, air, alpha);
    }

    /** A side view of the player (facing right) built from the skin's side faces. */
    private void drawRunner(DrawContext ctx, float x, float feet, float p, float t, boolean air, float alpha) {
        Identifier tex = skinTexture();
        float phase = t * 11f;
        float leg = air ? 0.55f : (float) Math.sin(phase) * 0.7f;
        float arm = air ? -0.9f : -(float) Math.sin(phase) * 0.7f;
        float bob = air ? 0 : Math.abs((float) Math.sin(phase)) * p * 0.8f;
        int dim = Colors.withAlpha(0xFF8A8A8E, alpha), lit = Colors.withAlpha(0xFFFFFFFF, alpha);
        float hip = feet - 12 * p - bob;
        float shoulder = hip - 10 * p;
        var m = ctx.getMatrices();
        // Back arm and leg first, darker.
        limb(ctx, tex, x, shoulder, p, -arm, 40, 52, dim);
        limb(ctx, tex, x, hip, p, -leg, 24, 52, dim);
        // Body.
        R2D.textureRegionNearest(ctx, tex, x - 2 * p, hip - 12 * p, 4 * p, 12 * p, 16 / 64f, 20 / 64f, 20 / 64f, 32 / 64f, lit);
        limb(ctx, tex, x, hip, p, leg, 0, 20, lit);
        limb(ctx, tex, x, shoulder, p, arm, 40, 20, lit);
        // Head, with the hat layer.
        float hx = x - 4 * p, hy = hip - 20 * p;
        R2D.textureRegionNearest(ctx, tex, hx, hy, 8 * p, 8 * p, 16 / 64f, 8 / 64f, 24 / 64f, 16 / 64f, lit);
        R2D.textureRegionNearest(ctx, tex, hx - 0.5f * p, hy - 0.5f * p, 9 * p, 9 * p, 48 / 64f, 8 / 64f, 56 / 64f, 16 / 64f, lit);
        m.pushMatrix();
        m.popMatrix();
    }

    private static void limb(DrawContext ctx, Identifier tex, float x, float pivotY, float p, float angle, int u, int v, int color) {
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(x, pivotY);
        m.rotate(angle);
        R2D.textureRegionNearest(ctx, tex, -2 * p, -2 * p, 4 * p, 12 * p, u / 64f, v / 64f, (u + 4) / 64f, (v + 12) / 64f, color);
        m.popMatrix();
    }
}
