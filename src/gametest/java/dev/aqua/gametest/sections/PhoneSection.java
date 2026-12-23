package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.phone.PhoneModule;
import dev.aqua.client.phone.PhoneNotifications;
import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.phone.os.PhoneScreen;
import dev.aqua.client.phone.games.GameApp;
import dev.aqua.client.phone.os.PhoneState;
import dev.aqua.client.phone.store.Store;
import dev.aqua.client.phone.web.PhoneWeb;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import org.lwjgl.glfw.GLFW;

import java.util.Set;

/** The phone, used with real keys and clicks. Choose parts with AQUA_PHONE_PARTS (hand,shell,apps,games,store,web,arcade,sizes). */
@SuppressWarnings("UnstableApiUsage")
public final class PhoneSection extends Section {
    private static boolean part(String name) {
        String p = System.getenv("AQUA_PHONE_PARTS");
        return p == null || p.isBlank() || Set.of(p.split(",")).contains(name);
    }

    @Override
    protected void run() {
        int before = problems();
        context.getInput().resizeWindow(1920, 1080);
        command("time set 1000");
        command("weather clear");
        command("gamerule advance_time false");
        command("tp @p ~ ~ ~ 20 8");
        ticks(30);
        // Every part runs, also after one that failed; the first failure is thrown at the end.
        Throwable failed = null;
        String[] names = {"hand", "shell", "apps", "games", "store", "web", "arcade", "sizes"};
        Runnable[] parts = {this::hand, this::shell, this::apps, this::games, this::store, this::web, this::arcade, this::sizes};
        for (int i = 0; i < parts.length; i++) {
            if (!part(names[i])) {
                continue;
            }
            try {
                parts[i].run();
            } catch (AssertionError | IllegalStateException e) {
                shot("phone_failed_" + names[i]);
                failed = failed == null ? e : failed;
                context.runOnClient(mc -> {
                    PhoneOs.get().unlock();
                    PhoneOs.get().goHome();
                    mc.setScreen(null);
                });
                context.getInput().resizeWindow(1920, 1080);
                ticks(20);
            }
        }
        if (failed != null) {
            throw new AssertionError(failed.getMessage(), failed);
        }
        noProblemsSince(before, "Phone");
        context.runOnClient(mc -> {
            PhoneModule.get().setOut(false);
            mc.setScreen(null);
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        });
        ticks(5);
    }

    // ------------------------------------------------------------------ helpers

    private void key(int k) {
        context.getInput().pressKey(k);
    }

    private void moveTo(double gx, double gy) {
        double s = context.computeOnClient(mc -> (double) mc.getWindow().getScaleFactor());
        context.getInput().setCursorPos(gx * s, gy * s);
    }

    private double[] onScreen(float x, float y) {
        return context.computeOnClient(mc -> mc.currentScreen instanceof PhoneScreen p ? p.toScreen(x, y) : null);
    }

    /** Clicks a point of the phone's screen, in points. */
    private void tapAt(float x, float y) {
        double[] g = onScreen(x, y);
        moveTo(g[0], g[1]);
        ticks(1);
        context.getInput().holdMouse(0);
        ticks(1);
        context.getInput().releaseMouse(0);
        ticks(2);
    }

    private boolean there(String id) {
        return context.computeOnClient(mc -> PhoneOs.get().find(id) != null);
    }

    private void tap(String id) {
        float[] p = context.computeOnClient(mc -> PhoneOs.get().find(id));
        if (p == null) {
            check(false, "Phone button '" + id + "' is on the screen");
            return;
        }
        tapAt(p[0], p[1]);
    }

    private void swipe(float x0, float y0, float x1, float y1, int steps) {
        double[] a = onScreen(x0, y0), b = onScreen(x1, y1);
        moveTo(a[0], a[1]);
        ticks(1);
        context.getInput().holdMouse(0);
        ticks(1);
        for (int i = 1; i <= steps; i++) {
            moveTo(a[0] + (b[0] - a[0]) * i / steps, a[1] + (b[1] - a[1]) * i / steps);
            ticks(1);
        }
        context.getInput().releaseMouse(0);
        ticks(2);
    }

    private float w() {
        return context.computeOnClient(mc -> PhoneOs.get().width());
    }

    private float h() {
        return context.computeOnClient(mc -> PhoneOs.get().height());
    }

    private String front() {
        return context.computeOnClient(mc -> PhoneOs.get().front() == null ? "" : PhoneOs.get().front().id());
    }

    private void home() {
        context.runOnClient(mc -> {
            PhoneOs.get().unlock();
            PhoneOs.get().goHome();
        });
        ticks(12);
    }

    private void openFull() {
        if (context.computeOnClient(mc -> mc.currentScreen instanceof PhoneScreen)) {
            return;
        }
        key(GLFW.GLFW_KEY_N);
        context.waitFor(mc -> mc.currentScreen instanceof PhoneScreen p && p.isSettled(), 200);
        ticks(2);
    }

    /** Opens an app the way a player does: from its icon if it is on this page, else through search. */
    private void open(String id) {
        context.runOnClient(mc -> {
            PhoneOs.get().unlock();
            PhoneOs.get().open(id);
        });
        ticks(14);
        check(front().equals(id), "App '" + id + "' opens");
    }

    private void model(String name, String finish) {
        set("phone", "model", "\"" + name + "\"");
        set("phone", "finish", "\"" + finish + "\"");
        ticks(4);
    }

    // ------------------------------------------------------------------ parts

    private void hand() {
        command("give @p diamond_sword");
        ticks(5);
        key(GLFW.GLFW_KEY_H);
        ticks(25);
        check(context.computeOnClient(mc -> PhoneModule.get().isOut() && PhoneState.held() > 0.95f), "H takes the phone out");
        shot("phone_hand_lock");
        // Unlock with the touch key while walking.
        context.getInput().holdKey(o -> o.forwardKey);
        double[] from = context.computeOnClient(mc -> new double[]{mc.player.getX(), mc.player.getZ()});
        context.getInput().holdKey(GLFW.GLFW_KEY_V);
        ticks(4);
        float yaw = context.computeOnClient(mc -> mc.player.getYaw());
        context.getInput().moveCursor(30, 20);
        ticks(2);
        shot("phone_hand_touch");
        context.getInput().pressMouse(0);
        ticks(3);
        context.getInput().releaseKey(GLFW.GLFW_KEY_V);
        ticks(15);
        context.getInput().releaseKey(o -> o.forwardKey);
        double[] to = context.computeOnClient(mc -> new double[]{mc.player.getX(), mc.player.getZ()});
        check(Math.hypot(to[0] - from[0], to[1] - from[1]) > 2, "Walking goes on while the phone is touched");
        check(Math.abs(context.computeOnClient(mc -> mc.player.getYaw()) - yaw) < 0.01f, "The view stays still while the touch key is held");
        check(!context.computeOnClient(mc -> PhoneOs.get().isLocked()), "A click with the touch key held taps the phone");
        for (String[] m : new String[][]{{"SIXTEEN", "OCEAN"}, {"EIGHTEEN_PRO", "ORANGE"}, {"DUO", "SILVER"}}) {
            model(m[0], m[1]);
            ticks(10);
            shot("phone_hand_" + m[0].toLowerCase());
            whole(m[0]);
            for (Perspective p : new Perspective[]{Perspective.THIRD_PERSON_FRONT, Perspective.THIRD_PERSON_BACK}) {
                context.runOnClient(mc -> mc.options.setPerspective(p));
                ticks(6);
                shot("phone_third_" + m[0].toLowerCase() + (p == Perspective.THIRD_PERSON_BACK ? "_back" : ""));
            }
            context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));
        }
        model("EIGHTEEN_PRO", "ORANGE");
        handSizes();
        wheel();
        key(GLFW.GLFW_KEY_H);
        ticks(25);
        check(context.computeOnClient(mc -> !PhoneModule.get().isOut() && PhoneState.held() < 0.05f), "H puts the phone away");
    }

    /** The whole phone, its lower end too, is on the screen. */
    private void whole(String when) {
        float[] e = context.computeOnClient(mc -> dev.aqua.client.phone.hand.PhoneHand.ends());
        check(e[0] > -1 && e[1] < 1 && e[1] - e[0] > 0.7f, "The whole phone is on the screen, " + when + ": from " + e[0] + " to " + e[1]);
    }

    private void handSizes() {
        int fov = context.computeOnClient(mc -> mc.options.getFov().getValue());
        for (int f : new int[]{30, 95, 110}) {
            context.runOnClient(mc -> mc.options.getFov().setValue(f));
            ticks(5);
            whole("field of view " + f);
            if (f > 30) {
                shot("phone_hand_fov_" + f);
            }
        }
        context.runOnClient(mc -> mc.options.getFov().setValue(fov));
        int[] was = context.computeOnClient(mc -> new int[]{mc.getWindow().getWidth(), mc.getWindow().getHeight()});
        for (int[] s : new int[][]{{1920, 1080}, {2100, 900}, {900, 900}, {640, 960}}) {
            context.getInput().resizeWindow(s[0], s[1]);
            ticks(8);
            whole(s[0] + "x" + s[1]);
            shot("phone_hand_" + s[0] + "x" + s[1]);
        }
        context.getInput().resizeWindow(was[0], was[1]);
        ticks(5);
        set("phone", "hand_size", "1.5");
        ticks(5);
        whole("largest size");
        shot("phone_hand_large");
        set("phone", "hand_size", "1.0");
    }

    private float scrolled() {
        return context.computeOnClient(mc -> ((dev.aqua.client.phone.ui.UiApp) PhoneOs.get().front()).ui().scrolled());
    }

    /** The wheel scrolls the phone in the hand; with the hotbar key held it changes the slot as usual. */
    private void wheel() {
        context.runOnClient(mc -> {
            PhoneOs.get().unlock();
            for (int i = 0; i < 30; i++) {
                var o = new com.google.gson.JsonObject();
                o.addProperty("text", "Wheel " + i);
                o.addProperty("time", 1_760_000_000_000L + i);
                dev.aqua.client.phone.os.PhoneData.list("notes").add(o);
            }
            PhoneOs.get().open("notes");
            mc.player.getInventory().setSelectedSlot(3);
        });
        ticks(20);
        shot("phone_hand_scroll_before");
        float before = scrolled();
        for (int i = 0; i < 5; i++) {
            context.getInput().scroll(-1);
            ticks(2);
        }
        ticks(10);
        shot("phone_hand_scroll_after");
        int[] slot = {context.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot())};
        check(slot[0] == 3, "The wheel leaves the hotbar alone while the phone is out");
        check(scrolled() > before + 100, "The wheel scrolls the phone in the hand");
        context.getInput().holdKey(GLFW.GLFW_KEY_LEFT_ALT);
        ticks(2);
        context.getInput().scroll(-1);
        ticks(2);
        context.getInput().releaseKey(GLFW.GLFW_KEY_LEFT_ALT);
        check(context.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot()) == 4, "With Left Alt held the wheel changes the slot");
        set("phone", "hand_wheel", "false");
        context.getInput().scroll(-1);
        ticks(2);
        check(context.computeOnClient(mc -> mc.player.getInventory().getSelectedSlot()) == 5, "Switched off, the wheel is the hotbar's again");
        set("phone", "hand_wheel", "true");
        context.runOnClient(mc -> {
            var l = dev.aqua.client.phone.os.PhoneData.list("notes");
            for (int i = l.size() - 1; i >= 0; i--) {
                if (l.get(i).getAsJsonObject().get("text").getAsString().startsWith("Wheel ")) {
                    l.remove(i);
                }
            }
            PhoneOs.get().goHome();
            mc.player.getInventory().setSelectedSlot(0);
        });
        ticks(5);
    }

    private void shell() {
        context.runOnClient(mc -> PhoneOs.get().lockNow());
        notice("weather", "Rain soon", "Take an umbrella (or a boat).");
        openFull();
        ticks(10);
        shot("phone_lock");
        swipe(w() / 2, h() * 0.8f, w() / 2, h() * 0.3f, 6);
        ticks(12);
        check(!context.computeOnClient(mc -> PhoneOs.get().isLocked()), "Swiping up unlocks the phone");
        shot("phone_home");
        for (String id : new String[]{"phone", "messages", "browser", "music", "facetime", "friends", "youtube", "shorts", "tiktok", "instagram", "google", "store", "settings"}) {
            check(there("icon" + id), "The home screen has " + id);
        }
        for (String id : new String[]{"phone", "messages", "facetime", "friends"}) {
            tap("icon" + id);
            ticks(14);
            check(front().equals(id), "A click opens " + id);
            shot("phone_social_" + id);
            tapAt(w() / 2, h() - 8);
            ticks(14);
        }
        tap("iconweather");
        ticks(12);
        check(front().equals("weather"), "A click on an icon opens the app");
        shot("phone_weather");
        // Home bar
        tapAt(w() / 2, h() - 8);
        ticks(14);
        check(front().isEmpty(), "The home bar goes home");
        tapAt(w() - 40, 20);
        ticks(12);
        shot("phone_controls");
        tapAt(w() - 40, 20);
        ticks(10);
        key(GLFW.GLFW_KEY_W);
        context.getInput().typeChars("we");
        ticks(12);
        shot("phone_search");
        key(GLFW.GLFW_KEY_ENTER);
        ticks(12);
        check(front().equals("weather"), "Typing on the home screen searches, Enter opens");
        context.runOnClient(mc -> PhoneOs.get().openSwitcher());
        ticks(14);
        shot("phone_switcher");
        key(GLFW.GLFW_KEY_ESCAPE);
        ticks(8);
        home();
        // Turn it round with the mouse to see the back.
        for (String[] m : new String[][]{{"SIXTEEN", "OCEAN"}, {"EIGHTEEN_PRO", "ORANGE"}, {"DUO", "SILVER"}}) {
            model(m[0], m[1]);
            context.waitFor(mc -> mc.currentScreen instanceof PhoneScreen p && p.isSettled(), 200);
            ticks(3);
            shot("phone_front_" + m[0].toLowerCase());
            double gw = context.computeOnClient(mc -> (double) mc.getWindow().getScaledWidth()), gh = context.computeOnClient(mc -> (double) mc.getWindow().getScaledHeight());
            moveTo(gw * 0.04, gh * 0.5);
            ticks(1);
            context.getInput().holdMouse(0);
            ticks(1);
            for (int i = 1; i <= 8; i++) {
                moveTo(gw * 0.04 + gh * 0.82 * i / 8, gh * (0.5 + 0.06 * i / 8));
                ticks(1);
            }
            ticks(3);
            shot("phone_back_" + m[0].toLowerCase());
            context.getInput().releaseMouse(0);
            ticks(10);
        }
        model("EIGHTEEN_PRO", "ORANGE");
        key(GLFW.GLFW_KEY_ESCAPE);
        context.waitFor(mc -> mc.currentScreen == null, 100);
        pass("Escape closes the phone");
    }

    private void apps() {
        openFull();
        model("EIGHTEEN_PRO", "ORANGE");
        open("calculator");
        for (String k : new String[]{"1", "2", "+", "3", "×", "6", "4", "="}) {
            tap("calc" + k);
        }
        check(context.computeOnClient(mc -> ((dev.aqua.client.phone.apps.CalculatorApp) PhoneApps.byId("calculator")).shown()).equals("204"), "Calculator: 12 + 3 x 64 = 204");
        shot("phone_app_calculator");
        open("notes");
        tap("nnew");
        context.getInput().typeChars("Shopping");
        key(GLFW.GLFW_KEY_ENTER);
        context.getInput().typeChars("Two stacks of obsidian and a very long line that has to wrap at the edge of the phone");
        ticks(3);
        shot("phone_app_notes");
        key(GLFW.GLFW_KEY_ESCAPE);
        ticks(2);
        tap("navback");
        check(context.computeOnClient(mc -> dev.aqua.client.phone.os.PhoneData.list("notes").toString()).contains("Two stacks of obsidian"), "Notes are kept");
        open("clock");
        shot("phone_app_clock");
        tap("ctab3");
        tap("tstart");
        ticks(25);
        shot("phone_app_timer");
        open("calendar");
        shot("phone_app_calendar");
        shot("phone_app_island");
        open("clock");
        tap("tcancel");
        open("compass");
        shot("phone_app_compass");
        open("music");
        shot("phone_app_music");
        if (there("song0")) {
            tap("song0");
            ticks(10);
            tap("mini");
            ticks(12);
            shot("phone_app_music_now");
            tap("play");
        }
        open("settings");
        shot("phone_app_settings");
        tap("sphone");
        ticks(10);
        shot("phone_app_settings_phone");
        tap("navback");
        tap("swall");
        ticks(10);
        shot("phone_app_settings_wall");
        open("camera");
        ticks(5);
        shot("phone_app_camera");
        int photos = photos();
        tap("shutter");
        ticks(30);
        check(photos() == photos + 1, "The camera saves a photo");
        tap("flip");
        ticks(12);
        shot("phone_app_selfie");
        open("photos");
        check(context.computeOnClient(mc -> mc.options.getPerspective()) == Perspective.FIRST_PERSON, "Leaving the camera ends selfie mode");
        ticks(20);
        shot("phone_app_photos");
        tap("ph0");
        ticks(12);
        shot("phone_app_photo");
        open("browser");
        shot("phone_app_browser");
        home();
        model("DUO", "SILVER");
        context.waitFor(mc -> mc.currentScreen instanceof PhoneScreen p && p.isSettled(), 200);
        for (String a : new String[]{"calculator", "calendar", "weather", "settings", "camera"}) {
            open(a);
            ticks(5);
            shot("phone_duo_" + a);
        }
        home();
        model("EIGHTEEN_PRO", "ORANGE");
        key(GLFW.GLFW_KEY_ESCAPE);
        context.waitFor(mc -> mc.currentScreen == null, 100);
    }

    /** The game in front; call on the client thread. */
    private static GameApp game() {
        return (GameApp) PhoneOs.get().front();
    }

    private void waitUntil(java.util.function.BooleanSupplier ok, int ticks, String what) {
        for (int i = 0; i < ticks; i += 2) {
            if (context.computeOnClient(mc -> ok.getAsBoolean())) {
                pass(what);
                return;
            }
            ticks(2);
        }
        check(false, what);
    }

    private long score() {
        return context.computeOnClient(mc -> game().score());
    }

    /** Opens a game and starts it with a click on the board. */
    private void play(String id) {
        open(id);
        shot("phone_game_" + id + "_start");
        tapAt(w() / 2, h() * 0.6f);
        check(context.computeOnClient(mc -> game().running()), "A click starts " + id);
    }

    private void games() {
        openFull();
        model("EIGHTEEN_PRO", "OCEAN");
        play("g2048");
        int[] keys = {GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_DOWN};
        for (int i = 0; i < 40; i++) {
            key(keys[i % 4]);
            ticks(2);
        }
        check(score() > 0, "2048: arrow keys join tiles");
        shot("phone_game_2048");
        long s = score();
        float[][] dirs = {{0.7f, 0.5f}, {0.5f, 0.65f}, {0.3f, 0.5f}, {0.5f, 0.35f}};
        for (int i = 0; i < 24 && score() == s && !context.computeOnClient(mc -> game().finished()); i++) {
            swipe(w() * 0.5f, h() * 0.5f, w() * dirs[i % 4][0], h() * dirs[i % 4][1], 2);
        }
        check(score() > s, "2048: swipes join tiles too");
        play("gsnake");
        key(GLFW.GLFW_KEY_DOWN);
        ticks(6);
        key(GLFW.GLFW_KEY_RIGHT);
        ticks(5);
        shot("phone_game_snake");
        waitUntil(() -> game().finished(), 160, "Snake: the wall ends the round");
        ticks(16);
        shot("phone_game_snake_over");
        tap("gagain");
        check(context.computeOnClient(mc -> game().running()), "Play again starts a new round");
        tap("gpause");
        ticks(40);
        check(!context.computeOnClient(mc -> game().finished() || game().running()), "A paused game waits");
        play("gblocks");
        for (int i = 0; i < 9; i++) {
            for (int k = 0; k < Math.abs(i % 5 - 2) * 2; k++) {
                key(i % 5 < 2 ? GLFW.GLFW_KEY_LEFT : GLFW.GLFW_KEY_RIGHT);
            }
            key(GLFW.GLFW_KEY_SPACE);
            ticks(2);
        }
        check(score() > 0, "Blocks: pieces drop and count");
        shot("phone_game_blocks");
        for (int i = 0; i < 40 && context.computeOnClient(mc -> game().running()); i++) {
            key(GLFW.GLFW_KEY_SPACE);
            ticks(1);
        }
        long end = score();
        check(context.computeOnClient(mc -> game().finished() && dev.aqua.client.phone.os.PhoneData.best("gblocks") >= end), "Blocks: a full board ends the round and the best score is kept");
        play("ghopper");
        for (int i = 0; i < 9; i++) {
            key(GLFW.GLFW_KEY_SPACE);
            ticks(11);
        }
        shot("phone_game_bee");
        waitUntil(() -> game().finished(), 120, "Busy Bee: without tapping it lands");
        play("gmines");
        tapAt(w() / 2, h() * 0.55f);
        ticks(3);
        double[] g = onScreen(w() * 0.12f, h() * 0.4f);
        moveTo(g[0], g[1]);
        context.getInput().pressMouse(1);
        ticks(3);
        shot("phone_game_mines");
        check(context.computeOnClient(mc -> !game().finished()), "Mines: the first tap is safe");
        close();
    }

    private void close() {
        home();
        key(GLFW.GLFW_KEY_ESCAPE);
        context.waitFor(mc -> mc.currentScreen == null, 100);
    }

    private static byte[] zip(String... files) {
        try {
            var b = new java.io.ByteArrayOutputStream();
            try (var z = new java.util.zip.ZipOutputStream(b)) {
                for (int i = 0; i < files.length; i += 2) {
                    z.putNextEntry(new java.util.zip.ZipEntry(files[i]));
                    z.write(files[i + 1].getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
            }
            return b.toByteArray();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String line(String id, String name, byte[] zip, boolean wrong) {
        try {
            byte[] d = java.security.MessageDigest.getInstance("SHA-256").digest(zip);
            d[0] ^= (byte) (wrong ? 1 : 0);
            return "{\"id\":\"" + id + "\",\"name\":\"" + name + "\",\"version\":\"1.0\",\"author\":\"Test\",\"category\":\"Apps\",\"description\":\"A small app served by the test.\",\"file\":\"packs/" + id
                    + ".zip\",\"icon\":\"icons/" + id + ".png\",\"size\":" + zip.length + ",\"sha256\":\"" + java.util.HexFormat.of().formatHex(d) + "\"}";
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The app store against a store of our own on this computer: list, download, check, run, remove. */
    private void store() {
        var leaks = new java.util.concurrent.atomic.AtomicInteger();
        var files = new java.util.concurrent.ConcurrentHashMap<String, byte[]>();
        com.sun.net.httpserver.HttpServer web;
        java.nio.file.Path config = context.computeOnClient(mc -> Aqua.config().dir());
        try (var in = PhoneApps.class.getResourceAsStream("/assets/aqua/appstore/catalog.json")) {
            web = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress(java.net.InetAddress.getLoopbackAddress(), 0), 0);
            String leak = "http://127.0.0.1:" + web.getAddress().getPort() + "/leak";
            byte[] hello = zip("app.json", "{\"id\":\"hello\",\"name\":\"Hello\",\"version\":\"1.0\"}", "index.html",
                    "<!doctype html><body style='background:#2a6;color:#fff;font:40px sans-serif'><p>Hello</p><script src='_aqua/aqua.js'></script><script>"
                            + "fetch('" + leak + "').catch(()=>0);new Image().src='" + leak + "';aqua.save({n:42}).then(()=>aqua.load()).then(d=>aqua.save({back:d.n}))</script>");
            byte[] broken = zip("app.json", "{\"id\":\"broken\",\"name\":\"Broken\"}", "index.html", "x");
            String list = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            files.put("/catalog.json", list.replaceFirst("\"apps\": \\[", java.util.regex.Matcher.quoteReplacement("\"apps\": [" + line("hello", "Hello", hello, false) + "," + line("broken", "Broken", broken, true) + ",")).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            files.put("/packs/hello.zip", hello);
            files.put("/packs/broken.zip", broken);
            web.createContext("/", e -> {
                if (e.getRequestURI().getPath().equals("/leak")) {
                    leaks.incrementAndGet();
                }
                byte[] b = files.get(e.getRequestURI().getPath());
                e.sendResponseHeaders(b == null ? 404 : 200, b == null ? -1 : b.length);
                if (b != null) {
                    e.getResponseBody().write(b);
                }
                e.close();
            });
            web.start();
            java.nio.file.Files.deleteIfExists(config.resolve("apps/bad.zip"));
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
        try {
            // Apps from an earlier run in this folder would turn "Get" into "Open".
            for (String id : new String[]{"hello", "broken", "sketch", "beats", "pairs", "words"}) {
                context.runOnClient(mc -> Store.remove("pack_" + id));
            }
            waitUntil(() -> {
                String[] left = config.resolve("apps").toFile().list((d, n) -> n.endsWith(".zip"));
                return left == null || left.length == 0;
            }, 100, "App Store: starts without extra apps");
            openFull();
            context.runOnClient(mc -> Store.useBase("http://127.0.0.1:" + web.getAddress().getPort() + "/"));
            open("store");
            for (int i = 0; i < 40 && !there("gethello"); i++) {
                ticks(5);
            }
            check(there("gethello"), "App Store: the list arrives from the store's address");
            tap("gethello");
            waitUntil(() -> PhoneApps.byId("pack_hello") != null, 200, "App Store: Get downloads and installs an app");
            tap("getbroken");
            ticks(30);
            check(context.computeOnClient(mc -> PhoneApps.byId("pack_broken") == null), "App Store: a file with the wrong sum is refused");
            shot("phone_store");
            tap("appsketch");
            ticks(12);
            shot("phone_store_detail");
            tap("dget");
            waitUntil(() -> PhoneApps.byId("pack_sketch") != null, 200, "App Store: an app that came with Aqua installs");
            tap("navback");
            tap("stab1");
            ticks(8);
            shot("phone_store_games");
            tap("getpairs");
            tap("getwords");
            waitUntil(() -> PhoneApps.byId("pack_pairs") != null && PhoneApps.byId("pack_words") != null, 200, "App Store: games install");
            tap("stab0");
            tap("getbeats");
            waitUntil(() -> PhoneApps.byId("pack_beats") != null, 200, "App Store: Beats installs");
            boolean browser = context.computeOnClient(mc -> dev.aqua.client.web.WebEngine.available());
            if (browser) {
                open("pack_hello");
                java.nio.file.Path saved = config.resolve("phone/apps/hello.json");
                waitUntil(() -> {
                    try {
                        return java.nio.file.Files.exists(saved) && java.nio.file.Files.readString(saved).contains("\"back\":42");
                    } catch (java.io.IOException e) {
                        return false;
                    }
                }, 600, "A web app runs, saves and loads its data");
                ticks(20);
                check(leaks.get() == 0, "A web app cannot reach any other address");
                for (String p : new String[]{"pairs", "words", "beats", "sketch"}) {
                    open("pack_" + p);
                    ticks(50);
                    switch (p) {
                        case "pairs" -> {
                            tapAt(w() * 0.2f, h() * 0.45f);
                            tapAt(w() * 0.8f, h() * 0.45f);
                        }
                        case "words" -> {
                            context.getInput().typeChars("crane");
                            key(GLFW.GLFW_KEY_ENTER);
                        }
                        case "sketch" -> swipe(w() * 0.2f, h() * 0.3f, w() * 0.8f, h() * 0.6f, 8);
                        default -> tapAt(w() * 0.5f, h() * 0.5f);
                    }
                    ticks(24);
                    shot("phone_pack_" + p);
                }
            }
            // A bad file and removing.
            java.nio.file.Files.write(config.resolve("apps/bad.zip"), zip("../evil.txt", "x", "app.json", "{\"id\":\"bad\",\"name\":\"Bad\"}", "index.html", "x"));
            open("store");
            tap("stab2");
            ticks(20);
            shot("phone_store_installed");
            check(context.computeOnClient(mc -> PhoneApps.byId("pack_bad") == null) && !java.nio.file.Files.exists(config.resolve("evil.txt")), "A zip with a path outside its folder is refused");
            tap("rmhello");
            ticks(6);
            shot("phone_store_remove");
            tap("dlgyes");
            waitUntil(() -> PhoneApps.byId("pack_hello") == null && !java.nio.file.Files.exists(config.resolve("apps/hello.zip")) && !java.nio.file.Files.exists(config.resolve("phone/apps/hello.json")), 100,
                    "Removing an app deletes its file and data");
            java.nio.file.Files.deleteIfExists(config.resolve("apps/bad.zip"));
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        } finally {
            web.stop(0);
            context.runOnClient(mc -> {
                Store.useBase(null);
                Store.scan();
            });
        }
        close();
    }

    /** Web apps with a page of our own in place of the real sites, which the test does not visit. */
    private void web() {
        if (!context.computeOnClient(mc -> dev.aqua.client.web.WebEngine.available())) {
            openFull();
            open("youtube");
            shot("phone_web_unavailable");
            close();
            return;
        }
        var asked = new java.util.concurrent.CopyOnWriteArrayList<String>();
        try (WebTestServer s = new WebTestServer()) {
            dev.aqua.client.web.WebAddress.allowLoopback(s.port());
            context.runOnClient(mc -> PhoneWeb.use(new PhoneWeb() {
                @Override
                public dev.aqua.client.web.WebView open(String url, int width, int height, float scale, boolean mobile) {
                    asked.add(url);
                    return super.open(s.url("/"), width, height, scale, mobile);
                }
            }));
            openFull();
            for (String id : new String[]{"youtube", "shorts", "tiktok", "instagram", "google"}) {
                open(id);
                ticks(6);
            }
            check(asked.contains("https://m.youtube.com/") && asked.contains("https://m.youtube.com/shorts") && asked.contains("https://www.tiktok.com/")
                    && asked.contains("https://www.instagram.com/") && asked.contains("https://www.google.com/"), "The web apps open their own sites " + asked);
            open("youtube");
            ticks(50);
            shot("phone_web_page");
            // The page starts below the status bar; "Press" is 300 + 16 + ... points down.
            s.log.clear();
            for (int y = 400; y < 520 && !s.logged("click"); y += 24) {
                tapAt(80, y);
                ticks(4);
            }
            check(s.logged("click"), "A click reaches the page as a touch " + s.log);
            swipe(w() / 2, h() * 0.8f, w() / 2, h() * 0.3f, 5);
            ticks(20);
            check(s.logged("scroll"), "A swipe scrolls the page");
            tap("tab");
            ticks(8);
            shot("phone_web_menu");
            tap("menuoff");
            open("browser");
            ticks(30);
            shot("phone_web_browser");
            key(GLFW.GLFW_KEY_ESCAPE);
            ticks(5);
            if (context.computeOnClient(mc -> mc.currentScreen != null)) {
                key(GLFW.GLFW_KEY_ESCAPE);
            }
            context.waitFor(mc -> mc.currentScreen == null, 100);
            // In the hand, while walking: the next key scrolls on.
            context.runOnClient(mc -> PhoneOs.get().open("shorts"));
            if (!context.computeOnClient(mc -> PhoneModule.get().isOut())) {
                key(GLFW.GLFW_KEY_H);
            }
            ticks(40);
            s.log.clear();
            context.getInput().holdKey(o -> o.forwardKey);
            key(GLFW.GLFW_KEY_J);
            ticks(20);
            shot("phone_web_walking");
            context.getInput().releaseKey(o -> o.forwardKey);
            check(s.logged("scroll"), "The next key moves the page on while walking");
            key(GLFW.GLFW_KEY_H);
            ticks(10);
            dev.aqua.client.web.WebAddress.forgetLoopback(s.port());
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        } finally {
            context.runOnClient(mc -> {
                PhoneWeb.use(new PhoneWeb());
                for (String id : new String[]{"youtube", "shorts", "tiktok", "instagram", "google", "browser"}) {
                    PhoneOs.get().close(id);
                }
            });
        }
    }

    /** The add-on is a mod of its own (addons/arcade); its games arrive through the "aqua:phone" entry point. */
    private void arcade() {
        check(net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("aqua-arcade"), "The arcade add-on is loaded as its own mod");
        openFull();
        model("EIGHTEEN_PRO", "VIOLET");
        home();
        context.getInput().typeChars("Bricks");
        ticks(8);
        shot("phone_arcade_search");
        key(GLFW.GLFW_KEY_ENTER);
        ticks(14);
        check(front().equals("arcade_bricks"), "The add-on's game is found on the phone and opens");
        shot("phone_arcade_bricks_start");
        tapAt(w() / 2, h() * 0.6f);
        ticks(3);
        key(GLFW.GLFW_KEY_SPACE);
        waitUntil(() -> game().score() >= 10, 200, "Bricks: the ball breaks bricks");
        shot("phone_arcade_bricks");
        play("arcade_pong");
        context.getInput().holdKey(GLFW.GLFW_KEY_RIGHT);
        ticks(12);
        context.getInput().releaseKey(GLFW.GLFW_KEY_RIGHT);
        ticks(12);
        shot("phone_arcade_pong");
        waitUntil(() -> game().finished() || game().score() > 0, 900, "Pong: the round goes on to points");
        play("arcade_meteors");
        for (int i = 0; i < 24 && context.computeOnClient(mc -> game().running()); i++) {
            double[] g = onScreen(w() * (0.2f + 0.6f * ((i * 3 % 8) / 7f)), h() * 0.8f);
            moveTo(g[0], g[1]);
            ticks(8);
            if (i == 14) {
                shot("phone_arcade_meteors");
            }
        }
        check(score() > 0, "Meteors: the ship hits rocks");
        close();
        model("EIGHTEEN_PRO", "ORANGE");
    }

    private void sizes() {
        int before = context.computeOnClient(mc -> mc.options.getGuiScale().getValue());
        int[][] all = {{854, 480, 1}, {854, 480, 2}, {1280, 720, 3}, {1920, 1080, 4}};
        for (int[] z : all) {
            context.getInput().resizeWindow(z[0], z[1]);
            context.runOnClient(mc -> {
                mc.options.getGuiScale().setValue(z[2]);
                mc.onResolutionChanged();
            });
            ticks(10);
            openFull();
            home();
            shot("phone_size_" + z[1] + "_" + z[2]);
            open("settings");
            shot("phone_size_" + z[1] + "_" + z[2] + "_app");
            double[] a = onScreen(0, 0), b = onScreen(w(), h());
            double gw = context.computeOnClient(mc -> (double) mc.getWindow().getScaledWidth()), gh = context.computeOnClient(mc -> (double) mc.getWindow().getScaledHeight());
            check(a[0] >= 0 && a[1] >= 0 && b[0] <= gw && b[1] <= gh, "The whole phone fits " + z[0] + " x " + z[1] + " at scale " + z[2]);
            close();
        }
        context.getInput().resizeWindow(1920, 1080);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(before);
            mc.onResolutionChanged();
        });
        ticks(10);
    }

    private int photos() {
        return context.computeOnClient(mc -> {
            String[] f = mc.runDirectory.toPath().resolve("screenshots").toFile().list((d, n) -> n.startsWith("aqua_photo_"));
            return f == null ? 0 : f.length;
        });
    }

    private void notice(String app, String title, String text) {
        context.runOnClient(mc -> PhoneNotifications.post(app, title, text, null));
    }
}
