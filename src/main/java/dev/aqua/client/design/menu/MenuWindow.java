package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.cursor.Cursor;
import net.minecraft.client.gui.cursor.StandardCursors;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * A window of glass. The main window has the sidebar and shows any page; every app (Wardrobe, Music,
 * Themes, ...) can also have a window of its own. Drag the title bar to move it and any edge or corner
 * to resize it. Red closes, yellow minimises to the dock, green (or a double click) zooms.
 */
final class MenuWindow {
    enum State { OPEN, MINIMISED, CLOSING }

    static final float BAR = 52;
    static final float SIDEBAR_W = 216;
    private static final float EDGE = 6;

    private final MenuScreen menu;
    /** The app of a window of its own; null for the main window. */
    @Nullable final Tab app;
    final String id;
    State state = State.OPEN;
    /** Where the window rests, in logical pixels. */
    float x, y, w, h;
    boolean placed;
    boolean zoomed;
    /** How far down the cascade a new window opens. */
    int cascade;
    float lightX, lightY;
    /** Saved place from last time: centre as a share of the screen, size in logical pixels. */
    @Nullable float[] saved;

    private Page page;
    private Tab tab;
    @Nullable private ModulePage detail;
    @Nullable private ModulePage leaving;
    private final Spring push = new Spring(0f, Motion.STANDARD);
    private final Spring pageFade = new Spring(1f, Motion.STANDARD);
    private final Spring appear = new Spring(0f, Motion.STANDARD);
    private final Spring shrink = new Spring(0f, Motion.GLIDE);
    private final Spring front = new Spring(1f, Motion.FADE);
    private final Spring[] rect = {new Spring(0, Motion.STANDARD), new Spring(0, Motion.STANDARD), new Spring(0, Motion.STANDARD),
            new Spring(0, Motion.STANDARD)};
    private final Map<String, Scroll> scrolls = new HashMap<>();
    private final Scroll sideScroll = new Scroll();
    private final Spring drawer = new Spring(0f, Motion.STANDARD);
    private boolean drawerOpen;
    private float grabX, grabY, grabR, grabB;
    private float dockX, dockY;
    private boolean compact;

    private static final class Scroll {
        final Spring pos = new Spring(0f, Motion.GLIDE);
        float target;
        float content;
        /** Fades the scrollbar in while the list moves or the mouse is over it. */
        final Spring bar = new Spring(0f, Motion.FADE);
    }

    MenuWindow(MenuScreen menu, @Nullable Tab app, Tab tab) {
        this.menu = menu;
        this.app = app;
        this.id = app == null ? "main" : "app." + app.name();
        this.tab = tab;
        this.page = menu.page(tab);
        appear.target(1f);
    }

    // ------------------------------------------------------------------ state

    boolean main() {
        return app == null;
    }

    Tab tab() {
        return tab;
    }

    String title() {
        return app != null ? app.label : "Modules";
    }

    @Nullable
    Module module() {
        return detail != null ? detail.module : null;
    }

    @Nullable
    ModulePage detail() {
        return detail;
    }

    float[] bounds() {
        return new float[]{rect[0].peek(), rect[1].peek(), rect[2].peek(), rect[3].peek()};
    }

    /** True once the window stands still, fully opened. */
    boolean settled() {
        return state == State.OPEN && appear.peek() > 0.99f && shrink.peek() < 0.01f;
    }

    void startMinimised() {
        state = State.MINIMISED;
        shrink.snap(1f);
        appear.snap(1f);
    }

    void show(Tab t) {
        if (t != tab) {
            pageFade.snap(0f);
            pageFade.target(1f);
            tab = t;
            page = menu.page(t);
        }
        detail = null;
        leaving = null;
        push.snap(0f);
        drawerOpen = false;
    }

    void push(ModulePage p) {
        if (detail != null) {
            push.snap(0.4f);
        }
        detail = p;
        leaving = null;
        push.target(1f);
        scrolls.remove(p.title());
        drawerOpen = false;
    }

    void pop() {
        if (detail != null) {
            leaving = detail;
            detail = null;
            push.target(0f);
        }
    }

    /** Esc in this window: an open picker, the drawer, then a module's page. */
    boolean back() {
        if (drawerOpen) {
            drawerOpen = false;
            return true;
        }
        if (detail != null) {
            if (!detail.back()) {
                menu.closeSheet();
            }
            return true;
        }
        return page.back();
    }

    void minimise() {
        state = State.MINIMISED;
        shrink.target(1f);
    }

    void restore() {
        if (state != State.OPEN) {
            state = State.OPEN;
            shrink.target(0f);
            appear.target(1f);
        }
    }

    void close() {
        state = State.CLOSING;
        appear.target(0f);
        if (Motion.reduced()) {
            appear.snap(0f);
        }
    }

    boolean gone() {
        return state == State.CLOSING && appear.get() < 0.02f;
    }

    boolean hidden() {
        return state == State.MINIMISED && shrink.get() > 0.995f;
    }

    void zoom() {
        zoomed = !zoomed;
    }

    // ------------------------------------------------------------------ geometry

    private float minW() {
        return main() ? 420 : 340;
    }

    private static float[] size(@Nullable Tab app) {
        if (app == null) {
            return new float[]{980, 600};
        }
        return switch (app) {
            case WARDROBE -> new float[]{800, 580};
            case MUSIC -> new float[]{420, 580};
            case FRIENDS -> new float[]{470, 580};
            case THEMES -> new float[]{720, 590};
            case CONFIGS -> new float[]{780, 570};
            case KEYS -> new float[]{880, 570};
            default -> new float[]{640, 590};
        };
    }

    /** Fits the window into the free area ({@code ax, ay, aw, ah}) of a screen {@code sw} wide. */
    void layout(float ax, float ay, float aw, float ah, boolean compact, float toDockX, float toDockY) {
        this.compact = compact;
        dockX = toDockX;
        dockY = toDockY;
        if (!placed) {
            placed = true;
            float[] s = saved != null ? new float[]{saved[2], saved[3]} : size(app);
            w = Math.max(minW(), Math.min(s[0], aw - 24));
            h = Math.max(320, Math.min(s[1], ah - 16));
            if (saved != null) {
                x = ax + saved[0] * aw - w / 2f;
                y = ay + saved[1] * ah - h / 2f;
            } else {
                x = ax + (aw - w) / 2f + cascade * 30;
                y = ay + (ah - h) / 2f + cascade * 18;
            }
            clamp(ax, ay, aw, ah);
            snap(target(ax, ay, aw, ah));
        }
        if (!(id + "#size").equals(active) && !(id + "#move").equals(active)) {
            clamp(ax, ay, aw, ah);
        }
        float[] t = target(ax, ay, aw, ah);
        for (int i = 0; i < 4; i++) {
            if (active != null || Math.abs(rect[i].peek() - t[i]) < 0.4f && rect[i].target() == t[i]) {
                rect[i].snap(t[i]);
            } else {
                rect[i].target(t[i]);
            }
        }
    }

    private float[] target(float ax, float ay, float aw, float ah) {
        return compact || zoomed ? new float[]{ax, ay, aw, ah} : new float[]{x, y, w, h};
    }

    private void snap(float[] t) {
        for (int i = 0; i < 4; i++) {
            rect[i].snap(t[i]);
        }
    }

    private void clamp(float ax, float ay, float aw, float ah) {
        w = Math.max(Math.min(minW(), aw), Math.min(w, aw));
        h = Math.max(Math.min(320, ah), Math.min(h, ah));
        // Always enough of the title bar left to grab.
        x = Math.max(ax + 160 - w, Math.min(ax + aw - 160, x));
        y = Math.max(ay, Math.min(ay + ah - BAR, y));
    }

    /** The saved form of the window's place, as shares of the free area. */
    float[] place(float ax, float ay, float aw, float ah) {
        if (!placed) {
            return saved != null ? saved : new float[]{0.5f, 0.5f, size(app)[0], size(app)[1]};
        }
        return new float[]{(x + w / 2f - ax) / aw, (y + h / 2f - ay) / ah, w, h};
    }

    boolean contains(float mx, float my) {
        if (state != State.OPEN) {
            return false;
        }
        float e = compact || zoomed ? 0 : 4;
        return mx >= rect[0].peek() - e && my >= rect[1].peek() - e && mx < rect[0].peek() + rect[2].peek() + e
                && my < rect[1].peek() + rect[3].peek() + e;
    }

    // ------------------------------------------------------------------ frame

    @Nullable private String active;

    void render(Gui g, float a, boolean focused, boolean hot) {
        DrawContext ctx = g.ctx;
        float ap = appear.get01();
        float mini = Motion.reduced() ? (state == State.MINIMISED ? 1f : 0f) : shrink.get01();
        float f = front.target(focused).get01();
        float rx = rect[0].get();
        float ry = rect[1].get() + (1f - ap) * 14f;
        float rw = rect[2].get();
        float rh = rect[3].get();
        // The pane itself grows a little as it opens, and shrinks into the dock when minimised.
        float grow = 0.965f + 0.035f * ap;
        float px = rx + rw * (1 - grow) / 2f;
        float py = ry + rh * (1 - grow) / 2f;
        float pw = rw * grow;
        float ph = rh * grow;
        if (mini > 0.001f) {
            float e = mini * mini * (3 - 2 * mini);
            pw += (44 - pw) * e;
            ph += (44 - ph) * e;
            px += (dockX - 22 - px) * (float) Math.pow(e, 0.8);
            py += (dockY - 22 - py) * (float) Math.pow(e, 1.25);
        }
        float pa = a * ap * (1f - mini * mini * mini);
        Skin.window(ctx, px, py, pw, ph, Math.min(Skin.WINDOW_R, pw / 2f), pa, f);
        float ca = a * Math.max(0f, 1f - (1f - ap) * 1.8f) * Math.max(0f, 1f - mini * 3f);
        if (ca <= 0.01f) {
            return;
        }
        active = g.active != null && g.active.startsWith(id + "#") ? g.active : null;
        g.blocked = !hot || state != State.OPEN;
        g.alpha = ca;
        if (!compact && !zoomed) {
            resize(g, rx, ry, rw, rh);
        }
        g.pushClip(px, py, pw, ph);
        boolean side = main() && rw >= 660;
        float left = side ? SIDEBAR_W + 8 : 0;
        boolean covered = main() && !side && (drawerOpen || drawer.get01() > 0.01f);
        boolean blocked = g.blocked;
        g.blocked = blocked || covered;
        content(g, rx + left, ry, rw - left, rh, !side, ca);
        g.alpha = ca;
        g.blocked = blocked;
        if (side) {
            Skin.sidebar(ctx, rx + 8, ry + 8, SIDEBAR_W, rh - 16, Skin.WINDOW_R - 8, ca);
            sidebar(g, rx + 8, ry + 8, SIDEBAR_W, rh - 16, true);
            drawerOpen = false;
        } else if (covered) {
            drawer(g, rx, ry, rw, rh, ca);
        }
        g.popClip();
        if (side || !covered) {
            lights(g, rx + (side ? 30 : 26), ry + (side ? 32 : BAR / 2f + 1), f);
        }
        move(g, rx, ry, rw);
        // The window is a thing: clicks on it never reach what lies behind.
        if (hot && g.active == null && g.hover(rx - 4, ry - 4, rw + 8, rh + 8)) {
            g.clicked = false;
            g.rightClicked = false;
            g.middleClicked = false;
            g.scroll = 0;
        }
        g.blocked = false;
    }

    private void move(Gui g, float rx, float ry, float rw) {
        String key = id + "#move";
        boolean over = g.hover(rx, ry, rw, BAR);
        if (over && g.clicked && g.doubled && !compact) {
            g.clicked = false;
            UiSounds.click(1.1f);
            zoom();
            return;
        }
        if (compact) {
            return;
        }
        boolean was = key.equals(g.active);
        if (over && g.clicked && !was) {
            grabX = g.mx - rx;
            grabY = g.my - ry;
        }
        if (g.drag(key, rx, ry, rw, BAR) && was) {
            float nx = g.mx - grabX;
            float ny = g.my - grabY;
            if (zoomed && Math.abs(nx - rx) + Math.abs(ny - ry) > 6) {
                // Pulling a zoomed window away brings back its own size, under the mouse.
                zoomed = false;
                grabX = Math.min(grabX, w * 0.6f);
                nx = g.mx - grabX;
            }
            if (!zoomed) {
                x = nx;
                y = ny;
            }
        }
    }

    private void resize(Gui g, float rx, float ry, float rw, float rh) {
        String key = id + "#size";
        boolean busy = key.equals(g.active);
        if (!busy) {
            if (!g.hover(rx - 4, ry - 4, rw + 8, rh + 8)) {
                return;
            }
            float corner = 16;
            boolean l = g.mx < rx + EDGE;
            boolean r = g.mx > rx + rw - EDGE;
            boolean t = g.my < ry + 3;
            boolean b = g.my > ry + rh - EDGE;
            boolean br = g.mx > rx + rw - corner && g.my > ry + rh - corner;
            boolean bl = g.mx < rx + corner && g.my > ry + rh - corner;
            grabR = l || bl ? -1 : r || br ? 1 : 0;
            grabB = t ? -1 : b || br || bl ? 1 : 0;
            if (grabR == 0 && grabB == 0) {
                return;
            }
        }
        Cursor c = grabR != 0 && grabB != 0 ? StandardCursors.RESIZE_ALL : grabR != 0 ? StandardCursors.RESIZE_EW : StandardCursors.RESIZE_NS;
        g.ctx.setCursor(c);
        if (!busy && g.clicked) {
            grabX = grabR < 0 ? g.mx - rx : g.mx - rx - rw;
            grabY = grabB < 0 ? g.my - ry : g.my - ry - rh;
        }
        if (g.drag(key, rx - 4, ry - 4, rw + 8, rh + 8) && busy) {
            if (grabR > 0) {
                w = Math.max(minW(), g.mx - grabX - x);
            } else if (grabR < 0) {
                float right = x + w;
                w = Math.max(minW(), right - (g.mx - grabX));
                x = right - w;
            }
            if (grabB > 0) {
                h = Math.max(320, g.my - grabY - y);
            } else if (grabB < 0) {
                float bottom = y + h;
                h = Math.max(320, bottom - Math.max(4, g.my - grabY));
                y = bottom - h;
            }
        }
    }

    /** Close, minimise and zoom. Their signs show while the mouse is near. */
    private void lights(Gui g, float x, float cy, float f) {
        lightX = x;
        lightY = cy;
        DrawContext ctx = g.ctx;
        float a = g.alpha;
        boolean near = g.hover(x - 12, cy - 12, 66, 24);
        float hov = g.hoverFade(id + ".lights", near);
        int grey = Colors.withAlpha(0xFFFFFFFF, 0.24f);
        int[] colors = {Skin.RED, Skin.YELLOW, compact ? 0 : Skin.GREEN};
        Icon[] signs = {Icon.CLOSE, Icon.MINUS, Icon.EXPAND};
        String[] tips = {"Close", "Minimise to the dock", zoomed ? "Back to its size" : "Zoom"};
        for (int i = 0; i < 3; i++) {
            float cx = x + i * 21;
            int c = colors[i] == 0 ? grey : Colors.lerp(grey, colors[i], Math.max(f, hov));
            Paint.circle(ctx, cx, cy, 6.6f, Colors.fade(c, a));
            Paint.border(ctx, cx - 6.6f, cy - 6.6f, 13.2f, 13.2f, 6.6f, 0.8f, Colors.withAlpha(0xFF000000, 0.18f * a));
            if (colors[i] == 0) {
                continue;
            }
            if (hov > 0.02f) {
                Paint.icon(ctx, signs[i], cx - 4, cy - 4, 8, Colors.withAlpha(0xFF000000, 0.62f * hov * a));
            }
            if (g.hover(cx - 10, cy - 11, 20, 22)) {
                g.tooltip(tips[i]);
            }
            if (g.click(cx - 10, cy - 11, 20, 22)) {
                UiSounds.click(i == 0 ? 0.85f : 1.05f);
                switch (i) {
                    case 0 -> menu.closeWindow(this);
                    case 1 -> menu.minimise(this);
                    default -> zoom();
                }
            }
        }
    }

    // ------------------------------------------------------------------ title bar and page

    private void content(Gui g, float x, float y, float w, float h, boolean lightsHere, float a) {
        DrawContext ctx = g.ctx;
        float cy = y + BAR / 2f + 1;
        float p = Motion.reduced() ? (detail != null ? 1f : 0f) : Math.max(0f, Math.min(1f, push.get()));
        if (detail == null && p < 0.005f && leaving != null) {
            menu.gui.forget(ModulePage.prefix(leaving.module));
            leaving = null;
        }
        ModulePage top = detail != null ? detail : leaving;
        // Controls at the right, from the edge inwards.
        float right = x + w - 14;
        if (menu.canOpenInAir()) {
            right -= 30;
            if (Skin.toolButton(g, id + ".air", right, cy, Icon.FLOAT, "Open in the air", false)) {
                menu.openInAir();
                return;
            }
            right -= 4;
        }
        if (main() && !compact && top == null && MenuScreen.isApp(tab)) {
            right -= 30;
            if (Skin.toolButton(g, id + ".pop", right, cy, Icon.EXPAND, "Open " + tab.label + " in its own window", false)) {
                menu.popOut(tab);
                return;
            }
            right -= 4;
        }
        Page shown = detail != null ? detail : page;
        right = shown.toolbar(g, right, cy);
        // Left: the drawer button in small windows, back, and the title.
        float tx = x + 24;
        if (lightsHere) {
            tx = x + 94;
            if (main()) {
                if (Skin.toolButton(g, id + ".drawer", tx - 6, cy, Icon.SIDEBAR, "Show the sidebar", false)) {
                    drawerOpen = true;
                }
                tx += 32;
            }
        }
        if (p > 0.01f) {
            float ba = g.alpha;
            g.alpha = ba * p;
            if (detail != null && Controls.iconButton(g, id + ".back", tx - 4, cy - 15, 30, Icon.CHEVRON_LEFT, "Back to " + page.title())) {
                menu.closeSheet();
            } else if (detail == null) {
                Paint.icon(ctx, Icon.CHEVRON_LEFT, tx + 4, cy - 7, 14, Colors.withAlpha(Tokens.textSecondary(), g.alpha));
            }
            g.alpha = ba;
            tx += 38 * p;
        }
        Scroll sc = scrolls.computeIfAbsent(top != null ? top.title() : tab.name(), k -> new Scroll());
        // Pages with a large header of their own show the small title once that has scrolled away.
        float ta = page instanceof ModulesPage && detail == null ? Math.max(p, Math.max(0f, Math.min(1f, sc.pos.get() / 44f - 0.6f))) : 1f;
        Type.CARD_TITLE.drawMid(ctx, Type.CARD_TITLE.fit(shown.title(), Math.max(20, right - tx - 12)), tx, cy, Colors.withAlpha(Tokens.textPrimary(), ta * a));
        float by = y + BAR;
        float bh = h - BAR;
        g.pushClip(x + 1, by, w - 2, bh - 1);
        boolean blocked = g.blocked;
        float fade = pageFade.get01();
        if (p < 0.995f) {
            g.blocked = blocked || detail != null;
            g.alpha = a * (1f - p) * (0.15f + 0.85f * fade);
            body(g, page, tab.name(), x - p * 60, by + (1f - fade) * 12f, w, bh);
        }
        if (top != null && p > 0.005f) {
            g.blocked = blocked || detail == null;
            g.alpha = a * p;
            body(g, top, top.title(), x + (1f - p) * 60, by, w, bh);
        }
        g.blocked = blocked;
        g.alpha = a;
        g.popClip();
        float line = Math.max(0f, Math.min(1f, sc.pos.peek() / 24f));
        if (line > 0.01f) {
            Paint.fill(ctx, x + (lightsHere ? 1 : 4), by, w - (lightsHere ? 2 : 5), 1, 0, Colors.withAlpha(0xFFFFFFFF, 0.09f * line * a));
        }
    }

    private void body(Gui g, Page p, String key, float x, float y, float w, float h) {
        float pad = w < 520 ? 16 : 26;
        Scroll s = scrolls.computeIfAbsent(key, k -> new Scroll());
        if (p.fixed(w - pad * 2, h)) {
            s.target = 0;
            s.pos.snap(0);
            p.renderFixed(g, x + pad, y + 4, w - pad * 2, h - 4 - Math.min(pad, 22));
            return;
        }
        float jump = p.takeScroll();
        if (jump >= 0) {
            s.target = jump;
        }
        float full = s.content + 8 + 26;
        s.target = Math.max(0, Math.min(Math.max(0, full - h), s.target));
        s.pos.target(s.target);
        float sy = s.pos.get();
        g.translate(0, y + 8 - sy);
        s.content = p.render(g, x + pad, 0, w - pad * 2);
        g.untranslate();
        boolean over = g.hover(x, y, w, h);
        float wheel = g.scrollIn(x, y, w, h);
        if (wheel != 0) {
            s.target -= wheel * 72f;
        }
        s.bar.target(over || Math.abs(sy - s.target) > 1);
        Skin.scrollbar(g.ctx, x + w - 10, y + 6, h - 24, full - 24, sy, g.alpha * (0.35f + 0.65f * s.bar.get01()));
    }

    // ------------------------------------------------------------------ sidebar

    private void drawer(Gui g, float x, float y, float w, float h, float a) {
        float t = drawer.target(drawerOpen).get01();
        Paint.fill(g.ctx, x, y, w, h, Skin.WINDOW_R, Colors.withAlpha(0xFF000000, 0.42f * t * a));
        float dw = Math.min(248, w - 50);
        float dx = x + 8 - (1f - t) * (dw + 20);
        Skin.popup(g.ctx, dx, y + 8, dw, h - 16, Skin.WINDOW_R - 8, a);
        sidebar(g, dx, y + 8, dw, h - 16, false);
        if (g.clicked && !g.hover(dx, y + 8, dw, h - 16) && g.hover(x, y, w, h)) {
            g.clicked = false;
            drawerOpen = false;
        }
    }

    private void sidebar(Gui g, float x, float y, float w, float h, boolean lights) {
        DrawContext ctx = g.ctx;
        float a = g.alpha;
        float p = 10;
        float cy = y + 24;
        if (!lights) {
            Type.CARD_TITLE.drawMid(ctx, "Aqua", x + p + 8, cy, Colors.withAlpha(Tokens.textPrimary(), a));
        }
        if (Skin.toolButton(g, "side.cc", x + w - p - 30, cy, Icon.SWITCHES, "Control Centre", menu.controlCentreOpen())) {
            menu.toggleControlCentre();
        }
        // Search: opens the search field, which looks everywhere.
        float sy = y + 46;
        boolean over = g.hover(x + p, sy, w - p * 2, 32);
        float hov = g.hoverFade("side.search", over);
        Paint.fill(ctx, x + p, sy, w - p * 2, 32, 10, Colors.withAlpha(0xFF000000, (0.20f - 0.05f * hov) * a));
        Paint.borderV(ctx, x + p, sy, w - p * 2, 32, 10, 1f, Colors.withAlpha(0xFF000000, 0.14f * a), Colors.withAlpha(0xFFFFFFFF, 0.13f * a));
        Paint.icon(ctx, Icon.SEARCH, x + p + 10, sy + 9, 14, Colors.withAlpha(Tokens.textSecondary(), a));
        Type.ROW.drawMid(ctx, "Search", x + p + 32, sy + 16, Colors.withAlpha(Tokens.textSecondary(), a));
        Paint.keycap(ctx, "/", null, x + w - p - 26, sy + 16, 0, 0.8f * a);
        if (g.click(x + p, sy, w - p * 2, 32)) {
            UiSounds.click(1f);
            menu.search("");
        }
        // You.
        float vy = sy + 40;
        float vh = y + h - 8 - vy;
        Scroll s = sideScroll;
        s.target = Math.max(0, Math.min(Math.max(0, s.content - vh), s.target));
        s.pos.target(s.target);
        float scroll = s.pos.get();
        g.pushClip(x + 1, vy, w - 2, vh);
        g.translate(0, vy - scroll);
        float ry = 4;
        ry = player(g, x + p, ry, w - p * 2, a) + 12;
        boolean apps = false;
        for (Tab t : Tab.values()) {
            if (t == Tab.PROFILE) {
                continue;
            }
            if (t == Tab.RENDER || t.category == null && !apps) {
                if (t != Tab.RENDER) {
                    apps = true;
                    ry += 10;
                }
                Type.BODY_MEDIUM.draw(ctx, apps ? "Aqua" : "Modules", x + p + 8, ry, Colors.withAlpha(Tokens.textMuted(), a));
                ry += 21;
            }
            place(g, t, x + p, ry, w - p * 2, a);
            if (t == tab && menu.takeReveal()) {
                if (ry < s.target) {
                    s.target = ry - 30;
                } else if (ry + 34 > s.target + vh) {
                    s.target = ry + 40 - vh;
                }
            }
            ry += 34;
        }
        s.content = ry + 6;
        g.untranslate();
        g.popClip();
        float wheel = g.scrollIn(x, vy, w, vh);
        if (wheel != 0) {
            s.target -= wheel * 60f;
        }
        s.bar.target(g.hover(x, vy, w, vh));
        Skin.scrollbar(ctx, x + w - 8, vy + 2, vh - 4, s.content, scroll, s.bar.get01() * a);
    }

    private float player(Gui g, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        float h = 52;
        boolean sel = tab == Tab.PROFILE;
        float hov = g.hoverFade("side.me", g.hover(x, y, w, h));
        float on = g.spring("side.me#sel", sel ? 1f : 0f, Motion.SNAPPY).target(sel).get01();
        ground(ctx, x, y, w, h, 12, hov, on, a);
        Avatar.draw(ctx, x + 27, y + h / 2f, 34, a);
        String name = MinecraftClient.getInstance().getSession().getUsername();
        Type.ROW.draw(ctx, Type.ROW.fit(name, w - 66), x + 54, y + 9, Colors.withAlpha(Colors.lerp(Tokens.textPrimary(), Tokens.onAccent(), on), a));
        Type.BODY.draw(ctx, "Profile", x + 54, y + 28, Colors.withAlpha(Colors.lerp(Tokens.textSecondary(), Tokens.onAccent(), on), 0.9f * a));
        if (g.click(x, y, w, h)) {
            menu.openTab(Tab.PROFILE);
        }
        return y + h;
    }

    private static void ground(DrawContext ctx, float x, float y, float w, float h, float r, float hov, float on, float a) {
        if (hov > 0.01f) {
            Paint.fill(ctx, x, y, w, h, r, Colors.withAlpha(0xFFFFFFFF, 0.08f * hov * (1f - on) * a));
        }
        if (on > 0.01f) {
            Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.lerp(Tokens.accent(), 0xFFFFFFFF, 0.06f), 0.92f * on * a),
                    Colors.withAlpha(Colors.lerp(Tokens.accent(), 0xFF000000, 0.08f), 0.92f * on * a));
        }
    }

    private void place(Gui g, Tab t, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        String key = "side." + t.name();
        g.place(key, x, y, w, 32);
        boolean sel = t == tab;
        float h = 32;
        float hov = g.hoverFade(key, g.hover(x, y, w, h));
        float on = g.spring(key + "#sel", sel ? 1f : 0f, Motion.SNAPPY).target(sel).get01();
        if (g.visible(x, y, w, h)) {
            ground(ctx, x, y, w, h, 10, hov, on, a);
            Skin.tile(ctx, t.icon, x + 7, y + 5, 22, t.top, t.bottom, a);
            int text = Colors.lerp(Tokens.textPrimary(), Tokens.onAccent(), on);
            float room = w - 48;
            if (t.category != null) {
                int n = 0;
                for (Module m : Aqua.modules().all()) {
                    if (m.category() == t.category && m.isEnabled()) {
                        n++;
                    }
                }
                if (n > 0) {
                    Type.BODY.drawRight(ctx, String.valueOf(n), x + w - 10, y + h / 2f, Colors.withAlpha(Colors.lerp(Tokens.textMuted(), Tokens.onAccent(), on), a));
                    room -= 22;
                }
            }
            Type.ROW.drawMid(ctx, Type.ROW.fit(t.label, room), x + 38, y + h / 2f, Colors.withAlpha(text, a));
        }
        if (g.click(x, y, w, h)) {
            menu.openTab(t);
        }
    }
}
