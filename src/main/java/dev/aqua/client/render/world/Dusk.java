package dev.aqua.client.render.world;

public final class Dusk {
    private static final int[][] AX = new int[][]{
        {1, 0, 0, 0, 0, -1, 0, -1, 0},
        {-1, 0, 0, 0, 0, 1, 0, -1, 0},
        {0, 1, 0, 1, 0, 0, 0, 0, 1},
        {0, -1, 0, 1, 0, 0, 0, 0, -1},
        {0, 0, 1, 1, 0, 0, 0, -1, 0},
        {0, 0, -1, -1, 0, 0, 0, -1, 0}
    };
    private static final int[][] PAL = new int[][]{
        {1181494, 4268420, 11758306, 16759548, 12339711}, {525598, 3150686, 9655755, 16756728, 11292142}, {1445440, 5913753, 16352930, 16768687, 16737945}
    };

    public static int[] generate(int var0) {
        int[] var1 = new int[1572864];

        for (int var2 = 0; var2 < 6; var2++) {
            int[] var3 = AX[var2];

            for (int var4 = 0; var4 < 512; var4++) {
                for (int var5 = 0; var5 < 512; var5++) {
                    double var6 = (var5 - 255.5) / 255.5;
                    double var8 = (var4 - 255.5) / 255.5;
                    double var10 = 1.0 / Math.sqrt(1.0 + var6 * var6 + var8 * var8);
                    var1[(var2 / 3 * 512 + var4) * 1536 + var2 % 3 * 512 + var5] = sample(
                        var0,
                        (var3[0] + var3[3] * var6 + var3[6] * var8) * var10,
                        (var3[1] + var3[4] * var6 + var3[7] * var8) * var10,
                        (var3[2] + var3[5] * var6 + var3[8] * var8) * var10
                    );
                }
            }
        }

        return var1;
    }

    static double hash(int var0, int var1, int var2) {
        int var3 = var0 * 92837111 + var1 * 689287499 + var2 * 283923481;
        var3 ^= var3 >>> 16;
        var3 *= 2146121005;
        var3 ^= var3 >>> 15;
        var3 *= -2073254261;
        var3 ^= var3 >>> 16;
        return (var3 & 2147483647) * 4.656613E-10F;
    }

    static double mix(double var0, double var2, double var4) {
        return var0 + (var2 - var0) * var4;
    }

    static double ease(double var0) {
        return var0 * var0 * (3.0 - 2.0 * var0);
    }

    static double sat(double var0) {
        return Math.min(1.0, Math.max(0.0, var0));
    }

    static double noise(double var0, double var2, double var4) {
        int var6 = (int)Math.floor(var0);
        int var7 = (int)Math.floor(var2);
        int var8 = (int)Math.floor(var4);
        double var9 = ease(var0 - var6);
        double var11 = ease(var2 - var7);
        double var13 = ease(var4 - var8);
        return mix(
            mix(mix(hash(var6, var7, var8), hash(var6 + 1, var7, var8), var9), mix(hash(var6, var7 + 1, var8), hash(var6 + 1, var7 + 1, var8), var9), var11),
            mix(
                mix(hash(var6, var7, var8 + 1), hash(var6 + 1, var7, var8 + 1), var9),
                mix(hash(var6, var7 + 1, var8 + 1), hash(var6 + 1, var7 + 1, var8 + 1), var9),
                var11
            ),
            var13
        );
    }

    static double clouds(double var0, double var2, double var4) {
        double var6 = 0.0;
        double var8 = 0.53;

        for (int var10 = 0; var10 < 6; var10++) {
            var6 += var8 * noise(var0, var2, var4);
            double var11 = var0;
            var0 = 2.08 * var4 + 3.0;
            var2 = 2.08 * var2 - 7.0;
            var4 = var11 * 2.08 + 5.0;
            var8 *= 0.49;
        }

        return var6;
    }

    static int rgb(double var0, double var2, double var4) {
        return 0xFF000000 | Math.min(255, (int)(var0 + 0.5)) << 16 | Math.min(255, (int)(var2 + 0.5)) << 8 | Math.min(255, (int)(var4 + 0.5));
    }

    static int blend(int var0, int var1, double var2) {
        var2 = sat(var2);
        return rgb(mix(var0 >> 16 & 0xFF, var1 >> 16 & 0xFF, var2), mix(var0 >> 8 & 0xFF, var1 >> 8 & 0xFF, var2), mix(var0 & 0xFF, var1 & 0xFF, var2));
    }

    static int add(int var0, int var1, double var2) {
        return rgb((var0 >> 16 & 0xFF) + (var1 >> 16 & 0xFF) * var2, (var0 >> 8 & 0xFF) + (var1 >> 8 & 0xFF) * var2, (var0 & 0xFF) + (var1 & 0xFF) * var2);
    }

    static double sq(double var0) {
        return var0 * var0;
    }

    static double star(double var0, double var2, double var4, double var6) {
        var0 *= var6;
        var2 *= var6;
        var4 *= var6;
        int var8 = (int)Math.floor(var0);
        int var9 = (int)Math.floor(var2);
        int var10 = (int)Math.floor(var4);
        double var11 = hash(var8, var9, var10);
        if (var11 < 0.9) {
            return 0.0;
        } else {
            double var13 = sq(var0 - var8 - 0.5) + sq(var2 - var9 - 0.5) + sq(var4 - var10 - 0.5);
            return Math.exp(-var13 * 75.0) * (0.32 + 0.9 * sq((var11 - 0.9) * 10.0));
        }
    }

    public static int sample(int var0, double var1, double var3, double var5) {
        int[] var7 = PAL[var0];
        double var8 = Math.abs(var3);
        int var10 = blend(var7[1], var7[0], ease(sat(var8 * 1.18)));
        var10 = blend(var10, var7[2], Math.exp(-var8 * 5.5));
        var10 = blend(var10, var7[3], 0.26 * Math.exp(-var8 * 29.0) + 0.33 * Math.exp(-var8 * 270.0));
        if (var3 < -0.15) {
            return var10;
        } else {
            double var11 = noise(var1 * 3.0 + 2.0, var3 * 3.0 + 14.0, var5 * 3.0) * 0.68;
            double var13 = clouds(var1 * 4.0 + var11, var3 * 6.0 + var11, var5 * 4.0 - var11);
            double var15 = var3 - 0.51 - 0.24 * var1 + 0.14 * var5 + 0.34 * (var13 - 0.5);
            double var17 = Math.exp(-sq(var15 * 4.7)) * sat((var13 - 0.31) * 2.6);
            double var19 = sq(1.0 - Math.abs(noise(9.0 * var1 + var13, 12.0 * var3 + var13 * 5.0, 9.0 * var5) - 0.53));
            double var21 = noise(var1 * 34.0 + var11, var3 * 1.8, var5 * 34.0 + var11) * noise(6.0 * var1, var3 * 4.0, 6.0 * var5);
            var10 = add(var10, var7[4], (0.05 + 0.42 * var19) * var17 + var21 * 0.23 * Math.exp(-sq((var8 - 0.12) * 6.8)) + 0.07 * var13);
            double var23 = star(var1, var3, var5, 53.0) + 0.56 * star(var1 + 1.317, var3, var5, 109.0);
            var10 = add(var10, 16773119, var23 * sat(var3 * 4.0 + 0.08));
            if (var0 == 1) {
                double var25 = 0.916515139 * var5 + 0.4 * var3;
                if (var25 > 0.78) {
                    double var27 = var1 / var25;
                    double var29 = (0.916515139 * var3 - 0.4 * var5) / var25;
                    var10 = planet(var10, var27 * 0.925 + var29 * 0.38, var29 * 0.925 - var27 * 0.38);
                }
            }

            return var10;
        }
    }

    static int planet(int var0, double var1, double var3) {
        double var5 = Math.sqrt(var1 * var1 + var3 * var3);
        double var7 = Math.sqrt(var1 * var1 + sq(var3 * 3.5));
        var0 = add(var0, 11363583, 0.24 * Math.exp(-Math.abs(var5 - 0.181) * 16.0));
        if (var5 < 0.183) {
            double var9 = Math.sqrt(Math.max(0.0, 0.033489 - var5 * var5));
            double var11 = sat((-var1 * 0.67 + var3 * 0.7 + var9 * 0.14) / 0.183);
            double var13 = noise(4.0 * var1, 96.0 * var3, 5.0 * var9) * 0.4 + 0.6 * clouds(9.0 * var1, 41.0 * var3, 7.0 * var9);
            int var15 = blend(1511471, 16112895, var11 * (0.36 + var13 * 0.85));
            var15 = add(var15, 12487167, 0.5 * Math.pow(var5 / 0.183, 9.0));
            var0 = blend(var0, var15, (0.183 - var5) * 400.0);
        }

        if (var7 > 0.222 && var7 < 0.438 && (var5 > 0.181 || var3 < 0.0)) {
            double var17 = (0.72 + 0.14 * Math.sin(460.0 * var7) + 0.1 * Math.cos(740.0 * var7)) * (0.8 + 0.2 * Math.cos(102.0 * var7));
            if (var7 > 0.352 && var7 < 0.367) {
                var17 *= 0.12;
            }

            if (var7 > 0.41) {
                var17 *= 0.42;
            }

            if (var1 > 0.0 && var3 > -0.07) {
                var17 *= 0.45;
            }

            var0 = blend(var0, 16757500, var17 * sat((var7 - 0.222) * 46.0) * sat((0.438 - var7) * 100.0));
        }

        return var0;
    }
}
