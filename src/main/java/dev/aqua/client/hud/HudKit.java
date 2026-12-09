package dev.aqua.client.hud;

import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Glass;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Drawing kit for HUD elements, in HUD pixels (see {@link HudManager#ratio()}): the dark glass
 * surface, text with the element's optional shadow, and {@link Row}, a capsule of icons, values and
 * units laid out left to right ({@code ⌁ 60 FPS ▮▮▮}).
 *
 * <p>Sizes were measured on the reference shots at 1080 rows: capsules are 26 px tall with
 * 14 px values and 11 px units; cards have a 10 px radius.
 */
public final class HudKit {
    private HudKit() {}

    public static final float PILL_H = 26f;
    public static final float PILL_R = 9f;
    public static final float PAD = 10f;
    public static final float VALUE = 14f;
    public static final float UNIT = 11f;
    public static final float ICON = 14f;
    public static final float GAP = 6f;
    public static final float CARD_R = 10f;
    /** Space between stacked elements in the default layout. */
    public static final float STACK = 6f;

    private static final int WHITE = 0xFFFFFFFF;

    // ------------------------------------------------------------------ surfaces

    /** The element's dark glass background (nothing when its Background is off). */
    public static void surface(DrawContext ctx, HudWidget w, float x, float y, float width, float height, float r, float alpha) {
        if (!w.showBackground() || alpha <= 0.003f) {
            return;
        }
        Glass.hud(ctx, x, y, width, height, r, w.bg(alpha));
        Paint.border(ctx, x, y, width, height, r, 1f, Colors.withAlpha(WHITE, 0.07f * alpha * w.opacity()));
    }

    // ------------------------------------------------------------------ text

    public static float lineHeight(float size, Weight wt) {
        return AquaFont.height(size, wt);
    }

    /** Draws text vertically centred on {@code cy}, with the element's text shadow; returns the advance. */
    public static float text(DrawContext ctx, @Nullable HudWidget w, String s, float x, float cy, float size, Weight wt, int color) {
        return text(ctx, w, s, x, cy, size, wt, color, 0f);
    }

    public static float text(DrawContext ctx, @Nullable HudWidget w, String s, float x, float cy, float size, Weight wt, int color,
                             float tracking) {
        float y = cy - AquaFont.height(size, wt) / 2f;
        if (w != null && w.textShadow() && Colors.alpha(color) > 4) {
            int shade = Colors.withAlpha(0xFF000000, Colors.a(color) * 0.6f);
            float off = Math.max(0.8f, size * 0.07f);
            AquaFont.draw(ctx, s, x + off * 0.6f, y + off, size, wt, shade, tracking);
        }
        return AquaFont.draw(ctx, s, x, y, size, wt, color, tracking);
    }

    public static float textRight(DrawContext ctx, @Nullable HudWidget w, String s, float right, float cy, float size, Weight wt, int color) {
        return text(ctx, w, s, right - AquaFont.width(s, size, wt), cy, size, wt, color);
    }

    public static float textCentered(DrawContext ctx, @Nullable HudWidget w, String s, float cx, float cy, float size, Weight wt, int color) {
        return text(ctx, w, s, cx - AquaFont.width(s, size, wt) / 2f, cy, size, wt, color);
    }

    public static float width(String s, float size, Weight wt) {
        return AquaFont.width(s, size, wt);
    }

    /** An icon with the element's text shadow under it. */
    public static void icon(DrawContext ctx, @Nullable HudWidget w, Icon icon, float x, float y, float size, int color) {
        if (w != null && w.textShadow()) {
            R2D.icon(ctx, icon, x + 0.6f, y + 1f, size, Colors.withAlpha(0xFF000000, Colors.a(color) * 0.5f));
        }
        R2D.icon(ctx, icon, x, y, size, color);
    }

    /** Durability colour: green when new, through amber, to red when nearly broken. */
    public static int durabilityColor(float frac) {
        frac = Math.max(0f, Math.min(1f, frac));
        return frac > 0.5f ? Colors.lerp(0xFFFFC247, 0xFF3DDC97, (frac - 0.5f) * 2f) : Colors.lerp(0xFFFF4D6D, 0xFFFFC247, frac * 2f);
    }

    /** Thin rounded bar: a dark track and a filled part. */
    public static void bar(DrawContext ctx, float x, float y, float w, float h, float frac, int color, float alpha) {
        Paint.fill(ctx, x, y, w, h, h / 2f, Colors.withAlpha(0xFF000000, 0.45f * alpha));
        if (frac > 0.001f) {
            Paint.fill(ctx, x, y, Math.max(h, w * Math.min(1f, frac)), h, h / 2f, Colors.fade(color, alpha));
        }
    }

    // ------------------------------------------------------------------ capsule rows

    /** Starts a capsule row for {@code owner} (its accent and shadow apply). */
    public static Row row(@Nullable HudWidget owner) {
        return new Row(owner);
    }

    /**
     * {@code [icon] value unit · value unit [graph]} on a capsule. Icons are accent coloured,
     * values bright, units smaller and muted.
     */
    public static final class Row {
        private enum Kind { ICON, LOGO, VALUE, UNIT, MUTED, DOT, GRAPH, ACCENT, WORDMARK, SPACE }

        private record Part(Kind kind, String text, Icon icon, Identifier tex, float[] data, int color) {}

        @Nullable private final HudWidget owner;
        private final List<Part> parts = new ArrayList<>();
        private float height = PILL_H;
        private float pad = PAD;

        private Row(@Nullable HudWidget owner) {
            this.owner = owner;
        }

        public Row height(float h) {
            this.height = h;
            return this;
        }

        public Row pad(float p) {
            this.pad = p;
            return this;
        }

        public Row icon(Icon icon) {
            parts.add(new Part(Kind.ICON, null, icon, null, null, 0));
            return this;
        }

        /** An icon in a given colour (0 = the element's accent). */
        public Row icon(Icon icon, int color) {
            parts.add(new Part(Kind.ICON, null, icon, null, null, color));
            return this;
        }

        public Row logo(Identifier tex) {
            parts.add(new Part(Kind.LOGO, null, null, tex, null, 0));
            return this;
        }

        public Row value(String s) {
            parts.add(new Part(Kind.VALUE, s, null, null, null, 0));
            return this;
        }

        public Row value(String s, int color) {
            parts.add(new Part(Kind.VALUE, s, null, null, null, color));
            return this;
        }

        /** A value in the element's accent colour. */
        public Row accent(String s) {
            parts.add(new Part(Kind.ACCENT, s, null, null, null, 0));
            return this;
        }

        public Row unit(String s) {
            parts.add(new Part(Kind.UNIT, s, null, null, null, 0));
            return this;
        }

        public Row muted(String s) {
            parts.add(new Part(Kind.MUTED, s, null, null, null, 0));
            return this;
        }

        public Row dot() {
            parts.add(new Part(Kind.DOT, null, null, null, null, 0));
            return this;
        }

        /** The letter-spaced wordmark. */
        public Row wordmark(String s) {
            parts.add(new Part(Kind.WORDMARK, s, null, null, null, 0));
            return this;
        }

        /** Extra space (HUD pixels at the standard height) between two groups. */
        public Row space(float px) {
            parts.add(new Part(Kind.SPACE, null, null, null, new float[]{px}, 0));
            return this;
        }

        /** A tiny live bar graph; values 0..1, oldest first. */
        public Row graph(float[] values) {
            parts.add(new Part(Kind.GRAPH, null, null, null, values, 0));
            return this;
        }

        public float height() {
            return height;
        }

        private float k() {
            return height / PILL_H;
        }

        public float width() {
            float w = pad * k() * 2;
            Part prev = null;
            for (Part p : parts) {
                if (prev != null) {
                    w += spacing(prev, p);
                }
                w += partWidth(p);
                prev = p;
            }
            return w;
        }

        private float spacing(Part a, Part b) {
            float k = k();
            if (a.kind == Kind.SPACE || b.kind == Kind.SPACE) {
                return 0f;
            }
            if (b.kind == Kind.UNIT) {
                return 3.5f * k;
            }
            if (a.kind == Kind.DOT || b.kind == Kind.DOT) {
                return 6f * k;
            }
            if (b.kind == Kind.GRAPH) {
                return 10f * k;
            }
            if (a.kind == Kind.ICON || a.kind == Kind.LOGO) {
                return (a.kind == Kind.LOGO ? 9f : 7f) * k;
            }
            return GAP * k;
        }

        private float partWidth(Part p) {
            float k = k();
            return switch (p.kind) {
                case ICON -> ICON * k;
                case LOGO -> height * 0.7f;
                case VALUE, ACCENT -> AquaFont.width(p.text, VALUE * k, Weight.SEMIBOLD);
                case UNIT -> AquaFont.width(p.text, UNIT * k, Weight.MEDIUM);
                case MUTED -> AquaFont.width(p.text, VALUE * k, Weight.MEDIUM);
                case WORDMARK -> AquaFont.width(p.text, 12.5f * k, Weight.BOLD, 4.6f * k);
                case GRAPH -> p.data.length * 2.5f * k - 1f * k;
                case DOT -> 3f * k;
                case SPACE -> p.data[0] * k;
            };
        }

        /** Draws the capsule at (x, y); {@code bg} draws its surface. Returns its width. */
        public float draw(DrawContext ctx, float x, float y, boolean bg, float alpha) {
            float w = width();
            float k = k();
            if (bg && owner != null) {
                surface(ctx, owner, x, y, w, height, Math.min(height / 2f, PILL_R * k), alpha);
            }
            int text = Colors.withAlpha(Tokens.textPrimary(), alpha);
            int muted = Colors.withAlpha(Tokens.textSecondary(), alpha);
            int accent = Colors.withAlpha(owner != null ? owner.accentColor() : Tokens.accent(), alpha);
            float cx = x + pad * k;
            float cy = y + height / 2f;
            Part prev = null;
            for (Part p : parts) {
                if (prev != null) {
                    cx += spacing(prev, p);
                }
                switch (p.kind) {
                    case ICON -> HudKit.icon(ctx, owner, p.icon, cx, cy - ICON * k / 2f, ICON * k,
                            p.color != 0 ? Colors.withAlpha(p.color, alpha) : accent);
                    case LOGO -> {
                        float s = height * 0.7f;
                        R2D.texture(ctx, p.tex, cx, cy - s / 2f, s, s, Colors.withAlpha(WHITE, alpha));
                    }
                    case VALUE -> text(ctx, owner, p.text, cx, cy, VALUE * k, Weight.SEMIBOLD,
                            p.color != 0 ? Colors.withAlpha(p.color, alpha) : text);
                    case ACCENT -> text(ctx, owner, p.text, cx, cy, VALUE * k, Weight.SEMIBOLD, accent);
                    case UNIT -> text(ctx, owner, p.text, cx, cy + 0.6f * k, UNIT * k, Weight.MEDIUM, muted);
                    case MUTED -> text(ctx, owner, p.text, cx, cy, VALUE * k, Weight.MEDIUM, Colors.fade(text, 0.85f));
                    case WORDMARK -> text(ctx, owner, p.text, cx, cy, 12.5f * k, Weight.BOLD, text, 4.6f * k);
                    case DOT -> Paint.circle(ctx, cx + 1.5f * k, cy, 1.5f * k, muted);
                    case GRAPH -> graph(ctx, p.data, cx, cy, k, alpha);
                    case SPACE -> {
                    }
                }
                cx += partWidth(p);
                prev = p;
            }
            return w;
        }

        private void graph(DrawContext ctx, float[] v, float x, float cy, float k, float alpha) {
            float gh = 8f * k;
            int start = owner != null && !owner.accent.on() ? Tokens.textSecondary() : Tokens.gradientStart();
            int end = owner != null && !owner.accent.on() ? Tokens.textPrimary() : Tokens.gradientEnd();
            for (int i = 0; i < v.length; i++) {
                float t = v.length > 1 ? i / (float) (v.length - 1) : 1f;
                float bh = Math.max(1.5f * k, gh * Math.max(0f, Math.min(1f, v[i])));
                int c = Colors.lerp(start, end, t);
                Paint.fill(ctx, x + i * 2.5f * k, cy + gh / 2f - bh, 1.5f * k, bh, 0.4f * k,
                        Colors.withAlpha(c, alpha * (0.45f + 0.55f * t)));
            }
        }
    }
}
