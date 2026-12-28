package dev.aqua.client.mixin;

import dev.aqua.client.phone.apps.PhoneCamera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gives the phone's camera its picture. Runs after Aqua's own world effects, so photos show them too. */
@Mixin(value = GameRenderer.class, priority = 1200)
public abstract class PhoneWorldMixin {
    @Inject(method = "renderWorld", require = 0, at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/render/WorldRenderer;render(Lnet/minecraft/client/util/memory/ObjectAllocator;Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Vector4f;Z)V"))
    private void aqua$phoneCamera(RenderTickCounter tickCounter, CallbackInfo ci) {
        dev.aqua.client.design.menu.ConfigPhoto.capture();
        PhoneCamera.capture();
    }
}
