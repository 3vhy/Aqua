package dev.aqua.client.cosmetic;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.aqua.client.util.Problems;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * A still model that lives on the graphics card: built once on a background thread, uploaded, and from
 * then on drawn with a single call whatever its number of faces. The geometry comes from the same
 * {@link Mesh} calls as everything else; on top of the plain lit layer it gets per-pixel surface patterns
 * ({@link Grain}), baked {@link Occlusion}, clear parts (colours with alpha) and soft glow shells.
 *
 * <p>Draw with {@link ModelBatch}. The builder runs off the render thread, so it must not touch the
 * game: pass in the colours it needs.
 */
public final class GpuMesh implements AutoCloseable {
    private static final AtomicInteger THREADS = new AtomicInteger();
    private static final ExecutorService WORK = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "Aqua models " + THREADS.incrementAndGet());
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private static final AtomicInteger PENDING = new AtomicInteger();

    private final Consumer<Mesh> builder;
    private final float detail;
    private boolean started;
    private volatile BakedMesh baked;
    private volatile MeshPacker.Packed fresh;
    private volatile boolean failed;
    private volatile boolean closed;
    private GpuBuffer buffer;
    int solid;
    int clear;
    int glow;

    private GpuMesh(float detail, Consumer<Mesh> builder) {
        this.builder = builder;
        this.detail = detail;
    }

    public static GpuMesh of(Consumer<Mesh> builder) {
        return new GpuMesh(1f, builder);
    }

    /** With fewer segments in curved shapes ({@code detail} below 1), for models seen from afar. */
    public static GpuMesh of(float detail, Consumer<Mesh> builder) {
        return new GpuMesh(detail, builder);
    }

    /** Models being built right now (tests wait for zero). */
    public static int pending() {
        return PENDING.get();
    }

    /** Starts building in the background if that has not happened yet. */
    public GpuMesh prepare() {
        if (!started) {
            started = true;
            PENDING.incrementAndGet();
            WORK.execute(() -> {
                try {
                    BakedMesh b = BakedMesh.of(detail, builder);
                    fresh = MeshPacker.pack(b, null);
                    baked = b;
                    if (!closed) {
                        fresh = MeshPacker.pack(b, Occlusion.bake(b));
                    }
                } catch (Throwable t) {
                    failed = true;
                    Problems.report("Building a 3D model", t);
                } finally {
                    PENDING.decrementAndGet();
                }
            });
        }
        return this;
    }

    /** Whether it can be drawn; starts the building if needed. */
    public boolean ready() {
        prepare();
        return baked != null && !failed;
    }

    public int quads() {
        BakedMesh b = baked;
        return b == null ? 0 : b.quads();
    }

    BakedMesh plain() {
        return baked;
    }

    /** The vertex buffer, uploading new data first (render thread, outside a render pass). */
    GpuBuffer buffer() {
        MeshPacker.Packed p = fresh;
        if (p != null && !closed) {
            fresh = null;
            if (buffer != null) {
                buffer.close();
                buffer = null;
            }
            solid = p.solid();
            clear = p.clear();
            glow = p.glow();
            if (p.quads() > 0) {
                buffer = RenderSystem.getDevice().createBuffer(() -> "Aqua model", GpuBuffer.USAGE_VERTEX, p.data());
            }
        }
        return buffer;
    }

    /** Frees the memory on the graphics card (render thread). */
    @Override
    public void close() {
        closed = true;
        if (buffer != null) {
            buffer.close();
            buffer = null;
        }
        solid = clear = glow = 0;
    }
}
