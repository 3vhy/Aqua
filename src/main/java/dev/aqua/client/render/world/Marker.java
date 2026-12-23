package dev.aqua.client.render.world;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.GlyphAtlas;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * A place in the world you marked yourself: a soft beam of light, a ring on the ground and a label on
 * a small dark pill that keeps its size on screen and can be read through the terrain. Places beyond
 * the draw distance are drawn on the same line of sight, just inside it, so they never disappear.
 */
public final class Marker {
    /** Label height on screen, as a share of the window height. */
    private static final float SIZE = 0.0175f;

    private Marker() {}

    /** How far away a marker can be drawn before the game would clip it. */
    private static double reach() {
        return Math.max(48, MinecraftClient.getInstance().options.getClampedViewDistance() * 16 * 0.9);
    }

    public static String distanceText(double d) {
        if (d < 1000) {
            return Math.round(d) + " m";
        }
        long tenths = Math.round(d / 100);
        return tenths / 10 + "." + tenths % 10 + " km";
    }

    /** {@code beamHeight} 0 leaves the beam out. */
    public static void draw(Fx fx, VertexConsumerProvider vcp, String name, double x, double y, double z, int color,
                            float beamHeight, boolean showDistance, float alpha) {
        double dx = x - fx.cam.x, dy = y - fx.cam.y, dz = z - fx.cam.z;
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double flat = Math.sqrt(dx * dx + dz * dz);
        double reach = reach();
        // Scaling towards the eye changes nothing on screen, only the depth.
        double k = dist > reach ? reach / dist : 1;
        if (beamHeight > 0) {
            // Standing in it, the beam would fill the view: it fades as you come close.
            float near = (float) Math.min(1, Math.max(0, (flat - 0.6) / 3));
            beam(fx, vcp.getBuffer(FxLayers.GLOW), dx * k, dy * k, dz * k, beamHeight * k, 0.32 * k, flat, Colors.fade(color, alpha * near), reach);
        }
        if (k == 1) {
            VertexConsumer glow = vcp.getBuffer(FxLayers.GLOW);
            float t = (System.nanoTime() / 1_000_000L % 2600) / 2600f;
            fx.ring(glow, x, y + 0.03, z, 0.62f, 0.07f, Colors.fade(color, alpha), 36);
            fx.ring(glow, x, y + 0.03, z, 0.62f + t * 0.9f, 0.05f, Colors.fade(color, alpha * (1 - t) * 0.7f), 36);
        }
        label(fx, vcp, name, showDistance ? distanceText(dist) : "", dx, dy + 2.6, dz, reach, color, alpha);
    }

    private static void beam(Fx fx, VertexConsumer vc, double x, double y, double z, double height, double radius, double flat, int color, double reach) {
        double h = Math.max(1e-3, Math.sqrt(x * x + z * z));
        double sx = -z / h, sz = x / h;
        // Never thinner than about two pixels, however far away.
        double r = Math.max(radius, h * 0.0022);
        int clear = color & 0xFFFFFF;
        int mid = Colors.fade(color, 0.42f);
        int core = Colors.fade(Colors.lerp(color | 0xFF000000, 0xFFFFFFFF, 0.55f), 0.75f * Colors.a(color));
        Matrix4f m = fx.matrices.peek().getPositionMatrix();
        double[] at = {0, 0.35, 1};
        float[] power = {1f, 0.62f, 0f};
        for (int i = 0; i < 2; i++) {
            double y0 = y + height * at[i], y1 = y + height * at[i + 1];
            int m0 = Colors.fade(mid, power[i]), m1 = Colors.fade(mid, power[i + 1]);
            int c0 = Colors.fade(core, power[i]), c1 = Colors.fade(core, power[i + 1]);
            strip(vc, m, x, z, sx, sz, y0, y1, -r, 0, clear, m0, clear, m1);
            strip(vc, m, x, z, sx, sz, y0, y1, 0, r, m0, clear, m1, clear);
            strip(vc, m, x, z, sx, sz, y0, y1, -r * 0.28, 0, clear, c0, clear, c1);
            strip(vc, m, x, z, sx, sz, y0, y1, 0, r * 0.28, c0, clear, c1, clear);
        }
    }

    private static void strip(VertexConsumer vc, Matrix4f m, double x, double z, double sx, double sz, double y0, double y1,
                              double a, double b, int a0, int b0, int a1, int b1) {
        vc.vertex(m, (float) (x + sx * a), (float) y0, (float) (z + sz * a)).color(a0);
        vc.vertex(m, (float) (x + sx * a), (float) y1, (float) (z + sz * a)).color(a1);
        vc.vertex(m, (float) (x + sx * b), (float) y1, (float) (z + sz * b)).color(b1);
        vc.vertex(m, (float) (x + sx * b), (float) y0, (float) (z + sz * b)).color(b0);
    }

    /** The label, centred at an offset from the camera; it keeps its size on screen. */
    private static void label(Fx fx, VertexConsumerProvider vcp, String name, String detail, double x, double y, double z,
                              double reach, int color, float alpha) {
        double d = Math.sqrt(x * x + y * y + z * z);
        Vector3f ahead = new Vector3f(0, 0, -1).rotate(fx.camera.getRotation());
        double facing = (x * ahead.x + y * ahead.y + z * ahead.z) / Math.max(1e-3, d);
        if (facing < 0.2) {
            return;
        }
        // Close by it grows no larger than a sign; far away it stays readable.
        double at = Math.min(d, Math.max(4, reach * 0.5));
        double s = at / Math.max(d, 1e-3);
        x *= s;
        y *= s;
        z *= s;
        MinecraftClient mc = MinecraftClient.getInstance();
        // World height of one window height at this depth, from the projection in use (zoom included).
        double view = 2 * at * facing * Math.tan(Math.toRadians(WorldView.fov()) / 2);
        // The label you are looking at comes forward a little.
        float focus = (float) Math.max(0, Math.min(1, (facing - 0.9945) / 0.004));
        float cap = (float) (view * SIZE * 0.72 * (1 + 0.18f * focus));
        int screenPx = Math.round(mc.getWindow().getFramebufferHeight() * SIZE);
        int px = screenPx > 34 ? 64 : 24;
        GlyphAtlas atlas = AquaFont.worldAtlas(AquaFont.Weight.SEMIBOLD, px);
        float unit = cap / (px * 0.727f);
        float nameW = atlas.width(name) * unit, detailW = detail.isEmpty() ? 0 : atlas.width(detail) * unit * 0.86f;
        float dot = cap * 0.62f, gap = cap * 0.62f;
        float total = dot + gap * 0.8f + nameW + (detailW > 0 ? gap + detailW : 0);
        float padX = cap * 0.95f, padY = cap * 0.72f;
        float a = alpha * (0.86f + 0.14f * focus);
        Quads q = new Quads(fx.matrices.peek().getPositionMatrix(), fx.right, fx.up, (float) x, (float) y, (float) z);
        float left = -total / 2 - padX, top = cap / 2 + padY;
        VertexConsumer box = vcp.getBuffer(FxLayers.orderedSeeThrough(NametagRenderer.Textures.box()));
        // A hairline of light around a dark, slightly see-through pill.
        float rim = cap * 0.07f;
        q.pill(box, left - rim, top + rim, total + (padX + rim) * 2, cap + (padY + rim) * 2, Colors.fade(0xFFFFFFFF, 0.24f * a));
        q.pill(box, left, top, total + padX * 2, cap + padY * 2, Colors.fade(0xFF0E1420, 0.78f * a));
        float pen = -total / 2;
        q.pill(box, pen, dot / 2, dot, dot, Colors.fade(color | 0xFF000000, a));
        pen += dot + gap * 0.8f;
        pen = q.text(vcp, atlas, name, pen, -cap / 2, unit, Colors.fade(0xFFFFFFFF, a));
        if (detailW > 0) {
            q.text(vcp, atlas, detail, pen + gap, -cap / 2, unit * 0.86f, Colors.fade(0xFFFFFFFF, 0.66f * a));
        }
    }

    /** Flat, camera-facing quads around one point; y points up. */
    private record Quads(Matrix4f m, Vector3f r, Vector3f u, float x, float y, float z) {
        void vertex(VertexConsumer vc, float lx, float ly, float tu, float tv, int color) {
            vc.vertex(m, x + r.x * lx + u.x * ly, y + r.y * lx + u.y * ly, z + r.z * lx + u.z * ly).texture(tu, tv).color(color);
        }

        void quad(VertexConsumer vc, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int color) {
            vertex(vc, x0, y0, u0, v0, color);
            vertex(vc, x0, y1, u0, v1, color);
            vertex(vc, x1, y1, u1, v1, color);
            vertex(vc, x1, y0, u1, v0, color);
        }

        /** Round-ended box from the corners of the small rounded texture. */
        void pill(VertexConsumer vc, float left, float top, float w, float h, int color) {
            float c = Math.min(w, h) / 2;
            quad(vc, left, top, left + c, top - h, 0, 0, 0.5f, 1, color);
            if (w > c * 2) {
                quad(vc, left + c, top, left + w - c, top - h, 0.5f, 0, 0.5f, 1, color);
            }
            quad(vc, left + w - c, top, left + w, top - h, 0.5f, 0, 1, 1, color);
        }

        float text(VertexConsumerProvider vcp, GlyphAtlas atlas, String s, float pen, float baseline, float unit, int color) {
            for (int i = 0; i < s.length(); i++) {
                GlyphAtlas.Glyph g = atlas.glyph(s.charAt(i));
                if (g.page() >= 0) {
                    float x0 = pen + g.offsetX() * unit, y0 = baseline - g.offsetY() * unit;
                    quad(vcp.getBuffer(FxLayers.orderedSeeThrough(atlas.page(g.page()).id())), x0, y0, x0 + g.width() * unit, y0 - g.height() * unit,
                            g.u0(), g.v0(), g.u1(), g.v1(), color);
                }
                pen += g.advance() * unit;
            }
            return pen;
        }
    }
}
