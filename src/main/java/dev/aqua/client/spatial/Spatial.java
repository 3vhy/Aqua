package dev.aqua.client.spatial;

import net.minecraft.client.gui.screen.Screen;

/** Screens as windows in the world. Stub: the spatial workstream fills this in. */
public final class Spatial {
    private Spatial() {}

    public static boolean available() {
        return false;
    }

    /** Puts a screen on a window floating in front of the player; it stays there while they walk around. */
    public static void openInAir(Screen screen) {}

    /** Opens the VR home (floating launcher and windows, Quest and Vision style). */
    public static void openHome() {}
}
