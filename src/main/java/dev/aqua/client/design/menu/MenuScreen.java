package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Backdrop;
import dev.aqua.client.design.Logical;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.hud.editor.HudEditorScreen;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Aqua's menu. It opens on the orbit; a place opens as a page with the tab strip on top: a grid
 * of module cards for the five module categories, or the Profile, Settings and Configs pages.
 * A module's settings open as a sheet over the page, and search floats above both.
 */
public final class MenuScreen extends Screen {
    /** For the in-game tests: forces the hover look on one card (by its id). */
    @Nullable static String forcedHover;
    private static Tab lastTab = Tab.RENDER;

    @Nullable private final Screen parent;
    private final Gui gui = new Gui();
    private final Spring open = new Spring(0f, Motion.STANDARD);
    private boolean closing;
    private boolean pageView;
    private final Spring page = new Spring(0f, Motion.STANDARD);
    private Tab tab;
    private final Spring tabFade = new Spring(1f, Motion.STANDARD);
    private final OrbitView orbit;
    private final Spring[] tabMorph = new Spring[Tab.values().length];
    private final Map<Tab, Spring> scroll = new EnumMap<>(Tab.class);
    private final Map<Tab, Float> scrollTarget = new EnumMap<>(Tab.class);
    private final Map<Tab, Float> contentH = new EnumMap<>(Tab.class);
    private final SettingsPage settingsPage = new SettingsPage(this);
    private final ConfigsPage configsPage = new ConfigsPage(this);
    private final ProfilePage profilePage = new ProfilePage(this);
    @Nullable private Sheet sheet;
    @Nullable private SearchView search;
    private final Spring dim = new Spring(0f, Motion.FADE);
    /** The key just pressed was used up (a capture, '/'): drop the character it types. */
    private boolean swallowChar;
    private float viewTop;
    private float viewH;

    public MenuScreen(@Nullable Screen parent) {
        super(Text.literal("Aqua"));
        this.parent = parent;
        this.tab = lastTab;
        this.orbit = new OrbitView(this, tab);
        open.target(1f);
        for (int i = 0; i < tabMorph.length; i++) {
            tabMorph[i] = new Spring(i == tab.ordinal() ? 1f : 0f, Motion.BOUNCY);
        }
        for (Tab t : Tab.values()) {
            scroll.put(t, new Spring(0f, Motion.GLIDE));
            scrollTarget.put(t, 0f);
            contentH.put(t, 0f);
        }
        if (Motion.reduced()) {
            open.snap(1f);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void close() {
        if (closing) {
            return;
        }
        closing = true;
        open.target(0f);
        Aqua.config().save();
        if (Motion.reduced()) {
            client.setScreen(parent);
        }
    }

    @Override
    public void removed() {
        Aqua.config().save();
    }

    // ------------------------------------------------------------------ navigation (also used by the tests)

    /** Opens a place as a page (from the orbit, a tab or search). */
    public void openTab(Tab t) {
        if (t != tab) {
            tabFade.snap(0f);
            tabFade.target(1f);
        }
        tab = t;
        lastTab = t;
        pageView = true;
        orbit.turnTo(t);
        UiSounds.click(1.05f);
    }

    /** Back to the orbit, turned to the current place. */
    public void showOrbit() {
        pageView = false;
        orbit.turnTo(tab);
    }

    public Tab currentTab() {
        return tab;
    }

    public boolean onOrbit() {
        return !pageView;
    }

    public void openSettings(Module m) {
        openSettings(m, null);
    }

    public void openSettings(Module m, @Nullable String settingId) {
        if (sheet != null && sheet.module == m && !sheet.closing()) {
            return;
        }
        if (sheet != null) {
            gui.forget("sheet." + sheet.module.id() + ".");
        }
        gui.overlay = null;
        gui.focus = null;
        sheet = new Sheet(this, m, settingId);
    }

    public void closeSheet() {
        if (sheet != null) {
            sheet.close();
            gui.overlay = null;
            if (gui.focus != null && gui.focus.startsWith("sheet.")) {
                gui.focus = null;
            }
        }
    }

    @Nullable
    public Module sheetModule() {
        return sheet != null && !sheet.closing() ? sheet.module : null;
    }

    /** Opens search with some text already typed. */
    public void search(String text) {
        if (search == null || search.closing()) {
            search = new SearchView(this, text);
        }
        gui.setText(SearchView.FIELD, text);
        gui.focus(SearchView.FIELD);
    }

    void closeSearch() {
        if (search != null) {
            search.close();
            if (SearchView.FIELD.equals(gui.focus)) {
                gui.focus = null;
            }
        }
    }

    public boolean searching() {
        return search != null && !search.closing();
    }

    /** For tests: the search results' labels, in order. */
    public List<String> searchResults() {
        List<String> out = new ArrayList<>();
        if (search != null) {
            for (SearchView.Result r : search.results()) {
                out.add(r.tab() != null ? "tab:" + r.tab().label : r.setting() != null ? r.module().id() + "/" + r.setting().id() : r.module().id());
            }
        }
        return out;
    }

    void openHudEditor() {
        client.setScreen(new HudEditorScreen(this));
    }

    /** For tests: turns the orbit to a place without opening it. */
    public void turnOrbit(Tab t) {
        orbit.snapTo(t);
    }

    public Tab orbitSelected() {
        return orbit.selected();
    }

    public static void setForcedHover(@Nullable String moduleId) {
        forcedHover = moduleId == null ? null : "card." + moduleId;
    }

    /** Opens the Profile page on its Friends view. */
    public void openFriends() {
        openTab(Tab.PROFILE);
        profilePage.showFriends(true);
    }

    /** For tests: waits for the next key or mouse button, as a key field does. */
    public void startCapture(String id, java.util.function.Consumer<Gui.Capture> done) {
        gui.startCapture(id, done);
    }

    public boolean capturing() {
        return gui.capturing != null;
    }

    /** For tests: the centre of a module's card as last drawn, in window pixels, or null. */
    @Nullable
    public static double[] cardCenter(String moduleId) {
        float[] r = ModuleGrid.DRAWN.get(moduleId);
        if (r == null) {
            return null;
        }
        double k = dev.aqua.client.design.Logical.pixelRatio();
        return new double[]{(r[0] + r[2] / 2f) * k, (r[1] + r[3] / 2f) * k};
    }

    // ------------------------------------------------------------------ data

    /** A tab's modules in the order the page shows them (HUD first, then by name). */
    public static List<Module> modules(Tab t) {
        List<Module> out = new ArrayList<>(t.category != null ? Aqua.modules().inCategory(t.category) : List.of());
        out.sort((p, q) -> {
            if (p.id().equals("hud") != q.id().equals("hud")) {
                return p.id().equals("hud") ? -1 : 1;
            }
            return p.name().toLowerCase(Locale.ROOT).compareTo(q.name().toLowerCase(Locale.ROOT));
        });
        return out;
    }

    /** "• 25 modules · 4 active" under the orbit. */
    String countText(Tab t) {
        if (t.category == null) {
            return switch (t) {
                case PROFILE -> plural(dev.aqua.client.social.Friends.all().size(), "friend");
                case CONFIGS -> plural(Aqua.config().profiles().size(), "config") + "  ·  " + Aqua.config().activeProfile() + " in use";
                default -> "Look, keys and HUD";
            };
        }
        List<Module> ms = modules(t);
        int on = 0;
        for (Module m : ms) {
            if (m.isEnabled()) {
                on++;
            }
        }
        return plural(ms.size(), "module") + "  ·  " + on + " active";
    }

    private static String plural(int n, String word) {
        return n + " " + word + (n == 1 ? "" : "s");
    }

    String menuKeyName() {
        String k = Aqua.keybinds().menu.getBoundKeyLocalizedText().getString();
        return k.isEmpty() ? "No key" : k;
    }

    @Nullable
    private Page pageOf(Tab t) {
        return switch (t) {
            case PROFILE -> profilePage;
            case SETTINGS -> settingsPage;
            case CONFIGS -> configsPage;
            default -> null;
        };
    }

    // ------------------------------------------------------------------ frame

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        Backdrop.draw(ctx, width, height, open.get01());
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (closing && open.get() < 0.02f) {
            client.setScreen(parent);
            return;
        }
        float a = open.get01();
        // A key's character arrives in the same event poll as the key: by the next frame it is stale.
        swallowChar = false;
        gui.begin(ctx, Logical.fromGui(mouseX), Logical.fromGui(mouseY));
        Logical.push(ctx);
        float w = Logical.width();
        float h = Logical.height();
        float s = Motion.OPEN_SCALE + (1f - Motion.OPEN_SCALE) * open.get();
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(w / 2f, h / 2f);
        ctx.getMatrices().scale(s, s);
        ctx.getMatrices().translate(-w / 2f, -h / 2f);

        ModuleGrid.DRAWN.clear();
        boolean layered = sheet != null || search != null;
        page.target(pageView ? 1f : 0f);
        float p = Motion.reduced() ? (pageView ? 1f : 0f) : Math.max(0f, Math.min(1f, page.get()));
        if (p < 0.999f) {
            gui.blocked = layered || pageView || closing;
            gui.alpha = a * (1f - p);
            orbitView(ctx, w, h, gui.alpha, p);
        }
        if (p > 0.001f) {
            gui.blocked = layered || !pageView || closing;
            gui.alpha = a * p;
            pageView(ctx, w, h, gui.alpha, p);
        }
        float d = dim.target(layered && (sheet == null || !sheet.closing() || search != null)).get01();
        if (d > 0.003f) {
            Paint.fill(ctx, 0, 0, w, h, 0, Colors.withAlpha(0xFF040209, 0.5f * d * a));
        }
        if (search != null) {
            gui.blocked = sheet != null || closing;
            search.render(gui, w, h, a);
            if (!gui.blocked && gui.clicked && !search.closing()) {
                // A click outside search closes it.
                gui.clicked = false;
                closeSearch();
            }
            if (search.gone()) {
                search = null;
            }
        }
        if (sheet != null) {
            gui.blocked = closing;
            sheet.render(gui, w, h, a);
            if (sheet.gone()) {
                gui.forget("sheet." + sheet.module.id() + ".");
                sheet = null;
            }
        }
        gui.blocked = false;
        gui.alpha = a;
        gui.renderOverlay();
        tooltip(gui, ctx, w, h, a);
        ctx.getMatrices().popMatrix();
        Logical.pop(ctx);
        gui.end();
    }

    /** Draws the Gui's tooltip, once the mouse has rested, beside the mouse (logical pixels). */
    public static void tooltip(Gui gui, DrawContext ctx, float w, float h, float a) {
        String tip = gui.shownTip();
        if (tip == null) {
            return;
        }
        String[] lines = tip.split("\n");
        float tw = 0;
        for (String l : lines) {
            tw = Math.max(tw, Type.CARD_DESC.width(l));
        }
        tw = Math.min(tw, 420);
        float th = lines.length * 16 + 14;
        float x = Math.min(gui.mx + 14, w - tw - 28);
        float y = gui.my + 20;
        if (y + th > h - 8) {
            y = gui.my - th - 10;
        }
        Paint.shadow(ctx, x, y, tw + 20, th, 10, 14, 4, 0.5f * a);
        Paint.fill(ctx, x, y, tw + 20, th, 10, Colors.withAlpha(Colors.lerp(Tokens.bgPanel(), Tokens.cardTop(), 0.6f), 0.97f * a));
        Paint.border(ctx, x, y, tw + 20, th, 10, 1f, Colors.withAlpha(0xFFFFFFFF, 0.10f * a));
        float ly = y + 7;
        for (String l : lines) {
            Type.CARD_DESC.draw(ctx, Type.CARD_DESC.fit(l, tw), x + 10, ly, Colors.withAlpha(Tokens.textSecondary(), a));
            ly += 16;
        }
    }

    // ------------------------------------------------------------------ orbit view

    private void orbitView(DrawContext ctx, float w, float h, float a, float p) {
        boolean narrow = Logical.narrow();
        float cy = narrow ? 34 : 48;
        Type.WORDMARK.drawCentered(ctx, "Aqua", w / 2f, cy, Colors.withAlpha(Tokens.textPrimary(), a));
        if (!narrow) {
            searchPill(w - 48 - 128, cy, a);
        } else if (Controls.iconButton(gui, "orbit.search", w - 20 - 34, cy - 17, 34, Icon.SEARCH, "Search")) {
            search("");
        }
        gui.translate(0, -p * 30f);
        orbit.render(gui, w, h, a);
        gui.untranslate();
        String hint = "Scroll or drag to turn  ·  Enter to open  ·  Type to search";
        Type.HINT.drawCentered(ctx, Type.HINT.fit(hint, w - 40), w / 2f, h - 26, Colors.withAlpha(Tokens.textMuted(), a));
    }

    private void searchPill(float x, float cy, float a) {
        float sw = 128;
        boolean over = gui.hover(x, cy - 18, sw, 36);
        float hov = gui.hoverFade("searchpill", over);
        Paint.glassButton(gui.ctx, x, cy - 18, sw, 36, hov, a);
        Paint.icon(gui.ctx, Icon.SEARCH, x + 14, cy - 7, 14, Colors.withAlpha(Tokens.textSecondary(), a));
        Type.BODY_MEDIUM.drawMid(gui.ctx, "Search", x + 36, cy, Colors.withAlpha(Tokens.textSecondary(), a));
        Paint.keycap(gui.ctx, "/", null, x + sw - 30, cy, 0, a);
        if (gui.click(x, cy - 18, sw, 36)) {
            UiSounds.click(1f);
            search("");
        }
    }

    // ------------------------------------------------------------------ page view

    private void pageView(DrawContext ctx, float w, float h, float a, float p) {
        boolean narrow = Logical.narrow();
        float pad = narrow ? 20 : 48;
        float rise = (1f - p) * 18f;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(0, rise);
        topBar(ctx, w, pad, narrow, a);
        float fade = Math.max(0f, Math.min(1f, tabFade.get()));
        float ca = a * (0.25f + 0.75f * fade);
        gui.alpha = ca;
        float headerY = narrow ? 70 : 104;
        Type.PAGE_TITLE.draw(ctx, tab.label, pad, headerY, Colors.withAlpha(Tokens.textPrimary(), ca));
        Type.BODY.draw(ctx, Type.BODY.fit(tab.tagline, w * 0.5f), pad, headerY + 38, Colors.withAlpha(Tokens.textSecondary(), ca));
        Page pg = pageOf(tab);
        float right = w - pad;
        float hcy = headerY + 26;
        if (pg != null) {
            pg.header(gui, right, hcy);
        } else {
            List<Module> ms = modules(tab);
            int on = 0;
            for (Module m : ms) {
                if (m.isEnabled()) {
                    on++;
                }
            }
            String count = on + " of " + ms.size() + " active";
            float cw = Type.BODY_MEDIUM.width(count);
            Paint.dot(ctx, right - cw - 12, hcy, 3f, Tokens.accent(), ca);
            Type.BODY_MEDIUM.drawMid(ctx, count, right - cw, hcy, Colors.withAlpha(Tokens.textSecondary(), ca));
            if (tab == Tab.HUD) {
                float bw = Controls.buttonWidth("Edit layout", Icon.MOVE);
                float bx = right - cw - 30 - bw;
                if (Controls.button(gui, "hud.edit", bx, hcy - 18, bw, 36, "Edit layout", Icon.MOVE, Controls.Style.GLASS)) {
                    openHudEditor();
                }
                // The custom hotbar is a switch, not a widget: it sits in the header beside the editor.
                var hot = Aqua.modules().get(dev.aqua.client.hud.hotbar.CustomHotbar.class);
                if (hot != null && !narrow) {
                    String label = "Custom hotbar";
                    float tx = bx - 22 - Tokens.TOGGLE_W;
                    boolean hotOn = hot.isEnabled();
                    boolean nh = Controls.toggle(gui, "hud.hotbar", tx, hcy - Tokens.TOGGLE_H / 2f, hotOn);
                    if (nh != hotOn) {
                        hot.setEnabled(nh, true);
                    }
                    Type.BODY_MEDIUM.drawMid(ctx, label, tx - 10 - Type.BODY_MEDIUM.width(label), hcy, Colors.withAlpha(Tokens.textSecondary(), ca));
                }
            }
        }
        viewTop = headerY + (narrow ? 64 : 76);
        viewH = h - viewTop - 46;
        Spring sp = scroll.get(tab);
        float max = Math.max(0, contentH.get(tab) - viewH + 12);
        float target = Math.max(0, Math.min(max, scrollTarget.get(tab)));
        scrollTarget.put(tab, target);
        sp.target(target);
        float sy = sp.get();
        float slide = (1f - fade) * 14f;
        gui.pushClip(0, viewTop - 12, w, viewH + 24);
        gui.translate(0, viewTop - sy + slide);
        float ch;
        if (pg != null) {
            ch = pg.render(gui, pad, 0, w - pad * 2);
        } else {
            ch = ModuleGrid.render(gui, modules(tab), pad, 0, w - pad * 2, this::openSettings);
        }
        contentH.put(tab, ch);
        gui.untranslate();
        gui.popClip();
        float wheel = gui.scrollIn(0, viewTop - 12, w, viewH + 24);
        if (wheel != 0) {
            scrollTarget.put(tab, target - wheel * 64f);
        }
        if (max > 1) {
            float th = Math.max(36, viewH * viewH / (viewH + max));
            float ty = viewTop + (viewH - th) * (sy / max);
            Paint.fill(ctx, w - pad / 2f - 1.5f, viewTop, 3, viewH, 1.5f, Colors.withAlpha(0xFFFFFFFF, 0.05f * a));
            Paint.gradientV(ctx, w - pad / 2f - 1.5f, ty, 3, th, 1.5f, Colors.withAlpha(Tokens.gradientEnd(), 0.9f * a),
                    Colors.withAlpha(Tokens.gradientStart(), 0.9f * a));
        }
        gui.alpha = a;
        String hint = pg != null ? pg.hint() : narrow ? "Click to toggle  ·  Right-click for settings  ·  Esc for the orbit"
                : "Click to toggle  ·  Right-click for settings  ·  Middle-click to set a key  ·  Esc for the orbit";
        Type.HINT.drawCentered(ctx, Type.HINT.fit(hint, w - 40), w / 2f, h - 22, Colors.withAlpha(Tokens.textMuted(), a));
        ctx.getMatrices().popMatrix();
    }

    private void topBar(DrawContext ctx, float w, float pad, boolean narrow, float a) {
        float cy = narrow ? 34 : 44;
        Tab[] tabs = Tab.values();
        // Logo: back to the orbit.
        boolean logoOver = gui.hover(pad - 6, cy - 19, narrow ? 38 : 150, 38);
        float lh = gui.hoverFade("logo", logoOver);
        Paint.glow(ctx, pad, cy - 13, 26, 26, 13, 12, Tokens.glow((0.25f + 0.25f * lh) * a));
        R2D.texture(ctx, OrbitView.EMBLEM, pad, cy - 13, 26, 26, Colors.withAlpha(0xFFFFFF, a));
        if (!narrow) {
            Type.WORDMARK.drawMid(ctx, "Aqua", pad + 38, cy, Colors.withAlpha(Tokens.textPrimary(), a));
        }
        if (logoOver) {
            gui.tooltip("Back to the orbit");
        }
        if (gui.click(pad - 6, cy - 19, narrow ? 38 : 150, 38)) {
            UiSounds.click(0.95f);
            showOrbit();
        }
        float ts = Tokens.TAB_SIZE;
        float gap = 8;
        float stripX = pad + 26 + 12;
        if (narrow) {
            gap = 6;
            float label = 8 + Type.BUTTON.width(tab.label) + 16;
            float avail = w - pad - stripX;
            ts = Math.max(24f, Math.min(Tokens.TAB_SIZE, (avail - label - gap * (tabs.length - 1)) / tabs.length));
        }
        float total = 0;
        float[] widths = new float[tabs.length];
        for (int i = 0; i < tabs.length; i++) {
            tabMorph[i].target(tabs[i] == tab);
            float full = ts + 8 + Type.BUTTON.width(tabs[i].label) + 16;
            widths[i] = ts + (full - ts) * Math.max(0f, tabMorph[i].get());
            total += widths[i] + (i > 0 ? gap : 0);
        }
        float x = narrow ? stripX + Math.max(0f, (w - pad - stripX - total) / 2f) : (w - total) / 2f;
        float half = ts / 2f;
        for (int i = 0; i < tabs.length; i++) {
            float tw = widths[i];
            float ty = cy - half;
            boolean over = gui.hover(x, ty, tw, ts);
            float hov = gui.hoverFade("tab." + i, over);
            float m = Math.max(0f, Math.min(1f, tabMorph[i].get()));
            if (m < 0.999f) {
                Paint.glassButton(ctx, x, ty, tw, ts, hov, (1f - m) * a);
            }
            if (m > 0.001f) {
                Paint.accentPill(ctx, x, ty, tw, ts, m, m * a);
            }
            float is = 17f * ts / Tokens.TAB_SIZE;
            float iconX = x + (ts - is) / 2f + (14 * ts / Tokens.TAB_SIZE - (ts - is) / 2f) * m;
            if (tabs[i] == Tab.PROFILE) {
                Avatar.draw(ctx, iconX + is / 2f, cy, is + 3, a);
            } else {
                int iconColor = Colors.lerp(Colors.lerp(Tokens.ICON_OFF, Tokens.textPrimary(), hov * 0.6f), 0xFFFFFFFF, m);
                Paint.icon(ctx, tabs[i].icon, iconX, cy - is / 2f, is, Colors.withAlpha(iconColor, a));
            }
            if (m > 0.02f) {
                R2D.pushClip(ctx, x, ty, tw, ts);
                Type.BUTTON.drawMid(ctx, tabs[i].label, iconX + is + 8, cy, Colors.withAlpha(0xFFFFFF, m * a));
                R2D.popClip(ctx);
            }
            if (over && m < 0.5f) {
                gui.tooltip(tabs[i].label);
            }
            if (gui.click(x, ty, tw, ts)) {
                if (tabs[i] != tab) {
                    openTab(tabs[i]);
                }
            }
            x += tw + gap;
        }
        if (!narrow) {
            searchPill(w - pad - 128, cy, a);
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        gui.onClick(click.button(), doubled);
        return true;
    }

    @Override
    public boolean mouseReleased(Click click) {
        gui.onRelease(click.button());
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        gui.onScroll(vertical);
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (closing) {
            return true;
        }
        int key = input.key();
        swallowChar = false;
        if (gui.capturing != null) {
            gui.onKey(input);
            swallowChar = true;
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            escape();
            return true;
        }
        if (gui.onKey(input)) {
            return true;
        }
        if (Aqua.keybinds().menu.matchesKey(input)) {
            close();
            return true;
        }
        boolean free = sheet == null && search == null;
        if (key == GLFW.GLFW_KEY_SLASH && sheet == null) {
            swallowChar = true;
            search("");
            return true;
        }
        if (free && !pageView) {
            switch (key) {
                case GLFW.GLFW_KEY_LEFT -> orbit.turn(-1);
                case GLFW.GLFW_KEY_RIGHT -> orbit.turn(1);
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> openTab(orbit.selected());
                default -> {
                }
            }
        } else if (free && (key == GLFW.GLFW_KEY_TAB)) {
            int dir = (input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0 ? -1 : 1;
            openTab(Tab.values()[Math.floorMod(tab.ordinal() + dir, Tab.values().length)]);
        }
        return true;
    }

    private void escape() {
        if (gui.overlay != null) {
            gui.overlay = null;
            UiSounds.click(0.8f);
            return;
        }
        if (sheet != null && !sheet.closing()) {
            if (gui.focus != null && gui.focus.startsWith("sheet.")) {
                gui.focus = null;
            } else if (!sheet.back()) {
                closeSheet();
            }
            return;
        }
        if (search != null && !search.closing()) {
            closeSearch();
            return;
        }
        if (gui.focus != null) {
            gui.focus = null;
            return;
        }
        if (pageView) {
            Page pg = pageOf(tab);
            if (pg == null || !pg.back()) {
                showOrbit();
            }
            return;
        }
        close();
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (closing) {
            return true;
        }
        if (swallowChar) {
            swallowChar = false;
            return true;
        }
        if (gui.focus == null && gui.capturing == null && sheet == null && search == null && input.isValidChar()
                && input.codepoint() > ' ') {
            search(input.asString());
            return true;
        }
        gui.onChar(input);
        return true;
    }
}
