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

    /** The wordmark centred on (cx, cy), {@code h} high. */
    public static void word(DrawContext ctx, float cx, float cy, float h, float alpha) {
        float w = h * 64f / 9f;
        R2D.texture(ctx, WORD, cx - w / 2f, cy - h / 2f, w, h, Colors.withAlpha(0xFFF6F5FF, alpha));
    }
}
