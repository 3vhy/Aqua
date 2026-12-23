package dev.aqua.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.aqua.client.Aqua;
import dev.aqua.client.module.visual.AttackIndicator;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.option.SimpleOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** With Aqua's Attack Indicator on, Minecraft does not draw its own bar under the crosshair as well. */
@Mixin(InGameHud.class)
public abstract class CrosshairCooldownMixin {
    @WrapOperation(method = "renderCrosshair", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/SimpleOption;getValue()Ljava/lang/Object;"))
    private Object aqua$crosshairCooldown(SimpleOption<?> option, Operation<Object> original) {
        Object v = original.call(option);
        AttackIndicator ai = Aqua.module(AttackIndicator.class);
        return ai != null && ai.replacesCrosshairBar() && v == net.minecraft.client.option.AttackIndicator.CROSSHAIR
                ? net.minecraft.client.option.AttackIndicator.OFF : v;
    }
}
