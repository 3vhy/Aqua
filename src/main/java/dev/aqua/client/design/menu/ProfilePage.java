package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Look;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.social.Friends;
import dev.aqua.client.social.Social;
import dev.aqua.client.util.Session;
import dev.aqua.client.util.Stats;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** You: your player in 3D, how long you have played, what you use most, and your starred modules. */
final class ProfilePage implements Page {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.UK);

    private final MenuScreen menu;
    private final Turntable table = new Turntable(20);
    private final Groups groups = new Groups();

    ProfilePage(MenuScreen menu) {
        this.menu = menu;
    }

    @Override
    public String title() {
        return "Profile";
    }

    @Override
    public float render(Gui g, float x, float y, float w) {
        float a = g.alpha;
        boolean wide = w >= 560;
        float tw = wide ? Math.min(290, w * 0.38f) : w;
        float th = wide ? 380 : 250;
        table.draw(g, Look.current(), x, y, tw, th, "", a);
        float rx = wide ? x + tw + 18 : x;
        float rw = wide ? w - tw - 18 : w;
        float ry = wide ? y : y + th + 16;
        ry = who(g, rx, ry, rw, a) + 18;
        ry = stats(g, rx, ry, rw, a) + 14;
        ry = week(g, rx, ry, rw, wide ? Math.max(130, y + th - ry) : 150, a);
        y = Math.max(ry, wide ? y + th : 0) + Groups.GAP;
        return lists(g, x, y, w);
    }

    private float who(Gui g, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        String name = MinecraftClient.getInstance().getSession().getUsername();
        Avatar.draw(ctx, x + 26, y + 26, 52, a);
        float bw = Controls.buttonWidth("Edit your look", Icon.HANGER);
        boolean beside = w > 330 + bw * 0.4f;
        Type.PAGE_TITLE.draw(ctx, Type.PAGE_TITLE.fit(name, w - 68 - (beside ? bw + 10 : 0)), x + 66, y - 1, Colors.withAlpha(Tokens.textPrimary(), a));
        String number = Social.myNumber();
        String line = !number.isEmpty() ? "Aqua number " + number
                : Stats.since() > 0 ? "With Aqua since " + DAY.format(Instant.ofEpochMilli(Stats.since()).atZone(ZoneId.systemDefault())) : "Welcome to Aqua";
        Type.BODY.draw(ctx, Type.BODY.fit(line, w - 68 - (beside ? bw + 10 : 0)), x + 67, y + 37, Colors.withAlpha(Tokens.textSecondary(), a));
        float by = beside ? y + 9 : y + 64;
        if (Controls.button(g, "profile.look", beside ? x + w - bw : x, by, beside ? bw : w, 34, "Edit your look", Icon.HANGER, Controls.Style.GLASS)) {
            menu.openTab(Tab.WARDROBE);
        }
        return beside ? y + 54 : y + 98;
    }

    private float stats(Gui g, float x, float y, float w, float a) {
        int on = 0;
        for (Module m : Aqua.modules().all()) {
            on += m.isEnabled() ? 1 : 0;
        }
        String[][] tiles = {{Stats.words(Session.durationMs()), "This session"}, {Stats.words(Stats.playMs()), "Played in all"}, {String.valueOf(Stats.sessions()), "Sessions"},
                {Stats.words(Stats.longestMs()), "Longest session"}, {on + " of " + Aqua.modules().all().size(), "Modules on"},
                {String.valueOf(Friends.all().size() + Social.friends().size()), "Friends"}};
        Icon[] icons = {Icon.TIMER, Icon.CLOCK, Icon.PLAY, Icon.STAR, Icon.GRID, Icon.HEART};
        Tab[] tones = {Tab.HUD, Tab.PROFILE, Tab.PLAYER, Tab.UTILITY, Tab.RENDER, Tab.FRIENDS};
        int cols = w >= 380 ? 3 : 2;
        float gap = 10;
        float cw = (w - gap * (cols - 1)) / cols;
        float h = 74;
        for (int i = 0; i < tiles.length; i++) {
            float cx = x + (i % cols) * (cw + gap);
            float cy = y + (i / cols) * (h + gap);
            Skin.card(g.ctx, cx, cy, cw, h, 14, 0, 0, 0, a);
            Type.SECTION_TITLE.draw(g.ctx, Type.SECTION_TITLE.fit(tiles[i][0], cw - 24), cx + 13, cy + 33, Colors.withAlpha(Tokens.textPrimary(), a));
            Paint.icon(g.ctx, icons[i], cx + 13, cy + 13, 13, Colors.withAlpha(tones[i].top, a));
            Type.BODY.draw(g.ctx, Type.BODY.fit(tiles[i][1], cw - 42), cx + 32, cy + 12, Colors.withAlpha(Tokens.textSecondary(), a));
        }
        return y + (tiles.length + cols - 1) / cols * (h + gap) - gap;
    }

    /** The last seven days as bars. */
    private float week(Gui g, float x, float y, float w, float h, float a) {
        DrawContext ctx = g.ctx;
        Skin.card(ctx, x, y, w, h, 14, 0, 0, 0, a);
        LocalDate today = LocalDate.now();
        long max = 1;
        long sum = 0;
        for (int i = 0; i < 7; i++) {
            long v = Stats.day(today.minusDays(i));
            max = Math.max(max, v);
            sum += v;
        }
        Type.BODY.draw(ctx, "Last 7 days", x + 14, y + 11, Colors.withAlpha(Tokens.textSecondary(), a));
        Type.BODY_MEDIUM.drawRight(ctx, Stats.words(sum), x + w - 14, y + 18, Colors.withAlpha(Tokens.textPrimary(), a));
        float step = (w - 28) / 7f;
        float bw = Math.min(26, step * 0.5f);
        float top = y + 38;
        float room = h - 38 - 28;
        for (int i = 0; i < 7; i++) {
            LocalDate d = today.minusDays(6 - i);
            long v = Stats.day(d);
            float cx = x + 14 + step * i + step / 2f;
            float bh = Math.max(4, room * v / max);
            boolean over = g.hover(cx - step / 2f, top, step, room + 24);
            Paint.fill(ctx, cx - bw / 2f, top, bw, room, 6, Colors.withAlpha(0xFFFFFFFF, 0.045f * a));
            if (v > 0) {
                Paint.gradientV(ctx, cx - bw / 2f, top + room - bh, bw, bh, Math.min(6, bh / 2f), Colors.withAlpha(Tokens.gradientEnd(), (over ? 1f : 0.92f) * a),
                        Colors.withAlpha(Tokens.accent(), (over ? 1f : 0.92f) * a));
            }
            Type.HINT.drawCentered(ctx, i == 6 ? "Today" : d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.UK), cx, y + h - 14,
                    Colors.withAlpha(i == 6 ? Tokens.textPrimary() : Tokens.textMuted(), a));
            if (over) {
                g.tooltip(v > 0 ? Stats.words(v) : "Not played");
            }
        }
        return y + h;
    }

    private float lists(Gui g, float x, float y, float w) {
        boolean two = w >= 620;
        float cw = two ? (w - 18) / 2f : w;
        List<Stats.Used> fav = Stats.favourites(5);
        List<Module> stars = new ArrayList<>();
        for (Module m : Aqua.modules().all()) {
            if (Aqua.ui().isStarred(m.id())) {
                stars.add(m);
            }
        }
        float left = groups.draw(g, "fav", "Used the most", x, y, cw, 4, (gg, px, py, pw) -> {
            if (fav.isEmpty()) {
                return empty(gg, "Play for a while and your most used modules show up here", px, py, pw);
            }
            long max = Math.max(1, fav.get(0).ms());
            for (Stats.Used u : fav) {
                py = module(gg, "fav.", u.module(), px, py, pw, Stats.words(u.ms()), u.ms() / (float) max);
            }
            return py;
        });
        float right = groups.draw(g, "stars", "Starred", two ? x + cw + 18 : x, two ? y : left + Groups.GAP, cw, 4, (gg, px, py, pw) -> {
            if (stars.isEmpty()) {
                return empty(gg, "Star a module on its page to keep it here", px, py, pw);
            }
            for (Module m : stars) {
                py = module(gg, "star.", m, px, py, pw, null, -1);
            }
            return py;
        });
        return Math.max(left, right);
    }

    private static float empty(Gui g, String text, float x, float y, float w) {
        for (String line : Rows.wrap(Type.BODY, text, w)) {
            Type.BODY.draw(g.ctx, line, x, y + 14, Colors.withAlpha(Tokens.textSecondary(), g.alpha));
            y += 17;
        }
        return y + 28;
    }

    private float module(Gui g, String pre, Module m, float x, float y, float w, String value, float share) {
        DrawContext ctx = g.ctx;
        float a = g.alpha;
        Tab t = Tab.of(m.category());
        float h = 48;
        String id = "profile." + pre + m.id();
        float hov = g.hoverFade(id, g.hover(x - 8, y, w + 16, h));
        if (hov > 0.01f) {
            Paint.fill(ctx, x - 8, y + 2, w + 16, h - 4, 10, Colors.withAlpha(0xFFFFFFFF, 0.06f * hov * a));
        }
        Skin.tile(ctx, Catalog.icon(m), x, y + 9, 30, t != null ? t.top : Tokens.accent(), t != null ? t.bottom : Tokens.accent(), a);
        float right = 0;
        if (value != null) {
            right = Type.BODY.width(value) + 10;
            Type.BODY.drawRight(ctx, value, x + w, y + (share >= 0 ? 17 : h / 2f), Colors.withAlpha(Tokens.textSecondary(), a));
        } else {
            right = Tokens.TOGGLE_W + 10;
            if (Controls.toggle(g, id + ".t", x + w - Tokens.TOGGLE_W, y + h / 2f - Tokens.TOGGLE_H / 2f, m.isEnabled()) != m.isEnabled()) {
                ModulesPage.toggle(m);
            }
        }
        Type.ROW.drawMid(ctx, Type.ROW.fit(m.name(), w - 42 - right), x + 42, y + (share >= 0 ? 17 : h / 2f), Colors.withAlpha(Tokens.textPrimary(), a));
        if (share >= 0) {
            Paint.fill(ctx, x + 42, y + 32, w - 42, 4, 2, Colors.withAlpha(0xFFFFFFFF, 0.08f * a));
            Paint.fill(ctx, x + 42, y + 32, Math.max(4, (w - 42) * share), 4, 2, Colors.withAlpha(t != null ? t.top : Tokens.accent(), a));
        }
        if (g.click(x - 8, y, w + 16, h)) {
            UiSounds.click(1.05f);
            menu.openSettings(m);
        }
        return y + h;
    }
}
