package dev.aqua.client.phone.os;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.phone.PhoneApp;
import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.phone.PhoneModule;
import dev.aqua.client.phone.apps.WeatherApp;
import dev.aqua.client.phone.store.Store;
import dev.aqua.client.phone.ui.Field;
import dev.aqua.client.phone.ui.RoundTex;
import dev.aqua.client.phone.ui.Scroll;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.phone.web.WebApps;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Home screen: widgets, pages of apps, the dock, moving icons around and search. */
final class HomeView {
    private static final List<String> DOCK = List.of("phone", "messages", "browser", "music", "camera", "store");
    private static final List<String> FIRST = List.of("facetime", "friends", "youtube", "shorts", "tiktok", "instagram", "google", "photos", "camera", "store", "settings", "weather",
            "clock", "calendar", "notes", "calculator", "maps", "compass", "g2048", "gsnake", "gblocks", "ghopper", "gmines", "discord", "twitch");

    private final PhoneOs os;
    private final Spring page = new Spring(Motion.STANDARD);
    private int target;
    private float drag;
    private boolean dragging;
    private boolean editing;
    @Nullable private String lifted;
    private float liftX, liftY;
    private long edgeAt;
    private final Map<String, float[]> rects = new HashMap<>();
    private final Map<String, float[]> spots = new HashMap<>();
    private final Field query = new Field(120);
    private int pages = 1;
    private float wheelSum;
    private long wheelAt;

    HomeView(PhoneOs os) {
        this.os = os;
        query.onSubmit = this::searchEnter;
    }

    // ------------------------------------------------------------------ order

    private List<String> order() {
        List<String> out = new ArrayList<>();
        for (JsonElement e : PhoneData.list("home")) {
            String id = e.getAsString();
            if (PhoneApps.byId(id) != null && !out.contains(id)) {
                out.add(id);
            }
        }
        if (out.isEmpty()) {
            for (String id : FIRST) {
                if (PhoneApps.byId(id) != null) {
                    out.add(id);
                }
            }
        }
        for (PhoneApp a : PhoneApps.all()) {
            if (!out.contains(a.id())) {
                out.add(a.id());
            }
        }
        out.removeAll(dock());
        return out;
    }

    private int dockSize() {
        return os.inner() ? 6 : os.sideways() ? 4 : 4;
    }

    private List<String> dock() {
        List<String> out = new ArrayList<>();
        for (JsonElement e : PhoneData.list("dock")) {
            if (PhoneApps.byId(e.getAsString()) != null && out.size() < 6) {
                out.add(e.getAsString());
            }
        }
        for (String id : DOCK) {
            if (out.size() < dockSize() && !out.contains(id) && PhoneApps.byId(id) != null) {
                out.add(id);
            }
        }
        return out.size() > dockSize() ? out.subList(0, dockSize()) : out;
    }

    private static void store(String key, List<String> ids) {
        JsonArray a = new JsonArray();
        ids.forEach(a::add);
        PhoneData.put(key, a);
    }

    /** Puts an app at the end of the home screen (new downloads). */
    void forget(String id) {
        List<String> o = order();
        o.remove(id);
        store("home", o);
    }

    // ------------------------------------------------------------------ layout

    private record Grid(int cols, int rows, float left, float top, float cw, float ch, float icon, int widgetCells) {}

    private Grid grid(float w, float h) {
        int cols = w > 600 ? 6 : 4;
        float icon = Math.min(62, (w - 40) / cols * 0.72f);
        float left = 14, cw = (w - 28) / cols, top = os.insetTop() + 8;
        float dockTop = h - icon - 58;
        float ch = icon + 31;
        int rows = Math.max(2, (int) ((dockTop - 24 - top) / ch));
        ch = Math.min(ch * 1.14f, (dockTop - 24 - top) / rows);
        return new Grid(cols, rows, left, top, cw, ch, icon, rows >= 4 ? 2 * cols : cols * 2);
    }

    float[] iconRect(String id) {
        float[] r = rects.get(id);
        if (r != null) {
            float shift = r[4] >= 0 ? (r[4] - page.peek()) * os.width() : 0;
            float x = r[0] + shift;
            if (x > -r[2] && x < os.width()) {
                return new float[]{x, r[1], r[2], r[3]};
            }
        }
        return new float[]{os.width() / 2 - 30, os.height() / 2 - 30, 60, 60};
    }

    void draw(Ui ui, float shown, float lock) {
        float w = ui.w, h = ui.h;
        Grid g = grid(w, h);
        List<String> order = order(), dock = dock();
        rects.clear();
        spots.clear();
        int perPage = g.cols * g.rows, first = Math.max(g.cols, perPage - g.widgetCells);
        pages = 1 + Math.max(0, (order.size() - first + perPage - 1) / perPage);
        target = Math.max(0, Math.min(pages - 1, target));
        if (!dragging) {
            page.target(target);
        }
        float p = page.get();
        float a = shown * (1 - lock);
        float spread = 1 - shown;
        ui.draggable("home", 0, 0, w, h, (x, y, ph) -> swipe(x, y, ph, w));
        for (int i = 0; i < pages; i++) {
            float px = (i - p) * w;
            if (Math.abs(px) > w * 1.02f) {
                place(order, g, i, first, perPage);
                continue;
            }
            ui.shift(px, 0);
            if (i == 0) {
                widgets(ui, g, a, px, spread);
            }
            int from = i == 0 ? 0 : first + (i - 1) * perPage, count = i == 0 ? first : perPage;
            for (int k = 0; k < count && from + k < order.size(); k++) {
                int cell = i == 0 ? k + g.widgetCells : k;
                cell(ui, g, order.get(from + k), i, cell % g.cols, cell / g.cols, a, spread, k);
            }
            ui.shift(-px, 0);
        }
        if (pages > 1) {
            float dy = h - g.icon - 78;
            for (int i = 0; i < pages; i++) {
                float on = Math.max(0, 1 - Math.abs(p - i));
                R2D.circle(ui.ctx, w / 2 + (i - (pages - 1) / 2f) * 15, dy, 3.2f, Colors.withAlpha(0xFFFFFF, (0.35f + 0.6f * on) * a));
            }
        }
        dock(ui, g, dock, a, spread);
        if (editing) {
            float bw = 64;
            ui.button("doneedit", "Done", null, w - bw - 14, os.insetTop() - 34, bw, 30, 0xE6FFFFFF, 0xFF111114, () -> editing = false);
        }
        if (lifted != null) {
            PhoneApp app = PhoneApps.byId(lifted);
            if (app != null) {
                float s = g.icon * 1.12f;
                R2D.shadow(ui.ctx, liftX - s / 2, liftY - s / 2 + 5, s, s, s * 0.23f, 18, 0x70000000);
                app.drawIcon(ui.ctx, liftX - s / 2, liftY - s / 2, s, 1);
            }
        }
    }

    private void place(List<String> order, Grid g, int i, int first, int perPage) {
        int from = i == 0 ? 0 : first + (i - 1) * perPage, count = i == 0 ? first : perPage;
        for (int k = 0; k < count && from + k < order.size(); k++) {
            int cell = i == 0 ? k + g.widgetCells : k;
            float x = g.left + (cell % g.cols) * g.cw + (g.cw - g.icon) / 2, y = g.top + (cell / g.cols) * g.ch + 4;
            rects.put(order.get(from + k), new float[]{x, y, g.icon, g.icon, i});
        }
    }

    private void cell(Ui ui, Grid g, String id, int pageNo, int col, int row, float a, float spread, int index) {
        PhoneApp app = PhoneApps.byId(id);
        if (app == null) {
            return;
        }
        float x = g.left + col * g.cw + (g.cw - g.icon) / 2, y = g.top + row * g.ch + 4;
        rects.put(id, new float[]{x, y, g.icon, g.icon, pageNo});
        spots.put(id, new float[]{x + g.icon / 2, y + g.icon / 2, pageNo});
        // Icons fly in from the edges.
        x += (x + g.icon / 2 - ui.w / 2) * 0.35f * spread;
        y += (y + g.icon / 2 - ui.h / 2) * 0.35f * spread;
        icon(ui, g, app, id, x, y, a, true, index);
    }

    private void icon(Ui ui, Grid g, PhoneApp app, String id, float x, float y, float a, boolean label, int index) {
        float s = g.icon;
        if (id.equals(lifted)) {
            return;
        }
        if (editing) {
            float t = (System.currentTimeMillis() % 100000) / 1000f;
            x += (float) Math.sin(t * 17 + index * 1.7f) * 0.9f;
            y += (float) Math.cos(t * 15 + index * 2.3f) * 0.9f;
        }
        boolean held;
        if (editing) {
            held = ui.draggable("icon" + id, x - 4, y - 4, s + 8, s + 24, (px, py, ph) -> lift(ui, id, ph));
        } else {
            held = ui.hold("icon" + id, x - 4, y - 4, s + 8, s + 24, () -> os.open(id), () -> editing = true);
        }
        float hv = ui.anim("ih" + id, ui.over(x, y, s, s));
        app.drawIcon(ui.ctx, x, y, s, a);
        float dim = ui.anim("id" + id, held && !editing);
        if (dim > 0.02f) {
            R2D.round(ui.ctx, x, y, s, s, s * 0.23f, Colors.withAlpha(0, 0.32f * dim * a));
        } else if (hv > 0.02f) {
            R2D.round(ui.ctx, x, y, s, s, s * 0.23f, Colors.withAlpha(0xFFFFFF, 0.10f * hv * a));
        }
        if (label) {
            float ly = y + s + 11;
            // Bright wallpapers need more than a thin shadow behind white letters.
            float tw = Math.min(g.cw - 6, Ui.width(app.name(), 11.5f, Ui.M));
            R2D.shadow(ui.ctx, x + (s - tw) / 2, ly - 4, tw, 8, 4, 9, Colors.withAlpha(0x001020, 0.42f * a));
            ui.centerFit(app.name(), x + s / 2 + 0.4f, ly + 0.8f, g.cw - 6, 11.5f, Ui.M, Colors.withAlpha(0, 0.35f * a));
            ui.centerFit(app.name(), x + s / 2, ly, g.cw - 6, 11.5f, Ui.M, Colors.withAlpha(0xFFFFFF, a));
        }
        int badge = app.badge();
        if (badge > 0 && !editing) {
            String n = badge > 99 ? "99+" : String.valueOf(badge);
            float bw = Math.max(20, Ui.width(n, 12, Ui.S) + 11);
            R2D.round(ui.ctx, x + s - bw + 7, y - 7, bw, 20, 10, Colors.withAlpha(0xFF3B30, a));
            ui.center(n, x + s - bw / 2 + 7, y + 3, 12, Ui.S, Colors.withAlpha(0xFFFFFF, a));
        }
        if (editing && removable(id)) {
            float bx = x - 2, by = y - 2;
            R2D.circle(ui.ctx, bx, by, 10.5f, 0xF0E6E6EA);
            R2D.round(ui.ctx, bx - 5, by - 1, 10, 2, 1, 0xFF1A1A1D);
            ui.tap("rm" + id, bx - 14, by - 14, 28, 28, () -> ui.confirm("Remove " + app.name() + "?", Store.installed(id) ? Store.removeText(id) : "You can add it again in the Browser.", "Remove", true, () -> {
                rects.remove(id);
                remove(id);
            }));
        }
    }

    private static boolean removable(String id) {
        return WebApps.removable(id) || Store.installed(id);
    }

    private void remove(String id) {
        os.close(id);
        if (Store.installed(id)) {
            Store.remove(id);
        } else {
            WebApps.remove(id);
        }
        forget(id);
    }

    private void lift(Ui ui, String id, int phase) {
        liftX = ui.mx;
        liftY = ui.my;
        if (phase == Ui.Drag.MOVE) {
            lifted = id;
            long now = System.currentTimeMillis();
            boolean edge = liftX < 14 || liftX > ui.w - 14;
            if (!edge) {
                edgeAt = now;
            } else if (now - edgeAt > 550) {
                edgeAt = now;
                target = Math.max(0, Math.min(pages - 1, target + (liftX < 14 ? -1 : 1)));
            }
        } else if (phase == Ui.Drag.UP && lifted != null) {
            drop(ui, id);
            lifted = null;
        }
    }

    private void drop(Ui ui, String id) {
        Grid g = grid(ui.w, ui.h);
        List<String> order = order(), dock = new ArrayList<>(dock());
        boolean toDock = liftY > ui.h - g.icon - 60;
        if (toDock) {
            order.remove(id);
            dock.remove(id);
            int at = Math.max(0, Math.min(dock.size(), (int) (liftX / (ui.w / Math.max(1, dock.size() + 1)))));
            if (dock.size() >= dockSize()) {
                order.add(0, dock.remove(Math.min(at, dock.size() - 1)));
            }
            dock.add(Math.min(at, dock.size()), id);
        } else {
            String best = null;
            float bd = 1e9f;
            boolean after = false;
            for (var e : spots.entrySet()) {
                if (e.getValue()[2] != target || e.getKey().equals(id)) {
                    continue;
                }
                float dx = liftX - e.getValue()[0], dy = (liftY - e.getValue()[1]) * 1.4f, d = dx * dx + dy * dy;
                if (d < bd) {
                    bd = d;
                    best = e.getKey();
                    after = dx > 0;
                }
            }
            order.remove(id);
            dock.remove(id);
            int at = best == null || !order.contains(best) ? order.size() : order.indexOf(best) + (after ? 1 : 0);
            order.add(at, id);
        }
        store("home", order);
        store("dock", dock);
    }

    private void dock(Ui ui, Grid g, List<String> dock, float a, float spread) {
        float dw = Math.min(ui.w - 20, dock.size() * (g.icon + 26) + 22), dh = g.icon + 28, x = (ui.w - dw) / 2, y = ui.h - dh - 20 + spread * 60;
        if (a > 0.01f) {
            os.glass(ui.ctx, x, y, dw, dh, 30, a);
        }
        float step = (dw - 22) / Math.max(1, dock.size());
        for (int i = 0; i < dock.size(); i++) {
            PhoneApp app = PhoneApps.byId(dock.get(i));
            if (app != null) {
                float ix = x + 11 + step * (i + 0.5f) - g.icon / 2, iy = y + 14;
                rects.put(app.id(), new float[]{ix, ui.h - dh - 6, g.icon, g.icon, -1});
                icon(ui, g, app, app.id(), ix, iy, a, false, i + 40);
            }
        }
    }

    // ------------------------------------------------------------------ widgets

    private void widgets(Ui ui, Grid g, float a, float px, float spread) {
        float x0 = g.left + (g.cw - g.icon) / 2, fw = g.cols * g.cw - (g.cw - g.icon), gap = 18;
        float hh = 2 * g.ch - 27, y = g.top + 4 - spread * 40;
        int n = g.cols > 4 ? 3 : 2;
        float cw = (fw - gap * (n - 1)) / n;
        weather(ui, x0, y, cw, hh, a, px);
        if (n == 3) {
            music(ui, x0 + cw + gap, y, cw, hh, a, px);
        }
        MusicPlayer m = MusicPlayer.get();
        if (n == 2 && m.current() != null) {
            music(ui, x0 + cw + gap, y, cw, hh, a, px);
        } else {
            calendar(ui, x0 + (n - 1) * (cw + gap), y, cw, hh, a, px);
        }
        String[] names = {"Weather", n == 3 || m.current() != null ? "Music" : "Calendar", "Calendar"};
        for (int i = 0; i < n; i++) {
            float tw = Ui.width(names[i], 11.5f, Ui.M);
            R2D.shadow(ui.ctx, x0 + i * (cw + gap) + (cw - tw) / 2, y + hh + 7, tw, 8, 4, 9, Colors.withAlpha(0x001020, 0.42f * a));
            ui.center(names[i], x0 + i * (cw + gap) + cw / 2, y + hh + 11, 11.5f, Ui.M, Colors.withAlpha(0xFFFFFF, a));
        }
    }

    private void weather(Ui ui, float x, float y, float w, float h, float a, float px) {
        WeatherApp.Now n = WeatherApp.now();
        R2D.roundGradientV(ui.ctx, x, y, w, h, 24, Colors.withAlpha(n.top(), a), Colors.withAlpha(n.bottom(), a));
        R2D.outlineGradientV(ui.ctx, x, y, w, h, 24, 1, R2D.ALL, Colors.withAlpha(0xFFFFFF, 0.35f * a), Colors.withAlpha(0xFFFFFF, 0.05f * a));
        int white = Colors.withAlpha(0xFFFFFF, a);
        ui.textFit(n.place(), x + 15, y + 22, w - 30, 15, Ui.S, white);
        ui.text(n.degrees() + "°", x + 14, y + 54, 38, Ui.R, white);
        WeatherApp.symbol(ui, n.kind(), x + w - 30, y + 52, 32, a);
        ui.textFit(n.text(), x + 15, y + h - 36, w - 30, 13, Ui.M, white);
        ui.textFit("High " + n.high() + "°  Low " + n.low() + "°", x + 15, y + h - 18, w - 30, 12, Ui.M, Colors.withAlpha(0xFFFFFF, 0.85f * a));
        if (!editing) {
            ui.tap("wweather", x, y, w, h, () -> os.open("weather"));
        }
    }

    private void calendar(Ui ui, float x, float y, float w, float h, float a, float px) {
        LocalDate d = LocalDate.now();
        boolean dark = os.dark();
        R2D.round(ui.ctx, x, y, w, h, 24, Colors.withAlpha(dark ? 0x1C1C1F : 0xFFFFFF, a));
        ui.textFit(d.getDayOfWeek().getDisplayName(TextStyle.FULL, Locale.UK).toUpperCase(Locale.ROOT), x + 16, y + 22, w - 32, 12, Ui.S, Colors.withAlpha(0xFF453A, a));
        ui.text(String.valueOf(d.getDayOfMonth()), x + 15, y + 52, 36, Ui.R, Colors.withAlpha(dark ? 0xFFFFFF : 0x0B0B0D, a));
        long day = MinecraftClient.getInstance().world == null ? 0 : MinecraftClient.getInstance().world.getTimeOfDay() / 24000 + 1;
        ui.textFit(d.getMonth().getDisplayName(TextStyle.FULL, Locale.UK), x + 16, y + h - 36, w - 32, 13, Ui.M, Colors.withAlpha(dark ? 0xFFFFFF : 0x0B0B0D, a));
        ui.textFit("Minecraft day " + day, x + 16, y + h - 18, w - 32, 12, Ui.M, Colors.withAlpha(0x8E8E93, a));
        if (!editing) {
            ui.tap("wcalendar", x, y, w, h, () -> os.open("calendar"));
        }
    }

    private void music(Ui ui, float x, float y, float w, float h, float a, float px) {
        MusicPlayer m = MusicPlayer.get();
        os.glass(ui.ctx, x, y, w, h, 24, x + px, y, a, 0x101014, 0.45f);
        int white = Colors.withAlpha(0xFFFFFF, a);
        float cs = Math.min(54, h * 0.38f);
        if (m.current() != null && m.cover() != null) {
            RoundTex.draw(ui.ctx, m.cover(), x + 14, y + 14, cs, cs, 10, a);
        } else {
            R2D.roundGradientV(ui.ctx, x + 14, y + 14, cs, cs, 10, Colors.withAlpha(0xFF5C8A, a), Colors.withAlpha(0xE0285A, a));
            ui.icon(Icon.NOTE, x + 14 + cs / 2, y + 14 + cs / 2, cs * 0.5f, white);
        }
        String title = m.current() == null ? "Nothing playing" : m.current().title(), artist = m.current() == null ? "Open Music" : m.current().artist();
        ui.textFit(title, x + 14, y + h - 36, w - 60, 13.5f, Ui.S, white);
        ui.textFit(artist, x + 14, y + h - 18, w - 60, 12, Ui.M, Colors.withAlpha(0xFFFFFF, 0.7f * a));
        if (!editing) {
            ui.tap("wmusic", x, y, w, h, () -> os.open("music"));
            if (m.current() != null) {
                ui.disc("wplay", m.isPlaying() ? Icon.PAUSE : Icon.PLAY, x + w - 28, y + h - 28, 17, Colors.withAlpha(0xFFFFFF, 0.22f * a), white, m::togglePause);
            }
        }
    }

    // ------------------------------------------------------------------ paging

    private float startX, startY;
    private boolean vertical;
    private long swipeAt;

    private void swipe(float x, float y, int phase, float w) {
        switch (phase) {
            case Ui.Drag.DOWN -> {
                startX = x;
                startY = y;
                drag = 0;
                vertical = false;
                swipeAt = System.currentTimeMillis();
            }
            case Ui.Drag.MOVE -> {
                float dx = x - startX, dy = y - startY;
                if (!dragging && !vertical && Math.abs(dy) > 14 && Math.abs(dy) > Math.abs(dx)) {
                    vertical = true;
                }
                if (vertical) {
                    if (dy > 60 && !editing) {
                        openSearch();
                    }
                    return;
                }
                if (Math.abs(dx) > 8) {
                    dragging = true;
                    float over = target - dx / w;
                    page.snap(over < 0 ? over * 0.35f : over > pages - 1 ? pages - 1 + (over - pages + 1) * 0.35f : over);
                }
            }
            default -> {
                if (dragging) {
                    float dx = x - startX;
                    boolean flick = System.currentTimeMillis() - swipeAt < 260 && Math.abs(dx) > 30;
                    if (flick || Math.abs(dx) > w * 0.4f) {
                        target = Math.max(0, Math.min(pages - 1, target + (dx < 0 ? 1 : -1)));
                    }
                } else if (!vertical && Math.abs(x - startX) < 7) {
                    if (editing) {
                        editing = false;
                    } else if (System.currentTimeMillis() - swipeAt > 480) {
                        editing = true;
                    }
                }
                dragging = false;
            }
        }
    }

    void page(int dir) {
        target = Math.max(0, Math.min(pages - 1, target + dir));
    }

    void firstPage() {
        target = 0;
    }

    void wheel(float d) {
        long now = System.currentTimeMillis();
        if (now - wheelAt > 250) {
            wheelSum = 0;
        }
        wheelAt = now;
        wheelSum += d;
        if (Math.abs(wheelSum) >= 40) {
            page(wheelSum > 0 ? 1 : -1);
            wheelSum = 0;
        }
    }

    boolean stopEditing() {
        boolean was = editing;
        editing = false;
        lifted = null;
        return was;
    }

    // ------------------------------------------------------------------ search

    void openSearch() {
        query.set("");
        os.showPanel(PhoneOs.Panel.SEARCH);
        os.ui.focus(query);
    }

    boolean typed(String s) {
        if (editing || s.isBlank()) {
            return false;
        }
        openSearch();
        query.insert(s);
        return true;
    }

    boolean key(KeyInput in) {
        switch (in.key()) {
            case GLFW.GLFW_KEY_LEFT -> page(-1);
            case GLFW.GLFW_KEY_RIGHT -> page(1);
            default -> {
                return false;
            }
        }
        return true;
    }

    boolean searchKey(KeyInput in) {
        if (in.key() == GLFW.GLFW_KEY_ESCAPE) {
            os.showPanel(PhoneOs.Panel.NONE);
            return true;
        }
        return false;
    }

    private List<PhoneApp> results() {
        String q = query.get().trim().toLowerCase(Locale.ROOT);
        List<PhoneApp> starts = new ArrayList<>(), has = new ArrayList<>();
        for (PhoneApp a : PhoneApps.all()) {
            String n = a.name().toLowerCase(Locale.ROOT);
            if (n.startsWith(q)) {
                starts.add(a);
            } else if (n.contains(q)) {
                has.add(a);
            }
        }
        starts.addAll(has);
        return starts;
    }

    private void searchEnter() {
        List<PhoneApp> r = results();
        if (query.isEmpty()) {
            return;
        }
        os.ui.focus(null);
        if (!r.isEmpty()) {
            os.open(r.get(0).id());
        } else {
            WebApps.browse(query.get());
        }
    }

    void drawSearch(Ui ui, float p) {
        float w = ui.w, h = ui.h;
        ui.block("search", 0, 0, w, h, () -> {
            os.showPanel(PhoneOs.Panel.NONE);
            ui.focus(null);
        });
        os.glass(ui.ctx, 0, 0, w, h, 0, 0, 0, p, 0x08080C, 0.55f);
        boolean dark = ui.dark;
        ui.palette(true);
        float top = os.insetTop() + 6 - 20 * (1 - p), fw = Math.min(520, w - 32), x = (w - fw) / 2;
        if (p > 0.3f) {
            ui.field("search", query, x, top, fw, 44, "Apps and web", Icon.SEARCH);
            List<PhoneApp> r = results();
            float y = top + 62;
            Scroll s = ui.beginScroll("searchlist", x, y, fw, h - y - 20);
            float yy = 0;
            int n = Math.min(r.size(), query.isEmpty() ? 8 : 12);
            for (int i = 0; i < n; i++) {
                PhoneApp a = r.get(i);
                boolean down = ui.tap("s" + a.id(), 0, yy, fw, 56, () -> {
                    ui.focus(null);
                    os.open(a.id());
                });
                if (down || ui.over(0, yy, fw, 56) || i == 0 && !query.isEmpty()) {
                    ui.round(0, yy + 2, fw, 52, 14, 0x24FFFFFF);
                }
                a.drawIcon(ui.ctx, 10, yy + 8, 40, p);
                ui.textFit(a.name(), 64, yy + 28, fw - 90, 17, Ui.M, 0xFFFFFFFF);
                yy += 56;
            }
            if (!query.isEmpty()) {
                String q = query.get();
                boolean down = ui.tap("sweb", 0, yy, fw, 56, () -> {
                    ui.focus(null);
                    WebApps.browse(q);
                });
                if (down || ui.over(0, yy, fw, 56)) {
                    ui.round(0, yy + 2, fw, 52, 14, 0x24FFFFFF);
                }
                R2D.round(ui.ctx, 10, yy + 8, 40, 40, 9.2f, 0xFF3A3A40);
                ui.icon(Icon.SEARCH, 30, yy + 28, 20, 0xFFFFFFFF);
                ui.textFit("Search the web for “" + q + "”", 64, yy + 28, fw - 90, 17, Ui.M, 0xFFFFFFFF);
                yy += 56;
            }
            ui.endScroll(s, yy);
        }
        ui.palette(dark);
    }
}
