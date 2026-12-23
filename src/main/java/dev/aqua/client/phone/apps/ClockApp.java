package dev.aqua.client.phone.apps;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.aqua.client.phone.PhoneIsland;
import dev.aqua.client.phone.PhoneNotifications;
import dev.aqua.client.phone.os.PhoneData;
import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.phone.ui.Digits;
import dev.aqua.client.phone.ui.Scroll;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.phone.ui.UiApp;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** World clock, alarms, stopwatch and timer. They keep running while the phone is put away. */
public final class ClockApp extends UiApp {
    private static final int ORANGE = 0xFFFF9F0A;
    private static final String[] TABS = {"World", "Alarm", "Stopwatch", "Timer"};
    private static final Icon[] TAB_ICONS = {Icon.GLOBE, Icon.BELL, Icon.GAUGE, Icon.TIMER};
    private static final String[][] CITIES = {{"London", "Europe/London"}, {"Berlin", "Europe/Berlin"}, {"Paris", "Europe/Paris"}, {"Madrid", "Europe/Madrid"}, {"Istanbul", "Europe/Istanbul"},
            {"New York", "America/New_York"}, {"Chicago", "America/Chicago"}, {"Denver", "America/Denver"}, {"Los Angeles", "America/Los_Angeles"}, {"São Paulo", "America/Sao_Paulo"},
            {"Mexico City", "America/Mexico_City"}, {"Dubai", "Asia/Dubai"}, {"Delhi", "Asia/Kolkata"}, {"Bangkok", "Asia/Bangkok"}, {"Beijing", "Asia/Shanghai"}, {"Tokyo", "Asia/Tokyo"},
            {"Seoul", "Asia/Seoul"}, {"Singapore", "Asia/Singapore"}, {"Sydney", "Australia/Sydney"}, {"Auckland", "Pacific/Auckland"}, {"Cairo", "Africa/Cairo"}, {"Lagos", "Africa/Lagos"},
            {"Johannesburg", "Africa/Johannesburg"}, {"Reykjavik", "Atlantic/Reykjavik"}, {"Honolulu", "Pacific/Honolulu"}};

    private int tab;
    private boolean addCity;
    private int editing = -1;
    private int editH = 7, editM = 30;

    // Stopwatch and timer
    private long watchStart, watchSum;
    private final List<Long> laps = new ArrayList<>();
    private long timerEnd, timerLeft, timerLength = 300_000;
    private long ringing;
    private String ringText = "";
    private int lastMinute = -1;

    public ClockApp() {
        super("clock", "Clock", Icon.CLOCK, 0xFF2A2A2E, 0xFF0C0C0E);
    }

    @Override
    public void drawIcon(DrawContext c, float x, float y, float s, float a) {
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.withAlpha(0x2A2A2E, a), Colors.withAlpha(0x0C0C0E, a));
        face(c, x + s / 2, y + s / 2, s * 0.38f, LocalDateTime.now(), a, true);
    }

    static void face(DrawContext c, float cx, float cy, float r, LocalDateTime t, float a, boolean white) {
        R2D.circle(c, cx, cy, r, Colors.withAlpha(white ? 0xFFFFFF : 0x2A2A2E, a));
        int ink = Colors.withAlpha(white ? 0x111113 : 0xFFFFFF, a);
        for (int i = 0; i < 12; i++) {
            double k = Math.PI * i / 6;
            R2D.circle(c, cx + (float) Math.sin(k) * r * 0.82f, cy - (float) Math.cos(k) * r * 0.82f, r * (i % 3 == 0 ? 0.055f : 0.035f), ink);
        }
        float sec = t.getSecond() + t.getNano() / 1e9f, min = t.getMinute() + sec / 60, hour = t.getHour() % 12 + min / 60;
        hand(c, cx, cy, hour / 12, r * 0.50f, r * 0.095f, ink);
        hand(c, cx, cy, min / 60, r * 0.74f, r * 0.075f, ink);
        hand(c, cx, cy, sec / 60, r * 0.80f, r * 0.032f, Colors.withAlpha(ORANGE, a));
        R2D.circle(c, cx, cy, r * 0.07f, Colors.withAlpha(ORANGE, a));
    }

    private static void hand(DrawContext c, float cx, float cy, float turn, float len, float width, int color) {
        double k = Math.PI * 2 * turn;
        R2D.line(c, cx, cy, cx + (float) Math.sin(k) * len, cy - (float) Math.cos(k) * len, Math.max(0.8f, width), color);
    }

    // ------------------------------------------------------------------ running things

    /** Every client tick, also while the phone is away. */
    void run() {
        long now = System.currentTimeMillis();
        LocalDateTime t = LocalDateTime.now();
        int minute = t.getHour() * 60 + t.getMinute();
        if (minute != lastMinute) {
            boolean first = lastMinute < 0;
            lastMinute = minute;
            for (JsonElement e : PhoneData.list("alarms")) {
                JsonObject o = e.getAsJsonObject();
                if (!first && PhoneData.flag(o, "on", true) && PhoneData.number(o, "minute", -1) == minute) {
                    ring("Alarm " + time(minute));
                    if (!PhoneData.flag(o, "daily", false)) {
                        o.addProperty("on", false);
                    }
                    PhoneData.changed();
                }
            }
        }
        if (timerEnd > 0 && now >= timerEnd) {
            timerEnd = 0;
            timerLeft = 0;
            PhoneIsland.hide("timer");
            ring("Timer finished");
        }
        if (ringing > 0) {
            if (now - ringing > 20_000) {
                quiet();
            } else if ((now - ringing) / 50 % 12 == 0 && Bell.allowed()) {
                float pitch = (now - ringing) / 600 % 2 == 0 ? 1.0f : 1.33f;
                MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_BELL.value(), pitch, 0.7f));
            }
        }
    }

    private static final class Bell {
        private static long last;

        static boolean allowed() {
            long n = System.currentTimeMillis();
            if (n - last < 450) {
                return false;
            }
            last = n;
            return true;
        }
    }

    private void ring(String text) {
        ringing = System.currentTimeMillis();
        ringText = text;
        PhoneNotifications.post("clock", text, "Tap to stop the sound", this::quiet);
        PhoneIsland.show(new PhoneIsland.Activity("ring", Icon.BELL, ORANGE, () -> ringText, this::quiet));
    }

    private void quiet() {
        ringing = 0;
        PhoneIsland.hide("ring");
    }

    private static String time(int minute) {
        return String.format(Locale.ROOT, "%02d:%02d", minute / 60, minute % 60);
    }

    static String span(long ms, boolean hundredths) {
        long s = ms / 1000;
        String t = s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(Locale.ROOT, "%02d:%02d", s / 60, s % 60);
        return hundredths ? t + String.format(Locale.ROOT, ".%02d", ms / 10 % 100) : t;
    }

    private long timerNow() {
        return timerEnd > 0 ? Math.max(0, timerEnd - System.currentTimeMillis()) : timerLeft;
    }

    private void startTimer(long ms) {
        timerEnd = System.currentTimeMillis() + ms;
        timerLeft = 0;
        PhoneIsland.show(new PhoneIsland.Activity("timer", Icon.TIMER, ORANGE, () -> span(timerNow() + 999, false), () -> {
            tab = 3;
            PhoneOs.get().open("clock");
        }));
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void draw(Ui u) {
        if (ringing > 0) {
            u.disc("stopring", Icon.BELL, u.w / 2, u.h * 0.42f, 60, ORANGE, 0xFFFFFFFF, this::quiet);
            u.center(ringText, u.w / 2, u.h * 0.42f + 100, 26, Ui.S, u.text);
            u.button("stopring2", "Stop", null, u.w / 2 - 90, u.h * 0.42f + 140, 180, 50, u.fill, u.text, this::quiet);
            return;
        }
        float bar = 56 + u.bottom - 14, bottom = u.h - bar;
        switch (tab) {
            case 0 -> world(u, bottom);
            case 1 -> alarms(u, bottom);
            case 2 -> watch(u, bottom);
            default -> timer(u, bottom);
        }
        R2D.rect(u.ctx, 0, bottom, u.w, bar, u.dark ? 0xFF101012 : 0xFFFAFAFC);
        u.line(0, bottom, u.w);
        for (int i = 0; i < 4; i++) {
            float cx = u.w * (i + 0.5f) / 4;
            int c = i == tab ? ORANGE : u.text2, k = i;
            u.tap("ctab" + i, u.w * i / 4, bottom, u.w / 4, 54, () -> {
                tab = k;
                addCity = false;
                editing = -1;
            });
            u.icon(TAB_ICONS[i], cx, bottom + 19, 21, c);
            u.center(TABS[i], cx, bottom + 40, 11, Ui.M, c);
        }
    }

    private void world(Ui u, float bottom) {
        if (addCity) {
            float y = u.bar("Add a city", "Back", () -> addCity = false) + 8, cw = Math.min(560, u.w - 32), x = (u.w - cw) / 2;
            Scroll s = u.beginScroll("cities", 0, y, u.w, bottom - y);
            u.group(x, 0, cw, CITIES.length * 48);
            float yy = 0;
            for (int i = 0; i < CITIES.length; i++) {
                String[] c = CITIES[i];
                yy = u.row("city" + i, null, 0, c[0], "", ZonedDateTime.now(ZoneId.of(c[1])).toLocalTime().toString().substring(0, 5), false, x, yy, cw, i == CITIES.length - 1, () -> {
                    JsonArray l = PhoneData.list("cities");
                    for (JsonElement e : l) {
                        if (e.getAsString().equals(c[0])) {
                            addCity = false;
                            return;
                        }
                    }
                    l.add(c[0]);
                    PhoneData.changed();
                    addCity = false;
                });
            }
            u.endScroll(s, yy + 20);
            return;
        }
        float y = u.title("World clock"), cw = Math.min(560, u.w - 32), x = (u.w - cw) / 2;
        u.iconButton("addcity", Icon.PLUS, u.w - 30, u.top + 28, 24, ORANGE, () -> addCity = true);
        Scroll s = u.beginScroll("world", 0, y, u.w, bottom - y);
        float r = Math.min(100, u.w * 0.25f);
        face(u.ctx, u.w / 2, r + 14, r, LocalDateTime.now(), 1, u.dark);
        float yy = r * 2 + 44;
        List<String[]> shown = new ArrayList<>();
        shown.add(new String[]{"Here", ZoneId.systemDefault().getId()});
        for (JsonElement e : PhoneData.list("cities")) {
            for (String[] c : CITIES) {
                if (c[0].equals(e.getAsString())) {
                    shown.add(c);
                }
            }
        }
        ZonedDateTime here = ZonedDateTime.now();
        for (int i = 0; i < shown.size(); i++) {
            String[] c = shown.get(i);
            ZonedDateTime t = ZonedDateTime.now(ZoneId.of(c[1]));
            float diff = (t.getOffset().getTotalSeconds() - here.getOffset().getTotalSeconds()) / 3600f;
            String day = t.toLocalDate().equals(here.toLocalDate()) ? "Today" : t.toLocalDate().isAfter(here.toLocalDate()) ? "Tomorrow" : "Yesterday";
            String d = diff == Math.round(diff) ? String.valueOf(Math.round(diff)) : String.valueOf(diff);
            u.text(day + (i == 0 ? "" : ", " + (diff >= 0 ? "+" : "") + d + " h"), x, yy + 14, 13.5f, Ui.M, u.text2);
            u.textFit(c[0], x, yy + 38, cw - 150, 23, Ui.R, u.text);
            float right = x + cw - (i == 0 ? 0 : 34);
            String now = String.format(Locale.ROOT, "%02d:%02d", t.getHour(), t.getMinute());
            Digits.draw(u.ctx, now, right - Digits.width(now, 42, false), yy + 30, 42, false, u.text);
            if (i > 0) {
                u.iconButton("rmcity" + i, Icon.CLOSE, x + cw - 10, yy + 30, 14, u.text3, () -> {
                    JsonArray l = PhoneData.list("cities");
                    for (int k = l.size() - 1; k >= 0; k--) {
                        if (l.get(k).getAsString().equals(c[0])) {
                            l.remove(k);
                        }
                    }
                    PhoneData.changed();
                });
            }
            u.line(x, yy + 63, cw);
            yy += 64;
        }
        u.endScroll(s, yy + 20);
    }

    private void alarms(Ui u, float bottom) {
        JsonArray l = PhoneData.list("alarms");
        float cw = Math.min(560, u.w - 32), x = (u.w - cw) / 2;
        if (editing >= 0) {
            float y = u.bar(editing < l.size() ? "Edit alarm" : "New alarm", "Back", () -> editing = -1);
            float cy = y + (bottom - y) * 0.36f;
            wheel(u, "ah", u.w / 2 - 74, cy, editH, 24, v -> editH = v);
            wheel(u, "am", u.w / 2 + 74, cy, editM, 60, v -> editM = v);
            Digits.center(u.ctx, ":", u.w / 2, cy - 3, 60, false, u.text);
            float by = cy + 130;
            JsonObject o = editing < l.size() ? l.get(editing).getAsJsonObject() : null;
            u.button("asave", "Save", null, x, by, cw, 48, ORANGE, 0xFFFFFFFF, () -> {
                JsonObject a = o == null ? new JsonObject() : o;
                a.addProperty("minute", editH * 60 + editM);
                a.addProperty("on", true);
                if (o == null) {
                    l.add(a);
                }
                PhoneData.changed();
                editing = -1;
            });
            if (o != null) {
                u.button("adel", "Delete", null, x, by + 60, cw, 48, u.fill, Ui.RED, () -> {
                    l.remove(o);
                    PhoneData.changed();
                    editing = -1;
                });
            }
            return;
        }
        float y = u.title("Alarm");
        u.iconButton("addalarm", Icon.PLUS, u.w - 30, u.top + 28, 24, ORANGE, () -> {
            if (l.size() < 30) {
                editing = l.size();
                LocalDateTime n = LocalDateTime.now().plusMinutes(5);
                editH = n.getHour();
                editM = n.getMinute();
            }
        });
        if (l.isEmpty()) {
            u.empty(Icon.BELL, "No alarms", "Alarms ring while Minecraft is running, even when the phone is put away.", (y + bottom) / 2);
            return;
        }
        Scroll s = u.beginScroll("alarms", 0, y, u.w, bottom - y);
        float yy = 0;
        for (int i = 0; i < l.size(); i++) {
            JsonObject o = l.get(i).getAsJsonObject();
            int m = (int) PhoneData.number(o, "minute", 0), k = i;
            boolean on = PhoneData.flag(o, "on", true), daily = PhoneData.flag(o, "daily", false);
            u.tap("alarm" + i, x, yy, cw - 70, 80, () -> {
                editing = k;
                editH = m / 60;
                editM = m % 60;
            });
            Digits.draw(u.ctx, time(m), x, yy + 30, 50, false, on ? u.text : u.text3);
            u.tap("daily" + i, x, yy + 54, 160, 26, () -> {
                o.addProperty("daily", !daily);
                PhoneData.changed();
            });
            u.text(daily ? "Every day" : "Once", x + 2, yy + 66, 14, Ui.M, on ? u.text2 : u.text3);
            u.toggle("aon" + i, on, x + cw, yy + 40, () -> {
                o.addProperty("on", !on);
                PhoneData.changed();
            });
            u.line(x, yy + 87, cw);
            yy += 88;
        }
        u.endScroll(s, yy + 20);
    }

    /** A number wheel: drag, scroll with the arrows above and below. */
    private void wheel(Ui u, String id, float cx, float cy, int value, int n, java.util.function.IntConsumer set) {
        float[] st = u.wheels.computeIfAbsent(id, k -> new float[2]);
        u.draggable(id, cx - 60, cy - 90, 120, 180, (px, py, ph) -> {
            if (ph == Ui.Drag.DOWN) {
                st[0] = py;
                st[1] = 0;
            } else if (ph == Ui.Drag.MOVE) {
                float d = st[0] - py;
                int steps = (int) (d / 34);
                if (steps != 0) {
                    st[0] -= steps * 34;
                    st[1] = 1;
                    set.accept(Math.floorMod(value + steps, n));
                }
            } else if (st[1] == 0) {
                set.accept(Math.floorMod(value + (py < 90 ? -1 : 1), n));
            }
        });
        u.round(cx - 56, cy - 32, 112, 64, 14, u.fill);
        Digits.center(u.ctx, String.format(Locale.ROOT, "%02d", value), cx, cy, 56, false, u.text);
        for (int i = 1; i <= 1; i++) {
            Digits.center(u.ctx, String.format(Locale.ROOT, "%02d", Math.floorMod(value - i, n)), cx, cy - 62, 32, false, u.text3);
            Digits.center(u.ctx, String.format(Locale.ROOT, "%02d", Math.floorMod(value + i, n)), cx, cy + 62, 32, false, u.text3);
        }
    }

    private void watch(Ui u, float bottom) {
        float y = u.title("Stopwatch"), cw = Math.min(560, u.w - 32), x = (u.w - cw) / 2;
        boolean on = watchStart > 0;
        long t = watchSum + (on ? System.currentTimeMillis() - watchStart : 0);
        float cy = y + (bottom - y) * 0.22f;
        Digits.center(u.ctx, span(t, true), u.w / 2, cy, 68, false, u.text);
        float by = cy + 96;
        ring(u, "swl", on ? "Lap" : "Reset", x + 42, by, u.fill, u.text, () -> {
            if (on) {
                laps.add(0, t);
                if (laps.size() > 99) {
                    laps.remove(99);
                }
            } else {
                watchSum = 0;
                laps.clear();
            }
        });
        ring(u, "swr", on ? "Stop" : "Start", x + cw - 42, by, on ? 0xFF4A1512 : 0xFF0D3B1C, on ? 0xFFFF6A5F : 0xFF45E06F, () -> {
            if (on) {
                watchSum = t;
                watchStart = 0;
            } else {
                watchStart = System.currentTimeMillis();
            }
        });
        float ly = by + 60;
        Scroll s = u.beginScroll("laps", 0, ly, u.w, bottom - ly);
        float yy = 0;
        for (int i = 0; i < laps.size(); i++) {
            long lap = laps.get(i) - (i + 1 < laps.size() ? laps.get(i + 1) : 0);
            u.line(x, yy, cw);
            u.text("Lap " + (laps.size() - i), x, yy + 22, 16, Ui.R, u.text);
            u.right(span(lap, true), x + cw, yy + 22, 16, Ui.R, u.text);
            yy += 44;
        }
        u.endScroll(s, yy + 10);
    }

    private static void ring(Ui u, String id, String label, float cx, float cy, int color, int ink, Runnable run) {
        boolean down = u.tap(id, cx - 42, cy - 42, 84, 84, run);
        R2D.circle(u.ctx, cx, cy, 41, Colors.lerp(color, 0xFFFFFFFF, down ? 0.15f : 0));
        R2D.ring(u.ctx, cx, cy, 37.5f, 1.6f, u.bg);
        u.center(label, cx, cy, 16, Ui.M, ink);
    }

    private void timer(Ui u, float bottom) {
        float y = u.title("Timer"), cw = Math.min(560, u.w - 32), x = (u.w - cw) / 2;
        long left = timerNow();
        boolean on = timerEnd > 0, paused = !on && left > 0;
        float cy = y + (bottom - y) * 0.36f, r = Math.min(150, Math.min(u.w * 0.36f, (bottom - y) * 0.30f));
        if (on || paused) {
            R2D.ring(u.ctx, u.w / 2, cy, r, 9, u.fill);
            float k = Math.max(0, Math.min(1, (float) left / timerLength));
            int n = 120;
            for (int i = 0; i < n * k; i++) {
                double a0 = Math.PI * 2 * i / n, a1 = Math.PI * 2 * Math.min(k, (i + 1f) / n);
                R2D.line(u.ctx, u.w / 2 + (float) Math.sin(a0) * r, cy - (float) Math.cos(a0) * r, u.w / 2 + (float) Math.sin(a1) * r, cy - (float) Math.cos(a1) * r, 9, ORANGE);
            }
            Digits.center(u.ctx, span(left + 999, false), u.w / 2, cy, 60, false, u.text);
        } else {
            int h = (int) (timerLength / 3_600_000), m = (int) (timerLength / 60_000 % 60), s = (int) (timerLength / 1000 % 60);
            float d = Math.min(124, cw / 3);
            wheel(u, "th", u.w / 2 - d, cy, h, 24, v -> timerLength = Math.max(1000, (v * 3600L + m * 60 + s) * 1000));
            wheel(u, "tm", u.w / 2, cy, m, 60, v -> timerLength = Math.max(1000, (h * 3600L + v * 60 + s) * 1000));
            wheel(u, "ts", u.w / 2 + d, cy, s, 60, v -> timerLength = Math.max(1000, (h * 3600L + m * 60 + v) * 1000));
            u.center("hours", u.w / 2 - d, cy + 100, 13, Ui.M, u.text2);
            u.center("min", u.w / 2, cy + 100, 13, Ui.M, u.text2);
            u.center("sec", u.w / 2 + d, cy + 100, 13, Ui.M, u.text2);
        }
        float by = Math.min(bottom - 60, cy + Math.max(r, 110) + 66);
        ring(u, "tcancel", "Cancel", x + 42, by, u.fill, on || paused ? u.text : u.text3, () -> {
            timerEnd = 0;
            timerLeft = 0;
            PhoneIsland.hide("timer");
        });
        ring(u, "tstart", on ? "Pause" : paused ? "Resume" : "Start", x + cw - 42, by, on ? 0xFF4A3008 : 0xFF0D3B1C, on ? 0xFFFFB648 : 0xFF45E06F, () -> {
            if (on) {
                timerLeft = timerNow();
                timerEnd = 0;
                PhoneIsland.hide("timer");
            } else {
                startTimer(paused ? left : timerLength);
            }
        });
        int[] quick = {1, 3, 5, 10};
        if (!on && !paused && u.w > 380) {
            for (int i = 0; i < 4; i++) {
                int q = quick[i];
                float px = u.w / 2 + (i - 1.5f) * 50;
                u.tap("q" + q, px - 22, by - 18, 44, 36, () -> timerLength = q * 60_000L);
                u.round(px - 22, by - 16, 44, 32, 16, u.fill);
                u.center(q + "m", px, by, 13.5f, Ui.S, u.text);
            }
        }
    }

    @Override
    public boolean back() {
        if (super.back()) {
            return true;
        }
        if (addCity || editing >= 0) {
            addCity = false;
            editing = -1;
            return true;
        }
        return false;
    }
}
