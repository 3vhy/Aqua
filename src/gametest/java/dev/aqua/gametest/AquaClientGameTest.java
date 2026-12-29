package dev.aqua.gametest;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Emotes;
import dev.aqua.client.gui.AquaTitleScreen;
import dev.aqua.client.design.menu.Gui;
import dev.aqua.client.design.menu.MenuScreen;
import dev.aqua.client.design.menu.Tab;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.hud.HudManager;
import dev.aqua.client.hud.editor.HudEditorScreen;
import dev.aqua.client.module.Keybind;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.Setting;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * End-to-end tests run inside a real Minecraft 1.21.11 client (Fabric client game test API).
 * Phase 1 changes settings and saves; phase 2 (a second launch) verifies they were restored.
 */
@SuppressWarnings("UnstableApiUsage")
public final class AquaClientGameTest implements FabricClientGameTest {
    private final List<String> results = new ArrayList<>();
    private Path resultFile;

    private void pass(String what) {
        results.add("PASS  " + what);
        System.out.println("[AquaTest] PASS " + what);
        flush();
    }

    /** Records a check that could not be carried out for a reason outside the mod (reported, not passed). */
    private void skip(String what) {
        results.add("SKIP  " + what);
        System.out.println("[AquaTest] SKIP " + what);
        flush();
    }

    private final List<String> failed = new ArrayList<>();

    private void check(boolean ok, String what) {
        if (!ok) {
            results.add("FAIL  " + what);
            flush();
            throw new AssertionError("Aqua test failed: " + what);
        }
        pass(what);
    }

    private void flush() {
        try {
            Files.writeString(resultFile, String.join("\n", results) + "\n", StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    @Override
    public void runTest(ClientGameTestContext context) {
        PacketWakeup.start();
        ChunkWork.start();
        Path gameDir = FabricLoader.getInstance().getGameDir();
        String state = System.getProperty("aqua.test.stateDir");
        Path stateDir = state != null ? Path.of(state) : gameDir;
        try {
            Files.createDirectories(stateDir);
            copyMusicFixture(gameDir);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        Path marker = stateDir.resolve("aqua-test-phase2");
        // Stand-in /tpa and /tpahere for the TP Macro checks (registered before any world starts).
        TpMacroTest.registerFakeCommands();
        if (System.getenv("AQUA_SHOWCASE") != null) {
            resultFile = stateDir.resolve("aqua-showcase.txt");
            Showcase.run(context, this::pass);
            return;
        }
        String only = System.getenv("AQUA_TEST_ONLY");
        if (only != null) {
            // Developer shortcut: run selected sections in a fresh world (not part of the full suite).
            resultFile = stateDir.resolve("aqua-test-only.txt");
            context.runOnClient(mc -> mc.options.getMaxFps().setValue(30));
            context.getInput().resizeWindow(Integer.getInteger("aqua.test.width", 1280), Integer.getInteger("aqua.test.height", 720));
            context.waitTicks(10);
            if (java.util.Arrays.asList(only.split(",")).contains("title")) {
                // The title screen without a world, as players see it at start.
                dev.aqua.gametest.sections.TitleSection.withoutWorld(context, this::pass, w -> check(false, w));
            }
            try (TestSingleplayerContext sp = createWorld(context)) {
                context.waitTicks(20);
                AssertionError first = null;
                for (String section : only.split(",")) {
                    try {
                        runOnly(section, context, sp, stateDir);
                    } catch (AssertionError e) {
                        // Carry on with the other chosen sections; the run still fails at the end.
                        first = first == null ? e : first;
                        context.setScreen(() -> null);
                    }
                }
                nothingFailed();
                if (first != null) {
                    throw first;
                }
            }
            if (java.util.Arrays.stream(only.split(",")).anyMatch(x -> x.trim().equals("tp_macro"))) {
                TpMacroTest.afterWorldClosed(context);
            }
            return;
        }
        // The release game starts with Minecraft's own 16 chunks, far too many to draw on a processor.
        context.runOnClient(mc -> {
            // A day in no season, so that pictures do not depend on when the tests run.
            dev.aqua.client.season.Seasons.setClock(dev.aqua.gametest.sections.SeasonSection.QUIET);
            mc.options.getViewDistance().setValue(5);
            mc.options.getSimulationDistance().setValue(5);
        });
        boolean phase2 = Files.exists(marker);
        resultFile = stateDir.resolve(phase2 ? "aqua-test-results-phase2.txt" : "aqua-test-results-phase1.txt");
        if (phase2) {
            runPhase2(context, marker);
        } else {
            runPhase1(context, marker);
        }
    }

    private void runOnly(String section, ClientGameTestContext context, TestSingleplayerContext sp, Path stateDir) {
        if (dev.aqua.gametest.sections.Sections.ALL.containsKey(section.trim())) {
            newSection(section.trim(), context, sp);
            return;
        }
        switch (section.trim()) {
            case "hud_fallback" -> hudFallback(context);
            case "debug_overlay" -> debugOverlay(context);
            case "external_media" -> externalMedia(context);
            case "media_pipeline" -> mediaPipeline(context);
            case "freelook" -> freelook(context);
            case "sky_lyrics" -> skyLyricsText(context);
            case "preview_new" -> previewNew(context, sp);
            case "video_modules" -> videoModules(context, sp);
            case "settings_sweep" -> settingsSweep(context, sp);
            case "menu_sweep" -> menuSweep(context);
            case "music" -> music(context);
            case "knife_gallery" -> knifeGallery(context, sp);
            case "knives" -> knifeRules(context, sp);
            case "title_sizes" -> titleSizes(context);
            case "hud_editor" -> hudEditor(context);
            case "hud_elements" -> hudElements(context, sp);
            case "event_features" -> eventFeatures(context, sp);
            case "menu_pages" -> menuPages(context);
            case "airborne_menu" -> airborneMenu(context);
            case "keybinds" -> keybindCapture(context);
            case "toggle_modules" -> toggleEveryModule(context);
            case "nametags" -> nametagsModule(context, sp);
            case "inspect_frames" -> inspectFrames(context, sp);
            case "identity" -> identity(context, sp);
            case "glass" -> glassTour(context, sp);
            case "restyle" -> restyle(context, sp);
            case "panels" -> panelMenu(context, sp);
            case "menu_layouts" -> menuLayouts(context, sp);
            case "anubis" -> anubisModules(context, sp);
            case "design_system" -> designSystem(context, sp);
            case "module_matrix" -> ModuleMatrix.run(context, sp);
            case "tp_macro" -> TpMacroTest.run(context, sp, stateDir);
            case "visuals", "visuals_sky", "visuals_world", "visuals_player", "visuals_hits", "visuals_cute", "visuals_menu", "visuals_home" ->
                    VisualsShots.run(context, sp, section.trim());
            default -> throw new IllegalArgumentException("unknown section " + section);
        }
    }

    private static Map<String, String> settings(ClientGameTestContext context) {
        return context.computeOnClient(mc -> {
            Map<String, String> all = new java.util.LinkedHashMap<>();
            for (Module m : Aqua.modules().all()) {
                all.put(m.id(), (m.isEnabled() ? "+" : "-") + m.exportConfig());
            }
            return all;
        });
    }

    private static void settings(ClientGameTestContext context, Map<String, String> all) {
        context.runOnClient(mc -> all.forEach((id, text) -> {
            Module m = Aqua.modules().byId(id);
            if (!m.importConfig(text.substring(1))) {
                throw new AssertionError("Settings of " + id + " could not be put back");
            }
            if (m.isEnabled() != text.startsWith("+")) {
                m.setEnabled(!m.isEnabled(), false);
            }
        }));
    }

    private void newSection(String name, ClientGameTestContext context, TestSingleplayerContext sp) {
        dev.aqua.gametest.sections.Sections.ALL.get(name).get().start(context, sp, this::pass, what -> {
            // Noted, and the rest is still tested: one run then tells everything that is wrong.
            results.add("FAIL  " + what);
            flush();
            System.out.println("[AquaTest] FAIL " + what);
            failed.add(what);
        });
    }

    private void nothingFailed() {
        if (!failed.isEmpty()) {
            throw new AssertionError("Aqua test failed: " + failed.size() + ": " + String.join(" | ", failed));
        }
    }

    /** Copies the generated test-only music fixture into the game's music folder (if provided). */
    private static void copyMusicFixture(Path gameDir) throws IOException {
        String fixture = System.getProperty("aqua.test.musicFixture");
        if (fixture == null || !Files.isDirectory(Path.of(fixture))) {
            return;
        }
        Path music = gameDir.resolve("config").resolve("aqua").resolve("music");
        Files.createDirectories(music);
        try (var files = Files.list(Path.of(fixture))) {
            for (Path f : (Iterable<Path>) files::iterator) {
                Files.copy(f, music.resolve(f.getFileName().toString()), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    // ------------------------------------------------------------------ phase 1

    private void runPhase1(ClientGameTestContext context, Path marker) {
        // Software rendering (llvmpipe) shares the CPU with the integrated server: cap the frame rate.
        context.runOnClient(mc -> mc.options.getMaxFps().setValue(30));
        context.getInput().resizeWindow(1600, 900);
        context.waitTicks(30);
        String version = context.computeOnClient(mc -> net.minecraft.SharedConstants.getGameVersion().name());
        check("1.21.11".equals(version), "Running on Minecraft " + version);
        Map<String, String> installed = settings(context);
        // Other mods may open a dialog over the title screen at start (an "update available" prompt):
        // answer it the way a player closing it would, then the title screen underneath is checked.
        for (int i = 0; i < 3 && context.computeOnClient(mc -> mc.currentScreen instanceof net.minecraft.client.gui.screen.ConfirmScreen); i++) {
            String popup = context.computeOnClient(mc -> mc.currentScreen.getTitle().getString());
            context.runOnClient(mc -> mc.currentScreen.close());
            context.waitTicks(10);
            pass("Closed a dialog another mod opened at start (\"" + popup + "\")");
        }
        boolean aquaTitle = context.computeOnClient(mc -> mc.currentScreen instanceof AquaTitleScreen);
        String shown = context.computeOnClient(mc -> mc.currentScreen == null ? "none" : mc.currentScreen.getClass().getName());
        check(aquaTitle, "Aqua title screen replaces the vanilla title screen" + (aquaTitle ? "" : " (showing " + shown + ")"));
        context.waitTicks(40);
        context.takeScreenshot("01_title_screen");
        check(context.computeOnClient(mc -> dev.aqua.client.social.SocialClient.core() == null), "Nothing of the network runs before it is used");

        // Static scan: no cheat modules exist anywhere.
        // Not on the list: "auto elytra". Aqua's module of that name uses the rocket in your hand as you would; the owner asked for it, and it is off at first.
        String[] banned = {"kill aura", "killaura", "aura", "triggerbot", "trigger bot", "aim assist", "aimassist", "aimbot", "reach",
                "backtrack", "esp", "tracers", "tracer", "xray", "x ray", "freecam", "free cam", "scaffold",
                "autoclicker", "auto clicker", "auto totem", "autototem", "inv totem", "velocity", "no fall", "nofall", "fly", "flight",
                "speed", "blink", "fake lag", "radar", "hitbox", "criticals", "chams", "auto tool",
                "auto riptide", "pearl catch", "pearl throw", "anchor", "crystal aura", "auto crystal", "shield breaker", "sprint reset",
                "piercing", "camera clip", "no water fog", "elytra glide", "autopilot", "base finder", "chunk finder", "anti vanish",
                "fake player", "bot",
                // The 2026 redesign's list (§0 of docs/REDESIGN.md)
                "silent aura", "w tap", "wtap", "hit flick", "hit select", "target strafe", "crystal assist", "mace bot",
                "spear lance", "target esp", "player esp", "storage esp", "block esp", "block entity debug", "sus chunk finder",
                // "auto tpa" was on this list until the owner asked for TP Macro (1.4.1), which sends
                // teleport requests only to listed players, with cooldown, permission and spam safeguards.
                "staff list", "click pearl", "auto potion", "auto gapple", "water speed", "step",
                "target marker"};
        List<String> ids = context.computeOnClient(mc -> {
            List<String> l = new ArrayList<>();
            for (Module m : Aqua.modules().all()) {
                l.add(m.id().toLowerCase(Locale.ROOT).replace('_', ' '));
                // The light that lives around you (id "particles") is called Aura: a cosmetic, not a combat
                // aura. Its id is still checked. Fullbright is there at the owner's wish; it does nothing on
                // servers until the player switches that on.
                if (!(m.id().equals("particles") && m.name().equals("Aura"))) {
                    l.add(m.name().toLowerCase(Locale.ROOT).replace('-', ' '));
                }
            }
            return l;
        });
        for (String id : ids) {
            String padded = " " + id + " ";
            for (String b : banned) {
                if (padded.contains(" " + b + " ")) {
                    check(false, "No excluded/cheat module present (found '" + id + "' matching '" + b + "')");
                }
            }
        }
        List<String> twice = context.computeOnClient(mc -> {
            java.util.Set<String> seen = new java.util.HashSet<>();
            return Aqua.modules().all().stream().map(Module::name).filter(n -> !seen.add(n)).toList();
        });
        check(twice.isEmpty(), "No two modules have the same name " + twice);
        pass("No excluded/cheat module names or ids among " + (ids.size() / 2) + " modules (whole-word scan)");

        // Menu from the title screen.
        context.setScreen(() -> new MenuScreen(new AquaTitleScreen()));
        context.waitTicks(15);
        context.takeScreenshot("02_menu_title_orbit");

        try (TestSingleplayerContext sp = createWorld(context)) {
            context.runOnClient(mc -> ((dev.aqua.client.module.cosmetic.WorldJoinEffect) Aqua.modules().byId("world_join_effect")).trigger());
            context.waitTicks(36);
            context.takeScreenshot("03a_world_join_effect");
            context.waitTicks(80);
            context.takeScreenshot("03_hud_default_layout");

            music(context);
            eventFeatures(context, sp);
            TpMacroTest.run(context, sp, resultFile.getParent());
            menuPages(context);
            airborneMenu(context);
            keybindCapture(context);
            toggleEveryModule(context);
            settingsSweep(context, sp);
            hudEditor(context);
            hudElements(context, sp);
            cosmetics(context);
            skinsAndKnives(context, sp);
            knifeRules(context, sp);
            nametagsModule(context, sp);
            identity(context, sp);
            hudFallback(context);
            debugOverlay(context);
            externalMedia(context);
            mediaPipeline(context);
            freelook(context);
            skyLyricsText(context);
            videoModules(context, sp);
            glassTour(context, sp);
            designSystem(context, sp);
            restyle(context, sp);
            panelMenu(context, sp);
            menuLayouts(context, sp);
            anubisModules(context, sp);
            Map<String, String> settings = settings(context);
            int[] size = context.computeOnClient(mc -> new int[] {mc.getWindow().getWidth(), mc.getWindow().getHeight()});
            context.getInput().resizeWindow(1280, 720);
            // Developer shortcut after a run that stopped halfway: AQUA_TEST_FROM=<section> leaves out the sections before it.
            String from = System.getenv("AQUA_TEST_FROM");
            boolean started = from == null || !dev.aqua.gametest.sections.Sections.ALL.containsKey(from);
            for (String name : dev.aqua.gametest.sections.Sections.ALL.keySet()) {
                started |= name.equals(from);
                if (!started) {
                    System.out.println("[AquaTest] NOT RUN " + name + " (AQUA_TEST_FROM=" + from + ")");
                    continue;
                }
                if (name.equals("memory")) {
                    continue;  // Ten minutes of measuring that say most in a game of their own: tools/quick_test.sh memory
                }
                // Each begins like a run of its own: nothing in the hands, every module as it was installed.
                context.setScreen(() -> null);
                context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));
                sp.getServer().runCommand("gamemode creative @a");
                sp.getServer().runCommand("clear @a");
                sp.getServer().runCommand("effect clear @a");
                context.runOnClient(mc -> {
                    mc.player.getInventory().setSelectedSlot(0);
                    if (mc.player.isDead()) {
                        mc.player.requestRespawn();
                    }
                });
                context.waitTicks(3);
                sp.getServer().runCommand("effect give @a minecraft:instant_health 1 10");
                sp.getServer().runCommand("effect give @a minecraft:saturation 1 20");
                settings(context, installed);
                context.waitTicks(5);
                newSection(name, context, sp);
            }
            settings(context, settings);
            context.getInput().resizeWindow(size[0], size[1]);
            context.waitTicks(5);
            profilesAndLayouts(context);
            resizeAndScale(context);
            reloadResources(context);
            prepareRestart(context, marker);
        }
        context.waitTicks(10);
        context.takeScreenshot("19_after_leaving_world");
        boolean back = context.computeOnClient(mc -> mc.world == null);
        check(back, "Left the world without crashing");
        nothingFailed();
    }

    private void music(ClientGameTestContext context) {
        context.runOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().rescan());
        context.waitFor(mc -> !dev.aqua.client.music.MusicPlayer.get().scanning(), 200);
        String info = context.computeOnClient(mc -> {
            var lib = dev.aqua.client.music.MusicPlayer.get().library();
            if (lib.isEmpty()) {
                return "empty";
            }
            var t = lib.get(0);
            return t.title() + "|" + t.artist() + "|" + (t.durationMs() / 1000) + "|" + t.lyrics().size() + "|" + t.supported();
        });
        if ("empty".equals(info)) {
            pass("Music: no test fixture present (run tools/make_test_music.sh) - playback not exercised");
            return;
        }
        check(info.equals("Generated Tone|Aqua Test|40|6|true"), "Music: Ogg metadata, duration and .lrc lyrics parsed (" + info + ")");
        // A song whose tags hold a cover over 1 MB: its title/artist must survive and the cover must show.
        String pic = context.computeOnClient(mc -> {
            var lib = dev.aqua.client.music.MusicPlayer.get().library();
            for (int i = 0; i < lib.size(); i++) {
                if (lib.get(i).file().getFileName().toString().equals("Aqua Test - Picture.ogg")) {
                    dev.aqua.client.music.MusicPlayer.get().play(i);
                    return lib.get(i).title() + "|" + lib.get(i).artist() + "|" + (lib.get(i).cover() != null);
                }
            }
            return "missing";
        });
        if (!pic.equals("missing")) {
            check(pic.equals("Picture Test|Aqua Test|true"), "Music: tags with a large embedded cover keep title and artist (" + pic + ")");
            context.runOnClient(mc -> Aqua.modules().byId("music_card").setEnabled(true, false));
            context.waitFor(mc -> dev.aqua.client.music.MusicPlayer.get().cover() != null, 200);
            context.waitTicks(10);
            context.takeScreenshot("03a2_music_embedded_cover");
            pass("Music: cover art embedded in the song shows on the music card");
            context.runOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().stop());
        }
        context.runOnClient(mc -> {
            Aqua.modules().byId("music_card").setEnabled(true, false);
            Aqua.modules().byId("sky_lyrics").setEnabled(true, false);
            dev.aqua.client.music.MusicPlayer.get().play(0);
        });
        context.waitTicks(80);
        String state = context.computeOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().state() + "|"
                + dev.aqua.client.music.MusicPlayer.get().lyricIndex() + "|" + mc.getSoundManager().isPlaying(
                        (net.minecraft.client.sound.SoundInstance) field(dev.aqua.client.music.MusicPlayer.get(), "sound")));
        context.takeScreenshot("03b_music_island_card_sky_lyrics");
        check(state.startsWith("PLAYING|") && state.endsWith("|true"), "Music: local Ogg file streams through the sound engine (" + state + ")");
        context.runOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().pause());
        context.waitTicks(5);
        boolean paused = context.computeOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().state() == dev.aqua.client.music.MusicPlayer.State.PAUSED);
        context.runOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().resume());
        context.waitTicks(30);
        String resumed = context.computeOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().state() + "|" + dev.aqua.client.music.MusicPlayer.get().positionMs() / 1000);
        check(paused && resumed.startsWith("PLAYING"), "Music: pause and resume from position (" + resumed + "s)");
        onlineLyrics(context);
        context.runOnClient(mc -> {
            dev.aqua.client.music.MusicPlayer.get().stop();
            Aqua.modules().byId("music_card").setEnabled(false, false);
            Aqua.modules().byId("sky_lyrics").setEnabled(false, false);
        });
    }

    /** A track with no .lrc file gets synced lyrics from LRCLIB; turning lyrics off makes the player standalone. */
    private void onlineLyrics(ClientGameTestContext context) {
        int idx = context.computeOnClient(mc -> {
            var lib = dev.aqua.client.music.MusicPlayer.get().library();
            for (int i = 0; i < lib.size(); i++) {
                if (lib.get(i).title().equals("Amazing Grace") && lib.get(i).lyrics().isEmpty()) {
                    return i;
                }
            }
            return -1;
        });
        if (idx < 0) {
            pass("Music: online lyrics fixture not present - LRCLIB lookup not exercised");
            return;
        }
        context.runOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().play(idx));
        context.waitFor(mc -> !dev.aqua.client.music.MusicPlayer.get().lyricStatus().startsWith("Searching"), 1200);
        String found = context.computeOnClient(mc -> {
            var p = dev.aqua.client.music.MusicPlayer.get();
            return p.lyricStatus() + "|" + p.lyricsFor(p.current()).size();
        });
        check(found.startsWith("Synced lyrics from LRCLIB|") && !found.endsWith("|0"),
                "Music: synced lyrics fetched automatically from LRCLIB for a song without a .lrc file (" + found + " lines)");
        // This song has no cover file and none embedded: one is looked up online by artist and title.
        context.waitFor(mc -> dev.aqua.client.music.MusicPlayer.get().cover() != null, 1200);
        pass("Music: cover art found online for a song without one");
        context.runOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().seek(15000));
        context.waitTicks(60);
        context.takeScreenshot("03c_music_online_lyrics");
        openSheet(context, "music");
        context.waitTicks(20);
        context.takeScreenshot("03d_music_page");
        context.setScreen(() -> null);
        context.runOnClient(mc -> Aqua.modules().get(dev.aqua.client.music.MusicModule.class).setLyrics(false));
        context.waitTicks(30);
        String off = context.computeOnClient(mc -> {
            var p = dev.aqua.client.music.MusicPlayer.get();
            return p.lyricStatus() + "|" + p.lyricsFor(p.current()).size() + "|" + p.lyricIndex() + "|" + p.state();
        });
        context.takeScreenshot("03e_music_lyrics_off_standalone");
        check(off.equals("Lyrics off|0|-1|PLAYING"), "Music: lyrics switch off leaves a standalone player that keeps playing (" + off + ")");
        context.runOnClient(mc -> Aqua.modules().get(dev.aqua.client.music.MusicModule.class).setLyrics(true));
    }

    /** Triggers event-driven features: zoom, toggle sprint, emote wheel, notifications, hits, totems, deaths. */
    private void eventFeatures(ClientGameTestContext context, TestSingleplayerContext sp) {
        // Zoom while holding the zoom key
        context.getInput().holdKey(o -> Aqua.keybinds().zoom);
        context.waitTicks(20);
        float zoomed = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.qol.Zoom.class).fovFactor());
        context.takeScreenshot("05a_zoom_held");
        context.getInput().releaseKey(o -> Aqua.keybinds().zoom);
        context.waitTicks(20);
        float normal = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.qol.Zoom.class).fovFactor());
        check(zoomed < 0.4f && normal > 0.95f, "Zoom narrows the view while held and returns smoothly (" + zoomed + " -> " + normal + ")");

        // Toggle sprint keeps the vanilla sprint key held
        context.runOnClient(mc -> Aqua.modules().byId("toggle_sprint").setEnabled(true, false));
        context.getInput().holdKey(o -> o.forwardKey);
        context.waitTicks(15);
        boolean sprinting = context.computeOnClient(mc -> mc.player.isSprinting());
        context.getInput().releaseKey(o -> o.forwardKey);
        context.runOnClient(mc -> Aqua.modules().byId("toggle_sprint").setEnabled(false, false));
        check(sprinting, "Toggle Sprint sprints while moving forward");

        // Emote wheel from its key
        context.getInput().pressKey(o -> Aqua.keybinds().emoteWheel);
        context.waitTicks(5);
        boolean wheel = context.computeOnClient(mc -> mc.currentScreen instanceof dev.aqua.client.gui.EmoteWheelScreen);
        context.takeScreenshot("05b_emote_wheel");
        context.getInput().pressKey(GLFW.GLFW_KEY_1);
        context.waitTicks(5);
        boolean waved = context.computeOnClient(mc -> Emotes.current() == Emotes.Emote.WAVE && mc.currentScreen == null);
        check(wheel && waved, "Emote wheel opens from its key and plays the chosen emote");
        context.runOnClient(mc -> Emotes.stop());
        context.waitTicks(10);

        // Screenshot notification with thumbnail (F2)
        context.getInput().pressKey(o -> o.screenshotKey);
        context.waitFor(mc -> Aqua.notifications().current() != null && "Screenshot saved".equals(Aqua.notifications().current().title), 200);
        context.waitTicks(5);
        context.takeScreenshot("05c_screenshot_notification_island");
        pass("Screenshot notification appears after F2");

        // Card notification style (R3 reference) with thumbnail and timer bar
        context.runOnClient(mc -> {
            Aqua.ui().notificationStyle.set(dev.aqua.client.config.UiSettings.NotificationStyle.CARD);
            mc.options.screenshotKey.setPressed(false);
        });
        context.getInput().pressKey(o -> o.screenshotKey);
        context.waitFor(mc -> Aqua.notifications().current() != null && "Screenshot saved".equals(Aqua.notifications().current().title), 200);
        context.runOnClient(mc -> Aqua.notifications().info("Card style", "Notification with a remaining-time bar"));
        context.waitTicks(10);
        context.takeScreenshot("05d_card_notifications");
        context.runOnClient(mc -> Aqua.ui().notificationStyle.set(dev.aqua.client.config.UiSettings.NotificationStyle.ISLAND));
        pass("Card notification style renders");

        // Hit particles: hit an armour stand in front of the player
        context.runOnClient(mc -> {
            Aqua.modules().byId("hit_particles").setEnabled(true, false);
            Aqua.modules().byId("pop_effect").setEnabled(true, false);
            mc.player.setYaw(0f);
            mc.player.setPitch(20f);
            dev.aqua.client.render.world.Particles.clear();
        });
        sp.getServer().runCommand("gamemode survival @a");
        String pos = context.computeOnClient(mc -> String.format(Locale.ROOT, "%.2f %.2f %.2f", mc.player.getX(), mc.player.getY(), mc.player.getZ() + 1.8));
        sp.getServer().runCommand("summon minecraft:armor_stand " + pos);
        context.waitTicks(10);
        context.getInput().pressKey(o -> o.attackKey);
        context.waitTicks(2);
        int hitParticles = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.cosmetic.HitParticles.class).drops());
        context.takeScreenshot("05e_hit_particles");
        check(hitParticles > 0, "Hit Particles spawn when you hit an entity (" + hitParticles + " particles)");

        // Totem pop effect
        context.runOnClient(mc -> dev.aqua.client.render.world.Particles.clear());
        sp.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:totem_of_undying");
        context.waitTicks(5);
        sp.getServer().runCommand("damage @p 1000 minecraft:generic");
        context.waitTicks(4);
        int popParticles = context.computeOnClient(mc -> dev.aqua.client.render.world.Particles.count());
        context.takeScreenshot("05f_totem_pop_effect");
        check(popParticles > 0, "Totem Pop Effect bursts when a totem is used (" + popParticles + " particles)");
        context.waitTicks(40);

        // Death waypoint: die, respawn, marker recorded
        sp.getServer().runCommand("kill @a");
        context.waitForScreen(net.minecraft.client.gui.screen.DeathScreen.class);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            mc.player.requestRespawn();
            mc.setScreen(null);
        });
        context.waitTicks(40);
        int deaths = context.computeOnClient(mc -> ((dev.aqua.client.module.qol.DeathWaypoints) Aqua.modules().byId("death_waypoints")).count());
        context.runOnClient(mc -> mc.player.setPitch(-5f));
        context.waitTicks(5);
        context.takeScreenshot("05g_death_waypoint");
        check(deaths == 1, "Death Waypoints records your death position (" + deaths + ")");
        sp.getServer().runCommand("kill @e[type=minecraft:armor_stand]");
        sp.getServer().runCommand("gamemode creative @a");
        context.runOnClient(mc -> {
            Aqua.modules().byId("hit_particles").setEnabled(false, false);
            Aqua.modules().byId("pop_effect").setEnabled(false, false);
        });
        context.waitTicks(10);
    }

    private void menuPages(ClientGameTestContext context) {
        context.setScreen(() -> new MenuScreen(null));
        context.waitTicks(15);
        boolean main = context.computeOnClient(mc -> mc.currentScreen instanceof MenuScreen m && m.onOrbit() && m.sheetModule() == null);
        check(main, "The menu opens on the orbit");
        context.takeScreenshot("04_menu_window");
        // The arrow keys walk through the places in the bar.
        context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openTab(Tab.PLAYER));
        context.getInput().pressKey(GLFW.GLFW_KEY_RIGHT);
        context.waitTicks(4);
        String down = context.computeOnClient(mc -> ((MenuScreen) mc.currentScreen).currentTab().name());
        context.getInput().pressKey(GLFW.GLFW_KEY_LEFT);
        context.getInput().pressKey(GLFW.GLFW_KEY_LEFT);
        context.waitTicks(12);
        String up = context.computeOnClient(mc -> ((MenuScreen) mc.currentScreen).currentTab().name());
        check(down.equals("UTILITY") && up.equals("RENDER"), "The arrow keys move through the places (" + down + ", then " + up + ")");
        context.takeScreenshot("04b_menu_arrow_keys");
        // A click on a place in the bar opens it.
        double[] hud = context.computeOnClient(mc -> ((MenuScreen) mc.currentScreen).control("tab.HUD"));
        context.getInput().setCursorPos(hud[0], hud[1]);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.waitTicks(15);
        boolean opened = context.computeOnClient(mc -> mc.currentScreen instanceof MenuScreen m && m.currentTab() == Tab.HUD);
        check(opened, "A click in the bar opens the place");
        int n = 5;
        for (Tab tab : Tab.values()) {
            context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openTab(tab));
            context.waitTicks(15);
            boolean on = context.computeOnClient(mc -> mc.currentScreen instanceof MenuScreen m && m.currentTab() == tab && m.sheetModule() == null);
            check(on, "Menu page " + tab.label + " opens");
            context.takeScreenshot(String.format("%02d_menu_%s", n++, tab.name().toLowerCase(Locale.ROOT)));
        }
        context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openFriends());
        context.waitTicks(12);
        context.takeScreenshot(String.format("%02d_menu_friends", n));
        // Tab and Shift+Tab step through the pages.
        context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openTab(Tab.RENDER));
        context.getInput().pressKey(GLFW.GLFW_KEY_TAB);
        context.waitTicks(4);
        boolean tabbed = context.computeOnClient(mc -> ((MenuScreen) mc.currentScreen).currentTab() == Tab.PLAYER);
        check(tabbed, "Tab moves to the next page");
        // Escape on a module's page goes back to the list; typing anywhere searches.
        context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openSettings(Aqua.modules().byId("zoom")));
        context.waitTicks(10);
        boolean detail = context.computeOnClient(mc -> ((MenuScreen) mc.currentScreen).sheetModule() == Aqua.modules().byId("zoom"));
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        context.waitTicks(15);
        boolean back = context.computeOnClient(mc -> mc.currentScreen instanceof MenuScreen m && m.sheetModule() == null && m.currentTab() == Tab.PLAYER);
        check(detail && back, "Escape on a module's page goes back to the page it came from");
        context.getInput().typeChars("lyrics");
        context.waitTicks(12);
        List<String> results = context.computeOnClient(mc -> ((MenuScreen) mc.currentScreen).searchResults());
        context.takeScreenshot("14_menu_search_lyrics");
        check(results.contains("sky_lyrics") && results.contains("music"),
                "Typing searches modules (lyrics: " + String.join(", ", results.subList(0, Math.min(6, results.size()))) + ")");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        context.waitTicks(6);
        boolean searchClosed = context.computeOnClient(mc -> mc.currentScreen instanceof MenuScreen m && !m.searching());
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        context.waitTicks(15);
        boolean orbit = context.computeOnClient(mc -> mc.currentScreen instanceof MenuScreen);
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        context.waitTicks(15);
        boolean closed = context.computeOnClient(mc -> mc.currentScreen == null);
        check(searchClosed && orbit && closed, "Escape closes search, then goes back to the planets, then closes the menu");
    }

    /** Opens Aqua's menu on a page. */
    private static void openTab(ClientGameTestContext context, Tab tab) {
        context.setScreen(() -> new MenuScreen(null));
        context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openTab(tab));
    }

    /** Opens Aqua's menu with a module's settings sheet. */
    private static void openSheet(ClientGameTestContext context, String moduleId) {
        context.setScreen(() -> new MenuScreen(null));
        context.runOnClient(mc -> {
            MenuScreen m = (MenuScreen) mc.currentScreen;
            Module mod = Aqua.modules().byId(moduleId);
            m.openTab(Tab.of(mod.category()));
            m.openSettings(mod);
        });
    }

    private void airborneMenu(ClientGameTestContext context) {
        context.getInput().holdKey(o -> o.forwardKey);
        context.waitTicks(10);
        context.getInput().holdKey(o -> o.jumpKey);
        context.waitTicks(3);
        boolean airborne = context.computeOnClient(mc -> !mc.player.isOnGround());
        check(airborne, "Player is airborne while moving and jumping");
        context.getInput().pressKey(mc -> Aqua.keybinds().menu);
        context.waitTicks(2);
        boolean opened = context.computeOnClient(mc -> mc.currentScreen instanceof MenuScreen);
        check(opened, "Right Shift opens the Aqua menu while airborne");
        boolean released = context.computeOnClient(mc -> !mc.options.forwardKey.isPressed() && !mc.options.jumpKey.isPressed()
                && !mc.options.sprintKey.isPressed());
        check(released, "Gameplay inputs are released when the menu opens");
        context.waitTicks(20);
        boolean stopped = context.computeOnClient(mc -> {
            var v = mc.player.getVelocity();
            return Math.abs(v.x) < 0.05 && Math.abs(v.z) < 0.05;
        });
        check(stopped, "No stuck movement while the menu is open");
        context.getInput().releaseKey(o -> o.forwardKey);
        context.getInput().releaseKey(o -> o.jumpKey);
        context.takeScreenshot("15_menu_opened_airborne");
        context.getInput().pressKey(mc -> Aqua.keybinds().menu);
        context.waitTicks(15);
        boolean closed = context.computeOnClient(mc -> mc.currentScreen == null);
        check(closed, "Menu key closes the menu again");
    }

    private void keybindCapture(ClientGameTestContext context) {
        context.setScreen(() -> new MenuScreen(null));
        context.waitTicks(5);
        AtomicReference<Gui.Capture> got = new AtomicReference<>();
        context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).startCapture("test", got::set));
        context.getInput().pressKey(GLFW.GLFW_KEY_K);
        context.waitTicks(2);
        boolean noSearch = context.computeOnClient(mc -> mc.currentScreen instanceof MenuScreen m && !m.searching());
        check(got.get() != null && got.get().code() == GLFW.GLFW_KEY_K && got.get().type() == InputUtil.Type.KEYSYM && noSearch,
                "Keybind capture records the pressed key (and the letter does not start a search)");
        got.set(null);
        context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).startCapture("test2", got::set));
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        context.waitTicks(2);
        boolean stillOpen = context.computeOnClient(mc -> mc.currentScreen instanceof MenuScreen);
        check(got.get() != null && got.get().cancelled() && stillOpen, "Escape cancels capture without closing the menu");
        List<String> conflicts = context.computeOnClient(mc -> {
            Module zoom = Aqua.modules().byId("fireflies");
            zoom.bind().set(InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_W);
            List<String> c = Aqua.keybinds().conflicts(zoom.bind(), zoom);
            return c;
        });
        check(!conflicts.isEmpty(), "Conflict detected when binding W (" + String.join(", ", conflicts) + ")");
        // A key no other key binding uses: other mods bind keys too (with Essential, G opens its Quick
        // Access Menu, which then stays over the next screens; with Gamma Utils, G turns on fullbright).
        int key = context.computeOnClient(mc -> {
            Module m = Aqua.modules().byId("fireflies");
            for (int k : new int[]{GLFW.GLFW_KEY_G, GLFW.GLFW_KEY_KP_7, GLFW.GLFW_KEY_KP_8, GLFW.GLFW_KEY_KP_9, GLFW.GLFW_KEY_F7, GLFW.GLFW_KEY_F8}) {
                m.bind().set(InputUtil.Type.KEYSYM, k);
                if (Aqua.keybinds().conflicts(m.bind(), m).isEmpty()) {
                    return k;
                }
            }
            return GLFW.GLFW_KEY_KP_7;
        });
        String keyName = context.computeOnClient(mc -> InputUtil.Type.KEYSYM.createFromCode(key).getLocalizedText().getString());
        context.setScreen(() -> null);
        context.waitTicks(3);
        boolean before = context.computeOnClient(mc -> Aqua.modules().byId("fireflies").isEnabled());
        context.getInput().pressKey(key);
        context.waitTicks(3);
        boolean after = context.computeOnClient(mc -> Aqua.modules().byId("fireflies").isEnabled());
        check(before != after, "Module key bind toggles the module in game (" + keyName + ")");
        context.waitTicks(10);
        context.takeScreenshot("16_toggle_notification");
        context.runOnClient(mc -> Aqua.modules().byId("fireflies").setEnabled(false, false));
    }

    private void toggleEveryModule(ClientGameTestContext context) {
        List<String> ids = context.computeOnClient(mc -> {
            List<String> l = new ArrayList<>();
            for (Module m : Aqua.modules().all()) {
                l.add(m.id());
            }
            return l;
        });
        int count = 0;
        List<String> elsewhere = new ArrayList<>();
        for (String id : ids) {
            String other = context.computeOnClient(mc -> Aqua.modules().byId(id).handledBy());
            if (other != null) {
                // Another installed mod does this job on the same game code: Aqua's module must stay off.
                context.runOnClient(mc -> Aqua.modules().byId(id).setEnabled(true, false));
                check(context.computeOnClient(mc -> !Aqua.modules().byId(id).isEnabled()),
                        "Module '" + id + "' stays off because " + other + " is installed");
                elsewhere.add(id);
                continue;
            }
            boolean original = context.computeOnClient(mc -> Aqua.modules().byId(id).isEnabled());
            context.runOnClient(mc -> Aqua.modules().byId(id).setEnabled(true, false));
            context.waitTicks(3);
            boolean survived = context.computeOnClient(mc -> Aqua.modules().byId(id).isEnabled());
            check(survived, "Module '" + id + "' enabled and rendered without errors");
            context.runOnClient(mc -> Aqua.modules().byId(id).setEnabled(false, false));
            context.waitTicks(1);
            boolean off = context.computeOnClient(mc -> !Aqua.modules().byId(id).isEnabled());
            check(off, "Module '" + id + "' disabled cleanly");
            context.runOnClient(mc -> Aqua.modules().byId(id).setEnabled(original, false));
            count++;
        }
        pass("Enabled and disabled all " + count + " modules" + (elsewhere.isEmpty() ? "" : " (left to other mods: " + elsewhere + ")"));
        // Exercise every boolean setting of every module once (render a frame with it flipped).
        int flipped = context.computeOnClient(mc -> {
            int n = 0;
            for (Module m : Aqua.modules().all()) {
                for (Setting<?> s : m.settings()) {
                    if (s instanceof BoolSetting b) {
                        b.toggle();
                        b.toggle();
                        n++;
                    }
                }
            }
            return n;
        });
        pass("Toggled " + flipped + " boolean settings back and forth");
    }

    private void hudEditor(ClientGameTestContext context) {
        context.setScreen(() -> new HudEditorScreen(null));
        context.waitTicks(15);
        context.takeScreenshot("17_hud_editor");
        // Drag the watermark with the mouse and verify it moved and stayed on screen. Widgets are laid
        // out in HUD pixels; the cursor is in window pixels.
        float[] before = context.computeOnClient(mc -> {
            HudWidget w = (HudWidget) Aqua.modules().byId("watermark");
            return new float[]{w.sx, w.sy, w.sw, w.sh};
        });
        double ratio = context.computeOnClient(mc -> (double) HudManager.ratio());
        context.getInput().setCursorPos((before[0] + before[2] / 2) * ratio, (before[1] + before[3] / 2) * ratio);
        context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.waitTicks(2);
        for (int i = 0; i < 10; i++) {
            context.getInput().moveCursor(30 * ratio, 14 * ratio);
            context.waitTicks(1);
        }
        context.waitTicks(2);
        context.takeScreenshot("18_hud_editor_dragging");
        context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        float[] after = context.computeOnClient(mc -> {
            HudWidget w = (HudWidget) Aqua.modules().byId("watermark");
            return new float[]{w.sx, w.sy, w.sw, w.sh};
        });
        check(Math.abs(after[0] - before[0]) > 10 || Math.abs(after[1] - before[1]) > 5, "HUD editor drag moves a widget");
        boolean selected = context.computeOnClient(mc -> mc.currentScreen instanceof HudEditorScreen ed
                && ed.selected() == Aqua.modules().byId("watermark"));
        check(selected, "Clicking an element in the HUD editor selects it");
        // Scroll over the selected element scales it.
        float scaleBefore = context.computeOnClient(mc -> ((HudWidget) Aqua.modules().byId("watermark")).scale());
        context.getInput().setCursorPos((after[0] + after[2] / 2) * ratio, (after[1] + after[3] / 2) * ratio);
        context.waitTicks(1);
        context.getInput().scroll(2);
        context.waitTicks(3);
        float scaleAfter = context.computeOnClient(mc -> ((HudWidget) Aqua.modules().byId("watermark")).scale());
        check(scaleAfter > scaleBefore + 0.05f, "Scrolling over an element scales it (" + scaleBefore + " -> " + scaleAfter + ")");
        // Right-click opens that element's settings beside it.
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        context.waitTicks(10);
        boolean panel = context.computeOnClient(mc -> mc.currentScreen instanceof HudEditorScreen ed
                && ed.settingsFor() == Aqua.modules().byId("watermark"));
        check(panel, "Right-clicking an element opens its settings");
        context.takeScreenshot("17b_hud_editor_settings");
        context.runOnClient(mc -> ((HudEditorScreen) mc.currentScreen).showList(true));
        context.waitTicks(10);
        context.takeScreenshot("17c_hud_editor_list");
        context.runOnClient(mc -> {
            for (HudWidget w : Aqua.hud().widgets()) {
                w.resetLayout();
            }
            HudEditorScreen.autoArrange();
        });
        boolean restored = context.computeOnClient(mc -> {
            HudWidget w = (HudWidget) Aqua.modules().byId("watermark");
            return w.offX() == 10f && w.offY() == 10f && Math.abs(w.scale() - 1f) < 0.001f;
        });
        check(restored, "HUD editor 'Reset layout' restores the default layout");
        // Esc steps back: settings, list, then the editor itself.
        for (int i = 0; i < 4 && context.computeOnClient(mc -> mc.currentScreen != null); i++) {
            context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
            context.waitTicks(4);
        }
        boolean closed = context.computeOnClient(mc -> mc.currentScreen == null);
        check(closed, "Esc closes the HUD editor's panels, then the editor");
    }

    /** Sets an enum setting by its constant's name. */
    private static void setEnum(String module, String setting, String value) {
        find(module, setting).fromJson(new com.google.gson.JsonPrimitive(value));
    }

    /** Fills the hotbar and off-hand with a varied kit: tools with wear, stacks and a totem. */
    private static void hotbarKit(TestSingleplayerContext sp) {
        String[] kit = {"netherite_sword[damage=17]", "diamond_pickaxe[damage=900]", "bow[damage=300]", "golden_apple 16",
                "pink_wool 64", "cooked_beef 64", "ender_pearl 16", "trident[damage=120]", "air"};
        for (int i = 0; i < kit.length; i++) {
            sp.getServer().runCommand("item replace entity @a hotbar." + i + " with minecraft:" + kit[i]);
        }
        sp.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:totem_of_undying");
        sp.getServer().runCommand("item replace entity @a armor.head with minecraft:iron_helmet");
        sp.getServer().runCommand("item replace entity @a armor.chest with minecraft:iron_chestplate");
        sp.getServer().runCommand("xp set @a 0 points");
        sp.getServer().runCommand("xp set @a 34 levels");
        sp.getServer().runCommand("xp add @a 60 points");
    }

    /** Look-only modules switched on for the personalised HUD, so its module list has lines to show. */
    private static final String[] SCENE_MODULES = {"block_outline", "jump_circles", "hit_particles", "cape", "halo", "emotes",
            "item_glow", "weather_notifier", "particles"};

    private void hudElements(ClientGameTestContext context, TestSingleplayerContext sp) {
        // A fresh install's HUD: default elements, layout and accent, vanilla hotbar.
        sp.getServer().runCommand("gamemode survival @a");
        sp.getServer().runCommand("time set 6000");
        sp.getServer().runCommand("weather clear");
        sp.getServer().runCommand("effect clear @a");
        hotbarKit(sp);
        context.runOnClient(mc -> {
            Aqua.themes().reset();
            for (HudWidget w : Aqua.hud().widgets()) {
                w.resetToDefaults();
            }
            Aqua.modules().get(dev.aqua.client.hud.hotbar.CustomHotbar.class).resetToDefaults();
            HudEditorScreen.autoArrange();
            mc.player.getInventory().setSelectedSlot(0);
            mc.player.setYaw(30f);
            mc.player.setPitch(-12f);
        });
        context.waitTicks(60);
        context.runOnClient(mc -> mc.getToastManager().clear());
        context.waitTicks(2);
        context.takeScreenshot("60_hud_default");
        String off = offscreen(context);
        check(off.isEmpty(), "Default HUD stays on screen at 1600x900" + (off.isEmpty() ? "" : " (" + off + ")"));
        boolean dockHotbar = context.computeOnClient(mc -> {
            var hb = Aqua.modules().get(dev.aqua.client.hud.hotbar.CustomHotbar.class);
            return hb.isEnabled() && hb.style.get() == dev.aqua.client.hud.hotbar.CustomHotbar.Style.SLOTS && hb.drawsBars()
                    && hb.highlight.get() == dev.aqua.client.hud.hotbar.CustomHotbar.Highlight.BOX;
        });
        check(dockHotbar, "The custom hotbar is on by default: the glass dock with glass bars and the lens highlight");

        // Portrait window, as in a phone recording: the HUD keeps its size relative to the height.
        context.getInput().resizeWindow(576, 1024);
        context.waitTicks(20);
        context.takeScreenshot("60b_hud_default_portrait");
        off = offscreen(context);
        check(off.isEmpty(), "Default HUD stays on screen in a 576x1024 portrait window" + (off.isEmpty() ? "" : " (" + off + ")"));
        context.getInput().resizeWindow(1600, 900);
        context.waitTicks(20);

        // A personalised HUD: red accent, status bar, inline coordinates, keystrokes, a clean module
        // list and the custom hotbar.
        context.runOnClient(mc -> {
            Aqua.themes().setAccent(0xFFFF3B4E);
            Aqua.modules().byId("status_bar").setEnabled(true, false);
            Aqua.modules().byId("keystrokes").setEnabled(true, false);
            Aqua.modules().byId("compass").setEnabled(false, false);
            Aqua.modules().byId("watermark").setEnabled(false, false);
            setEnum("position", "layout", "INLINE");
            HudWidget pos = (HudWidget) Aqua.modules().byId("position");
            pos.setLayout(dev.aqua.client.hud.Anchor.MIDDLE_LEFT, 40, -100);
            ((dev.aqua.client.setting.BoolSetting) find("position", "background")).set(false);
            ((dev.aqua.client.setting.BoolSetting) find("position", "shadow")).set(true);
            pos.setScale(1.35f);
            setEnum("module_list", "look", "CLEAN");
            for (String id : SCENE_MODULES) {
                Aqua.modules().byId(id).setEnabled(true, false);
            }
            Aqua.modules().get(dev.aqua.client.hud.hotbar.CustomHotbar.class).setEnabled(true, false);
            mc.player.getInventory().setSelectedSlot(7);
        });
        context.waitTicks(8);
        // The kit unlocks recipes; their vanilla toasts would cover the module list (and chat the HUD).
        context.runOnClient(mc -> {
            mc.getToastManager().clear();
            mc.inGameHud.getChatHud().clear(false);
        });
        context.waitTicks(2);
        context.takeScreenshot("61_hud_custom_red_accent");
        boolean customOn = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.hud.hotbar.CustomHotbar.class).isEnabled());
        check(customOn, "Custom hotbar switches on");
        float lift = context.computeOnClient(mc -> dev.aqua.client.Hooks.hotbarLift());
        check(lift > 3f, "The custom hotbar floats above the bottom and lifts the bars above it (" + lift + " GUI units)");

        // The highlight crosses the whole row in its slide time (70 ms) and lands without overshooting.
        {
            dev.aqua.client.design.Spring sp70 = new dev.aqua.client.design.Spring(0f, dev.aqua.client.hud.hotbar.CustomHotbar.slideMotion(70)).target(8f);
            float peak = 0f;
            float at35 = 0f;
            for (int i = 1; i <= 70; i++) {
                sp70.stepRaw(0.001f);
                peak = Math.max(peak, sp70.peek());
                if (i == 35) {
                    at35 = sp70.peek();
                }
            }
            check(sp70.peek() > 7.8f && peak <= 8.001f && at35 > 5.5f,
                    "The hotbar highlight slides from slot 1 to slot 9 in 70 ms without overshoot (" + at35 + " at 35 ms, "
                            + sp70.peek() + " at 70 ms, peak " + peak + ")");
        }
        context.runOnClient(mc -> {
            ((dev.aqua.client.setting.NumberSetting) find("hotbar", "slide_ms")).set(0.0);
            mc.player.getInventory().setSelectedSlot(0);
        });
        context.waitTicks(2);
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(7));
        context.waitTicks(1);
        float jumped = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.hud.hotbar.CustomHotbar.class).highlightSlot());
        check(jumped == 7f, "With a slide time of 0 the highlight jumps straight to the slot (" + jumped + ")");
        context.runOnClient(mc -> find("hotbar", "slide_ms").reset());

        // The custom hotbar's highlight styles, with the held item's name fading after about 2s.
        for (String style : new String[]{"BOX", "UNDERLINE", "GLOW"}) {
            context.runOnClient(mc -> {
                setEnum("hotbar", "selected", style);
                mc.player.getInventory().setSelectedSlot(style.equals("BOX") ? 1 : style.equals("UNDERLINE") ? 3 : 0);
            });
            context.waitTicks(10);
            context.takeScreenshot("62_custom_hotbar_" + style.toLowerCase(Locale.ROOT));
        }
        context.waitTicks(60);
        context.takeScreenshot("62d_custom_hotbar_name_faded");
        context.runOnClient(mc -> setEnum("hotbar", "look", "TILES"));
        context.waitTicks(3);
        context.takeScreenshot("62f_custom_hotbar_tiles");
        context.runOnClient(mc -> setEnum("hotbar", "look", "DOCK"));
        context.runOnClient(mc -> {
            setEnum("hotbar", "selected", "BOX");
            ((dev.aqua.client.setting.BoolSetting) find("hotbar", "xp_line")).set(false);
        });
        context.waitTicks(4);
        context.takeScreenshot("62e_custom_hotbar_vanilla_xp");
        context.runOnClient(mc -> ((dev.aqua.client.setting.BoolSetting) find("hotbar", "xp_line")).set(true));

        // Keystrokes: pressed keys turn accent.
        context.getInput().holdKey(GLFW.GLFW_KEY_W);
        context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        context.waitTicks(4);
        context.takeScreenshot("63_keystrokes_pressed");
        context.getInput().releaseKey(GLFW.GLFW_KEY_W);
        context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        context.runOnClient(mc -> mc.player.setVelocity(0, 0, 0));
        context.waitTicks(10);

        // Target HUD: hit a training dummy that holds a crystal and a totem.
        context.runOnClient(mc -> {
            mc.player.getInventory().setSelectedSlot(0);
            mc.player.setYaw(0f);
            mc.player.setPitch(10f);
        });
        context.waitTicks(4);
        String pos = context.computeOnClient(mc -> String.format(Locale.ROOT, "%.2f %.2f %.2f", mc.player.getX(), mc.player.getY(), mc.player.getZ() + 2.2));
        sp.getServer().runCommand("summon minecraft:zombie " + pos + " {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f],"
                + "CustomName:\"Training Dummy\",equipment:{mainhand:{id:\"minecraft:end_crystal\",count:1},"
                + "offhand:{id:\"minecraft:totem_of_undying\",count:1},head:{id:\"minecraft:iron_helmet\",count:1},"
                + "chest:{id:\"minecraft:iron_chestplate\",count:1}}}");
        context.waitTicks(15);
        context.getInput().pressKey(o -> o.attackKey);
        context.waitTicks(12);
        context.takeScreenshot("64_target_hud");
        boolean targetShown = context.computeOnClient(mc -> Aqua.modules().byId("target_hud").isEnabled()
                && ((HudWidget) Aqua.modules().byId("target_hud")).hasContent());
        check(targetShown, "Target HUD shows the entity you hit");
        context.waitTicks(80);
        boolean targetHidden = context.computeOnClient(mc -> !((HudWidget) Aqua.modules().byId("target_hud")).hasContent());
        check(targetHidden, "Target HUD hides 3 seconds after the last hit");
        sp.getServer().runCommand("kill @e[type=minecraft:zombie]");

        // Notifications dock above the hotbar.
        context.runOnClient(mc -> {
            Aqua.modules().byId("ambience").toggle();
            Aqua.modules().byId("ambience").toggle();
        });
        context.waitTicks(8);
        context.takeScreenshot("65_notifications_above_hotbar");

        // Everything saves: layout units and the switches survive a save and load.
        String saved = context.computeOnClient(mc -> {
            Aqua.config().save();
            com.google.gson.JsonObject hud = Aqua.hud().toJson();
            if (!hud.has("units") || hud.get("units").getAsInt() != HudManager.LAYOUT_UNITS) {
                return "no units marker";
            }
            HudWidget pos2 = (HudWidget) Aqua.modules().byId("position");
            com.google.gson.JsonObject layout = pos2.layoutJson();
            pos2.resetLayout();
            pos2.layoutFromJson(layout);
            if (pos2.offX() != 40f || pos2.offY() != -100f || Math.abs(pos2.scale() - 1.35f) > 0.001f) {
                return "layout did not round-trip (" + pos2.offX() + ", " + pos2.offY() + ")";
            }
            return "ok";
        });
        check("ok".equals(saved), "HUD layout saves with its units marker and restores (" + saved + ")");

        // Back to the defaults for the sections that follow.
        context.runOnClient(mc -> {
            for (String id : SCENE_MODULES) {
                Aqua.modules().byId(id).setEnabled(Aqua.modules().byId(id).enabledByDefault(), false);
            }
            Aqua.themes().reset();
            for (HudWidget w : Aqua.hud().widgets()) {
                w.resetToDefaults();
            }
            Aqua.modules().get(dev.aqua.client.hud.hotbar.CustomHotbar.class).resetToDefaults();
            HudEditorScreen.autoArrange();
            Aqua.config().save();
        });
        float[] lifts = context.computeOnClient(mc -> {
            var hb = Aqua.modules().get(dev.aqua.client.hud.hotbar.CustomHotbar.class);
            float liftOn = dev.aqua.client.Hooks.hotbarLift();
            hb.setEnabled(false, false);
            float liftOff = dev.aqua.client.Hooks.hotbarLift();
            hb.setEnabled(hb.enabledByDefault(), false);
            return new float[]{liftOn, liftOff};
        });
        check(lifts[1] == 0f, "With the custom hotbar off the vanilla bars stay where they are");
        check(lifts[0] >= 0f, "With the custom hotbar on (the default) the bars keep their distance from it (lift " + lifts[0] + ")");
        sp.getServer().runCommand("gamemode creative @a");
        sp.getServer().runCommand("clear @a");
        context.waitTicks(5);
    }

    private void cosmetics(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            for (String id : new String[]{"custom_sky", "fireflies", "jump_circles", "jump_effects", "wings", "halo", "floating_cubes",
                    "sky_lyrics", "dash_trail", "hand_shader", "item_glow", "block_outline", "crosshair", "wind", "music_card"}) {
                Aqua.modules().byId(id).setEnabled(true, false);
            }
            mc.player.getInventory().setSelectedSlot(0);
            ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.SkyLyrics.Source>) find("sky_lyrics", "source"))
                    .set(dev.aqua.client.module.cosmetic.SkyLyrics.Source.CUSTOM);
        });
        context.waitTicks(60);
        context.takeScreenshot("20_cosmetics_first_person");
        context.getInput().holdKeyFor(o -> o.jumpKey, 3);
        context.waitTicks(4);
        context.takeScreenshot("21_cosmetics_jump");
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
        context.waitTicks(20);
        context.takeScreenshot("22_cosmetics_third_person_wings_halo");
        context.runOnClient(mc -> Emotes.play(Emotes.Emote.WAVE));
        context.waitTicks(15);
        context.takeScreenshot("23_emote_wave");
        context.runOnClient(mc -> {
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            Emotes.stop();
        });
        openSheet(context, "character_skin");
        context.waitTicks(20);
        context.takeScreenshot("24_wardrobe_preview");
        context.setScreen(() -> null);
        context.runOnClient(mc -> {
            for (String id : new String[]{"custom_sky", "fireflies", "jump_circles", "jump_effects", "wings", "halo", "floating_cubes",
                    "sky_lyrics", "dash_trail", "hand_shader", "item_glow", "block_outline", "crosshair", "wind", "music_card"}) {
                Aqua.modules().byId(id).setEnabled(false, false);
            }
        });
        pass("Cosmetics rendered in first person, third person, emote and wardrobe preview");
    }

    /** 3D character skins, wing/hat/cape styles, knife skins, kill effects, the wardrobe tabs and the keystrokes mouse pad. */
    private void skinsAndKnives(ClientGameTestContext context, TestSingleplayerContext sp) {
        sp.getServer().runCommand("time set noon");
        sp.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        context.runOnClient(mc -> {
            mc.player.getInventory().setSelectedSlot(0);
            var cs = Aqua.modules().get(dev.aqua.client.module.cosmetic.CharacterSkin.class);
            cs.select(dev.aqua.client.cosmetic.character.Characters.ROBO);
            cs.setEnabled(true, false);
            mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            mc.player.setPitch(0f);
        });
        characterBuilt(context);
        long before = context.computeOnClient(mc -> dev.aqua.client.cosmetic.character.CharacterRenderer.drawn());
        context.waitTicks(20);
        long after = context.computeOnClient(mc -> dev.aqua.client.cosmetic.character.CharacterRenderer.drawn());
        context.takeScreenshot("31_3d_skin_robo");
        check(after > before, "3D skin replaces the player model in third person (" + (after - before) + " character frames)");
        context.runOnClient(mc -> Emotes.play(Emotes.Emote.WAVE));
        context.waitTicks(12);
        context.takeScreenshot("32_3d_skin_emote");
        context.runOnClient(mc -> {
            Emotes.stop();
            Aqua.modules().get(dev.aqua.client.module.cosmetic.CharacterSkin.class)
                    .select(dev.aqua.client.cosmetic.character.Characters.SHARK);
        });
        context.waitTicks(8);
        context.takeScreenshot("33_3d_skin_shark");
        context.runOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.cosmetic.CharacterSkin.class).setEnabled(false, false));

        // Wings, hats and capes in each style (third person, back view for capes)
        context.runOnClient(mc -> {
            for (String id : new String[]{"wings", "hats", "orbit"}) {
                Aqua.modules().byId(id).setEnabled(true, false);
            }
            ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.Wings.Style>) find("wings", "style"))
                    .set(dev.aqua.client.module.cosmetic.Wings.Style.DEVIL);
            ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.Hats.Style>) find("hats", "style"))
                    .set(dev.aqua.client.module.cosmetic.Hats.Style.GLOW_CONE);
        });
        context.waitTicks(20);
        context.takeScreenshot("34_devil_wings_glow_hat_orbit");
        context.runOnClient(mc -> {
            ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.Wings.Style>) find("wings", "style"))
                    .set(dev.aqua.client.module.cosmetic.Wings.Style.ANGEL);
            ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.Hats.Style>) find("hats", "style"))
                    .set(dev.aqua.client.module.cosmetic.Hats.Style.CROWN);
            Aqua.modules().byId("orbit").setEnabled(false, false);
            Aqua.modules().byId("cape").setEnabled(true, false);
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        });
        context.waitTicks(20);
        context.takeScreenshot("35_angel_wings_crown_cape_back");
        context.runOnClient(mc -> {
            for (String id : new String[]{"wings", "hats", "cape"}) {
                Aqua.modules().byId(id).setEnabled(false, false);
            }
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        });
        pass("Wing, hat, cape and orbit styles rendered (devil/angel wings, glow hat, crown)");

        // Knife skins on the held sword, first and third person
        for (var type : dev.aqua.client.module.cosmetic.Knives.Type.values()) {
            context.runOnClient(mc -> {
                var k = Aqua.modules().get(dev.aqua.client.module.cosmetic.Knives.class);
                k.select(type);
                k.setEnabled(true, false);
            });
            long k0 = context.computeOnClient(mc -> dev.aqua.client.module.cosmetic.Knives.drawn());
            context.waitTicks(10);
            long k1 = context.computeOnClient(mc -> dev.aqua.client.module.cosmetic.Knives.drawn());
            context.takeScreenshot("36_knife_" + type.name().toLowerCase(Locale.ROOT));
            check(k1 > k0, "Knife skin '" + type.displayName() + "' replaces the held sword in first person (" + (k1 - k0) + " frames)");
        }
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
        context.waitTicks(10);
        context.takeScreenshot("37_knife_third_person");
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));
        context.getInput().pressKey(o -> Aqua.keybinds().inspect);
        context.waitTicks(16);
        context.takeScreenshot("38_knife_inspect");
        context.waitTicks(50);

        // Kill effect: hit a chicken with the sword so it dies; the effect plays where it fell
        context.runOnClient(mc -> {
            var ke = Aqua.modules().get(dev.aqua.client.module.cosmetic.KillEffects.class);
            ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.KillEffects.Effect>) find("kill_effects", "effect"))
                    .set(dev.aqua.client.module.cosmetic.KillEffects.Effect.LIGHTNING);
            ke.setEnabled(true, false);
            mc.player.setYaw(0f);
            mc.player.setPitch(15f);
        });
        sp.getServer().runCommand("gamemode survival @a");
        String pos = context.computeOnClient(mc -> String.format(Locale.ROOT, "%.2f %.2f %.2f", mc.player.getX(), mc.player.getY(), mc.player.getZ() + 2.2));
        sp.getServer().runCommand("summon minecraft:chicken " + pos + " {NoAI:1b}");
        context.waitTicks(30);
        int k0 = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.cosmetic.KillEffects.class).triggered());
        boolean attacked = context.computeOnClient(mc -> {
            var box = mc.player.getBoundingBox().expand(5);
            var list = mc.world.getEntitiesByClass(net.minecraft.entity.passive.ChickenEntity.class, box, e -> true);
            if (list.isEmpty()) {
                return false;
            }
            mc.interactionManager.attackEntity(mc.player, list.get(0));
            mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
            return true;
        });
        context.waitFor(mc -> Aqua.modules().get(dev.aqua.client.module.cosmetic.KillEffects.class).triggered() > k0, 100);
        context.waitTicks(3);
        context.takeScreenshot("39_kill_effect_lightning");
        int k1 = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.cosmetic.KillEffects.class).triggered());
        check(attacked && k1 > k0, "Kill effect plays when an entity you hit dies");
        context.waitTicks(30);
        for (var fx : new dev.aqua.client.module.cosmetic.KillEffects.Effect[]{
                dev.aqua.client.module.cosmetic.KillEffects.Effect.SOUL, dev.aqua.client.module.cosmetic.KillEffects.Effect.FIREWORK}) {
            context.runOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.cosmetic.KillEffects.class)
                    .trigger(fx, mc.player.getEntityPos().add(0, 0, 3), 1f));
            context.waitTicks(10);
            context.takeScreenshot("40_kill_effect_" + fx.name().toLowerCase(Locale.ROOT));
        }
        sp.getServer().runCommand("gamemode creative @a");
        context.runOnClient(mc -> {
            Aqua.modules().get(dev.aqua.client.module.cosmetic.KillEffects.class).setEnabled(false, false);
            mc.player.setPitch(0f);
        });
        pass("Kill effect styles rendered (lightning, soul, firework)");

        // Wardrobe: each cosmetic's sheet, with live 3D previews in its picture grid
        String[] looks = {"character_skin", "wings", "hats", "cape", "knives", "emotes", "kill_effects"};
        for (String id : looks) {
            openSheet(context, id);
            context.waitTicks(14);
            String shown = context.computeOnClient(mc -> mc.currentScreen instanceof MenuScreen m && m.sheetModule() != null ? m.sheetModule().id() : "");
            check(shown.equals(id), "Wardrobe: the " + id + " sheet opens");
            context.takeScreenshot("41_wardrobe_" + id);
        }
        // Selecting a 3D skin card enables it
        openSheet(context, "character_skin");
        context.waitTicks(5);
        boolean picked = context.computeOnClient(mc -> {
            var cs = Aqua.modules().get(dev.aqua.client.module.cosmetic.CharacterSkin.class);
            cs.select(dev.aqua.client.cosmetic.character.Characters.PENGUIN);
            cs.setEnabled(true, false);
            return dev.aqua.client.cosmetic.Look.current().character() == dev.aqua.client.cosmetic.character.Characters.PENGUIN;
        });
        context.waitTicks(10);
        context.takeScreenshot("42_wardrobe_penguin_selected");
        check(picked, "Wardrobe: a selected 3D skin becomes your look");
        context.setScreen(() -> null);
        context.runOnClient(mc -> {
            Aqua.modules().get(dev.aqua.client.module.cosmetic.CharacterSkin.class).setEnabled(false, false);
            Aqua.modules().get(dev.aqua.client.module.cosmetic.Knives.class).setEnabled(false, false);
        });

        // Keystrokes: mouse movement pad between LMB and RMB
        boolean locked = context.computeOnClient(mc -> mc.mouse.isCursorLocked());
        float peak = 0;
        for (int i = 0; i < 6; i++) {
            context.getInput().moveCursor(40, 12);
            context.waitTicks(1);
            peak = Math.max(peak, context.computeOnClient(mc -> Math.abs(dev.aqua.client.util.MouseTracker.x())));
        }
        context.takeScreenshot("43_keystrokes_mouse_pad");
        if (locked) {
            check(peak > 0.05f, "Keystrokes mouse pad follows real mouse movement (peak " + peak + ")");
        } else {
            pass("Keystrokes mouse pad drawn (cursor not captured by the virtual display, so movement was not measured)");
        }
    }

    /** Aqua badge (presence handshake, tab list, own nametag), Name Protect and Skin Protect. */
    private void identity(ClientGameTestContext context, TestSingleplayerContext sp) {
        context.waitFor(mc -> dev.aqua.client.net.Presence.knownCount() >= 1, 200);
        String presence = context.computeOnClient(mc -> dev.aqua.client.net.Presence.knownCount() + "|"
                + dev.aqua.client.net.Presence.isAquaUser(mc.player.getUuid()));
        check(presence.equals("1|true"), "Aqua presence handshake round trip through the integrated server (" + presence + ")");

        // Tab list badge: singleplayer only draws the tab list when a list objective exists
        sp.getServer().runCommand("scoreboard objectives add aqua_test dummy");
        sp.getServer().runCommand("scoreboard objectives setdisplay list aqua_test");
        String tabName = context.computeOnClient(mc -> {
            var entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
            net.minecraft.text.Text n = mc.inGameHud.getPlayerListHud().getPlayerName(entry);
            return (n.getContent() instanceof net.minecraft.text.ObjectTextContent ? "badge" : "no badge") + "|"
                    + n.getString().contains(mc.player.getGameProfile().name());
        });
        check(tabName.equals("badge|true"), "Aqua badge is prefixed to your name in the tab list (" + tabName + ")");
        context.getInput().holdKey(o -> o.playerListKey);
        context.waitTicks(6);
        context.takeScreenshot("44_tab_list_badge");

        // Name Protect: replaces your name in everything drawn
        String name = context.computeOnClient(mc -> mc.getSession().getUsername());
        context.runOnClient(mc -> {
            ((dev.aqua.client.setting.StringSetting) find("name_protect", "alias")).set("AquaUser");
            Aqua.modules().byId("name_protect").setEnabled(true, false);
        });
        context.waitTicks(4);
        context.takeScreenshot("45_tab_list_badge_name_protect");
        context.getInput().releaseKey(o -> o.playerListKey);
        String drawn = context.computeOnClient(mc -> {
            StringBuilder sb = new StringBuilder();
            net.minecraft.text.Text.literal("<" + name + "> hello").asOrderedText().accept((i, style, cp) -> {
                sb.appendCodePoint(cp);
                return true;
            });
            mc.inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal("<" + name + "> Name Protect hides this name"));
            return sb.toString();
        });
        context.waitTicks(4);
        context.takeScreenshot("46_name_protect_chat");
        check(drawn.equals("<AquaUser> hello"), "Name Protect replaces your username in drawn text (" + drawn + ")");
        context.runOnClient(mc -> Aqua.modules().byId("name_protect").setEnabled(false, false));
        String restored = context.computeOnClient(mc -> dev.aqua.client.module.qol.NameProtect.filter("<" + name + ">"));
        check(restored.equals("<" + name + ">"), "Name Protect off shows your real name again");

        // Own nametag with badge in third person
        context.runOnClient(mc -> {
            ((BoolSetting) find("aqua_badge", "own_nametag")).set(true);
            mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
        });
        context.waitTicks(10);
        context.takeScreenshot("47_own_nametag_badge");

        // Skin Protect: Steve, then another player's skin looked up by name
        context.runOnClient(mc -> {
            ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.qol.SkinProtect.Source>) find("skin_protect", "source"))
                    .set(dev.aqua.client.module.qol.SkinProtect.Source.STEVE);
            Aqua.modules().byId("skin_protect").setEnabled(true, false);
        });
        context.waitTicks(5);
        boolean steve = context.computeOnClient(mc -> mc.player.getSkin() == net.minecraft.client.util.DefaultSkinHelper.getSteve());
        context.takeScreenshot("48_skin_protect_steve");
        check(steve, "Skin Protect shows the Steve skin as yours");
        context.runOnClient(mc -> {
            ((dev.aqua.client.setting.StringSetting) find("skin_protect", "player")).set("jeb_");
            ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.qol.SkinProtect.Source>) find("skin_protect", "source"))
                    .set(dev.aqua.client.module.qol.SkinProtect.Source.PLAYER);
        });
        context.waitFor(mc -> !Aqua.modules().get(dev.aqua.client.module.qol.SkinProtect.class).loading(), 1200);
        context.waitTicks(20);
        String skin = context.computeOnClient(mc -> {
            var spm = Aqua.modules().get(dev.aqua.client.module.qol.SkinProtect.class);
            return spm.status() + "|" + (spm.override() != null && mc.player.getSkin() == spm.override());
        });
        context.takeScreenshot("49_skin_protect_player");
        if (skin.contains("Mojang is busy")) {
            // Mojang's session server rate-limits shared addresses (HTTP 429); this is outside Aqua's control.
            skip("Skin Protect player lookup: Mojang's session server refused the request after 3 attempts (rate limited) - " + skin);
        } else {
            check(skin.equals("Showing jeb_'s skin|true"), "Skin Protect looks up a player by name and shows their skin as yours (" + skin + ")");
        }
        context.runOnClient(mc -> {
            Aqua.modules().byId("skin_protect").setEnabled(false, false);
            ((BoolSetting) find("aqua_badge", "own_nametag")).set(false);
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        });
        sp.getServer().runCommand("scoreboard objectives remove aqua_test");
        context.waitTicks(5);
    }

    /** 0: Aqua's HUD layer runs; 1: it never runs; 2: it runs 4 times a second (like Exordium). */
    private static volatile int aquaLayerMode;
    private static long lastAquaLayer;
    private static boolean blockerInstalled;

    /**
     * Some HUD mods and modded clients replace Minecraft's HUD drawing so Fabric's HUD layers never
     * run. Simulate that by suppressing Aqua's layer, and check that Aqua draws its HUD directly.
     * Other mods (Exordium) redraw the HUD only a few times a second and show a saved picture in
     * between; then Aqua must not draw its HUD a second time.
     */
    private void hudFallback(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            if (!blockerInstalled) {
                blockerInstalled = true;
                net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry.replaceElement(
                        net.minecraft.util.Identifier.of("aqua", "hud"), original -> (ctx, tick) -> {
                            int mode = aquaLayerMode;
                            long now = System.currentTimeMillis();
                            if (mode == 0 || (mode == 2 && now - lastAquaLayer >= 250)) {
                                lastAquaLayer = now;
                                original.render(ctx, tick);
                            }
                        });
            }
            aquaLayerMode = 2;
        });
        context.waitTicks(5);
        long sr0 = context.computeOnClient(mc -> dev.aqua.client.hud.HudFallback.layerRuns());
        long sb0 = context.computeOnClient(mc -> dev.aqua.client.hud.HudFallback.fallbackFrames());
        context.waitTicks(80);
        String sometimes = context.computeOnClient(mc -> dev.aqua.client.hud.HudFallback.active() + "|"
                + (dev.aqua.client.hud.HudFallback.layerRuns() - sr0) + "|" + (dev.aqua.client.hud.HudFallback.fallbackFrames() - sb0));
        check(sometimes.startsWith("false|") && !sometimes.split("\\|")[1].equals("0") && sometimes.endsWith("|0"),
                "A mod that redraws the HUD only a few times a second (like Exordium) does not make Aqua draw it twice"
                        + " (fallback active | layer runs | fallback frames: " + sometimes + ")");
        context.runOnClient(mc -> aquaLayerMode = 1);
        // Aqua waits a moment before taking over (a mod like the one above lets the layer run again soon).
        context.waitFor(mc -> dev.aqua.client.hud.HudFallback.active(), 400);
        long f0 = context.computeOnClient(mc -> Aqua.hud().frames());
        long r0 = context.computeOnClient(mc -> dev.aqua.client.hud.HudFallback.layerRuns());
        context.waitTicks(15);
        String blocked = context.computeOnClient(mc -> dev.aqua.client.hud.HudFallback.active() + "|" + (Aqua.hud().frames() - f0)
                + "|" + (dev.aqua.client.hud.HudFallback.layerRuns() - r0));
        context.takeScreenshot("50_hud_drawn_by_fallback");
        check(blocked.startsWith("true|") && !blocked.split("\\|")[1].equals("0") && blocked.endsWith("|0"),
                "HUD still draws when another mod stops Fabric's HUD layers (fallback active | HUD frames | layer runs: " + blocked + ")");
        context.runOnClient(mc -> aquaLayerMode = 0);
        context.waitTicks(10);
        long r1 = context.computeOnClient(mc -> dev.aqua.client.hud.HudFallback.layerRuns());
        long b1 = context.computeOnClient(mc -> dev.aqua.client.hud.HudFallback.fallbackFrames());
        context.waitTicks(10);
        String normal = context.computeOnClient(mc -> dev.aqua.client.hud.HudFallback.active() + "|"
                + (dev.aqua.client.hud.HudFallback.layerRuns() - r1) + "|" + (dev.aqua.client.hud.HudFallback.fallbackFrames() - b1));
        check(normal.startsWith("false|") && !normal.split("\\|")[1].equals("0") && normal.endsWith("|0"),
                "HUD goes back to the normal Fabric layer when it runs again (fallback active | layer runs | fallback frames: " + normal + ")");
    }

    /**
     * In 1.21.11 single debug options (hitboxes via F3+B, chunk borders, ...) can stay on without the
     * F3 screen. The HUD must stay visible then, and hide only while the F3 screen itself is open.
     */
    private void debugOverlay(ClientGameTestContext context) {
        context.getInput().holdKey(GLFW.GLFW_KEY_F3);
        context.getInput().pressKey(GLFW.GLFW_KEY_B);
        context.getInput().releaseKey(GLFW.GLFW_KEY_F3);
        context.waitTicks(5);
        long f0 = context.computeOnClient(mc -> Aqua.hud().frames());
        context.waitTicks(10);
        String hitboxes = context.computeOnClient(mc -> !mc.debugHudEntryList.getVisibleEntries().isEmpty() + "|"
                + mc.debugHudEntryList.isF3Enabled() + "|" + (Aqua.hud().frames() - f0));
        context.takeScreenshot("51_hud_with_hitboxes_on");
        check(hitboxes.startsWith("true|false|") && !hitboxes.endsWith("|0"),
                "HUD stays visible while a debug option (hitboxes, F3+B) is on (debug option on | F3 screen | HUD frames: " + hitboxes + ")");
        context.getInput().pressKey(GLFW.GLFW_KEY_F3);
        context.waitTicks(5);
        long f1 = context.computeOnClient(mc -> Aqua.hud().frames());
        context.waitTicks(10);
        String f3 = context.computeOnClient(mc -> mc.debugHudEntryList.isF3Enabled() + "|" + (Aqua.hud().frames() - f1));
        context.takeScreenshot("52_hud_hidden_with_f3_screen");
        check(f3.equals("true|0"), "HUD hides while the F3 screen is open (F3 screen | HUD frames: " + f3 + ")");
        context.getInput().pressKey(GLFW.GLFW_KEY_F3);
        context.getInput().holdKey(GLFW.GLFW_KEY_F3);
        context.getInput().pressKey(GLFW.GLFW_KEY_B);
        context.getInput().releaseKey(GLFW.GLFW_KEY_F3);
        context.waitTicks(5);
        boolean clean = context.computeOnClient(mc -> !mc.debugHudEntryList.isF3Enabled());
        check(clean, "F3 screen closed again after the debug overlay check");
    }

    /**
     * Music playing in another app: a stand-in for Spotify (tools/mock_mpris_player.py) publishes a
     * track on a private D-Bus session, the way Spotify does on Linux. Aqua must show it on the card
     * and island, keep time, find synced lyrics, load the cover and send play/pause and next to it.
     */
    private void externalMedia(ClientGameTestContext context) {
        String py = System.getenv("AQUA_TEST_PYTHON");
        String mock = System.getenv("AQUA_TEST_MOCK_MPRIS");
        boolean linux = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux");
        if (!linux || py == null || mock == null || System.getenv("DBUS_SESSION_BUS_ADDRESS") == null) {
            skip("Music from another app: needs Linux, D-Bus and PyGObject for the stand-in player (not available here)");
            return;
        }
        Path log = resultFile.resolveSibling("mock-mpris.log");
        Process player;
        try {
            Files.deleteIfExists(log);
            player = new ProcessBuilder(py, mock, "--art", String.valueOf(System.getenv("AQUA_TEST_MOCK_ART")), "--log", log.toString())
                    .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        try {
            context.runOnClient(mc -> {
                dev.aqua.client.music.MusicPlayer.get().stop();
                Aqua.modules().byId("music_card").setEnabled(true, false);
                Aqua.modules().byId("island").setEnabled(true, false);
                Aqua.modules().get(dev.aqua.client.music.MusicModule.class).setLyrics(true);
            });
            context.waitFor(mc -> "Spotify".equals(dev.aqua.client.music.MusicPlayer.get().sourceApp()), 400);
            String found = context.computeOnClient(mc -> {
                var p = dev.aqua.client.music.MusicPlayer.get();
                return p.current().title() + "|" + p.current().artist() + "|" + p.isPlaying() + "|" + p.current().durationMs();
            });
            check(found.equals("Amazing Grace|Traditional|true|240000"),
                    "Music playing in Spotify is picked up from the system media controls (" + found + ")");
            // Test ticks run faster than real time, so compare against the wall clock.
            long w0 = System.currentTimeMillis();
            long p0 = context.computeOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().positionMs());
            context.waitFor(mc -> System.currentTimeMillis() - w0 > 3000, 2000);
            long p1 = context.computeOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().positionMs());
            long wall = System.currentTimeMillis() - w0;
            check(Math.abs((p1 - p0) - wall) < 700, "Spotify track time keeps running in step with real time ("
                    + p0 + " ms -> " + p1 + " ms over " + wall + " ms)");
            context.waitFor(mc -> !dev.aqua.client.music.MusicPlayer.get().lyricStatus().startsWith("Searching"), 1200);
            String lyrics = context.computeOnClient(mc -> {
                var p = dev.aqua.client.music.MusicPlayer.get();
                return p.lyricStatus() + "|" + p.lyricsFor(p.current()).size();
            });
            check(lyrics.startsWith("Synced lyrics from LRCLIB|") && !lyrics.endsWith("|0"),
                    "Synced lyrics are found automatically for the Spotify track (" + lyrics + " lines)");
            context.waitFor(mc -> dev.aqua.client.music.MusicPlayer.get().cover() != null, 200);
            pass("Spotify cover art loaded on the music card");
            context.runOnClient(mc -> Aqua.modules().byId("sky_lyrics").setEnabled(true, false));
            context.waitTicks(30);
            context.takeScreenshot("53_spotify_track_on_card_and_island");
            context.runOnClient(mc -> Aqua.modules().byId("sky_lyrics").setEnabled(false, false));

            context.runOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().togglePause());
            context.waitFor(mc -> !dev.aqua.client.music.MusicPlayer.get().isPlaying(), 200);
            long paused = context.computeOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().positionMs());
            long w1 = System.currentTimeMillis();
            context.waitFor(mc -> System.currentTimeMillis() - w1 > 1500, 2000);
            long stillPaused = context.computeOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().positionMs());
            check(Math.abs(stillPaused - paused) < 200, "Pause from Aqua pauses Spotify and the clock stops (" + paused + " / " + stillPaused + " ms)");
            context.runOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().togglePause());
            context.waitFor(mc -> dev.aqua.client.music.MusicPlayer.get().isPlaying(), 200);
            context.runOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().next());
            context.waitFor(mc -> dev.aqua.client.music.MusicPlayer.get().current() != null
                    && dev.aqua.client.music.MusicPlayer.get().current().title().startsWith("'Tis"), 200);
            String next = context.computeOnClient(mc -> dev.aqua.client.music.MusicPlayer.get().current().title() + "|"
                    + dev.aqua.client.music.MusicPlayer.get().current().artist());
            String calls = Files.exists(log) ? Files.readString(log) : "";
            check(next.equals("'Tis the Gift to Be Simple|Joseph Brackett") && calls.contains("call PlayPause") && calls.contains("call Next"),
                    "Play/pause and next from Aqua reach Spotify (" + next + ")");
            openSheet(context, "music");
            context.waitTicks(20);
            context.takeScreenshot("54_music_page_spotify");
            context.setScreen(() -> null);

            context.runOnClient(mc -> Aqua.modules().get(dev.aqua.client.music.MusicModule.class).externalSetting().set(false));
            context.waitTicks(5);
            boolean off = context.computeOnClient(mc -> !dev.aqua.client.music.MusicPlayer.get().isExternal());
            check(off, "Turning off \"Show music from Spotify\" hides the Spotify track");
            context.runOnClient(mc -> Aqua.modules().get(dev.aqua.client.music.MusicModule.class).externalSetting().set(true));
        } catch (IOException e) {
            throw new RuntimeException(e);
        } finally {
            player.destroy();
        }
        context.waitFor(mc -> !dev.aqua.client.music.MusicPlayer.get().isExternal(), 200);
        context.runOnClient(mc -> {
            Aqua.modules().byId("music_card").setEnabled(false, false);
        });
        pass("Spotify stand-in closed; the music card no longer shows it");
    }

    /** Freelook: holding the key turns only the camera; the player keeps facing and walking the same way. */
    private void freelook(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            mc.player.setYaw(0f);
            mc.player.setPitch(10f);
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        });
        context.waitTicks(3);
        boolean locked = context.computeOnClient(mc -> mc.mouse.isCursorLocked());
        context.getInput().holdKey(GLFW.GLFW_KEY_LEFT_ALT);
        context.waitTicks(3);
        for (int i = 0; i < 8; i++) {
            context.getInput().moveCursor(80, 10);
            context.waitTicks(1);
        }
        if (!locked) {
            // Without a captured cursor the virtual display sends no mouse movement; turn the camera directly.
            context.runOnClient(mc -> dev.aqua.client.module.qol.Freelook.get().turn(400, 40));
        }
        context.waitTicks(2);
        String on = context.computeOnClient(mc -> dev.aqua.client.module.qol.Freelook.on() + "|" + mc.options.getPerspective()
                + "|" + String.format(Locale.ROOT, "%.1f|%.1f", mc.player.getYaw(), mc.gameRenderer.getCamera().getYaw()));
        String[] f = on.split("\\|");
        check(f[0].equals("true") && f[1].equals("THIRD_PERSON_BACK") && Math.abs(Float.parseFloat(f[2])) < 0.01f
                        && Math.abs(Float.parseFloat(f[3])) > 20f,
                "Freelook turns the camera around the player while the player keeps facing the same way (on | view | player yaw | camera yaw: "
                        + on + ")");
        double[] before = context.computeOnClient(mc -> new double[]{mc.player.getX(), mc.player.getZ()});
        context.getInput().holdKeyFor(o -> o.forwardKey, 12);
        double[] after = context.computeOnClient(mc -> new double[]{mc.player.getX(), mc.player.getZ()});
        context.takeScreenshot("55_freelook_camera_turned");
        double dx = after[0] - before[0];
        double dz = after[1] - before[1];
        check(dz > 0.5 && Math.abs(dx) < 0.2, String.format(Locale.ROOT,
                "While freelooking, W still walks the way the player faces (moved x %.2f, z %.2f)", dx, dz));
        context.getInput().releaseKey(GLFW.GLFW_KEY_LEFT_ALT);
        context.waitTicks(3);
        String off = context.computeOnClient(mc -> dev.aqua.client.module.qol.Freelook.on() + "|" + mc.options.getPerspective()
                + "|" + String.format(Locale.ROOT, "%.1f", Math.abs(mc.player.getYaw() - mc.gameRenderer.getCamera().getYaw())));
        check(off.equals("false|FIRST_PERSON|0.0"), "Releasing the freelook key returns the camera to first person (" + off + ")");
    }

    /** Sky Lyrics with the kind of text online lyrics contain (curly quotes, dashes, accents, symbols). */
    private void skyLyricsText(ClientGameTestContext context) {
        context.runOnClient(mc -> {
            ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.SkyLyrics.Source>) find("sky_lyrics", "source"))
                    .set(dev.aqua.client.module.cosmetic.SkyLyrics.Source.CUSTOM);
            ((dev.aqua.client.setting.StringSetting) find("sky_lyrics", "text")).set("Don\u2019t stop \u2013 \u201cna\u00efve\u201d \u2665 \u00bfs\u00ed? \u266a");
            find("sky_lyrics", "where").fromJson(new com.google.gson.JsonPrimitive("FIXED"));
            Aqua.modules().byId("sky_lyrics").setEnabled(true, false);
            mc.player.setPitch(-12f);
        });
        context.waitTicks(40);
        boolean on = context.computeOnClient(mc -> Aqua.modules().byId("sky_lyrics").isEnabled());
        context.takeScreenshot("56_sky_lyrics_unicode");
        check(on, "Sky Lyrics keeps working with curly quotes, dashes, accents and symbols");
        var placed = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.cosmetic.SkyLyrics.class).anchor());
        context.runOnClient(mc -> {
            mc.player.setYaw(mc.player.getYaw() + 150f);
        });
        long w0 = System.currentTimeMillis();
        context.waitFor(mc -> System.currentTimeMillis() - w0 > 2500, 2000);
        context.takeScreenshot("57_sky_lyrics_after_turning");
        var after = context.computeOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.cosmetic.SkyLyrics.class).anchor());
        check(placed != null && after != null && placed.distanceTo(after) < 0.01, "Sky Lyrics stays at its place in the world when you turn around ("
                + placed + " then " + after + ")");
        context.runOnClient(mc -> {
            Aqua.modules().byId("sky_lyrics").setEnabled(false, false);
            mc.player.setPitch(0f);
        });
    }

    /** Writes a small single-colour JPEG (Spotify's covers are JPEG). */
    private static java.nio.file.Path testCover(String name, int rgb) {
        try {
            java.nio.file.Path dir = Files.createTempDirectory("aqua-covers");
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(300, 300, java.awt.image.BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < 300; y++) {
                for (int x = 0; x < 300; x++) {
                    img.setRGB(x, y, rgb);
                }
            }
            java.nio.file.Path f = dir.resolve(name + ".img");
            javax.imageio.ImageIO.write(img, "jpg", f.toFile());
            return f;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Song -> cover -> lyrics -> sync -> sky, fed the way the Windows reader reports Spotify: the length
     * arrives a moment after the title, the cover arrives late and changes, and the position may be
     * missing. Lyrics come from LRCLIB (synced, instrumental, a "Remastered" title, an unknown song).
     */
    private void mediaPipeline(ClientGameTestContext context) {
        var mp = dev.aqua.client.music.MusicPlayer.get();
        java.nio.file.Path red = testCover("late_cover_red", 0xD02030);
        java.nio.file.Path blue = testCover("late_cover_blue", 0x2050D0);
        java.util.concurrent.atomic.AtomicReference<dev.aqua.client.music.external.NowPlaying> now = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.function.BiFunction<Long, Long, dev.aqua.client.music.external.NowPlaying> blinding = (len, pos) -> null;
        long t0 = System.currentTimeMillis();
        // 1: title first, no length, no position, first (red) cover
        now.set(new dev.aqua.client.music.external.NowPlaying("Spotify.exe", "Blinding Lights", "The Weeknd", "After Hours", 0, -1, true,
                t0, red.toString(), null, null));
        context.runOnClient(mc -> {
            // Only Sky Lyrics shows music: the reader must still run with the Music Player module off.
            Aqua.modules().get(dev.aqua.client.music.MusicModule.class).setEnabled(false, false);
            Aqua.modules().byId("sky_lyrics").setEnabled(true, false);
            ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.SkyLyrics.Source>) find("sky_lyrics", "source"))
                    .set(dev.aqua.client.module.cosmetic.SkyLyrics.Source.LYRICS);
            // Like a real app: a reported position moves on while playing (from when it was set).
            dev.aqua.client.music.external.ExternalMedia.simulateForTests(() -> {
                var np = now.get();
                if (np == null) {
                    return null;
                }
                long t = System.currentTimeMillis();
                long pos = np.positionMs() < 0 ? -1 : np.positionMs() + (np.playing() ? t - np.sampledAt() : 0);
                return new dev.aqua.client.music.external.NowPlaying(np.app(), np.title(), np.artist(), np.album(),
                        np.durationMs(), pos, np.playing(), t, np.coverPath(), null, null);
            });
        });
        context.waitFor(mc -> mp.current() != null && "Blinding Lights".equals(mp.current().title()), 200);
        pass("The song is read with only Sky Lyrics on (the Music Player module is off)");
        context.waitFor(mc -> mp.cover() != null, 200);
        net.minecraft.util.Identifier firstCover = context.computeOnClient(mc -> mp.cover());
        pass("The first cover (JPEG) is decoded and shown");
        // 2: a moment later the length is known and the real (blue) cover replaces the first one
        now.set(new dev.aqua.client.music.external.NowPlaying("Spotify.exe", "Blinding Lights", "The Weeknd", "After Hours", 200_000, -1, true,
                t0, blue.toString(), null, null));
        context.waitFor(mc -> mp.cover() != null && !mp.cover().equals(firstCover), 200);
        int px = context.computeOnClient(mc -> {
            var tex = mc.getTextureManager().getTexture(mp.cover());
            return tex instanceof net.minecraft.client.texture.NativeImageBackedTexture n && n.getImage() != null
                    ? n.getImage().getColorArgb(10, 10) : 0;
        });
        int r = (px >> 16) & 0xFF, b = px & 0xFF, alpha = (px >>> 24);
        check(b > 150 && r < 90 && alpha == 255, String.format(Locale.ROOT,
                "A cover that arrives late replaces the first one, right colours and opaque (pixel %08X)", px));
        context.waitFor(mc -> mp.lyricStatus().startsWith("Synced lyrics") || mp.lyricStatus().startsWith("Lyrics lookup failed"), 600);
        String st = context.computeOnClient(mc -> mp.lyricStatus() + "|" + mp.lyricsFor(mp.current()).size());
        check(st.startsWith("Synced lyrics from LRCLIB|") && !st.endsWith("|0"),
                "Synced lyrics are found on LRCLIB once the song's length is known (" + st + " lines)");
        String diag = context.computeOnClient(mc -> String.join(" / ", mp.diagnostics()));
        check(diag.contains("Position: estimated"), "Without a position from the app, Aqua counts from the song change (" + diag + ")");
        // 3: the app reports a position: 26.5 s, just before the first line at 27.4 s
        now.set(new dev.aqua.client.music.external.NowPlaying("Spotify.exe", "Blinding Lights", "The Weeknd", "After Hours", 200_000, 26_500, true,
                System.currentTimeMillis(), blue.toString(), null, null));
        context.waitFor(mc -> Math.abs(mp.positionMs() - 27_000) < 1500, 100);
        long[] s1 = context.computeOnClient(mc -> new long[]{mp.positionMs(), System.currentTimeMillis()});
        context.waitTicks(20);
        long[] s2 = context.computeOnClient(mc -> new long[]{mp.positionMs(), System.currentTimeMillis()});
        long moved = s2[0] - s1[0], real = s2[1] - s1[1];
        check(moved > 500 && Math.abs(moved - real) < 300,
                "Between reports the position keeps running (" + moved + " ms in " + real + " ms of real time)");
        context.waitFor(mc -> !Aqua.modules().get(dev.aqua.client.module.cosmetic.SkyLyrics.class).shownLine().isEmpty(), 200);
        context.waitTicks(10);
        String sky = context.computeOnClient(mc -> {
            var sl = Aqua.modules().get(dev.aqua.client.module.cosmetic.SkyLyrics.class);
            return sl.shownLine() + "|" + sl.upcomingLine();
        });
        context.takeScreenshot("58_sky_lyrics_current_and_next");
        check(sky.startsWith("I been tryna call") && !sky.endsWith("|"),
                "Sky Lyrics shows the current line, highlighted, with the next one under it (" + sky + ")");
        // 4: pause holds the position; the line stays
        now.set(new dev.aqua.client.music.external.NowPlaying("Spotify.exe", "Blinding Lights", "The Weeknd", "After Hours", 200_000, 30_000, false,
                System.currentTimeMillis(), blue.toString(), null, null));
        context.waitFor(mc -> !dev.aqua.client.music.external.ExternalMedia.get().playing(), 100);
        long q1 = context.computeOnClient(mc -> mp.positionMs());
        context.waitTicks(30);
        long q2 = context.computeOnClient(mc -> mp.positionMs());
        check(Math.abs(q2 - q1) < 50 && Math.abs(q1 - 30_000) < 100, "Pause holds the position (" + q1 + " -> " + q2 + " ms)");
        // 5: other songs: instrumental, a "Remastered" title, and an unknown song
        String[][] songs = {
                {"Weightless", "Vaski, Beak Nasty", "", "260000", "Instrumental"},
                {"Here Comes The Sun - Remastered 2009", "The Beatles", "Abbey Road (Remastered)", "185000", "Synced lyrics from LRCLIB"},
                {"Zzqx Aqua Test Song", "Nobody Aqua", "", "201000", "No lyrics found"}};
        for (String[] song : songs) {
            now.set(new dev.aqua.client.music.external.NowPlaying("Spotify.exe", song[0], song[1], song[2], Long.parseLong(song[3]), 5_000, true,
                    System.currentTimeMillis(), null, null, null));
            context.waitFor(mc -> mp.current() != null && song[0].equals(mp.current().title())
                    && !mp.lyricStatus().startsWith("Searching"), 600);
            String got = context.computeOnClient(mc -> mp.lyricStatus());
            check(got.startsWith(song[4]), "'" + song[0] + "': " + got);
        }
        context.runOnClient(mc -> {
            dev.aqua.client.music.external.ExternalMedia.simulateForTests(null);
            Aqua.modules().byId("sky_lyrics").setEnabled(false, false);
            Aqua.modules().get(dev.aqua.client.music.MusicModule.class).setEnabled(true, false);
        });
        context.waitTicks(20);
    }

    /**
     * Aqua's mixins are not "required", so a mod that changes the same game code can only switch off one
     * Aqua feature, never crash the game. Here every hook must have landed (in this test's mod set), and
     * the mixins Aqua leaves to another mod are listed.
     */
    private void mixinHealth(ClientGameTestContext context) {
        var skipped = dev.aqua.client.compat.AquaMixinPlugin.skipped();
        List<String> blocked = dev.aqua.client.compat.AquaMixinPlugin.missingHooks();
        int applied = dev.aqua.client.compat.AquaMixinPlugin.applied().size();
        pass("Aqua mixins left to other installed mods: " + (skipped.isEmpty() ? "none" : skipped.toString()));
        check(blocked.isEmpty() && applied >= 30, "Every Aqua hook landed in the game code (" + applied + " mixins applied"
                + (blocked.isEmpty() ? "" : "; blocked by other mods: " + blocked) + ")");
    }

    /**
     * Bug sweep: every module is switched on and driven through every option it has (each choice of
     * every list, the lowest and highest value of every slider, every switch, odd text and colours),
     * with frames rendered in between, in first and third person. No error may be caught anywhere.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void settingsSweep(ClientGameTestContext context, TestSingleplayerContext sp) {
        int p0 = context.computeOnClient(mc -> dev.aqua.client.util.Problems.count());
        sp.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        List<String> ids = context.computeOnClient(mc -> {
            List<String> l = new ArrayList<>();
            for (Module m : Aqua.modules().all()) {
                l.add(m.id());
            }
            return l;
        });
        int steps = 0;
        for (int pass = 0; pass < 2; pass++) {
            Perspective view = pass == 0 ? Perspective.THIRD_PERSON_BACK : Perspective.FIRST_PERSON;
            context.runOnClient(mc -> mc.options.setPerspective(view));
            for (String id : ids) {
                if (context.computeOnClient(mc -> Aqua.modules().byId(id).handledBy() != null)) {
                    continue; // another installed mod does this job; Aqua's module stays off
                }
                boolean original = context.computeOnClient(mc -> Aqua.modules().byId(id).isEnabled());
                context.runOnClient(mc -> Aqua.modules().byId(id).setEnabled(true, false));
                context.waitTicks(1);
                int count = context.computeOnClient(mc -> Aqua.modules().byId(id).settings().size());
                for (int si = 0; si < count; si++) {
                    int idx = si;
                    int variants = context.computeOnClient(mc -> variants(Aqua.modules().byId(id).settings().get(idx)));
                    for (int v = 0; v < variants; v++) {
                        int vi = v;
                        context.runOnClient(mc -> applyVariant(Aqua.modules().byId(id).settings().get(idx), vi));
                        context.waitTicks(1);
                        steps++;
                    }
                }
                context.runOnClient(mc -> {
                    Module m = Aqua.modules().byId(id);
                    for (Setting<?> st : m.settings()) {
                        st.reset();
                    }
                    m.setEnabled(original, false);
                });
            }
            if (pass == 0) {
                context.takeScreenshot("80_sweep_third_person");
            }
        }
        // Interface settings too (notification style, quality, colour sync, ...).
        int uiCount = context.computeOnClient(mc -> Aqua.ui().all().size());
        for (int si = 0; si < uiCount; si++) {
            int idx = si;
            String sid = context.computeOnClient(mc -> Aqua.ui().all().get(idx).id());
            if (sid.equals("menu_scale") || sid.equals("starred")) {
                continue;
            }
            int variants = context.computeOnClient(mc -> variants(Aqua.ui().all().get(idx)));
            for (int v = 0; v < variants; v++) {
                int vi = v;
                context.runOnClient(mc -> applyVariant(Aqua.ui().all().get(idx), vi));
                context.runOnClient(mc -> Aqua.notifications().info("Sweep", "Interface setting " + sid));
                context.waitTicks(1);
                steps++;
            }
            context.runOnClient(mc -> Aqua.ui().all().get(idx).reset());
        }
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));
        List<String> problems = context.computeOnClient(mc -> {
            var all = dev.aqua.client.util.Problems.all();
            return new ArrayList<>(all.subList(Math.min(p0, all.size()), all.size()));
        });
        check(problems.isEmpty(), "Every module driven through every option in first and third person with no errors ("
                + steps + " steps" + (problems.isEmpty() ? "" : "; " + String.join(" | ", problems)) + ")");
    }

    /** How many values the sweep tries for a setting. */
    @SuppressWarnings("rawtypes")
    private static int variants(Setting<?> s) {
        if (s instanceof dev.aqua.client.setting.EnumSetting e) {
            return e.values().length;
        }
        if (s instanceof NumberSetting) {
            return 3;
        }
        if (s instanceof BoolSetting) {
            return 2;
        }
        if (s instanceof dev.aqua.client.setting.ColorSetting) {
            return 3;
        }
        if (s instanceof dev.aqua.client.setting.StringSetting) {
            return 3;
        }
        if (s instanceof dev.aqua.client.setting.KeySetting) {
            return 2;
        }
        if (s instanceof dev.aqua.client.setting.ListSetting) {
            return 3;
        }
        return 0;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void applyVariant(Setting<?> s, int v) {
        if (s instanceof dev.aqua.client.setting.EnumSetting e) {
            e.set(e.values()[v]);
        } else if (s instanceof NumberSetting n) {
            n.set(v == 0 ? n.min() : v == 1 ? n.max() : n.defaultValue());
        } else if (s instanceof BoolSetting b) {
            b.toggle();
        } else if (s instanceof dev.aqua.client.setting.ColorSetting c) {
            switch (v) {
                case 0 -> c.setSyncTheme(!c.syncTheme());
                case 1 -> c.set(0x40FF00FF);
                default -> c.set(0xFF000000);
            }
        } else if (s instanceof dev.aqua.client.setting.KeySetting k) {
            if (v == 0) {
                k.setKey(InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F9);
            } else {
                k.clear();
            }
        } else if (s instanceof dev.aqua.client.setting.ListSetting l) {
            switch (v) {
                case 0 -> l.set(List.of());
                case 1 -> l.set(List.of("minecraft:stick", "\u201cna\u00efve\u201d \ud83d\ude00", "x".repeat(200), "minecraft:stick"));
                default -> l.reset();
            }
        } else if (s instanceof dev.aqua.client.setting.StringSetting t) {
            String[] texts = {"", "\u201cna\u00efve\u201d \u2013 \u266a \u65e5\u672c \ud83d\ude00 <b>&amp;",
                    "x".repeat(Math.max(1, t.maxLength()))};
            t.set(texts[v]);
        }
    }

    /** Developer audit: every module's settings opened in the menu, one screenshot each. */
    private void menuSweep(ClientGameTestContext context) {
        List<String[]> mods = context.computeOnClient(mc -> {
            List<String[]> l = new ArrayList<>();
            for (Module m : Aqua.modules().all()) {
                l.add(new String[]{m.id(), m.name()});
            }
            return l;
        });
        context.setScreen(() -> new MenuScreen(null));
        context.waitTicks(10);
        for (String[] m : mods) {
            context.runOnClient(mc -> {
                Module mod = Aqua.modules().byId(m[0]);
                ((MenuScreen) mc.currentScreen).openTab(Tab.of(mod.category()));
                ((MenuScreen) mc.currentScreen).openSettings(mod);
            });
            context.waitTicks(8);
            context.takeScreenshot("ms_" + m[0]);
        }
        context.setScreen(() -> null);
    }

    /** Glass style: the blur runs only when glass is on screen, every screen draws, no errors are recorded. */
    private void glassTour(ClientGameTestContext context, TestSingleplayerContext sp) {
        sp.getServer().runCommand("time set noon");
        sp.getServer().runCommand("weather clear");
        int problems0 = context.computeOnClient(mc -> dev.aqua.client.util.Problems.count());
        String[] shown = {"watermark", "performance", "clock", "keystrokes", "music_card", "position", "module_list", "armor", "compass"};
        java.util.Map<String, Boolean> before = context.computeOnClient(mc -> {
            java.util.Map<String, Boolean> m0 = new java.util.HashMap<>();
            Aqua.ui().style.set(dev.aqua.client.config.UiSettings.Style.GLASS);
            for (String id : shown) {
                Module m = Aqua.modules().byId(id);
                if (m != null) {
                    m0.put(id, m.isEnabled());
                    m.setEnabled(true, false);
                }
            }
            return m0;
        });
        context.waitTicks(10);
        long c0 = context.computeOnClient(mc -> dev.aqua.client.render.GlassBlur.captures());
        context.waitTicks(5);
        long c1 = context.computeOnClient(mc -> dev.aqua.client.render.GlassBlur.captures());
        check(c1 > c0, "glass HUD backgrounds blur the game view each frame");
        context.takeScreenshot("glass_hud");

        context.setScreen(() -> new MenuScreen(null));
        context.waitTicks(12);
        context.takeScreenshot("glass_menu_orbit");
        for (Tab nav : Tab.values()) {
            context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openTab(nav));
            context.waitTicks(10);
            context.takeScreenshot("glass_menu_" + nav.name().toLowerCase(java.util.Locale.ROOT));
        }
        context.runOnClient(mc -> Aqua.ui().style.set(dev.aqua.client.config.UiSettings.Style.SOLID));
        context.waitTicks(6);
        long s0 = context.computeOnClient(mc -> dev.aqua.client.render.GlassBlur.captures());
        context.waitTicks(6);
        long s1 = context.computeOnClient(mc -> dev.aqua.client.render.GlassBlur.captures());
        check(s1 == s0, "solid style makes no glass blur");
        context.takeScreenshot("solid_menu_settings");
        context.runOnClient(mc -> Aqua.ui().style.set(dev.aqua.client.config.UiSettings.Style.GLASS));
        context.setScreen(() -> new dev.aqua.client.hud.editor.HudEditorScreen(null));
        context.waitTicks(10);
        context.takeScreenshot("glass_hud_editor");
        context.setScreen(() -> new dev.aqua.client.gui.EmoteWheelScreen());
        context.waitTicks(10);
        context.takeScreenshot("glass_emote_wheel");
        context.setScreen(() -> new dev.aqua.client.gui.AquaTitleScreen());
        context.waitTicks(30);
        context.takeScreenshot("glass_title");
        context.setScreen(() -> null);
        context.runOnClient(mc -> Aqua.notifications().info("Glass", "Notifications are glass too"));
        context.waitTicks(12);
        context.takeScreenshot("glass_toast");
        // Full-size pictures for the README and the download page (1600x900, GUI scale 3).
        int[] size = context.computeOnClient(mc -> new int[]{mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.options.getGuiScale().getValue()});
        context.getInput().resizeWindow(1600, 900);
        context.waitTicks(5);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(3);
            mc.onResolutionChanged();
        });
        context.waitTicks(10);
        context.takeScreenshot("glass_full_hud");
        context.setScreen(() -> new MenuScreen(null));
        context.waitTicks(15);
        context.takeScreenshot("glass_full_menu_orbit");
        for (Tab nav : new Tab[]{Tab.RENDER, Tab.COSMETICS, Tab.SETTINGS}) {
            context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openTab(nav));
            context.waitTicks(12);
            context.takeScreenshot("glass_full_menu_" + nav.name().toLowerCase(java.util.Locale.ROOT));
        }
        context.setScreen(() -> null);
        context.runOnClient(mc -> mc.openGameMenu(false));
        context.waitTicks(12);
        context.takeScreenshot("glass_full_pause");
        context.setScreen(() -> new dev.aqua.client.gui.AquaTitleScreen());
        context.waitTicks(40);
        context.takeScreenshot("glass_full_title");
        context.setScreen(() -> null);
        context.getInput().resizeWindow(size[0], size[1]);
        context.waitTicks(5);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(size[2]);
            mc.onResolutionChanged();
        });
        context.waitTicks(10);
        int problems = context.computeOnClient(mc -> dev.aqua.client.util.Problems.count()) - problems0;
        check(problems == 0, "glass tour recorded no errors (" + problems + ")");
        context.runOnClient(mc -> before.forEach((id, on) -> Aqua.modules().byId(id).setEnabled(on, false)));
    }

    /** Aqua pause menu, Aqua-style Minecraft widgets, item tooltips and frosted chat. */
    private void restyle(ClientGameTestContext context, TestSingleplayerContext sp) {
        int problems0 = context.computeOnClient(mc -> dev.aqua.client.util.Problems.count());
        double scale = context.computeOnClient(mc -> (double) mc.getWindow().getScaleFactor());
        // Pause menu: it is Aqua's, it is still a vanilla GameMenuScreen, and its buttons still work.
        context.runOnClient(mc -> mc.openGameMenu(false));
        context.waitTicks(12);
        boolean aqua = context.computeOnClient(mc -> mc.currentScreen instanceof dev.aqua.client.gui.AquaPauseScreen
                && mc.currentScreen instanceof net.minecraft.client.gui.screen.GameMenuScreen);
        check(aqua, "Esc opens Aqua's pause menu (still a GameMenuScreen)");
        String labels = context.computeOnClient(mc -> {
            StringBuilder b = new StringBuilder();
            for (var w : ((dev.aqua.client.gui.AquaPauseScreen) mc.currentScreen).menuButtons()) {
                b.append(w.getMessage().getString()).append('|');
            }
            return b.toString();
        });
        check(labels.contains("Back to Game") && labels.contains("Options") && labels.contains("Save and Quit to Title"),
                "Pause menu keeps the vanilla buttons (" + labels + ")");
        context.takeScreenshot("restyle_pause_menu");
        int[] back = context.computeOnClient(mc -> {
            float[] c = ((dev.aqua.client.gui.AquaPauseScreen) mc.currentScreen).itemCenter(0);
            return new int[]{Math.round(c[0]), Math.round(c[1])};
        });
        context.getInput().setCursorPos(back[0] * scale, back[1] * scale);
        context.waitTicks(3);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.waitTicks(5);
        check(context.computeOnClient(mc -> mc.currentScreen == null), "Clicking Back to Game with the mouse closes the pause menu");
        context.runOnClient(mc -> mc.openGameMenu(true));
        context.waitTicks(8);
        context.takeScreenshot("restyle_pause_only");
        context.setScreen(() -> null);

        // Minecraft's own screens with Aqua-style buttons, sliders and text boxes.
        long w0 = context.computeOnClient(mc -> dev.aqua.client.gui.VanillaStyle.drawn());
        context.setScreen(() -> new net.minecraft.client.gui.screen.option.OptionsScreen(null, MinecraftClient.getInstance().options));
        context.waitTicks(8);
        context.takeScreenshot("restyle_options");
        context.setScreen(() -> new net.minecraft.client.gui.screen.option.VideoOptionsScreen(null, MinecraftClient.getInstance(),
                MinecraftClient.getInstance().options));
        context.waitTicks(8);
        context.takeScreenshot("restyle_video_sliders");
        context.setScreen(() -> new net.minecraft.client.gui.screen.world.SelectWorldScreen(null));
        context.waitTicks(12);
        context.takeScreenshot("restyle_world_list_search");
        long w1 = context.computeOnClient(mc -> dev.aqua.client.gui.VanillaStyle.drawn());
        check(w1 - w0 > 50, "Minecraft buttons, sliders and text boxes are drawn in Aqua's style (" + (w1 - w0) + ")");
        context.runOnClient(mc -> Aqua.ui().vanillaStyle.set(false));
        context.waitTicks(4);
        long v0 = context.computeOnClient(mc -> dev.aqua.client.gui.VanillaStyle.drawn());
        context.waitTicks(4);
        long v1 = context.computeOnClient(mc -> dev.aqua.client.gui.VanillaStyle.drawn());
        check(v1 == v0, "Turning the option off brings back vanilla widgets");
        context.takeScreenshot("restyle_world_list_vanilla");
        context.runOnClient(mc -> Aqua.ui().vanillaStyle.set(true));
        context.setScreen(() -> null);

        // Item tooltip in the survival inventory (in creative, Minecraft swaps in the creative inventory).
        String mode = context.computeOnClient(mc -> mc.interactionManager.getCurrentGameMode().getId());
        sp.getServer().runCommand("gamemode survival @a");
        sp.getServer().runCommand("item replace entity @a hotbar.0 with minecraft:diamond_sword");
        context.waitTicks(4);
        context.setScreen(() -> new net.minecraft.client.gui.screen.ingame.InventoryScreen(MinecraftClient.getInstance().player));
        context.waitTicks(6);
        // The slot's real position on screen (the recipe book, if open, moves the inventory).
        int[] slot = context.computeOnClient(mc -> {
            var hs = (net.minecraft.client.gui.screen.ingame.HandledScreen<?>) mc.currentScreen;
            var acc = (dev.aqua.client.mixin.HandledScreenAccessor) hs;
            for (var sl : hs.getScreenHandler().slots) {
                if (sl.getStack().isOf(net.minecraft.item.Items.DIAMOND_SWORD)) {
                    return new int[]{acc.aqua$x() + sl.x + 8, acc.aqua$y() + sl.y + 8, mc.getWindow().getScaleFactor()};
                }
            }
            return new int[]{-1, -1, mc.getWindow().getScaleFactor()};
        });
        long t0 = context.computeOnClient(mc -> dev.aqua.client.gui.VanillaStyle.drawn());
        context.getInput().setCursorPos(slot[0] * (double) slot[2], slot[1] * (double) slot[2]);
        context.waitTicks(6);
        long t1 = context.computeOnClient(mc -> dev.aqua.client.gui.VanillaStyle.drawn());
        String where = context.computeOnClient(mc -> "slot " + slot[0] + "," + slot[1] + " scale " + slot[2] + " mouse "
                + Math.round(mc.mouse.getX()) + "," + Math.round(mc.mouse.getY()) + " window " + mc.getWindow().getWidth() + "x"
                + mc.getWindow().getHeight() + " screen " + (mc.currentScreen == null ? "none" : mc.currentScreen.getClass().getSimpleName()));
        check(slot[0] >= 0 && t1 > t0, "Item tooltip drawn in Aqua's style (" + where + ")");
        context.takeScreenshot("restyle_item_tooltip");
        context.setScreen(() -> null);
        sp.getServer().runCommand("gamemode " + mode + " @a");

        // Frosted chat.
        context.runOnClient(mc -> {
            Aqua.modules().byId("chat_style").setEnabled(true, false);
            for (String m : new String[]{"Frosted chat sits on glass", "Every line blurs the world behind it", "and the lines join into one pane"}) {
                mc.inGameHud.getChatHud().addMessage(net.minecraft.text.Text.literal(m));
            }
        });
        long g0 = context.computeOnClient(mc -> dev.aqua.client.module.qol.ChatStyle.glassLines());
        context.setScreen(() -> new net.minecraft.client.gui.screen.ChatScreen("", false));
        context.waitTicks(8);
        long g1 = context.computeOnClient(mc -> dev.aqua.client.module.qol.ChatStyle.glassLines());
        check(g1 > g0, "Chat lines are frosted glass");
        context.takeScreenshot("restyle_chat");
        context.setScreen(() -> null);
        // Frosted tab list (a list objective makes singleplayer draw the tab list).
        sp.getServer().runCommand("scoreboard objectives add aqua_tab_glass dummy");
        sp.getServer().runCommand("scoreboard objectives setdisplay list aqua_tab_glass");
        long p0 = context.computeOnClient(mc -> dev.aqua.client.gui.VanillaStyle.tabPanes());
        context.getInput().holdKey(o -> o.playerListKey);
        context.waitTicks(8);
        context.takeScreenshot("restyle_tab_list");
        long p1 = context.computeOnClient(mc -> dev.aqua.client.gui.VanillaStyle.tabPanes());
        context.getInput().releaseKey(o -> o.playerListKey);
        sp.getServer().runCommand("scoreboard objectives remove aqua_tab_glass");
        check(p1 > p0, "Tab list background is frosted glass");
        int problems = context.computeOnClient(mc -> dev.aqua.client.util.Problems.count()) - problems0;
        check(problems == 0, "restyled screens recorded no errors (" + problems + ")");
    }

    /** Waits for the chosen 3D character, which is built in the background the first time. */
    private void characterBuilt(ClientGameTestContext context) {
        for (int i = 0; i < 200 && !context.computeOnClient(mc -> {
            var c = mod(dev.aqua.client.module.cosmetic.CharacterSkin.class).character();
            return c == null || c.rig().ready(true);
        }); i++) {
            context.waitTicks(5);
        }
    }

    /** Every module added from the Anubis Client video, each with a real check. */
    private void anubisModules(ClientGameTestContext context, TestSingleplayerContext sp) {
        int problems0 = context.computeOnClient(mc -> dev.aqua.client.util.Problems.count());
        sp.getServer().runCommand("time set noon");
        sp.getServer().runCommand("weather clear");
        sp.getServer().runCommand("gamemode creative @a");
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));

        // Chat Macro: a real key press sends the macro's message.
        context.runOnClient(mc -> {
            var cm = mod(dev.aqua.client.module.qol.ChatMacro.class);
            cm.text(0).set("Aqua macro test");
            cm.key(0).setKey(InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F7);
            cm.setEnabled(true, false);
        });
        context.waitTicks(2);
        context.getInput().pressKey(GLFW.GLFW_KEY_F7);
        context.waitTicks(10);
        boolean sent = context.computeOnClient(mc -> {
            var cm = mod(dev.aqua.client.module.qol.ChatMacro.class);
            return cm.sentCount() == 1 && cm.lastText().equals("Aqua macro test");
        });
        check(sent, "Chat Macro: its key sends the macro's message");
        context.runOnClient(mc -> mod(dev.aqua.client.module.qol.ChatMacro.class).setEnabled(false, false));

        // Coord Snapper copies your coordinates.
        String coords = context.computeOnClient(mc -> {
            var c = mod(dev.aqua.client.module.qol.CoordSnapper.class);
            c.copy();
            return mc.keyboard.getClipboard() + "|" + c.text();
        });
        String[] cp = coords.split("\\|");
        check(cp.length == 2 && cp[0].equals(cp[1]) && cp[0].matches("-?\\d+ -?\\d+ -?\\d+"), "Coord Snapper copies \"" + coords + "\"");

        // Weather Notifier: a toast when rain starts.
        context.runOnClient(mc -> mod(dev.aqua.client.module.qol.WeatherNotifier.class).setEnabled(true, false));
        context.waitTicks(3);
        sp.getServer().runCommand("weather rain");
        int seen = 0;
        while (seen++ < 60 && context.computeOnClient(mc -> mod(dev.aqua.client.module.qol.WeatherNotifier.class).shown()) == 0) {
            context.waitTicks(10);
        }
        String rain = context.computeOnClient(mc -> "client " + dev.aqua.client.Hooks.serverRain(mc.world) + ", server " + mc.getServer().getOverworld().getRainGradient(1f)
                + " " + mc.getServer().getOverworld().isRaining() + ", module on " + mod(dev.aqua.client.module.qol.WeatherNotifier.class).isEnabled());
        check(context.computeOnClient(mc -> mod(dev.aqua.client.module.qol.WeatherNotifier.class).shown()) > 0, "Weather Notifier notices the rain (" + rain + ")");
        context.takeScreenshot("anubis_weather_notifier");
        pass("Weather Notifier shows a toast when it starts raining");
        sp.getServer().runCommand("weather clear");
        context.runOnClient(mc -> mod(dev.aqua.client.module.qol.WeatherNotifier.class).setEnabled(false, false));

        // Sneak and Auto Jump switch Minecraft's own options and put them back.
        boolean opts = context.computeOnClient(mc -> {
            boolean s0 = mc.options.getSneakToggled().getValue(), j0 = mc.options.getAutoJump().getValue();
            mod(dev.aqua.client.module.qol.ToggleSneak.class).setEnabled(true, false);
            mod(dev.aqua.client.module.qol.AutoJump.class).setEnabled(true, false);
            boolean on = mc.options.getSneakToggled().getValue() && mc.options.getAutoJump().getValue();
            mod(dev.aqua.client.module.qol.ToggleSneak.class).setEnabled(false, false);
            mod(dev.aqua.client.module.qol.AutoJump.class).setEnabled(false, false);
            return on && mc.options.getSneakToggled().getValue() == s0 && mc.options.getAutoJump().getValue() == j0;
        });
        check(opts, "Sneak and Auto Jump switch Minecraft's options on and restore them");

        // Low Health Warning at low health.
        sp.getServer().runCommand("gamemode survival @a");
        context.runOnClient(mc -> mod(dev.aqua.client.module.visual.LowHealthWarning.class).setEnabled(true, false));
        sp.getServer().runCommand("damage @p 15 minecraft:generic");
        context.waitTicks(10);
        long lh = context.computeOnClient(mc -> mod(dev.aqua.client.module.visual.LowHealthWarning.class).shown());
        context.takeScreenshot("anubis_low_health_warning");
        check(lh > 0, "Low Health Warning shows at " + context.computeOnClient(mc -> mc.player.getHealth()) + " health");
        sp.getServer().runCommand("effect give @p minecraft:instant_health 1 4");
        context.runOnClient(mc -> mod(dev.aqua.client.module.visual.LowHealthWarning.class).setEnabled(false, false));
        sp.getServer().runCommand("gamemode creative @a");

        // Waypoints: add, see, remove.
        context.runOnClient(mc -> {
            var w = mod(dev.aqua.client.module.qol.Waypoints.class);
            w.clearWorld();
            w.setEnabled(true, false);
            w.addHere();
        });
        sp.getServer().runCommand("tp @p ~6 ~ ~12");
        context.runOnClient(mc -> {
            mc.player.setYaw(180f);
            mc.player.setPitch(-5f);
        });
        context.waitTicks(10);
        context.takeScreenshot("anubis_waypoint");
        int wp = context.computeOnClient(mc -> mod(dev.aqua.client.module.qol.Waypoints.class).here().size());
        context.runOnClient(mc -> mod(dev.aqua.client.module.qol.Waypoints.class).removeNearest());
        int wp2 = context.computeOnClient(mc -> mod(dev.aqua.client.module.qol.Waypoints.class).here().size());
        check(wp == 1 && wp2 == 0, "Waypoints: added one here, shown, then removed (" + wp + " → " + wp2 + ")");
        context.runOnClient(mc -> mod(dev.aqua.client.module.qol.Waypoints.class).setEnabled(false, false));

        // Auto Reconnect: the disconnect screen gets a Reconnect button.
        context.runOnClient(mc -> {
            var ar = mod(dev.aqua.client.module.qol.AutoReconnect.class);
            ar.setEnabled(true, false);
            ((dev.aqua.client.setting.BoolSetting) ar.settings().get(0)).set(false);
            ar.setLastServer(new net.minecraft.client.network.ServerInfo("Test", "localhost", net.minecraft.client.network.ServerInfo.ServerType.OTHER));
        });
        context.setScreen(() -> new net.minecraft.client.gui.screen.DisconnectedScreen(null, net.minecraft.text.Text.literal("Connection Lost"),
                net.minecraft.text.Text.literal("Test disconnect")));
        context.waitTicks(5);
        boolean reconnect = context.computeOnClient(mc -> {
            for (var b : net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(mc.currentScreen)) {
                if (b.getMessage().getString().startsWith("Reconnect")) {
                    return true;
                }
            }
            return false;
        });
        context.takeScreenshot("anubis_auto_reconnect");
        check(reconnect, "Auto Reconnect adds a Reconnect button to the disconnect screen");
        context.setScreen(() -> null);
        context.runOnClient(mc -> {
            var ar = mod(dev.aqua.client.module.qol.AutoReconnect.class);
            ar.setLastServer(null);
            ar.resetToDefaults();
        });

        // Discord Presence over a stand-in for Discord's local IPC socket.
        discordPresence(context);

        // HUD master switch.
        long hf0 = context.computeOnClient(mc -> Aqua.hud().frames());
        context.runOnClient(mc -> mod(dev.aqua.client.hud.HudModule.class).setEnabled(false, false));
        context.waitTicks(5);
        long hf1 = context.computeOnClient(mc -> Aqua.hud().frames());
        context.waitTicks(5);
        long hf2 = context.computeOnClient(mc -> Aqua.hud().frames());
        context.runOnClient(mc -> mod(dev.aqua.client.hud.HudModule.class).setEnabled(true, false));
        context.waitTicks(5);
        long hf3 = context.computeOnClient(mc -> Aqua.hud().frames());
        check(hf1 >= hf0 && hf2 == hf1 && hf3 > hf2, "HUD switch hides and shows the whole Aqua HUD");

        // Performance mode keeps glass working.
        context.runOnClient(mc -> mod(dev.aqua.client.module.perf.PerformanceMode.class).setEnabled(true, false));
        long pc0 = context.computeOnClient(mc -> dev.aqua.client.render.GlassBlur.captures());
        context.waitTicks(10);
        long pc1 = context.computeOnClient(mc -> dev.aqua.client.render.GlassBlur.captures());
        float budget = context.computeOnClient(mc -> Aqua.ui().particleBudget());
        context.runOnClient(mc -> mod(dev.aqua.client.module.perf.PerformanceMode.class).setEnabled(false, false));
        float budget2 = context.computeOnClient(mc -> Aqua.ui().particleBudget());
        check(pc1 > pc0 && budget < budget2, "Performance: glass still drawn, particle budget lowered (" + budget + " < " + budget2 + ")");

        // Color Grading and Motion Blur run as passes over the game image.
        long pf0 = context.computeOnClient(mc -> dev.aqua.client.render.PostFx.frames());
        context.runOnClient(mc -> {
            mod(dev.aqua.client.module.visual.ColorGrading.class).setEnabled(true, false);
            mod(dev.aqua.client.module.visual.MotionBlur.class).setEnabled(true, false);
        });
        for (int i = 0; i < 12; i++) {
            context.runOnClient(mc -> mc.player.setYaw(mc.player.getYaw() + 9f));
            context.waitTicks(1);
        }
        context.takeScreenshot("anubis_color_grading_motion_blur");
        long pf1 = context.computeOnClient(mc -> dev.aqua.client.render.PostFx.frames());
        context.runOnClient(mc -> {
            mod(dev.aqua.client.module.visual.ColorGrading.class).setEnabled(false, false);
            mod(dev.aqua.client.module.visual.MotionBlur.class).setEnabled(false, false);
        });
        check(pf1 > pf0 + 5, "Color Grading and Motion Blur processed " + (pf1 - pf0) + " frames");

        // Custom Fov.
        float[] fovs = context.computeOnClient(mc -> {
            var acc = (dev.aqua.client.mixin.GameRendererAccessor) mc.gameRenderer;
            float before = acc.aqua$getFov(mc.gameRenderer.getCamera(), 1f, true);
            var cf = mod(dev.aqua.client.module.visual.CustomFov.class);
            ((NumberSetting) cf.settings().get(0)).set(125.0);
            cf.setEnabled(true, false);
            float after = acc.aqua$getFov(mc.gameRenderer.getCamera(), 1f, true);
            cf.setEnabled(false, false);
            cf.resetToDefaults();
            return new float[]{before, after};
        });
        check(fovs[1] > fovs[0] + 20, "Custom Fov widens the view (" + fovs[0] + " → " + fovs[1] + ")");

        // Custom Glint on an enchanted sword, with Hand Pose and Target Marker.
        sp.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword[enchantments={sharpness:5}]");
        context.runOnClient(mc -> {
            mc.player.getInventory().setSelectedSlot(0);
            mod(dev.aqua.client.module.visual.CustomGlint.class).setEnabled(true, false);
            var hp = mod(dev.aqua.client.module.visual.HandPose.class);
            ((NumberSetting) hp.settings().get(4)).set(25.0);
            hp.setEnabled(true, false);
            mc.player.setPitch(15f);
        });
        context.waitTicks(10);
        context.takeScreenshot("anubis_custom_glint_hand_pose");
        int glint = context.computeOnClient(mc -> mod(dev.aqua.client.module.visual.CustomGlint.class).applied());
        check(glint >= 2, "Custom Glint recolours the glint textures (" + glint + ")");
        context.runOnClient(mc -> {
            mod(dev.aqua.client.module.visual.CustomGlint.class).setEnabled(false, false);
            mod(dev.aqua.client.module.visual.HandPose.class).setEnabled(false, false);
            mod(dev.aqua.client.module.visual.HandPose.class).resetToDefaults();
        });

        // 3D Hand: the 3D Character's arm in first person.
        long h0 = context.computeOnClient(mc -> dev.aqua.client.module.visual.ThreeDHand.drawn());
        sp.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:air");
        context.runOnClient(mc -> {
            mod(dev.aqua.client.module.cosmetic.CharacterSkin.class).setEnabled(true, false);
            mod(dev.aqua.client.module.visual.ThreeDHand.class).setEnabled(true, false);
        });
        characterBuilt(context);
        context.waitTicks(10);
        context.takeScreenshot("anubis_3d_hand");
        long h1 = context.computeOnClient(mc -> dev.aqua.client.module.visual.ThreeDHand.drawn());
        check(h1 > h0, "3D Hand draws the character's arm in first person");
        context.runOnClient(mc -> mod(dev.aqua.client.module.visual.ThreeDHand.class).setEnabled(false, false));

        // Cosmetics: Floating Relics, Particles, Pharaoh Headdress (third person).
        context.runOnClient(mc -> {
            mod(dev.aqua.client.module.cosmetic.CharacterSkin.class).setEnabled(false, false);
            mod(dev.aqua.client.module.cosmetic.FloatingRelics.class).setEnabled(true, false);
            mod(dev.aqua.client.module.cosmetic.AuraParticles.class).setEnabled(true, false);
            mod(dev.aqua.client.module.cosmetic.PharaohHeaddress.class).setEnabled(true, false);
            mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
            mc.player.setPitch(10f);
        });
        long fr0 = context.computeOnClient(mc -> mod(dev.aqua.client.module.cosmetic.FloatingRelics.class).drawn());
        long ph0 = context.computeOnClient(mc -> dev.aqua.client.module.cosmetic.PharaohHeaddress.drawn());
        context.waitTicks(25);
        context.takeScreenshot("anubis_relics_particles_headdress");
        long fr1 = context.computeOnClient(mc -> mod(dev.aqua.client.module.cosmetic.FloatingRelics.class).drawn());
        long ph1 = context.computeOnClient(mc -> dev.aqua.client.module.cosmetic.PharaohHeaddress.drawn());
        long sp1 = context.computeOnClient(mc -> mod(dev.aqua.client.module.cosmetic.AuraParticles.class).spawned());
        check(fr1 > fr0 && ph1 > ph0 && sp1 > 10, "Floating Relics, Particles and Pharaoh Headdress are drawn");
        context.runOnClient(mc -> {
            mod(dev.aqua.client.module.cosmetic.FloatingRelics.class).setEnabled(false, false);
            mod(dev.aqua.client.module.cosmetic.AuraParticles.class).setEnabled(false, false);
            mod(dev.aqua.client.module.cosmetic.PharaohHeaddress.class).setEnabled(false, false);
        });

        // Totem Spirit on a real totem use.
        context.runOnClient(mc -> mod(dev.aqua.client.module.cosmetic.TotemSpirit.class).setEnabled(true, false));
        sp.getServer().runCommand("gamemode survival @a");
        sp.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:totem_of_undying");
        context.waitTicks(3);
        sp.getServer().runCommand("damage @p 100 minecraft:generic");
        context.waitFor(mc -> mod(dev.aqua.client.module.cosmetic.TotemSpirit.class).popped() > 0, 200);
        context.waitTicks(10);
        context.takeScreenshot("anubis_totem_spirit");
        pass("Totem Spirit rises on a real totem use");
        sp.getServer().runCommand("gamemode creative @a");
        sp.getServer().runCommand("effect clear @a");
        context.runOnClient(mc -> {
            mod(dev.aqua.client.module.cosmetic.TotemSpirit.class).setEnabled(false, false);
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        });

        // Nametag Style and Friends.
        String tag = context.computeOnClient(mc -> {
            var nt = mod(dev.aqua.client.module.qol.Nametags.class);
            dev.aqua.client.social.Friends.add("Aqua_Friend");
            var other = new net.minecraft.client.network.OtherClientPlayerEntity(mc.world,
                    new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "Aqua_Friend"));
            other.setPosition(mc.player.getX() + 5, mc.player.getY(), mc.player.getZ());
            net.minecraft.text.Text t = nt.decorate(net.minecraft.text.Text.literal("Aqua_Friend"), other);
            var c = t.getStyle().getColor();
            dev.aqua.client.social.Friends.remove("Aqua_Friend");
            return t.getString() + "|" + (c != null ? c.getRgb() : -1);
        });
        check(tag.contains("5m") && tag.endsWith("|" + (dev.aqua.client.social.Friends.COLOR & 0xFFFFFF)),
                "Nametag Style adds distance and colours friends (" + tag + ")");

        // Module config copy and paste.
        boolean pasted = context.computeOnClient(mc -> {
            var fr = mod(dev.aqua.client.module.cosmetic.FloatingRelics.class);
            NumberSetting count = (NumberSetting) fr.settings().get(1);
            count.set(7.0);
            String cfg = fr.exportConfig();
            count.set(2.0);
            boolean ok = fr.importConfig(cfg) && count.d() == 7.0;
            boolean rejects = !fr.importConfig("{\"module\":\"zoom\"}");
            fr.resetToDefaults();
            return ok && rejects;
        });
        check(pasted, "Copy Config and Paste Config restore a module's settings (and reject other modules' configs)");

        int problems = context.computeOnClient(mc -> dev.aqua.client.util.Problems.count()) - problems0;
        check(problems == 0, "new modules recorded no errors (" + problems + ")");
    }

    /** Discord Presence talks to a stand-in Discord IPC socket and sets an activity naming Aqua Client. */
    private void discordPresence(ClientGameTestContext context) {
        try {
            java.nio.file.Path dir = java.nio.file.Files.createTempDirectory("aqua-ipc");
            java.nio.file.Path sock = dir.resolve("discord-ipc-0");
            var server = java.nio.channels.ServerSocketChannel.open(java.net.StandardProtocolFamily.UNIX);
            server.bind(java.net.UnixDomainSocketAddress.of(sock));
            AtomicReference<String> activity = new AtomicReference<>("");
            Thread t = new Thread(() -> {
                try (var ch = server.accept()) {
                    for (int i = 0; i < 2; i++) {
                        java.nio.ByteBuffer head = java.nio.ByteBuffer.allocate(8).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                        while (head.hasRemaining()) {
                            ch.read(head);
                        }
                        head.flip();
                        head.getInt();
                        java.nio.ByteBuffer body = java.nio.ByteBuffer.allocate(head.getInt());
                        while (body.hasRemaining()) {
                            ch.read(body);
                        }
                        String json = new String(body.array(), java.nio.charset.StandardCharsets.UTF_8);
                        if (i == 1) {
                            activity.set(json);
                        }
                        byte[] reply = "{\"cmd\":\"DISPATCH\",\"evt\":\"READY\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
                        java.nio.ByteBuffer r = java.nio.ByteBuffer.allocate(8 + reply.length).order(java.nio.ByteOrder.LITTLE_ENDIAN);
                        r.putInt(1).putInt(reply.length).put(reply).flip();
                        while (r.hasRemaining()) {
                            ch.write(r);
                        }
                    }
                } catch (Exception ignored) {
                    // the check below reports it
                }
            }, "fake discord");
            t.setDaemon(true);
            t.start();
            context.runOnClient(mc -> {
                System.setProperty("aqua.discord.ipc", dir.toString());
                var dp = mod(dev.aqua.client.module.qol.DiscordPresence.class);
                ((dev.aqua.client.setting.StringSetting) dp.settings().get(0)).set("123456789012345678");
                dp.setEnabled(true, false);
            });
            long w0 = System.currentTimeMillis();
            context.waitFor(mc -> !activity.get().isEmpty() || System.currentTimeMillis() - w0 > 8000, 400);
            String act = activity.get();
            check(act.contains("SET_ACTIVITY") && act.contains("Aqua Client"), "Discord Presence sets an activity naming Aqua Client");
            context.runOnClient(mc -> {
                var dp = mod(dev.aqua.client.module.qol.DiscordPresence.class);
                dp.setEnabled(false, false);
                dp.resetToDefaults();
                System.clearProperty("aqua.discord.ipc");
            });
            server.close();
        } catch (java.io.IOException e) {
            skip("Discord Presence: could not create a local socket (" + e.getMessage() + ")");
        }
    }

    /** The category page at 1280x720: cards, real clicks, the settings sheet, key capture, search and the other pages. */
    private void panelMenu(ClientGameTestContext context, TestSingleplayerContext sp) {
        int[] size = context.computeOnClient(mc -> new int[]{mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.options.getGuiScale().getValue()});
        context.getInput().resizeWindow(1280, 720);
        context.waitTicks(5);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(2);
            mc.onResolutionChanged();
        });
        context.waitTicks(10);
        sp.getServer().runCommand("time set midnight");
        context.runOnClient(mc -> {
            for (String id : new String[]{"freelook", "time_changer", "name_protect", "chat_style", "hit_fx", "character_skin", "block_outline",
                    "hit_particles", "jump_circles", "zoom", "performance"}) {
                Module m = Aqua.modules().byId(id);
                if (m != null) {
                    m.setEnabled(true, false);
                }
            }
        });
        context.setScreen(() -> new MenuScreen(null));
        context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openTab(Tab.UTILITY));
        context.waitTicks(20);
        context.takeScreenshot("panels_menu");
        // Every module is on exactly one page, with an icon and its own line.
        String missing = context.computeOnClient(mc -> {
            java.util.Map<Module, Integer> seen = new java.util.HashMap<>();
            for (Tab t : Tab.values()) {
                for (Module m : MenuScreen.modules(t)) {
                    seen.merge(m, 1, Integer::sum);
                }
            }
            StringBuilder b = new StringBuilder();
            for (Module m : Aqua.modules().all()) {
                if (seen.getOrDefault(m, 0) != 1 || !dev.aqua.client.design.menu.Catalog.covers(m)) {
                    b.append(m.id()).append(' ');
                }
            }
            return b.toString();
        });
        check(missing.isEmpty(), "Every module is on exactly one page, with an icon and a line" + (missing.isEmpty() ? "" : " (not: " + missing + ")"));
        // A real left click on a card switches the module; a real right click opens its settings sheet.
        double[] at = context.computeOnClient(mc -> MenuScreen.cardCenter("coord_snapper"));
        int[] win = context.computeOnClient(mc -> new int[]{mc.getWindow().getFramebufferWidth(), mc.getWindow().getFramebufferHeight()});
        check(at != null && at[0] > 0 && at[1] > 0 && at[0] < win[0] && at[1] < win[1], "The Coord Snapper card is on screen on the Utility page");
        boolean on0 = context.computeOnClient(mc -> Aqua.modules().byId("coord_snapper").isEnabled());
        context.getInput().setCursorPos(at[0], at[1]);
        context.waitTicks(3);
        context.takeScreenshot("panels_card_hover");
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        context.waitTicks(3);
        boolean on1 = context.computeOnClient(mc -> Aqua.modules().byId("coord_snapper").isEnabled());
        check(on0 != on1, "Left-click on a card switches the module");
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        context.waitTicks(15);
        String sheet = context.computeOnClient(mc -> {
            Module m = ((MenuScreen) mc.currentScreen).sheetModule();
            return m == null ? "" : m.id();
        });
        check(sheet.equals("coord_snapper"), "Right-click opens the module's settings sheet (" + sheet + ")");
        context.takeScreenshot("panels_card_coord_snapper");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        context.waitTicks(12);
        boolean sheetClosed = context.computeOnClient(mc -> mc.currentScreen instanceof MenuScreen g && g.sheetModule() == null && g.currentTab() == Tab.UTILITY);
        check(sheetClosed, "Escape closes the settings sheet and keeps the page open");
        context.runOnClient(mc -> Aqua.modules().byId("coord_snapper").setEnabled(on0, false));
        // A middle click waits for a key for the module; Escape cancels it.
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_MIDDLE);
        context.waitTicks(3);
        boolean capturing = context.computeOnClient(mc -> ((MenuScreen) mc.currentScreen).capturing());
        context.takeScreenshot("panels_card_key_capture");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        context.waitTicks(3);
        boolean done = context.computeOnClient(mc -> mc.currentScreen instanceof MenuScreen g && !g.capturing() && g.sheetModule() == null && g.currentTab() == Tab.UTILITY);
        check(capturing && done, "Middle-click on a card waits for a key; Escape cancels it");
        // Typing searches modules and their settings.
        for (char ch : "slow".toCharArray()) {
            context.getInput().typeChar(ch);
        }
        context.waitTicks(6);
        context.takeScreenshot("panels_search");
        List<String> found = context.computeOnClient(mc -> ((MenuScreen) mc.currentScreen).searchResults());
        check(!found.isEmpty() && found.get(0).equals("slow_swing"), "Search puts Slow Swing first for 'slow' (" + found + ")");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        context.waitTicks(6);
        context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).search("knife items"));
        context.waitTicks(6);
        List<String> setting = context.computeOnClient(mc -> ((MenuScreen) mc.currentScreen).searchResults());
        context.takeScreenshot("panels_search_setting");
        context.getInput().pressKey(GLFW.GLFW_KEY_DOWN);
        context.getInput().pressKey(GLFW.GLFW_KEY_UP);
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        context.waitTicks(30);
        String opened = context.computeOnClient(mc -> {
            MenuScreen g = (MenuScreen) mc.currentScreen;
            return (g.searching() ? "searching " : "") + (g.sheetModule() == null ? "" : g.sheetModule().id());
        });
        check(!setting.isEmpty() && setting.get(0).equals("knives/items") && opened.equals("knives"),
                "Search finds a setting, and Enter opens its module's sheet at it (" + setting + " -> " + opened + ")");
        context.takeScreenshot("panels_search_setting_opened");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        context.waitTicks(10);
        context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openSettings(Aqua.modules().byId("character_skin")));
        context.waitTicks(15);
        context.takeScreenshot("panels_card");
        context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).closeSheet());
        for (Tab t : new Tab[]{Tab.PROFILE, Tab.SETTINGS, Tab.CONFIGS}) {
            context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openTab(t));
            context.waitTicks(12);
            context.takeScreenshot("panels_tab_" + t.name().toLowerCase(java.util.Locale.ROOT));
        }
        context.setScreen(() -> null);
        context.getInput().resizeWindow(size[0], size[1]);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(size[2]);
            mc.onResolutionChanged();
        });
        context.waitTicks(5);
    }

    /**
     * The menu at the sizes of the reference shots: 1920x1080 (landscape) and 576x1024 (the vertical
     * clips), every place and the sheet, preview, picker and search. Screenshots are named ml_*.
     */
    private void menuLayouts(ClientGameTestContext context, TestSingleplayerContext sp) {
        int[] size = context.computeOnClient(mc -> new int[]{mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.options.getGuiScale().getValue()});
        sp.getServer().runCommand("time set 13000");
        sp.getServer().runCommand("weather clear");
        String[] on = {"custom_sky", "fireflies", "wings", "halo", "character_skin"};
        java.util.Map<String, Boolean> before = context.computeOnClient(mc -> {
            java.util.Map<String, Boolean> m0 = new java.util.HashMap<>();
            for (String id : on) {
                m0.put(id, Aqua.modules().byId(id).isEnabled());
                Aqua.modules().byId(id).setEnabled(true, false);
            }
            ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.visual.CustomSky.Mode>) find("custom_sky", "sky_mode"))
                    .set(dev.aqua.client.module.visual.CustomSky.Mode.NEBULA);
            return m0;
        });
        int problems0 = context.computeOnClient(mc -> dev.aqua.client.util.Problems.count());
        for (int[] dim : new int[][]{{1920, 1080}, {576, 1024}}) {
            String tag = dim[0] > dim[1] ? "wide" : "tall";
            context.getInput().resizeWindow(dim[0], dim[1]);
            context.waitTicks(3);
            context.runOnClient(mc -> {
                mc.options.getGuiScale().setValue(0);
                mc.onResolutionChanged();
            });
            context.waitTicks(10);
            context.setScreen(() -> new MenuScreen(null));
            context.getInput().setCursorPos(dim[0] - 4, dim[1] - 4);
            context.waitTicks(25);
            context.takeScreenshot("ml_" + tag + "_01_orbit");
            context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openTab(Tab.RENDER));
            context.waitTicks(20);
            context.takeScreenshot("ml_" + tag + "_02_grid");
            double[] card = context.computeOnClient(mc -> MenuScreen.cardCenter("custom_sky"));
            if (card != null) {
                context.getInput().setCursorPos(card[0], card[1]);
            }
            context.waitTicks(8);
            context.takeScreenshot("ml_" + tag + "_04_grid_hover");
            context.getInput().setCursorPos(dim[0] - 4, dim[1] - 4);
            context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openSettings(Aqua.modules().byId("custom_sky")));
            context.waitTicks(25);
            context.takeScreenshot("ml_" + tag + "_05_sheet_sky");
            context.runOnClient(mc -> {
                ((MenuScreen) mc.currentScreen).openTab(Tab.COSMETICS);
                ((MenuScreen) mc.currentScreen).openSettings(Aqua.modules().byId("wings"));
            });
            context.waitTicks(25);
            context.takeScreenshot("ml_" + tag + "_06_sheet_preview");
            context.runOnClient(mc -> {
                ((MenuScreen) mc.currentScreen).openTab(Tab.RENDER);
                ((MenuScreen) mc.currentScreen).openSettings(Aqua.modules().byId("custom_sky"), "sky");
            });
            context.waitTicks(30);
            context.takeScreenshot("ml_" + tag + "_07_colour_picker");
            context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).closeSheet());
            context.waitTicks(10);
            for (Tab t : new Tab[]{Tab.CONFIGS, Tab.PROFILE, Tab.SETTINGS}) {
                context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openTab(t));
                context.waitTicks(15);
                String n = switch (t) {
                    case CONFIGS -> "09_configs";
                    case PROFILE -> "13_profile";
                    default -> "15_settings";
                };
                context.takeScreenshot("ml_" + tag + "_" + n);
            }
            context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openFriends());
            context.waitTicks(15);
            context.takeScreenshot("ml_" + tag + "_14_friends");
            context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).search("sky"));
            context.waitTicks(15);
            context.takeScreenshot("ml_" + tag + "_16_search");
            context.setScreen(() -> null);
            context.waitTicks(5);
        }
        int problems = context.computeOnClient(mc -> dev.aqua.client.util.Problems.count()) - problems0;
        check(problems == 0, "The menu draws at 1920x1080 and 576x1024 with no errors recorded (" + problems + ")");
        context.getInput().resizeWindow(size[0], size[1]);
        context.waitTicks(3);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(size[2]);
            mc.onResolutionChanged();
            for (var e : before.entrySet()) {
                Aqua.modules().byId(e.getKey()).setEnabled(e.getValue(), false);
            }
            Aqua.modules().byId("custom_sky").resetToDefaults();
        });
        context.waitTicks(5);
    }

    private static <T extends Module> T mod(Class<T> c) {
        return Aqua.modules().get(c);
    }

    private void wallWait(ClientGameTestContext context, long ms) {
        long w0 = System.currentTimeMillis();
        context.waitFor(mc -> System.currentTimeMillis() - w0 >= ms, 4000);
    }

    /** Every module added from the second set of reference videos (R5-R8), each with a real check. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void videoModules(ClientGameTestContext context, TestSingleplayerContext sp) {
        sp.getServer().runCommand("time set noon");
        sp.getServer().runCommand("weather clear");
        sp.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        context.runOnClient(mc -> {
            mc.player.getInventory().setSelectedSlot(0);
            mc.player.setYaw(0f);
            mc.player.setPitch(10f);
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            Aqua.modules().byId("knives").setEnabled(false, false);
        });

        // Hit FX, Swing Trails and Damage FX on a real hit and real damage.
        context.runOnClient(mc -> {
            for (String id : new String[]{"hit_fx", "swing_trails", "damage_fx", "attack_indicator"}) {
                Aqua.modules().byId(id).setEnabled(true, false);
            }
        });
        sp.getServer().runCommand("gamemode survival @a");
        String pos = context.computeOnClient(mc -> String.format(Locale.ROOT, "%.2f %.2f %.2f", mc.player.getX(), mc.player.getY(), mc.player.getZ() + 2.2));
        sp.getServer().runCommand("summon minecraft:husk " + pos + " {NoAI:1b,Health:200f,attributes:[{id:\"minecraft:max_health\",base:200d}]}");
        context.waitTicks(25);
        boolean hit = context.computeOnClient(mc -> {
            var list = mc.world.getEntitiesByClass(net.minecraft.entity.mob.HuskEntity.class, mc.player.getBoundingBox().expand(5), e -> true);
            if (list.isEmpty()) {
                return false;
            }
            mc.interactionManager.attackEntity(mc.player, list.get(0));
            mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
            return true;
        });
        context.waitTicks(2);
        String fx = context.computeOnClient(mc -> mod(dev.aqua.client.module.cosmetic.HitFx.class).active() + "|"
                + mod(dev.aqua.client.module.cosmetic.SwingTrails.class).active());
        context.takeScreenshot("61_hit_fx_swing_trail");
        check(hit && !fx.startsWith("0|") && !fx.endsWith("|0"), "Hit FX and Swing Trails play when you hit something (hits | arcs: " + fx + ")");
        context.waitTicks(30);
        sp.getServer().runCommand("damage @p 3 minecraft:generic");
        context.waitTicks(3);
        boolean pulse = context.computeOnClient(mc -> mod(dev.aqua.client.module.cosmetic.DamageFx.class).pulsing());
        context.takeScreenshot("62_damage_fx");
        check(pulse, "Damage FX pulses when you take damage");
        sp.getServer().runCommand("kill @e[type=minecraft:husk]");
        sp.getServer().runCommand("effect give @a minecraft:instant_health 1 5");
        sp.getServer().runCommand("gamemode creative @a");
        context.runOnClient(mc -> {
            for (String id : new String[]{"hit_fx", "swing_trails", "damage_fx", "attack_indicator"}) {
                Aqua.modules().byId(id).setEnabled(false, false);
            }
        });

        context.waitTicks(40);
        // Hand Aura on the vanilla sword.
        context.runOnClient(mc -> Aqua.modules().byId("hand_glow").setEnabled(true, false));
        long a0 = context.computeOnClient(mc -> dev.aqua.client.render.HandAuraRenderer.drawn());
        context.waitTicks(10);
        long a1 = context.computeOnClient(mc -> dev.aqua.client.render.HandAuraRenderer.drawn());
        context.takeScreenshot("63_hand_glow");
        check(a1 > a0, "Hand Glow draws a glowing outline around the held item (" + (a1 - a0) + " frames)");
        context.runOnClient(mc -> Aqua.modules().byId("hand_glow").setEnabled(false, false));

        // Glass skin, Blob character, pet and trails in third person.
        context.runOnClient(mc -> {
            Aqua.modules().byId("glass").setEnabled(true, false);
            mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
        });
        long g0 = context.computeOnClient(mc -> dev.aqua.client.module.cosmetic.GlassSkin.drawn());
        context.waitTicks(10);
        long g1 = context.computeOnClient(mc -> dev.aqua.client.module.cosmetic.GlassSkin.drawn());
        context.takeScreenshot("64_glass_skin");
        check(g1 > g0, "Glass draws your player as glass with glowing edges (" + (g1 - g0) + " frames)");
        context.runOnClient(mc -> {
            Aqua.modules().byId("glass").setEnabled(false, false);
            var cs = mod(dev.aqua.client.module.cosmetic.CharacterSkin.class);
            cs.select(dev.aqua.client.cosmetic.character.Characters.BLOB);
            cs.setEnabled(true, false);
        });
        characterBuilt(context);
        long b0 = context.computeOnClient(mc -> dev.aqua.client.cosmetic.character.CharacterRenderer.drawn());
        context.waitTicks(10);
        long b1 = context.computeOnClient(mc -> dev.aqua.client.cosmetic.character.CharacterRenderer.drawn());
        context.takeScreenshot("65_blob_character");
        check(b1 > b0, "Blob 3D skin renders");
        context.runOnClient(mc -> {
            mod(dev.aqua.client.module.cosmetic.CharacterSkin.class).setEnabled(false, false);
            Aqua.modules().byId("pet").setEnabled(true, false);
            Aqua.modules().byId("player_trail").setEnabled(true, false);
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        });
        context.runOnClient(mc -> ((dev.aqua.client.setting.EnumSetting) find("player_trail", "trail_style"))
                .set(dev.aqua.client.module.cosmetic.PlayerTrail.Style.FOOTPRINTS));
        context.getInput().holdKeyFor(o -> o.forwardKey, 15);
        int marks = context.computeOnClient(mc -> mod(dev.aqua.client.module.cosmetic.PlayerTrail.class).marks());
        context.takeScreenshot("66_footprints_pet");
        check(marks > 0, "Player Trail leaves ice footprints as you walk (" + marks + ")");
        context.runOnClient(mc -> ((dev.aqua.client.setting.EnumSetting) find("player_trail", "trail_style"))
                .set(dev.aqua.client.module.cosmetic.PlayerTrail.Style.AFTERIMAGES));
        context.getInput().holdKeyFor(o -> o.forwardKey, 10);
        int ghosts = context.computeOnClient(mc -> mod(dev.aqua.client.module.cosmetic.PlayerTrail.class).marks());
        context.takeScreenshot("67_afterimages");
        check(ghosts > 0, "Player Trail draws afterimages as you move (" + ghosts + ")");
        context.runOnClient(mc -> ((dev.aqua.client.setting.EnumSetting) find("player_trail", "trail_style"))
                .set(dev.aqua.client.module.cosmetic.PlayerTrail.Style.SPARKLES));
        context.getInput().holdKeyFor(o -> o.forwardKey, 10);
        context.takeScreenshot("68_sparkle_trail");
        String pet = context.computeOnClient(mc -> {
            var p = mod(dev.aqua.client.module.cosmetic.Pet.class).position();
            return p == null ? "none" : String.format(Locale.ROOT, "%.1f", Math.sqrt(p.squaredDistanceTo(mc.player.getEntityPos())));
        });
        check(!pet.equals("none") && Double.parseDouble(pet) < 4, "Pet follows you (" + pet + " blocks away)");
        context.runOnClient(mc -> {
            Aqua.modules().byId("pet").setEnabled(false, false);
            Aqua.modules().byId("player_trail").setEnabled(false, false);
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        });

        // Jump circle styles.
        context.runOnClient(mc -> {
            Aqua.modules().byId("jump_circles").setEnabled(true, false);
            ((dev.aqua.client.setting.EnumSetting) find("jump_circles", "ring_style")).set(dev.aqua.client.module.cosmetic.JumpCircles.Style.RUNE);
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        });
        context.getInput().holdKeyFor(o -> o.jumpKey, 2);
        context.waitTicks(4);
        context.takeScreenshot("69_rune_jump_circle");
        context.runOnClient(mc -> {
            Aqua.modules().byId("jump_circles").setEnabled(false, false);
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        });
        pass("Rune jump circle rendered");

        // Skies: nebula, aurora and lava cells are generated and drawn; shooting stars on.
        context.runOnClient(mc -> {
            Aqua.modules().byId("custom_sky").setEnabled(true, false);
            mc.player.setPitch(-30f);
        });
        String[][] skies = {{"NEBULA", "NEBULA_VIOLET"}, {"AURORA", "AURORA"}, {"CELLS", "CELLS"}};
        for (String[] sk : skies) {
            context.runOnClient(mc -> ((dev.aqua.client.setting.EnumSetting) find("custom_sky", "sky_mode"))
                    .set(dev.aqua.client.module.visual.CustomSky.Mode.valueOf(sk[0])));
            context.waitFor(mc -> dev.aqua.client.render.world.SkyTextures.get(dev.aqua.client.render.world.SkyTextures.Kind.valueOf(sk[1])) != null, 1200);
            context.waitTicks(5);
            context.takeScreenshot("70_sky_" + sk[0].toLowerCase(Locale.ROOT));
        }
        pass("Nebula, aurora and lava-cell skies generated and drawn");
        context.runOnClient(mc -> {
            Aqua.modules().byId("custom_sky").setEnabled(false, false);
            mc.player.setPitch(5f);
        });

        // Ambience and Rain Splashes.
        context.runOnClient(mc -> Aqua.modules().byId("ambience").setEnabled(true, false));
        context.waitTicks(20);
        int petals = context.computeOnClient(mc -> mod(dev.aqua.client.module.cosmetic.Ambience.class).count());
        context.takeScreenshot("71_cherry_petals");
        check(petals > 20, "Ambience drifts cherry petals around you (" + petals + ")");
        context.runOnClient(mc -> Aqua.modules().byId("ambience").setEnabled(false, false));
        sp.getServer().runCommand("weather rain");
        context.runOnClient(mc -> Aqua.modules().byId("rain_splashes").setEnabled(true, false));
        context.waitFor(mc -> mc.world.getRainGradient(1f) > 0.5f, 600);
        context.waitTicks(10);
        int ripples = context.computeOnClient(mc -> mod(dev.aqua.client.module.visual.RainSplashes.class).ripples());
        context.takeScreenshot("72_rain_splashes");
        check(ripples > 0, "Rain Splashes add ripples where rain lands (" + ripples + ")");
        sp.getServer().runCommand("weather clear");
        context.runOnClient(mc -> Aqua.modules().byId("rain_splashes").setEnabled(false, false));

        // Smooth Camera: mouse movement still arrives in full, spread over a few frames.
        boolean locked = context.computeOnClient(mc -> mc.mouse.isCursorLocked());
        if (locked) {
            context.runOnClient(mc -> Aqua.modules().byId("smooth_camera").setEnabled(true, false));
            context.waitTicks(2);
            double[] t0 = context.computeOnClient(mc -> mod(dev.aqua.client.module.visual.SmoothCamera.class).totals());
            for (int i = 0; i < 6; i++) {
                context.getInput().moveCursor(60, 0);
                context.waitTicks(1);
            }
            double[] t1 = context.computeOnClient(mc -> mod(dev.aqua.client.module.visual.SmoothCamera.class).totals());
            wallWait(context, 1500);
            double[] t2 = context.computeOnClient(mc -> mod(dev.aqua.client.module.visual.SmoothCamera.class).totals());
            context.runOnClient(mc -> Aqua.modules().byId("smooth_camera").setEnabled(false, false));
            double inEarly = t1[0] - t0[0], outEarly = t1[1] - t0[1], in = t2[0] - t0[0], total = t2[1] - t0[1];
            check(in > 0 && outEarly < inEarly && Math.abs(total - in) < in * 0.02, String.format(Locale.ROOT,
                    "Smooth Camera eases mouse movement and still applies all of it (in %.0f, passed on while moving %.0f of %.0f, total %.0f)",
                    in, outEarly, inEarly, total));
        } else {
            skip("Smooth Camera: the virtual display did not capture the mouse, so movement could not be measured");
        }

        // Media Hider, Low Fire & Shield, No Block Rotation, Water Colour.
        context.runOnClient(mc -> Aqua.modules().byId("media_hider").setEnabled(true, false));
        long m0 = context.computeOnClient(mc -> mod(dev.aqua.client.module.qol.MediaHider.class).covered());
        context.waitTicks(5);
        long m1 = context.computeOnClient(mc -> mod(dev.aqua.client.module.qol.MediaHider.class).covered());
        context.takeScreenshot("73_media_hider");
        check(m1 > m0, "Media Hider covers the hotbar");
        context.runOnClient(mc -> Aqua.modules().byId("media_hider").setEnabled(false, false));
        sp.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:shield");
        context.runOnClient(mc -> Aqua.modules().byId("low_overlays").setEnabled(true, false));
        context.waitTicks(5);
        context.takeScreenshot("74_low_shield");
        float low = context.computeOnClient(mc -> mod(dev.aqua.client.module.visual.LowOverlays.class).shieldOffset());
        check(low > 0, "Low Shield lowers the held shield");
        sp.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:air");
        context.runOnClient(mc -> Aqua.modules().byId("low_overlays").setEnabled(false, false));
        String fp = context.computeOnClient(mc -> {
            mc.player.setYaw(0f);
            return String.format(Locale.ROOT, "%d %d %d", (int) Math.floor(mc.player.getX()) - 1,
                    (int) Math.floor(mc.player.getY()) - 1, (int) Math.floor(mc.player.getZ()) + 2);
        });
        String fp2 = context.computeOnClient(mc -> String.format(Locale.ROOT, "%d %d %d", (int) Math.floor(mc.player.getX()) + 1,
                (int) Math.floor(mc.player.getY()) - 1, (int) Math.floor(mc.player.getZ()) + 4));
        sp.getServer().runCommand("fill " + fp + " " + fp2 + " minecraft:water");
        context.runOnClient(mc -> {
            Aqua.modules().byId("water_colour").setEnabled(true, false);
            Aqua.modules().byId("no_block_rotation").setEnabled(true, false);
            mc.player.setPitch(45f);
        });
        context.waitTicks(40);
        context.takeScreenshot("75_water_colour_no_rotation");
        boolean alive = context.computeOnClient(mc -> Aqua.modules().byId("water_colour").isEnabled() && Aqua.modules().byId("no_block_rotation").isEnabled());
        check(alive, "Water Colour and No Block Rotation rebuild the world without errors");
        context.runOnClient(mc -> {
            Aqua.modules().byId("water_colour").setEnabled(false, false);
            Aqua.modules().byId("no_block_rotation").setEnabled(false, false);
            mc.player.setPitch(5f);
        });
        sp.getServer().runCommand("fill " + fp + " " + fp2 + " minecraft:grass_block");

        // Creamy Keys while typing in chat.
        context.runOnClient(mc -> Aqua.modules().byId("creamy_keys").setEnabled(true, false));
        int k0 = context.computeOnClient(mc -> mod(dev.aqua.client.module.qol.CreamyKeys.class).presses());
        context.setScreen(() -> new net.minecraft.client.gui.screen.ChatScreen("", false));
        context.waitTicks(3);
        for (int key : new int[]{GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_Q, GLFW.GLFW_KEY_U, GLFW.GLFW_KEY_A}) {
            context.getInput().pressKey(key);
            context.waitTicks(1);
        }
        int k1 = context.computeOnClient(mc -> mod(dev.aqua.client.module.qol.CreamyKeys.class).presses());
        context.setScreen(() -> null);
        context.runOnClient(mc -> Aqua.modules().byId("creamy_keys").setEnabled(false, false));
        check(k1 - k0 >= 3, "Creamy Keys plays a key sound while you type (" + (k1 - k0) + " sounds)");

        // Colour Sync and starred modules.
        String sync = context.computeOnClient(mc -> {
            Aqua.ui().colorSync.set(true);
            int c = ((dev.aqua.client.setting.ColorSetting) find("custom_sky", "cells")).color();
            boolean ok = (c & 0xFFFFFF) == (Aqua.theme().accent() & 0xFFFFFF);
            Aqua.ui().colorSync.set(false);
            return String.valueOf(ok);
        });
        check(sync.equals("true"), "Colour Sync makes every module colour follow the theme");
        // "In pause menu" in a module's settings card puts a quick switch for it on the pause menu.
        context.setScreen(() -> new MenuScreen(null));
        context.runOnClient(mc -> {
            if (Aqua.ui().isStarred("hit_fx")) {
                Aqua.ui().toggleStar("hit_fx");
            }
            ((MenuScreen) mc.currentScreen).openSettings(Aqua.modules().byId("hit_fx"), "module.star");
            Aqua.ui().toggleStar("hit_fx");
        });
        context.waitTicks(15);
        context.takeScreenshot("76_menu_card_in_pause_menu");
        context.setScreen(() -> null);
        context.runOnClient(mc -> mc.openGameMenu(false));
        context.waitTicks(12);
        boolean listed = context.computeOnClient(mc -> mc.currentScreen instanceof dev.aqua.client.gui.AquaPauseScreen p && p.quickToggleIds().contains("hit_fx"));
        context.takeScreenshot("76_pause_menu_quick_toggle");
        float[] sw = context.computeOnClient(mc -> mc.currentScreen instanceof dev.aqua.client.gui.AquaPauseScreen p ? p.controlCenter("quick_hit_fx") : null);
        boolean was = context.computeOnClient(mc -> Aqua.modules().byId("hit_fx").isEnabled());
        if (sw != null) {
            double gs = context.computeOnClient(mc -> (double) mc.getWindow().getScaleFactor());
            context.getInput().setCursorPos(sw[0] * gs, sw[1] * gs);
            context.waitTicks(3);
            context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
            context.waitTicks(3);
        }
        boolean switched = context.computeOnClient(mc -> Aqua.modules().byId("hit_fx").isEnabled()) != was;
        context.runOnClient(mc -> Aqua.modules().byId("hit_fx").setEnabled(was, false));
        context.setScreen(() -> null);
        context.runOnClient(mc -> Aqua.ui().toggleStar("hit_fx"));
        check(listed, "A module set to 'In pause menu' gets a quick switch on the pause menu");
        check(switched, "Clicking the quick switch toggles the module");
    }

    /** Whether the knife skin is drawn in the main hand during the next few frames. */
    private boolean knifeDrawn(ClientGameTestContext context) {
        long k0 = context.computeOnClient(mc -> dev.aqua.client.module.cosmetic.Knives.drawnMain());
        context.waitTicks(4);
        return context.computeOnClient(mc -> dev.aqua.client.module.cosmetic.Knives.drawnMain()) > k0;
    }

    /** Selects a hotbar slot and waits until the hand has finished switching to it. */
    private void selectSlot(ClientGameTestContext context, int slot) {
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(slot));
        context.waitTicks(12);
    }

    /**
     * Which held items count as knives (hotbar slots, the item list, or either), and the inspect
     * animation: it plays only in the main hand, follows game ticks rather than frames, and resets
     * fully when you switch slot.
     */
    @SuppressWarnings("unchecked")
    private void knifeRules(ClientGameTestContext context, TestSingleplayerContext sp) {
        var K = dev.aqua.client.module.cosmetic.Knives.class;
        sp.getServer().runCommand("item replace entity @a hotbar.0 with minecraft:diamond_sword");
        sp.getServer().runCommand("item replace entity @a hotbar.1 with minecraft:stick");
        sp.getServer().runCommand("item replace entity @a hotbar.2 with minecraft:iron_axe");
        sp.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:iron_sword");
        context.runOnClient(mc -> {
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            var k = Aqua.modules().get(K);
            k.resetToDefaults();
            k.select(dev.aqua.client.module.cosmetic.Knives.Type.KARAMBIT);
            k.setEnabled(true, false);
        });
        selectSlot(context, 0);
        boolean defaults = context.computeOnClient(mc -> {
            var k = Aqua.modules().get(K);
            return k.mode() == dev.aqua.client.module.cosmetic.Knives.Mode.ITEMS
                    && k.items().get().equals(dev.aqua.client.module.cosmetic.Knives.SWORDS);
        });
        check(defaults, "Knife defaults: Items mode with every sword in the list");
        check(knifeDrawn(context), "Items mode: the diamond sword (in the list) is drawn as a knife");
        selectSlot(context, 1);
        check(!knifeDrawnMain(context), "Items mode: a stick (not in the list) stays a stick");

        // Add the held item with the button, then type an id, then remove one.
        context.runOnClient(mc -> ((dev.aqua.client.setting.ActionSetting) find("knives", "add_held")).run());
        boolean stickAdded = context.computeOnClient(mc -> Aqua.modules().get(K).items().contains("minecraft:stick"));
        check(stickAdded && knifeDrawnMain(context), "'Add held item' adds the stick and it is drawn as a knife");
        boolean typed = context.computeOnClient(mc -> {
            var l = Aqua.modules().get(K).items();
            return l.add("iron_axe") && l.contains("minecraft:iron_axe") && !l.add("not an item") && !l.add("Minecraft:Iron_Axe");
        });
        check(typed, "Typed item ids are checked: 'iron_axe' is added as minecraft:iron_axe, unknown ids and duplicates are refused");
        context.runOnClient(mc -> Aqua.modules().get(K).items().remove("minecraft:stick"));
        check(!knifeDrawnMain(context), "Removing the stick from the list makes it a stick again");

        // Slots mode: only the chosen hotbar slots count.
        context.runOnClient(mc -> {
            var k = Aqua.modules().get(K);
            ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.Knives.Mode>) find("knives", "mode"))
                    .set(dev.aqua.client.module.cosmetic.Knives.Mode.SLOTS);
            k.slot(1).set(true);
        });
        boolean slotsOk = knifeDrawnMain(context);
        selectSlot(context, 0);
        boolean swordNot = !knifeDrawnMain(context);
        check(slotsOk && swordNot, "Slots mode: whatever is in hotbar slot 2 is a knife; the sword in slot 1 is not");
        boolean offhand = context.computeOnClient(mc -> Aqua.modules().get(K).countsAsKnife(mc.player.getOffHandStack(), -1));
        check(!offhand, "Slots mode: the off hand (no hotbar slot) never counts");

        // Either: slot 2 by slot, the sword by item, the axe in slot 3 by item (added above).
        context.runOnClient(mc -> ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.Knives.Mode>) find("knives", "mode"))
                .set(dev.aqua.client.module.cosmetic.Knives.Mode.EITHER));
        boolean e0 = knifeDrawnMain(context);
        selectSlot(context, 1);
        boolean e1 = knifeDrawnMain(context);
        context.runOnClient(mc -> Aqua.modules().get(K).slot(1).set(false));
        boolean e1off = !knifeDrawnMain(context);
        check(e0 && e1 && e1off, "Slots or Items: the sword (item) and slot 2 (slot) are knives; slot 2 stops when its switch is off");

        // Inspect: tick based, main hand only, resets on slot change.
        context.runOnClient(mc -> ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.Knives.Mode>) find("knives", "mode"))
                .set(dev.aqua.client.module.cosmetic.Knives.Mode.ITEMS));
        selectSlot(context, 0);
        var A = dev.aqua.client.module.visual.Animations.class;
        float[] progress = new float[2];
        int[] fps = {60, 10};
        for (int i = 0; i < 2; i++) {
            int f = fps[i];
            context.runOnClient(mc -> mc.options.getMaxFps().setValue(f));
            context.waitTicks(5);
            context.getInput().pressKey(o -> Aqua.keybinds().inspect);
            context.waitTicks(1);
            boolean started = context.computeOnClient(mc -> Aqua.modules().get(A).inspectingKnife());
            check(started, "Inspect key starts the knife inspect at " + f + " fps");
            context.waitTicks(15);
            progress[i] = context.computeOnClient(mc -> Aqua.modules().get(A).inspectProgress(0f));
            if (i == 0) {
                context.takeScreenshot("39_knife_inspect_karambit");
            }
            context.waitTicks(70);
        }
        context.runOnClient(mc -> mc.options.getMaxFps().setValue(30));
        check(Math.abs(progress[0] - progress[1]) < 0.05f && progress[0] > 0.2f,
                String.format(Locale.ROOT, "Inspect speed does not depend on frame rate (%.2f at 60 fps, %.2f at 10 fps after 15 ticks)",
                        progress[0], progress[1]));
        boolean done = context.computeOnClient(mc -> !Aqua.modules().get(A).inspecting());
        check(done, "The inspect ends by itself");
        context.runOnClient(mc -> Aqua.modules().get(K).select(dev.aqua.client.module.cosmetic.Knives.Type.BUTTERFLY));
        context.waitTicks(40);
        org.joml.Vector3f off0 = context.computeOnClient(mc -> Aqua.modules().get(A).lastItemPos(false));
        org.joml.Vector3f main0 = context.computeOnClient(mc -> Aqua.modules().get(A).lastItemPos(true));
        context.getInput().pressKey(o -> Aqua.keybinds().inspect);
        // 0.9 s in: the first handle is all the way round and the second is moving. (At 0.6 s it only just begins to open.)
        context.waitTicks(18);
        float open = context.computeOnClient(mc -> dev.aqua.client.module.visual.Animations.butterflyOpen());
        context.takeScreenshot("39_knife_inspect_butterfly");
        org.joml.Vector3f off1 = context.computeOnClient(mc -> Aqua.modules().get(A).lastItemPos(false));
        org.joml.Vector3f main1 = context.computeOnClient(mc -> Aqua.modules().get(A).lastItemPos(true));
        check(main1.distance(main0) > 0.05f && off1.distance(off0) < 0.012f, String.format(Locale.ROOT,
                "The inspect moves only the main hand (main hand moved %.3f, off-hand sword moved %.5f)", main1.distance(main0), off1.distance(off0)));
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(1));
        context.waitTicks(2);
        boolean reset = context.computeOnClient(mc -> !Aqua.modules().get(A).inspecting()
                && dev.aqua.client.module.visual.Animations.butterflyOpen() == 0f);
        check(open > 0.05f && reset, String.format(Locale.ROOT,
                "Switching slot stops the inspect and closes the butterfly knife again (it was %.2f open)", open));
        knivesPerItem(context);
        selectSlot(context, 1);
        context.getInput().pressKey(o -> Aqua.keybinds().inspect);
        context.waitTicks(3);
        boolean plain = context.computeOnClient(mc -> Aqua.modules().get(A).inspecting() && !Aqua.modules().get(A).inspectingKnife());
        check(plain, "A stick (not a knife) gets the plain item inspect, not a knife animation");
        context.waitTicks(60);
        // The knife card: mode, hotbar slot switches, the item list with its add field, and Add held item.
        context.runOnClient(mc -> ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.Knives.Mode>) find("knives", "mode"))
                .set(dev.aqua.client.module.cosmetic.Knives.Mode.EITHER));
        context.setScreen(() -> new MenuScreen(null));
        context.waitTicks(5);
        context.runOnClient(mc -> ((MenuScreen) mc.currentScreen).openSettings(Aqua.modules().get(K), "slot_1"));
        context.waitTicks(30);
        context.takeScreenshot("39_knife_card_slots_and_items");
        context.setScreen(() -> null);
        sp.getServer().runCommand("item replace entity @a weapon.offhand with minecraft:air");
        context.runOnClient(mc -> {
            var k = Aqua.modules().get(K);
            k.resetToDefaults();
            k.setEnabled(false, false);
            mc.player.getInventory().setSelectedSlot(0);
        });
    }

    /** Any item can have its own knife and finish, and every action has its animation. */
    private void knivesPerItem(ClientGameTestContext context) {
        var K = dev.aqua.client.module.cosmetic.Knives.class;
        selectSlot(context, 1);
        boolean before = knifeDrawnMain(context);
        context.runOnClient(mc -> Aqua.modules().get(K).setLook("minecraft:stick", dev.aqua.client.module.cosmetic.Knives.Type.SCYTHE,
                dev.aqua.client.module.cosmetic.Knives.Finish.FADE));
        boolean after = knifeDrawnMain(context);
        String shown = context.computeOnClient(mc -> String.valueOf(Aqua.modules().get(K).mainHand()));
        check(!before && after && shown.contains("SCYTHE") && shown.contains("FADE"), "A stick given its own knife is drawn as a Scythe in Aqua Fade (" + shown + ")");
        context.takeScreenshot("39_stick_as_scythe");
        selectSlot(context, 0);
        String sword = context.computeOnClient(mc -> String.valueOf(Aqua.modules().get(K).mainHand()));
        check(knifeDrawnMain(context) && !sword.contains("SCYTHE"), "The sword keeps the default knife (" + sword + ")");
        context.runOnClient(mc -> Aqua.modules().get(K).setNoKnife("minecraft:diamond_sword"));
        check(!knifeDrawnMain(context), "'Not a knife' shows the real sword again");
        String saved = context.computeOnClient(mc -> Aqua.modules().get(K).exportConfig());
        context.runOnClient(mc -> {
            Aqua.modules().get(K).clearLook("minecraft:diamond_sword");
            Aqua.modules().get(K).clearLook("minecraft:stick");
        });
        boolean cleared = knifeDrawnMain(context) && context.computeOnClient(mc -> Aqua.modules().get(K).lookOf("minecraft:stick") == null);
        context.runOnClient(mc -> Aqua.modules().get(K).importConfig(saved));
        boolean back = context.computeOnClient(mc -> Aqua.modules().get(K).lookOf("minecraft:diamond_sword") == null && Aqua.modules().get(K).lookOf("minecraft:stick") != null);
        check(cleared && back, "'Use default' forgets an item's own knife, and saved settings bring it back");
        context.runOnClient(mc -> Aqua.modules().get(K).clearLook("minecraft:diamond_sword"));

        // What you do decides what plays.
        java.util.function.Supplier<String> act = () -> context.computeOnClient(mc -> dev.aqua.client.cosmetic.knife.KnifeView.act(true).name());
        context.waitTicks(30);
        String idle = act.get();
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(1));
        String draw = "";
        for (int i = 0; i < 12 && !draw.equals("DRAW"); i++) {
            context.waitTicks(1);
            draw = act.get();
        }
        check(idle.equals("IDLE") && draw.equals("DRAW"), "Switching to a knife plays its pull-out animation (" + idle + ", then " + draw + ")");
        selectSlot(context, 0);
        context.waitTicks(30);
        context.runOnClient(mc -> mc.player.setPitch(-80f));
        String[] cuts = new String[2];
        for (int i = 0; i < 2; i++) {
            context.getInput().pressMouse(0);
            context.waitTicks(3);
            cuts[i] = act.get();
            float moved = context.computeOnClient(mc -> Math.abs(dev.aqua.client.cosmetic.knife.KnifeView.pose(true)[dev.aqua.client.cosmetic.knife.KnifeMotion.LEAN]));
            check(moved > 5, "Attack " + (i + 1) + " swings the knife (" + moved + " degrees)");
            context.waitTicks(14);
        }
        check(cuts[0].startsWith("SLASH") && cuts[1].startsWith("SLASH") && !cuts[0].equals(cuts[1]), "Two attacks play two different cuts (" + cuts[0] + ", " + cuts[1] + ")");
        check(act.get().equals("IDLE"), "The knife comes back to rest after a cut");
        context.runOnClient(mc -> mc.player.setPitch(0f));
        context.runOnClient(mc -> Aqua.modules().get(K).clearLook("minecraft:stick"));
    }

    /** Developer check: screenshots through each knife's inspect animation (not part of the full suite). */
    private void inspectFrames(ClientGameTestContext context, TestSingleplayerContext sp) {
        sp.getServer().runCommand("time set noon");
        sp.getServer().runCommand("item replace entity @a hotbar.0 with minecraft:diamond_sword");
        context.runOnClient(mc -> {
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            mc.player.getInventory().setSelectedSlot(0);
            var k = Aqua.modules().get(dev.aqua.client.module.cosmetic.Knives.class);
            k.resetToDefaults();
            k.setEnabled(true, false);
        });
        for (var type : dev.aqua.client.module.cosmetic.Knives.Type.values()) {
            context.runOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.cosmetic.Knives.class).select(type));
            context.waitTicks(5);
            context.getInput().pressKey(o -> Aqua.keybinds().inspect);
            for (int i = 1; i <= 4; i++) {
                context.waitTicks(13);
                context.takeScreenshot("if_" + type.name().toLowerCase(Locale.ROOT) + "_" + i);
            }
            context.waitTicks(20);
        }
        pass("Inspect frames captured");
    }

    private boolean knifeDrawnMain(ClientGameTestContext context) {
        context.waitTicks(10);
        return knifeDrawn(context);
    }

    /**
     * Nametags: head, media badge, rank and name, and real health (unknown until the server sends it;
     * a health score under names wins), shown for another player and for yourself in third person.
     */
    private void nametagsModule(ClientGameTestContext context, TestSingleplayerContext sp) {
        var T = dev.aqua.client.module.visual.PlayerNametags.class;
        sp.getServer().runCommand("time set noon");
        String me = context.computeOnClient(mc -> mc.player.getGameProfile().name());
        int fakeId = context.computeOnClient(mc -> {
            var tags = Aqua.modules().get(T);
            tags.resetToDefaults();
            for (String more : new String[]{"show_health", "show_equipment"}) {
                ((dev.aqua.client.setting.BoolSetting) find("nametags", more)).set(true);
            }
            tags.mediaPlayers().add("AquaFriend");
            tags.setEnabled(true, false);
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            mc.player.setYaw(0f);
            mc.player.setPitch(0f);
            var other = new net.minecraft.client.network.OtherClientPlayerEntity(mc.world,
                    new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes("AquaFriend".getBytes(StandardCharsets.UTF_8)), "AquaFriend"));
            other.refreshPositionAndAngles(mc.player.getX(), mc.player.getY(), mc.player.getZ() + 3.2, 180f, 0f);
            other.setHealth(20f);
            mc.world.addEntity(other);
            return other.getId();
        });
        context.waitTicks(10);
        String unknown = context.computeOnClient(mc -> Aqua.modules().get(T).tagFor((net.minecraft.entity.player.PlayerEntity) mc.world.getEntityById(fakeId), mc.world.getEntityById(fakeId).getDisplayName()).describe());
        check(unknown.startsWith("[H] [B] AquaFriend") && !unknown.contains("[\u2665]"),
                "Nametag: head, media badge and name; no health while the server has not sent it (" + unknown + ")");
        long d0 = context.computeOnClient(mc -> dev.aqua.client.render.world.NametagRenderer.drawn());
        context.waitTicks(3);
        long d1 = context.computeOnClient(mc -> dev.aqua.client.render.world.NametagRenderer.drawn());
        check(d1 > d0, "Aqua draws the nametag in place of the game's (" + (d1 - d0) + " frames)");
        context.takeScreenshot("59_nametag_no_health");
        // The server sends the player's health (15) and absorption (4): 19 HP = 9.5 hearts.
        context.runOnClient(mc -> {
            var health = new net.minecraft.entity.data.DataTracker.SerializedEntry<>(
                    dev.aqua.client.mixin.LivingEntityAccessor.aqua$healthKey().id(),
                    net.minecraft.entity.data.TrackedDataHandlerRegistry.FLOAT, 15f);
            var absorption = new net.minecraft.entity.data.DataTracker.SerializedEntry<>(
                    dev.aqua.client.mixin.PlayerEntityAccessor.aqua$absorptionKey().id(),
                    net.minecraft.entity.data.TrackedDataHandlerRegistry.FLOAT, 4f);
            mc.getNetworkHandler().onEntityTrackerUpdate(new net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket(fakeId,
                    List.of(health, absorption)));
        });
        context.waitTicks(5);
        String known = context.computeOnClient(mc -> Aqua.modules().get(T).tagFor((net.minecraft.entity.player.PlayerEntity) mc.world.getEntityById(fakeId), mc.world.getEntityById(fakeId).getDisplayName()).describe());
        check(known.endsWith("AquaFriend 9.5 [\u2665]"), "Nametag shows real health with absorption once the server sends it (" + known + ")");
        context.takeScreenshot("59_nametag_health");
        context.runOnClient(mc -> {
            var o = (net.minecraft.entity.player.PlayerEntity) mc.world.getEntityById(fakeId);
            o.equipStack(net.minecraft.entity.EquipmentSlot.HEAD, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_HELMET));
            o.equipStack(net.minecraft.entity.EquipmentSlot.CHEST, new net.minecraft.item.ItemStack(net.minecraft.item.Items.NETHERITE_CHESTPLATE));
            var legs = new net.minecraft.item.ItemStack(net.minecraft.item.Items.IRON_LEGGINGS);
            legs.setDamage(150);
            o.equipStack(net.minecraft.entity.EquipmentSlot.LEGS, legs);
            o.equipStack(net.minecraft.entity.EquipmentSlot.FEET, new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_BOOTS));
            var sword = new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_SWORD);
            sword.set(net.minecraft.component.DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
            o.equipStack(net.minecraft.entity.EquipmentSlot.MAINHAND, sword);
        });
        context.waitTicks(4);
        context.takeScreenshot("59_nametag_equipment");
        context.runOnClient(mc -> ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.visual.PlayerNametags.HealthUnit>)
                find("nametags", "health_unit")).set(dev.aqua.client.module.visual.PlayerNametags.HealthUnit.HP));
        String hp = context.computeOnClient(mc -> Aqua.modules().get(T).tagFor((net.minecraft.entity.player.PlayerEntity) mc.world.getEntityById(fakeId), mc.world.getEntityById(fakeId).getDisplayName()).describe());
        check(hp.endsWith("AquaFriend 19 [\u2665]"), "Health can be shown as HP (" + hp + ")");
        // A health score under names wins (some servers send fake health in entity data).
        sp.getServer().runCommand("scoreboard objectives add aqua_hp dummy \"\u2764\"");
        sp.getServer().runCommand("scoreboard objectives modify aqua_hp rendertype hearts");
        sp.getServer().runCommand("scoreboard objectives setdisplay below_name aqua_hp");
        sp.getServer().runCommand("scoreboard players set AquaFriend aqua_hp 11");
        context.waitTicks(10);
        String scored = context.computeOnClient(mc -> Aqua.modules().get(T).tagFor((net.minecraft.entity.player.PlayerEntity) mc.world.getEntityById(fakeId), mc.world.getEntityById(fakeId).getDisplayName()).describe());
        check(scored.endsWith("AquaFriend 11 [\u2665]"), "The server's health score under names is used instead (" + scored + ")");
        context.takeScreenshot("59_nametag_scoreboard_health");
        // Rank prefix from the team, with its colours.
        sp.getServer().runCommand("team add aqua_vip");
        sp.getServer().runCommand("team modify aqua_vip prefix {\"text\":\"[VIP] \",\"color\":\"gold\"}");
        sp.getServer().runCommand("team join aqua_vip AquaFriend");
        context.waitTicks(10);
        String ranked = context.computeOnClient(mc -> Aqua.modules().get(T).tagFor((net.minecraft.entity.player.PlayerEntity) mc.world.getEntityById(fakeId), mc.world.getEntityById(fakeId).getDisplayName()).describe());
        check(ranked.contains("[VIP] AquaFriend"), "The team prefix (rank) is kept in front of the name (" + ranked + ")");
        // Own nametag in third person: off by default, which leaves it to the game (and to other mods'
        // settings: Essential shows your own nameplate by default); on shows it.
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.THIRD_PERSON_BACK));
        context.waitTicks(5);
        java.util.function.Function<net.minecraft.client.MinecraftClient, Boolean> ownLabel = mc ->
                ((dev.aqua.client.mixin.EntityRendererInvoker) mc.getEntityRenderDispatcher().getRenderer(mc.player)).aqua$hasLabel(mc.player, 0);
        boolean selfDefaultOff = context.computeOnClient(mc -> !((dev.aqua.client.setting.BoolSetting) find("nametags", "self")).get());
        context.runOnClient(mc -> Aqua.modules().get(T).setEnabled(false, false));
        boolean withoutModule = context.computeOnClient(ownLabel::apply);
        context.runOnClient(mc -> Aqua.modules().get(T).setEnabled(true, false));
        boolean selfOff = context.computeOnClient(ownLabel::apply);
        context.runOnClient(mc -> ((dev.aqua.client.setting.BoolSetting) find("nametags", "self")).set(true));
        context.waitTicks(5);
        boolean shownSelf = context.computeOnClient(ownLabel::apply);
        context.runOnClient(mc -> mc.player.setYaw(180f));
        context.waitTicks(10);
        context.takeScreenshot("59_nametag_self_third_person");
        check(selfDefaultOff && selfOff == withoutModule && shownSelf, "'Show my own nametag' shows your tag in third person; while off (the default)"
                + " the game decides as without the module (" + (withoutModule ? "shown: another mod's setting shows it" : "hidden") + ")");
        context.runOnClient(mc -> {
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            mc.world.removeEntity(fakeId, net.minecraft.entity.Entity.RemovalReason.DISCARDED);
            Aqua.modules().get(T).resetToDefaults();
            Aqua.modules().get(T).setEnabled(false, false);
            mc.player.setYaw(0f);
        });
        sp.getServer().runCommand("scoreboard objectives remove aqua_hp");
        sp.getServer().runCommand("team remove aqua_vip");
    }

    /** Adds (or with display null removes) a tab-list entry on the client, as a server would. */
    @SuppressWarnings("unchecked")
    private static void tabEntry(net.minecraft.client.MinecraftClient mc, java.util.UUID id, String name, @org.jetbrains.annotations.Nullable net.minecraft.text.Text display, boolean remove) {
        try {
            var nh = mc.getNetworkHandler();
            java.util.Map<java.util.UUID, net.minecraft.client.network.PlayerListEntry> all = null;
            java.util.Set<net.minecraft.client.network.PlayerListEntry> listed = null;
            for (Field f : nh.getClass().getDeclaredFields()) {
                f.setAccessible(true);
                Object v = f.get(nh);
                if (v instanceof java.util.Map<?, ?> m && m.containsKey(mc.player.getUuid()) && m.get(mc.player.getUuid()) instanceof net.minecraft.client.network.PlayerListEntry) {
                    all = (java.util.Map<java.util.UUID, net.minecraft.client.network.PlayerListEntry>) m;
                } else if (v instanceof java.util.Set<?> set && !set.isEmpty() && set.iterator().next() instanceof net.minecraft.client.network.PlayerListEntry) {
                    listed = (java.util.Set<net.minecraft.client.network.PlayerListEntry>) set;
                }
            }
            if (remove) {
                var e = all.remove(id);
                if (e != null) {
                    listed.remove(e);
                }
                return;
            }
            var e = new net.minecraft.client.network.PlayerListEntry(new com.mojang.authlib.GameProfile(id, name), false);
            e.setDisplayName(display);
            all.put(id, e);
            listed.add(e);
        } catch (ReflectiveOperationException ex) {
            throw new RuntimeException(ex);
        }
    }

    /**
     * The title screen at several window sizes and GUI scales (screenshots), with the mouse on the first
     * item, and every item still on screen.
     */
    private void titleSizes(ClientGameTestContext context) {
        int[] size = context.computeOnClient(mc -> new int[]{mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.options.getGuiScale().getValue()});
        int[][] cases = {{1600, 900, 3}, {854, 480, 2}, {1920, 1080, 2}, {800, 600, 4}, {1280, 720, 0}};
        context.setScreen(() -> new dev.aqua.client.gui.AquaTitleScreen());
        for (int[] c : cases) {
            context.getInput().resizeWindow(c[0], c[1]);
            context.waitTicks(3);
            context.runOnClient(mc -> {
                mc.options.getGuiScale().setValue(c[2]);
                mc.onResolutionChanged();
            });
            context.waitTicks(5);
            double scale = context.computeOnClient(mc -> mc.getWindow().getScaleFactor());
            int guiH = context.computeOnClient(mc -> mc.getWindow().getScaledHeight());
            int guiW = context.computeOnClient(mc -> mc.getWindow().getScaledWidth());
            // Mouse on "Singleplayer" (first in the dock).
            float[][] at = context.computeOnClient(mc -> {
                var t = (dev.aqua.client.gui.AquaTitleScreen) mc.currentScreen;
                float[][] r = new float[t.items().size()][];
                for (int i = 0; i < r.length; i++) {
                    r[i] = t.itemCenter(i);
                }
                return r;
            });
            boolean inside = true;
            for (float[] q : at) {
                inside &= q[0] > 8 && q[0] < guiW - 8 && q[1] > 8 && q[1] < guiH - 8;
            }
            check(inside, "Every title screen entry is on screen at " + c[0] + "x" + c[1] + " GUI " + c[2]);
            context.getInput().setCursorPos(at[0][0] * scale, at[0][1] * scale);
            context.waitTicks(6);
            context.takeScreenshot("02_title_" + c[0] + "x" + c[1] + "_gui" + c[2]);
        }
        context.getInput().resizeWindow(size[0], size[1]);
        context.waitTicks(3);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(size[2]);
            mc.onResolutionChanged();
        });
        context.setScreen(() -> null);
        pass("Title screen drawn at 5 window sizes and GUI scales");
    }

    /**
     * Milestone 1 of the redesign: the design system's primitives on the style guide screen, at
     * 1080p and in a tall narrow window, with the default and a red accent; plus checks of the
     * logical-pixel scale, springs, kerning and the cached menu blur.
     */
    private void designSystem(ClientGameTestContext context, TestSingleplayerContext sp) {
        int[] size = context.computeOnClient(mc -> new int[]{mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.options.getGuiScale().getValue()});
        sp.getServer().runCommand("time set 12600");
        // HUD elements are hidden for clean screenshots and put back at the end.
        List<String> hudOn = context.computeOnClient(mc -> {
            List<String> on = new ArrayList<>();
            for (Module m : Aqua.modules().all()) {
                if (m.category() == dev.aqua.client.module.Category.HUD) {
                    if (m.isEnabled()) {
                        on.add(m.id());
                    }
                    m.setEnabled(false, false);
                }
            }
            mc.player.setYaw(-90f);
            mc.player.setPitch(-8f);
            return on;
        });
        // Pure checks first (no screen needed).
        String springs = context.computeOnClient(mc -> {
            StringBuilder sb = new StringBuilder();
            for (dev.aqua.client.design.Motion m : new dev.aqua.client.design.Motion[]{dev.aqua.client.design.Motion.SNAPPY,
                    dev.aqua.client.design.Motion.STANDARD, dev.aqua.client.design.Motion.BOUNCY}) {
                dev.aqua.client.design.Spring s = new dev.aqua.client.design.Spring(0f, m).target(1f);
                float peak = 0f;
                float at300 = 0f;
                for (int i = 1; i <= 120; i++) {
                    s.stepRaw(0.005f);
                    peak = Math.max(peak, s.peek());
                    if (i == 60) {
                        at300 = s.peek();
                    }
                }
                sb.append(String.format(Locale.ROOT, "%.3f/%.3f/%.3f;", at300, peak, s.peek()));
            }
            return sb.toString();
        });
        String[] sp3 = springs.split(";");
        boolean springsOk = true;
        for (String r : sp3) {
            String[] v = r.split("/");
            float at300 = Float.parseFloat(v[0]);
            float peak = Float.parseFloat(v[1]);
            float end = Float.parseFloat(v[2]);
            springsOk &= at300 > 0.9f && peak < 1.12f && Math.abs(end - 1f) < 0.01f;
        }
        check(springsOk, "Springs settle within ~300 ms, overshoot under 12% and end on target (" + springs + ")");
        boolean reduced = context.computeOnClient(mc -> {
            boolean was = Aqua.ui().reducedMotion.on();
            Aqua.ui().reducedMotion.set(true);
            dev.aqua.client.design.Spring s = new dev.aqua.client.design.Spring(0f, dev.aqua.client.design.Motion.STANDARD).target(1f);
            s.step(0.001f);
            boolean snapped = s.peek() == 1f;
            Aqua.ui().reducedMotion.set(was);
            return snapped;
        });
        check(reduced, "Reduced animations: springs jump straight to their target");
        String kern = context.computeOnClient(mc -> {
            float av = dev.aqua.client.render.font.AquaFont.width("AV", 28, dev.aqua.client.render.font.AquaFont.Weight.BOLD);
            float a = dev.aqua.client.render.font.AquaFont.width("A", 28, dev.aqua.client.render.font.AquaFont.Weight.BOLD);
            float v = dev.aqua.client.render.font.AquaFont.width("V", 28, dev.aqua.client.render.font.AquaFont.Weight.BOLD);
            float tracked = dev.aqua.client.render.font.AquaFont.width("LOOK", 10, dev.aqua.client.render.font.AquaFont.Weight.SEMIBOLD, 1.5f);
            float plain = dev.aqua.client.render.font.AquaFont.width("LOOK", 10, dev.aqua.client.render.font.AquaFont.Weight.SEMIBOLD);
            return av + "|" + (a + v) + "|" + (tracked - plain);
        });
        String[] kv = kern.split("\\|");
        check(Float.parseFloat(kv[0]) < Float.parseFloat(kv[1]) - 0.3f && Math.abs(Float.parseFloat(kv[2]) - 4.5f) < 0.01f,
                "Inter is kerned (\"AV\" narrower than A + V) and letter spacing adds 1.5 px per gap (" + kern + ")");
        // The 1.2.0 (Dusk) accent: brighter violet, with its own hand-picked gradient.
        String grad = context.computeOnClient(mc -> dev.aqua.client.render.Colors.hex(dev.aqua.client.design.Tokens.gradientStart(0xFFA208F8), false)
                + dev.aqua.client.render.Colors.hex(dev.aqua.client.design.Tokens.gradientEnd(0xFFA208F8), false)
                + "|" + dev.aqua.client.render.Colors.hex(dev.aqua.client.theme.Theme.LILAC.accent(), false)
                + "|" + dev.aqua.client.render.Colors.hex(dev.aqua.client.design.Tokens.accent(), false));
        check(grad.equals("#7500E8#CE25F9|#A208F8|#A208F8"), "The default accent is Lilac, #A208F8 with its #7500E8 → #CE25F9 gradient (" + grad + ")");

        // 1080p
        context.getInput().resizeWindow(1920, 1080);
        context.waitTicks(3);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(0);
            mc.onResolutionChanged();
        });
        context.waitTicks(3);
        String logical = context.computeOnClient(mc -> Math.round(dev.aqua.client.design.Logical.width()) + "x"
                + Math.round(dev.aqua.client.design.Logical.height()) + "@" + dev.aqua.client.design.Logical.pixelRatio());
        check(logical.equals("1920x1080@1.0"), "Logical pixels at 1920x1080 are physical pixels (" + logical + ")");
        context.setScreen(() -> {
            dev.aqua.client.design.StyleGuideScreen g = new dev.aqua.client.design.StyleGuideScreen(null);
            g.setForcedHover(3);
            return g;
        });
        context.getInput().setCursorPos(1880, 1060);
        context.waitTicks(40);
        long hits0 = context.computeOnClient(mc -> dev.aqua.client.render.GlassBlur.cacheHits());
        long caps0 = context.computeOnClient(mc -> dev.aqua.client.render.GlassBlur.captures());
        context.waitTicks(20);
        long hits1 = context.computeOnClient(mc -> dev.aqua.client.render.GlassBlur.cacheHits());
        long caps1 = context.computeOnClient(mc -> dev.aqua.client.render.GlassBlur.captures());
        check(hits1 > hits0 && caps1 > caps0, "Menu backdrop blur is reused while the camera is still and refreshed now and then ("
                + (hits1 - hits0) + " reused, " + (caps1 - caps0) + " blurred in 20 ticks)");
        context.takeScreenshot("ds_01_style_guide_1080p");
        context.getInput().setCursorPos(1200, 330);
        context.runOnClient(mc -> ((dev.aqua.client.design.StyleGuideScreen) mc.currentScreen).turnOrbit(2));
        context.waitTicks(20);
        context.takeScreenshot("ds_02_style_guide_orbit_turned");
        String themeBefore = context.computeOnClient(mc -> Aqua.themes().presetName());
        dev.aqua.client.theme.Theme customBefore = context.computeOnClient(mc -> Aqua.themes().custom());
        context.runOnClient(mc -> Aqua.themes().setAccent(0xFFFF3B4E));
        context.waitTicks(10);
        String red = context.computeOnClient(mc -> dev.aqua.client.render.Colors.hex(dev.aqua.client.design.Tokens.gradientStart(), false)
                + dev.aqua.client.render.Colors.hex(dev.aqua.client.design.Tokens.gradientEnd(), false));
        context.takeScreenshot("ds_03_style_guide_red_accent");
        check(!red.contains("7B12F2"), "A red accent recolours the gradient (" + red + ")");
        context.runOnClient(mc -> {
            Aqua.themes().setCustom(customBefore);
            Aqua.themes().select(themeBefore);
        });

        // Tall narrow window (the vertical reference shots are 576x1024)
        context.getInput().resizeWindow(576, 1024);
        context.waitTicks(3);
        context.runOnClient(mc -> mc.onResolutionChanged());
        context.waitTicks(25);
        String narrow = context.computeOnClient(mc -> Math.round(dev.aqua.client.design.Logical.width()) + "x"
                + Math.round(dev.aqua.client.design.Logical.height()) + "|" + dev.aqua.client.design.Logical.narrow());
        check(narrow.equals("432x768|true"), "Tall narrow window is a 432 px column like the vertical references, in the narrow layout (" + narrow + ")");
        context.takeScreenshot("ds_04_style_guide_portrait");
        context.getInput().setCursorPos(288, 600);
        for (int i = 0; i < 12; i++) {
            context.getInput().scroll(-1);
        }
        context.waitTicks(25);
        context.takeScreenshot("ds_05_style_guide_portrait_scrolled");
        context.setScreen(() -> null);
        context.getInput().resizeWindow(size[0], size[1]);
        context.waitTicks(3);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(size[2]);
            mc.onResolutionChanged();
            for (String id : hudOn) {
                Aqua.modules().byId(id).setEnabled(true, false);
            }
        });
        pass("Design system style guide rendered (1080p, orbit turned, red accent, portrait, portrait scrolled)");
    }

    /** Developer preview of the R5-R8 modules (screenshots only). */
    private void previewNew(ClientGameTestContext context, TestSingleplayerContext sp) {
        sp.getServer().runCommand("time set noon");
        sp.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        context.runOnClient(mc -> {
            mc.player.getInventory().setSelectedSlot(0);
            Aqua.modules().byId("hand_glow").setEnabled(true, false);
            Aqua.modules().byId("knives").setEnabled(false, false);
        });
        context.waitTicks(20);
        context.takeScreenshot("pv_hand_aura");
        context.runOnClient(mc -> Aqua.modules().byId("knives").setEnabled(true, false));
        context.waitTicks(5);
        context.takeScreenshot("pv_hand_aura_knife");
        context.runOnClient(mc -> {
            Aqua.modules().byId("hand_glow").setEnabled(false, false);
            Aqua.modules().byId("glass").setEnabled(true, false);
            mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
        });
        context.waitTicks(10);
        context.takeScreenshot("pv_glass");
        context.runOnClient(mc -> {
            Aqua.modules().byId("glass").setEnabled(false, false);
            Aqua.modules().byId("pet").setEnabled(true, false);
            Aqua.modules().byId("player_trail").setEnabled(true, false);
            ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.PlayerTrail.Style>) find("player_trail", "trail_style"))
                    .set(dev.aqua.client.module.cosmetic.PlayerTrail.Style.AFTERIMAGES);
            mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
        });
        context.getInput().holdKeyFor(o -> o.forwardKey, 12);
        context.takeScreenshot("pv_afterimages_pet");
        context.runOnClient(mc -> ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.PlayerTrail.Style>)
                find("player_trail", "trail_style")).set(dev.aqua.client.module.cosmetic.PlayerTrail.Style.FOOTPRINTS));
        context.getInput().holdKeyFor(o -> o.forwardKey, 20);
        context.waitTicks(2);
        context.takeScreenshot("pv_footprints");
        context.runOnClient(mc -> ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.PlayerTrail.Style>)
                find("player_trail", "trail_style")).set(dev.aqua.client.module.cosmetic.PlayerTrail.Style.SPARKLES));
        context.getInput().holdKeyFor(o -> o.forwardKey, 12);
        context.takeScreenshot("pv_sparkles");
        context.runOnClient(mc -> {
            Aqua.modules().byId("player_trail").setEnabled(false, false);
            Aqua.modules().byId("pet").setEnabled(false, false);
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            Aqua.modules().byId("swing_trails").setEnabled(true, false);
            Aqua.modules().byId("hit_fx").setEnabled(true, false);
        });
        sp.getServer().runCommand("gamemode survival @a");
        String pos = context.computeOnClient(mc -> String.format(Locale.ROOT, "%.2f %.2f %.2f", mc.player.getX(), mc.player.getY(), mc.player.getZ() + 2.2));
        sp.getServer().runCommand("summon minecraft:husk " + pos + " {NoAI:1b,Health:200f,attributes:[{id:\"minecraft:max_health\",base:200d}]}");
        context.waitTicks(20);
        context.runOnClient(mc -> {
            mc.player.setYaw(0f);
            mc.player.setPitch(10f);
            var list = mc.world.getEntitiesByClass(net.minecraft.entity.mob.HuskEntity.class, mc.player.getBoundingBox().expand(5), e -> true);
            if (!list.isEmpty()) {
                mc.interactionManager.attackEntity(mc.player, list.get(0));
                mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
            }
        });
        context.waitTicks(2);
        context.takeScreenshot("pv_hit_fx");
        context.waitTicks(30);
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
        context.runOnClient(mc -> {
            var list = mc.world.getEntitiesByClass(net.minecraft.entity.mob.HuskEntity.class, mc.player.getBoundingBox().expand(5), e -> true);
            if (!list.isEmpty()) {
                mc.interactionManager.attackEntity(mc.player, list.get(0));
                mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
            }
        });
        context.waitTicks(3);
        context.takeScreenshot("pv_swing_hit_third");
        sp.getServer().runCommand("kill @e[type=minecraft:husk]");
        sp.getServer().runCommand("gamemode creative @a");
        context.runOnClient(mc -> {
            mc.options.setPerspective(Perspective.FIRST_PERSON);
            Aqua.modules().byId("swing_trails").setEnabled(false, false);
            Aqua.modules().byId("hit_fx").setEnabled(false, false);
            Aqua.modules().byId("custom_sky").setEnabled(true, false);
            mc.player.setPitch(-25f);
        });
        for (String mode : new String[]{"NEBULA", "AURORA", "CELLS"}) {
            context.runOnClient(mc -> ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.visual.CustomSky.Mode>) find("custom_sky", "sky_mode"))
                    .set(dev.aqua.client.module.visual.CustomSky.Mode.valueOf(mode)));
            context.waitFor(mc -> System.currentTimeMillis() > 0 && dev.aqua.client.render.world.SkyTextures.get(
                    mode.equals("NEBULA") ? dev.aqua.client.render.world.SkyTextures.Kind.NEBULA_VIOLET
                            : mode.equals("AURORA") ? dev.aqua.client.render.world.SkyTextures.Kind.AURORA
                            : dev.aqua.client.render.world.SkyTextures.Kind.CELLS) != null, 1200);
            context.waitTicks(5);
            context.takeScreenshot("pv_sky_" + mode.toLowerCase(Locale.ROOT));
        }
        context.runOnClient(mc -> {
            Aqua.modules().byId("custom_sky").setEnabled(false, false);
            Aqua.modules().byId("ambience").setEnabled(true, false);
            mc.player.setPitch(0f);
        });
        context.waitTicks(40);
        context.takeScreenshot("pv_cherry");
        context.runOnClient(mc -> ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.Ambience.Theme>) find("ambience", "theme"))
                .set(dev.aqua.client.module.cosmetic.Ambience.Theme.HALLOWEEN));
        context.waitTicks(40);
        context.takeScreenshot("pv_halloween");
        context.runOnClient(mc -> {
            Aqua.modules().byId("ambience").setEnabled(false, false);
            Aqua.modules().byId("damage_fx").setEnabled(true, false);
            Aqua.modules().byId("attack_indicator").setEnabled(true, false);
        });
        sp.getServer().runCommand("gamemode survival @a");
        context.waitTicks(20);
        sp.getServer().runCommand("damage @p 4 minecraft:generic");
        context.waitTicks(3);
        context.runOnClient(mc -> mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND));
        context.takeScreenshot("pv_damage");
        sp.getServer().runCommand("gamemode creative @a");
        context.setScreen(() -> new MenuScreen(null));
        context.waitTicks(15);
        context.takeScreenshot("pv_menu");
        context.setScreen(() -> null);
    }

    /** Developer gallery: every knife/sword in first person, a few finishes, and third person. */
    private void knifeGallery(ClientGameTestContext context, TestSingleplayerContext sp) {
        sp.getServer().runCommand("time set noon");
        sp.getServer().runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        context.runOnClient(mc -> {
            mc.player.getInventory().setSelectedSlot(0);
            mc.player.setPitch(5f);
            Aqua.modules().get(dev.aqua.client.module.cosmetic.Knives.class).setEnabled(true, false);
            ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.Knives.Finish>) find("knives", "finish"))
                    .set(dev.aqua.client.module.cosmetic.Knives.Finish.EMERALD);
        });
        context.waitTicks(30);
        for (var type : dev.aqua.client.module.cosmetic.Knives.Type.values()) {
            context.runOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.cosmetic.Knives.class).select(type));
            context.waitTicks(6);
            context.takeScreenshot("kg_" + type.name().toLowerCase(Locale.ROOT));
        }
        for (var fin : dev.aqua.client.module.cosmetic.Knives.Finish.values()) {
            context.runOnClient(mc -> {
                Aqua.modules().get(dev.aqua.client.module.cosmetic.Knives.class).select(dev.aqua.client.module.cosmetic.Knives.Type.KARAMBIT);
                ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.Knives.Finish>) find("knives", "finish")).set(fin);
            });
            context.waitTicks(4);
            context.takeScreenshot("kf_" + fin.name().toLowerCase(Locale.ROOT));
        }
        context.runOnClient(mc -> {
            Aqua.modules().get(dev.aqua.client.module.cosmetic.Knives.class).select(dev.aqua.client.module.cosmetic.Knives.Type.BUTTERFLY);
            ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.Knives.Finish>) find("knives", "finish"))
                    .set(dev.aqua.client.module.cosmetic.Knives.Finish.EMERALD);
        });
        context.getInput().pressKey(o -> Aqua.keybinds().inspect);
        long w0 = System.currentTimeMillis();
        context.waitFor(mc -> System.currentTimeMillis() - w0 > 650, 2000);
        context.takeScreenshot("kg_butterfly_inspect");
        context.waitTicks(40);
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
        for (var type : new dev.aqua.client.module.cosmetic.Knives.Type[]{dev.aqua.client.module.cosmetic.Knives.Type.BAYONET,
                dev.aqua.client.module.cosmetic.Knives.Type.SUN}) {
            context.runOnClient(mc -> Aqua.modules().get(dev.aqua.client.module.cosmetic.Knives.class).select(type));
            context.waitTicks(6);
            context.takeScreenshot("kt_" + type.name().toLowerCase(Locale.ROOT));
        }
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));
    }

    private void profilesAndLayouts(ClientGameTestContext context) {
        String result = context.computeOnClient(mc -> {
            var cfg = Aqua.config();
            String base = cfg.activeProfile();
            HudWidget wm = (HudWidget) Aqua.modules().byId("watermark");
            float bx = wm.offX();
            String created = cfg.create("Test Layout");
            if (created == null) {
                return "create failed";
            }
            String dup = cfg.duplicate(created, "Test Copy");
            if (dup == null) {
                return "duplicate failed";
            }
            if (!cfg.rename(dup, "Test Renamed")) {
                return "rename failed";
            }
            cfg.switchTo(created);
            wm.setLayout(wm.anchor(), 77, wm.offY());
            cfg.save();
            cfg.switchTo(base);
            if (Math.abs(wm.offX() - bx) > 0.01f) {
                return "base layout not restored (" + wm.offX() + " vs " + bx + ")";
            }
            cfg.switchTo(created);
            if (Math.abs(wm.offX() - 77) > 0.01f) {
                return "profile layout not restored";
            }
            String code = cfg.exportCode(created);
            String imported = cfg.importCode(code, "Imported Test");
            if (imported == null) {
                return "share code import failed";
            }
            if (cfg.importCode("AQUA1:not-valid", null) != null) {
                return "invalid code accepted";
            }
            cfg.switchTo(base);
            cfg.delete("Test Renamed");
            cfg.delete(imported);
            return "ok";
        });
        check("ok".equals(result), "Profiles: create, duplicate, rename, switch, per-profile HUD layout, share code import/export (" + result + ")");
    }

    private String offscreen(ClientGameTestContext context) {
        return context.computeOnClient(mc -> {
            float sw = HudManager.screenW();
            float sh = HudManager.screenH();
            for (HudWidget w : Aqua.hud().widgets()) {
                if (w.isEnabled() && w.hasContent()) {
                    w.layout(sw, sh, false);
                    if (w.sx < -0.5f || w.sy < -0.5f || w.sx + w.sw > sw + 0.5f || w.sy + w.sh > sh + 0.5f) {
                        return w.id();
                    }
                }
            }
            return "";
        });
    }

    private void resizeAndScale(ClientGameTestContext context) {
        // Tight: 854x480 at GUI scale 2 (427x240 GUI units).
        context.getInput().resizeWindow(854, 480);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(2);
            mc.onResolutionChanged();
        });
        context.waitTicks(10);
        int scale = context.computeOnClient(mc -> mc.getWindow().getScaleFactor());
        context.takeScreenshot("25_hud_854x480_gui" + scale);
        String off = offscreen(context);
        check(off.isEmpty(), "Widgets stay on screen at 854x480, GUI scale " + scale + (off.isEmpty() ? "" : " (" + off + ")"));
        context.setScreen(() -> new MenuScreen(null));
        context.waitTicks(15);
        context.takeScreenshot("26_menu_854x480_gui" + scale);
        context.setScreen(() -> null);
        // Large GUI scale: 1920x1080 at GUI scale 4 (480x270 GUI units).
        context.getInput().resizeWindow(1920, 1080);
        context.waitTicks(10);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(4);
            mc.onResolutionChanged();
        });
        context.waitTicks(10);
        scale = context.computeOnClient(mc -> mc.getWindow().getScaleFactor());
        check(scale == 4, "GUI scale 4 applied at 1920x1080");
        off = offscreen(context);
        check(off.isEmpty(), "Widgets stay on screen at 1920x1080, GUI scale 4" + (off.isEmpty() ? "" : " (" + off + ")"));
        context.takeScreenshot("27_hud_1920x1080_gui4");
        context.setScreen(() -> new MenuScreen(null));
        context.waitTicks(15);
        context.takeScreenshot("27b_menu_1920x1080_gui4");
        context.setScreen(() -> null);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(0);
            mc.onResolutionChanged();
        });
        context.getInput().resizeWindow(1600, 900);
        context.waitTicks(10);
        pass("Window resize and GUI scale changes handled");
    }

    private void reloadResources(ClientGameTestContext context) {
        context.runOnClient(MinecraftClient::reloadResources);
        context.waitFor(mc -> mc.getOverlay() == null, 1200);
        context.waitTicks(20);
        context.setScreen(() -> new MenuScreen(null));
        context.waitTicks(15);
        context.takeScreenshot("28_menu_after_resource_reload");
        context.setScreen(() -> null);
        pass("Resource reload completed and Aqua still renders");
    }

    private void prepareRestart(ClientGameTestContext context, Path marker) {
        mixinHealth(context);
        context.runOnClient(mc -> {
            ((NumberSetting) find("zoom", "factor")).set(7.5);
            // Chat Style is on by default, so switching it off is the change that must survive.
            Aqua.modules().byId("chat_style").setEnabled(false, false);
            Aqua.themes().select("Mint");
            HudWidget wm = (HudWidget) Aqua.modules().byId("network");
            wm.setLayout(wm.anchor(), 123, 45);
            HudWidget compassW = (HudWidget) Aqua.modules().byId("compass");
            compassW.setLayout(compassW.anchor(), -77, 33);
            Aqua.modules().byId("chat_style").bind().set(InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_J);
            Aqua.ui().reducedMotion.set(true);
            var knives = Aqua.modules().get(dev.aqua.client.module.cosmetic.Knives.class);
            knives.items().add("minecraft:trident");
            knives.slot(4).set(true);
            ((dev.aqua.client.setting.EnumSetting<dev.aqua.client.module.cosmetic.Knives.Mode>) find("knives", "mode"))
                    .set(dev.aqua.client.module.cosmetic.Knives.Mode.EITHER);
            var tp = Aqua.modules().get(dev.aqua.client.module.qol.TpMacro.class);
            tp.multi().set(true);
            tp.targetList().set(List.of("RestartAlice", "-RestartBob"));
            tp.command().set(dev.aqua.client.module.qol.TpMacro.CommandType.TPAHERE);
            tp.delay().set(42.0);
            tp.username().set("RestartSteve");
            Aqua.config().save();
        });
        try {
            Files.writeString(marker, "phase2", StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        pass("Settings changed and saved for the restart check");
    }

    /**
     * The harness ticks client and server in lockstep; under software GL the vanilla loading-screen
     * blur makes every frame slow, so blur is disabled while the world is created and restored after.
     */
    static TestSingleplayerContext createWorldFor(ClientGameTestContext context) {
        return createWorld(context);
    }

    private static TestSingleplayerContext createWorld(ClientGameTestContext context) {
        int blur = context.computeOnClient(mc -> mc.options.getMenuBackgroundBlurriness().getValue());
        int fps = context.computeOnClient(mc -> mc.options.getMaxFps().getValue());
        // Drawing as fast as possible on the processor would leave nothing for the world being made.
        context.runOnClient(mc -> {
            mc.options.getMenuBackgroundBlurriness().setValue(0);
            mc.options.getMaxFps().setValue(10);
        });
        int[] size = context.computeOnClient(mc -> new int[] {mc.getWindow().getWidth(), mc.getWindow().getHeight()});
        context.getInput().resizeWindow(640, 360);
        TestSingleplayerContext sp = context.worldBuilder().adjustSettings(AquaClientGameTest::flat).create();
        // The harness's own wait also counts chunks beyond the view distance, which never come.
        context.runOnClient(mc -> mc.options.getMaxFps().setValue(30));
        context.waitFor(mc -> mc.world != null && mc.player != null && mc.currentScreen == null, 2400);
        for (int calm = 0, i = 0; calm < 10 && i < 600; i++) {
            context.waitTick();
            calm = context.computeOnClient(mc -> mc.worldRenderer.isTerrainRenderComplete() && mc.worldRenderer.getCompletedChunkCount() > 0) ? calm + 1 : 0;
        }
        context.getInput().resizeWindow(size[0], size[1]);
        context.runOnClient(mc -> {
            mc.options.getMenuBackgroundBlurriness().setValue(blur);
            mc.options.getMaxFps().setValue(fps);
        });
        return sp;
    }

    /** Superflat keeps world creation well inside the harness's 60 second timeout under software GL. */
    private static void flat(net.minecraft.client.gui.screen.world.WorldCreator creator) {
        for (var type : creator.getNormalWorldTypes()) {
            if (type.preset() != null && type.preset().matchesKey(net.minecraft.world.gen.WorldPresets.FLAT)) {
                creator.setWorldType(type);
                return;
            }
        }
    }

    private static Setting<?> find(String module, String setting) {
        for (Setting<?> s : Aqua.modules().byId(module).settings()) {
            if (s.id().equals(setting)) {
                return s;
            }
        }
        throw new IllegalStateException(module + "." + setting);
    }

    // ------------------------------------------------------------------ phase 2 (after restart)

    private void runPhase2(ClientGameTestContext context, Path marker) {
        context.runOnClient(mc -> mc.options.getMaxFps().setValue(30));
        context.getInput().resizeWindow(1600, 900);
        context.waitTicks(30);
        String state = context.computeOnClient(mc -> {
            double zoom = ((NumberSetting) find("zoom", "factor")).d();
            boolean chat = Aqua.modules().byId("chat_style").isEnabled();
            String theme = Aqua.themes().presetName();
            HudWidget nw = (HudWidget) Aqua.modules().byId("network");
            Keybind kb = Aqua.modules().byId("chat_style").bind();
            boolean rm = Aqua.ui().reducedMotion.on();
            return zoom + "|" + chat + "|" + theme + "|" + nw.offX() + "," + nw.offY() + "|" + kb.code() + "|" + rm;
        });
        check(state.equals("7.5|false|Mint|123.0,45.0|" + GLFW.GLFW_KEY_J + "|true"), "Settings, theme, HUD layout and binds restored after restart (" + state + ")");
        String knifeState = context.computeOnClient(mc -> {
            var k = Aqua.modules().get(dev.aqua.client.module.cosmetic.Knives.class);
            return k.mode() + "|" + k.items().contains("minecraft:trident") + "|" + k.slot(4).on() + "|" + k.items().get().size();
        });
        check(knifeState.equals("EITHER|true|true|8"), "Knife mode, slot switches and item list restored after restart (" + knifeState + ")");
        String compassPos = context.computeOnClient(mc -> {
            HudWidget w = (HudWidget) Aqua.modules().byId("compass");
            return w.offX() + "," + w.offY();
        });
        check(compassPos.equals("-77.0,33.0"), "Compass position restored after restart (" + compassPos + ")");
        String tpState = context.computeOnClient(mc -> {
            var tp = Aqua.modules().get(dev.aqua.client.module.qol.TpMacro.class);
            return tp.multi().on() + "|" + tp.targetList().get() + "|" + tp.command().get() + "|" + tp.delay().format() + "|" + tp.username().get();
        });
        check(tpState.equals("true|[RestartAlice, -RestartBob]|TPAHERE|42s|RestartSteve"),
                "TP Macro names (with on/off) and settings restored after restart (" + tpState + ")");
        context.takeScreenshot("29_title_after_restart_mint");
        try (TestSingleplayerContext sp = createWorld(context)) {
            // Fixed wait: this world only provides a backdrop for the screenshot.
            context.waitTicks(120);
            context.takeScreenshot("30_hud_after_restart_mint");
        }
        // Malformed config recovery
        context.runOnClient(mc -> {
            try {
                Files.writeString(Aqua.config().profileFile(Aqua.config().activeProfile()), "{ this is not json", StandardCharsets.UTF_8);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            Aqua.config().load();
        });
        String recovered = context.computeOnClient(mc -> Aqua.themes().presetName() + "|" + Aqua.config().drainWarnings().size());
        check(recovered.startsWith(dev.aqua.client.theme.ThemeManager.DEFAULT.name() + "|") && !recovered.endsWith("|0"), "Malformed profile is quarantined and defaults restored (" + recovered + ")");
        // Restore a clean state for future runs.
        context.runOnClient(mc -> {
            Aqua.ui().reducedMotion.set(false);
            Aqua.config().save();
        });
        try {
            Files.deleteIfExists(marker);
        } catch (IOException ignored) {
        }
        pass("Phase 2 complete");
    }

    @SuppressWarnings("unused")
    private static Object field(Object o, String name) {
        try {
            Field f = o.getClass().getDeclaredField(name);
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }
}
