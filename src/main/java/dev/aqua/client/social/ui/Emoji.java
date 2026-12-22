package dev.aqua.client.social.ui;

import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.render.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * Aqua's own emoji and stickers, drawn in code. An emoji is one private-use character inside a
 * message; a sticker is a message of its own, named by its word.
 */
public final class Emoji {
    private Emoji() {}

    /** First emoji character; they follow in the order of {@link #NAMES}. */
    public static final char FIRST = '\uE100';
    public static final List<String> NAMES = List.of("smile", "grin", "laugh", "wink", "love", "cool", "cheeky", "shy",
            "sad", "cry", "angry", "shock", "sleepy", "hmm", "party", "sick",
            "heart", "star", "fire", "bolt", "drop", "sun", "moon", "gift",
            "sword", "pickaxe", "diamond", "yes", "no", "wave", "skull", "crown");
    public static final List<String> STICKERS = List.of("hi", "gg", "lol", "love", "nope", "sad", "wow", "afk", "omw", "cool", "rage", "thanks");

    private static final int CELL = 72;
    private static final int COLS = 8;
    private static final int BIG = 256;
    private static final int BIG_COLS = 4;
    private static Identifier small;
    private static Identifier big;

    public static boolean is(char c) {
        return c >= FIRST && c < FIRST + NAMES.size();
    }

    public static String character(int index) {
        return String.valueOf((char) (FIRST + index));
    }

    /** The text with every emoji written as a word, for places that cannot draw them. */
    public static String plain(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(is(c) ? "(" + NAMES.get(c - FIRST) + ")" : String.valueOf(c));
        }
        return b.toString();
    }

    /** True if a message is one to three emoji and nothing else: it is shown large. */
    public static boolean only(String s) {
        return !s.isEmpty() && s.length() <= 3 && s.chars().allMatch(c -> is((char) c));
    }

    public static float width(String s, float size, Weight w) {
        float x = 0;
        int from = 0;
        for (int i = 0; i <= s.length(); i++) {
            if (i == s.length() || is(s.charAt(i))) {
                if (i > from) {
                    x += R2D.width(s.substring(from, i), size, w);
                }
                if (i < s.length()) {
                    x += size * 1.3f;
                }
                from = i + 1;
            }
        }
        return x;
    }

    /** Draws a line of text with emoji, vertically centred on {@code cy}. */
    public static void draw(Kit k, String s, float x, float cy, float size, Weight w, int color) {
        int from = 0;
        for (int i = 0; i <= s.length(); i++) {
            if (i == s.length() || is(s.charAt(i))) {
                if (i > from) {
                    String part = s.substring(from, i);
                    k.text(part, x, cy, size, w, color);
                    x += R2D.width(part, size, w);
                }
                if (i < s.length()) {
                    one(k.ctx, s.charAt(i) - FIRST, x + size * 0.03f, cy - size * 0.62f, size * 1.24f, Colors.alpha(color) / 255f);
                    x += size * 1.3f;
                }
                from = i + 1;
            }
        }
    }

    public static void one(DrawContext ctx, int index, float x, float y, float size, float alpha) {
        if (small == null) {
            small = texture("emoji", CELL, COLS, NAMES.size(), (g, i) -> {
                g.scale(CELL / 72.0, CELL / 72.0);
                emoji(g, NAMES.get(i));
            });
        }
        int rows = (NAMES.size() + COLS - 1) / COLS;
        float u = index % COLS / (float) COLS, v = index / COLS / (float) rows;
        R2D.textureRegion(ctx, small, x, y, size, size, u, v, u + 1f / COLS, v + 1f / rows, Colors.withAlpha(0xFFFFFFFF, alpha));
    }

    /** Draws a sticker; one this version does not know becomes the first. */
    public static void sticker(DrawContext ctx, String name, float x, float y, float size, float alpha) {
        if (big == null) {
            big = texture("stickers", BIG, BIG_COLS, STICKERS.size(), (g, i) -> sticker(g, STICKERS.get(i)));
        }
        int index = Math.max(0, STICKERS.indexOf(name));
        int rows = (STICKERS.size() + BIG_COLS - 1) / BIG_COLS;
        float u = index % BIG_COLS / (float) BIG_COLS, v = index / BIG_COLS / (float) rows;
        R2D.textureRegion(ctx, big, x, y, size, size, u, v, u + 1f / BIG_COLS, v + 1f / rows, Colors.withAlpha(0xFFFFFFFF, alpha));
    }

    private interface Painter {
        void paint(Graphics2D g, int index);
    }

    private static Identifier texture(String name, int cell, int cols, int n, Painter painter) {
        int rows = (n + cols - 1) / cols;
        BufferedImage all = new BufferedImage(cell * cols, cell * rows, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < n; i++) {
            BufferedImage one = new BufferedImage(cell, cell, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = one.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            painter.paint(g, i);
            g.dispose();
            Graphics2D to = all.createGraphics();
            to.drawImage(one, i % cols * cell, i / cols * cell, null);
            to.dispose();
        }
        NativeImage img = new NativeImage(NativeImage.Format.RGBA, all.getWidth(), all.getHeight(), false);
        for (int y = 0; y < all.getHeight(); y++) {
            for (int x = 0; x < all.getWidth(); x++) {
                img.setColorArgb(x, y, all.getRGB(x, y));
            }
        }
        Identifier id = Identifier.of("aqua", "dynamic/social_" + name);
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "Aqua " + name, img));
        return id;
    }

    // ------------------------------------------------------------------ emoji, on a 72 x 72 canvas

    private static final Color INK = new Color(0x3A2410);

    private static void stroke(Graphics2D g, float w) {
        g.setStroke(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
    }

    private static void glossy(Graphics2D g, Shape s, int top, int bottom) {
        var b = s.getBounds2D();
        g.setPaint(new GradientPaint(0, (float) b.getMinY(), new Color(top), 0, (float) b.getMaxY(), new Color(bottom)));
        g.fill(s);
        Shape old = g.getClip();
        g.clip(s);
        g.setPaint(new GradientPaint(0, (float) b.getMinY(), new Color(255, 255, 255, 120), 0, (float) (b.getMinY() + b.getHeight() * 0.45), new Color(255, 255, 255, 0)));
        g.fill(new Ellipse2D.Double(b.getMinX() + b.getWidth() * 0.12, b.getMinY() + b.getHeight() * 0.03, b.getWidth() * 0.76, b.getHeight() * 0.5));
        g.setClip(old);
    }

    private static void oval(Graphics2D g, double cx, double cy, double rx, double ry) {
        g.fill(new Ellipse2D.Double(cx - rx, cy - ry, rx * 2, ry * 2));
    }

    private static void arc(Graphics2D g, double cx, double cy, double rx, double ry, double from, double len) {
        g.draw(new Arc2D.Double(cx - rx, cy - ry, rx * 2, ry * 2, from, len, Arc2D.OPEN));
    }

    private static void heart(Graphics2D g, double cx, double cy, double r, int top, int bottom) {
        glossy(g, heartShape(cx, cy, r), top, bottom);
    }

    private static Path2D heartShape(double cx, double cy, double r) {
        Path2D p = new Path2D.Double();
        p.moveTo(cx, cy + r * 0.95);
        p.curveTo(cx - r * 1.5, cy, cx - r * 1.05, cy - r * 0.95, cx - r * 0.5, cy - r * 0.9);
        p.curveTo(cx - r * 0.2, cy - r * 0.88, cx, cy - r * 0.65, cx, cy - r * 0.45);
        p.curveTo(cx, cy - r * 0.65, cx + r * 0.2, cy - r * 0.88, cx + r * 0.5, cy - r * 0.9);
        p.curveTo(cx + r * 1.05, cy - r * 0.95, cx + r * 1.5, cy, cx, cy + r * 0.95);
        p.closePath();
        return p;
    }

    private static Path2D starShape(double cx, double cy, double r, double inner, int n) {
        Path2D p = new Path2D.Double();
        for (int i = 0; i < n * 2; i++) {
            double a = -Math.PI / 2 + i * Math.PI / n;
            double q = i % 2 == 0 ? r : inner;
            if (i == 0) {
                p.moveTo(cx + Math.cos(a) * q, cy + Math.sin(a) * q);
            } else {
                p.lineTo(cx + Math.cos(a) * q, cy + Math.sin(a) * q);
            }
        }
        p.closePath();
        return p;
    }

    private static Path2D poly(double... xy) {
        Path2D p = new Path2D.Double();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) {
            p.lineTo(xy[i], xy[i + 1]);
        }
        p.closePath();
        return p;
    }

    private static Path2D dropShape(double cx, double top, double bottom, double half) {
        double h = bottom - top;
        Path2D p = new Path2D.Double();
        p.moveTo(cx, top);
        p.curveTo(cx + half * 0.35, top + h * 0.26, cx + half, top + h * 0.42, cx + half, top + h * 0.66);
        p.curveTo(cx + half, top + h * 0.88, cx + half * 0.55, bottom, cx, bottom);
        p.curveTo(cx - half * 0.55, bottom, cx - half, top + h * 0.88, cx - half, top + h * 0.66);
        p.curveTo(cx - half, top + h * 0.42, cx - half * 0.35, top + h * 0.26, cx, top);
        p.closePath();
        return p;
    }

    private static void emoji(Graphics2D g, String n) {
        switch (n) {
            case "heart" -> heart(g, 36, 38, 25, 0xFF6B7D, 0xE0203F);
            case "star" -> glossy(g, round(starShape(36, 38, 30, 14, 5), 5), 0xFFE270, 0xF5A300);
            case "fire" -> {
                Path2D p = new Path2D.Double();
                p.moveTo(38, 4);
                p.curveTo(42, 18, 60, 26, 60, 46);
                p.curveTo(60, 60, 49, 68, 36, 68);
                p.curveTo(23, 68, 12, 60, 12, 46);
                p.curveTo(12, 36, 18, 30, 20, 22);
                p.curveTo(24, 26, 26, 28, 27, 32);
                p.curveTo(34, 26, 38, 16, 38, 4);
                p.closePath();
                glossy(g, p, 0xFFA02E, 0xF0381C);
                Path2D q = new Path2D.Double();
                q.moveTo(38, 32);
                q.curveTo(40, 40, 50, 44, 50, 54);
                q.curveTo(50, 62, 44, 67, 36, 67);
                q.curveTo(28, 67, 22, 62, 22, 54);
                q.curveTo(22, 48, 26, 46, 27, 42);
                q.curveTo(32, 44, 37, 40, 38, 32);
                q.closePath();
                g.setPaint(new GradientPaint(0, 34, new Color(0xFFE05A), 0, 67, new Color(0xFFB020)));
                g.fill(q);
            }
            case "bolt" -> glossy(g, round(poly(42, 5, 14, 40, 32, 40, 27, 67, 58, 29, 39, 29), 4), 0xFFE96A, 0xFFAE00);
            case "drop" -> glossy(g, dropShape(36, 5, 67, 23), 0x8AE6FF, 0x1277E8);
            case "sun" -> {
                g.setColor(new Color(0xFFB21E));
                g.fill(round(starShape(36, 36, 32, 23, 10), 3));
                glossy(g, new Ellipse2D.Double(17, 17, 38, 38), 0xFFE26A, 0xFFB000);
            }
            case "moon" -> {
                Area a = new Area(new Ellipse2D.Double(9, 8, 56, 56));
                a.subtract(new Area(new Ellipse2D.Double(27, 0, 50, 50)));
                glossy(g, a, 0xFFF0B0, 0xE8B848);
            }
            case "gift" -> {
                glossy(g, new RoundRectangle2D.Double(12, 32, 48, 34, 8, 8), 0x5AB4FF, 0x1C6BE0);
                glossy(g, new RoundRectangle2D.Double(8, 22, 56, 14, 7, 7), 0x7CC6FF, 0x3A8CF0);
                g.setColor(new Color(0xFFD34A));
                g.fill(new RoundRectangle2D.Double(31, 22, 10, 44, 2, 2));
                stroke(g, 5);
                arc(g, 27, 15, 9, 7, 0, 330);
                arc(g, 45, 15, 9, 7, 210, 330);
            }
            case "sword" -> {
                AffineTransform t = g.getTransform();
                g.rotate(Math.PI / 4, 36, 36);
                glossy(g, round(poly(36, -4, 43, 6, 43, 46, 29, 46, 29, 6), 2), 0xC9F6FF, 0x35B9D6);
                g.setColor(new Color(0x1E7E9C));
                g.fill(new RoundRectangle2D.Double(18, 45, 36, 7, 5, 5));
                g.setColor(new Color(0x7A4A24));
                g.fill(new RoundRectangle2D.Double(32, 51, 8, 18, 4, 4));
                g.setTransform(t);
            }
            case "pickaxe" -> {
                AffineTransform t = g.getTransform();
                g.rotate(Math.PI / 4, 36, 36);
                g.setColor(new Color(0x8A572B));
                g.fill(new RoundRectangle2D.Double(32, 6, 8, 64, 4, 4));
                Path2D p = new Path2D.Double();
                p.moveTo(4, 24);
                p.curveTo(12, 2, 60, 2, 68, 24);
                p.curveTo(54, 14, 18, 14, 4, 24);
                p.closePath();
                glossy(g, p, 0xBFF4FF, 0x2FB3D2);
                g.setTransform(t);
            }
            case "diamond" -> {
                glossy(g, round(poly(18, 12, 54, 12, 67, 29, 36, 65, 5, 29), 4), 0xA8F6FF, 0x18A8D8);
                g.setColor(new Color(255, 255, 255, 110));
                g.fill(poly(26, 13, 46, 13, 50, 29, 22, 29));
                g.setColor(new Color(0, 70, 120, 60));
                g.fill(poly(22, 29, 50, 29, 36, 63));
            }
            case "yes", "no" -> {
                boolean up = n.equals("yes");
                AffineTransform t = g.getTransform();
                if (!up) {
                    g.rotate(Math.PI, 36, 36);
                }
                Path2D p = new Path2D.Double();
                p.moveTo(24, 32);
                p.curveTo(32, 26, 34, 16, 35, 8);
                p.curveTo(36, 2, 46, 4, 46, 14);
                p.curveTo(46, 20, 44, 24, 43, 28);
                p.lineTo(56, 28);
                p.curveTo(64, 28, 65, 36, 60, 39);
                p.curveTo(64, 42, 62, 49, 58, 50);
                p.curveTo(60, 55, 57, 59, 53, 60);
                p.curveTo(53, 65, 50, 67, 45, 67);
                p.lineTo(34, 67);
                p.curveTo(30, 67, 27, 64, 24, 63);
                p.closePath();
                glossy(g, p, up ? 0xFFD98A : 0xF0A050, up ? 0xF2A92C : 0xFFCB6B);
                g.setColor(new Color(up ? 0x2F8CF5 : 0xE8504A));
                g.fill(new RoundRectangle2D.Double(8, 32, 13, 34, 6, 6));
                g.setTransform(t);
            }
            case "wave" -> {
                AffineTransform t = g.getTransform();
                g.rotate(-0.35, 36, 44);
                g.setPaint(new GradientPaint(0, 8, new Color(0xFFDD94), 0, 66, new Color(0xF2A92C)));
                g.fill(new RoundRectangle2D.Double(18, 32, 34, 34, 24, 24));
                double[][] f = {{18, 14, 0}, {26.5, 8, 0}, {35, 9, 0}, {43.5, 15, 0}};
                for (double[] a : f) {
                    g.fill(new RoundRectangle2D.Double(a[0], a[1], 8, 36, 8, 8));
                }
                g.rotate(0.75, 50, 50);
                g.fill(new RoundRectangle2D.Double(46, 28, 9, 28, 9, 9));
                g.setTransform(t);
                g.setColor(new Color(0x5AB4FF));
                stroke(g, 3.6f);
                arc(g, 58, 16, 9, 9, -30, 110);
                arc(g, 58, 16, 3, 3, -30, 110);
            }
            case "skull" -> {
                Area a = new Area(new Ellipse2D.Double(8, 5, 56, 50));
                a.add(new Area(new RoundRectangle2D.Double(20, 40, 32, 26, 12, 12)));
                glossy(g, a, 0xFFFFFF, 0xC4CBD8);
                g.setColor(new Color(0x2A2E3A));
                oval(g, 25, 33, 8, 9);
                oval(g, 47, 33, 8, 9);
                g.fill(round(poly(36, 40, 40, 48, 32, 48), 2));
                stroke(g, 2.6f);
                g.draw(new Path2D.Double(poly(30, 56, 30, 65)));
                g.draw(new Path2D.Double(poly(36, 56, 36, 65)));
                g.draw(new Path2D.Double(poly(42, 56, 42, 65)));
            }
            case "crown" -> {
                glossy(g, round(poly(10, 58, 5, 20, 22, 36, 36, 10, 50, 36, 67, 20, 62, 58), 5), 0xFFE070, 0xF0A000);
                g.setColor(new Color(0xE8415F));
                oval(g, 36, 48, 5, 5);
                g.setColor(new Color(0x2F9BF5));
                oval(g, 20, 50, 3.6, 3.6);
                oval(g, 52, 50, 3.6, 3.6);
            }
            default -> face(g, n);
        }
    }

    /** Softens the corners of a shape. */
    private static Shape round(Shape s, float w) {
        Area a = new Area(s);
        a.add(new Area(new BasicStroke(w, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(s)));
        return a;
    }

    private static void face(Graphics2D g, String n) {
        int top = n.equals("angry") ? 0xFF9A5C : n.equals("sick") ? 0xC8E878 : 0xFFE36B, bottom = n.equals("angry") ? 0xEB3B2A : n.equals("sick") ? 0x6CB83A : 0xFFAE1A;
        glossy(g, new Ellipse2D.Double(4, 4, 64, 64), top, bottom);
        features(g, n, 36, 36, 1, INK);
    }

    /** Eyes and mouth of a mood; also used by the stickers. */
    private static void features(Graphics2D g, String n, double cx, double cy, double s, Color ink) {
        AffineTransform t = g.getTransform();
        g.translate(cx, cy);
        g.scale(s, s);
        g.translate(-36, -36);
        g.setColor(ink);
        stroke(g, 4);
        switch (n) {
            case "laugh", "lol" -> {
                g.draw(line(17, 25, 26, 30, 17, 34));
                g.draw(line(55, 25, 46, 30, 55, 34));
                mouth(g, 36, 40, 17, 18);
                g.setColor(new Color(0x59C2FF));
                oval(g, 11, 38, 4.5, 6);
                oval(g, 61, 38, 4.5, 6);
            }
            case "grin" -> {
                eyes(g, 28);
                mouth(g, 36, 39, 17, 17);
            }
            case "wink" -> {
                oval(g, 24, 29, 4.4, 5.6);
                arc(g, 48, 31, 6, 5, 20, 140);
                arc(g, 36, 38, 14, 13, 200, 140);
            }
            case "love" -> {
                heart(g, 23, 28, 9, 0xFF6B7D, 0xE0203F);
                heart(g, 49, 28, 9, 0xFF6B7D, 0xE0203F);
                mouth(g, 36, 42, 14, 14);
            }
            case "cool" -> {
                g.setColor(new Color(0x15171E));
                g.fill(new RoundRectangle2D.Double(11, 21, 23, 15, 10, 10));
                g.fill(new RoundRectangle2D.Double(38, 21, 23, 15, 10, 10));
                g.fill(new RoundRectangle2D.Double(9, 21, 54, 5, 4, 4));
                g.setColor(new Color(255, 255, 255, 90));
                g.fill(poly(16, 24, 24, 24, 18, 32, 14, 32));
                g.fill(poly(43, 24, 51, 24, 45, 32, 41, 32));
                g.setColor(ink);
                arc(g, 38, 40, 13, 11, 205, 130);
            }
            case "cheeky" -> {
                oval(g, 24, 28, 4.4, 5.6);
                arc(g, 48, 30, 6, 5, 20, 140);
                arc(g, 36, 38, 14, 11, 190, 160);
                g.setColor(new Color(0xF0506A));
                g.fill(new RoundRectangle2D.Double(34, 46, 12, 15, 11, 11));
            }
            case "shy" -> {
                arc(g, 24, 32, 6, 5, 20, 140);
                arc(g, 48, 32, 6, 5, 20, 140);
                arc(g, 36, 40, 9, 8, 200, 140);
                g.setColor(new Color(255, 90, 90, 110));
                oval(g, 15, 42, 6.5, 4.5);
                oval(g, 57, 42, 6.5, 4.5);
            }
            case "sad" -> {
                eyes(g, 31);
                stroke(g, 3.4f);
                g.draw(line(16, 23, 27, 19));
                g.draw(line(56, 23, 45, 19));
                stroke(g, 4);
                arc(g, 36, 57, 12, 10, 25, 130);
            }
            case "cry" -> {
                arc(g, 23, 30, 6, 5, 200, 140);
                arc(g, 49, 30, 6, 5, 200, 140);
                arc(g, 36, 57, 11, 10, 25, 130);
                g.setPaint(new GradientPaint(0, 34, new Color(0x8ADCFF), 0, 64, new Color(0x2E96F0)));
                g.fill(new RoundRectangle2D.Double(18, 36, 9, 26, 9, 9));
                g.fill(new RoundRectangle2D.Double(45, 36, 9, 26, 9, 9));
            }
            case "angry", "rage" -> {
                eyes(g, 33);
                stroke(g, 4.4f);
                g.draw(line(14, 21, 29, 28));
                g.draw(line(58, 21, 43, 28));
                arc(g, 36, 56, 12, 9, 25, 130);
            }
            case "shock", "wow" -> {
                eyes(g, 27);
                oval(g, 36, 49, 8, 10);
            }
            case "sleepy", "afk" -> {
                arc(g, 23, 31, 7, 5, 200, 140);
                arc(g, 49, 31, 7, 5, 200, 140);
                oval(g, 36, 49, 5, 4.5);
            }
            case "hmm" -> {
                eyes(g, 30);
                stroke(g, 3.4f);
                g.draw(line(42, 18, 55, 21));
                stroke(g, 4);
                g.draw(line(27, 50, 45, 46));
            }
            case "party" -> {
                arc(g, 24, 32, 6, 5, 20, 140);
                arc(g, 48, 32, 6, 5, 20, 140);
                mouth(g, 36, 41, 13, 13);
                g.setPaint(new GradientPaint(30, 0, new Color(0xFF5C9A), 44, 18, new Color(0x7A5CFF)));
                g.fill(poly(24, 17, 38, -1, 50, 15));
                g.setColor(new Color(0x2FC27A));
                oval(g, 10, 22, 3, 3);
                g.setColor(new Color(0x2F8CF5));
                oval(g, 62, 26, 3, 3);
            }
            case "sick" -> {
                g.draw(line(19, 25, 28, 31, 19, 36));
                g.draw(line(53, 25, 44, 31, 53, 36));
                g.draw(line(24, 51, 30, 47, 36, 51, 42, 47, 48, 51));
            }
            default -> {
                eyes(g, 29);
                arc(g, 36, 37, 15, 14, 200, 140);
            }
        }
        g.setTransform(t);
    }

    private static Path2D line(double... xy) {
        Path2D p = new Path2D.Double();
        p.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) {
            p.lineTo(xy[i], xy[i + 1]);
        }
        return p;
    }

    private static void eyes(Graphics2D g, double y) {
        oval(g, 24, y, 4.4, 5.8);
        oval(g, 48, y, 4.4, 5.8);
    }

    private static void mouth(Graphics2D g, double cx, double y, double r, double h) {
        Path2D p = new Path2D.Double();
        p.moveTo(cx - r, y);
        p.curveTo(cx - r, y + h * 1.35, cx + r, y + h * 1.35, cx + r, y);
        p.quadTo(cx, y + 3, cx - r, y);
        p.closePath();
        g.fill(p);
        Shape old = g.getClip();
        g.clip(p);
        g.setColor(new Color(0xF0506A));
        oval(g, cx, y + h * 1.15, r * 0.7, h * 0.45);
        g.setClip(old);
    }

    // ------------------------------------------------------------------ stickers, on a 256 x 256 canvas

    private static java.awt.Font bold(float size) {
        try (var in = Emoji.class.getResourceAsStream("/assets/aqua/fonts/Inter-Bold.ttf")) {
            return java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, in).deriveFont(size);
        } catch (Exception e) {
            return new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.BOLD, (int) size);
        }
    }

    /** Drip, a drop of water with a mood and a word. */
    private static void sticker(Graphics2D g, String n) {
        AffineTransform t = g.getTransform();
        Path2D body = dropShape(128, 14, 206, 78);
        Area all = new Area(body);
        java.awt.Font f = bold(52);
        String word = switch (n) {
            case "love" -> "<3";
            case "sad" -> "aww";
            case "cool" -> "easy";
            case "rage" -> "grrr";
            default -> n;
        };
        var gv = f.createGlyphVector(g.getFontRenderContext(), word.toUpperCase(java.util.Locale.ROOT));
        double tw = gv.getVisualBounds().getWidth();
        double k = Math.min(1, 214 / tw);
        AffineTransform tt = AffineTransform.getTranslateInstance(128 - tw * k / 2, 238);
        tt.scale(k, k);
        Shape text = tt.createTransformedShape(gv.getOutline());
        Area white = new Area(new BasicStroke(18, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(body));
        white.add(all);
        Shape ears = extras(n);
        if (ears != null) {
            white.add(new Area(new BasicStroke(16, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(ears)));
            white.add(new Area(ears));
        }
        Area wt = new Area(new BasicStroke(20, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(text));
        wt.add(new Area(text));
        g.setColor(new Color(0, 20, 50, 46));
        g.translate(0, 3);
        g.fill(white);
        g.fill(wt);
        g.translate(0, -3);
        g.setColor(Color.WHITE);
        g.fill(white);
        if (ears != null) {
            glossy(g, ears, n.equals("love") ? 0xFF7B8D : 0x8FE4FF, n.equals("love") ? 0xE0305A : 0x2E9BF2);
        }
        int top = n.equals("rage") ? 0xFFA08A : 0xA6EEFF, bottom = n.equals("rage") ? 0xE23A3A : 0x1A7BEA;
        glossy(g, body, top, bottom);
        Shape clip = g.getClip();
        g.clip(body);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(128, 226), 96, new float[]{0, 1},
                new Color[]{new Color(150, 240, 255, n.equals("rage") ? 40 : 120), new Color(150, 240, 255, 0)}));
        g.fill(body);
        g.setClip(clip);
        g.setColor(new Color(255, 255, 255, 190));
        g.fill(new Ellipse2D.Double(84, 84, 15, 27));
        features(g, switch (n) {
            case "hi", "omw" -> "grin";
            case "gg", "thanks" -> "shy";
            case "nope" -> "hmm";
            default -> n;
        }, 128, 138, 1.55, new Color(0x0B2447));
        g.setColor(Color.WHITE);
        g.fill(wt);
        g.setPaint(new GradientPaint(0, 196, new Color(0x2FA8FF), 0, 240, new Color(0x1450C8)));
        if (n.equals("rage") || n.equals("love")) {
            g.setPaint(new GradientPaint(0, 196, new Color(0xFF6B7D), 0, 240, new Color(0xD0203F)));
        }
        g.fill(text);
        g.setTransform(t);
    }

    private static Shape extras(String n) {
        return switch (n) {
            case "hi" -> {
                Area a = new Area(new RoundRectangle2D.Double(200, 84, 22, 50, 22, 22));
                a.transform(AffineTransform.getRotateInstance(0.5, 205, 134));
                yield a;
            }
            case "gg", "thanks" -> {
                Area a = new Area(new Ellipse2D.Double(38, 122, 32, 26));
                a.add(new Area(new Ellipse2D.Double(186, 122, 32, 26)));
                yield a;
            }
            case "love" -> {
                Area a = new Area(heartShape(46, 62, 20));
                a.add(new Area(heartShape(212, 86, 15)));
                a.add(new Area(heartShape(196, 38, 11)));
                yield a;
            }
            case "afk" -> {
                Area a = new Area();
                double[][] z = {{188, 70, 1}, {210, 42, 1.35}};
                for (double[] q : z) {
                    Path2D p = line(0, 0, 14, 0, 0, 16, 14, 16);
                    Area l = new Area(new BasicStroke(6, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND).createStrokedShape(p));
                    l.transform(new AffineTransform(q[2], 0, 0, q[2], q[0], q[1]));
                    a.add(l);
                }
                yield a;
            }
            case "omw" -> {
                Area a = new Area(new RoundRectangle2D.Double(14, 96, 34, 10, 10, 10));
                a.add(new Area(new RoundRectangle2D.Double(4, 122, 40, 10, 10, 10)));
                a.add(new Area(new RoundRectangle2D.Double(16, 148, 28, 10, 10, 10)));
                yield a;
            }
            default -> null;
        };
    }
}
