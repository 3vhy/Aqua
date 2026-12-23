package dev.aqua.client.render.world;

import dev.aqua.client.AquaClient;
import dev.aqua.client.render.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Procedurally generated full-colour sky boxes (nebula, aurora, lava cells). Each is generated once on
 * a background thread the first time it is needed and then drawn as a textured cube around the camera.
 */
public final class SkyTextures {
    public enum Kind {
        NEBULA_VIOLET, NEBULA_EMERALD, NEBULA_AZURE, NEBULA_CRIMSON, NEBULA_SILVER, AURORA, CELLS,
        // Painted skies of the Dusk update (render/world/Dusk), from ordinal 7 on.
        DUSK, SATURN, ROSE,
        // Sky styles of the Visuals update: flowing light veins (drawn tinted), a starry night, pastel
        // opal, a storm, a snowy overcast and a sky on fire.
        AETHER, NOCTURNE, OPALINE, STORM, SNOWFALL, EMBER;

        /** Painted by {@link Dusk} rather than by the shaders here. */
        boolean dusk() {
            return this == DUSK || this == SATURN || this == ROSE;
        }
    }

    /** Pixels along one side of one face of the sky box. */
    private static final int N = 1024;
    private static final float[][] C = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
    private static final float[][] S = {{0, 0, -1}, {0, 0, 1}, {1, 0, 0}, {1, 0, 0}, {1, 0, 0}, {-1, 0, 0}};
    private static final float[][] T = {{0, -1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}, {0, -1, 0}, {0, -1, 0}};
    /** A sky nobody has looked at for this long gives its memory back. */
    private static final long KEEP_NANOS = 20_000_000_000L;

    /** One sky box on the graphics card. The painted picture is copied over a face a frame and then freed. */
    private static final class Sky extends net.minecraft.client.texture.AbstractTexture {
        final Identifier id;
        @org.jetbrains.annotations.Nullable NativeImage painted;
        int faces;
        long used = System.nanoTime();

        Sky(Kind kind, NativeImage img) {
            id = Identifier.of("aqua", "dynamic/sky_" + kind.name().toLowerCase(java.util.Locale.ROOT));
            painted = img;
            var device = com.mojang.blaze3d.systems.RenderSystem.getDevice();
            glTexture = device.createTexture(() -> "aqua_sky_" + kind, com.mojang.blaze3d.textures.GpuTexture.USAGE_COPY_DST
                    | com.mojang.blaze3d.textures.GpuTexture.USAGE_TEXTURE_BINDING, com.mojang.blaze3d.textures.TextureFormat.RGBA8, N * 3, N * 2, 1, 1);
            glTextureView = device.createTextureView(glTexture);
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, this);
        }

        /** Copies one more face; true when all are there. */
        boolean upload() {
            if (painted != null) {
                int x = faces % 3 * N, y = faces / 3 * N;
                com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().writeToTexture(glTexture, painted, 0, 0, x, y, N, N, x, y);
                if (++faces == 6) {
                    painted.close();
                    painted = null;
                }
            }
            return painted == null;
        }

        @Override
        public void close() {
            if (painted != null) {
                painted.close();
                painted = null;
            }
            super.close();
        }
    }

    private static final Map<Kind, NativeImage> PENDING = new ConcurrentHashMap<>();
    private static final java.util.Set<Kind> STARTED = ConcurrentHashMap.newKeySet();
    private static final Map<Kind, Sky> READY = new java.util.EnumMap<>(Kind.class);
    private static long lastSweep;

    private SkyTextures() {}

    /** The texture for {@code kind}, or null while it is still being painted. Render thread only. */
    public static Identifier get(Kind kind) {
        Sky sky = READY.get(kind);
        if (sky == null) {
            NativeImage img = PENDING.remove(kind);
            if (img == null) {
                start(kind);
                return null;
            }
            sky = new Sky(kind, img);
            READY.put(kind, sky);
        }
        sky.used = System.nanoTime();
        return sky.upload() ? sky.id : null;
    }

    /** Frees skies that are no longer shown. */
    public static void sweep() {
        long now = System.nanoTime();
        if (now - lastSweep < 5_000_000_000L) {
            return;
        }
        lastSweep = now;
        READY.entrySet().removeIf(e -> {
            if (now - e.getValue().used < KEEP_NANOS) {
                return false;
            }
            MinecraftClient.getInstance().getTextureManager().destroyTexture(e.getValue().id);
            STARTED.remove(e.getKey());
            return true;
        });
    }

    /** Skies held in memory right now (used by the in-game tests). */
    public static int held() {
        return READY.size() + PENDING.size();
    }

    private static void start(Kind kind) {
        if (!STARTED.add(kind)) {
            return;
        }
        // Rows are shared out over a few quiet threads that end when the sky is done.
        int workers = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() - 1));
        long t0 = System.currentTimeMillis();
        NativeImage img = new NativeImage(NativeImage.Format.RGBA, N * 3, N * 2, false);
        java.util.concurrent.atomic.AtomicInteger next = new java.util.concurrent.atomic.AtomicInteger();
        java.util.concurrent.atomic.AtomicInteger left = new java.util.concurrent.atomic.AtomicInteger(workers);
        Shader sh = shader(kind);
        for (int w = 0; w < workers; w++) {
            Thread t = new Thread(() -> {
                for (int row; (row = next.getAndIncrement()) < N * 2; ) {
                    paintRow(sh, img, row);
                }
                if (left.decrementAndGet() == 0) {
                    PENDING.put(kind, img);
                    AquaClient.LOGGER.info("Aqua {} sky painted in {} ms", kind, System.currentTimeMillis() - t0);
                }
            }, "Aqua Sky Painter " + (w + 1));
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            t.start();
        }
    }

    private static void paintRow(Shader sh, NativeImage img, int row) {
        int j = row % N;
        for (int col = 0; col < N * 3; col++) {
            int f = row / N * 3 + col / N, i = col % N;
            float u = (i + 0.5f) / N * 2f - 1f, v = (j + 0.5f) / N * 2f - 1f;
            float dx = C[f][0] + u * S[f][0] + v * T[f][0], dy = C[f][1] + u * S[f][1] + v * T[f][1], dz = C[f][2] + u * S[f][2] + v * T[f][2];
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            img.setColorArgb(col, row, Deep.dither(sh.color(dx / len, dy / len, dz / len), i, j));
        }
    }

    private static final int TW = 192, TH = 112;
    private static final Map<Kind, int[]> THUMB_PENDING = new ConcurrentHashMap<>();
    private static final Map<Kind, Identifier> THUMB_READY = new ConcurrentHashMap<>();
    private static final Map<Kind, Boolean> THUMB_STARTED = new ConcurrentHashMap<>();

    /**
     * A small picture of the sky looking at the horizon, for the menu's picture grid; null while it is
     * being painted (a few milliseconds on a background thread).
     */
    public static Identifier thumbnail(Kind kind) {
        Identifier id = THUMB_READY.get(kind);
        if (id != null) {
            return id;
        }
        int[] px = THUMB_PENDING.remove(kind);
        if (px != null) {
            NativeImage img = new NativeImage(NativeImage.Format.RGBA, TW, TH, false);
            for (int y = 0; y < TH; y++) {
                for (int x = 0; x < TW; x++) {
                    img.setColorArgb(x, y, px[y * TW + x]);
                }
            }
            id = Identifier.of("aqua", "dynamic/sky_thumb_" + kind.name().toLowerCase(java.util.Locale.ROOT));
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "aqua_sky_thumb_" + kind, img));
            THUMB_READY.put(kind, id);
            return id;
        }
        if (THUMB_STARTED.putIfAbsent(kind, true) == null) {
            Thread t = new Thread(() -> THUMB_PENDING.put(kind, paintThumb(kind)), "Aqua Sky Thumbnail");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            t.start();
        }
        return null;
    }

    private static int[] paintThumb(Kind kind) {
        return paint(kind, TW, TH, 0.62f, 0.32f);
    }

    /** A view of the sky towards the horizon: {@code zoom} is half its height at distance 1, {@code up} how far it looks up. */
    static int[] paint(Kind kind, int w, int h, float zoom, float up) {
        int[] out = new int[w * h];
        Shader sh = shader(kind);
        float aspect = w / (float) h;
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                float dx = ((i + 0.5f) / w * 2f - 1f) * aspect * zoom;
                float dy = up + (1f - (j + 0.5f) / h * 2f) * zoom;
                float len = (float) Math.sqrt(dx * dx + dy * dy + 1f);
                out[j * w + i] = Deep.dither(sh.color(dx / len, dy / len, 1f / len), i, j);
            }
        }
        return out;
    }

    /** Draws a generated sky box (if ready) tinted by {@code color}; returns false while it is still generating. */
    public static boolean render(Fx fx, net.minecraft.client.render.VertexConsumerProvider vcp, Kind kind, float radius, int color) {
        Identifier id = get(kind);
        if (id == null) {
            return false;
        }
        Matrix4f m = fx.matrices.peek().getPositionMatrix();
        VertexConsumer vc = vcp.getBuffer(FxLayers.textured(id));
        for (int f = 0; f < 6; f++) {
            float tu = (f % 3) / 3f;
            float tv = (f / 3) / 2f;
            vertex(vc, m, f, -1, -1, radius, tu, tv, color);
            vertex(vc, m, f, -1, 1, radius, tu, tv, color);
            vertex(vc, m, f, 1, 1, radius, tu, tv, color);
            vertex(vc, m, f, 1, -1, radius, tu, tv, color);
        }
        return true;
    }

    /**
     * Draws a generated sky box again on top, additively and turned by the given angles: two copies of
     * the same veins drifting past each other read as light flowing through the sky.
     */
    public static void renderFlow(Fx fx, net.minecraft.client.render.VertexConsumerProvider vcp, Kind kind, float radius, int color,
                                  float yaw, float pitch) {
        Identifier id = get(kind);
        if (id == null) {
            return;
        }
        fx.matrices.push();
        fx.matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotation(yaw));
        fx.matrices.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotation(pitch));
        Matrix4f m = fx.matrices.peek().getPositionMatrix();
        VertexConsumer vc = vcp.getBuffer(FxLayers.texturedGlow(id));
        for (int f = 0; f < 6; f++) {
            float tu = (f % 3) / 3f;
            float tv = (f / 3) / 2f;
            vertex(vc, m, f, -1, -1, radius * 0.98f, tu, tv, color);
            vertex(vc, m, f, -1, 1, radius * 0.98f, tu, tv, color);
            vertex(vc, m, f, 1, 1, radius * 0.98f, tu, tv, color);
            vertex(vc, m, f, 1, -1, radius * 0.98f, tu, tv, color);
        }
        fx.matrices.pop();
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, int f, float u, float v, float r, float tu, float tv, int color) {
        float x = C[f][0] + u * S[f][0] + v * T[f][0];
        float y = C[f][1] + u * S[f][1] + v * T[f][1];
        float z = C[f][2] + u * S[f][2] + v * T[f][2];
        // Half a texel inset so neighbouring faces do not bleed into each other.
        float inset = 0.5f / N;
        float uu = tu + (Math.max(inset, Math.min(1 - inset, u * 0.5f + 0.5f))) / 3f;
        float vv = tv + (Math.max(inset, Math.min(1 - inset, v * 0.5f + 0.5f))) / 2f;
        vc.vertex(m, x * r, y * r, z * r).texture(uu, vv).color(color);
    }

    // ------------------------------------------------------------------ generation

    private interface Shader {
        /** A {@link Deep} colour. */
        long color(float x, float y, float z);
    }

    private static Shader shader(Kind kind) {
        if (kind.dusk()) {
            int index = kind.ordinal() - Kind.DUSK.ordinal();
            return (x, y, z) -> Dusk.sample(index, x, y, z);
        }
        SkyDome.Noise noise = new SkyDome.Noise(kind.ordinal() * 7919 + 17);
        SkyDome.Noise noise2 = new SkyDome.Noise(kind.ordinal() * 104729 + 3);
        return switch (kind) {
            case NEBULA_VIOLET -> nebula(noise, noise2, 0xFF07031A, 0xFF4B1A86, 0xFFFF6FD8, 0xFF8FD8FF);
            case NEBULA_EMERALD -> nebula(noise, noise2, 0xFF02120D, 0xFF0E6447, 0xFFD6F27A, 0xFF5FE0C0);
            case NEBULA_AZURE -> nebula(noise, noise2, 0xFF020716, 0xFF113A7C, 0xFF8BE8FF, 0xFFE6F6FF);
            case NEBULA_CRIMSON -> nebula(noise, noise2, 0xFF120205, 0xFF731022, 0xFFFFA05C, 0xFFFFD9A0);
            case NEBULA_SILVER -> nebula(noise, noise2, 0xFF0A0C10, 0xFF55606C, 0xFFF4F7FA, 0xFF9FC8E8);
            case AURORA -> aurora(noise, noise2);
            case CELLS -> cells();
            case AETHER -> aether(noise, noise2);
            case NOCTURNE -> nocturne(noise, noise2);
            case OPALINE -> opaline(noise, noise2);
            case STORM -> storm(noise, noise2);
            case SNOWFALL -> snowfall(noise, noise2);
            case EMBER -> ember(noise, noise2);
            default -> throw new IllegalStateException("painted sky " + kind);
        };
    }

    private static float fbm(SkyDome.Noise n, float x, float y, float z, int octaves) {
        float sum = 0, amp = 0.55f, f = 1f, norm = 0;
        for (int i = 0; i < octaves; i++) {
            sum += n.noise(x * f, y * f, z * f) * amp;
            norm += amp;
            amp *= 0.5f;
            f *= 2.03f;
        }
        return sum / norm;
    }

    private static float smooth(float e0, float e1, float x) {
        float t = Math.max(0f, Math.min(1f, (x - e0) / (e1 - e0)));
        return t * t * (3 - 2 * t);
    }

    /** Deterministic hash in [0, 1). */
    private static float hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 2147483647;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFFFF) / (float) 0x1000000;
    }

    /** Small points of light on a 3D grid. */
    private static float stars(float x, float y, float z, float scale, float density) {
        float sx = x * scale, sy = y * scale, sz = z * scale;
        int ix = (int) Math.floor(sx), iy = (int) Math.floor(sy), iz = (int) Math.floor(sz);
        float h = hash(ix, iy, iz);
        if (h > density) {
            return 0f;
        }
        float cx = ix + 0.25f + 0.5f * hash(iy, iz, ix), cy = iy + 0.25f + 0.5f * hash(iz, ix, iy), cz = iz + 0.25f + 0.5f * hash(ix + 7, iy, iz);
        float d = (float) Math.sqrt((sx - cx) * (sx - cx) + (sy - cy) * (sy - cy) + (sz - cz) * (sz - cz));
        return Math.max(0f, 1f - d * 9f) * (0.4f + 0.6f * hash(ix, iz, iy));
    }

    private static Shader nebula(SkyDome.Noise n, SkyDome.Noise n2, int deep, int mid, int bright, int cool) {
        return (x, y, z) -> {
            float a = fbm(n, x * 1.6f, y * 1.6f, z * 1.6f, 5) * 0.5f + 0.5f;
            float b = fbm(n2, x * 3.2f + 5f, y * 3.2f, z * 3.2f, 4) * 0.5f + 0.5f;
            // Wispy ridges: bright filaments where the noise crosses its middle.
            float ridge = 1f - Math.abs(fbm(n2, x * 2.4f, y * 2.4f + 3f, z * 2.4f, 5)) * 2.2f;
            ridge = Math.max(0f, ridge);
            ridge = ridge * ridge * ridge;
            float cloud = smooth(0.42f, 0.8f, a);
            long c = Deep.mix(deep, mid, cloud);
            c = Deep.mix(c, bright, Math.min(1f, ridge * 0.85f * cloud + smooth(0.72f, 0.95f, b) * 0.35f));
            c = Deep.mix(c, cool, smooth(0.6f, 0.95f, b) * (1f - cloud) * 0.45f);
            float s = stars(x, y, z, 220f, 0.03f) + stars(x, y, z, 90f, 0.012f) * 1.3f;
            c = Deep.mix(c, 0xFFFFFFFF, Math.min(1f, s * (1f - cloud * 0.6f)));
            return c;
        };
    }

    private static Shader aurora(SkyDome.Noise n, SkyDome.Noise n2) {
        return (x, y, z) -> {
            long night = Deep.mix(0xFF02060C, 0xFF061A22, Math.max(0f, 1f - Math.abs(y) * 2.2f));
            if (y < -0.05f) {
                return Deep.mix(night, 0xFF010306, Math.min(1f, -y * 3f));
            }
            double az = Math.atan2(z, x);
            float az1 = (float) Math.cos(az), az2 = (float) Math.sin(az);
            // Curtains: bands that wave along the horizon, rising into soft rays.
            float band = fbm(n, az1 * 1.3f, az2 * 1.3f, y * 0.4f, 4);
            float wave = (float) Math.sin(az * 3.0 + band * 6.0);
            float curtain = smooth(0.15f, 0.9f, wave * 0.5f + 0.5f);
            float rays = 0.55f + 0.45f * (fbm(n2, az1 * 14f, az2 * 14f, 0.5f, 3) * 0.5f + 0.5f);
            float height = smooth(0.0f, 0.12f, y) * (1f - smooth(0.28f, 0.75f, y + band * 0.18f));
            float k = curtain * rays * height;
            int green = 0xFF3CFFA2, teal = 0xFF22D3C5, violet = 0xFF9B5CFF;
            long col = Deep.mix(green, teal, smooth(0.25f, 0.55f, y));
            col = Deep.mix(col, violet, smooth(0.45f, 0.8f, y + band * 0.2f));
            long c = Deep.mix(night, col, Math.min(1f, k * 1.25f));
            float s = stars(x, y, z, 200f, 0.035f);
            c = Deep.mix(c, 0xFFFFFFFF, Math.min(1f, s * (1f - k)));
            return c;
        };
    }

    private static Shader cells() {
        // Glowing cell edges (Voronoi on the sphere) on black: white mask, tinted when drawn.
        java.util.Random r = new java.util.Random(4242);
        int count = 420;
        float[][] pts = new float[count][];
        for (int i = 0; i < count; i++) {
            float zz = r.nextFloat() * 2 - 1, a = (float) (r.nextFloat() * Math.PI * 2);
            float rr = (float) Math.sqrt(1 - zz * zz);
            pts[i] = new float[]{rr * (float) Math.cos(a), zz, rr * (float) Math.sin(a)};
        }
        return (x, y, z) -> {
            float d1 = 9, d2 = 9;
            for (float[] p : pts) {
                float d = (x - p[0]) * (x - p[0]) + (y - p[1]) * (y - p[1]) + (z - p[2]) * (z - p[2]);
                if (d < d1) {
                    d2 = d1;
                    d1 = d;
                } else if (d < d2) {
                    d2 = d;
                }
            }
            float edge = (float) (Math.sqrt(d2) - Math.sqrt(d1));
            float core = 1f - smooth(0.0f, 0.012f, edge);
            float halo = (1f - smooth(0.0f, 0.075f, edge)) * 0.55f;
            float v = Math.min(1f, core + halo * halo);
            return grey(v);
        };
    }

    // ------------------------------------------------------------------ Visuals update skies

    private static long grey(float v) {
        return Deep.rgb(v, v, v);
    }

    /**
     * Aether: thin, bright veins of light that wind across the whole sky, with a soft glow around
     * them, on a near-black ground. Painted in grey so it can be tinted any colour (gold by default).
     */
    private static Shader aether(SkyDome.Noise n, SkyDome.Noise n2) {
        return (x, y, z) -> {
            float wx = fbm(n2, x * 1.1f, y * 1.1f, z * 1.1f, 3);
            float wy = fbm(n2, x * 1.1f + 5.2f, y * 1.1f + 1.3f, z * 1.1f + 2.1f, 3);
            float wz = fbm(n2, x * 1.1f + 1.7f, y * 1.1f + 9.2f, z * 1.1f + 3.3f, 3);
            float qx = x * 1.9f + wx * 1.5f, qy = y * 1.9f + wy * 1.5f, qz = z * 1.9f + wz * 1.5f;
            float v = fbm(n, qx, qy, qz, 4);
            float line = Math.max(0f, 1f - Math.abs(v) * 11f);
            line = line * line * line;
            float halo = Math.max(0f, 1f - Math.abs(v) * 3.4f);
            halo = halo * halo * 0.30f;
            float v2 = fbm(n, qx * 2.3f + 3f, qy * 2.3f, qz * 2.3f, 3);
            float fine = Math.max(0f, 1f - Math.abs(v2) * 14f);
            float mask = smooth(-0.1f, 0.45f, fbm(n2, x * 0.8f + 11f, y * 0.8f, z * 0.8f, 2));
            fine = fine * fine * 0.55f * mask;
            float cloud = fbm(n2, x * 2.6f, y * 2.6f + 4f, z * 2.6f, 3) * 0.5f + 0.5f;
            float lum = 0.025f + 0.045f * cloud + halo + line + fine;
            if (y < 0f) {
                lum *= 1f - Math.min(0.5f, -y * 0.9f);
            }
            return grey(lum);
        };
    }

    /** Nocturne: a deep blue night, a faint milky band across it and many stars. */
    private static Shader nocturne(SkyDome.Noise n, SkyDome.Noise n2) {
        float bx = 0.32f, by = 0.55f, bz = 0.77f;
        float bl = (float) Math.sqrt(bx * bx + by * by + bz * bz);
        float nx = bx / bl, ny = by / bl, nz = bz / bl;
        return (x, y, z) -> {
            float up = Math.max(0f, y);
            long c = Deep.mix(0xFF101C40, 0xFF040818, smooth(0f, 0.8f, up));
            c = Deep.mix(c, 0xFF1F2C5C, Math.max(0f, 1f - Math.abs(y) * 5f) * 0.6f);
            if (y < 0f) {
                c = Deep.mix(c, 0xFF02030A, Math.min(1f, -y * 2.5f));
            }
            float d = x * nx + y * ny + z * nz;
            float band = (float) Math.exp(-d * d * 26f);
            float dust = fbm(n, x * 3f, y * 3f, z * 3f, 5) * 0.5f + 0.5f;
            float lanes = fbm(n2, x * 6f, y * 6f, z * 6f, 4);
            float milk = band * smooth(0.35f, 0.85f, dust) * (0.75f - 0.5f * Math.max(0f, lanes));
            c = Deep.mix(c, 0xFF8A9AD8, Math.min(1f, milk * 0.85f));
            float s = stars(x, y, z, 200f, 0.07f) * 1.3f + stars(x, y, z, 90f, 0.03f) * 1.6f + stars(x, y, z, 40f, 0.01f) * 2.0f;
            s *= 0.6f + 0.8f * band;
            c = Deep.mix(c, 0xFFF2F5FF, Math.min(1f, s));
            return c;
        };
    }

    /** Opaline: pastel opal light, pink, mint and lavender drifting into each other. */
    private static Shader opaline(SkyDome.Noise n, SkyDome.Noise n2) {
        return (x, y, z) -> {
            float t = fbm(n, x * 1.15f, y * 1.15f, z * 1.15f, 4) * 0.5f + 0.5f;
            float t2 = fbm(n2, x * 2.4f + 2f, y * 2.4f, z * 2.4f, 3) * 0.5f + 0.5f;
            float hue = 0.52f + t * 0.46f + y * 0.08f;
            hue -= (float) Math.floor(hue);
            long c = Deep.hsv(hue, 0.34f, 0.97f);
            c = Deep.mix(c, 0xFFFFFFFF, smooth(0.55f, 0.95f, t2) * 0.55f);
            c = Deep.mix(c, 0xFFFFF4FA, Math.max(0f, 1f - Math.abs(y) * 3.2f) * 0.55f);
            if (y < 0f) {
                c = Deep.mix(c, 0xFFCDBFD9, Math.min(1f, -y * 2f));
            }
            return c;
        };
    }

    /** Storm: low, heavy grey-blue clouds with lighter tears in them. */
    private static Shader storm(SkyDome.Noise n, SkyDome.Noise n2) {
        return (x, y, z) -> {
            float k = 1.5f / (0.25f + Math.abs(y));
            float c1 = fbm(n, x * k, y * 1.6f, z * k, 5) * 0.5f + 0.5f;
            float ridge = 1f - Math.abs(fbm(n2, x * k * 1.7f, y * 2f, z * k * 1.7f, 4)) * 2f;
            ridge = Math.max(0f, ridge);
            long c = Deep.mix(0xFF121722, 0xFF2D3546, smooth(0.3f, 0.8f, c1));
            c = Deep.mix(c, 0xFF56607A, ridge * ridge * ridge * 0.55f);
            c = Deep.mix(c, 0xFF3C4558, Math.max(0f, 1f - Math.abs(y) * 4f) * 0.5f);
            if (y < 0f) {
                c = Deep.mix(c, 0xFF0B0E15, Math.min(1f, -y * 2.5f));
            }
            return c;
        };
    }

    /** Snowfall: a bright, soft white overcast. */
    private static Shader snowfall(SkyDome.Noise n, SkyDome.Noise n2) {
        return (x, y, z) -> {
            float k = 1.2f / (0.3f + Math.abs(y));
            float cl = fbm(n, x * k, y * 1.4f, z * k, 5) * 0.5f + 0.5f;
            long c = Deep.mix(0xFFC9D1DB, 0xFFEFF2F6, smooth(0.25f, 0.8f, cl));
            c = Deep.mix(c, 0xFFFFFFFF, Math.max(0f, 1f - Math.abs(y) * 2.5f) * 0.7f);
            if (y < 0f) {
                c = Deep.mix(c, 0xFFE4E8EE, Math.min(1f, -y * 2f));
            }
            return c;
        };
    }

    /** Ember: a sky on fire, flames climbing from the horizon into smoky red. */
    private static Shader ember(SkyDome.Noise n, SkyDome.Noise n2) {
        return (x, y, z) -> {
            double az = Math.atan2(z, x);
            float ax = (float) Math.cos(az), azz = (float) Math.sin(az);
            float wx = fbm(n2, ax * 2f, y * 2f, azz * 2f, 3);
            float tongues = fbm(n, ax * 3.2f + wx, y * 1.4f - wx * 0.6f, azz * 3.2f, 5);
            float flame = Math.max(0f, 1f - Math.abs(tongues) * 2.6f);
            float height = 1.05f - Math.max(0f, y) * 0.85f;
            float heat = Math.min(1f, flame * flame * height * 1.35f + Math.max(0f, 0.35f - Math.abs(y)) * 0.8f);
            float smoke = fbm(n2, x * 3f, y * 3f, z * 3f, 4) * 0.5f + 0.5f;
            long c = Deep.mix(0xFF120302, 0xFF4A0B05, smooth(0.2f, 0.9f, smoke));
            c = Deep.mix(c, 0xFFB8260A, smooth(0.15f, 0.5f, heat));
            c = Deep.mix(c, 0xFFFF7A1A, smooth(0.45f, 0.8f, heat));
            c = Deep.mix(c, 0xFFFFD98A, smooth(0.78f, 1f, heat));
            if (y < 0f) {
                c = Deep.mix(c, 0xFF2A0603, Math.min(1f, -y * 1.6f));
            }
            return c;
        };
    }
}
