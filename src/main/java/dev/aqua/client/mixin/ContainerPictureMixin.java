package dev.aqua.client.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.aqua.client.gui.ContainerGlass;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Leaves out the grey pictures behind containers that are drawn as glass. */
@Mixin(DrawContext.class)
public abstract class ContainerPictureMixin {
    @Inject(method = "drawTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIFFIIII)V", at = @At("HEAD"), cancellable = true)
    private void aqua$picture(RenderPipeline pipeline, Identifier texture, int x, int y, float u, float v, int w, int h, int tw, int th, CallbackInfo ci) {
        if (ContainerGlass.replaces((DrawContext) (Object) this, texture, x, y, w, h)) {
            ci.cancel();
        }
    }
}
