package dev.aqua.client.donut.kit;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.menu.Gui;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.render.surface.GuiSurface;
import dev.aqua.client.spatial.Spatial;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * A window of clear glass over the game: a sidebar of places on the left, the chosen page on the
 * right. It is laid out from the screen's own size in points (720 points to the window's height), so
 * it looks the same at every GUI scale and also works when it is shown in the air.
 */
public abstract class GlassScreen extends Screen {
    /** One place in the sidebar. A null icon makes it a heading. */
    public record Place(String id, String label, @Nullable Icon icon) {}

    protected final Gui gui = new Gui();
    protected final Kit kit = new Kit(gui);
    @Nullable private final Screen parent;
    private final Spring open = new Spring(0f, Motion.STANDARD).target(1f);
    private final Spring size;
    private final Spring page = new Spring(1f, Motion.STANDARD);
    private static boolean expanded;
    private float unit = 1f;

    protected GlassScreen(String title, @Nullable Screen parent) {
        super(Text.literal(title));
        this.parent = parent;
        this.size = new Spring(expanded ? 1f : 0f, Motion.STANDARD).target(expanded);
        if (Motion.reduced()) {
            open.snap(1f);
        }
    }

    @Nullable
    public Screen parent() {
        return parent;
    }

    protected abstract List<Place> places();

    protected abstract String place();

    protected abstract void go(String place);

    /** Draws the page inside the area; the window, sidebar and title are already there. */
    protected abstract void body(Kit k, float x, float y, float w, float h);

    protected abstract String heading();

    protected abstract String tagline();

    /** Draws controls at the right of the title; returns the x where they start. */
    protected float tools(Kit k, float right, float cy) {
        return right;
    }

    /** Screens drawn at the foot of the sidebar (status). */
    protected void foot(Kit k, float x, float y, float w, float h) {}

    /** A copy of this window for {@link Spatial#openInAir}. */
    protected abstract GlassScreen copy();

    /** Puts the caret in a field, as a click on it does. */
    public void focusField(String id) {
        gui.focus(id);
    }

    /** Shows the new page with a short fade. */
    protected final void turned() {
        page.snap(0f);
        page.target(1f);
        gui.focus = null;
        gui.overlay = null;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    // ------------------------------------------------------------------ frame

    private void measure() {
        float user = Aqua.ui() != null ? Math.max(0.75f, Math.min(1.3f, (float) Aqua.ui().menuScale.d())) : 1f;
        float u = Math.min(height / 720f, width / 940f) * user;
        // Large interface scales may crop nothing: the window always keeps the points its pages need.
        unit = Math.max(0.05f, Math.min(u, Math.min(height / 560f, width / 780f)));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client.world == null) {
            super.renderBackground(ctx, mouseX, mouseY, delta);
        }
        R2D.rect(ctx, 0, 0, width, height, Colors.withAlpha(0xFF000000, 0.22f * open.get01()));
        Glass.backdrop(ctx, false);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        measure();
        float o = open.get();
        float alpha = open.get01();
        float lw = width / unit;
        float lh = height / unit;
        GuiSurface surface = GuiSurface.current();
        float px = unit * (surface != null ? surface.scale() : client.getWindow().getScaleFactor());
        gui.begin(ctx, mouseX / unit, mouseY / unit);
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale(unit, unit);
        kit.begin(ctx, alpha, px);
        float e = size.target(expanded || surface != null).get01();
        float w = Math.min(1060, lw - 36);
        float h = Math.min(640, lh - 36);
        w += (lw - 20 - w) * e;
        h += (lh - 20 - h) * e;
        float x = (lw - w) / 2f;
        float y = (lh - h) / 2f;
        float s = Motion.OPEN_SCALE + (1f - Motion.OPEN_SCALE) * o;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(lw / 2f, lh / 2f);
        ctx.getMatrices().scale(s, s);
        ctx.getMatrices().translate(-lw / 2f, -lh / 2f);
        window(ctx, x, y, w, h);
        ctx.getMatrices().popMatrix();
        gui.renderOverlay();
        tip(ctx, lw, lh);
        gui.end();
        ctx.getMatrices().popMatrix();
        if (kit.itemTip != null && !kit.itemTip.isEmpty()) {
            ctx.drawItemTooltip(textRenderer, kit.itemTip, mouseX, mouseY);
        }
    }

    private void window(DrawContext ctx, float x, float y, float w, float h) {
        Glass.window(ctx, x, y, w, h, 24, kit.a);
        // Glass this clear needs a little shade under small text.
        R2D.round(ctx, x, y, w, h, 24, Colors.withAlpha(Tokens.bgBase(), 0.30f * kit.a));
        boolean slim = w < 900;
        float side = slim ? 60 : 196;
        float sx = x + 10;
        float sy = y + 10;
        float sh = h - 20;
        kit.pane(sx, sy, side, sh, 16);
        float dots = slim ? sx + side / 2f - 21 : sx + 16;
        dot("window.close", dots, sy + 16, 0xFFFF5F57, Icon.CLOSE, "Close", this::close);
        dot("window.air", dots + 20, sy + 16, Spatial.available() ? 0xFFFEBC2E : 0, Icon.LAYERS,
                Spatial.available() ? "Leave it in the air" : "Windows in the air are not available", () -> {
                    if (Spatial.available()) {
                        Screen c = copy();
                        client.setScreen(null);
                        Spatial.openInAir(c);
                    }
                });
        dot("window.size", dots + 40, sy + 16, 0xFF28C840, Icon.LAYOUT, expanded ? "Smaller" : "Larger", () -> expanded = !expanded);
        float ey = sy + 44;
        for (Place p : places()) {
            if (p.icon() == null) {
                if (slim) {
                    R2D.rect(ctx, sx + 16, ey + 7, side - 32, 1, kit.white(0.1f));
                    ey += 15;
                } else {
                    kit.label(p.label(), sx + 16, ey + 14, 11f, Weight.SEMIBOLD, kit.faint());
                    ey += 26;
                }
                continue;
            }
            if (entry(p, sx + 8, ey, side - 16, 33, slim) && !p.id().equals(place())) {
                go(p.id());
                turned();
            }
            ey += 35;
        }
        if (!slim && sy + sh - ey > 64) {
            foot(kit, sx + 8, sy + sh - 62, side - 16, 54);
        }
        float bx = sx + side + 22;
        float bw = x + w - 26 - bx;
        float right = tools(kit, bx + bw, y + 40);
        kit.label(heading(), bx, y + 33, 24, Weight.BOLD, kit.text(), right - bx - 12);
        kit.label(tagline(), bx, y + 56, 12.5f, Weight.REGULAR, kit.soft(), right - bx - 12);
        float p = page.get01();
        float was = kit.a;
        kit.a = was * p;
        gui.alpha = kit.a;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(0, (1f - p) * 10);
        body(kit, bx, y + 78, bw, h - 78 - 20);
        ctx.getMatrices().popMatrix();
        kit.a = was;
        gui.alpha = was;
    }

    private void dot(String id, float x, float cy, int color, Icon icon, String tip, Runnable run) {
        boolean over = gui.hover(x - 3, cy - 9, 19, 18);
        int c = color == 0 ? kit.white(0.16f) : Colors.withAlpha(color, kit.a);
        R2D.circle(kit.ctx, x + 6.5f, cy, 6.5f, c);
        R2D.outline(kit.ctx, x, cy - 6.5f, 13, 13, 6.5f, 0.7f, kit.black(0.2f));
        if (over) {
            R2D.icon(kit.ctx, icon, x + 2.5f, cy - 4, 8, kit.black(0.65f));
            gui.tooltip(tip);
        }
        kit.spot(id, x - 3, cy - 9, 19, 18);
        if (gui.click(x - 3, cy - 9, 19, 18)) {
            UiSounds.click(1f);
            run.run();
        }
    }

    private boolean entry(Place p, float x, float y, float w, float h, boolean slim) {
        boolean on = p.id().equals(place());
        String id = "side." + p.id();
        boolean over = kit.spot(id, x, y, w, h);
        float hov = gui.hoverFade(id, over);
        float sel = gui.spring(id + "#sel", on ? 1f : 0f, Motion.SNAPPY).target(on).get01();
        R2D.round(kit.ctx, x, y, w, h, 11, kit.white(0.07f * hov * (1 - sel)));
        if (sel > 0.004f) {
            int c = Tokens.accent();
            R2D.roundGradientV(kit.ctx, x, y, w, h, 11, Colors.withAlpha(Colors.lerp(c, Kit.WHITE, 0.14f), 0.92f * sel * kit.a), Colors.withAlpha(c, 0.92f * sel * kit.a));
            R2D.outlineGradientV(kit.ctx, x, y, w, h, 11, 0.8f, R2D.ALL, kit.white(0.4f * sel), kit.white(0.06f * sel));
        }
        int ink = Colors.lerp(Colors.lerp(kit.soft(), kit.text(), hov), Colors.withAlpha(Tokens.onAccent(), kit.a), sel);
        if (slim) {
            R2D.icon(kit.ctx, p.icon(), x + w / 2f - 9, y + h / 2f - 9, 18, ink);
            if (over) {
                gui.tooltip(p.label());
            }
        } else {
            R2D.icon(kit.ctx, p.icon(), x + 10, y + h / 2f - 8, 16, ink);
            kit.label(p.label(), x + 35, y + h / 2f, 13, Weight.MEDIUM, ink, w - 42);
        }
        if (gui.click(x, y, w, h)) {
            UiSounds.click(1.05f);
            return true;
        }
        return false;
    }

    private void tip(DrawContext ctx, float lw, float lh) {
        String t = gui.shownTip();
        if (t == null || kit.itemTip != null) {
            return;
        }
        float w = Kit.width(t, 12, Weight.MEDIUM) + 22;
        float x = Math.max(6, Math.min(lw - w - 6, gui.mx + 14));
        float y = gui.my + 20 + 28 > lh ? gui.my - 34 : gui.my + 20;
        Glass.popup(ctx, x, y, w, 28, 10, kit.a);
        kit.label(t, x + 11, y + 14, 12, Weight.MEDIUM, kit.text());
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        gui.onClick(click.button(), doubled);
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        gui.onRelease(click.button());
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double dx, double dy) {
        gui.onScroll(dy);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (gui.onKey(input)) {
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
            return true;
        }
        return shortcut(input);
    }

    /** A key pressed while no field has the focus. */
    protected boolean shortcut(KeyInput input) {
        return false;
    }

    @Override
    public boolean charTyped(CharInput input) {
        return gui.onChar(input);
    }

    protected static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }
}
