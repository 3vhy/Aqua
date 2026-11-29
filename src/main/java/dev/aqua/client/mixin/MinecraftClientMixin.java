package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.gui.AquaTitleScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(MinecraftClient.class)
public abstract class MinecraftClientMixin {
    /** Swaps the vanilla title screen for Aqua's (when enabled). */
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen aqua$swapTitle(Screen screen) {
        if (screen instanceof TitleScreen && !(screen instanceof AquaTitleScreen) && Aqua.ui() != null && Aqua.ui().customTitle.on()) {
            if (AquaTitleScreen.vanillaRequested) {
                AquaTitleScreen.vanillaRequested = false;
                return screen;
            }
            return new AquaTitleScreen();
        }
        // The vanilla pause menu (exactly that class, never a mod's own subclass) becomes Aqua's.
        if (screen != null && screen.getClass() == net.minecraft.client.gui.screen.GameMenuScreen.class && Aqua.ui() != null
                && Aqua.ui().customPause.on()) {
            return new dev.aqua.client.gui.AquaPauseScreen(((net.minecraft.client.gui.screen.GameMenuScreen) screen).shouldShowMenu());
        }
        return screen;
    }

    /**
     * {@code setScreen(null)} outside a world makes the game build a fresh vanilla title screen inside
     * setScreen, after the swap above has already run. That happens whenever a dialog or screen with
     * no parent closes at the main menu (for example the notice Exordium shows at first start), and
     * it is how the vanilla title screen used to come back. Swap that one too.
     */
    @ModifyExpressionValue(method = "setScreen", at = @At(value = "NEW", target = "net/minecraft/client/gui/screen/TitleScreen"))
    private TitleScreen aqua$swapFallbackTitle(TitleScreen screen) {
        if (Aqua.ui() != null && Aqua.ui().customTitle.on()) {
            return new AquaTitleScreen();
        }
        return screen;
    }
}
