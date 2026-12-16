package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.gui.DrawContext;

final class ModuleGrid {
    static final Map<String, float[]> DRAWN = new HashMap<>();

    private ModuleGrid() {
    }

    static int columns(float var0) {
        return Lens.columns(var0);
    }

    static float render(Gui var0, List<Module> var1, float var2, float var3, float var4, Consumer<Module> var5) {
        int var6 = columns(var4);
        float var7 = (var4 - 20.0F * (var6 - 1)) / var6;
        float var8 = 139.0F;

        for (int var9 = 0; var9 < var1.size(); var9++) {
            float var10 = var2 + var9 % var6 * (var7 + 20.0F);
            float var11 = var3 + var9 / var6 * (var8 + 20.0F);
            card(var0, (Module)var1.get(var9), var10, var11, var7, var8, var5);
        }

        int var12 = (var1.size() + var6 - 1) / var6;
        return var12 == 0 ? 0.0F : var12 * var8 + (var12 - 1) * 20.0F;
    }

    static void card(Gui var0, Module var1, float var2, float var3, float var4, float var5, Consumer<Module> var6) {
        DrawContext var7 = var0.ctx;
        String var8 = "card." + var1.id();
        float var9 = var0.alpha;
        boolean var10 = var0.hover(var2, var3, var4, var5);
        float var11 = var0.hoverFade(var8, var10 || var8.equals(MenuScreen.forcedHover));
        float var12 = var0.onSpring(var8, var1.isEnabled());
        float var13 = Math.max(0.0F, Math.min(1.0F, var12));
        DRAWN.put(var1.id(), new float[]{var0.absX(var2), var0.absY(var3), var4, var5});
        Paint.card(var7, var2, var3, var4, var5, var11, var13, var9);
        float var14 = 22.0F;
        float var15 = 50.0F;
        Paint.iconTile(var7, Catalog.icon(var1), var2 + var14, var3 + var14, var15, var13, var9);
        float var16 = var2 + var4 - var14 - 48.0F;
        float var17 = var3 + var14 + 19.0F;
        float var18 = var17 - 14.0F;
        Paint.fill(var7, var16, var18, 48.0F, 28.0F, 14.0F, Colors.withAlpha(-1, (0.07F + 0.035F * var11) * var9));
        if (var13 > 0.003F) {
            Paint.glow(var7, var16, var18, 48.0F, 28.0F, 14.0F, 13.0F, Tokens.glow(0.42F * var13 * var9));
            Paint.gradientH(
                var7,
                var16,
                var18,
                48.0F,
                28.0F,
                14.0F,
                Colors.withAlpha(Tokens.gradientStart(), var13 * var9),
                Colors.withAlpha(Tokens.gradientEnd(), var13 * var9)
            );
        }

        float var19 = var16 + 14.0F + 20.0F * Math.clamp(var12, -0.04F, 1.04F);
        Paint.shadow(var7, var19 - 10.0F, var17 - 10.0F, 20.0F, 20.0F, 10.0F, 5.0F, 1.0F, 0.36F * var9);
        Paint.circle(var7, var19, var17, 10.0F, Colors.withAlpha(-1, var9));
        float var20 = var16 - 31.0F;
        boolean var21 = var0.hover(var20 - 15.0F, var17 - 15.0F, 30.0F, 30.0F);
        float var22 = var0.hoverFade(var8 + ".glyph", var21);
        Paint.fill(var7, var20 - 15.0F, var17 - 15.0F, 30.0F, 30.0F, 10.0F, Colors.withAlpha(-1, (0.035F + 0.09F * var22) * var9));
        Paint.icon(
            var7,
            Icon.SLIDERS,
            var20 - 7.0F,
            var17 - 7.0F,
            14.0F,
            Colors.withAlpha(Colors.lerp(-7370593, Tokens.textPrimary(), Math.max(var11 * 0.5F, var22)), (0.75F + 0.25F * var22) * var9)
        );
        Type.CARD_TITLE
            .draw(var7, Type.CARD_TITLE.fit(var1.name(), var4 - var14 * 2.0F), var2 + var14, var3 + 82.0F, Colors.withAlpha(Tokens.textPrimary(), var9));
        boolean var23 = ("key." + var1.id()).equals(var0.capturing);
        String var24 = var23 ? "Press a key…" : (var1.bind().isBound() ? var1.bind().display() : null);
        float var25 = 0.0F;
        if (var24 != null) {
            var25 = Math.max(18.0F, Type.CHIP.width(var24) + 12.0F);
        }

        float var26 = var4 - var14 * 2.0F - (var24 != null ? var25 + 8.0F : 0.0F);
        Type.CARD_DESC.draw(var7, Type.CARD_DESC.fit(Catalog.line(var1), var26), var2 + var14, var3 + 107.0F, Colors.withAlpha(Tokens.textSecondary(), var9));
        if (var24 != null) {
            if (var23) {
                Paint.glow(var7, var2 + var4 - 12.0F - var25, var3 + var5 - 29.0F, var25, 18.0F, 6.0F, 8.0F, Tokens.glow(0.4F * var9));
            }

            Paint.keycap(var7, var24, null, var2 + var4 - 12.0F - var25, var3 + var5 - 20.0F, var23 ? 1.0F : 0.0F, 0.9F * var9);
        }

        if (var10 && var1.handledBy() != null) {
            var0.tooltip(var1.handledBy() + " is installed and already does this");
        }

        if (var0.click(var20 - 15.0F, var17 - 15.0F, 30.0F, 30.0F) || var0.rightClick(var2, var3, var4, var5)) {
            UiSounds.click(1.05F);
            var6.accept(var1);
        } else if (var0.middleClick(var2, var3, var4, var5)) {
            UiSounds.click(1.1F);
            var0.startCapture("key." + var1.id(), var1x -> Controls.applyCapture(var1, var1x));
        } else {
            if (var0.click(var2, var3, var4, var5)) {
                toggle(var1);
            }
        }
    }

    static void toggle(Module var0) {
        boolean var1 = !var0.isEnabled();
        var0.setEnabled(var1, false);
        if (var0.isEnabled() != var1 && var0.handledBy() != null) {
            Aqua.notifications().info(var0.name(), var0.handledBy() + " is installed and already does this");
        }

        UiSounds.toggle(var0.isEnabled());
    }
}
