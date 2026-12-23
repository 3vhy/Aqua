package dev.aqua.client.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.aqua.client.Aqua;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;

/** If one of Aqua's own screens fails while it is drawn, it closes with a message instead of ending the game. */
@Mixin(Screen.class)
public abstract class ScreenGuardMixin {
    @WrapMethod(method = "renderWithTooltip")
    private void aqua$guard(DrawContext ctx, int mouseX, int mouseY, float delta, Operation<Void> original) {
        if (!getClass().getName().startsWith("dev.aqua.")) {
            original.call(ctx, mouseX, mouseY, delta);
            return;
        }
        try {
            original.call(ctx, mouseX, mouseY, delta);
        } catch (RuntimeException | LinkageError e) {
            Problems.report("A window of Aqua had to close (" + getClass().getSimpleName() + ")", e);
            ctx.getMatrices().clear();
            MinecraftClient mc = MinecraftClient.getInstance();
            mc.send(() -> {
                if (mc.currentScreen == (Object) this) {
                    mc.setScreen(null);
                }
            });
            Aqua.notifications().warn("Aqua", "Something went wrong in this window, so it was closed. The log has the details.");
        }
    }
}
