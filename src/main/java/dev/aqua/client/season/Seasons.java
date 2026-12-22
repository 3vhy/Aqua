package dev.aqua.client.season;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Module;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

/** What the seasons that are switched on add to Aqua's screens. */
public final class Seasons {
    private Seasons() {}

    /** The season that decorates right now: the first one that is switched on, or null. */
    @Nullable
    public static Season active() {
        if (Aqua.modules() == null) {
            return null;
        }
        for (Module m : Aqua.modules().all()) {
            if (m instanceof Season s && m.isEnabled()) {
                return s;
            }
        }
        return null;
    }

    /** Snow on the title screen's ground, 0..1. */
    public static float snowOnGround() {
        Season s = active();
        return s != null ? s.snowOnGround() : 0f;
    }

    /** A line for the title screen such as "Merry Christmas", or null. */
    @Nullable
    public static String greeting() {
        Season s = active();
        return s != null ? s.greeting() : null;
    }

    /** A second line such as "3 days to go", or null. */
    @Nullable
    public static String countdown() {
        Season s = active();
        return s != null ? s.countdown() : null;
    }

    /** Things standing on the title screen's ground, behind the character. Sizes in the screen's own units; {@code block} is one block. */
    public static void drawBehind(DrawContext ctx, float w, float h, float block, float parX, float pixel, float alpha) {
        Season s = active();
        if (s != null) {
            s.drawBehind(ctx, w, h, block, parX, pixel, alpha);
        }
    }

    /** What falls or flies in front of the title screen's scene. */
    public static void drawFront(DrawContext ctx, float w, float h, float alpha) {
        Season s = active();
        if (s != null) {
            s.drawFront(ctx, w, h, alpha);
        }
    }
}
