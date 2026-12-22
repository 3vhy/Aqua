package dev.aqua.client.donut.money.fx;

import dev.aqua.client.Aqua;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.surface.GuiSurface;
import net.minecraft.client.gui.DrawContext;

/** Clear neutral glass for the money windows, banner and boards: almost no colour of its own, a bright rim. */
public final class MoneyGlass {
    private MoneyGlass() {}

    private static final int SMOKE = 0xFF141A24;

    /** @param dark how much smoke is in the glass, 0..1; more reads better over bright scenes */
    public static void panel(DrawContext ctx, float x, float y, float w, float h, float r, float a, float dark) {
        if (a <= 0.004f) {
            return;
        }
        if (GuiSurface.current() != null) {
            R2D.roundGradientV(ctx, x, y, w, h, r, Colors.withAlpha(0xFF2A3342, 0.80f * a), Colors.withAlpha(0xFF0E131C, 0.86f * a));
        } else {
            if (Aqua.ui().shadows()) {
                R2D.shadow(ctx, x, y + 4, w, h, r, 24, Colors.withAlpha(0x000000, 0.32f * a));
            }
            if (Glass.on()) {
                R2D.glass(ctx, x, y, w, h, r, R2D.ALL, 0.2f, Colors.withAlpha(0xFFFFFFFF, a), Colors.withAlpha(SMOKE, 0.82f * a));
                R2D.roundGradientV(ctx, x, y, w, h, r, Colors.withAlpha(SMOKE, dark * 0.86f * a), Colors.withAlpha(0xFF0B0F16, Math.min(1, dark * 1.12f) * a));
            } else {
                R2D.round(ctx, x, y, w, h, r, Colors.withAlpha(SMOKE, 0.94f * a));
            }
        }
        R2D.outlineGradientV(ctx, x, y, w, h, r, 1.2f, R2D.ALL, Colors.withAlpha(0xFFFFFFFF, 0.42f * a), Colors.withAlpha(0xFFFFFFFF, 0.10f * a));
    }

    /** A sheet lying on the glass: rows, cards and groups. */
    public static void sheet(DrawContext ctx, float x, float y, float w, float h, float r, float a, float hover) {
        R2D.round(ctx, x, y, w, h, r, Colors.withAlpha(0xFFFFFFFF, (0.055f + 0.05f * hover) * a));
        R2D.outlineGradientV(ctx, x, y, w, h, r, 1f, R2D.ALL, Colors.withAlpha(0xFFFFFFFF, (0.13f + 0.10f * hover) * a), Colors.withAlpha(0xFFFFFFFF, 0.04f * a));
    }
}
