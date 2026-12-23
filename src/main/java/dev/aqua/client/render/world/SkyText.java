package dev.aqua.client.render.world;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.GlyphAtlas;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Big text standing in the sky: letters set along an arc around a point in the world and leaning towards it,
 * like writing on the inside of a dome. Nothing here follows the camera.
 */
public final class SkyText {
    private static final int PX = 96;

    /** How a letter is coloured. u runs along the line (0..1), sung is 0..1 for this letter. */
    @FunctionalInterface
    public interface Ink {
        int at(float u, boolean top, float sung);
    }

    private final Matrix4f m;
    private final VertexConsumerProvider vcp;
    private final boolean through;
    /** Middle of the arc relative to the camera, its radius, and the direction of the text's centre. */
    private final double ox, oy, oz;
    private final float radius, sinB, cosB, sinE, cosE;

    /**
     * @param centre  the point the arc goes around (world)
     * @param radius  how far the text is from it
     * @param bearing direction of the middle of the text, in Minecraft yaw degrees
     * @param height  degrees above the horizon, seen from {@code centre}
     */
    public SkyText(Fx fx, VertexConsumerProvider vcp, Vec3d centre, float radius, float bearing, float height, boolean through) {
        this.m = fx.matrices.peek().getPositionMatrix();
        this.vcp = vcp;
        this.through = through;
        this.ox = centre.x - fx.cam.x;
        this.oy = centre.y - fx.cam.y;
        this.oz = centre.z - fx.cam.z;
        this.radius = radius;
        this.sinB = (float) Math.sin(Math.toRadians(bearing));
        this.cosB = (float) Math.cos(Math.toRadians(bearing));
        this.sinE = (float) Math.sin(Math.toRadians(height));
        this.cosE = (float) Math.cos(Math.toRadians(height));
    }

    /** The world position of the middle of the text. */
    public static Vec3d middle(Vec3d centre, float radius, float bearing, float height) {
        double b = Math.toRadians(bearing), e = Math.toRadians(height);
        return centre.add(-Math.sin(b) * Math.cos(e) * radius, Math.sin(e) * radius, Math.cos(b) * Math.cos(e) * radius);
    }

    private static GlyphAtlas atlas() {
        return AquaFont.worldAtlas(AquaFont.Weight.BOLD, PX);
    }

    /** Prepares new letters outside world rendering. */
    public static void prepare(String text) {
        atlas().prepare(text);
    }

    public static float width(String text, float height) {
        return atlas().width(text) * height / (PX * 0.73f);
    }

    /** A point of the sheet the text is written on: x along the arc, y up the dome, z towards the middle (all blocks). */
    private void point(VertexConsumer vc, float x, float y, float z, float u, float v, int color) {
        // Round the dome along a great circle, so the line looks level from the middle, with a gentle arch.
        float a = x / radius, r = radius - z;
        y -= x * x / radius * 0.16f;
        float ahead = r * (float) Math.cos(a), right = r * (float) Math.sin(a);
        float flat = ahead * cosE - y * sinE, up = ahead * sinE + y * cosE;
        vc.vertex(m, (float) (ox - sinB * flat - cosB * right), (float) (oy + up), (float) (oz + cosB * flat - sinB * right)).texture(u, v).color(color);
    }

    /**
     * One line, centred at height {@code y0} on the dome.
     *
     * @param sung   how much of the line has been sung, in letters (use a large number for "all")
     * @param lift   how far the letter being sung rises, as a share of the height
     * @param z      closer (+) or further (-) than the dome
     */
    public void line(String text, float y0, float height, float z, float sung, float lift, Ink ink) {
        run(text, y0, height, z, 0, 0, sung, lift, ink, false);
    }

    /** Soft light around the letters. */
    public void glow(String text, float y0, float height, float sung, float lift, float spread, Ink ink) {
        for (int k = 0; k < 14; k++) {
            boolean outer = k >= 6;
            double a = Math.PI * 2 * (outer ? (k - 6) / 8.0 : k / 6.0 + 0.08);
            float r = height * spread * (outer ? 0.16f : 0.07f);
            float dx = (float) Math.cos(a) * r, dy = (float) Math.sin(a) * r;
            float w = outer ? 0.075f : 0.13f;
            run(text, y0, height, -0.05f * k, dx, dy, sung, lift, (u, top, s) -> Colors.fade(ink.at(u, top, s), w), true);
        }
    }

    private void run(String text, float y0, float height, float z, float dx, float dy, float sung, float lift, Ink ink, boolean light) {
        GlyphAtlas atlas = atlas();
        float unit = height / (PX * 0.73f);
        float total = atlas.width(text) * unit;
        float pen = -total / 2f, base = y0 - height / 2f;
        for (int i = 0; i < text.length(); i++) {
            GlyphAtlas.Glyph g = atlas.glyph(text.charAt(i));
            float adv = g.advance() * unit;
            if (g.page() >= 0) {
                var tex = atlas.page(g.page()).id();
                VertexConsumer vc = vcp.getBuffer(light ? through ? WearLayers.glowThrough(tex) : FxLayers.texturedGlow(tex)
                        : through ? FxLayers.orderedSeeThrough(tex) : WearLayers.skyText(tex));
                float done = Math.max(0, Math.min(1, sung - i));
                float near = Math.max(0, 1 - Math.abs(sung - i - 0.5f) / 2.2f);
                float up = lift * height * near * near * (3 - 2 * near);
                float x0 = pen + g.offsetX() * unit + dx, x1 = x0 + g.width() * unit;
                float yTop = base - g.offsetY() * unit + dy + up, yBottom = yTop - g.height() * unit;
                float ul = (pen + total / 2) / total, ur = (pen + adv + total / 2) / total;
                if (done > 0.02f && done < 0.98f) {
                    float xm = x0 + (x1 - x0) * done, um = g.u0() + (g.u1() - g.u0()) * done;
                    quad(vc, x0, xm, yTop, yBottom, z, g.u0(), um, g.v0(), g.v1(), ul, ur, 1, ink);
                    quad(vc, xm, x1, yTop, yBottom, z, um, g.u1(), g.v0(), g.v1(), ul, ur, 0, ink);
                } else {
                    quad(vc, x0, x1, yTop, yBottom, z, g.u0(), g.u1(), g.v0(), g.v1(), ul, ur, Math.round(done), ink);
                }
            }
            pen += adv;
        }
    }

    private void quad(VertexConsumer vc, float x0, float x1, float yt, float yb, float z, float u0, float u1, float v0, float v1, float ul, float ur, float sung, Ink ink) {
        int tl = ink.at(ul, true, sung), bl = ink.at(ul, false, sung), tr = ink.at(ur, true, sung), br = ink.at(ur, false, sung);
        if (((tl | bl | tr | br) >>> 24) == 0) {
            return;
        }
        point(vc, x0, yt, z, u0, v0, tl);
        point(vc, x0, yb, z, u0, v1, bl);
        point(vc, x1, yb, z, u1, v1, br);
        point(vc, x1, yt, z, u1, v0, tr);
    }
}
