package dev.aqua.client.mixin;

import dev.aqua.client.phone.hand.PhoneHandFeature;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Your own player model raises the arm that holds the phone. */
@Mixin(value = PlayerEntityModel.class, priority = 1100)
public abstract class PhonePlayerModelMixin {
    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V", at = @At("TAIL"))
    private void aqua$phoneArm(PlayerEntityRenderState state, CallbackInfo ci) {
        PhoneHandFeature.pose((BipedEntityModel<?>) (Object) this, state);
    }
}
