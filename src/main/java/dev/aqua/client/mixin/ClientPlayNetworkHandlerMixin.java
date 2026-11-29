package dev.aqua.client.mixin;

import dev.aqua.client.Hooks;
import dev.aqua.client.util.TpsTracker;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
public abstract class ClientPlayNetworkHandlerMixin {
    @Inject(method = "onWorldTimeUpdate", at = @At("TAIL"))
    private void aqua$tps(WorldTimeUpdateS2CPacket packet, CallbackInfo ci) {
        TpsTracker.onWorldTimePacket();
    }

    /** Nametags: remember which players' health the server really sends. */
    @Inject(method = "onEntityTrackerUpdate", at = @At("HEAD"))
    private void aqua$healthSent(net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket packet, CallbackInfo ci) {
        int health = LivingEntityAccessor.aqua$healthKey().id();
        for (var entry : packet.trackedValues()) {
            if (entry.id() == health) {
                dev.aqua.client.module.visual.PlayerNametags.healthReceived(packet.id());
                return;
            }
        }
    }

    @Inject(method = "onEntityStatus", at = @At("TAIL"))
    private void aqua$entityStatus(EntityStatusS2CPacket packet, CallbackInfo ci) {
        Hooks.onEntityStatus(packet);
    }
}
