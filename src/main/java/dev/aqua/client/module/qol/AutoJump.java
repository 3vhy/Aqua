package dev.aqua.client.module.qol;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.module.VanillaOption;

/** Auto Jump (reference video): Minecraft's own auto-jump option, switched from the menu. */
public final class AutoJump extends Module {
    private final VanillaOption option = new VanillaOption("auto_jump", net.minecraft.client.option.GameOptions::getAutoJump);

    public AutoJump() {
        super("auto_jump", "Auto Jump", "Minecraft's auto-jump: step up single blocks automatically while walking.", Category.UTILITY, false,
                "auto jump", "jump", "step");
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
