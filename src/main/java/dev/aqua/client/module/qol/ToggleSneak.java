package dev.aqua.client.module.qol;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.module.VanillaOption;

/**
 * Sneak (reference video): pressing the sneak key switches sneaking on and off instead of holding
 * it. Uses Minecraft's own "Sneak: Toggle" option, and puts it back when switched off.
 */
public final class ToggleSneak extends Module {
    private final VanillaOption option = new VanillaOption("toggle_sneak", net.minecraft.client.option.GameOptions::getSneakToggled);

    public ToggleSneak() {
        super("toggle_sneak", "Sneak", "Toggle sneak: press the sneak key once instead of holding it.", Category.UTILITY, false,
                "toggle sneak", "sneak", "crouch");
        hideFromModuleList();
    }

    @Override
    protected void onEnable() {
        option.hold();
    }

    @Override
    public void onClientStarted() {
        option.hold();
    }

    @Override
    protected void onDisable() {
        option.release();
    }
}
