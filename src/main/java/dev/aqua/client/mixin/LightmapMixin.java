package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.visual.Fullbright;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Fullbright: the fourth value of the light table is the strength of Night Vision. */
@Mixin(LightmapTextureManager.class)
public abstract class LightmapMixin {
    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 3), require = 0)
    private float aqua$fullbright(float nightVision) {
        Fullbright f = Aqua.modules() == null ? null : Aqua.modules().get(Fullbright.class);
        return f == null ? nightVision : Math.max(nightVision, f.amount());
    }
}
