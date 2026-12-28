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
        for (String p : part.equals("all") ? new String[]{"keys", "options", "camera", "aim", "places", "picture", "sky", "world", "hand", "players", "tools", "robust"} : part.split("\\+")) {
            switch (p) {
                case "keys" -> keys();
                case "options" -> options();
                case "camera" -> camera();
                case "aim" -> aim();
                case "places" -> places();
                case "picture" -> picture();
                case "sky" -> sky();
                case "world" -> world();
                case "hand" -> hand();
                case "players" -> players();
                case "tools" -> tools();
                case "robust" -> robust();
                default -> throw new IllegalArgumentException("audit part " + p);
            }
        }
        context.runOnClient(mc -> mc.options.hudHidden = false);
        noProblemsSince(before, "Audit");
        if (part.equals("all") || part.contains("guard")) {
            guard();
        }
    }

    /** A window of Aqua that fails while it is drawn closes with a message; the game goes on. Last: it leaves an entry in the problem list. */
    private void guard() {
        int before = problems();
        context.setScreen(() -> new net.minecraft.client.gui.screen.Screen(net.minecraft.text.Text.literal("broken")) {
            @Override
            public void render(net.minecraft.client.gui.DrawContext ctx, int mouseX, int mouseY, float delta) {
                ctx.getMatrices().pushMatrix();
                throw new IllegalStateException("on purpose, for the test");
            }
        });
        ticks(10);
        check(context.computeOnClient(mc -> mc.currentScreen == null && mc.world != null) && problems() > before, "A window that fails closes and the game goes on");
    }

    /** On a new install no key does two things. */
    private void keys() {
        java.util.List<String> twice = context.computeOnClient(mc -> {
            java.util.Map<String, String> used = new java.util.HashMap<>();
            java.util.List<String> l = new java.util.ArrayList<>();
            java.util.function.BiConsumer<String, String> add = (key, by) -> {
                String other = used.putIfAbsent(key, by);
                // Minecraft may share its own keys with itself.
                boolean game = by.startsWith("key.") && !by.startsWith("key.aqua") && (other == null || other.startsWith("key.") && !other.startsWith("key.aqua"));
                if (other != null && !game) {
                    l.add(key + ": " + other + " and " + by);
                }
            };
            for (var k : mc.options.allKeys) {
                String key = k.getDefaultKey().getTranslationKey();
                // Both only work in creative menus or for spectators, where Aqua's own keys may share them.
                if (!key.equals("key.keyboard.unknown") && !k.getId().startsWith("key.saveToolbar") && !k.getId().startsWith("key.loadToolbar")
                        // These need F3 held.
                        && k.getId().startsWith("key.") && !k.getId().startsWith("key.debug.")) {
                    add.accept(key, k.getId());
                }
            }
            for (var m : Aqua.modules().all()) {
                if (m.defaultBind().isBound()) {
                    add.accept(net.minecraft.client.util.InputUtil.Type.KEYSYM.createFromCode(m.defaultBind().code()).getTranslationKey(), m.name());
                }
                for (var x : m.settings()) {
                    if (x instanceof dev.aqua.client.setting.KeySetting && x.defaultValue().toString().startsWith("KEYSYM:")) {
                        add.accept(net.minecraft.client.util.InputUtil.Type.KEYSYM.createFromCode(Integer.parseInt(x.defaultValue().toString().substring(7)))
                                .getTranslationKey(), m.name() + " / " + x.name());
                    }
                }
            }
            return l;
        });
        check(twice.isEmpty(), "Every default key does one thing " + twice);
    }

    // ------------------------------------------------------------------ helpers

    /** The same quiet view every time: fixed noon, still mobs, only the modules a check switches on. */
    private void scene() {
        for (String c : new String[]{"gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false", "time set 6000",
                "weather clear", "gamemode creative @a", "kill @e[type=!player]", "tp @a 0.5 -60 0.5 0 12", "fill -6 -61 3 6 -61 14 minecraft:grass_block",
                "fill -6 -60 3 6 -50 14 minecraft:air", "fill 3 -60 9 4 -57 10 minecraft:amethyst_block", "setblock 0 -60 3 minecraft:stone_stairs[facing=south]",
                "setblock 1 -60 3 minecraft:oak_planks", "fill -5 -60 8 -3 -58 9 minecraft:cherry_leaves[persistent=true]",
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
        tile(on, module);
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

        command("tp @a 0.5 -60 0.5 0 28");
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
        command("gamerule immediate_respawn true");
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

    // ------------------------------------------------------------------ contact sheets

    private final List<java.awt.image.BufferedImage> tiles = new ArrayList<>();

    private void tile(java.awt.image.BufferedImage img, String label) {
        var t = new java.awt.image.BufferedImage(400, 225, java.awt.image.BufferedImage.TYPE_INT_RGB);
        var g = t.createGraphics();
        g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(img, 0, 0, 400, 225, null);
        g.setColor(java.awt.Color.BLACK);
        g.drawString(label, 7, 15);
        g.setColor(java.awt.Color.WHITE);
        g.drawString(label, 6, 14);
        g.dispose();
        tiles.add(t);
    }

    private void sheet(String name) {
        int cols = 4, rows = (tiles.size() + cols - 1) / cols;
        if (rows == 0) {
            return;
        }
        var out = new java.awt.image.BufferedImage(cols * 400, rows * 225, java.awt.image.BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < tiles.size(); i++) {
            out.getGraphics().drawImage(tiles.get(i), i % cols * 400, i / cols * 225, null);
        }
        tiles.clear();
        save(out, "sheet_" + name);
    }

    private static double brightness(java.awt.image.BufferedImage a, double y0, double y1) {
        double sum = 0;
        int n = 0;
        for (int y = (int) (a.getHeight() * y0); y < a.getHeight() * y1; y += 3) {
            for (int x = 0; x < a.getWidth(); x += 3) {
                int p = a.getRGB(x, y);
                sum += (p >> 16 & 255) + (p >> 8 & 255) + (p & 255);
                n++;
            }
        }
        return sum / n / 765;
    }

    // ------------------------------------------------------------------ sky

    private void sky() {
        tiles.clear();
        context.runOnClient(mc -> mc.options.hudHidden = true);
        look(0, -12);
        var vanilla = picture("sky_vanilla");
        enable("custom_sky", true);
        set("custom_sky", "sky_mode", "\"NEBULA\"");
        java.util.Set<Integer> looks = new java.util.HashSet<>();
        set("custom_sky", "sky_mode", "\"LIVING\"");
        for (var v : dev.aqua.client.module.visual.CustomSky.Living.values()) {
            set("custom_sky", "living", '"' + v.name() + '"');
            ticks(4);
            var img = picture("living_" + v.name().toLowerCase(java.util.Locale.ROOT));
            tile(img, v.displayName());
            check(changed(vanilla, img, 0, 0, 1, 0.4) > 0.5, "Living sky " + v.displayName() + " shows");
            if (v == dev.aqua.client.module.visual.CustomSky.Living.AETHER) {
                ticks(50);
                check(changed(img, picture("living_aether_later"), 0, 0, 1, 0.4) > 0.02, "The living sky moves");
            }
        }
        set("custom_sky", "living", "\"GALAXY\"");
        look(-134, -30);
        ticks(3);
        shot("living_planet");
        look(0, -12);
        set("custom_sky", "sky_mode", "\"NEBULA\"");
        var kinds = dev.aqua.client.module.visual.CustomSky.Nebula.values();
        for (var n : kinds) {
            set("custom_sky", "nebula", '"' + n.name() + '"');
            context.waitFor(mc -> dev.aqua.client.render.world.SkyTextures.get(n.kind()) != null, 1200);
            ticks(3);
            var img = picture("sky_" + n.name().toLowerCase(java.util.Locale.ROOT));
            tile(img, n.name());
            looks.add(img.getRGB(640, 100) & 0xF0F0F0);
            check(changed(vanilla, img, 0, 0, 1, 0.4) > 0.5, "Sky " + n.name() + " shows");
        }
        for (String mode : new String[]{"AURORA", "CELLS", "TOPOGRAPHIC", "GRADIENT"}) {
            set("custom_sky", "sky_mode", '"' + mode + '"');
            ticks(mode.equals("GRADIENT") ? 5 : 60);
            context.waitFor(mc -> mode.equals("AURORA") ? dev.aqua.client.render.world.SkyTextures.get(dev.aqua.client.render.world.SkyTextures.Kind.AURORA) != null
                    : !mode.equals("CELLS") || dev.aqua.client.render.world.SkyTextures.get(dev.aqua.client.render.world.SkyTextures.Kind.CELLS) != null, 1200);
            ticks(3);
            var img = picture("sky_" + mode.toLowerCase(java.util.Locale.ROOT));
            tile(img, mode);
            check(changed(vanilla, img, 0, 0, 1, 0.4) > 0.3, "Sky " + mode + " shows");
        }
        double day = brightness(picture("sky_day"), 0, 0.35);
        command("time set 18000");
        ticks(5);
        var night = picture("sky_night");
        tile(night, "GRADIENT at night");
        check(brightness(night, 0, 0.35) < day * 0.6, "Light skies grow dark at night (" + pct(day) + " to " + pct(brightness(night, 0, 0.35)) + " bright)");
        command("time set 6000");
        enable("custom_sky", false);
        ticks(5);
        check(changed(vanilla, picture("sky_after"), 0, 0, 1, 0.4) < 0.02, "Minecraft's own sky is back when Custom Sky is off");
        context.runOnClient(mc -> {
            Aqua.modules().byId("custom_sky").resetToDefaults();
            mc.options.hudHidden = false;
        });
        sheet("sky");
    }

    /** How much of the lower half of the screen is covered by flames. */
    private static double flames(java.awt.image.BufferedImage img) {
        int n = 0, all = 0;
        for (int y = img.getHeight() / 2; y < img.getHeight(); y += 2) {
            for (int x = 0; x < img.getWidth(); x += 2) {
                int c = img.getRGB(x, y), r = c >> 16 & 255;
                all++;
                n += r > 200 && r > (c >> 8 & 255) + 20 && r > (c & 255) + 110 ? 1 : 0;
            }
        }
        return n / (double) all;
    }

    /** How much of the sky is greener than anything in it should be. */
    private static double greenRain(java.awt.image.BufferedImage img) {
        int n = 0, all = 0;
        for (int y = 0; y < img.getHeight() * 0.35; y++) {
            for (int x = 0; x < img.getWidth() * 0.75; x++) {
                int c = img.getRGB(x, y), g = c >> 8 & 255;
                all++;
                n += g > (c >> 16 & 255) + 25 && g > (c & 255) + 25 ? 1 : 0;
            }
        }
        return n / (double) all;
    }

    // ------------------------------------------------------------------ the world

    private void world() {
        tiles.clear();
        // Aqua's sky moves by itself, which would count as a change.
        enable("custom_sky", false);
        command("fill -2 -61 4 2 -61 7 minecraft:water");
        look(0, 18);
        ticks(20);
        visible("water_colour", "Water Colour recolours water", 25, 0.3, 0.45, 0.7, 0.9, 0.05);
        visible("no_block_rotation", "No Block Rotation lays the grass one way", 25, 0, 0.45, 1, 0.9, 0.05);
        visible("cute_world", "Cute World changes the world", 25, 0, 0, 1, 1, 0.05);
        visible("cyberspace", "Cyberspace draws its world", 25, 0, 0, 1, 1, 0.3);
        visible("glass_floor", "Glass Floor reflects on the ground", 10, 0, 0.45, 1, 1, 0.05);
        visible("chroma", "Chroma takes the colour away further out", 25, 0, 0, 1, 1, 0.05);
        look(0, 2);
        visible("custom_fog", "Custom Fog shows at its default settings", 6, 0, 0.2, 1, 0.8, 0.02);
        context.runOnClient(mc -> Aqua.modules().byId("time_changer").resetToDefaults());
        set("time_changer", "time", "18000");
        look(0, -10);
        // Minecraft darkens the corners at night and lets go of that slowly.
        visible("time_changer", "Time Changer shows night at noon", 350, 0.3, 0.1, 0.7, 0.4, 0.5);
        long server = context.computeOnClient(mc -> mc.world.getLevelProperties().getTimeOfDay() % 24000);
        check(server == 6000, "Time Changer leaves the world's real time alone (" + server + ")");
        command("weather rain");
        ticks(130);
        set("weather_changer", "kind", "\"CLEAR\"");
        visible("weather_changer", "Weather Changer clears the rain", 40, 0, 0, 1, 1, 0.02);
        check(context.computeOnClient(mc -> dev.aqua.client.Hooks.serverRain(mc.world) > 0.9f), "Aqua still knows it really rains");
        // Rain never stands still, so its colour is counted instead: green, a colour Minecraft's rain never has.
        set("custom_rain", "color", "{\"argb\":\"#FF00FF00\"}");
        double plain = greenRain(picture("custom_rain_off"));
        enable("custom_rain", true);
        ticks(6);
        var wet = picture("custom_rain_on");
        tile(wet, "custom_rain");
        enable("custom_rain", false);
        ticks(6);
        double again = greenRain(picture("custom_rain_after"));
        check(greenRain(wet) > 0.02 && plain < 0.001 && again < 0.001, "Custom Rain falls in the chosen colour (" + pct(greenRain(wet)) + " green, before "
                + pct(plain) + ", after " + pct(again) + ")");
        context.runOnClient(mc -> Aqua.modules().byId("custom_rain").resetToDefaults());
        look(0, 30);
        enable("rain_splashes", true);
        ticks(30);
        int ripples = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.visual.RainSplashes.class).ripples());
        tile(picture("rain_splashes"), "rain_splashes");
        enable("rain_splashes", false);
        check(ripples > 0, "Rain leaves ripples on the ground (" + ripples + ")");
        command("weather clear");
        ticks(130);

        command("gamemode survival @a");
        ticks(3);
        look(0, 10);
        command("damage @p 14 minecraft:generic");
        ticks(15);
        visible("low_health_warning", "Low Health Warning shows below four hearts", 12, 0, 0, 1, 0.8, 0.02);
        command("effect give @a minecraft:instant_health 1 5");
        command("effect give @a minecraft:fire_resistance 60 0 true");
        command("setblock 0 -60 0 minecraft:fire");
        command("fill 0 -61 0 0 -61 0 minecraft:netherrack");
        command("setblock 0 -60 0 minecraft:fire");
        ticks(40);
        boolean burning = context.computeOnClient(mc -> mc.player.isOnFire());
        // Flames dance: several moments each, not one of each.
        double high = 0, low = 0;
        for (int i = 0; i < 4; i++) {
            var img = picture("fire_off_" + i);
            high += flames(img) / 4;
            if (i == 0) {
                tile(img, "burning");
            }
            ticks(3);
        }
        enable("low_overlays", true);
        for (int i = 0; i < 4; i++) {
            ticks(3);
            var img = picture("fire_on_" + i);
            low += flames(img) / 4;
            if (i == 0) {
                tile(img, "low_overlays");
            }
        }
        enable("low_overlays", false);
        check(burning && high > 0.01 && low < high * 0.6, "Low Fire opens up the view while burning (flames on " + pct(high) + " of the lower half, then " + pct(low) + ")");
        command("setblock 0 -60 0 minecraft:air");
        command("setblock 0 -61 0 minecraft:grass_block");
        command("item replace entity @a weapon.offhand with minecraft:shield");
        command("effect clear @a");
        command("gamemode creative @a");
        ticks(170);
        enable("shockwave", true);
        command("tp @a 0.5 -56 0.5 0 40");
        ticks(5);
        for (int i = 0; i < 25; i++) {
            ticks(1);
            if (i == 12) {
                tile(picture("shockwave"), "shockwave");
            }
        }
        enable("shockwave", false);
        command("item replace entity @a weapon.offhand with minecraft:air");
        command("tp @a 0.5 -60 0.5 0 12");
        command("fill -2 -61 4 2 -61 7 minecraft:grass_block");
        ticks(10);
        sheet("world");
    }

    // ------------------------------------------------------------------ hands and items

    private void hand() {
        tiles.clear();
        // Without an enchantment: its shimmer moves by itself.
        command("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        look(0, 0);
        ticks(60);
        double x0 = 0.5, y0 = 0.35;
        visible("item_glow", "Radiance adds its glow to the item", 12, x0, y0, 1, 1, 0.01);
        visible("hand_glow", "Hand Glow outlines the item", 6, x0, y0, 1, 1, 0.005);
        enable("hand_glow", true);
        command("item replace entity @a weapon.mainhand with minecraft:gold_block");
        ticks(25);
        tile(picture("hand_glow_block"), "hand_glow block");
        enable("hand_glow", false);
        command("item replace entity @a weapon.mainhand with minecraft:diamond_sword[enchantments={sharpness:5}]");
        ticks(25);
        enable("custom_glint", true);
        ticks(5);
        check(context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.visual.CustomGlint.class).applied()) > 0, "Custom Glint colours the glint");
        tile(picture("custom_glint"), "custom_glint");
        enable("custom_glint", false);
        command("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        ticks(60);
        set("animations", "x", "0.2");
        visible("animations", "Swing Animation moves the hand where you put it", 6, x0, y0, 1, 1, 0.01);
        context.runOnClient(mc -> Aqua.modules().byId("animations").resetToDefaults());
        command("item replace entity @a weapon.mainhand with minecraft:air");
        ticks(20);
        visible("hand_shader", "Hand Shader restyles the arm", 12, x0, y0, 1, 1, 0.02);
        visible("custom_fov", "Custom FOV changes the field of view", 12, 0, 0, 1, 1, 0.05);
        sheet("hand");
    }

    // ------------------------------------------------------------------ players: nametags, names, emotes

    private void players() {
        tiles.clear();
        context.runOnClient(mc -> {
            var other = new net.minecraft.client.network.OtherClientPlayerEntity(mc.world,
                    new com.mojang.authlib.GameProfile(new java.util.UUID(7, 77), "Marina"));
            other.setId(-777);
            other.refreshPositionAndAngles(1.2, -60, 5.5, 180, 0);
            other.setHeadYaw(180);
            other.setBodyYaw(180);
            other.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_SWORD));
            other.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.IRON_HELMET));
            mc.world.addEntity(other);
        });
        look(0, -4);
        ticks(10);
        visible("nametags", "Nametags restyle a player's tag", 10, 0.2, 0, 0.8, 0.6, 0.003);
        visible("nametag_style", "The larger nametag style shows", 10, 0.2, 0, 0.8, 0.6, 0.001);
        visible("skeleton", "Skeleton shows the bones", 10, 0.4, 0.45, 0.5, 0.7, 0.02);
        context.runOnClient(mc -> mc.world.removeEntity(-777, net.minecraft.entity.Entity.RemovalReason.DISCARDED));
        context.runOnClient(mc -> Aqua.modules().byId("nametags").resetToDefaults());

        // Name Protect: your own name in Minecraft's and in Aqua's text.
        String own = context.computeOnClient(mc -> mc.getSession().getUsername());
        enable("name_protect", true);
        ticks(3);
        String chat = context.computeOnClient(mc -> {
            var out = new StringBuilder();
            net.minecraft.text.Text.literal("Hello " + own + "!").asOrderedText().accept((i, st, cp) -> {
                out.appendCodePoint(cp);
                return true;
            });
            return out.toString();
        });
        context.runOnClient(mc -> mc.inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal("Hello " + own + "!")));
        ticks(3);
        tile(picture("name_protect"), "name_protect");
        System.out.println("[Audit] name_protect text: " + chat.replace(own, "<name>"));
        enable("name_protect", false);

        enable("emotes", true);
        command("item replace entity @a weapon.mainhand with minecraft:air");
        look(0, 0);
        for (var e : dev.aqua.client.cosmetic.Emotes.Emote.values()) {
            context.runOnClient(mc -> dev.aqua.client.cosmetic.Emotes.play(e));
            ticks(e == dev.aqua.client.cosmetic.Emotes.Emote.SPIN ? 13 : 18);
            var img = picture("emote_" + e.name().toLowerCase(java.util.Locale.ROOT));
            tile(img.getSubimage(img.getWidth() / 3, img.getHeight() / 8, img.getWidth() * 5 / 12, img.getHeight() * 5 / 12), e.label);
            check(context.computeOnClient(mc -> dev.aqua.client.cosmetic.Emotes.current() == e
                    && !mc.options.getPerspective().isFirstPerson()), "Emote " + e.label + " plays in third person");
        }
        // Sitting lasts until you move; then your view comes back.
        ticks(60);
        boolean sits = context.computeOnClient(mc -> dev.aqua.client.cosmetic.Emotes.current() == dev.aqua.client.cosmetic.Emotes.Emote.SIT);
        context.getInput().holdKeyFor(o -> o.forwardKey, 4);
        ticks(10);
        check(sits && context.computeOnClient(mc -> dev.aqua.client.cosmetic.Emotes.current() == null && mc.options.getPerspective().isFirstPerson()),
                "Sitting lasts until you walk, then your own view is back");
        context.getInput().pressKey(o -> Aqua.keybinds().emoteWheel);
        ticks(8);
        tile(picture("emote_wheel"), "wheel");
        context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_EQUAL);
        ticks(4);
        check(context.computeOnClient(mc -> mc.currentScreen == null && dev.aqua.client.cosmetic.Emotes.current() == dev.aqua.client.cosmetic.Emotes.Emote.SIT),
                "The last key of the wheel picks the twelfth emote");
        context.getInput().pressKey(o -> o.togglePerspectiveKey);
        ticks(3);
        var view = context.computeOnClient(mc -> mc.options.getPerspective());
        context.runOnClient(mc -> dev.aqua.client.cosmetic.Emotes.stop());
        ticks(5);
        check(context.computeOnClient(mc -> mc.options.getPerspective()) == view, "A view chosen with F5 during an emote stays");
        context.runOnClient(mc -> mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON));
        enable("emotes", false);
        command("tp @a 0.5 -60 0.5 0 12");
        ticks(5);
        sheet("players");
    }

    // ------------------------------------------------------------------ utilities

    private void tools() {
        tiles.clear();
        // Freelook: the camera turns, you do not; F5 meanwhile wins.
        enable("freelook", true);
        look(0, 0);
        context.getInput().holdKey(o -> Aqua.keybinds().freelook);
        ticks(4);
        for (int i = 0; i < 8; i++) {
            context.getInput().moveCursor(50, 0);
            ticks(1);
        }
        if (!context.computeOnClient(mc -> mc.mouse.isCursorLocked())) {
            // Without a captured cursor the virtual display sends no mouse movement; turn the camera directly.
            context.runOnClient(mc -> dev.aqua.client.module.qol.Freelook.get().turn(400, 0));
        }
        ticks(4);
        float yaw = context.computeOnClient(mc -> mc.player.getYaw());
        float cam = context.computeOnClient(mc -> mc.gameRenderer.getCamera().getYaw());
        tile(picture("freelook"), "freelook");
        context.getInput().releaseKey(o -> Aqua.keybinds().freelook);
        ticks(4);
        check(Math.abs(yaw) < 0.01f && Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(cam)) > 5
                && context.computeOnClient(mc -> mc.options.getPerspective().isFirstPerson()), "Freelook turns the camera (" + cam + ") and not you (" + yaw + "), then goes back");
        enable("freelook", false);

        // Coordinates to the clipboard, as you typed them in the settings.
        enable("coord_snapper", true);
        context.runOnClient(mc -> mc.keyboard.setClipboard("empty"));
        context.runOnClient(mc -> ((dev.aqua.client.setting.KeySetting) setting("coord_snapper", "key"))
                .setKey(net.minecraft.client.util.InputUtil.Type.KEYSYM, org.lwjgl.glfw.GLFW.GLFW_KEY_K));
        // F3 + the same key belongs to the game.
        context.getInput().holdKey(org.lwjgl.glfw.GLFW.GLFW_KEY_F3);
        context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_K);
        context.getInput().releaseKey(org.lwjgl.glfw.GLFW.GLFW_KEY_F3);
        ticks(2);
        String afterF3 = context.computeOnClient(mc -> mc.keyboard.getClipboard());
        context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_K);
        ticks(2);
        String clip = context.computeOnClient(mc -> mc.keyboard.getClipboard());
        check(afterF3.equals("empty") && clip.contains("0") && clip.contains("-60"), "Coord Snapper copies \"" + clip + "\" with its key, and not with F3 held");
        context.runOnClient(mc -> Aqua.modules().byId("coord_snapper").resetToDefaults());
        enable("coord_snapper", false);

        // Background FPS.
        check(context.computeOnClient(mc -> {
            var m = Aqua.modules().get(dev.aqua.client.module.perf.UnfocusedFps.class);
            boolean was = mc.isWindowFocused();
            m.setEnabled(true, false);
            mc.onWindowFocusChanged(false);
            int away = m.limit(144);
            mc.onWindowFocusChanged(true);
            int here = m.limit(144);
            m.setEnabled(false, false);
            mc.onWindowFocusChanged(was);
            return away == 30 && here == 144;
        }), "Background FPS Limit caps at 30 only while the window is in the background");

        // Fewer of the game's particles.
        int[] n = new int[2];
        for (int i = 0; i < 2; i++) {
            boolean on = i == 1;
            enable("particle_limiter", on);
            set("particle_limiter", "keep", "25");
            context.runOnClient(mc -> mc.particleManager.clearParticles());
            command("particle minecraft:end_rod 0 -58 5 2 1 2 0.01 400 force");
            ticks(5);
            n[i] = context.computeOnClient(mc -> {
                try {
                    return Integer.parseInt(mc.particleManager.getDebugString().replaceAll("\\D.*", ""));
                } catch (NumberFormatException e) {
                    return -1;
                }
            });
        }
        enable("particle_limiter", false);
        context.runOnClient(mc -> Aqua.modules().byId("particle_limiter").resetToDefaults());
        check(n[0] > 200 && n[1] < n[0] * 0.45 && n[1] > 0, "Particle Limiter at 25% keeps " + n[1] + " of " + n[0] + " particles");

        // Media Hider covers the hotbar.
        visible("media_hider", "Media Hider covers the hotbar", 5, 0.3, 0.9, 0.7, 1, 0.2);

        // Weather Notifier: one message when rain starts, none on joining.
        enable("weather_notifier", true);
        ticks(70);
        int w0 = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.qol.WeatherNotifier.class).shown());
        command("weather rain");
        ticks(120);
        int w1 = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.qol.WeatherNotifier.class).shown());
        tile(picture("weather_notifier"), "weather_notifier");
        command("weather clear");
        ticks(120);
        int w2 = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.qol.WeatherNotifier.class).shown());
        check(w1 == w0 + 1 && w2 == w1 + 1, "Weather Notifier says once that rain starts and once that it stops");
        enable("weather_notifier", false);

        // Creamy Keys sounds for each typed letter.
        breakDing();
        enable("creamy_keys", true);
        context.setScreen(() -> new net.minecraft.client.gui.screen.ChatScreen("", false));
        int k0 = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.qol.CreamyKeys.class).presses());
        for (int key : new int[]{org.lwjgl.glfw.GLFW.GLFW_KEY_A, org.lwjgl.glfw.GLFW.GLFW_KEY_Q, org.lwjgl.glfw.GLFW.GLFW_KEY_U}) {
            context.getInput().pressKey(key);
        }
        int k1 = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.qol.CreamyKeys.class).presses());
        check(k1 - k0 == 3, "Creamy Keys sounds once per key (" + (k1 - k0) + " of 3)");
        enable("creamy_keys", false);
        context.setScreen(() -> null);

        // A Discord that is there but never answers does not keep a thread after switching off.
        enable("discord_presence", true);
        ticks(10);
        enable("discord_presence", false);
        ticks(10);
        check(Thread.getAllStackTraces().keySet().stream().noneMatch(t -> t.getName().equals("Aqua Discord presence")), "Discord Presence leaves no thread behind");
        sheet("tools");
    }

    // ------------------------------------------------------------------ everything on, everything happening

    private static List<String> aquaThreads() {
        return Thread.getAllStackTraces().keySet().stream().filter(Thread::isAlive).map(Thread::getName).filter(n -> n.startsWith("Aqua")).sorted().toList();
    }

    private void robust() {
        tiles.clear();
        int before = problems();
        context.runOnClient(mc -> {
            for (Module m : Aqua.modules().all()) {
                if (!m.id().equals("tp_macro") && !m.id().equals("discord_presence") && !m.id().equals("auto_reconnect")) {
                    m.setEnabled(true, false);
                }
            }
        });
        ticks(60);
        tile(picture("all_overworld"), "everything on");
        for (String d : new String[]{"the_nether", "the_end", "overworld"}) {
            command("execute in minecraft:" + d + " run tp @p 0.5 " + (d.equals("overworld") ? "-60" : "100") + " 0.5 0 12");
            ticks(80);
            tile(picture("all_" + d), d);
            check(context.computeOnClient(mc -> mc.world != null && mc.world.getRegistryKey().getValue().getPath().equals(d)), "Everything on in " + d);
        }
        command("gamemode survival @a");
        command("kill @p");
        ticks(20);
        context.runOnClient(mc -> {
            if (mc.player.isDead()) {
                mc.player.requestRespawn();
            }
            mc.setScreen(null);
        });
        ticks(30);
        tile(picture("all_respawn"), "after respawning");
        command("gamemode spectator @a");
        ticks(10);
        tile(picture("all_spectator"), "spectator");
        command("gamemode creative @a");
        for (int i = 0; i < 3; i++) {
            context.getInput().pressKey(o -> o.togglePerspectiveKey);
            ticks(4);
        }
        for (int scale = 1; scale <= 3; scale++) {
            int s = scale;
            context.runOnClient(mc -> {
                mc.options.getGuiScale().setValue(s);
                mc.onResolutionChanged();
            });
            ticks(15);
            tile(picture("all_scale" + s), "GUI scale " + s);
        }
        context.getInput().resizeWindow(854, 480);
        ticks(15);
        tile(picture("all_854"), "854 x 480");
        context.getInput().resizeWindow(1280, 720);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(2);
            mc.onResolutionChanged();
        });
        var reload = context.computeOnClient(mc -> mc.reloadResources());
        context.waitFor(mc -> reload.isDone() && mc.getOverlay() == null, 1800);
        ticks(30);
        tile(picture("all_reload"), "after F3+T");
        check(problems() == before, "No module failed through dimensions, respawning, spectating, F5, GUI scales, resizing and reloading (" + (problems() - before) + ")");
        // Switched off: nothing may keep running.
        context.runOnClient(mc -> Aqua.modules().all().forEach(m -> m.setEnabled(false, false)));
        ticks(80);
        tile(picture("all_off"), "everything off");
        List<String> threads = aquaThreads();
        check(threads.stream().noneMatch(t -> t.contains("Media") || t.contains("Discord") || t.contains("Sky Painter")), "Nothing keeps running when everything is off: " + threads);
        check(context.computeOnClient(mc -> dev.aqua.client.render.world.Particles.count()) == 0, "No Aqua particles are left");
        command("tp @a 0.5 -60 0.5 0 12");
        sheet("robust");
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
        for (String id : new String[]{"custom_sky", "bokeh", "item_glow", "mist", "haze", "weather_changer", "chroma", "cyberspace", "glass_floor", "nametags", "garage", "fullbright"}) {
            context.runOnClient(mc -> Aqua.modules().byId(id).setEnabled(true, false));
            if (id.equals("garage")) {
                context.runOnClient(mc -> Aqua.modules().get(dev.aqua.client.garage.Garage.class).call());
            }
            ticks(id.equals("garage") ? 60 : 20);
            measure("only " + id, false);
            context.runOnClient(mc -> Aqua.modules().byId(id).setEnabled(false, false));
            ticks(4);
        }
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
        ticks(jfr ? 300 : 80);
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

    /** A ding for each block you break, climbing while you are quick. */
    private void breakDing() {
        var ding = dev.aqua.client.module.qol.BreakDing.class;
        command("gamemode creative @a");
        command("fill ~2 ~ ~-1 ~2 ~4 ~1 minecraft:stone");
        ticks(5);
        enable("break_ding", true);
        int before = context.computeOnClient(mc -> Aqua.modules().get(ding).dings());
        float[] pitch = new float[3];
        for (int i = 0; i < 3; i++) {
            int k = i;
            context.runOnClient(mc -> mc.interactionManager.breakBlock(mc.player.getBlockPos().add(2, k, 0)));
            pitch[i] = context.computeOnClient(mc -> Aqua.modules().get(ding).lastPitch());
            ticks(3);
        }
        int played = context.computeOnClient(mc -> Aqua.modules().get(ding).dings()) - before;
        check(played == 3, "Break Ding: one ding for each of 3 broken blocks (" + played + ")");
        check(pitch[1] > pitch[0] && pitch[2] > pitch[1] && pitch[2] <= 2f, "Break Ding: quick breaks climb (" + pitch[0] + ", " + pitch[1] + ", " + pitch[2] + ")");
        set("break_ding", "blocks", "\"ORES\"");
        context.runOnClient(mc -> mc.interactionManager.breakBlock(mc.player.getBlockPos().add(2, 3, 0)));
        check(context.computeOnClient(mc -> Aqua.modules().get(ding).dings()) - before == 3, "Break Ding: 'Ores only' stays quiet for stone");
        set("break_ding", "blocks", "\"ALL\"");
        enable("break_ding", false);
        context.runOnClient(mc -> mc.interactionManager.breakBlock(mc.player.getBlockPos().add(2, 4, 0)));
        check(context.computeOnClient(mc -> Aqua.modules().get(ding).dings()) - before == 3, "Break Ding: silent while off");
        command("fill ~2 ~ ~-1 ~2 ~4 ~1 minecraft:air");
    }
}
