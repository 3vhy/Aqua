package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.NumberSetting;
import java.util.ArrayDeque;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;

public final class Shockwave extends Module implements WorldEffect {
    private final NumberSetting reach = this.add(new NumberSetting("reach", "Radius", 4.5, 1.0, 10.0, 0.25));
    private final NumberSetting speed = this.add(new NumberSetting("duration", "Duration", 900.0, 250.0, 2000.0, 50.0).unit(" ms"));
    private final ColorSetting color = this.add(new ColorSetting("color", "Colour", -4556554, false, false));
    private final ArrayDeque<Shockwave.Pulse> waves = new ArrayDeque<>();
    private boolean air;
    private double top;

    public Shockwave() {
        super("shockwave", "Shockwave", "A wave of light spreads from each landing.", Category.RENDER, false, "ground", "land", "jump");
    }

    @Override
    protected void onDisable() {
        this.air = false;
        this.waves.clear();
    }

    @Override
    public void onTick() {
        if (mc.player == null) {
            this.onDisable();
        } else {
            ClientPlayerEntity var1 = mc.player;
            double var2 = var1.getY();
            if (!var1.isOnGround()) {
                this.top = this.air ? Math.max(this.top, var2) : var2;
                this.air = true;
            } else if (this.air) {
                this.air = false;
                if (this.top - var2 > 0.32) {
                    this.waves.add(new Shockwave.Pulse(var1.getEntityPos(), System.nanoTime(), (float)Math.clamp(0.65 + (this.top - var2) * 0.15, 0.65, 1.5)));
                    if (this.waves.size() > 5) {
                        this.waves.removeFirst();
                    }
                }
            }
        }
    }

    @Override
    public void renderWorld(Fx var1, VertexConsumerProvider var2) {
        long var3 = System.nanoTime();

        while (!this.waves.isEmpty() && var3 - this.waves.peek().start > this.speed.d() * 1000000.0) {
            this.waves.remove();
        }

        if (!this.waves.isEmpty()) {
            VertexConsumer var5 = var2.getBuffer(FxLayers.GLOW);

            for (Shockwave.Pulse var6 : this.waves) {
                float var8 = (float)(var3 - var6.start) / (this.speed.f() * 1000000.0F);
                float var9 = 0.11F + this.reach.f() * (1.0F - (1.0F - var8) * (1.0F - var8)) * var6.energy;
                double var10 = var6.pos.x;
                double var12 = var6.pos.z;
                double var14 = var6.pos.y + 0.027;
                int var16 = Colors.fade(this.color.color(), (1.0F - var8) * (1.0F - var8));

                for (int var17 = 0; var17 < 10; var17++) {
                    float var18 = var9 - var17 * 0.07F;
                    if (var18 < 0.1F) {
                        break;
                    }

                    int var19 = var17 == 0 ? Colors.lerp(var16, var16 | 16777215, 0.7F) : Colors.fade(var16, 0.5F / (var17 + 0.2F));
                    var1.ring(var5, var10, var14, var12, var18, 0.071F, var19, 96);
                }

                var1.ring(var5, var10, var14, var12, var9 * 0.76F, 0.025F, Colors.fade(var16, 0.36F), 88);

                for (int var28 = 0; var28 < 40; var28++) {
                    double var29 = var28 * 2.39996;
                    double var20 = Math.cos(var29);
                    double var22 = Math.sin(var29);
                    double var24 = var9 * (0.7 + 0.3 * Math.sin(var28 * 2 + t(var8)));
                    double var26 = 0.27 * Math.sin(var8 * Math.PI) * (0.58 + 0.42 * Math.sin(var28 * 4));
                    var1.line(
                        var5,
                        var10 + var20 * var24,
                        var14 + var26,
                        var12 + var22 * var24,
                        var10 + var20 * (var24 + 0.07),
                        var14 + var26 + 0.035,
                        var12 + var22 * (var24 + 0.07),
                        0.016F,
                        var16
                    );
                }
            }
        }
    }

    private static double t(float var0) {
        return var0 * 2.1;
    }

    private record Pulse(Vec3d pos, long start, float energy) {
    }
}
