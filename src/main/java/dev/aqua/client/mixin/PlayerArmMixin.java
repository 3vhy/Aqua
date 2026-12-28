package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.visual.HandAura;
import dev.aqua.client.render.RadianceShell;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Radiance: the line of light around your bare arm in first person. */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerArmMixin {
    @Inject(method = "renderArm", at = @At("TAIL"), require = 0)
    private void aqua$radiance(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, Identifier skin, ModelPart arm, boolean sleeve, CallbackInfo ci) {
        HandAura aura = Aqua.modules() == null ? null : Aqua.modules().get(HandAura.class);
        int c = aura == null ? 0 : aura.outline(true);
        if (c != 0) {
            RadianceShell.submit(queue, matrices, arm, c, 0.012f);
        }
    }
}
