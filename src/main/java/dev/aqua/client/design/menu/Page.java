package dev.aqua.client.design.menu;

import dev.aqua.client.design.Paint;
import dev.aqua.client.render.Colors;
import net.minecraft.client.gui.DrawContext;

/** A menu tab that is not a grid of modules (Profile, Settings, Configs). */
interface Page {
    /** Draws controls on the right of the page header (buttons, counts), right-aligned at {@code right}. */
    default void header(Gui g, float right, float cy) {}

    /** Draws the content from (x, y) in the scrolled space; returns its height. */
    float render(Gui g, float x, float y, float w);

    /** The muted hint at the bottom of the page. */
    String hint();

    /** Esc on this page: undo a page-level state first. Returns true if handled. */
    default boolean back() {
        return false;
    }

    /** A quiet panel grouping a page's rows. */
    static void panel(DrawContext ctx, float x, float y, float w, float h, float a) {
        Paint.shadow(ctx, x, y, w, h, 16, 18, 6, 0.25f * a);
        Paint.gradientV(ctx, x, y, w, h, 16, Colors.withAlpha(0xFF130B24, 0.80f * a), Colors.withAlpha(0xFF0C0718, 0.80f * a));
        Paint.borderV(ctx, x, y, w, h, 16, 1f, Colors.withAlpha(0xFFFFFFFF, 0.08f * a), Colors.withAlpha(0xFFFFFFFF, 0.04f * a));
    }
}
