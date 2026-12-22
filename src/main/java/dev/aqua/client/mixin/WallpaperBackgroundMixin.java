package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.gui.home.Wallpaper;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Options, world and server lists, connecting and loading screens keep the title screen's wallpaper behind them. */
@Mixin(Screen.class)
public abstract class WallpaperBackgroundMixin {
    @Inject(method = "renderPanoramaBackground", at = @At("HEAD"), cancellable = true)
    private void aqua$wallpaper(DrawContext ctx, float delta, CallbackInfo ci) {
        Screen self = (Screen) (Object) this;
        if (Aqua.ui() != null && Aqua.ui().customTitle.on() && Wallpaper.draw(ctx, self.width, self.height, 0f, 0f)) {
            ci.cancel();
        }
    }
}
