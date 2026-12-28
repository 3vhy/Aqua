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
import java.util.ArrayDeque;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;

public final class DashTrail extends Module implements WorldEffect {
    private final EnumSetting<DashTrail.Style> style = this.add(new EnumSetting<>("style", "Style", DashTrail.Style.RIBBON));
    private final ColorSetting color = this.add(new ColorSetting("color", "Colour", -3634689, false, false));
    private final NumberSetting length = this.add(new NumberSetting("length", "Length", 1.35, 0.2, 2.0, 0.05).unit(" s"));
    private final NumberSetting width = this.add(new NumberSetting("width", "Width", 0.24, 0.1, 1.0, 0.05));
    private final ArrayDeque<DashTrail.Point> points = new ArrayDeque<>();

    public DashTrail() {
        super("dash_trail", "Ribbon", "A glowing ribbon trailing behind you.", Category.COSMETICS, false, "trail", "dash", "ribbon");
    }

    @Override
    protected void onDisable() {
        this.points.clear();
    }

    @Override
    public void renderWorld(Fx var1, VertexConsumerProvider var2) {
        if (mc.player != null) {
            long var3 = System.currentTimeMillis();
            Vec3d var5 = mc.player.getLerpedPos(var1.tickDelta).add(0.0, mc.player.getHeight() * 0.43, 0.0);
            if (!this.points.isEmpty() && this.points.peekLast().pos.squaredDistanceTo(var5) > 16.0) {
                this.points.clear();
            }

            if (this.points.isEmpty() || this.points.peekLast().pos.squaredDistanceTo(var5) > 0.0025) {
                this.points.addLast(new DashTrail.Point(var5, var3));
            }

            long var6 = Math.round(this.length.d() * 1000.0);

            while (!this.points.isEmpty() && (var3 - this.points.peekFirst().time > var6 || this.points.size() > 160)) {
                this.points.removeFirst();
            }

            if (this.points.size() >= 2) {
                if (this.style.is(DashTrail.Style.COMET)) {
                    var1.sparks = var2.getBuffer(FxLayers.spark());

                    for (DashTrail.Point var23 : this.points) {
                        float var25 = 1.0F - (float)(var3 - var23.time) / (float)var6;
                        var1.spark(var23.pos.x, var23.pos.y, var23.pos.z, this.width.f() * var25, Colors.fade(cHead(this.color.color(), var25), var25));
                    }
                } else {
                    VertexConsumer var8 = var2.getBuffer(FxLayers.GLOW);
                    DashTrail.Point var9 = null;
                    int var10 = this.color.color();
                    float var11 = this.width.f() * 0.5F;

                    for (DashTrail.Point var12 : this.points) {
                        if (var9 != null) {
                            float var14 = 1.0F - (float)(var3 - var9.time) / (float)var6;
                            float var15 = 1.0F - (float)(var3 - var12.time) / (float)var6;
                            boolean var16 = this.style.is(DashTrail.Style.TWIN);

                            for (int var17 = 0; var17 < (var16 ? 2 : 1); var17++) {
                                double var18 = var17 == 0 ? 0.12 : -0.12;
                                int var20 = this.style.is(DashTrail.Style.SPECTRUM) ? hue(var14) : var10;
                                int var21 = this.style.is(DashTrail.Style.SPECTRUM) ? hue(var15) : var10;
                                float var22 = var16 ? var11 * 0.62F : var11;
                                Plume.light(
                                    var1,
                                    var8,
                                    var16 ? var9.pos.add(0.0, var18, 0.0) : var9.pos,
                                    var16 ? var12.pos.add(0.0, var18, 0.0) : var12.pos,
                                    var22 * (0.55F + 0.45F * var14),
                                    var22 * (0.55F + 0.45F * var15),
                                    Colors.fade(var20, 0.87F * var14),
                                    Colors.fade(var21, 0.87F * var15)
                                );
                            }
                        }

                        var9 = var12;
                    }
                }
            }
        }
    }

    private static int cHead(int var0, float var1) {
        return Colors.lerp(var0, -66561, var1 * var1);
    }

    private static int hue(float var0) {
        return var0 < 0.48F ? Colors.lerp(-9315329, -6789889, var0 / 0.48F) : Colors.lerp(-6789889, -30247, (var0 - 0.48F) / 0.52F);
    }

    private record Point(Vec3d pos, long time) {
    }

    public static enum Style {
        RIBBON,
        TWIN,
        COMET,
        SPECTRUM;
    }
}
