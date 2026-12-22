package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.config.UiSettings;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.theme.Theme;
import dev.aqua.client.theme.ThemeManager;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

/** Colour and glass: every theme as a small picture of the menu, the accent, glass presets and your own palette. */
final class ThemesPage implements Page {
    private static final String[] FIELDS = {"background", "panel", "elevated", "accent", "accent2", "text", "muted"};
    private static final String[] LABELS = {"Background", "Panel", "Raised panel", "Accent", "Second accent", "Text", "Quiet text"};

    /** Frost, clarity, edges and tint behind one word. */
    enum Glass {
        CLEAR("Clear", "You see the world through it", 1, 0.8, 1.0, 0.1),
        REGULAR("Regular", "Soft and easy to read", 3, 0.35, 0.8, 0.4),
        TINTED("Tinted", "Takes the theme's colour", 3, 0.2, 0.8, 0.7),
        FROSTED("Frosted", "Thick, like ice", 5, 0.0, 0.5, 0.45);

        final String label;
        final String line;
        final double frost, clarity, edges, tint;

        Glass(String label, String line, double frost, double clarity, double edges, double tint) {
            this.label = label;
            this.line = line;
            this.frost = frost;
            this.clarity = clarity;
            this.edges = edges;
            this.tint = tint;
        }

        void apply() {
            UiSettings ui = Aqua.ui();
            ui.style.set(UiSettings.Style.GLASS);
            ui.glassBlur.set(frost);
            ui.glassClarity.set(clarity);
            ui.glassRefraction.set(edges);
            ui.glassTint.set(tint);
        }

        boolean active() {
            UiSettings ui = Aqua.ui();
            return ui.glass() && near(ui.glassBlur.d(), frost) && near(ui.glassClarity.d(), clarity) && near(ui.glassRefraction.d(), edges)
                    && near(ui.glassTint.d(), tint);
        }

        private static boolean near(double a, double b) {
            return Math.abs(a - b) < 0.02;
        }
    }

    private final Rows rows = new Rows("themes.");
    private final Groups groups = new Groups();
    private final Controls.PickerState accentPicker = new Controls.PickerState();
    private final Controls.PickerState palettePicker = new Controls.PickerState();
    private boolean accentOpen;
    @Nullable private String paletteField;

    ThemesPage(MenuScreen menu) {}

    @Override
    public String title() {
        return "Themes";
    }

    @Override
    public boolean back() {
        if (paletteField != null || accentOpen) {
            paletteField = null;
            accentOpen = false;
            return true;
        }
        return rows.back();
    }

    @Override
    public float render(Gui g, float x, float y, float w) {
        float a = g.alpha;
        ThemeManager tm = Aqua.themes();
        int cols = Math.max(2, Math.min(4, (int) ((w + 14) / 200)));
        float gap = 14;
        float cw = (w - gap * (cols - 1)) / cols;
        float ph = cw * 0.60f;
        float ch = ph + 34;
        int n = Theme.PRESETS.length + 1;
        for (int i = 0; i < n; i++) {
            Theme t = i < Theme.PRESETS.length ? Theme.PRESETS[i] : tm.custom();
            String name = i < Theme.PRESETS.length ? t.name() : "Custom";
            theme(g, tm, t, name, x + (i % cols) * (cw + gap), y + (i / cols) * (ch + gap), cw, ph, a);
        }
        y += (float) Math.ceil(n / (double) cols) * (ch + gap) + 8;
        y = groups.draw(g, "accent", "Accent colour", x, y, w, 14, this::accent) + Groups.GAP;
        Skin.heading(g.ctx, "Glass", x + 4, y, a);
        y += 24;
        int gc = w >= 620 ? 4 : 2;
        float gw = (w - 12 * (gc - 1)) / gc;
        Glass[] all = Glass.values();
        for (int i = 0; i < all.length; i++) {
            glass(g, all[i], x + (i % gc) * (gw + 12), y + (i / gc) * 128, gw, 116, a);
        }
        y += (all.length + gc - 1) / gc * 128;
        UiSettings ui = Aqua.ui();
        y = groups.draw(g, "glass", null, x, y, w, (gg, px, py, pw) -> {
            for (var s : new dev.aqua.client.setting.Setting<?>[]{ui.style, ui.hudGlass, ui.glassClarity, ui.glassTint, ui.glassBlur, ui.glassRefraction, ui.colorSync}) {
                if (s.isVisible()) {
                    py = rows.setting(gg, s, px, py, pw, gg.alpha);
                }
            }
            return py;
        }) + Groups.GAP;
        return groups.draw(g, "palette", "Your own palette", x, y, w, 0, this::palette);
    }

    /** One theme as a small window in its own colours. */
    private void theme(Gui g, ThemeManager tm, Theme t, String name, float x, float y, float w, float h, float a) {
        DrawContext ctx = g.ctx;
        String id = "theme." + name;
        boolean sel = tm.presetName().equals(name);
        g.place(id, x, y, w, h);
        boolean over = g.hover(x, y, w, h + 30);
        float hov = g.hoverFade(id, over);
        float on = g.spring(id + "#sel", sel ? 1f : 0f, dev.aqua.client.design.Motion.SNAPPY).target(sel).get01();
        float r = 14;
        if (g.visible(x, y, w, h + 30)) {
            // A sky in the theme's two accents, with a window of its own glass on it.
            Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.lerp(t.background(), t.accent(), 0.62f), a),
                    Colors.withAlpha(Colors.lerp(t.background(), t.accent2(), 0.30f), a));
            g.pushClip(x, y, w, h);
            Paint.radial(ctx, x + w * 0.82f, y + h * 0.16f, h * 0.7f, Colors.withAlpha(t.accent2(), 0.55f * a));
            g.popClip();
            float wx = x + w * 0.10f;
            float wy = y + h * 0.16f;
            float ww = w * 0.80f;
            float wh = h * 0.68f;
            Paint.shadow(ctx, wx, wy, ww, wh, 9, 14, 5, 0.35f * a);
            Paint.gradientV(ctx, wx, wy, ww, wh, 9, Colors.withAlpha(Colors.lerp(t.panel(), 0xFFFFFFFF, 0.08f), 0.90f * a), Colors.withAlpha(t.panel(), 0.92f * a));
            Paint.borderV(ctx, wx, wy, ww, wh, 9, 1f, Colors.withAlpha(0xFFFFFFFF, 0.34f * a), Colors.withAlpha(0xFFFFFFFF, 0.08f * a));
            int[] lights = {Skin.RED, Skin.YELLOW, Skin.GREEN};
            for (int i = 0; i < 3; i++) {
                Paint.circle(ctx, wx + 10 + i * 8, wy + 10, 2.5f, Colors.withAlpha(lights[i], a));
            }
            float side = ww * 0.30f;
            Paint.fill(ctx, wx + 7, wy + 20, side - 8, 9, 4.5f, Colors.withAlpha(t.accent(), a));
            for (int i = 0; i < 2; i++) {
                Paint.fill(ctx, wx + 7, wy + 34 + i * 11, side * (0.7f - 0.15f * i), 4, 2, Colors.withAlpha(t.muted(), 0.7f * a));
            }
            float rx = wx + side + 6;
            float rw = ww - side - 14;
            float rh = (wh - 30) / 2f;
            for (int i = 0; i < 2; i++) {
                float ry = wy + 20 + i * (rh + 4);
                Paint.fill(ctx, rx, ry, rw, rh, 5, Colors.withAlpha(t.elevated(), a));
                Paint.fill(ctx, rx + 7, ry + rh / 2f - 2, rw * 0.42f, 4, 2, Colors.withAlpha(t.text(), 0.92f * a));
                Paint.fill(ctx, rx + rw - 23, ry + rh / 2f - 4.5f, 16, 9, 4.5f, i == 0 ? Colors.withAlpha(t.accent(), a) : Colors.withAlpha(t.muted(), 0.35f * a));
                Paint.circle(ctx, i == 0 ? rx + rw - 11.5f : rx + rw - 18.5f, ry + rh / 2f, 3.3f, Colors.withAlpha(0xFFFFFFFF, a));
            }
            Paint.borderV(ctx, x, y, w, h, r, 1f, Colors.withAlpha(0xFFFFFFFF, (0.22f + 0.2f * hov) * a), Colors.withAlpha(0xFFFFFFFF, (0.08f + 0.15f * hov) * a));
            if (on > 0.01f) {
                Paint.border(ctx, x - 3.5f, y - 3.5f, w + 7, h + 7, r + 3.5f, 2.2f, Colors.withAlpha(Tokens.accent(), on * a));
            }
            float ty = y + h + 18;
            Type.ROW.drawMid(ctx, name, x + 4, ty, Colors.withAlpha(Colors.lerp(Tokens.textSecondary(), Tokens.textPrimary(), Math.max(hov, on)), a));
            Paint.circle(ctx, x + w - 24, ty, 5.5f, Colors.withAlpha(t.accent2(), a));
            Paint.circle(ctx, x + w - 12, ty, 5.5f, Colors.withAlpha(t.accent(), a));
        }
        if (g.click(x, y, w, h + 30)) {
            UiSounds.click(1.1f);
            tm.select(name);
        }
    }

    private float accent(Gui g, float x, float y, float w) {
        DrawContext ctx = g.ctx;
        float a = g.alpha;
        float s = 30;
        float cx = x;
        for (int c : Tokens.ACCENT_PRESETS) {
            if (cx + s > x + w) {
                cx = x;
                y += s + 10;
            }
            boolean sel = (Tokens.accent() & 0xFFFFFF) == (c & 0xFFFFFF);
            String id = "accent." + Integer.toHexString(c);
            g.place(id, cx, y, s, s);
            float hov = g.hoverFade(id, g.hover(cx, y, s, s));
            Paint.circle(ctx, cx + s / 2f, y + s / 2f, 12.5f, Colors.withAlpha(c, a));
            Paint.border(ctx, cx + 2.5f, y + 2.5f, 25, 25, 12.5f, 1f, Colors.withAlpha(0xFFFFFFFF, 0.3f * a));
            if (sel || hov > 0.01f) {
                Paint.border(ctx, cx, y, s, s, s / 2f, 2f, Colors.withAlpha(0xFFFFFFFF, (sel ? 0.95f : 0.4f * hov) * a));
            }
            if (g.click(cx, y, s, s)) {
                UiSounds.click(1.1f);
                Aqua.themes().setAccent(c);
            }
            cx += s + 10;
        }
        y += s + 10;
        float b = rows.row(g, x, y, w, "Any colour", "Lights up switches, the sidebar and the HUD", false, a);
        if (Controls.swatch(g, "themes.accent", x + w, b - Rows.ROW / 2f, Tokens.accent(), accentOpen, false)) {
            accentOpen = !accentOpen;
            paletteField = null;
        }
        if (accentOpen) {
            b += 12;
            b += Controls.picker(g, "themes.accent.picker", accentPicker, x, b, Math.min(w, 460), Tokens.accent(), false, c -> Aqua.themes().setAccent(c)) + 4;
        }
        return b;
    }

    private void glass(Gui g, Glass p, float x, float y, float w, float h, float a) {
        DrawContext ctx = g.ctx;
        String id = "glass." + p.name();
        boolean sel = p.active();
        g.place(id, x, y, w, h);
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over);
        float on = g.spring(id + "#sel", sel ? 1f : 0f, dev.aqua.client.design.Motion.SNAPPY).target(sel).get01();
        Skin.card(ctx, x, y, w, h, 14, hov, on, Tokens.accent(), a);
        // A pane of that glass over a few bright shapes.
        float sx = x + 10;
        float sy = y + 10;
        float sw = w - 20;
        float sh = h - 56;
        int base = Colors.lerp(Tokens.bgBase(), Tokens.bgPanel(), 0.6f);
        Paint.gradientH(ctx, sx, sy, sw, sh, 9, Colors.withAlpha(0xFF7CC7F2, a), Colors.withAlpha(0xFF8FD694, a));
        float sharp = (float) (1 - p.frost / 6.0);
        g.pushClip(sx, sy, sw, sh);
        for (int i = 0; i < 4; i++) {
            float bx = sx + sw * (0.12f + 0.25f * i);
            Paint.radial(ctx, bx, sy + sh * (i % 2 == 0 ? 0.35f : 0.7f), 16 + (1 - sharp) * 14, Colors.withAlpha(i % 2 == 0 ? 0xFFFFFFFF : 0xFFFFD166, (0.45f + 0.4f * sharp) * a));
            if (sharp > 0.4f) {
                Paint.circle(ctx, bx, sy + sh * (i % 2 == 0 ? 0.35f : 0.7f), 6, Colors.withAlpha(i % 2 == 0 ? 0xFFFFFFFF : 0xFFFFD166, (sharp - 0.3f) * a));
            }
        }
        g.popClip();
        float px = sx + sw * 0.16f;
        float pw = sw * 0.68f;
        float py = sy + 9;
        float phh = sh - 18;
        Paint.shadow(ctx, px, py, pw, phh, 9, 8, 3, 0.3f * a);
        if (p.frost > 3) {
            Paint.fill(ctx, px, py, pw, phh, 9, Colors.withAlpha(0xFFFFFFFF, 0.28f * a));
        }
        Paint.fill(ctx, px, py, pw, phh, 9, Colors.withAlpha(base, (float) Math.min(0.9, 0.18 + p.tint * 0.95) * a));
        Paint.borderV(ctx, px, py, pw, phh, 9, 1f, Colors.withAlpha(0xFFFFFFFF, (float) (0.35 + p.edges * 0.35) * a), Colors.withAlpha(0xFFFFFFFF, 0.14f * a));
        Paint.fill(ctx, px + 9, py + phh / 2f - 2, pw * 0.5f, 4, 2, Colors.withAlpha(0xFFFFFFFF, 0.9f * a));
        Type.ROW.draw(ctx, p.label, x + 12, y + h - 40, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.BODY.draw(ctx, Type.BODY.fit(p.line, w - 22), x + 12, y + h - 22, Colors.withAlpha(Tokens.textSecondary(), a));
        if (g.click(x, y, w, h)) {
            UiSounds.click(1.1f);
            p.apply();
        }
    }

    private float palette(Gui g, float x, float y, float w) {
        float a = g.alpha;
        ThemeManager tm = Aqua.themes();
        Theme custom = tm.custom();
        for (int i = 0; i < FIELDS.length; i++) {
            String f = FIELDS[i];
            float b = rows.row(g, x, y, w, LABELS[i], null, false, a);
            boolean open = f.equals(paletteField);
            if (Controls.swatch(g, "themes.pal." + f, x + w, b - Rows.ROW / 2f, custom.get(f), open, false)) {
                paletteField = open ? null : f;
                accentOpen = false;
            }
            y = b;
            if (open) {
                y += 12;
                y += Controls.picker(g, "themes.pal.picker." + f, palettePicker, x, y, Math.min(w, 460), custom.get(f), false, c -> {
                    tm.setCustom(tm.custom().with(f, c));
                    tm.select("Custom");
                }) + 14;
                Paint.hairline(g.ctx, x, y, w, a);
            }
        }
        y += 12;
        float hw = (w - 10) / 2f;
        if (Controls.button(g, "themes.pal.copy", x, y, hw, 34, "Start from this theme", Icon.COPY, Controls.Style.GLASS)) {
            tm.setCustom(tm.chosen());
            tm.select("Custom");
        }
        if (Controls.button(g, "themes.pal.reset", x + hw + 10, y, hw, 34, "Reset palette", Icon.RESET, Controls.Style.GLASS)) {
            tm.setCustom(ThemeManager.DEFAULT);
        }
        return y + 48;
    }
}
