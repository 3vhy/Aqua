package dev.aqua.client.phone.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.aqua.client.phone.PhoneApp;
import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.phone.os.PhoneData;
import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.phone.ui.Field;
import dev.aqua.client.phone.ui.RoundTex;
import dev.aqua.client.phone.ui.Scroll;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.phone.ui.UiApp;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The phone's browser: tabs, one box for addresses and searches, bookmarks and history. */
public final class BrowserApp extends UiApp {
    private static final int TABS = 12, LIVE = 4, HISTORY = 200;

    private enum View { PAGE, TABS, BOOKMARKS, HISTORY }

    private static final class Tab {
        /** Null while the tab shows the start page. */
        WebPane pane;
        long used;
        String logged = "";

        Tab(String url) {
            pane = url == null ? null : new WebPane(url, true, false);
        }
    }

    private final List<Tab> tabs = new ArrayList<>();
    private int current;
    private View view = View.PAGE;
    private final Field address = new Field(2000);
    private final Field name = new Field(24);
    private boolean menu, inPage, loaded;

    public BrowserApp() {
        super("browser", "Browser", Icon.GLOBE, 0xFF4FB4FF, 0xFF1C62E0);
        address.onSubmit = this::go;
    }

    @Override
    public void drawIcon(DrawContext ctx, float x, float y, float s, float a) {
        R2D.roundGradientV(ctx, x, y, s, s, s * 0.23f, Colors.withAlpha(0xF7F9FC, a), Colors.withAlpha(0xDCE4EF, a));
        float cx = x + s / 2, cy = y + s / 2, r = s * 0.36f;
        R2D.circle(ctx, cx, cy, r, Colors.withAlpha(0x1F7DF0, a));
        R2D.circle(ctx, cx - r * 0.12f, cy - r * 0.16f, r * 0.82f, Colors.withAlpha(0x49A7FF, 0.55f * a));
        // A wave through a globe.
        for (int i = 0; i < 24; i++) {
            float t = i / 23f, wx = cx - r * 0.86f + r * 1.72f * t, half = (float) Math.sqrt(Math.max(0, 1 - Math.pow((wx - cx) / r, 2))) * r;
            float wy = cy + (float) Math.sin(t * Math.PI * 2) * r * 0.24f;
            R2D.circle(ctx, wx, Math.min(cy + half - s * 0.03f, wy), s * 0.034f, Colors.withAlpha(0xFFFFFF, a));
        }
        R2D.circle(ctx, cx + r * 0.38f, cy - r * 0.46f, s * 0.055f, Colors.withAlpha(0xFFFFFF, a));
    }

    private void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        for (JsonElement e : PhoneData.list("tabs")) {
            if (tabs.size() < TABS) {
                tabs.add(new Tab(e.getAsString().isEmpty() ? null : e.getAsString()));
            }
        }
        if (tabs.isEmpty()) {
            tabs.add(new Tab(null));
        }
        current = tabs.size() - 1;
        sync();
    }

    private void saveTabs() {
        JsonArray a = new JsonArray();
        for (Tab t : tabs) {
            a.add(t.pane == null ? "" : t.pane.url());
        }
        PhoneData.put("tabs", a);
    }

    private Tab tab() {
        load();
        current = Math.max(0, Math.min(tabs.size() - 1, current));
        return tabs.get(current);
    }

    private void sync() {
        Tab t = tabs.get(Math.max(0, Math.min(tabs.size() - 1, current)));
        address.set(t.pane == null ? "" : t.pane.url());
    }

    private void select(int i) {
        Tab old = tab();
        if (old.pane != null) {
            old.pane.show(false);
        }
        current = i;
        view = View.PAGE;
        menu = false;
        sync();
        // Only a few pages stay loaded; the others open again when they are chosen.
        tab().used = System.nanoTime();
        long alive = tabs.stream().filter(t -> t.pane != null && t.pane.live()).count();
        while (alive-- > LIVE) {
            tabs.stream().filter(t -> t != tab() && t.pane != null && t.pane.live()).min(java.util.Comparator.comparingLong(t -> t.used)).ifPresent(t -> t.pane.close());
        }
    }

    public void openTab(String url) {
        load();
        if (tab().pane != null) {
            if (tabs.size() >= TABS) {
                closeTab(0);
            }
            tabs.add(new Tab(null));
            select(tabs.size() - 1);
        }
        if (url != null) {
            navigate(url);
        }
        saveTabs();
    }

    private void closeTab(int i) {
        Tab t = tabs.remove(i);
        if (t.pane != null) {
            t.pane.close();
        }
        if (tabs.isEmpty()) {
            tabs.add(new Tab(null));
        }
        if (current >= i && current > 0) {
            current--;
        }
        sync();
        saveTabs();
    }

    private void navigate(String to) {
        Tab t = tab();
        if (t.pane == null) {
            t.pane = new WebPane(PhoneWeb.address(to), true, false);
        } else {
            t.pane.navigate(to);
        }
        view = View.PAGE;
        address.set(t.pane.url());
        saveTabs();
    }

    private void go() {
        if (!address.isEmpty()) {
            ui.focus(null);
            navigate(address.get());
        }
    }

    // ------------------------------------------------------------------ history and bookmarks

    private void log(Tab t) {
        String url = t.pane.url();
        if (!t.pane.live() || t.pane.loading() || url.equals(t.logged)) {
            return;
        }
        t.logged = url;
        JsonArray h = PhoneData.list("history");
        for (int i = h.size() - 1; i >= 0; i--) {
            if (url.equals(PhoneData.text(h.get(i).getAsJsonObject(), "url", ""))) {
                h.remove(i);
            }
        }
        JsonObject o = new JsonObject();
        o.addProperty("title", t.pane.title());
        o.addProperty("url", url);
        o.addProperty("time", System.currentTimeMillis());
        h.add(o);
        while (h.size() > HISTORY) {
            h.remove(0);
        }
        saveTabs();
    }

    private static int bookmark(String url) {
        JsonArray b = PhoneData.list("bookmarks");
        for (int i = 0; i < b.size(); i++) {
            if (url.equals(PhoneData.text(b.get(i).getAsJsonObject(), "url", ""))) {
                return i;
            }
        }
        return -1;
    }

    private void toggleBookmark() {
        WebPane p = tab().pane;
        if (p == null) {
            return;
        }
        int at = bookmark(p.url());
        if (at >= 0) {
            PhoneData.list("bookmarks").remove(at);
            ui.toast("Bookmark removed");
        } else {
            JsonObject o = new JsonObject();
            o.addProperty("title", p.title());
            o.addProperty("url", p.url());
            PhoneData.list("bookmarks").add(o);
            ui.toast("Bookmark added");
        }
        PhoneData.changed();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public boolean landscape() {
        return true;
    }

    @Override
    protected void draw(Ui u) {
        Tab t = tab();
        switch (view) {
            case TABS -> tabsView(u);
            case BOOKMARKS -> list(u, "Bookmarks", "bookmarks");
            case HISTORY -> list(u, "History", "history");
            case PAGE -> page(u, t);
        }
    }

    private float barTop(Ui u) {
        return PhoneOs.get().sideways() ? 24 : u.top - 4;
    }

    private void page(Ui u, Tab t) {
        float top = barTop(u), bar = 50, tools = PhoneOs.get().sideways() ? 0 : 46;
        float bottom = u.h - tools - (PhoneOs.get().sideways() ? 0 : u.bottom - 6);
        u.fill(u.dark ? 0xFF16161A : 0xFFF6F6F9);
        if (t.pane == null) {
            start(u, top + bar, bottom);
        } else {
            t.pane.draw(u, "web", 0, top + bar, u.w, bottom - top - bar);
            log(t);
        }
        // Address box
        boolean editing = u.focused() == address;
        if (!editing && t.pane != null) {
            String url = t.pane.url();
            if (!url.equals(address.get())) {
                address.set(url);
            }
        }
        float x = 12, w = u.w - 24;
        if (PhoneOs.get().sideways()) {
            u.iconButton("bback", Icon.CHEVRON_LEFT, 30, top + bar / 2, 20, u.accent, this::goBack);
            u.iconButton("btabs", Icon.LAYERS, u.w - 66, top + bar / 2, 20, u.accent, () -> view = View.TABS);
            u.iconButton("bmenu", Icon.LIST, u.w - 28, top + bar / 2, 20, u.accent, () -> menu = !menu);
            x = 56;
            w = u.w - 56 - 96;
        }
        if (editing || t.pane == null) {
            u.field("fieldaddr", address, x, top + 5, w - (editing ? 66 : 0), 40, "Search or type an address", Icon.SEARCH);
            if (editing) {
                u.textButton("addrcancel", "Cancel", u.w - 14 - (PhoneOs.get().sideways() ? 84 : 0), top + 25, true, u.accent, () -> {
                    u.focus(null);
                    sync();
                });
            }
        } else {
            String url = t.pane.url();
            u.tap("fieldopen", x, top + 5, w - 44, 40, () -> {
                address.selectAll();
                u.focus(address);
            });
            u.round(x, top + 5, w, 40, 12, u.fill);
            String host = PhoneWeb.host(url);
            float tw = Math.min(w - 90, Ui.width(host, 16, Ui.M));
            if (url.startsWith("https:")) {
                u.icon(Icon.LOCK, x + (w - tw) / 2 - 13, top + 25, 12, u.text2);
            }
            u.centerFit(host, x + w / 2, top + 25, w - 90, 16, Ui.M, u.text);
            u.iconButton("breload", t.pane.loading() ? Icon.CLOSE : Icon.RESET, x + w - 21, top + 25, 15, u.text2, t.pane::reload);
            if (t.pane.loading()) {
                float k = (System.currentTimeMillis() % 1200) / 1200f;
                R2D.round(u.ctx, x + (w - 60) * k, top + 47, 60, 2, 1, u.accent);
            }
        }
        if (tools > 0) {
            float cy = bottom + tools / 2, step = u.w / 5;
            u.line(0, bottom, u.w);
            boolean page = t.pane != null;
            u.iconButton("bback", Icon.CHEVRON_LEFT, step * 0.5f, cy, 22, page ? u.accent : u.text3, this::goBack);
            u.iconButton("bforward", Icon.CHEVRON_RIGHT, step * 1.5f, cy, 22, page ? u.accent : u.text3, () -> {
                if (tab().pane != null) {
                    tab().pane.forward();
                }
            });
            u.iconButton("bnew", Icon.PLUS, step * 2.5f, cy, 23, u.accent, () -> openTab(null));
            float tx = step * 3.5f;
            u.tap("btabs", tx - 22, cy - 20, 44, 40, () -> view = View.TABS);
            R2D.outline(u.ctx, tx - 10, cy - 10, 20, 20, 5, 1.8f, u.accent);
            u.center(String.valueOf(tabs.size()), tx, cy, 12, Ui.B, u.accent);
            u.iconButton("bmenu", Icon.LIST, step * 4.5f, cy, 22, u.accent, () -> menu = !menu);
        }
        menu(u, t, bottom);
    }

    private void goBack() {
        if (tab().pane != null) {
            tab().pane.back();
        }
    }

    private void menu(Ui u, Tab t, float bottom) {
        float a = u.anim("menu", menu);
        if (a < 0.01f) {
            return;
        }
        if (menu) {
            u.block("menubg", 0, 0, u.w, u.h, () -> menu = false);
        }
        boolean marked = t.pane != null && bookmark(t.pane.url()) >= 0;
        String[] names = {marked ? "Remove bookmark" : "Add bookmark", "Add to home screen", "Copy address", "Open in your normal browser", "Bookmarks", "History"};
        Icon[] icons = {Icon.STAR, Icon.PLUS, Icon.COPY, Icon.EXPORT, Icon.LIST, Icon.CLOCK};
        Runnable[] runs = {this::toggleBookmark, this::addHome, () -> {
            MinecraftClient.getInstance().keyboard.setClipboard(t.pane.url());
            ui.toast("Address copied");
        }, () -> WebPane.outside(t.pane.url()), () -> view = View.BOOKMARKS, () -> view = View.HISTORY};
        int from = t.pane == null ? 4 : 0;
        float w = 268, h = (names.length - from) * 46 + 12, x = u.w - w - 12;
        float y = PhoneOs.get().sideways() ? Math.min(76, u.h - h - 6) : bottom - h - 8 + 14 * (1 - a);
        R2D.shadow(u.ctx, x, y + 6, w, h, 20, 24, Colors.withAlpha(0, 0.35f * a));
        u.block("menu", x, y, w, h, null);
        u.round(x, y, w, h, 20, Colors.withAlpha(u.dark ? 0x26262B : 0xFFFFFF, a));
        for (int i = from; i < names.length; i++) {
            float ry = y + 6 + (i - from) * 46;
            Runnable r = runs[i];
            boolean down = u.tap("bm" + i, x + 6, ry, w - 12, 46, () -> {
                menu = false;
                r.run();
            });
            if (down || u.over(x + 6, ry, w - 12, 46)) {
                u.round(x + 6, ry + 1, w - 12, 44, 14, Colors.fade(u.fill, a));
            }
            u.icon(icons[i], x + 30, ry + 23, 18, Colors.fade(u.accent, a));
            u.textFit(names[i], x + 54, ry + 23, w - 70, 15.5f, Ui.M, Colors.fade(u.text, a));
        }
    }

    private void addHome() {
        WebPane p = tab().pane;
        String t = p.title();
        name.set(t.length() > 24 ? PhoneWeb.host(p.url()) : t);
        ui.ask("Add to home screen", PhoneWeb.host(p.url()), "Add", name, () -> {
            String id = WebApps.add(name.get(), p.url());
            ui.toast(id == null ? "There are too many sites on the home screen" : "Added to the home screen");
        });
    }

    private void start(Ui u, float top, float bottom) {
        float cw = Math.min(640, u.w - 32), x0 = (u.w - cw) / 2;
        Scroll s = u.beginScroll("start", 0, top, u.w, bottom - top);
        float y = 14;
        u.text("Websites", x0, y + 10, 20, Ui.B, u.text);
        y += 32;
        int cols = cw > 460 ? 6 : 4, i = 0;
        float step = cw / cols, icon = Math.min(58, step * 0.68f);
        List<PhoneApp> sites = new ArrayList<>();
        for (PhoneApp a : PhoneApps.all()) {
            if (a instanceof WebApp && !a.id().startsWith("pack_")) {
                sites.add(a);
            }
        }
        for (PhoneApp a : sites) {
            float cx = x0 + step * (i % cols + 0.5f), iy = y + (i / cols) * (icon + 34);
            boolean down = u.tap("site" + a.id(), cx - step / 2, iy, step, icon + 26, () -> PhoneOs.get().open(a.id()));
            a.drawIcon(u.ctx, cx - icon / 2, iy, icon, down ? 0.6f : 1);
            u.centerFit(a.name(), cx, iy + icon + 13, step - 6, 12, Ui.M, u.text);
            i++;
        }
        y += ((i + cols - 1) / cols) * (icon + 34) + 10;
        JsonArray b = PhoneData.list("bookmarks"), h = PhoneData.list("history");
        if (!b.isEmpty()) {
            y = section(u, "Bookmarks", b, x0, y, cw, 6);
        }
        if (!h.isEmpty()) {
            y = section(u, "Recently visited", h, x0, y, cw, 6);
        }
        if (!PhoneWeb.get().available()) {
            float th = u.paragraph("Web pages cannot be shown yet. " + PhoneWeb.get().reason(), x0 + 14, y + 14, cw - 28, 13.5f, Ui.M, u.text2, false);
            y += th + 28;
        }
        u.endScroll(s, y + 16);
    }

    private float section(Ui u, String title, JsonArray list, float x, float y, float w, int max) {
        u.text(title, x, y + 10, 20, Ui.B, u.text);
        y += 30;
        int n = Math.min(max, list.size());
        u.group(x, y, w, n * 60);
        for (int i = 0; i < n; i++) {
            JsonObject o = list.get(list.size() - 1 - i).getAsJsonObject();
            String url = PhoneData.text(o, "url", "");
            y = u.row(title + i, null, 0, PhoneData.text(o, "title", url), PhoneWeb.host(url), "", false, x, y, w, i == n - 1, () -> navigate(url));
        }
        return y + 18;
    }

    private void list(Ui u, String title, String key) {
        float y = u.bar(title, "Browser", () -> view = View.PAGE) + 8;
        JsonArray l = PhoneData.list(key);
        if (l.isEmpty()) {
            u.empty(key.equals("history") ? Icon.CLOCK : Icon.STAR, "Nothing here yet", key.equals("history") ? "Pages you visit are listed here. The list stays on this computer."
                    : "Open a page and choose Add bookmark in the menu.", u.h / 2);
            return;
        }
        u.textButton("lclear", key.equals("history") ? "Clear" : "Clear all", u.w - 16, u.top + 20, true, Ui.RED,
                () -> u.confirm("Clear " + title.toLowerCase(Locale.ROOT) + "?", "This cannot be undone.", "Clear", true, () -> PhoneData.put(key, new JsonArray())));
        float cw = Math.min(640, u.w - 32), x = (u.w - cw) / 2;
        Scroll s = u.beginScroll(key, 0, y, u.w, u.h - y);
        u.group(x, 0, cw, l.size() * 60);
        float yy = 0;
        for (int i = l.size() - 1; i >= 0; i--) {
            JsonObject o = l.get(i).getAsJsonObject();
            String url = PhoneData.text(o, "url", "");
            int at = i;
            if (yy - s.offset() > -60 && yy - s.offset() < u.h) {
                u.row(key + i, null, 0, PhoneData.text(o, "title", url), PhoneWeb.host(url), "", false, x, yy, cw - 44, i == 0, () -> navigate(url));
                u.iconButton("del" + i, Icon.CLOSE, x + cw - 24, yy + 30, 13, u.text3, () -> {
                    if (at < l.size()) {
                        l.remove(at);
                        PhoneData.changed();
                    }
                });
            }
            yy += 60;
        }
        u.endScroll(s, yy + u.bottom + 10);
    }

    private void tabsView(Ui u) {
        float y = u.title(tabs.size() == 1 ? "1 tab" : tabs.size() + " tabs");
        u.textButton("tdone", "Done", u.w - 18, u.top + 28, true, u.accent, () -> view = View.PAGE);
        int cols = u.w > 600 ? 4 : 2;
        float gap = 14, cw = (u.w - 32 - gap * (cols - 1)) / cols, ch = cw * 1.25f;
        Scroll s = u.beginScroll("tabs", 0, y, u.w, u.h - y - 66);
        for (int i = 0; i < tabs.size(); i++) {
            Tab t = tabs.get(i);
            float x = 16 + (i % cols) * (cw + gap), ty = 6 + (i / cols) * (ch + 34);
            int k = i;
            u.tap("tab" + i, x, ty, cw, ch, () -> select(k));
            u.round(x, ty, cw, ch, 16, u.card);
            if (t.pane != null && t.pane.live() && t.pane.view().texture() != null) {
                float vw = t.pane.view().width(), vh = t.pane.view().height();
                RoundTex.region(u.ctx, t.pane.view().texture(), false, x, ty, cw, ch, 16, 0, 0, 1, Math.min(1, ch / cw * vw / vh), 1, 0xFFFFFF);
            } else {
                u.icon(t.pane == null ? Icon.GRID : Icon.GLOBE, x + cw / 2, ty + ch / 2, 34, u.text3);
            }
            R2D.outline(u.ctx, x, ty, cw, ch, 16, i == current ? 3 : 1, i == current ? u.accent : u.sep);
            u.disc("tclose" + i, Icon.CLOSE, x + cw - 18, ty + 18, 12, 0xCC2A2A2E, 0xFFFFFFFF, () -> closeTab(k));
            u.centerFit(t.pane == null ? "Start page" : t.pane.title(), x + cw / 2, ty + ch + 14, cw - 10, 13, Ui.M, u.text);
        }
        u.endScroll(s, ((tabs.size() + cols - 1) / cols) * (ch + 34) + 10);
        u.primary("tnew", "New tab", (u.w - 200) / 2, u.h - 60 - u.bottom / 2, 200, () -> {
            openTab(null);
            view = View.PAGE;
        });
    }

    // ------------------------------------------------------------------ input

    private boolean page(float x, float y) {
        Tab t = tab();
        return view == View.PAGE && !menu && !ui.asking() && t.pane != null && t.pane.live() && t.pane.has(x, y);
    }

    @Override
    public boolean mouseDown(float x, float y, int button) {
        inPage = page(x, y);
        if (inPage) {
            ui.focus(null);
            tab().pane.down(x, y, button);
            return true;
        }
        return super.mouseDown(x, y, button);
    }

    @Override
    public boolean mouseUp(float x, float y, int button) {
        if (inPage) {
            inPage = false;
            if (tab().pane != null) {
                tab().pane.up(x, y, button);
            }
            return true;
        }
        return super.mouseUp(x, y, button);
    }

    @Override
    public boolean mouseDrag(float x, float y, float dx, float dy) {
        if (inPage) {
            if (tab().pane != null) {
                tab().pane.drag(x, y);
            }
            return true;
        }
        return super.mouseDrag(x, y, dx, dy);
    }

    @Override
    public boolean scroll(float x, float y, float dx, float dy) {
        if (page(x, y)) {
            tab().pane.scroll(x, y, dx, dy);
            return true;
        }
        return super.scroll(x, y, dx, dy);
    }

    @Override
    public boolean key(KeyInput in) {
        if ((in.modifiers() & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0) {
            switch (in.key()) {
                case GLFW.GLFW_KEY_T -> {
                    openTab(null);
                    ui.focus(address);
                    return true;
                }
                case GLFW.GLFW_KEY_W -> {
                    closeTab(current);
                    return true;
                }
                case GLFW.GLFW_KEY_L -> {
                    address.selectAll();
                    ui.focus(address);
                    return true;
                }
                default -> {
                }
            }
        }
        if (super.key(in)) {
            return true;
        }
        return view == View.PAGE && tab().pane != null && tab().pane.key(in);
    }

    @Override
    public boolean character(CharInput in) {
        if (super.character(in)) {
            return true;
        }
        if (view == View.PAGE && in.isValidChar()) {
            if (tab().pane == null) {
                ui.focus(address);
                address.insert(in.asString());
            } else {
                tab().pane.type(in.asString());
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean typing() {
        return super.typing() || view == View.PAGE;
    }

    @Override
    public boolean page(int dir) {
        if (view == View.PAGE && tab().pane != null && tab().pane.live()) {
            tab().pane.next(dir);
            return true;
        }
        return false;
    }

    @Override
    public boolean back() {
        if (super.back()) {
            return true;
        }
        if (menu) {
            menu = false;
            return true;
        }
        if (view != View.PAGE) {
            view = View.PAGE;
            return true;
        }
        if (tab().pane != null && tab().pane.live()) {
            tab().pane.back();
            return true;
        }
        return false;
    }

    @Override
    public void onPause() {
        menu = false;
        if (loaded && tab().pane != null) {
            tab().pane.show(false);
        }
    }

    @Override
    public void onClose() {
        for (Tab t : tabs) {
            if (t.pane != null) {
                t.pane.close();
            }
        }
    }
}
