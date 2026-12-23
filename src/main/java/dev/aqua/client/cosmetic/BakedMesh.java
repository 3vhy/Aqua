package dev.aqua.client.cosmetic;

import java.util.Arrays;
import java.util.function.Consumer;

/**
 * Geometry built once and replayed every frame. Building curved shapes costs far more than sending
 * their vertices, so every still model (blades, hats, body parts) should be baked:
 *
 * <pre>{@code
 * private static final BakedMesh CROWN = BakedMesh.of(m -> {
 *     m.mat(Material.GOLD).lathe(0, 0, profile, 24, 0xFFFFD060);
 * });
 * ...
 * CROWN.draw(mesh);
 * }</pre>
 *
 * Moving parts are baked separately and drawn through {@link Mesh#transformed} and friends.
 */
public final class BakedMesh {
    private static final int F = 6;
    private float[] data = new float[F * 512];
    private int[] colors = new int[512];
    private Material[] mats = new Material[512];
    private int count;

    private BakedMesh() {}

    /** Records everything the builder draws. */
    public static BakedMesh of(Consumer<Mesh> builder) {
        return of(1f, builder);
    }

    /** {@link #of(Consumer)} with fewer segments in the curved shapes ({@code detail} below 1). */
    public static BakedMesh of(float detail, Consumer<Mesh> builder) {
        BakedMesh b = new BakedMesh();
        builder.accept(Mesh.recorder(b::add).detail(detail));
        b.data = Arrays.copyOf(b.data, b.count * F);
        b.colors = Arrays.copyOf(b.colors, b.count);
        b.mats = Arrays.copyOf(b.mats, b.count);
        return b;
    }

    private void add(float x, float y, float z, float nx, float ny, float nz, int color, Material mat) {
        if (count == colors.length) {
            int n = count * 2;
            data = Arrays.copyOf(data, n * F);
            colors = Arrays.copyOf(colors, n);
            mats = Arrays.copyOf(mats, n);
        }
        int i = count * F;
        data[i] = x;
        data[i + 1] = y;
        data[i + 2] = z;
        data[i + 3] = nx;
        data[i + 4] = ny;
        data[i + 5] = nz;
        colors[count] = color;
        mats[count] = mat;
        count++;
    }

    /** Six floats per vertex: position and normal. */
    float[] data() {
        return data;
    }

    int[] colors() {
        return colors;
    }

    Material[] materials() {
        return mats;
    }

    public int quads() {
        return count / 4;
    }

    /** The position of every recorded vertex as {x, y, z} triples (for measuring a model). */
    public float[] points() {
        float[] p = new float[count * 3];
        for (int v = 0; v < count; v++) {
            System.arraycopy(data, v * F, p, v * 3, 3);
        }
        return p;
    }

    public void draw(Mesh m) {
        for (int v = 0, i = 0; v < count; v++, i += F) {
            m.replay(data[i], data[i + 1], data[i + 2], data[i + 3], data[i + 4], data[i + 5], colors[v], mats[v]);
        }
    }
}
