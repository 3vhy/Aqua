package dev.aqua.client.gui;

import net.minecraft.client.gui.screen.Screen;
import org.jetbrains.annotations.Nullable;

/** Opens Aqua's menu (the panel menu). */
public final class Menus {
    private Menus() {}

    public static Screen create(@Nullable Screen parent) {
        return new ClickGuiScreen(parent);
    }

    /** True while Aqua's menu is open. */
    public static boolean isMenu(@Nullable Screen s) {
        return s instanceof ClickGuiScreen;
    }
}
