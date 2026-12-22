package dev.aqua.client.mixin;

import dev.aqua.client.stream.hud.TopSpace;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.BossBarHud;
import net.minecraft.client.gui.hud.ClientBossBar;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.UUID;

/** Tells Aqua's giveaway countdown how far down the boss bars reach, so it sits below them. */
@Mixin(BossBarHud.class)
public abstract class BossBarSpaceMixin {
    @Shadow
    @Final
    Map<UUID, ClientBossBar> bossBars;

    @Inject(method = "render", at = @At("HEAD"))
    private void aqua$space(DrawContext context, CallbackInfo ci) {
        TopSpace.bossBars(bossBars.size(), context.getScaledWindowHeight());
    }
}
