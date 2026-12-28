package dev.aqua.client.mixin;

import dev.aqua.client.gui.ContainerGlass;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Everyday containers as glass (see {@link ContainerGlass}). */
@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin {
    @Shadow
    @Nullable
    protected Slot focusedSlot;
    @Shadow
    protected int titleX;
    @Shadow
    protected int titleY;
    @Shadow
    protected int playerInventoryTitleX;
    @Shadow
    protected int playerInventoryTitleY;
    @Shadow
    @Final
    protected Text playerInventoryTitle;

    @Inject(method = "renderBackground", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/screen/ingame/HandledScreen;drawBackground(Lnet/minecraft/client/gui/DrawContext;FII)V"))
    private void aqua$glass(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        HandledScreen<?> self = (HandledScreen<?>) (Object) this;
        if (ContainerGlass.on(self)) {
            ContainerGlass.begin(ctx, self);
        }
    }

    @Inject(method = "renderBackground", at = @At("RETURN"))
    private void aqua$glassEnd(DrawContext ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        ContainerGlass.end();
    }

    @Inject(method = "drawSlotHighlightBack", at = @At("HEAD"), cancellable = true)
    private void aqua$highlight(DrawContext ctx, CallbackInfo ci) {
        if (ContainerGlass.on((HandledScreen<?>) (Object) this)) {
            if (focusedSlot != null && focusedSlot.canBeHighlighted()) {
                ContainerGlass.highlight(ctx, focusedSlot);
            }
            ci.cancel();
        }
    }

    @Inject(method = "drawSlotHighlightFront", at = @At("HEAD"), cancellable = true)
    private void aqua$highlightFront(DrawContext ctx, CallbackInfo ci) {
        if (ContainerGlass.on((HandledScreen<?>) (Object) this)) {
            ci.cancel();
        }
    }

    @Inject(method = "drawForeground", at = @At("HEAD"), cancellable = true)
    private void aqua$titles(DrawContext ctx, int mouseX, int mouseY, CallbackInfo ci) {
        HandledScreen<?> self = (HandledScreen<?>) (Object) this;
        if (ContainerGlass.on(self)) {
            ContainerGlass.title(ctx, self, self.getTitle(), titleX, titleY);
            ContainerGlass.title(ctx, self, playerInventoryTitle, playerInventoryTitleX, playerInventoryTitleY);
            ci.cancel();
        }
    }
}
