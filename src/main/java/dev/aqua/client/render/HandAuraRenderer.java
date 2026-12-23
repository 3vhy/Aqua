package dev.aqua.client.render;

import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.world.FxLayers;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.texture.SpriteContents;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Hand Aura for vanilla items. Flat items (swords, tools, most items) get a glowing silhouette made
 * from the opaque pixels of their texture, as a soft light around the item that fades outwards. 3D items (blocks, shields) get a soft glow shell of their faces.
 */
public final class HandAuraRenderer {
    private static int color;
    private static final Map<Identifier, boolean[]> MASKS = new HashMap<>();

    private HandAuraRenderer() {}

    /** Item pictures may have changed (resource packs). */
    public static void forget() {
        MASKS.clear();
        HALOS.values().forEach(MinecraftClient.getInstance().getTextureManager()::destroyTexture);
        HALOS.clear();
    }

    /** Set around the first-person item render (0 = off). */
    public static void begin(int argb) {
        color = argb;
    }

    public static void end() {
        color = 0;
    }

    private static boolean[] mask(SpriteContents c) {
        return MASKS.computeIfAbsent(c.getId(), id -> {
            int w = c.getWidth(), h = c.getHeight();
            boolean[] m = new boolean[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    m[y * w + x] = !c.isPixelTransparent(0, x, y);
                }
            }
            return m;
        });
    }

    private static long drawn;

    /** Item layers drawn with an aura (used by the in-game tests). */
    public static long drawn() {
        return drawn;
    }

    public static void afterItem(OrderedRenderCommandQueue queue, MatrixStack matrices, List<BakedQuad> quads) {
        int c = color;
        if (c == 0 || quads == null || quads.isEmpty()) {
            return;
        }
        drawn++;
        BakedQuad front = null;
        for (BakedQuad q : quads) {
            if ((q.face() == Direction.SOUTH || q.face() == Direction.NORTH) && spansSquare(q)) {
                front = q;
                break;
            }
        }
        if (front != null && thin(quads)) {
            silhouette(queue, matrices, front, c);
        } else {
            shell(queue, matrices, List.copyOf(quads), c);
        }
    }

    /** Whether this is a flat item (one sixteenth thick) and not a block. */
    private static boolean thin(List<BakedQuad> quads) {
        float min = 9, max = -9;
        for (BakedQuad q : quads) {
            for (int i = 0; i < 4; i++) {
                min = Math.min(min, q.getPosition(i).z());
                max = Math.max(max, q.getPosition(i).z());
            }
        }
        return max - min < 0.2f;
    }

    private static boolean spansSquare(BakedQuad q) {
        float minX = 9, maxX = -9, minY = 9, maxY = -9;
        for (int i = 0; i < 4; i++) {
            Vector3fc p = q.getPosition(i);
            minX = Math.min(minX, p.x());
            maxX = Math.max(maxX, p.x());
            minY = Math.min(minY, p.y());
            maxY = Math.max(maxY, p.y());
        }
        return maxX - minX > 0.95f && maxY - minY > 0.95f;
    }

    /** How far the light reaches, in sixteenths of the item. */
    private static final float REACH = 3.6f;
    private static final int TEXELS = 224;
    private static final Map<Identifier, Identifier> HALOS = new HashMap<>();

    /** The light around an item's silhouette as a picture: strongest at its edge, fading smoothly outwards. */
    private static Identifier halo(SpriteContents sc) {
        return HALOS.computeIfAbsent(sc.getId(), id -> {
            boolean[] m = mask(sc);
            int w = sc.getWidth(), h = sc.getHeight();
            // Detailed resource packs: 32 steps are plenty for a soft light.
            int gw = Math.min(w, 32), gh = Math.min(h, 32);
            boolean[] g = new boolean[gw * gh];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    g[y * gh / h * gw + x * gw / w] |= m[y * w + x];
                }
            }
            float span = 16f + REACH * 2;
            NativeImage img = new NativeImage(TEXELS, TEXELS, false);
            for (int ty = 0; ty < TEXELS; ty++) {
                for (int tx = 0; tx < TEXELS; tx++) {
                    // In sixteenths of the item, measured from its corner.
                    float px = (tx + 0.5f) / TEXELS * span - REACH, py = (ty + 0.5f) / TEXELS * span - REACH;
                    float cw = 16f / gw, ch = 16f / gh, best = REACH * REACH;
                    int x0 = Math.max(0, (int) ((px - REACH) / cw)), x1 = Math.min(gw - 1, (int) ((px + REACH) / cw));
                    int y0 = Math.max(0, (int) ((py - REACH) / ch)), y1 = Math.min(gh - 1, (int) ((py + REACH) / ch));
                    for (int y = y0; y <= y1; y++) {
                        for (int x = x0; x <= x1; x++) {
                            if (g[y * gw + x]) {
                                float dx = Math.max(0, Math.max(x * cw - px, px - (x + 1) * cw));
                                float dy = Math.max(0, Math.max(y * ch - py, py - (y + 1) * ch));
                                best = Math.min(best, dx * dx + dy * dy);
                            }
                        }
                    }
                    float d = (float) Math.sqrt(best), fall = 1f - d / REACH;
                    float a = 0.62f * fall * fall * (3f - 2f * fall) + 0.38f * Math.clamp(1.2f - d * 2.2f, 0f, 1f);
                    img.setColorArgb(tx, ty, Math.round(Math.clamp(a, 0f, 1f) * 255) << 24 | 0xFFFFFF);
                }
            }
            Identifier tex = Identifier.of("aqua", "dynamic/hand_glow/" + id.getNamespace() + "/" + id.getPath());
            MinecraftClient.getInstance().getTextureManager().registerTexture(tex, new NativeImageBackedTexture(() -> "aqua hand glow", img));
            return tex;
        });
    }

    /** The light in the item's own plane, so the item always stands in front of it. */
    private static void silhouette(OrderedRenderCommandQueue queue, MatrixStack matrices, BakedQuad front, int c) {
        Identifier tex = halo(front.sprite().getContents());
        float m = REACH / 16f;
        // Colour first, so it also shows before a bright sky; then a little light on top of it.
        queue.submitCustom(matrices, FxLayers.textured(tex), (entry, vc) -> halo(entry, vc, m, Colors.fade(c, 0.9f)));
        queue.submitCustom(matrices, FxLayers.texturedGlow(tex), (entry, vc) -> halo(entry, vc, m, Colors.fade(c, 0.45f)));
    }

    private static void halo(MatrixStack.Entry entry, VertexConsumer vc, float m, int c) {
        float a = -m, b = 1f + m, z = 0.5f;
        vc.vertex(entry, a, a, z).texture(0f, 1f).color(c);
        vc.vertex(entry, b, a, z).texture(1f, 1f).color(c);
        vc.vertex(entry, b, b, z).texture(1f, 0f).color(c);
        vc.vertex(entry, a, b, z).texture(0f, 0f).color(c);
    }

    private static final int SHELLS = 7;

    /**
     * The same soft light around a 3D item: a few slightly larger copies of it, of which only the sides facing
     * away are drawn. Those lie behind the item, so its own faces stay as they are.
     */
    private static void shell(OrderedRenderCommandQueue queue, MatrixStack matrices, List<BakedQuad> quads, int c) {
        for (int i = 0; i < SHELLS; i++) {
            float far = (i + 1f) / SHELLS, size = 1f + far * 0.3f, near = 1f - i / (float) SHELLS;
            matrices.push();
            matrices.translate(0.5f, 0.5f, 0.5f);
            matrices.scale(size, size, size);
            matrices.translate(-0.5f, -0.5f, -0.5f);
            int colour = Colors.fade(c, 0.08f + 0.2f * near), light = Colors.fade(c, 0.03f + 0.09f * near);
            queue.submitCustom(matrices, FxLayers.COLOR, (entry, vc) -> away(entry, Mesh.flat(entry, vc, 1f), quads, colour));
            queue.submitCustom(matrices, FxLayers.GLOW, (entry, vc) -> away(entry, Mesh.flat(entry, vc, 1f), quads, light));
            matrices.pop();
        }
    }

    /** Draws the faces turned away from the eye, which is at the origin when hands are drawn. */
    private static void away(MatrixStack.Entry entry, Mesh mesh, List<BakedQuad> quads, int c) {
        Matrix4f m = entry.getPositionMatrix();
        Vector3f p0 = new Vector3f(), p1 = new Vector3f(), p2 = new Vector3f(), n = new Vector3f();
        for (BakedQuad q : quads) {
            Vector3fc a = q.position0(), b = q.position1(), d = q.position2(), e = q.position3();
            m.transformPosition(a, p0);
            m.transformPosition(b, p1);
            m.transformPosition(d, p2);
            p1.sub(p0);
            p2.sub(p0);
            if (p1.cross(p2, n).dot(p0) > 0) {
                mesh.quad(a.x(), a.y(), a.z(), b.x(), b.y(), b.z(), d.x(), d.y(), d.z(), e.x(), e.y(), e.z(), c, 1f);
            }
        }
    }
}
