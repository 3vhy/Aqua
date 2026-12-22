package dev.aqua.client.season;

import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

/** A module that decorates Aqua for a time of the year. */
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

    @Nullable
    default String countdown() {
        return null;
    }

    default void drawBehind(DrawContext ctx, float w, float h, float block, float parX, float pixel, float alpha) {
    }

    default void drawFront(DrawContext ctx, float w, float h, float alpha) {
    }
}
