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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A category of modules as cards of glass, three across. A click switches a module, a right click (or
 * the sliders) opens its settings, a middle click waits for a key for it.
 */
final class ModulesPage implements Page {
    /** Each drawn module's card, in logical pixels of the screen (used by the in-game tests). */
    static final Map<String, float[]> DRAWN = new HashMap<>();
    static final float CARD_H = 139;
    static final float GAP = 20;

    private final MenuScreen menu;
    final Tab tab;

    ModulesPage(MenuScreen menu, Tab tab) {
        this.menu = menu;
        this.tab = tab;
    }

    @Override
    public String title() {
        return tab.label;
    }

    @Override
    public String hint() {
        return MenuScreen.HINT;
    }

    @Override
    public float toolbar(Gui g, float right, float cy) {
        if (tab == Tab.HUD) {
            float bw = Controls.buttonWidth("Edit layout", Icon.MOVE);
            if (Controls.button(g, "mods.hud", right - bw, cy - 18, bw, 36, "Edit layout", Icon.MOVE, Controls.Style.GLASS)) {
                menu.openHudEditor();
            }
            return right - bw;
        }
        if (tab == Tab.CHRISTMAS) {
            float half = daysPill(g.ctx, Float.NaN, cy, 13f, 0f) / 2f;
            daysPill(g.ctx, right - half, cy, 13f, g.alpha);
            return right - half * 2;
        }
        return right;
    }

    @Override
    public float render(Gui g, float x, float y, float w) {
        List<Module> all = MenuScreen.modules(tab);
        if (all.isEmpty()) {
            return empty(g, x, y, w, g.alpha);
        }
        int cols = Lens.columns(w);
        float cw = (w - GAP * (cols - 1)) / cols;
        for (int i = 0; i < all.size(); i++) {
            card(g, all.get(i), x + i % cols * (cw + GAP), y + i / cols * (CARD_H + GAP), cw);
        }
        return y + (all.size() + cols - 1) / cols * (CARD_H + GAP) - GAP;
    }

    private float empty(Gui g, float x, float y, float w, float a) {
        Skin.group(g.ctx, x, y, w, 170, a);
        Paint.icon(g.ctx, tab.icon, x + w / 2f - 20, y + 36, 40, Colors.withAlpha(Tokens.accent(), 0.9f * a));
        Type.CARD_TITLE.drawCentered(g.ctx, Type.CARD_TITLE.fit("No " + tab.label + " modules in this version", w - 30), x + w / 2f, y + 102,
                Colors.withAlpha(Tokens.textPrimary(), a));
        Type.BODY.drawCentered(g.ctx, Type.BODY.fit("Everything else is one click away in the bar above", w - 30), x + w / 2f, y + 128,
                Colors.withAlpha(Tokens.textSecondary(), a));
        return y + 170;
    }

    // ------------------------------------------------------------------ one module

    private void card(Gui g, Module m, float x, float y, float w) {
        float h = CARD_H;
        float[] r = DRAWN.computeIfAbsent(m.id(), k -> new float[4]);
        r[0] = g.absX(x);
        r[1] = g.absY(y);
        r[2] = w;
        r[3] = h;
        if (!g.visible(x - 20, y - 20, w + 40, h + 40)) {
            return;
        }
        DrawContext ctx = g.ctx;
        String id = "card." + m.id();
        float a = g.alpha;
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over || id.equals(MenuScreen.forcedHover));
        float swing = g.onSpring(id, m.isEnabled());
        float on = Math.max(0f, Math.min(1f, swing));
        float p = 22;
        // The card rises under the mouse; what reacts to clicks stays where it is.
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(0, -2.6f * hov);
        Paint.card(ctx, x, y, w, h, hov, on, a);
        Paint.iconTile(ctx, Catalog.icon(m), x + p, y + p, 50, on, a);
        float tx = x + w - p - 48;
        float ty = y + p + 5;
        Paint.toggle(ctx, tx, ty, 48, 28, swing, hov, a);
        float gx = tx - 46;
        float gh = g.hoverFade(id + ".glyph", g.hover(gx, ty - 1, 30, 30));
        Paint.fill(ctx, gx, ty - 1, 30, 30, 10, Colors.withAlpha(0xFFFFFFFF, (0.035f + 0.09f * gh) * a));
        Paint.icon(ctx, Icon.SLIDERS, gx + 7, ty + 6, 16, Colors.withAlpha(Colors.lerp(Tokens.iconOff(), Tokens.textPrimary(), Math.max(hov * 0.5f, gh)), (0.75f + 0.25f * gh) * a));
        String key = keyText(g, m);
        float kw = key != null ? Math.max(18, Type.CHIP.width(key) + 12) : 0;
        Type.CARD_TITLE.draw(ctx, Type.CARD_TITLE.fit(m.name(), w - p * 2 - (kw > 0 ? kw + 8 : 0)), x + p, y + 81, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.CARD_DESC.draw(ctx, Type.CARD_DESC.fit(Catalog.line(m), w - p * 2), x + p, y + 105, Colors.withAlpha(Tokens.textSecondary(), a));
        if (key != null) {
            key(g, m, key, x + w - p - kw, y + 92, kw);
        }
        ctx.getMatrices().popMatrix();
        input(g, m, x, y, w, h, gx, ty - 1);
    }

    /** How long it is until Christmas, on a pill centred on (cx, cy); returns its width. */
    static float daysPill(DrawContext ctx, float cx, float cy, float size, float a) {
        String s = dev.aqua.client.season.Seasons.christmasCountdown();
        float w = dev.aqua.client.render.font.AquaFont.width(s, size, dev.aqua.client.render.font.AquaFont.Weight.MEDIUM) + size * 3.9f, h = size * 2.2f;
        if (a > 0.01f) {
            float x = cx - w / 2f, y = cy - h / 2f;
            Paint.fill(ctx, x, y, w, h, h / 2f, Colors.withAlpha(0xFFFFFFFF, 0.08f * a));
            Paint.border(ctx, x, y, w, h, h / 2f, 0.07f * size, Colors.withAlpha(0xFFFFFFFF, 0.14f * a));
            Paint.icon(ctx, Icon.TREE, x + size * 0.95f, cy - size * 0.6f, size * 1.2f, Colors.withAlpha(Tokens.gradientEnd(), a));
            dev.aqua.client.render.R2D.textMid(ctx, s, x + size * 2.7f, cy, size, dev.aqua.client.render.font.AquaFont.Weight.MEDIUM, Colors.withAlpha(Tokens.textPrimary(), a));
        }
        return w;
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
