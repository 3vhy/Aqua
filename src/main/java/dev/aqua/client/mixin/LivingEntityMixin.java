package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.visual.Animations;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Visual swing length for your own client-side player (attack cooldown is unaffected). */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
    /** Afterglow: a body that turns into light leaves no puff of smoke. */
    @Inject(method = "addDeathParticles", at = @At("HEAD"), cancellable = true, require = 0)
    private void aqua$noSmoke(org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        dev.aqua.client.module.cosmetic.KillEffects k = Aqua.modules() == null ? null : Aqua.modules().get(dev.aqua.client.module.cosmetic.KillEffects.class);
        if (k != null && k.isEnabled() && k.dissolves(((LivingEntity) (Object) this).getId())) {
            ci.cancel();
        }
    }

    @Inject(method = "getHandSwingDuration", at = @At("RETURN"), cancellable = true)
    private void aqua$swingDuration(CallbackInfoReturnable<Integer> cir) {
        if (Aqua.modules() == null || (Object) this != MinecraftClient.getInstance().player) {
            return;
        }
        Animations a = Aqua.module(Animations.class);
        if (a != null && a.isEnabled()) {
            cir.setReturnValue(a.swingDuration(cir.getReturnValueI()));
        }
        dev.aqua.client.module.qol.SlowSwing ss = Aqua.module(dev.aqua.client.module.qol.SlowSwing.class);
        if (ss != null && ss.isEnabled()) {
            cir.setReturnValue(ss.swingDuration(cir.getReturnValueI()));
        }
    }
}
