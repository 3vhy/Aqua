package dev.aqua.client.phone.ui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** Text being edited: one line, or several for notes. */
public final class Field {
    private final StringBuilder text = new StringBuilder();
    private final int max;
    private final boolean lines;
    int caret;
    int anchor;
    float scroll;
    long blink;
    @Nullable public Runnable onSubmit;
    @Nullable public Runnable onChange;

    public Field(int max, boolean lines) {
        this.max = max;
        this.lines = lines;
    }

    public Field(int max) {
        this(max, false);
    }

    public String get() {
        return text.toString();
    }

    public boolean isEmpty() {
        return text.isEmpty();
    }

    public void set(String s) {
        text.setLength(0);
        text.append(s, 0, Math.min(max, s.length()));
        caret = anchor = text.length();
        scroll = 0;
    }

    public void selectAll() {
        anchor = 0;
        caret = text.length();
    }

    public boolean multiline() {
        return lines;
    }

    int from() {
        return Math.min(caret, anchor);
    }

    int to() {
        return Math.max(caret, anchor);
    }

    void place(int at, boolean select) {
        caret = Math.max(0, Math.min(text.length(), at));
        if (!select) {
            anchor = caret;
        }
        blink = System.currentTimeMillis();
    }

    public void insert(String s) {
        StringBuilder clean = new StringBuilder();
        s.codePoints().forEach(c -> {
            if (c == '\n' && lines || c >= 32 && c != 127) {
                clean.appendCodePoint(c);
            }
        });
        int a = from();
        int room = max - (text.length() - (to() - a));
        if (clean.length() > room) {
            clean.setLength(Math.max(0, room));
        }
        text.replace(a, to(), clean.toString());
        place(a + clean.length(), false);
        changed();
    }

    private void changed() {
        if (onChange != null) {
            onChange.run();
        }
    }

    /** Returns true if the key was used. */
    public boolean key(KeyInput in) {
        boolean shift = (in.modifiers() & GLFW.GLFW_MOD_SHIFT) != 0;
        boolean ctrl = (in.modifiers() & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0;
        var clip = MinecraftClient.getInstance().keyboard;
        switch (in.key()) {
            case GLFW.GLFW_KEY_BACKSPACE, GLFW.GLFW_KEY_DELETE -> {
                int a = from(), b = to();
                if (a == b) {
                    if (in.key() == GLFW.GLFW_KEY_BACKSPACE) {
                        a = ctrl ? word(a, -1) : Math.max(0, a - 1);
                    } else {
                        b = ctrl ? word(b, 1) : Math.min(text.length(), b + 1);
                    }
                }
                if (a != b) {
                    text.delete(a, b);
                    place(a, false);
                    changed();
                }
            }
            case GLFW.GLFW_KEY_LEFT -> place(ctrl ? word(caret, -1) : caret != anchor && !shift ? from() : caret - 1, shift);
            case GLFW.GLFW_KEY_RIGHT -> place(ctrl ? word(caret, 1) : caret != anchor && !shift ? to() : caret + 1, shift);
            case GLFW.GLFW_KEY_HOME -> place(lineStart(caret), shift);
            case GLFW.GLFW_KEY_END -> place(lineEnd(caret), shift);
            case GLFW.GLFW_KEY_UP -> {
                if (!lines) {
                    return false;
                }
                int s = lineStart(caret), col = caret - s;
                place(s == 0 ? 0 : Math.min(lineStart(s - 1) + col, s - 1), shift);
            }
            case GLFW.GLFW_KEY_DOWN -> {
                if (!lines) {
                    return false;
                }
                int s = lineStart(caret), col = caret - s, e = lineEnd(caret);
                place(e >= text.length() ? e : Math.min(e + 1 + col, lineEnd(e + 1)), shift);
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (lines) {
                    insert("\n");
                } else if (onSubmit != null) {
                    onSubmit.run();
                }
            }
            case GLFW.GLFW_KEY_A -> {
                if (!ctrl) {
                    return false;
                }
                selectAll();
            }
            case GLFW.GLFW_KEY_C, GLFW.GLFW_KEY_X -> {
                if (!ctrl) {
                    return false;
                }
                if (from() != to()) {
                    clip.setClipboard(text.substring(from(), to()));
                    if (in.key() == GLFW.GLFW_KEY_X) {
                        insert("");
                    }
                }
            }
            case GLFW.GLFW_KEY_V -> {
                if (!ctrl) {
                    return false;
                }
                insert(clip.getClipboard().replace("\r", ""));
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private int lineStart(int at) {
        return at <= 0 ? 0 : text.lastIndexOf("\n", at - 1) + 1;
    }

    private int lineEnd(int at) {
        int e = text.indexOf("\n", at);
        return e < 0 ? text.length() : e;
    }

    private int word(int at, int dir) {
        int i = at;
        while (dir < 0 ? i > 0 && text.charAt(i - 1) == ' ' : i < text.length() && text.charAt(i) == ' ') {
            i += dir;
        }
        while (dir < 0 ? i > 0 && text.charAt(i - 1) != ' ' : i < text.length() && text.charAt(i) != ' ') {
            i += dir;
        }
        return i;
    }
}
