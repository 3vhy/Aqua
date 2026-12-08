package dev.aqua.client.render.font;

import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.TextAttribute;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;

/**
 * Pair kerning for one font face, read once from the font's own kerning data (Java2D shapes it with
 * kerning on). Every pair of printable ASCII characters is measured in a single layout call: the
 * text is a de Bruijn sequence, so each ordered pair appears exactly once next to each other.
 * Values are stored per em and scaled by the pixel size when used.
 */
public final class Kerning {
    private static final int FIRST = 32;
    private static final int LAST = 126;
    private static final int N = LAST - FIRST + 1;
    private static final float REF_SIZE = 200f;

    private final float[] perEm = new float[N * N];

    private Kerning() {}

    public static Kerning of(Font base) {
        Kerning k = new Kerning();
        try {
            k.measure(base);
        } catch (Throwable ignored) {
            // No kerning is better than no text.
        }
        return k;
    }

    /** Horizontal adjustment between {@code a} and {@code b}, in pixels at {@code pixelSize}. */
    public float get(char a, char b, float pixelSize) {
        int i = a - FIRST;
        int j = b - FIRST;
        if (i < 0 || i >= N || j < 0 || j >= N) {
            return 0f;
        }
        return perEm[i * N + j] * pixelSize;
    }

    private void measure(Font base) {
        Font plain = base.deriveFont(REF_SIZE);
        Font kerned = plain.deriveFont(Map.of(TextAttribute.KERNING, TextAttribute.KERNING_ON));
        FontRenderContext frc = new FontRenderContext(null, true, true);
        char[] text = deBruijn();
        float[] advance = new float[N];
        for (int i = 0; i < N; i++) {
            GlyphVector g = plain.createGlyphVector(frc, new char[]{(char) (FIRST + i)});
            advance[i] = (float) g.getGlyphMetrics(0).getAdvanceX();
        }
        GlyphVector gv = kerned.layoutGlyphVector(frc, text, 0, text.length, Font.LAYOUT_LEFT_TO_RIGHT);
        // x position of the first glyph of every character (a ligature leaves later characters unset).
        float[] xAt = new float[text.length];
        java.util.Arrays.fill(xAt, Float.NaN);
        int glyphs = gv.getNumGlyphs();
        for (int g = 0; g < glyphs; g++) {
            int ci = gv.getGlyphCharIndex(g);
            if (ci >= 0 && ci < text.length && Float.isNaN(xAt[ci])) {
                xAt[ci] = (float) gv.getGlyphPosition(g).getX();
            }
        }
        for (int c = 0; c + 1 < text.length; c++) {
            if (Float.isNaN(xAt[c]) || Float.isNaN(xAt[c + 1])) {
                continue;
            }
            int i = text[c] - FIRST;
            int j = text[c + 1] - FIRST;
            float kern = xAt[c + 1] - xAt[c] - advance[i];
            // Ignore noise and anything that is clearly not a pair adjustment (contextual shaping).
            if (Math.abs(kern) > 0.01f && Math.abs(kern) < REF_SIZE * 0.25f) {
                perEm[i * N + j] = kern / REF_SIZE;
            }
        }
        // Spaces are never kerned in UI text.
        for (int x = 0; x < N; x++) {
            perEm[x] = 0f;
            perEm[x * N] = 0f;
        }
    }

    /** A sequence over the N printable characters in which every ordered pair occurs once (Hierholzer). */
    private static char[] deBruijn() {
        int[] next = new int[N];
        Deque<Integer> stack = new ArrayDeque<>();
        StringBuilder out = new StringBuilder(N * N + 1);
        stack.push(0);
        while (!stack.isEmpty()) {
            int v = stack.peek();
            if (next[v] < N) {
                stack.push(next[v]++);
            } else {
                out.append((char) (FIRST + stack.pop()));
            }
        }
        return out.reverse().toString().toCharArray();
    }
}
