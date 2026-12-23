package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Keybind;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * The menu's reusable controls, drawn in logical pixels with {@link Gui} for input: toggle,
 * slider, stepper pill, buttons, keybind chip, text box, dropdown and the inline colour picker.
 * Each returns what the user did so the caller applies it to its setting.
 */
public final class Controls {
    private Controls() {}

    private static final int WHITE = 0xFFFFFFFF;

    public enum Style { GLASS, ACCENT, DANGER, QUIET }

    // ------------------------------------------------------------------ toggle

    /** A 36x20 switch at (x, y). Returns the new state. */
    public static boolean toggle(Gui g, String id, float x, float y, boolean on) {
        g.place(id, x, y, Tokens.TOGGLE_W, Tokens.TOGGLE_H);
        boolean over = g.hover(x - 4, y - 4, Tokens.TOGGLE_W + 8, Tokens.TOGGLE_H + 8);
        float hov = g.hoverFade(id, over);
        Paint.toggle(g.ctx, x, y, g.onSpring(id, on), hov, g.alpha);
        if (g.click(x - 4, y - 4, Tokens.TOGGLE_W + 8, Tokens.TOGGLE_H + 8)) {
            UiSounds.toggle(!on);
            return !on;
        }
        return on;
    }

    // ------------------------------------------------------------------ slider

    /** A slider for a number setting, centred on {@code cy}. Drag, click or scroll over it. */
    public static void slider(Gui g, String id, float x, float cy, float w, NumberSetting n) {
        float t = slider(g, id, x, cy, w, (float) n.normalized());
        if (t >= 0) {
            n.setNormalized(t);
        }
        float s = g.scrollIn(x - 8, cy - 12, w + 16, 24);
        if (s != 0 && !id.equals(g.active)) {
            n.set(n.get() + Math.signum(s) * n.step());
        }
    }

    /** A plain slider; returns the new 0..1 position while dragged, or -1. */
    public static float slider(Gui g, String id, float x, float cy, float w, float t) {
        boolean over = g.hover(x - 8, cy - 12, w + 16, 24);
        boolean dragging = g.drag(id, x - 8, cy - 12, w + 16, 24);
        float hov = g.hoverFade(id, over || dragging);
        Spring shown = g.spring(id + "#v", t, Motion.SNAPPY).target(t);
        Paint.slider(g.ctx, x, cy, w, dragging ? t : shown.get(), hov, g.alpha);
        if (dragging) {
            return Math.max(0f, Math.min(1f, (g.mx - x) / w));
        }
        return -1f;
    }

    // ------------------------------------------------------------------ stepper

    /**
     * A stepper pill "‹ Value ›" with position dots under the value. Returns -1 or +1 when an
     * arrow (or the pill, cycling forward) is clicked, else 0.
     */
    public static int stepper(Gui g, String id, float x, float cy, float w, String value, int index, int count) {
        float h = 34;
        float y = cy - h / 2f;
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over);
        float a = g.alpha;
        Paint.glassButton(g.ctx, x, y, w, h, hov, a);
        String shown = Type.BODY_MEDIUM.fit(value, w - 64);
        float pw = Type.BODY_MEDIUM.width(shown) + 30;
        float px = x + (w - pw) / 2f;
        Paint.accentPill(g.ctx, px, cy - 13, pw, 26, 0.6f, a);
        Type.BODY_MEDIUM.drawCentered(g.ctx, shown, x + w / 2f, cy - (count > 1 ? 1.5f : 0f), Colors.withAlpha(WHITE, a));
        if (count > 1 && count <= 16) {
            for (int i = 0; i < count; i++) {
                float dx = x + w / 2f + (i - (count - 1) / 2f) * 5f;
                Paint.circle(g.ctx, dx, cy + 9, i == index ? 1.6f : 1.1f, Colors.withAlpha(WHITE, (i == index ? 0.95f : 0.45f) * a));
            }
        }
        boolean lh = g.hover(x, y, 28, h);
        boolean rh = g.hover(x + w - 28, y, 28, h);
        Paint.icon(g.ctx, Icon.CHEVRON_LEFT, x + 9, cy - 6, 12, Colors.withAlpha(lh ? Tokens.textPrimary() : Tokens.textSecondary(), a));
        Paint.icon(g.ctx, Icon.CHEVRON_RIGHT, x + w - 21, cy - 6, 12, Colors.withAlpha(rh ? Tokens.textPrimary() : Tokens.textSecondary(), a));
        if (g.click(x, y, 28, h)) {
            UiSounds.click(0.95f);
            return -1;
        }
        if (g.click(x + 28, y, w - 28, h)) {
            UiSounds.click(1.05f);
            return 1;
        }
        if (g.rightClick(x, y, w, h)) {
            UiSounds.click(0.95f);
            return -1;
        }
        return 0;
    }

    /** A stepper over an enum setting. */
    public static <E extends Enum<E>> void stepper(Gui g, String id, float x, float cy, float w, EnumSetting<E> s) {
        E[] values = s.values();
        int dir = stepper(g, id, x, cy, w, EnumSetting.display(s.get()), s.get().ordinal(), values.length);
        if (dir != 0) {
            s.cycle(dir);
        }
    }

    /** Width {@link #choice} takes. */
    static float choiceWidth(EnumSetting<?> s, float max) {
        Enum<?>[] values = s.values();
        if (values.length >= 2 && values.length <= 4) {
            float w = 4;
            for (Enum<?> v : values) {
                w += Type.BODY_MEDIUM.width(EnumSetting.display(v)) + 24;
            }
            if (w <= max) {
                return w;
            }
        }
        return dropdownWidth(s, max);
    }

    /** An enum setting's control for a row: a segmented control when the values are few and short, else a dropdown. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void choice(Gui g, String id, float right, float cy, float max, EnumSetting s) {
        Enum[] values = s.values();
        if (values.length >= 2 && values.length <= 4) {
            String[] labels = new String[values.length];
            for (int i = 0; i < values.length; i++) {
                labels[i] = EnumSetting.display(values[i]);
            }
            float w = Skin.segmentedWidth(labels);
            if (w <= max) {
                int now = ((Enum<?>) s.get()).ordinal();
                int picked = Skin.segmented(g, id, right - w, cy, w, labels, now);
                if (picked != now) {
                    s.set(values[picked]);
                }
                return;
            }
        }
        float w = dropdownWidth(s, max);
        dropdown(g, id, right - w, cy - 15, w, s);
    }

    // ------------------------------------------------------------------ buttons

    /** Width a button needs for its label and icon. */
    public static float buttonWidth(String label, @Nullable Icon icon) {
        return Type.BUTTON.width(label) + (icon != null ? 22 : 0) + 34;
    }

    /** A pill button. Returns true when clicked. */
    public static boolean button(Gui g, String id, float x, float y, float w, float h, String label, @Nullable Icon icon, Style style) {
        g.place(id, x, y, w, h);
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over);
        float a = g.alpha;
        DrawContext ctx = g.ctx;
        int text = Tokens.textPrimary();
        switch (style) {
            case ACCENT -> {
                Paint.accentPill(ctx, x, y, w, h, 0.5f + 0.5f * hov, a);
                text = Tokens.onAccent();
            }
            case DANGER -> {
                float r = h / 2f;
                Paint.fill(ctx, x, y, w, h, r, Colors.withAlpha(Tokens.DANGER, (0.16f + 0.12f * hov) * a));
                Paint.border(ctx, x, y, w, h, r, 1f, Colors.withAlpha(Tokens.DANGER, (0.45f + 0.25f * hov) * a));
                text = Colors.lerp(Tokens.DANGER, WHITE, 0.35f);
            }
            case QUIET -> {
                if (hov > 0.003f) {
                    Paint.fill(ctx, x, y, w, h, h / 2f, Colors.withAlpha(WHITE, 0.06f * hov * a));
                }
                text = Colors.lerp(Tokens.textSecondary(), Tokens.textPrimary(), hov);
            }
            default -> Paint.glassButton(ctx, x, y, w, h, hov, a);
        }
        float lw = Type.BUTTON.width(label) + (icon != null ? 22 : 0);
        float lx = x + (w - lw) / 2f;
        if (icon != null) {
            Paint.icon(ctx, icon, lx, y + h / 2f - 7, 14, Colors.withAlpha(text, a));
            lx += 22;
        }
        Type.BUTTON.drawMid(ctx, Type.BUTTON.fit(label, w - 16), lx, y + h / 2f, Colors.withAlpha(text, a));
        if (g.click(x, y, w, h)) {
            UiSounds.click(1f);
            return true;
        }
        return false;
    }

    /** A round glass icon button. Returns true when clicked. */
    public static boolean iconButton(Gui g, String id, float x, float y, float size, Icon icon, @Nullable String tip) {
        g.place(id, x, y, size, size);
        boolean over = g.hover(x, y, size, size);
        float hov = g.hoverFade(id, over);
        Paint.glassButton(g.ctx, x, y, size, size, hov, g.alpha);
        float is = size * 0.46f;
        Paint.icon(g.ctx, icon, x + (size - is) / 2f, y + (size - is) / 2f, is,
                Colors.withAlpha(Colors.lerp(Tokens.textSecondary(), Tokens.textPrimary(), hov), g.alpha));
        if (over && tip != null) {
            g.tooltip(tip);
        }
        if (g.click(x, y, size, size)) {
            UiSounds.click(1f);
            return true;
        }
        return false;
    }

    /** The round ✕ in a sheet header. */
    public static boolean close(Gui g, String id, float x, float y) {
        return iconButton(g, id, x, y, 32, Icon.CLOSE, null);
    }

    // ------------------------------------------------------------------ keybinds

    /**
     * A keybind field: shows the bound key as a keycap (or "Set key"); click to capture the next
     * key or mouse button, Backspace clears, Esc cancels; right-click clears. Returns its width.
     */
    public static float keyField(Gui g, String id, float right, float cy, String display, boolean bound, boolean conflict,
                                 Consumer<Gui.Capture> onCapture, Runnable onClear) {
        boolean cap = id.equals(g.capturing);
        String text = cap ? "Press a key…" : (bound ? display : "Set key");
        float h = 28;
        float w = Math.max(76, Type.BODY_MEDIUM.width(text) + 28);
        float x = right - w;
        float y = cy - h / 2f;
        g.place(id, x, y, w, h);
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over || cap);
        float a = g.alpha;
        Paint.fill(g.ctx, x, y, w, h, 9, Colors.withAlpha(WHITE, (0.10f + 0.05f * hov) * a));
        int edge = cap ? Colors.withAlpha(Tokens.accent(), 0.9f * a) : conflict ? Colors.withAlpha(0xFFFFB547, 0.8f * a)
                : Colors.withAlpha(WHITE, (0.16f + 0.06f * hov) * a);
        Paint.border(g.ctx, x, y, w, h, 9, 1f, edge);
        if (cap) {
            Paint.glow(g.ctx, x, y, w, h, 9, 10, Tokens.glow(0.3f * a));
        }
        int color = cap ? Tokens.accent() : bound ? Tokens.textPrimary() : Tokens.textMuted();
        Type.BODY_MEDIUM.drawCentered(g.ctx, Type.BODY_MEDIUM.fit(text, w - 12), x + w / 2f, cy, Colors.withAlpha(color, a));
        if (over && !cap) {
            g.tooltip(conflict ? "Also used by another binding · right-click to clear" : "Click, then press a key · right-click to clear");
        }
        if (g.click(x, y, w, h)) {
            UiSounds.click(1.1f);
            g.startCapture(id, onCapture);
        }
        if (g.rightClick(x, y, w, h)) {
            UiSounds.click(0.8f);
            onClear.run();
        }
        return w;
    }

    /** A module's own keybind field, with conflict warnings; saves the config. */
    public static float moduleKey(Gui g, String id, float right, float cy, dev.aqua.client.module.Module m) {
        Keybind b = m.bind();
        boolean conflict = b.isBound() && !Aqua.keybinds().conflicts(b, m).isEmpty();
        return keyField(g, id, right, cy, b.display(), b.isBound(), conflict, c -> applyCapture(m, c), () -> {
            b.clear();
            Aqua.config().markDirty();
        });
    }

    /** Applies a captured key to a module's bind, warning about conflicts. */
    public static void applyCapture(dev.aqua.client.module.Module m, Gui.Capture c) {
        if (c.cancelled()) {
            return;
        }
        Keybind b = m.bind();
        if (c.cleared()) {
            b.clear();
        } else {
            b.set(c.type(), c.code());
            java.util.List<String> conf = Aqua.keybinds().conflicts(b, m);
            if (!conf.isEmpty()) {
                Aqua.notifications().warn("Key conflict", b.display() + " is also used by " + String.join(", ", conf));
            }
        }
        Aqua.config().markDirty();
    }

    // ------------------------------------------------------------------ text

    /** A text box (glass well) with a field inside. Returns the text. */
    public static String textBox(Gui g, String id, float x, float y, float w, float h, String value, String placeholder, int maxLen,
                                 @Nullable Icon icon, @Nullable Consumer<String> onChange, @Nullable Consumer<String> onSubmit) {
        boolean focused = g.focused(id);
        g.place(id, x, y, w, h);
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over);
        float f = g.spring(id + "#focus", 0f, Motion.FADE).target(focused).get01();
        float a = g.alpha;
        float r = Math.min(12, h / 2f);
        Paint.fill(g.ctx, x, y, w, h, r, Colors.withAlpha(0xFF000000, 0.20f * a));
        Paint.fill(g.ctx, x, y, w, h, r, Colors.withAlpha(WHITE, (0.05f + 0.03f * hov) * a));
        Paint.border(g.ctx, x, y, w, h, r, 1f, Colors.lerp(Colors.withAlpha(WHITE, (0.09f + 0.05f * hov) * a),
                Colors.withAlpha(Tokens.accent(), 0.85f * a), f));
        if (f > 0.01f) {
            Paint.glow(g.ctx, x, y, w, h, r, 8, Tokens.glow(0.18f * f * a));
        }
        float fx = x + 12;
        if (icon != null) {
            Paint.icon(g.ctx, icon, x + 11, y + h / 2f - 7, 14, Colors.withAlpha(Tokens.textMuted(), a));
            fx += 22;
        }
        return g.field(id, fx, y, x + w - 12 - fx, h, value, placeholder, maxLen, Type.BODY_MEDIUM, onChange, onSubmit);
    }

    // ------------------------------------------------------------------ dropdown

    /** Width a dropdown needs so that its longest value fits, between 96 and {@code max}. */
    static float dropdownWidth(EnumSetting<?> s, float max) {
        float w = 0;
        for (Enum<?> e : s.values()) {
            w = Math.max(w, Type.BODY_MEDIUM.width(EnumSetting.display(e)));
        }
        return Math.max(96, Math.min(max, w + 46));
    }

    /** A dropdown showing an enum setting's value; opens a list above everything. */
    public static <E extends Enum<E>> void dropdown(Gui g, String id, float x, float y, float w, EnumSetting<E> s) {
        float h = 30;
        boolean open = g.overlay instanceof DropList<?> d && d.setting == s;
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over || open);
        float a = g.alpha;
        Paint.gradientV(g.ctx, x, y, w, h, 10, Colors.withAlpha(WHITE, (0.13f + 0.05f * hov) * a), Colors.withAlpha(WHITE, (0.08f + 0.05f * hov) * a));
        Paint.borderV(g.ctx, x, y, w, h, 10, 1f, open ? Colors.withAlpha(Tokens.accent(), 0.85f * a) : Colors.withAlpha(WHITE, 0.17f * a),
                open ? Colors.withAlpha(Tokens.accent(), 0.85f * a) : Colors.withAlpha(WHITE, 0.06f * a));
        Type.BODY_MEDIUM.drawMid(g.ctx, Type.BODY_MEDIUM.fit(EnumSetting.display(s.get()), w - 40), x + 12, y + h / 2f,
                Colors.withAlpha(Tokens.textPrimary(), a));
        Paint.fill(g.ctx, x + w - 24, y + 6, 18, 18, 6, Colors.withAlpha(Tokens.accent(), 0.95f * a));
        g.ctx.getMatrices().pushMatrix();
        g.ctx.getMatrices().translate(x + w - 15, y + h / 2f);
        if (open) {
            g.ctx.getMatrices().rotate((float) Math.PI);
        }
        Paint.icon(g.ctx, Icon.CHEVRON_DOWN, -5, -5, 10, Colors.withAlpha(Tokens.onAccent(), a));
        g.ctx.getMatrices().popMatrix();
        if (g.click(x, y, w, h)) {
            UiSounds.click(1f);
            if (open) {
                g.overlay = null;
            } else {
                float screenW = dev.aqua.client.design.Logical.width();
                float screenH = dev.aqua.client.design.Logical.height();
                float lw = Math.max(w, 150);
                float lh = Math.min(8 + s.values().length * 30, screenH - 24);
                float ax = Math.max(12, Math.min(screenW - lw - 12, g.absX(x + w - lw)));
                float ay = g.absY(y + h + 6);
                if (ay + lh > screenH - 12) {
                    float above = g.absY(y) - 6 - lh;
                    ay = above >= 12 ? above : screenH - 12 - lh;
                }
                g.overlay = new DropList<>(s, ax, ay, lw, lh);
            }
        }
    }

    /** The floating list of a dropdown; scrolls when it is taller than the screen. */
    static final class DropList<E extends Enum<E>> implements Gui.Overlay {
        final EnumSetting<E> setting;
        final float x, y, w, h;
        final Spring appear = new Spring(0f, Motion.SNAPPY).target(1f);
        private float scroll;

        DropList(EnumSetting<E> s, float x, float y, float w, float h) {
            this.setting = s;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            // Start with the chosen value in view.
            scroll = Math.max(0, Math.min(max(), s.get().ordinal() * 30 - h / 2f));
        }

        private float max() {
            return Math.max(0, 8 + setting.values().length * 30 - h);
        }

        @Override
        public boolean contains(float px, float py) {
            return px >= x && py >= y && px < x + w && py < y + h;
        }

        @Override
        public void render(Gui g) {
            float a = appear.get01();
            DrawContext ctx = g.ctx;
            float dy = (1f - a) * -6f;
            Skin.popup(ctx, x, y + dy, w, h, 12, a);
            scroll = Math.max(0, Math.min(max(), scroll - g.scrollIn(x, y, w, h) * 30f));
            E[] values = setting.values();
            g.pushClip(x, y + dy + 3, w, h - 6);
            for (int i = 0; i < values.length; i++) {
                float ry = y + dy + 4 + i * 30 - scroll;
                if (ry + 30 < y || ry > y + h) {
                    continue;
                }
                boolean over = g.hover(x + 4, ry, w - 8, 30);
                boolean sel = values[i] == setting.get();
                if (over) {
                    Paint.fill(ctx, x + 4, ry + 1, w - 8, 28, 8, Colors.withAlpha(Tokens.accent(), 0.95f * a));
                }
                int text = over ? Tokens.onAccent() : Tokens.textPrimary();
                if (sel) {
                    Paint.icon(ctx, Icon.CHECK, x + 11, ry + 9, 12, Colors.withAlpha(text, a));
                }
                Type.BODY_MEDIUM.drawMid(ctx, Type.BODY_MEDIUM.fit(EnumSetting.display(values[i]), w - 42), x + 30, ry + 15, Colors.withAlpha(text, a));
                if (g.click(x + 4, ry, w - 8, 30)) {
                    setting.set(values[i]);
                    UiSounds.click(1.1f);
                    g.overlay = null;
                }
            }
            g.popClip();
            Skin.scrollbar(ctx, x + w - 8, y + 6, h - 12, h - 12 + max(), scroll, a);
        }
    }

    // ------------------------------------------------------------------ colour

    /** The colour row's control: hex text and a rounded swatch. Returns true when clicked. */
    public static boolean swatch(Gui g, String id, float right, float cy, int color, boolean open, boolean alpha) {
        float sw = 34, sh = 22;
        float x = right - sw;
        float y = cy - sh / 2f;
        String hex = Colors.hex(color, alpha && Colors.a(color) < 0.999f).toUpperCase(java.util.Locale.ROOT);
        float tw = Type.BODY_MEDIUM.width(hex);
        boolean over = g.hover(x - tw - 12, y - 4, sw + tw + 12, sh + 8);
        float hov = g.hoverFade(id, over || open);
        float a = g.alpha;
        Type.BODY_MEDIUM.drawRight(g.ctx, hex, x - 10, cy, Colors.withAlpha(Tokens.textSecondary(), a));
        // A checker under translucent colours.
        if (Colors.a(color) < 0.999f) {
            Paint.fill(g.ctx, x, y, sw, sh, 7, Colors.withAlpha(0xFF9A9AA6, a));
            Paint.fill(g.ctx, x, y, sw / 2f, sh / 2f, 0, Colors.withAlpha(0xFFD8D8E0, a));
            Paint.fill(g.ctx, x + sw / 2f, y + sh / 2f, sw / 2f, sh / 2f, 0, Colors.withAlpha(0xFFD8D8E0, a));
        }
        Paint.fill(g.ctx, x, y, sw, sh, 7, Colors.fade(color, a));
        Paint.border(g.ctx, x, y, sw, sh, 7, 1f, open ? Colors.withAlpha(WHITE, 0.9f * a) : Colors.withAlpha(WHITE, (0.18f + 0.2f * hov) * a));
        if (g.click(x - tw - 12, y - 4, sw + tw + 12, sh + 8)) {
            UiSounds.click(1f);
            return true;
        }
        return false;
    }

    /** Saturation/value, hue and alpha drag state of one open picker. */
    public static final class PickerState {
        float hue, sat, val, alpha = 1f;
        int last = 0x01000000;

        void sync(int c) {
            if (c != last) {
                float[] hsv = Colors.toHsv(c);
                // Keep the hue when the colour is grey, black or white.
                if (hsv[1] > 0.001f && hsv[2] > 0.001f) {
                    hue = hsv[0];
                }
                sat = hsv[1];
                val = hsv[2];
                alpha = Colors.a(c);
                last = c;
            }
        }

        int color(boolean withAlpha) {
            int c = Colors.hsv(hue, sat, val, withAlpha ? Math.round(alpha * 255) : 255);
            last = c;
            return c;
        }
    }

    /**
     * The inline colour picker (saturation/value square, vertical hue bar, optional alpha bar and
     * a row of preset swatches). Calls {@code set} while dragging. Returns its height.
     */
    public static float picker(Gui g, String id, PickerState st, float x, float y, float w, int color, boolean withAlpha, IntConsumer set) {
        st.sync(color);
        DrawContext ctx = g.ctx;
        float a = g.alpha;
        float barW = 14;
        float gap = 12;
        float sqW = w - barW - gap - (withAlpha ? barW + gap : 0);
        float sqH = Math.min(150, sqW * 0.62f);
        int hueColor = Colors.hsv(st.hue, 1, 1, 255);
        // Square: white to the hue left to right, then clear to black top to bottom.
        Paint.gradientH(ctx, x, y, sqW, sqH, 10, Colors.withAlpha(WHITE, a), Colors.withAlpha(hueColor, a));
        Paint.gradientV(ctx, x, y, sqW, sqH, 10, 0, Colors.withAlpha(0xFF000000, a));
        Paint.border(ctx, x, y, sqW, sqH, 10, 1f, Colors.withAlpha(WHITE, 0.10f * a));
        boolean changed = false;
        if (g.drag(id + "#sv", x - 4, y - 4, sqW + 8, sqH + 8)) {
            st.sat = clamp01((g.mx - x) / sqW);
            st.val = 1f - clamp01((g.my - y) / sqH);
            changed = true;
        }
        float kx = x + st.sat * sqW;
        float ky = y + (1 - st.val) * sqH;
        Paint.shadow(ctx, kx - 7, ky - 7, 14, 14, 7, 4, 1, 0.5f * a);
        Paint.circle(ctx, kx, ky, 7, Colors.withAlpha(WHITE, a));
        Paint.circle(ctx, kx, ky, 5, Colors.withAlpha(Colors.hsv(st.hue, st.sat, st.val, 255), a));
        // Hue bar (vertical).
        float hx = x + sqW + gap;
        int segs = 6;
        for (int i = 0; i < segs; i++) {
            float sy = y + sqH * i / segs;
            float sh = sqH / segs + (i < segs - 1 ? 0.6f : 0f);
            Paint.gradientV(ctx, hx, sy, barW, sh, 0, Colors.withAlpha(Colors.hsv(i / (float) segs, 1, 1, 255), a),
                    Colors.withAlpha(Colors.hsv(((i + 1) % segs) / (float) segs + (i + 1 == segs ? 0.999f : 0f), 1, 1, 255), a));
        }
        Paint.border(ctx, hx, y, barW, sqH, 4, 1f, Colors.withAlpha(WHITE, 0.12f * a));
        if (g.drag(id + "#h", hx - 4, y - 4, barW + 8, sqH + 8)) {
            st.hue = Math.min(0.999f, clamp01((g.my - y) / sqH));
            changed = true;
        }
        float hy = y + st.hue * sqH;
        Paint.shadow(ctx, hx - 2, hy - 3, barW + 4, 6, 3, 3, 1, 0.5f * a);
        Paint.fill(ctx, hx - 2, hy - 3, barW + 4, 6, 3, Colors.withAlpha(WHITE, a));
        if (withAlpha) {
            float ax = hx + barW + gap;
            int solid = Colors.hsv(st.hue, st.sat, st.val, 255);
            Paint.fill(ctx, ax, y, barW, sqH, 4, Colors.withAlpha(0xFF9A9AA6, a));
            Paint.gradientV(ctx, ax, y, barW, sqH, 4, Colors.withAlpha(solid, a), Colors.withAlpha(solid, 0));
            Paint.border(ctx, ax, y, barW, sqH, 4, 1f, Colors.withAlpha(WHITE, 0.12f * a));
            if (g.drag(id + "#a", ax - 4, y - 4, barW + 8, sqH + 8)) {
                st.alpha = 1f - clamp01((g.my - y) / sqH);
                changed = true;
            }
            float ay = y + (1 - st.alpha) * sqH;
            Paint.fill(ctx, ax - 2, ay - 3, barW + 4, 6, 3, Colors.withAlpha(WHITE, a));
        }
        if (changed) {
            set.accept(st.color(withAlpha));
        }
        // Presets.
        float py = y + sqH + 14;
        float ps = 22;
        float px = x;
        int[] presets = Tokens.ACCENT_PRESETS;
        for (int i = 0; i < presets.length + 2 && px + ps <= x + w + 0.5f; i++) {
            int c = i < presets.length ? presets[i] : (i == presets.length ? 0xFFFFFFFF : 0xFF1A1A22);
            boolean sel = (color & 0xFFFFFF) == (c & 0xFFFFFF);
            boolean over = g.hover(px, py, ps, ps);
            if (sel) {
                Paint.border(ctx, px - 3, py - 3, ps + 6, ps + 6, ps / 2f + 3, 1.5f, Colors.withAlpha(WHITE, 0.9f * a));
            }
            Paint.circle(ctx, px + ps / 2f, py + ps / 2f, ps / 2f + (over ? 1 : 0), Colors.withAlpha(c, a));
            if (c == 0xFFFFFFFF || c == 0xFF1A1A22) {
                Paint.border(ctx, px, py, ps, ps, ps / 2f, 1f, Colors.withAlpha(WHITE, 0.2f * a));
            }
            if (g.click(px, py, ps, ps)) {
                UiSounds.click(1.1f);
                int out = withAlpha ? Colors.withAlpha(c, st.alpha) : c;
                st.sync(out);
                set.accept(out);
            }
            px += ps + 10;
        }
        return sqH + 14 + ps;
    }

    /** Opens/closes a picker for a colour setting; turning a theme-following colour off when edited. */
    public static void setColor(ColorSetting s, int c) {
        if (s.syncTheme()) {
            s.setSyncTheme(false);
        }
        s.set(s.allowAlpha() ? c : (c | 0xFF000000));
    }

    static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }
}
