package dev.aqua.client.spatial;

import dev.aqua.client.Aqua;
import dev.aqua.client.gui.Menus;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.KeySetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** Settings and keys of the windows in the air. */
public final class AirWindows extends Module {
    public enum Pointer implements EnumSetting.Displayable {
        LOOK("When I look at one"),
        HOLD("While I hold the key");

        private final String label;

        Pointer(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    public final KeySetting openKey = add(new KeySetting("open_key", "Open the menu in the air").withDefault("KEYSYM:" + dev.aqua.client.module.KeybindManager.airKey()));
    public final KeySetting recentreKey = add(new KeySetting("recentre_key", "Bring windows back in front").withDefault("KEYSYM:" + GLFW.GLFW_KEY_PERIOD));
    public final KeySetting pointerKey = add(new KeySetting("pointer_key", "Pointing on / off").withDefault("KEYSYM:" + GLFW.GLFW_KEY_COMMA));
    public final EnumSetting<Pointer> pointer = add(new EnumSetting<>("pointer", "Click windows", Pointer.LOOK)
            .describe("When your clicks go to a window instead of the game. With 'While I hold the key' the pointing key above has to be held."));
    public final NumberSetting distance = add(new NumberSetting("distance", "Distance", 2.4, 1.2, 5, 0.1).unit(" blocks")
            .describe("How far away new windows open. They keep the same apparent size."));
    public final NumberSetting curve = add(new NumberSetting("curve", "Curve", 0.45, 0, 1, 0.05)
            .describe("0 is a flat window. 1 bends it round you like a curved monitor."));
    public final BoolSetting onTop = add(new BoolSetting("on_top", "Always on top", false)
            .describe("Draws windows over blocks and mobs that stand in front of them."));
    public final BoolSetting frosted = add(new BoolSetting("frosted", "Frosted glass", true)
            .describe("Shows the world blurred through windows. Turn off for a little more FPS."));
    public final NumberSetting tint = add(new NumberSetting("tint", "Glass darkness", 0.55, 0, 1, 0.05));
    public final BoolSetting letGo = add(new BoolSetting("let_go", "Let go when hurt", true)
            .describe("For 4 seconds after you take damage windows fade and every click goes to the game."));
    public final NumberSetting refresh = add(new NumberSetting("refresh", "Refresh rate", 60, 20, 144, 2).unit(" per second")
            .describe("How often the window you point at is redrawn. The others are redrawn less often."));
    public final BoolSetting remember = add(new BoolSetting("remember", "Remember pinned windows", true)
            .describe("Pinned windows are saved for each world or server and dimension, on this computer only."));

    public AirWindows() {
        super("air_windows", "Windows in the Air", "Open the menu, phone or browser as a glass window that stays where you leave it in the world",
                Category.PHONE, true, "vr", "3d", "hologram", "panel", "float", "spatial", "screen", "vision");
        add(new ActionSetting("open_now", "Aqua menu", "Open in the air", () -> Spatial.openInAir(Menus.create(null)))
                .describe("Puts the menu on a window in front of you."));
        add(new ActionSetting("close_all", "Open windows", "Close all", () -> Windows.closeAll(false))
                .describe("Closes every window that is not pinned."));
    }

    /** Hooks the windows into the game (called while it starts). */
    public static void init() {
        Windows.init();
        dev.aqua.client.spatial.vr.VrHome.init();
    }

    static AirWindows get() {
        return Aqua.modules() == null ? null : Aqua.module(AirWindows.class);
    }

    /** Whether looking at a window points at it. */
    boolean pointing(boolean on) {
        if (!isEnabled()) {
            return false;
        }
        if (pointer.is(Pointer.HOLD)) {
            dev.aqua.client.module.Keybind k = pointerKey.keybind();
            return Windows.typing() != null || k.isBound() && down(k);
        }
        return on;
    }

    private static boolean down(dev.aqua.client.module.Keybind k) {
        return k.type() == InputUtil.Type.MOUSE ? GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), k.code()) == GLFW.GLFW_PRESS
                : InputUtil.isKeyPressed(mc.getWindow(), k.code());
    }

    @Override
    public void onKeySetting(KeySetting key) {
        if (key == openKey) {
            Windows.toggleMenu();
        } else if (key == recentreKey) {
            Windows.recentre();
        } else if (key == pointerKey && !pointer.is(Pointer.HOLD)) {
            Windows.setPointer(!Windows.pointerOn());
            Aqua.notifications().info("Pointing", Windows.pointerOn() ? "Clicks go to the window you look at" : "Clicks go to the game");
        }
    }

    @Override
    protected void onDisable() {
        Windows.suspend();
    }
}
