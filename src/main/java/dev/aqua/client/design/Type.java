package dev.aqua.client.design;

import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.DrawContext;

import java.util.Locale;

/**
 * The type scale, in logical pixels of the 1080p layout. Everything is set in Inter, drawn from
 * glyph atlases made for the exact physical size, with the font's own kerning. Small caps labels
 * and the wordmark get extra letter spacing.
 */
public enum Type {
    PAGE_TITLE(34, Weight.BOLD, 0f),
    SECTION_TITLE(20, Weight.BOLD, 0f),
    /** Large centred title under the orbit (category name). */
    DISPLAY(34, Weight.BOLD, 0f),
    /** The name at the top of a settings panel. */
    PANEL_TITLE(25, Weight.SEMIBOLD, 0f),
    CARD_TITLE(18, Weight.SEMIBOLD, 0f),
    CARD_DESC(14, Weight.REGULAR, 0f),
    BODY(12, Weight.REGULAR, 0f),
    BODY_MEDIUM(12, Weight.MEDIUM, 0f),
    BUTTON(13, Weight.SEMIBOLD, 0f),
    HINT(12, Weight.REGULAR, 0f),
    /** Small-caps section label ("• LOOK"): 10 px, +1.5 px letter spacing, upper case. */
    LABEL(10, Weight.SEMIBOLD, 1.5f),
    /** A row's name in a grouped list; its explanation below uses {@link #BODY}. */
    ROW(14, Weight.MEDIUM, 0f),
    /** Keybind chips and small badges. */
    CHIP(10, Weight.SEMIBOLD, 0f),
    /** The client's wordmark: wide letter-spaced geometric capitals. */
    WORDMARK(18, Weight.BOLD, 5.2f);

    public final float size;
    public final Weight weight;
    public final float tracking;

    Type(float size, Weight weight, float tracking) {
        this.size = size;
        this.weight = weight;
        this.tracking = tracking;
    }

    /** Labels and the wordmark are always upper case. */
    public String prepare(String text) {
        return this == LABEL || this == WORDMARK ? text.toUpperCase(Locale.ROOT) : text;
    }

    public float width(String text) {
        return AquaFont.width(prepare(text), size, weight, tracking);
    }

    public float lineHeight() {
        return AquaFont.height(size, weight);
    }

    /** Draws with the line box's top-left corner at (x, y); returns the advance. */
    public float draw(DrawContext ctx, String text, float x, float y, int color) {
        return AquaFont.draw(ctx, prepare(text), x, y, size, weight, color, tracking);
    }

    /** Draws vertically centred on {@code cy}. */
    public float drawMid(DrawContext ctx, String text, float x, float cy, int color) {
        return draw(ctx, text, x, cy - lineHeight() / 2f, color);
    }

    public float drawCentered(DrawContext ctx, String text, float cx, float cy, int color) {
        return drawMid(ctx, text, cx - width(text) / 2f, cy, color);
    }

    public float drawRight(DrawContext ctx, String text, float right, float cy, int color) {
        return drawMid(ctx, text, right - width(text), cy, color);
    }

    /** Trims with an ellipsis to fit {@code maxWidth}. */
    public String fit(String text, float maxWidth) {
        return AquaFont.ellipsize(prepare(text), maxWidth, size, weight, tracking);
    }
}
