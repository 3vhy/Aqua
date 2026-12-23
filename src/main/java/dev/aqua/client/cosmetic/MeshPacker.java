package dev.aqua.client.cosmetic;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Turns recorded geometry into the vertex data of the model shader ({@code core/model}): solid quads
 * first, then clear ones (colour alpha below 255), then glow shells ({@link Grain#HALO}).
 */
public final class MeshPacker {
    /** Bytes per vertex: position, colour, normal, rim + occlusion, pattern, metal + gloss + glow. */
    public static final int STRIDE = 36;

    private MeshPacker() {}

    /** Ready vertex data; the counts are in quads. */
    public record Packed(ByteBuffer data, int solid, int clear, int glow) {
        public int quads() {
            return solid + clear + glow;
        }
    }

    private static int kind(BakedMesh b, int quad) {
        int v = quad * 4;
        if (b.materials()[v].pattern() == Grain.HALO) {
            return 2;
        }
        return (b.colors()[v] >>> 24) < 255 ? 1 : 0;
    }

    /** @param ao light reaching each vertex, 0..1 (see {@link Occlusion}), or null for none */
    public static Packed pack(BakedMesh b, float[] ao) {
        int quads = b.quads();
        int[] n = new int[3];
        ByteBuffer out = ByteBuffer.allocateDirect(Math.max(1, quads) * 4 * STRIDE).order(ByteOrder.nativeOrder());
        for (int pass = 0; pass < 3; pass++) {
            for (int q = 0; q < quads; q++) {
                if (kind(b, q) == pass) {
                    n[pass]++;
                    for (int v = q * 4; v < q * 4 + 4; v++) {
                        vertex(out, b, v, ao == null ? 1f : ao[v]);
                    }
                }
            }
        }
        out.flip();
        return new Packed(out, n[0], n[1], n[2]);
    }

    private static void vertex(ByteBuffer out, BakedMesh b, int v, float ao) {
        float[] d = b.data();
        int i = v * 6;
        out.putFloat(d[i]).putFloat(d[i + 1]).putFloat(d[i + 2]);
        int c = b.colors()[v];
        out.put((byte) (c >> 16)).put((byte) (c >> 8)).put((byte) c).put((byte) (c >>> 24));
        float x = d[i + 3], y = d[i + 4], z = d[i + 5];
        float l = Math.abs(x) + Math.abs(y) + Math.abs(z);
        if (l < 1e-9f) {
            y = l = 1;
        }
        x /= l;
        y /= l;
        z /= l;
        if (z < 0) {
            float ox = (1 - Math.abs(y)) * (x >= 0 ? 1 : -1), oy = (1 - Math.abs(x)) * (y >= 0 ? 1 : -1);
            x = ox;
            y = oy;
        }
        out.putFloat(x).putFloat(y);
        Material m = b.materials()[v];
        out.putShort((short) Math.round(m.rim() * 255f)).putShort((short) Math.round(ao * 255f));
        out.putShort((short) Math.round(Math.min(300f, m.scale()) * 100f)).putShort((short) m.pattern());
        out.put(unit(m.metal())).put(unit(m.gloss())).put(unit(m.emissive())).put((byte) 0);
    }

    private static byte unit(float f) {
        return (byte) Math.round(Math.max(0f, Math.min(1f, f)) * 127f);
    }
}
