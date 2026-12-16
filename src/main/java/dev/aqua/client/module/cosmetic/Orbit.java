package dev.aqua.client.module.cosmetic;

import dev.aqua.client.cosmetic.Plume;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;

public final class Orbit extends Module implements WorldEffect {
    private final EnumSetting<Orbit.Style> style = this.add(new EnumSetting<>("style", "Style", Orbit.Style.SPIRAL));
    private final ColorSetting color = this.add(new ColorSetting("color", "Colour", -3634689, false, false));
    private final NumberSetting orbs = this.add(new NumberSetting("orbs", "Streams", 1.0, 1.0, 8.0, 1.0));
    private final NumberSetting speed = this.add(new NumberSetting("speed", "Speed", 1.0, 0.2, 3.0, 0.1).unit("x"));

    public Orbit() {
        super("orbit", "Aura", "Spirals, comets, twin arcs or a cloud of stars.", Category.COSMETICS, false, "orbs", "spiral", "particles");
    }

    @Override
    public void renderWorld(Fx var1, VertexConsumerProvider var2) {
        if (mc.player != null && (!mc.options.getPerspective().isFirstPerson() || mc.getCameraEntity() != mc.player)) {
            var1.sparks = var2.getBuffer(FxLayers.spark());
            Vec3d var3 = mc.player.getLerpedPos(var1.tickDelta);
            float var4 = (float)(System.currentTimeMillis() % 1000000L) / 1000.0F * this.speed.f();
            int var5 = this.orbs.i();
            int var6 = this.color.color();
            if (this.style.is(Orbit.Style.COMET)) {
                Plume.aura(var1, var3, var4, var5, var6);
            } else if (this.style.is(Orbit.Style.STARDUST)) {
                for (int var28 = 0; var28 < 36 * var5; var28++) {
                    double var29 = 2.39996 * var28 + 0.74 * var4;
                    double var30 = (var28 * 0.61803399 + var4 * 0.3) % 1.0;
                    double var31 = 0.5 + 0.23 * Math.sin(var28 * 2.42 + var4);
                    var1.spark(
                        var3.x + var31 * Math.cos(var29),
                        var3.y + 2.1 * var30,
                        var3.z + var31 * Math.sin(var29),
                        0.056F,
                        Colors.fade(var6, (float)Math.sin(Math.PI * var30))
                    );
                }
            } else {
                boolean var7 = this.style.is(Orbit.Style.BINARY);
                int var8 = var7 ? 2 * var5 : var5;
                int var9 = Math.max(52, 148 / var8);

                for (int var10 = 0; var10 < var8; var10++) {
                    for (int var11 = 0; var11 < var9; var11++) {
                        double var12 = (double)var11 / var9;
                        double var14 = (Math.PI * 2) * var10 / var8;
                        double var16 = var14 + 3.2 * var4 - var12 * (var7 ? 4.5 : 10.4);
                        double var18 = var7
                            ? 1.0 + 0.64 * Math.sin(var16 - var14 + ((var10 & 1) == 1 ? Math.PI : 0.0))
                            : 0.11 + 1.82 * (1.0 - var12) + 0.087 * Math.sin(var4 * 2.0F + var14);
                        double var20 = 0.575 + 0.045 * Math.cos(3.0 * var16 - 2.0F * var4);
                        float var22 = (float)Math.min(1.0, (1.0 - var12) * 2.4);
                        if (!var7) {
                            var22 *= 0.55F + 0.45F * (float)Math.cos(13.7 * var12 - 0.95 * var4);
                        }

                        int var23 = Colors.lerp(var6, -5377, var22 * 0.57F);
                        double var24 = var3.x + var20 * Math.cos(var16);
                        double var26 = var3.z + var20 * Math.sin(var16);
                        var1.spark(var24, var3.y + var18, var26, 0.091F, Colors.fade(var23, 0.66F * var22));
                        var1.spark(var24, var3.y + var18, var26, 0.166F, Colors.fade(var6, 0.15F * var22));
                    }
                }
            }
        }
    }

    public static enum Style {
        SPIRAL,
        COMET,
        BINARY,
        STARDUST;
    }
}
