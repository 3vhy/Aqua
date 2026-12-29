package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.menu.MenuScreen;
import dev.aqua.client.spatial.AirWindow;
import dev.aqua.client.spatial.AirWindows;
import dev.aqua.client.spatial.ScreenContent;
import dev.aqua.client.spatial.Spatial;
import dev.aqua.client.spatial.Windows;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.util.function.Function;

/** Windows in the air and the VR home, used as a player does: look at something and click. */
@SuppressWarnings("UnstableApiUsage")
public final class SpatialSection extends Section {
    /** A small screen with a button, a text field and a second page. */
    private static final class Demo extends Screen {
        int pressed;
        TextFieldWidget field;
        final int page;

        Demo(int page) {
            super(Text.literal(page == 0 ? "Demo" : "Second page"));
            this.page = page;
        }

        @Override
        protected void init() {
            String old = field == null ? "" : field.getText();
            field = addDrawableChild(new TextFieldWidget(textRenderer, width / 2 - 100, 60, 200, 20, Text.literal("Name")));
            field.setText(old);
            addDrawableChild(ButtonWidget.builder(Text.literal("Count " + pressed), b -> b.setMessage(Text.literal("Count " + ++pressed)))
                    .dimensions(width / 2 - 100, 100, 98, 20).tooltip(Tooltip.of(Text.literal("Adds one"))).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Next page"), b -> client.setScreen(new Demo(1))).dimensions(width / 2 + 2, 100, 98, 20).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close()).dimensions(width / 2 - 100, height - 30, 200, 20).build());
        }

        @Override
        public void render(DrawContext ctx, int mx, int my, float delta) {
            super.render(ctx, mx, my, delta);
            ctx.drawCenteredTextWithShadow(textRenderer, title, width / 2, 30, 0xFFFFFFFF);
        }

        @Override
        public boolean shouldPause() {
            return false;
        }
    }

    private <T> T on(Function<MinecraftClient, T> f) {
        return context.computeOnClient(f::apply);
    }

    private AirWindow top() {
        return on(mc -> {
            AirWindow last = null;
            for (AirWindow w : Windows.all()) {
                if (!w.closing()) {
                    last = w;
                }
            }
            return last;
        });
    }

    /** Turns the player's head so the middle of the view is on a point of a window. */
    private void aim(AirWindow w, float x, float y) {
        context.runOnClient(mc -> look(mc, w.panel.world(x, y, 0)));
        ticks(2);
    }

    private static void look(MinecraftClient mc, Vec3d to) {
        Vec3d d = to.subtract(mc.player.getEyePos());
        mc.player.setYaw((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
        mc.player.setPitch((float) Math.toDegrees(-Math.atan2(d.y, Math.hypot(d.x, d.z))));
    }

    private void click(AirWindow w, float x, float y) {
        aim(w, x, y);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(2);
    }

    /** Moves the player on the server, facing a point, and waits for the view to settle. */
    private void stand(double x, double z, Vec3d at) {
        command(String.format(java.util.Locale.ROOT, "tp @a %.2f %.2f %.2f", x, floor, z));
        ticks(6);
        context.runOnClient(mc -> look(mc, at));
        ticks(4);
    }

    private double floor;

    @Override
    protected void run() {
        int before = problems();
        context.runOnClient(mc -> Windows.closeAll(true));
        command("gamemode creative @a");
        command("time set 6000");
        command("weather clear");
        ticks(5);
        floor = on(mc -> mc.player.getY());
        double px = on(mc -> mc.player.getX()), pz = on(mc -> mc.player.getZ());
        // Something to look at through the glass, and something that would break if clicks leaked.
        BlockPos wall = on(mc -> mc.player.getBlockPos().add(0, 0, 4));
        command("fill " + (wall.getX() - 6) + " " + wall.getY() + " " + wall.getZ() + " " + (wall.getX() + 6) + " " + (wall.getY() + 3) + " " + wall.getZ() + " oak_planks");
        command("setblock " + (wall.getX() + 2) + " " + (wall.getY() + 2) + " " + wall.getZ() + " sea_lantern");
        command("setblock " + (wall.getX() - 3) + " " + (wall.getY() + 1) + " " + wall.getZ() + " red_wool");
        command("give @a stone 64");
        context.runOnClient(mc -> {
            mc.player.setYaw(0);
            mc.player.setPitch(0);
        });
        ticks(10);

        // --- the Aqua menu, opened with its key
        context.getInput().pressKey(dev.aqua.client.module.KeybindManager.airKey());
        ticks(30);
        AirWindow menu = top();
        check(menu != null && on(mc -> mc.currentScreen == null && menu.content instanceof ScreenContent c && c.screen() instanceof MenuScreen),
                "Its key opens the Aqua menu on a window in the air and the game goes on");
        if (menu == null) {
            return;
        }
        shot("spatial_menu_front");
        Vec3d place = menu.panel.pos;

        // The planet in front opens its page, also in the air.
        double[] page = on(mc -> {
            MenuScreen m = (MenuScreen) ((ScreenContent) menu.content).screen();
            double[] c = m.control("planet." + m.orbitSelected().name());
            double k = dev.aqua.client.design.Logical.pixelRatio() * m.laidOut() / m.airSize()[0];
            return c == null ? null : new double[]{c[0] / k, c[1] / k};
        });
        if (page != null) {
            click(menu, (float) page[0], (float) page[1]);
            ticks(30);
        }
        check(on(mc -> !((MenuScreen) ((ScreenContent) menu.content).screen()).onOrbit()), "A click in the Orbit menu in the air opens its page");
        shot("spatial_menu_page");

        // Toggle a module by looking and clicking.
        float[] card = on(mc -> {
            for (dev.aqua.client.module.Module m : Aqua.modules().all()) {
                double[] c = MenuScreen.cardCenter(m.id());
                MenuScreen s = (MenuScreen) ((ScreenContent) menu.content).screen();
                double k = dev.aqua.client.design.Logical.pixelRatio() * s.laidOut() / s.airSize()[0];
                // One that is on the window, not scrolled out of it.
                if (c != null && c[1] / k > 110 && c[1] / k < 420) {
                    target = m.id();
                    return new float[]{(float) (c[0] / k), (float) (c[1] / k)};
                }
            }
            return null;
        });
        check(card != null, "The menu in the air shows modules");
        int blocks = countBlocks(wall);
        if (card != null) {
            boolean was = on(mc -> Aqua.modules().byId(target).isEnabled());
            click(menu, card[0], card[1]);
            ticks(5);
            check(on(mc -> Aqua.modules().byId(target).isEnabled()) != was, "Looking at the card of '" + target + "' and clicking toggles it");
            click(menu, card[0], card[1]);
            ticks(5);
            check(on(mc -> Aqua.modules().byId(target).isEnabled()) == was, "Clicking again sets it back");
        }
        context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(15);
        context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        ticks(4);
        check(countBlocks(wall) == blocks, "No block was broken or placed behind the window");

        // --- walk round it
        stand(px + 2.4, pz + 1.2, place);
        shot("spatial_menu_side");
        stand(px + 0.3, pz + 3.3, place);
        shot("spatial_menu_behind");
        check(on(mc -> Windows.pointed() == null), "From behind the window takes no clicks");
        stand(px, pz - 5, place);
        shot("spatial_menu_far");
        check(menu.panel.pos.equals(place), "The window stayed where it was while walking round it");

        // --- clicks beside it reach the world
        stand(px, pz, place);
        BlockPos edge = wall.add(4, 1, -1);  // The glass is at (4, 2): beside the window and within reach.
        command("setblock " + edge.getX() + " " + edge.getY() + " " + (edge.getZ() - 1) + " glass");
        ticks(3);
        context.runOnClient(mc -> look(mc, Vec3d.ofCenter(edge.add(0, 0, -1))));
        ticks(4);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(4);
        check(on(mc -> mc.world.getBlockState(edge.add(0, 0, -1)).isAir()), "Beside the window a click breaks the block as always");

        // --- close button
        click(menu, menu.panel.w / 2 - AirWindow.CHROME_W / 2 + 22, menu.panel.h + AirWindow.CHROME_GAP + 19);
        ticks(15);
        check(on(mc -> Windows.all().isEmpty()), "The close button under the window closes it");

        // --- a demo screen: field, navigation, resize, pin
        context.runOnClient(mc -> {
            mc.player.setYaw(0);
            mc.player.setPitch(0);
            Spatial.openInAir(new Demo(0));
        });
        ticks(20);
        AirWindow demo = top();
        Demo d = (Demo) ((ScreenContent) demo.content).screen();
        click(demo, 320 - 50, 110);
        check(d.pressed == 1, "A vanilla button works in the air (" + d.pressed + ")");
        click(demo, 320, 70);
        check(on(mc -> Windows.typing() == demo), "Clicking a text field starts typing");
        Vec3d stood = on(mc -> mc.player.getEntityPos());
        context.getInput().typeChars("wasd kj");
        context.getInput().holdKey(GLFW.GLFW_KEY_W);
        ticks(8);
        context.getInput().releaseKey(GLFW.GLFW_KEY_W);
        ticks(2);
        check("wasd kj".equals(d.field.getText()), "Typed text arrives in the field: '" + d.field.getText() + "'");
        check(on(mc -> mc.player.getEntityPos().distanceTo(stood)) < 0.01 && on(mc -> Windows.all().size()) == 1, "While typing no movement or module key fires");
        aim(demo, 270, 110);
        ticks(12);
        shot("spatial_demo_typing");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(3);
        check(on(mc -> Windows.typing() == null && mc.currentScreen == null), "Escape lets go of the field and opens nothing");
        context.getInput().holdKeyFor(GLFW.GLFW_KEY_S, 4);
        ticks(4);
        check(on(mc -> mc.player.getEntityPos().distanceTo(stood)) > 0.05, "Movement keys work again");
        stand(px, pz, demo.panel.pos);
        click(demo, 320 + 50, 110);
        ticks(4);
        check(on(mc -> mc.currentScreen == null && ((ScreenContent) demo.content).screen() instanceof Demo p && p.page == 1), "A screen opened from a window stays in that window");

        // Resize with the lower right corner.
        aim(demo, demo.panel.w + 6, demo.panel.h + 6);
        context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(2);
        aimFixed(demo, 520, 300);
        ticks(4);
        context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(4);
        check(demo.panel.w < 560 && demo.panel.h < 330, "Dragging a corner resizes the window (" + demo.panel.w + " x " + demo.panel.h + ")");
        // Move with the bar.
        Vec3d was = demo.panel.pos;
        aim(demo, demo.panel.w / 2, demo.panel.h + AirWindow.CHROME_GAP + 19);
        context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(2);
        context.runOnClient(mc -> mc.player.setYaw(mc.player.getYaw() - 35));
        ticks(15);
        context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(2);
        check(demo.panel.pos.distanceTo(was) > 0.8, "Dragging the bar moves the window");
        shot("spatial_demo_moved");
        check(on(mc -> mc.world.getBlockState(wall.add(0, 1, 0)).isAir()) == false, "Still nothing broken");
        noProblemsSince(before, "Windows in the air");
        pinned(demo, px, pz);
        home(px, pz);
        noProblemsSince(before, "The whole section");
    }

    /** Pinned windows: another dimension and back, and what is written down. */
    private void pinned(AirWindow old, double px, double pz) {
        context.runOnClient(mc -> {
            Windows.closeAll(true);
            mc.player.setYaw(0);
            mc.player.setPitch(0);
        });
        ticks(12);
        context.getInput().pressKey(dev.aqua.client.module.KeybindManager.airKey());
        ticks(25);
        AirWindow menu = top();
        click(menu, menu.panel.w / 2 + AirWindow.CHROME_W / 2 - 22, menu.panel.h + AirWindow.CHROME_GAP + 19);
        check(on(mc -> menu.pinned()), "The pin button pins the window");
        Vec3d place = menu.panel.pos;
        command("execute in minecraft:the_nether run tp @a " + px + " 100 " + pz);
        context.waitFor(mc -> mc.world != null && mc.world.getRegistryKey() == net.minecraft.world.World.NETHER, 400);
        ticks(20);
        check(on(mc -> Windows.all().isEmpty()), "A pinned window stays behind in its dimension");
        command(String.format(java.util.Locale.ROOT, "execute in minecraft:overworld run tp @a %.2f %.2f %.2f 0 0", px, floor, pz));
        context.waitFor(mc -> mc.world != null && mc.world.getRegistryKey() == net.minecraft.world.World.OVERWORLD, 400);
        ticks(20);
        check(on(mc -> Windows.all().size() == 1 && Windows.all().get(0).panel.pos.equals(place)), "Back again it stands where it was pinned");
        check(on(mc -> {
            try {
                String f = java.nio.file.Files.readString(Aqua.config().dir().resolve("spatial.json"));
                return f.contains("minecraft:overworld") && f.contains("\"menu\"");
            } catch (java.io.IOException e) {
                return false;
            }
        }), "The pinned window is written down for this world");
        context.runOnClient(mc -> Windows.closeAll(true));
        ticks(12);
    }

    private AirWindow named(String title) {
        return on(mc -> {
            for (AirWindow w : Windows.all()) {
                if (!w.closing() && w.content.title().equals(title)) {
                    return w;
                }
            }
            return null;
        });
    }

    private AirWindow app(String id) {
        return on(mc -> {
            for (AirWindow w : Windows.all()) {
                if (!w.closing() && id.equals(w.app)) {
                    return w;
                }
            }
            return null;
        });
    }

    private void facing(float yaw, float pitch) {
        context.runOnClient(mc -> {
            mc.player.setYaw(yaw);
            mc.player.setPitch(pitch);
        });
        ticks(4);
    }

    private void home(double px, double pz) {
        stand(px, pz - 3, new Vec3d(px, floor + 1.62, pz + 20));
        facing(0, 0);
        context.getInput().pressKey(dev.aqua.client.module.KeybindManager.vrKey());
        ticks(30);
        check(on(mc -> dev.aqua.client.spatial.vr.VrHome.active() && mc.currentScreen == null), "Its key opens the VR home and nothing else");
        check(on(mc -> Aqua.keybinds().conflicts(Aqua.modules().get(dev.aqua.client.spatial.vr.VrMode.class).bind(),
                Aqua.modules().get(dev.aqua.client.spatial.vr.VrMode.class)).isEmpty()), "No other mod uses the key of the VR home");
        AirWindow launcher = named("Home"), bar = named("Bar");
        facing(0, 8);
        shot("vr_home_panels");
        // Launch the World app from the launcher: second row, second tile.
        float rail = 172 + 24, cw = (700 - 172 - 48 - 36) / 4f;
        aim(launcher, rail + cw + 12 + cw / 2, 62 + 111 + 45);
        ticks(8);
        shot("vr_home_hover");
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(25);
        AirWindow world = app("world");
        check(world != null, "Looking at an app and clicking opens it");
        check(on(mc -> launcher.minimised()), "The launcher steps aside for the app");
        Vec3d first = world.panel.pos;
        // Then Music and Friends from the bar and launcher: each finds its own place.
        context.runOnClient(mc -> dev.aqua.client.spatial.vr.VrHome.launch(dev.aqua.client.spatial.vr.VrApps.byId("photos")));
        context.runOnClient(mc -> {});
        ticks(15);
        float gap = 58, left = 320 + 12 - 6 * gap / 2;
        click(bar, left + 3 * gap + gap / 2, 42);
        ticks(30);
        AirWindow music = app("music"), photos = app("photos");
        check(music != null && photos != null, "The bar opens Music");
        check(world.panel.pos.equals(first) && music.panel.pos.distanceTo(first) > 1 && photos.panel.pos.distanceTo(first) > 1, "Opening more never moves what is there");
        facing(0, 8);
        shot("vr_apps_front");
        facing(62, 4);
        shot("vr_apps_right");
        facing(-62, 4);
        shot("vr_apps_left");
        // Browser without an engine explains itself.
        context.runOnClient(mc -> dev.aqua.client.spatial.vr.app.WebContent.source(new dev.aqua.client.spatial.vr.app.WebContent.Source() {
            @Override
            public boolean available() {
                return false;
            }

            @Override
            public dev.aqua.client.web.WebView open(String url, int w, int h, float scale) {
                throw new IllegalStateException("not available");
            }
        }));
        click(bar, left + gap / 2, 42);
        ticks(25);
        AirWindow web = app("web");
        check(web != null, "The bar opens the browser");
        context.runOnClient(mc -> look(mc, web.panel.pos));
        ticks(10);
        shot("vr_browser");
        web(web);
        // Walk away and come back: all still there.
        stand(px + 2, pz - 6, first);
        ticks(5);
        shot("vr_walked_away");
        check(world.panel.pos.equals(first) && on(mc -> !world.closing()), "Walking away leaves everything in place");
        stand(px, pz - 3, first);
        // Leave with the key and return.
        context.getInput().pressKey(dev.aqua.client.module.KeybindManager.vrKey());
        ticks(20);
        check(on(mc -> !world.visible() && !dev.aqua.client.spatial.vr.VrHome.active()), "The key puts the home away");
        facing(0, 0);
        context.getInput().pressKey(dev.aqua.client.module.KeybindManager.vrKey());
        ticks(25);
        check(on(mc -> world.visible() && !world.closing()), "Opened again, the windows are back");
        // Surroundings.
        context.runOnClient(mc -> {
            for (AirWindow w : Windows.all()) {
                if (!w.isFixed() && w != world) {
                    w.close();
                }
            }
        });
        set("vr_mode", "place", "\"LAKE\"");
        ticks(70);
        facing(0, 6);
        check(on(mc -> dev.aqua.client.spatial.vr.VrHome.enclosed()), "The lake surrounds the home");
        shot("vr_lake");
        BlockPos under = on(mc -> mc.player.getBlockPos().down());
        facing(120, 80);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(4);
        check(on(mc -> !mc.world.getBlockState(under).isAir()), "Nothing is broken in a world that cannot be seen");
        facing(150, 5);
        shot("vr_lake_behind");
        set("vr_mode", "place", "\"STARS\"");
        set("vr_mode", "look", "\"GLASS\"");
        context.runOnClient(mc -> dev.aqua.client.spatial.vr.VrHome.restyle());
        ticks(90);
        facing(0, 6);
        context.runOnClient(mc -> dev.aqua.client.spatial.vr.VrHome.open());
        ticks(20);
        shot("vr_stars_glass");
        command("gamemode survival @a");
        ticks(3);
        facing(0, 26.5f);
        ticks(4);
        check(on(mc -> Windows.pointed() != null), "Before it the bar of the VR home is pointed at");
        command("damage @p 1 minecraft:generic");
        // Windows let go for four real seconds, which are few ticks on a slow computer.
        boolean free = false;
        for (int i = 0; i < 20 && !free; i++) {
            ticks(1);
            free = on(mc -> Windows.pointed() == null);
        }
        check(free, "After damage the clicks belong to the game");
        ticks(40);
        check(on(mc -> !dev.aqua.client.spatial.vr.VrHome.enclosed()), "Taking damage brings the world back");
        command("gamemode creative @a");
        ticks(90);
        set("vr_mode", "place", "\"WORLD\"");
        ticks(10);
        facing(0, 8);
        shot("vr_home_glass");
        context.getInput().pressKey(dev.aqua.client.module.KeybindManager.vrKey());
        ticks(15);
        set("vr_mode", "look", "\"PANELS\"");
        context.runOnClient(mc -> Windows.closeAll(true));
        ticks(12);
        check(on(mc -> Windows.all().isEmpty()), "Everything is closed at the end");
    }

    /** The browser window's own controls, with a page made by the test. */
    private void web(AirWindow web) {
        FakePage page = new FakePage();
        context.runOnClient(mc -> dev.aqua.client.spatial.vr.app.WebContent.source(new dev.aqua.client.spatial.vr.app.WebContent.Source() {
            @Override
            public boolean available() {
                return true;
            }

            @Override
            public dev.aqua.client.web.WebView open(String url, int w, int h, float scale) {
                page.url = url;
                return page;
            }
        }));
        click(web, 440 - 111, 46 + 267 + 75);
        ticks(4);
        check(page.url.startsWith("https://www.google.com"), "The browser starts on Google (" + page.url + ")");
        click(web, 300, 46 + 100);
        check(page.log.contains("down 300 100 0") && page.log.contains("up"), "A click reaches the page at the right place: " + page.log);
        context.getInput().typeChars("hi");
        ticks(2);
        check(page.log.contains("type h") && page.log.contains("type i"), "Typing reaches the page after a click in it");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(2);
        aim(web, 300, 300);
        context.getInput().scroll(-1);
        ticks(2);
        check(page.log.contains("scroll 90"), "The wheel scrolls the page down");
        click(web, 400, 23);
        context.getInput().typeChars("minecraft wiki");
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        ticks(3);
        check("minecraft wiki".equals(page.url) && on(mc -> Windows.typing() == null), "The address field searches: " + page.url);
        ticks(10);
        shot("vr_browser_page");
        context.runOnClient(mc -> dev.aqua.client.spatial.vr.app.WebContent.source(null));
    }

    private static final class FakePage implements dev.aqua.client.web.WebView {
        @Override
        public boolean stopped() {
            return false;
        }

        @Override
        public boolean canGoBack() {
            return false;
        }

        @Override
        public boolean canGoForward() {
            return false;
        }

        @Override
        public void stop() {
        }

        @Override
        public boolean muted() {
            return false;
        }

        @Override
        public void setVolume(float volume) {
        }

        @Override
        public boolean visible() {
            return false;
        }

        @Override
        public boolean mobile() {
            return false;
        }

        @Override
        public boolean editing() {
            return false;
        }

        @Override
        public dev.aqua.client.web.WebMedia media() {
            return null;
        }

        @Override
        public void playPause() {
        }

        @Override
        public net.minecraft.client.gui.cursor.Cursor cursor() {
            return null;
        }

        @Override
        public dev.aqua.client.web.WebDialog dialog() {
            return null;
        }

        @Override
        public String notice() {
            return null;
        }

        @Override
        public void onNewPage(java.util.function.Consumer<dev.aqua.client.web.WebView> handler) {
        }

        @Override
        public void paste() {
        }

        @Override
        public boolean closed() {
            return false;
        }

        volatile String url = "";
        final java.util.List<String> log = new java.util.concurrent.CopyOnWriteArrayList<>();
        int w = 880, h = 534;

        public void navigate(String a) { url = a; }
        public String url() { return url; }
        public String title() { return "Test page"; }
        public boolean loading() { return false; }
        public String error() { return null; }
        public void back() { log.add("back"); }
        public void forward() { log.add("forward"); }
        public void reload() { log.add("reload"); }
        public void resize(int width, int height, float s) { w = width; h = height; }
        public int width() { return w; }
        public int height() { return h; }
        public net.minecraft.util.Identifier texture() { return net.minecraft.util.Identifier.ofVanilla("textures/block/diamond_block.png"); }
        public long frame() { return 1; }
        public void mouseMove(double x, double y) {}
        public void mouseDown(double x, double y, int b) { log.add("down " + Math.round(x) + " " + Math.round(y) + " " + b); }
        public void mouseUp(double x, double y, int b) { log.add("up"); }
        public void scroll(double x, double y, double dx, double dy) { log.add("scroll " + Math.round(dy)); }
        public void type(String t) { log.add("type " + t); }
        public void key(int k, int m, boolean d) {}
        public void run(String s) {}
        public void setMuted(boolean m) {}
        public void setVisible(boolean v) { log.add("visible " + v); }
        public void close() { log.add("close"); }
    }

    private String target = "";

    private void aimFixed(AirWindow w, float x, float y) {
        Vec3d to = w.panel.world(x, y, 0);
        context.runOnClient(mc -> look(mc, to));
        ticks(2);
    }

    private int countBlocks(BlockPos wall) {
        return on(mc -> {
            int n = 0;
            for (int x = -7; x <= 7; x++) {
                for (int y = 0; y <= 5; y++) {
                    for (int z = -5; z <= 1; z++) {
                        n += mc.world.getBlockState(wall.add(x, y, z)).isAir() ? 0 : 1;
                    }
                }
            }
            return n;
        });
    }
}
