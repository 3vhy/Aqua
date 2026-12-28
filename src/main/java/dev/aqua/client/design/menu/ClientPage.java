package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Logo;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.Setting;
import dev.aqua.client.theme.Theme;
import dev.aqua.client.theme.ThemeManager;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/** Aqua itself: one card for each group of options, which opens them in a panel. */
final class ClientPage implements Page {
    /** Which option belongs where; one that is in no group shows up under Interface, so none can be missing. */
    private enum Group {
        INTERFACE("Interface", "Your colour, scale and the look of the menu", Icon.MONITOR, "logo_tint", "logo_color", "menu_scale", "color_sync", "menu_dim", "full_blur"),
        GLASS("Glass", "How clear, dark and bent the glass is", Icon.DROP, "style", "hud_glass", "glass_clarity", "glass_tint", "glass_blur", "glass_refraction"),
        MOTION("Motion and effects", "How much moves, and how fast", Icon.WAVE, "reduced_motion", "animation_speed", "quality", "shadows", "effect_intensity"),
        SOUNDS("Sounds and notices", "Clicks, volume and little messages", Icon.BELL, "sounds", "sound_volume", "notification_style", "toggle_notifications"),
        SCREENS("Minecraft's menus", "The title screen, the pause menu and every button", Icon.LAYOUT, "custom_title", "title_scene", "title_place", "title_hour", "title_headline",
                "title_character", "custom_pause", "vanilla_style", "glass_inventory"),
        HUD("HUD", "Scale, snapping and what is on your screen", Icon.GRID);

        final String title;
        final String line;
        final Icon icon;
        final List<String> ids;

        Group(String title, String line, Icon icon, String... ids) {
            this.title = title;
            this.line = line;
            this.icon = icon;
            this.ids = List.of(ids);
        }

        List<Setting<?>> settings() {
            if (this == HUD) {
                return Aqua.hud().settings();
            }
            List<Setting<?>> out = new ArrayList<>();
            for (String id : ids) {
                Aqua.ui().all().stream().filter(s -> s.id().equals(id)).forEach(out::add);
            }
            if (this == INTERFACE) {
                Aqua.ui().all().stream().filter(s -> s.id().equals("language")).forEach(out::add);
                for (Setting<?> s : Aqua.ui().all()) {
                    if (java.util.Arrays.stream(values()).noneMatch(g -> g.ids.contains(s.id())) && !s.id().equals("language")) {
                        out.add(s);
                    }
                }
            }
            return out;
        }
    }

    private record Card(String id, Icon icon, String title, String line, Runnable open) {}

    private final MenuScreen menu;
    private long resetConfirm;

    ClientPage(MenuScreen menu) {
        this.menu = menu;
    }

    @Override
    public String title() {
        return "Client";
    }

    @Override
    public String hint() {
        return "Click to open  ·  Esc for the orbit";
    }

    private List<Card> cards() {
        List<Card> out = new ArrayList<>();
        for (Group g : Group.values()) {
            out.add(new Card(g.name(), g.icon, g.title, g.line, () -> menu.openPanel(new Panel(g.icon, g.title, g.line, new Options(g), "client." + g.name() + ".", null))));
        }
        out.add(new Card("layout", Icon.MOVE, "HUD editor", "Drag anything on your screen", menu::openHudEditor));
        out.add(new Card("keys", Icon.KEYBOARD, "Keyboard", "Every key, and what shares it", () -> menu.openTab(Tab.KEYS)));
        out.add(new Card("centre", Icon.SWITCHES, "Control Centre", "The switches and sliders used most", menu::toggleControlCentre));
        if (menu.canOpenInAir()) {
            out.add(new Card("air", Icon.FLOAT, "Menu in the air", "Leaves this menu floating in the world", menu::openInAir));
        }
        boolean sure = System.currentTimeMillis() < resetConfirm;
        out.add(new Card("reset", Icon.RESET, sure ? "Click again to reset" : "Start over", "Every module and option as Aqua came", this::reset));
        return out;
    }

    private void reset() {
        if (System.currentTimeMillis() < resetConfirm) {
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

    @Override
    public float render(Gui g, float x, float y, float w) {
        DrawContext ctx = g.ctx;
        float a = g.alpha;
        List<Card> cards = cards();
        int cols = Lens.columns(w);
        float gap = ModulesPage.GAP;
        float cw = (w - gap * (cols - 1)) / cols;
        float h = ModulesPage.CARD_H;
        for (int i = 0; i < cards.size(); i++) {
            Card c = cards.get(i);
            float cx = x + i % cols * (cw + gap);
            float cy = y + i / cols * (h + gap);
            String id = "client.card." + c.id;
            g.place(id, cx, cy, cw, h);
            float hov = g.hoverFade(id, g.hover(cx, cy, cw, h));
            if (g.visible(cx - 20, cy - 20, cw + 40, h + 40)) {
                boolean danger = c.id.equals("reset") && System.currentTimeMillis() < resetConfirm;
                ctx.getMatrices().pushMatrix();
                ctx.getMatrices().translate(0, -2.6f * hov);
                Paint.card(ctx, cx, cy, cw, h, hov, 0, a);
                Paint.iconTile(ctx, c.icon, cx + 22, cy + 22, 50, 0, a);
                Paint.icon(ctx, Icon.CHEVRON_RIGHT, cx + cw - 38 + 3 * hov, cy + 39, 16, Colors.withAlpha(Colors.lerp(Tokens.iconOff(), Tokens.textPrimary(), hov), a));
                Type.CARD_TITLE.draw(ctx, Type.CARD_TITLE.fit(c.title, cw - 44), cx + 22, cy + 81, Colors.withAlpha(danger ? Tokens.DANGER : Tokens.textPrimary(), a));
                Type.CARD_DESC.draw(ctx, Type.CARD_DESC.fit(c.line, cw - 44), cx + 22, cy + 105, Colors.withAlpha(Tokens.textSecondary(), a));
                ctx.getMatrices().popMatrix();
            }
            if (g.click(cx, cy, cw, h)) {
                UiSounds.click(1.05f);
                c.open.run();
            }
        }
        return y + (cards.size() + cols - 1) / cols * (h + gap) - gap;
    }

    // ------------------------------------------------------------------ one group, in a panel

    private static final class Options implements Page {
        private final Group group;
        private final Rows rows;
        private final Controls.PickerState picker = new Controls.PickerState();
        private boolean custom;

        Options(Group group) {
            this.group = group;
            this.rows = new Rows("client." + group.name() + ".");
        }

        @Override
        public String title() {
            return group.title;
        }

        @Override
        public boolean back() {
            if (custom) {
                custom = false;
                return true;
            }
            return rows.back();
        }

        @Override
        public float render(Gui g, float x, float y, float w) {
            if (group == Group.INTERFACE) {
                y = accent(g, x, y, w) + 4;
            }
            for (Setting<?> s : group.settings()) {
                if (s.isVisible()) {
                    if (s == Aqua.ui().logoTint) {
                        // The logo as it looks now, in a tile of its own before the text.
                        Paint.fill(g.ctx, x, y + 6, 40, 40, 12, Colors.withAlpha(0xFF000000, 0.28f * g.alpha));
                        Paint.border(g.ctx, x, y + 6, 40, 40, 12, 1f, Colors.withAlpha(0xFFFFFFFF, 0.09f * g.alpha));
                        Logo.draw(g.ctx, x + 20, y + 26, 34, g.alpha);
                        y = rows.setting(g, s, x + 54, y, w - 54, g.alpha);
                    } else {
                        y = rows.setting(g, s, x, y, w, g.alpha);
                    }
                }
            }
            return y;
        }

        /** Every accent as a round swatch, and a ring of colours for one of your own. */
        private float accent(Gui g, float x, float y, float w) {
            DrawContext ctx = g.ctx;
            float a = g.alpha;
            ThemeManager tm = Aqua.themes();
            Type.ROW.draw(ctx, "Accent colour", x, y + 4, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.BODY.draw(ctx, Type.BODY.fit("One colour for the menu, the HUD and your effects", w - 100), x, y + 25, Colors.withAlpha(Tokens.textSecondary(), 0.86f * a));
            String now = tm.presetName();
            Type.CARD_DESC.drawRight(ctx, now, x + w, y + 22, Colors.withAlpha(Tokens.textSecondary(), a));
            float nx = x + w - Type.CARD_DESC.width(now) - 14;
            Paint.radial(ctx, nx, y + 22, 12, Colors.withAlpha(Tokens.accent(), 0.5f * a));
            Paint.circle(ctx, nx, y + 22, 4.5f, Colors.withAlpha(Tokens.gradientEnd(), a));
            y += 52;
            Theme[] all = Theme.ACCENTS;
            int n = all.length + 1;
            int cols = w >= 480 ? n : (n + 1) / 2;
            float step = w / cols;
            for (int i = 0; i < n; i++) {
                float cx = x + (i % cols + 0.5f) * step;
                float cy = y + 22 + (i / cols) * 68;
                boolean own = i == all.length;
                String name = own ? "Custom" : all[i].name();
                boolean on = now.equals(name);
                String id = "accent." + name;
                g.place(id, cx - 18, cy - 18, 36, 36);
                boolean over = g.hover(cx - step / 2f, cy - 22, step, 60);
                float hov = g.hoverFade(id, over);
                float sel = g.spring(id + "#sel", on ? 1f : 0f, Motion.SNAPPY).target(on).get01();
                float r = 16 + 1.5f * Math.max(hov, sel);
                if (own) {
                    wheel(ctx, cx, cy, r, a);
                    Paint.icon(ctx, Icon.PLUS, cx - 5, cy - 5, 10, Colors.withAlpha(0xFFFFFFFF, a));
                } else {
                    int c = Colors.lerp(all[i].accent(), all[i].accent2(), 0.55f);
                    Paint.gradientV(ctx, cx - r, cy - r, r * 2, r * 2, r, Colors.withAlpha(Colors.lerp(c, 0xFFFFFFFF, 0.22f), a), Colors.withAlpha(Colors.lerp(c, 0xFF000000, 0.12f), a));
                }
                if (sel > 0.01f) {
                    float rr = r + 4.5f;
                    Paint.border(ctx, cx - rr, cy - rr, rr * 2, rr * 2, rr, 1.8f, Colors.withAlpha(0xFFFFFFFF, sel * a));
                }
                (on ? Type.BODY_MEDIUM : Type.BODY).drawCentered(ctx, name, cx, cy + 34, Colors.withAlpha(Colors.lerp(Tokens.textMuted(), Tokens.textPrimary(), Math.max(sel, hov * 0.6f)), a));
                if (g.click(cx - step / 2f, cy - 22, step, 66)) {
                    UiSounds.click(1.1f);
                    if (own) {
                        custom = !on || !custom;
                        if (!on) {
                            tm.setAccent(Tokens.accent());
                        }
                    } else {
                        custom = false;
                        tm.select(name);
                    }
                }
            }
            y += (n + cols - 1) / cols * 68 + 6;
            if (custom && now.equals("Custom")) {
                y = Controls.picker(g, "client.accent", picker, x, y, w, Tokens.accent(), false, tm::setAccent) + 14;
            }
            Paint.hairline(ctx, x, y, w, a);
            return y;
        }

        private static void wheel(DrawContext ctx, float cx, float cy, float r, float a) {
            int n = 36;
            for (int i = 0; i < n; i++) {
                double t = i * 2 * Math.PI / n;
                Paint.circle(ctx, cx + (float) Math.cos(t) * (r - 2.2f), cy + (float) Math.sin(t) * (r - 2.2f), 2.6f, Colors.withAlpha(Colors.hsv(i / (float) n, 0.75f, 1f, 255), a));
            }
        }
    }
}
