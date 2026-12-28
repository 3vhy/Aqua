package dev.aqua.client.stream.show;

import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.GlyphAtlas;
import dev.aqua.client.render.world.FxLayers;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * What a show scene draws on: lit meshes, text, glass, glows and soft shadows in a right-handed space
 * with y up and the audience at +z. The same scene can be drawn into a picture ({@link StageView}) or
 * straight into the world.
 *
 * <p>Layers are drawn in a fixed order (solid, shadows, text, glass, glow), whatever order a scene adds
 * them in, so text never hides behind the thing it is written on.
 */
public final class Stage {
    private static final LinkedHashMap<RenderLayer, BufferAllocator> BUFFERS = new LinkedHashMap<>();
    private static VertexConsumerProvider.Immediate immediate;

    public final MatrixStack ms;
    /** Brightness of lit things: 1 on a screen, the light at that place in the world. */
    public final float light;
    /** Pixels per unit at distance 1 (for choosing the text's sharpness), or 0 in the world. */
    private final float pixels;
    private final Vector3f right;
    private final Vector3f up;
    private final Vector3f eye;
    private final Set<RenderLayer> text = new LinkedHashSet<>();
    private final Set<RenderLayer> shades = new LinkedHashSet<>();
    private boolean clear, glow, sparks;

    /** {@code right}, {@code up} and {@code eye} are the camera's, in the space of {@code ms}'s bottom entry. */
    public Stage(MatrixStack ms, float light, float pixels, Vector3f right, Vector3f up, Vector3f eye) {
        this.ms = ms;
        this.light = light;
        this.pixels = pixels;
        this.right = right;
        this.up = up;
        this.eye = eye;
    }

    private static VertexConsumer buffer(RenderLayer layer) {
        if (immediate == null) {
            immediate = VertexConsumerProvider.immediate(BUFFERS, new BufferAllocator(4096));
        }
        if (!BUFFERS.containsKey(layer)) {
            BUFFERS.put(layer, new BufferAllocator(Math.max(8192, Math.min(layer.getExpectedBufferSize(), 1 << 20))));
        }
        return immediate.getBuffer(layer);
    }

    // ------------------------------------------------------------------ meshes

    public Mesh solid() {
        return new Mesh(ms.peek(), buffer(FxLayers.solid()), light);
    }

    /** Lit glass, water, bubbles. */
    public Mesh clear() {
        clear = true;
        return new Mesh(ms.peek(), buffer(FxLayers.litTranslucent()), light);
    }

    /** Additive light: beams, flames. */
    public Mesh glow() {
        glow = true;
        return Mesh.flat(ms.peek(), buffer(FxLayers.GLOW), 1f);
    }

    // ------------------------------------------------------------------ transforms

    public Stage push() {
        ms.push();
        return this;
    }

    public Stage pop() {
        ms.pop();
        return this;
    }

    public Stage move(float x, float y, float z) {
        ms.translate(x, y, z);
        return this;
    }

    public Stage scale(float s) {
        ms.scale(s, s, s);
        return this;
    }

    public Stage scale(float x, float y, float z) {
        ms.scale(x, y, z);
        return this;
    }

    public Stage rotX(float rad) {
        ms.multiply(new org.joml.Quaternionf().rotationX(rad));
        return this;
    }

    public Stage rotY(float rad) {
        ms.multiply(new org.joml.Quaternionf().rotationY(rad));
        return this;
    }

    public Stage rotZ(float rad) {
        ms.multiply(new org.joml.Quaternionf().rotationZ(rad));
        return this;
    }

    /** Turns the current space to face the audience (keeps position and size). */
    public Stage faceCamera() {
        Matrix4f m = ms.peek().getPositionMatrix();
        Vector3f s = m.getScale(new Vector3f());
        Vector3f p = m.getTranslation(new Vector3f());
        Vector3f f = new Vector3f(right).cross(up);
        m.set(right.x * s.x, right.y * s.x, right.z * s.x, 0, up.x * s.y, up.y * s.y, up.z * s.y, 0,
                f.x * s.z, f.y * s.z, f.z * s.z, 0, p.x, p.y, p.z, 1);
        ms.peek().getNormalMatrix().set(new Matrix3f(m).invert().transpose());
        return this;
    }

    // ------------------------------------------------------------------ text

    public static float textWidth(String s, float cap, AquaFont.Weight w) {
        return AquaFont.worldAtlas(w, 64).width(s) * cap / (64 * 0.727f);
    }

    /** Cuts a name so it is at most {@code max} wide at that size. */
    public static String fit(String s, float cap, AquaFont.Weight w, float max) {
        if (textWidth(s, cap, w) <= max) {
            return s;
        }
        int n = s.length();
        while (n > 1 && textWidth(s.substring(0, n) + "…", cap, w) > max) {
            n--;
        }
        if (Character.isHighSurrogate(s.charAt(n - 1))) {
            n--;
        }
        return s.substring(0, Math.max(0, n)).stripTrailing() + "…";
    }

    /** The largest cap height up to {@code cap} at which {@code s} is at most {@code max} wide. */
    public static float fitSize(String s, float cap, AquaFont.Weight w, float max) {
        float tw = textWidth(s, cap, w);
        return tw <= max ? cap : cap * max / tw;
    }

    /**
     * Text on the plane z = {@code z} of the current space, reading from +z. {@code cap} is the height of
     * a capital letter; (x, y) is its vertical middle; {@code align} 0 = left, 0.5 = centre, 1 = right.
     */
    public void text(String s, float x, float y, float z, float cap, AquaFont.Weight w, int color, float align) {
        if (s.isEmpty() || Colors.alpha(color) < 3) {
            return;
        }
        Matrix4f m = ms.peek().getPositionMatrix();
        int px = 64;
        if (pixels > 0) {
            Vector3f p = m.transformPosition(x, y, z, new Vector3f());
            float dist = Math.max(0.1f, p.distance(eye));
            float size = cap * m.getScale(new Vector3f()).y / dist * pixels / 0.727f;
            // Text much smaller than its atlas would shimmer.
            px = size < 15 ? 20 : size < 30 ? 32 : 64;
        }
        GlyphAtlas atlas = AquaFont.worldAtlas(w, px);
        float unit = cap / (px * 0.727f);
        float pen = x - atlas.width(s) * unit * align;
        float base = y - cap / 2f;
        atlas.prepare(s);
        for (int i = 0; i < s.length(); i++) {
            GlyphAtlas.Glyph g = atlas.glyph(s.charAt(i));
            if (g.page() >= 0) {
                RenderLayer layer = FxLayers.ordered(atlas.page(g.page()).id());
                text.add(layer);
                VertexConsumer vc = buffer(layer);
                float x0 = pen + g.offsetX() * unit, x1 = x0 + g.width() * unit;
                float y0 = base - g.offsetY() * unit, y1 = y0 - g.height() * unit;
                vc.vertex(m, x0, y0, z).texture(g.u0(), g.v0()).color(color);
                vc.vertex(m, x0, y1, z).texture(g.u0(), g.v1()).color(color);
                vc.vertex(m, x1, y1, z).texture(g.u1(), g.v1()).color(color);
                vc.vertex(m, x1, y0, z).texture(g.u1(), g.v0()).color(color);
            }
            pen += g.advance() * unit;
        }
    }

    /** A name on a dark rounded label that faces the audience, centred on the current origin. */
    public void label(String s, float cap, int color, int plate) {
        push();
        faceCamera();
        float w = textWidth(s, cap, AquaFont.Weight.SEMIBOLD) + cap * 1.5f, h = cap * 2.1f;
        if (Colors.alpha(plate) > 0) {
            plate(-w / 2, -h / 2, w, h, h / 2, -0.004f, plate);
        }
        text(s, 0, 0, 0, cap, AquaFont.Weight.SEMIBOLD, color, 0.5f);
        pop();
    }

    /** A flat rounded rectangle in the current plane (not lit). */
    public void plate(float x, float y, float w, float h, float r, float z, int color) {
        Matrix4f m = ms.peek().getPositionMatrix();
        dev.aqua.client.render.font.GlyphAtlas a = AquaFont.worldAtlas(AquaFont.Weight.BOLD, 64);
        // The middle of a full block of ink: a plain white texel, so plates and letters share a layer and an order.
        GlyphAtlas.Glyph g = a.glyph('\u2014');
        RenderLayer layer = FxLayers.ordered(a.page(g.page()).id());
        text.add(layer);
        VertexConsumer vc = buffer(layer);
        float tu = (g.u0() + g.u1()) / 2, tv = (g.v0() + g.v1()) / 2;
        int seg = 6;
        float cx = x + w / 2, cy = y + h / 2;
        float px = 0, py = 0;
        for (int i = 0; i <= 4 * (seg + 1); i++) {
            int k = i % (4 * (seg + 1));
            int q = k / (seg + 1);
            double an = Math.PI / 2 * (q + (double) (k % (seg + 1)) / seg);
            float ax = (q == 0 || q == 3 ? x + w - r : x + r) + (float) Math.cos(an) * r;
            float ay = (q < 2 ? y + h - r : y + r) + (float) Math.sin(an) * r;
            if (i > 0) {
                vc.vertex(m, cx, cy, z).texture(tu, tv).color(color);
                vc.vertex(m, px, py, z).texture(tu, tv).color(color);
                vc.vertex(m, ax, ay, z).texture(tu, tv).color(color);
                vc.vertex(m, ax, ay, z).texture(tu, tv).color(color);
            }
            px = ax;
            py = ay;
        }
    }

    // ------------------------------------------------------------------ light and shade

    /** A soft round light facing the audience. */
    public void spark(float x, float y, float z, float size, int color) {
        sparks = true;
        quad(buffer(FxLayers.spark()), x, y, z, size, color);
    }

    private void quad(VertexConsumer vc, float x, float y, float z, float size, int color) {
        Vector3f p = ms.peek().getPositionMatrix().transformPosition(x, y, z, new Vector3f());
        float s = size * ms.peek().getPositionMatrix().getScale(new Vector3f()).x;
        float rx = right.x * s, ry = right.y * s, rz = right.z * s, ux = up.x * s, uy = up.y * s, uz = up.z * s;
        vc.vertex(p.x - rx - ux, p.y - ry - uy, p.z - rz - uz).texture(0, 1).color(color);
        vc.vertex(p.x - rx + ux, p.y - ry + uy, p.z - rz + uz).texture(0, 0).color(color);
        vc.vertex(p.x + rx + ux, p.y + ry + uy, p.z + rz + uz).texture(1, 0).color(color);
        vc.vertex(p.x + rx - ux, p.y + ry - uy, p.z + rz - uz).texture(1, 1).color(color);
    }

    /** A soft dark patch lying on the floor (y = {@code y}). */
    public void shadow(float x, float y, float z, float rx, float rz, float strength) {
        FxLayers.spark();
        RenderLayer layer = FxLayers.ordered(FxLayers.SPARK);
        shades.add(layer);
        VertexConsumer vc = buffer(layer);
        Matrix4f m = ms.peek().getPositionMatrix();
        int c = Colors.withAlpha(0xFF000000, Math.min(1f, strength));
        rx *= 1.5f;
        rz *= 1.5f;
        vc.vertex(m, x - rx, y, z - rz).texture(0, 0).color(c);
        vc.vertex(m, x - rx, y, z + rz).texture(0, 1).color(c);
        vc.vertex(m, x + rx, y, z + rz).texture(1, 1).color(c);
        vc.vertex(m, x + rx, y, z - rz).texture(1, 0).color(c);
    }

    /** A soft beam from (x, y0) up to y1, widening from w0 to w1, facing the audience. */
    public void beam(float x, float y0, float z, float y1, float w0, float w1, int bottom, int top) {
        glow = true;
        VertexConsumer vc = buffer(FxLayers.GLOW);
        Matrix4f m = ms.peek().getPositionMatrix();
        for (int side = -1; side <= 1; side += 2) {
            vc.vertex(m, x, y0, z).color(bottom);
            vc.vertex(m, x + side * w0, y0, z).color(Colors.withAlpha(bottom, 0f));
            vc.vertex(m, x + side * w1, y1, z).color(Colors.withAlpha(top, 0f));
            vc.vertex(m, x, y1, z).color(top);
        }
    }

    /** A real item, one unit tall, centred on the origin. */
    public void item(net.minecraft.item.ItemStack stack) {
        // Items have their own layers: what was added so far must be in the picture first.
        flush();
        StageItem.draw(ms, stack);
    }

    /** Draws everything added since the last call. */
    public void flush() {
        if (immediate == null) {
            return;
        }
        immediate.draw(FxLayers.solid());
        for (RenderLayer l : shades) {
            immediate.draw(l);
        }
        for (RenderLayer l : text) {
            immediate.draw(l);
        }
        if (clear) {
            immediate.draw(FxLayers.litTranslucent());
        }
        if (glow) {
            immediate.draw(FxLayers.GLOW);
        }
        if (sparks) {
            immediate.draw(FxLayers.spark());
        }
        shades.clear();
        text.clear();
        clear = glow = sparks = false;
    }

    /** Throws away anything half-recorded after an error, by drawing it nowhere useful. */
    static void abandon() {
        immediate = null;
        BUFFERS.values().forEach(BufferAllocator::close);
        BUFFERS.clear();
    }
}
