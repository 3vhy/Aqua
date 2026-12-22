package dev.aqua.client.design.menu;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Type;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Keybind;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The menu's immediate-mode input model, in logical pixels. The screen queues mouse and key
 * events; each frame the views draw their controls and ask this object whether they are hovered or
 * clicked, which consumes the click. A layer drawn under a modal sets {@link #blocked} so nothing in
 * it reacts. {@link #translate} moves both the drawing and the mouse, for scrolled content; one
 * overlay (a dropdown list) can float above everything and closes when clicked outside.
 */
public final class Gui {
    public DrawContext ctx;
    /** Mouse in the current (translated) space. */
    public float mx;
    public float my;
    public boolean down;
    public boolean clicked;
    public boolean rightClicked;
    public boolean middleClicked;
    public boolean released;
    public boolean doubled;
    public float scroll;
    public final List<KeyInput> keys = new ArrayList<>();
    public final List<CharInput> chars = new ArrayList<>();

    private boolean clickQueued, rightQueued, middleQueued, doubleQueued, releaseQueued;
    private float scrollQueued;
    private final ArrayDeque<KeyInput> keyQueue = new ArrayDeque<>();
    private final ArrayDeque<CharInput> charQueue = new ArrayDeque<>();

    /** The control being dragged (slider, colour square, scrollbar). */
    @Nullable public String active;
    /** The focused text field. */
    @Nullable public String focus;
    /** A key-capture in progress (a keybind chip waiting for a key). */
    @Nullable public String capturing;
    @Nullable private Consumer<Capture> captureCallback;
    /** True while a layer above the one being drawn owns the input. */
    public boolean blocked;
    /** Overall opacity of what is being drawn. */
    public float alpha = 1f;

    @Nullable public Overlay overlay;
    private boolean inOverlay;
    /** A tooltip asked for this frame, shown by the screen after a short hover. */
    @Nullable public String tip;
    @Nullable private String lastTip;
    private long tipSince;

    /** Middles of named controls as drawn this frame (logical pixels), for the in-game tests. */
    final Map<String, float[]> placed = new HashMap<>();

    private float tx, ty;
    private final ArrayDeque<float[]> offsets = new ArrayDeque<>();
    private float cx0 = -1e9f, cy0 = -1e9f, cx1 = 1e9f, cy1 = 1e9f;
    private final ArrayDeque<float[]> clips = new ArrayDeque<>();
    private final Map<String, Spring> springs = new HashMap<>();
    private final Map<String, StringBuilder> buffers = new HashMap<>();
    private final Map<String, Integer> cursors = new HashMap<>();
    @Nullable private String selectAll;
    private boolean focusClickPending;
    private boolean focusHit;

    /** What a key capture produced: a key or mouse button, a clear (Backspace) or a cancel (Esc). */
    public record Capture(InputUtil.Type type, int code, boolean cleared, boolean cancelled) {}

    /** Something drawn above the whole menu (a dropdown list). Coordinates are absolute. */
    public interface Overlay {
        boolean contains(float x, float y);

        void render(Gui g);
    }

    // ------------------------------------------------------------------ events from the screen

    public void onClick(int button, boolean isDouble) {
        if (capturing != null && button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            // Any mouse button but the left one can be bound.
            finishCapture(new Capture(InputUtil.Type.MOUSE, button, false, false));
            return;
        }
        if (capturing != null) {
            finishCapture(new Capture(InputUtil.Type.KEYSYM, Keybind.NONE, false, true));
            return;
        }
        switch (button) {
            case GLFW.GLFW_MOUSE_BUTTON_LEFT -> {
                clickQueued = true;
                doubleQueued = isDouble;
                down = true;
            }
            case GLFW.GLFW_MOUSE_BUTTON_RIGHT -> rightQueued = true;
            case GLFW.GLFW_MOUSE_BUTTON_MIDDLE -> middleQueued = true;
            default -> {
            }
        }
    }

    public void onRelease(int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            down = false;
            releaseQueued = true;
        }
    }

    public void onScroll(double amount) {
        scrollQueued += (float) amount;
    }

    /** Returns true when the key went to a capture, a text field or the overlay. */
    public boolean onKey(KeyInput input) {
        if (capturing != null) {
            int k = input.key();
            if (k == GLFW.GLFW_KEY_ESCAPE) {
                finishCapture(new Capture(InputUtil.Type.KEYSYM, Keybind.NONE, false, true));
            } else if (k == GLFW.GLFW_KEY_BACKSPACE || k == GLFW.GLFW_KEY_DELETE) {
                finishCapture(new Capture(InputUtil.Type.KEYSYM, Keybind.NONE, true, false));
            } else {
                finishCapture(new Capture(InputUtil.Type.KEYSYM, k, false, false));
            }
            return true;
        }
        if (input.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (overlay != null) {
                overlay = null;
                UiSounds.click(0.8f);
                return true;
            }
            if (focus != null) {
                focus = null;
                return true;
            }
            return false;
        }
        keyQueue.add(input);
        return focus != null || overlay != null;
    }

    public boolean onChar(CharInput input) {
        charQueue.add(input);
        return focus != null;
    }

    public void startCapture(String id, Consumer<Capture> cb) {
        capturing = id;
        captureCallback = cb;
        focus = null;
    }

    private void finishCapture(Capture c) {
        Consumer<Capture> cb = captureCallback;
        capturing = null;
        captureCallback = null;
        if (cb != null) {
            cb.accept(c);
        }
        UiSounds.click(c.cancelled() ? 0.8f : 1.2f);
    }

    // ------------------------------------------------------------------ frame

    public void begin(DrawContext ctx, float mouseX, float mouseY) {
        this.ctx = ctx;
        mx = mouseX;
        my = mouseY;
        tx = ty = 0;
        offsets.clear();
        clicked = clickQueued;
        rightClicked = rightQueued;
        middleClicked = middleQueued;
        doubled = doubleQueued;
        released = releaseQueued;
        clickQueued = rightQueued = middleQueued = doubleQueued = releaseQueued = false;
        scroll = scrollQueued;
        scrollQueued = 0;
        keys.clear();
        keys.addAll(keyQueue);
        keyQueue.clear();
        chars.clear();
        chars.addAll(charQueue);
        charQueue.clear();
        clips.clear();
        cx0 = cy0 = -1e9f;
        cx1 = cy1 = 1e9f;
        blocked = false;
        alpha = 1f;
        tip = null;
        if (overlay != null && (clicked || rightClicked) && !overlay.contains(mx, my)) {
            // A click outside the open list closes it and goes nowhere else.
            overlay = null;
            clicked = false;
            rightClicked = false;
        }
        if (clicked && focus != null) {
            focusClickPending = true;
        }
    }

    /** Draws the overlay, if any, above everything. Call once after the views, untranslated. */
    public void renderOverlay() {
        if (overlay == null) {
            return;
        }
        boolean b = blocked;
        blocked = false;
        inOverlay = true;
        Overlay o = overlay;
        boolean inside = o.contains(mx, my);
        o.render(this);
        if (inside) {
            clicked = false;
            rightClicked = false;
            scroll = 0;
        }
        inOverlay = false;
        blocked = b;
    }

    /** Asks for a tooltip under the mouse (shown after the mouse rests a moment). */
    public void tooltip(String text) {
        if (text != null && !text.isEmpty()) {
            tip = text;
        }
    }

    /** The tooltip to show now, or null while the mouse has not rested long enough. */
    @Nullable
    public String shownTip() {
        if (tip == null) {
            lastTip = null;
            return null;
        }
        if (!tip.equals(lastTip)) {
            lastTip = tip;
            tipSince = System.currentTimeMillis();
        }
        return System.currentTimeMillis() - tipSince >= 350 ? tip : null;
    }

    public void end() {
        if (focusClickPending && !focusHit) {
            focus = null;
        }
        focusClickPending = false;
        focusHit = false;
        if (released || !down) {
            active = null;
        }
    }

    // ------------------------------------------------------------------ space

    /** Moves drawing and the mouse by (dx, dy) until the matching {@link #untranslate}. */
    public void translate(float dx, float dy) {
        offsets.push(new float[]{dx, dy});
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(dx, dy);
        tx += dx;
        ty += dy;
        mx -= dx;
        my -= dy;
    }

    public void untranslate() {
        float[] o = offsets.pop();
        ctx.getMatrices().popMatrix();
        tx -= o[0];
        ty -= o[1];
        mx += o[0];
        my += o[1];
    }

    /** Notes where a control was drawn. */
    void place(String id, float x, float y, float w, float h) {
        placed.put(id, new float[]{x + w / 2f + tx, y + h / 2f + ty});
    }

    /** Absolute (untranslated) position of a local point. */
    public float absX(float x) {
        return x + tx;
    }

    public float absY(float y) {
        return y + ty;
    }

    public void pushClip(float x, float y, float w, float h) {
        clips.push(new float[]{cx0, cy0, cx1, cy1});
        cx0 = Math.max(cx0, x + tx);
        cy0 = Math.max(cy0, y + ty);
        cx1 = Math.min(cx1, x + w + tx);
        cy1 = Math.min(cy1, y + h + ty);
        R2D.pushClip(ctx, x, y, w, h);
    }

    public void popClip() {
        float[] c = clips.pop();
        cx0 = c[0];
        cy0 = c[1];
        cx1 = c[2];
        cy1 = c[3];
        R2D.popClip(ctx);
    }

    /** Top of what shows through the current clip, in the current space. */
    float clipTop() {
        return cy0 - ty;
    }

    /** True if any of the area shows through the current clip (things scrolled away need no drawing). */
    public boolean visible(float x, float y, float w, float h) {
        return x + tx < cx1 && y + ty < cy1 && x + w + tx > cx0 && y + h + ty > cy0;
    }

    // ------------------------------------------------------------------ hit testing

    /** True if the mouse is over the area and nothing above it takes the mouse. */
    public boolean hover(float x, float y, float w, float h) {
        if (blocked || capturing != null && !inOverlay) {
            return false;
        }
        float ax = mx + tx;
        float ay = my + ty;
        if (ax < cx0 || ay < cy0 || ax >= cx1 || ay >= cy1) {
            return false;
        }
        if (overlay != null && !inOverlay && overlay.contains(ax, ay)) {
            return false;
        }
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    /** True once when the area is left-clicked; consumes the click. */
    public boolean click(float x, float y, float w, float h) {
        if (clicked && hover(x, y, w, h)) {
            clicked = false;
            return true;
        }
        return false;
    }

    public boolean rightClick(float x, float y, float w, float h) {
        if (rightClicked && hover(x, y, w, h)) {
            rightClicked = false;
            return true;
        }
        return false;
    }

    public boolean middleClick(float x, float y, float w, float h) {
        if (middleClicked && hover(x, y, w, h)) {
            middleClicked = false;
            return true;
        }
        return false;
    }

    /** Starts dragging {@code id} when the area is pressed; true while it is being dragged. */
    public boolean drag(String id, float x, float y, float w, float h) {
        if (clicked && hover(x, y, w, h)) {
            clicked = false;
            active = id;
        }
        return id.equals(active) && down;
    }

    /** Scroll over the area, consumed; 0 if none. */
    public float scrollIn(float x, float y, float w, float h) {
        if (scroll != 0 && hover(x, y, w, h)) {
            float s = scroll;
            scroll = 0;
            return s;
        }
        return 0;
    }

    // ------------------------------------------------------------------ animation state

    public Spring spring(String id, float initial, Motion motion) {
        return springs.computeIfAbsent(id, k -> new Spring(initial, motion));
    }

    /** A 0..1 hover fade for a control. */
    public float hoverFade(String id, boolean over) {
        return spring(id + "#hover", 0f, Motion.FADE).target(over).get01();
    }

    /** A 0..1 on/off spring for a switch, overshooting a little. */
    public float onSpring(String id, boolean on) {
        return spring(id + "#on", on ? 1f : 0f, Motion.SNAPPY).target(on).get();
    }

    /** Forgets springs and text buffers whose ids start with a prefix (when a sheet closes). */
    public void forget(String prefix) {
        springs.keySet().removeIf(k -> k.startsWith(prefix));
        buffers.keySet().removeIf(k -> k.startsWith(prefix));
        cursors.keySet().removeIf(k -> k.startsWith(prefix));
    }

    // ------------------------------------------------------------------ text

    public boolean focused(String id) {
        return id.equals(focus);
    }

    public void focus(String id) {
        focus = id;
        StringBuilder sb = buffers.get(id);
        cursors.put(id, sb != null ? sb.length() : 0);
    }

    public void setText(String id, String value) {
        StringBuilder sb = buffers.computeIfAbsent(id, k -> new StringBuilder());
        sb.setLength(0);
        sb.append(value);
        cursors.put(id, value.length());
    }

    /**
     * A single-line text field's text, caret and typing (the caller draws its box). Clicking the
     * area focuses it; Enter submits; Ctrl+A then typing replaces everything. Returns the text.
     */
    public String field(String id, float x, float y, float w, float h, String value, String placeholder, int maxLen, Type style,
                        @Nullable Consumer<String> onChange, @Nullable Consumer<String> onSubmit) {
        StringBuilder sb = buffers.computeIfAbsent(id, k -> new StringBuilder(value));
        boolean focused = focused(id);
        if (!focused && !sb.toString().equals(value)) {
            sb.setLength(0);
            sb.append(value);
        }
        boolean over = hover(x, y, w, h);
        if (clicked && over) {
            if (!focused) {
                focus = id;
                cursors.put(id, sb.length());
            }
            focused = true;
            focusHit = true;
            clicked = false;
        } else if (focused && focusClickPending && over) {
            focusHit = true;
        }
        boolean changed = false;
        if (focused) {
            int cur = Math.min(cursors.getOrDefault(id, sb.length()), sb.length());
            boolean all = id.equals(selectAll);
            for (CharInput c : chars) {
                String str = c.asString();
                if (c.codepoint() < 32) {
                    continue;
                }
                if (all) {
                    sb.setLength(0);
                    cur = 0;
                    all = false;
                }
                if (sb.length() + str.length() <= maxLen) {
                    sb.insert(cur, str);
                    cur += str.length();
                    changed = true;
                }
            }
            for (KeyInput k : keys) {
                int key = k.key();
                if (k.isSelectAll()) {
                    all = true;
                    cur = sb.length();
                    continue;
                }
                if ((key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) && all) {
                    sb.setLength(0);
                    cur = 0;
                    all = false;
                    changed = true;
                    continue;
                }
                if (k.isPaste()) {
                    String clip = MinecraftClient.getInstance().keyboard.getClipboard().replaceAll("\\p{Cntrl}", "");
                    if (all) {
                        sb.setLength(0);
                        cur = 0;
                        all = false;
                    }
                    int room = maxLen - sb.length();
                    if (room > 0 && !clip.isEmpty()) {
                        clip = clip.length() > room ? clip.substring(0, room) : clip;
                        sb.insert(cur, clip);
                        cur += clip.length();
                        changed = true;
                    }
                    continue;
                }
                all = false;
                if (key == GLFW.GLFW_KEY_BACKSPACE && cur > 0) {
                    sb.deleteCharAt(cur - 1);
                    cur--;
                    changed = true;
                } else if (key == GLFW.GLFW_KEY_DELETE && cur < sb.length()) {
                    sb.deleteCharAt(cur);
                    changed = true;
                } else if (key == GLFW.GLFW_KEY_LEFT) {
                    cur = Math.max(0, cur - 1);
                } else if (key == GLFW.GLFW_KEY_RIGHT) {
                    cur = Math.min(sb.length(), cur + 1);
                } else if (key == GLFW.GLFW_KEY_HOME) {
                    cur = 0;
                } else if (key == GLFW.GLFW_KEY_END) {
                    cur = sb.length();
                } else if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                    if (onSubmit != null) {
                        onSubmit.accept(sb.toString());
                    }
                    focus = null;
                }
            }
            chars.clear();
            keys.clear();
            cursors.put(id, cur);
            selectAll = all ? id : (id.equals(selectAll) ? null : selectAll);
        }
        String text = sb.toString();
        float a = alpha;
        pushClip(x, y - 2, w, h + 4);
        if (text.isEmpty()) {
            style.drawMid(ctx, placeholder, x, y + h / 2f, Colors.withAlpha(Tokens.textMuted(), a));
        }
        int cur = Math.min(cursors.getOrDefault(id, text.length()), text.length());
        float before = style.width(text.substring(0, cur));
        float shift = Math.max(0, before - w + 2);
        if (focused && id.equals(selectAll) && !text.isEmpty()) {
            dev.aqua.client.design.Paint.fill(ctx, x - shift - 1, y + h / 2f - style.size * 0.7f, style.width(text) + 2, style.size * 1.4f, 3,
                    Colors.withAlpha(Tokens.accent(), 0.35f * a));
        }
        if (!text.isEmpty()) {
            style.drawMid(ctx, text, x - shift, y + h / 2f, Colors.withAlpha(Tokens.textPrimary(), a));
        }
        if (focused && (System.currentTimeMillis() / 530) % 2 == 0) {
            dev.aqua.client.design.Paint.fill(ctx, x - shift + before, y + h / 2f - style.size * 0.62f, 1.2f, style.size * 1.24f, 0,
                    Colors.withAlpha(Tokens.accent(), a));
        }
        popClip();
        if (changed && onChange != null) {
            onChange.accept(text);
        }
        return text;
    }

    public String text(String id) {
        StringBuilder sb = buffers.get(id);
        return sb != null ? sb.toString() : "";
    }
}
