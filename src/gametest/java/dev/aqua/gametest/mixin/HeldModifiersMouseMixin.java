package dev.aqua.gametest.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** {@link HeldModifiersMixin} for mouse clicks. Test mod only. */
@Mixin(value = Mouse.class, priority = 100)
public abstract class HeldModifiersMouseMixin {
    @ModifyVariable(method = "onMouseButton", at = @At("HEAD"), argsOnly = true)
    private MouseInput aquaTest$held(MouseInput in) {
        var w = MinecraftClient.getInstance().getWindow();
        int m = in.modifiers();
        m |= InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_LEFT_CONTROL) ? GLFW.GLFW_MOD_CONTROL : 0;
        m |= InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_LEFT_SHIFT) ? GLFW.GLFW_MOD_SHIFT : 0;
        m |= InputUtil.isKeyPressed(w, GLFW.GLFW_KEY_LEFT_ALT) ? GLFW.GLFW_MOD_ALT : 0;
        return m == in.modifiers() ? in : new MouseInput(in.button(), m);
    }
}
