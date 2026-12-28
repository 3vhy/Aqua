package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.AquaClient;
import dev.aqua.client.module.qol.Zoom;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aqua.client.hud.HudFallback;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    /** The world projection of this frame, for the depth-aware world effects (WorldFx). */
    @org.spongepowered.asm.mixin.injection.ModifyArg(method = "renderWorld", require = 0,
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/RawProjectionMatrix;set(Lorg/joml/Matrix4f;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"))
    private org.joml.Matrix4f aqua$projection(org.joml.Matrix4f m) {
        dev.aqua.client.render.WorldFx.captureProjection(m);
        return m;
    }

    @Inject(method = "renderWorld", require = 0, at = @At("HEAD"))
    private void aqua$worldBegins(RenderTickCounter tickCounter, CallbackInfo ci) {
        dev.aqua.client.render.world.ShaderPacks.world(true);
    }

    @Inject(method = "renderWorld", require = 0, at = @At("RETURN"))
    private void aqua$worldEnds(RenderTickCounter tickCounter, CallbackInfo ci) {
        dev.aqua.client.render.world.ShaderPacks.world(false);
    }

    /** Depth-aware world effects, after the world and before the hand (the depth is cleared for it). */
    @Inject(method = "renderWorld", require = 0, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/render/WorldRenderer;render(Lnet/minecraft/client/util/memory/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"))
    private void aqua$worldFx(RenderTickCounter tickCounter, CallbackInfo ci) {
        dev.aqua.client.render.PostFx.applyWorld();
        dev.aqua.client.Hooks.renderAfter();
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void aqua$frame(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        AquaClient.onFrame();
        dev.aqua.client.render.surface.SurfaceQueue.run();
    }

    /** Custom Fov: the base field of view instead of the options value. */
    @WrapOperation(method = "getFov", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/SimpleOption;getValue()Ljava/lang/Object;", ordinal = 0))
    private Object aqua$customFov(net.minecraft.client.option.SimpleOption<?> option, Operation<Object> original) {
        Object v = original.call(option);
        dev.aqua.client.module.visual.CustomFov cf = Aqua.module(dev.aqua.client.module.visual.CustomFov.class);
        if (cf != null && cf.isEnabled() && v instanceof Integer) {
            return cf.fov();
        }
        return v;
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void aqua$zoom(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        if (changingFov) {
            dev.aqua.client.render.world.WorldView.setFov(cir.getReturnValueF());
        }
        Zoom zoom = Aqua.module(Zoom.class);
        // The hand has its own fixed field of view: zooming that too would fill the screen with it.
        if (zoom != null && changingFov) {
            float f = zoom.fovFactor();
            if (f != 1f) {
                cir.setReturnValue(cir.getReturnValue() * f);
                dev.aqua.client.render.world.WorldView.setFov(cir.getReturnValueF());
            }
        }
    }

    /** Draws Aqua's HUD directly when another mod stops Fabric's HUD layers from running. */
    @WrapOperation(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;render(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/client/render/RenderTickCounter;)V"))
    private void aqua$hudFallback(InGameHud hud, DrawContext ctx, RenderTickCounter tickCounter, Operation<Void> original) {
        HudFallback.beforeVanillaHud();
        original.call(hud, ctx, tickCounter);
        HudFallback.afterVanillaHud(ctx);
    }

    @Inject(method = "render(Lnet/minecraft/client/render/RenderTickCounter;Z)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/hud/InGameHud;renderDeferredSubtitles()V", shift = At.Shift.AFTER))
    private void aqua$hudFallbackEnd(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        HudFallback.endOfHud();
    }
}
