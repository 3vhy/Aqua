package dev.aqua.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.aqua.client.phone.apps.PhoneCamera;
import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Selfies are taken at arm's length. */
@Mixin(Camera.class)
public abstract class PhoneCameraMixin {
    @ModifyReturnValue(method = "clipToSpace", at = @At("RETURN"), require = 0)
    private float aqua$selfie(float distance) {
        return PhoneCamera.selfie() ? Math.min(distance, 1.7f) : distance;
    }
}
