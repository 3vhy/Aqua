package dev.aqua.client.mixin;

import dev.aqua.client.stream.show.Synth;
import net.minecraft.client.sound.SoundLoader;
import net.minecraft.client.sound.StaticSound;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** Aqua's synthesised sounds (giveaway show): made in memory instead of read from an .ogg file. */
@Mixin(SoundLoader.class)
public abstract class SynthSoundMixin {
    @Shadow
    @Final
    private Map<Identifier, CompletableFuture<StaticSound>> loadedSounds;

    @Inject(method = "loadStatic(Lnet/minecraft/util/Identifier;)Ljava/util/concurrent/CompletableFuture;", at = @At("HEAD"), cancellable = true)
    private void aqua$synth(Identifier id, CallbackInfoReturnable<CompletableFuture<StaticSound>> cir) {
        if (Synth.NAMESPACE.equals(id.getNamespace())) {
            cir.setReturnValue(loadedSounds.computeIfAbsent(id, i -> CompletableFuture.supplyAsync(() -> Synth.load(i.getPath()), Util.getDownloadWorkerExecutor())));
        }
    }
}
