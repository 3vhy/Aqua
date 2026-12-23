package dev.aqua.client.web;

import dev.aqua.client.design.Tokens;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;

/** A one-line text field with selection, for the address bar and page questions. */
final class WebField {
    private static final float SIZE = 14f;
    private String text = "";
    private int caret;
    private int anchor;
    private float shift;
    private float textX;
    private long moved = System.nanoTime();

    String text() {
        return text;
    }

    void set(String s, boolean selectAll) {
        text = s;
        caret = s.length();
        anchor = selectAll ? 0 : caret;
        shift = 0;
        moved = System.nanoTime();
    }

    void insert(String s) {
        String clean = s.replaceAll("\\p{Cntrl}", "");
        int a = Math.min(caret, anchor), b = Math.max(caret, anchor);
        if (text.length() - (b - a) + clean.length() > 4000) {
            return;
        }
        text = text.substring(0, a) + clean + text.substring(b);
        caret = anchor = a + clean.length();
        moved = System.nanoTime();
    }

    /** Editing keys; Enter and Escape are left to the owner. */
    boolean key(KeyInput k) {
        moved = System.nanoTime();
        MinecraftClient mc = MinecraftClient.getInstance();
        int a = Math.min(caret, anchor), b = Math.max(caret, anchor);
        if (k.isSelectAll()) {
            anchor = 0;
            caret = text.length();
        } else if (k.isCopy() || k.isCut()) {
            if (a != b) {
                mc.keyboard.setClipboard(text.substring(a, b));
                if (k.isCut()) {
                    insert("");
                }
            }
        } else if (k.isPaste()) {
            insert(mc.keyboard.getClipboard());
        } else {
            switch (k.key()) {
                case GLFW.GLFW_KEY_BACKSPACE -> {
                    if (a == b && a > 0) {
                        anchor = k.hasCtrlOrCmd() ? word(-1) : text.offsetByCodePoints(caret, -1);
                    }
                    insert("");
                }
                case GLFW.GLFW_KEY_DELETE -> {
                    if (a == b && a < text.length()) {
                        anchor = text.offsetByCodePoints(caret, 1);
                    }
                    insert("");
                }
                case GLFW.GLFW_KEY_LEFT -> move(!k.hasShift() && a != b ? a : k.hasCtrlOrCmd() ? word(-1) : caret == 0 ? 0 : text.offsetByCodePoints(caret, -1), k);
                case GLFW.GLFW_KEY_RIGHT -> move(!k.hasShift() && a != b ? b
                        : k.hasCtrlOrCmd() ? word(1) : caret == text.length() ? caret : text.offsetByCodePoints(caret, 1), k);
                case GLFW.GLFW_KEY_HOME -> move(0, k);
                case GLFW.GLFW_KEY_END -> move(text.length(), k);
                default -> {
                    return false;
                }
            }
        }
        return true;
    }

    private void move(int to, KeyInput k) {
        caret = to;
        if (!k.hasShift()) {
            anchor = to;
        }
    }

    private int word(int dir) {
        int i = caret;
        while (i + dir >= 0 && i + dir <= text.length()) {
            i += dir;
            if (i == 0 || i == text.length() || (!Character.isLetterOrDigit(text.charAt(i - 1)) && Character.isLetterOrDigit(text.charAt(i)))) {
                break;
            }
        }
        return i;
    }

    /** Puts the caret (or the end of the selection) at a position in the coordinates of the last draw. */
    void point(float x, boolean select) {
        int best = 0;
        float d = Float.MAX_VALUE;
        for (int i = 0; i <= text.length(); i++) {
            float e = Math.abs(textX + R2D.width(text.substring(0, i), SIZE, Weight.REGULAR) - x);
            if (e < d) {
                d = e;
                best = i;
            }
        }
        caret = best;
        if (!select) {
            anchor = best;
        }
        moved = System.nanoTime();
    }

    void draw(DrawContext ctx, float x, float cy, float w, String placeholder, boolean focused, float alpha) {
        float cx = R2D.width(text.substring(0, caret), SIZE, Weight.REGULAR);
        if (cx - shift > w - 4) {
            shift = cx - w + 4;
        } else if (cx - shift < 0) {
            shift = cx;
        }
        textX = x - shift;
        R2D.pushClip(ctx, x - 1, cy - 14, w + 2, 28);
        if (focused && caret != anchor) {
            float ax = R2D.width(text.substring(0, anchor), SIZE, Weight.REGULAR);
            R2D.round(ctx, textX + Math.min(ax, cx) - 1, cy - 10, Math.abs(cx - ax) + 2, 20, 4, Colors.withAlpha(Tokens.accent(), 0.45f * alpha));
        }
        if (text.isEmpty()) {
            R2D.textMid(ctx, placeholder, x, cy, SIZE, Weight.REGULAR, Colors.withAlpha(Tokens.textSecondary(), 0.75f * alpha));
        } else {
            R2D.textMid(ctx, text, textX, cy, SIZE, Weight.REGULAR, Colors.withAlpha(Tokens.textPrimary(), alpha));
        }
        if (focused && (System.nanoTime() - moved) / 530_000_000L % 2 == 0) {
            R2D.round(ctx, textX + cx, cy - 9, 1.5f, 18, 0.7f, Colors.withAlpha(Tokens.accent(), alpha));
        }
        R2D.popClip(ctx);
    }
}
