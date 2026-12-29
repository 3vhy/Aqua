package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.visual.Animations;
import dev.aqua.client.module.visual.ItemGlow;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Animations (hand position, swing style, equip) and Item Glow for the first-person view. */
@Mixin(HeldItemRenderer.class)
public abstract class HeldItemRendererMixin {
    @ModifyVariable(method = "renderFirstPersonItem", at = @At("HEAD"), argsOnly = true, ordinal = 2)
    private float aqua$swing(float swingProgress) {
        Animations a = Aqua.module(Animations.class);
        return a != null && a.isEnabled() ? a.swingProgress(swingProgress) : swingProgress;
    }

    @ModifyVariable(method = "renderFirstPersonItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private float aqua$equip(float equipProgress) {
        Animations a = Aqua.module(Animations.class);
        return a != null && a.isEnabled() ? a.equipProgress(equipProgress) : equipProgress;
    }

    /** Knives have their own hand and animations in first person. */
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true)
    private void aqua$knife(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand, float swingProgress, ItemStack item,
                            float equipProgress, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, CallbackInfo ci) {
        if (hand == Hand.OFF_HAND && dev.aqua.client.phone.hand.PhoneHand.shown() > 0.25f) {
            return;
        }
        boolean switching = hand == Hand.MAIN_HAND && dev.aqua.client.module.cosmetic.Knives.shownMainSlot() != player.getInventory().getSelectedSlot();
        if (dev.aqua.client.cosmetic.knife.KnifeView.render(player, tickProgress, hand, item, switching ? equipProgress : 0f, matrices, queue, light)) {
            ci.cancel();
            return;
        }
        if (item.isEmpty() || player.isUsingSpyglass()) {
            return;
        }
        boolean main = hand == Hand.MAIN_HAND, right = main == (player.getMainArm() == net.minecraft.util.Arm.RIGHT);
        ItemDisplayContext ctx = right ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
        dev.aqua.client.module.cosmetic.Knives knives = Aqua.module(dev.aqua.client.module.cosmetic.Knives.class);
        dev.aqua.client.module.cosmetic.WeaponSkins skins = Aqua.module(dev.aqua.client.module.cosmetic.WeaponSkins.class);
        var held = knives == null ? null : knives.look(item, ctx, player);
        boolean chosen = held != null && held.type() == dev.aqua.client.module.cosmetic.Knives.Type.STAR_WAND;
        var look = chosen ? dev.aqua.client.cosmetic.weapon.WeaponLook.wand(ctx) : held == null && skins != null && skins.isEnabled() ? skins.look(item, ctx, player) : null;
        if (look == null || look.kind() != dev.aqua.client.cosmetic.model.WeaponModels.Kind.STAR_WAND) {
            return;
        }
        matrices.push();
        Animations a = Aqua.module(Animations.class);
        if (a != null) {
            a.apply(matrices, main);
        }
        dev.aqua.client.module.visual.HandPose pose = Aqua.module(dev.aqua.client.module.visual.HandPose.class);
        if (pose != null) {
            pose.apply(matrices, main);
        }
        Runnable inspect = () -> {
            if (a != null) {
                a.applyInspect(matrices, main, right, tickProgress);
            }
        };
        if (dev.aqua.client.cosmetic.weapon.WeaponRenderer.wand(matrices, queue, look, swingProgress, switching ? equipProgress : 0f, item.hasGlint(), light, inspect)) {
            if (chosen) {
                dev.aqua.client.module.cosmetic.Knives.countDrawn(main);
            }
            ci.cancel();
        }
        matrices.pop();
    }

    @Inject(method = "renderFirstPersonItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;push()V",
            shift = At.Shift.AFTER, ordinal = 0))
    private void aqua$transform(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand, float swingProgress,
                                ItemStack item, float equipProgress, MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                CallbackInfo ci) {
        Animations a = Aqua.module(Animations.class);
        if (a != null) {
            // Hand position and scale (only while Animations is on).
            a.apply(matrices, hand == Hand.MAIN_HAND);
        }
        dev.aqua.client.module.visual.HandPose pose = Aqua.module(dev.aqua.client.module.visual.HandPose.class);
        if (pose != null) {
            pose.apply(matrices, hand == Hand.MAIN_HAND);
        }
        dev.aqua.client.module.visual.LowOverlays low = Aqua.module(dev.aqua.client.module.visual.LowOverlays.class);
        if (low != null && item.isOf(net.minecraft.item.Items.SHIELD)) {
            float d = low.shieldOffset();
            if (d > 0) {
                matrices.translate(0f, -d, 0f);
            }
        }
    }

    /**
     * The inspect pose, right before the held item is drawn: by then the game has moved the item into
     * the hand (equip and swing included), so the inspect turns pivot around the grip. It is inside
     * the method's own push/pop, so nothing leaks into other drawing.
     */
    @Inject(method = "renderFirstPersonItem", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/render/item/HeldItemRenderer;renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V"))
    private void aqua$inspect(AbstractClientPlayerEntity player, float tickProgress, float pitch, Hand hand, float swingProgress,
                              ItemStack item, float equipProgress, MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                              CallbackInfo ci) {
        Animations a = Aqua.module(Animations.class);
        if (a != null) {
            a.applyInspect(matrices, hand == Hand.MAIN_HAND, player.getMainArm() == net.minecraft.util.Arm.RIGHT, tickProgress);
        }
    }

    @org.spongepowered.asm.mixin.Shadow
    private ItemStack mainHand;

    /**
     * Which hotbar slot the first-person main hand is showing. While you switch slots the game still
     * shows the old item for a moment (it lowers it first), so the knife check uses this slot rather
     * than the newly selected one.
     */
    @Inject(method = "updateHeldItems", at = @At("TAIL"))
    private void aqua$shownSlot(CallbackInfo ci) {
        net.minecraft.client.network.ClientPlayerEntity p = net.minecraft.client.MinecraftClient.getInstance().player;
        if (p != null) {
            if (this.mainHand == p.getMainHandStack()) {
                dev.aqua.client.module.cosmetic.Knives.setShownMainSlot(p.getInventory().getSelectedSlot());
            }
            dev.aqua.client.cosmetic.knife.KnifeView.tick(p);
        }
    }

    /** A wrap rather than a redirect, so other mods that change this call keep working. */
    @WrapOperation(method = "renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemDisplayContext;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/item/ItemRenderState;render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;III)V"))
    private void aqua$glint(ItemRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int overlay, int seed,
                            Operation<Void> original, LivingEntity entity, ItemStack stack, ItemDisplayContext context) {
        ItemGlow glow = Aqua.module(ItemGlow.class);
        if (glow != null && glow.isEnabled() && entity == net.minecraft.client.MinecraftClient.getInstance().player
                && (context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND)) {
            boolean main = (context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND)
                    == (entity.getMainArm() == net.minecraft.util.Arm.RIGHT);
            if (glow.shimmer() && (main || glow.offhand())) {
                ((dev.aqua.client.render.GlintAccess) state).aqua$forceGlint();
            }
        }
        int aura = 0;
        dev.aqua.client.module.visual.HandAura ha = Aqua.modules() == null ? null : Aqua.modules().get(dev.aqua.client.module.visual.HandAura.class);
        if (ha != null && entity == net.minecraft.client.MinecraftClient.getInstance().player
                && (context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND || context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND)) {
            boolean main = (context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND) == (entity.getMainArm() == net.minecraft.util.Arm.RIGHT);
            aura = ha.outline(main);
        }
        dev.aqua.client.render.HandAuraRenderer.begin(aura);
        try {
            original.call(state, matrices, queue, light, overlay, seed);
        } finally {
            dev.aqua.client.render.HandAuraRenderer.end();
        }
    }
}
