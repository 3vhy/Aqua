package dev.aqua.client.phone.device;

import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.phone.device.PhoneMesh.Outline;
import dev.aqua.client.render.Colors;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/**
 * The phone as a 3D object. Everything is in millimetres, y down, centred on the device; the screen
 * looks along -z. Bodies are built once per model and finish and replayed.
 */
public final class PhoneDevice {
    /** What one frame of the phone looks like. {@code open} is 0 (folded) to 1 and only matters for the Duo. */
    public record State(PhoneModel model, Finish finish, float open, boolean innerPicture, float brightness, float glare, boolean sideways) {}

    private record Key(PhoneModel model, Finish finish, int part) {}

    private static final int BLACK = 0xFF060709;
    private static final float LIFT = 0.07f;
    private static final Map<Key, BakedMesh> BAKED = new HashMap<>();

    private PhoneDevice() {}

    private static BakedMesh baked(PhoneModel m, Finish f, int part) {
        if (BAKED.size() > 60) {
            BAKED.clear();
        }
        return BAKED.computeIfAbsent(new Key(m, f, part), k -> BakedMesh.of(mesh -> {
            switch (m) {
                case SIXTEEN -> sixteen(mesh, f);
                case EIGHTEEN_PRO -> pro(mesh, f);
                case DUO -> {
                    if (part == 0) {
                        duoRight(mesh, f);
                    } else if (part == 1) {
                        duoLeft(mesh, f);
                    } else {
                        spine(mesh, f);
                    }
                }
            }
        }));
    }

    // ------------------------------------------------------------------ building

    private static Outline body(PhoneModel m) {
        return Outline.centred(m.width, m.height, m.corner);
    }

    /** Glass front with a polished edge and a thin gap to the metal. */
    private static void front(Mesh m, Outline o, float z, float edge) {
        m.mat(Material.LACQUER);
        PhoneMesh.shell(m, o.inset(edge), new float[][]{{0.75f, z - 0.32f}, {0.45f, z - 0.29f}, {0.18f, z - 0.18f}, {0f, z + 0.05f}}, PhoneMesh.SEG, BLACK);
        PhoneMesh.face(m, o.inset(edge + 0.75f), z - 0.32f, PhoneMesh.SEG, BLACK);
    }

    private static void button(Mesh m, float side, float y, float len, float halfWidth, int color) {
        float x0 = side > 0 ? side - 0.6f : side - 0.42f, x1 = side > 0 ? side + 0.42f : side + 0.6f;
        m.roundedBox(x0, y - len / 2, -halfWidth, x1, y + len / 2, halfWidth, 0.42f, 3, color);
    }

    /** Lines in the metal, a socket and speaker holes at the bottom, buttons on the sides. */
    private static void frameDetails(Mesh m, PhoneModel p, Finish f, float hx, boolean actionButton, boolean shutter) {
        float w = p.width / 2, h = p.height / 2;
        int line = Colors.darken(f.metal, 0.28f);
        m.mat(Material.PLASTIC);
        float half = p.depth / 2 - 1.0f, out = 0.025f;
        for (int s = -1; s <= 1; s += 2) {
            float x = s * (w + out);
            for (float y : new float[]{-h + p.corner + 4, h - p.corner - 4}) {
                m.quad(x, y - 0.55f, -half, x, y + 0.55f, -half, x, y + 0.55f, half, x, y - 0.55f, half, line, 0.8f);
            }
        }
        for (float y : new float[]{-h - out, h + out}) {
            float x = y < 0 ? w - p.corner - 5 : -w + p.corner + 5;
            m.quad(x - 0.55f, y, -half, x + 0.55f, y, -half, x + 0.55f, y, half, x - 0.55f, y, half, line, 0.8f);
        }
        m.mat(Material.BRUSHED.withGloss(0.62f));
        int b = Colors.brighten(f.metal, 0.06f);
        float half2 = Math.min(1.35f, p.depth / 2 - 1.2f);
        button(m, w, -h * 0.40f, 17f, half2, b);
        if (actionButton) {
            button(m, -w, -h * 0.56f, 7.5f, half2, b);
        }
        button(m, -w, -h * 0.36f, 10.5f, half2, b);
        button(m, -w, -h * 0.17f, 10.5f, half2, b);
        if (shutter) {
            m.mat(Material.LACQUER);
            m.roundedBox(w - 0.5f, h * 0.30f, -1.1f, w + 0.12f, h * 0.30f + 16f, 1.1f, 0.25f, 3, Colors.darken(f.metal, 0.2f));
        }
        // Socket and speaker holes on the bottom edge.
        m.mat(Material.MATTE);
        float y = h + 0.03f;
        float r = 1.25f;
        float[][] slot = Outline.centred(8.6f, 2 * r, r).points(6);
        for (int i = 0; i < slot.length; i++) {
            float[] a = slot[i], c = slot[(i + 1) % slot.length];
            m.tri(hx, y, 0, hx + a[0], y, a[1], hx + c[0], y, c[1], 0xFF101114, 1f);
        }
        for (int s = -1; s <= 1; s += 2) {
            for (int i = 0; i < 5; i++) {
                float cx = hx + s * (9.5f + i * 2.5f);
                for (int k = 0; k < 10; k++) {
                    double a0 = Math.PI * 2 * k / 10, a1 = Math.PI * 2 * (k + 1) / 10;
                    m.tri(cx, y, 0, cx + 0.8f * (float) Math.cos(a0), y, 0.8f * (float) Math.sin(a0), cx + 0.8f * (float) Math.cos(a1), y,
                            0.8f * (float) Math.sin(a1), 0xFF101114, 1f);
                }
            }
        }
    }

    private static void sixteen(Mesh m, Finish f) {
        PhoneModel p = PhoneModel.SIXTEEN;
        Outline o = body(p);
        float z = p.depth / 2, e = 1.15f;
        m.mat(Material.BRUSHED.withGloss(0.55f));
        PhoneMesh.shell(m, o, PhoneMesh.sideProfile(-z, z, e, 6), PhoneMesh.SEG, f.metal);
        front(m, o, -z, e);
        // Colour-infused glass back, softly polished.
        m.mat(new Material(0.05f, 0.72f, 0f, 0.2f));
        PhoneMesh.shell(m, o.inset(e), new float[][]{{0f, z - 0.05f}, {0.2f, z + 0.12f}, {0.55f, z + 0.2f}}, PhoneMesh.SEG, f.glass);
        PhoneMesh.face(m, o.inset(e + 0.55f), z + 0.2f, PhoneMesh.SEG, f.glass);
        frameDetails(m, p, f, 0, true, true);
        // Upright camera pill at the top left of the back (which is +x seen from the front).
        float cx = p.width / 2 - 16.6f, cy = -p.height / 2 + 24.5f, r = 11.2f, len = 19.6f;
        Outline pill = new Outline(cx - r, cy - r - len / 2, cx + r, cy + r + len / 2, r, r, r, r);
        m.mat(new Material(0.1f, 0.85f, 0f, 0.3f));
        PhoneMesh.shell(m, pill, new float[][]{{-0.9f, z + 0.2f}, {-0.35f, z + 0.35f}, {0f, z + 0.8f}, {0.05f, z + 1.4f}, {0.3f, z + 1.75f}, {0.8f, z + 1.9f}}, PhoneMesh.SEG, f.panel);
        PhoneMesh.face(m, pill.inset(0.8f), z + 1.9f, PhoneMesh.SEG, f.panel);
        PhoneMesh.lens(m, cx, cy - len / 2, z + 1.9f, 8.1f, f.metal);
        PhoneMesh.lens(m, cx, cy + len / 2, z + 1.9f, 8.1f, f.metal);
        PhoneMesh.flash(m, cx - 17.2f, cy - 5f, z + 0.2f, 3.1f);
        m.mat(Material.MATTE);
        PhoneMesh.disc(m, cx - 17.2f, cy + 4f, z + 0.24f, 0.7f, 12, 0xFF15161A);
        emblem(m, f, z + 0.24f, 6);
    }

    private static void emblem(Mesh m, Finish f, float z, float cy) {
        m.mat(Material.STEEL.withGloss(0.9f));
        PhoneMesh.drop(m, 0, cy, z, 7.4f, Colors.lerp(f.metal, 0xFFFFFFFF, 0.35f));
    }

    private static void pro(Mesh m, Finish f) {
        PhoneModel p = PhoneModel.EIGHTEEN_PRO;
        Outline o = body(p);
        float z = p.depth / 2, e = 1.7f;
        Material metal = Material.BRUSHED.withGloss(0.5f);
        m.mat(metal);
        PhoneMesh.shell(m, o, PhoneMesh.sideProfile(-z, z, e, 7), PhoneMesh.SEG, f.metal);
        front(m, o, -z, e * 0.62f);
        m.mat(metal);
        PhoneMesh.face(m, o.inset(e), z, PhoneMesh.SEG, f.metal);
        frameDetails(m, p, f, 0, true, true);
        // Raised metal bar across the whole back with three cameras.
        float x = p.width / 2 - 2.6f, top = -p.height / 2 + 2.6f, bot = top + 43f;
        Outline bar = new Outline(-x, top, x, bot, 11.5f, 11.5f, 11.5f, 11.5f);
        m.mat(metal);
        PhoneMesh.shell(m, bar, new float[][]{{-1.6f, z}, {-0.9f, z + 0.12f}, {-0.3f, z + 0.5f}, {0f, z + 1.2f}, {0.2f, z + 1.7f}, {0.7f, z + 2.1f}, {1.4f, z + 2.25f}}, PhoneMesh.SEG,
                f.metal);
        PhoneMesh.face(m, bar.inset(1.4f), z + 2.25f, PhoneMesh.SEG, f.metal);
        float lx = x - 11.6f, ly = top + 11.6f;
        PhoneMesh.lens(m, lx, ly, z + 2.25f, 8.6f, f.metal);
        PhoneMesh.lens(m, lx, ly + 19.8f, z + 2.25f, 8.6f, f.metal);
        PhoneMesh.lens(m, lx - 18.4f, ly + 9.9f, z + 2.25f, 8.6f, f.metal);
        PhoneMesh.flash(m, -x + 9.5f, top + 10.5f, z + 2.25f, 3.6f);
        m.mat(Material.LACQUER);
        PhoneMesh.turned(m, -x + 9.5f, top + 32.5f, new float[][]{{3.4f, z + 2.25f}, {3.3f, z + 2.45f}, {2.9f, z + 2.5f}, {0f, z + 2.5f}}, 28, 0xFF0A0B0F);
        m.mat(Material.MATTE);
        PhoneMesh.disc(m, -x + 9.5f, top + 21.5f, z + 2.29f, 0.75f, 12, 0xFF131417);
        // Glass inlay below the bar.
        Outline glass = new Outline(-x - 0.2f, bot + 3.2f, x + 0.2f, p.height / 2 - 2.4f, 4.5f, 4.5f, p.corner - 2.4f, p.corner - 2.4f);
        m.mat(new Material(0.05f, 0.8f, 0f, 0.2f));
        PhoneMesh.shell(m, glass, new float[][]{{0f, z - 0.02f}, {0.15f, z + 0.1f}, {0.5f, z + 0.14f}}, PhoneMesh.SEG, f.panel);
        PhoneMesh.face(m, glass.inset(0.5f), z + 0.14f, PhoneMesh.SEG, f.panel);
        emblem(m, f, z + 0.18f, bot + (p.height / 2 - bot) / 2);
    }

    /** One half of the Duo; {@code s} is +1 for the right half. x = 0 is the hinge. */
    private static Outline half(float s) {
        PhoneModel p = PhoneModel.DUO;
        float r = p.corner, h = p.height / 2, q = 1.2f;
        return s > 0 ? new Outline(0.12f, -h, p.width, h, q, r, r, q) : new Outline(-p.width, -h, -0.12f, h, r, q, q, r);
    }

    private static void duoBase(Mesh m, Finish f, float s, boolean glassBack) {
        PhoneModel p = PhoneModel.DUO;
        Outline o = half(s);
        float z = p.depth / 2, e = 0.95f;
        m.mat(Material.BRUSHED.withGloss(0.68f));
        PhoneMesh.shell(m, o, PhoneMesh.sideProfile(-z, z, e, 5), PhoneMesh.SEG, f.metal);
        m.mat(Material.LACQUER);
        PhoneMesh.shell(m, o.inset(0.6f), new float[][]{{0.4f, -z - 0.18f}, {0.15f, -z - 0.12f}, {0f, -z + 0.3f}}, PhoneMesh.SEG, BLACK);
        PhoneMesh.face(m, o.inset(1.0f), -z - 0.18f, PhoneMesh.SEG, BLACK);
        if (glassBack) {
            m.mat(new Material(0.05f, 0.72f, 0f, 0.2f));
            PhoneMesh.shell(m, o.inset(0.7f), new float[][]{{0f, z - 0.2f}, {0.2f, z + 0.08f}, {0.5f, z + 0.14f}}, PhoneMesh.SEG, f.glass);
            PhoneMesh.face(m, o.inset(1.2f), z + 0.14f, PhoneMesh.SEG, f.glass);
        } else {
            m.mat(Material.LACQUER);
            PhoneMesh.shell(m, o.inset(0.6f), new float[][]{{0f, z - 0.3f}, {0.15f, z + 0.12f}, {0.4f, z + 0.18f}}, PhoneMesh.SEG, BLACK);
            PhoneMesh.face(m, o.inset(1.0f), z + 0.18f, PhoneMesh.SEG, BLACK);
        }
        // Lines in the metal of the outer edge.
        int line = Colors.darken(f.metal, 0.28f);
        m.mat(Material.PLASTIC);
        float x = s * (p.width + 0.025f), hh = p.height / 2, hz = z - 1f;
        for (float y : new float[]{-hh + 15, hh - 15}) {
            m.quad(x, y - 0.5f, -hz, x, y + 0.5f, -hz, x, y + 0.5f, hz, x, y - 0.5f, hz, line, 0.8f);
        }
    }

    /** Right half: cameras on the back, power button on its outer edge. */
    private static void duoRight(Mesh m, Finish f) {
        PhoneModel p = PhoneModel.DUO;
        duoBase(m, f, 1, true);
        float z = p.depth / 2 + 0.14f, h = p.height / 2;
        m.mat(Material.BRUSHED.withGloss(0.62f));
        button(m, p.width, -h * 0.42f, 15f, 1.1f, Colors.brighten(f.metal, 0.06f));
        button(m, p.width, -h * 0.12f, 9f, 1.1f, Colors.brighten(f.metal, 0.06f));
        float cy = -h + 15.5f, r = 10.2f;
        Outline pill = new Outline(14, cy - r, p.width - 6, cy + r, r, r, r, r);
        m.mat(new Material(0.1f, 0.85f, 0f, 0.3f));
        PhoneMesh.shell(m, pill, new float[][]{{-0.8f, z}, {-0.3f, z + 0.15f}, {0f, z + 0.6f}, {0.05f, z + 1.2f}, {0.3f, z + 1.5f}, {0.8f, z + 1.6f}}, PhoneMesh.SEG, f.panel);
        PhoneMesh.face(m, pill.inset(0.8f), z + 1.6f, PhoneMesh.SEG, f.panel);
        PhoneMesh.lens(m, p.width - 6 - r, cy, z + 1.6f, 7.6f, f.metal);
        PhoneMesh.lens(m, p.width - 6 - r - 18.6f, cy, z + 1.6f, 7.6f, f.metal);
        PhoneMesh.flash(m, 14 + r + 2, cy, z + 1.6f, 2.8f);
        m.mat(Material.MATTE);
        PhoneMesh.disc(m, 14 + r + 9, cy, z + 1.64f, 0.7f, 12, 0xFF131417);
        m.mat(Material.STEEL.withGloss(0.9f));
        PhoneMesh.drop(m, p.width / 2, 8, z + 0.04f, 7f, Colors.lerp(f.metal, 0xFFFFFFFF, 0.35f));
    }

    /** Left half: the outer screen is on its back. */
    private static void duoLeft(Mesh m, Finish f) {
        duoBase(m, f, -1, false);
    }

    private static void spine(Mesh m, Finish f) {
        PhoneModel p = PhoneModel.DUO;
        float h = p.height / 2;
        m.mat(Material.BRUSHED.withGloss(0.75f));
        float r = 2.35f;
        m.surface(24, 6, f.metal, (u, v, o) -> {
            double a = u * Math.PI * 2;
            float y = v < 0.17f ? -h + 0.6f : v > 0.83f ? h - 0.6f : -h + 1.2f + (v - 0.17f) / 0.66f * (2 * h - 2.4f);
            float k = v < 0.01f || v > 0.99f ? 0f : v < 0.18f || v > 0.82f ? r - 0.5f : r;
            o.set((float) Math.cos(a) * k, y, (float) Math.sin(a) * k);
        });
        m.mat(Material.STEEL);
        for (float y : new float[]{-h * 0.62f, h * 0.62f}) {
            m.surface(24, 1, Colors.darken(f.metal, 0.35f), (u, v, o) -> {
                double a = u * Math.PI * 2;
                o.set((float) Math.cos(a) * (r + 0.03f), y + (v - 0.5f) * 0.6f, (float) Math.sin(a) * (r + 0.03f));
            });
        }
    }

    // ------------------------------------------------------------------ drawing

    /** How far the Duo's two halves have moved from flat, in degrees (180 = folded). */
    private static float fold(State s) {
        return 180f * (1f - Math.max(0f, Math.min(1f, s.open)));
    }

    /** Puts x = 0 on the hinge; folded, the closed phone is centred instead. */
    private static void toHinge(Matrix4f m, State s) {
        float closed = 1f - s.open;
        m.translate(-PhoneModel.DUO.width / 2 * closed, 0, PhoneModel.DUO.depth / 2 * closed);
    }

    private static void leftHalf(Matrix4f m, State s) {
        float z = -PhoneModel.DUO.depth / 2 - 0.3f;
        m.translate(0, 0, z).rotateY((float) Math.toRadians(-fold(s))).translate(0, 0, -z);
    }

    /** The metal, glass and cameras, for {@code FxLayers.SOLID}. */
    public static void drawBody(Mesh m, State s) {
        if (!s.model.folds()) {
            baked(s.model, s.finish, 0).draw(m);
            return;
        }
        Mesh h = m.transformed(x -> toHinge(x, s));
        baked(s.model, s.finish, 0).draw(h);
        baked(s.model, s.finish, 1).draw(h.transformed(x -> leftHalf(x, s)));
        float half = fold(s) / 2;
        baked(s.model, s.finish, 2).draw(h.transformed(x -> x.translate(0, 0, -PhoneModel.DUO.depth / 2)
                .rotateY((float) Math.toRadians(-half)).translate(0, 0, PhoneModel.DUO.depth / 2 + 0.1f * (1 - s.open))));
    }

    /**
     * The picture, for {@code SurfaceLayers.of(texture)}. {@code uv} false draws plain black where the
     * picture is switched off.
     */
    public static void drawScreen(MatrixStack.Entry e, VertexConsumer vc, State s) {
        Matrix4f m = new Matrix4f(e.getPositionMatrix());
        PhoneModel p = s.model;
        int c = grey(s.brightness);
        if (!p.folds()) {
            Outline o = Outline.centred(p.screenW(false), p.screenH(), p.screenCorner());
            picture(m, vc, o, -p.depth / 2 - 0.32f - LIFT, 0, 1, false, s.sideways, c);
            return;
        }
        toHinge(m, s);
        float hh = p.screenH() / 2, r = p.screenCorner(), b = p.bezel;
        float z = -p.depth / 2 - 0.18f - LIFT;
        if (s.open > 0.02f) {
            int on = s.innerPicture ? c : 0xFF000000;
            picture(m, vc, new Outline(0, -hh, p.width - b, hh, 0.05f, r, r, 0.05f), z, 0.5f, 1f, false, false, on);
        }
        leftHalf(m, s);
        if (s.open > 0.02f) {
            int on = s.innerPicture ? c : 0xFF000000;
            picture(m, vc, new Outline(-p.width + b, -hh, 0, hh, r, 0.05f, 0.05f, r), z, 0f, 0.5f, false, false, on);
        }
        if (s.open < 0.995f) {
            // The outer screen looks the other way: its left edge is at the hinge.
            Outline o = new Outline(-p.width + b, -hh, -b, hh, r, r, r, r);
            picture(m, vc, o, -z, 0f, 1f, true, s.sideways, s.innerPicture ? 0xFF000000 : c);
        }
    }

    private static int grey(float b) {
        int v = Math.round(255 * Math.max(0, Math.min(1, b)));
        return 0xFF000000 | v << 16 | v << 8 | v;
    }

    private static void picture(Matrix4f m, VertexConsumer vc, Outline o, float z, float u0, float u1, boolean mirror, boolean side, int color) {
        float[][] p = o.points(PhoneMesh.SEG);
        float cx = (o.x0() + o.x1()) / 2, cy = (o.y0() + o.y1()) / 2;
        for (int i = 0; i < p.length; i++) {
            float[] a = p[i], b = p[(i + 1) % p.length];
            put(m, vc, o, cx, cy, z, u0, u1, mirror, side, color);
            put(m, vc, o, a[0], a[1], z, u0, u1, mirror, side, color);
            put(m, vc, o, b[0], b[1], z, u0, u1, mirror, side, color);
            put(m, vc, o, b[0], b[1], z, u0, u1, mirror, side, color);
        }
    }

    private static void put(Matrix4f m, VertexConsumer vc, Outline o, float x, float y, float z, float u0, float u1, boolean mirror, boolean side, int color) {
        float u = (x - o.x0()) / (o.x1() - o.x0()), v = (y - o.y0()) / (o.y1() - o.y0());
        if (mirror) {
            u = 1 - u;
        }
        if (side) {
            // The phone lies on its right side: the picture's left edge is the phone's top edge.
            vc.vertex(m, x, y, z).texture(v, u).color(color);
            return;
        }
        vc.vertex(m, x, y, z).texture(u0 + (u1 - u0) * u, 1 - v).color(color);
    }

    /** A soft diagonal reflection that slides over the glass as the phone turns, for {@code FxLayers.GLOW}. */
    public static void drawGlare(MatrixStack.Entry e, VertexConsumer vc, State s) {
        PhoneModel p = s.model;
        Matrix4f m = new Matrix4f(e.getPositionMatrix());
        float b = p.bezel * 0.55f;
        if (!p.folds()) {
            glare(m, vc, body(p).inset(b), -p.depth / 2 - 0.32f - LIFT * 2, s.glare, 1f);
            return;
        }
        toHinge(m, s);
        float z = -p.depth / 2 - 0.18f - LIFT * 2;
        if (s.open > 0.02f) {
            glare(m, vc, half(1).inset(b), z, s.glare, 0.8f);
        }
        leftHalf(m, s);
        if (s.open > 0.02f) {
            glare(m, vc, half(-1).inset(b), z, s.glare + 0.25f, 0.8f);
        }
        if (s.open < 0.995f) {
            glare(m, vc, half(-1).inset(b), -z, s.glare, 1f);
        }
    }

    private static void glare(Matrix4f m, VertexConsumer vc, Outline o, float z, float shift, float power) {
        int rows = 16, cols = 10;
        float w = o.x1() - o.x0(), h = o.y1() - o.y0();
        for (int j = 0; j < rows; j++) {
            float y0 = o.y0() + h * j / rows, y1 = o.y0() + h * (j + 1) / rows;
            float a0 = side(o, y0, true), a1 = side(o, y1, true), b0 = side(o, y0, false), b1 = side(o, y1, false);
            for (int i = 0; i < cols; i++) {
                float s = (float) i / cols, t = (float) (i + 1) / cols;
                glint(m, vc, a0 + (b0 - a0) * s, y0, z, o, w, h, shift, power);
                glint(m, vc, a1 + (b1 - a1) * s, y1, z, o, w, h, shift, power);
                glint(m, vc, a1 + (b1 - a1) * t, y1, z, o, w, h, shift, power);
                glint(m, vc, a0 + (b0 - a0) * t, y0, z, o, w, h, shift, power);
            }
        }
    }

    private static float side(Outline o, float y, boolean left) {
        float rt = left ? o.tl() : o.tr(), rb = left ? o.bl() : o.br();
        float d = 0;
        if (y < o.y0() + rt) {
            float k = o.y0() + rt - y;
            d = rt - (float) Math.sqrt(Math.max(0, rt * rt - k * k));
        } else if (y > o.y1() - rb) {
            float k = y - o.y1() + rb;
            d = rb - (float) Math.sqrt(Math.max(0, rb * rb - k * k));
        }
        return left ? o.x0() + d : o.x1() - d;
    }

    private static void glint(Matrix4f m, VertexConsumer vc, float x, float y, float z, Outline o, float w, float h, float shift, float power) {
        float d = (x - o.x0()) / w * 0.6f + (y - o.y0()) / h * 0.75f + shift;
        float band = bump((d - 0.32f) / 0.24f) * 0.075f + bump((d - 0.62f) / 0.07f) * 0.05f + bump((d - 1.25f) / 0.3f) * 0.035f + 0.008f;
        int v = Math.round(255 * band * power);
        vc.vertex(m, x, y, z).color(0xFF000000 | v << 16 | v << 8 | Math.min(255, v + 2));
    }

    private static float bump(float x) {
        float k = Math.max(0, 1 - x * x);
        return k * k;
    }

    /** Quads in the body, for tests and diagnostics. */
    @Nullable
    public static Integer quads(PhoneModel m, Finish f) {
        int n = baked(m, f, 0).quads();
        return m.folds() ? n + baked(m, f, 1).quads() + baked(m, f, 2).quads() : n;
    }
}
