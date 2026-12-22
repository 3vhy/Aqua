package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.gui.home.HomeGlass;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A round glass bar in place of the thin green line while a world loads. */
@Mixin(LevelLoadingScreen.class)
public abstract class LoadingBarMixin {
    @Inject(method = "drawLoadingBar", at = @At("HEAD"), cancellable = true)
    private void aqua$bar(DrawContext ctx, int x, int y, int width, int height, float progress, CallbackInfo ci) {
        if (Aqua.ui() == null || !Aqua.ui().customTitle.on()) {
            return;
        }
        float h = 6, top = y - 2, p = Math.max(0f, Math.min(1f, progress));
        R2D.round(ctx, x, top, width, h, h / 2f, 0x66101318);
        R2D.outline(ctx, x, top, width, h, h / 2f, 0.5f, 0x55FFFFFF);
        R2D.round(ctx, x + 1, top + 1, Math.max(h - 2, (width - 2) * p), h - 2, h / 2f - 1, Colors.withAlpha(HomeGlass.accent(), 1f));
        ci.cancel();
    }
}
