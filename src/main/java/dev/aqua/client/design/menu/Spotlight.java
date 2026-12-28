package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.Setting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import dev.aqua.client.config.UiSettings;
import dev.aqua.client.music.MusicModule;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.theme.Theme;
import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Search: a centred field with instant fuzzy results across the menu's places, every module and
 * every individual setting, grouped by category. A module or switch can be toggled in place;
 * Enter (or a click) opens the result's settings, scrolled to the setting.
 */
final class Spotlight {
    static final String FIELD = "search.field";

    private final MenuScreen menu;
    final Spring appear = new Spring(0f, Motion.SNAPPY);
    private boolean closing;
    private String query = "";
    private List<Result> results = List.of();
    private String computedFor = null;
    private int selected;
    private final Spring scroll = new Spring(0f, Motion.GLIDE);
    private float scrollTarget;
    private float contentH;
    private final Spring panelH = new Spring(120f, Motion.STANDARD);

    /** Something Spotlight can do at once. */
    record Action(String name, String line, Icon icon, Runnable run) {}

    record Result(@Nullable Tab tab, @Nullable Module module, @Nullable Setting<?> setting, float score, String group, @Nullable Action action) {
        Result(@Nullable Tab tab, @Nullable Module module, @Nullable Setting<?> setting, float score, String group) {
            this(tab, module, setting, score, group, null);
        }
    }

    /** What can be run right now. */
    private List<Action> actions() {
        List<Action> out = new ArrayList<>();
        out.add(new Action("Edit the HUD", "Move and resize what is on your screen", Icon.LAYOUT, menu::openHudEditor));
        out.add(new Action("Open Control Centre", "Switches and sliders used most", Icon.SWITCHES, menu::toggleControlCentre));
        if (menu.canOpenInAir()) {
            out.add(new Action("Open the menu in the air", "Leaves it floating in the world", Icon.FLOAT, menu::openInAir));
        }
        MusicModule music = Aqua.modules().get(MusicModule.class);
        if (music != null) {
            MusicPlayer mp = MusicPlayer.get();
            out.add(new Action(mp.isPlaying() ? "Pause music" : "Play music", mp.current() != null ? mp.current().title() : "Your library",
                    mp.isPlaying() ? Icon.PAUSE : Icon.PLAY, () -> ControlCentre.playPause(music, mp)));
            out.add(new Action("Next song", "Skips to the next song", Icon.NEXT, mp::next));
            out.add(new Action("Previous song", "Back to the one before", Icon.PREV, mp::previous));
        }
        out.add(new Action("Copy config code", "Shares \"" + Aqua.config().activeProfile() + "\" through the clipboard", Icon.COPY, () -> {
            String code = Aqua.config().exportCode(Aqua.config().activeProfile());
            if (code != null) {
                MinecraftClient.getInstance().keyboard.setClipboard(code);
                Aqua.notifications().success("Config code copied", code.length() + " characters");
            }
        }));
        boolean glass = Aqua.ui().glass();
        out.add(new Action(glass ? "Use the solid look" : "Use the glass look", glass ? "No blur, for slower computers" : "See the world through the menu", Icon.DROP,
                () -> Aqua.ui().style.set(glass ? UiSettings.Style.SOLID : UiSettings.Style.GLASS)));
        out.add(new Action("Back to the orbit", "Every place, around Aqua", Icon.ORBIT, menu::showOrbit));
        for (String p : Aqua.config().profiles()) {
            if (!p.equals(Aqua.config().activeProfile())) {
                out.add(new Action("Load config " + p, "Switches every module to it", Icon.LAYERS, () -> {
                    Aqua.config().switchTo(p);
                    Aqua.notifications().success("\"" + p + "\" is now in use", "Your modules switched to it");
                }));
            }
        }
        for (Theme t : Theme.PRESETS) {
            if (!t.name().equals(Aqua.themes().presetName())) {
                out.add(new Action("Use the " + t.name() + " theme", "Changes every colour", Icon.PALETTE, () -> Aqua.themes().select(t.name())));
            }
        }
        return out;
    }

    Spotlight(MenuScreen menu, String initial) {
        this.menu = menu;
        this.query = initial;
        appear.target(1f);
    }

    void close() {
        closing = true;
        appear.target(0f);
        if (Motion.reduced()) {
            appear.snap(0f);
        }
    }

    boolean closing() {
        return closing;
    }

    boolean gone() {
        return closing && appear.get() < 0.02f;
    }

    String query() {
        return query;
    }

    List<Result> results() {
        compute();
        return results;
    }

    // ------------------------------------------------------------------ matching

    /** A fuzzy score: higher is better; negative when the query is not in the text at all. */
    private static float said(String text, String q) {
        String other = dev.aqua.client.render.font.Tr.t(text);
        return other.equals(text) ? score(text, q) : Math.max(score(text, q), score(other, q));
    }

    static float score(String text, String q) {
        if (text == null || text.isEmpty()) {
            return -1;
        }
        String t = text.toLowerCase(Locale.ROOT);
        int i = t.indexOf(q);
        if (i >= 0) {
            boolean wordStart = i == 0 || !Character.isLetterOrDigit(t.charAt(i - 1));
            return 100 - Math.min(40, i) * 0.5f + (wordStart ? 30 : 0) + (t.length() == q.length() ? 40 : 0);
        }
        // Letters in order, with a cost for every gap.
        int from = 0;
        int last = -1;
        float gaps = 0;
        for (int k = 0; k < q.length(); k++) {
            char c = q.charAt(k);
            if (c == ' ') {
                continue;
            }
            int idx = t.indexOf(c, from);
            if (idx < 0) {
                return -1;
            }
            if (last >= 0) {
                gaps += idx - last - 1;
            }
            last = idx;
            from = idx + 1;
        }
        float s = 45 - gaps * 2.5f;
        return s > 4 ? s : -1;
    }

    private void compute() {
        if (query.equals(computedFor)) {
            return;
        }
        computedFor = query;
        selected = 0;
        scrollTarget = 0;
        String q = query.strip().toLowerCase(Locale.ROOT);
        List<Result> out = new ArrayList<>();
        if (q.isEmpty()) {
            // Nothing typed yet: what is starred, and the first few things it can do.
            for (Module m : Aqua.modules().all()) {
                if (Aqua.ui().isStarred(m.id()) && out.size() < 4) {
                    out.add(new Result(null, m, null, 0, "Starred"));
                }
            }
            for (Action act : actions()) {
                if (out.size() < 7) {
                    out.add(new Result(null, null, null, 0, "Suggested", act));
                }
            }
            results = out;
            return;
        }
        for (Tab t : Tab.values()) {
            float s = said(t.label, q);
            if (s >= 60) {
                out.add(new Result(t, null, null, s + 20, "Go to"));
            }
        }
        List<Result> mods = new ArrayList<>();
        List<Result> sets = new ArrayList<>();
        for (Module m : Aqua.modules().all()) {
            float s = Math.max(said(m.name(), q) * 1.4f, Math.max(score(Catalog.line(m), q) * 0.7f, score(m.description(), q) * 0.5f));
            if (s < 0 && m.matches(q)) {
                s = 8;
            }
            if (s > 0) {
                mods.add(new Result(null, m, null, s, m.category().title));
            }
            for (Setting<?> st : m.settings()) {
                if (!st.isVisible()) {
                    continue;
                }
                float ss = said(st.name(), q);
                if (ss >= 40) {
                    sets.add(new Result(null, m, st, ss, m.category().title));
                }
            }
        }
        mods.sort(Comparator.comparingDouble(r -> -r.score()));
        sets.sort(Comparator.comparingDouble(r -> -r.score()));
        if (mods.size() > 40) {
            mods = mods.subList(0, 40);
        }
        if (sets.size() > 24) {
            sets = sets.subList(0, 24);
        }
        // A module whose name matches goes first, so Enter opens it.
        Result best = null;
        if (!mods.isEmpty() && mods.get(0).score() >= 140 && out.isEmpty()) {
            best = mods.get(0);
            out.add(new Result(null, best.module(), null, best.score(), "Best match"));
        }
        List<Result> acts = new ArrayList<>();
        for (Action act : actions()) {
            float s = said(act.name(), q);
            if (s >= 60) {
                acts.add(new Result(null, null, null, s, "Actions", act));
            }
        }
        acts.sort(Comparator.comparingDouble(r -> -r.score()));
        out.addAll(acts);
        // Group by category, in the menu's order; inside a group the best matches come first.
        for (Category c : Category.values()) {
            List<Result> group = new ArrayList<>();
            for (Result r : mods) {
                if (r.module().category() == c && r != best) {
                    group.add(r);
                }
            }
            for (Result r : sets) {
                if (r.module().category() == c) {
                    group.add(r);
                }
            }
            group.sort(Comparator.comparingDouble(r -> -r.score()));
            out.addAll(group);
        }
        results = out;
    }

    // ------------------------------------------------------------------ frame

    void render(Gui g, float w, float h, float dim) {
        DrawContext ctx = g.ctx;
        float ap = appear.get01();
        float a = ap * dim;
        g.alpha = a;
        // Keys: arrows move the selection, Enter opens it (only while the field has them).
        compute();
        moved = Math.abs(g.mx - lastMx) + Math.abs(g.my - lastMy) > 0.5f;
        lastMx = g.mx;
        lastMy = g.my;
        float pw = Math.min(640, w - 24);
        float px = (w - pw) / 2f;
        float py = (h < 700 ? h * 0.08f : h * 0.14f) - (1f - ap) * 12f;
        float fh = 58;
        // One pane of glass: the field, and the results under it.
        float room = h - py - fh - 40;
        float want = results.isEmpty() ? 76 : contentH + 20;
        float listH = Math.min(room, panelH.target(want).get());
        if (Motion.reduced()) {
            listH = Math.min(room, want);
        }
        if (closing) {
            g.blocked = true;
        }
        Skin.panel(ctx, px, py, pw, fh + listH, 26, a);
        Paint.icon(ctx, Icon.SEARCH, px + 20, py + fh / 2f - 10, 20, Colors.withAlpha(Tokens.textSecondary(), a));
        if (!closing) {
            handleKeys(g);
            // Enter may just have closed it: then the field must not take the keyboard back.
            if (!closing && g.focus == null && g.capturing == null) {
                g.focus(FIELD);
            }
        }
        query = g.field(FIELD, px + 54, py, pw - 54 - 74, fh, query, "Search modules, settings and actions", 48, Type.SECTION_TITLE, null, null);
        Paint.keycap(ctx, "Esc", null, px + pw - 56, py + fh / 2f, 0, 0.8f * a);
        float ry = py + fh;
        Paint.fill(ctx, px + 1, ry, pw - 2, 1, 0, Colors.withAlpha(0xFFFFFFFF, 0.10f * a));
        if (results.isEmpty()) {
            Type.ROW.drawCentered(ctx, "Nothing matches “" + query.strip() + "”", w / 2f, ry + 38, Colors.withAlpha(Tokens.textSecondary(), a));
            contentH = 56;
            outside(g, px, py, pw, fh + listH);
            return;
        }
        float max = Math.max(0, contentH + 20 - listH);
        float wheel = g.scrollIn(px, ry, pw, listH);
        if (wheel != 0) {
            scrollTarget -= wheel * 56;
        }
        scrollTarget = Math.max(0, Math.min(max, scrollTarget));
        scroll.target(scrollTarget);
        float sy = scroll.get();
        g.pushClip(px + 1, ry + 1, pw - 2, listH - 3);
        g.translate(0, ry + 8 - sy);
        float y = 0;
        String group = null;
        float x = px + 12;
        float rw = pw - 24;
        for (int i = 0; i < results.size(); i++) {
            Result r = results.get(i);
            if (!r.group().equals(group)) {
                group = r.group();
                y += 6;
                Type.BODY_MEDIUM.drawMid(ctx, group, x + 8, y + 9, Colors.withAlpha(Tokens.textMuted(), a));
                y += 22;
            }
            if (i == selected) {
                ensureVisible(y, 52, listH - 16, sy);
            }
            row(g, r, i, x, y, rw, a);
            y += 54;
        }
        contentH = y;
        g.untranslate();
        g.popClip();
        Skin.scrollbar(ctx, px + pw - 9, ry + 8, listH - 24, contentH + 4, sy, 0.8f * a);
        outside(g, px, py, pw, fh + listH);
    }

    /** Clicks on the pane stay here; one beside it closes the search. */
    private void outside(Gui g, float x, float y, float w, float h) {
        if ((g.clicked || g.rightClicked) && !g.blocked) {
            if (!g.hover(x, y, w, h)) {
                menu.closeSearch();
            }
            g.clicked = false;
            g.rightClicked = false;
        }
        g.scroll = 0;
    }

    private void ensureVisible(float y, float h, float view, float sy) {
        if (y < sy) {
            scrollTarget = y - 30;
        } else if (y + h > sy + view) {
            scrollTarget = y + h - view + 10;
        }
    }

    private void handleKeys(Gui g) {
        List<KeyInput> keep = new ArrayList<>();
        for (KeyInput k : g.keys) {
            switch (k.key()) {
                case GLFW.GLFW_KEY_DOWN -> selected = Math.min(results.size() - 1, selected + 1);
                case GLFW.GLFW_KEY_UP -> selected = Math.max(0, selected - 1);
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                    if (selected >= 0 && selected < results.size()) {
                        open(results.get(selected));
                    }
                }
                default -> keep.add(k);
            }
        }
        g.keys.clear();
        g.keys.addAll(keep);
    }

    private void open(Result r) {
        if (r.action() != null) {
            menu.closeSearch();
            r.action().run().run();
            return;
        }
        if (r.tab() != null) {
            menu.closeSearch();
            menu.openTab(r.tab());
        } else if (r.module() != null) {
            // Land on the module's page, with its sheet open (at the setting, for a setting result).
            menu.closeSearch();
            Tab t = Tab.of(r.module().category());
            if (t != null) {
                menu.openTab(t);
            }
            menu.openSettings(r.module(), r.setting() != null ? r.setting().id() : null);
        }
    }

    private void row(Gui g, Result r, int index, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        float h = 50;
        String id = "search.row." + index;
        boolean over = g.hover(x, y, w, h);
        if (over && moved) {
            selected = index;
        }
        float hov = g.hoverFade(id, over || index == selected);
        if (hov > 0.01f) {
            Paint.fill(ctx, x, y, w, h, 12, index == selected ? Colors.withAlpha(Tokens.accent(), 0.34f * hov * a) : Colors.withAlpha(0xFFFFFFFF, 0.06f * hov * a));
        }
        float tile = 34;
        float right = x + w - 14;
        boolean handled = false;
        if (r.action() != null) {
            Skin.tile(ctx, r.action().icon(), x + 8, y + 8, tile, a);
            Type.ROW.draw(ctx, Type.ROW.fit(r.action().name(), w - 100), x + 8 + tile + 14, y + 7, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.BODY.draw(ctx, Type.BODY.fit(r.action().line(), w - 100), x + 8 + tile + 14, y + 26, Colors.withAlpha(Tokens.textSecondary(), a));
            if (index == selected) {
                Type.HINT.drawRight(ctx, "Enter", right, y + h / 2f, Colors.withAlpha(Tokens.textMuted(), a));
            }
        } else if (r.tab() != null) {
            Skin.tile(ctx, r.tab().icon, x + 8, y + 8, tile, a);
            Type.ROW.draw(ctx, r.tab().label, x + 8 + tile + 14, y + 8, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.BODY.draw(ctx, r.tab().tagline, x + 8 + tile + 14, y + 27, Colors.withAlpha(Tokens.textSecondary(), a));
            Paint.icon(ctx, Icon.CHEVRON_RIGHT, right - 12, y + h / 2f - 6, 12, Colors.withAlpha(Tokens.textMuted(), a));
        } else if (r.setting() == null) {
            Module m = r.module();
            float on = Math.max(0f, Math.min(1f, g.onSpring("search.tile." + m.id(), m.isEnabled())));
            Tab home = Tab.of(m.category());
            Skin.moduleTile(ctx, Catalog.icon(m), x + 8, y + 8, tile, on, a);
            float tw = w - tile - 40 - Tokens.TOGGLE_W - 20;
            Type.ROW.draw(ctx, Type.ROW.fit(m.name(), tw), x + 8 + tile + 14, y + 8, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.BODY.draw(ctx, Type.BODY.fit(Catalog.line(m), tw), x + 8 + tile + 14, y + 27, Colors.withAlpha(Tokens.textSecondary(), a));
            boolean nv = Controls.toggle(g, "search.toggle." + m.id(), right - Tokens.TOGGLE_W, y + h / 2f - Tokens.TOGGLE_H / 2f, m.isEnabled());
            if (nv != m.isEnabled()) {
                ModulesPage.toggle(m);
                handled = true;
            }
        } else {
            Module m = r.module();
            Setting<?> s = r.setting();
            Paint.fill(ctx, x + 8, y + 8, tile, tile, Tokens.RADIUS_TILE, Colors.withAlpha(0xFFFFFFFF, 0.05f * a));
            Paint.icon(ctx, Icon.SLIDERS, x + 8 + tile / 2f - 8, y + 8 + tile / 2f - 8, 16, Colors.withAlpha(Tokens.iconOff(), a));
            float tw = w - tile - 40 - 120;
            Type.ROW.draw(ctx, Type.ROW.fit(s.name(), tw), x + 8 + tile + 14, y + 8, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.BODY.draw(ctx, Type.BODY.fit("In " + m.name(), tw), x + 8 + tile + 14, y + 27, Colors.withAlpha(Tokens.textSecondary(), a));
            if (s instanceof BoolSetting b) {
                boolean nv = Controls.toggle(g, "search.set." + m.id() + "." + s.id(), right - Tokens.TOGGLE_W, y + h / 2f - Tokens.TOGGLE_H / 2f, b.on());
                if (nv != b.on()) {
                    b.set(nv);
                    handled = true;
                }
            } else {
                String v = value(s);
                Paint.icon(ctx, Icon.CHEVRON_RIGHT, right - 12, y + h / 2f - 6, 12, Colors.withAlpha(Tokens.textMuted(), a));
                if (s instanceof ColorSetting c) {
                    Paint.fill(ctx, right - 46, y + h / 2f - 9, 26, 18, 6, Colors.fade(c.color() | 0xFF000000, a));
                } else if (!v.isEmpty()) {
                    Type.BODY_MEDIUM.drawRight(ctx, Type.BODY_MEDIUM.fit(v, 110), right - 20, y + h / 2f, Colors.withAlpha(Tokens.textSecondary(), a));
                }
            }
        }
        if (!handled && g.click(x, y, w, h)) {
            dev.aqua.client.gui.UiSounds.click(1.05f);
            open(r);
        }
        if (!handled && g.rightClick(x, y, w, h)) {
            open(r);
        }
    }

    private float lastMx, lastMy;
    private boolean moved;

    private static String value(Setting<?> s) {
        if (s instanceof NumberSetting n) {
            return n.format();
        }
        if (s instanceof EnumSetting<?> e) {
            return EnumSetting.display(e.get());
        }
        if (s instanceof ActionSetting) {
            return "";
        }
        Object v = s.get();
        return v instanceof String str ? str : "";
    }
}
