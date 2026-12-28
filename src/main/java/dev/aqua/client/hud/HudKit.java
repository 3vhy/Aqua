package dev.aqua.client.hud;

import dev.aqua.client.Aqua;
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
 * Drawing kit for HUD elements, in HUD pixels (see {@link HudManager#ratio()}): the liquid glass
 * surface, text with equal-width digits and the element's optional shadow, and {@link Row}, a line
 * of icons, values and units laid out left to right ({@code 60 FPS}).
 *
 * <p>One set of sizes for every element, so a column of them lines up: capsules are 32 tall with 16
 * high values and 13 high units, cards have a 14 radius and 14 padding, neighbours sit 8 apart.
 */
public final class HudKit {
    private HudKit() {}

    public static final float PILL_H = 32f;
    public static final float PILL_R = 16f;
    public static final float PAD = 13f;
    public static final float VALUE = 16f;
    public static final float UNIT = 12.5f;
    public static final float ICON = 16f;
    public static final float GAP = 7f;
    public static final float CARD_R = 14f;
    public static final float CARD_PAD = 13f;
    /** Body and caption text on cards. */
    public static final float BODY = 14.5f;
    public static final float SMALL = 12.5f;
    public static final float CAPTION = 11.5f;
    /** Space between stacked elements in the default layout, and from the screen's edge. */
    public static final float STACK = 8f;
    public static final float MARGIN = 12f;

    private static final int WHITE = 0xFFFFFFFF;

    /** GUI units per unit being drawn, so text is measured with the same glyphs it is drawn with. */
    private static float unit = 1f;

    /** Sets the drawing unit for {@link #width} and {@link #lineHeight}; returns the previous one. */
    public static float measureIn(float guiPerUnit) {
        float old = unit;
        unit = guiPerUnit > 0 ? guiPerUnit : 1f;
        return old;
    }

    // ------------------------------------------------------------------ surfaces

    /** The element's glass background (nothing when its Background is off). */
    public static void surface(DrawContext ctx, HudWidget w, float x, float y, float width, float height, float r, float alpha) {
        if (!w.showBackground() || alpha <= 0.003f) {
            return;
        }
        glass(ctx, x, y, width, height, r, alpha, (float) w.bgOpacity.d(), 1f);
    }

    /**
     * Liquid glass for the HUD: the bent, softly blurred world, a neutral smoke tint that keeps
     * white text readable on a bright sky, a lit rim and a soft shadow.
     *
     * @param strength 0 = clear, 1 = dark and solid
     * @param px       size of one HUD pixel in the units being drawn (rim and shadow sizes)
     */
    public static void glass(DrawContext ctx, float x, float y, float w, float h, float r, float alpha, float strength, float px) {
        if (alpha <= 0.003f || w <= 0 || h <= 0) {
            return;
        }
        r = Math.min(r, Math.min(w, h) / 2f);
        int base = smoke();
        if (!Glass.hud()) {
            R2D.round(ctx, x, y, w, h, r, Colors.withAlpha(base, (0.35f + 0.6f * strength) * alpha));
            Paint.border(ctx, x, y, w, h, r, px, Colors.withAlpha(WHITE, 0.09f * alpha));
            return;
        }
        if (Aqua.ui().shadows()) {
            R2D.shadow(ctx, x, y + 2 * px, w, h, r, 9 * px, Colors.withAlpha(0xFF000000, 0.20f * alpha));
        }
        float tint = 0.10f + 0.52f * strength;
        R2D.glass(ctx, x, y, w, h, r, R2D.ALL, 0.22f, Colors.withAlpha(WHITE, alpha), Colors.withAlpha(base, (0.5f + tint * 0.5f) * alpha));
        R2D.roundGradientV(ctx, x, y, w, h, r, Colors.withAlpha(Colors.lerp(base, WHITE, 0.13f), tint * 0.86f * alpha),
                Colors.withAlpha(base, tint * alpha));
        R2D.outlineGradientV(ctx, x, y, w, h, r, 1.1f * px, R2D.ALL, Colors.withAlpha(WHITE, 0.38f * alpha), Colors.withAlpha(WHITE, 0.10f * alpha));
    }

    /** Near-black with a hint of the theme: the colour HUD glass is smoked with. */
    public static int smoke() {
        return Colors.lerp(0xFF0B0E13, Aqua.theme().background(), 0.35f) | 0xFF000000;
    }

    /** A shallow well inside a glass card (slots, tracks). */
    public static void well(DrawContext ctx, float x, float y, float w, float h, float r, float alpha) {
        Paint.fill(ctx, x, y, w, h, r, Colors.withAlpha(WHITE, 0.075f * alpha));
    }

    /** A hairline across a card. */
    public static void rule(DrawContext ctx, float x, float y, float w, float alpha) {
        Paint.fill(ctx, x, y, w, 1f, 0, Colors.withAlpha(WHITE, 0.10f * alpha));
    }

    // ------------------------------------------------------------------ text

    public static float lineHeight(float size, Weight wt) {
        return AquaFont.height(size * unit, wt) / unit;
    }

    /** Draws text vertically centred on {@code cy}, with the element's text shadow; returns the advance. */
    public static float text(DrawContext ctx, @Nullable HudWidget w, String s, float x, float cy, float size, Weight wt, int color) {
        return text(ctx, w, s, x, cy, size, wt, color, 0f);
    }

    public static float text(DrawContext ctx, @Nullable HudWidget w, String s, float x, float cy, float size, Weight wt, int color,
                             float tracking) {
        float y = cy - lineHeight(size, wt) / 2f;
        AquaFont.tabular(true);
        // Text without glass behind it always gets a shadow, or it would vanish against the sky.
        if (w != null && (w.textShadow() || !w.showBackground()) && Colors.alpha(color) > 4) {
            int shade = Colors.withAlpha(0xFF000000, Colors.a(color) * 0.55f);
            float off = Math.max(0.9f, size * 0.075f);
            AquaFont.draw(ctx, s, x + off * 0.5f, y + off, size, wt, shade, tracking);
        }
        float adv = AquaFont.draw(ctx, s, x, y, size, wt, color, tracking);
        AquaFont.tabular(false);
        return adv;
    }

    public static float textRight(DrawContext ctx, @Nullable HudWidget w, String s, float right, float cy, float size, Weight wt, int color) {
        return text(ctx, w, s, right - width(s, size, wt), cy, size, wt, color);
    }

    public static float textCentered(DrawContext ctx, @Nullable HudWidget w, String s, float cx, float cy, float size, Weight wt, int color) {
        return text(ctx, w, s, cx - width(s, size, wt) / 2f, cy, size, wt, color);
    }

    public static float width(String s, float size, Weight wt) {
        return width(s, size, wt, 0f);
    }

    public static float width(String s, float size, Weight wt, float tracking) {
        AquaFont.tabular(true);
        float w = AquaFont.width(s, size * unit, wt) / unit + tracking * Math.max(0, s.length() - 1);
        AquaFont.tabular(false);
        return w;
    }

    /** {@code s}, shortened with an ellipsis to fit {@code maxWidth}. */
    public static String fit(String s, float maxWidth, float size, Weight wt) {
        AquaFont.tabular(true);
        String out = AquaFont.ellipsize(s, maxWidth * unit, size * unit, wt);
        AquaFont.tabular(false);
        return out;
    }

    /** An icon with the element's text shadow under it. */
    public static void icon(DrawContext ctx, @Nullable HudWidget w, Icon icon, float x, float y, float size, int color) {
        if (w != null && (w.textShadow() || !w.showBackground())) {
            R2D.icon(ctx, icon, x + 0.6f, y + 1.1f, size, Colors.withAlpha(0xFF000000, Colors.a(color) * 0.45f));
        }
        R2D.icon(ctx, icon, x, y, size, color);
    }

    /** A rounded square with an icon on it, in {@code tone}: the leading tile of cards. */
    public static void tile(DrawContext ctx, Icon icon, float x, float y, float size, int tone, float alpha) {
        float r = size * 0.3f;
        boolean own = tone == Tokens.accent() || tone == Colors.lerp(Tokens.accent(), 0xFFFFFFFF, 0.22f);
        Paint.gradientV(ctx, x, y, size, size, r, Colors.withAlpha(own ? Tokens.gradientEnd() : Colors.lerp(tone, WHITE, 0.18f), alpha),
                Colors.withAlpha(own ? Tokens.gradientStart() : tone, alpha));
        Paint.borderV(ctx, x, y, size, size, r, 1f, Colors.withAlpha(WHITE, 0.35f * alpha), Colors.withAlpha(WHITE, 0.05f * alpha));
        float l = 0.2126f * Colors.r(tone) + 0.7152f * Colors.g(tone) + 0.0722f * Colors.b(tone);
        float s = size * 0.56f;
        R2D.icon(ctx, icon, x + (size - s) / 2f, y + (size - s) / 2f, s, Colors.withAlpha(l > 0.66f ? 0xFF15181E : WHITE, alpha));
    }

    /** A card's heading: accent icon and title on one line {@link #HEAD} tall, with a rule under it. */
    public static void header(DrawContext ctx, HudWidget w, Icon icon, String title, String right, float width, float alpha) {
        float cy = HEAD / 2f + 1f;
        icon(ctx, w, icon, CARD_PAD, cy - 7.5f, 15, Colors.withAlpha(w.accentColor(), alpha));
        text(ctx, w, title, CARD_PAD + 23, cy, BODY, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), alpha));
        if (!right.isEmpty()) {
            textRight(ctx, w, right, width - CARD_PAD, cy, SMALL, Weight.MEDIUM, Colors.withAlpha(muted(), alpha));
        }
        rule(ctx, CARD_PAD, HEAD, width - CARD_PAD * 2, alpha);
    }

    public static float headerWidth(String title, String right) {
        return CARD_PAD * 2 + 23 + width(title, BODY, Weight.SEMIBOLD) + (right.isEmpty() ? 0 : 16 + width(right, SMALL, Weight.MEDIUM));
    }

    public static final float HEAD = 34f;

    /** An item's count or wear, in the HUD's own type, over an icon drawn at (x, y). */
    public static void itemOverlay(DrawContext ctx, net.minecraft.item.ItemStack st, float x, float y, float size, float alpha) {
        if (st.isItemBarVisible()) {
            float frac = st.getItemBarStep() / 13f;
            int c = st.isDamageable() ? durabilityColor(1f - st.getDamage() / (float) st.getMaxDamage()) : st.getItemBarColor() | 0xFF000000;
            Paint.fill(ctx, x + size * 0.1f, y + size - 2f, size * 0.8f, 3f, 1.5f, Colors.withAlpha(0xFF000000, 0.55f * alpha));
            Paint.fill(ctx, x + size * 0.1f, y + size - 2f, Math.max(3f, size * 0.8f * frac), 3f, 1.5f, Colors.withAlpha(c, alpha));
        }
        if (st.getCount() > 1) {
            String n = String.valueOf(st.getCount());
            float s = size * 0.5f;
            float tx = x + size + 1.5f - width(n, s, Weight.BOLD);
            text(ctx, null, n, tx + 0.7f, y + size * 0.86f + 1.1f, s, Weight.BOLD, Colors.withAlpha(0xFF000000, 0.75f * alpha));
            text(ctx, null, n, tx, y + size * 0.86f, s, Weight.BOLD, Colors.withAlpha(WHITE, alpha));
        }
    }

    /** An item {@code size} units square with its top-left at (x, y). */
    public static void item(DrawContext ctx, net.minecraft.item.ItemStack st, float x, float y, float size) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, y);
        ctx.getMatrices().scale(size / 16f, size / 16f);
        ctx.drawItem(st, 0, 0);
        ctx.getMatrices().popMatrix();
    }

    // ------------------------------------------------------------------ bars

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

    /** A thin bar in the accent's gradient, from its deep end to its bright one, on a faint track. */
    public static void meter(DrawContext ctx, @Nullable HudWidget w, float x, float y, float width, float h, float frac, float alpha) {
        Paint.fill(ctx, x, y, width, h, h / 2f, Colors.withAlpha(WHITE, 0.13f * alpha));
        if (frac > 0.001f) {
            boolean plain = w != null && !w.accented();
            Paint.gradientH(ctx, x, y, Math.max(h, width * Math.min(1f, frac)), h, h / 2f,
                    Colors.withAlpha(plain ? 0xFFB9BDC9 : Tokens.gradientStart(), alpha), Colors.withAlpha(plain ? WHITE : Tokens.gradientEnd(), alpha));
        }
    }

    // ------------------------------------------------------------------ capsule rows

    /** Starts a capsule row for {@code owner} (its accent and shadow apply). */
    public static Row row(@Nullable HudWidget owner) {
        return new Row(owner);
    }

    /**
     * {@code [icon] value unit · value unit [graph]} on a capsule. Icons are accent coloured,
     * values bright, units smaller and muted. Given more width than it needs ({@link #draw} with a
     * width), the graph moves to the right edge, so stacked capsules can share one width.
     */
    public static final class Row {
        private enum Kind { ICON, LOGO, VALUE, UNIT, MUTED, DOT, GRAPH, METER, ACCENT, WORDMARK, SPACE }

        private record Part(Kind kind, String text, Icon icon, Identifier tex, float[] data, int color) {}

        @Nullable private final HudWidget owner;
        private final List<Part> parts = new ArrayList<>(8);
        private float height = PILL_H;
        private float pad = PAD;
        private RowWidget.Size size = RowWidget.Size.STANDARD;
        private String caption = "";
        /** The width of the parts, measured once. */
        private float measured = -1f;

        static final float COMPACT_H = 24f;
        static final float EXPANDED_H = 52f;
        private static final float TILE = 32f;

        private Row(@Nullable HudWidget owner) {
            this.owner = owner;
        }

        private Row part(Kind k, String text, Icon icon, Identifier tex, float[] data, int color) {
            parts.add(new Part(k, text, icon, tex, data, color));
            return this;
        }

        Row size(RowWidget.Size s) {
            size = s;
            if (s == RowWidget.Size.COMPACT) {
                height = COMPACT_H;
            }
            return this;
        }

        /** Called when every part is in. */
        void done(String caption) {
            this.caption = caption;
            if (size == RowWidget.Size.COMPACT) {
                parts.removeIf(p -> p.kind == Kind.GRAPH || p.kind == Kind.METER);
            }
        }

        private boolean expanded() {
            return size == RowWidget.Size.EXPANDED;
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
            return part(Kind.ICON, null, icon, null, null, 0);
        }

        /** An icon in a given colour (0 = the element's accent). */
        public Row icon(Icon icon, int color) {
            return part(Kind.ICON, null, icon, null, null, color);
        }

        public Row logo(Identifier tex) {
            return part(Kind.LOGO, null, null, tex, null, 0);
        }

        public Row value(String s) {
            return part(Kind.VALUE, s, null, null, null, 0);
        }

        public Row value(String s, int color) {
            return part(Kind.VALUE, s, null, null, null, color);
        }

        /** A value in the element's accent colour. */
        public Row accent(String s) {
            return part(Kind.ACCENT, s, null, null, null, 0);
        }

        public Row unit(String s) {
            return part(Kind.UNIT, s, null, null, null, 0);
        }

        public Row muted(String s) {
            return part(Kind.MUTED, s, null, null, null, 0);
        }

        public Row dot() {
            return part(Kind.DOT, null, null, null, null, 0);
        }

        /** The letter-spaced wordmark. */
        public Row wordmark(String s) {
            return part(Kind.WORDMARK, s, null, null, null, 0);
        }

        /** Extra space (HUD pixels at the standard height) between two groups. */
        public Row space(float px) {
            return part(Kind.SPACE, null, null, null, new float[]{px}, 0);
        }

        /** Nothing yet but a leading icon: whether a separator is needed before the next value. */
        public boolean empty() {
            return parts.size() <= 1;
        }

        /** A tiny live bar graph; values 0..1, oldest first. */
        public Row graph(float[] values) {
            return part(Kind.GRAPH, null, null, null, values, 0);
        }

        /** A short bar in the accent's gradient, 0..1 full. */
        public Row meter(float frac) {
            return part(Kind.METER, null, null, null, new float[]{frac}, 0);
        }

        public float height() {
            return expanded() ? EXPANDED_H : height;
        }

        /** Size of the parts: the capsule's height, or larger values on the expanded card. */
        private float k() {
            return expanded() ? 1.16f : height / PILL_H;
        }

        /** The width of the parts without the padding at the ends. */
        public float contentWidth() {
            if (measured >= 0f) {
                return measured;
            }
            float w = 0;
            Part prev = null;
            for (int i = expanded() ? 1 : 0; i < parts.size(); i++) {
                Part p = parts.get(i);
                if (prev != null) {
                    w += spacing(prev, p);
                }
                w += partWidth(p);
                prev = p;
            }
            measured = w;
            return w;
        }

        public float width() {
            if (expanded()) {
                return 10 + TILE + 11 + Math.max(contentWidth(), HudKit.width(caption, CAPTION, Weight.MEDIUM)) + CARD_PAD;
            }
            return contentWidth() + (padStart() + pad) * k();
        }

        /** An icon looks further from the edge than text does, so it starts a little closer. */
        private float padStart() {
            return !parts.isEmpty() && (parts.get(0).kind == Kind.ICON || parts.get(0).kind == Kind.LOGO) ? pad - 1.5f : pad;
        }

        private float spacing(Part a, Part b) {
            float k = k();
            if (a.kind == Kind.SPACE || b.kind == Kind.SPACE) {
                return 0f;
            }
            if (b.kind == Kind.UNIT) {
                return 4f * k;
            }
            if (a.kind == Kind.DOT || b.kind == Kind.DOT) {
                return 7f * k;
            }
            if (b.kind == Kind.GRAPH || b.kind == Kind.METER) {
                return 11f * k;
            }
            return a.kind == Kind.LOGO || b.kind == Kind.WORDMARK ? 9f * k : GAP * k;
        }

        private float partWidth(Part p) {
            float k = k();
            return switch (p.kind) {
                case ICON -> ICON * k;
                case LOGO -> height * 0.68f;
                case VALUE, ACCENT -> HudKit.width(p.text, VALUE * k, Weight.SEMIBOLD);
                case UNIT -> HudKit.width(p.text, UNIT * k, Weight.MEDIUM);
                case MUTED -> HudKit.width(p.text, VALUE * k, Weight.MEDIUM);
                case WORDMARK -> HudKit.width(p.text, 14.5f * k, Weight.BOLD, 4f * k);
                case GRAPH -> p.data.length * 3f * k - 1f * k;
                case METER -> 42f * k;
                case DOT -> 3f * k;
                case SPACE -> p.data[0] * k;
            };
        }

        /** Draws the capsule at (x, y); {@code bg} draws its surface. Returns its width. */
        public float draw(DrawContext ctx, float x, float y, boolean bg, float alpha) {
            return draw(ctx, x, y, width(), bg, alpha);
        }

        /** Draws the capsule {@code w} wide. */
        public float draw(DrawContext ctx, float x, float y, float w, boolean bg, float alpha) {
            float k = k();
            if (expanded()) {
                float h = EXPANDED_H;
                if (bg && owner != null) {
                    surface(ctx, owner, x, y, w, h, CARD_R, alpha);
                }
                Part lead = parts.isEmpty() ? null : parts.get(0);
                int tone = lead != null && lead.color != 0 ? lead.color : owner != null ? owner.accentColor() : Tokens.accent();
                HudKit.tile(ctx, lead != null && lead.icon != null ? lead.icon : owner != null ? owner.icon() : Icon.INFO, x + 10, y + (h - TILE) / 2f, TILE, tone, alpha);
                float tx = x + 10 + TILE + 11;
                text(ctx, owner, caption, tx, y + 16f, CAPTION, Weight.MEDIUM, Colors.withAlpha(HudKit.muted(), alpha));
                drawParts(ctx, tx, x + w - CARD_PAD, y + 34f, alpha);
                return w;
            }
            if (bg && owner != null) {
                surface(ctx, owner, x, y, w, height, PILL_R * k, alpha);
            }
            drawParts(ctx, x + padStart() * k, x + w - pad * k, y + height / 2f, alpha);
            return w;
        }

        /** Draws only the parts, from {@code x}; a graph ends at {@code right}. */
        public void drawParts(DrawContext ctx, float x, float right, float cy, float alpha) {
            float k = k();
            int text = Colors.withAlpha(Tokens.textPrimary(), alpha);
            int muted = Colors.withAlpha(HudKit.muted(), alpha);
            int accent = Colors.withAlpha(owner != null ? owner.accentColor() : Tokens.accent(), alpha);
            float cx = x;
            Part prev = null;
            for (int i = expanded() ? 1 : 0; i < parts.size(); i++) {
                Part p = parts.get(i);
                if (prev != null) {
                    cx += spacing(prev, p);
                }
                switch (p.kind) {
                    case ICON -> HudKit.icon(ctx, owner, p.icon, cx, cy - ICON * k / 2f, ICON * k,
                            p.color != 0 ? Colors.withAlpha(p.color, alpha) : accent);
                    case LOGO -> {
                        float s = height * 0.68f;
                        R2D.texture(ctx, p.tex, cx, cy - s / 2f, s, s, Colors.withAlpha(WHITE, alpha));
                    }
                    case VALUE -> text(ctx, owner, p.text, cx, cy, VALUE * k, Weight.SEMIBOLD,
                            p.color != 0 ? Colors.withAlpha(p.color, alpha) : text);
                    case ACCENT -> text(ctx, owner, p.text, cx, cy, VALUE * k, Weight.SEMIBOLD, accent);
                    // Shares the value's baseline.
                    case UNIT -> text(ctx, owner, p.text, cx, cy + (VALUE - UNIT) * 0.3635f * k, UNIT * k, Weight.MEDIUM, muted);
                    case MUTED -> text(ctx, owner, p.text, cx, cy, VALUE * k, Weight.MEDIUM, muted);
                    case WORDMARK -> text(ctx, owner, p.text, cx, cy, 14.5f * k, Weight.BOLD, text, 4f * k);
                    case DOT -> Paint.circle(ctx, cx + 1.5f * k, cy, 1.5f * k, muted);
                    case GRAPH -> {
                        cx = Math.max(cx, right - partWidth(p));
                        HudKit.graph(ctx, owner, p.data, cx, cy + 6.5f * k, partWidth(p), 13f * k, alpha);
                    }
                    case METER -> {
                        cx = Math.max(cx, right - partWidth(p));
                        HudKit.meter(ctx, owner, cx, cy - 1.75f * k, partWidth(p), 3.5f * k, p.data[0], alpha);
                    }
                    case SPACE -> {
                    }
                }
                cx += partWidth(p);
                prev = p;
            }
        }
    }

    /** Secondary text on HUD glass: light enough to read over any world. */
    public static int muted() {
        return Colors.lerp(Tokens.textSecondary(), WHITE, 0.32f);
    }

    /** Live bars standing on {@code base}; values 0..1, oldest (dimmest) first. */
    public static void graph(DrawContext ctx, @Nullable HudWidget owner, float[] v, float x, float base, float w, float h, float alpha) {
        if (v.length == 0) {
            return;
        }
        boolean plain = owner != null && !owner.accented();
        int from = plain ? Tokens.textPrimary() : Tokens.gradientStart();
        int end = plain ? Tokens.textPrimary() : Tokens.gradientEnd();
        float step = (w + w / (v.length * 3f - 1f)) / v.length;
        float bw = step * 2f / 3f;
        for (int i = 0; i < v.length; i++) {
            float t = v.length > 1 ? i / (float) (v.length - 1) : 1f;
            float bh = Math.max(bw, h * Math.max(0f, Math.min(1f, v[i])));
            Paint.fill(ctx, x + i * step, base - bh, bw, bh, bw / 2f, Colors.withAlpha(Colors.lerp(from, end, t), alpha * (0.5f + 0.5f * t)));
        }
    }
}
