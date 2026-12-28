package dev.aqua.client.mixin;

import dev.aqua.client.module.visual.PlaceAnimation;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Place Animation next to Sodium, which reads the blocks of a chunk from a class of its own (see {@link ChunkRendererRegionMixin}). */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice", remap = false)
public abstract class SodiumLevelSliceMixin {
    @Inject(method = "getBlockState", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void aqua$growing(int x, int y, int z, CallbackInfoReturnable<BlockState> cir) {
        if (PlaceAnimation.hidden(BlockPos.asLong(x, y, z))) {
            cir.setReturnValue(Blocks.AIR.getDefaultState());
        }
    }
}
