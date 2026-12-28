package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.character.CharacterRenderer;
import dev.aqua.client.cosmetic.character.Characters;
import dev.aqua.client.module.visual.ThreeDHand;
import dev.aqua.client.module.visual.HandAura;
import dev.aqua.client.render.RadianceShell;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Your arm in first person: the 3D character's arm, and Radiance's line of light around a bare one. */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerArmMixin {
    /** 3D Hand: the first-person arm is drawn as your 3D character's arm. */
    @Inject(method = "renderArm", at = @At("HEAD"), cancellable = true)
    private void aqua$characterArm(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, Identifier skin, ModelPart arm, boolean sleeve, CallbackInfo ci) {
        ThreeDHand hand = Aqua.module(ThreeDHand.class);
        Characters c = hand != null ? hand.character() : null;
        if (c == null) {
            return;
        }
        PlayerEntityModel model = (PlayerEntityModel) ((PlayerEntityRenderer) (Object) this).getModel();
        arm.resetTransform();
        arm.visible = true;
        model.leftArm.roll = -0.1F;
        model.rightArm.roll = 0.1F;
        matrices.push();
        arm.applyTransform(matrices);
        boolean done = CharacterRenderer.arm(matrices, queue, c, arm == model.rightArm, light);
        matrices.pop();
        // While it is still being built, the normal arm shows for that moment.
        if (done) {
            ThreeDHand.noteDrawn();
            ci.cancel();
        }
    }

    @Inject(method = "renderArm", at = @At("TAIL"), require = 0)
    private void aqua$radiance(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, Identifier skin, ModelPart arm, boolean sleeve, CallbackInfo ci) {
        HandAura aura = Aqua.modules() == null ? null : Aqua.modules().get(HandAura.class);
        int c = aura == null ? 0 : aura.outline(true);
        if (c != 0) {
            RadianceShell.submit(queue, matrices, arm, c, 0.012f);
        }
    }
}
