package dev.aqua.client.mixin;

import dev.aqua.client.Aqua;
import dev.aqua.client.Hooks;
import dev.aqua.client.module.qol.ChatStyle;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.MessageIndicator;
import net.minecraft.network.message.MessageSignatureData;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatHud.class)
public abstract class ChatHudMixin {
    @ModifyVariable(method = "addMessage(Lnet/minecraft/text/Text;Lnet/minecraft/network/message/MessageSignatureData;Lnet/minecraft/client/gui/hud/MessageIndicator;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Text aqua$timestamp(Text message) {
        ChatStyle s = Aqua.module(ChatStyle.class);
        return s != null ? s.decorate(message) : message;
    }

    @Shadow
    public abstract int getWidth();

    /** Chat keeps clear of the custom hotbar's bars. Clicks on chat use the same drawing, so they follow. */
    @ModifyVariable(method = "render(Lnet/minecraft/client/gui/hud/ChatHud$Backend;IIZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private int aqua$aboveHotbar(int windowHeight) {
        return windowHeight - Hooks.chatLift(getWidth() + 8);
    }
}
