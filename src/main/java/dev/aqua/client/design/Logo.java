package dev.aqua.client.design;

import dev.aqua.client.Aqua;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.R2D;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

/** Aqua's drop and its wordmark. The drop is a tinted body with a white shine over it (see tools/make_logo_layers.py). */
public final class Logo {
    public enum Tint implements dev.aqua.client.setting.EnumSetting.Displayable {
        ORIGINAL("Original"), ACCENT("Accent"), CUSTOM("Custom");
        private final String label;

        Tint(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    private static final Identifier BODY = Identifier.of("aqua", "textures/gui/logo_body.png");
    private static final Identifier SHINE = Identifier.of("aqua", "textures/gui/logo_shine.png");
    private static final Identifier WORD = Identifier.of("aqua", "textures/gui/word.png");
    /** Aqua's own blue. */
    public static final int ORIGINAL = 0xFF62D2F6;

    private Logo() {}

    /** The colour the player picked for the logo. */
    public static int color() {
        Tint t = Aqua.ui() == null ? Tint.ACCENT : Aqua.ui().logoTint.get();
        return switch (t) {
            case ORIGINAL -> ORIGINAL;
            case ACCENT -> Colors.lerp(Tokens.gradientEnd(), 0xFFFFFFFF, 0.10f);
            case CUSTOM -> Aqua.ui().logoColor.get() | 0xFF000000;
        };
    }

    /** The drop in a square of {@code size} centred on (cx, cy). */
    public static void draw(DrawContext ctx, float cx, float cy, float size, float alpha) {
        float x = cx - size / 2f;
        float y = cy - size / 2f;
        R2D.texture(ctx, BODY, x, y, size, size, Colors.withAlpha(color(), alpha));
        R2D.texture(ctx, SHINE, x, y, size, size, Colors.withAlpha(0xFFFFFFFF, alpha));
    }

    /** The top edge of the drop from left to right, in shares of its square from the middle. */
    private static final float[] EDGE = {-0.297f, 0.084f, -0.281f, 0.023f, -0.258f, -0.031f, -0.227f, -0.086f, -0.188f, -0.143f, -0.148f, -0.193f, -0.109f, -0.244f, -0.07f, -0.297f, -0.039f, -0.342f, -0.016f, -0.385f, 0f, -0.422f, 0.016f, -0.381f, 0.039f, -0.34f, 0.07f, -0.293f, 0.109f, -0.242f, 0.148f, -0.191f, 0.188f, -0.141f, 0.227f, -0.082f, 0.258f, -0.027f, 0.281f, 0.029f, 0.297f, 0.098f};

    /** Points along the drop's top edge: x, y and how much each faces up (0..1). */
    public static float[][] outlineTop() {
        int n = 56, last = EDGE.length / 2 - 1;
        float[][] out = new float[n + 1][];
        for (int i = 0; i <= n; i++) {
            float at = i / (float) n * last;
            int k = Math.min(last - 1, (int) at);
            float f = at - k, dx = EDGE[k * 2 + 2] - EDGE[k * 2], dy = EDGE[k * 2 + 3] - EDGE[k * 2 + 1];
            float x = EDGE[k * 2] + dx * f, up = dx / (float) Math.sqrt(dx * dx + dy * dy);
            // The tip carries the most, the steep shoulders less.
            out[i] = new float[]{x, EDGE[k * 2 + 1] + dy * f, Math.max(up * 0.95f, 1f - Math.abs(x) / 0.05f) * Math.min(1f, (0.31f - Math.abs(x)) / 0.12f)};
        }
        return out;
    }

    /** The wordmark centred on (cx, cy), {@code h} high. */
    public static void word(DrawContext ctx, float cx, float cy, float h, float alpha) {
        float w = h * 64f / 9f;
        R2D.texture(ctx, WORD, cx - w / 2f, cy - h / 2f, w, h, Colors.withAlpha(0xFFF6F5FF, alpha));
    }
}
