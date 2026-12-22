package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Emotes;
import dev.aqua.client.cosmetic.Look;
import dev.aqua.client.cosmetic.character.Characters;
import dev.aqua.client.design.Logical;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.module.Module;
import dev.aqua.client.module.cosmetic.Cape;
import dev.aqua.client.module.cosmetic.CharacterSkin;
import dev.aqua.client.module.cosmetic.Hats;
import dev.aqua.client.module.cosmetic.KillEffects;
import dev.aqua.client.module.cosmetic.Knives;
import dev.aqua.client.module.cosmetic.Wings;
import dev.aqua.client.module.visual.CustomSky;
import dev.aqua.client.render.world.SkyTextures;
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
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A module's settings sheet: a centred modal with the module's icon, name and line; a live 3D
 * preview for looks worn by the player; the Enabled row; a grid of styles where a module has
 * them; one row per setting (label and sub-label left, control right); the module's own options
 * (module list, toggle message, pause menu, key, copy and paste); and a footer with Reset to
 * defaults and the Esc hint.
 */
final class Sheet {
    /** Settings shown as a thumbnail grid instead of a row. */
    private static final Set<String> GRID_SETTINGS = Set.of("character_skin/character", "knives/type", "wings/style", "hats/style",
            "cape/style", "kill_effects/effect", "custom_sky/mode");
    /** Modules whose look shows on the player model in the preview. */
    private static final Set<String> PREVIEW = Set.of("character_skin", "wings", "hats", "cape", "halo", "glass", "pharaoh_headdress");

    final Module module;
    private final MenuScreen menu;
    private final String pre;
    final Spring appear = new Spring(0f, Motion.STANDARD);
    private boolean closing;
    private final Spring scroll = new Spring(0f, Motion.GLIDE);
    private float scrollTarget;
    private float contentH;
    private float viewH;
    private final Rows rows;
    private float yaw;
    private boolean turning;
    private float turnStartX;
    private float turnStartYaw;
    private long resetConfirm;
    @Nullable private String focusSetting;
    private int focusFrames;

    Sheet(MenuScreen menu, Module module, @Nullable String focusSetting) {
        this.menu = menu;
        this.module = module;
        this.pre = "sheet." + module.id() + ".";
        this.focusSetting = focusSetting;
        this.rows = new Rows(pre);
        this.yaw = frontYaw();
        appear.target(1f);
        if (Motion.reduced()) {
            appear.snap(1f);
        }
    }

    void close() {
        if (!closing) {
            closing = true;
            appear.target(0f);
            if (Motion.reduced()) {
                appear.snap(0f);
            }
        }
    }

    boolean closing() {
        return closing;
    }

    boolean gone() {
        return closing && appear.get() < 0.02f;
    }

    /** Esc inside the sheet: close an open picker first. Returns true if handled. */
    boolean back() {
        return rows.back();
    }

    // ------------------------------------------------------------------ frame

    void render(Gui g, float w, float h, float dim) {
        DrawContext ctx = g.ctx;
        float ap = Math.max(0f, Math.min(1f, appear.get()));
        float a = ap * dim;
        boolean narrow = w < 700;
        float sw = narrow ? Math.min(w - 36, 380) : 460;
        float maxH = narrow ? h - 70 : Math.min(h - 96, 880);
        float headH = 96;
        float footH = 54;
        float sh = Math.min(maxH, headH + contentH + footH + 8);
        float x = (w - sw) / 2f;
        float y = narrow ? Math.max(48, (h - sh) / 2f + 10) : (h - sh) / 2f;
        // Open: rise a little and scale from 0.96 about the centre.
        float s = Motion.OPEN_SCALE + (1f - Motion.OPEN_SCALE) * ap;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(w / 2f, y + sh / 2f + (1f - ap) * 14f);
        ctx.getMatrices().scale(s, s);
        ctx.getMatrices().translate(-w / 2f, -(y + sh / 2f));
        g.alpha = a;
        Paint.modal(ctx, x, y, sw, sh, a);
        float p = 24;
        // A click outside the sheet closes it (when nothing else holds the mouse).
        if (!closing && g.capturing == null && g.overlay == null && (g.clicked || g.rightClicked) && !g.hover(x, y, sw, sh)
                && !g.blocked) {
            g.clicked = false;
            g.rightClicked = false;
            menu.closeSheet();
        }

        // Header.
        float tile = 46;
        Paint.iconTile(ctx, Catalog.icon(module), x + p, y + p, tile, Math.max(0f, Math.min(1f, g.onSpring(pre + "tile", module.isEnabled()))), a);
        float tx = x + p + tile + 16;
        float tw = sw - (tx - x) - p - 40;
        Type.SECTION_TITLE.draw(ctx, Type.SECTION_TITLE.fit(module.name(), tw), tx, y + p + 1, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.BODY.draw(ctx, Type.BODY.fit(Catalog.line(module), tw), tx, y + p + 28, Colors.withAlpha(Tokens.textSecondary(), a));
        if (Controls.close(g, pre + "close", x + sw - p - 32 + 6, y + p - 4)) {
            menu.closeSheet();
        }
        float top = y + headH - 4;
        Paint.hairline(ctx, x + p, top, sw - p * 2, a);
        float bottom = y + sh - footH;
        viewH = bottom - top;

        // Body.
        float max = Math.max(0, contentH - viewH + 6);
        float wheel = g.scrollIn(x, top, sw, viewH);
        if (wheel != 0) {
            scrollTarget -= wheel * 56f;
        }
        if (focusSetting != null && rows.rowY.containsKey(focusSetting) && focusFrames++ > 0) {
            scrollTarget = rows.rowY.get(focusSetting) - 60;
            rows.flash(focusSetting);
            // A colour opened from search shows its picker straight away.
            for (var st : module.settings()) {
                if (st.id().equals(focusSetting) && st instanceof dev.aqua.client.setting.ColorSetting) {
                    rows.openPicker(focusSetting);
                }
            }
            focusSetting = null;
        }
        scrollTarget = Math.max(0, Math.min(max, scrollTarget));
        scroll.target(scrollTarget);
        float sy = scroll.get();
        g.pushClip(x + 1, top + 1, sw - 2, viewH - 1);
        g.translate(0, top - sy);
        float cy = body(g, x + p, 12, sw - p * 2, a);
        contentH = cy + 10;
        g.untranslate();
        g.popClip();
        if (max > 1) {
            float th = Math.max(36, viewH * viewH / (viewH + max));
            float ty = top + 6 + (viewH - 12 - th) * (sy / max);
            Paint.gradientV(ctx, x + sw - 8, ty, 3, th, 1.5f, Colors.withAlpha(Tokens.gradientEnd(), 0.8f * a),
                    Colors.withAlpha(Tokens.gradientStart(), 0.8f * a));
        }

        // Footer.
        Paint.hairline(ctx, x + p, bottom, sw - p * 2, a);
        float fy = bottom + footH / 2f;
        boolean confirming = System.currentTimeMillis() < resetConfirm;
        String reset = confirming ? "Click again to reset" : "Reset to defaults";
        float rw = Type.BODY_MEDIUM.width(reset) + 24;
        boolean ro = g.hover(x + p - 6, fy - 14, rw + 12, 28);
        float rh = g.hoverFade(pre + "reset", ro);
        int rc = confirming ? Tokens.DANGER : Colors.lerp(Tokens.textMuted(), Tokens.textPrimary(), rh);
        Paint.icon(ctx, Icon.RESET, x + p, fy - 7, 14, Colors.withAlpha(rc, a));
        Type.BODY_MEDIUM.drawMid(ctx, reset, x + p + 22, fy, Colors.withAlpha(rc, a));
        if (g.click(x + p - 6, fy - 14, rw + 12, 28)) {
            if (confirming) {
                module.resetToDefaults();
                Aqua.config().markDirty();
                Aqua.notifications().info(module.name(), "Settings reset to defaults");
                resetConfirm = 0;
                UiSounds.click(0.9f);
            } else {
                resetConfirm = System.currentTimeMillis() + 3000;
                UiSounds.click(1f);
            }
        }
        float hintW = Type.HINT.width("to close");
        Type.HINT.drawRight(ctx, "to close", x + sw - p, fy, Colors.withAlpha(Tokens.textMuted(), a));
        Paint.keycap(ctx, "Esc", null, x + sw - p - hintW - 8 - 32, fy, 0, a);
        // Swallow clicks that land on the sheet so the grid underneath never sees them.
        if (g.hover(x, y, sw, sh)) {
            g.clicked = false;
            g.rightClicked = false;
            g.middleClicked = false;
            g.scroll = 0;
        }
        ctx.getMatrices().popMatrix();
    }

    // ------------------------------------------------------------------ body

    private float body(Gui g, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        rows.rowY.clear();
        if (PREVIEW.contains(module.id())) {
            y = preview(g, x, y, w, a) + 10;
        }
        // Enabled.
        y = rows.row(g, x, y, w, "Enabled", "Turn " + module.name() + " on or off", false, a);
        boolean on = Controls.toggle(g, pre + "enabled", x + w - Tokens.TOGGLE_W, y - Rows.ROW / 2f - Tokens.TOGGLE_H / 2f, module.isEnabled());
        if (on != module.isEnabled()) {
            ModuleGrid.toggle(module);
        }
        // What it does, plainly.
        List<String> lines = Rows.wrap(Type.CARD_DESC, module.description(), w);
        y += 10;
        for (String line : lines) {
            Type.CARD_DESC.draw(ctx, line, x, y, Colors.withAlpha(Tokens.textMuted(), a));
            y += 16;
        }
        y += 8;
        y = extras(g, x, y, w, a);
        y = grid(g, x, y, w, a);

        // The module's own settings first, then any named groups (a HUD element's "Look").
        java.util.LinkedHashMap<String, List<Setting<?>>> groups = new java.util.LinkedHashMap<>();
        groups.put("Settings", new ArrayList<>());
        for (Setting<?> s : module.settings()) {
            if (s.isVisible() && !GRID_SETTINGS.contains(module.id() + "/" + s.id())) {
                String group = module.settingGroup(s);
                groups.computeIfAbsent(group != null ? group : "Settings", k -> new ArrayList<>()).add(s);
            }
        }
        for (var e : groups.entrySet()) {
            if (e.getValue().isEmpty()) {
                continue;
            }
            y += 8;
            Paint.sectionLabel(ctx, e.getKey(), x, y + 8, a);
            y += 22;
            for (Setting<?> s : e.getValue()) {
                y = rows.setting(g, s, x, y, w, a);
            }
        }
        y += 14;
        Paint.sectionLabel(ctx, "Module", x, y + 8, a);
        y += 22;
        y = options(g, x, y, w, a);
        return y;
    }

    // ------------------------------------------------------------------ module options

    private float options(Gui g, float x, float y, float w, float a) {
        float right = x + w;
        rows.rowY.put("module.list", y);
        float b = rows.row(g, x, y, w, "Show in module list", "List it in the HUD's module list while on",
                module.showInModuleList() != module.defaultShowInModuleList(), a);
        boolean list = Controls.toggle(g, pre + "opt.list", right - Tokens.TOGGLE_W, b - Rows.ROW / 2f - Tokens.TOGGLE_H / 2f, module.showInModuleList());
        if (list != module.showInModuleList()) {
            module.setShowInModuleList(list);
        }
        y = b;
        rows.rowY.put("module.message", y);
        b = rows.row(g, x, y, w, "Toggle message", "A small note when its key turns it on or off", !module.toggleMessage(), a);
        boolean msg = Controls.toggle(g, pre + "opt.msg", right - Tokens.TOGGLE_W, b - Rows.ROW / 2f - Tokens.TOGGLE_H / 2f, module.toggleMessage());
        if (msg != module.toggleMessage()) {
            module.setToggleMessage(msg);
        }
        y = b;
        boolean starred = Aqua.ui().isStarred(module.id());
        rows.rowY.put("module.star", y);
        b = rows.row(g, x, y, w, "In the pause menu", "A quick switch for it when you pause", starred, a);
        boolean star = Controls.toggle(g, pre + "opt.star", right - Tokens.TOGGLE_W, b - Rows.ROW / 2f - Tokens.TOGGLE_H / 2f, starred);
        if (star != starred) {
            Aqua.ui().toggleStar(module.id());
        }
        y = b;
        boolean keyChanged = module.bind().isBound() && !java.util.Objects.equals(module.bind().display(), module.defaultBind().display());
        rows.rowY.put("module.key", y);
        b = rows.row(g, x, y, w, "Key", "Press it in game to turn " + module.name() + " on or off", keyChanged, a);
        Controls.moduleKey(g, pre + "opt.key", right, b - Rows.ROW / 2f, module);
        y = b + 14;
        float bw = (w - 10) / 2f;
        if (Controls.button(g, pre + "opt.copy", x, y, bw, 34, "Copy settings", Icon.COPY, Controls.Style.GLASS)) {
            MinecraftClient.getInstance().keyboard.setClipboard(module.exportConfig());
            Aqua.notifications().info(module.name(), "Settings copied to the clipboard");
        }
        if (Controls.button(g, pre + "opt.paste", x + bw + 10, y, bw, 34, "Paste settings", Icon.IMPORT, Controls.Style.GLASS)) {
            String clip = MinecraftClient.getInstance().keyboard.getClipboard();
            if (module.importConfig(clip)) {
                Aqua.notifications().info(module.name(), "Settings pasted");
            } else {
                Aqua.notifications().warn(module.name(), "The clipboard does not hold settings for this module");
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
            y += 48;
        }
        if (id.equals("music") || id.equals("music_card")) {
            y = MusicPanel.render(g, pre + "music.", x, y, w, a) + 12;
        }
        if (id.equals("tp_macro")) {
            y = TpPanel.render(g, pre + "tp.", x, y, w, a) + 12;
        }
        if (id.equals("emotes")) {
            y = emotes(g, x, y, w, a) + 12;
        }
        return y;
    }

    private float emotes(Gui g, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        Paint.sectionLabel(ctx, "Play an emote", x, y + 8, a);
        Type.HINT.drawRight(ctx, "Only you see these", x + w, y + 8, Colors.withAlpha(Tokens.textMuted(), a));
        y += 22;
        Emotes.Emote[] all = Emotes.Emote.values();
        int cols = 3;
        float gap = 9;
        float cw = (w - gap * (cols - 1)) / cols;
        float ch = 64;
        for (int i = 0; i < all.length; i++) {
            Emotes.Emote e = all[i];
            float cx = x + (i % cols) * (cw + gap);
            float cy = y + (i / cols) * (ch + gap);
            boolean sel = Emotes.current() == e;
            if (thumb(g, pre + "emote." + i, cx, cy, cw, ch, new Thumb(e.label, "", sel, null, Icon.SMILE, 0, () -> {}), a)) {
                Emotes.play(e);
            }
        }
        int rows = (all.length + cols - 1) / cols;
        return y + rows * (ch + gap) - gap;
    }

    // ------------------------------------------------------------------ preview

    private float preview(Gui g, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        // A 3D character hides worn cosmetics in game: show them on your own skin, and say so.
        Look look = Look.current();
        boolean hidden = module.id().equals("glass") && look.character() != null;
        if (hidden) {
            look = look.withCharacter(null);
        }
        Type.BODY_MEDIUM.drawMid(ctx, "Preview", x, y + 10, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.HINT.drawRight(ctx, hidden ? "Turn off 3D Skins to show Glass" : "Drag to turn", x + w, y + 10,
                Colors.withAlpha(hidden ? Tokens.gradientEnd() : Tokens.textMuted(), a));
        y += 24;
        float h = Math.min(190, w * 0.56f);
        stageBox(ctx, x, y, w, h, a);
        if (MinecraftClient.getInstance().player == null) {
            Type.BODY_MEDIUM.drawCentered(ctx, "Join a world to see yourself here", x + w / 2f, y + h / 2f,
                    Colors.withAlpha(Tokens.textSecondary(), a));
            return y + h;
        }
        boolean over = g.hover(x, y, w, h);
        if (g.clicked && over) {
            g.clicked = false;
            turning = true;
            turnStartX = g.mx;
            turnStartYaw = yaw;
        }
        if (turning) {
            if (!g.down) {
                turning = false;
            } else {
                yaw = turnStartYaw - (g.mx - turnStartX) * 0.9f;
            }
        } else if (!over) {
            yaw += 0.25f;
        }
        if (g.doubled && over) {
            yaw = frontYaw();
        }
        Stage.player(ctx, look, x, y + 6, w, h - 22, h * 0.36f, yaw, 0f);
        return y + h;
    }

    /** The preview's little stage: a violet sky fading into a lit grid floor. */
    static void stageBox(DrawContext ctx, float x, float y, float w, float h, float a) {
        Paint.gradientV(ctx, x, y, w, h, 14, Colors.withAlpha(0xFF0A0616, 0.95f * a), Colors.withAlpha(Colors.lerp(0xFF120A26, Tokens.accent(), 0.22f), 0.95f * a));
        float horizon = y + h * 0.66f;
        Paint.gradientV(ctx, x + 1, horizon - 26, w - 2, 30, 0, 0, Colors.withAlpha(Tokens.glow(1f), 0.28f * a));
        int line = Colors.withAlpha(Tokens.gradientEnd(), 0.35f * a);
        // Floor grid: horizontal lines closer together towards the horizon, rays from the centre.
        for (int i = 0; i < 6; i++) {
            float t = (float) Math.pow(i / 5f, 1.8f);
            float ly = horizon + (y + h - 2 - horizon) * t;
            Paint.fill(ctx, x + 1, ly, w - 2, Logical.hairline() * 1.5f, 0, Colors.fade(line, 0.5f + 0.5f * t));
        }
        float cx = x + w / 2f;
        for (int i = -6; i <= 6; i++) {
            float bx = cx + i * w * 0.16f;
            dev.aqua.client.render.R2D.line(ctx, cx + i * w * 0.03f, horizon, bx, y + h - 2, 1f, Colors.fade(line, 0.7f));
        }
        Paint.border(ctx, x, y, w, h, 14, 1f, Colors.withAlpha(0xFFFFFFFF, 0.08f * a));
    }

    /** Wings and capes are worn on the back: their preview starts from behind. */
    private float frontYaw() {
        return switch (module.id()) {
            case "wings", "cape" -> 155f;
            default -> 24f;
        };
    }

    // ------------------------------------------------------------------ style grids

    private record Thumb(String label, String desc, boolean selected, @Nullable Look look, @Nullable Icon icon, float yaw, Runnable select,
                         @Nullable CustomSky.Mode sky, @Nullable SkyTextures.Kind skyKind, int skyTint) {
        Thumb(String label, String desc, boolean selected, @Nullable Look look, @Nullable Icon icon, float yaw, Runnable select) {
            this(label, desc, selected, look, icon, yaw, select, null, null, 0xFFFFFFFF);
        }

        Thumb(String label, String desc, boolean selected, @Nullable Look look, @Nullable Icon icon, float yaw, Runnable select,
              @Nullable CustomSky.Mode sky) {
            this(label, desc, selected, look, icon, yaw, select, sky, null, 0xFFFFFFFF);
        }

        boolean isSky() {
            return sky != null || skyKind != null;
        }
    }

    private float grid(Gui g, float x, float y, float w, float a) {
        List<Thumb> thumbs = thumbs();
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
        Paint.sectionLabel(ctx, title, x, y + 8, a);
        String count = thumbs.size() + switch (module.id()) {
            case "character_skin" -> " looks";
            case "custom_sky" -> " skies";
            default -> " styles";
        };
        Type.HINT.drawRight(ctx, count, x + w, y + 8, Colors.withAlpha(Tokens.textMuted(), a));
        y += 24;
        int cols = 3;
        float gap = 9;
        float cw = (w - gap * (cols - 1)) / cols;
        boolean looks = thumbs.get(0).look() != null;
        float ch = looks ? 112 : thumbs.get(0).isSky() ? 84 : 70;
        int rows = (thumbs.size() + cols - 1) / cols;
        String desc = null;
        for (int i = 0; i < thumbs.size(); i++) {
            Thumb t = thumbs.get(i);
            int row = i / cols;
            int inRow = row == rows - 1 ? thumbs.size() - row * cols : cols;
            // The last row is centred, as in the reference.
            float rowX = x + (w - (inRow * cw + (inRow - 1) * gap)) / 2f;
            float cx = rowX + (i % cols) * (cw + gap);
            float cy = y + row * (ch + gap);
            if (thumb(g, pre + "thumb." + i, cx, cy, cw, ch, t, a)) {
                t.select().run();
            }
            if (t.selected()) {
                desc = t.desc();
            }
            if (g.hover(cx, cy, cw, ch) && !t.desc().isEmpty()) {
                g.tooltip(t.desc());
            }
        }
        y += rows * (ch + gap) - gap + 12;
        if (desc != null && !desc.isEmpty()) {
            Paint.circle(ctx, x + 4, y + 8, 2.4f, Colors.withAlpha(Tokens.accent(), a));
            for (String line : Rows.wrap(Type.CARD_DESC, desc, w - 16)) {
                Type.CARD_DESC.draw(ctx, line, x + 14, y, Colors.withAlpha(Tokens.textSecondary(), a));
                y += 16;
            }
            y += 6;
        }
        return y + 6;
    }

    /** One thumbnail: an image (a 3D look or an icon) over a label; selected = accent border and a tick. */
    private boolean thumb(Gui g, String id, float x, float y, float w, float h, Thumb t, float a) {
        String label = t.label();
        boolean selected = t.selected();
        Look look = t.look();
        Icon icon = t.icon();
        CustomSky.Mode sky = t.sky();
        float yaw = t.yaw();
        DrawContext ctx = g.ctx;
        boolean over = g.hover(x, y, w, h);
        float hov = g.hoverFade(id, over);
        float sel = g.spring(id + "#sel", selected ? 1f : 0f, Motion.FADE).target(selected).get01();
        float r = 12;
        Paint.fill(ctx, x, y, w, h, r, Colors.withAlpha(Colors.lerp(0xFF120B22, 0xFF1D1235, hov * 0.6f + sel * 0.4f), 0.9f * a));
        float imgH = h - 26;
        if (look != null) {
            Paint.gradientV(ctx, x + 3, y + 3, w - 6, imgH - 3, r - 3, Colors.withAlpha(0xFF0B0718, a),
                    Colors.withAlpha(Colors.lerp(0xFF140B28, Tokens.accent(), 0.18f), a));
            if (MinecraftClient.getInstance().player != null) {
                Stage.player(ctx, look, x + 3, y + 4, w - 6, imgH - 4, imgH * 0.38f, yaw + (over ? (System.currentTimeMillis() % 7200L) / 20f : 0f), 0f);
            }
        } else if (t.skyKind() != null) {
            // A real painting of the sky, made from the same generator as the sky itself.
            net.minecraft.util.Identifier pic = SkyTextures.thumbnail(t.skyKind());
            g.pushClip(x + 3, y + 3, w - 6, imgH - 3);
            if (pic != null) {
                dev.aqua.client.render.R2D.texture(ctx, pic, x + 3, y + 3, w - 6, imgH - 3, Colors.withAlpha(t.skyTint(), a));
            } else {
                Paint.gradientV(ctx, x + 3, y + 3, w - 6, imgH - 3, r - 3, Colors.withAlpha(0xFF0B0718, a), Colors.withAlpha(0xFF1A1030, a));
            }
            g.popClip();
        } else if (sky != null) {
            g.pushClip(x + 3, y + 3, w - 6, imgH - 3);
            skyArt(ctx, sky, x + 3, y + 3, w - 6, imgH - 3, r - 3, a);
            g.popClip();
        } else if (icon != null) {
            Paint.gradientV(ctx, x + 3, y + 3, w - 6, imgH - 3, r - 3, Colors.withAlpha(0xFF0B0718, a),
                    Colors.withAlpha(Colors.lerp(0xFF140B28, Tokens.accent(), 0.12f + 0.2f * sel), a));
            float is = Math.min(26, imgH - 14);
            Paint.icon(ctx, icon, x + w / 2f - is / 2f, y + 3 + (imgH - 3) / 2f - is / 2f, is,
                    Colors.withAlpha(Colors.lerp(Tokens.textSecondary(), 0xFFFFFFFF, Math.max(sel, hov * 0.5f)), a));
        }
        Type.CARD_DESC.drawCentered(ctx, Type.CARD_DESC.fit(label, w - 12), x + w / 2f, y + h - 13,
                Colors.withAlpha(Colors.lerp(Tokens.textSecondary(), Tokens.textPrimary(), Math.max(sel, hov)), a));
        Paint.border(ctx, x, y, w, h, r, sel > 0.5f ? 1.5f : 1f, Colors.lerp(Colors.withAlpha(0xFFFFFFFF, (0.07f + 0.08f * hov) * a),
                Colors.withAlpha(Tokens.gradientEnd(), 0.95f * a), sel));
        if (sel > 0.01f) {
            Paint.glow(ctx, x, y, w, h, r, 12, Tokens.glow(0.22f * sel * a));
            Paint.icon(ctx, Icon.CHECK, x + w - 20, y + 7, 12, Colors.withAlpha(0xFFFFFFFF, sel * a));
        }
        if (g.click(x, y, w, h)) {
            UiSounds.click(1.1f);
            return true;
        }
        return false;
    }

    /** A tiny painting of a sky style for its thumbnail. */
    private static void skyArt(DrawContext ctx, CustomSky.Mode mode, float x, float y, float w, float h, float r, float a) {
        float t = (System.currentTimeMillis() % 600_000L) / 1000f;
        switch (mode) {
            case TOPOGRAPHIC -> {
                Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(0xFFBDEFF4, a), Colors.withAlpha(0xFF6FD3E2, a));
                for (int i = 0; i < 5; i++) {
                    float ly = y + h * (0.22f + i * 0.17f);
                    int steps = 28;
                    for (int k = 0; k < steps; k++) {
                        float sx = x + k * w / steps;
                        float wave = (float) Math.sin(k * 0.28f + i * 1.3f + t * 0.4f) * 3f;
                        Paint.fill(ctx, sx, ly + wave, w / steps + 0.6f, 1.1f, 0.5f, Colors.withAlpha(0xFF101A20, 0.4f * a));
                    }
                }
            }
            case GRADIENT -> Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(0xFF6FA8F2, a), Colors.withAlpha(0xFFF6C5A8, a));
            case NEBULA -> {
                Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(0xFF07040F, a), Colors.withAlpha(0xFF1E0D3C, a));
                Paint.radial(ctx, x + w * 0.35f, y + h * 0.55f, h * 1.3f, Colors.withAlpha(0xFF8A2BE2, 0.55f * a));
                Paint.radial(ctx, x + w * 0.7f, y + h * 0.35f, h * 0.9f, Colors.withAlpha(0xFFE040A0, 0.35f * a));
                Paint.stars(ctx, x, y, w, h, t, a);
            }
            case AURORA -> {
                Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(0xFF040A16, a), Colors.withAlpha(0xFF0A1C2C, a));
                for (int k = 0; k < 6; k++) {
                    float cx = x + w * (0.1f + k * 0.16f);
                    float cy = y + h * (0.45f + 0.12f * (float) Math.sin(k * 1.1f + t * 0.6f));
                    Paint.radial(ctx, cx, cy, h * 0.75f, Colors.withAlpha(k % 2 == 0 ? 0xFF2BE3A0 : 0xFF3FB6E8, 0.42f * a));
                }
                Paint.stars(ctx, x, y, w, h * 0.5f, t, 0.7f * a);
            }
            case CELLS -> {
                Paint.gradientV(ctx, x, y, w, h, r, Colors.withAlpha(0xFF140404, a), Colors.withAlpha(0xFF3A0E04, a));
                for (int k = 0; k < 5; k++) {
                    float cx = x + w * (0.12f + k * 0.2f);
                    float cy = y + h * (0.7f + 0.15f * (float) Math.sin(k * 2.3f + t * 0.5f));
                    Paint.radial(ctx, cx, cy, h * 0.6f, Colors.withAlpha(0xFFFF4A12, 0.55f * a));
                }
            }
        }
    }

    @SuppressWarnings("unchecked")
    private List<Thumb> thumbs() {
        List<Thumb> out = new ArrayList<>();
        Look base = Look.current();
        switch (module.id()) {
            case "character_skin" -> {
                CharacterSkin cs = (CharacterSkin) module;
                out.add(new Thumb("Your skin", "Your normal Minecraft skin", !cs.isEnabled(), base.withCharacter(null), null, 20,
                        () -> cs.setEnabled(false, false)));
                for (Characters c : Characters.values()) {
                    out.add(new Thumb(c.label, c.description, cs.isEnabled() && cs.character() == c, base.withCharacter(c), null, 20, () -> {
                        cs.select(c);
                        cs.setEnabled(true, false);
                    }));
                }
            }
            case "wings" -> {
                EnumSetting<Wings.Style> st = (EnumSetting<Wings.Style>) find("style");
                for (Wings.Style s : Wings.Style.values()) {
                    out.add(new Thumb(s.displayName(), "", st.get() == s, base.withWings(s), null, 150, () -> {
                        st.set(s);
                        module.setEnabled(true, false);
                    }));
                }
            }
            case "hats" -> {
                EnumSetting<Hats.Style> st = (EnumSetting<Hats.Style>) find("style");
                for (Hats.Style s : Hats.Style.values()) {
                    out.add(new Thumb(s.displayName(), "", st.get() == s, base.withHat(s), null, 20, () -> {
                        st.set(s);
                        module.setEnabled(true, false);
                    }));
                }
            }
            case "cape" -> {
                EnumSetting<Cape.Style> st = (EnumSetting<Cape.Style>) find("style");
                for (Cape.Style s : Cape.Style.values()) {
                    out.add(new Thumb(s.displayName(), "", st.get() == s, base.withCape(s), null, 160, () -> {
                        st.set(s);
                        module.setEnabled(true, false);
                    }));
                }
            }
            case "knives" -> {
                Knives km = (Knives) module;
                for (Knives.Type k : Knives.Type.values()) {
                    Icon icon = switch (k) {
                        case KARAMBIT -> Icon.KNIFE_KARAMBIT;
                        case BUTTERFLY -> Icon.KNIFE_BUTTERFLY;
                        case BAYONET -> Icon.KNIFE_BAYONET;
                        case STILETTO -> Icon.KNIFE_DAGGER;
                        case KATANA -> Icon.KNIFE_KATANA;
                        default -> Icon.SWORD;
                    };
                    String desc = k.sword ? "A fantasy sword in place of your sword; press Y to inspect"
                            : "Changes how swords look in your hands; press Y to inspect";
                    out.add(new Thumb(k.displayName(), desc, km.type() == k, null, icon, 0, () -> {
                        km.select(k);
                        km.setEnabled(true, false);
                    }));
                }
            }
            case "custom_sky" -> {
                EnumSetting<CustomSky.Mode> st = (EnumSetting<CustomSky.Mode>) find("mode");
                EnumSetting<CustomSky.Nebula> pal = (EnumSetting<CustomSky.Nebula>) find("nebula");
                CustomSky cs = (CustomSky) module;
                // Every painted sky first, as its own picture, then the drawn styles.
                for (CustomSky.Nebula n : CustomSky.Nebula.values()) {
                    boolean on = st.get() == CustomSky.Mode.NEBULA && pal.get() == n;
                    out.add(new Thumb(n.displayName(), n.description(), on, null, null, 0, () -> {
                        st.set(CustomSky.Mode.NEBULA);
                        pal.set(n);
                        module.setEnabled(true, false);
                    }, null, n.kind(), n == CustomSky.Nebula.AETHER ? cs.aetherColour() : 0xFFFFFFFF));
                }
                for (CustomSky.Mode m : CustomSky.Mode.values()) {
                    if (m == CustomSky.Mode.NEBULA) {
                        continue;
                    }
                    String desc = switch (m) {
                        case TOPOGRAPHIC -> "Contour lines drawn across a pale sky.";
                        case GRADIENT -> "A calm fade from the sky to the horizon.";
                        case NEBULA -> "A luminous nebula over a quiet field of stars.";
                        case AURORA -> "Curtains of green light drifting over the night.";
                        case CELLS -> "Molten cells that glow and slowly shift.";
                    };
                    out.add(new Thumb(m.displayName(), desc, st.get() == m, null, null, 0, () -> {
                        st.set(m);
                        module.setEnabled(true, false);
                    }, m));
                }
            }
            case "kill_effects" -> {
                EnumSetting<KillEffects.Effect> st = (EnumSetting<KillEffects.Effect>) find("effect");
                Icon[] icons = {Icon.BOLT, Icon.DROP, Icon.SPARKLE, Icon.DROP, Icon.STAR, Icon.SUN};
                for (KillEffects.Effect e : KillEffects.Effect.values()) {
                    out.add(new Thumb(e.displayName(), "Plays where something you hit is defeated", st.get() == e, null,
                            icons[e.ordinal() % icons.length], 0, () -> {
                        st.set(e);
                        module.setEnabled(true, false);
                    }));
                }
            }
            default -> {
            }
        }
        return out;
    }

    private Setting<?> find(String id) {
        for (Setting<?> s : module.settings()) {
            if (s.id().equals(id)) {
                return s;
            }
        }
        throw new IllegalStateException(module.id() + "/" + id);
    }

    // ------------------------------------------------------------------ text

}
