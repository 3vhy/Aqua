package dev.aqua.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import dev.aqua.client.gui.ContainerGlass;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.ItemGroup;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The Creative inventory as glass: its tabs, scroll bar, search field and title (see {@link ContainerGlass}). */
@Mixin(CreativeInventoryScreen.class)
public abstract class CreativeInventoryMixin {
    private static final String SPRITE = "Lnet/minecraft/client/gui/DrawContext;drawGuiTexture(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/util/Identifier;IIII)V";

    @Shadow
    private static ItemGroup selectedTab;

    @Shadow
    private boolean scrolling;

    @Inject(method = "drawBackground", at = @At("HEAD"))
    private void aqua$wells(DrawContext ctx, float delta, int mouseX, int mouseY, CallbackInfo ci) {
        HandledScreen<?> self = (HandledScreen<?>) (Object) this;
        if (ContainerGlass.on(self)) {
            ContainerGlass.creative(ctx, self, selectedTab);
        }
    }

    @WrapOperation(method = "renderTabIcon", at = @At(value = "INVOKE", target = SPRITE))
    private void aqua$tab(DrawContext ctx, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, Operation<Void> original,
                          @Local(argsOnly = true) ItemGroup group, @Local(argsOnly = true, ordinal = 0) int mouseX, @Local(argsOnly = true, ordinal = 1) int mouseY) {
        if (ContainerGlass.on((HandledScreen<?>) (Object) this)) {
            ContainerGlass.tab(ctx, x, y, group.getRow() == ItemGroup.Row.TOP, group == selectedTab, mouseX > x && mouseY > y && mouseX < x + w && mouseY < y + h);
        } else {
            original.call(ctx, pipeline, sprite, x, y, w, h);
        }
    }

    @WrapOperation(method = "drawBackground", at = @At(value = "INVOKE", target = SPRITE))
    private void aqua$scroller(DrawContext ctx, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, Operation<Void> original) {
        if (ContainerGlass.on((HandledScreen<?>) (Object) this)) {
            ContainerGlass.scroller(ctx, x, y, w, h, !sprite.getPath().endsWith("disabled"), scrolling);
        } else {
            original.call(ctx, pipeline, sprite, x, y, w, h);
        }
    }

    @WrapOperation(method = "drawForeground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/DrawContext;drawText(Lnet/minecraft/client/font/TextRenderer;Lnet/minecraft/text/Text;IIIZ)V"))
    private void aqua$name(DrawContext ctx, TextRenderer font, Text text, int x, int y, int color, boolean shadow, Operation<Void> original) {
        HandledScreen<?> self = (HandledScreen<?>) (Object) this;
        if (ContainerGlass.on(self)) {
            ContainerGlass.title(ctx, self, text, x, y);
        } else {
            original.call(ctx, font, text, x, y, color, shadow);
        }
    }
}
