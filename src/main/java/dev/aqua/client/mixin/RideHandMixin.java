package dev.aqua.client.mixin;

import dev.aqua.client.garage.Garage;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Garage: your hands are on the wheel, and a seat does not bob with your steps. */
@Mixin(value = GameRenderer.class, priority = 600)
public abstract class RideHandMixin {
    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void aqua$rideHand(float tickProgress, boolean sleeping, Matrix4f positionMatrix, CallbackInfo ci) {
        if (Garage.riding()) {
            ci.cancel();
        }
    }

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    private void aqua$rideBob(MatrixStack matrices, float tickProgress, CallbackInfo ci) {
        if (Garage.riding()) {
            ci.cancel();
        }
    }
}
