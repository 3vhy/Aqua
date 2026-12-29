package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Backdrop;
import dev.aqua.client.design.Logical;
import dev.aqua.client.design.Logo;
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
import dev.aqua.client.render.surface.GuiSurface;
import dev.aqua.client.spatial.Spatial;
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
import java.util.Map;

/**
 * Aqua's menu. It opens on the orbit ({@link OrbitView}); a place opens as a page with every other
 * place in the bar above it, and a module's settings open as a panel of glass over the page.
 *
 * <p>Everything is laid out from {@link Logical}, so the menu also works on a surface in the air.
 */
public final class MenuScreen extends Screen implements dev.aqua.client.spatial.AirScreen {
    /** For the in-game tests: forces the hover look on one card (by its id). */
    @Nullable static String forcedHover;
    /** For the in-game tests: stands in for {@link Spatial}, and records what was sent into the air. */
    @Nullable static java.util.function.Consumer<Screen> airHook;
    private static Tab lastTab = Tab.RENDER;

    @Nullable private final Screen parent;
    final Gui gui = new Gui();
    private float laidOut;
    private final Spring open = new Spring(0f, Motion.STANDARD);
    private boolean closing;
    private final Map<Tab, Page> pages = new EnumMap<>(Tab.class);
    private final Map<Tab, Scroller> scrolls = new EnumMap<>(Tab.class);
    private final Map<Tab, Spring> morphs = new EnumMap<>(Tab.class);
    private final OrbitView orbit;
    /** The place shown; {@link #pageView} says whether it is open or only in front on the orbit. */
    private Tab tab = lastTab;
    private boolean pageView;
    private final Spring page = new Spring(0f, Motion.STANDARD);
    private final Spring tabFade = new Spring(1f, Motion.STANDARD);
    @Nullable private Panel panel;
    @Nullable private Panel leaving;
    private final Spring dim = new Spring(0f, Motion.STANDARD);
    private final ControlCentre centre = new ControlCentre(this);
    @Nullable private Spotlight search;
    /** The key just pressed was used up (a capture, '/'): drop the character it types. */
    private boolean swallowChar;

    public MenuScreen(@Nullable Screen parent) {
        super(Text.literal("Aqua"));
        this.parent = parent;
        this.orbit = new OrbitView(this, tab);
        for (Tab t : Tab.values()) {
            morphs.put(t, new Spring(t == tab.home() ? 1f : 0f, Motion.BOUNCY));
        }
        open.target(1f);
        if (Motion.reduced()) {
            open.snap(1f);
        }
        ConfigPhoto.want(Aqua.config().activeProfile(), false);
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

    Page page(Tab t) {
        return pages.computeIfAbsent(t, k -> switch (k) {
            case PROFILE -> new ProfilePage(this);
            case WARDROBE -> new WardrobePage(this);
            case MUSIC -> new MusicPage(this);
            case FRIENDS -> new FriendsPage(this);
            case THEMES -> new ThemesPage(this);
            case CONFIGS -> new ConfigsPage(this);
            case KEYS -> new KeysPage(this);
            case SETTINGS -> new ClientPage(this);
            default -> new ModulesPage(this, k);
        });
    }

    /** Opens a place as a page. */
    public void openTab(Tab t) {
        if (t != tab || !pageView) {
            tabFade.snap(pageView ? 0f : 1f);
            tabFade.target(1f);
            gui.focus = null;
            gui.overlay = null;
        }
        closeSheet();
        tab = t;
        lastTab = t;
        pageView = true;
        orbit.turnTo(t);
        UiSounds.click(1.05f);
    }

    /** Back to the orbit, turned to the current place. */
    public void showOrbit() {
        closeSheet();
        pageView = false;
        gui.focus = null;
        gui.overlay = null;
        orbit.turnTo(tab);
    }

    public boolean onOrbit() {
        return !pageView;
    }

    /** The planet in front. */
    public Tab orbitSelected() {
        return orbit.selected();
    }

    /** The place shown, or the one last shown while the orbit is up. */
    public Tab currentTab() {
        return tab;
    }

    /** True while this place is open with nothing over it (a page may then read the keyboard). */
    boolean showing(Tab t) {
        return pageView && tab == t && panel == null && !searching() && !centre.isOpen();
    }

    public void openSettings(Module m) {
        openSettings(m, null);
    }

    /** Opens a module's panel, scrolled to one setting if given. */
    public void openSettings(Module m, @Nullable String settingId) {
        if (panel != null && panel.page instanceof ModulePage p && p.module == m) {
            p.focus(settingId);
            return;
        }
        if (panel != null) {
            gui.forget(panel.prefix);
        }
        openPanel(new Panel(Catalog.icon(m), m.name(), Catalog.line(m), new ModulePage(this, m, settingId), ModulePage.prefix(m), m));
    }

    void openPanel(Panel p) {
        if (!pageView) {
            pageView = true;
        }
        gui.overlay = null;
        gui.focus = null;
        leaving = null;
        panel = p;
    }

    /** Closes the open panel, if there is one. */
    public void closeSheet() {
        if (panel != null) {
            leaving = panel;
            panel = null;
            leaving.close();
            gui.overlay = null;
            gui.focus = null;
        }
    }

    /** The module whose panel is open, or null. */
    @Nullable
    public Module sheetModule() {
        return panel != null ? panel.module : null;
    }

    /** Opens the search with some text already typed. */
    public void search(String text) {
        centre.close();
        gui.overlay = null;
        if (search == null || search.closing()) {
            search = new Spotlight(this, text);
        }
        gui.setText(Spotlight.FIELD, text);
        gui.focus(Spotlight.FIELD);
    }

    void closeSearch() {
        if (search != null) {
            search.close();
            if (Spotlight.FIELD.equals(gui.focus)) {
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
            for (Spotlight.Result r : search.results()) {
                out.add(r.action() != null ? "action:" + r.action().name() : r.tab() != null ? "tab:" + r.tab().label
                        : r.setting() != null ? r.module().id() + "/" + r.setting().id() : r.module().id());
            }
        }
        return out;
    }

    public boolean controlCentreOpen() {
        return centre.isOpen();
    }

    public void toggleControlCentre() {
        if (centre.isOpen()) {
            centre.close();
        } else {
            closeSearch();
            centre.open();
        }
        UiSounds.click(1.05f);
    }

    void openHudEditor() {
        client.setScreen(new HudEditorScreen(this));
    }

    boolean canOpenInAir() {
        return GuiSurface.current() == null && (airHook != null || Spatial.available());
    }

    /** Moves the menu off the monitor onto a window that floats in the world. */
    void openInAir() {
        UiSounds.click(1.1f);
        if (airHook != null) {
            airHook.accept(this);
        } else {
            Spatial.openInAir(this);
        }
    }

    public static void setForcedHover(@Nullable String moduleId) {
        forcedHover = moduleId == null ? null : "card." + moduleId;
    }

    /** Opens the Friends page. */
    public void openFriends() {
        openTab(Tab.FRIENDS);
    }

    /** For tests: waits for the next key or mouse button, as a key field does. */
    public void startCapture(String id, java.util.function.Consumer<Gui.Capture> done) {
        gui.startCapture(id, done);
    }

    @Override
    public boolean wantsKeyboard() {
        return gui.focus != null || gui.capturing != null;
    }

    @Override
    public void releaseKeyboard() {
        gui.focus = null;
        gui.capturing = null;
        closeSearch();
    }

    public boolean capturing() {
        return gui.capturing != null;
    }

    /** For tests: the centre of a module's card as last drawn, in window pixels, or null. */
    @Nullable
    public static double[] cardCenter(String moduleId) {
        float[] r = ModulesPage.DRAWN.get(moduleId);
        if (r == null) {
            return null;
        }
        double k = Logical.pixelRatio();
        return new double[]{(r[0] + r[2] / 2f) * k, (r[1] + r[3] / 2f) * k};
    }

    /** For tests: the middle of a named control as last drawn, in window pixels, or null. */
    @Nullable
    public double[] control(String id) {
        float[] r = gui.placed.get(id);
        double k = Logical.pixelRatio();
        return r == null ? null : new double[]{r[0] * k, r[1] * k};
    }

    /** For tests: the width the menu was last laid out for, in the units of its own drawing. */
    public float laidOut() {
        return laidOut;
    }

    /** For tests: see {@link #airHook}. */
    public static void setAirHook(@Nullable java.util.function.Consumer<Screen> hook) {
        airHook = hook;
    }

    /** The size this screen likes as a window in the air. */
    public int[] airSize() {
        return new int[]{820, 500};
    }

    // ------------------------------------------------------------------ data

    /** A tab's modules in the order the page shows them (HUD first, then by name). */
    public static List<Module> modules(Tab t) {
        List<Module> out = new ArrayList<>(t.category != null ? Aqua.modules().inCategory(t.category) : List.of());
        out.sort(Lens::compare);
        return out;
    }

    String menuKeyName() {
        String k = Aqua.keybinds().menu.getBoundKeyLocalizedText().getString();
        return k.isEmpty() ? "No key" : k;
    }

    // ------------------------------------------------------------------ frame

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (GuiSurface.current() == null) {
            Backdrop.draw(ctx, width, height, open.get01());
        }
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
        Gui g = gui;
        g.begin(ctx, Logical.fromGui(mouseX), Logical.fromGui(mouseY));
        g.placed.clear();
        ModulesPage.DRAWN.clear();
        Logical.push(ctx);
        float w = Logical.width();
        laidOut = w;
        float h = Logical.height();
        if (GuiSurface.current() != null) {
            Skin.window(ctx, 0, 0, w, h, Skin.WINDOW_R, a, 1f);
        }
        float s = Motion.OPEN_SCALE + (1f - Motion.OPEN_SCALE) * open.get();
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(w / 2f, h / 2f);
        ctx.getMatrices().scale(s, s);
        ctx.getMatrices().translate(-w / 2f, -h / 2f);

        boolean over = searching() || centre.isOpen();
        boolean covered = over || panel != null || closing;
        page.target(pageView);
        float p = Motion.reduced() ? (pageView ? 1f : 0f) : page.get01();
        if (p < 0.999f) {
            g.blocked = covered || pageView;
            g.alpha = a * (1f - p);
            orbit.frame(g, w, h, g.alpha, p);
        }
        if (p > 0.001f) {
            g.blocked = covered || !pageView;
            g.alpha = a * p;
            pageView(g, w, h, g.alpha, p);
        }
        float d = dim.target(panel != null || searching()).get01();
        if (d > 0.003f) {
            Paint.fill(ctx, 0, 0, w, h, 0, Colors.withAlpha(Tokens.bgBase(), 0.52f * d * a));
        }
        Panel shown = panel != null ? panel : leaving;
        if (shown != null) {
            g.blocked = over || closing || panel == null;
            g.alpha = a;
            shown.render(this, g, w, h, a);
            if (shown == leaving && leaving.gone()) {
                g.forget(leaving.prefix);
                leaving = null;
            }
        }
        g.alpha = a;
        g.blocked = false;
        centre.render(g, w, h, a, !searching() && !closing);
        if (search != null) {
            g.blocked = closing;
            search.render(g, w, h, a);
            if (search != null && search.gone()) {
                search = null;
            }
        }
        g.blocked = false;
        g.alpha = a;
        g.renderOverlay();
        tooltip(g, ctx, w, h, a);
        ctx.getMatrices().popMatrix();
        Logical.pop(ctx);
        g.end();
    }

    // ------------------------------------------------------------------ page

    static final String HINT = "Click to toggle  ·  Right-click for settings  ·  Esc for the orbit";

    private void pageView(Gui g, float w, float h, float a, float p) {
        DrawContext ctx = g.ctx;
        boolean narrow = w < 1000;
        boolean low = h < 560;
        float pad = narrow ? (w < 560 ? 20 : 30) : 57;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(0, (1f - p) * 18f);
        topBar(g, w, pad, narrow, a);
        float fade = tabFade.get01();
        float ca = a * (0.1f + 0.9f * fade);
        g.alpha = ca;
        Page pg = page(tab);
        float top = narrow ? 68 : 109;
        float right = w - pad;
        float cy = top + 28;
        // Where the controls do not fit beside the title they get a row of their own.
        Tab[] beside = tab.pages();
        String[] names = new String[beside.length];
        int at = 0;
        for (int i = 0; i < beside.length; i++) {
            names[i] = beside[i].home() == beside[i] ? "Overview" : beside[i].label;
            if (beside[i].category != null && beside[i].home() == beside[i]) {
                names[i] = "Modules";
            }
            at = beside[i] == tab ? i : at;
        }
        float room = right - pad;
        float segW = beside.length > 1 ? Skin.segmentedWidth(names) : 0;
        boolean below = w < 700 && segW > 0;
        if (segW > 0) {
            float sw = below ? room : segW;
            int to = Skin.segmented(g, "beside", below ? pad : right - segW, below ? top + 82 : cy, sw, names, at);
            if (to != at) {
                openTab(beside[to]);
            }
            if (!below) {
                right -= segW + 14;
            }
        }
        right = pg.toolbar(g, right, cy);
        float tw = Math.max(60, right - pad - 14);
        Type.PAGE_TITLE.draw(ctx, Type.PAGE_TITLE.fit(tab.label, tw), pad, top, Colors.withAlpha(Tokens.textPrimary(), ca));
        Type.CARD_DESC.draw(ctx, Type.CARD_DESC.fit(tab.tagline, tw), pad, top + 42, Colors.withAlpha(Tokens.textSecondary(), ca));

        float y = top + 78 + (below ? 38 : 0);
        float foot = low ? 14 : 46;
        float vh = h - y - foot;
        Scroller sc = scrolls.computeIfAbsent(tab, k -> new Scroller());
        float slide = (1f - fade) * 14f;
        if (pg.fixed(w - pad * 2, vh)) {
            pg.renderFixed(g, pad, y + slide, w - pad * 2, vh);
        } else {
            float jump = pg.takeScroll();
            if (jump >= 0) {
                sc.to(jump);
            }
            g.pushClip(0, y - 14, w, vh + 24);
            sc.frame(g, 0, y, w, vh, 14, 72f, (gg, off) -> {
                gg.translate(0, y - off + slide);
                float b = pg.render(gg, pad, 0, w - pad * 2);
                gg.untranslate();
                return b;
            });
            g.popClip();
            Skin.scrollbar(ctx, w - pad / 2f - 2, y, vh, sc.content(), sc.at(), a);
        }
        g.alpha = a;
        if (!low) {
            Type.HINT.drawCentered(ctx, Type.HINT.fit(pg.hint(), w - 40), w / 2f, h - 24, Colors.withAlpha(Tokens.textMuted(), a));
        }
        ctx.getMatrices().popMatrix();
    }

    /** The bar over every page: the drop (back to the orbit), the places, and the search. */
    private void topBar(Gui g, float w, float pad, boolean narrow, float a) {
        DrawContext ctx = g.ctx;
        float cy = narrow ? 34 : 50;
        float lw = narrow ? 38 : 148;
        g.place("logo", pad - 6, cy - 19, lw, 38);
        boolean over = g.hover(pad - 6, cy - 19, lw, 38);
        float lh = g.hoverFade("logo", over);
        Paint.radial(ctx, pad + 13, cy, 26, Colors.withAlpha(Tokens.accent(), (0.25f + 0.25f * lh) * a));
        Logo.draw(ctx, pad + 13, cy, 34, a);
        if (!narrow) {
            Logo.word(ctx, pad + 38 + 47, cy, 13.3f, a);
        }
        if (over) {
            g.tooltip("Back to the orbit");
        }
        if (g.click(pad - 6, cy - 19, lw, 38)) {
            UiSounds.click(0.95f);
            showOrbit();
        }
        Tab[] tabs = Tab.planets();
        Tab home = tab.home();
        float size = 42;
        float gap = 10;
        float from = pad + 26 + 12;
        float label = 10 + Type.BUTTON.width(home.label) + 16;
        if (narrow) {
            gap = 6;
            float free = w - pad - from - 34 - gap;
            size = Math.min(42f, (free - label - gap * (tabs.length - 1)) / tabs.length);
            if (size < 28) {
                label = 0;
                size = Math.min(42f, (free - gap * (tabs.length - 1)) / tabs.length);
            }
        }
        float[] widths = new float[tabs.length];
        float total = -gap;
        for (int i = 0; i < tabs.length; i++) {
            float m = Math.max(0f, morphs.get(tabs[i]).target(tabs[i] == home).get());
            float own = label <= 0 ? 0 : tabs[i] == home ? label : 10 + Type.BUTTON.width(tabs[i].label) + 16;
            widths[i] = size + own * m;
            total += widths[i] + gap;
        }
        float x = narrow ? from + Math.max(0f, (w - pad - from - 34 - gap - total) / 2f) : (w - total) / 2f;
        for (int i = 0; i < tabs.length; i++) {
            Tab t = tabs[i];
            float tw = widths[i];
            float y = cy - size / 2f;
            g.place("tab." + t.name(), x, y, tw, size);
            boolean hot = g.hover(x, y, tw, size);
            float hov = g.hoverFade("tab." + i, hot);
            float m = morphs.get(t).get01();
            if (m < 0.999f) {
                Paint.glassButton(ctx, x, y, tw, size, hov, (1f - m) * a);
            }
            if (m > 0.001f) {
                Paint.glow(ctx, x, y, tw, size, size / 2f, 18, Tokens.glow(0.40f * m * a));
                Paint.gradientH(ctx, x, y, tw, size, size / 2f, Colors.withAlpha(Tokens.gradientEnd(), m * a), Colors.withAlpha(Tokens.gradientStart(), m * a));
                Paint.borderV(ctx, x, y, tw, size, size / 2f, 1f, Colors.withAlpha(0xFFFFFFFF, 0.34f * m * a), Colors.withAlpha(0xFFFFFFFF, 0.10f * m * a));
            }
            float is = 19f * size / 42f;
            float inset = (size - is) / 2f;
            float ix = x + inset + (label > 0 ? (14f * size / 42f - inset) * m : 0);
            if (t == Tab.PROFILE) {
                Avatar.draw(ctx, ix + is / 2f, cy, is + 7 * size / 42f, a);
            } else {
                Paint.icon(ctx, t.icon, ix, cy - is / 2f, is,
                        Colors.withAlpha(Colors.lerp(Colors.lerp(Tokens.iconOff(), Tokens.textPrimary(), 0.25f + hov * 0.6f), Tokens.onAccent(), m), a));
            }
            if (m > 0.05f && label > 0) {
                g.pushClip(x, y, tw - 6, size);
                Type.BUTTON.drawMid(ctx, t.label, ix + is + 9, cy, Colors.withAlpha(Tokens.onAccent(), m * a));
                g.popClip();
            }
            if (hot && t != home) {
                g.tooltip(t.label);
            }
            if (g.click(x, y, tw, size)) {
                openTab(t);
            }
            x += tw + gap;
        }
        if (narrow) {
            if (Controls.iconButton(g, "search.open", w - pad - 34, cy - 17, 34, Icon.SEARCH, "Search")) {
                search("");
            }
        } else {
            searchPill(w - pad, cy, a);
        }
    }

    /** The search pill, right-aligned at {@code right}. */
    void searchPill(float right, float cy, float a) {
        Gui g = gui;
        DrawContext ctx = g.ctx;
        float sw = 152;
        float x = right - sw;
        g.place("search.open", x, cy - 22, sw, 44);
        float hov = g.hoverFade("search.open", g.hover(x, cy - 22, sw, 44));
        Paint.glassButton(ctx, x, cy - 22, sw, 44, hov, a);
        Paint.icon(ctx, Icon.SEARCH, x + 18, cy - 8, 16, Colors.withAlpha(Tokens.textSecondary(), a));
        Type.ROW.drawMid(ctx, "Search", x + 46, cy, Colors.withAlpha(Tokens.textSecondary(), a));
        Paint.fill(ctx, x + sw - 40, cy - 12.5f, 25, 25, 7, Colors.withAlpha(0xFFFFFFFF, 0.075f * a));
        Type.BODY_MEDIUM.drawCentered(ctx, "/", x + sw - 27.5f, cy, Colors.withAlpha(Tokens.textMuted(), a));
        if (g.click(x, cy - 22, sw, 44)) {
            UiSounds.click(1f);
            search("");
        }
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
        tw = Math.min(tw, Math.min(420, w - 40));
        float th = lines.length * 16 + 14;
        float x = Math.max(6, Math.min(gui.mx + 14, w - tw - 28));
        float y = gui.my + 20;
        if (y + th > h - 8) {
            y = gui.my - th - 10;
        }
        Skin.popup(ctx, x, y, tw + 20, th, 9, a);
        float ly = y + 7;
        for (String l : lines) {
            Type.CARD_DESC.draw(ctx, Type.CARD_DESC.fit(l, tw), x + 10, ly, Colors.withAlpha(Tokens.textPrimary(), 0.92f * a));
            ly += 16;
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
        if (key == GLFW.GLFW_KEY_SPACE && (input.modifiers() & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0) {
            swallowChar = true;
            if (searching()) {
                closeSearch();
            } else {
                search("");
            }
            return true;
        }
        if (gui.onKey(input)) {
            return true;
        }
        if (Aqua.keybinds().menu.matchesKey(input)) {
            close();
            return true;
        }
        if (key == GLFW.GLFW_KEY_SLASH) {
            swallowChar = true;
            search("");
            return true;
        }
        if (searching() || centre.isOpen() || panel != null) {
            return true;
        }
        int step = switch (key) {
            case GLFW.GLFW_KEY_TAB -> (input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0 ? -1 : 1;
            // The next place waits on the left of the ring.
            case GLFW.GLFW_KEY_LEFT -> pageView ? -1 : 1;
            case GLFW.GLFW_KEY_RIGHT -> pageView ? 1 : -1;
            default -> 0;
        };
        if (step != 0 && pageView) {
            int i = java.util.Arrays.asList(Tab.planets()).indexOf(tab.home());
            openTab(Tab.planets()[Math.floorMod(i + step, Tab.planets().length)]);
        } else if (step != 0) {
            orbit.turn(step);
        } else if (!pageView && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            openTab(orbit.selected());
        }
        return true;
    }

    private void escape() {
        if (gui.overlay != null) {
            gui.overlay = null;
            UiSounds.click(0.8f);
        } else if (searching()) {
            closeSearch();
        } else if (gui.focus != null) {
            gui.focus = null;
        } else if (centre.isOpen()) {
            centre.close();
        } else if (panel != null) {
            if (!panel.page.back()) {
                UiSounds.click(0.85f);
                closeSheet();
            }
        } else if (pageView) {
            if (!page(tab).back()) {
                UiSounds.click(0.9f);
                showOrbit();
            }
        } else {
            close();
        }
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
        if (gui.focus == null && gui.capturing == null && gui.overlay == null && !searching() && !centre.isOpen() && input.isValidChar()
                && input.codepoint() > ' ') {
            search(input.asString());
            return true;
        }
        gui.onChar(input);
        return true;
    }
}
