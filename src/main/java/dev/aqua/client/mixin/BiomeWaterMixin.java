package dev.aqua.client.mixin;

import dev.aqua.client.module.visual.WaterColour;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Water Colour: the biome's water colour is what both Minecraft and Sodium ask for when they draw water. */
@Mixin(Biome.class)
public abstract class BiomeWaterMixin {
    @Inject(method = "getWaterColor", at = @At("HEAD"), cancellable = true, require = 0)
    private void aqua$waterColour(CallbackInfoReturnable<Integer> cir) {
        int c = WaterColour.colour();
        if (c != 0) {
            cir.setReturnValue(c & 0xFFFFFF);
        }
    }
}
