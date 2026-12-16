package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Quaternionf;

public final class HandPose extends Module {
    private final NumberSetting x = this.add(new NumberSetting("x", "Left / right", 0.0, -0.6, 0.6, 0.01));
    private final NumberSetting y = this.add(new NumberSetting("y", "Down / up", 0.0, -0.6, 0.6, 0.01));
    private final NumberSetting z = this.add(new NumberSetting("z", "Back / forward", 0.0, -0.6, 0.6, 0.01));
    private final NumberSetting pitch = this.add(new NumberSetting("pitch", "Tilt", 0.0, -90.0, 90.0, 1.0).unit("°"));
    private final NumberSetting yaw = this.add(new NumberSetting("yaw", "Turn", 0.0, -90.0, 90.0, 1.0).unit("°"));
    private final NumberSetting roll = this.add(new NumberSetting("roll", "Roll", 0.0, -90.0, 90.0, 1.0).unit("°"));
    private final NumberSetting scale = this.add(new NumberSetting("scale", "Size", 1.0, 0.4, 1.6, 0.05).unit("x"));
    private final BoolSetting offhand = this.add(new BoolSetting("offhand", "Mirror for off-hand", true));
    private final NumberSetting sway = this.add(new NumberSetting("sway", "Camera sway", 0.65, 0.0, 2.0, 0.05));
    private final NumberSetting bounce = this.add(new NumberSetting("bounce", "Step motion", 0.7, 0.0, 2.0, 0.05));
    private final NumberSetting idle = this.add(new NumberSetting("idle", "Breathing", 0.45, 0.0, 2.0, 0.05));
    private float lastYaw;
    private float lastPitch;
    private float lagY;
    private float lagP;
    private float stride;
    private float walk;
    private float clock;
    private long previous;

    private void motion(MatrixStack var1, float var2) {
        ClientPlayerEntity var3 = mc.player;
        if (var3 != null) {
            long var4 = System.nanoTime();
            float var6 = (float)(var4 - this.previous) / 1.0E9F;
            float var7 = var3.getYaw();
            float var8 = var3.getPitch();
            if (this.previous == 0L || var6 > 0.4) {
                var6 = 0.0F;
                this.lastYaw = var7;
                this.lastPitch = var8;
                this.lagY = this.lagP = this.walk = 0.0F;
            }

            float var9 = (float)Math.exp(-var6 * 10.0F);
            this.lagY = Math.clamp((this.lagY + (float)Math.IEEEremainder(var7 - this.lastYaw, 360.0)) * var9, -12.0F, 12.0F);
            this.lagP = Math.clamp((this.lagP + var8 - this.lastPitch) * var9, -10.0F, 10.0F);
            this.lastYaw = var7;
            this.lastPitch = var8;
            this.previous = var4;
            this.clock = (this.clock + var6) % 628.32F;
            Vec3d var10 = var3.getVelocity();
            float var11 = Math.min(1.0F, (float)Math.hypot(var10.x, var10.z) * 5.0F);
            this.walk = this.walk + (var11 - this.walk) * (1.0F - var9);
            this.stride = (this.stride + var6 * (7.0F + this.walk * 4.0F)) % (float) (Math.PI * 2);
            float var12 = this.lagY * this.sway.f();
            float var13 = this.lagP * this.sway.f();
            float var14 = this.bounce.f() * this.walk;
            float var15 = (float)Math.sin(this.stride) * var14;
            float var16 = (float)Math.cos(2.0F * this.stride) * var14;
            float var17 = (float)Math.sin(this.clock * 2.0F) * this.idle.f();
            var1.translate(-var12 * 0.003F + var15 * 0.028F, var13 * 0.0028F + var16 * 0.018F + var17 * 0.009F, var14 * 0.014F);
            var1.multiply(
                new Quaternionf().rotationXYZ(var13 * 0.006F + var16 * 0.027F, var12 * 0.006F, -var12 * 0.005F + var2 * (var15 * 0.044F + var17 * 0.015F))
            );
        }
    }

    public HandPose() {
        super(
            "hand_pose",
            "Hand Movement",
            "Smooth first-person movement, sway and hand position.",
            Category.PLAYER,
            false,
            "hand",
            "viewmodel",
            "item position",
            "pose",
            "hand position"
        );
    }

    public void apply(MatrixStack var1, boolean var2) {
        if (this.isEnabled() && (var2 || this.offhand.on())) {
            float var3 = var2 ? 1.0F : -1.0F;
            this.motion(var1, var3);
            var1.translate(this.x.f() * var3, this.y.f(), -this.z.f());
            var1.multiply(RotationAxis.POSITIVE_X.rotationDegrees(this.pitch.f()));
            var1.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(this.yaw.f() * var3));
            var1.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(this.roll.f() * var3));
            float var4 = this.scale.f();
            if (var4 != 1.0F) {
                var1.scale(var4, var4, var4);
            }
        }
    }
}
