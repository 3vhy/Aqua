package dev.aqua.client.mixin;

import dev.aqua.client.spatial.Windows;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Clicks and the wheel go to the window in the air the player looks at. Runs before Aqua's other mouse hooks. */
@Mixin(value = Mouse.class, priority = 500)
public abstract class AirMouseMixin {
    @Inject(method = "onMouseButton", at = @At("HEAD"), cancellable = true)
    private void aqua$airClick(long window, MouseInput input, int action, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (window == mc.getWindow().getHandle() && mc.mouse.isCursorLocked() && Windows.onMouse(input.button(), input.modifiers(), action == 1)) {
            ci.cancel();
        }
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    private void aqua$airScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (window == MinecraftClient.getInstance().getWindow().getHandle() && Windows.onScroll(horizontal, vertical)) {
            ci.cancel();
        }
    }
}
