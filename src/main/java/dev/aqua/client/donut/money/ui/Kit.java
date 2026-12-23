package dev.aqua.client.donut.money.ui;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.donut.money.fx.MoneyGlass;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector2f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The controls of the money pages, drawn and asked in one go: each frame a page draws a button and
 * learns whether it was pressed. A click is used up by the first control that takes it, so one
 * click can never do two things.
 */
public final class Kit {
    public static final int TEXT = 0xFFF3F6FB, SOFT = 0xFFB6BFCC, FAINT = 0xFF8791A1;

    public enum Style { MAIN, PLAIN, DANGER, QUIET }

    public DrawContext ctx;
    public float mx, my;
    private boolean click, down;
    private float wheel;
    private boolean clickQueued;
    private float wheelQueued;
    private final List<KeyInput> keys = new ArrayList<>(), keysNow = new ArrayList<>();
    private final List<CharInput> chars = new ArrayList<>(), charsNow = new ArrayList<>();
    @Nullable private String focus;
    private boolean all;
    private int caret;
    private boolean focusSeen;
    private final Map<String, Spring> springs = new HashMap<>();
    private final Map<String, Float> scrolls = new HashMap<>();
    private final ArrayDeque<float[]> clips = new ArrayDeque<>();
    private float clipX0, clipY0, clipX1, clipY1;
    private final ArrayDeque<float[]> scrollStack = new ArrayDeque<>();
    /** Where each control was drawn last, in interface units: used by the in-game tests to click for real. */
    private final Map<String, float[]> places = new HashMap<>();
    private final Map<String, float[]> placing = new HashMap<>();

    // ------------------------------------------------------------------ frame

    public void begin(DrawContext c, float x, float y) {
        ctx = c;
        mx = x;
        my = y;
        click = clickQueued;
        clickQueued = false;
        wheel = wheelQueued;
        wheelQueued = 0;
        keysNow.clear();
        keysNow.addAll(keys);
        keys.clear();
        charsNow.clear();
        charsNow.addAll(chars);
        chars.clear();
        focusSeen = false;
        clips.clear();
        scrollStack.clear();
        clipX0 = clipY0 = -1e6f;
        clipX1 = clipY1 = 1e6f;
        placing.clear();
    }

    public void end() {
        places.clear();
        places.putAll(placing);
        if (click || !focusSeen) {
            // A click beside every field, or a field that is gone, ends typing.
            focus = null;
        }
        click = false;
    }

    public void press() {
        clickQueued = true;
        down = true;
    }

    public void release() {
        down = false;
    }

    public void scroll(float amount) {
        wheelQueued += amount;
    }

    /** True if a text field is being typed in, which then owns the keyboard. */
    public boolean typing() {
        return focus != null;
    }

    public void stopTyping() {
        focus = null;
    }

    public void key(KeyInput k) {
        if (keys.size() < 64) {
            keys.add(k);
        }
    }

    public void type(CharInput c) {
        if (chars.size() < 256) {
            chars.add(c);
        }
    }

    /** Where a control is: {x, y, w, h} in interface units, or null if it is not showing. */
    @Nullable
    public float[] place(String id) {
        return places.get(id);
    }

    private void note(String id, float x, float y, float w, float h) {
        // Only what can be seen can be clicked.
        float x0 = Math.max(x, clipX0), y0 = Math.max(y, clipY0), x1 = Math.min(x + w, clipX1), y1 = Math.min(y + h, clipY1);
        if (x1 - x0 < 2 || y1 - y0 < 2) {
            return;
        }
        Vector2f a = ctx.getMatrices().transformPosition(x0, y0, new Vector2f()), b = ctx.getMatrices().transformPosition(x1, y1, new Vector2f());
        placing.put(id, new float[]{a.x, a.y, b.x - a.x, b.y - a.y});
    }

    public boolean over(float x, float y, float w, float h) {
        return mx >= x && my >= y && mx < x + w && my < y + h && mx >= clipX0 && my >= clipY0 && mx < clipX1 && my < clipY1;
    }

    /** Takes the click if it is in this area. */
    public boolean take(String id, float x, float y, float w, float h) {
        note(id, x, y, w, h);
        if (click && over(x, y, w, h)) {
            click = false;
            focus = null;
            return true;
        }
        return false;
    }

    public float spring(String id, float target) {
        Spring s = springs.computeIfAbsent(id, k -> new Spring(target, Motion.SNAPPY));
        return Motion.reduced() ? target : s.target(target).get();
    }

    // ------------------------------------------------------------------ scrolling

    /** Starts a scrolling area; draw the content at its normal place. Returns the y the content starts at. */
    public float beginScroll(String id, float x, float y, float w, float h, float content) {
        float max = Math.max(0, content - h), at = Math.min(max, scrolls.getOrDefault(id, 0f));
        if (wheel != 0 && over(x, y, w, h)) {
            at = Math.max(0, Math.min(max, at - wheel * 54));
            wheel = 0;
        }
        scrolls.put(id, at);
        float shown = Math.round(spring(id + "~s", at));
        shown = Math.max(0, Math.min(max, shown));
        clips.push(new float[]{clipX0, clipY0, clipX1, clipY1});
        clipX0 = Math.max(clipX0, x);
        clipY0 = Math.max(clipY0, y);
        clipX1 = Math.min(clipX1, x + w);
        clipY1 = Math.min(clipY1, y + h);
        R2D.pushClip(ctx, x, y, w, h);
        scrollStack.push(new float[]{x, y, w, h, content, shown});
        return y - shown;
    }

    public void endScroll() {
        float[] s = scrollStack.pop();
        R2D.popClip(ctx);
        float[] c = clips.pop();
        clipX0 = c[0];
        clipY0 = c[1];
        clipX1 = c[2];
        clipY1 = c[3];
        if (s[4] > s[3] + 1) {
            float bar = Math.max(28, s[3] * s[3] / s[4]), y = s[1] + (s[3] - bar) * s[5] / (s[4] - s[3]);
            Paint.fill(ctx, s[0] + s[2] - 5, y, 4, bar, 2, 0x4DFFFFFF);
        }
    }

    // ------------------------------------------------------------------ text

    public static float width(String s, float size, Weight w) {
        return AquaFont.width(s, size, w);
    }

    /** Text centred vertically on {@code cy}. */
    public float text(String s, float x, float cy, float size, Weight w, int color) {
        return R2D.textMid(ctx, s, x, cy, size, w, color);
    }

    public void textRight(String s, float right, float cy, float size, Weight w, int color) {
        R2D.textRight(ctx, s, right, cy, size, w, color);
    }

    public void textCentre(String s, float cx, float cy, float size, Weight w, int color) {
        R2D.textCentered(ctx, s, cx, cy, size, w, color);
    }

    /** Text cut with an ellipsis to fit. */
    public float fit(String s, float x, float cy, float max, float size, Weight w, int color) {
        return text(AquaFont.ellipsize(s, max, size, w), x, cy, size, w, color);
    }

    /** Wrapped text from the top; returns the height used. */
    public float wrap(String s, float x, float y, float max, float size, int color) {
        float line = size * 1.42f;
        int n = 0;
        StringBuilder row = new StringBuilder();
        for (String word : s.split(" ")) {
            String next = row.isEmpty() ? word : row + " " + word;
            if (!row.isEmpty() && width(next, size, Weight.REGULAR) > max) {
                text(row.toString(), x, y + line * (n++ + 0.5f), size, Weight.REGULAR, color);
                row.setLength(0);
                row.append(word);
            } else {
                row.setLength(0);
                row.append(next);
            }
        }
        if (!row.isEmpty()) {
            text(row.toString(), x, y + line * (n++ + 0.5f), size, Weight.REGULAR, color);
        }
        return n * line;
    }

    public void group(float x, float y, float w, float h) {
        MoneyGlass.sheet(ctx, x, y, w, h, 14, 1f, 0f);
    }

    public void rule(float x, float y, float w) {
        Paint.fill(ctx, x, y, w, 1, 0, 0x14FFFFFF);
    }

    // ------------------------------------------------------------------ controls

    public boolean button(String id, String label, @Nullable Icon icon, float x, float y, float w, float h, Style style, boolean enabled) {
        boolean over = enabled && over(x, y, w, h);
        float hov = spring(id + "~h", over ? 1 : 0), a = enabled ? 1f : 0.42f, r = Math.min(h / 2f, 11);
        int ink = TEXT;
        switch (style) {
            case MAIN -> {
                int c = Tokens.accent();
                if (enabled) {
                    Paint.glow(ctx, x, y, w, h, r, 10 + 5 * hov, Colors.withAlpha(c, 0.18f + 0.12f * hov));
                }
                Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.brighten(c, 0.10f + 0.10f * hov), a), Colors.withAlpha(Colors.darken(c, 0.08f), a));
                R2D.outlineGradientV(ctx, x, y, w, h, r, 1f, R2D.ALL, Colors.withAlpha(0xFFFFFFFF, 0.42f * a), Colors.withAlpha(0xFFFFFFFF, 0.06f * a));
                ink = Tokens.onAccent();
            }
            case DANGER -> {
                Paint.fill(ctx, x, y, w, h, r, Colors.withAlpha(Tokens.DANGER, (0.16f + 0.14f * hov) * a));
                Paint.border(ctx, x, y, w, h, r, 1f, Colors.withAlpha(Tokens.DANGER, 0.45f * a));
                ink = 0xFFFFD5DC;
            }
            case PLAIN -> MoneyGlass.sheet(ctx, x, y, w, h, r, 1.4f * a, hov * 1.2f);
            case QUIET -> {
                if (hov > 0.01f) {
                    Paint.fill(ctx, x, y, w, h, r, Colors.withAlpha(0xFFFFFFFF, 0.08f * hov));
                }
                ink = Colors.lerp(SOFT, TEXT, hov);
            }
        }
        float size = h < 30 ? 13 : 14.5f, is = size + 3;
        float room = w - 14 - (icon != null ? is + 7 : 0);
        String s = label.isEmpty() ? "" : AquaFont.ellipsize(label, room, size, Weight.SEMIBOLD);
        float tw = label.isEmpty() ? 0 : width(s, size, Weight.SEMIBOLD), full = tw + (icon != null ? is + (label.isEmpty() ? 0 : 7) : 0);
        float tx = x + (w - full) / 2f;
        if (icon != null) {
            Paint.icon(ctx, icon, tx, y + h / 2f - is / 2f, is, Colors.withAlpha(ink, a));
            tx += is + 7;
        }
        text(s, tx, y + h / 2f, size, Weight.SEMIBOLD, Colors.withAlpha(ink, a));
        note(id, x, y, w, h);
        if (enabled && click && over) {
            click = false;
            focus = null;
            UiSounds.click(1f);
            return true;
        }
        return false;
    }

    /** A small choice; the chosen one is lit. */
    public boolean chip(String id, String label, float x, float y, float w, float h, boolean chosen) {
        float hov = spring(id + "~h", over(x, y, w, h) ? 1 : 0), on = spring(id + "~o", chosen ? 1 : 0), r = Math.min(h / 2f, 11);
        MoneyGlass.sheet(ctx, x, y, w, h, r, 1.2f, hov);
        if (on > 0.01f) {
            Paint.fill(ctx, x, y, w, h, r, Colors.withAlpha(Tokens.accent(), 0.55f * on));
            Paint.border(ctx, x, y, w, h, r, 1f, Colors.withAlpha(0xFFFFFFFF, 0.35f * on));
        }
        textCentre(AquaFont.ellipsize(label, w - 10, 14, Weight.SEMIBOLD), x + w / 2f, y + h / 2f, 14, Weight.SEMIBOLD, Colors.lerp(SOFT, TEXT, Math.max(on, hov)));
        if (take(id, x, y, w, h)) {
            UiSounds.click(1.1f);
            return true;
        }
        return false;
    }

    /** One of several words in a shared track; returns the chosen index. */
    public int segments(String id, String[] names, int chosen, float x, float y, float w, float h) {
        Paint.fill(ctx, x, y, w, h, h / 2f, 0x38000000);
        Paint.border(ctx, x, y, w, h, h / 2f, 1f, 0x1FFFFFFF);
        float cell = w / names.length, at = spring(id + "~x", chosen);
        Paint.fill(ctx, x + 3 + at * cell, y + 3, cell - 6, h - 6, h / 2f - 3, 0x33FFFFFF);
        Paint.borderV(ctx, x + 3 + at * cell, y + 3, cell - 6, h - 6, h / 2f - 3, 1f, 0x59FFFFFF, 0x14FFFFFF);
        for (int i = 0; i < names.length; i++) {
            textCentre(AquaFont.ellipsize(names[i], cell - 10, 13.5f, Weight.SEMIBOLD), x + cell * (i + 0.5f), y + h / 2f, 13.5f, Weight.SEMIBOLD, i == chosen ? TEXT : SOFT);
            if (take(id + "." + i, x + cell * i, y, cell, h) && i != chosen) {
                UiSounds.click(1.1f);
                chosen = i;
            }
        }
        return chosen;
    }

    /** A switch, 46 x 26; true when it was pressed. */
    public boolean toggle(String id, float x, float y, boolean on) {
        float t = spring(id + "~t", on ? 1 : 0), w = 46, h = 26;
        Paint.fill(ctx, x, y, w, h, h / 2f, Colors.lerp(0x40FFFFFF, Tokens.accent(), Math.max(0, Math.min(1, t))));
        Paint.borderV(ctx, x, y, w, h, h / 2f, 1f, 0x40FFFFFF, 0x14FFFFFF);
        Paint.circle(ctx, x + 13 + t * 20, y + 13, 10, 0xFFFFFFFF);
        if (take(id, x - 6, y - 6, w + 12, h + 12)) {
            UiSounds.toggle(!on);
            return true;
        }
        return false;
    }

    /** A one-line text field; returns the text after this frame's typing. */
    public String field(String id, String value, String hint, int max, float x, float y, float w, float h, float size) {
        boolean over = over(x, y, w, h);
        note(id, x, y, w, h);
        if (click && over) {
            click = false;
            if (!id.equals(focus)) {
                focus = id;
                caret = value.length();
                // Typing replaces what was there, as in any other app's number box.
                all = !value.isEmpty();
            } else {
                all = false;
            }
        }
        boolean mine = id.equals(focus);
        if (mine) {
            focusSeen = true;
            value = edit(value, max);
        }
        float f = spring(id + "~f", mine ? 1 : 0), hov = spring(id + "~h", over ? 1 : 0);
        Paint.fill(ctx, x, y, w, h, 10, Colors.withAlpha(0xFF000000, 0.26f + 0.06f * f));
        Paint.border(ctx, x, y, w, h, 10, 1.2f, Colors.lerp(Colors.withAlpha(0xFFFFFFFF, 0.13f + 0.10f * hov), Tokens.accent(), f));
        float pad = 12, room = w - pad * 2, cy = y + h / 2f;
        R2D.pushClip(ctx, x + 4, y, w - 8, h);
        if (value.isEmpty()) {
            text(AquaFont.ellipsize(hint, room, size, Weight.REGULAR), x + pad, cy, size, Weight.REGULAR, FAINT);
        }
        float cx = mine ? width(value.substring(0, Math.min(caret, value.length())), size, Weight.MEDIUM) : 0;
        float shift = mine ? Math.max(0, cx - room) : 0;
        if (mine && all && !value.isEmpty()) {
            Paint.fill(ctx, x + pad - 2 - shift, cy - size * 0.72f, width(value, size, Weight.MEDIUM) + 4, size * 1.44f, 4, Colors.withAlpha(Tokens.accent(), 0.45f));
        }
        text(mine ? value : AquaFont.ellipsize(value, room, size, Weight.MEDIUM), x + pad - shift, cy, size, Weight.MEDIUM, TEXT);
        if (mine && !all && System.currentTimeMillis() / 530 % 2 == 0) {
            Paint.fill(ctx, x + pad + cx - shift, cy - size * 0.62f, 1.6f, size * 1.24f, 0.8f, TEXT);
        }
        R2D.popClip(ctx);
        return value;
    }

    private String edit(String value, int max) {
        StringBuilder s = new StringBuilder(value);
        caret = Math.max(0, Math.min(caret, s.length()));
        for (CharInput c : charsNow) {
            if (c.codepoint() >= 32 && c.codepoint() != 127) {
                insert(s, c.asString(), max);
            }
        }
        for (KeyInput k : keysNow) {
            if (k.isSelectAll()) {
                all = true;
                caret = s.length();
                continue;
            }
            if (k.isPaste()) {
                insert(s, MinecraftClient.getInstance().keyboard.getClipboard().replaceAll("\\p{Cntrl}", ""), max);
                continue;
            }
            switch (k.key()) {
                case GLFW.GLFW_KEY_BACKSPACE -> {
                    if (all) {
                        s.setLength(0);
                        caret = 0;
                    } else if (caret > 0) {
                        s.deleteCharAt(--caret);
                    }
                    all = false;
                }
                case GLFW.GLFW_KEY_DELETE -> {
                    if (all) {
                        s.setLength(0);
                        caret = 0;
                    } else if (caret < s.length()) {
                        s.deleteCharAt(caret);
                    }
                    all = false;
                }
                case GLFW.GLFW_KEY_LEFT -> {
                    caret = all ? 0 : Math.max(0, caret - 1);
                    all = false;
                }
                case GLFW.GLFW_KEY_RIGHT -> {
                    caret = all ? s.length() : Math.min(s.length(), caret + 1);
                    all = false;
                }
                case GLFW.GLFW_KEY_HOME -> {
                    caret = 0;
                    all = false;
                }
                case GLFW.GLFW_KEY_END -> {
                    caret = s.length();
                    all = false;
                }
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> focus = null;
                default -> {
                }
            }
        }
        charsNow.clear();
        keysNow.clear();
        return s.toString();
    }

    private void insert(StringBuilder s, String text, int max) {
        if (all) {
            s.setLength(0);
            caret = 0;
            all = false;
        }
        String t = text.substring(0, Math.max(0, Math.min(text.length(), max - s.length())));
        s.insert(caret, t);
        caret += t.length();
    }

    /** A slider without a label; returns the value after dragging. */
    public float slider(String id, float v, float min, float max, float step, float x, float cy, float w) {
        boolean over = over(x - 8, cy - 14, w + 16, 28);
        note(id, x, cy - 14, w, 28);
        if (click && over) {
            click = false;
            focus = null;
            drag = id;
        }
        if (!down) {
            drag = null;
        }
        if (id.equals(drag)) {
            float t = Math.max(0, Math.min(1, (mx - x) / w));
            v = Math.round((min + (max - min) * t) / step) * step;
        }
        float t = Math.max(0, Math.min(1, (v - min) / (max - min)));
        Paint.fill(ctx, x, cy - 2.5f, w, 5, 2.5f, 0x2EFFFFFF);
        Paint.fill(ctx, x, cy - 2.5f, Math.max(5, w * t), 5, 2.5f, Tokens.accent());
        Paint.circle(ctx, x + w * t, cy, 8 + spring(id + "~h", over || id.equals(drag) ? 1.5f : 0), 0xFFFFFFFF);
        return v;
    }

    @Nullable private String drag;
}
