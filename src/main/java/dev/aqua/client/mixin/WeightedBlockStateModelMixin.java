package dev.aqua.client.mixin;

import dev.aqua.client.module.visual.NoBlockRotation;
import net.minecraft.client.render.model.WeightedBlockStateModel;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * No Block Rotation: always pick the same model variant. Fabric's renderer and Sodium do not use addParts but the two
 * methods Fabric adds to this class; applied after Fabric's own mixin (priority), or they would not be there yet.
 */
@Mixin(value = WeightedBlockStateModel.class, priority = 1500)
public abstract class WeightedBlockStateModelMixin {
    @ModifyVariable(method = "addParts", at = @At("HEAD"), argsOnly = true)
    private Random aqua$fixedVariant(Random random) {
        return NoBlockRotation.pick(random);
    }

    @ModifyVariable(method = "emitQuads", at = @At("HEAD"), argsOnly = true, require = 0, remap = false)
    private Random aqua$fixedQuads(Random random) {
        return NoBlockRotation.pick(random);
    }

    @ModifyVariable(method = "createGeometryKey", at = @At("HEAD"), argsOnly = true, require = 0, remap = false)
    private Random aqua$fixedKey(Random random) {
        return NoBlockRotation.pick(random);
    }
}
