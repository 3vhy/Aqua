package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.visual.Fullbright;
import net.minecraft.client.render.LightmapTextureManager;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Fullbright: raises the light that is everywhere (first value of the light table) and makes it white. */
@Mixin(LightmapTextureManager.class)
public abstract class LightmapMixin {
    @Unique private float aqua$bright;

    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putFloat(F)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 0), require = 0)
    private float aqua$fullbright(float ambient) {
        Fullbright f = Aqua.modules() == null ? null : Aqua.modules().get(Fullbright.class);
        aqua$bright = f == null ? 0 : f.amount();
        return aqua$bright <= 0 ? ambient : Math.max(ambient, aqua$bright * 0.94f);
    }

    @ModifyArg(method = "update", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/buffers/Std140Builder;putVec3(Lorg/joml/Vector3fc;)Lcom/mojang/blaze3d/buffers/Std140Builder;", ordinal = 1), require = 0)
    private Vector3fc aqua$white(Vector3fc colour) {
        return aqua$bright <= 0 ? colour : new Vector3f(colour).lerp(new Vector3f(1, 1, 1), Math.min(1, aqua$bright * 4));
    }
}
