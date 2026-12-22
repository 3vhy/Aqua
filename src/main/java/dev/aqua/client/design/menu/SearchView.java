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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Search: a centred field with instant fuzzy results across the menu's places, every module and
 * every individual setting, grouped by category. A module or switch can be toggled in place;
 * Enter (or a click) opens the result's settings, scrolled to the setting.
 */
final class SearchView {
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

    record Result(@Nullable Tab tab, @Nullable Module module, @Nullable Setting<?> setting, float score, String group) {}

    SearchView(MenuScreen menu, String initial) {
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
            results = out;
            return;
        }
        for (Tab t : Tab.values()) {
            float s = score(t.label, q);
            if (s >= 60) {
                out.add(new Result(t, null, null, s + 20, "Go to"));
            }
        }
        List<Result> mods = new ArrayList<>();
        List<Result> sets = new ArrayList<>();
        for (Module m : Aqua.modules().all()) {
            float s = Math.max(score(m.name(), q) * 1.4f, Math.max(score(Catalog.line(m), q) * 0.7f, score(m.description(), q) * 0.5f));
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
                float ss = score(st.name(), q);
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
        boolean narrow = w < 700;
        float pw = Math.min(680, w - 32);
        float px = (w - pw) / 2f;
        float py = (narrow ? 60 : 92) - (1f - ap) * 10f;
        float fh = 54;
        // Field.
        Paint.modal(ctx, px, py, pw, fh, a);
        Paint.icon(ctx, Icon.SEARCH, px + 18, py + fh / 2f - 9, 18, Colors.withAlpha(Tokens.textSecondary(), a));
        if (!closing) {
            handleKeys(g);
            if (g.focus == null && g.capturing == null) {
                g.focus(FIELD);
            }
        }
        query = g.field(FIELD, px + 48, py, pw - 48 - 70, fh, query, "Search modules and settings", 48, Type.BODY_MEDIUM, null, null);
        Paint.keycap(ctx, "Esc", null, px + pw - 52, py + fh / 2f, 0, 0.8f * a);
        if (query.isBlank()) {
            Type.HINT.drawCentered(ctx, "Type a module, a setting or a page  ·  ↑ ↓ to pick  ·  Enter to open", w / 2f, py + fh + 28,
                    Colors.withAlpha(Tokens.textMuted(), a));
            return;
        }
        // Results panel.
        float ry = py + fh + 12;
        float maxH = h - ry - 50;
        float listH = Math.min(maxH, Math.max(64, contentH + 16));
        Paint.modal(ctx, px, ry, pw, listH, a);
        if (results.isEmpty()) {
            Type.BODY_MEDIUM.drawCentered(ctx, "Nothing matches “" + query.strip() + "”", w / 2f, ry + 32, Colors.withAlpha(Tokens.textSecondary(), a));
            contentH = 48;
            return;
        }
        float max = Math.max(0, contentH + 16 - listH);
        float wheel = g.scrollIn(px, ry, pw, listH);
        if (wheel != 0) {
            scrollTarget -= wheel * 56;
        }
        scrollTarget = Math.max(0, Math.min(max, scrollTarget));
        scroll.target(scrollTarget);
        float sy = scroll.get();
        g.pushClip(px + 1, ry + 1, pw - 2, listH - 2);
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
                Paint.sectionLabel(ctx, group, x + 6, y + 9, a);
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
        if (max > 1) {
            float th = Math.max(30, listH * listH / (listH + max));
            float ty = ry + 4 + (listH - 8 - th) * (sy / max);
            Paint.fill(ctx, px + pw - 7, ty, 3, th, 1.5f, Colors.withAlpha(Tokens.gradientEnd(), 0.8f * a));
        }
        // Clicks on the panels stay here.
        if (g.hover(px, py, pw, fh) || g.hover(px, ry, pw, listH)) {
            g.clicked = false;
            g.rightClicked = false;
        }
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
            Paint.fill(ctx, x, y, w, h, 12, Colors.withAlpha(0xFFFFFFFF, 0.06f * hov * a));
            if (index == selected) {
                Paint.border(ctx, x, y, w, h, 12, 1f, Colors.withAlpha(Tokens.accent(), 0.5f * a));
            }
        }
        float tile = 34;
        float right = x + w - 14;
        boolean handled = false;
        if (r.tab() != null) {
            Paint.iconTile(ctx, r.tab().icon, x + 8, y + 8, tile, 1f, a);
            Type.CARD_TITLE.draw(ctx, r.tab().label, x + 8 + tile + 14, y + 8, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.CARD_DESC.draw(ctx, r.tab().tagline, x + 8 + tile + 14, y + 27, Colors.withAlpha(Tokens.textSecondary(), a));
            Paint.icon(ctx, Icon.CHEVRON_RIGHT, right - 12, y + h / 2f - 6, 12, Colors.withAlpha(Tokens.textMuted(), a));
        } else if (r.setting() == null) {
            Module m = r.module();
            float on = Math.max(0f, Math.min(1f, g.onSpring("search.tile." + m.id(), m.isEnabled())));
            Paint.iconTile(ctx, Catalog.icon(m), x + 8, y + 8, tile, on, a);
            float tw = w - tile - 40 - Tokens.TOGGLE_W - 20;
            Type.CARD_TITLE.draw(ctx, Type.CARD_TITLE.fit(m.name(), tw), x + 8 + tile + 14, y + 8, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.CARD_DESC.draw(ctx, Type.CARD_DESC.fit(Catalog.line(m), tw), x + 8 + tile + 14, y + 27, Colors.withAlpha(Tokens.textSecondary(), a));
            boolean nv = Controls.toggle(g, "search.toggle." + m.id(), right - Tokens.TOGGLE_W, y + h / 2f - Tokens.TOGGLE_H / 2f, m.isEnabled());
            if (nv != m.isEnabled()) {
                ModuleGrid.toggle(m);
                handled = true;
            }
        } else {
            Module m = r.module();
            Setting<?> s = r.setting();
            Paint.fill(ctx, x + 8, y + 8, tile, tile, Tokens.RADIUS_TILE, Colors.withAlpha(0xFFFFFFFF, 0.05f * a));
            Paint.icon(ctx, Icon.SLIDERS, x + 8 + tile / 2f - 8, y + 8 + tile / 2f - 8, 16, Colors.withAlpha(Tokens.ICON_OFF, a));
            float tw = w - tile - 40 - 120;
            Type.CARD_TITLE.draw(ctx, Type.CARD_TITLE.fit(s.name(), tw), x + 8 + tile + 14, y + 8, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.CARD_DESC.draw(ctx, Type.CARD_DESC.fit("In " + m.name(), tw), x + 8 + tile + 14, y + 27, Colors.withAlpha(Tokens.textSecondary(), a));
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
