package dev.aqua.client.mixin;

import dev.aqua.client.spatial.Windows;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While a text field of a window in the air is active, keys are text. Runs before Aqua's key binds. */
@Mixin(value = Keyboard.class, priority = 500)
public abstract class AirKeyboardMixin {
    @Inject(method = "onKey", at = @At("HEAD"), cancellable = true)
    private void aqua$airKey(long window, int action, KeyInput input, CallbackInfo ci) {
        if (window == MinecraftClient.getInstance().getWindow().getHandle() && Windows.onKey(input, action)) {
            ci.cancel();
        }
    }

    @Inject(method = "onChar", at = @At("HEAD"), cancellable = true)
    private void aqua$airChar(long window, CharInput input, CallbackInfo ci) {
        if (window == MinecraftClient.getInstance().getWindow().getHandle() && Windows.onChar(input)) {
            ci.cancel();
        }
    }
}
