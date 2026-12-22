package dev.aqua.client.render.world;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

import java.util.Random;

/** Four ink-splat shapes (white, soft edges) painted once into a texture, and drawn flat on the ground. */
public final class Splats {
    public static final Identifier TEXTURE = Identifier.of("aqua", "dynamic/ink_splats");
    private static final int CELL = 128;
    private static boolean ready;

    private Splats() {}

    private static void ensure() {
        if (ready) {
            return;
        }
        ready = true;
        NativeImage img = new NativeImage(CELL * 2, CELL * 2, false);
        for (int v = 0; v < 4; v++) {
            Random r = new Random(9173L * (v + 1));
            // Blobs: a main splash, lobes around it and droplets flung outwards.
            int n = 1 + 9 + 14;
            float[][] blobs = new float[n][3];
            blobs[0] = new float[]{0, 0, 0.34f + r.nextFloat() * 0.06f};
            for (int i = 1; i < 10; i++) {
                double a = r.nextDouble() * Math.PI * 2;
                float d = 0.22f + r.nextFloat() * 0.16f;
                blobs[i] = new float[]{(float) Math.cos(a) * d, (float) Math.sin(a) * d, 0.08f + r.nextFloat() * 0.1f};
            }
            for (int i = 10; i < n; i++) {
                double a = r.nextDouble() * Math.PI * 2;
                float d = 0.45f + r.nextFloat() * 0.45f;
                blobs[i] = new float[]{(float) Math.cos(a) * d, (float) Math.sin(a) * d, 0.015f + r.nextFloat() * 0.04f};
            }
            int ox = (v % 2) * CELL, oy = (v / 2) * CELL;
            for (int y = 0; y < CELL; y++) {
                for (int x = 0; x < CELL; x++) {
                    float px = (x + 0.5f) / CELL * 2 - 1, py = (y + 0.5f) / CELL * 2 - 1;
                    // Metaball field: smooth union of the blobs.
                    float f = 0;
                    for (float[] b : blobs) {
                        float dx = px - b[0], dy = py - b[1];
                        f += b[2] * b[2] / (dx * dx + dy * dy + 1e-4f);
                    }
                    float a = Math.max(0f, Math.min(1f, (f - 0.85f) * 2.2f));
                    // Brighter rim, as wet ink catches the light at its edge.
                    float rim = Math.max(0f, 1f - Math.abs(f - 1.1f) * 3f) * 0.35f;
                    float alpha = Math.min(1f, a * 0.78f + rim);
                    float edge = 1f - Math.max(0f, (float) Math.sqrt(px * px + py * py) - 0.92f) * 12f;
                    alpha *= Math.max(0f, Math.min(1f, edge));
                    img.setColorArgb(ox + x, oy + y, (Math.round(alpha * 255) << 24) | 0xFFFFFF);
                }
            }
        }
        MinecraftClient.getInstance().getTextureManager().registerTexture(TEXTURE, new NativeImageBackedTexture(() -> "aqua_ink_splats", img));
    }

    /** Draws splat {@code variant} (0-3) flat at {@code y}, turned by {@code angle}, additively. */
    public static void draw(Fx fx, VertexConsumerProvider vcp, int variant, double x, double y, double z, float size, float angle, int argb) {
        ensure();
        VertexConsumer vc = vcp.getBuffer(FxLayers.texturedGlow(TEXTURE));
        Matrix4f m = fx.matrices.peek().getPositionMatrix();
        float u0 = (variant % 2) * 0.5f, v0 = ((variant / 2) % 2) * 0.5f;
        float c = (float) Math.cos(angle) * size, s = (float) Math.sin(angle) * size;
        float px = (float) (x - fx.cam.x), py = (float) (y - fx.cam.y), pz = (float) (z - fx.cam.z);
        vc.vertex(m, px - c + s, py, pz - s - c).texture(u0, v0 + 0.5f).color(argb);
        vc.vertex(m, px - c - s, py, pz - s + c).texture(u0, v0).color(argb);
        vc.vertex(m, px + c - s, py, pz + s + c).texture(u0 + 0.5f, v0).color(argb);
        vc.vertex(m, px + c + s, py, pz + s - c).texture(u0 + 0.5f, v0 + 0.5f).color(argb);
    }
}
