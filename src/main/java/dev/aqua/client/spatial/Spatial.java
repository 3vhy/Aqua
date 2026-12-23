package dev.aqua.client.spatial;

import dev.aqua.client.gui.Menus;
import dev.aqua.client.spatial.vr.VrHome;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;

/** Screens as windows in the world. */
public final class Spatial {
    private Spatial() {}

    /** True if a screen can be put in the air right now (in a world, with the feature on). */
    public static boolean available() {
        MinecraftClient mc = MinecraftClient.getInstance();
        AirWindows m = AirWindows.get();
        return m != null && m.isEnabled() && mc.world != null && mc.player != null;
    }

    /**
     * Puts a screen on a window floating in front of the player; it stays there while they walk
     * around. If it is open on the monitor it moves over. Screens that cannot work in the air
     * (inventories, chat, pause) and calls outside a world open normally.
     */
    public static void openInAir(Screen screen) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!available() || !ScreenContent.accepts(screen)) {
            if (mc.currentScreen != screen) {
                mc.setScreen(screen);
            }
            return;
        }
        for (AirWindow w : Windows.all()) {
            if (w.content instanceof ScreenContent c && c.screen() == screen && !w.closing()) {
                // Already there: bring it back in front.
                Windows.later(() -> Windows.placeInFront(w));
                return;
            }
        }
        // After the click that asked for it has finished.
        Windows.later(() -> {
            if (mc.world == null) {
                return;
            }
            if (mc.currentScreen != null) {
                mc.setScreen(null);
            }
            Windows.open(new ScreenContent(screen, Menus.isMenu(screen) ? "menu" : null));
        });
    }

    /** Opens the VR home (floating launcher and windows). */
    public static void openHome() {
        VrHome.open();
    }
}
