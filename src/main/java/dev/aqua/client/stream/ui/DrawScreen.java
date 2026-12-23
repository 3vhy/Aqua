package dev.aqua.client.stream.ui;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.stream.StreamHub;
import dev.aqua.client.stream.giveaway.Giveaway;
import dev.aqua.client.stream.show.ShowPlace;
import dev.aqua.client.stream.show.ShowRunner;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** The draw on a sheet of glass over the whole window. */
public final class DrawScreen extends Screen {
    @Nullable private final Screen parent;
    private final Kit kit = new Kit();
    private final Spring open = new Spring(0, Motion.STANDARD);
    private boolean leaving;

    public DrawScreen(@Nullable Screen parent) {
        super(Text.literal("Giveaway draw"));
        this.parent = parent;
    }

    public Kit kit() {
        return kit;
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
        float a = open.get01();
        // Daylight behind glass: brighter at the top, a little shade at the foot for the controls.
        R2D.roundGradientV(ctx, 0, 0, width, height, 0, dev.aqua.client.render.Colors.fade(0x4CDDF2FF, a), dev.aqua.client.render.Colors.fade(0x4C0D2A42, a));
    }

    private float unit() {
        return ShowPaint.scale(width, height);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ShowRunner r = ShowRunner.get();
        float a = open.target(leaving || !r.active() ? 0 : 1).get01();
        if (leaving && a < 0.03f) {
            close();
            return;
        }
        r.show(ctx, 0, 0, width, height, a);
        float u = unit(), w = width / u, h = height / u;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().scale(u, u);
        kit.alpha = a;
        kit.begin(ctx, mouseX / u, mouseY / u);
        ShowPaint.draw(ctx, w, h, h - 74, a);
        buttons(r, w, h);
        kit.end();
        ctx.getMatrices().popMatrix();
    }

    private void buttons(ShowRunner r, float w, float h) {
        float y = h - 58, bh = 38;
        if (!r.revealed()) {
            float bw = kit.buttonWidth("Skip", Icon.NEXT);
            kit.button("skip", w / 2 - bw / 2, y, bw, bh, "Skip", Icon.NEXT, Kit.Look.NORMAL, true, r::skip);
            return;
        }
        float k = Anim.clamp01(r.sinceReveal() * 2 - 1.6f);
        if (k <= 0) {
            return;
        }
        kit.alpha *= k;
        if (r.isPreview()) {
            float bw = kit.buttonWidth("Done", Icon.CHECK);
            kit.button("done", w / 2 - bw / 2, y, bw, bh, "Done", Icon.CHECK, Kit.Look.PRIMARY, true, () -> leaving = true);
            kit.alpha /= k;
            return;
        }
        boolean more = !Giveaway.get().pool().isEmpty();
        float one = kit.buttonWidth("Draw again", Icon.RESET), two = kit.buttonWidth("Another winner", Icon.PLUS), three = kit.buttonWidth("Done", Icon.CHECK);
        float x = w / 2 - (one + two + three + 20) / 2;
        kit.tip("This winner did not turn up: replace them", x, y, one, bh);
        kit.button("redraw", x, y, one, bh, "Draw again", Icon.RESET, Kit.Look.NORMAL, more, () -> again(true));
        kit.tip("Keep this winner and draw one more", x + one + 10, y, two, bh);
        kit.button("another", x + one + 10, y, two, bh, "Another winner", Icon.PLUS, Kit.Look.NORMAL, more, () -> again(false));
        kit.button("done", x + one + two + 20, y, three, bh, "Done", Icon.CHECK, Kit.Look.PRIMARY, true, () -> leaving = true);
        kit.alpha /= k;
    }

    private void again(boolean replace) {
        StreamHub.giveaway().drawWinner(replace, ShowPlace.GLASS);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        return kit.click((float) click.x() / unit(), (float) click.y() / unit());
    }

    @Override
    public boolean mouseReleased(Click click) {
        kit.release();
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            leaving = true;
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }

    @Override
    public void removed() {
        // Replaced by the next draw's animation in the same screen object, or closed.
        if (client.currentScreen != this || leaving) {
            ShowRunner.get().stop();
        }
    }
}
