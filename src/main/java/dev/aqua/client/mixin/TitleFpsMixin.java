package dev.aqua.client.mixin;

import dev.aqua.client.gui.AquaTitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.InactivityFpsLimiter;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Minecraft holds menus outside a world at 60 frames a second, which stutters on faster monitors
 * (75, 120, 144 Hz do not divide by it). Aqua's title screen follows the monitor instead, never above
 * your own frame limit and only while the window is in front.
 */
@Mixin(value = InactivityFpsLimiter.class, priority = 900)
public abstract class TitleFpsMixin {
    @Shadow @Final private MinecraftClient client;
    @Shadow private int maxFps;

    @Shadow
    public abstract InactivityFpsLimiter.LimitReason getLimitReason();

    @Inject(method = "update", at = @At("RETURN"), cancellable = true)
    private void aqua$titleFps(CallbackInfoReturnable<Integer> cir) {
        if (client.currentScreen instanceof AquaTitleScreen && client.isWindowFocused()
                && getLimitReason() == InactivityFpsLimiter.LimitReason.OUT_OF_LEVEL_MENU) {
            int hz = client.getWindow().getRefreshRate();
            cir.setReturnValue(Math.max(30, Math.min(maxFps, Math.max(60, Math.min(240, hz)))));
        }
    }
}
