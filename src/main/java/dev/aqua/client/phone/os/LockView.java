package dev.aqua.client.phone.os;

import dev.aqua.client.phone.PhoneApp;
import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.phone.PhoneNotifications;
import dev.aqua.client.phone.ui.Digits;
import dev.aqua.client.phone.ui.Scroll;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** The lock screen, and the same list of notifications pulled down over an app. */
final class LockView {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK);

    private final PhoneOs os;
    private float pull;
    private float startY;
    private boolean pulling;

    LockView(PhoneOs os) {
        this.os = os;
    }

    static String time() {
        LocalDateTime n = LocalDateTime.now();
        return String.format(Locale.ROOT, "%02d:%02d", n.getHour(), n.getMinute());
    }

    static String ago(long time) {
        long s = Math.max(0, (System.currentTimeMillis() - time) / 1000);
        return s < 60 ? "now" : s < 3600 ? s / 60 + " min ago" : s < 86400 ? s / 3600 + " h ago" : s / 86400 + " d ago";
    }

    /** @param in 1 = locked, 0 = gone (slides up) */
    void draw(Ui ui, float in) {
        float w = ui.w, h = ui.h;
        if (os.locked) {
            ui.block("lock", 0, 0, w, h, null);
            ui.draggable("lockswipe", 0, 0, w, h, (x, y, ph) -> {
                if (ph == Ui.Drag.DOWN) {
                    startY = y;
                    pull = 0;
                    pulling = true;
                } else if (ph == Ui.Drag.MOVE) {
                    pull = Math.max(0, startY - y);
                } else {
                    if (pull > 60 || pull < 6) {
                        os.unlock();
                    }
                    pulling = false;
                }
            });
        }
        if (!pulling) {
            pull *= (float) Math.exp(-ui.dt * 10);
        }
        float lift = pull * 0.6f + (1 - in) * h * 0.35f, a = Math.max(0, in * (1 - pull / (h * 0.7f)));
        ui.shift(0, -lift);
        clock(ui, a, os.insetTop());
        boolean low = h < 700;
        float top = os.insetTop() + (low ? 128 : 176);
        list(ui, top, h - 110, a, false);
        int white = Colors.withAlpha(0xFFFFFF, a);
        if (a > 0.05f) {
            quick(ui, "lcam", Icon.CAMERA, 62, h - 66, a, "camera");
            quick(ui, "lmusic", Icon.NOTE, w - 62, h - 66, a, "music");
        }
        float bob = (float) Math.sin(System.currentTimeMillis() % 100000 / 420.0) * 2;
        ui.center("Swipe up or tap to open", w / 2, h - 34 + bob, 13, Ui.M, Colors.withAlpha(0xFFFFFF, 0.8f * a));
        R2D.round(ui.ctx, w / 2 - 70, h - 11, 140, 5, 2.5f, white);
        ui.shift(0, lift);
    }

    private void quick(Ui ui, String id, Icon icon, float cx, float cy, float a, String app) {
        os.glass(ui.ctx, cx - 25, cy - 25, 50, 50, 25, cx - 25, cy - 25, a, 0x000000, 0.22f);
        ui.disc(id, icon, cx, cy, 25, Colors.withAlpha(0xFFFFFF, 0.04f * a), Colors.withAlpha(0xFFFFFF, a), () -> os.open(app));
    }

    private void clock(Ui ui, float a, float top) {
        boolean low = ui.h < 700;
        float size = low ? 74 : Math.min(96, ui.w * 0.245f);
        String d = LocalDateTime.now().format(DATE);
        ui.center(d, ui.w / 2, top + 20, 19, Ui.S, Colors.withAlpha(0xFFFFFF, 0.92f * a));
        Digits.center(ui.ctx, time(), ui.w / 2, top + 20 + 14 + size * 0.5f, size, true, Colors.withAlpha(0xFFFFFF, 0.96f * a));
    }

    void drawNotifications(Ui ui, float p) {
        float h = ui.h;
        ui.block("notif", 0, 0, ui.w, h, () -> os.showPanel(PhoneOs.Panel.NONE));
        os.glass(ui.ctx, 0, 0, ui.w, h, 0, 0, 0, p, 0x08080C, 0.35f);
        ui.shift(0, -(1 - p) * 60);
        clock(ui, p, os.insetTop());
        float top = os.insetTop() + (h < 700 ? 128 : 176);
        list(ui, top, h - 30, p, true);
        ui.shift(0, (1 - p) * 60);
    }

    private void list(Ui ui, float top, float bottom, float a, boolean panel) {
        List<PhoneNotifications.Entry> all = PhoneNotifications.recent();
        float cw = Math.min(420, ui.w - 24), x = (ui.w - cw) / 2;
        if (all.isEmpty()) {
            if (panel) {
                ui.center("No notifications", ui.w / 2, top + 20, 15, Ui.M, Colors.withAlpha(0xFFFFFF, 0.7f * a));
            }
            return;
        }
        ui.text("Notifications", x + 6, top + 12, 16, Ui.S, Colors.withAlpha(0xFFFFFF, a));
        ui.disc("nclear", Icon.CLOSE, x + cw - 16, top + 12, 13, Colors.withAlpha(0xFFFFFF, 0.22f * a), Colors.withAlpha(0xFFFFFF, a), PhoneNotifications::clear);
        float list = top + 34, view = bottom - list;
        if (all.size() * 74 <= view) {
            // Everything fits: no scrolling, so a swipe that starts here still unlocks the phone.
            for (int i = 0; i < all.size(); i++) {
                card(ui, all.get(i), x, list + i * 74, cw, a, x, list + i * 74, i);
            }
            return;
        }
        Scroll s = ui.beginScroll(panel ? "nlist" : "llist", x, list, cw, view);
        for (int i = 0; i < all.size(); i++) {
            float yy = i * 74 - s.offset();
            if (yy > -80 && yy < s.view()) {
                card(ui, all.get(i), 0, i * 74, cw, a, x, list + yy, i);
            }
        }
        ui.endScroll(s, all.size() * 74);
    }

    private void card(Ui ui, PhoneNotifications.Entry e, float x, float y, float cw, float a, float ax, float ay, int i) {
        boolean down = ui.tap("n" + e.time() + e.title().hashCode() + i, x, y, cw, 66, () -> tapped(e));
        os.glass(ui.ctx, x, y, cw, 66, 20, ax, ay, a, down ? 0x707078 : 0x101014, 0.38f);
        body(ui, e, x, y, cw, a);
    }

    static void body(Ui ui, PhoneNotifications.Entry e, float x, float y, float cw, float a) {
        PhoneOs.appIcon(ui.ctx, e.appId(), x + 13, y + 14, 38, a);
        String when = ago(e.time());
        float tw = Ui.width(when, 12, Ui.M);
        ui.textFit(e.title(), x + 62, y + 22, cw - 84 - tw, 15, Ui.S, Colors.withAlpha(0xFFFFFF, a));
        ui.right(when, x + cw - 14, y + 22, 12, Ui.M, Colors.withAlpha(0xFFFFFF, 0.6f * a));
        ui.textFit(e.text(), x + 62, y + 43, cw - 78, 14, Ui.R, Colors.withAlpha(0xFFFFFF, 0.9f * a));
    }

    void tapped(PhoneNotifications.Entry e) {
        PhoneNotifications.dismiss(e);
        os.unlock();
        os.showPanel(PhoneOs.Panel.NONE);
        PhoneApp app = PhoneApps.byId(e.appId());
        if (app != null) {
            os.open(app.id());
        }
        if (e.onTap() != null) {
            try {
                e.onTap().run();
            } catch (Throwable t) {
                dev.aqua.client.util.Problems.report("A notification could not be opened", t);
            }
        }
    }
}
