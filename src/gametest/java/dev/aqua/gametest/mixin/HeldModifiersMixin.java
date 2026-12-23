package dev.aqua.gametest.mixin;

import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Fabric's test input sends every key without modifiers. A real keyboard says which of Ctrl, Shift and Alt are held,
 * so shortcuts can only be tested with this. Test mod only.
 */
@Mixin(value = Keyboard.class, priority = 100)
public abstract class HeldModifiersMixin {
    @ModifyVariable(method = "onKey", at = @At("HEAD"), argsOnly = true)
    private KeyInput aquaTest$held(KeyInput in) {
        var w = MinecraftClient.getInstance().getWindow();
        int m = in.modifiers();
        m |= InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_LEFT_CONTROL) ? GLFW.GLFW_MOD_CONTROL : 0;
        m |= InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_LEFT_SHIFT) ? GLFW.GLFW_MOD_SHIFT : 0;
        m |= InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_LEFT_ALT) ? GLFW.GLFW_MOD_ALT : 0;
        return m == in.modifiers() ? in : new KeyInput(in.key(), in.scancode(), m);
    }
}
