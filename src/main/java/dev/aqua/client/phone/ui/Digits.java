package dev.aqua.client.phone.ui;

import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.render.R2D;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

/** Very large numbers (clock, calculator, scores): one small picture per size instead of a whole font. */
public final class Digits {
    private static final String CHARS = "0123456789:.,-+%°e∞APM ";
    private static final Map<Integer, Digits> SHEETS = new HashMap<>();
    private static Font bold, medium;

    private final Identifier id;
    private final float px;
    private final int[] x = new int[CHARS.length()];
    private final int[] adv = new int[CHARS.length()];
    private final int w, h;
    private final float cap;

    private Digits(boolean heavy, int size) throws Exception {
        px = size;
        Font f = font(heavy).deriveFont((float) size);
        BufferedImage probe = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
        FontMetrics fm = probe.createGraphics().getFontMetrics(f);
        int at = 2, digit = 0;
        for (char c = '0'; c <= '9'; c++) {
            digit = Math.max(digit, fm.charWidth(c));
        }
        for (int i = 0; i < CHARS.length(); i++) {
            char c = CHARS.charAt(i);
            x[i] = at;
            adv[i] = c >= '0' && c <= '9' ? digit : fm.charWidth(c);
            at += adv[i] + 4;
        }
        w = at;
        h = fm.getAscent() + fm.getDescent() + 2;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setFont(f);
        g.setColor(Color.WHITE);
        for (int i = 0; i < CHARS.length(); i++) {
            char c = CHARS.charAt(i);
            float off = (adv[i] - fm.charWidth(c)) / 2f;
            // Between two digits the colon belongs in the middle of their height.
            float up = c == ':' ? size * 0.075f : 0;
            g.drawString(String.valueOf(c), x[i] + off, 1 + fm.getAscent() - up);
        }
        g.dispose();
        cap = fm.getAscent() + 1 - (float) f.createGlyphVector(fm.getFontRenderContext(), "0").getVisualBounds().getHeight() / 2;
        NativeImage out = new NativeImage(w, h, false);
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                out.setColorArgb(i, j, img.getRGB(i, j) & 0xFF000000 | 0xFFFFFF);
            }
        }
        id = Identifier.of("aqua", "dynamic/phone/digits_" + (heavy ? "b" : "m") + size);
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "aqua phone digits", out));
    }

    private static Font font(boolean heavy) throws Exception {
        Font f = heavy ? bold : medium;
        if (f == null) {
            try (InputStream in = Digits.class.getResourceAsStream("/assets/aqua/fonts/" + (heavy ? "Inter-SemiBold.ttf" : "Inter-Medium.ttf"))) {
                f = in == null ? new Font(Font.SANS_SERIF, Font.PLAIN, 12) : Font.createFont(Font.TRUETYPE_FONT, in);
            }
            if (heavy) {
                bold = f;
            } else {
                medium = f;
            }
        }
        return f;
    }

    private static Digits sheet(float size, boolean heavy) {
        int px = Math.max(8, Math.round(size * PhoneOs.get().density()));
        int key = px * 2 + (heavy ? 1 : 0);
        Digits d = SHEETS.get(key);
        if (d == null) {
            if (SHEETS.size() > 24) {
                for (Digits old : SHEETS.values()) {
                    MinecraftClient.getInstance().getTextureManager().destroyTexture(old.id);
                }
                SHEETS.clear();
            }
            try {
                d = new Digits(heavy, px);
            } catch (Exception e) {
                Problems.report("Large digits could not be drawn", e);
                return null;
            }
            SHEETS.put(key, d);
        }
        return d;
    }

    public static float width(String s, float size, boolean heavy) {
        Digits d = sheet(size, heavy);
        if (d == null) {
            return 0;
        }
        float t = 0;
        for (int i = 0; i < s.length(); i++) {
            int k = CHARS.indexOf(s.charAt(i));
            t += k < 0 ? 0 : d.adv[k];
        }
        return t * size / d.px;
    }

    /** Draws the text with its left edge at x and the digits' middle at cy. */
    public static void draw(DrawContext ctx, String s, float x, float cy, float size, boolean heavy, int color) {
        Digits d = sheet(size, heavy);
        if (d == null) {
            return;
        }
        float k = size / d.px, den = PhoneOs.get().density();
        x = Math.round(x * den) / den;
        float y = Math.round((cy - d.cap * k) * den) / den;
        for (int i = 0; i < s.length(); i++) {
            int c = CHARS.indexOf(s.charAt(i));
            if (c < 0) {
                continue;
            }
            if (s.charAt(i) != ' ') {
                float a = d.x[c] - 1, b = d.x[c] + d.adv[c] + 1;
                R2D.textureRegion(ctx, d.id, x - k, y, (b - a) * k, d.h * k, a / d.w, 0, b / d.w, 1, color);
            }
            x += d.adv[c] * k;
        }
    }

    public static void center(DrawContext ctx, String s, float cx, float cy, float size, boolean heavy, int color) {
        draw(ctx, s, cx - width(s, size, heavy) / 2, cy, size, heavy, color);
    }
}
