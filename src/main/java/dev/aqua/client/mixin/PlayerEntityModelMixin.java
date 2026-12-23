package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.EmotePose;
import dev.aqua.client.cosmetic.Emotes;
import dev.aqua.client.module.cosmetic.EmotesModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Emotes: poses your own player model (local rendering only). */
@Mixin(PlayerEntityModel.class)
public abstract class PlayerEntityModelMixin {
    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V", at = @At("TAIL"))
    private void aqua$emote(PlayerEntityRenderState state, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        EmotesModule mod = Aqua.module(EmotesModule.class);
        if (mod == null || !mod.isEnabled() || mc.player == null || state.id != mc.player.getId()) {
            return;
        }
        BipedEntityModel<?> m = (BipedEntityModel<?>) (Object) this;
        Emotes.Emote leaving = Emotes.leaving();
        if (leaving != null) {
            EmotePose.apply(m, leaving, Emotes.leavingTime(), Emotes.leavingWeight());
        }
        Emotes.Emote e = Emotes.current();
        if (e != null) {
            EmotePose.apply(m, e, Emotes.time(), Emotes.weight());
        }
    }
}
