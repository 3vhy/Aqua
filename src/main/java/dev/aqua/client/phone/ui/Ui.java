package dev.aqua.client.phone.ui;

import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * The phone's widget kit. A screen is described again every frame: draw something, name it, and say
 * what a tap does. The kit finds what was pressed, scrolls, animates and edits text.
 */
public final class Ui {
    public static final Weight R = Weight.REGULAR, M = Weight.MEDIUM, S = Weight.SEMIBOLD, B = Weight.BOLD;

    /** Follows a finger: position relative to the zone, and which moment of the drag it is. */
    @FunctionalInterface
    public interface Drag {
        int DOWN = 0, MOVE = 1, UP = 2;

        void at(float x, float y, int phase);
    }

    private static final class Zone {
        String id;
        float x, y, w, h;
        float cx0, cy0, cx1, cy1;
        @Nullable Runnable tap;
        @Nullable Runnable hold;
        @Nullable Drag drag;
        @Nullable Scroll scroll;

        boolean has(float px, float py) {
            return px >= x && py >= y && px < x + w && py < y + h && px >= cx0 && py >= cy0 && px < cx1 && py < cy1;
        }
    }

    public DrawContext ctx;
    public float w, h, mx, my, dt;
    /** Space kept free for the status bar and the home bar. */
    public float top, bottom;
    public boolean dark;
    public int bg, grouped, card, text, text2, text3, sep, fill, accent;
    public static final int RED = 0xFFFF453A, GREEN = 0xFF32D158, ORANGE = 0xFFFF9F0A, YELLOW = 0xFFFFD60A, BLUE = 0xFF0A84FF, PURPLE = 0xFFBF5AF2, PINK = 0xFFFF5C8A,
            TEAL = 0xFF40C8E0, GREY = 0xFF8E8E93;

    private List<Zone> zones = new ArrayList<>();
    private List<Zone> next = new ArrayList<>();
    private final Map<String, Anim> anims = new HashMap<>();
    private final Map<String, Scroll> scrolls = new HashMap<>();
    /** Scratch values for custom controls, by id. */
    public final Map<String, float[]> wheels = new HashMap<>();
    private final Map<String, List<String>> wraps = new HashMap<>();
    private float ox, oy;
    private float cx0, cy0, cx1, cy1;
    private final List<float[]> clips = new ArrayList<>();
    @Nullable private Zone pressed;
    @Nullable private Zone dragging;
    @Nullable private Scroll scrolling;
    private float downX, downY, lastX, lastY;
    private long downAt;
    private boolean moved, holdDone;
    @Nullable private Field focus;
    private String toast = "";
    private long toastAt;
    @Nullable private Dialog dialog;

    private record Dialog(String title, String body, String ok, boolean danger, Runnable yes, @Nullable Field input) {}

    public void begin(DrawContext c, float width, float height, float mouseX, float mouseY, float delta) {
        ctx = c;
        w = width;
        h = height;
        mx = mouseX;
        my = mouseY;
        dt = delta;
        top = PhoneOs.get().insetTop();
        bottom = PhoneOs.get().insetBottom();
        palette(PhoneOs.get().dark());
        next.clear();
        ox = oy = 0;
        clips.clear();
        cx0 = cy0 = -1e6f;
        cx1 = cy1 = 1e6f;
        if (pressed != null && !moved && !holdDone && pressed.hold != null && System.currentTimeMillis() - downAt > 480) {
            holdDone = true;
            Runnable r = pressed.hold;
            pressed = null;
            r.run();
        }
    }

    public void palette(boolean isDark) {
        dark = isDark;
        bg = dark ? 0xFF000000 : 0xFFFFFFFF;
        grouped = dark ? 0xFF000000 : 0xFFF2F2F7;
        card = dark ? 0xFF1C1C1F : 0xFFFFFFFF;
        text = dark ? 0xFFFFFFFF : 0xFF0B0B0D;
        text2 = dark ? 0xFFA0A0A8 : 0xFF6C6C72;
        text3 = dark ? 0xFF6A6A72 : 0xFFA9A9B0;
        sep = dark ? 0xFF323236 : 0xFFDDDDE1;
        fill = dark ? 0xFF2B2B30 : 0xFFE6E6EB;
        accent = dark ? 0xFF2F95FF : 0xFF0A78F5;
    }

    public void end() {
        drawToast();
        drawDialog();
        List<Zone> t = zones;
        zones = next;
        next = t;
    }

    // ------------------------------------------------------------------ input

    public boolean down(float x, float y) {
        downX = lastX = x;
        downY = lastY = y;
        downAt = System.currentTimeMillis();
        moved = holdDone = false;
        pressed = dragging = null;
        scrolling = null;
        Zone hit = null;
        for (int i = zones.size() - 1; i >= 0; i--) {
            Zone z = zones.get(i);
            if (!z.has(x, y)) {
                continue;
            }
            if (z.scroll != null) {
                scrolling = z.scroll;
                scrolling.held = true;
                boolean flying = Math.abs(scrolling.velocity) > 40;
                scrolling.velocity = 0;
                scrolling.wheel = 0;
                if (flying) {
                    hit = null;
                }
                break;
            }
            if (hit == null) {
                hit = z;
                if (z.id.startsWith("!")) {
                    break; // a cover: nothing below it reacts
                }
            }
        }
        if (focus != null && (hit == null || !hit.id.startsWith("field"))) {
            focus = null;
        }
        if (hit != null) {
            if (hit.drag != null) {
                dragging = hit;
                hit.drag.at(x - hit.x, y - hit.y, Drag.DOWN);
            }
            pressed = hit;
        }
        return hit != null || scrolling != null;
    }

    public boolean drag(float x, float y) {
        float dx = x - lastX, dy = y - lastY;
        lastX = x;
        lastY = y;
        if (!moved && Math.hypot(x - downX, y - downY) > 7) {
            moved = true;
            if (dragging == null) {
                pressed = null;
                if (scrolling == null) {
                    beneath(x, y);
                }
            }
        }
        if (dragging != null && dragging.drag != null) {
            dragging.drag.at(x - dragging.x, y - dragging.y, Drag.MOVE);
            return true;
        }
        if (scrolling != null && moved) {
            scrolling.drag(dy, Math.max(0.004f, dt));
            return true;
        }
        return moved;
    }

    /** A swipe that began on a button moves the draggable area under it. */
    private void beneath(float x, float y) {
        for (int i = zones.size() - 1; i >= 0; i--) {
            Zone z = zones.get(i);
            if (z.has(downX, downY)) {
                if (z.id.startsWith("!")) {
                    return;
                }
                if (z.drag != null) {
                    dragging = z;
                    z.drag.at(downX - z.x, downY - z.y, Drag.DOWN);
                    return;
                }
            }
        }
    }

    public boolean up(float x, float y) {
        Zone p = pressed, d = dragging;
        if (scrolling != null) {
            scrolling.held = false;
            if (System.currentTimeMillis() - downAt > 100 && Math.abs(lastY - y) < 0.01f && Math.abs(scrolling.velocity) < 60) {
                scrolling.velocity = 0;
            }
        }
        pressed = dragging = null;
        scrolling = null;
        if (d != null && d.drag != null) {
            d.drag.at(x - d.x, y - d.y, Drag.UP);
        }
        if (p != null && p.tap != null && !holdDone && (!moved || p.drag != null && Math.hypot(x - downX, y - downY) < 7) && p.has(x, y)) {
            p.tap.run();
            return true;
        }
        return p != null || d != null;
    }

    public boolean wheel(float x, float y, float dy) {
        for (int i = zones.size() - 1; i >= 0; i--) {
            Zone z = zones.get(i);
            if (z.has(x, y)) {
                if (z.scroll != null) {
                    z.scroll.push(dy);
                    return true;
                }
                if (z.id.startsWith("!")) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean key(net.minecraft.client.input.KeyInput in) {
        if (dialog != null) {
            if (in.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER) {
                Dialog d = dialog;
                dialog = null;
                focus = null;
                d.yes.run();
                return true;
            }
            if (in.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
                dialog = null;
                focus = null;
                return true;
            }
        }
        if (focus != null) {
            if (in.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
                focus = null;
                return true;
            }
            return focus.key(in);
        }
        return false;
    }

    public boolean typed(String s) {
        if (focus == null) {
            return false;
        }
        focus.insert(s);
        return true;
    }

    @Nullable
    public Field focused() {
        return focus;
    }

    public void focus(@Nullable Field f) {
        focus = f;
        if (f != null) {
            f.blink = System.currentTimeMillis();
        }
    }

    /** Closes a dialog or leaves a text field; false if there was nothing to leave. */
    public boolean back() {
        if (dialog != null) {
            dialog = null;
            focus = null;
            return true;
        }
        if (focus != null) {
            focus = null;
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ zones

    private Zone zone(String id, float x, float y, float zw, float zh) {
        Zone z = new Zone();
        z.id = id;
        z.x = x + ox;
        z.y = y + oy;
        z.w = zw;
        z.h = zh;
        z.cx0 = cx0;
        z.cy0 = cy0;
        z.cx1 = cx1;
        z.cy1 = cy1;
        next.add(z);
        return z;
    }

    /** Makes an area tappable. Returns true while it is held down. */
    public boolean tap(String id, float x, float y, float zw, float zh, Runnable run) {
        zone(id, x, y, zw, zh).tap = run;
        return isDown(id);
    }

    public boolean hold(String id, float x, float y, float zw, float zh, Runnable run, Runnable onHold) {
        Zone z = zone(id, x, y, zw, zh);
        z.tap = run;
        z.hold = onHold;
        return isDown(id);
    }

    public boolean draggable(String id, float x, float y, float zw, float zh, Drag d) {
        zone(id, x, y, zw, zh).drag = d;
        return dragging != null && dragging.id.equals(id);
    }

    /** Covers what was drawn before, so that it no longer reacts. */
    public void block(String id, float x, float y, float zw, float zh, @Nullable Runnable tap) {
        zone("!" + id, x, y, zw, zh).tap = tap;
    }

    public boolean isDown(String id) {
        return pressed != null && !moved && pressed.id.equals(id);
    }

    public boolean over(float x, float y, float zw, float zh) {
        float px = mx - ox, py = my - oy;
        return px >= x && py >= y && px < x + zw && py < y + zh && mx >= cx0 && my >= cy0 && mx < cx1 && my < cy1 && dialog == null;
    }

    /** Middle of a tappable area drawn last frame, or null. */
    @Nullable
    public float[] find(String id) {
        for (int i = zones.size() - 1; i >= 0; i--) {
            Zone z = zones.get(i);
            if (z.id.equals(id)) {
                float x = z.x + z.w / 2, y = z.y + z.h / 2;
                return y < z.cy0 || y > z.cy1 ? null : new float[]{x, y};
            }
        }
        return null;
    }

    public float anim(String id, float target, float ms) {
        Anim a = anims.get(id);
        if (a == null) {
            if (anims.size() > 400) {
                anims.clear();
            }
            anims.put(id, a = new Anim(target, ms));
        }
        return a.duration(ms).target(target).get();
    }

    public float anim(String id, boolean on) {
        return anim(id, on ? 1 : 0, 180);
    }

    public Anim animation(String id, float start, float ms) {
        return anims.computeIfAbsent(id, k -> new Anim(start, ms));
    }

    // ------------------------------------------------------------------ clipping and scrolling

    public void clip(float x, float y, float cw, float ch) {
        clips.add(new float[]{cx0, cy0, cx1, cy1});
        cx0 = Math.max(cx0, x + ox);
        cy0 = Math.max(cy0, y + oy);
        cx1 = Math.min(cx1, x + ox + cw);
        cy1 = Math.min(cy1, y + oy + ch);
        ctx.enableScissor((int) Math.floor(x), (int) Math.floor(y), (int) Math.ceil(x + cw), (int) Math.ceil(y + ch));
    }

    public void unclip() {
        float[] c = clips.remove(clips.size() - 1);
        cx0 = c[0];
        cy0 = c[1];
        cx1 = c[2];
        cy1 = c[3];
        ctx.disableScissor();
    }

    /** How far everything in this app is scrolled, together (for the tests). */
    public float scrolled() {
        return (float) scrolls.values().stream().mapToDouble(Scroll::offset).sum();
    }

    public Scroll scroller(String id) {
        return scrolls.computeIfAbsent(id, k -> new Scroll());
    }

    /** Starts a scrolling area; draw its content from y = 0 and finish with {@link #endScroll}. */
    public Scroll beginScroll(String id, float x, float y, float sw, float sh) {
        Scroll s = scroller(id);
        s.x = x;
        s.y = y;
        s.w = sw;
        s.h = sh;
        s.view = sh;
        s.step(dt);
        zone(id, x, y, sw, sh).scroll = s;
        clip(x, y, sw, sh);
        shift(x, y - snap(s.pos));
        return s;
    }

    public void endScroll(Scroll s, float contentHeight) {
        s.content = contentHeight;
        shift(-s.x, -(s.y - snap(s.pos)));
        unclip();
        float max = s.max();
        if (max > 1) {
            boolean busy = s.held || Math.abs(s.velocity) > 5 || s.wheel != 0;
            float a = anim("bar" + s.hashCode(), busy ? 1 : 0, busy ? 80 : 500);
            if (a > 0.02f) {
                float len = Math.max(36, s.h * s.view / contentHeight);
                float at = s.y + (s.h - len) * Math.max(0, Math.min(1, s.pos / max));
                R2D.round(ctx, s.x + s.w - 5, at + 3, 2.6f, len - 6, 1.3f, Colors.withAlpha(dark ? 0xFFFFFF : 0, 0.35f * a));
            }
        }
    }

    public void shift(float dx, float dy) {
        ox += dx;
        oy += dy;
        ctx.getMatrices().translate(dx, dy);
    }

    /** Rounds to whole pixels so that scrolled text stays sharp. */
    public float snap(float v) {
        float d = PhoneOs.get().density();
        return Math.round(v * d) / d;
    }

    // ------------------------------------------------------------------ text

    public static float width(String s, float size, Weight wt) {
        float d = PhoneOs.get().density();
        return AquaFont.width(s, size * d, wt) / d;
    }

    /** Text whose capitals are centred on cy. */
    public float text(String s, float x, float cy, float size, Weight wt, int color) {
        float d = PhoneOs.get().density();
        float lh = AquaFont.height(size * d, wt) / d;
        return AquaFont.draw(ctx, s, x, cy - lh / 2, size, wt, color);
    }

    public void center(String s, float cx, float cy, float size, Weight wt, int color) {
        text(s, cx - width(s, size, wt) / 2, cy, size, wt, color);
    }

    public void right(String s, float rx, float cy, float size, Weight wt, int color) {
        text(s, rx - width(s, size, wt), cy, size, wt, color);
    }

    public String fit(String s, float max, float size, Weight wt) {
        float d = PhoneOs.get().density();
        return AquaFont.ellipsize(s, max * d, size * d, wt);
    }

    public void textFit(String s, float x, float cy, float max, float size, Weight wt, int color) {
        text(fit(s, max, size, wt), x, cy, size, wt, color);
    }

    public void centerFit(String s, float cx, float cy, float max, float size, Weight wt, int color) {
        center(fit(s, max, size, wt), cx, cy, size, wt, color);
    }

    /** Lines of a paragraph no wider than max. */
    public List<String> wrap(String s, float max, float size, Weight wt) {
        String key = Math.round(max) + "|" + size + wt.ordinal() + "|" + s;
        List<String> c = wraps.get(key);
        if (c != null) {
            return c;
        }
        if (wraps.size() > 200) {
            wraps.clear();
        }
        List<String> out = new ArrayList<>();
        for (String para : s.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : para.split(" ", -1)) {
                String t = line.isEmpty() ? word : line + " " + word;
                if (width(t, size, wt) <= max || line.isEmpty() && word.length() < 2) {
                    line.setLength(0);
                    line.append(t);
                    continue;
                }
                if (!line.isEmpty()) {
                    out.add(line.toString());
                    line.setLength(0);
                }
                String rest = word;
                while (width(rest, size, wt) > max && rest.length() > 1) {
                    int n = rest.length() - 1;
                    while (n > 1 && width(rest.substring(0, n), size, wt) > max) {
                        n--;
                    }
                    out.add(rest.substring(0, n));
                    rest = rest.substring(n);
                }
                line.append(rest);
            }
            out.add(line.toString());
        }
        wraps.put(key, out);
        return out;
    }

    /** Draws a paragraph from its top; returns its height. */
    public float paragraph(String s, float x, float y, float max, float size, Weight wt, int color, boolean centred) {
        float lh = size * 1.36f;
        List<String> l = wrap(s, max, size, wt);
        for (int i = 0; i < l.size(); i++) {
            if (centred) {
                center(l.get(i), x + max / 2, y + lh * (i + 0.5f), size, wt, color);
            } else {
                text(l.get(i), x, y + lh * (i + 0.5f), size, wt, color);
            }
        }
        return lh * l.size();
    }

    public void icon(Icon i, float cx, float cy, float size, int color) {
        R2D.icon(ctx, i, cx - size / 2, cy - size / 2, size, color);
    }

    // ------------------------------------------------------------------ surfaces

    public void fill(int color) {
        R2D.rect(ctx, 0, 0, w, h, color);
    }

    public void round(float x, float y, float rw, float rh, float r, int color) {
        R2D.round(ctx, x, y, rw, rh, r, color);
    }

    public void line(float x, float y, float lw) {
        R2D.rect(ctx, x, y, lw, 0.6f, sep);
    }

    // ------------------------------------------------------------------ controls

    /** Filled button. */
    public void button(String id, String label, @Nullable Icon icon, float x, float y, float bw, float bh, int color, int ink, Runnable run) {
        boolean down = tap(id, x, y, bw, bh, () -> {
            UiSounds.click(1.2f);
            run.run();
        });
        float p = anim("b" + id, down), hv = anim("h" + id, over(x, y, bw, bh));
        int c = Colors.lerp(color, dark ? 0xFFFFFFFF : 0xFF000000, 0.05f * hv + 0.10f * p);
        R2D.round(ctx, x, y, bw, bh, Math.min(bh / 2, 14), Colors.withAlpha(c, Colors.alpha(color)));
        float size = Math.min(16, bh * 0.4f);
        float tw = width(label, size, S), iw = icon == null ? 0 : size + (label.isEmpty() ? 0 : 7);
        float sx = x + (bw - tw - iw) / 2;
        if (icon != null) {
            icon(icon, sx + size / 2, y + bh / 2, size * 1.1f, ink);
        }
        text(label, sx + iw, y + bh / 2, size, S, ink);
    }

    public void primary(String id, String label, float x, float y, float bw, Runnable run) {
        button(id, label, null, x, y, bw, 46, accent, 0xFFFFFFFF, run);
    }

    /** Small pill, like "Get". */
    public void pill(String id, String label, float rx, float cy, int color, int ink, Runnable run) {
        float pw = Math.max(62, width(label, 14, B) + 28);
        boolean down = tap(id, rx - pw - 4, cy - 20, pw + 8, 40, run);
        float p = anim("b" + id, down);
        R2D.round(ctx, rx - pw, cy - 14, pw, 28, 14, Colors.lerp(color, 0xFF808080, 0.25f * p));
        center(label, rx - pw / 2, cy, 14, B, ink);
    }

    public void iconButton(String id, Icon i, float cx, float cy, float size, int color, Runnable run) {
        float z = Math.max(40, size + 16);
        boolean down = tap(id, cx - z / 2, cy - z / 2, z, z, () -> {
            UiSounds.click(1.2f);
            run.run();
        });
        float p = anim("b" + id, down), hv = anim("h" + id, over(cx - z / 2, cy - z / 2, z, z));
        if (hv > 0.02f) {
            R2D.circle(ctx, cx, cy, size * 0.86f, Colors.withAlpha(dark ? 0xFFFFFF : 0, 0.07f * hv));
        }
        icon(i, cx, cy, size * (1 - 0.12f * p), Colors.fade(color, 1 - 0.4f * p));
    }

    /** Round button with a filled background. */
    public void disc(String id, Icon i, float cx, float cy, float r, int color, int ink, Runnable run) {
        boolean down = tap(id, cx - r, cy - r, r * 2, r * 2, () -> {
            UiSounds.click(1.1f);
            run.run();
        });
        float p = anim("b" + id, down), hv = anim("h" + id, over(cx - r, cy - r, r * 2, r * 2));
        R2D.circle(ctx, cx, cy, r * (1 - 0.05f * p), Colors.withAlpha(Colors.lerp(color, 0xFFFFFFFF, 0.10f * hv + 0.12f * p), Colors.alpha(color)));
        icon(i, cx, cy, r * 0.95f, ink);
    }

    public void textButton(String id, String label, float x, float cy, boolean alignRight, int color, Runnable run) {
        float tw = width(label, 17, M);
        float left = alignRight ? x - tw : x;
        boolean down = tap(id, left - 8, cy - 20, tw + 16, 40, () -> {
            UiSounds.click(1.2f);
            run.run();
        });
        text(label, left, cy, 17, M, Colors.fade(color, down ? 0.4f : 1));
    }

    public void toggle(String id, boolean on, float rx, float cy, Runnable run) {
        float a = anim("t" + id, on ? 1 : 0, 200);
        float x = rx - 50, y = cy - 15;
        tap(id, x - 6, y - 6, 62, 42, () -> {
            UiSounds.toggle(!on);
            run.run();
        });
        R2D.round(ctx, x, y, 50, 30, 15, Colors.lerp(dark ? 0xFF39393D : 0xFFE1E1E6, GREEN, a));
        float kx = x + 2 + 20 * a;
        R2D.shadow(ctx, kx, y + 3, 26, 26, 13, 4, 0x40000000);
        R2D.round(ctx, kx, y + 2, 26, 26, 13, 0xFFFFFFFF);
    }

    public void slider(String id, float value, float x, float cy, float sw, int color, Consumer<Float> set) {
        float v = Math.max(0, Math.min(1, value));
        boolean held = draggable(id, x - 6, cy - 18, sw + 12, 36, (px, py, ph) -> set.accept(Math.max(0, Math.min(1, (px - 6) / sw))));
        float g = anim("s" + id, held);
        R2D.round(ctx, x, cy - 2.5f, sw, 5, 2.5f, fill);
        R2D.round(ctx, x, cy - 2.5f, Math.max(5, sw * v), 5, 2.5f, color);
        float r = 10.5f + g * 2;
        R2D.shadow(ctx, x + sw * v - r, cy - r + 1, r * 2, r * 2, r, 5, 0x50000000);
        R2D.circle(ctx, x + sw * v, cy, r, 0xFFFFFFFF);
    }

    public void segmented(String id, String[] labels, int selected, float x, float y, float sw, IntConsumer pick) {
        float n = labels.length, cw = (sw - 4) / n;
        R2D.round(ctx, x, y, sw, 34, 10, fill);
        float a = anim("seg" + id, selected, 180);
        R2D.shadow(ctx, x + 2 + cw * a, y + 3, cw, 30, 8, 4, 0x30000000);
        R2D.round(ctx, x + 2 + cw * a, y + 2, cw, 30, 8, dark ? 0xFF636369 : 0xFFFFFFFF);
        for (int i = 0; i < labels.length; i++) {
            int k = i;
            tap(id + i, x + 2 + cw * i, y, cw, 34, () -> {
                UiSounds.click(1.25f);
                pick.accept(k);
            });
            centerFit(labels[i], x + 2 + cw * (i + 0.5f), y + 17, cw - 8, 13.5f, i == selected ? S : M, text);
        }
    }

    /** A text box. Tapping it starts editing. */
    public void field(String id, Field f, float x, float y, float fw, float fh, String hint, @Nullable Icon icon) {
        boolean on = focus == f;
        R2D.round(ctx, x, y, fw, fh, Math.min(12, fh / 2), fill);
        float a = anim("f" + id, on);
        if (a > 0.02f) {
            R2D.outline(ctx, x, y, fw, fh, Math.min(12, fh / 2), 1.6f, Colors.fade(accent, a));
        }
        float tx = x + 12;
        if (icon != null) {
            icon(icon, x + 20, y + fh / 2, 15, text2);
            tx += 24;
        }
        float room = x + fw - 12 - tx, size = Math.min(17, fh * 0.44f);
        String s = f.get();
        int sel0 = f.from(), sel1 = f.to();
        float start = tx;
        draggable("field" + id, x, y, fw, fh, (px, py, ph) -> {
            if (ph == Drag.UP) {
                return;
            }
            if (focus != f) {
                focus(f);
            }
            float want = px + x - start + f.scroll;
            int i = 0;
            while (i < s.length() && width(s.substring(0, i + 1), size, R) - width(s.substring(i, i + 1), size, R) / 2 < want) {
                i++;
            }
            f.place(i, ph == Drag.MOVE);
        });
        clip(tx - 1, y, room + 3, fh);
        float cw = width(s.substring(0, Math.min(f.caret, s.length())), size, R);
        f.scroll = Math.max(0, Math.min(Math.max(0, width(s, size, R) - room), Math.max(cw - room, Math.min(f.scroll, cw))));
        float px = tx - f.scroll;
        if (s.isEmpty()) {
            textFit(hint, tx, y + fh / 2, room, size, R, text3);
        }
        if (on && sel0 != sel1) {
            float a0 = width(s.substring(0, sel0), size, R), a1 = width(s.substring(0, sel1), size, R);
            R2D.round(ctx, px + a0, y + fh / 2 - size * 0.7f, a1 - a0, size * 1.4f, 3, Colors.withAlpha(accent, 0.35f));
        }
        text(s, px, y + fh / 2, size, R, text);
        if (on && (System.currentTimeMillis() - f.blink) % 1060 < 560) {
            R2D.round(ctx, px + cw, y + fh / 2 - size * 0.68f, 2, size * 1.36f, 1, accent);
        }
        unclip();
    }

    // ------------------------------------------------------------------ lists

    /** Card behind a group of rows. */
    public void group(float x, float y, float gw, float gh) {
        R2D.round(ctx, x, y, gw, gh, 14, card);
    }

    public void header(String s, float x, float cy) {
        text(s.toUpperCase(java.util.Locale.ROOT), x, cy, 12, M, text2);
    }

    /** One row of a group; returns the y of the next. Draw the control at the right yourself. */
    public float row(String id, @Nullable Icon icon, int tile, String title, String sub, String value, boolean chevron, float x, float y, float rw, boolean last,
                     @Nullable Runnable run) {
        float rh = sub.isEmpty() ? 48 : 60;
        if (run != null) {
            boolean down = tap(id, x, y, rw, rh, () -> {
                UiSounds.click(1.2f);
                run.run();
            });
            float a = Math.max(anim("r" + id, down), 0.45f * anim("h" + id, over(x, y, rw, rh)));
            if (a > 0.02f) {
                R2D.round(ctx, x + 2, y + 2, rw - 4, rh - 4, 12, Colors.fade(fill, a));
            }
        }
        float tx = x + 16;
        if (icon != null) {
            R2D.roundGradientV(ctx, x + 14, y + rh / 2 - 15, 30, 30, 8, Colors.brighten(tile, 0.14f), tile);
            icon(icon, x + 29, y + rh / 2, 17, 0xFFFFFFFF);
            tx = x + 56;
        }
        float rx = x + rw - 14;
        if (chevron) {
            icon(Icon.CHEVRON_RIGHT, rx - 5, y + rh / 2, 13, text3);
            rx -= 18;
        }
        float vw = 0;
        if (!value.isEmpty()) {
            String v = fit(value, rw * 0.45f, 16, R);
            vw = width(v, 16, R) + 10;
            right(v, rx, y + rh / 2, 16, R, text2);
        }
        float room = rx - vw - tx;
        if (sub.isEmpty()) {
            textFit(title, tx, y + rh / 2, room, 16.5f, R, text);
        } else {
            textFit(title, tx, y + 21, room, 16.5f, M, text);
            textFit(sub, tx, y + 41, room, 13, R, text2);
        }
        if (!last) {
            line(tx, y + rh - 0.6f, x + rw - tx);
        }
        return y + rh;
    }

    /** Large title at the top of a screen; returns the y below it. */
    public float title(String s) {
        text(s, 20, top + 28, 32, B, text);
        return top + 54;
    }

    /** Title bar of a deeper screen with a back button; returns the y below it. */
    public float bar(String title, String backLabel, Runnable back) {
        float cy = top + 20;
        boolean down = tap("navback", 6, top, 34 + width(backLabel, 17, R), 40, () -> {
            UiSounds.click(1.1f);
            back.run();
        });
        int c = Colors.fade(accent, down ? 0.4f : 1);
        icon(Icon.CHEVRON_LEFT, 20, cy, 19, c);
        text(backLabel, 32, cy, 17, R, c);
        centerFit(title, w / 2, cy, w - 180, 17, S, text);
        return top + 42;
    }

    /** What to show when there is nothing to show. */
    public void empty(Icon i, String title, String body, float cy) {
        icon(i, w / 2, cy - 44, 46, text3);
        center(title, w / 2, cy, 20, S, text);
        paragraph(body, 40, cy + 16, w - 80, 14.5f, R, text2, true);
    }

    // ------------------------------------------------------------------ messages

    public void toast(String s) {
        toast = s;
        toastAt = System.currentTimeMillis();
    }

    private void drawToast() {
        float t = (System.currentTimeMillis() - toastAt) / 1000f;
        if (toast.isEmpty() || t > 2.2f) {
            return;
        }
        float a = Math.min(1, Math.min(t / 0.16f, (2.2f - t) / 0.3f));
        String s = fit(toast, w - 80, 14.5f, M);
        float tw = width(s, 14.5f, M) + 36, y = h - bottom - 72 + 10 * (1 - a);
        R2D.shadow(ctx, w / 2 - tw / 2, y + 3, tw, 38, 19, 16, Colors.withAlpha(0, 0.35f * a));
        R2D.round(ctx, w / 2 - tw / 2, y, tw, 38, 19, Colors.withAlpha(dark ? 0x34343A : 0x26262B, 0.96f * a));
        center(s, w / 2, y + 19, 14.5f, M, Colors.withAlpha(0xFFFFFF, a));
    }

    /** Asks before doing something. */
    public void confirm(String title, String body, String ok, boolean danger, Runnable yes) {
        dialog = new Dialog(title, body, ok, danger, yes, null);
        animation("dlg", 0, 160).snap(0);
    }

    /** Asks for a line of text. */
    public void ask(String title, String body, String ok, Field f, Runnable yes) {
        dialog = new Dialog(title, body, ok, false, yes, f);
        focus(f);
        animation("dlg", 0, 160).snap(0);
    }

    public boolean asking() {
        return dialog != null;
    }

    private void drawDialog() {
        Dialog d = dialog;
        if (d == null) {
            return;
        }
        float a = animation("dlg", 0, 160).target(1).get();
        block("dialog", 0, 0, w, h, null);
        R2D.rect(ctx, 0, 0, w, h, Colors.withAlpha(0, 0.45f * a));
        float dw = Math.min(290, w - 48);
        List<String> body = d.body.isEmpty() ? List.of() : wrap(d.body, dw - 40, 14, R);
        float dh = 40 + body.size() * 19 + (d.input != null ? 50 : 0) + 22 + 46;
        float x = (w - dw) / 2, y = (h - dh) / 2 + 14 * (1 - a);
        R2D.shadow(ctx, x, y + 8, dw, dh, 22, 34, Colors.withAlpha(0, 0.4f * a));
        R2D.round(ctx, x, y, dw, dh, 22, Colors.withAlpha(dark ? 0x26262A : 0xFAFAFC, a));
        centerFit(d.title, w / 2, y + 30, dw - 30, 17, S, Colors.fade(text, a));
        float cy = y + 46;
        for (String l : body) {
            center(l, w / 2, cy + 9.5f, 14, R, Colors.fade(text2, a));
            cy += 19;
        }
        if (d.input != null) {
            field("dialog", d.input, x + 20, cy + 8, dw - 40, 38, "", null);
        }
        float by = y + dh - 46;
        R2D.rect(ctx, x, by, dw, 0.6f, Colors.fade(sep, a));
        R2D.rect(ctx, w / 2, by, 0.6f, 46, Colors.fade(sep, a));
        boolean n = tap("dlgno", x, by, dw / 2, 46, () -> {
            dialog = null;
            focus = null;
        });
        boolean yy = tap("dlgyes", w / 2, by, dw / 2, 46, () -> {
            dialog = null;
            focus = null;
            d.yes.run();
        });
        center("Cancel", x + dw / 4, by + 23, 17, R, Colors.fade(accent, n ? 0.4f : a));
        center(d.ok, x + dw * 3 / 4, by + 23, 17, S, Colors.fade(d.danger ? RED : accent, yy ? 0.4f : a));
    }
}
