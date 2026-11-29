package dev.aqua.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.aqua.client.module.visual.PlayerNametags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Nametags: the background box of Aqua's player nametags (on, a little darker than vanilla, or off). */
@Mixin(targets = "net.minecraft.client.render.command.LabelCommandRenderer$Commands")
public abstract class LabelCommandsMixin {
    @ModifyExpressionValue(method = "add", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/option/GameOptions;getTextBackgroundOpacity(F)F"))
    private float aqua$background(float opacity) {
        float own = PlayerNametags.backgroundForLabel();
        return own >= 0 ? own : opacity;
    }
}
