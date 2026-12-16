package dev.aqua.client.module.cosmetic;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack.Entry;
import org.joml.Matrix4f;

public final class Halo extends Module {
    private final ColorSetting color = this.add(new ColorSetting("color", "Colour", -3111425, false, false));
    private final NumberSetting size = this.add(new NumberSetting("size", "Size", 1.0, 0.6, 1.6, 0.05).unit("x"));
    private final NumberSetting height = this.add(new NumberSetting("height", "Height", 0.0, -0.1, 0.3, 0.01));
    private final EnumSetting<Halo.Style> style = this.add(new EnumSetting<>("style", "Style", Halo.Style.TILTED));
    private final NumberSetting tilt = this.add(new NumberSetting("tilt", "Tilt", 28.0, 0.0, 70.0, 1.0).unit("°"));

    public Halo() {
        super("halo", "Halo", "A softly glowing ring above your head (you only).", Category.COSMETICS, false, "halo", "angel", "ring");
    }

    public void draw(Entry var1, VertexConsumer var2, float var3) {
        float var4 = var3 / 20.0F;
        float var5 = 0.304F * this.size.f();
        Halo.Style var6 = this.style.get();
        Matrix4f var7 = new Matrix4f(var1.getPositionMatrix()).translate(0.0F, -0.64F - this.height.f() + 0.017F * (float)Math.sin(var4 * 2.1), 0.0F);
        if (var6 != Halo.Style.CLASSIC) {
            var7.rotateY(0.19F * (float)Math.sin(var4 * 0.94F)).rotateX((float)Math.toRadians(this.tilt.d()));
        }

        this.ring(var7, var2, var5, var4, var6, false);
        if (var6 == Halo.Style.TWIN || var6 == Halo.Style.HELIX) {
            this.ring(
                var7.translate(0.0F, var6 == Halo.Style.TWIN ? -0.056F : 0.0F, 0.0F), var2, var5 * (var6 == Halo.Style.TWIN ? 0.81F : 1.0F), var4, var6, true
            );
        }
    }

    private void ring(Matrix4f var1, VertexConsumer var2, float var3, float var4, Halo.Style var5, boolean var6) {
        int var7 = this.color.color();
        int var8 = Colors.lerp(var7, -1, 0.81F);

        for (int var9 = 0; var9 < 5; var9++) {
            float var10 = var3 * (var9 == 0 ? 0.216F : (var9 == 1 ? 0.122F : (var9 == 2 ? 0.069F : 0.033F)));
            int var11 = var9 == 0 ? Colors.fade(var7, 0.078F) : (var9 == 1 ? Colors.fade(var7, 0.18F) : (var9 == 2 ? Colors.fade(var7, 0.46F) : var8));

            for (int var12 = 0; var12 < 80; var12++) {
                if (var5 != Halo.Style.ECLIPSE || var12 % 20 != 0 && var12 % 20 != 1 && var12 % 20 != 2) {
                    for (int var13 = 0; var13 < 4; var13++) {
                        double var14 = (var12 + (var13 >= 2 ? 1 : 0)) * Math.PI / 40.0 + var4 * 0.63;
                        float var16 = var13 != 1 && var13 != 2 ? -1 : 1;
                        float var17 = var3 + (var9 == 4 ? 0.0F : var10 * var16);
                        float var18 = var9 == 4 ? var10 * var16 : 0.0F;
                        if (var5 == Halo.Style.HELIX) {
                            var18 += (float)Math.sin(var14 * 3.0 - var4 * 4.0F) * 0.042F * (var6 ? -1 : 1);
                        }

                        if (var5 == Halo.Style.CROWN) {
                            var18 -= 0.092F * (float)Math.pow(Math.max(0.0, Math.cos(var14 * 8.0 - var4 * 4.0F)), 2.0);
                        }

                        var2.vertex(var1, (float)Math.cos(var14) * var17, var18, (float)Math.sin(var14) * var17).color(var11);
                    }
                }
            }
        }
    }

    public static enum Style {
        TILTED,
        CLASSIC,
        TWIN,
        ECLIPSE,
        CROWN,
        HELIX;
    }
}
