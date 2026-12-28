package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.cosmetic.KillEffects;
import dev.aqua.client.module.visual.ItemGlow;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Notes on a mob's picture whether Radiance outlines it and whether Afterglow is dissolving it. */
@Mixin(LivingEntityRenderer.class)
public abstract class LivingGlowMixin {
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/client/render/entity/state/LivingEntityRenderState;F)V", at = @At("TAIL"), require = 0)
    private void aqua$glow(LivingEntity entity, LivingEntityRenderState state, float tickProgress, CallbackInfo ci) {
        if (Aqua.modules() == null) {
            return;
        }
        ItemGlow r = Aqua.modules().get(ItemGlow.class);
        state.setData(ItemGlow.KEY, r != null && r.outlines(entity) ? Boolean.TRUE : null);
        KillEffects k = Aqua.modules().get(KillEffects.class);
        state.setData(KillEffects.KEY, k != null && k.dissolves(entity.getId()) ? (Integer) entity.getId() : null);
    }
}
