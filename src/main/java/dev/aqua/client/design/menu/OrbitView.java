package dev.aqua.client.design.menu;

import dev.aqua.client.design.Logo;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.DrawContext;

/**
 * Where the menu opens: Aqua's drop in the middle and the places around it as planets on a tilted
 * ring. The one in front is lit and named; turning the ring brings another to the front. Sizes are
 * for a 590 x 394 layout and scale with the window.
 */
final class OrbitView {
    private final Tab[] tabs = Tab.planets();
    private final int n = tabs.length;
    private static final double TILT = Math.toRadians(-9.03);
    private static final float CO = (float) Math.cos(TILT);
    private static final float SI = (float) Math.sin(TILT);
    private static final int WHITE = 0xFFFFFFFF;

    private final MenuScreen menu;
    private final Spring rot = new Spring(0f, Motion.BOUNCY);
    private final Spring[] captions = new Spring[n];
    private final Spring[] hovers = new Spring[n];
    private final int[] order = new int[n];
    private final float[] px = new float[n];
    private final float[] py = new float[n];
    private final float[] depth = new float[n];
    private final float[] size = new float[n];
    private int target;
    private int pressed = -1;
    private boolean dragging;
    private boolean moved;
    private float startX;
    private float startR;

    OrbitView(MenuScreen menu, Tab start) {
        this.menu = menu;
        target = index(start);
        rot.snap(target);
        for (int i = 0; i < n; i++) {
            captions[i] = new Spring(Motion.FADE);
            hovers[i] = new Spring(Motion.SNAPPY);
        }
    }

    private int index(Tab t) {
        for (int i = 0; i < n; i++) {
            if (tabs[i] == t.home()) {
                return i;
            }
        }
        return 0;
    }

    Tab selected() {
        return tabs[Math.floorMod(target, n)];
    }

    void turn(int steps) {
        target += steps;
        UiSounds.click(steps > 0 ? 1.05f : 0.95f);
    }

    /** Turns the shorter way round until this place is in front. */
    void turnTo(Tab t) {
        int d = index(t) - Math.floorMod(target, n);
        if (d > n / 2) {
            d -= n;
        } else if (d < -n / 2) {
            d += n;
        }
        target += d;
    }

    private static float scale(float w, float h) {
        return Math.min(w / 590f, h / 394f);
    }

    /** {@code away} runs to 1 while a page opens: the orbit rises and fades. */
    void frame(Gui g, float w, float h, float a, float away) {
        DrawContext ctx = g.ctx;
        float s = scale(w, h);
        float cx = w * 0.5f;
        float cy = h * 0.439f;
        float rx = Math.min(w * 0.36f, 216.7f * s);
        float ry = 65.45f * s;
        float hud = Math.max(s, Math.min(1.45f, w / 430f));
        Logo.word(ctx, cx, 25.1f * hud, 9f * hud, a);
        menu.searchPill(w - 28f * hud, 27.5f * hud, a);
        g.translate(0, -30f * away);

        // Turning: the wheel, or dragging anywhere across the ring.
        float wheel = g.scrollIn(0, 0, w, h);
        if (wheel != 0 && !dragging) {
            turn(wheel < 0 ? 1 : -1);
        }
        boolean grabbed = g.clicked && g.hover(0, cy - 114f * s, w, 230f * s);
        if (grabbed) {
            dragging = true;
            moved = false;
            startX = g.mx;
            startR = rot.get();
            pressed = -1;
        }
        if (dragging && g.down && !g.blocked && Math.abs(g.mx - startX) > 2.5f * s) {
            moved = true;
        }
        if (dragging && moved && !g.blocked) {
            rot.snap(startR + (g.mx - startX) / (rx * 0.62f));
        }
        if (dragging && (g.released || !g.down || g.blocked)) {
            dragging = false;
            if (moved) {
                target = Math.round(rot.target());
            }
        }
        if (!dragging) {
            rot.target(target);
        }

        float r = rot.get();
        int front = Math.floorMod(Math.round(r), n);
        float lit = Math.max(0f, 1f - Math.abs(r - Math.round(r)) * 2f);
        for (int i = 0; i < n; i++) {
            double an = Math.PI / 2 + (i - r) * 2 * Math.PI / n;
            float ox = rx * (float) Math.cos(an);
            float oy = ry * (float) Math.sin(an);
            px[i] = cx + ox * CO - oy * SI;
            py[i] = cy + ox * SI + oy * CO;
            depth[i] = 0.5f + 0.5f * (float) Math.sin(an);
            size[i] = (19f + 24f * depth[i] + (i == front ? 3.4f * lit : 0f)) * s;
            int k = i;
            for (; k > 0 && depth[order[k - 1]] > depth[i]; k--) {
                order[k] = order[k - 1];
            }
            order[k] = i;
        }
        int hot = -1;
        for (int k = n - 1; k >= 0 && hot < 0; k--) {
            int i = order[k];
            float rad = size[i] * 0.53f;
            float dx = g.mx - px[i];
            float dy = g.my - py[i];
            if (!moved && dx * dx + dy * dy <= rad * rad && g.hover(px[i] - rad, py[i] - rad, rad * 2, rad * 2)) {
                hot = i;
            }
            g.place("planet." + tabs[i].name(), px[i] - rad, py[i] - rad, rad * 2, rad * 2);
        }
        if (grabbed) {
            pressed = hot;
        }
        if (g.released || !g.down && moved) {
            if (!moved && hot >= 0 && pressed == hot && !g.blocked) {
                if (hot == front && Math.abs(r - target) < 0.3f) {
                    menu.openTab(tabs[hot]);
                } else {
                    turnTo(tabs[hot]);
                    UiSounds.click(1.05f);
                }
            }
            moved = false;
            pressed = -1;
        }

        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(cx, cy);
        ctx.getMatrices().rotate((float) TILT);
        int left = Tokens.gradientStart();
        int right = Tokens.gradientEnd();
        Paint.ringGlow(ctx, 0, 0, rx, ry, 1.35f * s, 5f * s, 0.018f, Colors.withAlpha(left, 0.05f * a), Colors.withAlpha(right, 0.10f * a));
        Paint.ring(ctx, 0, 0, rx, ry, 1.15f * s, 0.018f, Colors.withAlpha(left, 0.40f * a), Colors.withAlpha(right, 0.55f * a));
        ctx.getMatrices().popMatrix();
        boolean logo = false;
        for (int k = 0; k < n; k++) {
            int i = order[k];
            if (!logo && depth[i] > 0.52f) {
                float bob = Motion.reduced() ? 0f : 1.05f * s * (float) Math.sin(System.nanoTime() % 6_000_000_000L * Math.PI / 3e9);
                Paint.radial(ctx, cx, cy - 10f * s, 70f * s, Colors.withAlpha(Tokens.accent(), 0.20f * a));
                Logo.draw(ctx, cx, cy - 11f * s + bob, 104f * s, a);
                dev.aqua.client.season.SnowyMenus.onLogo(ctx, cx, cy - 11f * s + bob, 104f * s, a);
                logo = true;
            }
            float cap = captions[i].target(i != front && depth[i] > 0.65f).get01();
            float hov = hovers[i].target(hot == i).get01();
            planet(ctx, tabs[i], px[i], py[i], size[i], depth[i], i == front ? lit : 0f, hov, cap, s, a);
        }
        Tab t = tabs[front];
        R2D.textCentered(ctx, t.label, cx, cy + 122.8f * s, 21.3f * s, Weight.BOLD, Colors.withAlpha(WHITE, a * (0.25f + 0.75f * lit)));
        R2D.textCentered(ctx, t.tagline, cx, cy + 144.7f * s, 9.2f * s, Weight.REGULAR, Colors.withAlpha(Tokens.textSecondary(), 0.95f * a * lit));
        if (t == Tab.CHRISTMAS) {
            dev.aqua.client.design.menu.ModulesPage.daysPill(ctx, cx, cy + 164.5f * s, 9f * s, a * lit);
        }
        g.untranslate();
        R2D.textCentered(ctx, "Scroll or drag to turn  ·  Enter to open  ·  Type to search", cx, h - 17.6f * hud, 7.25f * hud, Weight.REGULAR,
                Colors.withAlpha(Tokens.textMuted(), 0.95f * a));
    }

    private static void planet(DrawContext ctx, Tab t, float x, float y, float d, float depth, float lit, float hov, float cap, float s, float a) {
        float da = (0.29f + 0.51f * depth) * a;
        float r = d * (0.5f + 0.027f * hov);
        float rx = x - r;
        float ry = y - r;
        if (lit < 0.999f) {
            float o = da * (1f - lit);
            Paint.shadow(ctx, rx, ry, 2 * r, 2 * r, r, 6f * s, s, 0.26f * o);
            Paint.gradientV(ctx, rx, ry, 2 * r, 2 * r, r, Colors.withAlpha(Colors.lerp(Tokens.cardTop(), 0xFF3E3A52, 0.55f), (0.62f + 0.23f * hov) * o),
                    Colors.withAlpha(Colors.lerp(Tokens.bgPanel(), 0xFF12101C, 0.5f), 0.87f * o));
            Paint.border(ctx, rx, ry, 2 * r, 2 * r, r, 0.62f * s, Colors.withAlpha(WHITE, (0.10f + 0.26f * hov) * o));
        }
        if (lit > 0.001f) {
            float o = lit * a;
            Paint.glow(ctx, rx, ry, r * 2, r * 2, r, 17f * s, Tokens.glow((0.43f + 0.14f * hov) * o));
            Paint.gradientH(ctx, rx, ry, r * 2, r * 2, r, Colors.withAlpha(Tokens.gradientEnd(), o), Colors.withAlpha(Tokens.gradientStart(), o));
            Paint.borderV(ctx, rx, ry, r * 2, r * 2, r, 0.75f * s, Colors.withAlpha(WHITE, 0.34f * o), Colors.withAlpha(WHITE, 0.14f * o));
        }
        if (t == Tab.PROFILE) {
            Avatar.draw(ctx, x, y, d * 0.735f, Math.max(da, a * lit));
        } else {
            float is = d * (0.445f - 0.025f * lit);
            int ink = Colors.lerp(Tokens.iconOff(), Tokens.onAccent(), lit);
            Paint.icon(ctx, t.icon, x - is / 2f, y - is / 2f, is, Colors.withAlpha(Colors.lerp(ink, WHITE, 0.5f * hov * (1f - lit)), Math.max(a * lit, da * (0.87f + 0.13f * hov))));
        }
        dev.aqua.client.season.SnowyMenus.onBall(ctx, x, y, r, Math.max(da, a * lit));
        if (cap > 0.004f) {
            R2D.textCentered(ctx, t.label, x, y + r + 10.3f * s, 7.3f * s, Weight.MEDIUM, Colors.withAlpha(Tokens.textSecondary(), cap * da * (0.62f + 0.38f * hov)));
        }
    }
}
