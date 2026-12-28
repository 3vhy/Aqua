package dev.aqua.client.design.menu;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;

/** A scrolled view: where it is, where it glides to, and how tall its content was last frame. */
final class Scroller {
    interface Content {
        /** Draws the content scrolled by {@code offset}; returns its height. */
        float draw(Gui g, float offset);
    }

    private final Spring pos = new Spring(0f, Motion.GLIDE);
    private float target;
    private float content;

    void to(float y) {
        target = y;
    }

    float at() {
        return pos.peek();
    }

    float content() {
        return content;
    }

    /** Draws one frame of a view {@code h} high; {@code tail} is free space kept under the content. */
    void frame(Gui g, float x, float y, float w, float h, float tail, float step, Content c) {
        target = Math.max(0, Math.min(Math.max(0, content - h), target));
        pos.target(target);
        content = c.draw(g, pos.get()) + tail;
        float wheel = g.scrollIn(x, y, w, h);
        if (wheel != 0) {
            target -= wheel * step;
        }
    }
}
