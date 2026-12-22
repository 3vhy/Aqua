package dev.aqua.client.mixin;

import dev.aqua.client.phone.hand.PhoneHand;
import dev.aqua.client.phone.hand.PhoneHandFeature;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.util.Arm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** On your own player model the phone takes the place of the off-hand item's picture. */
@Mixin(PlayerEntityRenderer.class)
public abstract class PhonePlayerStateMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V",
            at = @At("TAIL"), require = 0)
    private void aqua$phoneInstead(net.minecraft.entity.PlayerLikeEntity player, PlayerEntityRenderState state, float tickProgress, CallbackInfo ci) {
        if (PhoneHandFeature.amount(state) > 0.25f && !PhoneHandFeature.hide) {
            if (PhoneHand.arm(MinecraftClient.getInstance().player) == Arm.LEFT) {
                state.leftHandItemState.clear();
            } else {
                state.rightHandItemState.clear();
            }
        }
    }
}
