package dev.aqua.client.spatial.vr;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.spatial.AirContent;
import dev.aqua.client.spatial.SpatialStyle;
import net.minecraft.client.gui.DrawContext;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Base of the home's own panels and apps: drawing helpers, and controls that light up when looked at. */
public abstract class UiContent extends AirContent {
    protected static final AquaFont.Weight REGULAR = AquaFont.Weight.REGULAR, MEDIUM = AquaFont.Weight.MEDIUM, SEMI = AquaFont.Weight.SEMIBOLD;
    protected static final int INK = 0xFFF5F7FA, SOFT = 0xFFB9C0CA, FAINT = 0xFF8C95A1;

    private record Zone(String id, float x, float y, float w, float h, @Nullable Runnable click, @Nullable Consumer<Float> slide) {
        boolean has(float px, float py) {
            return px >= x && py >= y && px < x + w && py < y + h;
        }
    }

    private List<Zone> zones = new ArrayList<>();
    private final Map<String, Spring> springs = new HashMap<>();
    private boolean moving;
    @Nullable private Zone held;
    protected float mx = -1, my = -1;
    protected float scroll, scrollMax;
    private final Spring scrolled = new Spring(0, Motion.SNAPPY);

    protected static boolean glassLook() {
        VrMode m = VrMode.get();
        return m != null && m.look.is(SpatialStyle.Look.GLASS);
    }

    protected abstract void draw(DrawContext ctx, float w, float h, float delta);

    @Override
    public final void render(DrawContext ctx, int w, int h, float x, float y, float delta) {
        mx = x;
        my = y;
        zones = new ArrayList<>();
        moving = false;
        draw(ctx, w, h, delta);
    }

    @Override
    public boolean animating() {
        return moving;
    }

    /** An eased value that follows {@code target}, remembered under {@code id}. */
    protected final float ease(String id, float target) {
        Spring s = springs.computeIfAbsent(id, k -> new Spring(target, Motion.SNAPPY));
        s.target(target);
        float v = s.get();
        moving |= !s.settled();
        return v;
    }

    /** Position of a list scrolled with the wheel; call with the length that does not fit. */
    protected final float scrolled(float max) {
        scrollMax = Math.max(0, max);
        scroll = Math.max(0, Math.min(scrollMax, scroll));
        scrolled.target(scroll);
        float v = scrolled.get();
        moving |= !scrolled.settled();
        return v;
    }

    protected final boolean over(float x, float y, float w, float h) {
        return mx >= x && my >= y && mx < x + w && my < y + h;
    }

    /** Makes an area clickable and returns how much it is lit (0-1). */
    protected final float zone(String id, float x, float y, float w, float h, Runnable click) {
        zones.add(new Zone(id, x, y, w, h, click, null));
        boolean down = held != null && held.id.equals(id);
        return ease("z." + id, over(x, y, w, h) || down ? down ? 0.8f : 1 : 0);
    }

    protected final boolean pressed(String id) {
        return held != null && held.id.equals(id);
    }

    // ------------------------------------------------------------------ controls

    protected final void button(DrawContext ctx, String id, @Nullable Icon icon, String label, float x, float y, float w, float h, boolean primary, Runnable click) {
        float v = zone(id, x, y, w, h, click);
        float r = Math.min(h / 2, glassLook() ? 99 : 10);
        int fill = primary ? Colors.lerp(SpatialStyle.accent(), 0xFFFFFFFF, 0.16f * v) : Colors.withAlpha(0xFFFFFF, 0.11f + 0.13f * v);
        R2D.round(ctx, x, y, w, h, r, fill);
        float iw = icon == null ? 0 : h * 0.46f, tw = label.isEmpty() ? 0 : R2D.width(label, 11, MEDIUM);
        float gap = icon != null && tw > 0 ? 6 : 0;
        float at = x + (w - iw - gap - tw) / 2;
        if (icon != null) {
            R2D.icon(ctx, icon, at, y + (h - iw) / 2, iw, INK);
        }
        if (tw > 0) {
            R2D.textMid(ctx, label, at + iw + gap, y + h / 2, 11, MEDIUM, INK);
        }
    }

    /** A round icon button. */
    protected final float round(DrawContext ctx, String id, Icon icon, float cx, float cy, float r, boolean on, Runnable click) {
        float v = zone(id, cx - r, cy - r, r * 2, r * 2, click);
        R2D.round(ctx, cx - r, cy - r, r * 2, r * 2, r, on ? Colors.lerp(SpatialStyle.accent(), 0xFFFFFFFF, 0.15f * v) : Colors.withAlpha(0xFFFFFF, 0.10f + 0.16f * v));
        float s = r * 1.02f;
        R2D.icon(ctx, icon, cx - s / 2, cy - s / 2, s, INK);
        return v;
    }

    protected final void slider(DrawContext ctx, String id, @Nullable Icon icon, float x, float y, float w, float h, float value, Consumer<Float> set) {
        zones.add(new Zone(id, x, y, w, h, null, set));
        boolean down = pressed(id);
        float v = ease("z." + id, over(x, y, w, h) || down ? 1 : 0);
        float shown = down ? value : ease("v." + id, value);
        float r = h / 2;
        R2D.round(ctx, x, y, w, h, r, Colors.withAlpha(0xFFFFFF, 0.10f + 0.05f * v));
        float fw = h + (w - h) * Math.max(0, Math.min(1, shown));
        R2D.round(ctx, x, y, fw, h, r, Colors.withAlpha(0xFFFFFF, 0.80f + 0.14f * v));
        if (icon != null) {
            float s = h * 0.52f;
            R2D.icon(ctx, icon, x + (h - s) / 2, y + (h - s) / 2, s, 0xFF20252C);
        }
    }

    /** A thin bar to seek in. */
    protected final void seek(DrawContext ctx, String id, float x, float y, float w, float value, Consumer<Float> set) {
        zones.add(new Zone(id, x, y - 9, w, 22, null, set));
        float v = ease("z." + id, over(x, y - 9, w, 22) || pressed(id) ? 1 : 0);
        float h = 4 + 2 * v, p = Math.max(0, Math.min(1, value));
        R2D.round(ctx, x, y + 2 - h / 2, w, h, h / 2, Colors.withAlpha(0xFFFFFF, 0.18f));
        R2D.round(ctx, x, y + 2 - h / 2, Math.max(h, w * p), h, h / 2, Colors.withAlpha(0xFFFFFF, 0.92f));
        R2D.circle(ctx, x + w * p, y + 2, 5 * v, 0xFFFFFFFF);
    }

    protected final void header(DrawContext ctx, String title, float x, float y) {
        R2D.textMid(ctx, title, x, y, 18, SEMI, INK);
    }

    protected final void empty(DrawContext ctx, Icon icon, String title, String text, float cx, float cy) {
        R2D.round(ctx, cx - 26, cy - 58, 52, 52, 26, Colors.withAlpha(0xFFFFFF, 0.10f));
        R2D.icon(ctx, icon, cx - 12, cy - 44, 24, SOFT);
        R2D.textCentered(ctx, title, cx, cy + 12, 14, SEMI, INK);
        float y = cy + 32;
        for (String line : wrap(text, 330, 11)) {
            R2D.textCentered(ctx, line, cx, y, 11, REGULAR, SOFT);
            y += 15;
        }
    }

    protected static List<String> wrap(String text, float width, float size) {
        List<String> out = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            if (!line.isEmpty() && AquaFont.width(line + " " + word, size, REGULAR) > width) {
                out.add(line.toString());
                line.setLength(0);
            }
            line.append(line.isEmpty() ? "" : " ").append(word);
        }
        out.add(line.toString());
        return out;
    }

    // ------------------------------------------------------------------ input

    @Nullable
    private Zone at(float x, float y) {
        for (int i = zones.size() - 1; i >= 0; i--) {
            if (zones.get(i).has(x, y)) {
                return zones.get(i);
            }
        }
        return null;
    }

    @Override
    public void mouseDown(float x, float y, int button, int modifiers, boolean doubled) {
        if (button != 0) {
            return;
        }
        held = at(x, y);
        if (held != null && held.slide != null) {
            held.slide.accept(Math.max(0, Math.min(1, (x - held.x) / held.w)));
        } else if (held == null) {
            clickedElsewhere(x, y);
        }
    }

    protected void clickedElsewhere(float x, float y) {}

    @Override
    public void mouseDrag(float x, float y, float dx, float dy, int button) {
        if (held != null && held.slide != null) {
            held.slide.accept(Math.max(0, Math.min(1, (x - held.x) / held.w)));
        }
    }

    @Override
    public void mouseUp(float x, float y, int button) {
        Zone z = held;
        held = null;
        if (button == 0 && z != null && z.click != null && z.has(x, y)) {
            UiSounds.click(1f);
            z.click.run();
        }
    }

    @Override
    public void scroll(float x, float y, double horizontal, double vertical) {
        scroll = Math.max(0, Math.min(scrollMax, scroll - (float) vertical * 40));
    }
}
