package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.util.Problems;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.InputStream;

/** Recoloured rain and snow streaks (R1 0:18-0:22). */
public final class CustomRain extends Module {
    private final ColorSetting color = add(new ColorSetting("color", "Colour", 0xFFFF8A4C, false, true));
    private final NumberSetting opacity = add(new NumberSetting("opacity", "Opacity", 1.0, 0.1, 1.0, 0.05));

    private static final Identifier WHITE = Identifier.of("aqua", "dynamic/rain");
    private Identifier white;
    private boolean failed;

    public CustomRain() {
        super("custom_rain", "Custom Rain", "Tints rain and snow in your theme colour.", Category.RENDER, false,
                "rain", "snow", "weather colour");
    }

    /**
     * The rain picture without its blue, so the colour chosen is the colour seen. Made from the one in use
     * (a resource pack's, if it has one).
     */
    public Identifier picture(Identifier original) {
        if (white == null && !failed) {
            try (InputStream in = mc.getResourceManager().getResourceOrThrow(original).getInputStream()) {
                NativeImage img = NativeImage.read(in);
                int most = 1;
                for (int y = 0; y < img.getHeight(); y++) {
                    for (int x = 0; x < img.getWidth(); x++) {
                        int p = img.getColorArgb(x, y);
                        if (p >>> 24 != 0) {
                            most = Math.max(most, bright(p));
                        }
                    }
                }
                for (int y = 0; y < img.getHeight(); y++) {
                    for (int x = 0; x < img.getWidth(); x++) {
                        int p = img.getColorArgb(x, y), v = bright(p) * 255 / most;
                        img.setColorArgb(x, y, p & 0xFF000000 | v << 16 | v << 8 | v);
                    }
                }
                mc.getTextureManager().registerTexture(WHITE, new NativeImageBackedTexture(() -> "aqua custom rain", img));
                white = WHITE;
            } catch (Exception e) {
                failed = true;
                Problems.report("Custom Rain could not read the rain picture; the colour will look bluish", e);
            }
        }
        return white != null ? white : original;
    }

    private static int bright(int p) {
        return Math.max(p >> 16 & 255, Math.max(p >> 8 & 255, p & 255));
    }

    @Override
    public void onResourceReload() {
        white = null;
        failed = false;
    }

    public int tint(int original) {
        float a = Colors.a(original) * opacity.f();
        return Colors.withAlpha(color.color(), a);
    }
}
