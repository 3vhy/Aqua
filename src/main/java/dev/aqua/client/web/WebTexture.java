package dev.aqua.client.web;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.stb.STBImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * A texture fed with JPEG pictures (web pages, camera pictures of a call). Pictures are decoded on
 * their own threads into native memory and uploaded once per game frame at most; when they arrive
 * faster than they can be decoded, the older ones are dropped.
 */
public final class WebTexture implements AutoCloseable {
    private static final AtomicInteger IDS = new AtomicInteger();
    static final java.util.concurrent.atomic.AtomicLong DECODED = new java.util.concurrent.atomic.AtomicLong();
    private static final int MAX_SIDE = 8192;
    private static final ExecutorService DECODERS = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "Aqua web decode");
        t.setDaemon(true);
        t.setPriority(Thread.NORM_PRIORITY - 1);
        return t;
    });

    /** Writes a JPEG into a buffer the texture owns. */
    interface Source {
        /** @return the buffer, at least {@code size} bytes, filled and flipped */
        void fill(ByteBuffer into);
    }

    private static final class Texture extends AbstractTexture {
        void create(int w, int h, String name) {
            close();
            glTexture = RenderSystem.getDevice().createTexture(() -> "Aqua web " + name, 5, TextureFormat.RGBA8, w, h, 1, 1);
            glTextureView = RenderSystem.getDevice().createTextureView(glTexture);
            sampler = RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
        }
    }

    private final Identifier id = Identifier.of("aqua", "web/" + IDS.incrementAndGet());
    private final Texture texture = new Texture();
    private final Object lock = new Object();
    // Guarded by lock.
    @Nullable private ByteBuffer incoming;
    private boolean fresh;
    private boolean decoding;
    @Nullable private ByteBuffer pixels;
    private int pixelW;
    private int pixelH;
    private boolean closed;
    // Render thread, read anywhere.
    private volatile int width;
    private volatile int height;
    private volatile long frame;
    private volatile long decodeNanos;

    /** Shows a JPEG picture soon. Any thread; the array is copied. */
    public void offer(byte[] jpeg) {
        offer(jpeg.length, b -> {
            b.clear();
            b.put(jpeg).flip();
        }, null);
    }

    /** @param then runs when this picture has been decoded or dropped */
    void offer(int size, Source source, @Nullable Runnable then) {
        synchronized (lock) {
            if (closed) {
                return;
            }
            if (incoming == null || incoming.capacity() < size) {
                MemoryUtil.memFree(incoming);
                incoming = MemoryUtil.memAlloc(Math.max(size + size / 4, 64 << 10));
            }
            source.fill(incoming);
            fresh = true;
            if (decoding) {
                if (then != null) {
                    DECODERS.execute(then);
                }
                return;
            }
            decoding = true;
        }
        DECODERS.execute(() -> {
            try {
                decode();
            } finally {
                if (then != null) {
                    then.run();
                }
            }
        });
    }

    private void decode() {
        ByteBuffer work = null;
        while (true) {
            synchronized (lock) {
                if (!fresh || closed) {
                    decoding = false;
                    if (closed || incoming != null) {
                        MemoryUtil.memFree(work);
                    } else {
                        incoming = work;
                    }
                    return;
                }
                ByteBuffer t = incoming;
                incoming = work;
                work = t;
                fresh = false;
            }
            long t0 = System.nanoTime();
            ByteBuffer out = null;
            int w = 0, h = 0;
            try (MemoryStack s = MemoryStack.stackPush()) {
                var x = s.mallocInt(1);
                var y = s.mallocInt(1);
                var n = s.mallocInt(1);
                if (STBImage.stbi_info_from_memory(work, x, y, n) && x.get(0) <= MAX_SIDE && y.get(0) <= MAX_SIDE) {
                    out = STBImage.stbi_load_from_memory(work, x, y, n, 4);
                    w = x.get(0);
                    h = y.get(0);
                }
            }
            decodeNanos = System.nanoTime() - t0;
            DECODED.incrementAndGet();
            if (out != null) {
                synchronized (lock) {
                    if (closed) {
                        STBImage.stbi_image_free(out);
                    } else {
                        if (pixels != null) {
                            STBImage.stbi_image_free(pixels);
                        }
                        pixels = out;
                        pixelW = w;
                        pixelH = h;
                    }
                }
            }
        }
    }

    /** Uploads the newest picture if there is one. Render thread, before drawing. */
    void upload() {
        ByteBuffer p;
        int w, h;
        synchronized (lock) {
            p = pixels;
            w = pixelW;
            h = pixelH;
            pixels = null;
            if (p == null) {
                return;
            }
        }
        try {
            if (w != width || h != height) {
                texture.create(w, h, id.getPath());
                if (frame == 0) {
                    MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
                }
                width = w;
                height = h;
            }
            RenderSystem.getDevice().createCommandEncoder().writeToTexture(texture.getGlTexture(), p, NativeImage.Format.RGBA, 0, 0, 0, 0, w, h);
            frame++;
        } finally {
            STBImage.stbi_image_free(p);
        }
    }

    /** The texture, or null until the first picture has arrived. Row 0 is the top. */
    @Nullable
    public Identifier id() {
        return frame > 0 ? id : null;
    }

    /** Pictures shown so far. */
    public long frame() {
        return frame;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    /** How long the last picture took to decode. */
    public float decodeMs() {
        return decodeNanos / 1e6f;
    }

    /** Frees the texture once nothing drawn this frame can still use it. Any thread. */
    @Override
    public void close() {
        synchronized (lock) {
            if (closed) {
                return;
            }
            closed = true;
            if (pixels != null) {
                STBImage.stbi_image_free(pixels);
                pixels = null;
            }
            if (incoming != null) {
                MemoryUtil.memFree(incoming);
                incoming = null;
            }
        }
        WebEngine.later(() -> {
            if (frame > 0) {
                MinecraftClient.getInstance().getTextureManager().destroyTexture(id);
            }
        });
    }
}
