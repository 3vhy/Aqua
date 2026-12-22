package dev.aqua.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import dev.aqua.client.render.GlassBlur;
import dev.aqua.client.render.surface.GuiSurface;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.util.Window;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Makes the blurred frame behind Aqua's glass surfaces at the right moments of the GUI draw. */
@Mixin(GuiRenderer.class)
public abstract class GuiRendererMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void aqua$glassStart(GpuBufferSlice fogBuffer, CallbackInfo ci) {
        if (GuiSurface.current() != null) {
            return;
        }
        dev.aqua.client.render.PostFx.apply();
        GlassBlur.onGuiRenderStart();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void aqua$glassEnd(GpuBufferSlice fogBuffer, CallbackInfo ci) {
        if (GuiSurface.current() == null) {
            GlassBlur.onGuiRenderEnd();
        }
    }

    @WrapOperation(method = "renderPreparedDraws", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/GameRenderer;renderBlur()V"))
    private void aqua$glassBackdrop(GameRenderer renderer, Operation<Void> original) {
        if (GuiSurface.current() == null && !GlassBlur.onBlurLayer()) {
            original.call(renderer);
        }
    }

    // While a GuiSurface is drawn, the GUI goes to that surface's framebuffer at that surface's size.

    @WrapOperation(method = "renderPreparedDraws", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;getFramebuffer()Lnet/minecraft/client/gl/Framebuffer;"))
    private Framebuffer aqua$surfaceTarget(MinecraftClient mc, Operation<Framebuffer> original) {
        GuiSurface s = GuiSurface.current();
        return s != null && s.framebuffer() != null ? s.framebuffer() : original.call(mc);
    }

    @WrapOperation(method = "renderPreparedDraws", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/Window;getFramebufferWidth()I"))
    private int aqua$surfaceWidth(Window w, Operation<Integer> original) {
        GuiSurface s = GuiSurface.current();
        return s != null ? s.pixelWidth() : original.call(w);
    }

    @WrapOperation(method = {"renderPreparedDraws", "enableScissor"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/Window;getFramebufferHeight()I"))
    private int aqua$surfaceHeight(Window w, Operation<Integer> original) {
        GuiSurface s = GuiSurface.current();
        return s != null ? s.pixelHeight() : original.call(w);
    }

    @WrapOperation(method = {"renderPreparedDraws", "enableScissor", "getWindowScaleFactor", "prepareSpecialElements"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/Window;getScaleFactor()I"))
    private int aqua$surfaceScale(Window w, Operation<Integer> original) {
        GuiSurface s = GuiSurface.current();
        return s != null ? s.scale() : original.call(w);
    }
}
