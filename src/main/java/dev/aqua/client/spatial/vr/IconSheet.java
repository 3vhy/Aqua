package dev.aqua.client.spatial.vr;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.surface.GuiSurface;
import dev.aqua.client.spatial.AirPainter;
import net.minecraft.client.gui.DrawContext;

import java.util.List;

/** App icons on one texture, so each can stand in front of its panel as its own small plate. */
final class IconSheet {
    private static final int COLS = 6, CELL = 64;
    private static int count;
    private GuiSurface surface;
    private List<String> drawn = List.of();
    private boolean round;

    /** Draws the sheet if the apps changed. Call from a content's tick or render start (outside of another surface). */
    void update(List<VrApp> apps, boolean circles) {
        List<String> ids = apps.stream().map(VrApp::id).toList();
        if (surface != null && ids.equals(drawn) && circles == round) {
            return;
        }
        int rows = Math.max(1, (apps.size() + COLS - 1) / COLS);
        if (surface == null) {
            surface = new GuiSurface("vr_icons" + count++ % 4, COLS * CELL, rows * CELL, 3);
        } else {
            surface.resize(COLS * CELL, rows * CELL, 3);
        }
        drawn = ids;
        round = circles;
        surface.draw(ctx -> {
            for (int i = 0; i < apps.size(); i++) {
                plate(ctx, apps.get(i), i % COLS * CELL + 3, i / COLS * CELL + 3, CELL - 6, circles);
            }
        });
    }

    boolean ready() {
        return surface != null && surface.ready();
    }

    /** One icon standing {@code lift} blocks in front of the panel, centred on (cx, cy). */
    void draw(AirPainter p, int index, float cx, float cy, float size, float lift, float opacity) {
        if (!ready() || index >= drawn.size()) {
            return;
        }
        float w = surface.width(), h = surface.height();
        float u = index % COLS * CELL, v = index / COLS * CELL;
        float s = size * CELL / (CELL - 6f);
        p.picture(surface.texture(), cx - s / 2, cy - s / 2, s, s, u / w, v / h, (u + CELL) / w, (v + CELL) / h, lift, Colors.withAlpha(0xFFFFFF, opacity));
    }

    void close() {
        if (surface != null) {
            surface.close();
            surface = null;
            drawn = List.of();
        }
    }

    /** The icon itself: a gradient plate with a white sign and light on its upper edge. */
    static void plate(DrawContext ctx, VrApp a, float x, float y, float s, boolean circle) {
        float r = circle ? s / 2 : s * 0.27f;
        if (a.phone() != null) {
            if (circle) {
                R2D.roundGradientV(ctx, x, y, s, s, r, 0xFFE9EDF2, 0xFFB9C2CD);
                float in = s * 0.62f;
                a.phone().drawIcon(ctx, x + (s - in) / 2, y + (s - in) / 2, in, 1);
            } else {
                a.phone().drawIcon(ctx, x, y, s, 1);
            }
        } else {
            R2D.roundGradientV(ctx, x, y, s, s, r, a.top(), a.bottom());
            R2D.roundGradientV(ctx, x + s * 0.03f, y + s * 0.03f, s * 0.94f, s * 0.5f, r * 0.94f, 0x3DFFFFFF, 0x00FFFFFF);
            float in = s * 0.52f;
            R2D.icon(ctx, a.icon(), x + (s - in) / 2, y + (s - in) / 2 + s * 0.015f, in, Colors.withAlpha(0x000000, 0.16f));
            R2D.icon(ctx, a.icon(), x + (s - in) / 2, y + (s - in) / 2, in, 0xFFFFFFFF);
        }
        R2D.outlineGradientV(ctx, x, y, s, s, r, s * 0.018f, R2D.ALL, 0x8CFFFFFF, 0x14FFFFFF);
    }
}
