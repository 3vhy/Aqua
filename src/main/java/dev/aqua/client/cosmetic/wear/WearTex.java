package dev.aqua.client.cosmetic.wear;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Textures for cosmetics, painted by Aqua itself: feathers, membranes, insect wings, cloth. They are
 * painted once, off the render thread, the first time something needs them. Most are grey multipliers
 * coloured by the vertices, so one texture serves every colour choice.
 */
public enum WearTex {
    FEATHER(64, 256), PLUME(64, 256), FLAME(64, 256), MEMBRANE(256, 256), BUTTERFLY(512, 256), BUTTERFLY_SPOTS(512, 256),
    FAIRY(512, 256), GLASS_PANES(512, 256), GLASS_LEAD(512, 256), PETAL(64, 64), KNIT(64, 64), STRAW(128, 128), WOVEN(128, 128), LEATHER(128, 128), FUR(128, 128),
    SCALES(128, 128);

    public final int width;
    public final int height;
    private volatile int[] pixels;
    private CompletableFuture<int[]> job;
    private Identifier id;

    WearTex(int width, int height) {
        this.width = width;
        this.height = height;
    }

    /** Whether the picture repeats (cloth and the like) instead of being one shape. */
    public boolean tiles() {
        return ordinal() >= KNIT.ordinal();
    }

    /** The texture on the graphics card, or null while it is still being painted. Render thread only. */
    @Nullable
    public Identifier id() {
        if (id != null) {
            return id;
        }
        if (job == null) {
            job = CompletableFuture.supplyAsync(this::pixels);
        }
        if (!job.isDone()) {
            return null;
        }
        int[] px = job.join();
        id = upload("wear_" + name().toLowerCase(Locale.ROOT), px, width, height);
        return id;
    }

    static Identifier upload(String name, int[] px, int w, int h) {
        NativeImage img = new NativeImage(w, h, false);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                img.setColorArgb(x, y, px[y * w + x]);
            }
        }
        Identifier id = Identifier.of("aqua", "dynamic/" + name);
        MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "aqua_" + name, img));
        return id;
    }

    /** The painted picture (ARGB, row by row). */
    public int[] pixels() {
        int[] p = pixels;
        if (p == null) {
            p = WearPainter.paint(this);
            pixels = p;
        }
        return p;
    }
}
