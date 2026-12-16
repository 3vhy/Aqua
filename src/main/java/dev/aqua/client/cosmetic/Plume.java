package dev.aqua.client.cosmetic;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.Vec3d;

public final class Plume {
    private static final float[] widths = new float[]{0.14F, 0.72F, 1.0F, 0.98F, 0.78F, 0.46F, 0.05F};

    public static void angel(Mesh var0, int var1, float var2, float var3, int[] var4) {
        float var5 = (0.46F - var2) * 0.83F;
        float var6 = (float)Math.cos(var5);
        float var7 = (float)Math.sin(var5);
        float var8 = (float)Math.cos(var2);
        float var9 = (float)Math.sin(var2);
        float[] var10 = new float[18];

        for (int var11 = 0; var11 < 3; var11++) {
            int var12 = var11 == 0 ? 11 : 9;

            for (int var13 = 0; var13 < var12; var13++) {
                float var14 = (float)var13 / (var12 - 1);
                float var15 = 0.2F + var14 * (7 - var11);
                float var16 = -3.3F + var14 * (8.0F - var11 * 0.5F);
                float var17 = 4.7F + var14 * (20.5F - var11 * 5.8F);
                float var18 = -8.5F + var14 * (17.0F - var11 * 1.0F) + 1.3F * var11;
                if (var11 == 1) {
                    var18++;
                }

                float var19 = (float)Math.hypot(var17 - var15, var18 - var16);
                float var20 = -(var18 - var16) / var19;
                float var21 = (var17 - var15) / var19;
                float var22 = (1.0F - 0.155F * var11) * (1.35F + 0.6F * var14);

                for (int var23 = 0; var23 < 7; var23++) {
                    float var24 = var23 / 6.0F;
                    float var25 = var24 * (1.0F - var24) * (4.0F + var11);
                    float var26 = var15 + (var17 - var15) * var24 + var20 * var25;
                    float var27 = var16 + (var18 - var16) * var24 + var21 * var25;
                    int var28 = (var23 & 1) * 9;

                    for (int var29 = 0; var29 < 3; var29++) {
                        float var30 = (var29 - 1) * var22 * widths[var23];
                        float var31 = var26 + var20 * var30;
                        float var32 = var27 + var21 * var30;
                        float var33 = var3 * (var31 * var6 - var32 * var7);
                        float var34 = var3 * (var31 * var7 + var32 * var6);
                        float var35 = 0.46F * var11 + 0.055F * var13 + (var29 == 1 ? 0.28F : 0.0F) * widths[var23] + var24 * var24 * 0.52F;
                        int var36 = var28 + var29 * 3;
                        var10[var36] = var1 * (0.65F + var33 * var8);
                        var10[var36 + 1] = 2.35F - var34;
                        var10[var36 + 2] = 2.55F + var35 + var33 * var9;
                    }

                    if (var23 != 0) {
                        int var37 = Colors.lerp(Colors.lerp(var4[2], var4[0], 0.28F + 0.3F * var14), var4[1], 0.25F + var24 * 0.67F);

                        for (int var38 = 0; var38 < 2; var38++) {
                            int var39 = 9 - var28 + 3 * var38;
                            int var40 = var28 + 3 * var38;
                            var0.quad(
                                var10[var39],
                                var10[var39 + 1],
                                var10[var39 + 2],
                                var10[var39 + 3],
                                var10[var39 + 4],
                                var10[var39 + 5],
                                var10[var40 + 3],
                                var10[var40 + 4],
                                var10[var40 + 5],
                                var10[var40],
                                var10[var40 + 1],
                                var10[var40 + 2],
                                var37,
                                var38 == 0 ? 0.89F : 1.0F
                            );
                        }
                    }
                }
            }
        }
    }

    public static void light(Fx var0, VertexConsumer var1, Vec3d var2, Vec3d var3, float var4, float var5, int var6, int var7) {
        if (!(var2.squaredDistanceTo(var3) > 16.0)) {
            var0.ribbon(var1, var2, var3, var4 * 1.55F, var5 * 1.55F, Colors.fade(var6, 0.18F), Colors.fade(var7, 0.18F));
            var0.ribbon(var1, var2, var3, var4 * 0.82F, var5 * 0.82F, Colors.fade(var6, 0.52F), Colors.fade(var7, 0.52F));
            var0.ribbon(var1, var2, var3, var4 * 0.33F, var5 * 0.33F, hot(var6), hot(var7));
        }
    }

    static int hot(int var0) {
        return Colors.lerp(var0, var0 | 16777215, 0.7F);
    }

    public static void aura(Fx var0, Vec3d var1, float var2, int var3, int var4) {
        double var5 = var2 * 3.25;

        for (int var7 = 0; var7 < var3; var7++) {
            double var8 = var7 * Math.PI * 2.0 / var3;
            int var10 = var3 > 3 ? 20 : 40;

            for (int var11 = 0; var11 <= var10; var11++) {
                double var12 = (double)var11 / var10;
                double var14 = var5 + var8 - 2.9 * var12;
                double var16 = 0.72 + 0.035 * Math.sin(var14 * 2.0);
                double var18 = 1.0 + 0.72 * Math.sin(1.82 * var2 + var8 - 1.58 * var12);
                float var20 = (float)(1.0 - var12);
                var0.spark(
                    var1.x + var16 * Math.cos(var14),
                    var1.y + var18,
                    var1.z + var16 * Math.sin(var14),
                    0.085F + 0.043F * var20,
                    Colors.fade(Colors.lerp(var4, -660737, 0.63F * var20), var20 * var20 * 0.53F)
                );
            }
        }
    }
}
