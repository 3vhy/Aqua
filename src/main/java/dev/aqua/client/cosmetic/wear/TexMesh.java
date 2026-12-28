package dev.aqua.client.cosmetic.wear;

import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.Colors;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Lit, textured geometry for the {@code WearLayers.cutout}, {@code glowMap} and {@code translucent} layers,
 * in the same model space as {@link Mesh} (pixels, y down, front = -z).
 */
public final class TexMesh {
    private final VertexConsumer vc;
    private final Matrix4f m;
    private final Matrix3f nm;
    private final int light;
    private int packed = 40, emissive, rim = 60;
    private float opacity = 1f;

    public TexMesh(MatrixStack.Entry entry, VertexConsumer vc, float light) {
        this(entry.getPositionMatrix(), vc, Math.round(light * 255f));
    }

    private TexMesh(Matrix4f m, VertexConsumer vc, int light) {
        this.m = m;
        this.nm = m.normal(new Matrix3f());
        this.vc = vc;
        this.light = light;
    }

    /** How the surface reacts to light; all 0..1. Metal is a switch, not a scale. */
    public TexMesh surface(boolean metal, float gloss, float emissive, float rim) {
        this.packed = (metal ? 128 : 0) + Math.round(Math.max(0, Math.min(1, gloss)) * 126f);
        this.emissive = Math.round(emissive * 255f);
        this.rim = Math.round(rim * 255f);
        return this;
    }

    public TexMesh opacity(float a) {
        this.opacity = a;
        return this;
    }

    public TexMesh transformed(java.util.function.Consumer<Matrix4f> change) {
        Matrix4f r = new Matrix4f(m);
        change.accept(r);
        TexMesh t = new TexMesh(r, vc, light);
        t.packed = packed;
        t.emissive = emissive;
        t.rim = rim;
        t.opacity = opacity;
        return t;
    }

    public void vertex(float x, float y, float z, float nx, float ny, float nz, float u, float v, int color) {
        float tx = nm.m00 * nx + nm.m10 * ny + nm.m20 * nz;
        float ty = nm.m01 * nx + nm.m11 * ny + nm.m21 * nz;
        float tz = nm.m02 * nx + nm.m12 * ny + nm.m22 * nz;
        float l = (float) Math.sqrt(tx * tx + ty * ty + tz * tz);
        if (l < 1e-8f) {
            ty = l = 1;
        }
        if (dev.aqua.client.render.world.ShaderPacks.active()) {
            vc.vertex(m, x, y, z).color(opacity == 1f ? color : Colors.fade(color, opacity)).texture(u, v)
                    .overlay(net.minecraft.client.render.OverlayTexture.DEFAULT_UV)
                    .light(Math.min(240, emissive), Math.min(240, light)).normal(tx / l, ty / l, tz / l);
            return;
        }
        vc.vertex(m, x, y, z).color(opacity == 1f ? color : Colors.fade(color, opacity)).texture(u, v).overlay(emissive, rim)
                .light(light, packed).normal(tx / l, ty / l, tz / l);
    }

    /** Where the vertices of a grid get their place in the texture. */
    @FunctionalInterface
    public interface Uv {
        void at(float u, float v, float[] out);
    }

    /** A curved sheet of segU x segV quads. The texture's (u0,v0)-(u1,v1) part is stretched over it. */
    public void sheet(int segU, int segV, float u0, float v0, float u1, float v1, Mesh.Paint paint, Mesh.Surface f) {
        int w = segU + 1, h = segV + 1;
        float[] p = new float[w * h * 6];
        int[] col = new int[w * h];
        Vector3f o = new Vector3f(), a = new Vector3f(), b = new Vector3f(), t = new Vector3f();
        float e = 4e-3f;
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                float u = (float) i / segU, v = (float) j / segV;
                int k = (j * w + i) * 6;
                f.at(u, v, o);
                f.at(Math.min(1, u + e), v, a);
                f.at(Math.max(0, u - e), v, t);
                a.sub(t);
                f.at(u, Math.min(1, v + e), b);
                f.at(u, Math.max(0, v - e), t);
                b.sub(t);
                a.cross(b);
                if (a.lengthSquared() > 1e-16f) {
                    a.normalize();
                }
                p[k] = o.x;
                p[k + 1] = o.y;
                p[k + 2] = o.z;
                p[k + 3] = a.x;
                p[k + 4] = a.y;
                p[k + 5] = a.z;
                col[j * w + i] = paint.at(u, v);
            }
        }
        for (int j = 0; j < segV; j++) {
            for (int i = 0; i < segU; i++) {
                grid(p, col, w, i, j, segU, segV, u0, v0, u1, v1);
                grid(p, col, w, i + 1, j, segU, segV, u0, v0, u1, v1);
                grid(p, col, w, i + 1, j + 1, segU, segV, u0, v0, u1, v1);
                grid(p, col, w, i, j + 1, segU, segV, u0, v0, u1, v1);
            }
        }
    }

    private void grid(float[] p, int[] col, int w, int i, int j, int segU, int segV, float u0, float v0, float u1, float v1) {
        int k = (j * w + i) * 6;
        float u = (float) i / segU, v = (float) j / segV;
        vertex(p[k], p[k + 1], p[k + 2], p[k + 3], p[k + 4], p[k + 5], u0 + (u1 - u0) * u, v0 + (v1 - v0) * v, col[j * w + i]);
    }
}
