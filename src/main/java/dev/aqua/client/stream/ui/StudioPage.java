package dev.aqua.client.stream.ui;

import dev.aqua.client.render.Glass;
import dev.aqua.client.render.font.AquaFont.Weight;

/** One page of the giveaway window. */
abstract class StudioPage {
    protected final StudioScreen screen;

    StudioPage(StudioScreen screen) {
        this.screen = screen;
    }

    abstract void draw(Kit k, float x, float y, float w, float h);

    /** Escape: closes something open on the page first. Returns whether there was something. */
    boolean back() {
        return false;
    }

    void closed() {}

    static void title(Kit k, float x, String title, String sub, float room) {
        k.text(title, x, 40, 24, Weight.BOLD, Kit.TEXT);
        if (!sub.isEmpty()) {
            k.cut(sub, x, 64, 13, Weight.MEDIUM, Kit.DIM, room);
        }
    }

    static void card(Kit k, float x, float y, float w, float h) {
        Glass.card(k.ctx, x, y, w, h, 16, k.alpha, 0.25f, 0);
    }

    static void label(Kit k, String s, float x, float cy) {
        k.text(s, x, cy, 12.5f, Weight.SEMIBOLD, Kit.DIM);
    }

    /** A line with a name on the left and a switch on the right. */
    static void row(Kit k, String id, float x, float cy, float w, String name, boolean on, Runnable click) {
        k.cut(name, x, cy, 13.5f, Weight.MEDIUM, Kit.SOFT, w - Kit.TOGGLE_W - 12);
        k.toggle(id, x + w - Kit.TOGGLE_W, cy, on, click);
    }
}
