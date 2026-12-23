package dev.aqua.client.donut.kit;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import net.minecraft.client.gui.screen.Screen;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/**
 * A module that is a screen: switching it on (its card, its key) opens the screen, and it is "on" for
 * as long as the screen shows. Whether it was on is not saved, so a profile never opens a window.
 */
public class ScreenModule extends Module {
    private final Function<Screen, Screen> screen;
    @Nullable private Screen shown;

    /** @param screen makes the screen, given the screen to go back to (may be null) */
    public ScreenModule(String id, String name, String description, Category category, Function<Screen, Screen> screen, String... keywords) {
        super(id, name, description, category, false, keywords);
        this.screen = screen;
        hideFromModuleList();
    }

    @Override
    public boolean momentary() {
        return true;
    }

    @Override
    public void setEnabled(boolean on, boolean notify) {
        if (on && isEnabled() && mc.currentScreen != shown) {
            // Its screen was closed a moment ago: open it again.
            shown = null;
            super.setEnabled(false, false);
        }
        // Opening a screen needs no "enabled" note.
        super.setEnabled(on, false);
    }

    @Override
    protected void onEnable() {
        if (mc.getOverlay() != null) {
            return;
        }
        shown = screen.apply(mc.currentScreen instanceof GlassScreen g ? g.parent() : mc.currentScreen);
        mc.setScreen(shown);
    }

    @Override
    protected void onDisable() {
        Screen s = shown;
        shown = null;
        if (s != null && mc.currentScreen == s) {
            s.close();
        }
    }

    @Override
    public void onTick() {
        if (shown == null || mc.currentScreen != shown) {
            shown = null;
            setEnabled(false, false);
        }
    }
}
