package dev.aqua.client.mixin;

import dev.aqua.client.gui.home.WalkPose;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Waving, sitting and jumping of the character on the title screen; no other player carries a pose. */
@Mixin(PlayerEntityModel.class)
public abstract class WalkPoseMixin {
    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V", at = @At("TAIL"))
    private void aqua$walkPose(PlayerEntityRenderState state, CallbackInfo ci) {
        WalkPose p = ((FabricRenderState) state).getData(WalkPose.KEY);
        if (p != null) {
            p.apply((BipedEntityModel<?>) (Object) this);
        }
    }
}
