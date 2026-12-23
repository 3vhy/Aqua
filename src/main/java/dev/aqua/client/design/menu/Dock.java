package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.social.Social;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The strip of glass at the bottom: one tile per app. Tiles swell as the mouse passes, an open window
 * has a dot under its tile, and minimised windows wait here. With the dock switched off it only shows
 * up while a window is minimised.
 */
final class Dock {
    private static final float PAD = 9;

    /** @param tab the page or app it opens; null for the ones that are not a place */
    private record Item(String name, Icon icon, int top, int bottom, @Nullable Tab tab, Runnable open) {}

    private final MenuScreen menu;
    /** On a surface in the air there is no dock: the window is all there is. */
    boolean air;
    private final List<Item> base = new ArrayList<>();
    private List<Tab> extras = List.of();
    private final List<Item> items = new ArrayList<>();
    private final Spring near = new Spring(0f, Motion.FADE);
    private final Spring shown = new Spring(0f, Motion.STANDARD);
    private float x, y, w, h;
    private float size = 46;
    private float gap = 9;
    private float[] centre = new float[0];
    @Nullable private String bouncing;
    private long bounceAt;

    Dock(MenuScreen menu) {
        this.menu = menu;
        List<Item> items = base;
        items.add(new Item("Modules", Icon.GRID, 0xFF6BB8FF, 0xFF2F7BF0, null, menu::openMain));
        items.add(new Item("HUD editor", Icon.LAYOUT, 0xFF8E8CFF, 0xFF5A55E0, null, menu::openHudEditor));
        app(Tab.WARDROBE);
        app(Tab.MUSIC);
        items.add(new Item("Phone", Tab.PHONE.icon, Tab.PHONE.top, Tab.PHONE.bottom, null, () -> menu.openTab(Tab.PHONE)));
        app(Tab.FRIENDS);
        app(Tab.THEMES);
        app(Tab.CONFIGS);
        app(Tab.SETTINGS);
        items.add(new Item("Search", Icon.SEARCH, 0xFFB9BEC9, 0xFF7C8290, null, () -> menu.search("")));
        items.add(new Item("Control Centre", Icon.SWITCHES, 0xFFB9BEC9, 0xFF7C8290, null, menu::toggleControlCentre));
        this.items.addAll(base);
    }

    /** Windows of apps without a tile get one while they are open. */
    private void sync() {
        List<Tab> now = menu.openApps();
        now.removeIf(t -> base.stream().anyMatch(i -> i.tab == t));
        if (now.equals(extras)) {
            return;
        }
        extras = now;
        items.clear();
        items.addAll(base);
        for (Tab t : now) {
            items.add(items.size() - 2, new Item(t.label, t.icon, t.top, t.bottom, t, () -> menu.openApp(t)));
        }
    }

    private void app(Tab t) {
        base.add(new Item(t.label, t.icon, t.top, t.bottom, t, () -> menu.openApp(t)));
    }

    /** Room the dock takes at the bottom of the screen. */
    float room(float sw) {
        float keep = y;
        layout(sw, 0);
        y = keep;
        return visible() ? h + 18 : 0;
    }

    private boolean visible() {
        return !air && Aqua.ui().menuDock.on() || !air && menu.anyMinimised();
    }

    private void layout(float sw, float sh) {
        int n = items.size();
        gap = sw < 700 ? 6 : 9;
        size = Math.min(46, (sw - 24 - PAD * 2 - gap * (n - 1) - 12) / n);
        w = n * size + (n - 1) * gap + PAD * 2 + 12;
        h = size + PAD * 2 + 3;
        x = (sw - w) / 2f;
        y = sh - h - 10;
        if (centre.length != n) {
            centre = new float[n];
        }
    }

    boolean contains(float mx, float my) {
        return visible() && mx >= x - 8 && mx < x + w + 8 && my >= y - (near.peek() > 0.3f ? 26 : 0) && my < y + h + 12;
    }

    /** Middle of an app's tile, where its window minimises to. */
    float centreOf(@Nullable Tab app) {
        for (int i = 0; i < items.size(); i++) {
            if (app == null ? i == 0 : items.get(i).tab == app) {
                return centre[i];
            }
        }
        return x + w / 2f;
    }

    float middle() {
        return y + h / 2f;
    }

    /** The tile's middle for the in-game tests, or null when there is none by this name. */
    @Nullable
    float[] tile(String name) {
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).name.equals(name) && visible()) {
                return new float[]{centre[i], y + h / 2f};
            }
        }
        return null;
    }

    void place(float sw, float sh) {
        sync();
        layout(sw, sh);
        for (int i = 0; i < items.size(); i++) {
            centre[i] = base(i) + size / 2f;
        }
    }

    private float base(int i) {
        return x + PAD + i * (size + gap) + (i >= items.size() - 2 ? 12 : 0);
    }

    void render(Gui g, float sw, float sh, float a, boolean hot) {
        float s = shown.target(visible()).get01();
        if (s < 0.01f) {
            return;
        }
        DrawContext ctx = g.ctx;
        g.blocked = !hot;
        float da = a * s;
        g.alpha = da;
        float drop = (1f - s) * 40f + (1f - a) * 30f;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(0, drop);
        boolean grow = Aqua.ui().dockMagnify.on() && !Motion.reduced() && size >= 34;
        float k = near.target(hot).get01();
        int n = items.size();
        float[] sizes = new float[n];
        float before = 0;
        float total = 0;
        for (int i = 0; i < n; i++) {
            float c = base(i) + size / 2f;
            float d = Math.min(1f, Math.abs(g.mx - c) / (size * 2.6f));
            float swell = grow ? 0.5f * k * (0.5f + 0.5f * (float) Math.cos(d * Math.PI)) : 0f;
            sizes[i] = size * (1f + swell);
            float extra = sizes[i] - size;
            total += extra;
            // How much of the swelling lies left of the mouse: the dock grows around the pointer.
            before += extra * Math.max(0f, Math.min(1f, (g.mx - base(i)) / size));
        }
        float px = x - before;
        Skin.pane(ctx, px, y, w + total, h, Math.min(24, h / 2.6f), da);
        float cx = px + PAD;
        float floor = y + PAD + size;
        for (int i = 0; i < n; i++) {
            Item it = items.get(i);
            if (i == n - 2) {
                Paint.fill(ctx, cx + 1.5f, y + 14, 1, h - 28, 0, Colors.withAlpha(0xFFFFFFFF, 0.20f * da));
                cx += 12;
            }
            float ts = sizes[i];
            float ty = floor - ts;
            if (it.name.equals(bouncing)) {
                float t = (System.currentTimeMillis() - bounceAt) / 520f;
                if (t < 1f && !Motion.reduced()) {
                    ty -= (float) Math.abs(Math.sin(t * Math.PI * 2)) * 13f * (1f - t);
                } else {
                    bouncing = null;
                }
            }
            centre[i] = cx + ts / 2f;
            boolean over = g.hover(cx - gap / 2f, y - 26, ts + gap, h + 38) && (g.my >= ty - 4);
            float hov = g.hoverFade("dock." + i, over);
            tile(ctx, it, cx, ty, ts, over && g.down ? 0.78f : 1f, da);
            int badge = it.tab == Tab.FRIENDS ? Social.requests().size() : 0;
            if (badge > 0) {
                String t = badge > 9 ? "9+" : String.valueOf(badge);
                Paint.circle(ctx, cx + ts - 4, ty + 4, 8, Colors.withAlpha(Skin.RED, da));
                Type.CHIP.drawCentered(ctx, t, cx + ts - 4, ty + 4, Colors.withAlpha(0xFFFFFFFF, da));
            }
            if (menu.running(it.tab, i == 0)) {
                Paint.circle(ctx, cx + ts / 2f, y + h - 4.5f, 1.9f, Colors.withAlpha(Tokens.textPrimary(), 0.85f * da));
            }
            if (hov > 0.02f) {
                float tw = Type.BODY_MEDIUM.width(it.name) + 22;
                float lx = Math.max(6, Math.min(sw - tw - 6, cx + ts / 2f - tw / 2f));
                float ly = ty - 38 + (1f - hov) * 4f;
                Skin.popup(ctx, lx, ly, tw, 27, 9, hov * da);
                Type.BODY_MEDIUM.drawCentered(ctx, it.name, lx + tw / 2f, ly + 13.5f, Colors.withAlpha(Tokens.textPrimary(), hov * da));
            }
            if (over && g.clicked) {
                g.clicked = false;
                UiSounds.click(1.05f);
                bouncing = it.name;
                bounceAt = System.currentTimeMillis();
                it.open.run();
            }
            cx += ts + gap;
        }
        if (hot) {
            g.clicked = false;
            g.rightClicked = false;
            g.scroll = 0;
        }
        ctx.getMatrices().popMatrix();
        g.blocked = false;
    }

    /** One app tile; the icon is always drawn from the full-size picture so swelling costs nothing. */
    private void tile(DrawContext ctx, Item it, float x, float y, float s, float light, float a) {
        float r = s * 0.26f;
        Paint.shadow(ctx, x, y, s, s, r, 9, 3, 0.26f * a);
        Paint.gradientV(ctx, x, y, s, s, r, Colors.withAlpha(Colors.lerp(0xFF000000, it.top, light), a), Colors.withAlpha(Colors.lerp(0xFF000000, it.bottom, light), a));
        Paint.gradientV(ctx, x, y, s, s * 0.5f, r, Colors.withAlpha(0xFFFFFFFF, 0.16f * a), Colors.withAlpha(0xFFFFFFFF, 0f));
        Paint.borderV(ctx, x, y, s, s, r, 1f, Colors.withAlpha(0xFFFFFFFF, 0.50f * a), Colors.withAlpha(0xFFFFFFFF, 0.08f * a));
        float is = s * 0.58f;
        R2D.iconFrom(ctx, it.icon, x + (s - is) / 2f, y + (s - is) / 2f, is, size * 0.58f * 1.25f, Colors.withAlpha(0xFFFFFFFF, light * a));
    }
}
