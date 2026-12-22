package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Emotes;
import dev.aqua.client.cosmetic.Look;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * One module, opened over its page: a header with its icon, name and switch, a live 3D preview for
 * looks worn by the player, a picture grid where the module has styles, its settings in grouped lists,
 * and what every module has (module list, toggle message, pause menu, key, copy, paste and reset).
 */
final class ModulePage implements Page {
    /** Settings shown as a picture grid instead of a row. */
    private static final Set<String> GRID_SETTINGS = Set.of("character_skin/character", "knives/type", "wings/style", "hats/style",
            "cape/style", "kill_effects/effect", "custom_sky/mode");
    /** Modules whose look shows on the player model in the preview. */
    private static final Set<String> PREVIEW = Set.of("character_skin", "wings", "hats", "cape", "halo", "glass", "pharaoh_headdress");
    private static final float MAX_W = 700;

    final Module module;
    private final MenuScreen menu;
    private final String pre;
    private final Rows rows;
    private final Groups groups = new Groups();
    private final Turntable table;
    private long resetConfirm;
    @Nullable private String focusSetting;
    private int focusFrames;
    private float scrollTo = -1;

    ModulePage(MenuScreen menu, Module module, @Nullable String focusSetting) {
        this.menu = menu;
        this.module = module;
        this.pre = prefix(module);
        this.focusSetting = focusSetting;
        this.rows = new Rows(pre);
        // Wings and capes are worn on the back: their preview starts from behind.
        this.table = new Turntable(module.id().equals("wings") || module.id().equals("cape") ? 155f : 24f);
    }

    static String prefix(Module m) {
        return "sheet." + m.id() + ".";
    }

    /** Scrolls to a setting and lights its row (a search result). */
    void focus(@Nullable String settingId) {
        focusSetting = settingId;
        focusFrames = 0;
    }

    @Override
    public String title() {
        return module.name();
    }

    @Override
    public boolean back() {
        return rows.back();
    }

    @Override
    public float takeScroll() {
        float s = scrollTo;
        scrollTo = -1;
        return s;
    }

    @Override
    public float toolbar(Gui g, float right, float cy) {
        boolean starred = Aqua.ui().isStarred(module.id());
        if (Skin.toolButton(g, pre + "tool.star", right - 30, cy, Icon.STAR, starred ? "Take it off the pause menu and Control Centre"
                : "Put it on the pause menu and in Control Centre", starred)) {
            Aqua.ui().toggleStar(module.id());
        }
        if (starred) {
            Paint.circle(g.ctx, right - 5, cy + 9, 2.4f, Colors.withAlpha(Tokens.accent(), g.alpha));
        }
        return right - 34;
    }

    // ------------------------------------------------------------------ content

    @Override
    public float render(Gui g, float x, float y, float w) {
        float a = g.alpha;
        float cw = Math.min(w, MAX_W);
        x += (w - cw) / 2f;
        rows.rowY.clear();
        y = header(g, x, y, cw, a) + 18;
        if (PREVIEW.contains(module.id())) {
            y = preview(g, x, y, cw, a) + 18;
        }
        y = extras(g, x, y, cw, a);
        y = grid(g, x, y, cw, a);

        // The module's own settings first, then any named groups (a HUD element's "Look").
        Map<String, List<Setting<?>>> sets = new LinkedHashMap<>();
        sets.put("Settings", new ArrayList<>());
        for (Setting<?> s : module.settings()) {
            if (s.isVisible() && !GRID_SETTINGS.contains(module.id() + "/" + s.id())) {
                String group = module.settingGroup(s);
                sets.computeIfAbsent(group != null ? group : "Settings", k -> new ArrayList<>()).add(s);
            }
        }
        for (var e : sets.entrySet()) {
            if (!e.getValue().isEmpty()) {
                y = groups.draw(g, e.getKey(), e.getKey(), x, y, cw, (gg, gx, gy, gw) -> {
                    for (Setting<?> s : e.getValue()) {
                        gy = rows.setting(gg, s, gx, gy, gw, a);
                    }
                    return gy;
                }) + Groups.GAP;
            }
        }
        y = groups.draw(g, "#module", "This module", x, y, cw, (gg, gx, gy, gw) -> options(gg, gx, gy, gw, a)) + 14;
        y = actions(g, x, y, cw);
        if (focusSetting != null && rows.rowY.containsKey(focusSetting) && focusFrames++ > 1) {
            scrollTo = Math.max(0, rows.rowY.get(focusSetting) - 90);
            rows.flash(focusSetting);
            // A colour opened from search shows its picker straight away.
            for (Setting<?> st : module.settings()) {
                if (st.id().equals(focusSetting) && st instanceof ColorSetting) {
                    rows.openPicker(focusSetting);
                }
            }
            focusSetting = null;
        }
        return y;
    }

    private float header(Gui g, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        Tab place = Tab.of(module.category());
        int top = place != null ? place.top : Tokens.gradientEnd();
        int bottom = place != null ? place.bottom : Tokens.gradientStart();
        List<String> lines = Rows.wrap(Type.BODY, module.description(), w - 40);
        String handled = module.handledBy();
        float h = 100 + lines.size() * 16 + (handled != null ? 26 : 0);
        float on = Math.max(0f, Math.min(1f, g.onSpring(pre + "tile", module.isEnabled())));
        Skin.card(ctx, x, y, w, h, 18, 0, on, top, a);
        float tile = 56;
        Skin.moduleTile(ctx, Catalog.icon(module), x + 20, y + 20, tile, top, bottom, on, a);
        float tx = x + 20 + tile + 16;
        float sw = 50;
        float tw = x + w - 20 - sw - 16 - tx;
        Type.SECTION_TITLE.draw(ctx, Type.SECTION_TITLE.fit(module.name(), tw), tx, y + 24, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.BODY.draw(ctx, Type.BODY.fit(Catalog.line(module), tw), tx, y + 51, Colors.withAlpha(Tokens.textSecondary(), a));
        if (Switch.draw(g, pre + "enabled", x + w - 20 - sw, y + 34, sw, 28, module.isEnabled())) {
            ModulesPage.toggle(module);
        }
        float ly = y + 88;
        for (String line : lines) {
            Type.BODY.draw(ctx, line, x + 20, ly, Colors.withAlpha(Tokens.textSecondary(), a));
            ly += 16;
        }
        if (handled != null) {
            Paint.icon(ctx, Icon.INFO, x + 20, ly + 7, 13, Colors.withAlpha(0xFFFFB547, a));
            Type.BODY_MEDIUM.draw(ctx, Type.BODY_MEDIUM.fit(handled + " is installed and already does this", w - 60), x + 40, ly + 6,
                    Colors.withAlpha(0xFFFFC978, a));
        }
        return y + h;
    }

    // ------------------------------------------------------------------ module options

    private float options(Gui g, float x, float y, float w, float a) {
        float right = x + w;
        float lw = w - Tokens.TOGGLE_W - 20;
        rows.rowY.put("module.list", y);
        float b = rows.row(g, x, y, w, lw, "Show in module list", "List it in the HUD's module list while on",
                module.showInModuleList() != module.defaultShowInModuleList(), a);
        boolean list = Controls.toggle(g, pre + "opt.list", right - Tokens.TOGGLE_W, b - Rows.ROW / 2f - Tokens.TOGGLE_H / 2f, module.showInModuleList());
        if (list != module.showInModuleList()) {
            module.setShowInModuleList(list);
        }
        rows.rowY.put("module.message", b);
        b = rows.row(g, x, b, w, lw, "Toggle message", "A small note when its key turns it on or off", !module.toggleMessage(), a);
        boolean msg = Controls.toggle(g, pre + "opt.msg", right - Tokens.TOGGLE_W, b - Rows.ROW / 2f - Tokens.TOGGLE_H / 2f, module.toggleMessage());
        if (msg != module.toggleMessage()) {
            module.setToggleMessage(msg);
        }
        boolean starred = Aqua.ui().isStarred(module.id());
        rows.rowY.put("module.star", b);
        b = rows.row(g, x, b, w, lw, "In the pause menu", "A quick switch for it when you pause, and in Control Centre", starred, a);
        boolean star = Controls.toggle(g, pre + "opt.star", right - Tokens.TOGGLE_W, b - Rows.ROW / 2f - Tokens.TOGGLE_H / 2f, starred);
        if (star != starred) {
            Aqua.ui().toggleStar(module.id());
        }
        boolean keyChanged = module.bind().isBound() && !Objects.equals(module.bind().display(), module.defaultBind().display());
        rows.rowY.put("module.key", b);
        b = rows.row(g, x, b, w, w - 150, "Key", "Press it in game to turn " + module.name() + " on or off", keyChanged, a);
        Controls.moduleKey(g, pre + "opt.key", right, b - Rows.ROW / 2f, module);
        return b;
    }

    private float actions(Gui g, float x, float y, float w) {
        float bw = (w - 20) / 3f;
        boolean tight = bw < 140;
        if (Controls.button(g, pre + "opt.copy", x, y, bw, 34, tight ? "Copy" : "Copy settings", Icon.COPY, Controls.Style.GLASS)) {
            MinecraftClient.getInstance().keyboard.setClipboard(module.exportConfig());
            Aqua.notifications().info(module.name(), "Settings copied to the clipboard");
        }
        if (Controls.button(g, pre + "opt.paste", x + bw + 10, y, bw, 34, tight ? "Paste" : "Paste settings", Icon.IMPORT, Controls.Style.GLASS)) {
            if (module.importConfig(MinecraftClient.getInstance().keyboard.getClipboard())) {
                Aqua.notifications().info(module.name(), "Settings pasted");
            } else {
                Aqua.notifications().warn(module.name(), "The clipboard does not hold settings for this module");
            }
        }
        boolean confirming = System.currentTimeMillis() < resetConfirm;
        String label = confirming ? (tight ? "Again" : "Click again") : tight ? "Reset" : "Reset to defaults";
        if (Controls.button(g, pre + "reset", x + (bw + 10) * 2, y, bw, 34, label, Icon.RESET, confirming ? Controls.Style.DANGER : Controls.Style.GLASS)) {
            if (confirming) {
                module.resetToDefaults();
                Aqua.config().markDirty();
                Aqua.notifications().info(module.name(), "Settings reset to defaults");
                resetConfirm = 0;
            } else {
                resetConfirm = System.currentTimeMillis() + 3000;
            }
        }
        return y + 34;
    }

    // ------------------------------------------------------------------ extras

    private float extras(Gui g, float x, float y, float w, float a) {
        String id = module.id();
        if (module instanceof HudWidget || id.equals("hud")) {
            if (Controls.button(g, pre + "x.layout", x, y, w, 36, "Edit HUD layout", Icon.MOVE, Controls.Style.GLASS)) {
                menu.openHudEditor();
            }
            y += 54;
        }
        if (id.equals("music") || id.equals("music_card")) {
            y = MusicPanel.render(g, pre + "music.", x, y, w, a) + 18;
        }
        if (id.equals("tp_macro")) {
            y = TpPanel.render(g, pre + "tp.", x, y, w, a) + 18;
        }
        if (id.equals("emotes")) {
            y = emotes(g, x, y, w, a) + Groups.GAP;
        }
        return y;
    }

    private float emotes(Gui g, float x, float y, float w, float a) {
        Skin.heading(g.ctx, "Play an emote", x + 4, y, a);
        Type.HINT.drawRight(g.ctx, "Only you see these", x + w - 4, y + 8, Colors.withAlpha(Tokens.textMuted(), a));
        y += 24;
        Emotes.Emote[] all = Emotes.Emote.values();
        int cols = columns(w);
        float gap = 10;
        float cw = (w - gap * (cols - 1)) / cols;
        float ch = 70;
        for (int i = 0; i < all.length; i++) {
            Emotes.Emote e = all[i];
            if (Looks.thumb(g, pre + "emote." + i, x + (i % cols) * (cw + gap), y + (i / cols) * (ch + gap), cw, ch,
                    new Looks.Thumb(e.label, "", Emotes.current() == e, null, Icon.SMILE, 0, () -> {}), a)) {
                Emotes.play(e);
            }
        }
        return y + (all.length + cols - 1) / cols * (ch + gap) - gap;
    }

    private float preview(Gui g, float x, float y, float w, float a) {
        // A 3D character hides worn cosmetics in game: show them on your own skin, and say so.
        Look look = Look.current();
        boolean hidden = module.id().equals("glass") && look.character() != null;
        if (hidden) {
            look = look.withCharacter(null);
        }
        float h = Math.min(250, w * 0.52f);
        table.draw(g, look, x, y, w, h, hidden ? "Turn off 3D Skins to show Glass" : "Drag to turn", a);
        return y + h;
    }

    // ------------------------------------------------------------------ style grid

    static int columns(float w) {
        return w >= 620 ? 5 : w >= 480 ? 4 : 3;
    }

    private float grid(Gui g, float x, float y, float w, float a) {
        List<Looks.Thumb> thumbs = Looks.thumbs(module);
        if (thumbs.isEmpty()) {
            return y;
        }
        DrawContext ctx = g.ctx;
        String title = switch (module.id()) {
            case "character_skin" -> "Character";
            case "knives" -> "Knife";
            case "kill_effects" -> "Effect";
            case "custom_sky" -> "Sky style";
            default -> "Style";
        };
        Skin.heading(ctx, title, x + 4, y, a);
        Type.HINT.drawRight(ctx, String.valueOf(thumbs.size()), x + w - 4, y + 8, Colors.withAlpha(Tokens.textMuted(), a));
        y += 24;
        String desc = null;
        for (Looks.Thumb t : thumbs) {
            if (t.selected()) {
                desc = t.desc();
            }
        }
        y = thumbs(g, pre + "thumb.", thumbs, x, y, w, a);
        if (desc != null && !desc.isEmpty()) {
            y += 10;
            for (String line : Rows.wrap(Type.BODY, desc, w - 8)) {
                Type.BODY.draw(ctx, line, x + 4, y, Colors.withAlpha(Tokens.textSecondary(), a));
                y += 16;
            }
        }
        return y + Groups.GAP;
    }

    /** A grid of picture cards; clicking one picks it. Returns the bottom. */
    static float thumbs(Gui g, String pre, List<Looks.Thumb> thumbs, float x, float y, float w, float a) {
        int cols = columns(w);
        float gap = 10;
        float cw = (w - gap * (cols - 1)) / cols;
        boolean looks = thumbs.get(0).look() != null;
        float ch = looks ? Math.min(150, cw * 1.12f) : thumbs.get(0).isSky() ? 92 : 80;
        for (int i = 0; i < thumbs.size(); i++) {
            Looks.Thumb t = thumbs.get(i);
            float cx = x + (i % cols) * (cw + gap);
            float cy = y + (i / cols) * (ch + gap);
            if (g.visible(cx, cy, cw, ch) && Looks.thumb(g, pre + i, cx, cy, cw, ch, t, a)) {
                t.select().run();
                Aqua.config().markDirty();
            }
        }
        return y + (thumbs.size() + cols - 1) / cols * (ch + gap) - gap;
    }

    /** The big switch of a module's header. */
    static final class Switch {
        private Switch() {}

        /** Returns true when clicked. */
        static boolean draw(Gui g, String id, float x, float y, float w, float h, boolean on) {
            float a = g.alpha;
            Spring s = g.spring(id + "#on", on ? 1f : 0f, Motion.SNAPPY).target(on);
            float t = s.get01();
            float hov = g.hoverFade(id, g.hover(x, y, w, h));
            Paint.fill(g.ctx, x, y, w, h, h / 2f, Colors.withAlpha(0xFFFFFFFF, (0.16f + 0.05f * hov) * (1f - t) * a));
            if (t > 0.01f) {
                Paint.gradientH(g.ctx, x, y, w, h, h / 2f, Colors.withAlpha(Tokens.gradientStart(), t * a), Colors.withAlpha(Tokens.gradientEnd(), t * a));
            }
            Paint.borderV(g.ctx, x, y, w, h, h / 2f, 1f, Colors.withAlpha(0xFF000000, 0.18f * a), Colors.withAlpha(0xFFFFFFFF, 0.14f * a));
            float k = h - 6;
            float kx = x + 3 + (w - 6 - k) * Math.max(-0.04f, Math.min(1.04f, s.get()));
            Paint.shadow(g.ctx, kx, y + 3, k, k, k / 2f, 6, 2, 0.32f * a);
            Paint.circle(g.ctx, kx + k / 2f, y + h / 2f, k / 2f, Colors.withAlpha(0xFFFFFFFF, a));
            if (g.click(x - 4, y - 4, w + 8, h + 8)) {
                UiSounds.toggle(!on);
                return true;
            }
            return false;
        }
    }
}
