package dev.aqua.client.garage;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.visual.CustomSky;
import dev.aqua.client.util.Problems;
import net.minecraft.block.BlockState;
import net.minecraft.block.MapColor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Vector3f;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * What the mirrors, the paint and the map on the dash show. The blocks around the ride are copied a slice at a time
 * into a small grid of colours; a helper thread then looks through that grid and paints the pictures. Only the
 * ground, blocks and sky are in them: no players, mobs or anything hidden underground.
 */
final class WorldEye {
    private static final int N = 64, H = 28, MAP = 128;
    static final int INNER_W = 128, INNER_H = 32, SIDE_W = 64, SIDE_H = 40, ENV_W = 96, ENV_H = 48;

    private static final class Grid {
        final int[] colour = new int[N * H * N];
        int x, y, z;
    }

    private static final ExecutorService WORK = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Aqua mirrors");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    private Grid filling = new Grid();
    private volatile Grid seen;
    private int slice = -1;
    private volatile int skyTop = 0xFF78A7FF, skyLow = 0xFFC0D8FF;
    private volatile float day = 1;
    private volatile boolean busy;
    private long lastRays;

    /** One picture that a helper paints and the render thread uploads. */
    static final class Picture {
        final int w, h;
        final Identifier id;
        private volatile int[] fresh;
        private NativeImageBackedTexture texture;

        Picture(String name, int w, int h) {
            this.w = w;
            this.h = h;
            id = Identifier.of("aqua", "dynamic/garage_" + name);
        }

        boolean ready() {
            return texture != null;
        }

        void upload() {
            int[] p = fresh;
            if (texture == null) {
                texture = new NativeImageBackedTexture(() -> "aqua_garage", new NativeImage(w, h, false));
                MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
                if (p == null) {
                    p = new int[w * h];
                    Arrays.fill(p, 0xFF20242C);
                }
            }
            if (p == null) {
                return;
            }
            fresh = null;
            NativeImage img = texture.getImage();
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    img.setColorArgb(x, y, p[y * w + x]);
                }
            }
            texture.upload();
        }
    }

    final Picture[] mirrors = {new Picture("left", SIDE_W, SIDE_H), new Picture("right", SIDE_W, SIDE_H), new Picture("inner", INNER_W, INNER_H)};
    final Picture environment = new Picture("around", ENV_W, ENV_H);
    final Picture map = new Picture("map", MAP, MAP);
    private final int[] land = new int[MAP * MAP];
    private int row;
    private int mapX, mapZ;

    void forget() {
        seen = null;
        slice = -1;
        Arrays.fill(land, 0);
    }

    int mapX() {
        return mapX;
    }

    int mapZ() {
        return mapZ;
    }

    // ------------------------------------------------------------------ each tick on the game thread

    void tick(ClientWorld world, double x, double y, double z, boolean look, boolean chart) {
        sky(world);
        if (look) {
            int per = 7;
            for (int i = 0; i < per; i++) {
                slice(world, x, y, z);
            }
        }
        if (chart) {
            chart(world, (int) Math.floor(x), (int) Math.floor(z));
        }
    }

    private void slice(ClientWorld world, double x, double y, double z) {
        if (slice < 0) {
            filling.x = (int) Math.floor(x) - N / 2;
            filling.y = (int) Math.floor(y) - 9;
            filling.z = (int) Math.floor(z) - N / 2;
            slice = 0;
        }
        Grid g = filling;
        int gz = g.z + slice;
        BlockPos.Mutable at = new BlockPos.Mutable();
        WorldChunk chunk = null;
        for (int i = 0; i < N; i++) {
            int gx = g.x + i;
            if (chunk == null || (gx & 15) == 0) {
                chunk = world.getChunkManager().getWorldChunk(gx >> 4, gz >> 4);
            }
            for (int j = 0; j < H; j++) {
                int c = 0, gy = g.y + j;
                if (chunk != null && !world.isOutOfHeightLimit(gy)) {
                    ChunkSection s = chunk.getSection(world.getSectionIndex(gy));
                    if (!s.isEmpty()) {
                        c = colour(world, s.getBlockState(gx & 15, gy & 15, gz & 15), at.set(gx, gy, gz));
                    }
                }
                g.colour[(slice * H + j) * N + i] = c;
            }
        }
        if (++slice >= N) {
            slice = -1;
            Grid old = seen;
            seen = g;
            filling = old != null && !busy ? old : new Grid();
        }
    }

    private static int colour(ClientWorld world, BlockState s, BlockPos at) {
        if (s.isAir() || s.getFluidState().isEmpty() && s.getCollisionShape(world, at).isEmpty()) {
            return 0;
        }
        MapColor m = s.getMapColor(world, at);
        return m == MapColor.CLEAR ? 0 : 0xFF000000 | m.color;
    }

    private void sky(ClientWorld world) {
        double angle = (world.getTimeOfDay() % 24000L) / 24000.0;
        float d = (float) Math.max(0, Math.min(1, Math.sin((angle + 0.02) * Math.PI * 2) * 2.2 + 0.35));
        if (!world.getDimension().hasSkyLight()) {
            d = 0.35f;
        }
        day = d;
        int top = mix(0xFF0A0E22, 0xFF6C9DF2, d), low = mix(0xFF1A2040, 0xFFC4DAFA, d);
        CustomSky cs = Aqua.modules() == null ? null : Aqua.modules().get(CustomSky.class);
        if (cs != null && cs.isEnabled() && cs.showing()) {
            int f = cs.fogColor() | 0xFF000000;
            low = mix(f, 0xFFFFFFFF, 0.12f);
            top = mix(f, 0xFF0A0A18, 0.45f);
        }
        skyTop = top;
        skyLow = low;
    }

    static int mix(int a, int b, float t) {
        int r = 0;
        for (int s = 0; s < 32; s += 8) {
            int x = a >>> s & 255, y = b >>> s & 255;
            r |= Math.round(x + (y - x) * t) << s;
        }
        return r;
    }

    // ------------------------------------------------------------------ the map: the surface seen from above

    private void chart(ClientWorld world, int px, int pz) {
        boolean roof = world.getDimension().hasCeiling();
        int x0 = px - MAP / 2, z0 = pz - MAP / 2;
        BlockPos.Mutable at = new BlockPos.Mutable();
        for (int k = 0; k < 10; k++) {
            int z = z0 + (row++ & MAP - 1);
            for (int i = 0; i < MAP; i++) {
                int x = x0 + i;
                land[(z & MAP - 1) * MAP + (x & MAP - 1)] = roof ? 0xFF2A1A1C : surface(world, x, z, at);
            }
        }
        mapX = px;
        mapZ = pz;
        int[] out = new int[MAP * MAP];
        for (int j = 0; j < MAP; j++) {
            for (int i = 0; i < MAP; i++) {
                int c = land[(z0 + j & MAP - 1) * MAP + (x0 + i & MAP - 1)];
                out[j * MAP + i] = c == 0 ? 0xFF161922 : c;
            }
        }
        map.fresh = out;
    }

    private static int surface(ClientWorld world, int x, int z, BlockPos.Mutable at) {
        WorldChunk c = world.getChunkManager().getWorldChunk(x >> 4, z >> 4);
        if (c == null) {
            return 0;
        }
        int y = c.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, x & 15, z & 15);
        for (int k = 0; k < 6 && y > world.getBottomY(); k++, y--) {
            MapColor m = c.getBlockState(at.set(x, y, z)).getMapColor(world, at);
            if (m != MapColor.CLEAR) {
                int north = (z & 15) > 0 ? c.sampleHeightmap(Heightmap.Type.WORLD_SURFACE, x & 15, (z & 15) - 1) : y;
                float shade = y > north ? 1.06f : y < north ? 0.74f : 0.90f;
                return 0xFF000000 | mix(0xFF000000, m.color, Math.min(1, shade));
            }
        }
        return 0;
    }

    // ------------------------------------------------------------------ looking, on the helper thread

    /** A mirror in the world: its corners, and the direction its middle looks in. */
    record Glass(Vector3f[] corner, Vector3f behind) {}

    /** Asks for new pictures; at most one request is under way. Positions are relative to {@code (ox, oy, oz)}. */
    void look(double ox, double oy, double oz, Vector3f eye, List<Glass> glass, boolean around, Vector3f middle) {
        Grid g = seen;
        long now = System.currentTimeMillis();
        if (g == null || busy || now - lastRays < 45) {
            return;
        }
        lastRays = now;
        busy = true;
        float bx = (float) (ox - g.x), by = (float) (oy - g.y), bz = (float) (oz - g.z);
        WORK.execute(() -> {
            try {
                for (int i = 0; i < glass.size() && i < mirrors.length; i++) {
                    mirror(g, bx, by, bz, eye, glass.get(i), mirrors[glass.size() == 2 ? i : i]);
                }
                if (around) {
                    around(g, bx + middle.x, by + middle.y, bz + middle.z);
                }
            } catch (Throwable t) {
                Problems.report("Mirror picture", t);
            } finally {
                busy = false;
            }
        });
    }

    private void mirror(Grid g, float bx, float by, float bz, Vector3f eye, Glass m, Picture out) {
        Vector3f[] c = m.corner;
        Vector3f mid = new Vector3f(c[0]).add(c[2]).mul(0.5f), in = new Vector3f(mid).sub(eye).normalize();
        // The glass stands so that its middle shows what is straight behind.
        Vector3f n = new Vector3f(m.behind).sub(in).normalize(), p = new Vector3f(), q = new Vector3f(), d = new Vector3f();
        int[] px = new int[out.w * out.h];
        for (int y = 0; y < out.h; y++) {
            float v = (y + 0.5f) / out.h;
            for (int x = 0; x < out.w; x++) {
                float u = (x + 0.5f) / out.w;
                p.set(c[0]).lerp(c[1], u);
                q.set(c[3]).lerp(c[2], u);
                p.lerp(q, v);
                // Slightly rounded glass shows a little more.
                d.set(p).sub(eye).normalize();
                d.sub(new Vector3f(n).mul(2 * d.dot(n)));
                Vector3f wide = new Vector3f(p).sub(mid).mul(1.1f);
                d.add(wide).normalize();
                px[y * out.w + x] = ray(g, bx + p.x, by + p.y, bz + p.z, d.x, d.y, d.z);
            }
        }
        out.fresh = px;
    }

    private void around(Grid g, float x, float y, float z) {
        int[] px = new int[ENV_W * ENV_H];
        for (int j = 0; j < ENV_H; j++) {
            double pitch = (0.5 - (j + 0.5) / ENV_H) * Math.PI;
            for (int i = 0; i < ENV_W; i++) {
                double yaw = ((i + 0.5) / ENV_W - 0.5) * Math.PI * 2;
                px[j * ENV_W + i] = ray(g, x, y, z, (float) (Math.sin(yaw) * Math.cos(pitch)), (float) Math.sin(pitch), (float) (Math.cos(yaw) * Math.cos(pitch)));
            }
        }
        environment.fresh = px;
    }

    /** Walks through the grid until something is in the way. */
    private int ray(Grid g, float x, float y, float z, float dx, float dy, float dz) {
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
        int sx = dx > 0 ? 1 : -1, sy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1;
        float ax = Math.abs(1 / dx), ay = Math.abs(1 / dy), az = Math.abs(1 / dz);
        float tx = (dx > 0 ? ix + 1 - x : x - ix) * ax, ty = (dy > 0 ? iy + 1 - y : y - iy) * ay, tz = (dz > 0 ? iz + 1 - z : z - iz) * az;
        float t = 0, face = 1;
        int sky = mix(skyLow, skyTop, Math.max(0, Math.min(1, dy * 1.5f + 0.05f)));
        for (int step = 0; step < 110; step++) {
            if (ix < 0 || iy < 0 || iz < 0 || ix >= N || iy >= H || iz >= N) {
                // Past the grid: ground below the horizon, sky above it.
                return dy < -0.02f ? mix(shade(0xFF6E7F5E, 0.75f), skyLow, Math.min(1, 0.55f + t / 120f)) : sky;
            }
            int c = g.colour[(iz * H + iy) * N + ix];
            if (c != 0 && step > 0) {
                float fog = Math.max(0, (t - 14) / 34f);
                int lit = shade(c, face);
                // Edges between blocks, so that near ones read as blocks.
                if (t < 12) {
                    float hx = frac(x + dx * t), hy = frac(y + dy * t), hz = frac(z + dz * t);
                    float e = face == 1f ? Math.min(edge(hx), edge(hz)) : face == 0.80f ? Math.min(edge(hx), edge(hy)) : face == 0.62f ? Math.min(edge(hz), edge(hy)) : 1;
                    lit = e < 0.05f ? shade(lit, 0.88f) : lit;
                }
                return mix(lit, skyLow, Math.min(0.85f, fog * fog));
            }
            if (tx < ty && tx < tz) {
                ix += sx;
                t = tx;
                tx += ax;
                face = 0.62f;
            } else if (ty < tz) {
                iy += sy;
                t = ty;
                ty += ay;
                face = dy > 0 ? 0.5f : 1f;
            } else {
                iz += sz;
                t = tz;
                tz += az;
                face = 0.80f;
            }
        }
        return sky;
    }

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }

    private static float edge(float v) {
        return Math.min(v, 1 - v);
    }

    private int shade(int c, float k) {
        float d = k * (0.22f + 0.78f * day);
        return 0xFF000000 | Math.round((c >> 16 & 255) * d) << 16 | Math.round((c >> 8 & 255) * d) << 8 | Math.round((c & 255) * d);
    }

    void upload() {
        for (Picture p : mirrors) {
            p.upload();
        }
        environment.upload();
        map.upload();
    }
}
