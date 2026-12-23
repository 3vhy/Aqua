package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A category of modules, as cards or as a list. A click switches a module, a right click (or the
 * sliders glyph) opens its settings, a middle click waits for a key for it.
 */
final class ModulesPage implements Page {
    /** Each drawn module's card, in logical pixels of the screen (used by the in-game tests). */
    static final Map<String, float[]> DRAWN = new HashMap<>();
    private static final float CARD_H = 104;
    private static final float GAP = 12;
    private static final float ROW = 58;

    private final MenuScreen menu;
    final Tab tab;
    private int filter;
    private final Groups groups = new Groups();

    ModulesPage(MenuScreen menu, Tab tab) {
        this.menu = menu;
        this.tab = tab;
    }

    @Override
    public String title() {
        return tab.label;
    }

    @Override
    public boolean back() {
        if (filter != 0) {
            filter = 0;
            return true;
        }
        return false;
    }

    @Override
    public float toolbar(Gui g, float right, float cy) {
        boolean list = Aqua.ui().menuList.on();
        float x = right - 30;
        if (Skin.toolButton(g, "mods.view", x, cy, list ? Icon.GRID : Icon.LIST, list ? "Show as cards" : "Show as a list", false)) {
            Aqua.ui().menuList.set(!list);
        }
        if (tab == Tab.HUD) {
            x -= 32;
            if (Skin.toolButton(g, "mods.hud", x, cy, Icon.MOVE, "Edit HUD layout", false)) {
                menu.openHudEditor();
            }
        }
        return x;
    }

    @Override
    public float render(Gui g, float x, float y, float w) {
        float a = g.alpha;
        DrawContext ctx = g.ctx;
        List<Module> all = MenuScreen.modules(tab);
        int on = 0;
        for (Module m : all) {
            if (m.isEnabled()) {
                on++;
            }
        }
        // The place's own header scrolls with the content.
        float tile = 50;
        Skin.tile(ctx, tab.icon, x, y, tile, tab.top, tab.bottom, a);
        String[] filters = {"All " + all.size(), "On " + on};
        float fw = all.isEmpty() ? 0 : Skin.segmentedWidth(filters);
        boolean wide = w - fw - tile - 40 > 200;
        Type.PAGE_TITLE.draw(ctx, Type.PAGE_TITLE.fit(tab.label, w - tile - 20 - (wide ? fw + 14 : 0)), x + tile + 16, y - 5,
                Colors.withAlpha(Tokens.textPrimary(), a));
        Type.BODY.draw(ctx, Type.BODY.fit(tab.tagline, w - tile - 20 - (wide ? fw + 14 : 0)), x + tile + 17, y + 36,
                Colors.withAlpha(Tokens.textSecondary(), a));
        if (!all.isEmpty()) {
            float fy = wide ? y + tile / 2f : y + tile + 26;
            filter = Skin.segmented(g, "mods.filter", wide ? x + w - fw : x, fy, wide ? fw : w, filters, filter);
            y += wide ? tile + 22 : tile + 54;
        } else {
            return empty(g, x, y + tile + 26, w, a);
        }
        List<Module> shown = filter == 0 ? all : new ArrayList<>(all.stream().filter(Module::isEnabled).toList());
        if (shown.isEmpty()) {
            Type.ROW.drawCentered(ctx, "Nothing here is switched on", x + w / 2f, y + 60, Colors.withAlpha(Tokens.textSecondary(), a));
            return y + 120;
        }
        if (Aqua.ui().menuList.on()) {
            return groups.draw(g, "list", null, x, y, w, (gg, gx, gy, gw) -> {
                for (int i = 0; i < shown.size(); i++) {
                    row(gg, shown.get(i), gx, gy, gw, i < shown.size() - 1);
                    gy += ROW;
                }
                return gy;
            });
        }
        int cols = Math.max(1, Math.min(4, (int) ((w + GAP) / (212 + GAP))));
        float cw = (w - GAP * (cols - 1)) / cols;
        for (int i = 0; i < shown.size(); i++) {
            card(g, shown.get(i), x + i % cols * (cw + GAP), y + i / cols * (CARD_H + GAP), cw);
        }
        return y + (shown.size() + cols - 1) / cols * (CARD_H + GAP) - GAP;
    }

    private float empty(Gui g, float x, float y, float w, float a) {
        Skin.group(g.ctx, x, y, w, 170, a);
        Paint.icon(g.ctx, tab.icon, x + w / 2f - 20, y + 36, 40, Colors.withAlpha(tab.top, 0.9f * a));
        Type.CARD_TITLE.drawCentered(g.ctx, Type.CARD_TITLE.fit("No " + tab.label + " modules in this version", w - 30), x + w / 2f, y + 102,
                Colors.withAlpha(Tokens.textPrimary(), a));
        Type.BODY.drawCentered(g.ctx, Type.BODY.fit("Everything else is one click away in the sidebar", w - 30), x + w / 2f, y + 128,
                Colors.withAlpha(Tokens.textSecondary(), a));
        return y + 170;
    }

    // ------------------------------------------------------------------ one module

    private void remember(Gui g, Module m, float x, float y, float w, float h) {
        float[] r = DRAWN.computeIfAbsent(m.id(), k -> new float[4]);
        r[0] = g.absX(x);
        r[1] = g.absY(y);
        r[2] = w;
        r[3] = h;
    }

    private void card(Gui g, Module m, float x, float y, float w) {
        float h = CARD_H;
        remember(g, m, x, y, w, h);
        if (!g.visible(x - 20, y - 20, w + 40, h + 40)) {
            return;
        }
        DrawContext ctx = g.ctx;
        String id = "card." + m.id();
        float a = g.alpha;
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over || id.equals(MenuScreen.forcedHover));
        float on = Math.max(0f, Math.min(1f, g.onSpring(id, m.isEnabled())));
        Skin.card(ctx, x, y, w, h, 16, hov, on, tab.top, a);
        float p = 14;
        Skin.moduleTile(ctx, Catalog.icon(m), x + p, y + p, 36, tab.top, tab.bottom, on, a);
        // The whole card is the switch; the drawn one shows its state.
        Paint.toggle(ctx, x + w - p - Tokens.TOGGLE_W, y + p + 8, g.onSpring(id, m.isEnabled()), hov, a);
        float gx = x + w - p - Tokens.TOGGLE_W - 38;
        boolean glyph = g.hover(gx, y + p + 3, 30, 30);
        float gh = g.hoverFade(id + ".glyph", glyph);
        if (hov > 0.01f) {
            Paint.fill(ctx, gx, y + p + 3, 30, 30, 9, Colors.withAlpha(0xFFFFFFFF, (0.04f * hov + 0.12f * gh) * a));
            Paint.icon(ctx, Icon.SLIDERS, gx + 8, y + p + 11, 14, Colors.withAlpha(Colors.lerp(Tokens.textSecondary(), Tokens.textPrimary(), gh), hov * a));
        }
        String key = keyText(g, m);
        float kw = key != null ? Math.max(18, Type.CHIP.width(key) + 12) : 0;
        Type.BUTTON.draw(ctx, Type.BUTTON.fit(m.name(), w - p * 2 - (kw > 0 ? kw + 8 : 0)), x + p, y + 58, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.BODY.draw(ctx, Type.BODY.fit(Catalog.line(m), w - p * 2), x + p, y + 77, Colors.withAlpha(Tokens.textSecondary(), 0.9f * a));
        if (key != null) {
            key(g, m, key, x + w - p - kw, y + 66, kw);
        }
        input(g, m, x, y, w, h, gx, y + p + 3);
    }

    private void row(Gui g, Module m, float x, float y, float w, boolean line) {
        float h = ROW;
        remember(g, m, x, y, w, h);
        if (!g.visible(x, y, w, h)) {
            return;
        }
        DrawContext ctx = g.ctx;
        String id = "card." + m.id();
        float a = g.alpha;
        boolean over = g.hover(x - 8, y, w + 16, h);
        float hov = g.hoverFade(id, over || id.equals(MenuScreen.forcedHover));
        float on = Math.max(0f, Math.min(1f, g.onSpring(id, m.isEnabled())));
        if (hov > 0.01f) {
            Paint.fill(ctx, x - 10, y + 3, w + 20, h - 6, 10, Colors.withAlpha(0xFFFFFFFF, 0.06f * hov * a));
        }
        Skin.moduleTile(ctx, Catalog.icon(m), x, y + 12, 34, tab.top, tab.bottom, on, a);
        Paint.toggle(ctx, x + w - Tokens.TOGGLE_W, y + h / 2f - Tokens.TOGGLE_H / 2f, g.onSpring(id, m.isEnabled()), hov, a);
        float gx = x + w - Tokens.TOGGLE_W - 40;
        float gh = g.hoverFade(id + ".glyph", g.hover(gx, y + h / 2f - 15, 30, 30));
        Paint.fill(ctx, gx, y + h / 2f - 15, 30, 30, 9, Colors.withAlpha(0xFFFFFFFF, 0.12f * gh * a));
        Paint.icon(ctx, Icon.SLIDERS, gx + 8, y + h / 2f - 7, 14, Colors.withAlpha(Colors.lerp(Tokens.textMuted(), Tokens.textPrimary(), Math.max(gh, hov * 0.5f)), a));
        String key = keyText(g, m);
        float kw = key != null ? Math.max(18, Type.CHIP.width(key) + 12) : 0;
        float tw = gx - x - 48 - (kw > 0 ? kw + 14 : 0);
        Type.ROW.draw(ctx, Type.ROW.fit(m.name(), tw), x + 46, y + 11, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.BODY.draw(ctx, Type.BODY.fit(Catalog.line(m), tw), x + 46, y + 31, Colors.withAlpha(Tokens.textSecondary(), 0.9f * a));
        if (key != null) {
            key(g, m, key, gx - 8 - kw, y + h / 2f, kw);
        }
        if (line) {
            Paint.hairline(ctx, x + 46, y + h, w - 46, a);
        }
        input(g, m, x - 8, y, w + 16, h, gx, y + h / 2f - 15);
    }

    private static String keyText(Gui g, Module m) {
        return ("key." + m.id()).equals(g.capturing) ? "Press a key…" : m.bind().isBound() ? m.bind().display() : null;
    }

    private static void key(Gui g, Module m, String text, float x, float cy, float w) {
        boolean waiting = ("key." + m.id()).equals(g.capturing);
        if (waiting) {
            float beat = Motion.reduced() ? 1f : 0.6f + 0.4f * (float) Math.sin(System.currentTimeMillis() / 160.0);
            Paint.border(g.ctx, x - 2, cy - 11, w + 4, 22, 8, 1.5f, Colors.withAlpha(Tokens.accent(), beat * g.alpha));
        }
        Paint.keycap(g.ctx, text, null, x, cy, waiting ? 1f : 0f, g.alpha);
    }

    private void input(Gui g, Module m, float x, float y, float w, float h, float glyphX, float glyphY) {
        if (g.hover(x, y, w, h) && m.handledBy() != null) {
            g.tooltip(m.handledBy() + " is installed and already does this");
        }
        if (g.click(glyphX, glyphY, 30, 30) || g.rightClick(x, y, w, h)) {
            UiSounds.click(1.05f);
            menu.openSettings(m);
        } else if (g.middleClick(x, y, w, h)) {
            UiSounds.click(1.1f);
            g.startCapture("key." + m.id(), c -> Controls.applyCapture(m, c));
        } else if (g.click(x, y, w, h)) {
            toggle(m);
        }
    }

    static void toggle(Module m) {
        boolean on = !m.isEnabled();
        m.setEnabled(on, false);
        if (m.isEnabled() != on && m.handledBy() != null) {
            Aqua.notifications().info(m.name(), m.handledBy() + " is installed and already does this");
        }
        UiSounds.toggle(m.isEnabled());
    }
}
