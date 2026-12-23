package dev.aqua.client.mixin;

import dev.aqua.client.spatial.vr.VrHome;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** In the VR home the controllers take the place of the held item. */
@Mixin(value = GameRenderer.class, priority = 500)
public abstract class AirHandMixin {
    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    private void aqua$airHand(float tickProgress, boolean sleeping, Matrix4f positionMatrix, CallbackInfo ci) {
        if (VrHome.hidesHand()) {
            ci.cancel();
        }
    }
}
