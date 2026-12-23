package dev.aqua.client.phone.apps;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.aqua.client.phone.os.PhoneData;
import dev.aqua.client.phone.ui.Field;
import dev.aqua.client.phone.ui.Scroll;
import dev.aqua.client.phone.ui.TextArea;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.phone.ui.UiApp;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/** Notes, saved as you type. */
public final class NotesApp extends UiApp {
    private static final int MAX = 200;
    @Nullable private JsonObject open;
    private final Field body = new Field(20000, true);
    private final Field search = new Field(60);
    private final TextArea area = new TextArea();

    public NotesApp() {
        super("notes", "Notes", Icon.EDIT, 0xFFFFD84A, 0xFFFFB300);
        body.onChange = () -> {
            if (open != null) {
                open.addProperty("text", body.get());
                open.addProperty("time", System.currentTimeMillis());
                PhoneData.changed();
            }
        };
    }

    @Override
    public void drawIcon(DrawContext c, float x, float y, float s, float a) {
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.withAlpha(0xFFFFFF, a), Colors.withAlpha(0xF1F1EC, a));
        R2D.roundCorners(c, x, y, s, s * 0.27f, s * 0.23f, R2D.TOP, Colors.withAlpha(0xFFC21F, a));
        for (int i = 0; i < 3; i++) {
            R2D.round(c, x + s * 0.18f, y + s * (0.42f + i * 0.16f), s * (i == 2 ? 0.40f : 0.64f), s * 0.045f, s * 0.022f, Colors.withAlpha(0xB9B9B4, a));
        }
    }

    private static String title(String t) {
        String f = t.strip().split("\n", 2)[0].strip();
        return f.isEmpty() ? "New note" : f;
    }

    private static String rest(String t) {
        String[] p = t.strip().split("\n", 2);
        return p.length < 2 ? "No more text" : p[1].strip().replace('\n', ' ');
    }

    private void create() {
        JsonArray l = PhoneData.list("notes");
        if (l.size() >= MAX) {
            ui.toast("Delete a note first: there are " + MAX);
            return;
        }
        JsonObject o = new JsonObject();
        o.addProperty("text", "");
        o.addProperty("time", System.currentTimeMillis());
        l.add(o);
        PhoneData.changed();
        edit(o);
        ui.focus(body);
    }

    private void edit(JsonObject o) {
        open = null;
        body.set(PhoneData.text(o, "text", ""));
        open = o;
    }

    /** Leaves the note; an empty one is thrown away. */
    private void leave() {
        if (open != null && PhoneData.text(open, "text", "").isBlank()) {
            PhoneData.list("notes").remove(open);
            PhoneData.changed();
        }
        open = null;
        ui.focus(null);
    }

    @Override
    protected void draw(Ui u) {
        if (open != null) {
            u.fill(u.dark ? 0xFF111113 : 0xFFFFFFFF);
            float y = u.bar("", "Notes", this::leave);
            JsonObject o = open;
            u.iconButton("ndel", Icon.TRASH, u.w - 28, u.top + 20, 18, Ui.RED, () -> u.confirm("Delete this note?", title(body.get()), "Delete", true, () -> {
                PhoneData.list("notes").remove(o);
                PhoneData.changed();
                open = null;
            }));
            u.iconButton("ncopy", Icon.COPY, u.w - 72, u.top + 20, 18, u.accent, () -> {
                MinecraftClient.getInstance().keyboard.setClipboard(body.get());
                u.toast("Copied");
            });
            float cw = Math.min(680, u.w - 40), x = (u.w - cw) / 2;
            u.center(LISTTIME.apply(PhoneData.number(o, "time", 0)), u.w / 2, y + 10, 12.5f, Ui.M, u.text3);
            area.draw(u, "note", body, x, y + 30, cw, u.h - y - 30 - u.bottom, "Start typing");
            return;
        }
        float y = u.title("Notes"), cw = Math.min(680, u.w - 32), x = (u.w - cw) / 2;
        u.field("nsearch", search, x, y, cw, 38, "Search", Icon.SEARCH);
        y += 52;
        JsonArray l = PhoneData.list("notes");
        String q = search.get().toLowerCase(Locale.ROOT);
        Scroll s = u.beginScroll("notes", 0, y, u.w, u.h - y);
        java.util.List<JsonObject> show = new java.util.ArrayList<>();
        for (var e : l) {
            JsonObject o = e.getAsJsonObject();
            if (q.isEmpty() || PhoneData.text(o, "text", "").toLowerCase(Locale.ROOT).contains(q)) {
                show.add(o);
            }
        }
        show.sort((a, b) -> Long.compare(PhoneData.number(b, "time", 0), PhoneData.number(a, "time", 0)));
        float yy = 0;
        if (!show.isEmpty()) {
            u.group(x, 0, cw, show.size() * 64);
            for (int i = 0; i < show.size(); i++) {
                JsonObject o = show.get(i);
                if (yy - s.offset() > -64 && yy - s.offset() < u.h) {
                    String t = PhoneData.text(o, "text", "");
                    boolean down = u.tap("note" + i, x, yy, cw, 64, () -> edit(o));
                    if (down || u.over(x, yy, cw, 64)) {
                        u.round(x + 2, yy + 2, cw - 4, 60, 12, u.fill);
                    }
                    u.textFit(title(t), x + 16, yy + 22, cw - 32, 16.5f, Ui.S, u.text);
                    String d = LISTTIME.apply(PhoneData.number(o, "time", 0));
                    float dw = Ui.width(d, 14, Ui.M);
                    u.text(d, x + 16, yy + 43, 14, Ui.M, u.text2);
                    u.textFit(rest(t), x + 26 + dw, yy + 43, cw - 42 - dw, 14, Ui.R, u.text3);
                    if (i < show.size() - 1) {
                        u.line(x + 16, yy + 63.4f, cw - 16);
                    }
                }
                yy += 64;
            }
        }
        u.endScroll(s, yy + u.bottom + 80);
        if (show.isEmpty()) {
            u.empty(Icon.EDIT, q.isEmpty() ? "No notes yet" : "Nothing found", q.isEmpty() ? "Tap the pencil to write the first one." : "No note has those words.", u.h * 0.5f);
        }
        R2D.shadow(u.ctx, u.w - 78, u.h - u.bottom - 66, 56, 56, 28, 16, 0x50000000);
        u.disc("nnew", Icon.EDIT, u.w - 50, u.h - u.bottom - 42, 28, 0xFFFFB800, 0xFF1A1A1D, this::create);
    }

    private static final java.util.function.LongFunction<String> LISTTIME = t -> {
        var d = java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.systemDefault());
        boolean today = d.toLocalDate().equals(java.time.LocalDate.now());
        return d.format(java.time.format.DateTimeFormatter.ofPattern(today ? "HH:mm" : "d MMM yyyy", Locale.UK));
    };

    @Override
    public boolean back() {
        if (super.back()) {
            return true;
        }
        if (open != null) {
            leave();
            return true;
        }
        return false;
    }

    @Override
    public void onPause() {
        if (open != null && PhoneData.text(open, "text", "").isBlank()) {
            leave();
        }
        PhoneData.save(false);
    }
}
