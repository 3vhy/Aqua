package dev.aqua.client.mixin;

import dev.aqua.client.garage.Garage;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Garage: in first person the camera sits in the ride's seat, in third person it stands further back. */
@Mixin(Camera.class)
public abstract class RideCameraMixin {
    @Shadow
    private Vec3d pos;

    @Shadow
    protected abstract void setPos(Vec3d pos);

    @Inject(method = "update", at = @At("TAIL"))
    private void aqua$seat(World area, Entity focused, boolean thirdPerson, boolean inverse, float tickProgress, CallbackInfo ci) {
        Garage g = Garage.get();
        if (!thirdPerson && g != null && focused == MinecraftClient.getInstance().player) {
            Vec3d at = g.camera(pos, tickProgress);
            if (at != null) {
                setPos(at);
                Garage.roll((Camera) (Object) this, tickProgress);
            }
        }
    }

    @ModifyVariable(method = "clipToSpace", at = @At("HEAD"), argsOnly = true)
    private float aqua$further(float distance) {
        Garage g = Garage.get();
        return g != null ? g.thirdPerson(distance) : distance;
    }
}
