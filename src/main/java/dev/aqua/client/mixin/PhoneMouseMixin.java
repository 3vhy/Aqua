package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.qol.Zoom;
import dev.aqua.client.phone.PhoneModule;
import dev.aqua.client.phone.os.PhoneOs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While the phone's touch key is held, the mouse moves a finger on the phone instead of the view. The wheel scrolls the phone in the hand. */
@Mixin(value = Mouse.class, priority = 900)
public abstract class PhoneMouseMixin {
    @Shadow
    private double cursorDeltaX;
    @Shadow
    private double cursorDeltaY;

    private static boolean aqua$touching(long window) {
        MinecraftClient mc = MinecraftClient.getInstance();
        PhoneModule m = PhoneModule.get();
        return m != null && mc.getWindow() != null && window == mc.getWindow().getHandle() && m.touching();
    }

    @Inject(method = "updateMouse", at = @At("HEAD"))
    private void aqua$finger(double timeDelta, CallbackInfo ci) {
        if (aqua$touching(MinecraftClient.getInstance().getWindow().getHandle())) {
            PhoneOs.get().moveFinger(cursorDeltaX, cursorDeltaY);
            cursorDeltaX = 0;
            cursorDeltaY = 0;
        }
    }

    @Inject(method = "onMouseButton", at = @At("HEAD"), cancellable = true)
    private void aqua$tap(long window, MouseInput input, int action, CallbackInfo ci) {
        PhoneOs os = PhoneOs.get();
        if (aqua$touching(window)) {
            if (action == 1) {
                os.fingerDown(input.button());
                ci.cancel();
            } else if (os.isDown()) {
                os.fingerUp(input.button());
                ci.cancel();
            }
        }
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void aqua$scroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (aqua$touching(window)) {
            PhoneOs os = PhoneOs.get();
            os.scroll(os.fingerX(), os.fingerY(), (float) -horizontal * 60, (float) -vertical * 60);
            ci.cancel();
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        PhoneModule m = PhoneModule.get();
        Zoom zoom = Aqua.module(Zoom.class);
        if (m != null && window == mc.getWindow().getHandle() && m.wheelScrolls() && (zoom == null || !zoom.zooming())) {
            PhoneOs.get().scrollInHand((float) -horizontal * 60, (float) -vertical * 60);
            ci.cancel();
        }
    }
}
