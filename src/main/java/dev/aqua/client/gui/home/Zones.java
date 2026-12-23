package dev.aqua.client.gui.home;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.gui.UiSounds;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The clickable places of a screen, collected while it is drawn: what was seen last is what can be
 * clicked. Later places lie on top of earlier ones.
 */
public final class Zones {
    private record Zone(String id, float x, float y, float w, float h, Runnable action) {}

    private final List<Zone> zones = new ArrayList<>();
    private final Map<String, Spring> hover = new HashMap<>();
    private float mx, my;

    public void begin(float mx, float my) {
        zones.clear();
        this.mx = mx;
        this.my = my;
    }

    /** Everything drawn so far is covered (by a popover): it can no longer be hovered or clicked. */
    public void cover(float mx, float my) {
        zones.clear();
        this.mx = mx;
        this.my = my;
    }

    /** Adds a place; returns how much the mouse is over it (0..1, eased). */
    public float add(String id, float x, float y, float w, float h, Runnable action) {
        zones.add(new Zone(id, x, y, w, h, action));
        boolean over = mx >= x && mx < x + w && my >= y && my < y + h;
        return hover.computeIfAbsent(id, k -> new Spring(0f, Motion.FADE)).target(over).get01();
    }

    /** Runs the topmost place at this point. */
    public boolean click(float x, float y) {
        for (int i = zones.size() - 1; i >= 0; i--) {
            Zone z = zones.get(i);
            if (x >= z.x && x < z.x + z.w && y >= z.y && y < z.y + z.h) {
                UiSounds.click(1f);
                z.action.run();
                return true;
            }
        }
        return false;
    }

    /** Middle of a place in design units, or null (used by the in-game tests). */
    public float[] center(String id) {
        for (Zone z : zones) {
            if (z.id.equals(id)) {
                return new float[]{z.x + z.w / 2f, z.y + z.h / 2f};
            }
        }
        return null;
    }
}
