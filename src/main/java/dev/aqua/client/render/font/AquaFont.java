package dev.aqua.client.render.font;

import dev.aqua.client.AquaClient;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

import java.awt.Font;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.Map;

/**
 * Smooth UI font (Inter, SIL OFL 1.1) rendered from per-pixel-size glyph atlases.
 * Sizes are given in GUI units; glyphs are rasterised for the effective physical pixel size
 * (GUI scale x pose scale) and snapped to the physical pixel grid.
 */
public final class AquaFont {
    public enum Weight {
        REGULAR("Inter-Regular.ttf"), MEDIUM("Inter-Medium.ttf"), SEMIBOLD("Inter-SemiBold.ttf"), BOLD("Inter-Bold.ttf");

        final String file;

        Weight(String file) {
            this.file = file;
        }
    }

    private static final Map<Weight, Font> FONTS = new EnumMap<>(Weight.class);
    private static final Map<Weight, Kerning> KERNING = new EnumMap<>(Weight.class);
    private static final Map<Weight, Int2ObjectOpenHashMap<GlyphAtlas>> ATLASES = new EnumMap<>(Weight.class);
    private static final Vector2f TMP = new Vector2f();
    private static float[] quadBuffer = new float[8 * 64];

    private AquaFont() {}

    /** Loads font files. Called once during client initialisation (never per frame). */
    public static void load() {
        for (Weight w : Weight.values()) {
            try (InputStream in = AquaFont.class.getResourceAsStream("/assets/aqua/fonts/" + w.file)) {
                if (in == null) {
                    throw new IllegalStateException("missing font " + w.file);
                }
                FONTS.put(w, Font.createFont(Font.TRUETYPE_FONT, in));
            } catch (Exception e) {
                AquaClient.LOGGER.error("Could not load font {}, falling back to SansSerif", w.file, e);
                FONTS.put(w, new Font(Font.SANS_SERIF, w.ordinal() >= 2 ? Font.BOLD : Font.PLAIN, 12));
            }
            ATLASES.put(w, new Int2ObjectOpenHashMap<>());
            KERNING.put(w, Kerning.of(FONTS.get(w)));
        }
    }

    /** While on, every digit takes the same width, so changing numbers do not make their line jump. */
    private static boolean tabular;

    /** Equal-width digits for the text measured and drawn until it is switched off again (the HUD uses this). */
    public static void tabular(boolean on) {
        tabular = on;
    }

    private static boolean fixed(char c) {
        return tabular && c >= '0' && c <= '9';
    }

    private static float advance(GlyphAtlas a, char c, GlyphAtlas.Glyph g) {
        return fixed(c) ? a.glyph('0').advance() : g.advance();
    }

    private static float kern(Weight w, char a, char b, int px) {
        if (tabular && (fixed(a) || fixed(b))) {
            return 0f;
        }
        Kerning k = KERNING.get(w);
        return k == null ? 0f : k.get(a, b, px);
    }

    /** Frees the GUI atlases (GUI scale change); those for text in the world are kept. */
    public static void invalidate() {
        for (Int2ObjectOpenHashMap<GlyphAtlas> map : ATLASES.values()) {
            var it = map.int2ObjectEntrySet().iterator();
            while (it.hasNext()) {
                var e = it.next();
                if (!WORLD_SIZES.contains(e.getIntKey())) {
                    e.getValue().close();
                    it.remove();
                }
            }
        }
    }

    private static final it.unimi.dsi.fastutil.ints.IntOpenHashSet WORLD_SIZES = new it.unimi.dsi.fastutil.ints.IntOpenHashSet();
    private static final java.util.ArrayDeque<Runnable> SOON = new java.util.ArrayDeque<>();

    /** Builds the next prepared size, one a frame, so neither starting nor a new GUI scale stutters. */
    public static void prewarmStep() {
        Runnable next = SOON.poll();
        if (next != null) {
            next.run();
        }
    }

    /** Has the sizes the UI uses at the current GUI scale built over the next frames. */
    public static void prewarm(float... guiSizes) {
        int scale = guiScale();
        SOON.clear();
        java.util.Set<Integer> sizes = new java.util.LinkedHashSet<>();
        for (float s : guiSizes) {
            sizes.add(Math.max(4, Math.round(s * scale)));
        }
        for (int px : sizes) {
            for (Weight w : Weight.values()) {
                SOON.add(() -> atlas(w, px));
            }
        }
    }

    static int guiScale() {
        dev.aqua.client.render.surface.GuiSurface surface = dev.aqua.client.render.surface.GuiSurface.current();
        if (surface != null) {
            return surface.scale();
        }
        return Math.max(1, MinecraftClient.getInstance().getWindow().getScaleFactor());
    }

    static GlyphAtlas atlas(Weight w, int px) {
        Int2ObjectOpenHashMap<GlyphAtlas> map = ATLASES.get(w);
        GlyphAtlas a = map.get(px);
        if (a == null) {
            a = new GlyphAtlas(FONTS.get(w), px, "font_" + w.name() + "_" + px);
            map.put(px, a);
        }
        return a;
    }

    private static float poseScale(Matrix3x2f m) {
        return (float) Math.sqrt(m.m00 * m.m00 + m.m01 * m.m01);
    }

    /** Width in GUI units. */
    public static float width(String text, float size, Weight w) {
        return width(text, size, w, 0f);
    }

    /**
     * Width in GUI units with extra letter spacing ({@code tracking}, GUI units added after every
     * character but the last). Pair kerning from the font is included.
     */
    public static float width(String text, float size, Weight w, float tracking) {
        text = Tr.t(text);
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int scale = guiScale();
        int px = Math.max(4, Math.round(size * scale));
        GlyphAtlas a = atlas(w, px);
        float pen = 0;
        char prev = 0;
        int len = text.length();
        for (int i = 0; i < len; i++) {
            char c = text.charAt(i);
            if (i > 0) {
                pen += kern(w, prev, c, px);
            }
            pen += advance(a, c, a.glyph(c));
            prev = c;
        }
        return pen / scale + tracking * Math.max(0, len - 1);
    }

    /** Line height (ascent + descent) in GUI units. */
    public static float height(float size, Weight w) {
        int scale = guiScale();
        int px = Math.max(4, Math.round(size * scale));
        GlyphAtlas a = atlas(w, px);
        return a.lineHeight / scale;
    }

    /** Cap height approximation used for vertical centring. */
    public static float capHeight(float size) {
        return size * 0.727f;
    }

    /**
     * Draws text whose line box top-left is at (x, y). Returns the advance in GUI units.
     */
    public static float draw(DrawContext ctx, String text, float x, float y, float size, Weight w, int color) {
        return draw(ctx, text, x, y, size, w, color, 0f);
    }

    /**
     * Draws text with extra letter spacing ({@code tracking}, GUI units between characters).
     * Returns the advance in GUI units (without trailing tracking).
     */
    public static float draw(DrawContext ctx, String text, float x, float y, float size, Weight w, int color, float tracking) {
        text = Tr.t(text);
        if (text == null || text.isEmpty() || (color >>> 24) == 0) {
            return 0;
        }
        Matrix3x2f pose = new Matrix3x2f(ctx.getMatrices());
        float ps = poseScale(pose);
        if (ps <= 0.0001f) {
            return 0;
        }
        int scale = guiScale();
        float effective = scale * ps;
        int px = Math.max(4, Math.round(size * effective));
        GlyphAtlas a = atlas(w, px);
        float unitsPerPx = 1f / effective;
        float baseline = y + a.ascent * unitsPerPx;

        // Snap the origin to the physical pixel grid.
        pose.transformPosition(x, baseline, TMP);
        float sx = Math.round(TMP.x * scale) / (float) scale;
        float sy = Math.round(TMP.y * scale) / (float) scale;
        Matrix3x2f inv = new Matrix3x2f(pose).invert();
        inv.transformPosition(sx, sy, TMP);
        float ox = TMP.x;
        float oy = TMP.y;

        int len = text.length();
        if (quadBuffer.length < len * 8) {
            quadBuffer = new float[len * 8 * 2];
        }
        float pen = 0;
        float trackPx = tracking * effective;
        char prev = 0;
        int currentPage = -1;
        int n = 0;
        float minX = Float.MAX_VALUE, minY = Float.MAX_VALUE, maxX = -Float.MAX_VALUE, maxY = -Float.MAX_VALUE;
        for (int i = 0; i < len; i++) {
            char ch = text.charAt(i);
            if (i > 0) {
                pen += kern(w, prev, ch, px) + trackPx;
            }
            prev = ch;
            GlyphAtlas.Glyph g = a.glyph(ch);
            if (g.page() >= 0) {
                if (currentPage != -1 && g.page() != currentPage && n > 0) {
                    flush(ctx, pose, a, currentPage, n, color, minX, minY, maxX, maxY);
                    n = 0;
                    minX = minY = Float.MAX_VALUE;
                    maxX = maxY = -Float.MAX_VALUE;
                }
                currentPage = g.page();
                float centre = fixed(ch) ? (advance(a, ch, g) - g.advance()) / 2f : 0f;
                float gx0 = ox + (Math.round(pen + centre) + g.offsetX()) * unitsPerPx;
                float gy0 = oy + g.offsetY() * unitsPerPx;
                float gx1 = gx0 + g.width() * unitsPerPx;
                float gy1 = gy0 + g.height() * unitsPerPx;
                int o = n * 8;
                quadBuffer[o] = gx0;
                quadBuffer[o + 1] = gy0;
                quadBuffer[o + 2] = gx1;
                quadBuffer[o + 3] = gy1;
                quadBuffer[o + 4] = g.u0();
                quadBuffer[o + 5] = g.v0();
                quadBuffer[o + 6] = g.u1();
                quadBuffer[o + 7] = g.v1();
                n++;
                minX = Math.min(minX, gx0);
                minY = Math.min(minY, gy0);
                maxX = Math.max(maxX, gx1);
                maxY = Math.max(maxY, gy1);
            }
            pen += advance(a, ch, g);
        }
        if (n > 0) {
            flush(ctx, pose, a, currentPage, n, color, minX, minY, maxX, maxY);
        }
        return pen * unitsPerPx;
    }

    private static void flush(DrawContext ctx, Matrix3x2f pose, GlyphAtlas a, int page, int n, int color,
                              float minX, float minY, float maxX, float maxY) {
        float[] copy = new float[n * 8];
        System.arraycopy(quadBuffer, 0, copy, 0, n * 8);
        ctx.state.addSimpleElement(new TextRunState(pose, a.page(page).setup(), copy, n, color,
                minX, minY, maxX, maxY, ctx.scissorStack.peekLast()));
    }

    /** Trims text with an ellipsis so it fits within maxWidth GUI units. */
    public static String ellipsize(String text, float maxWidth, float size, Weight w) {
        return ellipsize(text, maxWidth, size, w, 0f);
    }

    public static String ellipsize(String text, float maxWidth, float size, Weight w, float tracking) {
        text = Tr.t(text);
        if (width(text, size, w, tracking) <= maxWidth) {
            return text;
        }
        String ell = "…";
        // Binary search for the longest prefix that fits with the ellipsis (trailing spaces trimmed).
        int lo = 0;
        int hi = text.length();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (width(text.substring(0, mid).stripTrailing() + ell, size, w, tracking) <= maxWidth) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return text.substring(0, lo).stripTrailing() + ell;
    }

    /** Resolves a weight's atlas for world-space rendering (pixel size explicitly chosen). */
    public static GlyphAtlas worldAtlas(Weight w, int px) {
        WORLD_SIZES.add(px);
        return atlas(w, px);
    }
}
