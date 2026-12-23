package dev.aqua.client.spatial;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.FxBuffers;
import dev.aqua.client.render.surface.SurfaceQueue;
import dev.aqua.client.spatial.vr.VrHome;
import dev.aqua.client.util.Problems;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.Camera;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * All windows in the air: which are open, which one is looked at, and where clicks, the wheel and the
 * keyboard go. Clicks only ever go to a window while the centre of the view is on it; otherwise the
 * game gets them exactly as always.
 */
public final class Windows {
    /** Distance windows are made for: at this distance they have their natural size. */
    public static final float NATURAL = 2.5f;
    /** Windows farther away than this are not clickable. */
    private static final double REACH = 24;

    /** The point of a window that is looked at (units of that window). */
    public record Pointed(AirWindow window, AirWindow.Part part, float x, float y, double distance) {}

    /** The line pointed along: the middle of the view, or a VR controller. */
    public record Ray(Vec3d from, Vec3d dir, Quaternionf turn) {}

    private enum Grab { NONE, CONTENT, MOVE, RESIZE, SWALLOW }

    private static final List<AirWindow> OPEN = new ArrayList<>();
    /** Windows left in other dimensions of this world, kept as they are. */
    private static final Map<String, List<AirWindow>> AWAY = new HashMap<>();
    @Nullable private static String world;
    @Nullable private static String dimension;

    @Nullable private static Pointed pointed;
    @Nullable private static AirWindow typing;
    private static final Set<Integer> KEYS_DOWN = new HashSet<>();
    private static final Set<Integer> HELD_BEFORE = new HashSet<>();
    private static boolean dropChar;
    /** Typing was asked for with the keyboard button: the window gets keys without a text field. */
    private static boolean typingAnywhere;
    /** The window clicked last and when: screens may focus a field a moment after the click. */
    @Nullable private static AirWindow clicked;
    private static long clickedAt;
    private static final boolean[] HELD = new boolean[3];

    // A press that a window took, until the button is let go.
    private static int button = -1;
    private static boolean byKey;
    private static Grab grab = Grab.NONE;
    @Nullable private static AirWindow grabbed;
    private static AirWindow.Part grabPart = AirWindow.Part.CONTENT;
    private static float lastX, lastY;
    private static final Vector3f grabOffset = new Vector3f();
    private static float grabUnit, grabDistance;
    private static Panel grabPanel = new Panel();
    private static float grabX, grabY;

    /** Pointing can be switched off by the player (key) and pauses by itself after a hit. */
    private static boolean pointerOn = true;
    private static long pausedUntil;
    private static int lastHurt;
    private static final Spring dim = new Spring(1, Motion.FADE);
    private static final Spring press = new Spring(0, Motion.SNAPPY);
    private static int turn;
    private static boolean started;

    private Windows() {}

    static void init() {
        if (started) {
            return;
        }
        started = true;
        SpatialLayers.init();
        SurfaceQueue.beforeWorld("spatial", Windows::frame);
        WorldRenderEvents.AFTER_ENTITIES.register(Windows::renderWorld);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> tick());
    }

    // ------------------------------------------------------------------ the list

    public static List<AirWindow> all() {
        return Collections.unmodifiableList(OPEN);
    }

    @Nullable
    public static Pointed pointed() {
        return pointed;
    }

    /** Pictures of windows drawn since the start (for the tests). */
    public static long drawn;

    /** Adds a window at its panel's current place. */
    public static AirWindow add(AirContent content) {
        AirWindow w = new AirWindow(content);
        OPEN.add(w);
        return w;
    }

    /** Opens content in front of the player, beside what is already there. */
    public static AirWindow open(AirContent content) {
        int max = 12;
        long own = OPEN.stream().filter(o -> !o.fixed && !o.closing()).count();
        if (own >= max) {
            // Close the one not used for longest that is not pinned.
            OPEN.stream().filter(o -> !o.fixed && !o.pinned && !o.closing()).min(java.util.Comparator.comparingLong(o -> o.lastUsed)).ifPresent(AirWindow::close);
        }
        AirWindow w = add(content);
        w.home = VrHome.active();
        placeInFront(w);
        pointerOn = true;
        return w;
    }

    /** Opens the Aqua menu in the air, or puts it away if it is already there. */
    static void toggleMenu() {
        for (AirWindow w : OPEN) {
            if (!w.closing() && "menu".equals(w.content.saveKey()) && !w.home) {
                w.close();
                return;
            }
        }
        Spatial.openInAir(dev.aqua.client.gui.Menus.create(null));
    }

    private static final List<Runnable> LATER = new ArrayList<>();

    /** Runs at the start of the next frame, outside of any screen's code. */
    public static void later(Runnable r) {
        LATER.add(r);
    }

    static void remove(AirWindow w) {
        w.dispose();
        OPEN.remove(w);
    }

    /** Closes everything that is not pinned. */
    public static void closeAll(boolean pinnedToo) {
        for (AirWindow w : OPEN) {
            if (!w.fixed && (pinnedToo || !w.pinned)) {
                w.close();
            }
        }
    }

    // ------------------------------------------------------------------ placing

    /** Eye position and heading used to place windows: the VR home's while it is open, else the player's. */
    private static Vec3d eye() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player == null ? Vec3d.ZERO : mc.player.getEyePos();
    }

    public static void placeInFront(AirWindow w) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return;
        }
        if (VrHome.open(w)) {
            VrHome.place(w);
            return;
        }
        float pitch = mc.player.getPitch();
        place(w, eye(), mc.player.getYaw(), Math.abs(pitch) < 28 ? 0 : Math.max(-50, Math.min(45, pitch)), false);
    }

    /**
     * Puts a window on an arc around {@code eye}: straight ahead if that is free, else to the right
     * or left of what is there.
     */
    public static void place(AirWindow w, Vec3d eye, float yaw, float pitch, boolean straight) {
        AirWindows m = AirWindows.get();
        float distance = m == null ? NATURAL : m.distance.f();
        float half = (float) Math.toDegrees(Math.atan2(w.content.metres() / 2, NATURAL)) + 2.5f;
        float at = yaw;
        if (!straight) {
            float[] taken = null;
            for (int i = 0; i < 9; i++) {
                float offset = i == 0 ? 0 : taken[i - 1];
                if (i == 0) {
                    // Candidate angles: beside every window that is already there.
                    List<Float> c = new ArrayList<>();
                    for (AirWindow o : OPEN) {
                        if (o != w && counts(o, eye)) {
                            float oy = bearing(o, eye) - yaw, oh = halfAngle(o, eye);
                            c.add(net.minecraft.util.math.MathHelper.wrapDegrees(oy + oh + half));
                            c.add(net.minecraft.util.math.MathHelper.wrapDegrees(oy - oh - half));
                        }
                    }
                    c.sort(java.util.Comparator.comparingDouble(a -> Math.abs(a) - (a > 0 ? 0.01 : 0)));
                    taken = new float[Math.max(9, c.size())];
                    for (int k = 0; k < c.size(); k++) {
                        taken[k] = c.get(k);
                    }
                }
                if (free(w, eye, yaw + offset, half, pitch)) {
                    at = yaw + offset;
                    break;
                }
            }
        }
        double free = clearance(eye, at, pitch, half, w.content.metres() / 2 * w.panel.h / w.panel.w, distance);
        float d = (float) Math.max(0.8, Math.min(distance, free - 0.12));
        putAt(w, eye, at, pitch, d);
        SpatialStore.markDirty();
    }

    public static void putAt(AirWindow w, Vec3d eye, float yaw, float pitch, float d) {
        AirWindows m = AirWindows.get();
        w.panel.unit = w.content.metres() / w.content.size()[0] * d / NATURAL;
        w.panel.bend = m == null ? 0 : m.curve.f() / Math.max(0.8f, d);
        Vec3d dir = Vec3d.fromPolar(pitch, yaw);
        w.panel.pos = eye.add(dir.multiply(d));
        w.panel.turn(yaw, pitch);
    }

    private static boolean counts(AirWindow o, Vec3d eye) {
        return !o.closing() && !o.minimised && !o.stowed() && !o.fixed && o.panel.pos.distanceTo(eye) < 8;
    }

    private static float bearing(AirWindow o, Vec3d eye) {
        return (float) Math.toDegrees(Math.atan2(-(o.panel.pos.x - eye.x), o.panel.pos.z - eye.z));
    }

    private static float halfAngle(AirWindow o, Vec3d eye) {
        return (float) Math.toDegrees(Math.atan2(o.panel.width() / 2, Math.max(0.5, o.panel.pos.distanceTo(eye)))) + 2.5f;
    }

    private static boolean free(AirWindow w, Vec3d eye, float yaw, float half, float pitch) {
        for (AirWindow o : OPEN) {
            if (o != w && counts(o, eye)) {
                float gap = Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(bearing(o, eye) - yaw));
                double op = Math.toDegrees(-Math.asin(Math.max(-1, Math.min(1, (o.panel.pos.y - eye.y) / o.panel.pos.distanceTo(eye)))));
                if (gap < halfAngle(o, eye) + half - 1.5f && Math.abs(op - pitch) < 25) {
                    return false;
                }
            }
        }
        return true;
    }

    /** How far a window of this size can go before it touches a block. */
    private static double clearance(Vec3d eye, float yaw, float pitch, float halfYaw, float halfHeight, float distance) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) {
            return distance;
        }
        float hp = (float) Math.toDegrees(Math.atan2(halfHeight, NATURAL));
        double best = distance + 1;
        for (float[] o : new float[][]{{0, 0}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1}, {0, 1}}) {
            Vec3d to = eye.add(Vec3d.fromPolar(pitch + o[1] * hp * 0.9f, yaw + o[0] * halfYaw * 0.9f).multiply(distance + 0.4));
            HitResult hit = mc.world.raycast(new RaycastContext(eye, to, RaycastContext.ShapeType.VISUAL, RaycastContext.FluidHandling.NONE, mc.player));
            if (hit.getType() != HitResult.Type.MISS) {
                best = Math.min(best, hit.getPos().distanceTo(eye));
            }
        }
        return best;
    }

    /** Brings every window that is not pinned back in front of the player, side by side. */
    public static void recentre() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return;
        }
        List<AirWindow> move = new ArrayList<>();
        for (AirWindow w : OPEN) {
            if (!w.pinned && !w.home && !w.closing()) {
                move.add(w);
            }
        }
        VrHome.recentre();
        move.sort(java.util.Comparator.comparingLong((AirWindow w) -> w.lastUsed).reversed());
        // Out of the way first, so they do not dodge their old places.
        for (AirWindow w : move) {
            w.panel.pos = w.panel.pos.add(0, 10000, 0);
        }
        for (AirWindow w : move) {
            float unit = w.panel.unit;
            placeInFront(w);
            if (w.content.keepsShape()) {
                w.panel.unit = Math.max(w.panel.unit, Math.min(unit, w.panel.unit * 3));
            }
            if (!w.minimised) {
                w.open.snap(0.6f).target(1);
            }
        }
    }

    // ------------------------------------------------------------------ where the player points

    @Nullable
    public static Ray ray() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) {
            return null;
        }
        Ray vr = Headset.pointer();
        if (vr != null) {
            return vr;
        }
        float td = mc.getRenderTickCounter().getTickProgress(true);
        if (mc.options.getPerspective().isFirstPerson() && mc.getCameraEntity() == mc.player) {
            Vec3d from = mc.player.getCameraPosVec(td);
            float yaw = mc.player.getYaw(td), pitch = mc.player.getPitch(td);
            return new Ray(from, Vec3d.fromPolar(pitch, yaw), turn(yaw, pitch));
        }
        Camera c = mc.gameRenderer.getCamera();
        return new Ray(c.getCameraPos(), Vec3d.fromPolar(c.getPitch(), c.getYaw()), turn(c.getYaw(), c.getPitch()));
    }

    private static Quaternionf turn(float yaw, float pitch) {
        return new Quaternionf().rotationYXZ((float) Math.toRadians(180 - yaw), (float) Math.toRadians(-pitch), 0);
    }

    /** True if the player's clicks may go to windows at all right now. */
    static boolean pointerActive() {
        MinecraftClient mc = MinecraftClient.getInstance();
        AirWindows m = AirWindows.get();
        return m != null && mc.player != null && mc.currentScreen == null && mc.getOverlay() == null && !mc.player.isSpectator() && !mc.player.isDead()
                && System.nanoTime() >= pausedUntil && m.pointing(pointerOn);
    }

    public static boolean pointerOn() {
        return pointerOn;
    }

    public static void setPointer(boolean on) {
        pointerOn = on;
        pausedUntil = 0;
    }

    /** True while looking at a window that takes clicks: the world must not get any. */
    public static boolean pointing() {
        return pointed != null || button >= 0 || VrHome.enclosed();
    }

    static boolean dragging(AirWindow w) {
        return grabbed == w && grab == Grab.MOVE;
    }

    static boolean resizing(AirWindow w, AirWindow.Part corner) {
        return grabbed == w && grab == Grab.RESIZE && grabPart == corner;
    }

    static float activeRate() {
        AirWindows m = AirWindows.get();
        return m == null ? 60 : m.refresh.f();
    }

    private static boolean onTop() {
        AirWindows m = AirWindows.get();
        return m != null && m.onTop.on() || VrHome.enclosed();
    }

    /** Finds what the player points at now. */
    private static void look() {
        pointed = null;
        if (!pointerActive() || OPEN.isEmpty()) {
            return;
        }
        Ray r = ray();
        if (r == null) {
            return;
        }
        Pointed best = null;
        for (AirWindow w : OPEN) {
            if (!w.usable()) {
                continue;
            }
            Panel.Hit h = w.panel.cast(r.from, r.dir);
            if (h == null || !h.front() || h.distance() > REACH || best != null && best.distance <= h.distance()) {
                continue;
            }
            AirWindow.Part part = w.partAt(h.x(), h.y());
            if (part != null) {
                best = new Pointed(w, part, h.x(), h.y(), h.distance());
            }
        }
        if (best != null && !(onTop() || clear(r, best.distance))) {
            best = null;
        }
        pointed = best;
    }

    /** Nothing solid (and no mob or player) is in front of the window at the point looked at. */
    private static boolean clear(Ray r, double distance) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) {
            return false;
        }
        HitResult t = mc.crosshairTarget;
        if (t != null && t.getType() == HitResult.Type.ENTITY && t.getPos().distanceTo(r.from) < distance) {
            return false;
        }
        Vec3d to = r.from.add(r.dir.multiply(Math.max(0, distance - 0.02)));
        HitResult hit = mc.world.raycast(new RaycastContext(r.from, to, RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS;
    }

    // ------------------------------------------------------------------ mouse

    /**
     * A mouse button in game (no screen open). Returns true if a window took it; the game must then
     * not see it.
     */
    public static boolean onMouse(int code, int modifiers, boolean down) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (OPEN.isEmpty() || mc.player == null) {
            return false;
        }
        MouseInput in = new MouseInput(code, modifiers);
        net.minecraft.client.gui.Click click = new net.minecraft.client.gui.Click(0, 0, in);
        int b = mc.options.attackKey.matchesMouse(click) ? 0 : mc.options.useKey.matchesMouse(click) ? 1 : mc.options.pickItemKey.matchesMouse(click) ? 2 : -1;
        if (b < 0) {
            return false;
        }
        if (!down) {
            if (button == b && !byKey) {
                release();
                return true;
            }
            return false;
        }
        if (mc.currentScreen != null) {
            return false;
        }
        return press(b, modifiers, false);
    }

    /**
     * The game is about to hit, use or pick because of a key or a VR trigger. Returns true if a window
     * takes it instead.
     */
    public static boolean onWorldAction(int b) {
        if (button >= 0) {
            return true;
        }
        look();
        if (pointed == null) {
            // Nothing may be hit or used in a world that cannot be seen.
            return VrHome.enclosed();
        }
        // A button that was already held when the view moved onto a window is stopped, not clicked.
        if (!HELD[b]) {
            press(b, 0, true);
        }
        return true;
    }

    private static boolean press(int b, int modifiers, boolean key) {
        look();
        Pointed p = pointed;
        if (button >= 0) {
            return true;
        }
        if (p == null) {
            if (typing != null) {
                // The first click elsewhere only lets go of the text field.
                stopTyping(typing);
                button = b;
                byKey = key;
                grab = Grab.SWALLOW;
                return true;
            }
            return false;
        }
        button = b;
        byKey = key;
        grabbed = p.window;
        grabPart = p.part;
        grab = Grab.SWALLOW;
        press.target(1);
        p.window.lastUsed = System.nanoTime();
        if (typing != null && typing != p.window) {
            stopTyping(typing);
        }
        lastX = p.x;
        lastY = p.y;
        switch (p.part) {
            case CONTENT -> {
                grab = Grab.CONTENT;
                AirWindow w = p.window;
                guard(w, () -> w.content.mouseDown(p.x, p.y, b, modifiers, false));
                checkTyping(w);
            }
            case CLOSE -> {
                if (b == 0) {
                    UiSounds.click(0.8f);
                    p.window.close();
                }
            }
            case PIN -> {
                if (b == 0) {
                    UiSounds.toggle(!p.window.pinned);
                    p.window.pin(!p.window.pinned);
                }
            }
            case KEYBOARD -> {
                if (b == 0) {
                    UiSounds.click(1.1f);
                    if (typing == p.window) {
                        stopTyping(p.window);
                    } else {
                        startTyping(p.window);
                        typingAnywhere = true;
                    }
                }
            }
            case BAR -> {
                if (b == 0) {
                    beginMove(p);
                }
            }
            case CORNER_LEFT, CORNER_RIGHT -> {
                if (b == 0) {
                    grab = Grab.RESIZE;
                    grabPanel = p.window.panel.copy();
                    grabX = p.x;
                    grabY = p.y;
                    grabUnit = p.window.panel.unit;
                }
            }
        }
        return true;
    }

    private static void beginMove(Pointed p) {
        Ray r = ray();
        if (r == null) {
            return;
        }
        grab = Grab.MOVE;
        // Where the window is, seen from the pointer: kept while the pointer turns.
        Vec3d o = p.window.panel.pos.subtract(r.from);
        grabOffset.set((float) o.x, (float) o.y, (float) o.z).rotate(new Quaternionf(r.turn).conjugate());
        grabDistance = 1;
        grabUnit = p.window.panel.unit;
        grabPanel = p.window.panel.copy();
    }

    private static void release() {
        AirWindow w = grabbed;
        int b = button;
        Grab g = grab;
        button = -1;
        byKey = false;
        grab = Grab.NONE;
        grabbed = null;
        press.target(0);
        if (w != null && g == Grab.CONTENT && !w.gone()) {
            float x = lastX, y = lastY;
            guard(w, () -> w.content.mouseUp(x, y, b));
            checkTyping(w);
        }
        if (g == Grab.MOVE || g == Grab.RESIZE) {
            SpatialStore.markDirty();
        }
    }

    /** The wheel in game. Returns true if a window took it. */
    public static boolean onScroll(double horizontal, double vertical) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (OPEN.isEmpty() || mc.currentScreen != null) {
            return false;
        }
        look();
        if (grab == Grab.MOVE && grabbed != null) {
            grabDistance = Math.max(0.3f, Math.min(6f, grabDistance * (float) Math.pow(1.1, vertical)));
            return true;
        }
        Pointed p = pointed;
        if (p == null) {
            return false;
        }
        if (p.part == AirWindow.Part.CONTENT) {
            guard(p.window, () -> p.window.content.scroll(p.x, p.y, horizontal, vertical));
        } else if (p.part == AirWindow.Part.CORNER_LEFT || p.part == AirWindow.Part.CORNER_RIGHT) {
            // On a corner the wheel changes the size of everything in the window.
            p.window.panel.unit = Math.max(0.0012f, Math.min(0.03f, p.window.panel.unit * (float) Math.pow(1.07, vertical)));
            SpatialStore.markDirty();
        }
        return true;
    }

    // ------------------------------------------------------------------ keyboard

    @Nullable
    public static AirWindow typing() {
        return typing;
    }

    static void startTyping(AirWindow w) {
        if (typing == w) {
            return;
        }
        typing = w;
        HELD_BEFORE.clear();
        HELD_BEFORE.addAll(KEYS_DOWN);
        // Whatever the player was holding stops now: keys belong to the text from here on.
        KeyBinding.unpressAll();
    }

    static void stopTyping(AirWindow w) {
        if (typing == null || w != null && typing != w) {
            return;
        }
        AirWindow t = typing;
        typing = null;
        typingAnywhere = false;
        dropChar = false;
        if (!t.gone() && !t.closing()) {
            guard(t, t.content::releaseKeyboard);
        }
    }

    private static void checkTyping(AirWindow w) {
        if (w.gone() || w.closing()) {
            return;
        }
        clicked = w;
        clickedAt = System.nanoTime();
        if (w.content.wantsKeyboard()) {
            startTyping(w);
        } else if (typing == w && !typingAnywhere) {
            stopTyping(w);
        }
    }

    /** A key in game. Returns true if a window took it. */
    public static boolean onKey(KeyInput in, int action) {
        if (action == GLFW.GLFW_PRESS) {
            KEYS_DOWN.add(in.key());
        } else if (action == GLFW.GLFW_RELEASE) {
            KEYS_DOWN.remove(in.key());
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        AirWindow w = typing;
        if (w == null || mc.currentScreen != null || mc.world == null) {
            return false;
        }
        if (in.key() >= GLFW.GLFW_KEY_F1 && in.key() <= GLFW.GLFW_KEY_F12) {
            return false;
        }
        if (action == GLFW.GLFW_RELEASE) {
            HELD_BEFORE.remove(in.key());
            guard(w, () -> w.content.keyUp(in));
            // The game may see releases: it only lets go of keys.
            return false;
        }
        if (action == GLFW.GLFW_REPEAT && HELD_BEFORE.contains(in.key())) {
            dropChar = true;
            return true;
        }
        dropChar = false;
        if (in.key() == GLFW.GLFW_KEY_ESCAPE) {
            stopTyping(w);
            UiSounds.click(0.8f);
            return true;
        }
        guard(w, () -> w.content.key(in, action == GLFW.GLFW_REPEAT));
        return true;
    }

    public static boolean onChar(CharInput in) {
        AirWindow w = typing;
        if (w == null || MinecraftClient.getInstance().currentScreen != null) {
            return false;
        }
        if (dropChar) {
            dropChar = false;
            return true;
        }
        guard(w, () -> w.content.character(in));
        return true;
    }

    private static void guard(AirWindow w, Runnable r) {
        try {
            r.run();
        } catch (Throwable t) {
            stopTypingQuietly(w);
            w.fail(t);
        }
    }

    private static void stopTypingQuietly(AirWindow w) {
        if (typing == w) {
            typing = null;
        }
    }

    // ------------------------------------------------------------------ frame

    /** Start of a frame: moves what is being dragged, finds what is looked at and draws the pictures. */
    private static void frame() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!LATER.isEmpty()) {
            List<Runnable> now = List.copyOf(LATER);
            LATER.clear();
            now.forEach(Runnable::run);
        }
        if (OPEN.isEmpty() || mc.player == null || mc.world == null) {
            pointed = null;
            return;
        }
        WorldGlass.prepare();
        if (button >= 0 && byKey && !(button == 0 ? mc.options.attackKey : button == 1 ? mc.options.useKey : mc.options.pickItemKey).isPressed()) {
            release();
        }
        if (button >= 0 && mc.currentScreen != null) {
            release();
        }
        look();
        drag();
        press.get();
        dim.target(System.nanoTime() < pausedUntil ? 0.3f : 1f).get();
        Camera cam = mc.gameRenderer.getCamera();
        Vec3d eye = cam.getCameraPos();
        Vec3d forward = Vec3d.fromPolar(cam.getPitch(), cam.getYaw());
        long now = System.nanoTime();
        List<AirWindow> list = List.copyOf(OPEN);
        int idle = 0;
        turn++;
        for (int i = 0; i < list.size(); i++) {
            AirWindow w = list.get((i + turn) % list.size());
            w.animate(pointed);
            if (w.gone()) {
                remove(w);
                continue;
            }
            if (!w.visible()) {
                continue;
            }
            boolean me = pointed != null && pointed.window == w && pointed.part == AirWindow.Part.CONTENT;
            boolean hot = me || typing == w || grabbed == w || w.open.peek() < 0.98f;
            boolean inView = inView(w, eye, forward);
            // Windows nobody points at take turns, one per frame.
            if (!hot && idle > 0 && w.surface().ready()) {
                w.redrawChrome();
                continue;
            }
            float mx = me ? pointed.x : grabbed == w && grab == Grab.CONTENT ? lastX : -1;
            float my = me ? pointed.y : grabbed == w && grab == Grab.CONTENT ? lastY : -1;
            boolean drew = w.redraw(hot, inView, mx, my, now);
            if (drew) {
                drawn++;
                if (!hot) {
                    idle++;
                }
            }
            if (w.gone()) {
                OPEN.remove(w);
                continue;
            }
            w.redrawChrome();
        }
        if (clicked != null && clicked.usable() && System.nanoTime() - clickedAt < 600_000_000L) {
            if (typing != clicked && clicked.content.wantsKeyboard()) {
                startTyping(clicked);
            }
        } else {
            clicked = null;
            if (typing != null && !typingAnywhere && !typing.content.wantsKeyboard()) {
                stopTyping(typing);
            }
        }
    }

    private static boolean inView(AirWindow w, Vec3d eye, Vec3d forward) {
        Vec3d d = w.panel.pos.subtract(eye);
        double len = d.length();
        double size = Math.max(w.panel.width(), w.panel.height());
        if (len < size) {
            return true;
        }
        return len < 40 + size * 6 && d.dotProduct(forward) / len > 0.15 - size / len * 0.6;
    }

    private static void drag() {
        AirWindow w = grabbed;
        if (w == null || grab == Grab.NONE || grab == Grab.SWALLOW) {
            return;
        }
        if (w.gone() || w.closing()) {
            grab = Grab.SWALLOW;
            return;
        }
        Ray r = ray();
        if (r == null) {
            return;
        }
        if (grab == Grab.CONTENT) {
            Panel.Hit h = w.panel.cast(r.from, r.dir);
            if (h != null && h.front()) {
                float x = Math.max(-200, Math.min(w.panel.w + 200, h.x())), y = Math.max(-200, Math.min(w.panel.h + 200, h.y()));
                float dx = x - lastX, dy = y - lastY;
                if (Math.abs(dx) > 0.01f || Math.abs(dy) > 0.01f) {
                    lastX = x;
                    lastY = y;
                    int b = button;
                    guard(w, () -> w.content.mouseDrag(x, y, dx, dy, b));
                }
            }
        } else if (grab == Grab.MOVE) {
            Vector3f o = new Vector3f(grabOffset).mul(grabDistance).rotate(r.turn);
            Vec3d to = r.from.add(o.x, o.y, o.z);
            // Follow softly, so a shaky hand does not shake the window.
            float k = Motion.reduced() ? 1 : 1f - (float) Math.exp(-dev.aqua.client.render.Anim.delta() * 18);
            w.panel.pos = w.panel.pos.lerp(to, k);
            // It keeps the size it appears to have, so it stays readable when put far away.
            w.panel.unit = grabUnit * grabDistance;
            w.panel.bend = grabPanel.bend / grabDistance;
            Vec3d eye = eye();
            w.panel.face(eye, Math.abs(w.panel.pos.y - eye.y) < 0.35 * w.panel.pos.distanceTo(eye));
        } else if (grab == Grab.RESIZE) {
            Panel.Hit h = grabPanel.cast(r.from, r.dir);
            if (h == null || !h.front()) {
                return;
            }
            boolean rightSide = grabPart == AirWindow.Part.CORNER_RIGHT;
            float dw = (h.x() - grabX) * (rightSide ? 1 : -1), dh = h.y() - grabY;
            float nw, nh, unit = grabUnit;
            if (w.content.keepsShape()) {
                float s = Math.max(0.25f, Math.min(8f, 1 + (dw / grabPanel.w + dh / grabPanel.h) / 2));
                nw = grabPanel.w;
                nh = grabPanel.h;
                unit = grabUnit * s;
            } else {
                nw = Math.max(AirWindow.MIN_W, Math.min(AirWindow.MAX_W, Math.round((grabPanel.w + dw) / 8f) * 8));
                nh = Math.max(AirWindow.MIN_H, Math.min(AirWindow.MAX_H, Math.round((grabPanel.h + dh) / 8f) * 8));
            }
            // The opposite upper corner stays where it is.
            float gw = nw * unit - grabPanel.w * grabUnit, gh = nh * unit - grabPanel.h * grabUnit;
            Vector3f right = grabPanel.right, up = grabPanel.up;
            float a = (rightSide ? gw : -gw) / 2, c = -gh / 2;
            w.panel.pos = grabPanel.pos.add(right.x * a + up.x * c, right.y * a + up.y * c, right.z * a + up.z * c);
            w.panel.unit = unit;
            w.resize((int) nw, (int) nh);
        }
    }

    // ------------------------------------------------------------------ world

    private static final Set<String> REPORTED = new HashSet<>();

    private static void renderWorld(WorldRenderContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) {
            return;
        }
        MatrixStack ms = ctx.matrices() != null ? ctx.matrices() : new MatrixStack();
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        try {
            VrHome.renderBehind(ms, cam);
            if (!OPEN.isEmpty()) {
                boolean top = onTop();
                List<AirWindow> order = new ArrayList<>(OPEN);
                order.sort((a, b) -> Double.compare(depth(b, cam), depth(a, cam)));
                AirWindows m = AirWindows.get();
                boolean blur = m != null && m.frosted.on();
                boolean captured = false;
                List<AirWindow> done = new ArrayList<>();
                for (AirWindow w : order) {
                    if (!w.visible()) {
                        continue;
                    }
                    if (blur && w.content.glass() && (!captured || overlaps(w, done, cam))) {
                        WorldGlass.capture();
                        captured = true;
                        done.clear();
                    }
                    w.renderWorld(cam, ms, FxBuffers.provider(), pointed, dim.peek(), top, blur && WorldGlass.ready());
                    done.add(w);
                }
                cursor(ms, cam, top);
            }
            VrHome.renderFront(ms, cam);
            FxBuffers.flush();
        } catch (Throwable t) {
            if (REPORTED.add(String.valueOf(t))) {
                Problems.report("Windows in the air could not be drawn", t);
            }
        }
    }

    private static double depth(AirWindow w, Vec3d cam) {
        // Furniture of the home that lies in front of windows is nearer anyway.
        return w.panel.pos.squaredDistanceTo(cam);
    }

    /** Rough check on the view sphere: does this window cover one that is already drawn? */
    private static boolean overlaps(AirWindow w, List<AirWindow> others, Vec3d cam) {
        for (AirWindow o : others) {
            Vec3d a = w.panel.pos.subtract(cam), b = o.panel.pos.subtract(cam);
            double yaw = Math.abs(net.minecraft.util.math.MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(a.x, a.z) - Math.atan2(b.x, b.z))));
            double pa = Math.toDegrees(Math.atan2(a.y, Math.hypot(a.x, a.z))), pb = Math.toDegrees(Math.atan2(b.y, Math.hypot(b.x, b.z)));
            double hw = Math.toDegrees(Math.atan2(w.panel.width() / 2, a.length()) + Math.atan2(o.panel.width() / 2, b.length()));
            double hh = Math.toDegrees(Math.atan2(w.panel.height() / 2, a.length()) + Math.atan2(o.panel.height() / 2, b.length()));
            if (yaw < hw && Math.abs(pa - pb) < hh) {
                return true;
            }
        }
        return false;
    }

    /** Where the beam of a controller ends: on the window pointed at, or null. */
    @Nullable
    public static Vec3d target() {
        Pointed p = pointed;
        return p == null ? null : p.window.panel.world(p.x, p.y, 0.01f);
    }

    /** 0-1 while a button is pressed on a window. */
    public static float pressing() {
        return press.peek();
    }

    /** The round pointer on the window looked at. */
    private static void cursor(MatrixStack ms, Vec3d cam, boolean top) {
        Pointed p = pointed;
        if (p == null || p.part != AirWindow.Part.CONTENT) {
            return;
        }
        AirPainter a = new AirPainter(p.window.panel, cam, ms, FxBuffers.provider(), top);
        // The same size on the screen at any distance.
        float s = (float) (p.distance * 0.0052) / p.window.panel.unit;
        float r = s * (1f - 0.3f * press.peek());
        float lift = a.hair() * 3 + p.window.content.pointerLift();
        a.glow(p.x - r, p.y - r, r * 2, r * 2, r, r * 1.6f, lift, Colors.withAlpha(0, 0.45f));
        a.flush();
        a.fill(p.x - r, p.y - r, r * 2, r * 2, r, lift, Colors.withAlpha(0xFFFFFF, 0.92f));
        a.border(p.x - r, p.y - r, r * 2, r * 2, r, r * 0.22f, lift, Colors.withAlpha(0x2A2F36, 0.35f));
        a.flush();
    }

    // ------------------------------------------------------------------ tick, worlds and dimensions

    private static void tick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) {
            if (world != null) {
                left();
            }
            return;
        }
        String w = SpatialStore.worldKey();
        String d = mc.world.getRegistryKey().getValue().toString();
        if (AirWindows.get() == null || !AirWindows.get().isEnabled()) {
            return;
        }
        if (!w.equals(world)) {
            if (world != null) {
                left();
            }
            world = w;
            dimension = d;
            for (AirWindow r : SpatialStore.restore(w, d)) {
                OPEN.add(r);
            }
        } else if (!d.equals(dimension)) {
            travel(dimension, d);
        }
        PlayerEntity player = mc.player;
        AirWindows m = AirWindows.get();
        if (player.hurtTime > lastHurt) {
            if (m != null && m.letGo.on() && !OPEN.isEmpty()) {
                // In a fight every click belongs to the game.
                pausedUntil = System.nanoTime() + 4_000_000_000L;
                stopTyping(null);
            }
            VrHome.onHurt();
        }
        lastHurt = player.hurtTime;
        for (AirWindow o : List.copyOf(OPEN)) {
            if (!o.gone() && !o.closing() && o.surface().ready()) {
                guard(o, o.content::tick);
            }
        }
        HELD[0] = mc.options.attackKey.isPressed();
        HELD[1] = mc.options.useKey.isPressed();
        HELD[2] = mc.options.pickItemKey.isPressed();
        SpatialStore.tick(OPEN, world, dimension, AWAY);
    }

    /** The feature was switched off: pinned windows are written down, everything goes away. */
    static void suspend() {
        if (world != null) {
            left();
        }
    }

    /** Pinned windows stay in the dimension they were pinned in; the others come along. */
    private static void travel(String from, String to) {
        List<AirWindow> stay = new ArrayList<>();
        for (AirWindow w : List.copyOf(OPEN)) {
            if (w.pinned && !w.fixed) {
                stay.add(w);
                OPEN.remove(w);
            }
        }
        stopTyping(null);
        button = -1;
        grab = Grab.NONE;
        grabbed = null;
        AWAY.computeIfAbsent(from, k -> new ArrayList<>()).addAll(stay);
        dimension = to;
        List<AirWindow> back = AWAY.remove(to);
        if (back != null) {
            OPEN.addAll(back);
        } else {
            OPEN.addAll(SpatialStore.restore(world, to));
        }
        recentre();
    }

    /** The world was left: write down the pinned windows and close everything. */
    private static void left() {
        SpatialStore.saveNow(OPEN, world, dimension, AWAY);
        VrHome.leave();
        typing = null;
        button = -1;
        grab = Grab.NONE;
        grabbed = null;
        pointed = null;
        pausedUntil = 0;
        lastHurt = 0;
        for (AirWindow w : OPEN) {
            w.dispose();
        }
        OPEN.clear();
        AWAY.values().forEach(l -> l.forEach(AirWindow::dispose));
        AWAY.clear();
        world = null;
        dimension = null;
    }
}
