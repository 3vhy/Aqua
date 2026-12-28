package dev.aqua.client.render;

import dev.aqua.client.render.world.FxLayers;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * A line of light around a body: slightly larger copies of its parts, of which only the sides facing away are drawn.
 * They lie behind the body, and the world in front hides them like anything else, so nothing shows through walls.
 */
public final class RadianceShell {
    private static final int SHELLS = 3;
    private static long drawn;

    private record Part(Matrix4f pose, float x0, float y0, float z0, float x1, float y1, float z1) {}

    private RadianceShell() {}

    /** Bodies outlined so far (for the tests). */
    public static long drawn() {
        return drawn;
    }

    /** @param width of the light in blocks */
    public static void submit(OrderedRenderCommandQueue queue, MatrixStack matrices, ModelPart root, int colour, float width) {
        List<Part> parts = new ArrayList<>();
        root.forEachCuboid(matrices, (e, path, i, c) -> {
            if (parts.size() < 96) {
                parts.add(new Part(new Matrix4f(e.getPositionMatrix()), c.minX / 16, c.minY / 16, c.minZ / 16, c.maxX / 16, c.maxY / 16, c.maxZ / 16));
            }
        });
        if (parts.isEmpty()) {
            return;
        }
        drawn++;
        queue.submitCustom(matrices, FxLayers.COLOR, (entry, vc) -> all(vc, parts, colour, width, 0.62f, 0.30f));
        queue.submitCustom(matrices, FxLayers.GLOW, (entry, vc) -> all(vc, parts, colour, width * 1.8f, 0.30f, 0.10f));
    }

    private static void all(VertexConsumer vc, List<Part> parts, int colour, float width, float inner, float outer) {
        Vector3f[] c = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            c[i] = new Vector3f();
        }
        Vector3f a = new Vector3f(), b = new Vector3f(), n = new Vector3f(), size = new Vector3f();
        for (Part p : parts) {
            p.pose.getScale(size);
            for (int s = 0; s < SHELLS; s++) {
                float g = width * (s + 1) / SHELLS, gx = g / Math.max(0.01f, size.x), gy = g / Math.max(0.01f, size.y), gz = g / Math.max(0.01f, size.z);
                int col = Colors.fade(colour, inner + (outer - inner) * s / (SHELLS - 1f));
                for (int i = 0; i < 8; i++) {
                    p.pose.transformPosition(c[i].set((i & 1) == 0 ? p.x0 - gx : p.x1 + gx, (i & 2) == 0 ? p.y0 - gy : p.y1 + gy, (i & 4) == 0 ? p.z0 - gz : p.z1 + gz));
                }
                Vector3f middle = new Vector3f(c[0]).add(c[7]).mul(0.5f);
                face(vc, c[0], c[1], c[3], c[2], middle, col, a, b, n);
                face(vc, c[4], c[5], c[7], c[6], middle, col, a, b, n);
                face(vc, c[0], c[4], c[6], c[2], middle, col, a, b, n);
                face(vc, c[1], c[5], c[7], c[3], middle, col, a, b, n);
                face(vc, c[0], c[1], c[5], c[4], middle, col, a, b, n);
                face(vc, c[2], c[3], c[7], c[6], middle, col, a, b, n);
            }
        }
    }

    private static void face(VertexConsumer vc, Vector3f p, Vector3f q, Vector3f r, Vector3f s, Vector3f middle, int colour, Vector3f a, Vector3f b, Vector3f n) {
        q.sub(p, a);
        s.sub(p, b);
        a.cross(b, n);
        p.sub(middle, a);
        if (n.dot(a) < 0) {
            n.negate();
        }
        // The eye is at the origin: keep the sides whose outside looks away from it.
        if (n.dot(p) > 0) {
            vc.vertex(p.x, p.y, p.z).color(colour);
            vc.vertex(q.x, q.y, q.z).color(colour);
            vc.vertex(r.x, r.y, r.z).color(colour);
            vc.vertex(s.x, s.y, s.z).color(colour);
        }
    }
}
