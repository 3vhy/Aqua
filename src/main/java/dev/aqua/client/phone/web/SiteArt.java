package dev.aqua.client.phone.web;

import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.DrawContext;

/** Our own plain pictures for web apps: what the site is for, not its logo. */
enum SiteArt {
    VIDEO(0xFFFF5A4F, 0xFFD3202B), SHORT(0xFF3B3F52, 0xFF14161F), DANCE(0xFF2B2140, 0xFF0C0A14), PHOTO(0xFFFF9A5A, 0xFFB63DC9), SEARCH(0xFFFFFFFF, 0xFFE9EDF3),
    MAP(0xFFA6DE9A, 0xFF5DB36B), CHAT(0xFF7C8CFF, 0xFF4A55D9), LIVE(0xFFA778FF, 0xFF6A35D6), LETTER(0xFF5AA9F5, 0xFF2563D9), WIKI(0xFFF4F4F6, 0xFFD9DADF), BOARD(0xFFFF8A4C, 0xFFE4502A),
    BLOCK(0xFF8FD16A, 0xFF4F9B3B);

    final int top, bottom;

    SiteArt(int top, int bottom) {
        this.top = top;
        this.bottom = bottom;
    }

    void draw(DrawContext c, float x, float y, float s, float a, String name, int color) {
        int t = color == 0 ? top : Colors.brighten(color, 0.16f), b = color == 0 ? bottom : color;
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.fade(t, a), Colors.fade(b, a));
        int white = Colors.withAlpha(0xFFFFFF, a);
        float cx = x + s / 2, cy = y + s / 2;
        switch (this) {
            case VIDEO -> {
                R2D.round(c, x + s * 0.18f, y + s * 0.27f, s * 0.64f, s * 0.46f, s * 0.13f, white);
                R2D.icon(c, Icon.PLAY, cx - s * 0.13f, cy - s * 0.14f, s * 0.28f, Colors.fade(b, a));
            }
            case SHORT -> {
                R2D.round(c, x + s * 0.31f, y + s * 0.18f, s * 0.38f, s * 0.64f, s * 0.10f, Colors.withAlpha(0xFF4D5E, a));
                R2D.icon(c, Icon.PLAY, cx - s * 0.12f, cy - s * 0.13f, s * 0.26f, white);
            }
            case DANCE -> {
                R2D.icon(c, Icon.NOTE, x + s * 0.225f, y + s * 0.235f, s * 0.54f, Colors.withAlpha(0x39E0E6, a));
                R2D.icon(c, Icon.NOTE, x + s * 0.265f, y + s * 0.265f, s * 0.54f, Colors.withAlpha(0xFF3D6E, a));
                R2D.icon(c, Icon.NOTE, x + s * 0.245f, y + s * 0.25f, s * 0.54f, white);
            }
            case PHOTO -> {
                R2D.round(c, x + s * 0.20f, y + s * 0.20f, s * 0.60f, s * 0.60f, s * 0.12f, white);
                R2D.circle(c, x + s * 0.38f, y + s * 0.38f, s * 0.07f, Colors.withAlpha(0xFFB63A, a));
                R2D.line(c, x + s * 0.30f, y + s * 0.68f, x + s * 0.45f, y + s * 0.51f, s * 0.07f, Colors.fade(b, a));
                R2D.line(c, x + s * 0.45f, y + s * 0.51f, x + s * 0.55f, y + s * 0.62f, s * 0.07f, Colors.fade(b, a));
                R2D.line(c, x + s * 0.53f, y + s * 0.60f, x + s * 0.61f, y + s * 0.52f, s * 0.07f, Colors.fade(b, a));
                R2D.line(c, x + s * 0.61f, y + s * 0.52f, x + s * 0.71f, y + s * 0.68f, s * 0.07f, Colors.fade(b, a));
            }
            case SEARCH -> {
                R2D.ring(c, x + s * 0.45f, y + s * 0.45f, s * 0.20f, s * 0.085f, Colors.withAlpha(0x2F7BEA, a));
                R2D.line(c, x + s * 0.60f, y + s * 0.60f, x + s * 0.76f, y + s * 0.76f, s * 0.10f, Colors.withAlpha(0xF2A33A, a));
            }
            case MAP -> {
                R2D.line(c, x + s * 0.20f, y + s * 0.80f, x + s * 0.80f, y + s * 0.30f, s * 0.10f, Colors.withAlpha(0xFFFFFF, 0.85f * a));
                R2D.line(c, x + s * 0.22f, y + s * 0.34f, x + s * 0.62f, y + s * 0.78f, s * 0.06f, Colors.withAlpha(0xFFE38A, 0.95f * a));
                R2D.circle(c, cx, y + s * 0.40f, s * 0.17f, Colors.withAlpha(0xE4453A, a));
                R2D.line(c, cx - s * 0.07f, y + s * 0.51f, cx, y + s * 0.70f, s * 0.07f, Colors.withAlpha(0xE4453A, a));
                R2D.line(c, cx + s * 0.07f, y + s * 0.51f, cx, y + s * 0.70f, s * 0.07f, Colors.withAlpha(0xE4453A, a));
                R2D.circle(c, cx, y + s * 0.40f, s * 0.065f, white);
            }
            case CHAT -> {
                R2D.round(c, x + s * 0.18f, y + s * 0.24f, s * 0.64f, s * 0.44f, s * 0.17f, white);
                R2D.line(c, x + s * 0.34f, y + s * 0.62f, x + s * 0.30f, y + s * 0.77f, s * 0.08f, white);
                for (int i = -1; i <= 1; i++) {
                    R2D.circle(c, cx + i * s * 0.15f, y + s * 0.46f, s * 0.045f, Colors.fade(b, a));
                }
            }
            case LIVE -> {
                R2D.round(c, x + s * 0.17f, y + s * 0.24f, s * 0.66f, s * 0.44f, s * 0.08f, white);
                R2D.round(c, x + s * 0.36f, y + s * 0.73f, s * 0.28f, s * 0.06f, s * 0.03f, white);
                R2D.circle(c, x + s * 0.70f, y + s * 0.34f, s * 0.045f, Colors.withAlpha(0xFF3B30, a));
                R2D.icon(c, Icon.PULSE, x + s * 0.33f, y + s * 0.29f, s * 0.34f, Colors.fade(b, a));
            }
            case WIKI -> {
                int ink = Colors.withAlpha(0x3A3D46, a);
                R2D.round(c, x + s * 0.22f, y + s * 0.24f, s * 0.27f, s * 0.52f, s * 0.05f, ink);
                R2D.round(c, x + s * 0.51f, y + s * 0.24f, s * 0.27f, s * 0.52f, s * 0.05f, ink);
                for (int i = 0; i < 3; i++) {
                    R2D.round(c, x + s * 0.27f, y + s * (0.34f + i * 0.12f), s * 0.17f, s * 0.035f, s * 0.017f, white);
                    R2D.round(c, x + s * 0.56f, y + s * (0.34f + i * 0.12f), s * 0.17f, s * 0.035f, s * 0.017f, white);
                }
            }
            case BOARD -> {
                for (int i = 0; i < 3; i++) {
                    R2D.round(c, x + s * 0.20f, y + s * (0.24f + i * 0.19f), s * (i == 1 ? 0.60f : 0.48f), s * 0.13f, s * 0.065f, Colors.withAlpha(0xFFFFFF, (i == 1 ? 1 : 0.75f) * a));
                }
            }
            case BLOCK -> R2D.icon(c, Icon.BOX, x + s * 0.21f, y + s * 0.21f, s * 0.58f, white);
            case LETTER -> {
                String l = name.isBlank() ? "?" : name.substring(0, 1).toUpperCase(java.util.Locale.ROOT);
                R2D.textCentered(c, l, cx, cy, Math.round(s * 0.5f), Ui.S, white);
            }
        }
    }
}
