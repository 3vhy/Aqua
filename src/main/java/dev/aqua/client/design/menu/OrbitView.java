package dev.aqua.client.design.menu;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

final class OrbitView {
    static final Identifier EMBLEM = Identifier.of("aqua", "textures/gui/emblem.png");
    static final Identifier WORD = Identifier.of("aqua", "textures/gui/word.png");
    private static final Tab[] TABS = Tab.values();
    private static final int N = TABS.length;
    private final MenuScreen menu;
    private final Spring rot = new Spring(1.0F, Motion.BOUNCY);
    private final Spring[] captions = new Spring[N];
    private final Spring[] hovers = new Spring[N];
    private final int[] order = new int[N];
    private final float[] px = new float[N];
    private final float[] py = new float[N];
    private final float[] depth = new float[N];
    private final float[] sizes = new float[N];
    private int target;
    private int pressed = -1;
    private boolean dragging;
    private boolean moved;
    private float startX;
    private float startR;
    static final float tilt = (float)Math.toRadians(-9.03);
    static final float co = (float)Math.cos(tilt);
    static final float si = (float)Math.sin(tilt);

    OrbitView(MenuScreen var1, Tab var2) {
        this.menu = var1;
        this.target = var2.ordinal();
        this.rot.snap(this.target);

        for (int var3 = 0; var3 < N; var3++) {
            this.captions[var3] = new Spring(Motion.FADE);
            this.hovers[var3] = new Spring(Motion.SNAPPY);
        }
    }

    Tab selected() {
        return TABS[Math.floorMod(this.target, N)];
    }

    void turn(int var1) {
        this.target += var1;
        UiSounds.click(var1 > 0 ? 1.05F : 0.95F);
    }

    void turnTo(Tab var1) {
        int var2 = var1.ordinal() - Math.floorMod(this.target, N);
        if (var2 > N / 2) {
            var2 -= N;
        }

        if (var2 < -N / 2) {
            var2 += N;
        }

        this.target += var2;
    }

    void snapTo(Tab var1) {
        this.turnTo(var1);
        this.rot.snap(this.target);
    }

    boolean settled() {
        return this.rot.settled() && !this.dragging;
    }

    int targetIndex() {
        return this.target;
    }

    static void word(DrawContext var0, float var1, float var2, float var3, float var4) {
        R2D.texture(var0, WORD, var1 - 32.0F * var3, var2 - 4.5F * var3, 64.0F * var3, 9.0F * var3, Colors.withAlpha(16184575, var4));
    }

    static float topWord(Type var0, DrawContext var1, String var2, float var3, float var4, int var5) {
        word(var1, var3 + 47.0F, var4, 1.48F, (var5 >>> 24) / 255.0F);
        return 94.72F;
    }

    private void search(Gui var1, float var2, float var3, float var4) {
        DrawContext var5 = var1.ctx;
        boolean var6 = var2 < 490.0F;
        float var7 = (var6 ? 26 : 84) * var3;
        float var8 = var2 - var7 - 31.0F * var3;
        float var9 = 15.0F * var3;
        float var10 = 25.0F * var3;
        float var11 = var9 + var10 * 0.5F;
        boolean var12 = var1.hover(var8, var9, var7, var10);
        Paint.glassButton(var5, var8, var9, var7, var10, var1.hoverFade("orbit.search", var12), var4);
        Paint.icon(var5, Icon.SEARCH, var8 + 8.3F * var3, var11 - 4.9F * var3, 9.8F * var3, Colors.withAlpha(13419739, 0.94F * var4));
        if (!var6) {
            R2D.textMid(var5, "Search", var8 + 25.5F * var3, var11, 9.05F * var3, AquaFont.Weight.MEDIUM, Colors.withAlpha(13552351, 0.93F * var4));
            Paint.fill(var5, var8 + 62.0F * var3, var11 - 7.0F * var3, 14.0F * var3, 14.0F * var3, 4.0F * var3, Colors.withAlpha(16777215, 0.074F * var4));
            R2D.textCentered(var5, "/", var8 + 69.0F * var3, var11, 8.0F * var3, AquaFont.Weight.MEDIUM, Colors.withAlpha(11052211, 0.83F * var4));
        }

        if (var1.click(var8, var9, var7, var10)) {
            UiSounds.click(1.0F);
            this.menu.search("");
        }
    }

    static float scale(float var0, float var1) {
        return Math.min(var0 / 590.0F, var1 / 394.0F);
    }

    static float centerY(float var0, float var1) {
        return var1 * 0.43909F;
    }

    static float radius(float var0, float var1) {
        return Math.min(var0 * 0.357F, 216.7F * scale(var0, var1));
    }

    static float pointX(float var0, float var1, float var2) {
        return var0 + var1 * co - var2 * si;
    }

    static float pointY(float var0, float var1, float var2) {
        return var0 + var1 * si + var2 * co;
    }

    static float diameter(float var0, float var1, float var2) {
        return (19.0F + 24.0F * var0 + 3.4F * var1) * var2;
    }

    static float titleY(float var0, float var1) {
        return var0 + 122.8F * var1;
    }

    void frame(Gui var1, float var2, float var3, float var4, float var5) {
        DrawContext var6 = var1.ctx;
        float var7 = scale(var2, var3);
        float var8 = var2 * 0.5F;
        float var9 = centerY(var2, var3);
        float var10 = radius(var2, var3);
        float var11 = 65.45F * var7;
        float var12 = Math.max(var7, Math.min(1.45F, var2 / 430.0F));
        word(var6, var8, 25.1F * var12, var12, var4);
        this.search(var1, var2, var12, var4);
        var1.translate(0.0F, -30.0F * var5);
        float var13 = var1.scrollIn(0.0F, 0.0F, var2, var3);
        if (var13 != 0.0F && !this.dragging) {
            this.turn(var13 < 0.0F ? 1 : -1);
        }

        boolean var14 = var1.clicked && var1.hover(0.0F, var9 - 114.0F * var7, var2, 230.0F * var7);
        if (var14) {
            this.dragging = true;
            this.startX = var1.mx;
            this.startR = this.rot.get();
            this.moved = false;
            this.pressed = -1;
        }

        if (this.dragging && var1.down && !var1.blocked && Math.abs(var1.mx - this.startX) > 2.5F * var7) {
            this.moved = true;
        }

        if (this.dragging && this.moved && !var1.blocked) {
            this.rot.snap(this.startR + (var1.mx - this.startX) / (var10 * 0.7071F));
        }

        if (this.dragging && (var1.released || !var1.down || var1.blocked)) {
            this.dragging = false;
            if (this.moved) {
                this.target = Math.round(this.rot.target());
            }
        }

        if (!this.dragging) {
            this.rot.target(this.target);
        }

        float var15 = this.rot.get();
        int var16 = Math.floorMod(Math.round(var15), N);
        float var17 = Math.max(0.0F, 1.0F - Math.abs(var15 - Math.round(var15)) * 2.0F);
        int var18 = 0;

        while (var18 < N) {
            double var19 = (var18 - var15) * 2.0F * Math.PI / N + (Math.PI / 2);
            float var21 = var10 * (float)Math.cos(var19);
            float var22 = var11 * (float)Math.sin(var19);
            this.px[var18] = pointX(var8, var21, var22);
            this.py[var18] = pointY(var9, var21, var22);
            this.depth[var18] = 0.5F + 0.5F * (float)Math.sin(var19);
            this.sizes[var18] = diameter(this.depth[var18], var16 == var18 ? var17 : 0.0F, var7);

            int var23;
            for (var23 = var18; var23 > 0 && this.depth[this.order[var23 - 1]] > this.depth[var18]; var23--) {
                this.order[var23] = this.order[var23 - 1];
            }

            this.order[var23] = var18++;
        }

        var18 = -1;

        for (int var26 = N - 1; var26 >= 0; var26--) {
            int var20 = this.order[var26];
            float var29 = this.sizes[var20] * 0.53F;
            float var32 = var1.mx - this.px[var20];
            float var35 = var1.my - this.py[var20];
            if (!this.moved
                && var32 * var32 + var35 * var35 <= var29 * var29
                && var1.hover(this.px[var20] - var29, this.py[var20] - var29, var29 * 2.0F, var29 * 2.0F)) {
                var18 = var20;
                break;
            }
        }

        if (var14) {
            this.pressed = var18;
        }

        if (var1.released || !var1.down && this.moved) {
            if (!this.moved && var18 >= 0 && this.pressed == var18 && !var1.blocked) {
                if (var18 == var16 && Math.abs(var15 - this.target) < 0.3F) {
                    this.menu.openTab(TABS[var18]);
                } else {
                    this.turnTo(TABS[var18]);
                    UiSounds.click(1.05F);
                }
            }

            this.moved = false;
            this.pressed = -1;
        }

        Matrix3x2fStack var27 = var6.getMatrices();
        var27.pushMatrix();
        var27.translate(var8, var9);
        var27.rotate(tilt);
        Paint.ringGlow(
            var6,
            0.0F,
            0.0F,
            var10,
            var11,
            1.35F * var7,
            5.0F * var7,
            0.018F,
            Colors.withAlpha(8257791, 0.045F * var4),
            Colors.withAlpha(14680319, 0.091F * var4)
        );
        Paint.ring(var6, 0.0F, 0.0F, var10, var11, 1.15F * var7, 0.018F, Colors.withAlpha(8063483, 0.32F * var4), Colors.withAlpha(14418155, 0.52F * var4));
        var27.popMatrix();
        boolean var28 = false;

        for (int var30 = 0; var30 < N; var30++) {
            int var33 = this.order[var30];
            if (!var28 && this.depth[var33] > 0.52F) {
                float var36 = Motion.reduced() ? 0.0F : 1.05F * var7 * (float)Math.sin(System.nanoTime() % 6000000000L * Math.PI / 3.0E9);
                Paint.radial(var6, var8, var9 - 10.0F * var7, 67.0F * var7, Colors.withAlpha(11206911, 0.19F * var4));
                R2D.texture(var6, EMBLEM, var8 - 57.3F * var7, var9 - 57.5F * var7 + var36, 114.6F * var7, 101.4F * var7, Colors.withAlpha(16313855, var4));
                var28 = true;
            }

            float var37 = this.captions[var33].target(var33 != var16 && this.depth[var33] > 0.65F).get01();
            float var24 = this.hovers[var33].target(var18 == var33).get01();
            node(
                var6,
                TABS[var33],
                this.px[var33],
                this.py[var33],
                this.sizes[var33],
                this.depth[var33],
                var33 == var16 ? var17 : 0.0F,
                var24,
                var37,
                var7,
                var4
            );
        }

        Tab var31 = TABS[var16];
        R2D.textCentered(var6, var31.label, var8, titleY(var9, var7), 21.3F * var7, AquaFont.Weight.BOLD, Colors.withAlpha(16777215, var4));
        R2D.textCentered(var6, var31.tagline, var8, var9 + 144.7F * var7, 9.2F * var7, AquaFont.Weight.REGULAR, Colors.withAlpha(13289172, 0.93F * var4));
        var1.untranslate();
        String var34 = "Scroll or drag to turn  ·  Enter to open  ·  Type to search";
        R2D.textCentered(var6, var34, var8, var3 - 17.6F * var12, 7.25F * var12, AquaFont.Weight.REGULAR, Colors.withAlpha(11249336, 0.79F * var4));
    }

    private static void node(
        DrawContext var0, Tab var1, float var2, float var3, float var4, float var5, float var6, float var7, float var8, float var9, float var10
    ) {
        float var11 = (0.29F + 0.51F * var5) * var10;
        float var12 = var4 * (0.5F + 0.027F * var7);
        if (var6 < 0.999F) {
            float var13 = var11 * (1.0F - var6);
            Paint.shadow(var0, var2 - var12, var3 - var12, 2.0F * var12, 2.0F * var12, var12, 6.0F * var9, var9, 0.26F * var13);
            Paint.gradientV(
                var0,
                var2 - var12,
                var3 - var12,
                2.0F * var12,
                2.0F * var12,
                var12,
                Colors.withAlpha(3353930, (0.62F + 0.23F * var7) * var13),
                Colors.withAlpha(1117726, 0.87F * var13)
            );
            Paint.border(
                var0, var2 - var12, var3 - var12, 2.0F * var12, 2.0F * var12, var12, 0.62F * var9, Colors.withAlpha(13025759, (0.115F + 0.29F * var7) * var13)
            );
        }

        if (var6 > 0.001F) {
            float var14 = var6 * var10;
            Paint.glow(
                var0, var2 - var12, var3 - var12, var12 * 2.0F, var12 * 2.0F, var12, 17.0F * var9, Colors.withAlpha(12124406, (0.43F + 0.14F * var7) * var14)
            );
            Paint.gradientH(
                var0, var2 - var12, var3 - var12, var12 * 2.0F, var12 * 2.0F, var12, Colors.withAlpha(11994097, var14), Colors.withAlpha(7668439, var14)
            );
            Paint.borderV(
                var0,
                var2 - var12,
                var3 - var12,
                var12 * 2.0F,
                var12 * 2.0F,
                var12,
                0.75F * var9,
                Colors.withAlpha(-1, 0.27F * var14),
                Colors.withAlpha(15121407, 0.23F * var14)
            );
        }

        if (var1 == Tab.PROFILE) {
            Avatar.draw(var0, var2, var3, var4 * 0.735F, Math.max(var11, var10 * var6));
        } else {
            float var15 = var4 * (0.445F - 0.025F * var6);
            Paint.icon(
                var0,
                var1.icon,
                var2 - var15 / 2.0F,
                var3 - var15 / 2.0F,
                var15,
                Colors.withAlpha(Colors.lerp(-4935734, -1, var6 + 0.5F * var7), Math.max(var10 * var6, var11 * (0.87F + 0.13F * var7)))
            );
        }

        if (var8 > 0.004F) {
            R2D.textCentered(
                var0,
                var1.label,
                var2,
                var3 + var12 + 10.3F * var9,
                7.3F * var9,
                AquaFont.Weight.MEDIUM,
                Colors.withAlpha(12235467, var8 * var11 * (0.62F + 0.38F * var7))
            );
        }
    }
}
