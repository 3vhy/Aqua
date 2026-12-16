package dev.aqua.client.cosmetic.character;

import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;

final class Outfit implements CharacterDef {
    private final int id;
    private final int cloth;
    private final int trim;
    private final int hand;
    private final int hair;
    private final int ink;

    Outfit(int var1) {
        this.id = var1;
        this.cloth = var1 == 0 ? -14607771 : (var1 == 1 ? -14870748 : -14804436);
        this.ink = Colors.darken(this.cloth, 0.34F);
        this.trim = var1 == 0 ? -1788846 : (var1 == 1 ? -1208129 : -6792740);
        this.hand = var1 == 0 ? -9285000 : (var1 == 1 ? -11838 : -12962994);
        this.hair = var1 == 1 ? -2329438 : this.cloth;
    }

    @Override
    public void head(Mesh var1, float var2) {
        var1.box(-4.0F, -8.0F, -4.0F, 4.0F, 0.0F, 4.0F, this.hand);
        var1.box(-4.36F, -8.42F, -3.8F, 4.36F, -6.3F, 4.4F, this.hair);
        var1.box(-4.37F, -7.9F, 2.8F, 4.37F, 0.4F, 4.45F, this.hair);
        int var3 = Colors.lerp(-4420875, -267521, 0.75F + 0.22F * (float)Math.sin(var2 * 3.0F));
        if (this.id == 2) {
            var1.box(-4.03F, -8.02F, -4.05F, 4.03F, 0.05F, 4.05F, this.ink);
        }

        for (byte var4 = -1; var4 <= 1; var4 += 2) {
            Mesh var5 = var1.moved(var4 * 3.61F, 0.0F, 0.0F);
            var5.box(-0.8F, -8.0F, -4.32F, 0.8F, 0.5F, 4.2F, this.hair);
            var5.box(-0.62F, -6.4F, -4.48F, 0.62F, this.id == 1 ? 3.7F : 1.0F, -3.5F, this.id == 1 ? this.trim : this.hair);
            if (this.id != 2) {
                Mesh var6 = var1.moved(var4 * 1.95F, -3.55F, 0.0F);
                var6.box(-1.0F, -0.76F, -4.11F, 1.0F, -0.4F, -3.9F, this.ink);
                var6.glow(-1.0F, -0.43F, -4.12F, 1.0F, 0.42F, -3.91F, this.id == 0 ? var3 : -1798);
                if (this.id == 1) {
                    var6.box(-0.5F, -0.43F, -4.16F, 0.5F, 0.54F, -4.0F, -8180903);
                }
            }

            if (this.id == 0) {
                var5.box(-0.44F, -6.2F, -4.53F, 0.44F, -4.99F, -4.0F, this.trim);
                var5.box(-0.5F, -0.02F, -4.55F, 0.5F, 0.9F, -4.0F, this.trim);
                var5.box(-0.86F, -8.08F, -1.55F, 0.86F, 0.2F, -0.9F, this.trim);
            }

            if (this.id == 1) {
                var5.box(-0.88F, -7.7F, 0.4F, 0.88F, 2.2F, 4.43F, -3644523);
                var5.box(-0.92F, -5.55F, -4.46F, 0.92F, -4.97F, -1.38F, -12054);
            }
        }

        var1.box(-4.36F, -8.43F, -4.43F, 4.36F, -6.38F, 4.37F, this.hair);
        if (this.id == 0) {
            var1.box(-2.92F, -6.5F, -4.54F, 2.92F, -5.53F, -3.87F, this.trim);
            var1.box(-1.99F, -7.8F, -4.47F, 1.99F, -6.61F, -4.22F, -13752701);
        } else if (this.id == 1) {
            for (int var7 = 0; var7 < 6; var7++) {
                var1.box(-3 + var7, -7.8F, -4.63F, -2 + var7, -4.63F - var7 * 7 % 4 * 0.43F, -3.8F, var7 % 3 == 0 ? -1143371 : this.hair);
            }

            var1.box(-3.93F, -6.68F, 3.6F, 3.93F, 4.05F, 4.68F, this.hair);
        } else {
            var1.box(-4.52F, -6.23F, -4.59F, 4.52F, -5.16F, 4.58F, this.trim);

            for (int var8 = 0; var8 < 4; var8++) {
                var1.box(var8 - 2, -5.3F + var8 % 2, -4.27F, var8 - 1, -3.8F + var8 % 2, -4.0F, this.trim);
            }

            var1.box(-2.1F, -3.44F, -4.28F, -1.08F, -1.31F, -4.0F, this.trim);
            var1.box(1.11F, -3.94F, -4.28F, 2.12F, -1.91F, -4.0F, this.trim);
            var1.box(-0.28F, -5.84F, 4.0F, 1.14F, 1.87F, 4.75F, this.trim);
        }
    }

    @Override
    public void body(Mesh var1, float var2) {
        var1.box(-4.0F, 0.0F, -2.0F, 4.0F, 12.0F, 2.0F, this.cloth);
        var1.box(-4.08F, 8.7F, -2.13F, 4.08F, 9.86F, 2.13F, this.id == 0 ? -6917382 : this.trim);
        var1.box(-0.7F, 8.64F, -2.23F, 0.7F, 9.97F, -2.0F, this.trim);
        if (this.id == 0) {
            int[] var6;
            for (int var3 : var6 = new int[]{-1, 1}) {
                Mesh var7 = var1.moved(var3 * 2.04F, 0.0F, 0.0F);
                var7.box(-0.38F, 0.0F, -2.16F, 0.38F, 12.0F, -2.0F, this.trim);
                var7.box(-0.43F, 5.0F, -2.2F, 0.45F, 5.72F, -2.0F, -6482);
                var7.box(-0.43F, 10.4F, 2.0F, 0.45F, 11.2F, 2.1F, -7174662);
            }

            var1.box(-1.38F, 0.0F, -2.15F, 1.38F, 1.48F, -2.0F, this.hand);
            var1.box(-0.7F, 1.5F, -2.22F, 0.7F, 2.5F, -2.0F, this.trim);
        } else if (this.id == 1) {
            var1.box(-1.06F, 0.3F, -2.17F, 1.06F, 8.7F, -2.0F, this.trim);
            var1.box(-3.0F, 0.0F, 2.0F, 3.0F, 6.3F, 2.5F, this.hair);
            var1.box(-1.6F, 6.25F, 2.0F, 1.23F, 8.3F, 2.5F, this.trim);
        } else {
            var1.box(-4.2F, -0.3F, -2.37F, 4.2F, 2.21F, 2.34F, this.ink);
            var1.box(-1.61F, 2.1F, -2.24F, -0.81F, 4.1F, -2.0F, -3696808);
        }
    }

    private void arm(Mesh var1, int var2) {
        var1 = var1.moved(var2, 0.0F, 0.0F);
        var1.box(-2.0F, -2.0F, -2.0F, 2.0F, 8.9F, 2.0F, this.cloth);
        var1.box(-2.0F, 8.91F, -2.0F, 2.0F, 10.0F, 2.0F, this.hand);
        if (this.id == 1) {
            for (int var3 = 0; var3 < 3; var3++) {
                var1.box(-2.08F, 3 + var3 * 2, -2.08F, 2.08F, 4 + var3 * 2, 2.08F, -1055249);
            }
        } else if (this.id == 2) {
            for (int var5 = 0; var5 < 4; var5++) {
                var1.box(
                    -2.08F, 4.6F + var5 * 1.35F, -2.08F, 2.08F, 5.95F + var5 * 1.35F, 2.08F, var5 == 0 ? this.trim : (var5 % 2 == 1 ? -12239781 : -13357241)
                );
            }
        } else {
            var1.box(-2.07F, 7.62F, -2.07F, 2.07F, 8.95F, 2.07F, this.trim);
            var1.box(-0.61F, -0.93F, -2.11F, 0.43F, 0.03F, -2.0F, -4480006);
            var1.box(-2.09F, 3.12F, 0.2F, 2.09F, 3.95F, 1.01F, -6517800);
        }
    }

    @Override
    public void rightArm(Mesh var1, float var2) {
        this.arm(var1, -1);
    }

    @Override
    public void leftArm(Mesh var1, float var2) {
        this.arm(var1, 1);
    }

    private void leg(Mesh var1) {
        var1.box(-2.0F, 0.0F, -2.0F, 2.0F, 12.0F, 2.0F, this.ink);
        var1.box(-2.02F, 0.0F, -2.02F, 2.02F, this.id == 0 ? 5.1F : 2.2F, 2.02F, this.cloth);
        var1.box(-2.04F, this.id == 0 ? 4.2F : 8.0F, -2.04F, 2.04F, this.id == 0 ? 5.15F : 9.0F, 2.04F, this.trim);
        var1.box(-2.04F, 9.03F, -2.17F, 2.04F, 11.95F, 2.04F, this.id == 1 ? -860179 : -14672334);
    }

    @Override
    public void rightLeg(Mesh var1, float var2) {
        this.leg(var1);
    }

    @Override
    public void leftLeg(Mesh var1, float var2) {
        this.leg(var1);
    }
}
