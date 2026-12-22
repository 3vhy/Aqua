package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.Setting;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** How Aqua looks and behaves, in groups, with a filter. Colours live on Themes and keys on Keyboard. */
final class SettingsPage implements Page {
    /** Which option belongs where; one that is in no list lands in the last group, so none can be missing. */
    private static final Map<String, List<String>> GROUPS = new LinkedHashMap<>();

    static {
        GROUPS.put("Menu", List.of("menu_scale", "menu_dim", "full_blur", "menu_dock", "dock_magnify", "menu_restore"));
        GROUPS.put("Glass", List.of("style", "hud_glass", "glass_clarity", "glass_tint", "glass_blur", "glass_refraction"));
        GROUPS.put("Motion and effects", List.of("reduced_motion", "animation_speed", "quality", "shadows", "effect_intensity", "color_sync"));
        GROUPS.put("Sounds and notices", List.of("sounds", "sound_volume", "notification_style", "toggle_notifications"));
        GROUPS.put("Minecraft's menus", List.of("custom_title", "title_scene", "custom_pause", "vanilla_style"));
    }

    private final MenuScreen menu;
    private final Rows rows = new Rows("settings.");
    private final Groups groups = new Groups();
    private String filter = "";
    private long resetConfirm;

    SettingsPage(MenuScreen menu) {
        this.menu = menu;
    }

    @Override
    public String title() {
        return "Settings";
    }

    @Override
    public boolean back() {
        if (!filter.isEmpty()) {
            filter = "";
            return true;
        }
        return rows.back();
    }

    @Override
    public float toolbar(Gui g, float right, float cy) {
        float w = 190;
        Controls.textBox(g, "settings.filter", right - w, cy - 16, w, 32, filter, "Filter", 40, Icon.SEARCH, v -> filter = v, null);
        return right - w;
    }

    @Override
    public float render(Gui g, float x, float y, float w) {
        float cw = Math.min(w, 760);
        x += (w - cw) / 2f;
        String q = filter.strip().toLowerCase(Locale.ROOT);
        Set<Setting<?>> left = new LinkedHashSet<>(Aqua.ui().all());
        boolean any = false;
        if (q.isEmpty()) {
            y = links(g, x, y, cw) + Groups.GAP;
        }
        for (Map.Entry<String, List<String>> e : GROUPS.entrySet()) {
            List<Setting<?>> list = new ArrayList<>();
            for (String id : e.getValue()) {
                for (Setting<?> s : Aqua.ui().all()) {
                    if (s.id().equals(id)) {
                        left.remove(s);
                        list.add(s);
                    }
                }
            }
            float ny = group(g, e.getKey(), list, q, x, y, cw);
            any |= ny > y;
            y = ny;
        }
        float ny = group(g, "More", new ArrayList<>(left), q, x, y, cw);
        ny = group(g, "HUD", Aqua.hud().settings(), q, x, ny, cw);
        any |= ny > y;
        y = ny;
        if (!q.isEmpty()) {
            if (!any) {
                Type.ROW.drawCentered(g.ctx, "No setting matches “" + filter.strip() + "”", x + cw / 2f, y + 60, Colors.withAlpha(Tokens.textSecondary(), g.alpha));
                y += 120;
            }
            return y;
        }
        return groups.draw(g, "reset", "Start over", x, y, cw, 14, this::reset);
    }

    private float group(Gui g, String title, List<Setting<?>> list, String q, float x, float y, float w) {
        List<Setting<?>> show = new ArrayList<>();
        for (Setting<?> s : list) {
            if (s.isVisible() && (q.isEmpty() || s.name().toLowerCase(Locale.ROOT).contains(q) || s.description().toLowerCase(Locale.ROOT).contains(q))) {
                show.add(s);
            }
        }
        if (show.isEmpty()) {
            return y;
        }
        return groups.draw(g, title, title, x, y, w, (gg, px, py, pw) -> {
            for (Setting<?> s : show) {
                py = rows.setting(gg, s, px, py, pw, gg.alpha);
            }
            return py;
        }) + Groups.GAP;
    }

    /** The three pages that hold what older versions kept here. */
    private float links(Gui g, float x, float y, float w) {
        Tab[] to = {Tab.THEMES, Tab.KEYS, null};
        String[] names = {"Themes", "Keyboard", "HUD editor"};
        String[] subs = {"Colour and glass", "Every key", "Move what is on screen"};
        float gap = 12;
        float cw = (w - gap * 2) / 3f;
        float h = 64;
        for (int i = 0; i < 3; i++) {
            float cx = x + i * (cw + gap);
            String id = "settings.go." + i;
            g.place(id, cx, y, cw, h);
            float hov = g.hoverFade(id, g.hover(cx, y, cw, h));
            Skin.card(g.ctx, cx, y, cw, h, 14, hov, 0, Tokens.accent(), g.alpha);
            boolean text = cw > 130;
            Tab t = to[i] != null ? to[i] : Tab.HUD;
            Skin.tile(g.ctx, to[i] != null ? t.icon : Icon.LAYOUT, text ? cx + 14 : cx + cw / 2f - 18, y + 14, 36, t.top, t.bottom, g.alpha);
            if (text) {
                Type.ROW.draw(g.ctx, Type.ROW.fit(names[i], cw - 74), cx + 62, y + 14, Colors.withAlpha(Tokens.textPrimary(), g.alpha));
                Type.BODY.draw(g.ctx, Type.BODY.fit(subs[i], cw - 74), cx + 62, y + 33, Colors.withAlpha(Tokens.textSecondary(), g.alpha));
            } else if (g.hover(cx, y, cw, h)) {
                g.tooltip(names[i]);
            }
            if (g.click(cx, y, cw, h)) {
                UiSounds.click(1.05f);
                if (to[i] != null) {
                    menu.openTab(to[i]);
                } else {
                    menu.openHudEditor();
                }
            }
        }
        return y + h;
    }

    private float reset(Gui g, float x, float y, float w) {
        float bw = Math.min(250, w);
        boolean confirming = System.currentTimeMillis() < resetConfirm;
        boolean beside = w - bw > 260;
        float ty = y;
        for (String line : Rows.wrap(Type.BODY, "Puts every module, the config in use and these options back to how Aqua came.", beside ? w - bw - 20 : w)) {
            Type.BODY.draw(g.ctx, line, x, ty, Colors.withAlpha(Tokens.textSecondary(), g.alpha));
            ty += 17;
        }
        float by = beside ? y : ty + 8;
        if (Controls.button(g, "settings.reset", x + w - bw, by, bw, 36, confirming ? "Click again to reset" : "Reset everything", Icon.RESET,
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
            }
        }
        return Math.max(ty, by + 36);
    }
}
