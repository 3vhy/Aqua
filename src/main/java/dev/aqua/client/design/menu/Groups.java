package dev.aqua.client.design.menu;

import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** Grouped inset lists: a heading and a rounded panel whose height follows what is drawn in it. */
final class Groups {
    /** Space between two groups. */
    static final float GAP = 22;
    static final float PAD = 16;

    interface Body {
        /** Draws the rows from (x, y); returns the bottom. */
        float draw(Gui g, float x, float y, float w);
    }

    private final Map<String, Float> heights = new HashMap<>();
    /** On a panel the rows lie straight on its glass, under a small label. */
    private final boolean bare;

    Groups() {
        this(false);
    }

    Groups(boolean bare) {
        this.bare = bare;
    }

    /** Draws one group; returns its bottom. {@code pad} is the space above and below the body. */
    float draw(Gui g, String key, @Nullable String title, float x, float y, float w, float pad, Body body) {
        if (bare) {
            if (title != null) {
                dev.aqua.client.design.Paint.sectionLabel(g.ctx, title, x, y + 7, g.alpha);
                y += 20;
            }
            return body.draw(g, x, y + pad, w) + pad;
        }
        if (title != null) {
            Skin.heading(g.ctx, title, x + 4, y, g.alpha);
            y += 24;
        }
        float h = heights.getOrDefault(key, 0f);
        if (h > 0) {
            Skin.group(g.ctx, x, y, w, h, g.alpha);
        }
        float bottom = body.draw(g, x + PAD, y + pad, w - PAD * 2) + pad;
        heights.put(key, bottom - y);
        return bottom;
    }

    float draw(Gui g, String key, @Nullable String title, float x, float y, float w, Body body) {
        return draw(g, key, title, x, y, w, 0, body);
    }
}
