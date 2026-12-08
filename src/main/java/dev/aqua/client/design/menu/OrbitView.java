package dev.aqua.client.design.menu;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

import java.util.Arrays;

/**
 * The landing view: the water-drop emblem inside a tilted orbit ring of the menu's places. The
 * front node is the selected one; scroll, drag or the arrow keys turn the ring, Enter or a click
 * on the front node opens it. Under it: the name, its tagline, a count pill, the Click GUI button
 * and the menu key.
 */
final class OrbitView {
    static final Identifier EMBLEM = Identifier.of("aqua", "textures/gui/emblem.png");
    private static final float TILT = (float) Math.toRadians(-6);
    private static final int N = Tab.values().length;

    private final MenuScreen menu;
    private final Spring rot = new Spring(1f, Motion.BOUNCY);
    private int target = 1;
    private boolean dragging;
    private float dragStartX;
    private float dragStartRot;
    private boolean dragMoved;
    private final Spring[] labels = new Spring[N];

    OrbitView(MenuScreen menu, Tab start) {
        this.menu = menu;
        target = start.ordinal();
        rot.snap(target);
        for (int i = 0; i < N; i++) {
            labels[i] = new Spring(0f, Motion.FADE);
        }
    }

    Tab selected() {
        return Tab.values()[Math.floorMod(target, N)];
    }

    void turn(int by) {
        target += by;
        UiSounds.click(by > 0 ? 1.05f : 0.95f);
    }

    /** Turns the ring the shortest way to a tab. */
    void turnTo(Tab t) {
        int cur = Math.floorMod(target, N);
        int d = t.ordinal() - cur;
        if (d > N / 2) {
            d -= N;
        } else if (d < -N / 2) {
            d += N;
        }
        target += d;
    }

    void snapTo(Tab t) {
        turnTo(t);
        rot.snap(target);
    }

    void render(Gui g, float w, float h, float a) {
        DrawContext ctx = g.ctx;
        boolean narrow = w < 700;
        // Sizes are set for the 432-wide portrait column and grow with the window.
        float k = narrow ? 1f : Math.max(1f, Math.min(1.5f, Math.min(w / 1280f, h / 720f)));
        float cx = w / 2f;
        float cy = narrow ? h * 0.41f : h * 0.47f;
        float rx = narrow ? Math.min(w * 0.40f, 190) : Math.min(w * 0.30f, 380 * k);
        float ry = rx * (narrow ? 0.36f : 0.34f);

        // Input: drag to turn, scroll to turn, click a node.
        if (g.clicked && g.hover(0, cy - ry - 140 * k, w, ry * 2 + 200 * k)) {
            dragging = true;
            dragMoved = false;
            dragStartX = g.mx;
            dragStartRot = rot.get();
        }
        if (dragging) {
            if (!g.down) {
                dragging = false;
                if (dragMoved) {
                    target = Math.round(rot.target());
                }
            } else if (Math.abs(g.mx - dragStartX) > 4 || dragMoved) {
                dragMoved = true;
                float r = dragStartRot + (g.mx - dragStartX) / (rx * 0.55f);
                rot.target(r);
                rot.snap(r);
            }
        }
        float s = g.scrollIn(0, 0, w, h);
        if (s != 0) {
            turn(s < 0 ? 1 : -1);
        }
        if (!dragging) {
            rot.target(target);
        }
        float r = rot.get();

        // Ring.
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(cx, cy);
        ctx.getMatrices().rotate(TILT);
        Paint.ringGlow(ctx, 0, 0, rx, ry, 1.5f, 12, 0.15f, Colors.withAlpha(Tokens.gradientStart(), 0.32f * a),
                Colors.withAlpha(Tokens.gradientEnd(), 0.32f * a));
        Paint.ring(ctx, 0, 0, rx, ry, 1.5f, 0.2f, Colors.withAlpha(Tokens.gradientStart(), 0.95f * a), Colors.withAlpha(Tokens.gradientEnd(), 0.95f * a));
        Integer[] order = new Integer[N];
        float[] depth = new float[N];
        float[] px = new float[N];
        float[] py = new float[N];
        for (int i = 0; i < N; i++) {
            order[i] = i;
            double th = (i - r) * 2 * Math.PI / N + Math.PI / 2;
            px[i] = (float) (Math.cos(th) * rx);
            py[i] = (float) (Math.sin(th) * ry);
            depth[i] = (float) ((Math.sin(th) + 1) / 2);
        }
        Arrays.sort(order, (p, q) -> Float.compare(depth[p], depth[q]));
        int sel = Math.floorMod(Math.round(r), N);
        float selAmount = Math.max(0f, 1f - Math.abs(r - Math.round(r)) * 2f);
        boolean emblem = false;
        float hoverNode = -1;
        // Hit-test front to back so the nearest node wins.
        int hit = -1;
        for (int kk = N - 1; kk >= 0; kk--) {
            int i = order[kk];
            float size = nodeSize(depth[i], i == sel ? selAmount : 0f, k);
            float[] p = toScreen(cx, cy, px[i], py[i]);
            if (!dragMoved && g.hover(p[0] - size / 2f, p[1] - size / 2f, size, size)) {
                hit = i;
                break;
            }
        }
        for (int kk = 0; kk < N; kk++) {
            int i = order[kk];
            if (!emblem && depth[i] > 0.5f) {
                emblem(ctx, k, narrow, a);
                emblem = true;
            }
            labels[i].target(depth[i] > 0.55f && i != sel);
            node(ctx, Tab.values()[i], px[i], py[i], depth[i], i == sel ? selAmount : 0f, i == hit ? 1f : 0f, labels[i].get01(), k, a);
        }
        if (!emblem) {
            emblem(ctx, k, narrow, a);
        }
        ctx.getMatrices().popMatrix();
        if (hit >= 0 && g.released && !dragMoved) {
            // Released on a node without dragging: open the front one, turn to any other.
            if (hit == sel && Math.abs(r - target) < 0.3f) {
                menu.openTab(Tab.values()[hit]);
            } else {
                turnTo(Tab.values()[hit]);
                UiSounds.click(1.05f);
            }
        }
        if (g.released) {
            dragging = false;
            dragMoved = false;
        }

        // Text under the ring.
        Tab t = Tab.values()[sel];
        float selSize = nodeSize(1f, 1f, k);
        float ty = cy + ry + selSize / 2f + (narrow ? 30 : 38 * k);
        float titleSize = narrow ? 34 : 34 * k;
        float tw = AquaFont.width(t.label, titleSize, AquaFont.Weight.BOLD);
        AquaFont.draw(ctx, t.label, cx - tw / 2f, ty - AquaFont.height(titleSize, AquaFont.Weight.BOLD) / 2f, titleSize, AquaFont.Weight.BOLD,
                Colors.withAlpha(Tokens.textPrimary(), a), 0f);
        float tagSize = narrow ? 14 : 14 * Math.min(k, 1.3f);
        float tagY = ty + titleSize * 0.5f + 18;
        R2D.textCentered(ctx, t.tagline, cx, tagY, tagSize, AquaFont.Weight.REGULAR, Colors.withAlpha(Tokens.textSecondary(), a));
        float pillY = tagY + 36;
        String count = menu.countText(t);
        float pw = Type.BODY_MEDIUM.width(count) + 34;
        countPill(ctx, cx - pw / 2f, pillY, count, a);
        // Buttons: Click GUI, then the menu key.
        String key = menu.menuKeyName();
        float bh = 38;
        float bw1 = Type.BUTTON.width("Click GUI") + 48;
        float bw2 = Type.BUTTON.width(key) + 52;
        float by;
        float bx1, bx2, by2;
        if (narrow) {
            by = pillY + 56;
            bx1 = cx - bw1 / 2f;
            bx2 = cx - bw2 / 2f;
            by2 = by + bh + 14;
        } else {
            by = pillY + 48;
            float total = bw1 + 14 + bw2;
            bx1 = cx - total / 2f;
            bx2 = bx1 + bw1 + 14;
            by2 = by;
        }
        if (primaryButton(g, "orbit_open", bx1, by, bw1, bh, "Click GUI", true, a)) {
            menu.openTab(t);
        }
        if (primaryButton(g, "orbit_key", bx2, by2, bw2, bh, key, false, a)) {
            menu.openTab(Tab.SETTINGS);
        }
        if (g.hover(bx2, by2, bw2, bh)) {
            g.tooltip("Opens and closes this menu · change it in Settings");
        }
    }

    /** Converts a ring-local point to screen space (undoing the tilt). */
    private static float[] toScreen(float cx, float cy, float x, float y) {
        float c = (float) Math.cos(TILT);
        float s = (float) Math.sin(TILT);
        return new float[]{cx + x * c - y * s, cy + x * s + y * c};
    }

    private static float nodeSize(float depth, float selected, float k) {
        return (30 + 28 * depth + 8 * selected) * k;
    }

    private static void emblem(DrawContext ctx, float k, boolean narrow, float a) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().rotate(-TILT);
        float size = (narrow ? 118 : 128) * k;
        float lift = size * 0.58f;
        float t = (System.currentTimeMillis() % 6000L) / 6000f;
        float bob = (float) Math.sin(t * Math.PI * 2) * 3f * k;
        Paint.radial(ctx, 0, -lift * 0.55f, size * 1.25f, Tokens.glow(0.34f * a));
        R2D.texture(ctx, EMBLEM, -size / 2f, -lift - size * 0.32f + bob, size, size, Colors.withAlpha(0xFFFFFF, a));
        ctx.getMatrices().popMatrix();
    }

    private static void node(DrawContext ctx, Tab t, float x, float y, float depth, float selected, float hover, float label, float k, float a) {
        float size = nodeSize(depth, selected, k);
        float alpha = (0.42f + 0.58f * depth) * a;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().rotate(-TILT);
        float r = size / 2f;
        if (selected > 0.01f) {
            Paint.glow(ctx, -r, -r, size, size, r, 26 * k, Tokens.glow(0.6f * selected * a));
            Paint.gradientV(ctx, -r, -r, size, size, r, Colors.withAlpha(Tokens.gradientEnd(), selected * a),
                    Colors.withAlpha(Tokens.gradientStart(), selected * a));
            Paint.borderV(ctx, -r, -r, size, size, r, 1f, Colors.withAlpha(0xFFFFFFFF, 0.32f * selected * a), 0);
        }
        if (selected < 0.99f) {
            float ga = alpha * (1f - selected);
            Paint.glassButton(ctx, -r, -r, size, size, hover, ga);
            Paint.fill(ctx, -r, -r, size, size, r, Colors.withAlpha(Tokens.bgPanel(), 0.55f * ga));
        }
        if (t == Tab.PROFILE) {
            Avatar.draw(ctx, 0, 0, size * (selected > 0.5f ? 0.66f : 0.78f), Math.max(alpha, selected * a));
        } else {
            float is = size * 0.42f;
            int ic = Colors.lerp(Colors.lerp(Tokens.ICON_OFF, Tokens.textPrimary(), depth * 0.5f + hover * 0.4f), 0xFFFFFFFF, selected);
            Paint.icon(ctx, t.icon, -is / 2f, -is / 2f, is, Colors.withAlpha(ic, Math.max(alpha, selected * a)));
        }
        if (label > 0.01f) {
            float ls = 12 * Math.min(k, 1.25f);
            R2D.textCentered(ctx, t.label, 0, r + 12 * k, ls, AquaFont.Weight.MEDIUM,
                    Colors.withAlpha(Tokens.textSecondary(), label * Math.min(1f, (depth - 0.4f) / 0.4f) * alpha));
        }
        ctx.getMatrices().popMatrix();
    }

    static void countPill(DrawContext ctx, float x, float cy, String text, float a) {
        float h = 28;
        float w = Type.BODY_MEDIUM.width(text) + 34;
        Paint.fill(ctx, x, cy - h / 2f, w, h, h / 2f, Colors.withAlpha(0xFFFFFFFF, 0.07f * a));
        Paint.border(ctx, x, cy - h / 2f, w, h, h / 2f, 1f, Colors.withAlpha(0xFFFFFFFF, 0.10f * a));
        Paint.dot(ctx, x + 14, cy, 2.6f, Tokens.accent(), a);
        Type.BODY_MEDIUM.drawMid(ctx, text, x + 24, cy, Colors.withAlpha(Tokens.textSecondary(), a));
    }

    /** The dark raised button under the orbit: an accent dot (Click GUI) or the shift glyph (the key). */
    static boolean primaryButton(Gui g, String id, float x, float y, float w, float h, String label, boolean dot, float a) {
        DrawContext ctx = g.ctx;
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over);
        float r = Math.min(h / 2f, 12);
        Paint.shadow(ctx, x, y, w, h, r, 14, 5, 0.45f * a);
        Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.lerp(0xFF241446, 0xFF33205E, hov), 0.96f * a),
                Colors.withAlpha(Colors.lerp(0xFF160C2C, 0xFF201238, hov), 0.96f * a));
        Paint.borderV(ctx, x, y, w, h, r, 1f, Colors.withAlpha(0xFFFFFFFF, (0.16f + 0.1f * hov) * a), Colors.withAlpha(0xFFFFFFFF, 0.04f * a));
        float lw = Type.BUTTON.width(label) + 16;
        float lx = x + (w - lw) / 2f;
        if (dot) {
            Paint.dot(ctx, lx + 3, y + h / 2f, 3f, Tokens.accent(), a);
        } else {
            Paint.icon(ctx, Icon.SHIFT, lx - 2, y + h / 2f - 6.5f, 13, Colors.withAlpha(Tokens.textPrimary(), a));
        }
        Type.BUTTON.drawMid(ctx, label, lx + 16, y + h / 2f, Colors.withAlpha(Tokens.textPrimary(), a));
        if (g.click(x, y, w, h)) {
            UiSounds.click(1f);
            return true;
        }
        return false;
    }

    /** For tests: whether the ring has come to rest. */
    boolean settled() {
        return rot.settled() && !dragging;
    }

    int targetIndex() {
        return target;
    }
}
