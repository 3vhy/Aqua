package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.visual.HandShader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.PlayerLikeEntity;
import net.minecraft.util.Identifier;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {
    /**
     * Hand Shader: restyle the first-person arm (this method is only used for first-person arms).
     * A wrap rather than a redirect, so other mods that change this same call (CookeyMod's
     * transparent hand, for example) keep working: while Hand Shader is off the call goes through
     * untouched, and the other mods' changes run as usual.
     */
    @WrapOperation(method = "renderArm", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitModelPart(Lnet/minecraft/client/model/ModelPart;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/RenderLayer;IILnet/minecraft/client/texture/Sprite;)V"))
    private void aqua$handShader(OrderedRenderCommandQueue queue, ModelPart part, MatrixStack matrices, RenderLayer layer, int light,
                                 int overlay, Sprite sprite, Operation<Void> original) {
        HandShader hs = Aqua.module(HandShader.class);
        if (hs == null || !hs.isEnabled()) {
            original.call(queue, part, matrices, layer, light, overlay, sprite);
            return;
        }
        RenderLayer l = layer;
        if (hs.style() != HandShader.Style.TINT) {
            Identifier tex = hs.texture();
            l = RenderLayers.entityTranslucent(tex);
        }
        queue.submitModelPart(part, matrices, l, light, OverlayTexture.DEFAULT_UV, null, hs.tint(), null);
    }

    /**
     * Player nametags. Players have their own nametag method (it does not go through the generic entity
     * one), so Nametags and Nametag Style hook it here. Nametags draws Aqua's tag instead of the name
     * line; the line under the name (a server score), if any, stays the game's.
     */
    @WrapOperation(method = "renderLabelIfPresent(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;submitLabel(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/util/math/Vec3d;ILnet/minecraft/text/Text;ZIDLnet/minecraft/client/render/state/CameraRenderState;)V"))
    private void aqua$playerLabel(OrderedRenderCommandQueue queue, MatrixStack matrices, net.minecraft.util.math.Vec3d pos, int y,
                                  net.minecraft.text.Text text, boolean notSneaking, int light, double distance,
                                  net.minecraft.client.render.state.CameraRenderState camera, Operation<Void> original,
                                  @com.llamalad7.mixinextras.sugar.Local(argsOnly = true) PlayerEntityRenderState state) {
        dev.aqua.client.module.visual.PlayerNametags tags = Aqua.module(dev.aqua.client.module.visual.PlayerNametags.class);
        if (pos != null && tags != null && tags.isEnabled() && text == state.displayName) {
            dev.aqua.client.module.visual.PlayerNametags.Tag tag = dev.aqua.client.render.world.NametagRenderer.tagOf(state);
            if (tag != null) {
                dev.aqua.client.render.world.NametagRenderer.submit(queue, matrices, pos, y, tag, notSneaking, camera, tags.scale(),
                        tags.background());
                return;
            }
        }
        dev.aqua.client.module.qol.Nametags style = Aqua.module(dev.aqua.client.module.qol.Nametags.class);
        if (pos != null && style != null && style.isEnabled() && text == state.displayName) {
            // Nametag Style: a bigger tag, scaled around its own position.
            float s = style.scale();
            matrices.push();
            matrices.translate(pos.x, pos.y, pos.z);
            matrices.scale(s, s, s);
            matrices.translate(-pos.x, -pos.y, -pos.z);
            original.call(queue, matrices, pos, y, text, notSneaking, light, distance, camera);
            matrices.pop();
            return;
        }
        original.call(queue, matrices, pos, y, text, notSneaking, light, distance, camera);
    }

    /** Streamer Mode: hide your own name above your head and optionally your skin (your screen only). */
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V",
            at = @At("TAIL"))
    private void aqua$streamer(PlayerLikeEntity entity, PlayerEntityRenderState state, float tickDelta, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && entity == mc.player && Aqua.modules() != null) {
            dev.aqua.client.cosmetic.Look look = dev.aqua.client.cosmetic.Look.effective();
            dev.aqua.client.cosmetic.Look.attach(state, look);
            if (look.cape() != null) {
                state.capeVisible = false;
            }
        }
        dev.aqua.client.Hooks.decoratePlayerState(entity, state);
    }

    /** Aqua Badge: optionally show your own nametag (with badge) in third person. */
    @Inject(method = "hasLabel(Lnet/minecraft/entity/PlayerLikeEntity;D)Z", at = @At("HEAD"), cancellable = true)
    private void aqua$ownLabel(PlayerLikeEntity entity, double distance, org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Boolean> cir) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && entity == mc.player && !mc.options.getPerspective().isFirstPerson() && MinecraftClient.isHudEnabled()
                && Aqua.modules() != null) {
            dev.aqua.client.module.qol.AquaBadge b = Aqua.module(dev.aqua.client.module.qol.AquaBadge.class);
            dev.aqua.client.module.visual.PlayerNametags tags = Aqua.module(dev.aqua.client.module.visual.PlayerNametags.class);
            boolean own = (b != null && b.ownNametag()) || (tags != null && tags.isEnabled() && tags.showSelf());
            if (own && !mc.player.isInvisible()) {
                cir.setReturnValue(true);
            }
        }
    }
}
