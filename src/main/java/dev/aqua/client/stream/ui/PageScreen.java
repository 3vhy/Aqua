package dev.aqua.client.stream.ui;

import dev.aqua.client.render.Glass;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.chat.WebChatSource;
import dev.aqua.client.web.WebView;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Shows the chat page Aqua is reading, so the player can answer whatever the site asks of a visitor. */
final class PageScreen extends Screen {
    private final Screen parent;
    private final WebChatSource source;
    private final Kit kit = new Kit();
    private float px, py, pw, ph;

    PageScreen(Screen parent, WebChatSource source) {
        super(Text.literal("Chat page"));
        this.parent = parent;
        this.source = source;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client.world == null) {
            renderPanoramaBackground(ctx, delta);
        }
        Glass.backdrop(ctx, true);
    }

    private float unit() {
        return Math.min(height / 720f, width / 700f);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        WebView v = source.view();
        float u = unit(), w = width / u, h = height / u;
        ph = h - 110;
        pw = v == null ? 400 : ph * v.width() / Math.max(1, v.height());
        px = w / 2 - pw / 2;
        py = 66;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale(u, u);
        kit.begin(ctx, mouseX / u, mouseY / u);
        Glass.window(ctx, px - 14, 14, pw + 28, h - 28, 22, 1);
        kit.text(source.platform().label + " chat page", px + 4, 40, 15, Weight.SEMIBOLD, Kit.TEXT);
        float bw = kit.buttonWidth("Done", Icon.CHECK);
        kit.button("done", px + pw - bw, 25, bw, 30, "Done", Icon.CHECK, Kit.Look.PRIMARY, true, this::close);
        if (v != null && v.texture() != null) {
            R2D.texture(ctx, v.texture(), px, py, pw, ph, 0xFFFFFFFF);
            v.mouseMove(toPageX(kit.mx), toPageY(kit.my));
        } else {
            kit.centre(v == null ? "The page is not open" : "Loading the page", w / 2, h / 2, 14, Weight.MEDIUM, Kit.SOFT);
        }
        kit.end();
        ctx.getMatrices().popMatrix();
    }

    private double toPageX(double x) {
        return source.view() == null ? 0 : (x - px) / pw * source.view().width();
    }

    private double toPageY(double y) {
        return source.view() == null ? 0 : (y - py) / ph * source.view().height();
    }

    private boolean inside(double x, double y) {
        return source.view() != null && x >= px && y >= py && x < px + pw && y < py + ph;
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double x = click.x() / unit(), y = click.y() / unit();
        if (kit.click((float) x, (float) y)) {
            return true;
        }
        if (inside(x, y)) {
            source.view().mouseDown(toPageX(x), toPageY(y), click.button());
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        kit.release();
        if (source.view() != null) {
            source.view().mouseUp(toPageX(click.x() / unit()), toPageY(click.y() / unit()), click.button());
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (inside(x / unit(), y / unit())) {
            source.view().scroll(toPageX(x / unit()), toPageY(y / unit()), -dx * 60, -dy * 60);
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput k) {
        if (k.key() == GLFW.GLFW_KEY_ESCAPE) {
            close();
        } else if (source.view() != null) {
            source.view().key(k.key(), k.modifiers(), true);
            source.view().key(k.key(), k.modifiers(), false);
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput c) {
        if (source.view() != null) {
            source.view().type(c.asString());
        }
        return true;
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
