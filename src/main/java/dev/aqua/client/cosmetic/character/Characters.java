package dev.aqua.client.cosmetic.character;

import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;

public enum Characters {
    DROPLET("Aqua Droplet", "Mascot", "The Aqua mascot: a cheerful water drop.", new Characters.Droplet()),
    ROBO("Robo", "Characters", "A friendly service robot with a glowing visor.", new Characters.Robo()),
    PENGUIN("Penguin", "Animals", "A round little penguin.", new Characters.Penguin()),
    SEA_DRAGON("Sea Dragon", "Creatures", "A teal dragon with horns, wings and a tail.", new Characters.SeaDragon()),
    GHOST("Ghost", "Creatures", "A floating sheet ghost.", new Characters.Ghost()),
    KNIGHT("Knight", "Characters", "Plate armour with a plumed helmet.", new Characters.Knight()),
    SHARK("Shark", "Animals", "A shark costume, fin and all.", new Characters.Shark()),
    SNOWMAN("Snowman", "Characters", "Three snowballs, a carrot and a top hat.", new Characters.Snowman()),
    BLOB("Blob", "Creatures", "A squishy, glossy little slime with big shiny eyes.", new Characters.Blob()),
    ASTRAL("Astral", "Characters", "Midnight hood, gold piping and glowing eyes.", new Outfit(0)),
    SAKURA("Sakura", "Characters", "Cherry hair and striped sleeves.", new Outfit(1)),
    SHADE("Shade", "Characters", "Dark wraps and a violet headband.", new Outfit(2));

    public final String label;
    public final String group;
    public final String description;
    public final CharacterDef def;

    private Characters(String var3, String var4, String var5, CharacterDef var6) {
        this.label = var3;
        this.group = var4;
        this.description = var5;
        this.def = var6;
    }

    static int lerp(int var0, int var1, float var2) {
        return Colors.lerp(var0, var1, var2);
    }

    static void ball(Mesh var0, float var1, float var2, float var3, float var4, float var5, int var6, int var7) {
        byte var8 = 8;
        float var9 = (var3 - var2) / var8;

        for (int var10 = 0; var10 < var8; var10++) {
            float var11 = (var10 + 0.5F) / var8 * 2.0F - 1.0F;
            float var12 = var5 * (float)Math.sqrt(Math.max(0.05F, 1.0F - var11 * var11));
            var0.box(var1 - var12, var2 + var10 * var9, var4 - var12, var1 + var12, var2 + (var10 + 1) * var9, var4 + var12, var10 > var8 * 0.7F ? var7 : var6);
        }
    }

    static void eye(Mesh var0, float var1, float var2, float var3, float var4, int var5, int var6) {
        var0.box(var1 - var4, var2 - var4, var3 - 0.05F, var1 + var4, var2 + var4, var3 + 0.4F, var5);
        var0.box(var1 - var4 * 0.5F, var2 - var4 * 0.35F, var3 - 0.15F, var1 + var4 * 0.5F, var2 + var4 * 0.75F, var3, var6);
    }

    static final class Blob implements CharacterDef {
        static final int BODY = -13722640;
        static final int DEEP = -14979132;
        static final int SHINE = -2493953;
        static final int WHITE = -1;
        static final int PUPIL = -15720384;
        static final int BLUSH = -28752;

        @Override
        public void root(Mesh var1, float var2) {
            float var3 = (float)Math.sin(var2 * 6.0F) * 0.06F;
            float var4 = 17.0F * (1.0F - var3);
            float var5 = 11.0F * (1.0F + var3 * 0.8F);
            byte var6 = 12;
            float var7 = 24.0F - var4;

            for (int var8 = 0; var8 < var6; var8++) {
                float var9 = (var8 + 0.5F) / var6;
                float var10 = var5 * (float)Math.sqrt(Math.max(0.04F, 1.0F - (1.0F - var9) * (1.0F - var9)));
                float var11 = var7 + var8 * var4 / var6;
                float var12 = var7 + (var8 + 1) * var4 / var6;
                var1.box(-var10, var11, -var10 * 0.92F, var10, var12, var10 * 0.92F, var8 > var6 - 3 ? -14979132 : -13722640);
            }

            var1.glow(-6.5F, var7 + 2.5F, -8.9F, -4.0F, var7 + 4.0F, -8.6F, -2493953);
            var1.glow(-7.5F, var7 + 5.0F, -9.5F, -6.3F, var7 + 6.2F, -9.2F, -2493953);
            float var13 = var7 + var4 * 0.48F;

            for (byte var14 = -1; var14 <= 1; var14 += 2) {
                float var15 = var14 * 3.6F;
                var1.box(var15 - 1.9F, var13 - 2.4F, -10.25F, var15 + 1.9F, var13 + 2.4F, -9.8F, -15720384);
                var1.glow(var15 - 1.3F + var14 * 0.2F, var13 - 1.9F, -10.35F, var15 - 0.2F + var14 * 0.2F, var13 - 0.8F, -10.25F, -1);
                var1.glow(var15 + 0.6F, var13 + 0.8F, -10.35F, var15 + 1.1F, var13 + 1.3F, -10.25F, -1);
                var1.box(var15 + var14 * 1.6F - 1.4F, var13 + 2.8F, -10.0F, var15 + var14 * 1.6F + 1.4F, var13 + 3.8F, -9.7F, -28752);
            }

            var1.box(-1.1F, var13 + 3.2F, -10.15F, 1.1F, var13 + 4.4F, -9.9F, -8773830);
        }

        @Override
        public float bob(float var1) {
            return -Math.abs((float)Math.sin(var1 * 3.0F)) * 1.2F;
        }
    }

    static final class Droplet implements CharacterDef {
        static final int TOP = -5704705;
        static final int MID = -11351832;
        static final int LOW = -14776640;

        @Override
        public void head(Mesh var1, float var2) {
            float[][] var6;
            for (float[] var3 : var6 = new float[][]{
                {-12.5F, -11.0F, 1.0F},
                {-11.0F, -9.5F, 2.0F},
                {-9.5F, -8.0F, 3.0F},
                {-8.0F, -6.5F, 4.2F},
                {-6.5F, -5.0F, 5.2F},
                {-5.0F, -3.0F, 6.0F},
                {-3.0F, 3.0F, 6.6F},
                {3.0F, 6.0F, 6.2F},
                {6.0F, 8.0F, 5.2F},
                {8.0F, 9.0F, 3.8F}
            }) {
                float var7 = (var3[0] + 12.5F) / 21.5F;
                int var8 = var7 < 0.5F ? Characters.lerp(-5704705, -11351832, var7 * 2.0F) : Characters.lerp(-11351832, -14776640, (var7 - 0.5F) * 2.0F);
                var1.box(-var3[2], var3[0], -var3[2], var3[2], var3[1], var3[2], var8);
            }

            var1.box(-4.5F, -4.5F, -6.2F, -2.5F, -1.5F, -5.9F, -1);
            Characters.eye(var1, -2.4F, 0.0F, -6.65F, 1.4F, -1, -16049628);
            Characters.eye(var1, 2.4F, 0.0F, -6.65F, 1.4F, -1, -16049628);
            var1.box(-1.5F, 3.0F, -6.75F, 1.5F, 3.8F, -6.55F, -16049628);
        }

        @Override
        public void rightArm(Mesh var1, float var2) {
            var1.box(-2.5F, 1.0F, -1.2F, -0.1F, 7.0F, 1.2F, -11351832);
            var1.box(-2.8F, 6.5F, -1.5F, 0.2F, 8.5F, 1.5F, -5704705);
        }

        @Override
        public void leftArm(Mesh var1, float var2) {
            var1.box(0.1F, 1.0F, -1.2F, 2.5F, 7.0F, 1.2F, -11351832);
            var1.box(-0.2F, 6.5F, -1.5F, 2.8F, 8.5F, 1.5F, -5704705);
        }

        @Override
        public void rightLeg(Mesh var1, float var2) {
            var1.box(-1.6F, -2.0F, -1.6F, 1.6F, 10.0F, 1.6F, -14776640);
            var1.box(-2.2F, 10.0F, -3.2F, 2.2F, 12.0F, 2.2F, -15309681);
        }

        @Override
        public void leftLeg(Mesh var1, float var2) {
            this.rightLeg(var1, var2);
        }
    }

    static final class Ghost implements CharacterDef {
        static final int SHEET = -1051400;
        static final int SHADOW = -3550244;
        static final int FACE = -14670290;

        @Override
        public float bob(float var1) {
            return -3.0F + (float)Math.sin(var1 * 2.2F) * 1.5F;
        }

        @Override
        public void head(Mesh var1, float var2) {
            var1.box(-5.0F, -9.0F, -5.0F, 5.0F, 0.5F, 5.0F, -1051400);
            var1.box(-3.0F, -6.0F, -5.15F, -1.0F, -3.0F, -5.0F, -14670290);
            var1.box(1.0F, -6.0F, -5.15F, 3.0F, -3.0F, -5.0F, -14670290);
            var1.box(-1.2F, -2.0F, -5.15F, 1.2F, -0.6F, -5.0F, -14670290);
        }

        @Override
        public void body(Mesh var1, float var2) {
            var1.box(-6.0F, 0.0F, -5.5F, 6.0F, 15.0F, 5.5F, -1051400);

            for (int var3 = 0; var3 < 6; var3++) {
                float var4 = -6.0F + var3 * 2.0F;
                float var5 = (float)Math.sin(var2 * 3.0F + var3 * 1.2F) * 1.0F + (var3 % 2 == 0 ? 2.5F : 1.0F);
                var1.box(var4, 15.0F, -5.5F, var4 + 2.0F, 15.0F + var5, 5.5F, var3 % 2 == 0 ? -1051400 : -3550244);
            }
        }

        @Override
        public void rightArm(Mesh var1, float var2) {
            var1.box(-2.4F, -1.0F, -2.0F, 0.6F, 6.0F, 2.0F, -1051400);
        }

        @Override
        public void leftArm(Mesh var1, float var2) {
            var1.box(-0.6F, -1.0F, -2.0F, 2.4F, 6.0F, 2.0F, -1051400);
        }
    }

    static final class Knight implements CharacterDef {
        static final int STEEL = -3945259;
        static final int DARK = -10919059;
        static final int PLUME = -2079154;
        static final int TABARD = -13987900;
        static final int GOLD = -1588390;

        @Override
        public void head(Mesh var1, float var2) {
            var1.box(-4.6F, -8.8F, -4.6F, 4.6F, 0.4F, 4.6F, -3945259);
            var1.box(-3.6F, -5.6F, -4.8F, 3.6F, -4.6F, -4.6F, -15394530);
            var1.box(-0.5F, -4.6F, -4.8F, 0.5F, -1.0F, -4.6F, -10919059);
            var1.box(-0.8F, -12.0F, -2.0F, 0.8F, -8.8F, 5.0F, -2079154);
            var1.box(-0.8F, -10.0F, 5.0F, 0.8F, -6.0F, 6.5F, -2079154);
        }

        @Override
        public void body(Mesh var1, float var2) {
            var1.box(-4.4F, 0.0F, -2.4F, 4.4F, 12.0F, 2.4F, -3945259);
            var1.box(-3.2F, 1.0F, -2.6F, 3.2F, 13.5F, -2.4F, -13987900);
            var1.box(-1.6F, 5.0F, -2.7F, 1.6F, 8.0F, -2.6F, -1588390);
            var1.box(-1.0F, 3.6F, -2.7F, 1.0F, 5.0F, -2.6F, -1588390);
            var1.box(-0.4F, 2.6F, -2.7F, 0.4F, 3.6F, -2.6F, -1588390);
            var1.box(-4.6F, 10.0F, -2.6F, 4.6F, 11.0F, 2.6F, -9745874);
        }

        @Override
        public void rightArm(Mesh var1, float var2) {
            var1.box(-3.8F, -2.6F, -2.6F, 1.2F, 1.6F, 2.6F, -3945259);
            var1.box(-3.0F, 1.6F, -2.0F, 1.0F, 8.0F, 2.0F, -10919059);
            var1.box(-3.4F, 8.0F, -2.3F, 1.4F, 10.5F, 2.3F, -3945259);
        }

        @Override
        public void leftArm(Mesh var1, float var2) {
            var1.box(-1.2F, -2.6F, -2.6F, 3.8F, 1.6F, 2.6F, -3945259);
            var1.box(-1.0F, 1.6F, -2.0F, 3.0F, 8.0F, 2.0F, -10919059);
            var1.box(-1.4F, 8.0F, -2.3F, 3.4F, 10.5F, 2.3F, -3945259);
        }

        @Override
        public void rightLeg(Mesh var1, float var2) {
            var1.box(-2.1F, 0.0F, -2.1F, 2.1F, 12.0F, 2.1F, -3945259);
            var1.box(-2.3F, 5.0F, -2.4F, 2.3F, 6.5F, 2.3F, -10919059);
            var1.box(-2.4F, 10.5F, -3.4F, 2.4F, 12.0F, 2.4F, -10919059);
        }

        @Override
        public void leftLeg(Mesh var1, float var2) {
            this.rightLeg(var1, var2);
        }
    }

    static final class Penguin implements CharacterDef {
        static final int BLACK = -14802133;
        static final int WHITE = -789001;
        static final int ORANGE = -679365;

        @Override
        public void head(Mesh var1, float var2) {
            var1.box(-4.5F, -8.5F, -4.2F, 4.5F, 0.5F, 4.2F, -14802133);
            var1.box(-3.6F, -6.5F, -4.35F, 3.6F, -0.5F, -4.2F, -789001);
            Characters.eye(var1, -1.8F, -4.2F, -4.45F, 0.9F, -789001, -14802133);
            Characters.eye(var1, 1.8F, -4.2F, -4.45F, 0.9F, -789001, -14802133);
            var1.box(-1.4F, -3.0F, -7.0F, 1.4F, -1.4F, -4.3F, -679365);
        }

        @Override
        public void body(Mesh var1, float var2) {
            var1.box(-6.0F, -0.5F, -4.0F, 6.0F, 13.5F, 4.2F, -14802133);
            var1.box(-4.5F, 1.0F, -4.15F, 4.5F, 13.0F, -4.0F, -789001);
            var1.box(-1.5F, 12.5F, 4.2F, 1.5F, 14.5F, 6.0F, -14802133);
        }

        @Override
        public void rightArm(Mesh var1, float var2) {
            var1.box(-1.6F, -0.5F, -2.2F, -0.4F, 10.0F, 2.2F, -14802133);
        }

        @Override
        public void leftArm(Mesh var1, float var2) {
            var1.box(0.4F, -0.5F, -2.2F, 1.6F, 10.0F, 2.2F, -14802133);
        }

        @Override
        public void rightLeg(Mesh var1, float var2) {
            var1.box(-1.4F, 1.0F, -1.4F, 1.4F, 10.5F, 1.4F, -14802133);
            var1.box(-2.4F, 10.8F, -4.6F, 2.4F, 12.0F, 1.2F, -679365);
        }

        @Override
        public void leftLeg(Mesh var1, float var2) {
            this.rightLeg(var1, var2);
        }
    }

    static final class Robo implements CharacterDef {
        static final int METAL = -5984326;
        static final int DARK = -10787214;
        static final int VISOR = -11344654;

        @Override
        public void head(Mesh var1, float var2) {
            var1.box(-4.5F, -9.0F, -4.5F, 4.5F, 0.0F, 4.5F, -5984326);
            var1.glow(-3.6F, -6.2F, -4.7F, 3.6F, -3.3F, -4.5F, -11344654);
            var1.box(-0.4F, -12.0F, -0.4F, 0.4F, -9.0F, 0.4F, -10787214);
            boolean var3 = (int)(var2 * 2.0F) % 2 == 0;
            var1.glow(-1.0F, -13.6F, -1.0F, 1.0F, -11.6F, 1.0F, var3 ? -41892 : -7722454);
            var1.box(-5.5F, -6.0F, -1.5F, -4.5F, -3.0F, 1.5F, -10787214);
            var1.box(4.5F, -6.0F, -1.5F, 5.5F, -3.0F, 1.5F, -10787214);
            var1.box(-2.0F, -2.0F, -4.6F, 2.0F, -1.4F, -4.5F, -10787214);
        }

        @Override
        public void body(Mesh var1, float var2) {
            var1.box(-5.0F, 0.0F, -3.0F, 5.0F, 12.0F, 3.0F, -10787214);
            var1.box(-3.5F, 2.5F, -3.15F, 3.5F, 7.5F, -3.0F, -5984326);

            for (int var3 = 0; var3 < 3; var3++) {
                boolean var4 = ((int)(var2 * 3.0F) + var3) % 3 == 0;
                var1.glow(-2.5F + var3 * 2, 4.0F, -3.3F, -1.5F + var3 * 2, 5.0F, -3.1F, var4 ? -11344654 : -13870496);
            }

            var1.box(-4.5F, 10.0F, -3.2F, 4.5F, 11.0F, 3.2F, -12432555);
        }

        @Override
        public void rightArm(Mesh var1, float var2) {
            var1.box(-3.4F, -2.0F, -2.0F, 0.6F, 2.0F, 2.0F, -5984326);
            var1.box(-2.8F, 2.0F, -1.4F, 0.0F, 8.0F, 1.4F, -10787214);
            var1.box(-3.2F, 8.0F, -1.8F, 0.4F, 10.5F, 1.8F, -5984326);
        }

        @Override
        public void leftArm(Mesh var1, float var2) {
            var1.box(-0.6F, -2.0F, -2.0F, 3.4F, 2.0F, 2.0F, -5984326);
            var1.box(0.0F, 2.0F, -1.4F, 2.8F, 8.0F, 1.4F, -10787214);
            var1.box(-0.4F, 8.0F, -1.8F, 3.2F, 10.5F, 1.8F, -5984326);
        }

        @Override
        public void rightLeg(Mesh var1, float var2) {
            var1.box(-1.8F, 0.0F, -1.8F, 1.8F, 9.0F, 1.8F, -5984326);
            var1.box(-2.3F, 9.0F, -3.6F, 2.3F, 12.0F, 2.3F, -10787214);
        }

        @Override
        public void leftLeg(Mesh var1, float var2) {
            this.rightLeg(var1, var2);
        }
    }

    static final class SeaDragon implements CharacterDef {
        static final int SCALE = -13913181;
        static final int DEEP = -14909562;
        static final int BELLY = -2624800;
        static final int HORN = -989490;
        static final int WING = -11086106;

        @Override
        public void head(Mesh var1, float var2) {
            var1.box(-4.0F, -8.0F, -4.0F, 4.0F, 0.0F, 4.0F, -13913181);
            var1.box(-3.0F, -5.0F, -9.0F, 3.0F, -1.0F, -4.0F, -13913181);
            var1.box(-2.6F, -1.4F, -8.6F, 2.6F, -0.2F, -4.0F, -2624800);
            var1.box(-2.0F, -5.6F, -8.5F, -1.0F, -4.8F, -7.5F, -14909562);
            var1.box(1.0F, -5.6F, -8.5F, 2.0F, -4.8F, -7.5F, -14909562);
            var1.glow(-3.6F, -6.5F, -4.15F, -1.8F, -5.0F, -4.0F, -10166);
            var1.glow(1.8F, -6.5F, -4.15F, 3.6F, -5.0F, -4.0F, -10166);
            var1.box(-3.2F, -11.0F, 0.5F, -2.0F, -8.0F, 2.0F, -989490);
            var1.box(2.0F, -11.0F, 0.5F, 3.2F, -8.0F, 2.0F, -989490);
            var1.box(-0.6F, -9.0F, 2.0F, 0.6F, -7.5F, 5.0F, -14909562);
        }

        @Override
        public void body(Mesh var1, float var2) {
            var1.box(-5.0F, 0.0F, -3.0F, 5.0F, 12.0F, 4.0F, -13913181);
            var1.box(-3.5F, 1.0F, -3.15F, 3.5F, 11.0F, -3.0F, -2624800);

            for (int var3 = 0; var3 < 4; var3++) {
                var1.box(-0.6F, 1.0F + var3 * 3.0F, 4.0F, 0.6F, 2.4F + var3 * 3.0F, 5.6F, -14909562);
            }

            float var10 = (float)Math.sin(var2 * 2.4F) * 2.5F;

            for (byte var4 = -1; var4 <= 1; var4 += 2) {
                float var5 = var4 * 2.5F;
                float var6 = var4 * 15.0F;
                float var7 = 10.0F + var10;
                var1.quad(var5, 1.0F, 4.0F, var6, -6.0F, var7, var6 * 0.8F, 6.0F, var7 - 1.0F, var5, 8.0F, 4.0F, -11086106, 0.9F);
                var1.quad(var5, 0.4F, 4.05F, var6, -6.6F, var7 + 0.05F, var6, -5.6F, var7 + 0.05F, var5, 1.4F, 4.05F, -14909562, 0.9F);
            }

            float var11 = (float)Math.sin(var2 * 1.8F) * 1.5F;

            for (int var12 = 0; var12 < 6; var12++) {
                float var13 = 3.2F - var12 * 0.45F;
                float var14 = 9.0F + var12 * 1.4F;
                float var8 = 4.0F + var12 * 2.4F;
                float var9 = var11 * var12 / 5.0F;
                var1.box(var9 - var13, var14, var8, var9 + var13, var14 + 2.2F, var8 + 2.6F, var12 % 2 == 0 ? -13913181 : -14909562);
            }
        }

        @Override
        public void rightArm(Mesh var1, float var2) {
            var1.box(-3.2F, -2.0F, -2.0F, 0.8F, 9.0F, 2.0F, -13913181);
            var1.box(-3.0F, 9.0F, -2.6F, 0.6F, 10.5F, 1.0F, -989490);
        }

        @Override
        public void leftArm(Mesh var1, float var2) {
            var1.box(-0.8F, -2.0F, -2.0F, 3.2F, 9.0F, 2.0F, -13913181);
            var1.box(-0.6F, 9.0F, -2.6F, 3.0F, 10.5F, 1.0F, -989490);
        }

        @Override
        public void rightLeg(Mesh var1, float var2) {
            var1.box(-2.4F, 0.0F, -2.4F, 2.4F, 10.0F, 2.4F, -13913181);
            var1.box(-2.6F, 10.0F, -4.4F, 2.6F, 12.0F, 2.4F, -14909562);
        }

        @Override
        public void leftLeg(Mesh var1, float var2) {
            this.rightLeg(var1, var2);
        }
    }

    static final class Shark implements CharacterDef {
        static final int SKIN = -9465688;
        static final int BELLY = -920330;
        static final int DARK = -12626842;
        static final int FACE = -3765666;

        @Override
        public void head(Mesh var1, float var2) {
            var1.box(-5.0F, -9.5F, -5.0F, 5.0F, 0.5F, 5.0F, -9465688);
            var1.box(-4.6F, -9.5F, -8.5F, 4.6F, -5.2F, -5.0F, -9465688);
            var1.box(-4.6F, -5.4F, -8.5F, 4.6F, -5.2F, -5.0F, -920330);
            var1.box(-4.4F, -1.2F, -7.5F, 4.4F, 0.5F, -5.0F, -920330);

            for (int var3 = 0; var3 < 7; var3++) {
                float var4 = -4.0F + var3 * 1.25F;
                var1.tri(var4, -5.2F, -8.55F, var4 + 1.1F, -5.2F, -8.55F, var4 + 0.55F, -4.1F, -8.55F, -1, 1.0F);
                var1.tri(var4, -1.2F, -7.55F, var4 + 1.1F, -1.2F, -7.55F, var4 + 0.55F, -2.2F, -7.55F, -1, 1.0F);
            }

            var1.box(-3.6F, -5.2F, -5.1F, 3.6F, -1.2F, -5.0F, -3765666);
            var1.box(-2.4F, -4.0F, -5.2F, -1.2F, -3.0F, -5.1F, -13951462);
            var1.box(1.2F, -4.0F, -5.2F, 2.4F, -3.0F, -5.1F, -13951462);
            var1.box(-4.75F, -8.0F, -7.6F, -4.55F, -6.8F, -6.4F, -15920616);
            var1.box(4.55F, -8.0F, -7.6F, 4.75F, -6.8F, -6.4F, -15920616);

            for (int var5 = 0; var5 < 5; var5++) {
                float var6 = 5.0F - var5;
                var1.box(-0.6F, -9.5F - var6, -1.5F + var5 * 1.2F, 0.6F, -9.5F, -0.3F + var5 * 1.2F, -12626842);
            }
        }

        @Override
        public void body(Mesh var1, float var2) {
            var1.box(-4.5F, 0.0F, -2.5F, 4.5F, 12.0F, 2.5F, -9465688);
            var1.box(-3.0F, 1.0F, -2.65F, 3.0F, 11.5F, -2.5F, -920330);
            float var3 = (float)Math.sin(var2 * 3.0F) * 1.2F;
            var1.box(-1.5F + var3, 9.0F, 2.5F, 1.5F + var3, 12.0F, 6.0F, -9465688);
            var1.box(-0.6F + var3, 6.0F, 5.0F, 0.6F + var3, 15.0F, 7.0F, -12626842);
        }

        @Override
        public void rightArm(Mesh var1, float var2) {
            var1.box(-3.0F, -2.0F, -2.0F, 1.0F, 10.0F, 2.0F, -9465688);
            var1.box(-3.6F, 3.0F, 0.0F, -3.0F, 7.0F, 3.5F, -12626842);
        }

        @Override
        public void leftArm(Mesh var1, float var2) {
            var1.box(-1.0F, -2.0F, -2.0F, 3.0F, 10.0F, 2.0F, -9465688);
            var1.box(3.0F, 3.0F, 0.0F, 3.6F, 7.0F, 3.5F, -12626842);
        }

        @Override
        public void rightLeg(Mesh var1, float var2) {
            var1.box(-2.0F, 0.0F, -2.0F, 2.0F, 12.0F, 2.0F, -9465688);
            var1.box(-2.2F, 10.5F, -3.0F, 2.2F, 12.0F, 2.2F, -920330);
        }

        @Override
        public void leftLeg(Mesh var1, float var2) {
            this.rightLeg(var1, var2);
        }
    }

    static final class Snowman implements CharacterDef {
        static final int SNOW = -722693;
        static final int SHADE = -2300178;
        static final int COAL = -15066081;
        static final int CARROT = -1013205;
        static final int STICK = -9745874;
        static final int SCARF = -2079154;

        @Override
        public void head(Mesh var1, float var2) {
            Characters.ball(var1, 0.0F, -8.0F, 0.0F, 0.0F, 4.4F, -722693, -2300178);
            var1.box(-2.4F, -5.4F, -4.6F, -1.2F, -4.2F, -4.3F, -15066081);
            var1.box(1.2F, -5.4F, -4.6F, 2.4F, -4.2F, -4.3F, -15066081);
            var1.box(-0.6F, -3.8F, -8.0F, 0.6F, -2.6F, -4.0F, -1013205);

            for (int var3 = 0; var3 < 5; var3++) {
                var1.box(
                    -2.5F + var3 * 1.2F,
                    -1.6F + (var3 != 0 && var3 != 4 ? 0.0F : -0.6F),
                    -4.2F,
                    -1.9F + var3 * 1.2F,
                    -1.0F + (var3 != 0 && var3 != 4 ? 0.0F : -0.6F),
                    -4.0F,
                    -15066081
                );
            }

            var1.box(-5.0F, -8.6F, -5.0F, 5.0F, -8.0F, 5.0F, -15066081);
            var1.box(-3.5F, -14.0F, -3.5F, 3.5F, -8.6F, 3.5F, -15066081);
            var1.box(-3.6F, -10.0F, -3.6F, 3.6F, -9.0F, 3.6F, -2079154);
        }

        @Override
        public void body(Mesh var1, float var2) {
            var1.box(-4.6F, 0.0F, -4.6F, 4.6F, 1.6F, 4.6F, -2079154);
            var1.box(2.0F, 1.0F, -4.8F, 3.6F, 6.0F, -4.4F, -2079154);
            Characters.ball(var1, 0.0F, 0.5F, 10.5F, 0.0F, 5.4F, -722693, -2300178);

            for (int var3 = 0; var3 < 3; var3++) {
                var1.box(-0.6F, 3.0F + var3 * 2.2F, -5.6F, 0.6F, 4.0F + var3 * 2.2F, -5.2F, -15066081);
            }
        }

        @Override
        public void root(Mesh var1, float var2) {
            Characters.ball(var1, 0.0F, 9.5F, 24.0F, 0.0F, 7.2F, -722693, -2300178);
        }

        @Override
        public void rightArm(Mesh var1, float var2) {
            var1.box(-1.5F, 1.0F, -0.4F, -0.7F, 11.0F, 0.4F, -9745874);
            var1.box(-3.0F, 8.0F, -0.3F, -1.4F, 8.8F, 0.3F, -9745874);
        }

        @Override
        public void leftArm(Mesh var1, float var2) {
            var1.box(0.7F, 1.0F, -0.4F, 1.5F, 11.0F, 0.4F, -9745874);
            var1.box(1.4F, 8.0F, -0.3F, 3.0F, 8.8F, 0.3F, -9745874);
        }
    }
}
