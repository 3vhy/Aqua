package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.character.CharacterRenderer;
import dev.aqua.client.cosmetic.character.Characters;
import dev.aqua.client.module.visual.ThreeDHand;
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

/** 3D Hand: the first-person arm is drawn as your 3D Character's arm. */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerArmMixin {
    @Inject(method = "renderArm", at = @At("HEAD"), cancellable = true)
    private void aqua$characterArm(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, Identifier skinTexture, ModelPart arm,
                                   boolean sleeveVisible, CallbackInfo ci) {
        ThreeDHand h = Aqua.module(ThreeDHand.class);
        Characters c = h != null ? h.character() : null;
        if (c == null) {
            return;
        }
        PlayerEntityModel model = (PlayerEntityModel) ((PlayerEntityRenderer) (Object) this).getModel();
        boolean right = arm == model.rightArm;
        arm.resetTransform();
        arm.visible = true;
        model.leftArm.roll = -0.1F;
        model.rightArm.roll = 0.1F;
        matrices.push();
        arm.applyTransform(matrices);
        boolean done = CharacterRenderer.arm(matrices, queue, c, right, light);
        matrices.pop();
        if (!done) {
            return; // still being built: the normal arm for that moment
        }
        ThreeDHand.noteDrawn();
        ci.cancel();
    }
}
