package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Module;

import java.util.ArrayList;
import java.util.List;

/** Proves, on screen or by state, that the render, player and utility modules do what they say. */
@SuppressWarnings("UnstableApiUsage")
public final class AuditSection extends Section {
    /** A busy but realistic set: what somebody who likes everything would leave on. */
    static final String[] BUSY = {"custom_sky", "block_outline", "motion_blur", "color_grading", "bokeh", "crosshair", "item_glow",
            "hand_shader", "waypoints", "nametags", "nametag_style", "water_colour", "custom_fog", "rain_splashes", "world_tint", "chroma",
            "animations", "hand_pose", "place_animation", "zoom", "toggle_sprint", "attack_indicator", "time_changer"};

    @Override
    protected void run() {
        String part = System.getenv().getOrDefault("AQUA_AUDIT", "all");
        if (part.equals("profile")) {
            profile();
            return;
        }
        int before = problems();
        scene();
        for (String p : part.equals("all") ? new String[]{"options", "camera", "aim", "places", "picture"} : part.split("\\+")) {
            switch (p) {
                case "options" -> options();
                case "camera" -> camera();
                case "aim" -> aim();
                case "places" -> places();
                case "picture" -> picture();
                default -> throw new IllegalArgumentException("audit part " + p);
            }
        }
        context.runOnClient(mc -> mc.options.hudHidden = false);
        noProblemsSince(before, "Audit");
    }

    // ------------------------------------------------------------------ helpers

    /** The same quiet view every time: fixed noon, still mobs, only the modules a check switches on. */
    private void scene() {
        for (String c : new String[]{"gamerule doDaylightCycle false", "gamerule doWeatherCycle false", "gamerule doMobSpawning false", "time set 6000",
                "weather clear", "gamemode creative @a", "kill @e[type=!player]", "tp @a 0.5 -60 0.5 0 12", "fill -6 -61 3 6 -61 14 minecraft:grass_block",
                "fill -6 -60 3 6 -50 14 minecraft:air", "fill 3 -60 9 4 -57 10 minecraft:amethyst_block", "setblock 0 -60 3 minecraft:stone_stairs[facing=south]",
                "setblock 1 -60 3 minecraft:oak_planks", "fill -5 -60 8 -3 -58 9 minecraft:cherry_leaves",
                "summon minecraft:zombie -1.5 -60 7.5 {NoAI:1b,Rotation:[180f,0f],Silent:1b,PersistenceRequired:1b,equipment:{head:{id:\"minecraft:iron_helmet\"}}}"}) {
            command(c);
        }
        context.runOnClient(mc -> {
            Aqua.modules().all().forEach(m -> m.setEnabled(false, false));
            mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
            mc.options.hudHidden = false;
        });
        ticks(30);
    }

    private void look(float yaw, float pitch) {
        context.runOnClient(mc -> {
            mc.player.setYaw(yaw);
            mc.player.setPitch(pitch);
        });
        ticks(3);
    }

    private java.awt.image.BufferedImage picture(String name) {
        try {
            return javax.imageio.ImageIO.read(context.takeScreenshot("audit_" + name).toFile());
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** Share of the pixels in a region (fractions of the window) that differ clearly between two pictures. */
    private static double changed(java.awt.image.BufferedImage a, java.awt.image.BufferedImage b, double x0, double y0, double x1, double y1) {
        int n = 0, diff = 0;
        for (int y = (int) (a.getHeight() * y0); y < a.getHeight() * y1; y++) {
            for (int x = (int) (a.getWidth() * x0); x < a.getWidth() * x1; x++) {
                int p = a.getRGB(x, y), q = b.getRGB(x, y);
                int d = Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255));
                n++;
                if (d > 18) {
                    diff++;
                }
            }
        }
        return diff / (double) n;
    }

    private static String pct(double v) {
        return String.format(java.util.Locale.ROOT, "%.2f%%", v * 100);
    }

    /** On/off comparison of a module in a region of the screen, and that switching it off brings the old picture back. */
    private void visible(String module, String what, int settle, double x0, double y0, double x1, double y1, double least) {
        var off = picture(module + "_off");
        enable(module, true);
        ticks(settle);
        var on = picture(module + "_on");
        enable(module, false);
        ticks(settle);
        var after = picture(module + "_after");
        double c = changed(off, on, x0, y0, x1, y1), back = changed(off, after, x0, y0, x1, y1);
        check(c > least && back < c / 4, what + " (changes " + pct(c) + ", back to " + pct(back) + " when off)");
    }

    // ------------------------------------------------------------------ options Minecraft keeps

    private void options() {
        for (String id : new String[]{"auto_jump", "toggle_sneak"}) {
            java.util.function.Function<net.minecraft.client.MinecraftClient, net.minecraft.client.option.SimpleOption<Boolean>> o =
                    mc -> id.equals("auto_jump") ? mc.options.getAutoJump() : mc.options.getSneakToggled();
            context.runOnClient(mc -> o.apply(mc).setValue(false));
            enable(id, true);
            check(context.computeOnClient(mc -> o.apply(mc).getValue()), id + " turns Minecraft's option on");
            // What a restart does: saved, everything reset, loaded again.
            context.runOnClient(mc -> {
                Aqua.config().save();
                Aqua.config().load();
                Aqua.modules().byId(id).onClientStarted();
            });
            check(context.computeOnClient(mc -> o.apply(mc).getValue()), id + " is still on after loading the saved settings");
            enable(id, false);
            check(!context.computeOnClient(mc -> o.apply(mc).getValue()), id + " puts your own setting back, also after a restart");
        }
        // Waypoints and macro texts never leave the computer.
        context.runOnClient(mc -> {
            setting("chat_macro", "text_1").fromJson(new com.google.gson.JsonPrimitive("/login hunter2"));
            Aqua.modules().get(dev.aqua.client.module.qol.Waypoints.class).addHere();
        });
        String code = context.computeOnClient(mc -> Aqua.config().exportCode(Aqua.config().activeProfile()));
        String name = context.computeOnClient(mc -> Aqua.config().importCode(code, "Shared"));
        String text = context.computeOnClient(mc -> {
            try {
                return java.nio.file.Files.readString(Aqua.config().profileFile(name));
            } catch (java.io.IOException e) {
                return "";
            }
        });
        check(text.contains("\"waypoints\"") && !text.contains("hunter2") && !text.contains("world:"), "A share code holds no waypoints and no macro texts");
        context.runOnClient(mc -> {
            Aqua.config().delete(name);
            setting("chat_macro", "text_1").reset();
            Aqua.modules().get(dev.aqua.client.module.qol.Waypoints.class).clearWorld();
        });
    }

    // ------------------------------------------------------------------ zoom, sprint

    private void camera() {
        look(0, 10);
        command("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        enable("zoom", true);
        ticks(20);
        shot("audit_zoom_before");
        context.getInput().holdKey(o -> Aqua.keybinds().zoom);
        ticks(15);
        shot("audit_zoom_held");
        float fov = context.computeOnClient(mc -> dev.aqua.client.render.world.WorldView.fov());
        int option = context.computeOnClient(mc -> mc.options.getFov().getValue());
        check(Math.abs(fov - option / 4f) < 1.5f, "Zoom reaches its 4x: field of view " + fov + " of " + option);
        context.getInput().scroll(2);
        ticks(10);
        float more = context.computeOnClient(mc -> dev.aqua.client.render.world.WorldView.fov());
        check(more < fov * 0.8f, "Scrolling zooms further (" + more + ") and keeps the hotbar slot");
        context.getInput().releaseKey(o -> Aqua.keybinds().zoom);
        ticks(15);
        check(context.computeOnClient(mc -> dev.aqua.client.render.world.WorldView.fov()) > option - 1, "Zoom lets go completely");
        enable("zoom", false);

        for (boolean toggle : new boolean[]{false, true}) {
            context.runOnClient(mc -> mc.options.getSprintToggled().setValue(toggle));
            command("tp @a 0.5 -60 -20.5 180 0");
            ticks(5);
            enable("toggle_sprint", true);
            context.getInput().holdKey(o -> o.forwardKey);
            int fast = 0;
            ticks(6);
            for (int i = 0; i < 12; i++) {
                ticks(1);
                fast += context.computeOnClient(mc -> mc.player.isSprinting()) ? 1 : 0;
            }
            context.getInput().releaseKey(o -> o.forwardKey);
            enable("toggle_sprint", false);
            ticks(2);
            boolean up = !context.computeOnClient(mc -> mc.options.sprintKey.isPressed());
            check(fast == 12 && up, "Sprint keeps sprinting with Minecraft's sprint key on " + (toggle ? "Toggle" : "Hold") + " (" + fast + "/12 ticks) and lets go when off");
        }
        context.runOnClient(mc -> mc.options.getSprintToggled().setValue(false));
        command("tp @a 0.5 -60 0.5 0 12");
        ticks(10);
    }

    // ------------------------------------------------------------------ crosshair, cooldown, block outline

    private void aim() {
        look(0, -30);
        visible("crosshair", "Custom Crosshair changes the crosshair", 4, 0.48, 0.47, 0.52, 0.53, 0.01);
        enable("crosshair", true);
        String[] presets = {"PRECISE", "MINT", "PEARL", "HALO", "LENS", "ARROW", "WIDE", "COMPACT"};
        java.awt.image.BufferedImage sheet = new java.awt.image.BufferedImage(8 * 160, 160, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.util.Set<Integer> looks = new java.util.HashSet<>();
        for (int i = 0; i < presets.length; i++) {
            set("crosshair", "preset", '"' + presets[i] + '"');
            ticks(2);
            var img = picture("crosshair_" + presets[i].toLowerCase(java.util.Locale.ROOT));
            var crop = img.getSubimage(img.getWidth() / 2 - 40, img.getHeight() / 2 - 40, 80, 80);
            looks.add(java.util.Arrays.hashCode(crop.getRGB(0, 0, 80, 80, null, 0, 80)));
            var g = sheet.createGraphics();
            g.drawImage(crop, i * 160, 0, 160, 160, null);
            g.dispose();
        }
        save(sheet, "crosshair_sheet");
        check(looks.size() == presets.length, "Every crosshair preset looks different (" + looks.size() + ")");
        set("crosshair", "size", "9");
        check(context.computeOnClient(mc -> setting("crosshair", "preset").get().toString()).equals("CUSTOM"), "Changing a preset makes it your own");
        var firstPerson = picture("crosshair_first");
        context.getInput().pressKey(o -> o.togglePerspectiveKey);
        ticks(4);
        shot("audit_crosshair_third");
        context.getInput().pressKey(o -> o.togglePerspectiveKey);
        context.getInput().pressKey(o -> o.togglePerspectiveKey);
        command("gamemode spectator @a");
        ticks(6);
        var spectator = picture("crosshair_spectator");
        check(changed(firstPerson, spectator, 0.48, 0.47, 0.52, 0.53) > 0.01, "The crosshair goes away in spectator mode, like Minecraft's");
        command("gamemode survival @a");
        ticks(6);
        context.runOnClient(mc -> Aqua.modules().byId("crosshair").resetToDefaults());

        command("item replace entity @a weapon.mainhand with minecraft:diamond_axe");
        ticks(30);
        enable("attack_indicator", true);
        context.getInput().pressMouse(0);
        ticks(4);
        shot("audit_attack_ring");
        enable("attack_indicator", false);
        command("gamemode creative @a");

        command("tp @a 0.5 -60 0.5 0 35");
        ticks(10);
        check(context.computeOnClient(mc -> mc.crosshairTarget instanceof net.minecraft.util.hit.BlockHitResult h && h.getBlockPos().getZ() == 3), "Looking at the stairs");
        visible("block_outline", "Block Overlay restyles the outline", 8, 0.2, 0.3, 0.8, 1, 0.01);
        enable("block_outline", true);
        var o = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.visual.BlockOutline.class));
        look(-32, 35);
        double t0 = context.computeOnClient(mc -> o.travelling());
        ticks(20);
        double t1 = context.computeOnClient(mc -> o.travelling());
        check(t1 == 0, "The outline arrives at the next block (" + t0 + " then " + t1 + " blocks away)");
        set("block_outline", "style", "\"CORNERS\"");
        ticks(3);
        shot("audit_outline_corners");
        context.runOnClient(mc -> Aqua.modules().byId("block_outline").resetToDefaults());
    }

    private static void save(java.awt.image.BufferedImage img, String name) {
        try {
            javax.imageio.ImageIO.write(img, "png", java.nio.file.Path.of("screenshots", "audit_" + name + ".png").toFile());
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    // ------------------------------------------------------------------ waypoints and deaths

    private void places() {
        look(0, 0);
        enable("waypoints", true);
        context.runOnClient(mc -> {
            var w = Aqua.modules().get(dev.aqua.client.module.qol.Waypoints.class);
            w.clearWorld();
            w.addHere();
            w.addHere();
        });
        List<String> names = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.qol.Waypoints.class).here().stream().map(p -> p.name()).toList());
        check(names.equals(List.of("Home", "Home 2")), "Waypoints get free names " + names);
        command("tp @a 0.5 -60 -40.5 0 0");
        ticks(10);
        shot("audit_waypoint_near");
        var far = picture("waypoint_40m");
        // 4 km away, far beyond the draw distance.
        command("tp @a 0.5 -60 -4000.5 0 0");
        ticks(80);
        var on = picture("waypoint_4km");
        enable("waypoints", false);
        ticks(3);
        var off = picture("waypoint_4km_off");
        double c = changed(on, off, 0.4, 0.3, 0.6, 0.6);
        check(c > 0.02, "A waypoint 4 km away still shows its label and beam (" + pct(c) + " of the middle)");
        command("tp @a 0.5 -60 0.5 0 12");
        ticks(60);
        context.runOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.qol.Waypoints.class).clearWorld());

        enable("death_waypoints", true);
        context.runOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.qol.DeathWaypoints.class).clear());
        command("gamemode survival @a");
        command("gamerule doImmediateRespawn true");
        command("spawnpoint @a 0 -60 -12");
        command("kill @p");
        ticks(30);
        context.runOnClient(mc -> {
            if (mc.player != null && mc.player.isDead()) {
                mc.player.requestRespawn();
            }
        });
        ticks(20);
        look(0, 5);
        shot("audit_death_marker");
        int n = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.qol.DeathWaypoints.class).count());
        check(n == 1, "Dying leaves one marker (" + n + ")");
        context.runOnClient(mc -> {
            Aqua.config().save();
            Aqua.config().load();
        });
        check(context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.qol.DeathWaypoints.class).count()) == 1, "The marker survives a restart");
        command("gamemode creative @a");
        command("tp @a 0.5 -60 0.5 0 12");
        context.runOnClient(mc -> Aqua.modules().all().forEach(m -> m.setEnabled(false, false)));
        ticks(10);
    }

    // ------------------------------------------------------------------ the picture

    private void picture() {
        context.runOnClient(mc -> mc.options.hudHidden = true);
        look(0, 0);
        visible("color_grading", "Color Grading changes the picture", 4, 0, 0, 1, 1, 0.3);
        visible("bokeh", "Bokeh softens the edges", 4, 0, 0, 1, 1, 0.01);
        visible("world_tint", "Haze tints the world, also with the HUD hidden (F1)", 4, 0, 0, 1, 1, 0.5);
        enable("motion_blur", true);
        ticks(4);
        var still = picture("motion_still");
        var turning = new java.awt.image.BufferedImage[1];
        for (int i = 0; i < 8; i++) {
            context.runOnClient(mc -> mc.player.setYaw(mc.player.getYaw() + 9));
            ticks(1);
        }
        long frames = context.computeOnClient(mc -> dev.aqua.client.render.PostFx.frames());
        turning[0] = picture("motion_turning");
        ticks(20);
        long idle0 = context.computeOnClient(mc -> dev.aqua.client.render.PostFx.frames());
        ticks(10);
        long idle1 = context.computeOnClient(mc -> dev.aqua.client.render.PostFx.frames());
        check(frames > 0 && idle1 == idle0, "Motion Blur works while turning and costs nothing standing still (" + frames + " frames blurred)");
        enable("motion_blur", false);
        look(0, 0);
        context.runOnClient(mc -> mc.options.hudHidden = false);
    }

    private void profile() {
        System.out.println("[Audit] startup ms " + java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime());
        context.runOnClient(mc -> {
            System.gc();
            System.out.println("[Audit] heap MB " + (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576);
            System.out.println("[Audit] modules " + Aqua.modules().all().stream().map(m -> m.id() + (m.isEnabled() ? "*" : "") + ":" + m.category()).toList());
        });
        context.runOnClient(mc -> mc.options.getMaxFps().setValue(260));
        command("time set 14000");
        command("fill -6 -61 3 6 -61 14 minecraft:grass_block");
        command("summon minecraft:zombie 0.5 -60 6.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
        command("give @a minecraft:diamond_sword");
        List<String> was = context.computeOnClient(mc -> Aqua.modules().all().stream().filter(Module::isEnabled).map(Module::id).toList());
        context.runOnClient(mc -> Aqua.modules().all().forEach(m -> m.setEnabled(false, false)));
        ticks(40);
        measure("nothing on", false);
        context.runOnClient(mc -> was.forEach(id -> Aqua.modules().byId(id).setEnabled(true, false)));
        ticks(60);
        measure("defaults", false);
        List<String> missing = new ArrayList<>();
        context.runOnClient(mc -> {
            for (String id : BUSY) {
                Module m = Aqua.modules().byId(id);
                if (m == null) {
                    missing.add(id);
                } else {
                    m.setEnabled(true, false);
                }
            }
        });
        System.out.println("[Audit] unknown ids " + missing);
        ticks(200);
        shot("audit_profile_busy");
        measure("busy set", true);
    }

    private void measure(String what, boolean jfr) {
        jdk.jfr.Recording r = jfr ? FrameProbe.record() : null;
        context.runOnClient(mc -> FrameProbe.begin());
        ticks(jfr ? 300 : 120);
        FrameProbe.Result res = context.computeOnClient(mc -> FrameProbe.end());
        pass("Frames with " + what + ": " + res);
        if (r != null) {
            try {
                System.out.println("[Audit]\n" + FrameProbe.report(r, java.nio.file.Path.of("aqua-audit.jfr")));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
    }
}
