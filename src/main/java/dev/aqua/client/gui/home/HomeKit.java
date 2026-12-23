package dev.aqua.client.gui.home;

import dev.aqua.client.render.Icon;

/** Shared by the title and pause screens. */
public final class HomeKit {
    /** An entry of a menu. */
    public record Item(String label, Icon icon, Runnable action) {}

    private HomeKit() {}
}
