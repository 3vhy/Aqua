package dev.aqua.client.phone.store;

import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.phone.ui.Scroll;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.phone.ui.UiApp;
import dev.aqua.client.phone.web.PhoneWeb;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Where new apps for the phone come from. */
public final class StoreApp extends UiApp {
    private static final String[] TABS = {"Apps", "Games", "Installed"};
    private int tab;
    @Nullable private String detail;

    public StoreApp() {
        super("store", "App Store", Icon.BOX, 0xFF3FB4FF, 0xFF1668F0);
    }

    @Override
    public void drawIcon(DrawContext c, float x, float y, float s, float a) {
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.withAlpha(0x3FB4FF, a), Colors.withAlpha(0x1668F0, a));
        int w = Colors.withAlpha(0xFFFFFF, a);
        // A shopping bag.
        R2D.ring(c, x + s * 0.5f, y + s * 0.36f, s * 0.13f, s * 0.05f, w);
        R2D.round(c, x + s * 0.24f, y + s * 0.36f, s * 0.52f, s * 0.42f, s * 0.09f, w);
        for (int i = 0; i < 4; i++) {
            R2D.round(c, x + s * (i % 2 == 0 ? 0.375f : 0.515f), y + s * (i < 2 ? 0.45f : 0.59f), s * 0.11f, s * 0.11f, s * 0.03f,
                    Colors.withAlpha(new int[]{0xFF7A5C, 0xFFC93C, 0x4FC878, 0x3FA0FF}[i], a));
        }
    }

    @Override
    public void onOpen() {
        Store.scan();
        Store.refresh(false);
    }

    @Override
    public int badge() {
        int n = 0;
        for (Store.Entry e : Store.list()) {
            n += Store.outdated(e) ? 1 : 0;
        }
        return n;
    }

    @Override
    protected void draw(Ui u) {
        float cw = Math.min(640, u.w - 32), x = (u.w - cw) / 2;
        Store.Entry e = detail == null ? null : Store.entry(detail);
        if (e != null) {
            detail(u, e, x, cw);
            return;
        }
        float y = u.title("App Store");
        if (Store.loading()) {
            dev.aqua.client.phone.web.WebPane.spinner(u, u.w - 32, u.top + 28, 10, u.text2);
        } else {
            u.iconButton("srefresh", Icon.RESET, u.w - 32, u.top + 28, 19, u.accent, () -> {
                Store.scan();
                Store.refresh(true);
            });
        }
        u.segmented("stab", TABS, tab, x, y, cw, i -> tab = i);
        float top = y + 48;
        Scroll s = u.beginScroll("store" + tab, 0, top, u.w, u.h - top);
        float yy = tab == 2 ? installed(u, x, cw) : shelf(u, x, cw, tab == 1 ? "Games" : "Apps");
        u.endScroll(s, yy + u.bottom + 10);
    }

    private float shelf(Ui u, float x, float cw, String category) {
        List<Store.Entry> l = new ArrayList<>();
        for (Store.Entry e : Store.list()) {
            if (e.category().equals(category) || tab == 0 && !e.category().equals("Games")) {
                l.add(e);
            }
        }
        float y = 6;
        if (l.isEmpty()) {
            u.empty(Icon.BOX, "Nothing here yet", "", 150);
            return 260;
        }
        Store.Entry f = l.get(l.size() - 1);
        boolean down = u.tap("feature", x, y, cw, 158, () -> detail = f.id());
        R2D.shadow(u.ctx, x, y + 6, cw, 158, 22, 20, Colors.withAlpha(f.bottom(), 0.35f));
        R2D.roundGradientH(u.ctx, x, y, cw, 158, 22, down ? Colors.darken(f.top(), 0.1f) : f.top(), f.bottom());
        PackIcon.draw(u.ctx, f.id(), f.top(), f.bottom(), x + 18, y + 32, 94, 1);
        R2D.outline(u.ctx, x + 18, y + 32, 94, 94, 94 * 0.23f, 1, 0x40FFFFFF);
        u.text("Try this", x + 130, y + 32, 13, Ui.S, 0xCCFFFFFF);
        u.textFit(f.name(), x + 130, y + 56, cw - 146, 24, Ui.B, 0xFFFFFFFF);
        List<String> words = u.wrap(f.description(), cw - 148, 13.5f, Ui.M);
        for (int i = 0; i < Math.min(4, words.size()); i++) {
            String t = words.get(i);
            u.text(i == 3 && words.size() > 4 ? u.fit(t + " …", cw - 148, 13.5f, Ui.M) : t, x + 130, y + 80 + i * 17, 13.5f, Ui.M, 0xE6FFFFFF);
        }
        y += 178;
        for (int i = 0; i < l.size(); i++) {
            y = line(u, l.get(i), x, y, cw, i == l.size() - 1);
        }
        y += u.paragraph(Store.online() ? "Apps are small web pages that run sealed off inside the phone: no internet, no files, no account."
                : "Showing the apps that came with Aqua. Apps run sealed off inside the phone: no internet, no files, no account.", x + 6, y + 14, cw - 12, 13, Ui.R, u.text2, false) + 26;
        return y;
    }

    private float line(Ui u, Store.Entry e, float x, float y, float cw, boolean last) {
        u.tap("app" + e.id(), x, y, cw, 78, () -> detail = e.id());
        PackIcon.draw(u.ctx, e.id(), e.top(), e.bottom(), x + 2, y + 9, 60, 1);
        u.textFit(e.name(), x + 76, y + 28, cw - 180, 16.5f, Ui.S, u.text);
        Store.Job j = Store.job(e.id());
        boolean bad = j != null && !j.error.isEmpty();
        u.textFit(bad ? j.error : e.description(), x + 76, y + 50, cw - 180, 13.5f, Ui.R, bad ? Ui.RED : u.text2);
        action(u, "get" + e.id(), e, x + cw - 2, y + 39);
        if (!last) {
            u.line(x + 76, y + 78, cw - 76);
        }
        return y + 79;
    }

    /** Get, Update, Open or the progress. */
    private void action(Ui u, String id, Store.Entry e, float rx, float cy) {
        Store.Job j = Store.job(e.id());
        if (j != null && j.error.isEmpty()) {
            float cx = rx - 30;
            R2D.ring(u.ctx, cx, cy, 13, 3, u.fill);
            int n = 26;
            for (int i = 0; i < n * j.progress; i++) {
                double a = Math.PI * 2 * i / n;
                R2D.circle(u.ctx, cx + (float) Math.sin(a) * 11.5f, cy - (float) Math.cos(a) * 11.5f, 1.7f, u.accent);
            }
            return;
        }
        PackApp app = Store.app(e.id());
        if (app == null || Store.outdated(e)) {
            u.pill(id, app == null ? "Get" : "Update", rx, cy, u.fill, u.accent, () -> Store.install(e));
        } else {
            u.pill(id, "Open", rx, cy, u.fill, u.accent, () -> PhoneOs.get().open(app.id()));
        }
    }

    private void detail(Ui u, Store.Entry e, float x, float cw) {
        float top = u.bar("", "App Store", () -> detail = null);
        Scroll s = u.beginScroll("detail", 0, top, u.w, u.h - top);
        float y = 10;
        PackIcon.draw(u.ctx, e.id(), e.top(), e.bottom(), x, y, 104, 1);
        u.textFit(e.name(), x + 122, y + 20, cw - 124, 24, Ui.B, u.text);
        u.textFit(e.author(), x + 122, y + 46, cw - 124, 15, Ui.R, u.text2);
        action(u, "dget", e, x + 122 + 76, y + 86);
        y += 124;
        Store.Job j = Store.job(e.id());
        if (j != null && !j.error.isEmpty()) {
            y += u.paragraph(j.error, x, y, cw, 14.5f, Ui.M, Ui.RED, false) + 14;
        }
        u.line(x, y, cw);
        String[][] facts = {{"Kind", e.category().equals("Games") ? "Game" : "App"}, {"Version", e.version()}, {"Size", Math.max(1, Math.round(e.size() / 1024f)) + " KB"}};
        for (int i = 0; i < 3; i++) {
            float cx = x + cw * (i + 0.5f) / 3;
            u.center(facts[i][0], cx, y + 20, 12, Ui.M, u.text2);
            u.center(facts[i][1], cx, y + 42, 17, Ui.S, u.text);
        }
        y += 64;
        u.line(x, y, cw);
        y += 18;
        y += u.paragraph(e.description(), x, y, cw, 16, Ui.R, u.text, false) + 22;
        u.group(x, y, cw, 48 * 3);
        y = u.row("d1", Icon.LOCK, Ui.GREEN, "No internet", "", "", false, x, y, cw, false, () -> { });
        y = u.row("d2", Icon.FOLDER, Ui.BLUE, "Saves only its own data", "", "", false, x, y, cw, false, () -> { });
        y = u.row("d3", Icon.GLOBE, Ui.ORANGE, "Runs in a web page", "", PhoneWeb.get().available() ? "Ready" : "Needs a browser", false, x, y, cw, true, () -> { }) + 20;
        PackApp app = Store.app(e.id());
        if (app != null) {
            u.button("dremove", "Remove", Icon.TRASH, x, y, cw, 46, u.card, Ui.RED, () -> confirm(u, app));
            y += 60;
        }
        u.endScroll(s, y + u.bottom + 10);
    }

    private static void confirm(Ui u, PackApp app) {
        u.confirm("Remove " + app.name() + "?", Store.removeText(app.id()), "Remove", true, () -> Store.remove(app.id()));
    }

    private float installed(Ui u, float x, float cw) {
        float y = 6;
        List<PackApp> l = Store.apps();
        if (l.isEmpty()) {
            u.empty(Icon.BOX, "No extra apps yet", "Get some from the store, or add your own.", 120);
            y = 210;
        } else {
            u.group(x, y, cw, 62 * l.size());
            for (int i = 0; i < l.size(); i++) {
                PackApp a = l.get(i);
                a.drawIcon(u.ctx, x + 12, y + 10, 42, 1);
                u.tap("in" + a.pack.id, x, y, cw - 60, 62, () -> PhoneOs.get().open(a.id()));
                u.textFit(a.name(), x + 68, y + 22, cw - 130, 16, Ui.M, u.text);
                u.textFit("Version " + a.pack.version + (a.pack.author.isEmpty() ? "" : ", " + a.pack.author), x + 68, y + 42, cw - 130, 13, Ui.R, u.text2);
                u.iconButton("rm" + a.pack.id, Icon.TRASH, x + cw - 28, y + 31, 18, Ui.RED, () -> confirm(u, a));
                y += 62;
                if (i < l.size() - 1) {
                    u.line(x + 68, y - 0.6f, cw - 68);
                }
            }
            y += 20;
        }
        for (Map.Entry<String, String> b : Store.bad().entrySet()) {
            y += u.paragraph(b.getKey() + " was not added. " + b.getValue() + ".", x + 8, y, cw - 16, 13.5f, Ui.M, Ui.RED, false) + 10;
        }
        u.header("Your own apps", x + 16, y + 8);
        y += 24;
        u.group(x, y, cw, 96);
        y = u.row("sfolder", Icon.FOLDER, Ui.BLUE, "Open the apps folder", "", "", true, x, y, cw, false, () -> Util.getOperatingSystem().open(Store.dir()));
        y = u.row("sscan", Icon.RESET, Ui.GREEN, "Look for new files", "", "", false, x, y, cw, true, () -> {
            Store.scan();
            u.toast("Looking for new apps");
        }) + 12;
        y += u.paragraph("Put a .zip with app.json and index.html into this folder to add your own web app. Only add files you trust. Fabric mods can bring apps too; those go in the mods folder.",
                x + 16, y, cw - 32, 13.5f, Ui.R, u.text2, false) + 10;
        return y;
    }

    @Override
    public boolean back() {
        if (super.back()) {
            return true;
        }
        if (detail != null) {
            detail = null;
            return true;
        }
        return false;
    }
}
