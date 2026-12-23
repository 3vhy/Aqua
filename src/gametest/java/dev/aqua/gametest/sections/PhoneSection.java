package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.phone.PhoneModule;
import dev.aqua.client.phone.PhoneNotifications;
import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.phone.os.PhoneScreen;
import dev.aqua.client.phone.os.PhoneState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.Perspective;
import org.lwjgl.glfw.GLFW;

import java.util.Set;

/** The phone, used with real keys and clicks. Choose parts with AQUA_PHONE_PARTS (hand,shell,apps,web,games,store,sizes). */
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
        if (part("hand")) {
            hand();
        }
        if (part("shell")) {
            shell();
        }
        if (part("apps")) {
            apps();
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
            for (Perspective p : new Perspective[]{Perspective.THIRD_PERSON_FRONT, Perspective.THIRD_PERSON_BACK}) {
                context.runOnClient(mc -> mc.options.setPerspective(p));
                ticks(6);
                shot("phone_third_" + m[0].toLowerCase() + (p == Perspective.THIRD_PERSON_BACK ? "_back" : ""));
            }
            context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));
        }
        model("EIGHTEEN_PRO", "ORANGE");
        key(GLFW.GLFW_KEY_H);
        ticks(25);
        check(context.computeOnClient(mc -> !PhoneModule.get().isOut() && PhoneState.held() < 0.05f), "H puts the phone away");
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
