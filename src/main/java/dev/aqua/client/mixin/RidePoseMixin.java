package dev.aqua.client.mixin;

import dev.aqua.client.garage.RidePose;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Garage: legs forward and hands on the wheel. */
@Mixin(value = PlayerEntityModel.class, priority = 1200)
public abstract class RidePoseMixin {
    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V", at = @At("TAIL"))
    private void aqua$ridePose(PlayerEntityRenderState state, CallbackInfo ci) {
        RidePose.pose((BipedEntityModel<?>) (Object) this, state);
    }
}
