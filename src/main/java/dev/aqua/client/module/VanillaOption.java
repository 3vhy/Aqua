package dev.aqua.client.module;

import dev.aqua.client.Aqua;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.SimpleOption;

import java.util.function.Function;

/**
 * An on/off option of Minecraft that a module holds on while it is enabled. The player's own value is
 * remembered in Aqua's settings, so switching the module off restores it even after a restart.
 */
public final class VanillaOption {
    private final String key;
    private final Function<GameOptions, SimpleOption<Boolean>> option;

    public VanillaOption(String key, Function<GameOptions, SimpleOption<Boolean>> option) {
        this.key = key;
        this.option = option;
    }

    public void hold() {
        GameOptions o = MinecraftClient.getInstance().options;
        if (o == null) {
            return;
        }
        if (saved() == null) {
            store(option.apply(o).getValue());
        }
        option.apply(o).setValue(true);
    }

    public void release() {
        GameOptions o = MinecraftClient.getInstance().options;
        Boolean was = saved();
        if (o == null || was == null) {
            return;
        }
        option.apply(o).setValue(was);
        store(null);
        o.write();
    }

    private Boolean saved() {
        for (String part : Aqua.ui().borrowedOptions.get().split(",")) {
            if (part.startsWith(key + "=")) {
                return part.endsWith("=true");
            }
        }
        return null;
    }

    private void store(Boolean value) {
        StringBuilder sb = new StringBuilder();
        for (String part : Aqua.ui().borrowedOptions.get().split(",")) {
            if (!part.isBlank() && !part.startsWith(key + "=")) {
                sb.append(sb.isEmpty() ? "" : ",").append(part);
            }
        }
        if (value != null) {
            sb.append(sb.isEmpty() ? "" : ",").append(key).append('=').append(value);
        }
        Aqua.ui().borrowedOptions.set(sb.toString());
    }
}
