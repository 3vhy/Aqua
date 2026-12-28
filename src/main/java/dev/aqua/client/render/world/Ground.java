package dev.aqua.client.render.world;

import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import org.jetbrains.annotations.Nullable;

/**
 * The highest block of every column within 64 blocks: tells falling drops where to stop, and the
 * weather on the ground what lies under the open sky. Kept as a small picture for the shaders, whose
 * pixel (x mod 128, z mod 128) belongs to that column. Only brought up to date while something asks.
 */
public final class Ground {
    public static final int N = 128;
    private static final int[] TOP = new int[N * N];
    /** Rows read per tick; everything is new after half a second. */
    private static final int ROWS = 12;
    @Nullable private static NativeImageBackedTexture picture;
    @Nullable private static ClientWorld world;
    private static int row;
    private static long asked;

    private Ground() {}

    /** Says the map is needed; without this for a second it rests. */
    public static void need() {
        if (System.nanoTime() - asked > 1_000_000_000L) {
            world = null;
        }
        asked = System.nanoTime();
    }

    public static void tick() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.gameRenderer.getCamera() == null || System.nanoTime() - asked > 1_000_000_000L) {
            return;
        }
        Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
        boolean all = world != mc.world;
        world = mc.world;
        int x0 = (int) Math.floor(cam.x) - N / 2, z0 = (int) Math.floor(cam.z) - N / 2;
        NativeImage img = picture().getImage();
        for (int i = 0; i < (all ? N : ROWS); i++) {
            int z = z0 + (row = (row + 1) % N);
            for (int x = x0; x < x0 + N; x++) {
                int top = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z), at = (z & N - 1) * N + (x & N - 1);
                TOP[at] = top;
                if (img != null) {
                    img.setColorArgb(x & N - 1, z & N - 1, 0xFF000000 | (top & 255) << 16);
                }
            }
        }
        picture().upload();
    }

    /** Where the open sky ends over this column: the top of its highest block. */
    public static int top(double x, double z) {
        return TOP[((int) Math.floor(z) & N - 1) * N + ((int) Math.floor(x) & N - 1)];
    }

    /** Low ground near the camera, for mist to lie on. */
    public static int low() {
        int[] some = new int[256];
        for (int i = 0; i < 256; i++) {
            some[i] = TOP[(i >> 4) * 8 * N + (i & 15) * 8];
        }
        java.util.Arrays.sort(some);
        return some[48];
    }

    private static NativeImageBackedTexture picture() {
        if (picture == null) {
            picture = new NativeImageBackedTexture(() -> "aqua_ground", new NativeImage(N, N, true));
            picture.upload();
        }
        return picture;
    }

    public static GpuTextureView view() {
        return picture().getGlTextureView();
    }

    /** From 0 (night) to 1 (day). */
    public static float daylight() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null) {
            return 1f;
        }
        long time = mc.world.getTimeOfDay() % 24000L;
        return Math.max(0f, Math.min(1f, (float) (Math.cos((time - 6000) / 24000.0 * Math.PI * 2) * 1.8 + 0.45)));
    }

    /** Towards the sun, or towards the moon at night. */
    public static Vec3d sun() {
        MinecraftClient mc = MinecraftClient.getInstance();
        double a = mc.world == null ? 0 : (mc.world.getTimeOfDay() % 24000L - 6000) / 24000.0 * Math.PI * 2;
        Vec3d v = new Vec3d(-Math.sin(a), Math.cos(a), 0);
        return v.y < -0.1 ? v.multiply(-1) : v;
    }
}
