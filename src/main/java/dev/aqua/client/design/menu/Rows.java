package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.KeySetting;
import dev.aqua.client.setting.ListSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.Setting;
import dev.aqua.client.setting.StringSetting;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Setting rows as a module's page and the Settings page draw them: label and sub-label on the left,
 * the matching control on the right, a hairline under each row. Holds the state the rows need
 * between frames (which colour picker is open, list drafts, the row a search result flashes).
 */
public final class Rows {
    private final String pre;
    @Nullable private String openColor;
    private final Controls.PickerState picker = new Controls.PickerState();
    private final Map<String, String> drafts = new HashMap<>();
    @Nullable private String lastFocus;
    final Spring flash = new Spring(0f, Motion.GLIDE);
    /** Each drawn setting's row top, in the caller's content space. */
    final Map<String, Float> rowY = new HashMap<>();

    public Rows(String pre) {
        this.pre = pre;
    }

    /** Closes an open colour picker; true if one was open. */
    public boolean back() {
        if (openColor != null) {
            openColor = null;
            return true;
        }
        return false;
    }

    void openPicker(String settingId) {
        openColor = settingId;
    }

    /** Flashes a setting's row (opened from a search result). */
    void flash(String settingId) {
        lastFocus = settingId;
        flash.snap(1f);
        flash.target(0f);
    }

    public static final float ROW = 52;

    /**
     * Draws a row's label and sub-label and its bottom hairline; returns the row's bottom. The
     * control goes at the row's vertical centre, {@code bottom - ROW / 2}.
     */
    public float row(Gui g, float x, float y, float w, String label, @Nullable String sub, boolean changed, float a) {
        return row(g, x, y, w, w * 0.56f, label, sub, changed, a);
    }

    /** {@link #row} with the room the text has, {@code labelW}: the rest of the row is the control's. */
    float row(Gui g, float x, float y, float w, float labelW, String label, @Nullable String sub, boolean changed, float a) {
        DrawContext ctx = g.ctx;
        if (changed) {
            Paint.circle(ctx, x - 8, y + ROW / 2f, 2.2f, Colors.withAlpha(Tokens.accent(), a));
        }
        if (sub != null && !sub.isEmpty()) {
            Type.ROW.draw(ctx, Type.ROW.fit(label, labelW), x, y + 8, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.BODY.draw(ctx, Type.BODY.fit(sub, labelW), x, y + 28, Colors.withAlpha(Tokens.textSecondary(), 0.86f * a));
            if (g.hover(x, y + 6, labelW, ROW - 12) && Type.BODY.width(sub) > labelW) {
                g.tooltip(String.join("\n", wrap(Type.BODY, sub, 380)));
            }
        } else {
            Type.ROW.drawMid(ctx, Type.ROW.fit(label, labelW), x, y + ROW / 2f, Colors.withAlpha(Tokens.textPrimary(), a));
        }
        Paint.hairline(ctx, x, y + ROW, w, a);
        return y + ROW;
    }

    /** Room a setting's control needs at the right of its row. */
    private static float controlWidth(Setting<?> s, float w) {
        if (s instanceof BoolSetting) {
            return Tokens.TOGGLE_W;
        }
        if (s instanceof NumberSetting n) {
            return Math.max(44, Type.BODY_MEDIUM.width(n.format())) + 14 + Math.min(170, w * 0.40f) + 8;
        }
        if (s instanceof EnumSetting<?> e) {
            return Controls.choiceWidth(e, Math.min(320, w * 0.56f));
        }
        if (s instanceof StringSetting) {
            return Math.min(220, w * 0.48f);
        }
        return 120;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public float setting(Gui g, Setting<?> s, float x, float y, float w, float a) {
        String id = pre + s.id();
        rowY.put(s.id(), y);
        float fl = s.id().equals(lastFocus) ? flash.get01() : 0f;
        if (fl > 0.01f) {
            Paint.fill(g.ctx, x - 12, y + 3, w + 24, ROW - 6, 10, Colors.withAlpha(Tokens.accent(), 0.18f * fl * g.alpha));
        }
        if (s instanceof ActionSetting act) {
            if (Controls.button(g, id, x, y + 10, w, 34, act.label(), Icon.BOLT, Controls.Style.GLASS)) {
                act.run();
            }
            if (!s.description().isEmpty() && g.hover(x, y + 10, w, 34)) {
                g.tooltip(s.description());
            }
            return y + 54;
        }
        if (s instanceof ListSetting list) {
            return list(g, id, list, x, y, w, a);
        }
        String sub = s.description().isEmpty() ? null : s.description();
        boolean changed = !s.isDefault();
        float bottom = row(g, x, y, w, w - controlWidth(s, w) - 18, s.name(), sub, changed, a);
        float mid = bottom - ROW / 2f;
        float right = x + w;
        if (s instanceof BoolSetting b) {
            boolean nv = Controls.toggle(g, id, right - Tokens.TOGGLE_W, mid - Tokens.TOGGLE_H / 2f, b.on());
            if (nv != b.on()) {
                b.set(nv);
            }
        } else if (s instanceof NumberSetting n) {
            String v = n.format();
            float vw = Math.max(44, Type.BODY_MEDIUM.width(v));
            Type.BODY_MEDIUM.drawRight(g.ctx, v, right, mid, Colors.withAlpha(Tokens.textPrimary(), a));
            float slw = Math.min(170, w * 0.40f);
            Controls.slider(g, id, right - vw - 14 - slw, mid, slw, n);
        } else if (s instanceof EnumSetting e) {
            Controls.choice(g, id, right, mid, Math.min(320, w * 0.56f), e);
        } else if (s instanceof ColorSetting c) {
            boolean open = s.id().equals(openColor);
            if (Controls.swatch(g, id, right, mid, c.color(), open, c.allowAlpha())) {
                openColor = open ? null : s.id();
            }
            if (open) {
                float py = bottom + 12;
                float ph = Controls.picker(g, id + ".picker", picker, x, py, w, c.color(), c.allowAlpha(), col -> Controls.setColor(c, col));
                py += ph + 12;
                {
                    Type.BODY_MEDIUM.drawMid(g.ctx, "Follow the accent colour", x, py + 12, Colors.withAlpha(Tokens.textSecondary(), a));
                    boolean sync = Controls.toggle(g, id + ".sync", right - Tokens.TOGGLE_W, py + 2, c.syncTheme());
                    if (sync != c.syncTheme()) {
                        c.setSyncTheme(sync);
                        picker.sync(c.color());
                    }
                    py += 30;
                }
                Paint.hairline(g.ctx, x, py + 6, w, a);
                return py + 8;
            }
        } else if (s instanceof KeySetting k) {
            Controls.keyField(g, id, right, mid, k.display(), k.keybind().isBound(), false, c -> {
                if (c.cancelled()) {
                    return;
                }
                if (c.cleared()) {
                    k.clear();
                } else {
                    k.setKey(c.type(), c.code());
                }
            }, k::clear);
        } else if (s instanceof StringSetting str) {
            float fw = Math.min(220, w * 0.48f);
            Controls.textBox(g, id, right - fw, mid - 15, fw, 30, str.get(), "", str.maxLength(), null, str::set, str::set);
        }
        return bottom;
    }

    private float list(Gui g, String id, ListSetting list, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        int n = list.get().size();
        Type.ROW.draw(ctx, list.name(), x, y + 11, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.BODY.drawRight(ctx, n == 0 ? "Empty" : n + (n == 1 ? " entry" : " entries"), x + w, y + 19,
                Colors.withAlpha(Tokens.textMuted(), a));
        y += 34;
        if (!list.description().isEmpty()) {
            for (String line : wrap(Type.BODY, list.description(), w)) {
                Type.BODY.draw(ctx, line, x, y, Colors.withAlpha(Tokens.textMuted(), a));
                y += 16;
            }
            y += 4;
        }
        String removed = null;
        for (String entry : list.get()) {
            float eh = 30;
            boolean over = g.hover(x, y, w, eh);
            float hov = g.hoverFade(id + ".e." + entry, over);
            Paint.fill(ctx, x, y, w, eh, 9, Colors.withAlpha(0xFFFFFFFF, (0.04f + 0.03f * hov) * a));
            Type.BODY_MEDIUM.drawMid(ctx, Type.BODY_MEDIUM.fit(list.display(entry), w - 50), x + 12, y + eh / 2f,
                    Colors.withAlpha(Tokens.textPrimary(), a));
            float bx = x + w - 26;
            boolean bo = g.hover(bx - 2, y + 4, 22, 22);
            Paint.icon(ctx, Icon.CLOSE, bx + 3, y + eh / 2f - 6, 12, Colors.withAlpha(bo ? Tokens.DANGER : Tokens.textMuted(), a));
            if (g.click(bx - 2, y + 4, 22, 22)) {
                UiSounds.click(0.9f);
                removed = entry;
            }
            y += eh + 6;
        }
        if (removed != null) {
            list.remove(removed);
        }
        String fid = id + ".add";
        float bw = 74;
        boolean[] submit = {false};
        Controls.textBox(g, fid, x, y, w - bw - 8, 32, drafts.getOrDefault(fid, ""), list.placeholder(), list.maxLength(), Icon.PLUS,
                v -> drafts.put(fid, v), v -> {
                    drafts.put(fid, v);
                    submit[0] = true;
                });
        if (Controls.button(g, fid + ".btn", x + w - bw, y, bw, 32, "Add", null, Controls.Style.ACCENT)) {
            submit[0] = true;
        }
        if (submit[0]) {
            String text = drafts.getOrDefault(fid, "");
            if (!text.isBlank()) {
                if (list.add(text)) {
                    drafts.put(fid, "");
                    g.setText(fid, "");
                } else if (list.normalize(text) == null) {
                    Aqua.notifications().warn(list.name(), "\"" + text.strip() + "\" is not valid here");
                } else if (list.contains(list.normalize(text))) {
                    Aqua.notifications().info(list.name(), "Already in the list");
                } else {
                    Aqua.notifications().warn(list.name(), "The list is full");
                }
            }
        }
        y += 44;
        Paint.hairline(ctx, x, y, w, a);
        return y + 2;
    }


    static List<String> wrap(Type t, String text, float width) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : dev.aqua.client.render.font.Tr.t(text).split(" ")) {
            String trial = line.isEmpty() ? word : line + " " + word;
            if (t.width(trial) > width && !line.isEmpty()) {
                out.add(line.toString());
                line.setLength(0);
                line.append(word);
            } else {
                line.setLength(0);
                line.append(trial);
            }
        }
        if (!line.isEmpty()) {
            out.add(line.toString());
        }
        return out;
    }
}
