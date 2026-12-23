package dev.aqua.gametest.mixin;

import net.fabricmc.fabric.impl.client.gametest.context.ClientGameTestContextImpl;
import net.minecraft.client.texture.NativeImage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/** The test tool never frees the pictures it takes (4 to 6 MB each); hundreds of them filled the computer's memory. */
@Mixin(ClientGameTestContextImpl.class)
public abstract class ScreenshotLeakMixin {
    @Inject(method = "lambda$doTakeScreenshot$13", at = @At("RETURN"), remap = false, require = 0)
    private static void aqua$free(CompletableFuture<?> done, Function<?, ?> use, NativeImage image, CallbackInfo ci) {
        image.close();
    }
}
