package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.weapon.WeaponLook;
import dev.aqua.client.module.cosmetic.WeaponSkins;
import dev.aqua.client.render.WeaponMark;
import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import net.minecraft.util.HeldItemContext;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 3D Weapons: decides, with the item model, whether an item is drawn as a 3D weapon. */
@Mixin(ItemModelManager.class)
public abstract class WeaponItemMixin {
    @Inject(method = "clearAndUpdate", at = @At("TAIL"))
    private void aqua$weapon(ItemRenderState state, ItemStack stack, ItemDisplayContext context, World world, HeldItemContext holder, int seed,
                             CallbackInfo ci) {
        if (Aqua.modules() == null || stack.isEmpty()) {
            return;
        }
        WeaponSkins w = Aqua.module(WeaponSkins.class);
        if (w == null || !w.isEnabled()) {
            return;
        }
        WeaponLook look = w.look(stack, context, holder);
        if (look != null) {
            ((WeaponMark) state).aqua$setWeapon(look);
            // Inventory pictures are cached by what they show.
            state.addModelKey(look);
        }
    }
}
