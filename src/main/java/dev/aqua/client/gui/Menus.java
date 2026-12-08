package dev.aqua.client.gui;

import dev.aqua.client.design.menu.MenuScreen;
import net.minecraft.client.gui.screen.Screen;
import org.jetbrains.annotations.Nullable;

/** Opens Aqua's menu. */
public final class Menus {
    private Menus() {}

    public static Screen create(@Nullable Screen parent) {
        return new MenuScreen(parent);
    }

    /** True while Aqua's menu is open. */
    public static boolean isMenu(@Nullable Screen s) {
        return s instanceof MenuScreen;
    }
}
