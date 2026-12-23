package dev.aqua.client.gui.home;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** The row of apps at the bottom of the title screen. Tiles grow as the mouse passes over them; the names are always shown. */
public final class Dock {
    /** One app: its colours run from {@code top} to {@code bottom}; {@code apart} puts a line before it. */
    public record App(HomeKit.Item item, int top, int bottom, int glyph, boolean apart) {}

    private static final float TILE = 60, PITCH = 88, SIDE = 12, GROW = 0.26f, MARGIN = 16, LINE = 20;
    public static final float HEIGHT = 104;

    private final List<Spring> size = new ArrayList<>();
    private int keyboard = -1;
    private float[] centers = new float[0];
    private float left, right, top;

    /** Top edge of the dock on a screen this high. */
    public static float top(float h) {
        return h - MARGIN - HEIGHT;
    }

    public float left() {
        return left;
    }

    public float right() {
        return right;
    }

    private void layout(List<App> apps, float w, float h) {
        while (size.size() < apps.size()) {
            size.add(new Spring(0f, new Motion(0.20f, 1f)));
        }
        float total = SIDE * 2;
        for (int i = 0; i < apps.size(); i++) {
            total += PITCH + TILE * GROW * size.get(i).get01() + (apps.get(i).apart() ? LINE : 0);
        }
        centers = new float[apps.size()];
        left = (w - total) / 2f;
        right = left + total;
        top = top(h);
        float x = left + SIDE;
        for (int i = 0; i < apps.size(); i++) {
            x += apps.get(i).apart() ? LINE : 0;
            float p = PITCH + TILE * GROW * size.get(i).get01();
            centers[i] = x + p / 2f;
            x += p;
        }
    }

    /** Middle of app {@code i} in design units. */
    public float[] center(int i) {
        return i >= 0 && i < centers.length ? new float[]{centers[i], top + SIDE + TILE / 2f} : new float[]{-1, -1};
    }

    public int hit(float mx, float my) {
        if (my < top - 6 || my > top + HEIGHT) {
            return -1;
        }
        for (int i = 0; i < centers.length; i++) {
            if (Math.abs(mx - centers[i]) < PITCH / 2f) {
                return i;
            }
        }
        return -1;
    }

    public void draw(DrawContext ctx, List<App> apps, float w, float h, float mx, float my, float pixel, float a) {
        layout(apps, w, h);
        boolean near = my > top - 20 && my < top + HEIGHT + MARGIN;
        int over = hit(mx, my);
        for (int i = 0; i < apps.size(); i++) {
            float t = near ? Math.max(0f, 1f - Math.abs(mx - centers[i]) / (PITCH * 1.7f)) : i == keyboard ? 1f : 0f;
            size.get(i).target(Motion.reduced() ? 0f : t * t * (3 - 2 * t));
        }
        float y = top + (1f - a) * 40f;
        HomeGlass.panel(ctx, left, y, right - left, HEIGHT, 28, 0.42f, a);
        int atlas = Math.round(TILE * 0.54f * 1.12f * pixel);
        for (int i = 0; i < apps.size(); i++) {
            App app = apps.get(i);
            float s = TILE * (1f + GROW * size.get(i).get01());
            float cx = centers[i], bottom = y + SIDE + TILE;
            if (app.apart()) {
                R2D.round(ctx, cx - PITCH / 2f - LINE / 2f, y + 20, 1, HEIGHT - 40, 0.5f, Colors.withAlpha(0xFFFFFF, 0.28f * a));
            }
            boolean hot = i == over || i == keyboard && !near;
            HomeGlass.tile(ctx, app.item().icon(), cx - s / 2f, bottom - s, s, atlas, app.top(), app.bottom(), app.glyph(), hot ? 1f : 0f, a);
            if (i == keyboard && !near) {
                R2D.outline(ctx, cx - s / 2f - 3, bottom - s - 3, s + 6, s + 6, s * 0.235f + 3, 2, Colors.withAlpha(0xFFFFFF, 0.85f * a));
            }
            R2D.textCentered(ctx, app.item().label(), cx, y + SIDE + TILE + 16, 13f, hot ? Weight.SEMIBOLD : Weight.MEDIUM,
                    Colors.withAlpha(hot ? HomeGlass.TEXT : HomeGlass.SOFT, a));
        }
    }

    public boolean key(List<App> apps, int key) {
        switch (key) {
            case GLFW.GLFW_KEY_RIGHT, GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_TAB -> keyboard = (keyboard + 1) % apps.size();
            case GLFW.GLFW_KEY_LEFT, GLFW.GLFW_KEY_UP -> keyboard = keyboard <= 0 ? apps.size() - 1 : keyboard - 1;
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> {
                if (keyboard < 0 || keyboard >= apps.size()) {
                    return false;
                }
                run(apps.get(keyboard).item());
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    public static void run(HomeKit.Item it) {
        UiSounds.click(1f);
        it.action().run();
    }
}
