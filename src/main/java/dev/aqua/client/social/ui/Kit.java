package dev.aqua.client.social.ui;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Small touch interface kit for the network's apps. Everything is laid out again each frame; areas
 * that react are declared while drawing ({@link #tap}). Coordinates are phone points.
 */
public final class Kit {
    public static final Weight R = Weight.REGULAR, M = Weight.MEDIUM, S = Weight.SEMIBOLD, B = Weight.BOLD;
    public static final int RED = 0xFFFF453A, GREEN = 0xFF30D158, ORANGE = 0xFFFF9F0A, GREY = 0xFF8E8E93, BLUE = 0xFF0A84FF;
    /** The phone may switch the apps to its light look. */
    public static BooleanSupplier darkMode = () -> true;

    public DrawContext ctx;
    public float w, h, mx, my;
    public boolean dark;
    public int bg, card, text, text2, text3, sep, fill, accent;

    private record Zone(String id, float x, float y, float w, float h, @Nullable Runnable tap, @Nullable Consumer<float[]> drag) {
        boolean has(float px, float py) {
            return px >= x && py >= y && px < x + w && py < y + h;
        }
    }

    /** A scrolling area with momentum and soft ends. */
    public static final class Scroll {
        public float at;
        float speed;
        float max;
        float x, y, w, h;
        /** Conversations keep to the newest message. */
        boolean stickToEnd;
        boolean atEnd = true;
        long seen;

        public void toEnd() {
            atEnd = true;
            at = max;
        }
    }

    /** Text being typed. */
    public static final class Field {
        final StringBuilder value = new StringBuilder();
        int caret;
        boolean all;
        final int max;
        float shift;
        @Nullable Runnable enter;
        @Nullable Runnable changed;

        public Field(int max) {
            this.max = max;
        }

        public String text() {
            return value.toString();
        }

        public void set(String s) {
            value.setLength(0);
            value.append(s, 0, Math.min(max, s.length()));
            caret = value.length();
            all = false;
        }

        public Field onEnter(Runnable r) {
            enter = r;
            return this;
        }

        public Field onChange(Runnable r) {
            changed = r;
            return this;
        }

        public void insert(String s) {
            if (all) {
                value.setLength(0);
                caret = 0;
                all = false;
            }
            for (int i = 0; i < s.length() && value.length() < max; i++) {
                char c = s.charAt(i);
                if (c >= ' ' && c != 0x7F && c != 0xA7) {
                    value.insert(caret++, c);
                }
            }
            if (changed != null) {
                changed.run();
            }
        }
    }

    private record Dialog(String title, String body, String yes, boolean danger, Runnable run) {}

    private List<Zone> zones = new ArrayList<>();
    private List<Zone> next = new ArrayList<>();
    private final Map<String, Spring> springs = new HashMap<>();
    private final Map<String, Scroll> scrolls = new HashMap<>();
    @Nullable private Zone pressed;
    @Nullable private Scroll dragging;
    private float downX, downY, lastY;
    private boolean moved;
    private long moveAt;
    @Nullable private Field focus;
    @Nullable private Dialog dialog;
    private final Spring dialogIn = new Spring(0f, Motion.STANDARD);
    private String toast = "";
    private long toastAt;
    private float offY;
    private float[] clip;
    private boolean frozen;

    // ------------------------------------------------------------------ frame

    public void begin(DrawContext c, float width, float height, float mouseX, float mouseY) {
        ctx = c;
        w = width;
        h = height;
        mx = mouseX;
        my = mouseY;
        dark = darkMode.getAsBoolean();
        bg = dark ? 0xFF0B0C10 : 0xFFF2F2F7;
        card = dark ? 0xFF1A1C22 : 0xFFFFFFFF;
        text = dark ? 0xFFFFFFFF : 0xFF0B0B0D;
        text2 = dark ? 0xFFA3A8B4 : 0xFF6C6C72;
        text3 = dark ? 0xFF6B7080 : 0xFFA9A9B0;
        sep = dark ? 0xFF2A2D36 : 0xFFDDDDE1;
        fill = dark ? 0xFF282B34 : 0xFFE6E6EB;
        accent = dark ? 0xFF2F95FF : 0xFF0A78F5;
        next.clear();
        offY = 0;
        clip = null;
        frozen = false;
    }

    public void end() {
        drawToast();
        drawDialog();
        List<Zone> t = zones;
        zones = next;
        next = t;
    }

    /** While frozen, what is drawn does not react (a page sliding away). */
    public void freeze(boolean on) {
        frozen = on;
    }

    // ------------------------------------------------------------------ input

    public boolean down(float x, float y) {
        downX = x;
        downY = lastY = y;
        moved = false;
        moveAt = System.nanoTime();
        pressed = null;
        dragging = null;
        for (int i = zones.size() - 1; i >= 0; i--) {
            if (zones.get(i).has(x, y)) {
                pressed = zones.get(i);
                break;
            }
        }
        if (pressed == null || !pressed.id.startsWith("field:")) {
            // A tap elsewhere puts the keyboard away, except on the keys beside it.
            if (pressed == null || !pressed.id.startsWith("keep:")) {
                focus = null;
            }
        }
        if (pressed != null && pressed.drag != null) {
            pressed.drag.accept(new float[]{(x - pressed.x) / pressed.w, (y - pressed.y) / pressed.h, 0});
            return true;
        }
        if (dialog == null) {
            for (Scroll s : scrolls.values()) {
                if (s.seen == Anim.frameId() || s.seen == Anim.frameId() - 1) {
                    if (x >= s.x && y >= s.y && x < s.x + s.w && y < s.y + s.h) {
                        dragging = s;
                        s.speed = 0;
                    }
                }
            }
        }
        return true;
    }

    public boolean drag(float x, float y) {
        if (pressed != null && pressed.drag != null) {
            pressed.drag.accept(new float[]{(x - pressed.x) / pressed.w, (y - pressed.y) / pressed.h, 1});
            return true;
        }
        if (!moved && Math.hypot(x - downX, y - downY) > 6) {
            moved = true;
            pressed = dragging != null ? null : pressed;
        }
        if (moved && dragging != null) {
            float dy = lastY - y;
            boolean beyond = dragging.at < 0 || dragging.at > dragging.max;
            dragging.at += dy * (beyond ? 0.4f : 1f);
            long now = System.nanoTime();
            float dt = Math.max(0.001f, (now - moveAt) / 1e9f);
            dragging.speed = dragging.speed * 0.5f + dy / dt * 0.5f;
            dragging.atEnd = dragging.at >= dragging.max - 4;
            moveAt = now;
        }
        lastY = y;
        return true;
    }

    public boolean up(float x, float y) {
        Zone p = pressed;
        pressed = null;
        if (dragging != null && System.nanoTime() - moveAt > 80_000_000L) {
            dragging.speed = 0;
        }
        dragging = null;
        if (p == null) {
            return false;
        }
        if (p.drag != null) {
            p.drag.accept(new float[]{(x - p.x) / p.w, (y - p.y) / p.h, 2});
        } else if (p.tap != null && p.has(x, y)) {
            p.tap.run();
        }
        return true;
    }

    public boolean wheel(float x, float y, float dy) {
        Scroll best = null;
        for (Scroll s : scrolls.values()) {
            if (s.seen >= Anim.frameId() - 1 && x >= s.x && y >= s.y && x < s.x + s.w && y < s.y + s.h) {
                best = s;
            }
        }
        if (best == null || best.max <= 0 || dialog != null) {
            return false;
        }
        best.speed = 0;
        best.at = Math.max(0, Math.min(best.max, best.at + dy));
        best.atEnd = best.at >= best.max - 4;
        return true;
    }

    public boolean typed(String s) {
        if (focus == null) {
            return false;
        }
        focus.insert(s);
        return true;
    }

    public boolean key(KeyInput in) {
        Field f = focus;
        if (f == null) {
            return false;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean ctrl = in.hasCtrlOrCmd();
        if (in.isPaste()) {
            f.insert(mc.keyboard.getClipboard().replaceAll("\\s+", " "));
        } else if (in.isCopy()) {
            mc.keyboard.setClipboard(f.text());
        } else if (in.isSelectAll()) {
            f.all = true;
        } else {
            switch (in.key()) {
                case GLFW.GLFW_KEY_BACKSPACE -> {
                    if (f.all) {
                        f.set("");
                    } else if (f.caret > 0) {
                        int from = f.caret - 1;
                        while (ctrl && from > 0 && f.value.charAt(from - 1) != ' ') {
                            from--;
                        }
                        f.value.delete(from, f.caret);
                        f.caret = from;
                    }
                    if (f.changed != null) {
                        f.changed.run();
                    }
                }
                case GLFW.GLFW_KEY_DELETE -> {
                    if (f.all) {
                        f.set("");
                    } else if (f.caret < f.value.length()) {
                        f.value.deleteCharAt(f.caret);
                    }
                    if (f.changed != null) {
                        f.changed.run();
                    }
                }
                case GLFW.GLFW_KEY_LEFT -> move(f, Math.max(0, f.caret - 1));
                case GLFW.GLFW_KEY_RIGHT -> move(f, Math.min(f.value.length(), f.caret + 1));
                case GLFW.GLFW_KEY_HOME -> move(f, 0);
                case GLFW.GLFW_KEY_END -> move(f, f.value.length());
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                    if (f.enter != null) {
                        f.enter.run();
                    } else {
                        focus = null;
                    }
                }
                default -> {
                    return in.key() != GLFW.GLFW_KEY_ESCAPE;
                }
            }
        }
        return true;
    }

    private static void move(Field f, int to) {
        f.caret = to;
        f.all = false;
    }

    /** Closes a question or puts the keyboard away; false if there was nothing to do. */
    public boolean back() {
        if (dialog != null) {
            dialog = null;
            return true;
        }
        if (focus != null) {
            focus = null;
            return true;
        }
        return false;
    }

    public void focus(@Nullable Field f) {
        focus = f;
    }

    @Nullable
    public Field focused() {
        return focus;
    }

    // ------------------------------------------------------------------ areas and motion

    /** Makes an area tappable; returns true while it is held. */
    public boolean tap(String id, float x, float y, float zw, float zh, Runnable run) {
        zone(new Zone(id, x, y + offY, zw, zh, run, null));
        return pressed != null && pressed.id.equals(id) && !moved;
    }

    /** An area that follows the finger: {x, y as 0..1, 0 = down, 1 = moving, 2 = up}. */
    public void drag(String id, float x, float y, float zw, float zh, Consumer<float[]> run) {
        zone(new Zone(id, x, y + offY, zw, zh, null, run));
    }

    /** Covers what was drawn before so that it does not react. */
    public void cover(float x, float y, float zw, float zh) {
        zone(new Zone("cover", x, y + offY, zw, zh, () -> {}, null));
    }

    private void zone(Zone z) {
        if (frozen) {
            return;
        }
        if (clip != null) {
            float y0 = Math.max(z.y, clip[1]), y1 = Math.min(z.y + z.h, clip[3]);
            if (y1 <= y0) {
                return;
            }
            z = new Zone(z.id, z.x, y0, z.w, y1 - y0, z.tap, z.drag);
        }
        next.add(z);
    }

    public boolean over(float x, float y, float zw, float zh) {
        float yy = y + offY;
        return !frozen && dialog == null && mx >= x && my >= yy && mx < x + zw && my < yy + zh && (clip == null || my >= clip[1] && my < clip[3]);
    }

    /** A named spring that starts at its first target. */
    public float to(String id, float target) {
        Spring s = springs.get(id);
        if (s == null) {
            springs.put(id, s = new Spring(target, Motion.STANDARD));
        }
        return s.target(target).get();
    }

    public float to(String id, boolean on) {
        return Math.max(0, Math.min(1, to(id, on ? 1f : 0f)));
    }

    /** Lets a named spring start again from a value. */
    public void restart(String id, float from) {
        springs.computeIfAbsent(id, k -> new Spring(from, Motion.STANDARD)).snap(from);
    }

    public Scroll scroll(String id) {
        return scrolls.computeIfAbsent(id, k -> new Scroll());
    }

    /** Starts a scrolling area. Draw its content from y = 0 and finish with {@link #endScroll}. */
    public Scroll beginScroll(String id, float x, float y, float sw, float sh) {
        Scroll s = scroll(id);
        s.x = x;
        s.y = y;
        s.w = sw;
        s.h = sh;
        s.seen = Anim.frameId();
        float dt = Math.min(0.05f, Anim.delta());
        if (dragging != s) {
            s.at += s.speed * dt;
            s.speed *= (float) Math.exp(-dt * 3.2f);
            if (Math.abs(s.speed) < 4) {
                s.speed = 0;
            }
            float to = Math.max(0, Math.min(s.max, s.at));
            if (to != s.at) {
                s.at += (to - s.at) * Math.min(1, dt * 14);
                s.speed *= 0.6f;
                if (Math.abs(to - s.at) < 0.3f) {
                    s.at = to;
                }
            }
        }
        R2D.pushClip(ctx, x, y, sw, sh);
        ctx.getMatrices().pushMatrix();
        float top = Math.round((y - s.at) * 2) / 2f;
        ctx.getMatrices().translate(0, top);
        offY = top;
        clip = new float[]{x, y, x + sw, y + sh};
        return s;
    }

    /** @param height how tall the content turned out */
    public void endScroll(Scroll s, float height) {
        ctx.getMatrices().popMatrix();
        R2D.popClip(ctx);
        offY = 0;
        clip = null;
        float max = Math.max(0, height - s.h);
        if (s.stickToEnd && s.atEnd && max != s.max && dragging != s) {
            s.at += max - s.max;
        }
        s.max = max;
        if (max > 0 && (dragging == s && moved || Math.abs(s.speed) > 20 || over(s.x, s.y, s.w, s.h))) {
            float len = Math.max(28, s.h * s.h / height);
            float t = Math.max(0, Math.min(1, s.at / max));
            R2D.round(ctx, s.x + s.w - 5, s.y + 4 + (s.h - 8 - len) * t, 2.6f, len, 1.3f, Colors.withAlpha(text, 0.28f));
        }
    }

    // ------------------------------------------------------------------ drawing

    public float text(String s, float x, float cy, float size, Weight wt, int color) {
        return R2D.textMid(ctx, s, x, cy, size, wt, color);
    }

    public float fit(String s, float x, float cy, float max, float size, Weight wt, int color) {
        return text(AquaFont.ellipsize(s, max, size, wt), x, cy, size, wt, color);
    }

    public void center(String s, float cx, float cy, float max, float size, Weight wt, int color) {
        R2D.textCentered(ctx, AquaFont.ellipsize(s, max, size, wt), cx, cy, size, wt, color);
    }

    public float right(String s, float x, float cy, float size, Weight wt, int color) {
        return R2D.textRight(ctx, s, x, cy, size, wt, color);
    }

    public static float width(String s, float size, Weight wt) {
        return AquaFont.width(s, size, wt);
    }

    private final Map<String, List<String>> wraps = new HashMap<>();

    /** Breaks text into lines no wider than {@code max} (remembered). */
    public List<String> wrap(String s, float max, float size, Weight wt) {
        if (wraps.size() > 900) {
            wraps.clear();
        }
        return wraps.computeIfAbsent(size + "|" + wt + "|" + Math.round(max) + "|" + s, k -> {
            List<String> out = new ArrayList<>();
            for (String para : s.split("\n", -1)) {
                StringBuilder line = new StringBuilder();
                for (String word : para.split(" ")) {
                    String t = line.isEmpty() ? word : line + " " + word;
                    if (Emoji.width(t, size, wt) <= max) {
                        line.setLength(0);
                        line.append(t);
                        continue;
                    }
                    if (!line.isEmpty()) {
                        out.add(line.toString());
                        line.setLength(0);
                    }
                    // A word longer than a line is cut.
                    String rest = word;
                    while (Emoji.width(rest, size, wt) > max && rest.length() > 1) {
                        int n = rest.length() - 1;
                        while (n > 1 && Emoji.width(rest.substring(0, n), size, wt) > max) {
                            n--;
                        }
                        out.add(rest.substring(0, n));
                        rest = rest.substring(n);
                    }
                    line.append(rest);
                }
                out.add(line.toString());
            }
            return out;
        });
    }

    /** Draws a paragraph from its top and returns its height. */
    public float paragraph(String s, float x, float y, float max, float size, Weight wt, int color, boolean centred) {
        float lh = size * 1.36f;
        List<String> lines = wrap(s, max, size, wt);
        for (int i = 0; i < lines.size(); i++) {
            float cy = y + lh * (i + 0.5f);
            if (centred) {
                R2D.textCentered(ctx, lines.get(i), x + max / 2, cy, size, wt, color);
            } else {
                text(lines.get(i), x, cy, size, wt, color);
            }
        }
        return lines.size() * lh;
    }

    public void icon(Icon i, float cx, float cy, float size, int color) {
        R2D.icon(ctx, i, cx - size / 2, cy - size / 2, size, color);
    }

    public void line(float x, float y, float lw) {
        R2D.rect(ctx, x, y, lw, 0.6f, sep);
    }

    /** Card behind a group of rows, with a barely lit upper edge. */
    public void group(float x, float y, float gw, float gh) {
        R2D.round(ctx, x, y, gw, gh, 16, card);
        if (dark) {
            R2D.outlineGradientV(ctx, x, y, gw, gh, 16, 0.7f, R2D.ALL, 0x1CFFFFFF, 0x08FFFFFF);
        }
    }

    public void header(String s, float x, float cy) {
        text(s, x, cy, 13, S, text2);
    }

    /** Highlight of a row that is held or pointed at. */
    public void glowRow(String id, boolean down, float x, float y, float rw, float rh) {
        float a = Math.max(to("p" + id, down), 0.4f * to("h" + id, over(x, y, rw, rh)));
        if (a > 0.02f) {
            R2D.round(ctx, x + 3, y + 3, rw - 6, rh - 6, 13, Colors.fade(fill, a));
        }
    }

    /** Filled button with a label. */
    public void button(String id, String label, float x, float y, float bw, float bh, int color, int onColor, boolean enabled, Runnable run) {
        boolean down = tap(id, x, y, bw, bh, () -> {
            if (enabled) {
                UiSounds.click(1.2f);
                run.run();
            }
        });
        float p = to("b" + id, down && enabled);
        float s = 1 - p * 0.03f;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x + bw / 2, y + bh / 2);
        ctx.getMatrices().scale(s, s);
        int c = Colors.lerp(color, dark ? 0xFFFFFFFF : 0xFF000000, 0.08f * to("bh" + id, enabled && over(x, y, bw, bh)));
        R2D.round(ctx, -bw / 2, -bh / 2, bw, bh, Math.min(14, bh / 2), Colors.fade(c, enabled ? 1 : 0.4f));
        R2D.textCentered(ctx, AquaFont.ellipsize(label, bw - 16, Math.min(16.5f, bh * 0.42f), S), 0, 0, Math.min(16.5f, bh * 0.42f), S, Colors.fade(onColor, enabled ? 1 : 0.5f));
        ctx.getMatrices().popMatrix();
    }

    /** Round button with an icon and, if given, a word under it. */
    public void round(String id, Icon i, String label, float cx, float cy, float r, int color, int iconColor, Runnable run) {
        boolean down = tap(id, cx - r - 4, cy - r - 4, r * 2 + 8, r * 2 + 8 + (label.isEmpty() ? 0 : 18), () -> {
            UiSounds.click(1.25f);
            run.run();
        });
        float s = (1 - 0.07f * to("b" + id, down)) * (1 + 0.03f * to("bh" + id, over(cx - r, cy - r, r * 2, r * 2)));
        R2D.circle(ctx, cx, cy, r * s, color);
        if (dark && Colors.alpha(color) > 40) {
            R2D.outlineGradientV(ctx, cx - r * s, cy - r * s, r * 2 * s, r * 2 * s, r * s, 0.7f, R2D.ALL, 0x30FFFFFF, 0x06FFFFFF);
        }
        icon(i, cx, cy, r * 0.92f * s, iconColor);
        if (!label.isEmpty()) {
            center(label, cx, cy + r + 13, r * 2 + 30, 12, M, text2);
        }
    }

    public void toggle(String id, float right, float cy, boolean on, Runnable flip) {
        float t = to("t" + id, on);
        float tw = 48, th = 29, x = right - tw, y = cy - th / 2;
        tap(id, x - 8, y - 8, tw + 16, th + 16, () -> {
            UiSounds.toggle(!on);
            flip.run();
        });
        R2D.round(ctx, x, y, tw, th, th / 2, Colors.lerp(dark ? 0xFF3A3D47 : 0xFFD8D8DE, GREEN, t));
        float k = th - 5;
        float kx = x + 2.5f + (tw - th) * t;
        R2D.shadow(ctx, kx, y + 3.5f, k, k, k / 2, 4, 0x40000000);
        R2D.circle(ctx, kx + k / 2, cy, k / 2, 0xFFFFFFFF);
    }

    /** A row with a label, an explanation and a switch; returns the y of the next. */
    public float toggleRow(String id, String title, String sub, float x, float y, float rw, boolean on, boolean last, Runnable flip) {
        float max = rw - 100;
        List<String> lines = sub.isEmpty() ? List.of() : wrap(sub, max, 13, R);
        float rh = sub.isEmpty() ? 50 : 38 + lines.size() * 17.7f;
        fit(title, x + 16, y + (sub.isEmpty() ? rh / 2 : 21), max, 16, M, text);
        for (int i = 0; i < lines.size(); i++) {
            text(lines.get(i), x + 16, y + 41 + i * 17.7f, 13, R, text2);
        }
        toggle(id, x + rw - 16, y + rh / 2, on, flip);
        if (!last) {
            line(x + 16, y + rh - 0.6f, rw - 16);
        }
        return y + rh;
    }

    public void slider(String id, float x, float cy, float sw, float value, Consumer<Float> set) {
        drag(id, x - 8, cy - 16, sw + 16, 32, p -> set.accept(Math.max(0, Math.min(1, (p[0] * (sw + 16) - 8) / sw))));
        R2D.round(ctx, x, cy - 2.5f, sw, 5, 2.5f, fill);
        R2D.round(ctx, x, cy - 2.5f, Math.max(5, sw * value), 5, 2.5f, accent);
        R2D.shadow(ctx, x + sw * value - 11, cy - 10, 22, 22, 11, 5, 0x50000000);
        R2D.circle(ctx, x + sw * value, cy, 11, 0xFFFFFFFF);
    }

    /** Text box; a tap starts editing. */
    public void field(String id, Field f, String hint, float x, float y, float fw, float fh, float size, @Nullable Icon lead) {
        boolean on = focus == f;
        float a = to("f" + id, on);
        R2D.round(ctx, x, y, fw, fh, Math.min(fh / 2, 18), Colors.lerp(fill, card, 0.25f));
        R2D.outline(ctx, x, y, fw, fh, Math.min(fh / 2, 18), 1.1f, Colors.lerp(Colors.withAlpha(text, 0.07f), accent, a));
        float tx = x + 14;
        if (lead != null) {
            icon(lead, x + 20, y + fh / 2, 15, text3);
            tx = x + 36;
        }
        float room = x + fw - 14 - tx;
        float left = tx;
        tap("field:" + id, x, y, fw, fh, () -> {
            focus = f;
            f.all = false;
            float want = mx - left + f.shift;
            int i = 0;
            while (mx >= 0 && i < f.value.length() && Emoji.width(f.value.substring(0, i + 1), size, R) < want + 3) {
                i++;
            }
            f.caret = mx >= 0 ? i : f.value.length();
        });
        String v = f.text();
        float cy = y + fh / 2;
        f.caret = Math.min(f.caret, v.length());
        float cx = Emoji.width(v.substring(0, f.caret), size, R);
        f.shift = Math.max(cx - room + 2, Math.min(f.shift, Math.max(0, cx - 4)));
        f.shift = Math.max(0, Math.min(f.shift, Math.max(0, Emoji.width(v, size, R) - room + 4)));
        if (v.isEmpty() && !on) {
            fit(hint, tx, cy, room, size, R, text3);
            return;
        }
        R2D.pushClip(ctx, tx - 1, y, room + 3, fh);
        if (v.isEmpty()) {
            fit(hint, tx, cy, room, size, R, Colors.fade(text3, 0.6f));
        }
        if (f.all && on) {
            R2D.round(ctx, tx - f.shift - 1, cy - size * 0.75f, Emoji.width(v, size, R) + 2, size * 1.5f, 3, Colors.withAlpha(accent, 0.4f));
        }
        Emoji.draw(this, v, tx - f.shift, cy, size, R, text);
        if (on && System.currentTimeMillis() % 1060 < 620) {
            R2D.round(ctx, tx - f.shift + cx - 0.4f, cy - size * 0.68f, 1.7f, size * 1.36f, 0.8f, accent);
        }
        R2D.popClip(ctx);
    }

    // ------------------------------------------------------------------ messages from the app

    public void toast(String s) {
        toast = s;
        toastAt = System.currentTimeMillis();
    }

    /** Asks before doing something. */
    public void ask(String title, String body, String yes, boolean danger, Runnable run) {
        dialog = new Dialog(title, body, yes, danger, run);
        dialogIn.snap(0);
        focus = null;
    }

    private void drawToast() {
        long age = System.currentTimeMillis() - toastAt;
        float a = to("toast", !toast.isEmpty() && age < 2600);
        if (a < 0.02f) {
            return;
        }
        List<String> l = wrap(toast, w - 96, 14, M);
        float tw = 0;
        for (String s : l) {
            tw = Math.max(tw, width(s, 14, M));
        }
        float th = 20 + l.size() * 19;
        float x = (w - tw) / 2 - 18, y = h - 92 - th + (1 - a) * 14;
        R2D.shadow(ctx, x, y + 3, tw + 36, th, 18, 16, Colors.withAlpha(0, 0.4f * a));
        R2D.round(ctx, x, y, tw + 36, th, Math.min(18, th / 2), Colors.withAlpha(dark ? 0xFF3A3E4A : 0xFF24262C, 0.97f * a));
        for (int i = 0; i < l.size(); i++) {
            R2D.textCentered(ctx, l.get(i), w / 2, y + 19.5f + i * 19, 14, M, Colors.withAlpha(0xFFFFFFFF, a));
        }
    }

    private void drawDialog() {
        Dialog d = dialog;
        if (d == null) {
            return;
        }
        float a = Math.max(0, Math.min(1, dialogIn.target(1).get()));
        R2D.rect(ctx, 0, 0, w, h, Colors.withAlpha(0, 0.5f * a));
        cover(0, 0, w, h);
        float dw = Math.min(310, w - 48);
        float body = d.body.isEmpty() ? 0 : wrap(d.body, dw - 44, 14.5f, R).size() * 14.5f * 1.36f + 8;
        float dh = 58 + body + 66;
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(w / 2, h / 2);
        float s = 1.08f - 0.08f * a;
        ctx.getMatrices().scale(s, s);
        ctx.getMatrices().translate(-w / 2, -h / 2);
        float x = (w - dw) / 2, y = (h - dh) / 2;
        R2D.shadow(ctx, x, y + 8, dw, dh, 24, 34, Colors.withAlpha(0, 0.55f * a));
        R2D.round(ctx, x, y, dw, dh, 24, Colors.fade(dark ? 0xFF23262F : 0xFFFFFFFF, a));
        R2D.outlineGradientV(ctx, x, y, dw, dh, 24, 0.8f, R2D.ALL, Colors.withAlpha(0xFFFFFFFF, 0.16f * a), Colors.withAlpha(0xFFFFFFFF, 0.04f * a));
        center(d.title, w / 2, y + 34, dw - 40, 18, S, Colors.fade(text, a));
        if (!d.body.isEmpty()) {
            paragraph(d.body, x + 22, y + 53, dw - 44, 14.5f, R, Colors.fade(text2, a), true);
        }
        ctx.getMatrices().popMatrix();
        float bw = (dw - 44) / 2;
        button("dialog:no", "Cancel", x + 16, y + dh - 60, bw, 44, fill, text, true, () -> dialog = null);
        button("dialog:yes", d.yes, x + 28 + bw, y + dh - 60, bw, 44, d.danger ? RED : accent, 0xFFFFFFFF, true, () -> {
            dialog = null;
            d.run.run();
        });
    }

    public boolean asking() {
        return dialog != null;
    }

    /** Where a named area was in the last frame, as {x, y, w, h}; null if it was not shown (used by the in-game tests). */
    public float @Nullable [] area(String id) {
        for (Zone z : zones) {
            if (z.id.equals(id)) {
                return new float[]{z.x, z.y, z.w, z.h};
            }
        }
        return null;
    }
}
