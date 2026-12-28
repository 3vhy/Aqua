package dev.aqua.client.mixin;

import dev.aqua.client.garage.Garage;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Garage: a click on a parked ride gets you in, and clicks in its seat belong to its screen. */
@Mixin(value = MinecraftClient.class, priority = 600)
public abstract class RideClientMixin {
    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void aqua$rideUse(CallbackInfo ci) {
        if (Garage.onUse()) {
            ci.cancel();
        }
    }

    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void aqua$rideAttack(CallbackInfoReturnable<Boolean> cir) {
        if (Garage.onAttack()) {
            cir.setReturnValue(false);
        }
    }

    @ModifyVariable(method = "handleBlockBreaking", at = @At("HEAD"), argsOnly = true)
    private boolean aqua$rideBreaking(boolean breaking) {
        return breaking && !(Garage.riding() && MinecraftClient.getInstance().options.getPerspective().isFirstPerson());
    }
}
