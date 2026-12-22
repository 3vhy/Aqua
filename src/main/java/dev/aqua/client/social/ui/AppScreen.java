package dev.aqua.client.social.ui;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.phone.PhoneApp;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** Shows a phone app in a glass window of its own, without the phone. */
public final class AppScreen extends Screen {
    public static boolean large;
    private final PhoneApp app;
    @Nullable private final Screen parent;
    private final Spring in = new Spring(0f, Motion.STANDARD);
    private float ax, ay, aw, ah, s = 1;
    private boolean dragging;

    public AppScreen(PhoneApp app, @Nullable Screen parent) {
        super(Text.literal(app.name()));
        this.app = app;
        this.parent = parent instanceof AppScreen p ? p.parent : parent;
        app.onOpen();
    }

    public PhoneApp app() {
        return app;
    }

    /** From points of the app to screen coordinates (used by the in-game tests). */
    public float[] toScreen(float x, float y) {
        return new float[]{ax + x * s, ay + y * s};
    }

    private void layout() {
        float points = large ? 820 : 390, tall = large ? 700 : 800;
        // A point is as large as on a phone held in front of you: the window fills most of the height.
        s = Math.min((height - 24f) / tall, (width - 40f) / points);
        s = Math.min(s, 1.6f);
        aw = points * s;
        ah = Math.min(height - 24f, tall * s);
        ax = Math.round((width - aw) / 2);
        ay = Math.round((height - ah) / 2);
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client.world == null) {
            super.renderBackground(ctx, mouseX, mouseY, delta);
        } else {
            Glass.backdrop(ctx, false);
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        layout();
        float a = Math.max(0, Math.min(1, in.target(1).get()));
        double mx = client.mouse.getScaledX(client.getWindow()), my = client.mouse.getScaledY(client.getWindow());
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(0, (1 - a) * 30);
        float b = 5 * s;
        Glass.window(ctx, ax - b, ay - b, aw + 2 * b, ah + 2 * b, 40 * s + b, a);
        ctx.getMatrices().translate(ax, ay);
        ctx.getMatrices().scale(s, s);
        float w = aw / s, h = ah / s;
        float px = (float) (mx - ax) / s, py = (float) (my - ay) / s;
        app.render(ctx, w, h, px, py, delta);
        corners(ctx, w, h);
        // The two window buttons sit where the status bar would be.
        boolean over = px >= 0 && py >= 0 && py < 46 && px < w;
        button(ctx, large ? Icon.USER : Icon.LAYOUT, w - 62, px, py);
        button(ctx, Icon.CLOSE, w - 30, px, py);
        R2D.round(ctx, w / 2 - 60, h - 10, 120, 4, 2, Colors.withAlpha(app.lightBackground() ? 0 : 0xFFFFFF, over ? 0.5f : 0.35f));
        ctx.getMatrices().popMatrix();
    }

    private void button(DrawContext ctx, Icon i, float cx, float px, float py) {
        boolean on = Math.hypot(px - cx, py - 24) < 15;
        int c = app.lightBackground() ? 0x000000 : 0xFFFFFF;
        R2D.circle(ctx, cx, 24, 13, Colors.withAlpha(c, on ? 0.2f : 0.09f));
        R2D.icon(ctx, i, cx - 7, 24 - 7, 14, Colors.withAlpha(c, on ? 1 : 0.75f));
    }

    /** Rounds the app's corners by drawing the frame over them. */
    private void corners(DrawContext ctx, float w, float h) {
        float r = 40, t = 18;
        R2D.outline(ctx, -t, -t, w + 2 * t, h + 2 * t, r + t, t, 0xFF05070C);
    }

    private float lx(double x) {
        return (float) (x - ax) / s;
    }

    private float ly(double y) {
        return (float) (y - ay) / s;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        float x = lx(click.x()), y = ly(click.y()), w = aw / s;
        if (Math.hypot(x - (w - 30), y - 24) < 16) {
            close();
            return true;
        }
        if (Math.hypot(x - (w - 62), y - 24) < 16) {
            large = !large;
            return true;
        }
        if (x < 0 || y < 0 || x > w || y > ah / s) {
            return false;
        }
        dragging = app.mouseDown(x, y, click.button());
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        boolean was = dragging;
        dragging = false;
        return was && app.mouseUp(lx(click.x()), ly(click.y()), click.button());
    }

    @Override
    public boolean mouseDragged(Click click, double dx, double dy) {
        return dragging && app.mouseDrag(lx(click.x()), ly(click.y()), (float) dx / s, (float) dy / s);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        return app.scroll(lx(mx), ly(my), 0, (float) -v * 48);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (!app.back()) {
                close();
            }
            return true;
        }
        return app.key(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        return app.character(input);
    }

    @Override
    public void tick() {
        app.tick();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void removed() {
        app.onPause();
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
