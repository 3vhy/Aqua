package dev.aqua.client.mixin;

import dev.aqua.client.spatial.AirMetrics;
import net.minecraft.client.util.Window;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Code running inside a window in the air sees that window's size and scale instead of the monitor's. */
@Mixin(Window.class)
public abstract class AirWindowSizeMixin {
    @Inject(method = "getScaledWidth", at = @At("HEAD"), cancellable = true)
    private void aqua$airWidth(CallbackInfoReturnable<Integer> cir) {
        if (AirMetrics.active()) {
            cir.setReturnValue(AirMetrics.width());
        }
    }

    @Inject(method = "getScaledHeight", at = @At("HEAD"), cancellable = true)
    private void aqua$airHeight(CallbackInfoReturnable<Integer> cir) {
        if (AirMetrics.active()) {
            cir.setReturnValue(AirMetrics.height());
        }
    }

    @Inject(method = "getScaleFactor", at = @At("HEAD"), cancellable = true)
    private void aqua$airScale(CallbackInfoReturnable<Integer> cir) {
        if (AirMetrics.active()) {
            cir.setReturnValue(AirMetrics.scale());
        }
    }

    @Inject(method = "getFramebufferWidth", at = @At("HEAD"), cancellable = true)
    private void aqua$airPixelWidth(CallbackInfoReturnable<Integer> cir) {
        if (AirMetrics.active()) {
            cir.setReturnValue(AirMetrics.width() * AirMetrics.scale());
        }
    }

    @Inject(method = "getFramebufferHeight", at = @At("HEAD"), cancellable = true)
    private void aqua$airPixelHeight(CallbackInfoReturnable<Integer> cir) {
        if (AirMetrics.active()) {
            cir.setReturnValue(AirMetrics.height() * AirMetrics.scale());
        }
    }
}
