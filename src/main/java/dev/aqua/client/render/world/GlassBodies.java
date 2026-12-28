package dev.aqua.client.render.world;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.aqua.client.render.AquaPipelines;
import dev.aqua.client.render.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Bodies and held things of clear glass. While the world is drawn only their shapes are noted; they are drawn
 * after it, from a copy of the picture, so that what stands behind them shows through, bent.
 */
public final class GlassBodies {
    private static final Identifier COPY = Identifier.of("aqua", "dynamic/world_copy");
    private static RenderLayer layer;

    private record Box(Matrix4f pose, float x0, float y0, float z0, float x1, float y1, float z1) {}

    private record Item(Matrix4f pose, List<BakedQuad> quads) {}

    private static final List<Box> BOXES = new ArrayList<>();
    private static final List<Item> ITEMS = new ArrayList<>();
    /** True while your own player's held things are drawn as glass. */
    public static boolean holding;

    private static final class Shown extends AbstractTexture {
        private GpuTexture tex;
        private GpuTextureView view;
        private int w, h;

        void take(Framebuffer fb) {
            var device = RenderSystem.getDevice();
            if (tex == null || w != fb.textureWidth || h != fb.textureHeight) {
                if (tex != null) {
                    view.close();
                    tex.close();
                }
                w = fb.textureWidth;
                h = fb.textureHeight;
                tex = device.createTexture(() -> "Aqua world copy", GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, TextureFormat.RGBA8, w, h, 1, 1);
                view = device.createTextureView(tex);
                glTexture = tex;
                glTextureView = view;
                sampler = RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
            }
            device.createCommandEncoder().copyTextureToTexture(fb.getColorAttachment(), tex, 0, 0, 0, 0, 0, w, h);
        }

        @Override
        public void close() {}
    }

    private static final Shown SHOWN = new Shown();

    private GlassBodies() {}

    /** A body part, in the units of {@code pose}. */
    public static void box(Matrix4f pose, float x0, float y0, float z0, float x1, float y1, float z1) {
        if (BOXES.size() < 64) {
            BOXES.add(new Box(new Matrix4f(pose), x0, y0, z0, x1, y1, z1));
        }
    }

    public static void item(Matrix4f pose, List<BakedQuad> quads) {
        if (ITEMS.size() < 16) {
            ITEMS.add(new Item(new Matrix4f(pose), List.copyOf(quads)));
        }
    }

    public static void clear() {
        BOXES.clear();
        ITEMS.clear();
    }

    /** Draws what was noted. The matrices of {@code fx} turn with the camera. */
    public static void draw(Fx fx, VertexConsumerProvider vcp, int tint, int edge, float width) {
        if (BOXES.isEmpty() && ITEMS.isEmpty()) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        SHOWN.take(mc.getFramebuffer());
        if (layer == null) {
            mc.getTextureManager().registerTexture(COPY, SHOWN);
            layer = RenderLayer.of("aqua_glass_body", RenderSetup.builder(AquaPipelines.GLASS_BODY).texture("Sampler0", COPY).translucent().expectedBufferSize(16384).build());
        }
        Matrix4f turn = fx.matrices.peek().getPositionMatrix();
        VertexConsumer vc = vcp.getBuffer(layer), glow = vcp.getBuffer(FxLayers.GLOW);
        for (Box b : BOXES) {
            Matrix4f m = new Matrix4f(turn).mul(b.pose);
            Vector3f[] c = new Vector3f[8];
            for (int i = 0; i < 8; i++) {
                c[i] = m.transformPosition(new Vector3f((i & 1) == 0 ? b.x0 : b.x1, (i & 2) == 0 ? b.y0 : b.y1, (i & 4) == 0 ? b.z0 : b.z1));
            }
            float sx = b.x1 - b.x0, sy = b.y1 - b.y0, sz = b.z1 - b.z0;
            face(vc, c[0], c[1], c[3], c[2], sx, sy, tint);
            face(vc, c[4], c[5], c[7], c[6], sx, sy, tint);
            face(vc, c[0], c[4], c[6], c[2], sz, sy, tint);
            face(vc, c[1], c[5], c[7], c[3], sz, sy, tint);
            face(vc, c[0], c[1], c[5], c[4], sx, sz, tint);
            face(vc, c[2], c[3], c[7], c[6], sx, sz, tint);
            for (int i = 0; i < 8; i++) {
                for (int k = 1; k < 8; k <<= 1) {
                    if ((i & k) == 0) {
                        line(glow, c[i], c[i | k], 0.0045f * width, Colors.withAlpha(Colors.lerp(edge, 0xFFFFFFFF, 0.3f), 0.80f));
                        line(glow, c[i], c[i | k], 0.018f * width, Colors.withAlpha(edge, 0.13f));
                    }
                }
            }
        }
        for (Item it : ITEMS) {
            Matrix4f m = new Matrix4f(turn).mul(it.pose);
            for (BakedQuad q : it.quads) {
                Vector3f[] c = new Vector3f[4];
                for (int i = 0; i < 4; i++) {
                    c[i] = m.transformPosition(new Vector3f(q.getPosition(i)));
                }
                float sx = q.getPosition(0).distance(q.getPosition(1)) * 16, sy = q.getPosition(1).distance(q.getPosition(2)) * 16;
                face(vc, c[0], c[1], c[2], c[3], sx, sy, tint);
                // The thin sides of an item are its outline: they catch the light.
                if (Math.min(sx, sy) < 1.2f) {
                    int light = Colors.withAlpha(edge, 0.42f);
                    for (Vector3f p : c) {
                        glow.vertex(p.x, p.y, p.z).color(light);
                    }
                }
            }
        }
        clear();
    }

    private static void face(VertexConsumer vc, Vector3f a, Vector3f b, Vector3f c, Vector3f d, float w, float h, int tint) {
        Vector3f n = new Vector3f(b).sub(a).cross(new Vector3f(d).sub(a));
        if (n.lengthSquared() < 1.0e-12f) {
            return;
        }
        n.normalize();
        int light = Math.round(w * 16) & 0xFFFF | (Math.round(h * 16) & 0xFFFF) << 16;
        vc.vertex(a.x, a.y, a.z).color(tint).texture(0, 0).light(light).normal(n.x, n.y, n.z);
        vc.vertex(b.x, b.y, b.z).color(tint).texture(1, 0).light(light).normal(n.x, n.y, n.z);
        vc.vertex(c.x, c.y, c.z).color(tint).texture(1, 1).light(light).normal(n.x, n.y, n.z);
        vc.vertex(d.x, d.y, d.z).color(tint).texture(0, 1).light(light).normal(n.x, n.y, n.z);
    }

    /** A line that faces the camera, which stands at the origin. */
    private static void line(VertexConsumer vc, Vector3f a, Vector3f b, float half, int c) {
        Vector3f side = new Vector3f(b).sub(a).cross(a);
        if (side.lengthSquared() < 1.0e-12f) {
            return;
        }
        side.normalize(half);
        vc.vertex(a.x - side.x, a.y - side.y, a.z - side.z).color(c);
        vc.vertex(b.x - side.x, b.y - side.y, b.z - side.z).color(c);
        vc.vertex(b.x + side.x, b.y + side.y, b.z + side.z).color(c);
        vc.vertex(a.x + side.x, a.y + side.y, a.z + side.z).color(c);
    }
}
