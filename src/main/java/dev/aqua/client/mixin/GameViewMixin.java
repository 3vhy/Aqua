package dev.aqua.client.mixin;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.aqua.client.render.surface.GuiSurface;
import dev.aqua.client.social.video.GameView;
import net.minecraft.client.gui.render.GuiRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets a call copy the game picture after the world and before any interface is drawn. */
@Mixin(value = GuiRenderer.class, priority = 1200)
public abstract class GameViewMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void aqua$callView(GpuBufferSlice fogBuffer, CallbackInfo ci) {
        if (GuiSurface.current() == null) {
            GameView.capture();
        }
    }
}
