package dev.aqua.client.spatial.vr;

import dev.aqua.client.Aqua;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Module;
import dev.aqua.client.spatial.AirContent;
import dev.aqua.client.spatial.AirWindow;
import dev.aqua.client.spatial.Windows;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The VR home: a launcher and a bar standing at one spot, and the app windows opened there. Everything
 * keeps its place while the player looks or walks around; opening more never moves what is there.
 */
public final class VrHome {
    private static boolean active;
    private static Vec3d eye = Vec3d.ZERO;
    private static float yaw;
    private static double floor;
    @Nullable private static AirWindow launcher, bar, quick;

    private VrHome() {}

    public static void init() {
        VrApps.init();
    }

    // ------------------------------------------------------------------ open and close

    public static boolean active() {
        return active;
    }

    /** Opens the home (as the key does). */
    public static void open() {
        VrMode m = VrMode.get();
        if (m != null && !m.isEnabled()) {
            m.setEnabled(true, false);
        } else if (m != null && active) {
            showLauncher(true);
        }
    }

    static void enter() {
        MinecraftClient mc = MinecraftClient.getInstance();
        Module air = Aqua.module(dev.aqua.client.spatial.AirWindows.class);
        if (active) {
            return;
        }
        if (mc.player == null || mc.world == null || air == null) {
            // Only makes sense in a world.
            Windows.later(VrHome::off);
            return;
        }
        if (!air.isEnabled()) {
            air.setEnabled(true, false);
        }
        Windows.later(() -> {
            if (mc.player == null || active) {
                return;
            }
            if (mc.currentScreen != null) {
                mc.setScreen(null);
            }
            Vec3d oldEye = eye;
            float oldYaw = yaw;
            anchor();
            active = true;
            Windows.setPointer(true);
            Surroundings.reset();
            build();
            boolean any = false;
            for (AirWindow w : Windows.all()) {
                if (w.isHome() && !w.isFixed() && !w.closing()) {
                    if (!w.pinned()) {
                        carry(w, oldEye, oldYaw);
                    }
                    w.stow(false);
                    any |= !w.minimised();
                }
            }
            if (any && launcher != null) {
                launcher.minimise(true);
                launcher.shown().snap(0);
            }
            UiSounds.click(1.2f);
        });
    }

    static void exit() {
        if (!active) {
            return;
        }
        active = false;
        VrMode m = VrMode.get();
        for (AirWindow w : Windows.all()) {
            if (!w.isHome()) {
                continue;
            }
            if (w.isFixed() || m != null && !m.reopen.on() && !w.pinned()) {
                w.close();
            } else if (!w.pinned()) {
                w.stow(true);
            }
        }
        launcher = bar = quick = null;
        UiSounds.click(0.8f);
    }

    /** Switches the module off. */
    static void off() {
        VrMode m = VrMode.get();
        if (m != null && m.isEnabled()) {
            m.setEnabled(false, false);
        }
    }

    /** The world was left. */
    public static void leave() {
        active = false;
        launcher = bar = quick = null;
        Surroundings.reset();
        off();
    }

    private static void anchor() {
        MinecraftClient mc = MinecraftClient.getInstance();
        eye = new Vec3d(mc.player.getX(), mc.player.getY() + 1.62, mc.player.getZ());
        floor = mc.player.getY();
        yaw = mc.player.getYaw();
    }

    // ------------------------------------------------------------------ furniture

    private static void build() {
        bar = Windows.add(new BarContent()).furniture();
        launcher = Windows.add(new LauncherContent()).furniture();
        quick = Windows.add(new QuickContent()).furniture();
        quick.minimise(true);
        quick.shown().snap(0);
        arrange();
    }

    private static void arrange() {
        put(launcher, 0, -1.5f, 2.15f, 0.55f);
        put(bar, 0, 26.5f, 1.55f, 0.5f);
        put(quick, 27, 8, 1.5f, 0);
    }

    private static void put(@Nullable AirWindow w, float side, float pitch, float distance, float bend) {
        if (w == null) {
            return;
        }
        w.panel.unit = w.content.metres() / w.content.size()[0];
        w.panel.bend = bend / distance;
        w.panel.pos = eye.add(Vec3d.fromPolar(pitch, yaw + side).multiply(distance));
        w.panel.turn(yaw + side, pitch);
    }

    /** Rebuilds the furniture after the look was changed. */
    public static void restyle() {
        if (!active) {
            return;
        }
        Windows.later(() -> {
            if (!active) {
                return;
            }
            boolean l = launcher != null && !launcher.minimised(), q = quick != null && !quick.minimised();
            int tab = launcher != null && launcher.content instanceof LauncherContent c ? c.tab : 0;
            for (AirWindow w : new AirWindow[]{launcher, bar, quick}) {
                if (w != null) {
                    w.close();
                }
            }
            build();
            ((LauncherContent) launcher.content).tab = tab;
            launcher.minimise(!l);
            quick.minimise(!q);
        });
    }

    /** The launcher is open in the glass look, where its icons float without a panel behind them. */
    public static boolean floatingIcons() {
        return active && launcherShown() && VrMode.get() != null && VrMode.get().look.get() == dev.aqua.client.spatial.SpatialStyle.Look.GLASS;
    }

    static boolean launcherShown() {
        return launcher != null && !launcher.minimised();
    }

    static int launcherTab() {
        return launcher != null && launcher.content instanceof LauncherContent c ? c.tab : 0;
    }

    static boolean quickShown() {
        return quick != null && !quick.minimised();
    }

    static void showLauncher(boolean on) {
        if (launcher != null) {
            launcher.minimise(!on);
        }
    }

    static void showLauncher(int tab) {
        if (launcher != null && launcher.content instanceof LauncherContent c) {
            boolean same = launcherShown() && c.tab == tab;
            c.tab = tab;
            showLauncher(!same);
        }
    }

    static void showQuick(boolean on) {
        if (quick != null) {
            quick.minimise(!on);
        }
    }

    // ------------------------------------------------------------------ apps

    /** Opens an app, or brings it forward if it is open. */
    public static void launch(VrApp app) {
        AirWindow w = find(app);
        if (w != null) {
            show(w);
            return;
        }
        AirContent c;
        try {
            c = app.open().get();
        } catch (RuntimeException e) {
            dev.aqua.client.util.Problems.report("The app " + app.name() + " could not be opened", e);
            Aqua.notifications().warn(app.name(), "It could not be opened");
            return;
        }
        AirWindow n = Windows.open(c);
        n.app = app.id();
        showLauncher(false);
    }

    @Nullable
    static AirWindow find(VrApp app) {
        for (AirWindow w : Windows.all()) {
            if (app.id().equals(w.app) && !w.closing()) {
                return w;
            }
        }
        return null;
    }

    /** Shows a window that was put away; one that stands elsewhere comes to a free place in the home. */
    static void show(AirWindow w) {
        boolean near = w.panel.pos.distanceTo(eye) < 7;
        boolean away = w.minimised() || w.stowed();
        w.stow(false);
        w.minimise(false);
        if (!near && !w.pinned()) {
            place(w);
        } else if (!away) {
            w.nudge();
        }
        showLauncher(false);
    }

    /** True if {@code w} belongs in the open home. */
    public static boolean open(AirWindow w) {
        return active && w.isHome();
    }

    /** Gives a window a free place on the arc around the middle of the home. */
    public static void place(AirWindow w) {
        Windows.place(w, eye.add(0, 0.06, 0), yaw, 0, false);
    }

    /** Keeps a window where it was relative to the home when the home is opened somewhere else. */
    private static void carry(AirWindow w, Vec3d oldEye, float oldYaw) {
        float turn = yaw - oldYaw;
        Vec3d o = w.panel.pos.subtract(oldEye).rotateY((float) Math.toRadians(-turn));
        w.panel.pos = eye.add(o);
        w.panel.turn(w.panel.yaw() + turn, w.panel.pitch());
    }

    /** Moves the whole home, windows included, to where the player is now. */
    public static void recentre() {
        if (!active || MinecraftClient.getInstance().player == null) {
            return;
        }
        Vec3d oldEye = eye;
        float oldYaw = yaw;
        anchor();
        arrange();
        for (AirWindow w : Windows.all()) {
            if (w.isHome() && !w.isFixed() && !w.pinned()) {
                carry(w, oldEye, oldYaw);
            }
        }
        Surroundings.reset();
    }

    static List<AirWindow> windows() {
        return Windows.all().stream().filter(w -> !w.isFixed() && !w.closing()).toList();
    }

    // ------------------------------------------------------------------ surroundings and hands

    public static void onHurt() {
        if (active) {
            Surroundings.dismiss("You took damage");
        }
    }

    /** True while the world is fully hidden by the home's surroundings. */
    public static boolean enclosed() {
        return active && Surroundings.closed();
    }

    static Vec3d eye() {
        return eye;
    }

    static float yaw() {
        return yaw;
    }

    static double floor() {
        return floor;
    }

    /** Called once a frame before windows are drawn into the world. */
    public static void renderBehind(MatrixStack ms, Vec3d cam) {
        Surroundings.render(ms, cam, active);
    }

    public static void renderFront(MatrixStack ms, Vec3d cam) {
        if (active) {
            Hands.render(ms, cam);
        }
        Surroundings.seal(ms);
    }

    /** True if the game's own hand and held item should not be drawn. */
    public static boolean hidesHand() {
        VrMode m = VrMode.get();
        return active && m != null && (!m.pointers.is(VrMode.Pointers.OFF) || enclosed());
    }

    static float near(Vec3d cam) {
        return (float) Math.hypot(cam.x - eye.x, cam.z - eye.z);
    }
}
