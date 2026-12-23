package dev.aqua.client.social.video;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

/** A texture whose picture changes. Client thread only. */
public final class LiveTexture {
    private final Identifier id;
    @Nullable private NativeImage image;
    @Nullable private NativeImageBackedTexture texture;

    public LiveTexture(String name) {
        id = Identifier.of("aqua", "dynamic/social_" + name);
    }

    public void show(Frame f) {
        if (image == null || image.getWidth() != f.width() || image.getHeight() != f.height()) {
            image = new NativeImage(NativeImage.Format.RGBA, f.width(), f.height(), false);
            texture = new NativeImageBackedTexture(id::toString, image);
            // Registering closes the one before.
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, texture);
        }
        int[] rgb = f.rgb();
        for (int y = 0, i = 0; y < f.height(); y++) {
            for (int x = 0; x < f.width(); x++) {
                image.setColorArgb(x, y, rgb[i++] | 0xFF000000);
            }
        }
        texture.upload();
    }

    public boolean ready() {
        return image != null;
    }

    public float aspect() {
        return image == null ? 1 : image.getWidth() / (float) image.getHeight();
    }

    public Identifier id() {
        return id;
    }

    public void clear() {
        if (image != null) {
            MinecraftClient.getInstance().getTextureManager().destroyTexture(id);
            image = null;
            texture = null;
        }
    }
}
