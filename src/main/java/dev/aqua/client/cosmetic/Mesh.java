package dev.aqua.client.cosmetic;

import dev.aqua.client.render.Colors;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Geometry for 3D cosmetics in entity model space (pixel units, y pointing down, front = -z, like
 * vanilla cuboids).
 *
 * <p>A mesh made with {@link #Mesh(MatrixStack.Entry, VertexConsumer, float)} is <b>lit</b>: it is for
 * {@code FxLayers.SOLID}, every vertex carries a normal and the current {@link Material}, and the
 * shader adds diffuse light, highlights, metal reflections and rim light. Curved primitives have
 * smooth normals. {@link #flat} makes a mesh for the unlit GLOW and COLOR layers, where faces get
 * fixed directional shading instead.
 *
 * <p>Winding does not matter (nothing is culled). Curved shapes that are drawn every frame should be
 * recorded once with {@link BakedMesh#of} and replayed.
 */
public final class Mesh {
    /** Receives finished vertices: position, normal, colour and material. */
    interface Sink {
        void vertex(float x, float y, float z, float nx, float ny, float nz, int color, Material mat);
    }

    private final VertexConsumer vc;
    private final Sink sink;
    private final Matrix4f m;
    private final Matrix3f nm;
    private final float light;
    private final boolean lit;
    private Material mat = Material.SATIN;

    public Mesh(MatrixStack.Entry entry, VertexConsumer vc, float light) {
        this(entry.getPositionMatrix(), vc, null, light, true);
    }

    private Mesh(Matrix4f m, VertexConsumer vc, Sink sink, float light, boolean lit) {
        this.vc = vc;
        this.sink = sink;
        this.m = m;
        this.nm = m.normal(new Matrix3f());
        this.light = light;
        this.lit = lit;
    }

    /** A mesh for the unlit layers (GLOW, COLOR): faces are shaded by their direction only. */
    public static Mesh flat(MatrixStack.Entry entry, VertexConsumer vc, float light) {
        return new Mesh(entry.getPositionMatrix(), vc, null, light, false);
    }

    static Mesh recorder(Sink sink) {
        return new Mesh(new Matrix4f(), null, sink, 1f, true);
    }

    private Mesh with(Matrix4f matrix) {
        Mesh c = new Mesh(matrix, vc, sink, light, lit);
        c.mat = mat;
        c.override = override;
        c.tint = tint;
        c.opacity = opacity;
        c.detail = detail;
        return c;
    }

    /** Sets the material of everything drawn from now on. */
    public Mesh mat(Material material) {
        this.mat = material;
        return this;
    }

    public Material mat() {
        return mat;
    }

    /** Whether this mesh is drawn by the lit shader. */
    public boolean lit() {
        return lit;
    }

    private int tint = 0xFFFFFFFF;
    private float opacity = 1f;
    private float detail = 1f;

    /** Scales the number of segments of the curved primitives (level of detail; 1 = as asked for). */
    public Mesh detail(float d) {
        this.detail = d;
        return this;
    }

    private int seg(int n, int min) {
        return detail >= 1f ? n : Math.max(Math.min(n, min), Math.round(n * detail));
    }

    /** Four corners with their own normals ({x, y, z, nx, ny, nz}), for hand-made smooth surfaces. */
    public void smoothQuad(float[] a, float[] b, float[] c, float[] d, int color) {
        for (float[] p : new float[][]{a, b, c, d}) {
            emit(p[0], p[1], p[2], p[3], p[4], p[5], lit ? color : shade(color, flatShade(p[3], p[4], p[5])));
        }
    }

    /** Multiplies every following colour by {@code rgb}. */
    public Mesh tint(int rgb) {
        this.tint = 0xFF000000 | rgb;
        return this;
    }

    /** Scales the alpha of every following colour (only visible on translucent layers). */
    public Mesh opacity(float a) {
        this.opacity = a;
        return this;
    }

    /** A mesh drawing into the same buffer with an extra transform (applied before this one's). */
    public Mesh transformed(java.util.function.Consumer<Matrix4f> change) {
        Matrix4f r = new Matrix4f(m);
        change.accept(r);
        return with(r);
    }

    /** Rotated by {@code degrees} around the X axis through (py, pz). */
    public Mesh rotatedX(float degrees, float py, float pz) {
        return with(new Matrix4f(m).translate(0, py, pz).rotateX((float) Math.toRadians(degrees)).translate(0, -py, -pz));
    }

    /** Rotated by {@code degrees} around the Y axis through (px, pz). */
    public Mesh rotatedY(float degrees, float px, float pz) {
        return with(new Matrix4f(m).translate(px, 0, pz).rotateY((float) Math.toRadians(degrees)).translate(-px, 0, -pz));
    }

    /** Scaled around (px, py, pz). Use a negative factor to mirror. */
    public Mesh scaled(float sx, float sy, float sz, float px, float py, float pz) {
        return with(new Matrix4f(m).translate(px, py, pz).scale(sx, sy, sz).translate(-px, -py, -pz));
    }

    /** A mesh drawing into the same buffer, rotated by {@code degrees} around the Z axis through (px, py). */
    public Mesh rotatedZ(float degrees, float px, float py) {
        Matrix4f r = new Matrix4f(m).translate(px, py, 0).rotateZ((float) Math.toRadians(degrees)).translate(-px, -py, 0);
        return with(r);
    }

    /** A mesh drawing into the same buffer, moved by (dx, dy, dz). */
    public Mesh moved(float dx, float dy, float dz) {
        return with(new Matrix4f(m).translate(dx, dy, dz));
    }

    /**
     * A flat shape (outline in the XY plane, any simple polygon, either winding) made solid between
     * z0 and z1. Faces are shaded like a box; {@code sideColor} colours the rim.
     */
    public void extrude(float[][] outline, float z0, float z1, int faceColor, int sideColor) {
        int n = outline.length;
        if (n < 3) {
            return;
        }
        for (int[] t : triangulate(outline)) {
            float[] a = outline[t[0]], b = outline[t[1]], c = outline[t[2]];
            tri(a[0], a[1], z0, b[0], b[1], z0, c[0], c[1], z0, faceColor, 0.92f);
            tri(a[0], a[1], z1, c[0], c[1], z1, b[0], b[1], z1, faceColor, 0.8f);
        }
        for (int i = 0; i < n; i++) {
            float[] a = outline[i], b = outline[(i + 1) % n];
            float dx = b[0] - a[0], dy = b[1] - a[1];
            float len = (float) Math.sqrt(dx * dx + dy * dy);
            // Faces turned towards -y (up in model space) are lit like a box top.
            float up = len < 1e-5f ? 0 : -dx / len;
            float shadeF = 0.62f + 0.33f * Math.abs(up);
            quad(a[0], a[1], z0, b[0], b[1], z0, b[0], b[1], z1, a[0], a[1], z1, sideColor, shadeF);
        }
    }

    /** Ear-clipping triangulation of a simple polygon; returns index triples. */
    public static java.util.List<int[]> triangulate(float[][] p) {
        int n = p.length;
        java.util.List<int[]> out = new java.util.ArrayList<>();
        java.util.List<Integer> idx = new java.util.ArrayList<>();
        float area = 0;
        for (int i = 0; i < n; i++) {
            float[] a = p[i], b = p[(i + 1) % n];
            area += a[0] * b[1] - b[0] * a[1];
        }
        for (int i = 0; i < n; i++) {
            idx.add(area > 0 ? i : n - 1 - i);
        }
        int guard = 0;
        while (idx.size() > 3 && guard++ < n * n) {
            boolean clipped = false;
            for (int i = 0; i < idx.size(); i++) {
                int i0 = idx.get((i + idx.size() - 1) % idx.size()), i1 = idx.get(i), i2 = idx.get((i + 1) % idx.size());
                float[] a = p[i0], b = p[i1], c = p[i2];
                float cross = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0]);
                if (cross <= 1e-7f) {
                    continue;
                }
                boolean inside = false;
                for (int j : idx) {
                    if (j == i0 || j == i1 || j == i2) {
                        continue;
                    }
                    if (inTri(p[j], a, b, c)) {
                        inside = true;
                        break;
                    }
                }
                if (inside) {
                    continue;
                }
                out.add(new int[]{i0, i1, i2});
                idx.remove(i);
                clipped = true;
                break;
            }
            if (!clipped) {
                break;
            }
        }
        if (idx.size() == 3) {
            out.add(new int[]{idx.get(0), idx.get(1), idx.get(2)});
        }
        return out;
    }

    private static boolean inTri(float[] q, float[] a, float[] b, float[] c) {
        float d1 = (q[0] - b[0]) * (a[1] - b[1]) - (a[0] - b[0]) * (q[1] - b[1]);
        float d2 = (q[0] - c[0]) * (b[1] - c[1]) - (b[0] - c[0]) * (q[1] - c[1]);
        float d3 = (q[0] - a[0]) * (c[1] - a[1]) - (c[0] - a[0]) * (q[1] - a[1]);
        boolean neg = d1 < 0 || d2 < 0 || d3 < 0;
        boolean pos = d1 > 0 || d2 > 0 || d3 > 0;
        return !(neg && pos);
    }

    /** A ring (torus) lying in the XY plane around (cx, cy, cz); R is the ring radius, r the tube radius. */
    public void torusZ(float cx, float cy, float cz, float R, float r, int segU, int segV, int c) {
        surface(segU, segV, c, (u, v, o) -> {
            double a = u * Math.PI * 2, b = v * Math.PI * 2;
            float k = R + r * (float) Math.cos(b);
            o.set(cx + k * (float) Math.cos(a), cy + k * (float) Math.sin(a), cz + r * (float) Math.sin(b));
        });
    }

    /** Cylinder along the Z axis (for pins and rivets). */
    public void cylinderZ(float cx, float cy, float z0, float z1, float r, int segments, int c) {
        for (int i = 0; i < segments; i++) {
            double a0 = Math.PI * 2 * i / segments, a1 = Math.PI * 2 * (i + 1) / segments;
            float ca = (float) Math.cos(a0), sa = (float) Math.sin(a0), cb = (float) Math.cos(a1), sb = (float) Math.sin(a1);
            float x0 = cx + ca * r, y0 = cy + sa * r, x1 = cx + cb * r, y1 = cy + sb * r;
            int s = shade(c, 0.7f);
            emit(x0, y0, z0, ca, sa, 0, s); emit(x1, y1, z0, cb, sb, 0, s); emit(x1, y1, z1, cb, sb, 0, s); emit(x0, y0, z1, ca, sa, 0, s);
            tri(cx, cy, z0, x1, y1, z0, x0, y0, z0, c, 0.95f);
            tri(cx, cy, z1, x0, y0, z1, x1, y1, z1, c, 0.85f);
        }
    }

    /** Emissive triangle (unaffected by light). */
    public void glowTri(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, int c) {
        selfLit = true;
        faceNormal(x0, y0, z0, x1, y1, z1, x2, y2, z2);
        v(x0, y0, z0, c); v(x1, y1, z1, c); v(x2, y2, z2, c); v(x2, y2, z2, c);
        selfLit = false;
    }

    private int shade(int c, float s) {
        if (lit) {
            return c; // the shader lights it
        }
        float f = s * light;
        return Colors.argb(Colors.alpha(c), Math.round(((c >> 16) & 255) * f), Math.round(((c >> 8) & 255) * f), Math.round((c & 255) * f));
    }

    private int override;

    /** Draw everything that follows in one colour (used for glow outlines around a model). */
    public Mesh overrideColor(int argb) {
        this.override = argb;
        return this;
    }

    /** Normal of the face being drawn (model space). */
    private float nx, ny = -1f, nz;
    private boolean selfLit;

    private void v(float x, float y, float z, int c) {
        emit(x, y, z, nx, ny, nz, c);
    }

    private static final Material FULL_GLOW = Material.GLOW;

    private void emit(float x, float y, float z, float ax, float ay, float az, int c) {
        Material mt = selfLit ? FULL_GLOW : mat;
        if (sink != null) {
            Vector3f p = m.transformPosition(x, y, z, new Vector3f());
            Vector3f n = nm.transform(ax, ay, az, new Vector3f());
            sink.vertex(p.x, p.y, p.z, n.x, n.y, n.z, c, mt);
            return;
        }
        int col = override != 0 ? override : tint == 0xFFFFFFFF ? c : Colors.multiply(c, tint);
        if (opacity != 1f) {
            col = Colors.fade(col, opacity);
        }
        if (!lit) {
            vc.vertex(m, x, y, z).color(col);
            return;
        }
        float tx = nm.m00 * ax + nm.m10 * ay + nm.m20 * az;
        float ty = nm.m01 * ax + nm.m11 * ay + nm.m21 * az;
        float tz = nm.m02 * ax + nm.m12 * ay + nm.m22 * az;
        float len = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
        if (len < 1e-8f) {
            tx = 0;
            ty = 1;
            tz = 0;
            len = 1;
        }
        if (dev.aqua.client.render.world.ShaderPacks.active()) {
            // The entity layer of a shader pack: a white texture, no overlay, light as the game gives it.
            vc.vertex(m, x, y, z).color(col).texture(0.5f, 0.5f).overlay(net.minecraft.client.render.OverlayTexture.DEFAULT_UV)
                    .light(Math.round(mt.emissive() * 240f), Math.round(Math.min(1f, light) * 240f)).normal(tx / len, ty / len, tz / len);
            return;
        }
        vc.vertex(m, x, y, z).color(col).texture(mt.metal(), mt.gloss())
                .overlay(Math.round(mt.emissive() * 255f), Math.round(mt.rim() * 255f))
                .light(Math.round(light * 255f), 0).normal(tx / len, ty / len, tz / len);
    }

    /** Replays a recorded vertex (see {@link BakedMesh}). */
    void replay(float x, float y, float z, float ax, float ay, float az, int c, Material mt) {
        Material keep = mat;
        mat = mt;
        if (!lit && sink == null && mt.emissive() < 1f) {
            c = shade(c, flatShade(ax, ay, az));
        }
        emit(x, y, z, ax, ay, az, c);
        mat = keep;
    }

    /** The fixed shading of a face pointing along (x, y, z), for the unlit layers. */
    private static float flatShade(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        if (l < 1e-6f) {
            return 0.85f;
        }
        return 0.78f - 0.22f * (y / l) + 0.08f * Math.abs(z / l);
    }

    private void faceNormal(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2) {
        float ux = x1 - x0, uy = y1 - y0, uz = z1 - z0, vx = x2 - x0, vy = y2 - y0, vz = z2 - z0;
        nx = uy * vz - uz * vy;
        ny = uz * vx - ux * vz;
        nz = ux * vy - uy * vx;
        float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (l > 1e-9f) {
            nx /= l;
            ny /= l;
            nz /= l;
        }
    }

    /** Axis-aligned box from (x0,y0,z0) to (x1,y1,z1). */
    public void box(float x0, float y0, float z0, float x1, float y1, float z1, int c) {
        boxShaded(x0, y0, z0, x1, y1, z1, c, false);
    }

    /** Same as {@link #box} but unaffected by lighting (glowing parts). */
    public void glow(float x0, float y0, float z0, float x1, float y1, float z1, int c) {
        boxShaded(x0, y0, z0, x1, y1, z1, c, true);
    }

    private void boxShaded(float x0, float y0, float z0, float x1, float y1, float z1, int c, boolean emissive) {
        int top = emissive ? c : shade(c, 1.0f);
        int bottom = emissive ? c : shade(c, 0.55f);
        int front = emissive ? c : shade(c, 0.86f);
        int side = emissive ? c : shade(c, 0.7f);
        selfLit = emissive;
        // top (y0)
        n(0, -1, 0);
        v(x0, y0, z0, top); v(x0, y0, z1, top); v(x1, y0, z1, top); v(x1, y0, z0, top);
        // bottom (y1)
        n(0, 1, 0);
        v(x0, y1, z0, bottom); v(x1, y1, z0, bottom); v(x1, y1, z1, bottom); v(x0, y1, z1, bottom);
        // front (z0) and back (z1)
        n(0, 0, -1);
        v(x0, y0, z0, front); v(x1, y0, z0, front); v(x1, y1, z0, front); v(x0, y1, z0, front);
        n(0, 0, 1);
        v(x0, y0, z1, front); v(x0, y1, z1, front); v(x1, y1, z1, front); v(x1, y0, z1, front);
        // sides (x0, x1)
        n(-1, 0, 0);
        v(x0, y0, z0, side); v(x0, y1, z0, side); v(x0, y1, z1, side); v(x0, y0, z1, side);
        n(1, 0, 0);
        v(x1, y0, z0, side); v(x1, y0, z1, side); v(x1, y1, z1, side); v(x1, y1, z0, side);
        selfLit = false;
    }

    private void n(float x, float y, float z) {
        nx = x;
        ny = y;
        nz = z;
    }

    /** Box given by centre and size. */
    public void cbox(float cx, float cy, float cz, float w, float h, float d, int c) {
        box(cx - w / 2f, cy - h / 2f, cz - d / 2f, cx + w / 2f, cy + h / 2f, cz + d / 2f, c);
    }

    /** Flat two-sided quad. */
    public void quad(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2,
                     float x3, float y3, float z3, int c, float shadeFactor) {
        int s = shade(c, shadeFactor);
        faceNormal(x0, y0, z0, x1, y1, z1, x2, y2, z2);
        v(x0, y0, z0, s); v(x1, y1, z1, s); v(x2, y2, z2, s); v(x3, y3, z3, s);
    }

    /** Flat triangle (degenerate quad). */
    public void tri(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2, int c, float shadeFactor) {
        quad(x0, y0, z0, x1, y1, z1, x2, y2, z2, x2, y2, z2, c, shadeFactor);
    }

    /** Vertical cylinder (y axis) approximated by n boxes-free side quads plus caps. */
    public void cylinder(float cx, float y0, float y1, float cz, float r, int segments, int c) {
        for (int i = 0; i < segments; i++) {
            double a0 = Math.PI * 2 * i / segments, a1 = Math.PI * 2 * (i + 1) / segments;
            float x0 = cx + (float) Math.cos(a0) * r, z0 = cz + (float) Math.sin(a0) * r;
            float x1 = cx + (float) Math.cos(a1) * r, z1 = cz + (float) Math.sin(a1) * r;
            int s = shade(c, 0.62f + 0.3f * (float) Math.abs(Math.sin((a0 + a1) / 2)));
            float ca = (float) Math.cos(a0), sa = (float) Math.sin(a0), cb = (float) Math.cos(a1), sb = (float) Math.sin(a1);
            emit(x0, y0, z0, ca, 0, sa, s); emit(x0, y1, z0, ca, 0, sa, s); emit(x1, y1, z1, cb, 0, sb, s); emit(x1, y0, z1, cb, 0, sb, s);
            tri(cx, y0, cz, x0, y0, z0, x1, y0, z1, c, 1f);
            tri(cx, y1, cz, x1, y1, z1, x0, y1, z0, c, 0.55f);
        }
    }

    /** Cone with its base on y0 (radius r) and tip at yTip. */
    public void cone(float cx, float y0, float yTip, float cz, float r, int segments, int c) {
        for (int i = 0; i < segments; i++) {
            double a0 = Math.PI * 2 * i / segments, a1 = Math.PI * 2 * (i + 1) / segments;
            float x0 = cx + (float) Math.cos(a0) * r, z0 = cz + (float) Math.sin(a0) * r;
            float x1 = cx + (float) Math.cos(a1) * r, z1 = cz + (float) Math.sin(a1) * r;
            float s = 0.65f + 0.3f * (float) Math.abs(Math.sin((a0 + a1) / 2));
            tri(x0, y0, z0, cx, yTip, cz, x1, y0, z1, c, s);
            tri(cx, y0, cz, x1, y0, z1, x0, y0, z0, c, 0.55f);
        }
    }

    /** Flat ring/disc in the XZ plane at height y. */
    public void ring(float cx, float y, float cz, float rIn, float rOut, int segments, int c) {
        for (int i = 0; i < segments; i++) {
            double a0 = Math.PI * 2 * i / segments, a1 = Math.PI * 2 * (i + 1) / segments;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            quad(cx + c0 * rIn, y, cz + s0 * rIn, cx + c0 * rOut, y, cz + s0 * rOut, cx + c1 * rOut, y, cz + s1 * rOut,
                    cx + c1 * rIn, y, cz + s1 * rIn, c, 1f);
        }
    }

    // ------------------------------------------------------------------ curved primitives (smooth normals)

    /** A point on a surface for u, v in 0..1. */
    @FunctionalInterface
    public interface Surface {
        void at(float u, float v, Vector3f out);
    }

    /** A colour for u, v in 0..1. */
    @FunctionalInterface
    public interface Paint {
        int at(float u, float v);
    }

    /** Any curved surface given by a formula, as segU x segV quads with smooth normals. */
    public void surface(int segU, int segV, int c, Surface f) {
        surface(segU, segV, (u, v) -> c, f);
    }

    /** {@link #surface(int, int, int, Surface)} with a colour per point (gradients, stripes, patterns). */
    public void surface(int segU, int segV, Paint paint, Surface f) {
        segU = seg(segU, 5);
        segV = seg(segV, 3);
        int w = segU + 1, h = segV + 1;
        float[] p = new float[w * h * 3], n = new float[w * h * 3];
        int[] col = new int[w * h];
        Vector3f o = new Vector3f(), du = new Vector3f(), dv = new Vector3f(), t = new Vector3f();
        float e = 1e-3f;
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                float u = (float) i / segU, v = (float) j / segV;
                int k = (j * w + i) * 3;
                f.at(u, v, o);
                p[k] = o.x;
                p[k + 1] = o.y;
                p[k + 2] = o.z;
                f.at(u + e, v, du);
                f.at(u - e, v, t);
                du.sub(t);
                f.at(u, v + e, dv);
                f.at(u, v - e, t);
                dv.sub(t);
                du.cross(dv);
                if (du.lengthSquared() < 1e-14f) {
                    // A pole: take the direction a little way in from it.
                    float uu = Math.min(0.98f, Math.max(0.02f, u)), vv = Math.min(0.98f, Math.max(0.02f, v));
                    f.at(uu + e, vv, du);
                    f.at(uu - e, vv, t);
                    du.sub(t);
                    f.at(uu, vv + e, dv);
                    f.at(uu, vv - e, t);
                    dv.sub(t);
                    du.cross(dv);
                }
                float l = du.length();
                if (l > 1e-12f) {
                    du.div(l);
                }
                n[k] = du.x;
                n[k + 1] = du.y;
                n[k + 2] = du.z;
                col[j * w + i] = paint.at(u, v);
            }
        }
        for (int j = 0; j < segV; j++) {
            for (int i = 0; i < segU; i++) {
                int a = j * w + i, b = a + 1, d = a + w, g = d + 1;
                grid(p, n, col, a);
                grid(p, n, col, b);
                grid(p, n, col, g);
                grid(p, n, col, d);
            }
        }
    }

    private void grid(float[] p, float[] n, int[] col, int i) {
        int k = i * 3;
        int c = lit ? col[i] : shade(col[i], flatShade(n[k], n[k + 1], n[k + 2]));
        emit(p[k], p[k + 1], p[k + 2], n[k], n[k + 1], n[k + 2], c);
    }

    public void sphere(float cx, float cy, float cz, float r, int seg, int c) {
        ellipsoid(cx, cy, cz, r, r, r, seg, c);
    }

    public void ellipsoid(float cx, float cy, float cz, float rx, float ry, float rz, int seg, int c) {
        ellipsoid(cx, cy, cz, rx, ry, rz, seg, (u, v) -> c);
    }

    /** v runs from the top (0, at -y) to the bottom (1); u goes around, starting at +x. */
    public void ellipsoid(float cx, float cy, float cz, float rx, float ry, float rz, int seg, Paint paint) {
        surface(Math.max(6, seg), Math.max(4, seg / 2), paint, (u, v, o) -> {
            double a = u * Math.PI * 2, b = v * Math.PI;
            float s = (float) Math.sin(b);
            o.set(cx + rx * s * (float) Math.cos(a), cy - ry * (float) Math.cos(b), cz + rz * s * (float) Math.sin(a));
        });
    }

    /**
     * A turned shape around the Y axis: {@code profile} is a list of {radius, y} points from one end
     * to the other. Consecutive equal points make a hard edge. Ends are closed with flat caps, unless the
     * profile comes back to its first point: that is a ring with a hole.
     */
    public void lathe(float cx, float cz, float[][] profile, int seg, int c) {
        lathe(cx, cz, profile, seg, i -> c);
    }

    /** {@link #lathe(float, float, float[][], int, int)} with a colour per profile point. */
    public void lathe(float cx, float cz, float[][] profile, int seg, java.util.function.IntUnaryOperator color) {
        seg = seg(seg, 6);
        int n = profile.length;
        float[] nr = new float[n], ny2 = new float[n];
        for (int i = 0; i < n; i++) {
            float[] a = profile[Math.max(0, i - 1)], b = profile[Math.min(n - 1, i + 1)], p = profile[i];
            // At a doubled point use only this side's slope, so the edge stays sharp.
            if (i > 0 && same(profile[i - 1], p)) {
                a = p;
            }
            if (i < n - 1 && same(profile[i + 1], p)) {
                b = p;
            }
            float dr = b[0] - a[0], dy = b[1] - a[1];
            float l = (float) Math.sqrt(dr * dr + dy * dy);
            nr[i] = l < 1e-6f ? 1 : dy / l;
            ny2[i] = l < 1e-6f ? 0 : -dr / l;
        }
        float dir = profile[n - 1][1] >= profile[0][1] ? 1f : -1f;
        if (n > 2 && same(profile[0], profile[n - 1])) {
            // A ring: which way is out follows from the way round the profile goes.
            float area = 0;
            for (int i = 0; i < n - 1; i++) {
                area += profile[i][0] * profile[i + 1][1] - profile[i + 1][0] * profile[i][1];
            }
            dir = area >= 0 ? 1f : -1f;
        }
        for (int s = 0; s < seg; s++) {
            double a0 = Math.PI * 2 * s / seg, a1 = Math.PI * 2 * (s + 1) / seg;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            for (int i = 0; i < n - 1; i++) {
                float[] p = profile[i], q = profile[i + 1];
                if (same(p, q)) {
                    continue;
                }
                lv(cx, cz, p, c0, s0, nr[i] * dir, ny2[i] * dir, color.applyAsInt(i));
                lv(cx, cz, p, c1, s1, nr[i] * dir, ny2[i] * dir, color.applyAsInt(i));
                lv(cx, cz, q, c1, s1, nr[i + 1] * dir, ny2[i + 1] * dir, color.applyAsInt(i + 1));
                lv(cx, cz, q, c0, s0, nr[i + 1] * dir, ny2[i + 1] * dir, color.applyAsInt(i + 1));
            }
            for (int end : same(profile[0], profile[n - 1]) ? new int[0] : new int[]{0, n - 1}) {
                float[] p = profile[end];
                if (p[0] > 1e-4f) {
                    tri(cx, p[1], cz, cx + c0 * p[0], p[1], cz + s0 * p[0], cx + c1 * p[0], p[1], cz + s1 * p[0], color.applyAsInt(end), 0.9f);
                }
            }
        }
    }

    private static boolean same(float[] a, float[] b) {
        return Math.abs(a[0] - b[0]) < 1e-5f && Math.abs(a[1] - b[1]) < 1e-5f;
    }

    private void lv(float cx, float cz, float[] p, float ca, float sa, float r, float y, int c) {
        emit(cx + ca * p[0], p[1], cz + sa * p[0], ca * r, y, sa * r, lit ? c : shade(c, flatShade(ca * r, y, sa * r)));
    }

    /**
     * A tube along a smooth curve through {@code path} (points {x, y, z, radius}), with round ends.
     * Good for horns, tails, wires, handles, bones and trails.
     */
    public void tube(float[][] path, int segAlong, int segAround, int c) {
        tube(path, segAlong, segAround, (u, v) -> c);
    }

    /** {@link #tube(float[][], int, int, int)} with a colour per point: u goes around, v runs along the path. */
    public void tube(float[][] path, int segAlong, int segAround, Paint paint) {
        segAlong = seg(segAlong, path.length - 1);
        segAround = seg(segAround, 5);
        int n = segAlong + 1;
        Vector3f[] pos = new Vector3f[n], tan = new Vector3f[n], nor = new Vector3f[n], bin = new Vector3f[n];
        float[] rad = new float[n];
        for (int i = 0; i < n; i++) {
            float t = (float) i / segAlong;
            float[] p = spline(path, t), q = spline(path, Math.min(1f, t + 0.01f)), o = spline(path, Math.max(0f, t - 0.01f));
            pos[i] = new Vector3f(p[0], p[1], p[2]);
            rad[i] = Math.max(0.0005f, p[3]);
            tan[i] = new Vector3f(q[0] - o[0], q[1] - o[1], q[2] - o[2]);
            if (tan[i].lengthSquared() < 1e-10f) {
                tan[i].set(0, 1, 0);
            }
            tan[i].normalize();
            // Carry the frame along the curve so the tube never twists.
            Vector3f ref = i == 0 ? (Math.abs(tan[0].y) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0)) : new Vector3f(nor[i - 1]);
            nor[i] = ref.sub(new Vector3f(tan[i]).mul(ref.dot(tan[i])));
            if (nor[i].lengthSquared() < 1e-10f) {
                nor[i].set(1, 0, 0);
            }
            nor[i].normalize();
            bin[i] = new Vector3f(tan[i]).cross(nor[i]).normalize();
        }
        for (int i = 0; i < segAlong; i++) {
            for (int j = 0; j < segAround; j++) {
                tv(pos, nor, bin, rad, i, j, segAround, paint, segAlong);
                tv(pos, nor, bin, rad, i, j + 1, segAround, paint, segAlong);
                tv(pos, nor, bin, rad, i + 1, j + 1, segAround, paint, segAlong);
                tv(pos, nor, bin, rad, i + 1, j, segAround, paint, segAlong);
            }
        }
        for (int end : new int[]{0, segAlong}) {
            float r = rad[end];
            if (r < 0.02f) {
                continue;
            }
            Vector3f out = new Vector3f(tan[end]).mul(end == 0 ? -1 : 1);
            int c = paint.at(0, end == 0 ? 0 : 1);
            for (int k = 0; k < 2; k++) {
                double b0 = Math.PI / 4 * k, b1 = Math.PI / 4 * (k + 1);
                for (int j = 0; j < segAround; j++) {
                    cv(pos[end], nor[end], bin[end], out, r, b0, j, segAround, c);
                    cv(pos[end], nor[end], bin[end], out, r, b0, j + 1, segAround, c);
                    cv(pos[end], nor[end], bin[end], out, r, b1, j + 1, segAround, c);
                    cv(pos[end], nor[end], bin[end], out, r, b1, j, segAround, c);
                }
            }
        }
    }

    private void cv(Vector3f p, Vector3f n, Vector3f b, Vector3f out, float r, double lat, int j, int around, int c) {
        double a = Math.PI * 2 * j / around;
        float cl = (float) Math.cos(lat), sl = (float) Math.sin(lat), ca = (float) Math.cos(a) * cl, sa = (float) Math.sin(a) * cl;
        float x = n.x * ca + b.x * sa + out.x * sl, y = n.y * ca + b.y * sa + out.y * sl, z = n.z * ca + b.z * sa + out.z * sl;
        emit(p.x + x * r, p.y + y * r, p.z + z * r, x, y, z, lit ? c : shade(c, flatShade(x, y, z)));
    }

    private void tv(Vector3f[] pos, Vector3f[] nor, Vector3f[] bin, float[] rad, int i, int j, int around, Paint paint, int along) {
        double a = Math.PI * 2 * j / around;
        float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
        float x = nor[i].x * ca + bin[i].x * sa, y = nor[i].y * ca + bin[i].y * sa, z = nor[i].z * ca + bin[i].z * sa;
        int c = paint.at((float) j / around, (float) i / along);
        emit(pos[i].x + x * rad[i], pos[i].y + y * rad[i], pos[i].z + z * rad[i], x, y, z, lit ? c : shade(c, flatShade(x, y, z)));
    }

    /** Catmull-Rom interpolation of points with any number of components, t in 0..1. */
    public static float[] spline(float[][] p, float t) {
        int n = p.length;
        float f = Math.max(0, Math.min(1, t)) * (n - 1);
        int i = Math.min(n - 2, (int) f);
        if (n == 1) {
            return p[0].clone();
        }
        float u = f - i;
        float[] a = p[Math.max(0, i - 1)], b = p[i], c = p[i + 1], d = p[Math.min(n - 1, i + 2)];
        float[] o = new float[b.length];
        for (int k = 0; k < o.length; k++) {
            o[k] = 0.5f * (2 * b[k] + (c[k] - a[k]) * u + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * u * u
                    + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * u * u * u);
        }
        return o;
    }

    /** A straight rod with round ends. */
    public void capsule(float x0, float y0, float z0, float x1, float y1, float z1, float r, int around, int c) {
        tube(new float[][]{{x0, y0, z0, r}, {x1, y1, z1, r}}, 1, around, c);
    }

    /** Box with rounded edges and corners of radius r. seg is the number of steps per corner (2-4). */
    public void roundedBox(float x0, float y0, float z0, float x1, float y1, float z1, float r, int seg, int c) {
        seg = seg(seg, 1);
        float hx = (x1 - x0) / 2, hy = (y1 - y0) / 2, hz = (z1 - z0) / 2;
        float cx = x0 + hx, cy = y0 + hy, cz = z0 + hz;
        r = Math.min(r, Math.min(hx, Math.min(hy, hz)));
        if (r <= 1e-4f) {
            box(x0, y0, z0, x1, y1, z1, c);
            return;
        }
        float[][] rows = new float[2 * (seg + 1)][];
        for (int i = 0; i <= seg; i++) {
            double a = Math.PI / 2 * i / seg;
            rows[i] = new float[]{(float) Math.sin(a), -(float) Math.cos(a), -1};
            rows[2 * seg + 1 - i] = new float[]{(float) Math.sin(a), (float) Math.cos(a), 1};
        }
        int around = 4 * (seg + 1);
        float[] ax = new float[around], az = new float[around], sx = new float[around], sz = new float[around];
        for (int q = 0; q < 4; q++) {
            for (int i = 0; i <= seg; i++) {
                double a = Math.PI / 2 * (q + (double) i / seg);
                int k = q * (seg + 1) + i;
                ax[k] = (float) Math.cos(a);
                az[k] = (float) Math.sin(a);
                sx[k] = q == 0 || q == 3 ? 1 : -1;
                sz[k] = q < 2 ? 1 : -1;
            }
        }
        for (int j = 0; j < rows.length - 1; j++) {
            for (int k = 0; k < around; k++) {
                int k2 = (k + 1) % around;
                rb(cx, cy, cz, hx, hy, hz, r, rows[j], ax[k], az[k], sx[k], sz[k], c);
                rb(cx, cy, cz, hx, hy, hz, r, rows[j], ax[k2], az[k2], sx[k2], sz[k2], c);
                rb(cx, cy, cz, hx, hy, hz, r, rows[j + 1], ax[k2], az[k2], sx[k2], sz[k2], c);
                rb(cx, cy, cz, hx, hy, hz, r, rows[j + 1], ax[k], az[k], sx[k], sz[k], c);
            }
        }
        // Flat top and bottom.
        for (int side = -1; side <= 1; side += 2) {
            n(0, side, 0);
            float y = cy + side * hy;
            int s = shade(c, side < 0 ? 1f : 0.55f);
            v(cx - hx + r, y, cz - hz + r, s); v(cx + hx - r, y, cz - hz + r, s); v(cx + hx - r, y, cz + hz - r, s); v(cx - hx + r, y, cz + hz - r, s);
        }
    }

    private void rb(float cx, float cy, float cz, float hx, float hy, float hz, float r, float[] row, float ax, float az, float sx, float sz, int c) {
        float x = ax * row[0], y = row[1], z = az * row[0];
        emit(cx + sx * (hx - r) + x * r, cy + row[2] * (hy - r) + y * r, cz + sz * (hz - r) + z * r, x, y, z,
                lit ? c : shade(c, flatShade(x, y, z)));
    }

    /**
     * A flat outline (XY plane) made solid between z0 and z1 with a sloped edge of width
     * {@code bevel} on both faces, so the rim catches the light. The outline should be simple and
     * without spikes thinner than twice the bevel.
     */
    public void extrudeBevel(float[][] outline, float z0, float z1, float bevel, int faceColor, int bevelColor, int sideColor) {
        int n = outline.length;
        float area = 0;
        for (int i = 0; i < n; i++) {
            float[] a = outline[i], b = outline[(i + 1) % n];
            area += a[0] * b[1] - b[0] * a[1];
        }
        float dir = area > 0 ? 1 : -1;
        float[][] in = new float[n][];
        for (int i = 0; i < n; i++) {
            float[] a = outline[(i + n - 1) % n], b = outline[i], c = outline[(i + 1) % n];
            float ux = b[0] - a[0], uy = b[1] - a[1], vx = c[0] - b[0], vy = c[1] - b[1];
            float ul = Math.max(1e-6f, (float) Math.sqrt(ux * ux + uy * uy)), vl = Math.max(1e-6f, (float) Math.sqrt(vx * vx + vy * vy));
            float n1x = -uy / ul * dir, n1y = ux / ul * dir, n2x = -vy / vl * dir, n2y = vx / vl * dir;
            float mx = n1x + n2x, my = n1y + n2y;
            float ml = mx * mx + my * my;
            float k = ml < 0.2f ? 1f : 2f / ml;
            in[i] = new float[]{b[0] + mx * bevel * k * 0.5f * (ml < 0.2f ? 1f : 1f), b[1] + my * bevel * k * 0.5f};
        }
        float zb = Math.min(bevel, Math.abs(z1 - z0) / 2f) * Math.signum(z1 - z0);
        for (int[] t : triangulate(in)) {
            float[] a = in[t[0]], b = in[t[1]], c = in[t[2]];
            tri(a[0], a[1], z0, b[0], b[1], z0, c[0], c[1], z0, faceColor, 0.92f);
            tri(a[0], a[1], z1, c[0], c[1], z1, b[0], b[1], z1, faceColor, 0.8f);
        }
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            float[] a = outline[i], b = outline[j], p = in[i], q = in[j];
            quad(a[0], a[1], z0 + zb, b[0], b[1], z0 + zb, q[0], q[1], z0, p[0], p[1], z0, bevelColor, 1f);
            quad(a[0], a[1], z1 - zb, b[0], b[1], z1 - zb, q[0], q[1], z1, p[0], p[1], z1, bevelColor, 0.9f);
            if (Math.abs(z1 - z0) > 2 * Math.abs(zb) + 1e-4f) {
                quad(a[0], a[1], z0 + zb, b[0], b[1], z0 + zb, b[0], b[1], z1 - zb, a[0], a[1], z1 - zb, sideColor, 0.7f);
            }
        }
    }

    /** Skin over a row of cross sections; every ring needs the same number of points. Rings are closed. */
    public void loft(float[][][] rings, int c) {
        loft(rings, (u, v) -> c);
    }

    /** {@link #loft(float[][][], int)} with a colour per point: u goes around a ring, v runs along the rings. */
    public void loft(float[][][] rings, Paint paint) {
        int rn = rings.length, pn = rings[0].length;
        float[][][] nor = new float[rn][pn][];
        Vector3f a = new Vector3f(), b = new Vector3f();
        for (int i = 0; i < rn; i++) {
            for (int j = 0; j < pn; j++) {
                float[] l = rings[i][(j + pn - 1) % pn], r = rings[i][(j + 1) % pn];
                float[] d = rings[Math.max(0, i - 1)][j], u = rings[Math.min(rn - 1, i + 1)][j];
                a.set(r[0] - l[0], r[1] - l[1], r[2] - l[2]);
                b.set(u[0] - d[0], u[1] - d[1], u[2] - d[2]);
                a.cross(b);
                float len = a.length();
                nor[i][j] = len < 1e-9f ? new float[]{0, -1, 0} : new float[]{a.x / len, a.y / len, a.z / len};
            }
        }
        for (int i = 0; i < rn - 1; i++) {
            for (int j = 0; j < pn; j++) {
                int k = (j + 1) % pn;
                lf(rings, nor, i, j, (float) j / pn, paint, rn);
                lf(rings, nor, i, k, (float) (j + 1) / pn, paint, rn);
                lf(rings, nor, i + 1, k, (float) (j + 1) / pn, paint, rn);
                lf(rings, nor, i + 1, j, (float) j / pn, paint, rn);
            }
        }
    }

    private void lf(float[][][] rings, float[][][] nor, int i, int j, float u, Paint paint, int rn) {
        float[] p = rings[i][j], q = nor[i][j];
        int c = paint.at(u, (float) i / (rn - 1));
        emit(p[0], p[1], p[2], q[0], q[1], q[2], lit ? c : shade(c, flatShade(q[0], q[1], q[2])));
    }

    /** Light factor from a packed lightmap coordinate and the world's sky darkness. */
    public static float lightFactor(int packedLight, float skyDarkness) {
        int block = (packedLight & 0xFFFF) >> 4;
        int sky = (packedLight >> 20) & 0xF;
        float skyEff = sky * (1f - skyDarkness);
        float l = Math.max(block, skyEff) / 15f;
        return 0.28f + 0.72f * l;
    }
}
