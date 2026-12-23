package dev.aqua.client.phone.apps;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.aqua.client.phone.PhoneNotifications;
import dev.aqua.client.phone.os.PhoneData;
import dev.aqua.client.phone.ui.Field;
import dev.aqua.client.phone.ui.Scroll;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.phone.ui.UiApp;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.DrawContext;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** A month view with your own events; events with a time remind you while the game runs. */
public final class CalendarApp extends UiApp {
    private static final int RED = 0xFFFF453A;
    private LocalDate month = LocalDate.now().withDayOfMonth(1), day = LocalDate.now();
    private final Field title = new Field(80);
    private int checked = -1;

    public CalendarApp() {
        super("calendar", "Calendar", Icon.GRID, 0xFFFFFFFF, 0xFFF0F0F2);
    }

    @Override
    public void drawIcon(DrawContext c, float x, float y, float s, float a) {
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.withAlpha(0xFFFFFF, a), Colors.withAlpha(0xEFEFF2, a));
        LocalDate d = LocalDate.now();
        R2D.textCentered(c, d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.UK).toUpperCase(Locale.ROOT), x + s / 2, y + s * 0.22f, Math.round(s * 0.18f), Ui.S,
                Colors.withAlpha(RED, a));
        R2D.textCentered(c, String.valueOf(d.getDayOfMonth()), x + s / 2, y + s * 0.60f, Math.round(s * 0.52f), Ui.R, Colors.withAlpha(0x141416, a));
    }

    private static List<JsonObject> on(LocalDate d) {
        List<JsonObject> out = new ArrayList<>();
        for (JsonElement e : PhoneData.list("events")) {
            JsonObject o = e.getAsJsonObject();
            if (d.toString().equals(PhoneData.text(o, "date", ""))) {
                out.add(o);
            }
        }
        out.sort(java.util.Comparator.comparing(o -> PhoneData.text(o, "time", "")));
        return out;
    }

    /** Reminds of events that start in this minute. */
    void run() {
        LocalDateTime n = LocalDateTime.now();
        int minute = n.getDayOfYear() * 1440 + n.getHour() * 60 + n.getMinute();
        if (minute == checked) {
            return;
        }
        boolean first = checked < 0;
        checked = minute;
        if (first) {
            return;
        }
        String t = String.format(Locale.ROOT, "%02d:%02d", n.getHour(), n.getMinute());
        for (JsonObject o : on(n.toLocalDate())) {
            if (t.equals(PhoneData.text(o, "time", ""))) {
                PhoneNotifications.post("calendar", PhoneData.text(o, "title", "Event"), "Now, " + t, null);
            }
        }
    }

    private void add() {
        title.set("");
        ui.ask("New event", "Start with a time for a reminder, like 18:30 Raid night", "Add", title, () -> {
            String s = title.get().trim();
            if (s.isEmpty()) {
                return;
            }
            JsonObject o = new JsonObject();
            o.addProperty("date", day.toString());
            var m = java.util.regex.Pattern.compile("^([01]?\\d|2[0-3])[:.]([0-5]\\d)\\s+(.+)$").matcher(s);
            if (m.matches()) {
                o.addProperty("time", String.format(Locale.ROOT, "%02d:%s", Integer.parseInt(m.group(1)), m.group(2)));
                s = m.group(3);
            }
            o.addProperty("title", s);
            JsonArray l = PhoneData.list("events");
            if (l.size() < 500) {
                l.add(o);
                PhoneData.changed();
            }
        });
    }

    @Override
    protected void draw(Ui u) {
        u.fill(u.bg);
        boolean wide = u.w > 600;
        float cw = wide ? u.w / 2 - 30 : Math.min(560, u.w - 28), x = wide ? 22 : (u.w - cw) / 2, y = u.top;
        u.text(month.getMonth().getDisplayName(TextStyle.FULL, Locale.UK), x + 4, y + 28, 30, Ui.B, u.text);
        u.text(String.valueOf(month.getYear()), x + 12 + Ui.width(month.getMonth().getDisplayName(TextStyle.FULL, Locale.UK), 30, Ui.B), y + 28, 30, Ui.R, u.text3);
        u.iconButton("mprev", Icon.CHEVRON_LEFT, x + cw - 60, y + 28, 19, RED, () -> month = month.minusMonths(1));
        u.iconButton("mnext", Icon.CHEVRON_RIGHT, x + cw - 16, y + 28, 19, RED, () -> month = month.plusMonths(1));
        y += 62;
        float step = cw / 7;
        for (int i = 0; i < 7; i++) {
            u.center(DayOfWeek.of(i + 1).getDisplayName(TextStyle.SHORT, Locale.UK), x + step * (i + 0.5f), y, 12, Ui.S, u.text2);
        }
        y += 14;
        int lead = month.getDayOfWeek().getValue() - 1, days = month.lengthOfMonth(), rows = (lead + days + 6) / 7;
        float rh = Math.min(50, (u.h * (wide ? 0.8f : 0.46f)) / 6);
        LocalDate today = LocalDate.now();
        for (int i = 0; i < days; i++) {
            LocalDate d = month.plusDays(i);
            int c = lead + i;
            float cx = x + step * (c % 7 + 0.5f), cy = y + rh * (c / 7 + 0.5f);
            boolean sel = d.equals(day), now = d.equals(today);
            u.tap("day" + i, cx - step / 2, cy - rh / 2, step, rh, () -> day = d);
            float r = Math.min(step, rh) * 0.43f;
            if (sel) {
                R2D.circle(u.ctx, cx, cy, r, now ? RED : u.text);
            } else if (u.over(cx - step / 2, cy - rh / 2, step, rh)) {
                R2D.circle(u.ctx, cx, cy, r, u.fill);
            }
            u.center(String.valueOf(i + 1), cx, cy, 18, sel || now ? Ui.S : Ui.R, sel ? now ? 0xFFFFFFFF : u.bg : now ? RED : c % 7 > 4 ? u.text2 : u.text);
            if (!on(d).isEmpty()) {
                R2D.circle(u.ctx, cx, cy + r * 0.72f, 2.2f, sel ? 0xFFFFFFFF : RED);
            }
        }
        float ly, lx, lw;
        if (wide) {
            lx = u.w / 2 + 14;
            lw = u.w / 2 - 36;
            ly = u.top + 8;
        } else {
            lx = x;
            lw = cw;
            ly = y + rows * rh + 14;
            u.line(0, ly - 6, u.w);
        }
        u.textFit(day.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK)), lx + 4, ly + 16, lw - 60, 18, Ui.S, u.text);
        u.iconButton("eadd", Icon.PLUS, lx + lw - 18, ly + 16, 22, RED, this::add);
        List<JsonObject> ev = on(day);
        Scroll s = u.beginScroll("events", lx, ly + 38, lw, u.h - ly - 38);
        float yy = 0;
        if (ev.isEmpty()) {
            u.center("No events", lw / 2, 40, 15.5f, Ui.M, u.text3);
        }
        for (int i = 0; i < ev.size(); i++) {
            JsonObject o = ev.get(i);
            u.round(0, yy, lw, 52, 12, u.dark ? 0xFF1C1C1F : 0xFFF3F3F6);
            R2D.round(u.ctx, 10, yy + 10, 4, 32, 2, RED);
            String t = PhoneData.text(o, "time", "");
            u.textFit(PhoneData.text(o, "title", ""), 24, yy + 26, lw - 130, 16, Ui.M, u.text);
            u.right(t.isEmpty() ? "All day" : t, lw - 44, yy + 26, 14.5f, Ui.M, u.text2);
            u.iconButton("edel" + i, Icon.CLOSE, lw - 20, yy + 26, 13, u.text3, () -> {
                PhoneData.list("events").remove(o);
                PhoneData.changed();
            });
            yy += 58;
        }
        u.endScroll(s, yy + u.bottom + 10);
    }
}
