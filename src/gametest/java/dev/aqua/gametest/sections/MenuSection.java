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
        });
        size(1280, 720);
        AssertionError first = null;
        for (Runnable part : new Runnable[]{this::orbit, this::pages, this::client, this::spotlight, this::controlCentre, this::air, this::themes,
                this::keyboard, this::configs, this::discover, this::friends, this::profile, this::looks}) {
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
        double[] seen = ask(m -> m.control(id));
        if (ask(m -> !m.onOrbit() && !m.searching() && m.sheetModule() == null) && (seen == null || seen[1] > 640) && !id.startsWith("cfg.menu")) {
            reveal(id);
        }
        double[] at = ask(m -> m.control(id));
        check(at != null, "The menu shows '" + id + "'");
        click(at[0], at[1]);
    }

    /** Turns the wheel over the page until a control is well inside the window. */
    private void reveal(String id) {
        for (int i = 0; i < 60; i++) {
            double[] at = ask(m -> m.control(id));
            if (at != null && at[1] > 250 && at[1] < 600) {
                return;
            }
            context.getInput().setCursorPos(640, 400);
            context.getInput().scroll(at != null && at[1] < 250 ? 1 : -1);
            ticks(4);
        }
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

    // ------------------------------------------------------------------ orbit, pages, Aqua's own options

    private void orbit() {
        open();
        check(ask(MenuScreen::onOrbit), "The menu opens on the orbit");
        ticks(20);
        shot("menu_orbit");
        Tab first = ask(MenuScreen::orbitSelected);
        context.getInput().setCursorPos(640, 300);
        context.getInput().scroll(-1);
        ticks(16);
        Tab second = ask(MenuScreen::orbitSelected);
        check(first != second, "The wheel turns the ring (" + first + " to " + second + ")");
        context.getInput().scroll(1);
        ticks(16);
        check(ask(MenuScreen::orbitSelected) == first, "And back");
        drag(640, 320, 860, 320);
        ticks(10);
        Tab dragged = ask(MenuScreen::orbitSelected);
        check(dragged != first, "Dragging turns the ring (" + dragged + ")");
        check(ask(MenuScreen::onOrbit), "Dragging opens nothing");
        Tab next = first;
        press("planet." + next.name());
        ticks(14);
        check(ask(MenuScreen::orbitSelected) == next && ask(MenuScreen::onOrbit), "A click on a planet brings it to the front");
        press("planet." + next.name());
        ticks(14);
        check(!ask(MenuScreen::onOrbit) && ask(MenuScreen::currentTab) == next, "A second click opens it");
        key(GLFW.GLFW_KEY_ESCAPE);
        check(ask(MenuScreen::onOrbit), "Escape goes back to the orbit");
        key(GLFW.GLFW_KEY_RIGHT);
        Tab third = ask(MenuScreen::orbitSelected);
        check(third != next, "The arrow keys turn the ring");
        key(GLFW.GLFW_KEY_ENTER);
        check(!ask(MenuScreen::onOrbit) && ask(MenuScreen::currentTab) == third, "Enter opens the planet in front");
        press("logo");
        check(ask(MenuScreen::onOrbit), "The drop leads back to the orbit");
        type("hal");
        check(ask(MenuScreen::searching), "Typing on the orbit searches");
        key(GLFW.GLFW_KEY_ESCAPE);
        key(GLFW.GLFW_KEY_ESCAPE);
        ticks(10);
        check(context.computeOnClient(mc -> mc.currentScreen == null), "Escape on the orbit closes the menu");
    }

    private void pages() {
        open();
        menu(m -> m.openTab(Tab.PLAYER));
        press("tab.COSMETICS");
        check(ask(MenuScreen::currentTab) == Tab.COSMETICS, "The bar opens another place");
        press("beside#1");
        check(ask(MenuScreen::currentTab) == Tab.WARDROBE, "The Closet lies beside Cosmetics");
        press("beside#0");
        check(ask(MenuScreen::currentTab) == Tab.COSMETICS, "And back");
        menu(m -> m.openSettings(Aqua.modules().byId("halo")));
        ticks(8);
        shot("menu_panel_halo");
        boolean was = context.computeOnClient(mc -> Aqua.modules().byId("halo").isEnabled());
        context.getInput().setCursorPos(20, 400);
        ticks(2);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(12);
        check(ask(m -> m.sheetModule() == null) && context.computeOnClient(mc -> Aqua.modules().byId("halo").isEnabled()) == was,
                "A click beside a panel closes it and touches nothing else");
        menu(m -> m.openSettings(Aqua.modules().byId("halo")));
        press("sheet.halo.close");
        check(ask(m -> m.sheetModule() == null), "The cross closes it too");
        for (Tab t : Tab.values()) {
            menu(m -> m.openTab(t));
            check(ask(MenuScreen::currentTab) == t && !ask(MenuScreen::onOrbit), t.label + " has a page");
        }
    }

    private void client() {
        open();
        menu(m -> m.openTab(Tab.SETTINGS));
        shot("menu_client");
        press("client.card.INTERFACE");
        ticks(8);
        String was = context.computeOnClient(mc -> Aqua.themes().presetName());
        press("accent.Rose");
        check(context.computeOnClient(mc -> Aqua.themes().presetName()).equals("Rose"), "A swatch changes the accent colour");
        shot("menu_interface_rose");
        press("accent.Custom");
        check(context.computeOnClient(mc -> Aqua.themes().presetName()).equals("Custom"), "The ring of colours is for one of your own");
        shot("menu_interface_custom");
        key(GLFW.GLFW_KEY_ESCAPE);
        press("accent.Ocean");
        shot("menu_interface_ocean");
        context.runOnClient(mc -> Aqua.themes().select(was));
        key(GLFW.GLFW_KEY_ESCAPE);
        for (String c : new String[]{"GLASS", "MOTION", "SOUNDS", "SCREENS", "HUD"}) {
            press("client.card." + c);
            ticks(6);
            shot("menu_client_" + c.toLowerCase(Locale.ROOT));
            key(GLFW.GLFW_KEY_ESCAPE);
        }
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
        menu(m -> m.openTab(Tab.SETTINGS));
        reveal("client.card.centre");
        press("client.card.centre");
        check(ask(MenuScreen::controlCentreOpen), "Its card on Client opens the Control Centre");
        shot("menu_control_centre");
        boolean hud = context.computeOnClient(mc -> Aqua.ui().hudGlass.on());
        press("cc.hud_glass");
        check(context.computeOnClient(mc -> Aqua.ui().hudGlass.on()) != hud, "Its round switches work");
        press("cc.hud_glass");
        boolean fb = context.computeOnClient(mc -> Aqua.modules().byId("halo").isEnabled());
        press("cc.star.halo");
        check(context.computeOnClient(mc -> Aqua.modules().byId("halo").isEnabled()) != fb, "Starred modules switch from it");
        double[] s = ask(m -> m.control("cc.scale"));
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
        AtomicReference<Screen> sent = new AtomicReference<>();
        context.runOnClient(mc -> MenuScreen.setAirHook(sent::set));
        menu(m -> m.openTab(Tab.SETTINGS));
        reveal("client.card.air");
        press("client.card.air");
        check(sent.get() instanceof MenuScreen, "Menu in the air hands the menu over to the air");
        context.runOnClient(mc -> MenuScreen.setAirHook(null));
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
        double[] key = ask(m -> m.control("keys.board." + GLFW.GLFW_KEY_W));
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
        ticks(40);
        press("cfg.card.Night fights");
        ticks(10);
        shot("menu_config_inside");
        press("cfg.dup");
        List<String> all = context.computeOnClient(mc -> Aqua.config().profiles());
        check(all.contains("Night fights copy"), "Duplicate copies it (" + all + ")");
        key(GLFW.GLFW_KEY_ESCAPE);
        ticks(30);
        press("cfg.card.Night fights copy");
        ticks(10);
        press("cfg.rename");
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
        key(GLFW.GLFW_KEY_ESCAPE);
        ticks(40);
        double[] card = ask(m -> m.control("cfg.card.Calm"));
        context.getInput().setCursorPos(card[0], card[1]);
        ticks(12);
        shot("menu_configs_library");
        context.getInput().holdKey(GLFW.GLFW_KEY_LEFT_CONTROL);
        context.getInput().pressKey(GLFW.GLFW_KEY_V);
        context.getInput().releaseKey(GLFW.GLFW_KEY_LEFT_CONTROL);
        ticks(50);
        check(context.computeOnClient(mc -> Aqua.config().profiles()).size() == all.size() + 1, "Ctrl+V imports the code");
        List<String> before = all;
        String added = context.computeOnClient(mc -> Aqua.config().profiles()).stream().filter(n -> !before.contains(n)).findFirst().orElseThrow();
        reveal("cfg.card." + added);
        double[] at = ask(m -> m.control("cfg.card." + added));
        context.getInput().setCursorPos(at[0], at[1]);
        ticks(3);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        ticks(10);
        shot("menu_config_menu");
        press("cfg.menu.del");
        check(context.computeOnClient(mc -> Aqua.config().profiles()).contains(added), "Delete asks first");
        press("cfg.menu.del");
        List<String> after = context.computeOnClient(mc -> Aqua.config().profiles());
        check(!after.contains(added) && after.contains("Calm"), "A second click deletes it, and only it (" + after + ")");
        reveal("cfg.card.Night fights");
        press("cfg.card.Night fights");
        ticks(10);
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

    private void discover() {
        open();
        menu(m -> m.openTab(Tab.CONFIGS));
        press("cfg.tab.1");
        ticks(10);
        shot("menu_discover");
        Module waypoints = context.computeOnClient(mc -> Aqua.modules().byId("waypoints"));
        boolean had = context.computeOnClient(mc -> waypoints.isEnabled());
        String before = context.computeOnClient(mc -> Aqua.config().activeProfile());
        press("disc.own.4.try");
        ticks(4);
        check(context.computeOnClient(mc -> Aqua.config().activeProfile()).equals("Digital") && context.computeOnClient(mc -> Aqua.modules().byId("cyberspace").isEnabled()),
                "Trying a look from Discover puts it on as a new config");
        check(context.computeOnClient(mc -> waypoints.isEnabled()) == had, "... and leaves everything that is not a look alone");
        // What a stranger could slip into a shared config never arrives.
        String bad = """
                {"format":"aqua-profile","modules":{"chat_macro":{"enabled":true,"settings":{"text_1":"/pay x 1"}},"tp_macro":{"enabled":true,"settings":{"targets":["x"]}},
                "wings":{"enabled":true,"bind":{"key":65},"settings":{"size":999,"style":"DRAGON"}},"sky_lyrics":{"enabled":true,"settings":{"text":"rude"}},"fullbright":{"enabled":true}}}""";
        String got = context.computeOnClient(mc -> dev.aqua.client.config.Look.of(com.google.gson.JsonParser.parseString(bad).getAsJsonObject()).toString());
        check(!got.contains("macro") && !got.contains("rude") && !got.contains("bind") && !got.contains("fullbright") && got.contains("DRAGON"), "Shared configs are cut down to looks: " + got);
        context.runOnClient(mc -> {
            Aqua.config().switchTo(before);
            Aqua.config().delete("Digital");
        });
        ticks(4);
    }

    private void friends() {
        open();
        context.runOnClient(mc -> List.copyOf(Friends.all()).forEach(Friends::remove));
        menu(m -> m.openTab(Tab.FRIENDS));
        shot("menu_friends_network");
        double[] seg = ask(m -> m.control("friends.seg#1"));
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
        check(ask(MenuScreen::currentTab) == Tab.WARDROBE, "Edit your look opens the Closet");
        press("wear.rack.1");
        ticks(6);
        press("wear.wings.1");
        Module wings = context.computeOnClient(mc -> Aqua.modules().byId("wings"));
        check(context.computeOnClient(mc -> wings.isEnabled()), "A click in the Closet puts wings on");
        int before = context.computeOnClient(mc -> dev.aqua.client.cosmetic.SavedLooks.all().size());
        press("wear.save");
        ticks(4);
        check(context.computeOnClient(mc -> dev.aqua.client.cosmetic.SavedLooks.all().size()) == before + 1, "The Closet saves a look");
        shot("closet_saved");
        press("wear.bare");
        ticks(3);
        check(!context.computeOnClient(mc -> wings.isEnabled()), "Take off takes the wings off");
        press("wear.look." + before);
        ticks(3);
        check(context.computeOnClient(mc -> wings.isEnabled()), "The saved look puts them on again");
        press("wear.photo");
        boolean photo = false;
        for (int i = 0; i < 40 && !photo; i++) {
            ticks(2);
            photo = context.computeOnClient(mc -> {
                String[] f = new java.io.File(mc.runDirectory, "screenshots").list((d, n) -> n.startsWith("look_") && n.endsWith(".png"));
                return f != null && f.length > 0;
            });
        }
        check(photo, "The Closet saves a photo of you");
        int corner = context.computeOnClient(mc -> {
            java.io.File[] f = new java.io.File(mc.runDirectory, "screenshots").listFiles((d, n) -> n.startsWith("look_") && n.endsWith(".png"));
            try {
                var img = javax.imageio.ImageIO.read(f[0]);
                return img.getRGB(img.getWidth() / 2, 14);
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
        check((corner >> 8 & 255) < (corner & 255) && (corner & 255) < 170, "... on the violet plate, not of the world behind it: " + Integer.toHexString(corner));
        russian();
    }

    private void russian() {
        tongue("RUSSIAN");
        for (Tab t : new Tab[]{Tab.RENDER, Tab.PLAYER, Tab.SETTINGS}) {
            menu(m -> m.openTab(t));
            ticks(8);
            shot("ru_" + t.name().toLowerCase(Locale.ROOT));
        }
        menu(m -> m.search("крылья"));
        ticks(6);
        check(ask(MenuScreen::searchResults).contains("wings"), "Search understands Russian names");
        shot("ru_search");
        key(GLFW.GLFW_KEY_ESCAPE);
        tongue("AUTO");
        ticks(2);
        check("Wings".equals(context.computeOnClient(mc -> dev.aqua.client.render.font.Tr.t("Wings"))), "The menu is English again");
    }

    private void tongue(String language) {
        context.runOnClient(mc -> Aqua.ui().language.set(dev.aqua.client.render.font.Tr.Language.valueOf(language)));
        ticks(6);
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
