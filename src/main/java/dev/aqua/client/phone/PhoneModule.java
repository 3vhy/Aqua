package dev.aqua.client.phone;

import dev.aqua.client.Aqua;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.phone.device.Finish;
import dev.aqua.client.phone.device.PhoneModel;
import dev.aqua.client.phone.os.PhoneBoot;
import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.phone.os.PhoneScreen;
import dev.aqua.client.phone.os.Wallpapers;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.KeySetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.Setting;
import dev.aqua.client.setting.StringSetting;
import net.minecraft.client.util.InputUtil;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** The Aqua phone: take it out in your left hand, or open it in front of you. */
public final class PhoneModule extends Module {
    public enum Look implements EnumSetting.Displayable {
        DARK("Dark"), LIGHT("Light"), DAY("With the Minecraft day");

        private final String label;

        Look(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    public enum Fold implements EnumSetting.Displayable {
        AUTO("Open in full view"), OPEN("Always open"), CLOSED("Always folded");

        private final String label;

        Fold(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    public final EnumSetting<PhoneModel> model = add(new EnumSetting<>("model", "Model", PhoneModel.EIGHTEEN_PRO));
    public final EnumSetting<Finish> finish = add(new EnumSetting<>("finish", "Finish", Finish.ORANGE));
    public final EnumSetting<Fold> fold = add(new EnumSetting<>("fold", "Duo", Fold.AUTO)).visibleWhen(() -> model.get().folds());
    public final EnumSetting<Look> look = add(new EnumSetting<>("look", "Appearance", Look.DARK));
    public final BoolSetting largeText = add(new BoolSetting("large_text", "Larger text", false));
    public final NumberSetting size = add(new NumberSetting("hand_size", "Size in hand", 1.0, 0.6, 1.5, 0.05).unit("x"));
    public final NumberSetting handX = add(new NumberSetting("hand_x", "Hand: left / right", 0, -1, 1, 0.05));
    public final NumberSetting handY = add(new NumberSetting("hand_y", "Hand: down / up", 0, -1, 1, 0.05));
    public final NumberSetting tilt = add(new NumberSetting("hand_tilt", "Hand: turn", 0, -30, 30, 1).unit("°"));
    public final BoolSetting showHand = add(new BoolSetting("show_hand", "Show your hand", true));
    public final BoolSetting wheel = add(new BoolSetting("hand_wheel", "Mouse wheel scrolls it", true)
            .describe("While the phone is in your hand the wheel scrolls it. Number keys, or the wheel with the hotbar key held, still change your slot."));
    public final BoolSetting lock = add(new BoolSetting("lock", "Lock screen", true)
            .describe("Shows the clock and notifications when you take the phone out after a while"));
    public final BoolSetting awayBanners = add(new BoolSetting("away_banners", "Notifications while put away", true));
    public final BoolSetting keepPlaying = add(new BoolSetting("keep_playing", "Keep videos playing while put away", false));
    public final KeySetting takeOut = add(key("key_take_out", "Take out / put away", GLFW.GLFW_KEY_H));
    public final KeySetting open = add(key("key_open", "Open in front of you", GLFW.GLFW_KEY_N));
    public final KeySetting next = add(key("key_next", "Next video / page down", GLFW.GLFW_KEY_J));
    public final KeySetting previous = add(key("key_previous", "Previous video / page up", GLFW.GLFW_KEY_U));
    public final KeySetting touch = add(key("key_touch", "Touch the screen (hold)", GLFW.GLFW_KEY_V)
            .describe("While held: the mouse moves a finger on the phone, click taps, the wheel scrolls. You can keep walking."));
    public final KeySetting hotbar = add(key("key_hotbar", "Wheel for the hotbar (hold)", GLFW.GLFW_KEY_Z)
            .describe("While held, the wheel changes your hotbar slot instead of scrolling the phone in your hand"));
    public final StringSetting wallpaper = add(new StringSetting("wallpaper", "Wallpaper", Wallpapers.Design.TIDE.name(), 400)).visibleWhen(() -> false);

    @Nullable private static PhoneModule instance;
    private boolean out;

    public PhoneModule() {
        super("phone", "Aqua Phone", "A phone for your left hand: web, videos, music, camera, games and an app store. H takes it out, N opens it.",
                Category.PHONE, true, "phone", "mobile", "browser", "youtube", "tiktok", "instagram", "games", "app store", "smartphone");
        instance = this;
        PhoneBoot.start();
    }

    private static KeySetting key(String id, String name, int glfw) {
        KeySetting k = new KeySetting(id, name);
        return k.withDefault("KEYSYM:" + glfw);
    }

    @Nullable
    public static PhoneModule get() {
        return instance;
    }

    /** True while the phone is in the hand. */
    public boolean isOut() {
        return out && isEnabled();
    }

    public void setOut(boolean on) {
        if (on == out || on && !isEnabled()) {
            return;
        }
        out = on;
        UiSounds.click(on ? 1.5f : 0.9f);
        if (on) {
            PhoneOs.get().wake();
        }
    }

    public boolean touching() {
        return isOut() && mc.currentScreen == null && isHeld(touch);
    }

    /** True when the wheel scrolls the phone in the hand without the touch key. */
    public boolean wheelScrolls() {
        return isOut() && wheel.on() && mc.currentScreen == null && !isHeld(hotbar);
    }

    /** True if this key means "the wheel changes the hotbar" right now. */
    public static boolean ownsKey(KeySetting k) {
        return instance != null && instance.isOut() && instance.wheel.on() && instance.hotbar.keybind().sameAs(k.keybind());
    }

    private static boolean isHeld(KeySetting k) {
        var b = k.keybind();
        if (!b.isBound()) {
            return false;
        }
        long w = mc.getWindow().getHandle();
        return b.type() == InputUtil.Type.MOUSE ? GLFW.glfwGetMouseButton(w, b.code()) == GLFW.GLFW_PRESS : InputUtil.isKeyPressed(mc.getWindow(), b.code());
    }

    /** Opens the phone in front of the player. */
    public void openFull() {
        if (mc.currentScreen instanceof PhoneScreen) {
            return;
        }
        PhoneOs.get().wake();
        mc.setScreen(new PhoneScreen(mc.currentScreen));
    }

    @Override
    public void onKeySetting(KeySetting k) {
        if (k == takeOut) {
            setOut(!out);
        } else if (k == open) {
            openFull();
        } else if (k == next || k == previous) {
            if (!out) {
                setOut(true);
                return;
            }
            PhoneOs.get().page(k == next ? 1 : -1);
        }
    }

    @Override
    protected void onDisable() {
        out = false;
        if (mc.currentScreen instanceof PhoneScreen s) {
            s.close();
        }
    }

    @Override
    public String settingGroup(Setting<?> s) {
        if (s instanceof KeySetting) {
            return "Keys";
        }
        if (s.id().startsWith("hand_") || s == showHand) {
            return "In your hand";
        }
        return s == lock || s == awayBanners || s == keepPlaying ? "Behaviour" : "Phone";
    }

    public boolean dark() {
        return switch (look.get()) {
            case DARK -> true;
            case LIGHT -> false;
            case DAY -> {
                long t = mc.world == null ? 13000 : Math.floorMod(mc.world.getTimeOfDay(), 24000L);
                yield t > 12800 && t < 23200;
            }
        };
    }

    /** Whether the Duo is open right now, in full view or in the hand. */
    public boolean duoOpen(boolean fullView) {
        return model.get().folds() && switch (fold.get()) {
            case AUTO -> fullView;
            case OPEN -> true;
            case CLOSED -> false;
        };
    }

    public static boolean ready() {
        return instance != null && Aqua.ui() != null;
    }
}
