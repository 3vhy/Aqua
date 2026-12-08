package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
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
import java.util.function.Consumer;

/**
 * The category page's grid of module cards. A card toggles its module when clicked anywhere;
 * right-click or its sliders glyph opens the settings sheet; middle-click captures a key for it.
 */
final class ModuleGrid {
    private ModuleGrid() {}

    /** Where each card was last drawn, in absolute logical pixels (x, y, w, h); for tests. */
    static final Map<String, float[]> DRAWN = new HashMap<>();

    /** Columns for a content width: four at 16:9, two when narrow. */
    static int columns(float w) {
        return Math.max(2, Math.min(4, (int) ((w + Tokens.GAP) / (Tokens.CARD_W * 0.92f + Tokens.GAP))));
    }

    /** Draws the cards from (x, y); returns the height used. */
    static float render(Gui g, List<Module> modules, float x, float y, float w, Consumer<Module> openSettings) {
        int cols = columns(w);
        float cw = (w - Tokens.GAP * (cols - 1)) / cols;
        float ch = Tokens.CARD_H;
        for (int i = 0; i < modules.size(); i++) {
            float cx = x + (i % cols) * (cw + Tokens.GAP);
            float cy = y + (i / cols) * (ch + Tokens.GAP);
            card(g, modules.get(i), cx, cy, cw, ch, openSettings);
        }
        int rows = (modules.size() + cols - 1) / cols;
        return rows == 0 ? 0 : rows * ch + (rows - 1) * Tokens.GAP;
    }

    static void card(Gui g, Module m, float x, float y, float w, float h, Consumer<Module> openSettings) {
        DrawContext ctx = g.ctx;
        String id = "card." + m.id();
        float a = g.alpha;
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over || id.equals(MenuScreen.forcedHover));
        float on = g.onSpring(id, m.isEnabled());
        float on01 = Math.max(0f, Math.min(1f, on));
        DRAWN.put(m.id(), new float[]{g.absX(x), g.absY(y), w, h});
        Paint.card(ctx, x, y, w, h, hov, on01, a);
        float p = Tokens.CARD_PAD;
        float tile = Tokens.ICON_TILE;
        Paint.iconTile(ctx, Catalog.icon(m), x + p, y + p, tile, on01, a);
        float tx = x + w - p - Tokens.TOGGLE_W;
        float rowY = y + p + 13;
        Paint.toggle(ctx, tx, rowY - Tokens.TOGGLE_H / 2f, on, hov, a);
        // Sliders glyph: opens the settings sheet.
        float gx = tx - 30;
        boolean glyphOver = g.hover(gx - 4, rowY - 11, 22, 22);
        float gh = g.hoverFade(id + ".glyph", glyphOver);
        if (gh > 0.01f) {
            Paint.fill(ctx, gx - 4, rowY - 11, 22, 22, 7, Colors.withAlpha(0xFFFFFFFF, 0.08f * gh * a));
        }
        Paint.icon(ctx, Icon.SLIDERS, gx, rowY - 7, 14,
                Colors.withAlpha(Colors.lerp(Tokens.ICON_OFF, Tokens.textPrimary(), Math.max(hov * 0.5f, gh)), (0.75f + 0.25f * gh) * a));
        Type.CARD_TITLE.draw(ctx, Type.CARD_TITLE.fit(m.name(), w - p * 2), x + p, y + 58, Colors.withAlpha(Tokens.textPrimary(), a));
        boolean capturing = ("key." + m.id()).equals(g.capturing);
        String key = capturing ? "Press a key…" : (m.bind().isBound() ? m.bind().display() : null);
        float keyW = 0;
        if (key != null) {
            keyW = Math.max(18, Type.CHIP.width(key) + 12);
        }
        float descMax = w - p * 2 - (key != null ? keyW + 8 : 0);
        Type.CARD_DESC.draw(ctx, Type.CARD_DESC.fit(Catalog.line(m), descMax), x + p, y + 75, Colors.withAlpha(Tokens.textSecondary(), a));
        if (key != null) {
            if (capturing) {
                Paint.glow(ctx, x + w - 12 - keyW, y + h - 29, keyW, 18, 6, 8, Tokens.glow(0.4f * a));
            }
            Paint.keycap(ctx, key, null, x + w - 12 - keyW, y + h - 20, capturing ? 1 : 0, 0.9f * a);
        }
        if (over && m.handledBy() != null) {
            g.tooltip(m.handledBy() + " is installed and already does this");
        }
        // Input: the glyph first, then the card.
        if (g.click(gx - 4, rowY - 11, 22, 22) || g.rightClick(x, y, w, h)) {
            UiSounds.click(1.05f);
            openSettings.accept(m);
            return;
        }
        if (g.middleClick(x, y, w, h)) {
            UiSounds.click(1.1f);
            g.startCapture("key." + m.id(), c -> Controls.applyCapture(m, c));
            return;
        }
        if (g.click(x, y, w, h)) {
            toggle(m);
        }
    }

    /** Toggles a module from the menu (quietly), explaining when another mod already covers it. */
    static void toggle(Module m) {
        boolean want = !m.isEnabled();
        m.setEnabled(want, false);
        if (m.isEnabled() != want && m.handledBy() != null) {
            Aqua.notifications().info(m.name(), m.handledBy() + " is installed and already does this");
        }
        UiSounds.toggle(m.isEnabled());
    }
}
