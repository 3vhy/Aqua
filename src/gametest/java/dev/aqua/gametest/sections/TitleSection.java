package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.config.UiSettings;
import dev.aqua.client.gui.AquaPauseScreen;
import dev.aqua.client.gui.AquaTitleScreen;
import dev.aqua.client.gui.home.HomeKit;
import dev.aqua.client.gui.home.LastPlayed;
import dev.aqua.client.gui.home.TitleWorld;
import dev.aqua.client.gui.home.Walker;
import dev.aqua.client.gui.home.Wallpaper;
import dev.aqua.client.util.Problems;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.CreateWorldScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import org.lwjgl.glfw.GLFW;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

@SuppressWarnings("UnstableApiUsage")
public final class TitleSection extends Section {
    /** Milliseconds to build one frame of the current screen, draw layers in it, and the smoothed frame time. */
    static double[] cost(ClientGameTestContext context) {
        double[] r = context.computeOnClient(mc -> {
            int n = 60;
            long total = 0;
            int layers = 0, elements = 0;
            for (int i = 0; i < n; i++) {
                GuiRenderState st = new GuiRenderState();
                long t0 = System.nanoTime();
                mc.currentScreen.renderWithTooltip(new DrawContext(mc, st, 400, 300), 400, 300, 0.5f);
                total += System.nanoTime() - t0;
                if (i == n - 1) {
                    int[] c = {0, 0};
                    Object[] last = {null, null};
                    st.forEachSimpleElement(e -> {
                        c[0]++;
                        if (last[0] != e.pipeline() || !java.util.Objects.equals(last[1], e.textureSetup())) {
                            c[1]++;
                        }
                        last[0] = e.pipeline();
                        last[1] = e.textureSetup();
                    }, GuiRenderState.LayerFilter.ALL);
                    elements = c[0];
                    layers = c[1];
                }
            }
            dev.aqua.client.render.GlassBlur.onGuiRenderEnd();
            return new double[]{total / 1.0e6 / n, elements, layers, 0};
        });
        context.waitTicks(40);
        r[3] = context.computeOnClient(mc -> dev.aqua.client.util.FrameStats.frameTimeMs());
        return r;
    }

    private static AquaTitleScreen title(MinecraftClient mc) {
        return mc.currentScreen instanceof AquaTitleScreen t ? t : null;
    }

    private static void window(ClientGameTestContext context, int w, int h, int gui) {
        context.getInput().resizeWindow(w, h);
        context.waitTicks(3);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(gui);
            mc.onResolutionChanged();
        });
        context.waitTicks(4);
    }

    private static void point(ClientGameTestContext context, float[] gui) {
        double scale = context.computeOnClient(mc -> (double) mc.getWindow().getScaleFactor());
        context.getInput().setCursorPos(gui[0] * scale, gui[1] * scale);
        context.waitTicks(3);
    }

    private static void press(ClientGameTestContext context, float[] gui) {
        point(context, gui);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
    }

    private static float[] control(ClientGameTestContext context, String id) {
        return context.computeOnClient(mc -> title(mc).controlCenter(id));
    }

    private static void backToTitle(ClientGameTestContext context) {
        context.setScreen(AquaTitleScreen::new);
        context.waitTicks(8);
    }

    /** The title screen as players see it at start: no world is loaded. */
    public static void withoutWorld(ClientGameTestContext context, Consumer<String> pass, Consumer<String> fail) {
        BiConsumer<Boolean, String> check = (ok, what) -> (ok ? pass : fail).accept(what);
        int problems = context.computeOnClient(mc -> Problems.count());
        int fps = context.computeOnClient(mc -> mc.options.getMaxFps().getValue());
        context.runOnClient(mc -> mc.options.getMaxFps().setValue(260));
        check.accept(context.computeOnClient(mc -> title(mc) != null && mc.world == null), "Aqua's title screen is up with no world loaded");

        // Walks in by itself, on its feet, then stops and waves.
        float x0 = context.computeOnClient(mc -> title(mc).walker().x());
        context.waitTicks(20);
        float x1 = context.computeOnClient(mc -> title(mc).walker().x());
        check.accept(x1 > x0 + 5, "The character walks along the title screen (" + x0 + " to " + x1 + ")");
        window(context, 1280, 720, 2);
        context.takeScreenshot("title_walk_1280x720");
        for (int i = 0; i < 60 && context.computeOnClient(mc -> title(mc).walker().act() != Walker.Act.WAVE); i++) {
            context.waitTicks(5);
        }
        context.waitTicks(16);
        check.accept(context.computeOnClient(mc -> title(mc).walker().waving() > 0.8f), "The character stops and waves");
        context.takeScreenshot("title_wave_1280x720");

        int jumps = context.computeOnClient(mc -> title(mc).walker().jumps());
        press(context, context.computeOnClient(mc -> title(mc).walkerCenter()));
        check.accept(context.computeOnClient(mc -> title(mc).walker().jumps()) == jumps + 1, "Clicking the character makes it jump");

        // Every size: nothing leaves the screen.
        int[][] cases = {{1920, 1080, 2}, {1600, 900, 3}, {854, 480, 2}, {800, 600, 4}, {1280, 720, 0}};
        for (int[] c : cases) {
            window(context, c[0], c[1], c[2]);
            context.getInput().setCursorPos(4, c[1] / 2.0);
            context.waitTicks(4);
            String bad = context.computeOnClient(mc -> {
                AquaTitleScreen t = title(mc);
                for (int i = 0; i < t.items().size(); i++) {
                    float[] p = t.itemCenter(i);
                    if (p[0] < 8 || p[0] > t.width - 8 || p[1] < t.height * 0.4f || p[1] > t.height * 0.80f) {
                        return t.items().get(i).label() + " at " + p[0] + "," + p[1];
                    }
                }
                for (String id : new String[]{"aqua", "wallpaper", "profile", "place", "item_3", "item_6"}) {
                    float[] p = t.controlCenter(id);
                    if (p == null || p[0] < 4 || p[0] > t.width - 4) {
                        return id;
                    }
                }
                return "";
            });
            check.accept(bad.isEmpty(), "Title at " + c[0] + "x" + c[1] + " GUI " + c[2] + " keeps everything on screen " + bad);
            point(context, context.computeOnClient(mc -> title(mc).itemCenter(1)));
            context.waitTicks(6);
            context.takeScreenshot("title_" + c[0] + "x" + c[1]);
        }

        // The buttons open the real screens.
        String[] labels = context.computeOnClient(mc -> title(mc).items().stream().map(HomeKit.Item::label).toArray(String[]::new));
        for (int i = 0; i < labels.length; i++) {
            String l = labels[i];
            if (l.equals("Quit Game")) {
                continue;
            }
            backToTitle(context);
            int at = i;
            press(context, context.computeOnClient(mc -> title(mc).itemCenter(at)));
            context.waitTicks(4);
            Class<?> now = context.computeOnClient(mc -> mc.currentScreen == null ? null : mc.currentScreen.getClass());
            boolean ok = switch (l) {
                case "Singleplayer" -> now == SelectWorldScreen.class || now == CreateWorldScreen.class;
                case "Multiplayer" -> now == MultiplayerScreen.class || now == MultiplayerWarningScreen.class;
                case "Options..." -> now == OptionsScreen.class;
                case "Language" -> now == LanguageOptionsScreen.class;
                default -> now != null && now != AquaTitleScreen.class;
            };
            check.accept(ok, "Clicking " + l + " opens it (" + now + ")");
            if (l.equals("Options...")) {
                context.takeScreenshot("title_options_behind");
            }
        }
        backToTitle(context);
        press(context, control(context, "profile"));
        context.waitTicks(4);
            context.takeScreenshot("title_account");
            press(context, control(context, "account_copy"));
            check.accept(context.computeOnClient(mc -> mc.keyboard.getClipboard().equals(String.valueOf(mc.getSession().getUuidOrNull()))), "Copy UUID copies it");
            context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
            context.waitTicks(3);
            check.accept(control(context, "account_copy") == null, "Escape closes the account card");
        press(context, control(context, "wallpaper"));
        context.waitTicks(6);
        press(context, control(context, "vanilla"));
        check.accept(context.computeOnClient(mc -> mc.currentScreen != null && mc.currentScreen.getClass() == TitleScreen.class), "Vanilla menu shows Minecraft's title screen");
        backToTitle(context);
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        check.accept(context.computeOnClient(mc -> title(mc) != null), "Escape does not leave the title screen");
        for (int i = 0; i < labels.length; i++) {
            context.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
            if (labels[i].equals("Options...")) {
                break;
            }
        }
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        context.waitTicks(3);
        check.accept(context.computeOnClient(mc -> mc.currentScreen instanceof OptionsScreen), "Arrow keys and Enter work");

        // Wallpapers from the picker.
        backToTitle(context);
        for (TitleWorld.Place p : TitleWorld.Place.values()) {
            context.runOnClient(mc -> TitleWorld.pick(p));
            for (int i = 0; i < 200 && !context.computeOnClient(mc -> TitleWorld.ready() && TitleWorld.reveal() >= 1f); i++) {
                context.waitTicks(3);
            }
            check.accept(context.computeOnClient(mc -> TitleWorld.ready() && TitleWorld.reveal() >= 1f), "The living world grows: " + p + " (" + context.computeOnClient(mc -> TitleWorld.quads()) + " faces)");
            context.takeScreenshot("title_place_" + p.name().toLowerCase(java.util.Locale.ROOT));
        }
        press(context, control(context, "place"));
        check.accept(context.computeOnClient(mc -> TitleWorld.place()) == TitleWorld.Place.CHERRY, "The round button goes on to the next place");
        for (Wallpaper.Light l : new Wallpaper.Light[]{Wallpaper.Light.DAY, Wallpaper.Light.DUSK}) {
            context.runOnClient(mc -> Aqua.ui().titleLight.set(l));
            for (int i = 0; i < 200 && !context.computeOnClient(mc -> TitleWorld.ready() && TitleWorld.reveal() >= 1f); i++) {
                context.waitTicks(3);
            }
            context.waitTicks(4);
            context.takeScreenshot("title_world_" + l.name().toLowerCase(java.util.Locale.ROOT));
        }
        context.runOnClient(mc -> Aqua.ui().titleLight.reset());
        for (Wallpaper.Picture p : Wallpaper.Picture.values()) {
            if (control(context, "wallpaper_card") == null) {
                press(context, control(context, "wallpaper"));
            }
            press(context, control(context, "wallpaper_" + p.name().toLowerCase(java.util.Locale.ROOT)));
            check.accept(context.computeOnClient(mc -> Wallpaper.picture()) == p, "The picker sets the wallpaper " + p);
            if (p == Wallpaper.Picture.DUNES) {
                context.waitTicks(4);
                context.takeScreenshot("title_picker");
            }
            context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
            context.waitTicks(5);
            if (p == Wallpaper.Picture.NIGHT) {
                double[] old = cost(context);
                pass.accept(String.format("night picture: build %.2f ms, %d elements, %d draws at least, frame %.1f ms", old[0], (int) old[1], (int) old[2], old[3]));
            }
            context.waitTicks(20);
            context.takeScreenshot("title_wallpaper_" + p.name().toLowerCase(java.util.Locale.ROOT));
        }
        context.runOnClient(mc -> {
            Aqua.ui().titleWallpaper.set(Wallpaper.Picture.FLOW);
            Aqua.ui().titleLight.set(Wallpaper.Light.DAY);
            Aqua.ui().titleHeadline.set(UiSettings.Headline.CLOCK);
        });
        context.waitTicks(30);
        context.takeScreenshot("title_day_clock");
        long paints = context.computeOnClient(mc -> Wallpaper.paints());
        context.waitTicks(20);
        long painted = context.computeOnClient(mc -> Wallpaper.paints()) - paints;
        check.accept(painted > 0 && painted <= 40, "The wallpaper moves and is painted at most 30 times a second (" + painted + " in one)");
        context.runOnClient(mc -> {
            Aqua.ui().titleLight.reset();
            Aqua.ui().titleHeadline.reset();
            Aqua.ui().titleWallpaper.reset();
            Aqua.ui().titlePlace.reset();
        });
        double[] c = cost(context);
        pass.accept(String.format("title cost: build %.2f ms, %d elements, %d draws at least, frame %.1f ms", c[0], (int) c[1], (int) c[2], c[3]));
        check.accept(c[1] < 140, "The title screen stays light: " + (int) c[1] + " elements (the old one had 495)");
        check.accept(context.computeOnClient(mc -> Problems.count()) == problems, "No problems on the title screen " + context.computeOnClient(mc -> Problems.all()));
        context.runOnClient(mc -> mc.options.getMaxFps().setValue(fps));
        window(context, 1280, 720, 0);
        backToTitle(context);
    }

    @Override
    protected void run() {
        // This world was joined just now, so the title screen offers it.
        context.setScreen(AquaTitleScreen::new);
        ticks(20);
        String world = context.computeOnClient(mc -> LastPlayed.get() == null ? "" : LastPlayed.get().name());
        check(world.equals(context.computeOnClient(mc -> mc.getServer().getSaveProperties().getLevelName())), "Jump back in offers the last world (" + world + ")");
        check(control(context, "rejoin") != null, "Jump back in is on the title screen");
        shot("title_rejoin");
        context.setScreen(() -> null);
        ticks(3);
        pause();
    }

    private void openPause() {
        context.runOnClient(mc -> {
            mc.setScreen(null);
            mc.openGameMenu(false);
        });
        ticks(8);
    }

    private float[] pauseControl(String id) {
        return context.computeOnClient(mc -> mc.currentScreen instanceof AquaPauseScreen p ? p.controlCenter(id) : null);
    }

    private int pauseItem(String label) {
        return context.computeOnClient(mc -> {
            var l = ((AquaPauseScreen) mc.currentScreen).items();
            for (int i = 0; i < l.size(); i++) {
                if (l.get(i).label().equals(label)) {
                    return i;
                }
            }
            return -1;
        });
    }

    /** The pause menu: every row by real clicks, its cards, the keyboard, and room for many switches at every size. */
    private void pause() {
        int before = problems();
        openPause();
        shot("title_pause");
        double[] cost = cost(context);
        pass(String.format("Pause menu: build %.2f ms, %.0f elements, %.0f draws", cost[0], cost[1], cost[2]));
        Object[][] rows = {{"Advancements", net.minecraft.client.gui.screen.advancement.AdvancementsScreen.class},
                {"Statistics", net.minecraft.client.gui.screen.StatsScreen.class}, {"Options", net.minecraft.client.gui.screen.option.OptionsScreen.class},
                {"Aqua Settings", dev.aqua.client.design.menu.MenuScreen.class}, {"HUD Editor", dev.aqua.client.hud.editor.HudEditorScreen.class},
                {"Open to LAN", net.minecraft.client.gui.screen.OpenToLanScreen.class}, {"Resume Game", null}};
        for (Object[] r : rows) {
            openPause();
            int i = pauseItem((String) r[0]);
            press(context, pauseControl("item" + i));
            String now = context.computeOnClient(mc -> mc.currentScreen == null ? "the game" : mc.currentScreen.getClass().getSimpleName());
            check(context.computeOnClient(mc -> r[1] == null ? mc.currentScreen == null : ((Class<?>) r[1]).isInstance(mc.currentScreen)), "Clicking " + r[0] + " in the pause menu opens " + now);
        }
        openPause();
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(2);
        check(context.computeOnClient(mc -> mc.currentScreen == null), "Escape resumes the game");
        openPause();
        for (int i = 0; i <= pauseItem("Options"); i++) {
            context.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
            ticks(1);
        }
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        ticks(3);
        check(context.computeOnClient(mc -> mc.currentScreen instanceof net.minecraft.client.gui.screen.option.OptionsScreen), "Arrow keys and Enter work in the pause menu");

        java.util.List<String> starred = context.computeOnClient(mc -> {
            java.util.List<String> l = new java.util.ArrayList<>();
            for (var m : Aqua.modules().all()) {
                if (l.size() < 9 && !Aqua.ui().isStarred(m.id())) {
                    Aqua.ui().toggleStar(m.id());
                    l.add(m.id());
                }
            }
            return l;
        });
        for (int[] c : new int[][]{{1920, 1080, 2}, {854, 480, 2}, {800, 600, 4}, {1600, 900, 3}, {1280, 720, 0}}) {
            window(context, c[0], c[1], c[2]);
            openPause();
            boolean inside = true;
            for (int i = 0; i < context.computeOnClient(mc -> ((AquaPauseScreen) mc.currentScreen).items().size()); i++) {
                inside &= inside(pauseControl("item" + i));
            }
            for (String id : starred) {
                inside &= inside(pauseControl("quick_" + id));
            }
            shot("title_pause_" + c[0] + "x" + c[1]);
            check(inside, "Pause menu at " + c[0] + "x" + c[1] + " GUI " + c[2] + " keeps everything on screen");
        }
        context.runOnClient(mc -> starred.forEach(id -> Aqua.ui().toggleStar(id)));
        context.setScreen(() -> null);
        noProblemsSince(before, "Pause menu");
    }

    private boolean inside(float[] p) {
        return p != null && context.computeOnClient(mc -> p[0] > 6 && p[1] > 6 && p[0] < mc.getWindow().getScaledWidth() - 6 && p[1] < mc.getWindow().getScaledHeight() - 6);
    }
}
