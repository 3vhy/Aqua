package dev.aqua.client.web;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Logical;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.spatial.Spatial;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.cursor.StandardCursors;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * The browser as a window: tabs, an address bar with suggestions, bookmarks and history, zoom, sound
 * and the mini player. Laid out in logical pixels. The tabs live on when the window closes.
 */
public final class WebScreen extends Screen {
    private static final float BAR = 92;
    private static final float TABS = 42;
    private static final float R = 18;
    private static final int MAX_TABS = 12;

    /** A tab; the page is made when an address is opened, until then the start page shows. */
    static final class Tab {
        @Nullable WebView view;
        float zoom = 1f;
        String noted = "";
    }

    private static final List<Tab> TABS_OPEN = new ArrayList<>();
    private static int active;

    private enum Focus { PAGE, ADDRESS, PROMPT }

    private enum Grab { NONE, PAGE, MOVE, LEFT, RIGHT, BOTTOM, CORNER, ADDRESS }

    private record Hit(float x, float y, float w, float h, Runnable run) {}

    private final Anim open = new Anim(0f, 220f);
    private final Anim progress = new Anim(0f, 900f);
    private final Anim side = new Anim(0f, 180f);
    private final WebField address = new WebField();
    private final WebField prompt = new WebField();
    @Nullable private WebDialog promptFor;
    private final List<Hit> hits = new ArrayList<>();
    private Focus focus = Focus.PAGE;
    private Grab grab = Grab.NONE;
    private int pageButton;
    private float grabX, grabY;
    private final float[] grabRect = new float[4];
    private boolean sidebar;
    private float sideScroll;
    private float unit = 1f;
    private float mx, my;
    private float wx, wy, ww, wh;
    private float px, py, pw, ph;
    private long sized;
    private int wantW, wantH;
    private float wantScale;
    @Nullable private String tip;
    private float tipX, tipY;
    private int picked = -1;
    private List<WebStore.Entry> suggestions = List.of();

    public WebScreen() {
        super(Text.literal("Web Browser"));
        open.target(1f);
        if (TABS_OPEN.isEmpty()) {
            TABS_OPEN.add(new Tab());
            active = 0;
            WebBrowserModule m = module();
            if (m != null && !m.home.get().isBlank()) {
                go(m.home.get());
            }
        }
        if (tab().view == null) {
            focusAddress();
        }
    }

    /** Opens the browser window. */
    public static void open() {
        MinecraftClient.getInstance().setScreen(new WebScreen());
    }

    /** Opens the browser window on an address, in a new tab. */
    public static void open(String url) {
        WebScreen s = new WebScreen();
        if (s.tab().view != null) {
            s.newTab();
        }
        s.go(url);
        MinecraftClient.getInstance().setScreen(s);
    }

    @Nullable
    private static WebBrowserModule module() {
        return Aqua.modules().get(WebBrowserModule.class);
    }

    private Tab tab() {
        return TABS_OPEN.get(active);
    }

    /** The page in front, or null on the start page (also used by the in-game tests). */
    @Nullable
    public WebView page() {
        return tab().view;
    }

    public int tabs() {
        return TABS_OPEN.size();
    }

    /** Where the page is on the screen, in GUI units: x, y, width, height (for the in-game tests). */
    public float[] pageRect() {
        return new float[]{px * unit, py * unit, pw * unit, ph * unit};
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    // ------------------------------------------------------------------ actions

    private void go(String typed) {
        if (typed.isBlank()) {
            return;
        }
        Tab t = tab();
        if (t.view == null || t.view.closed()) {
            try {
                t.view = WebEngine.open(typed, wantW > 0 ? wantW : 1280, wantH > 0 ? wantH : 720, wantScale > 0 ? wantScale : 1f, false);
            } catch (IllegalStateException e) {
                Aqua.notifications().warn("Web Browser", e.getMessage());
                return;
            }
            hookNewPages(t.view);
        } else {
            t.view.navigate(typed);
        }
        focus = Focus.PAGE;
        suggestions = List.of();
    }

    private static void hookNewPages(WebView v) {
        v.onNewPage(p -> {
            if (TABS_OPEN.size() >= MAX_TABS) {
                p.close();
                return;
            }
            Tab t = new Tab();
            t.view = p;
            hookNewPages(p);
            boolean shown = MinecraftClient.getInstance().currentScreen instanceof WebScreen;
            TABS_OPEN.get(active).view.setVisible(false);
            TABS_OPEN.add(active + 1, t);
            active++;
            p.setVisible(shown);
        });
    }

    private void newTab() {
        if (TABS_OPEN.size() >= MAX_TABS) {
            Aqua.notifications().info("Web Browser", "That is as many tabs as Aqua opens at once");
            return;
        }
        TABS_OPEN.add(new Tab());
        select(TABS_OPEN.size() - 1);
        focusAddress();
    }

    private void select(int i) {
        WebView old = tab().view;
        active = Math.max(0, Math.min(TABS_OPEN.size() - 1, i));
        WebView now = tab().view;
        if (old != null && old != now && !WebMini.pinned(old)) {
            old.setVisible(false);
        }
        if (now != null) {
            now.setVisible(true);
        }
        focus = Focus.PAGE;
        suggestions = List.of();
    }

    private void closeTab(int i) {
        Tab t = TABS_OPEN.remove(i);
        if (t.view != null) {
            t.view.close();
        }
        if (TABS_OPEN.isEmpty()) {
            TABS_OPEN.add(new Tab());
        }
        if (i < active || active >= TABS_OPEN.size()) {
            active = Math.max(0, active - 1);
        }
        if (tab().view != null) {
            tab().view.setVisible(true);
        } else {
            focusAddress();
        }
    }

    private void focusAddress() {
        focus = Focus.ADDRESS;
        WebView v = tab().view;
        address.set(v == null ? "" : v.url(), true);
        suggestions = List.of();
        picked = -1;
    }

    private void zoom(int dir) {
        Tab t = tab();
        t.zoom = dir == 0 ? 1f : Math.max(0.5f, Math.min(2f, Math.round((t.zoom + dir * 0.1f) * 10f) / 10f));
    }

    private void home() {
        WebBrowserModule m = module();
        if (m != null && !m.home.get().isBlank()) {
            go(m.home.get());
        } else if (tab().view != null) {
            tab().view.close();
            tab().view = null;
            focusAddress();
        }
    }

    private void mini() {
        WebView v = tab().view;
        if (v == null) {
            return;
        }
        if (WebMini.pinned(v)) {
            WebMini.unpin();
        } else {
            WebMini.pin(v);
            Aqua.notifications().info("Mini player", "This page stays in the corner when you close the browser");
        }
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (client != null && client.world == null) {
            super.renderBackground(ctx, mouseX, mouseY, delta);
        } else {
            ctx.fill(0, 0, width, height, Colors.withAlpha(0xFF000000, 0.22f * open.get()));
        }
        Glass.backdrop(ctx, false);
    }

    private void layout(float sw, float sh) {
        WebStore s = WebStore.get();
        float minW = Math.min(sw, 760), minH = Math.min(sh, 440);
        if (s.filled) {
            wx = 0;
            wy = 0;
            ww = sw;
            wh = sh;
        } else {
            ww = Math.max(minW, Math.min(sw - 16, s.window[2] * sw));
            wh = Math.max(minH, Math.min(sh - 16, s.window[3] * sh));
            wx = Logical.snap(Math.max(8 - ww * 0.5f, Math.min(sw - ww * 0.5f, s.window[0] * sw)));
            wy = Logical.snap(Math.max(8, Math.min(sh - 80, s.window[1] * sh)));
        }
        px = Logical.snap(wx + (s.filled ? 0 : 1));
        py = Logical.snap(wy + BAR);
        pw = Logical.snap(ww - (s.filled ? 0 : 2));
        ph = Logical.snap(wh - BAR - (s.filled ? 0 : 1));
    }

    private boolean in(float x, float y, float w, float h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    private void button(DrawContext ctx, Icon icon, float x, float cy, boolean on, boolean lit, float a, String name, Runnable run) {
        float s = 32;
        boolean hov = on && grab == Grab.NONE && in(x, cy - s / 2, s, s);
        if (hov || lit) {
            R2D.round(ctx, x, cy - s / 2, s, s, 9, Colors.withAlpha(lit ? Tokens.accent() : 0xFFFFFFFF, (lit ? 0.30f : 0.12f) * a));
        }
        R2D.icon(ctx, icon, x + 7, cy - 9, 18, Colors.withAlpha(Tokens.textPrimary(), (on ? 0.92f : 0.3f) * a));
        if (hov) {
            tip = name;
            tipX = x + s / 2;
            tipY = cy + s / 2 + 8;
        }
        if (on) {
            hits.add(new Hit(x, cy - s / 2, s, s, run));
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        unit = Logical.unit();
        mx = Logical.fromGui(mouseX);
        my = Logical.fromGui(mouseY);
        if (client != null && dev.aqua.client.render.surface.GuiSurface.current() == null) {
            // Whole GUI units are too coarse for a page.
            mx = (float) (client.mouse.getScaledX(client.getWindow()) / unit);
            my = (float) (client.mouse.getScaledY(client.getWindow()) / unit);
        }
        hits.clear();
        tip = null;
        float a = Anim.easeOutCubic(open.get());
        Logical.push(ctx);
        layout(Logical.width(), Logical.height());
        boolean filled = WebStore.get().filled;
        if (a < 1f) {
            float k = 0.96f + 0.04f * a;
            ctx.getMatrices().translate(wx + ww / 2, wy + wh / 2);
            ctx.getMatrices().scale(k, k);
            ctx.getMatrices().translate(-wx - ww / 2, -wy - wh / 2);
        }
        float r = filled ? 0 : R;
        Glass.window(ctx, wx, wy, ww, wh, r, a);
        Tab t = tab();
        if (t.view != null && t.view.closed()) {
            t.view = null;
        }
        WebView v = t.view;
        tabStrip(ctx, a);
        toolbar(ctx, v, t, a);
        if (v == null) {
            startPage(ctx, r, a);
        } else {
            fit(v, t);
            WebDraw.page(ctx, v, px, py, pw, ph, 0, filled ? 0 : R - 1, 14, a);
            if (v.error() != null) {
                pill(ctx, "Try again", px + pw / 2, py + ph / 2 + 92, a, v::reload);
            }
            if (!v.loading() && !v.url().equals(t.noted) && v.error() == null && !v.title().isEmpty()) {
                t.noted = v.url();
                WebStore.get().visited(v.title(), v.url());
            }
        }
        WebDraw.progress(ctx, progress, v, px, py - 2, pw, 2, a);
        sidebar(ctx, a);
        suggestions(ctx, a);
        question(ctx, v, a);
        if (!filled) {
            // A quiet grip in the corner that resizes.
            for (int i = 0; i < 2; i++) {
                float o = 7 + i * 5;
                R2D.line(ctx, wx + ww - o - 1, wy + wh - 5, wx + ww - 5, wy + wh - o - 1, 1.2f, Colors.withAlpha(0xFFFFFFFF, 0.35f * a));
            }
        }
        if (tip != null) {
            float tw = R2D.width(tip, 12, Weight.MEDIUM) + 18;
            float tx = Math.max(6, Math.min(Logical.width() - tw - 6, tipX - tw / 2));
            Glass.popup(ctx, tx, tipY, tw, 26, 8, a);
            R2D.textMid(ctx, tip, tx + 9, tipY + 13, 12, Weight.MEDIUM, Colors.withAlpha(Tokens.textPrimary(), a));
        }
        Logical.pop(ctx);
        pointer(ctx, v);
    }

    private void pointer(DrawContext ctx, @Nullable WebView v) {
        Grab edge = grab != Grab.NONE ? grab : edge();
        if (edge == Grab.LEFT || edge == Grab.RIGHT) {
            ctx.setCursor(StandardCursors.RESIZE_EW);
        } else if (edge == Grab.BOTTOM) {
            ctx.setCursor(StandardCursors.RESIZE_NS);
        } else if (edge == Grab.CORNER) {
            ctx.setCursor(StandardCursors.RESIZE_ALL);
        } else if (overPage() && v != null) {
            v.mouseMove(pageX(), pageY());
            ctx.setCursor(v.cursor());
        } else {
            if (grab == Grab.PAGE && v != null) {
                v.mouseMove(pageX(), pageY());
            }
            for (Hit h : hits) {
                if (in(h.x, h.y, h.w, h.h)) {
                    ctx.setCursor(StandardCursors.POINTING_HAND);
                }
            }
        }
    }

    /** Gives the page the size of its place, once the window has stopped changing. */
    private void fit(WebView v, Tab t) {
        WebBrowserModule m = module();
        float sharp = m != null && !m.sharp.on() ? 0.66f : 1f;
        float scale = Logical.pixelRatio() * t.zoom * sharp;
        int w = Math.round(pw / t.zoom), h = Math.round(ph / t.zoom);
        long now = System.nanoTime();
        if (w != wantW || h != wantH || scale != wantScale) {
            wantW = w;
            wantH = h;
            wantScale = scale;
            sized = now;
        }
        if (v.frame() == 0 || (now - sized > 160_000_000L && grab != Grab.RIGHT && grab != Grab.LEFT && grab != Grab.BOTTOM && grab != Grab.CORNER)) {
            v.resize(w, h, scale);
        }
    }

    private void tabStrip(DrawContext ctx, float a) {
        float cy = wy + TABS / 2 + 3;
        // Close and fill buttons.
        dot(ctx, wx + 22, cy, 0xFFFF5F57, Icon.CLOSE, a, "Close", this::close);
        dot(ctx, wx + 44, cy, 0xFF34C759, Icon.EXPORT, a, WebStore.get().filled ? "Smaller window" : "Fill the screen", () -> {
            WebStore.get().filled ^= true;
            WebStore.get().save();
        });
        float x = wx + 68;
        float room = ww - 68 - 48;
        float tw = Math.min(210, room / TABS_OPEN.size());
        for (int i = 0; i < TABS_OPEN.size(); i++) {
            int n = i;
            WebView v = TABS_OPEN.get(i).view;
            boolean on = i == active;
            boolean hov = grab == Grab.NONE && in(x, cy - 15, tw - 4, 30);
            if (on || hov) {
                R2D.round(ctx, x, cy - 15, tw - 4, 30, 9, Colors.withAlpha(0xFFFFFFFF, (on ? 0.14f : 0.06f) * a));
                if (on) {
                    R2D.outline(ctx, x, cy - 15, tw - 4, 30, 9, 0.8f, Colors.withAlpha(0xFFFFFFFF, 0.12f * a));
                }
            }
            String title = v == null ? "Start page" : v.title();
            boolean playing = v != null && v.media() != null && v.media().playing();
            float textW = tw - 4 - 34 - (hov || on ? 26 : 8);
            if (v != null && v.loading()) {
                WebDraw.spinner(ctx, x + 17, cy, 7, a);
            } else {
                badge(ctx, v == null ? "" : v.url(), playing ? Icon.WEB_SOUND : null, x + 9, cy - 8, 16, a);
            }
            if (textW > 20) {
                R2D.textMid(ctx, AquaFont.ellipsize(title, textW, 13, Weight.MEDIUM), x + 32, cy, 13, Weight.MEDIUM,
                        Colors.withAlpha(on ? Tokens.textPrimary() : Tokens.textSecondary(), a));
            }
            if ((hov || on) && tw > 60) {
                float cx = x + tw - 27;
                boolean ch = in(cx, cy - 9, 18, 18);
                if (ch) {
                    R2D.round(ctx, cx, cy - 9, 18, 18, 5, Colors.withAlpha(0xFFFFFFFF, 0.18f * a));
                }
                R2D.icon(ctx, Icon.CLOSE, cx + 4, cy - 5, 10, Colors.withAlpha(Tokens.textSecondary(), a));
                hits.add(new Hit(cx, cy - 9, 18, 18, () -> closeTab(n)));
            }
            hits.add(new Hit(x, cy - 15, tw - 4, 30, () -> select(n)));
            x += tw;
        }
        button(ctx, Icon.PLUS, x + 2, cy, true, false, a, "New tab", this::newTab);
    }

    private void dot(DrawContext ctx, float cx, float cy, int color, Icon icon, float a, String name, Runnable run) {
        boolean hov = in(cx - 10, cy - 10, 20, 20);
        R2D.circle(ctx, cx, cy, 7, Colors.withAlpha(color, a));
        if (hov) {
            R2D.icon(ctx, icon, cx - 4.5f, cy - 4.5f, 9, Colors.withAlpha(0xFF000000, 0.65f * a));
            tip = name;
            tipX = cx;
            tipY = cy + 16;
        }
        hits.add(new Hit(cx - 10, cy - 10, 20, 20, run));
    }

    private static final int[] BADGES = {0xFF3B82F6, 0xFFEF4444, 0xFF10B981, 0xFFF59E0B, 0xFF8B5CF6, 0xFFEC4899, 0xFF14B8A6, 0xFF64748B};

    /** A site's mark: its first letter on a colour of its own. */
    private static void badge(DrawContext ctx, String url, @Nullable Icon icon, float x, float y, float s, float a) {
        String site = WebAddress.site(url);
        int c = site.isEmpty() ? 0xFF64748B : BADGES[Math.floorMod(site.hashCode(), BADGES.length)];
        R2D.roundGradientV(ctx, x, y, s, s, s * 0.28f, Colors.withAlpha(Colors.lerp(c, 0xFFFFFFFF, 0.18f), a), Colors.withAlpha(c, a));
        if (site.isEmpty() || icon != null) {
            float i = s * 0.68f;
            R2D.icon(ctx, icon != null ? icon : Icon.STAR, x + (s - i) / 2, y + (s - i) / 2, i, Colors.withAlpha(0xFFFFFFFF, a));
        } else {
            R2D.textCentered(ctx, site.substring(0, 1).toUpperCase(java.util.Locale.ROOT), x + s / 2, y + s / 2, s * 0.62f, Weight.BOLD, Colors.withAlpha(0xFFFFFFFF, a));
        }
    }

    private float addrX, addrW, addrY;

    private void toolbar(DrawContext ctx, @Nullable WebView v, Tab t, float a) {
        float cy = wy + TABS + 25;
        float x = wx + 12;
        button(ctx, Icon.CHEVRON_LEFT, x, cy, v != null && v.canGoBack(), false, a, "Back", () -> page().back());
        button(ctx, Icon.CHEVRON_RIGHT, x + 34, cy, v != null && v.canGoForward(), false, a, "Forward", () -> page().forward());
        boolean loading = v != null && v.loading();
        button(ctx, loading ? Icon.CLOSE : Icon.RESET, x + 68, cy, v != null, false, a, loading ? "Stop" : "Reload", () -> {
            if (page().loading()) {
                page().stop();
            } else {
                page().reload();
            }
        });
        button(ctx, Icon.WEB_HOME, x + 102, cy, true, false, a, "Home", this::home);
        float right = wx + ww - 12;
        button(ctx, Icon.LIST, right - 32, cy, true, sidebar, a, "Bookmarks and history", () -> {
            sidebar = !sidebar;
            sideScroll = 0;
        });
        right -= 34;
        if (Spatial.available()) {
            button(ctx, Icon.LAYERS, right - 32, cy, true, false, a, "Open in the air", () -> Spatial.openInAir(new WebScreen()));
            right -= 34;
        }
        button(ctx, Icon.WEB_MINI, right - 32, cy, v != null, v != null && WebMini.pinned(v), a, "Mini player", this::mini);
        button(ctx, v != null && v.muted() ? Icon.WEB_MUTED : Icon.WEB_SOUND, right - 66, cy, v != null, false, a,
                v != null && v.muted() ? "Sound on" : "Sound off", () -> page().setMuted(!page().muted()));
        right -= 68;
        if (t.zoom != 1f) {
            String z = Math.round(t.zoom * 100) + "%";
            R2D.round(ctx, right - 52, cy - 12, 46, 24, 8, Colors.withAlpha(0xFFFFFFFF, (in(right - 52, cy - 12, 46, 24) ? 0.18f : 0.1f) * a));
            R2D.textCentered(ctx, z, right - 29, cy, 12, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), a));
            hits.add(new Hit(right - 52, cy - 12, 46, 24, () -> zoom(0)));
            right -= 54;
        }
        addrX = x + 144;
        addrW = right - 8 - addrX;
        addrY = cy - 17;
        boolean edit = focus == Focus.ADDRESS;
        Glass.well(ctx, addrX, addrY, addrW, 34, 11, a, in(addrX, addrY, addrW, 34) ? 1f : 0f, edit ? 1f : 0f);
        String url = v == null ? "" : v.url();
        boolean secure = url.startsWith("https://");
        R2D.icon(ctx, edit || v == null ? Icon.SEARCH : secure ? Icon.LOCK : Icon.INFO, addrX + 11, cy - 7, 14, Colors.withAlpha(Tokens.textSecondary(), a));
        if (edit) {
            address.draw(ctx, addrX + 33, cy, addrW - 46, "Search or type an address", true, a);
        } else if (v == null) {
            R2D.textMid(ctx, "Search or type an address", addrX + 33, cy, 14, Weight.REGULAR, Colors.withAlpha(Tokens.textSecondary(), 0.75f * a));
        } else {
            String site = WebAddress.site(url), pretty = WebAddress.pretty(url);
            float room = addrW - 76;
            float used = R2D.textMid(ctx, AquaFont.ellipsize(site, room, 14, Weight.MEDIUM), addrX + 33, cy, 14, Weight.MEDIUM, Colors.withAlpha(Tokens.textPrimary(), a));
            String rest = pretty.startsWith(site) ? pretty.substring(site.length()) : "";
            if (!rest.isEmpty() && room - used > 30) {
                R2D.textMid(ctx, AquaFont.ellipsize(rest, room - used, 14, Weight.REGULAR), addrX + 33 + used, cy, 14, Weight.REGULAR,
                        Colors.withAlpha(Tokens.textSecondary(), a));
            }
            boolean saved = WebStore.get().bookmarked(url);
            float sx = addrX + addrW - 32;
            boolean hov = in(sx, cy - 13, 26, 26);
            if (hov) {
                R2D.round(ctx, sx, cy - 13, 26, 26, 8, Colors.withAlpha(0xFFFFFFFF, 0.12f * a));
                tip = saved ? "Remove bookmark" : "Bookmark this page";
                tipX = sx + 13;
                tipY = cy + 24;
            }
            R2D.icon(ctx, Icon.STAR, sx + 5, cy - 8, 16, Colors.withAlpha(saved ? 0xFFFFC947 : Tokens.textSecondary(), a));
            hits.add(new Hit(sx, cy - 13, 26, 26, () -> WebStore.get().toggleBookmark(page().title(), page().url())));
        }
    }

    private void pill(DrawContext ctx, String s, float cx, float cy, float a, Runnable run) {
        float w = R2D.width(s, 14, Weight.SEMIBOLD) + 34;
        boolean hov = in(cx - w / 2, cy - 17, w, 34);
        Glass.accent(ctx, cx - w / 2, cy - 17, w, 34, 17, a, hov ? 1f : 0f);
        R2D.textCentered(ctx, s, cx, cy, 14, Weight.SEMIBOLD, Colors.withAlpha(Tokens.onAccent(), a));
        hits.add(new Hit(cx - w / 2, cy - 17, w, 34, run));
    }

    private void startPage(DrawContext ctx, float r, float a) {
        R2D.roundCorners(ctx, px, py, pw, ph, r, R2D.BOTTOM, Colors.withAlpha(0xFF0A0D12, 0.42f * a));
        float col = Math.min(pw - 60, 780);
        float x = px + (pw - col) / 2;
        float y = py + Math.max(24, Math.min(70, ph * 0.09f));
        if (!WebEngine.available()) {
            WebDraw.message(ctx, Icon.GLOBE, "No browser found", WebEngine.unavailableReason(), px + pw / 2, py + ph * 0.45f, col, 15, a);
            return;
        }
        R2D.text(ctx, "Bookmarks", x, y, 22, Weight.BOLD, Colors.withAlpha(Tokens.textPrimary(), a));
        y += 44;
        List<WebStore.Entry> marks = WebStore.get().bookmarks;
        int cols = Math.max(3, (int) (col / 126));
        float cw = col / cols, ch = 104;
        int rows = Math.max(1, Math.min((int) ((ph - 220) / ch), (marks.size() + cols - 1) / cols));
        for (int i = 0; i < Math.min(marks.size(), rows * cols); i++) {
            WebStore.Entry e = marks.get(i);
            float cx = x + cw * (i % cols), cy = y + ch * (i / cols);
            boolean hov = in(cx + 4, cy, cw - 8, ch - 8);
            if (hov) {
                R2D.round(ctx, cx + 4, cy, cw - 8, ch - 8, 14, Colors.withAlpha(0xFFFFFFFF, 0.09f * a));
            }
            badge(ctx, e.url(), null, cx + cw / 2 - 24, cy + 12, 48, a);
            R2D.textCentered(ctx, AquaFont.ellipsize(e.title(), cw - 18, 13, Weight.MEDIUM), cx + cw / 2, cy + 77, 13, Weight.MEDIUM,
                    Colors.withAlpha(Tokens.textPrimary(), a));
            hits.add(new Hit(cx + 4, cy, cw - 8, ch - 8, () -> go(e.url())));
        }
        if (marks.isEmpty()) {
            R2D.text(ctx, "Pages you star show up here", x, y + 6, 14, Weight.REGULAR, Colors.withAlpha(Tokens.textSecondary(), a));
        }
        y += marks.isEmpty() ? 44 : rows * ch + 16;
        List<WebStore.Entry> hist = WebStore.get().history;
        int n = Math.min(hist.size(), (int) ((py + ph - y - 48) / 38));
        if (n > 0) {
            R2D.text(ctx, "Recently opened", x, y, 16, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), a));
            y += 32;
            for (int i = 0; i < n; i++) {
                row(ctx, hist.get(i), x, y + i * 38, col, a, false);
            }
        }
    }

    private void row(DrawContext ctx, WebStore.Entry e, float x, float y, float w, float a, boolean removable) {
        boolean hov = in(x, y, w, 36);
        if (hov) {
            R2D.round(ctx, x, y, w, 36, 9, Colors.withAlpha(0xFFFFFFFF, 0.09f * a));
        }
        badge(ctx, e.url(), null, x + 9, y + 9, 18, a);
        String site = WebAddress.site(e.url());
        float sw = Math.min(w * 0.4f, R2D.width(site, 12, Weight.REGULAR));
        float right = x + w - 12 - (removable && hov ? 24 : 0);
        String title = AquaFont.ellipsize(e.title(), right - sw - 14 - (x + 38), 13.5f, Weight.MEDIUM);
        R2D.textMid(ctx, title, x + 38, y + 18, 13.5f, Weight.MEDIUM, Colors.withAlpha(Tokens.textPrimary(), a));
        R2D.textRight(ctx, AquaFont.ellipsize(site, sw + 1, 12, Weight.REGULAR), right, y + 18, 12, Weight.REGULAR, Colors.withAlpha(Tokens.textSecondary(), a));
        if (removable && hov) {
            R2D.icon(ctx, Icon.CLOSE, x + w - 25, y + 12, 12, Colors.withAlpha(Tokens.textSecondary(), a));
            hits.add(new Hit(x + w - 32, y + 5, 26, 26, () -> WebStore.get().remove(e)));
        }
        hits.add(new Hit(x, y, w, 36, () -> {
            sidebar = false;
            go(e.url());
        }));
    }

    private float sideX() {
        return px + pw - 340 * side.get();
    }

    private void sidebar(DrawContext ctx, float a) {
        float s = side.target(sidebar).get() * a;
        if (s < 0.01f) {
            return;
        }
        float w = 330, x = sideX(), y = py + 8, h = ph - 18;
        // Nothing under the panel may be clicked.
        hits.removeIf(e -> e.x + e.w > x && e.y >= py);
        Glass.popup(ctx, x, y, w, h, 14, s);
        WebStore st = WebStore.get();
        float ty = y + 14 - sideScroll;
        R2D.pushClip(ctx, x, y + 6, w, h - 12);
        int from = hits.size();
        R2D.text(ctx, "Bookmarks", x + 16, ty, 15, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), s));
        ty += 30;
        for (WebStore.Entry e : List.copyOf(st.bookmarks)) {
            if (ty > y - 40 && ty < y + h) {
                row(ctx, e, x + 8, ty, w - 16, s, true);
            }
            ty += 37;
        }
        ty += 12;
        R2D.text(ctx, "History", x + 16, ty, 15, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), s));
        if (!st.history.isEmpty()) {
            float cw = R2D.width("Clear", 12.5f, Weight.SEMIBOLD);
            R2D.text(ctx, "Clear", x + w - 18 - cw, ty + 2, 12.5f, Weight.SEMIBOLD, Colors.withAlpha(Tokens.accent(), s));
            hits.add(new Hit(x + w - 26 - cw, ty - 3, cw + 16, 24, st::clearHistory));
        } else {
            R2D.text(ctx, "Nothing yet", x + 16, ty + 28, 13, Weight.REGULAR, Colors.withAlpha(Tokens.textSecondary(), s));
        }
        ty += 30;
        for (WebStore.Entry e : List.copyOf(st.history)) {
            if (ty > y - 40 && ty < y + h) {
                row(ctx, e, x + 8, ty, w - 16, s, true);
            }
            ty += 37;
        }
        R2D.popClip(ctx);
        // Rows that scrolled out of the panel cannot be clicked either.
        for (int i = hits.size() - 1; i >= from; i--) {
            Hit t = hits.get(i);
            if (t.y + t.h / 2 < y || t.y + t.h / 2 > y + h) {
                hits.remove(i);
            }
        }
        sideScroll = Math.max(0, Math.min(sideScroll, ty + sideScroll - y - h + 10));
    }

    private void suggestions(DrawContext ctx, float a) {
        if (focus != Focus.ADDRESS || suggestions.isEmpty()) {
            return;
        }
        float h = suggestions.size() * 38 + 12, y = addrY + 40;
        hits.removeIf(e -> e.x < addrX + addrW && e.x + e.w > addrX && e.y + e.h > y && e.y < y + h);
        Glass.popup(ctx, addrX, y, addrW, h, 14, a);
        for (int i = 0; i < suggestions.size(); i++) {
            float ry = y + 6 + i * 38;
            if (i == picked) {
                R2D.round(ctx, addrX + 6, ry, addrW - 12, 36, 9, Colors.withAlpha(Tokens.accent(), 0.35f * a));
            }
            row(ctx, suggestions.get(i), addrX + 6, ry, addrW - 12, a, false);
        }
    }

    private void question(DrawContext ctx, @Nullable WebView v, float a) {
        WebDialog d = v == null ? null : v.dialog();
        if (d != promptFor) {
            promptFor = d;
            if (d != null && d.kind() == WebDialog.Kind.PROMPT) {
                prompt.set(d.defaultText(), true);
                focus = Focus.PROMPT;
            } else if (focus == Focus.PROMPT) {
                focus = Focus.PAGE;
            }
        }
        if (d == null) {
            return;
        }
        hits.removeIf(e -> e.y >= py);
        R2D.rect(ctx, px, py, pw, ph - R, Colors.withAlpha(0xFF000000, 0.35f * a));
        List<String> lines = WebDraw.wrap(d.message(), 372, 14, Weight.REGULAR);
        boolean ask = d.kind() == WebDialog.Kind.PROMPT;
        float w = 420, h = 104 + lines.size() * 20 + (ask ? 46 : 0);
        float x = px + (pw - w) / 2, y = py + Math.max(16, (ph - h) * 0.3f);
        Glass.popup(ctx, x, y, w, h, 18, a);
        R2D.text(ctx, d.site() + " says", x + 24, y + 18, 15, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), a));
        for (int i = 0; i < lines.size(); i++) {
            R2D.text(ctx, lines.get(i), x + 24, y + 44 + i * 20, 14, Weight.REGULAR, Colors.withAlpha(Tokens.textSecondary(), a));
        }
        if (ask) {
            float fy = y + 50 + lines.size() * 20;
            Glass.well(ctx, x + 24, fy, w - 48, 34, 10, a, 0, 1);
            prompt.draw(ctx, x + 36, fy + 17, w - 72, "", focus == Focus.PROMPT, a);
        }
        float bw = d.kind() == WebDialog.Kind.ALERT ? w - 48 : (w - 58) / 2, by = y + h - 50;
        float bx = x + w - 24 - bw;
        Glass.accent(ctx, bx, by, bw, 34, 11, a, in(bx, by, bw, 34) ? 1 : 0);
        R2D.textCentered(ctx, "OK", bx + bw / 2, by + 17, 14, Weight.SEMIBOLD, Colors.withAlpha(Tokens.onAccent(), a));
        hits.add(new Hit(bx, by, bw, 34, () -> d.answer(true, prompt.text())));
        if (d.kind() != WebDialog.Kind.ALERT) {
            Glass.chip(ctx, x + 24, by, bw, 34, 11, a, in(x + 24, by, bw, 34) ? 1 : 0);
            R2D.textCentered(ctx, "Cancel", x + 24 + bw / 2, by + 17, 14, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), a));
            hits.add(new Hit(x + 24, by, bw, 34, () -> d.answer(false, "")));
        }
    }

    // ------------------------------------------------------------------ input

    private boolean overPage() {
        if (tab().view == null || !in(px, py, pw, ph) || promptFor != null || (sidebar && mx > sideX() && my < py + ph - 10)) {
            return false;
        }
        for (Hit h : hits) {
            if (h.y >= py && in(h.x, h.y, h.w, h.h)) {
                return false;
            }
        }
        return !(focus == Focus.ADDRESS && !suggestions.isEmpty() && in(addrX, addrY + 40, addrW, suggestions.size() * 38 + 12));
    }

    private double pageX() {
        return (mx - px) / pw * tab().view.width();
    }

    private double pageY() {
        return (my - py) / ph * tab().view.height();
    }

    private Grab edge() {
        if (WebStore.get().filled || my < wy + BAR) {
            return Grab.NONE;
        }
        boolean r = mx > wx + ww - 4 && mx < wx + ww + 7, b = my > wy + wh - 4 && my < wy + wh + 7, l = mx < wx + 3 && mx > wx - 7;
        if (mx > wx + ww - 16 && my > wy + wh - 16 && mx < wx + ww + 7 && my < wy + wh + 7) {
            return Grab.CORNER;
        }
        return r && my < wy + wh ? Grab.RIGHT : l && my < wy + wh ? Grab.LEFT : b && mx > wx && mx < wx + ww ? Grab.BOTTOM : Grab.NONE;
    }

    private void at(double x, double y) {
        mx = (float) (x / unit);
        my = (float) (y / unit);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        at(click.x(), click.y());
        int b = click.button();
        WebView v = tab().view;
        if (b == 0) {
            Grab e = edge();
            if (e == Grab.NONE) {
                for (Hit h : List.copyOf(hits)) {
                    if (in(h.x, h.y, h.w, h.h)) {
                        UiSounds.click(1f);
                        h.run.run();
                        return true;
                    }
                }
                if (in(addrX, addrY, addrW, 34)) {
                    if (focus != Focus.ADDRESS) {
                        focusAddress();
                    } else if (doubled) {
                        address.set(address.text(), true);
                    } else {
                        address.point(mx, click.hasShift());
                        grab = Grab.ADDRESS;
                    }
                    return true;
                }
                if (!overPage() && in(wx, wy, ww, BAR) && !WebStore.get().filled) {
                    e = Grab.MOVE;
                }
            }
            if (e != Grab.NONE) {
                grab = e;
                grabX = mx;
                grabY = my;
                grabRect[0] = wx;
                grabRect[1] = wy;
                grabRect[2] = ww;
                grabRect[3] = wh;
                return true;
            }
        } else if (b == 2) {
            // Middle click closes a tab.
            float x = wx + 68, tw = Math.min(210, (ww - 116) / TABS_OPEN.size());
            if (in(x, wy + 6, tw * TABS_OPEN.size(), 32)) {
                closeTab(Math.min(TABS_OPEN.size() - 1, (int) ((mx - x) / tw)));
                return true;
            }
        }
        if (overPage()) {
            focus = Focus.PAGE;
            suggestions = List.of();
            v.mouseDown(pageX(), pageY(), b);
            if (b < 3) {
                grab = Grab.PAGE;
                pageButton = b;
            }
            return true;
        }
        if (focus == Focus.ADDRESS && v != null) {
            focus = Focus.PAGE;
            suggestions = List.of();
        }
        if (sidebar && in(wx, wy, ww, wh) && mx < sideX()) {
            sidebar = false;
        }
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        at(click.x(), click.y());
        if (grab == Grab.PAGE && tab().view != null && click.button() == pageButton) {
            tab().view.mouseUp(pageX(), pageY(), pageButton);
        } else if (grab != Grab.NONE && grab != Grab.ADDRESS && grab != Grab.PAGE) {
            WebStore.get().save();
        }
        grab = Grab.NONE;
        return true;
    }

    @Override
    public boolean mouseDragged(Click click, double ox, double oy) {
        at(click.x(), click.y());
        if (grab == Grab.PAGE && tab().view != null) {
            tab().view.mouseMove(pageX(), pageY());
        } else if (grab == Grab.ADDRESS) {
            address.point(mx, true);
        } else if (grab != Grab.NONE) {
            float sw = width / unit, sh = height / unit, dx = mx - grabX, dy = my - grabY;
            float[] w = WebStore.get().window;
            float minW = Math.min(sw, 760), minH = Math.min(sh, 440);
            switch (grab) {
                case MOVE -> {
                    w[0] = (grabRect[0] + dx) / sw;
                    w[1] = (grabRect[1] + dy) / sh;
                }
                case LEFT -> {
                    float nw = Math.max(minW, grabRect[2] - dx);
                    w[0] = (grabRect[0] + grabRect[2] - nw) / sw;
                    w[2] = nw / sw;
                }
                default -> {
                    if (grab != Grab.BOTTOM) {
                        w[2] = Math.max(minW, grabRect[2] + dx) / sw;
                    }
                    if (grab != Grab.RIGHT) {
                        w[3] = Math.max(minH, grabRect[3] + dy) / sh;
                    }
                }
            }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double h, double v) {
        at(x, y);
        if (sidebar && in(sideX(), py, 340, ph)) {
            sideScroll = Math.max(0, sideScroll - (float) v * 48);
        } else if (overPage()) {
            if (client != null && client.isCtrlPressed()) {
                zoom(v > 0 ? 1 : -1);
            } else {
                tab().view.scroll(pageX(), pageY(), -h * 110, -v * 110);
            }
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput k) {
        int key = k.key();
        WebView v = tab().view;
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (promptFor != null) {
                promptFor.answer(false, "");
            } else if (sidebar) {
                sidebar = false;
            } else if (focus == Focus.ADDRESS && v != null) {
                focus = Focus.PAGE;
                suggestions = List.of();
            } else {
                close();
            }
            return true;
        }
        if (k.hasCtrlOrCmd() && !k.hasAlt()) {
            boolean used = true;
            switch (key) {
                case GLFW.GLFW_KEY_L -> focusAddress();
                case GLFW.GLFW_KEY_T -> newTab();
                case GLFW.GLFW_KEY_W -> closeTab(active);
                case GLFW.GLFW_KEY_R -> {
                    if (v != null) {
                        v.reload();
                    }
                }
                case GLFW.GLFW_KEY_TAB -> select(Math.floorMod(active + (k.hasShift() ? -1 : 1), TABS_OPEN.size()));
                case GLFW.GLFW_KEY_EQUAL, GLFW.GLFW_KEY_KP_ADD -> zoom(1);
                case GLFW.GLFW_KEY_MINUS, GLFW.GLFW_KEY_KP_SUBTRACT -> zoom(-1);
                case GLFW.GLFW_KEY_0 -> zoom(0);
                default -> used = false;
            }
            if (used) {
                return true;
            }
        }
        boolean enter = key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
        if (promptFor != null) {
            if (enter) {
                promptFor.answer(true, prompt.text());
            } else if (focus == Focus.PROMPT) {
                prompt.key(k);
            }
            return true;
        }
        if (focus == Focus.ADDRESS) {
            if (enter) {
                String to = picked >= 0 && picked < suggestions.size() ? suggestions.get(picked).url() : address.text();
                go(to);
            } else if (key == GLFW.GLFW_KEY_DOWN || key == GLFW.GLFW_KEY_UP) {
                picked = Math.max(-1, Math.min(suggestions.size() - 1, picked + (key == GLFW.GLFW_KEY_DOWN ? 1 : -1)));
            } else {
                address.key(k);
                typed();
            }
            return true;
        }
        if (v != null) {
            if (key == GLFW.GLFW_KEY_F5) {
                v.reload();
            } else if (k.hasAlt() && key == GLFW.GLFW_KEY_LEFT) {
                v.back();
            } else if (k.hasAlt() && key == GLFW.GLFW_KEY_RIGHT) {
                v.forward();
            } else {
                v.key(key, k.modifiers(), true);
            }
        }
        return true;
    }

    private void typed() {
        suggestions = WebStore.get().suggest(address.text(), 6);
        picked = -1;
    }

    @Override
    public boolean keyReleased(KeyInput k) {
        if (focus == Focus.PAGE && tab().view != null && promptFor == null) {
            tab().view.key(k.key(), k.modifiers(), false);
        }
        return true;
    }

    @Override
    public boolean charTyped(CharInput c) {
        if (!c.isValidChar()) {
            return true;
        }
        if (focus == Focus.ADDRESS) {
            address.insert(c.asString());
            typed();
        } else if (focus == Focus.PROMPT) {
            prompt.insert(c.asString());
        } else if (tab().view != null && promptFor == null) {
            tab().view.type(c.asString());
        }
        return true;
    }

    @Override
    protected void init() {
        WebView v = tab().view;
        if (v != null) {
            v.setVisible(true);
        }
    }

    @Override
    public void removed() {
        WebMini.browserClosed(tab().view);
        for (Tab t : TABS_OPEN) {
            if (t.view != null && !WebMini.pinned(t.view)) {
                t.view.setVisible(false);
            }
        }
        super.removed();
    }
}
