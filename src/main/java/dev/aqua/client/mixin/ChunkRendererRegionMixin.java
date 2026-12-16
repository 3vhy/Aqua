package dev.aqua.client.mixin;

import dev.aqua.client.module.visual.PlaceAnimation;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.render.chunk.ChunkRendererRegion;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Place Animation: while a block grows into place, the chunk mesher sees air there (so the block is
 * left out of the mesh and its neighbours keep their faces). Works with Fabric's renderer as well.
 */
@Mixin(ChunkRendererRegion.class)
public abstract class ChunkRendererRegionMixin {
    @Inject(method = "getBlockState", at = @At("HEAD"), cancellable = true, require = 0)
    private void aqua$growing(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
        if (PlaceAnimation.hidden(pos)) {
            cir.setReturnValue(Blocks.AIR.getDefaultState());
        }
    }
}
