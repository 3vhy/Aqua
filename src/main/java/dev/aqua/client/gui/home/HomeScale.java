package dev.aqua.client.gui.home;

import dev.aqua.client.render.surface.GuiSurface;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * Units of the title and pause screens: a 1280x720 design that grows with the window and never gets
 * so small that text stops being readable. The free space changes with the window's shape, so
 * everything is placed from {@link #w} and {@link #h}. Made from the screen's own size, never the
 * window's, so a screen shown on a surface in the air is laid out right too.
 */
public record HomeScale(float w, float h, float unit) {
    private static final float MIN = 0.72f;

    public static HomeScale of(int guiW, int guiH) {
        GuiSurface s = GuiSurface.current();
        float px = Math.max(1, s != null ? s.scale() : MinecraftClient.getInstance().getWindow().getScaleFactor());
        float ratio = Math.max(MIN, Math.min(guiW * px / 1280f, guiH * px / 720f));
        float unit = ratio / px;
        return new HomeScale(guiW / unit, guiH / unit, unit);
    }

    public float of(double gui) {
        return (float) (gui / unit);
    }

    public float gui(float v) {
        return v * unit;
    }

    public void push(DrawContext ctx) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale(unit, unit);
    }

    public static void pop(DrawContext ctx) {
        ctx.getMatrices().popMatrix();
    }

    /** The mouse in design units with sub-unit precision (GUI units are whole numbers and make motion step). */
    public float[] mouse(int guiX, int guiY) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (GuiSurface.current() != null) {
            return new float[]{of(guiX), of(guiY)};
        }
        double x = mc.mouse.getScaledX(mc.getWindow()), y = mc.mouse.getScaledY(mc.getWindow());
        // A caller that hands in another position (a test, a screen in the air) wins.
        if (Math.abs(x - guiX) > 1.5 || Math.abs(y - guiY) > 1.5) {
            return new float[]{of(guiX), of(guiY)};
        }
        return new float[]{of(x), of(y)};
    }
}
