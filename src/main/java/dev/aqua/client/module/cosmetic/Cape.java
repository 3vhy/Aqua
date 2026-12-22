package dev.aqua.client.module.cosmetic;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;

public final class Cape extends Module {
    private final EnumSetting<Cape.Style> style = this.add(new EnumSetting<>("style", "Style", Cape.Style.CREST));
    private final NumberSetting wave = this.add(new NumberSetting("wave", "Ripple", 1.0, 0.0, 2.0, 0.1).unit("x"));
    private static final String[] crest = new String[]{
        "   ######   ",
        "  ########  ",
        " ## ##  ### ",
        " # ## ##  # ",
        "#### ## ### ",
        " ##  #  ##  ",
        "  #  ####   ",
        "  ##  ###   ",
        "   ##  ##   ",
        "   ### #    ",
        "    ###     ",
        "     ##     "
    };

    public Cape() {
        super("cape", "Cape", "Nine flowing capes with animated designs.", Category.COSMETICS, false, "cape", "cloak");
    }

    public Cape.Style style() {
        return this.style.get();
    }

    private int colour(Cape.Style var1, float var2, float var3, float var4) {
        return switch (var1) {
            case AQUA -> Colors.lerp(-5704705, -14776640, var2);
            case THEME -> Colors.lerp(Aqua.theme().accent(), Colors.darken(Aqua.theme().background(), 0.2F), var2);
            case TOPOGRAPHIC -> {
                double var5 = Math.sin(var3 * 7.0F + var2 * 5.0F) * 1.3 + Math.cos(var2 * 9.0F - var3 * 4.0F) + Math.sin((var3 + var2) * 13.0F) * 0.4;
                yield var5 * 3.0 - Math.floor(var5 * 3.0) < 0.2 ? -15392728 : -2689801;
            }
            case GALAXY -> Colors.lerp(-13953456, -16053730, var2);
            case FLAME -> Colors.lerp(-11686, -4909269, Math.min(1.0F, var2 + 0.15F * (float)Math.sin(var4 * 8.0F + var3 * 6.0F)));
            default -> -1; // cloth capes colour themselves in cloth()
        };
    }

    public void draw(Mesh var1, Cape.Style var2, float var3, float var4, float var5) {
        if (var2.ordinal() >= 5) {
            this.cloth(var1, var2, var3, var4, var5);
        } else {
            int var7 = this.style.is(Cape.Style.TOPOGRAPHIC) ? 22 : 10;
            float var8 = 10.0F;
            float var9 = 16.0F;
            float var10 = this.wave.f() * 0.6F;
            float var11 = (float)Math.toRadians(6.0F + var4);
            float var12 = 0.0F;
            float var13 = 2.2F;

            for (int var6 = 0; var6 < var7; var6++) {
                float var14 = (float)var6 / var7;
                float var15 = var9 / var7;
                float var16 = var11 * (0.6F + var14 * 0.6F) + (float)Math.sin(var3 * 5.0F - var14 * 6.0F) * 0.06F * var10;
                float var17 = var12 + (float)Math.cos(var16) * var15;
                float var18 = var13 + (float)Math.sin(var16) * var15;
                float var19 = var5 * 0.01F * var14;
                int var20 = var2 == Cape.Style.TOPOGRAPHIC ? 10 : 4;

                for (int var21 = 0; var21 < var20; var21++) {
                    float var22 = -var8 / 2.0F + var21 * var8 / var20;
                    float var23 = var22 + var8 / var20;
                    int var24 = this.colour(var2, var14, (var21 + 0.5F) / var20, var3);
                    var1.quad(
                        var22 + var19 * var12,
                        var12,
                        var13,
                        var23 + var19 * var12,
                        var12,
                        var13,
                        var23 + var19 * var17,
                        var17,
                        var18,
                        var22 + var19 * var17,
                        var17,
                        var18,
                        var24,
                        0.9F
                    );
                    var1.quad(
                        var22 + var19 * var12,
                        var12,
                        var13 + 0.6F,
                        var22 + var19 * var17,
                        var17,
                        var18 + 0.6F,
                        var23 + var19 * var17,
                        var17,
                        var18 + 0.6F,
                        var23 + var19 * var12,
                        var12,
                        var13 + 0.6F,
                        Colors.darken(var24, 0.15F),
                        0.8F
                    );
                }

                var12 = var17;
                var13 = var18;
            }

            if (var2 == Cape.Style.AQUA) {
                float var26 = var9 * 0.35F;
                float var28 = 2.2F + (float)Math.sin(var11) * var26 + 0.65F;
                var1.glow(-1.5F, var26, var28, 1.5F, var26 + 3.0F, var28 + 0.1F, -1);
                var1.glow(-0.8F, var26 - 1.6F, var28, 0.8F, var26, var28 + 0.1F, -1);
            } else if (var2 == Cape.Style.GALAXY) {
                for (int var25 = 0; var25 < 14; var25++) {
                    float var27 = var25 * 37 % 9 - 4.5F;
                    float var29 = var25 * 53 % 15 / 15.0F;
                    float var30 = var9 * var29 * (float)Math.cos(var11);
                    float var31 = 2.2F + (float)Math.sin(var11) * var9 * var29 + 0.65F;
                    boolean var32 = (int)(var3 * 3.0F + var25) % 4 == 0;
                    var1.glow(var27 - 0.3F, var30 - 0.3F, var31, var27 + 0.3F, var30 + 0.3F, var31 + 0.05F, var32 ? -1 : -4610305);
                }
            }
        }
    }

    private int design(Cape.Style var1, int var2, int var3, float var4) {
        float var5 = (var2 - 9.5F) / 10.0F;
        float var6 = (var3 - 15.5F) / 16.0F;
        float var7 = (float)Math.sin(3.4 * var5 - 5.0F * var6 + 2.0F * var4);
        int var8 = Colors.lerp(-15659991, -12378006, 0.37F + 0.23F * var7 + 0.2F * var6);
        if (var2 != 0 && var2 != 19 && var3 != 0 && var3 != 31) {
            int var9 = Colors.lerp(-7650610, -1987841, 0.5F + 0.5F * var7);
            if (var2 != 1 && var2 != 18 && var3 != 1 && var3 != 30) {
                float var10 = (var2 - 9.5F) / 6.0F;
                float var11 = (var3 - 13.5F) / 6.0F;
                if (var1 == Cape.Style.CREST && var2 >= 4 && var2 < 16 && var3 >= 8 && var3 < 20 && crest[var3 - 8].charAt(var2 - 4) == '#') {
                    return Colors.lerp(-2313217, -1, 0.6F + 0.4F * var7);
                } else if (var1 == Cape.Style.MOON
                    && var10 * var10 + var11 * var11 < 1.0F
                    && (var10 - 0.46) * (var10 - 0.46) + (var11 + 0.22) * (var11 + 0.22) > 0.76) {
                    return -401665;
                } else if (var1 == Cape.Style.HEART
                    && var10 * var10 + (var11 + 0.38 - 0.7 * Math.sqrt(Math.abs(var10))) * (var11 + 0.38 - 0.7 * Math.sqrt(Math.abs(var10))) < 1.0) {
                    return Colors.lerp(-1358461, -408079, 0.5F + 0.5F * var7);
                } else {
                    if (var1 == Cape.Style.VEIL) {
                        double var12 = var6 - 0.15 - 0.13 * Math.cos(var4 + 5.0F * var5) - 0.21 * Math.sin(3.0F * var5 - 0.6 * var4);
                        if (var12 < 0.0) {
                            return Colors.lerp(
                                var8,
                                Colors.lerp(-10159646, -5279233, 0.5F + 0.5F * var7),
                                (float)(Math.exp(var12 * 3.0) * (0.72 + 0.26 * Math.cos(var5 * 23.0F + var4)))
                            );
                        }
                    }

                    if ((var2 * 43 + var3 * 17) % 61 == 0) {
                        return Colors.lerp(var8, -1586433, 0.5F + 0.5F * var7);
                    } else {
                        return (var3 != 24 || !(Math.abs(var5) < 0.39F)) && (var3 != 26 || !(Math.abs(var5) < 0.16)) ? var8 : var9;
                    }
                }
            } else {
                return var9;
            }
        } else {
            return -14413770;
        }
    }

    private void cloth(Mesh var1, Cape.Style var2, float var3, float var4, float var5) {
        float var6 = 2.6F;
        float var7 = 0.0F;
        float var8 = 0.0F;

        for (int var9 = 0; var9 < 32; var9++) {
            float var10 = (var9 + 1) / 32.0F;
            float var11 = (float)Math.toRadians(Math.clamp(9.0F + var4, 4.0F, 80.0F)) * (0.73F + 0.42F * var10)
                + 0.13F * this.wave.f() * (float)Math.sin(var3 * 5.0F - var10 * 6.0F) * var10;
            float var12 = var7 + 0.5F * (float)Math.cos(var11);
            float var13 = var6 + 0.5F * (float)Math.sin(var11);
            float var14 = var5 * 0.09F * var10 * var10;

            for (int var15 = 0; var15 < 20; var15++) {
                float var16 = var15 * 0.5F - 5.0F;
                float var17 = var16 + 0.5F;
                int var18 = this.design(var2, var15, var9, var3);
                var1.quad(var8 + var16, var7, var6, var8 + var17, var7, var6, var14 + var17, var12, var13, var14 + var16, var12, var13, var18, 0.84F);
                var1.quad(
                    var8 + var16,
                    var7,
                    var6 + 0.18F,
                    var14 + var16,
                    var12,
                    var13 + 0.18F,
                    var14 + var17,
                    var12,
                    var13 + 0.18F,
                    var8 + var17,
                    var7,
                    var6 + 0.18F,
                    var18,
                    1.0F
                );
            }

            var7 = var12;
            var6 = var13;
            var8 = var14;
        }
    }

    public static enum Style implements EnumSetting.Displayable {
        AQUA("Aqua"),
        THEME("Theme"),
        TOPOGRAPHIC("Topographic"),
        GALAXY("Galaxy"),
        FLAME("Flame"),
        CREST("Crest"),
        MOON("Moonrise"),
        VEIL("Aurora"),
        HEART("Heart");

        final String l;

        private Style(String var3) {
            this.l = var3;
        }

        @Override
        public String displayName() {
            return this.l;
        }
    }
}
