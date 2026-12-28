package dev.aqua.client.design.menu;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

/** A tall pane of glass over a page, with an icon, a title, a line of text and a cross: a module's settings, or a group of Aqua's own. */
final class Panel {
    private static final float WIDTH = 660;
    private static final float HEAD = 110;

    final Icon icon;
    final String title;
    final String line;
    final Page page;
    /** Names of the controls inside begin with this. */
    final String prefix;
    @Nullable final Module module;
    private final Spring appear = new Spring(0f, Motion.STANDARD);
    private final Scroller scroll = new Scroller();
    private boolean closing;

    Panel(Icon icon, String title, String line, Page page, String prefix, @Nullable Module module) {
        this.icon = icon;
        this.title = title;
        this.line = line;
        this.page = page;
        this.prefix = prefix;
        this.module = module;
        appear.target(1f);
        if (Motion.reduced()) {
            appear.snap(1f);
        }
    }

    void close() {
        closing = true;
        appear.target(0f);
        if (Motion.reduced()) {
            appear.snap(0f);
        }
    }

    boolean gone() {
        return closing && appear.get() < 0.02f;
    }

    void render(MenuScreen menu, Gui g, float w, float h, float fade) {
        DrawContext ctx = g.ctx;
        float ap = appear.get01();
        float a = ap * fade;
        boolean narrow = w < 700;
        float pw = Math.min(WIDTH, w - (narrow ? 24 : 80));
        float side = narrow ? 22 : 34;
        float margin = h < 560 ? 14 : 40;
        // As tall as its content, until it fills the window.
        float ph = Math.min(h - margin * 2, HEAD + scroll.content() + 16);
        float x = (w - pw) / 2f;
        float y = (h - ph) / 2f;
        float s = Motion.OPEN_SCALE + (1f - Motion.OPEN_SCALE) * ap;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(w / 2f, h / 2f + (1f - ap) * 14f);
        ctx.getMatrices().scale(s, s);
        ctx.getMatrices().translate(-w / 2f, -h / 2f);
        g.alpha = a;
        Skin.panel(ctx, x, y, pw, ph, 30, a);
        if (!closing && g.capturing == null && g.overlay == null && (g.clicked || g.rightClicked) && !g.blocked && !g.hover(x, y, pw, ph)) {
            g.clicked = false;
            g.rightClicked = false;
            menu.closeSheet();
        }
        float on = module != null ? Math.max(0f, Math.min(1f, g.onSpring(prefix + "tile", module.isEnabled()))) : 0f;
        float tile = 54;
        Paint.iconTile(ctx, icon, x + side, y + 28, tile, on, a);
        float tx = x + side + tile + 20;
        float right = x + pw - side + 6 - 36;
        g.place(prefix + "close", right, y + 24, 36, 36);
        if (Controls.iconButton(g, prefix + "close", right, y + 24, 36, Icon.CLOSE, "Close")) {
            menu.closeSheet();
        }
        float tw = right - tx - 12;
        Type.PANEL_TITLE.draw(ctx, Type.PANEL_TITLE.fit(title, tw), tx, y + 28, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.CARD_DESC.draw(ctx, Type.CARD_DESC.fit(line, tw), tx, y + 60, Colors.withAlpha(Tokens.textSecondary(), a));
        Paint.hairline(ctx, x + side, y + HEAD - 2, pw - side * 2, 1.6f * a);
        float top = y + HEAD - 1;
        float vh = ph - HEAD - 4;
        float jump = page.takeScroll();
        if (jump >= 0) {
            scroll.to(jump);
        }
        g.pushClip(x + 1, top, pw - 2, vh);
        float fy = top;
        scroll.frame(g, x, top, pw, vh, 22, 64f, (gg, off) -> {
            gg.translate(0, fy + 12 - off);
            float b = page.render(gg, x + side, 0, pw - side * 2);
            gg.untranslate();
            return b + 12;
        });
        g.popClip();
        Skin.scrollbar(ctx, x + pw - 12, top + 10, vh - 24, scroll.content(), scroll.at(), 0.8f * a);
        // What lies on the glass stays on the glass.
        if (g.hover(x, y, pw, ph) && g.active == null) {
            g.clicked = false;
            g.rightClicked = false;
            g.middleClicked = false;
            g.scroll = 0;
        }
        ctx.getMatrices().popMatrix();
    }
}
