package dev.aqua.client.web.cdp;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

/** Translates GLFW keys and modifiers to what web pages expect ({@code key}, {@code code}, {@code keyCode}). */
public final class WebKeys {
    /** @param key null for keys that type a character (the layout decides which) */
    public record Key(@Nullable String key, String code, int vk, int location) {}

    private static final Map<Integer, Key> KEYS = new HashMap<>();

    private WebKeys() {}

    private static void add(int glfw, String key, String code, int vk) {
        KEYS.put(glfw, new Key(key, code, vk, 0));
    }

    private static void side(int glfw, String key, String code, int vk, int location) {
        KEYS.put(glfw, new Key(key, code, vk, location));
    }

    static {
        for (int i = 0; i < 26; i++) {
            add(GLFW.GLFW_KEY_A + i, null, "Key" + (char) ('A' + i), 'A' + i);
        }
        for (int i = 0; i < 10; i++) {
            add(GLFW.GLFW_KEY_0 + i, null, "Digit" + i, '0' + i);
            side(GLFW.GLFW_KEY_KP_0 + i, null, "Numpad" + i, 96 + i, 3);
        }
        for (int i = 0; i < 12; i++) {
            add(GLFW.GLFW_KEY_F1 + i, "F" + (i + 1), "F" + (i + 1), 112 + i);
        }
        add(GLFW.GLFW_KEY_SPACE, null, "Space", 32);
        add(GLFW.GLFW_KEY_APOSTROPHE, null, "Quote", 222);
        add(GLFW.GLFW_KEY_COMMA, null, "Comma", 188);
        add(GLFW.GLFW_KEY_MINUS, null, "Minus", 189);
        add(GLFW.GLFW_KEY_PERIOD, null, "Period", 190);
        add(GLFW.GLFW_KEY_SLASH, null, "Slash", 191);
        add(GLFW.GLFW_KEY_SEMICOLON, null, "Semicolon", 186);
        add(GLFW.GLFW_KEY_EQUAL, null, "Equal", 187);
        add(GLFW.GLFW_KEY_LEFT_BRACKET, null, "BracketLeft", 219);
        add(GLFW.GLFW_KEY_BACKSLASH, null, "Backslash", 220);
        add(GLFW.GLFW_KEY_RIGHT_BRACKET, null, "BracketRight", 221);
        add(GLFW.GLFW_KEY_GRAVE_ACCENT, null, "Backquote", 192);
        add(GLFW.GLFW_KEY_WORLD_1, null, "IntlBackslash", 226);
        add(GLFW.GLFW_KEY_WORLD_2, null, "IntlBackslash", 226);
        side(GLFW.GLFW_KEY_KP_DECIMAL, null, "NumpadDecimal", 110, 3);
        side(GLFW.GLFW_KEY_KP_DIVIDE, null, "NumpadDivide", 111, 3);
        side(GLFW.GLFW_KEY_KP_MULTIPLY, null, "NumpadMultiply", 106, 3);
        side(GLFW.GLFW_KEY_KP_SUBTRACT, null, "NumpadSubtract", 109, 3);
        side(GLFW.GLFW_KEY_KP_ADD, null, "NumpadAdd", 107, 3);
        side(GLFW.GLFW_KEY_KP_ENTER, "Enter", "NumpadEnter", 13, 3);
        add(GLFW.GLFW_KEY_ENTER, "Enter", "Enter", 13);
        add(GLFW.GLFW_KEY_TAB, "Tab", "Tab", 9);
        add(GLFW.GLFW_KEY_BACKSPACE, "Backspace", "Backspace", 8);
        add(GLFW.GLFW_KEY_DELETE, "Delete", "Delete", 46);
        add(GLFW.GLFW_KEY_INSERT, "Insert", "Insert", 45);
        add(GLFW.GLFW_KEY_ESCAPE, "Escape", "Escape", 27);
        add(GLFW.GLFW_KEY_LEFT, "ArrowLeft", "ArrowLeft", 37);
        add(GLFW.GLFW_KEY_UP, "ArrowUp", "ArrowUp", 38);
        add(GLFW.GLFW_KEY_RIGHT, "ArrowRight", "ArrowRight", 39);
        add(GLFW.GLFW_KEY_DOWN, "ArrowDown", "ArrowDown", 40);
        add(GLFW.GLFW_KEY_PAGE_UP, "PageUp", "PageUp", 33);
        add(GLFW.GLFW_KEY_PAGE_DOWN, "PageDown", "PageDown", 34);
        add(GLFW.GLFW_KEY_END, "End", "End", 35);
        add(GLFW.GLFW_KEY_HOME, "Home", "Home", 36);
        side(GLFW.GLFW_KEY_LEFT_SHIFT, "Shift", "ShiftLeft", 16, 1);
        side(GLFW.GLFW_KEY_RIGHT_SHIFT, "Shift", "ShiftRight", 16, 2);
        side(GLFW.GLFW_KEY_LEFT_CONTROL, "Control", "ControlLeft", 17, 1);
        side(GLFW.GLFW_KEY_RIGHT_CONTROL, "Control", "ControlRight", 17, 2);
        side(GLFW.GLFW_KEY_LEFT_ALT, "Alt", "AltLeft", 18, 1);
        side(GLFW.GLFW_KEY_RIGHT_ALT, "Alt", "AltRight", 18, 2);
        side(GLFW.GLFW_KEY_LEFT_SUPER, "Meta", "MetaLeft", 91, 1);
        side(GLFW.GLFW_KEY_RIGHT_SUPER, "Meta", "MetaRight", 92, 2);
        add(GLFW.GLFW_KEY_CAPS_LOCK, "CapsLock", "CapsLock", 20);
    }

    @Nullable
    public static Key of(int glfwKey) {
        return KEYS.get(glfwKey);
    }

    /** DevTools modifier bits (Alt 1, Ctrl 2, Meta 4, Shift 8) from GLFW's. */
    public static int modifiers(int glfw) {
        return ((glfw & GLFW.GLFW_MOD_ALT) != 0 ? 1 : 0) | ((glfw & GLFW.GLFW_MOD_CONTROL) != 0 ? 2 : 0)
                | ((glfw & GLFW.GLFW_MOD_SUPER) != 0 ? 4 : 0) | ((glfw & GLFW.GLFW_MOD_SHIFT) != 0 ? 8 : 0);
    }
}
