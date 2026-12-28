package dev.aqua.client.mixin;

import dev.aqua.client.gui.ContainerGlass;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** "Crafting" over the inventory's grid in light letters. */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenMixin {
    @Inject(method = "drawForeground", at = @At("HEAD"), cancellable = true)
    private void aqua$title(DrawContext ctx, int mouseX, int mouseY, CallbackInfo ci) {
        HandledScreen<?> self = (HandledScreen<?>) (Object) this;
        if (ContainerGlass.on(self)) {
            ContainerGlass.title(ctx, self, self.getTitle(), 97, 8);
            ci.cancel();
        }
    }
}
