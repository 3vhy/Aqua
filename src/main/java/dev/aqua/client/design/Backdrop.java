package dev.aqua.client.design;

import dev.aqua.client.Aqua;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.GlassBlur;
import dev.aqua.client.render.R2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * The background behind the new menus: the game world strongly blurred (dual Kawase) and
 * darkened, a soft accent-coloured radial glow and a few slowly drifting stars. Without a world
 * (title screen) the same look is drawn on the base colour.
 *
 * <p>Call {@link #draw} from a screen's {@code renderBackground}, in GUI units (it sets up logical
 * pixels itself). Glass surfaces drawn after it blur the same capture.
 */
public final class Backdrop {
    private Backdrop() {}

    /** Blur strength of menu backgrounds, in levels at 1080p (see {@link GlassBlur#requestStrength}). */
    public static int strength() {
        int frost = Aqua.ui() != null ? Math.round(Aqua.ui().glassBlur.f()) : 3;
        // Frost 1..5 maps to 4..6 levels: always strong, as the reference menus are.
        return 3 + Math.max(1, Math.min(3, (frost + 1) / 2));
    }

    /**
     * Draws the backdrop over the whole screen.
     *
     * @param ctx    draw context (GUI units)
     * @param width  screen width in GUI units
     * @param height screen height in GUI units
     * @param alpha  fade (0..1) while the menu opens or closes
     */
    public static void draw(DrawContext ctx, int width, int height, float alpha) {
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean world = mc.world != null;
        boolean glass = Aqua.ui() == null || Aqua.ui().glass();
        if (world && glass) {
            // Everything drawn so far (the world and the HUD) is captured and blurred here.
            ctx.createNewRootLayer();
            GlassBlur.requestStrength(GlassBlur.Slot.BACKDROP, strength());
            GlassBlur.cacheBackdrop();
            dev.aqua.client.render.Glass.blur(ctx);
            GlassBlur.markBackdrop(true);
            R2D.glass(ctx, 0, 0, width, height, 0, R2D.ALL, 0.12f, Colors.withAlpha(0xFFFFFF, alpha),
                    Colors.withAlpha(Tokens.bgBase(), alpha));
            R2D.rect(ctx, 0, 0, width, height, Colors.withAlpha(Tokens.bgBase(), 0.46f * alpha));
        } else if (world) {
            dev.aqua.client.render.Glass.blur(ctx);
            R2D.rect(ctx, 0, 0, width, height, Colors.withAlpha(Tokens.bgBase(), 0.78f * alpha));
        } else {
            R2D.rect(ctx, 0, 0, width, height, Colors.withAlpha(Tokens.bgBase(), alpha));
        }
        Logical.push(ctx);
        float w = Logical.width();
        float h = Logical.height();
        atmosphere(ctx, w, h, alpha, world ? 1f : 1.25f);
        Logical.pop(ctx);
    }

    /** Glow, vignette and stars, in logical pixels. */
    public static void atmosphere(DrawContext ctx, float w, float h, float alpha, float glowStrength) {
        float s = Math.max(w, h);
        // A broad violet glow left of centre and a deeper one low on the right, as light from the orbit.
        Paint.radial(ctx, w * 0.42f, h * 0.46f, s * 0.55f, Colors.withAlpha(Tokens.accent(), 0.16f * glowStrength * alpha));
        Paint.radial(ctx, w * 0.30f, h * 0.38f, s * 0.30f, Colors.withAlpha(Tokens.gradientStart(), 0.10f * glowStrength * alpha));
        Paint.radial(ctx, w * 0.78f, h * 0.86f, s * 0.42f, Colors.withAlpha(Tokens.gradientEnd(), 0.07f * glowStrength * alpha));
        // Vignette: darker edges keep the eye in the middle.
        int edge = Colors.withAlpha(Tokens.bgBase(), 0.55f * alpha);
        int clear = Colors.withAlpha(Tokens.bgBase(), 0f);
        float vy = h * 0.22f;
        float vx = w * 0.16f;
        Paint.gradientV(ctx, 0, 0, w, vy, 0, edge, clear);
        Paint.gradientV(ctx, 0, h - vy, w, vy, 0, clear, edge);
        Paint.gradientH(ctx, 0, 0, vx, h, 0, edge, clear);
        Paint.gradientH(ctx, w - vx, 0, vx, h, 0, clear, edge);
        float seconds = (System.nanoTime() / 1_000_000L) / 1000f;
        if (Motion.reduced()) {
            seconds = 0f;
        }
        Paint.stars(ctx, 0, 0, w, h, seconds % 100000f, 0.66f * alpha);
    }
}
