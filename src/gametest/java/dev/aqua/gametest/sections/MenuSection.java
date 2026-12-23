package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.config.UiSettings;
import dev.aqua.client.design.menu.MenuScreen;
import dev.aqua.client.design.menu.Tab;
import dev.aqua.client.hud.editor.HudEditorScreen;
import dev.aqua.client.module.Module;
import dev.aqua.client.social.Friends;
import dev.aqua.client.util.Stats;
import net.minecraft.client.gui.screen.Screen;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/** The menu: windows, dock, Spotlight, Control Centre and every page, driven with a real mouse and keyboard. */
@SuppressWarnings("UnstableApiUsage")
public final class MenuSection extends Section {
    @Override
    protected void run() {
        int before = problems();
        command("time set 1000");
        command("weather clear");
        for (String id : new String[]{"zoom", "wings", "halo", "custom_sky"}) {
            context.runOnClient(mc -> {
                if (Aqua.modules().byId(id) != null) {
                    Aqua.modules().byId(id).setEnabled(!id.equals("custom_sky"), false);
                }
            });
        }
        context.runOnClient(mc -> {
            for (String s : new String[]{"zoom", "wings", "halo"}) {
                if (!Aqua.ui().isStarred(s)) {
                    Aqua.ui().toggleStar(s);
                }
            }
            Aqua.ui().menuWindows.set("");
        });
        size(1280, 720);
        AssertionError first = null;
        for (Runnable part : new Runnable[]{this::windows, this::remembered, this::dockOff, this::spotlight, this::controlCentre, this::air, this::themes,
                this::keyboard, this::configs, this::friends, this::profile, this::looks}) {
            try {
                part.run();
            } catch (AssertionError e) {
                // See every broken part in one run; the section still fails.
                first = first == null ? e : first;
                shot("menu_failed");
                size(1280, 720);
            }
        }
        if (first != null) {
            throw first;
        }
        context.setScreen(() -> null);
        size(1280, 720);
        noProblemsSince(before, "Menu");
    }

    // ------------------------------------------------------------------ helpers

    private void size(int w, int h) {
        context.getInput().resizeWindow(w, h);
        ticks(4);
    }

    private void open() {
        context.setScreen(() -> new MenuScreen(null));
        context.getInput().setCursorPos(4, 4);
        ticks(14);
    }

    private void menu(java.util.function.Consumer<MenuScreen> c) {
        context.runOnClient(mc -> c.accept((MenuScreen) mc.currentScreen));
        ticks(12);
    }

    private <T> T ask(Function<MenuScreen, T> f) {
        return context.computeOnClient(mc -> f.apply((MenuScreen) mc.currentScreen));
    }

    private void key(int k) {
        context.getInput().pressKey(k);
        ticks(10);
    }

    private void click(double x, double y) {
        context.getInput().setCursorPos(x, y);
        ticks(2);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(12);
    }

    /** Clicks a named control where it was drawn. */
    private void press(String id) {
        double[] at = ask(m -> m.probe().control(id));
        check(at != null, "The menu shows '" + id + "'");
        click(at[0], at[1]);
    }

    /** Turns the wheel over the page until a control is inside the window. */
    private void reveal(String id) {
        for (int i = 0; i < 60; i++) {
            double[] at = ask(m -> m.probe().control(id)), r = rect(null);
            if (at != null && at[1] > r[1] + r[3] * 0.2 && at[1] < r[1] + r[3] * 0.85) {
                return;
            }
            context.getInput().setCursorPos(r[0] + r[2] * 0.6, r[1] + r[3] * 0.5);
            context.getInput().scroll(at != null && at[1] < r[1] + r[3] * 0.2 ? 1 : -1);
            ticks(4);
        }
    }

    private void dock(String name) {
        double[] at = ask(m -> m.probe().dock(name));
        check(at != null, "The dock has " + name);
        context.getInput().setCursorPos(at[0], at[1]);
        ticks(8);
        // The tiles spread under the mouse: aim again at where it is now.
        at = ask(m -> m.probe().dock(name));
        click(at[0], at[1]);
    }

    private void light(@Nullable Tab app, int i) {
        double[] at = ask(m -> m.probe().light(app, i));
        click(at[0], at[1]);
    }

    private double[] rect(@Nullable Tab app) {
        double[] r = ask(m -> m.probe().window(app));
        check(r != null, (app == null ? "The main window" : app.label) + " is open");
        return r;
    }

    private void drag(double x0, double y0, double x1, double y1) {
        context.getInput().setCursorPos(x0, y0);
        ticks(2);
        context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(2);
        context.getInput().setCursorPos((x0 + x1) / 2, (y0 + y1) / 2);
        ticks(2);
        context.getInput().setCursorPos(x1, y1);
        ticks(3);
        context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(8);
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 2.5;
    }

    private static String at(double[] r) {
        return String.format(Locale.ROOT, "%.0f,%.0f %.0fx%.0f", r[0], r[1], r[2], r[3]);
    }

    // ------------------------------------------------------------------ windows

    private void windows() {
        open();
        menu(m -> m.openTab(Tab.PLAYER));
        double[] a = rect(null);
        drag(a[0] + a[2] * 0.6, a[1] + 12, a[0] + a[2] * 0.6 + 90, a[1] + 32);
        double[] b = rect(null);
        check(near(b[0] - a[0], 90) && near(b[1] - a[1], 20) && near(b[2], a[2]), "Dragging the title bar moves the window (" + at(a) + " to " + at(b) + ")");
        drag(b[0] + b[2] - 3, b[1] + b[3] - 3, b[0] + b[2] - 123, b[1] + b[3] - 63);
        double[] c = rect(null);
        check(near(c[0], b[0]) && near(b[2] - c[2], 120) && near(b[3] - c[3], 60), "Dragging a corner resizes the window (" + at(c) + ")");
        drag(c[0] + 1, c[1] + c[3] / 2, c[0] - 59, c[1] + c[3] / 2);
        double[] d = rect(null);
        check(near(d[2] - c[2], 60) && near(d[0] + d[2], c[0] + c[2]), "Dragging the left edge keeps the right one still (" + at(d) + ")");
        light(null, 2);
        ticks(10);
        double[] z = rect(null);
        check(ask(m -> m.probe().zoomed(null)) && z[2] > d[2] + 60, "Green zooms the window (" + at(z) + ")");
        light(null, 2);
        ticks(10);
        double[] back = rect(null);
        check(near(back[2], d[2]) && near(back[0], d[0]), "Green again puts it back (" + at(back) + ")");
        light(null, 1);
        ticks(10);
        check(ask(m -> m.probe().minimised(null)), "Yellow minimises the window to the dock");
        shot("menu_minimised");
        dock("Modules");
        ticks(8);
        check(near(rect(null)[0], d[0]), "Its tile in the dock brings it back");
        // Two apps beside the main window.
        dock("Music");
        dock("Wardrobe");
        ticks(8);
        check(ask(m -> m.probe().open(Tab.MUSIC) && m.probe().open(Tab.WARDROBE) && m.probe().open(null)), "Wardrobe and Music open beside the main window");
        check(ask(m -> m.probe().frontApp()) == Tab.WARDROBE, "The newest window is in front");
        double[] music = rect(Tab.MUSIC);
        drag(music[0] + music[2] * 0.45, music[1] + 10, 40 + music[2] * 0.45, 30);
        double[] ward = rect(Tab.WARDROBE);
        if (ask(m -> m.probe().frontApp()) != Tab.MUSIC) {
            // Covered by the other window: move that one away first.
            drag(ward[0] + ward[2] * 0.5, ward[1] + 10, 1270 - ward[2] * 0.5, 60);
            music = rect(Tab.MUSIC);
            click(music[0] + 60, music[1] + music[3] - 20);
        }
        check(ask(m -> m.probe().frontApp()) == Tab.MUSIC, "A click on a window brings it to the front");
        context.getInput().setCursorPos(640, 700);
        ticks(10);
        shot("menu_side_by_side");
        light(Tab.MUSIC, 0);
        ticks(8);
        check(ask(m -> !m.probe().open(Tab.MUSIC) && m.probe().open(Tab.WARDROBE)), "Red closes only its own window");
        light(Tab.WARDROBE, 0);
        ticks(8);
    }

    private void remembered() {
        double[] was = rect(null);
        dock("Friends");
        ticks(8);
        double[] fr = rect(Tab.FRIENDS);
        key(GLFW.GLFW_KEY_ESCAPE);
        ticks(12);
        check(context.computeOnClient(mc -> mc.currentScreen == null), "Escape closes the menu");
        open();
        double[] now = rect(null);
        double[] fr2 = rect(Tab.FRIENDS);
        check(near(was[0], now[0]) && near(was[2], now[2]) && near(fr[0], fr2[0]) && near(fr[3], fr2[3]),
                "The windows come back where they were (" + at(was) + " and " + at(now) + ")");
        context.setScreen(() -> null);
        for (String junk : new String[]{"rubbish", "main:NaN,1,1,1,o", "main:9e9,0,-5,2,oz;WARDROBE:;MUSIC:1,2,3,4,x;HUD:.5,.5,400,400,o"}) {
            context.runOnClient(mc -> Aqua.ui().menuWindows.set(junk));
            open();
            double[] r = rect(ask(m -> m.probe().frontApp()));
            check(r[0] > -r[2] && r[0] < 1280 && r[1] >= 0 && r[1] < 720, "A damaged window layout still opens the menu (" + junk + ")");
            context.setScreen(() -> null);
        }
        context.runOnClient(mc -> Aqua.ui().menuWindows.set(""));
    }

    private void dockOff() {
        context.runOnClient(mc -> Aqua.ui().menuDock.set(false));
        open();
        check(ask(m -> m.probe().dock("Music")) == null, "The dock can be switched off");
        light(null, 1);
        ticks(10);
        check(ask(m -> m.probe().dock("Modules")) != null, "A minimised window still has a tile to come back from");
        dock("Modules");
        ticks(10);
        light(null, 0);
        ticks(14);
        check(context.computeOnClient(mc -> mc.currentScreen == null), "Without the dock, closing the last window closes the menu");
        context.runOnClient(mc -> Aqua.ui().menuDock.set(true));
    }

    // ------------------------------------------------------------------ Spotlight and Control Centre

    private void type(String text) {
        for (char c : text.toCharArray()) {
            context.getInput().typeChar(c);
        }
        ticks(8);
    }

    private void spotlight() {
        open();
        context.getInput().holdKey(GLFW.GLFW_KEY_LEFT_CONTROL);
        context.getInput().pressKey(GLFW.GLFW_KEY_SPACE);
        context.getInput().releaseKey(GLFW.GLFW_KEY_LEFT_CONTROL);
        ticks(10);
        check(ask(MenuScreen::searching), "Ctrl+Space opens Spotlight");
        shot("menu_spotlight_empty");
        type("solid look");
        List<String> found = ask(MenuScreen::searchResults);
        check(!found.isEmpty() && found.get(0).equals("action:Use the solid look"), "Spotlight finds actions (" + found + ")");
        key(GLFW.GLFW_KEY_ENTER);
        check(!context.computeOnClient(mc -> Aqua.ui().glass()) && !ask(MenuScreen::searching), "Enter runs the action");
        context.runOnClient(mc -> Aqua.ui().style.set(UiSettings.Style.GLASS));
        context.getInput().pressKey(GLFW.GLFW_KEY_SLASH);
        ticks(8);
        check(ask(MenuScreen::searching), "/ opens Spotlight");
        type("halo");
        shot("menu_spotlight");
        key(GLFW.GLFW_KEY_ENTER);
        check(ask(m -> m.sheetModule() != null && m.sheetModule().id().equals("halo")), "Enter opens the module it found");
        type("edit the hud");
        key(GLFW.GLFW_KEY_ENTER);
        ticks(6);
        check(context.computeOnClient(mc -> mc.currentScreen instanceof HudEditorScreen), "Typing and Enter reach the HUD editor from anywhere");
        key(GLFW.GLFW_KEY_ESCAPE);
        ticks(8);
        check(context.computeOnClient(mc -> mc.currentScreen instanceof MenuScreen), "The HUD editor goes back to the menu");
    }

    private void controlCentre() {
        open();
        press("side.cc");
        check(ask(MenuScreen::controlCentreOpen), "The sidebar's button opens the Control Centre");
        shot("menu_control_centre");
        boolean hud = context.computeOnClient(mc -> Aqua.ui().hudGlass.on());
        press("cc.hud_glass");
        check(context.computeOnClient(mc -> Aqua.ui().hudGlass.on()) != hud, "Its round switches work");
        press("cc.hud_glass");
        boolean fb = context.computeOnClient(mc -> Aqua.modules().byId("halo").isEnabled());
        press("cc.star.halo");
        check(context.computeOnClient(mc -> Aqua.modules().byId("halo").isEnabled()) != fb, "Starred modules switch from it");
        double[] s = ask(m -> m.probe().control("cc.scale"));
        double was = context.computeOnClient(mc -> Aqua.hud().scale.get());
        drag(s[0], s[1], s[0] + 60, s[1]);
        double now = context.computeOnClient(mc -> Aqua.hud().scale.get());
        check(now > was, "Its sliders drag (HUD scale " + was + " to " + now + ")");
        context.runOnClient(mc -> Aqua.hud().scale.reset());
        key(GLFW.GLFW_KEY_ESCAPE);
        check(ask(m -> !m.controlCentreOpen()), "Escape closes the Control Centre first");
    }

    private void air() {
        open();
        check(ask(m -> m.probe().control("main.air")) != null, "The title bar has the button for the air");
        AtomicReference<Screen> sent = new AtomicReference<>();
        menu(m -> m.probe().airHook(sent::set));
        press("main.air");
        check(sent.get() instanceof MenuScreen, "The title bar's button hands the menu over to the air");
        menu(m -> m.probe().airHook(null));
    }

    // ------------------------------------------------------------------ pages

    private void themes() {
        open();
        String was = context.computeOnClient(mc -> Aqua.themes().presetName());
        menu(m -> m.openTab(Tab.THEMES));
        press("theme.Aqua");
        check(context.computeOnClient(mc -> Aqua.themes().presetName()).equals("Aqua"), "A click on a theme's picture uses it");
        context.runOnClient(mc -> Aqua.themes().select(was));
        size(1920, 1080);
        ticks(8);
        context.getInput().scroll(-6);
        ticks(20);
        shot("menu_themes_glass");
        press("glass.FROSTED");
        check(context.computeOnClient(mc -> Aqua.ui().glassBlur.d() == 5 && Aqua.ui().glassClarity.d() == 0), "The Frosted preset sets the glass");
        press("glass.REGULAR");
        check(context.computeOnClient(mc -> Aqua.ui().glassBlur.isDefault() && Aqua.ui().glassClarity.isDefault() && Aqua.ui().glassTint.isDefault()
                && Aqua.ui().glassRefraction.isDefault()), "Regular is the glass Aqua comes with");
        size(1280, 720);
    }

    private void keyboard() {
        open();
        menu(m -> m.openTab(Tab.KEYS));
        String zoom = context.computeOnClient(mc -> Aqua.keybinds().zoom.getBoundKeyTranslationKey());
        type("");
        double[] key = ask(m -> m.probe().control("keys.board." + GLFW.GLFW_KEY_W));
        check(key != null, "The keyboard is drawn");
        click(key[0], key[1]);
        shot("menu_keyboard_w");
        key(GLFW.GLFW_KEY_ESCAPE);
        check(ask(m -> m.currentTab()) == Tab.KEYS, "Escape clears the picked key and stays on the page");
        // A module's key through its row, and what sharing it looks like.
        context.runOnClient(mc -> Aqua.modules().byId("zoom").bind().set(net.minecraft.client.util.InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_W));
        ticks(16);
        shot("menu_keyboard_shared");
        check(context.computeOnClient(mc -> !Aqua.keybinds().conflicts(Aqua.modules().byId("zoom").bind(), Aqua.modules().byId("zoom")).isEmpty()),
                "A key used twice counts as shared");
        context.runOnClient(mc -> Aqua.modules().byId("zoom").bind().clear());
        check(zoom.equals(context.computeOnClient(mc -> Aqua.keybinds().zoom.getBoundKeyTranslationKey())), "Looking at keys changes none");
    }

    private void configs() {
        open();
        menu(m -> m.openTab(Tab.CONFIGS));
        ticks(10);
        String active = context.computeOnClient(mc -> Aqua.config().activeProfile());
        press("cfg.new");
        type("Night fights");
        key(GLFW.GLFW_KEY_ENTER);
        check(context.computeOnClient(mc -> Aqua.config().profiles()).contains("Night fights"), "New makes a config with the typed name");
        press("cfg.dup");
        List<String> all = context.computeOnClient(mc -> Aqua.config().profiles());
        check(all.contains("Night fights copy"), "Duplicate copies it (" + all + ")");
        press("cfg.ren");
        context.getInput().holdKey(GLFW.GLFW_KEY_LEFT_CONTROL);
        context.getInput().pressKey(GLFW.GLFW_KEY_A);
        context.getInput().releaseKey(GLFW.GLFW_KEY_LEFT_CONTROL);
        type("Calm");
        key(GLFW.GLFW_KEY_ENTER);
        all = context.computeOnClient(mc -> Aqua.config().profiles());
        check(all.contains("Calm") && !all.contains("Night fights copy"), "Rename renames it (" + all + ")");
        press("cfg.code.copy");
        String code = context.computeOnClient(mc -> mc.keyboard.getClipboard());
        check(code.startsWith("AQUA1:"), "Copy puts its code on the clipboard");
        ticks(40);
        shot("menu_configs_library");
        context.getInput().holdKey(GLFW.GLFW_KEY_LEFT_CONTROL);
        context.getInput().pressKey(GLFW.GLFW_KEY_V);
        context.getInput().releaseKey(GLFW.GLFW_KEY_LEFT_CONTROL);
        ticks(10);
        check(context.computeOnClient(mc -> Aqua.config().profiles()).size() == all.size() + 1, "Ctrl+V imports the code");
        // The imported config is the one shown now.
        List<String> before = all;
        String added = context.computeOnClient(mc -> Aqua.config().profiles()).stream().filter(n -> !before.contains(n)).findFirst().orElseThrow();
        press("cfg.del");
        check(context.computeOnClient(mc -> Aqua.config().profiles()).contains(added), "Delete asks first");
        press("cfg.del");
        List<String> after = context.computeOnClient(mc -> Aqua.config().profiles());
        check(!after.contains(added) && after.contains("Calm"), "A second click deletes it, and only it (" + after + ")");
        reveal("cfg.card.Night fights");
        press("cfg.card.Night fights");
        ticks(30);
        double[] use = ask(m -> m.probe().control("cfg.load")), frame = rect(null);
        check(use != null && use[1] > frame[1] && use[1] < frame[1] + frame[3], "Clicking a config scrolls up to show it");
        press("cfg.load");
        check(context.computeOnClient(mc -> Aqua.config().activeProfile()).equals("Night fights"), "Use this switches to it");
        context.runOnClient(mc -> {
            Aqua.config().switchTo(active);
            for (String p : Aqua.config().profiles()) {
                if (!p.equals(active)) {
                    Aqua.config().delete(p);
                }
            }
        });
        ticks(4);
    }

    private void friends() {
        open();
        context.runOnClient(mc -> List.copyOf(Friends.all()).forEach(Friends::remove));
        menu(m -> m.openTab(Tab.FRIENDS));
        shot("menu_friends_network");
        double[] seg = ask(m -> m.probe().control("friends.seg#1"));
        click(seg[0], seg[1]);
        press("friends.add");
        type("Notch");
        key(GLFW.GLFW_KEY_ENTER);
        check(context.computeOnClient(mc -> Friends.isFriend("Notch")), "A typed name becomes a green name");
        shot("menu_friends_names");
        press("friends.rm.Notch");
        check(!context.computeOnClient(mc -> Friends.isFriend("Notch")), "Remove takes it off again");
    }

    private void profile() {
        open();
        long played = context.computeOnClient(mc -> Stats.playMs());
        ticks(60);
        check(context.computeOnClient(mc -> Stats.playMs()) > played && context.computeOnClient(mc -> Stats.sessions()) >= 1,
                "Playtime and sessions are really counted");
        menu(m -> m.openTab(Tab.PROFILE));
        press("profile.look");
        check(ask(MenuScreen::currentTab) == Tab.WARDROBE, "Edit your look opens the Wardrobe");
        press("wear.rack.1");
        ticks(6);
        press("wear.wings.1");
        Module wings = context.computeOnClient(mc -> Aqua.modules().byId("wings"));
        check(context.computeOnClient(mc -> wings.isEnabled()), "A click in the Wardrobe puts wings on");
    }

    // ------------------------------------------------------------------ pictures

    private void looks() {
        tour("day", 1280, 720, Tab.values());
        command("time set 18000");
        ticks(10);
        tour("night", 1920, 1080, Tab.RENDER, Tab.PROFILE, Tab.CONFIGS, Tab.SETTINGS);
        command("time set 1000");
        ticks(10);
        tour("small", 854, 480, Tab.UTILITY, Tab.THEMES);
        tour("tall", 576, 1024, Tab.values());
    }

    private void tour(String tag, int w, int h, Tab... tabs) {
        context.setScreen(() -> null);
        context.runOnClient(mc -> Aqua.ui().menuWindows.set(""));
        size(w, h);
        open();
        for (Tab t : tabs) {
            menu(m -> m.openTab(t));
            ticks(6);
            check(ask(MenuScreen::currentTab) == t, t.label + " opens at " + w + "x" + h);
            shot("menu_" + tag + "_" + t.name().toLowerCase(Locale.ROOT));
        }
        menu(m -> m.openTab(Tab.COSMETICS));
        menu(m -> m.openSettings(Aqua.modules().byId("wings")));
        ticks(10);
        shot("menu_" + tag + "_z_wings");
        menu(m -> m.search("sky"));
        shot("menu_" + tag + "_z_spotlight");
        key(GLFW.GLFW_KEY_ESCAPE);
        menu(MenuScreen::toggleControlCentre);
        shot("menu_" + tag + "_z_centre");
        menu(MenuScreen::toggleControlCentre);
    }
}
