package dev.aqua.gametest;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Module;
import dev.aqua.client.module.visual.CustomSky;
import dev.aqua.client.render.world.SkyTextures;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.Setting;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.option.Perspective;

import java.util.Locale;

/**
 * Screenshots of the Visuals update for review (AQUA_TEST_ONLY=visuals, or a comma list of the
 * parts: visuals_sky, visuals_world, visuals_player, visuals_hits, visuals_menu).
 */
@SuppressWarnings({"UnstableApiUsage", "unchecked", "rawtypes"})
final class VisualsShots {
    private VisualsShots() {}

    static Setting<?> find(String module, String id) {
        for (Setting<?> s : Aqua.modules().byId(module).settings()) {
            if (s.id().equals(id)) {
                return s;
            }
        }
        throw new IllegalStateException(module + "." + id);
    }

    static void set(String module, String id, String value) {
        Setting<?> s = find(module, id);
        s.fromJson(new com.google.gson.JsonPrimitive(value));
    }

    static void set(String module, String id, double value) {
        Setting<?> s = find(module, id);
        s.fromJson(new com.google.gson.JsonPrimitive(value));
    }

    static void on(ClientGameTestContext context, String... ids) {
        context.runOnClient(mc -> {
            for (String id : ids) {
                Aqua.modules().byId(id).setEnabled(true, false);
            }
        });
    }

    static void off(ClientGameTestContext context, String... ids) {
        context.runOnClient(mc -> {
            for (String id : ids) {
                Aqua.modules().byId(id).setEnabled(false, false);
            }
        });
    }

    /** A small scene: a few blocks, flowers, mobs that stand still, the player facing them. */
    static void scene(ClientGameTestContext context, TestSingleplayerContext sp) {
        var s = sp.getServer();
        s.runCommand("gamerule advance_time false");
        s.runCommand("gamerule advance_weather false");
        s.runCommand("gamerule spawn_mobs false");
        s.runCommand("time set 6000");
        s.runCommand("weather clear");
        s.runCommand("gamemode creative @a");
        s.runCommand("kill @e[type=!player]");
        s.runCommand("tp @a 0.5 -60 0.5 0 5");
        s.runCommand("fill -6 -61 3 6 -61 14 minecraft:grass_block");
        s.runCommand("fill 3 -60 9 4 -57 10 minecraft:amethyst_block");
        s.runCommand("fill -5 -60 10 -4 -58 11 minecraft:cherry_leaves");
        s.runCommand("fill -5 -60 8 -5 -60 8 minecraft:cherry_log");
        s.runCommand("setblock -1 -60 5 minecraft:pink_petals");
        s.runCommand("setblock 1 -60 5 minecraft:poppy");
        s.runCommand("setblock 2 -60 4 minecraft:allium");
        s.runCommand("setblock -2 -60 6 minecraft:lantern");
        s.runCommand("summon minecraft:zombie 0.5 -60 6.5 {NoAI:1b,Rotation:[180f,0f],Silent:1b,PersistenceRequired:1b}");
        s.runCommand("summon minecraft:creeper -1.5 -60 7.5 {NoAI:1b,Rotation:[200f,0f],Silent:1b,PersistenceRequired:1b}");
        s.runCommand("summon minecraft:cow 2.5 -60 8 {NoAI:1b,Rotation:[160f,0f],Silent:1b,PersistenceRequired:1b}");
        context.runOnClient(mc -> {
            for (Module m : Aqua.modules().all()) {
                if (m.category() == dev.aqua.client.module.Category.HUD && !m.id().equals("hud")) {
                    m.setEnabled(false, false);
                }
            }
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            mc.options.hudHidden = true;
        });
        context.waitTicks(40);
    }

    static void run(ClientGameTestContext context, TestSingleplayerContext sp, String part) {
        scene(context, sp);
        switch (part) {
            case "visuals_sky" -> skies(context, sp);
            case "visuals_world" -> world(context, sp);
            case "visuals_player" -> player(context, sp);
            case "visuals_hits" -> hits(context, sp);
            case "visuals_cute" -> cute(context, sp);
            case "visuals_menu" -> menu(context, sp);
            case "visuals_home" -> home(context, sp);
            case "visuals" -> {
                skies(context, sp);
                world(context, sp);
                player(context, sp);
                hits(context, sp);
                cute(context, sp);
                menu(context, sp);
            }
            default -> throw new IllegalArgumentException(part);
        }
        context.runOnClient(mc -> mc.options.hudHidden = false);
    }

    static void skies(ClientGameTestContext context, TestSingleplayerContext sp) {
        sp.getServer().runCommand("time set 13000");
        context.runOnClient(mc -> {
            mc.player.setPitch(-18f);
            mc.player.setYaw(0f);
        });
        on(context, "custom_sky");
        for (CustomSky.Nebula n : CustomSky.Nebula.values()) {
            if (n.ordinal() < CustomSky.Nebula.AETHER.ordinal() && n != CustomSky.Nebula.SATURN) {
                continue;
            }
            context.runOnClient(mc -> {
                set("custom_sky", "sky_mode", "NEBULA");
                set("custom_sky", "nebula", n.name());
            });
            context.waitFor(mc -> SkyTextures.get(n.kind()) != null, 1200);
            context.waitTicks(4);
            context.takeScreenshot("vis_sky_" + n.name().toLowerCase(Locale.ROOT));
        }
        off(context, "custom_sky");
        sp.getServer().runCommand("time set 6000");
    }

    static void world(ClientGameTestContext context, TestSingleplayerContext sp) {
        context.runOnClient(mc -> {
            mc.player.setPitch(12f);
            mc.player.setYaw(0f);
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        });
        context.waitTicks(10);
        context.takeScreenshot("vis_world_vanilla");
        on(context, "chroma");
        context.waitTicks(10);
        context.takeScreenshot("vis_world_chroma");
        off(context, "chroma");
        on(context, "cyberspace");
        context.waitTicks(10);
        context.takeScreenshot("vis_world_cyberspace");
        context.runOnClient(mc -> mc.player.setPitch(-15f));
        context.waitTicks(6);
        context.takeScreenshot("vis_world_cyberspace_sky");
        off(context, "cyberspace");
        context.runOnClient(mc -> mc.player.setPitch(22f));
        on(context, "glass_floor");
        context.waitTicks(40);
        context.takeScreenshot("vis_world_glass_floor");
        on(context, "custom_sky");
        context.runOnClient(mc -> {
            set("custom_sky", "sky_mode", "NEBULA");
            set("custom_sky", "nebula", "AETHER");
        });
        context.waitFor(mc -> SkyTextures.get(SkyTextures.Kind.AETHER) != null, 1200);
        context.waitTicks(6);
        context.takeScreenshot("vis_world_glass_floor_aether");
        off(context, "custom_sky", "glass_floor");
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));
    }

    static void player(ClientGameTestContext context, TestSingleplayerContext sp) {
        sp.getServer().runCommand("time set 18000");
        context.runOnClient(mc -> {
            mc.player.setPitch(8f);
            mc.player.setYaw(180f);
            mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
        });
        on(context, "custom_sky");
        context.runOnClient(mc -> {
            set("custom_sky", "sky_mode", "NEBULA");
            set("custom_sky", "nebula", "SATURN");
        });
        context.waitFor(mc -> SkyTextures.get(SkyTextures.Kind.SATURN) != null, 1200);
        on(context, "skeleton");
        for (String look : new String[]{"XRAY", "GLOW", "NEON"}) {
            context.runOnClient(mc -> set("skeleton", "style", look));
            context.waitTicks(8);
            context.takeScreenshot("vis_player_skeleton_" + look.toLowerCase(Locale.ROOT));
        }
        off(context, "skeleton", "custom_sky");
        sp.getServer().runCommand("time set 6000");
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));
    }

    static void hits(ClientGameTestContext context, TestSingleplayerContext sp) {
        var s = sp.getServer();
        s.runCommand("time set 18000");
        s.runCommand("tp @a 0.5 -60 3.6 0 20");
        s.runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        context.runOnClient(mc -> {
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            mc.player.getInventory().setSelectedSlot(0);
        });
        context.waitTicks(20);
        on(context, "hit_fx");
        for (String style : new String[]{"SPLASH", "RIPPLE"}) {
            context.runOnClient(mc -> {
                set("hit_fx", "style", style);
                mc.player.setYaw(0f);
                mc.player.setPitch(20f);
            });
            context.waitTicks(25);
            context.getInput().pressMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_LEFT);
            context.waitTicks(9);
            context.takeScreenshot("vis_hits_" + style.toLowerCase(Locale.ROOT));
            s.runCommand("summon minecraft:zombie 0.5 -60 6.5 {NoAI:1b,Rotation:[180f,0f],Silent:1b,PersistenceRequired:1b}");
        }
        off(context, "hit_fx");
        // Place Animation: every mode, caught while the block grows.
        s.runCommand("item replace entity @a weapon.mainhand with minecraft:amethyst_block");
        on(context, "place_animation");
        context.runOnClient(mc -> {
            set("place_animation", "duration_ms", 1000);
            mc.player.setYaw(-35f);
            mc.player.setPitch(55f);
        });
        context.waitTicks(10);
        for (String mode : new String[]{"SMOOTH_SCALE", "BOUNCE", "FADE_IN", "SLIDE_UP", "POP", "ELASTIC", "GLOW"}) {
            context.runOnClient(mc -> set("place_animation", "mode", mode));
            context.getInput().pressMouse(org.lwjgl.glfw.GLFW.GLFW_MOUSE_BUTTON_RIGHT);
            context.waitTicks(4);
            context.takeScreenshot("vis_place_" + mode.toLowerCase(Locale.ROOT));
            String st = context.computeOnClient(mc -> "started=" + Aqua.module(dev.aqua.client.module.visual.PlaceAnimation.class).started()
                    + " skipped=" + dev.aqua.client.module.visual.PlaceAnimation.skipped());
            System.out.println("AQUA PLACE " + mode + " " + st);
            context.waitTicks(25);
            int[] at = context.computeOnClient(mc -> mc.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult b
                    ? new int[]{b.getBlockPos().getX(), b.getBlockPos().getY(), b.getBlockPos().getZ()} : null);
            if (at != null) {
                s.runCommand("setblock " + at[0] + " " + at[1] + " " + at[2] + " air");
            }
            context.waitTicks(6);
        }
        context.takeScreenshot("vis_place_done");
        off(context, "place_animation");
        s.runCommand("time set 6000");
    }

    static void cute(ClientGameTestContext context, TestSingleplayerContext sp) {
        var s = sp.getServer();
        s.runCommand("time set 6000");
        s.runCommand("tp @a 0.5 -60 3.2 0 0");
        s.runCommand("kill @e[type=!player]");
        s.runCommand("summon minecraft:creeper -0.6 -60 5.6 {NoAI:1b,Rotation:[180f,0f],Silent:1b,PersistenceRequired:1b}");
        s.runCommand("summon minecraft:zombie 0.8 -60 5.8 {NoAI:1b,Rotation:[180f,0f],Silent:1b,PersistenceRequired:1b}");
        s.runCommand("summon minecraft:cow 2.4 -60 6.2 {NoAI:1b,Rotation:[180f,0f],Silent:1b,PersistenceRequired:1b}");
        s.runCommand("summon minecraft:pig -2.3 -60 5.8 {NoAI:1b,Rotation:[180f,0f],Silent:1b,PersistenceRequired:1b}");
        context.runOnClient(mc -> {
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            mc.player.setYaw(0f);
            mc.player.setPitch(14f);
        });
        context.waitTicks(20);
        on(context, "cute_world");
        for (String e : new String[]{"SPARKLE", "HAPPY"}) {
            context.runOnClient(mc -> set("cute_world", "expression", e));
            context.waitTicks(30);
            context.takeScreenshot("vis_cute_" + e.toLowerCase(Locale.ROOT));
        }
        context.runOnClient(mc -> {
            mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            set("cute_world", "expression", "SPARKLE");
        });
        context.waitTicks(10);
        context.takeScreenshot("vis_cute_player");
        off(context, "cute_world");
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));
    }

    static void menu(ClientGameTestContext context, TestSingleplayerContext sp) {
        var s = sp.getServer();
        s.runCommand("time set 1000");
        s.runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        context.runOnClient(mc -> {
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            mc.options.hudHidden = false;
            mc.player.getInventory().setSelectedSlot(0);
            mc.player.setPitch(10f);
        });
        s.runCommand("give @a minecraft:amethyst_block 32");
        s.runCommand("give @a minecraft:golden_apple 6");
        s.runCommand("give @a minecraft:ender_pearl 16");
        s.runCommand("give @a minecraft:bow");
        on(context, "hotbar");
        context.waitTicks(10);
        context.takeScreenshot("vis_hotbar");
        on(context, "knives", "weather_card");
        for (String k : new String[]{"KATANA", "GREATSWORD", "SCYTHE"}) {
            context.runOnClient(mc -> {
                Aqua.module(dev.aqua.client.module.cosmetic.Knives.class).select(dev.aqua.client.module.cosmetic.Knives.Type.valueOf(k));
            });
            context.waitTicks(8);
            context.takeScreenshot("vis_knife_" + k.toLowerCase(Locale.ROOT));
        }
        off(context, "knives");
        on(context, "custom_sky");
        context.runOnClient(mc -> {
            set("custom_sky", "sky_mode", "NEBULA");
            set("custom_sky", "nebula", "AETHER");
        });
        context.waitFor(mc -> SkyTextures.get(SkyTextures.Kind.AETHER) != null, 1200);
        context.setScreen(() -> new dev.aqua.client.design.menu.MenuScreen(null));
        context.waitTicks(30);
        context.takeScreenshot("vis_menu_orbit");
        context.runOnClient(mc -> ((dev.aqua.client.design.menu.MenuScreen) mc.currentScreen).openTab(dev.aqua.client.design.menu.Tab.RENDER));
        context.waitTicks(30);
        context.takeScreenshot("vis_menu_render");
        context.runOnClient(mc -> ((dev.aqua.client.design.menu.MenuScreen) mc.currentScreen).openSettings(Aqua.modules().byId("custom_sky")));
        context.waitTicks(60);
        context.takeScreenshot("vis_menu_sky_sheet");
        context.setScreen(() -> null);
        off(context, "custom_sky", "weather_card");
    }

    static void home(ClientGameTestContext context, TestSingleplayerContext sp) {
        context.runOnClient(mc -> mc.options.hudHidden = false);
        context.setScreen(() -> new dev.aqua.client.gui.AquaTitleScreen());
        context.waitTicks(50);
        context.takeScreenshot("vis_home_title");
        context.waitTicks(40);
        context.takeScreenshot("vis_home_title_runner");
        context.getInput().resizeWindow(2560, 1080);
        context.waitTicks(30);
        context.takeScreenshot("vis_home_title_ultrawide");
        context.getInput().resizeWindow(1600, 900);
        context.waitTicks(10);
        context.setScreen(() -> null);
        context.waitTicks(5);
        context.setScreen(() -> new dev.aqua.client.gui.AquaPauseScreen(true));
        context.waitTicks(30);
        context.takeScreenshot("vis_home_pause");
        context.setScreen(() -> null);
        homeButtons(context);
    }

    /** Presses every entry of both menus (except Quit and Save & Quit) and checks what opens. */
    static void homeButtons(ClientGameTestContext context) {
        Object[][] title = {{"Singleplayer", net.minecraft.client.gui.screen.world.SelectWorldScreen.class},
                {"Multiplayer", net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen.class},
                {"Options", net.minecraft.client.gui.screen.option.OptionsScreen.class}};
        for (Object[] e : title) {
            context.setScreen(() -> new dev.aqua.client.gui.AquaTitleScreen());
            context.waitTicks(3);
            boolean ok = context.computeOnClient(mc -> {
                var scr = (dev.aqua.client.gui.AquaTitleScreen) mc.currentScreen;
                for (var it : scr.items()) {
                    if (it.label().equals(e[0])) {
                        it.action().run();
                    }
                }
                return ((Class<?>) e[1]).isInstance(mc.currentScreen)
                        || e[0].equals("Multiplayer") && mc.currentScreen instanceof net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
            });
            System.out.println("AQUA HOME title '" + e[0] + "' " + (ok ? "PASS" : "FAIL"));
            context.waitTicks(3);
        }
        Object[][] pause = {{"Advancements", net.minecraft.client.gui.screen.advancement.AdvancementsScreen.class},
                {"Statistics", net.minecraft.client.gui.screen.StatsScreen.class},
                {"Options", net.minecraft.client.gui.screen.option.OptionsScreen.class},
                {"Aqua Settings", dev.aqua.client.design.menu.MenuScreen.class},
                {"HUD Editor", dev.aqua.client.hud.editor.HudEditorScreen.class},
                {"Open to LAN", net.minecraft.client.gui.screen.OpenToLanScreen.class}, {"Resume Game", null}};
        for (Object[] e : pause) {
            context.setScreen(() -> null);
            context.runOnClient(mc -> mc.openGameMenu(false));
            context.waitTicks(4);
            boolean ok = context.computeOnClient(mc -> {
                if (!(mc.currentScreen instanceof dev.aqua.client.gui.AquaPauseScreen scr)) {
                    return false;
                }
                for (var it : scr.items()) {
                    if (it.label().equals(e[0])) {
                        it.action().run();
                        return e[1] == null ? mc.currentScreen == null : ((Class<?>) e[1]).isInstance(mc.currentScreen);
                    }
                }
                return false;
            });
            System.out.println("AQUA HOME pause '" + e[0] + "' " + (ok ? "PASS" : "FAIL"));
            context.waitTicks(3);
        }
        context.setScreen(() -> null);
    }
}
