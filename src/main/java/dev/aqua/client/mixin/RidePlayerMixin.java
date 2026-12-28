package dev.aqua.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.aqua.client.garage.RidePose;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Garage: your own model sits in the seat, seen from outside. */
@Mixin(PlayerEntityRenderer.class)
public abstract class RidePlayerMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V",
            at = @At("TAIL"), require = 0)
    private void aqua$rideState(PlayerLikeEntity player, PlayerEntityRenderState state, float tickProgress, CallbackInfo ci) {
        RidePose.state(state);
    }

    @ModifyReturnValue(method = "getPositionOffset(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)Lnet/minecraft/util/math/Vec3d;", at = @At("RETURN"), require = 0)
    private Vec3d aqua$rideSeat(Vec3d offset, PlayerEntityRenderState state) {
        Vec3d s = RidePose.shift(state);
        return s == null ? offset : s;
    }

    @Inject(method = "setupTransforms(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;FF)V",
            at = @At("TAIL"), require = 0)
    private void aqua$rideLean(PlayerEntityRenderState state, MatrixStack matrices, float bodyYaw, float baseHeight, CallbackInfo ci) {
        RidePose.lean(state, matrices);
    }
}
