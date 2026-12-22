package dev.aqua.client.mixin;

import dev.aqua.client.donut.market.ServerMenus;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Shows Donut SMP's own auction, order and shop menus as a larger glass window (Glass Menus). */
@Mixin(MinecraftClient.class)
public abstract class ServerMenuScreenMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen aqua$glassMenu(Screen screen) {
        return ServerMenus.swap(screen);
    }
}
