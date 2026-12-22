package dev.aqua.client.design;

import dev.aqua.client.Aqua;
import dev.aqua.client.render.surface.GuiSurface;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.Window;

/**
 * Logical pixels: the new interface is laid out in pixels of a 1920x1080 design and scaled by
 * window height / 1080 (times the player's UI scale), whatever Minecraft's GUI scale is. A 1080p
 * window shows it 1:1, 1440p at 1.33x, 4K at 2x.
 *
 * <p>Portrait windows follow the vertical reference shots instead: there the interface grows until
 * it is a column about {@value #PORTRAIT_W} logical pixels wide (a 576x1024 window draws 1.33
 * physical pixels per logical pixel, not 0.95), without letting fewer than {@value #PORTRAIT_MIN_H}
 * logical rows fit. Between 5:4 and 9:10 the two rules blend, so resizing never jumps.
 *
 * <p>Usage in a screen's render: {@code Logical.push(ctx)}, draw in logical pixels using
 * {@link #width()} and {@link #height()}, then {@code Logical.pop(ctx)}. Mouse positions from
 * Minecraft are in GUI units; convert them with {@link #fromGui(double)}.
 */
public final class Logical {
    public static final float DESIGN_W = 1920f;
    public static final float DESIGN_H = 1080f;
    /** Smallest and largest physical pixels per logical pixel. */
    public static final float MIN_RATIO = 0.5f;
    public static final float MAX_RATIO = 4f;
    /** Logical width a portrait window is scaled to. */
    public static final float PORTRAIT_W = 432f;
    /** Fewest logical rows a portrait window keeps. */
    public static final float PORTRAIT_MIN_H = 720f;
    /** Aspect ratios (width / height) between which the landscape and portrait rules blend. */
    private static final float BLEND_FROM = 1.25f;
    private static final float BLEND_TO = 0.9f;

    private Logical() {}

    private static Window window() {
        return MinecraftClient.getInstance().getWindow();
    }

    // While a GuiSurface is drawn (a menu in the air, the phone) sizes are the surface's, not the window's.

    private static int fbW() {
        GuiSurface s = GuiSurface.current();
        return s != null ? s.pixelWidth() : window().getFramebufferWidth();
    }

    private static int fbH() {
        GuiSurface s = GuiSurface.current();
        return s != null ? s.pixelHeight() : window().getFramebufferHeight();
    }

    private static int guiScale() {
        GuiSurface s = GuiSurface.current();
        return Math.max(1, s != null ? s.scale() : window().getScaleFactor());
    }

    private static float userScale() {
        return Aqua.ui() != null ? (float) Aqua.ui().menuScale.d() : 1f;
    }

    /** Physical (framebuffer) pixels per logical pixel. */
    public static float pixelRatio() {
        return dev.aqua.client.design.menu.Lens.ratio(fbW(), fbH(), userScale(),
                MinecraftClient.getInstance().currentScreen instanceof dev.aqua.client.design.menu.MenuScreen);
    }

    /** Physical pixels per logical pixel for a framebuffer of this size (see the class comment). */
    public static float ratioFor(int fbW, int fbH, float userScale) {
        float w = Math.max(1, fbW);
        float h = Math.max(1, fbH);
        float r = h / DESIGN_H;
        float t = smoothstep(BLEND_FROM, BLEND_TO, w / h);
        if (t > 0f) {
            float portrait = Math.min(w / PORTRAIT_W, h / PORTRAIT_MIN_H);
            r += t * Math.max(0f, portrait - r);
        }
        r *= userScale;
        return Math.max(MIN_RATIO, Math.min(MAX_RATIO, r));
    }

    private static float smoothstep(float edge0, float edge1, float x) {
        float k = Math.max(0f, Math.min(1f, (x - edge0) / (edge1 - edge0)));
        return k * k * (3f - 2f * k);
    }

    /** GUI units per logical pixel (what the pose is scaled by). */
    public static float unit() {
        return pixelRatio() / guiScale();
    }

    /** Width of the window in logical pixels. */
    public static float width() {
        return fbW() / pixelRatio();
    }

    /** Height of the window in logical pixels. */
    public static float height() {
        return fbH() / pixelRatio();
    }

    /** True when the window is tall and narrow enough for the two-column (portrait) layout. */
    public static boolean narrow() {
        return width() < 1100f;
    }

    /** Converts a GUI-unit coordinate (mouse) to logical pixels. */
    public static float fromGui(double gui) {
        return (float) (gui / unit());
    }

    /** Converts logical pixels to GUI units. */
    public static float toGui(float logical) {
        return logical * unit();
    }

    /** Starts drawing in logical pixels. */
    public static void push(DrawContext ctx) {
        float u = unit();
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale(u, u);
    }

    public static void pop(DrawContext ctx) {
        ctx.getMatrices().popMatrix();
    }

    /** Rounds a logical coordinate to the physical pixel grid (crisp 1 px lines). */
    public static float snap(float logical) {
        float r = pixelRatio();
        return Math.round(logical * r) / r;
    }

    /** One physical pixel in logical pixels (for hairlines that should stay one pixel thick). */
    public static float hairline() {
        return 1f / pixelRatio();
    }
}
