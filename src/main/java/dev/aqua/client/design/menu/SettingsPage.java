package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.Setting;
import dev.aqua.client.theme.Theme;
import dev.aqua.client.theme.ThemeManager;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

/**
 * The Settings tab: the accent colour and theme (with the custom palette), the interface and
 * HUD options, every key Aqua listens to (its actions and each module's toggle key) and the
 * global reset. Two columns on wide windows, one when narrow.
 */
final class SettingsPage implements Page {
    private static final String[] FIELDS = {"background", "panel", "elevated", "accent", "accent2", "text", "muted"};
    private static final String[] LABELS = {"Background", "Panel", "Raised panel", "Accent", "Second accent", "Text", "Quiet text"};

    private final MenuScreen menu;
    private final Rows rows = new Rows("settings.");
    private final Controls.PickerState accentPicker = new Controls.PickerState();
    private boolean accentOpen;
    private boolean paletteOpen;
    private final Controls.PickerState palettePicker = new Controls.PickerState();
    private String paletteField;
    private boolean allKeys;
    private long resetConfirm;

    SettingsPage(MenuScreen menu) {
        this.menu = menu;
    }

    @Override
    public String hint() {
        return "Changes apply at once  ·  Esc for the orbit";
    }

    @Override
    public boolean back() {
        if (paletteField != null) {
            paletteField = null;
            return true;
        }
        if (accentOpen) {
            accentOpen = false;
            return true;
        }
        return rows.back();
    }

    @Override
    public float render(Gui g, float x, float y, float w) {
        float a = g.alpha;
        boolean two = w >= 900;
        float gap = 20;
        float cw = two ? (w - gap) / 2f : w;
        float lx = x;
        float rx = two ? x + cw + gap : x;
        float ly = y;
        ly = panel(g, lx, ly, cw, "Look", a, this::look) + gap;
        ly = panel(g, lx, ly, cw, "Keys", a, this::keys) + gap;
        float ry = two ? y : ly;
        ry = panel(g, rx, ry, cw, "Interface", a, (gg, px, py, pw) -> settings(gg, Aqua.ui().all(), px, py, pw)) + gap;
        ry = panel(g, rx, ry, cw, "HUD", a, this::hud) + gap;
        ry = panel(g, rx, ry, cw, "Start over", a, this::reset);
        return Math.max(ly - gap, ry) - y;
    }

    private interface Body {
        float draw(Gui g, float x, float y, float w);
    }

    /** A section panel: label, then the body; the panel's height follows the body from last frame. */
    private final java.util.Map<String, Float> heights = new java.util.HashMap<>();

    private float panel(Gui g, float x, float y, float w, String title, float a, Body body) {
        float h = heights.getOrDefault(title, 120f);
        Page.panel(g.ctx, x, y, w, h, a);
        Paint.sectionLabel(g.ctx, title, x + 22, y + 24, a);
        float end = body.draw(g, x + 22, y + 40, w - 44);
        heights.put(title, end - y + 14);
        return y + heights.get(title);
    }

    private float settings(Gui g, List<Setting<?>> list, float x, float y, float w) {
        for (Setting<?> s : list) {
            if (s.isVisible()) {
                y = rows.setting(g, s, x, y, w, g.alpha);
            }
        }
        return y;
    }

    // ------------------------------------------------------------------ look

    private float look(Gui g, float x, float y, float w) {
        float a = g.alpha;
        ThemeManager tm = Aqua.themes();
        // Theme stepper over the presets and Custom.
        List<String> names = new ArrayList<>();
        for (Theme t : Theme.PRESETS) {
            names.add(t.name());
        }
        names.add("Custom");
        int idx = Math.max(0, names.indexOf(tm.presetName()));
        float b = rows.row(g, x, y, w, "Theme", "Colours for every menu and the HUD", !tm.presetName().equals(ThemeManager.DEFAULT.name()), a);
        float sw = Math.min(180, w * 0.46f);
        int dir = Controls.stepper(g, "settings.theme", x + w - sw, b - Rows.ROW / 2f, sw, names.get(idx), idx, names.size());
        if (dir != 0) {
            tm.select(names.get(Math.floorMod(idx + dir, names.size())));
        }
        y = b;
        // Accent colour: a swatch that opens the picker, and the presets.
        b = rows.row(g, x, y, w, "Accent colour", "Lights up toggles, tabs and glows", false, a);
        if (Controls.swatch(g, "settings.accent", x + w, b - Rows.ROW / 2f, Tokens.accent(), accentOpen, false)) {
            accentOpen = !accentOpen;
        }
        y = b;
        if (accentOpen) {
            y += 12;
            y += Controls.picker(g, "settings.accent.picker", accentPicker, x, y, w, Tokens.accent(), false, c -> tm.setAccent(c)) + 14;
            Paint.hairline(g.ctx, x, y, w, a);
        }
        // Custom palette.
        b = rows.row(g, x, y, w, "Custom palette", "Every colour of the Custom theme", false, a);
        float bw = Controls.buttonWidth(paletteOpen ? "Hide" : "Edit", null) - 6;
        if (Controls.button(g, "settings.palette", x + w - bw, b - Rows.ROW / 2f - 15, bw, 30, paletteOpen ? "Hide" : "Edit", null,
                Controls.Style.GLASS)) {
            paletteOpen = !paletteOpen;
            paletteField = null;
        }
        y = b;
        if (paletteOpen) {
            Theme custom = tm.custom();
            for (int i = 0; i < FIELDS.length; i++) {
                String f = FIELDS[i];
                b = rows.row(g, x, y, w, LABELS[i], null, false, a);
                boolean open = f.equals(paletteField);
                if (Controls.swatch(g, "settings.pal." + f, x + w, b - Rows.ROW / 2f, custom.get(f), open, false)) {
                    paletteField = open ? null : f;
                }
                y = b;
                if (open) {
                    y += 12;
                    y += Controls.picker(g, "settings.pal.picker." + f, palettePicker, x, y, w, custom.get(f), false,
                            c -> tm.setCustom(tm.custom().with(f, c))) + 14;
                    Paint.hairline(g.ctx, x, y, w, a);
                }
            }
            y += 12;
            float hw = (w - 10) / 2f;
            if (Controls.button(g, "settings.pal.copy", x, y, hw, 32, "Start from current", Icon.COPY, Controls.Style.GLASS)) {
                tm.setCustom(tm.chosen());
                tm.select("Custom");
            }
            if (Controls.button(g, "settings.pal.reset", x + hw + 10, y, hw, 32, "Reset palette", Icon.RESET, Controls.Style.GLASS)) {
                tm.setCustom(ThemeManager.DEFAULT);
            }
            y += 40;
        }
        return y;
    }

    // ------------------------------------------------------------------ HUD

    private float hud(Gui g, float x, float y, float w) {
        y = settings(g, Aqua.hud().settings(), x, y, w);
        y += 14;
        if (Controls.button(g, "settings.hud.edit", x, y, w, 34, "Edit HUD layout", Icon.MOVE, Controls.Style.GLASS)) {
            menu.openHudEditor();
        }
        return y + 34;
    }

    // ------------------------------------------------------------------ keys

    private float keys(Gui g, float x, float y, float w) {
        float a = g.alpha;
        MinecraftClient mc = MinecraftClient.getInstance();
        for (KeyBinding kb : Aqua.keybinds().aquaVanillaBinds()) {
            List<String> conf = Aqua.keybinds().conflicts(kb);
            String label = Text.translatable(kb.getId()).getString();
            boolean changed = !KeyBindingHelper.getBoundKeyOf(kb).equals(kb.getDefaultKey());
            float b = rows.row(g, x, y, w, label, conf.isEmpty() ? null : "Also: " + String.join(", ", conf), changed, a);
            float kw = Controls.keyField(g, "settings.kv." + kb.getId(), x + w, b - Rows.ROW / 2f, kb.getBoundKeyLocalizedText().getString(),
                    !kb.isUnbound(), !conf.isEmpty(), c -> {
                        if (c.cancelled()) {
                            return;
                        }
                        kb.setBoundKey(c.cleared() ? InputUtil.UNKNOWN_KEY : c.type().createFromCode(c.code()));
                        KeyBinding.updateKeysByCode();
                        mc.options.write();
                    }, () -> {
                        kb.setBoundKey(InputUtil.UNKNOWN_KEY);
                        KeyBinding.updateKeysByCode();
                        mc.options.write();
                    });
            if (changed && Controls.iconButton(g, "settings.kvr." + kb.getId(), x + w - kw - 34, b - Rows.ROW / 2f - 13, 26, Icon.RESET,
                    "Back to " + kb.getDefaultKey().getLocalizedText().getString())) {
                kb.setBoundKey(kb.getDefaultKey());
                KeyBinding.updateKeysByCode();
                mc.options.write();
            }
            y = b;
        }
        // Module keys: the bound ones, or all of them.
        y += 16;
        Type.BODY_MEDIUM.drawMid(g.ctx, "Module keys", x, y + 10, Colors.withAlpha(Tokens.textPrimary(), a));
        String toggle = allKeys ? "Bound only" : "Show all";
        float tw = Controls.buttonWidth(toggle, null) - 8;
        if (Controls.button(g, "settings.keys.all", x + w - tw, y - 4, tw, 28, toggle, null, Controls.Style.QUIET)) {
            allKeys = !allKeys;
        }
        y += 28;
        int shown = 0;
        for (Module m : Aqua.modules().all()) {
            if (!allKeys && !m.bind().isBound()) {
                continue;
            }
            shown++;
            List<String> conf = m.bind().isBound() ? Aqua.keybinds().conflicts(m.bind(), m) : List.of();
            float b = rows.row(g, x + 26, y, w - 26, m.name(), conf.isEmpty() ? null : "Also: " + String.join(", ", conf), false, a);
            Paint.icon(g.ctx, Catalog.icon(m), x, b - Rows.ROW / 2f - 8, 16, Colors.withAlpha(Tokens.ICON_OFF, a));
            Controls.moduleKey(g, "settings.km." + m.id(), x + w, b - Rows.ROW / 2f, m);
            y = b;
        }
        if (shown == 0) {
            Type.CARD_DESC.draw(g.ctx, "No module has a key yet. Middle-click a card to give it one.", x, y + 6,
                    Colors.withAlpha(Tokens.textMuted(), a));
            y += 26;
        }
        return y;
    }

    // ------------------------------------------------------------------ reset

    private float reset(Gui g, float x, float y, float w) {
        float a = g.alpha;
        for (String line : Rows.wrap(Type.CARD_DESC, "Puts every module, the active config and these options back to how Aqua came.", w)) {
            Type.CARD_DESC.draw(g.ctx, line, x, y, Colors.withAlpha(Tokens.textSecondary(), a));
            y += 16;
        }
        y += 10;
        boolean confirming = System.currentTimeMillis() < resetConfirm;
        if (Controls.button(g, "settings.reset", x, y, w, 36, confirming ? "Click again to reset everything" : "Reset everything", Icon.RESET,
                confirming ? Controls.Style.DANGER : Controls.Style.GLASS)) {
            if (confirming) {
                for (Setting<?> s : Aqua.ui().all()) {
                    s.reset();
                }
                Aqua.config().resetActive();
                Aqua.notifications().success("Aqua", "Everything is back to how it came");
                resetConfirm = 0;
            } else {
                resetConfirm = System.currentTimeMillis() + 3000;
                UiSounds.click(1f);
            }
        }
        return y + 36;
    }
}
