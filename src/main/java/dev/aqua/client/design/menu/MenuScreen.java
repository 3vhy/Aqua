package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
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
import dev.aqua.client.render.GlassBlur;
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
import java.util.Locale;
import java.util.Map;

/**
 * Aqua's menu: windows of glass over the world, with a dock below them. The main window holds every
 * module and page; apps (Wardrobe, Music, Themes, ...) can also have windows of their own, side by
 * side. Spotlight finds and runs anything, and the Control Centre has the switches used most.
 *
 * <p>Everything is laid out from {@link Logical}, so the menu also works on a surface in the air.
 */
public final class MenuScreen extends Screen implements dev.aqua.client.spatial.AirScreen {
    /** For the in-game tests: forces the hover look on one card (by its id). */
    @Nullable static String forcedHover;
    /** For the in-game tests: stands in for {@link Spatial}, and records what was sent into the air. */
    @Nullable static java.util.function.Consumer<Screen> airHook;
    private static Tab lastTab = Tab.RENDER;
    private static final float MARGIN = 12;

    @Nullable private final Screen parent;
    final Gui gui = new Gui();
    private final Spring open = new Spring(0f, Motion.STANDARD);
    private boolean closing;
    private final Map<Tab, Page> pages = new EnumMap<>(Tab.class);
    /** Back to front. */
    private final List<MenuWindow> windows = new ArrayList<>();
    private final Dock dock;
    private final ControlCentre centre = new ControlCentre(this);
    @Nullable private Spotlight search;
    private Tab lastModules = Tab.RENDER;
    private boolean reveal = true;
    /** The key just pressed was used up (a capture, '/'): drop the character it types. */
    private boolean swallowChar;
    private boolean compact;
    /** Free area for windows, last frame. */
    private float ax, ay, aw = 1, ah = 1;

    public MenuScreen(@Nullable Screen parent) {
        super(Text.literal("Aqua"));
        this.parent = parent;
        this.dock = new Dock(this);
        restoreWindows();
        open.target(1f);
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
        saveWindows();
        Aqua.config().save();
        if (Motion.reduced()) {
            client.setScreen(parent);
        }
    }

    @Override
    public void removed() {
        saveWindows();
        Aqua.config().save();
    }

    // ------------------------------------------------------------------ windows

    /** An app can have a window of its own; module categories always live in the main window. */
    static boolean isApp(Tab t) {
        return t.category == null;
    }

    Page page(Tab t) {
        return pages.computeIfAbsent(t, k -> switch (k) {
            case PROFILE -> new ProfilePage(this);
            case WARDROBE -> new WardrobePage(this);
            case MUSIC -> new MusicPage(this);
            case FRIENDS -> new FriendsPage(this);
            case THEMES -> new ThemesPage(this);
            case CONFIGS -> new ConfigsPage(this);
            case KEYS -> new KeysPage(this);
            case SETTINGS -> new SettingsPage(this);
            default -> new ModulesPage(this, k);
        });
    }

    @Nullable
    private MenuWindow window(@Nullable Tab app) {
        for (MenuWindow w : windows) {
            if (w.app == app && w.state != MenuWindow.State.CLOSING) {
                return w;
            }
        }
        return null;
    }

    /** The open window in front, or null. */
    @Nullable
    MenuWindow front() {
        for (int i = windows.size() - 1; i >= 0; i--) {
            if (windows.get(i).state == MenuWindow.State.OPEN) {
                return windows.get(i);
            }
        }
        return null;
    }

    private void raise(MenuWindow w) {
        if (windows.get(windows.size() - 1) != w) {
            windows.remove(w);
            windows.add(w);
        }
    }

    private MenuWindow mainWindow() {
        MenuWindow w = window(null);
        if (w == null) {
            w = new MenuWindow(this, null, lastTab);
            windows.add(w);
        }
        return w;
    }

    private void focusWindow(MenuWindow w) {
        w.restore();
        raise(w);
    }

    /** The main window, in front (the dock's Modules tile). */
    void openMain() {
        focusWindow(mainWindow());
        reveal = true;
    }

    /** An app from the dock: its own window, or a page of the main one where there is only room for one. */
    void openApp(Tab t) {
        MenuWindow own = window(t);
        if (own != null) {
            focusWindow(own);
        } else if (compact) {
            openTab(t);
        } else {
            popOut(t);
        }
    }

    /** Gives an app a window of its own. */
    void popOut(Tab t) {
        MenuWindow main = window(null);
        if (main != null && main.tab() == t) {
            main.show(lastModules);
            lastTab = lastModules;
        }
        int n = 0;
        for (MenuWindow w : windows) {
            if (!w.main()) {
                n++;
            }
        }
        MenuWindow w = new MenuWindow(this, t, t);
        w.cascade = 1 + n % 5;
        windows.add(w);
        UiSounds.click(1.1f);
    }

    void closeWindow(MenuWindow w) {
        w.close();
        gui.overlay = null;
        gui.focus = null;
        for (MenuWindow o : windows) {
            if (o.state != MenuWindow.State.CLOSING) {
                return;
            }
        }
        if (dock.room(Logical.width()) <= 0) {
            // Nothing left to come back to.
            close();
        }
    }

    void minimise(MenuWindow w) {
        w.minimise();
        gui.overlay = null;
        gui.focus = null;
    }

    boolean anyMinimised() {
        for (MenuWindow w : windows) {
            if (w.state == MenuWindow.State.MINIMISED) {
                return true;
            }
        }
        return false;
    }

    boolean running(@Nullable Tab app, boolean main) {
        return main ? window(null) != null : app != null && window(app) != null;
    }

    /** Apps with a window that have no tile of their own in the dock. */
    List<Tab> openApps() {
        List<Tab> out = new ArrayList<>(2);
        for (Tab t : Tab.values()) {
            if (isApp(t) && window(t) != null) {
                out.add(t);
            }
        }
        return out;
    }

    /** Puts every window back to its first size and place. */
    void resetWindows() {
        for (MenuWindow w : windows) {
            w.zoomed = false;
            w.saved = null;
            w.placed = false;
        }
        Aqua.ui().menuWindows.set("");
    }

    private void saveWindows() {
        if (GuiSurface.current() != null || compact) {
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (MenuWindow w : windows) {
            if (w.state == MenuWindow.State.CLOSING) {
                continue;
            }
            float[] p = w.place(ax, ay, aw, ah);
            sb.append(w.main() ? "main" : w.app.name()).append(String.format(Locale.ROOT, ":%.4f,%.4f,%.0f,%.0f,", p[0], p[1], p[2], p[3]))
                    .append(w.state == MenuWindow.State.MINIMISED ? "m" : "o").append(w.zoomed ? "z" : "").append(';');
        }
        Aqua.ui().menuWindows.set(sb.toString());
    }

    /** Reads the saved windows; anything that makes no sense is skipped. */
    private void restoreWindows() {
        if (Aqua.ui().menuRestore.on()) {
            for (String part : Aqua.ui().menuWindows.get().split(";")) {
                int colon = part.indexOf(':');
                String[] v = colon > 0 ? part.substring(colon + 1).split(",") : new String[0];
                if (v.length != 5) {
                    continue;
                }
                boolean main = part.startsWith("main:");
                Tab app = main ? null : Tab.byName(part.substring(0, colon));
                if (!main && (app == null || !isApp(app)) || window(app) != null) {
                    continue;
                }
                float[] p = new float[4];
                boolean ok = true;
                for (int i = 0; i < 4; i++) {
                    try {
                        p[i] = Float.parseFloat(v[i]);
                    } catch (NumberFormatException e) {
                        ok = false;
                    }
                    ok &= Float.isFinite(p[i]) && Math.abs(p[i]) < 10000;
                }
                if (!ok) {
                    continue;
                }
                MenuWindow w = new MenuWindow(this, app, main ? lastTab : app);
                w.saved = p;
                w.zoomed = v[4].contains("z");
                if (v[4].startsWith("m")) {
                    w.startMinimised();
                }
                windows.add(w);
            }
        }
        if (lastTab.category != null) {
            lastModules = lastTab;
        }
        MenuWindow main = window(null);
        if (main != null && window(lastTab) != null) {
            lastTab = lastModules;
            main.show(lastTab);
        }
        if (front() == null) {
            focusWindow(mainWindow());
        }
    }

    // ------------------------------------------------------------------ navigation (also used by the tests)

    /** Opens a place: its own window if it has one, else a page of the main window. */
    public void openTab(Tab t) {
        MenuWindow own = isApp(t) ? window(t) : null;
        if (own != null) {
            focusWindow(own);
        } else {
            MenuWindow main = mainWindow();
            if (main.module() != null) {
                leaveDetail(main);
            }
            main.show(t);
            focusWindow(main);
            lastTab = t;
            if (t.category != null) {
                lastModules = t;
            }
            reveal = true;
        }
        UiSounds.click(1.05f);
    }

    /** The place shown by the window in front. */
    public Tab currentTab() {
        MenuWindow w = front();
        return w != null ? w.tab() : lastTab;
    }

    public void openSettings(Module m) {
        openSettings(m, null);
    }

    /** Opens a module's page in the main window, scrolled to one setting if given. */
    public void openSettings(Module m, @Nullable String settingId) {
        MenuWindow main = mainWindow();
        focusWindow(main);
        if (main.module() == m) {
            if (settingId != null) {
                main.detail().focus(settingId);
            }
            return;
        }
        leaveDetail(main);
        main.push(new ModulePage(this, m, settingId));
    }

    private void leaveDetail(MenuWindow main) {
        gui.overlay = null;
        gui.focus = null;
        if (main.module() != null) {
            gui.forget(ModulePage.prefix(main.module()));
        }
    }

    /** Back from a module's page. */
    public void closeSheet() {
        MenuWindow main = window(null);
        if (main != null) {
            main.pop();
            gui.overlay = null;
            if (gui.focus != null && gui.focus.startsWith("sheet.")) {
                gui.focus = null;
            }
        }
    }

    /** The module whose page is open, or null. */
    @Nullable
    public Module sheetModule() {
        MenuWindow main = window(null);
        return main != null ? main.module() : null;
    }

    /** Opens Spotlight with some text already typed. */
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
        saveWindows();
        if (airHook != null) {
            airHook.accept(this);
        } else {
            Spatial.openInAir(this);
        }
    }

    /** True once after the shown place changed: the sidebar scrolls to it. */
    boolean takeReveal() {
        boolean r = reveal;
        reveal = false;
        return r;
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

    // The three methods below are what a window in the air asks of a screen with its own text fields.

    public boolean wantsKeyboard() {
        return gui.focus != null || gui.capturing != null;
    }

    public void releaseKeyboard() {
        gui.focus = null;
        closeSearch();
    }

    public int[] airSize() {
        return new int[]{680, 420};
    }

    /** For the in-game tests: where things are, in window pixels. */
    public Probe probe() {
        return new Probe(this);
    }

    /** What the in-game tests may ask about the windows and the dock. */
    public static final class Probe {
        private final MenuScreen menu;

        private Probe(MenuScreen menu) {
            this.menu = menu;
        }

        /** {x, y, w, h} of the main window (null) or an app's, in window pixels; null when it is not open. */
        @Nullable
        public double[] window(@Nullable Tab app) {
            MenuWindow w = menu.window(app);
            if (w == null || w.state != MenuWindow.State.OPEN) {
                return null;
            }
            double k = Logical.pixelRatio();
            float[] r = w.bounds();
            return new double[]{r[0] * k, r[1] * k, r[2] * k, r[3] * k};
        }

        /** Middle of a light: 0 close, 1 minimise, 2 zoom. */
        @Nullable
        public double[] light(@Nullable Tab app, int i) {
            MenuWindow w = menu.window(app);
            double k = Logical.pixelRatio();
            return w == null ? null : new double[]{(w.lightX + i * 21) * k, w.lightY * k};
        }

        @Nullable
        public double[] dock(String name) {
            float[] t = menu.dock.tile(name);
            double k = Logical.pixelRatio();
            return t == null ? null : new double[]{t[0] * k, t[1] * k};
        }

        public boolean open(@Nullable Tab app) {
            MenuWindow w = menu.window(app);
            return w != null && w.state == MenuWindow.State.OPEN;
        }

        public boolean minimised(@Nullable Tab app) {
            MenuWindow w = menu.window(app);
            return w != null && w.state == MenuWindow.State.MINIMISED;
        }

        public boolean zoomed(@Nullable Tab app) {
            MenuWindow w = menu.window(app);
            return w != null && w.zoomed;
        }

        /** The app of the front window; null when it is the main one or there is none. */
        @Nullable
        public Tab frontApp() {
            MenuWindow w = menu.front();
            return w == null ? null : w.app;
        }

        public void airHook(@Nullable java.util.function.Consumer<Screen> hook) {
            airHook = hook;
        }

        /** Presses a named control as last drawn, or null: {x, y} in window pixels. */
        @Nullable
        public double[] control(String id) {
            float[] r = menu.gui.placed.get(id);
            double k = Logical.pixelRatio();
            return r == null ? null : new double[]{r[0] * k, r[1] * k};
        }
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
        if (GuiSurface.current() != null) {
            return;
        }
        float a = open.get01();
        boolean world = client.world != null;
        int base = Tokens.bgBase();
        if (!world) {
            // From the title screen: a quiet sky of the theme's own colours for the glass to catch.
            ctx.fill(0, 0, width, height, Colors.withAlpha(Colors.lerp(base, Tokens.accent(), 0.10f), a));
            Logical.push(ctx);
            float w = Logical.width();
            float h = Logical.height();
            Paint.radial(ctx, w * 0.22f, h * 0.20f, h * 0.8f, Colors.withAlpha(Tokens.accent(), 0.42f * a));
            Paint.radial(ctx, w * 0.82f, h * 0.80f, h * 0.9f, Colors.withAlpha(Tokens.gradientEnd(), 0.30f * a));
            Logical.pop(ctx);
        } else if (Aqua.ui().menuDim.on()) {
            ctx.fill(0, 0, width, height, Colors.withAlpha(base, (Aqua.ui().glass() ? 0.20f : 0.45f) * a));
        }
        boolean all = Aqua.ui().blur.on();
        if (Aqua.ui().glass()) {
            ctx.createNewRootLayer();
            GlassBlur.requestStrength(GlassBlur.Slot.BACKDROP, 2 + Math.round(Aqua.ui().glassBlur.f()));
            GlassBlur.cacheBackdrop();
            ctx.applyBlur();
            GlassBlur.markBackdrop(true);
            if (all) {
                dev.aqua.client.render.R2D.glass(ctx, 0, 0, width, height, 0, dev.aqua.client.render.R2D.ALL, 0.12f,
                        Colors.withAlpha(0xFFFFFF, a), Colors.withAlpha(base, 0.6f * a), 0f, 0f);
            }
        } else if (all && world) {
            ctx.applyBlur();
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
        Logical.push(ctx);
        float w = Logical.width();
        float h = Logical.height();
        boolean air = GuiSurface.current() != null;
        compact = air || w < 760;
        dock.air = air;
        ModulesPage.DRAWN.clear();

        dock.place(w, h);
        float room = dock.room(w);
        float m = air ? 0 : compact ? 6 : MARGIN;
        ax = m;
        ay = m;
        aw = w - m * 2;
        ah = h - m - Math.max(m, room);
        for (MenuWindow win : windows) {
            win.layout(ax, ay, aw, ah, compact, dock.centreOf(win.app), dock.middle());
        }
        windows.removeIf(MenuWindow::gone);

        // Which layer the mouse belongs to; everything under it stays still.
        boolean modal = searching() || centre.isOpen();
        boolean dockHot = !closing && !modal && g.active == null && dock.contains(g.mx, g.my);
        MenuWindow hot = null;
        if (!closing && !modal && !dockHot) {
            for (int i = windows.size() - 1; i >= 0 && hot == null; i--) {
                if (windows.get(i).contains(g.mx, g.my)) {
                    hot = windows.get(i);
                }
            }
            if (g.active != null) {
                hot = front();
            } else if (hot != null && (g.clicked || g.rightClicked) && hot != front()) {
                raise(hot);
                gui.focus = null;
            }
        }
        MenuWindow front = front();
        List<MenuWindow> order = List.copyOf(windows);
        for (MenuWindow win : order) {
            if (win.hidden() || compact && win != front && front != null && front.settled() && win.state == MenuWindow.State.OPEN) {
                continue;
            }
            win.render(g, a, win == front, win == hot);
        }
        dock.render(g, w, h, a, dockHot);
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
        Logical.pop(ctx);
        g.end();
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
        if (searching() || centre.isOpen()) {
            return true;
        }
        switch (key) {
            case GLFW.GLFW_KEY_TAB -> step((input.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0 ? -1 : 1);
            case GLFW.GLFW_KEY_DOWN -> step(1);
            case GLFW.GLFW_KEY_UP -> step(-1);
            default -> {
            }
        }
        return true;
    }

    /** The next or previous place in the sidebar. */
    private void step(int dir) {
        MenuWindow main = window(null);
        Tab[] all = Tab.values();
        openTab(all[Math.floorMod((main != null ? main.tab() : lastTab).ordinal() + dir, all.length)]);
    }

    private void escape() {
        if (gui.overlay != null) {
            gui.overlay = null;
            UiSounds.click(0.8f);
            return;
        }
        if (searching()) {
            closeSearch();
            return;
        }
        if (gui.focus != null) {
            gui.focus = null;
            return;
        }
        if (centre.isOpen()) {
            centre.close();
            return;
        }
        MenuWindow front = front();
        if (front != null && front.back()) {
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
        if (gui.focus == null && gui.capturing == null && gui.overlay == null && !searching() && !centre.isOpen() && input.isValidChar()
                && input.codepoint() > ' ') {
            search(input.asString());
            return true;
        }
        gui.onChar(input);
        return true;
    }
}
