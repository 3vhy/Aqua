package dev.aqua.client.season;

import dev.aqua.client.cosmetic.Mesh;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

/** What a time of the year adds to Aqua. Everything has a quiet default, so a season only fills in what it uses. */
public interface Season {
    /** Snow on the title screen's ground, 0..1. */
    default float snowOnGround() {
        return 0f;
    }

    /** The season's greeting, or null. */
    @Nullable
    default String greeting() {
        return null;
    }

    /** A line such as "3 days until Christmas", or null. */
    @Nullable
    default String countdown() {
        return null;
    }

    /** Called while the title screen is up; a season rings its bells here, once. */
    default void greet() {
    }

    /** Things standing on the title screen's ground, behind the character; {@code block} is the length of a block. */
    default void drawBehind(DrawContext ctx, float w, float h, float block, float parX, float pixel, float alpha) {
    }

    /** What falls or flies over a menu's background; units are those of a 720 high screen. */
    default void drawFront(DrawContext ctx, float w, float h, float alpha) {
    }

    /** Lights along the lower edge of the title screen's menu bar and other top edges. */
    default void drawTop(DrawContext ctx, float w, float y, float alpha) {
    }

    /** Something settling on the upper edge of a card. */
    default void drawEdge(DrawContext ctx, float x, float y, float w, float r, float alpha) {
    }

    /** True when the season puts its own hat on your player. */
    default boolean wearsHat() {
        return false;
    }

    /** The hat in head space: pixels, top of the head at y = -8, y down, front at -z. */
    default void drawHat(Mesh m, float seconds) {
    }
}
