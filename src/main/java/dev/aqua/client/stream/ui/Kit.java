package dev.aqua.client.stream.ui;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.gui.UiSounds;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.IntConsumer;

/**
 * The controls of the giveaway windows: drawn each frame, remembering where they were for the next
 * click. Everything is in the window's own units, so it looks the same at every size and GUI scale.
 */
public final class Kit {
    public static final int TEXT = 0xFFFFFFFF, SOFT = 0xFFD3DCE7, DIM = 0xFFA9B7C7, RED = 0xFFFF6B5E, GREEN = 0xFF4FD58A, AMBER = 0xFFFFC24A;

    private record Zone(float x, float y, float w, float h, @Nullable Runnable click, @Nullable DoubleConsumer drag, @Nullable String field) {
        boolean has(float px, float py) {
            return px >= x && py >= y && px < x + w && py < y + h;
        }
    }

    private static final class Field {
        String id;
        StringBuilder text;
        int caret, anchor;
        int max;
        boolean secret;
        Consumer<String> commit;
        @Nullable Consumer<String> live;
        long blink = System.currentTimeMillis();
        boolean seen;
        float textX, size, shift;
    }

    public DrawContext ctx;
    public float mx, my, alpha = 1;
    private List<Zone> zones = new ArrayList<>(), building = new ArrayList<>();
    private final Map<String, Spring> springs = new HashMap<>();
    private final Map<String, float[]> scrolls = new HashMap<>();
    private final Map<String, float[]> scrollBoxes = new HashMap<>();
    private final ArrayList<float[]> clips = new ArrayList<>();
    private final Map<String, float[]> places = new HashMap<>();
    @Nullable private Zone dragging;
    @Nullable private Field field;
    @Nullable private String tip;

    public void begin(DrawContext c, float mouseX, float mouseY) {
        ctx = c;
        mx = mouseX;
        my = mouseY;
        building = new ArrayList<>(zones.size() + 8);
        clips.clear();
        scrollBoxes.clear();
        places.clear();
        tip = null;
        if (field != null) {
            field.seen = false;
        }
    }

    public void end() {
        zones = building;
        if (field != null && !field.seen) {
            // The page with the field was left.
            Field f = field;
            field = null;
            f.commit.accept(f.text.toString());
        }
        if (tip != null) {
            float w = R2D.width(tip, 12.5f, Weight.MEDIUM) + 20;
            float x = Math.max(4, mx - w / 2), y = my - 34;
            Glass.popup(ctx, x, y, w, 25, 9, alpha);
            R2D.textMid(ctx, tip, x + 10, y + 12.5f, 12.5f, Weight.MEDIUM, a(TEXT));
        }
    }

    public int a(int color) {
        return Colors.fade(color, alpha);
    }

    /** The middle of a named control from the last frame, or null (used by the in-game tests to click it). */
    @Nullable
    public float[] place(String id) {
        return places.get(id);
    }

    private void placed(String id, float x, float y, float w, float h) {
        places.put(id, new float[]{x + w / 2, y + h / 2, w, h});
    }

    // ------------------------------------------------------------------ mouse

    public boolean hover(float x, float y, float w, float h) {
        if (mx < x || my < y || mx >= x + w || my >= y + h || dragging != null) {
            return false;
        }
        for (float[] c : clips) {
            if (mx < c[0] || my < c[1] || mx >= c[0] + c[2] || my >= c[1] + c[3]) {
                return false;
            }
        }
        return true;
    }

    private void add(Zone z) {
        float x0 = z.x, y0 = z.y, x1 = z.x + z.w, y1 = z.y + z.h;
        for (float[] c : clips) {
            x0 = Math.max(x0, c[0]);
            y0 = Math.max(y0, c[1]);
            x1 = Math.min(x1, c[0] + c[2]);
            y1 = Math.min(y1, c[1] + c[3]);
        }
        if (x1 > x0 && y1 > y0) {
            building.add(new Zone(x0, y0, x1 - x0, y1 - y0, z.click, z.drag, z.field));
        }
    }

    public void zone(float x, float y, float w, float h, Runnable click) {
        add(new Zone(x, y, w, h, click, null, null));
    }

    public boolean click(float x, float y) {
        for (int i = zones.size() - 1; i >= 0; i--) {
            Zone z = zones.get(i);
            if (z.has(x, y)) {
                if (z.field == null) {
                    blur(true);
                }
                if (z.drag != null) {
                    dragging = z;
                    z.drag.accept(x);
                } else if (z.click != null) {
                    if (z.field == null) {
                        UiSounds.click(1.1f);
                    }
                    z.click.run();
                    if (z.field != null) {
                        caretAt(x);
                    }
                }
                return true;
            }
        }
        blur(true);
        return false;
    }

    public void drag(float x) {
        if (dragging != null && dragging.drag != null) {
            dragging.drag.accept(x);
        }
    }

    public void release() {
        dragging = null;
    }

    public boolean scroll(float x, float y, float amount) {
        String best = null;
        for (var e : scrollBoxes.entrySet()) {
            float[] b = e.getValue();
            if (x >= b[0] && y >= b[1] && x < b[0] + b[2] && y < b[1] + b[3] && b[4] > 0) {
                best = e.getKey();
            }
        }
        if (best == null) {
            return false;
        }
        float[] s = scrolls.get(best);
        s[0] = Math.max(0, Math.min(scrollBoxes.get(best)[4], s[0] - amount * 46));
        return true;
    }

    // ------------------------------------------------------------------ movement

    /** A value that glides to {@code target}, remembered under {@code id}. */
    public float glide(String id, float target, Motion m) {
        return springs.computeIfAbsent(id, k -> new Spring(target, m)).target(target).get();
    }

    private float on(String id, boolean on) {
        return Anim.clamp01(glide(id, on ? 1 : 0, Motion.SNAPPY));
    }

    // ------------------------------------------------------------------ clipping and scrolling

    public void clip(float x, float y, float w, float h) {
        clips.add(new float[]{x, y, w, h});
        R2D.pushClip(ctx, x, y, w, h);
    }

    public void unclip() {
        clips.remove(clips.size() - 1);
        R2D.popClip(ctx);
    }

    /** Starts a scrolling area and returns how far its content is moved up. End it with {@link #endScroll}. */
    public float scrollArea(String id, float x, float y, float w, float h, float content) {
        float max = Math.max(0, content - h);
        float[] s = scrolls.computeIfAbsent(id, k -> new float[1]);
        s[0] = Math.max(0, Math.min(max, s[0]));
        scrollBoxes.put(id, new float[]{x, y, w, h, max});
        float at = Math.max(-6, Math.min(max + 6, glide("scroll." + id, s[0], Motion.STANDARD)));
        if (max > 1) {
            float bar = Math.max(26, h * h / content), by = y + (h - bar) * Math.min(1, Math.max(0, at / max));
            float seen = on("scrollbar." + id, hover(x, y, w, h));
            R2D.round(ctx, x + w - 4, by, 3, bar, 1.5f, a(Colors.withAlpha(0xFFFFFF, 0.12f + 0.22f * seen)));
        }
        clip(x, y, w, h);
        return at;
    }

    public void endScroll() {
        unclip();
    }

    public void scrollTo(String id, float v) {
        scrolls.computeIfAbsent(id, k -> new float[1])[0] = v;
    }

    // ------------------------------------------------------------------ text

    public float text(String s, float x, float cy, float size, Weight w, int color) {
        return R2D.textMid(ctx, s, x, cy, size, w, a(color));
    }

    /** Text cut with "…" to fit {@code max}. */
    public float cut(String s, float x, float cy, float size, Weight w, int color, float max) {
        return R2D.textMid(ctx, AquaFont.ellipsize(s, max, size, w), x, cy, size, w, a(color));
    }

    public void right(String s, float right, float cy, float size, Weight w, int color) {
        R2D.textRight(ctx, s, right, cy, size, w, a(color));
    }

    public void centre(String s, float cx, float cy, float size, Weight w, int color) {
        R2D.textCentered(ctx, s, cx, cy, size, w, a(color));
    }

    /** Text over as many lines as needed; returns the height used. */
    public float wrapped(String s, float x, float y, float max, float size, Weight w, int color) {
        float line = size * 1.42f, cy = y + line / 2;
        StringBuilder b = new StringBuilder();
        float used = 0;
        for (String word : s.split(" ")) {
            String next = b.isEmpty() ? word : b + " " + word;
            if (!b.isEmpty() && R2D.width(next, size, w) > max) {
                text(b.toString(), x, cy, size, w, color);
                cy += line;
                used += line;
                b.setLength(0);
                b.append(word);
            } else {
                b.setLength(0);
                b.append(next);
            }
        }
        if (!b.isEmpty()) {
            cut(b.toString(), x, cy, size, w, color, max);
            used += line;
        }
        return used;
    }

    public void tip(String s, float x, float y, float w, float h) {
        if (hover(x, y, w, h)) {
            tip = s;
        }
    }

    // ------------------------------------------------------------------ controls

    public enum Look { PRIMARY, NORMAL, DANGER, PLAIN }

    public float buttonWidth(String label, @Nullable Icon icon) {
        return (label.isEmpty() ? 0 : R2D.width(label, 13.5f, Weight.SEMIBOLD)) + (icon != null ? (label.isEmpty() ? 16 : 23) : 0) + (label.isEmpty() ? 16 : 28);
    }

    /** A button of its natural width; returns that width. */
    public float button(String id, float x, float y, float h, String label, @Nullable Icon icon, Look look, boolean enabled, Runnable click) {
        float w = buttonWidth(label, icon);
        button(id, x, y, w, h, label, icon, look, enabled, click);
        return w;
    }

    public void button(String id, float x, float y, float w, float h, String label, @Nullable Icon icon, Look look, boolean enabled, Runnable click) {
        placed(id, x, y, w, h);
        float hv = on("hover." + id, enabled && hover(x, y, w, h));
        float al = alpha * (enabled ? 1 : 0.4f);
        int ink = look == Look.PRIMARY && enabled ? dev.aqua.client.design.Tokens.onAccent() : look == Look.DANGER ? 0xFFFF9A90 : TEXT;
        switch (look) {
            case PRIMARY -> Glass.accent(ctx, x, y, w, h, h / 2, al, hv);
            case PLAIN -> R2D.round(ctx, x, y, w, h, h / 2, Colors.withAlpha(0xFFFFFF, 0.12f * hv * al));
            default -> Glass.chip(ctx, x, y, w, h, h / 2, al, hv);
        }
        float tw = label.isEmpty() ? 0 : R2D.width(label, 13.5f, Weight.SEMIBOLD);
        float iw = icon != null ? 16 : 0, gap = icon != null && !label.isEmpty() ? 7 : 0;
        float tx = x + (w - tw - iw - gap) / 2;
        if (icon != null) {
            R2D.icon(ctx, icon, tx, y + h / 2 - 8, 16, Colors.fade(ink, al));
        }
        if (!label.isEmpty()) {
            R2D.textMid(ctx, label, tx + iw + gap, y + h / 2, 13.5f, Weight.SEMIBOLD, Colors.fade(ink, al));
        }
        if (enabled) {
            zone(x, y, w, h, click);
        }
    }

    public static final float TOGGLE_W = 42, TOGGLE_H = 25;

    public void toggle(String id, float x, float cy, boolean on, Runnable click) {
        float y = cy - TOGGLE_H / 2;
        placed(id, x, y, TOGGLE_W, TOGGLE_H);
        float k = Anim.clamp01(glide("toggle." + id, on ? 1 : 0, Motion.SNAPPY));
        float hv = on("hover." + id, hover(x, y, TOGGLE_W, TOGGLE_H));
        R2D.round(ctx, x, y, TOGGLE_W, TOGGLE_H, TOGGLE_H / 2, a(Colors.lerp(Colors.withAlpha(0xFFFFFF, 0.18f + 0.06f * hv), Aqua.theme().accent(), k)));
        float r = TOGGLE_H / 2 - 2.5f, cx = x + TOGGLE_H / 2 + (TOGGLE_W - TOGGLE_H) * k;
        R2D.shadow(ctx, cx - r, cy - r + 1, r * 2, r * 2, r, 4, a(0x50000000));
        R2D.circle(ctx, cx, cy, r, a(0xFFFFFFFF));
        zone(x - 4, y - 4, TOGGLE_W + 8, TOGGLE_H + 8, () -> {
            UiSounds.toggle(!on);
            click.run();
        });
    }

    public void slider(String id, float x, float cy, float w, float frac, DoubleConsumer set) {
        placed(id, x, cy - 10, w, 20);
        float hv = on("hover." + id, hover(x, cy - 11, w, 22) || dragging != null && Math.abs(dragging.y - (cy - 11)) < 1 && Math.abs(dragging.x - (x - 8)) < 1);
        float k = Anim.clamp01(frac), kx = x + 8 + (w - 16) * k;
        R2D.round(ctx, x, cy - 2.5f, w, 5, 2.5f, a(0x36FFFFFF));
        R2D.round(ctx, x, cy - 2.5f, Math.max(5, kx - x), 5, 2.5f, a(Aqua.theme().accent()));
        float r = 8.5f + hv;
        R2D.shadow(ctx, kx - r, cy - r + 1, r * 2, r * 2, r, 5, a(0x50000000));
        R2D.circle(ctx, kx, cy, r, a(0xFFFFFFFF));
        add(new Zone(x - 8, cy - 11, w + 16, 22, null, px -> set.accept(Anim.clamp01((float) (px - x - 8) / (w - 16))), null));
    }

    /** A row of choices with a sliding highlight. */
    public void segments(String id, float x, float y, float w, float h, String[] names, int selected, IntConsumer pick) {
        Glass.well(ctx, x, y, w, h, h / 2, alpha, 0, 0);
        float each = (w - 4) / names.length;
        float at = glide("seg." + id, selected, Motion.SNAPPY);
        R2D.round(ctx, x + 2 + each * at, y + 2, each, h - 4, h / 2 - 2, a(0x3DFFFFFF));
        R2D.outlineGradientV(ctx, x + 2 + each * at, y + 2, each, h - 4, h / 2 - 2, 0.6f, R2D.ALL, a(0x66FFFFFF), a(0x12FFFFFF));
        for (int i = 0; i < names.length; i++) {
            float sx = x + 2 + each * i;
            int k = i;
            placed(id + "." + i, sx, y, each, h);
            boolean hv = hover(sx, y, each, h);
            float size = Math.min(13f, 13f * (each - 10) / Math.max(1, R2D.width(names[i], 13f, Weight.SEMIBOLD)));
            centre(names[i], sx + each / 2, y + h / 2, size, Weight.SEMIBOLD, i == selected ? TEXT : hv ? SOFT : DIM);
            zone(sx, y, each, h, () -> pick.accept(k));
        }
    }

    // ------------------------------------------------------------------ text fields

    public void field(String id, float x, float y, float w, float h, String value, String hint, int max, Consumer<String> commit) {
        field(id, x, y, w, h, value, hint, max, false, null, commit);
    }

    /** {@code secret} text is shown as dots while typing; {@code live} hears every change (for searches). */
    public void field(String id, float x, float y, float w, float h, String value, String hint, int max, boolean secret, @Nullable Consumer<String> live,
                      Consumer<String> commit) {
        placed(id, x, y, w, h);
        Field f = field != null && field.id.equals(id) ? field : null;
        float focus = on("focus." + id, f != null);
        Glass.well(ctx, x, y, w, h, Math.min(10, h / 2), alpha, on("hover." + id, hover(x, y, w, h)), focus);
        float size = 13.5f, pad = 11, cy = y + h / 2, room = w - pad * 2;
        clip(x + pad - 2, y, room + 4, h);
        if (f != null) {
            f.seen = true;
            f.commit = commit;
            f.live = live;
            String shown = secret ? "\u2022".repeat(f.text.length()) : f.text.toString();
            float caretX = R2D.width(shown.substring(0, f.caret), size, Weight.MEDIUM), all = R2D.width(shown, size, Weight.MEDIUM);
            f.shift = Math.max(Math.min(f.shift, caretX), caretX - room + 2);
            f.shift = Math.max(0, Math.min(f.shift, Math.max(0, all - room + 2)));
            f.textX = x + pad - f.shift;
            f.size = size;
            if (f.anchor != f.caret) {
                float s0 = R2D.width(shown.substring(0, Math.min(f.caret, f.anchor)), size, Weight.MEDIUM), s1 = R2D.width(shown.substring(0, Math.max(f.caret, f.anchor)), size, Weight.MEDIUM);
                R2D.round(ctx, f.textX + s0, cy - 9, s1 - s0, 18, 3, a(Colors.withAlpha(Aqua.theme().accent(), 0.45f)));
            }
            if (shown.isEmpty()) {
                text(hint, x + pad, cy, size, Weight.MEDIUM, 0xFF8E9CAD);
            }
            text(shown, f.textX, cy, size, Weight.MEDIUM, TEXT);
            if ((System.currentTimeMillis() - f.blink) % 1060 < 600) {
                R2D.rect(ctx, f.textX + caretX, cy - 8.5f, 1.4f, 17, a(TEXT));
            }
        } else if (value.isEmpty()) {
            cut(hint, x + pad, cy, size, Weight.MEDIUM, 0xFF8E9CAD, room);
        } else {
            cut(value, x + pad, cy, size, Weight.MEDIUM, TEXT, room);
        }
        unclip();
        add(new Zone(x, y, w, h, () -> {
            if (field == null || !field.id.equals(id)) {
                blur(true);
                Field n = new Field();
                n.id = id;
                n.text = new StringBuilder(secret ? "" : value);
                n.max = max;
                n.secret = secret;
                n.commit = commit;
                n.live = live;
                n.caret = n.anchor = n.text.length();
                n.textX = x + pad;
                n.size = size;
                n.seen = true;
                field = n;
            }
        }, null, id));
    }

    private void caretAt(float x) {
        if (field == null) {
            return;
        }
        String s = field.secret ? "\u2022".repeat(field.text.length()) : field.text.toString();
        int best = 0;
        float d = Float.MAX_VALUE;
        for (int i = 0; i <= s.length(); i++) {
            float e = Math.abs(field.textX + R2D.width(s.substring(0, i), field.size, Weight.MEDIUM) - x);
            if (e < d) {
                d = e;
                best = i;
            }
        }
        field.caret = field.anchor = best;
        field.blink = System.currentTimeMillis();
    }

    public boolean typing() {
        return field != null;
    }

    /** Leaves the text field, keeping what was typed or not. */
    public void blur(boolean keep) {
        Field f = field;
        field = null;
        // An untouched secret field stays as it was.
        if (f != null && keep && !(f.secret && f.text.isEmpty())) {
            f.commit.accept(f.text.toString());
        }
    }

    private void replace(String s) {
        Field f = field;
        int from = Math.min(f.caret, f.anchor), to = Math.max(f.caret, f.anchor);
        f.text.delete(from, to);
        String in = s.length() > f.max - f.text.length() ? s.substring(0, Math.max(0, f.max - f.text.length())) : s;
        f.text.insert(from, in);
        f.caret = f.anchor = from + in.length();
        f.blink = System.currentTimeMillis();
        if (f.live != null) {
            f.live.accept(f.text.toString());
        }
    }

    public boolean type(String s) {
        if (field == null) {
            return false;
        }
        replace(s.replaceAll("[\\p{Cntrl}\u00A7]", ""));
        return true;
    }

    /** True if the key was used by a text field. */
    public boolean key(KeyInput k) {
        Field f = field;
        if (f == null) {
            return false;
        }
        boolean ctrl = (k.modifiers() & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0, shift = (k.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;
        f.blink = System.currentTimeMillis();
        int n = f.text.length();
        switch (k.key()) {
            case GLFW.GLFW_KEY_ESCAPE -> blur(false);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_TAB -> blur(true);
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (f.caret == f.anchor && f.caret > 0) {
                    f.anchor = ctrl ? 0 : f.caret - 1;
                }
                replace("");
            }
            case GLFW.GLFW_KEY_DELETE -> {
                if (f.caret == f.anchor && f.caret < n) {
                    f.anchor = f.caret + 1;
                }
                replace("");
            }
            case GLFW.GLFW_KEY_LEFT -> move(f, ctrl ? 0 : f.caret - 1, shift);
            case GLFW.GLFW_KEY_RIGHT -> move(f, ctrl ? n : f.caret + 1, shift);
            case GLFW.GLFW_KEY_HOME -> move(f, 0, shift);
            case GLFW.GLFW_KEY_END -> move(f, n, shift);
            default -> {
                if (ctrl) {
                    var kb = MinecraftClient.getInstance().keyboard;
                    String sel = f.text.substring(Math.min(f.caret, f.anchor), Math.max(f.caret, f.anchor));
                    switch (k.key()) {
                        case GLFW.GLFW_KEY_A -> {
                            f.anchor = 0;
                            f.caret = n;
                        }
                        case GLFW.GLFW_KEY_V -> type(kb.getClipboard().strip());
                        case GLFW.GLFW_KEY_C, GLFW.GLFW_KEY_X -> {
                            // A key being typed is never copied out again.
                            if (!sel.isEmpty() && !f.secret) {
                                kb.setClipboard(sel);
                                if (k.key() == GLFW.GLFW_KEY_X) {
                                    replace("");
                                }
                            }
                        }
                        default -> {
                        }
                    }
                }
            }
        }
        return true;
    }

    private static void move(Field f, int to, boolean select) {
        f.caret = Math.max(0, Math.min(f.text.length(), to));
        if (!select) {
            f.anchor = f.caret;
        }
    }
}
