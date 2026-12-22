package dev.aqua.client.mixin;

import dev.aqua.client.spatial.ScreenContent;
import dev.aqua.client.spatial.Windows;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Screens in the air change their own window, and nothing in the world is hit or used through a window. */
@Mixin(value = MinecraftClient.class, priority = 500)
public abstract class AirClientMixin {
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void aqua$airScreen(Screen screen, CallbackInfo ci) {
        if (ScreenContent.redirect(screen)) {
            ci.cancel();
        }
    }

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screen/Screen;ZZ)V", at = @At("HEAD"))
    private void aqua$airLeave(Screen screen, boolean transferring, boolean stopSound, CallbackInfo ci) {
        ScreenContent.leave();
    }

    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void aqua$airAttack(CallbackInfoReturnable<Boolean> cir) {
        if (Windows.onWorldAction(0)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void aqua$airUse(CallbackInfo ci) {
        if (Windows.onWorldAction(1)) {
            ci.cancel();
        }
    }

    @Inject(method = "doItemPick", at = @At("HEAD"), cancellable = true)
    private void aqua$airPick(CallbackInfo ci) {
        if (Windows.onWorldAction(2)) {
            ci.cancel();
        }
    }

    @ModifyVariable(method = "handleBlockBreaking", at = @At("HEAD"), argsOnly = true)
    private boolean aqua$airBreaking(boolean breaking) {
        return breaking && !Windows.pointing();
    }
}
