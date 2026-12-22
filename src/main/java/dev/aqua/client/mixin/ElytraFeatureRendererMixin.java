package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Look;
import dev.aqua.client.module.cosmetic.Wings;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.ElytraFeatureRenderer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Wings: your own elytra is not drawn while a pair of Aqua's wings takes its place. */
@Mixin(ElytraFeatureRenderer.class)
public abstract class ElytraFeatureRendererMixin {
    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/BipedEntityRenderState;FF)V",
            at = @At("HEAD"), cancellable = true)
    private void aqua$wings(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, BipedEntityRenderState state, float a, float b, CallbackInfo ci) {
        if (state instanceof PlayerEntityRenderState ps && Aqua.modules() != null) {
            Look look = Look.of(ps);
            Wings w = Aqua.modules().get(Wings.class);
            if (look != null && look.wings() != null && w != null && w.replacesElytra()) {
                ci.cancel();
            }
        }
    }
}
