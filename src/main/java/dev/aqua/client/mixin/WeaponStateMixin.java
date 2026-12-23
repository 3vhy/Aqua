package dev.aqua.client.mixin;

import dev.aqua.client.cosmetic.weapon.WeaponLook;
import dev.aqua.client.cosmetic.weapon.WeaponRenderer;
import dev.aqua.client.render.GlintAccess;
import dev.aqua.client.render.WeaponMark;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 3D Weapons: draws a model in the exact place of the marked item. Knives win over weapons. */
@Mixin(ItemRenderState.class)
public abstract class WeaponStateMixin implements WeaponMark {
    @Shadow
    private int layerCount;
    @Shadow
    private ItemRenderState.LayerRenderState[] layers;
    @Unique
    @Nullable
    private WeaponLook aqua$weapon;

    @Override
    public void aqua$setWeapon(@Nullable WeaponLook look) {
        aqua$weapon = look;
    }

    @Override
    @Nullable
    public WeaponLook aqua$weapon() {
        return aqua$weapon;
    }

    @Inject(method = "clear", at = @At("HEAD"))
    private void aqua$clearWeapon(CallbackInfo ci) {
        aqua$weapon = null;
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void aqua$drawWeapon(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, int overlay, int outline, CallbackInfo ci) {
        if (aqua$weapon == null || layerCount == 0 || ((GlintAccess) this).aqua$knife() != null) {
            return;
        }
        ItemLayerAccessor layer = (ItemLayerAccessor) layers[0];
        if (WeaponRenderer.render(matrices, queue, aqua$weapon, layer.aqua$transform(), layer.aqua$glint() != ItemRenderState.Glint.NONE, light)) {
            ci.cancel();
        }
    }
}
