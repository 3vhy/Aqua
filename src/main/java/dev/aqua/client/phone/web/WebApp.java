package dev.aqua.client.phone.web;

import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.phone.ui.UiApp;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.jetbrains.annotations.Nullable;

/** A website as an app of its own: the page fills the screen below the status bar. */
public class WebApp extends UiApp {
    protected String url;
    @Nullable private final SiteArt art;
    private final int color;
    private final boolean dark, videos;
    protected final WebPane pane;
    protected boolean menu;
    private boolean inPage;

    WebApp(String id, String name, String url, SiteArt art, int color, boolean dark, boolean videos) {
        super(id, name, Icon.GLOBE, art.top, art.bottom);
        this.url = url;
        this.art = art;
        this.color = color;
        this.dark = dark;
        this.videos = videos;
        this.pane = new WebPane(url, true);
    }

    /** A page with its own icon. */
    protected WebApp(String id, String name, int top, int bottom, boolean dark) {
        super(id, name, Icon.GLOBE, top, bottom);
        this.url = "";
        this.art = null;
        this.color = 0;
        this.dark = dark;
        this.videos = false;
        this.pane = new WebPane("", true);
    }

    /** True for a page on the internet, false for one that lives inside the phone. */
    protected boolean site() {
        return true;
    }

    @Override
    public void drawIcon(DrawContext ctx, float x, float y, float size, float alpha) {
        if (art != null) {
            art.draw(ctx, x, y, size, alpha, name(), color);
        }
    }

    @Override
    public boolean landscape() {
        return true;
    }

    @Override
    public boolean lightBackground() {
        return !dark && !(pane.live() ? false : PhoneOs.get().dark());
    }

    @Override
    protected void draw(Ui u) {
        boolean side = PhoneOs.get().sideways();
        if (pane.live()) {
            u.palette(dark);
        }
        float top = side ? 0 : u.top - 6;
        R2D.rect(u.ctx, 0, 0, u.w, u.h, pane.live() ? dark ? 0xFF000000 : 0xFFFFFFFF : u.grouped);
        pane.draw(u, "web", 0, top, u.w, u.h - top);
        if (pane.live()) {
            tab(u);
        }
    }

    /** A small tab at the left edge: back, forward, reload, sound, open outside. */
    private void tab(Ui u) {
        float y = u.h * 0.40f;
        float a = u.anim("menu", menu), near = u.anim("near", !menu && u.over(0, y - 30, 40, 110));
        if (a > 0.01f) {
            if (menu) {
                u.tap("menuoff", 0, 0, u.w, u.h, () -> menu = false);
            }
            boolean m = pane.muted(), site = site();
            Icon sound = m ? Icon.VOLUME : Icon.VOLUME_OFF;
            Icon[] icons = site ? new Icon[]{Icon.CHEVRON_LEFT, Icon.CHEVRON_RIGHT, Icon.RESET, sound, Icon.EXPORT, Icon.POWER} : new Icon[]{Icon.RESET, sound};
            String[] names = site ? new String[]{"Back", "Forward", "Reload", m ? "Sound on" : "Sound off", "Open outside", "Start page"} : new String[]{"Start again", m ? "Sound on" : "Sound off"};
            Runnable mute = () -> pane.mute(!m);
            Runnable[] runs = site ? new Runnable[]{pane::back, pane::forward, pane::reload, mute, () -> WebPane.outside(pane.url()), () -> pane.navigate(url)} : new Runnable[]{pane::reload, mute};
            float w = 190, h = icons.length * 44 + 12, x = -w * (1 - a) + 10 * a;
            float my = Math.min(y - 60, u.h - h - 40);
            my = Math.max(u.top, my);
            R2D.shadow(u.ctx, x, my + 5, w, h, 20, 20, Colors.withAlpha(0, 0.4f * a));
            u.block("menu", x, my, w, h, null);
            u.round(x, my, w, h, 20, Colors.withAlpha(0x1B1C22, 0.96f * a));
            R2D.outline(u.ctx, x, my, w, h, 20, 1, Colors.withAlpha(0xFFFFFF, 0.14f * a));
            for (int i = 0; i < icons.length; i++) {
                float ry = my + 6 + i * 44;
                Runnable r = runs[i];
                boolean keep = r == mute;
                boolean down = u.tap("m" + i, x + 6, ry, w - 12, 44, () -> {
                    r.run();
                    menu = keep;
                });
                if (down || u.over(x + 6, ry, w - 12, 44)) {
                    u.round(x + 6, ry + 1, w - 12, 42, 14, Colors.withAlpha(0xFFFFFF, 0.10f * a));
                }
                u.icon(icons[i], x + 29, ry + 22, 18, Colors.withAlpha(0xFFFFFF, a));
                u.text(names[i], x + 50, ry + 22, 15.5f, Ui.M, Colors.withAlpha(0xFFFFFF, a));
            }
        } else {
            u.tap("tab", 0, y, 20, 54, () -> menu = true);
            float w = 7 + 9 * near;
            u.round(-8, y, w + 8, 54, 8, Colors.withAlpha(0x15161A, 0.45f + 0.35f * near));
            R2D.round(u.ctx, w / 2 - 1.2f, y + 17, 2.4f, 20, 1.2f, Colors.withAlpha(0xFFFFFF, 0.75f));
        }
    }

    // ------------------------------------------------------------------ input: buttons first, then the page

    private boolean onButton(float x, float y) {
        return menu || ui.find("tab") != null && x < 20 && y > ui.h * 0.40f && y < ui.h * 0.40f + 54;
    }

    @Override
    public boolean mouseDown(float x, float y, int button) {
        inPage = pane.live() && !onButton(x, y) && pane.has(x, y);
        if (inPage) {
            pane.down(x, y, button);
            return true;
        }
        return super.mouseDown(x, y, button);
    }

    @Override
    public boolean mouseUp(float x, float y, int button) {
        if (inPage) {
            inPage = false;
            pane.up(x, y, button);
            return true;
        }
        return super.mouseUp(x, y, button);
    }

    @Override
    public boolean mouseDrag(float x, float y, float dx, float dy) {
        if (inPage) {
            pane.drag(x, y);
            return true;
        }
        return super.mouseDrag(x, y, dx, dy);
    }

    @Override
    public boolean scroll(float x, float y, float dx, float dy) {
        if (pane.has(x, y)) {
            pane.scroll(x, y, dx, dy);
        }
        return true;
    }

    @Override
    public boolean key(KeyInput in) {
        return pane.key(in);
    }

    @Override
    public boolean character(CharInput in) {
        if (pane.live()) {
            pane.type(in.asString());
            return true;
        }
        return false;
    }

    @Override
    public boolean typing() {
        return pane.live();
    }

    @Override
    public boolean page(int dir) {
        if (!pane.live()) {
            return false;
        }
        pane.next(dir);
        return true;
    }

    /** True for sites of short videos, where "next" means the next video. */
    public boolean videos() {
        return videos;
    }

    @Override
    public boolean back() {
        if (menu) {
            menu = false;
            return true;
        }
        if (pane.canGoBack()) {
            pane.back();
            return true;
        }
        return false;
    }

    @Override
    public void onPause() {
        menu = false;
        pane.show(false);
    }

    @Override
    public void onClose() {
        pane.close();
    }
}
