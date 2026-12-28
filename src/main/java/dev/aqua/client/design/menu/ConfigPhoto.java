package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * The picture on a config's card: a photo of the world as it looked with that config, without the HUD
 * or the hand. It is taken when the menu opens and kept beside the config in {@code config/aqua/photos}.
 */
public final class ConfigPhoto {
    static final int W = 480;
    static final int H = 270;
    /** A photo this fresh is not taken again. */
    private static final long FRESH_MS = 120_000;

    private record Shot(Identifier id, long stamp) {}

    private static final Map<String, Shot> READY = new HashMap<>();
    private static final Set<String> READING = new HashSet<>();
    @Nullable private static String wanted;
    private static int serial;

    private ConfigPhoto() {}

    private static Path file(String name) {
        return Aqua.config().dir().resolve("photos").resolve(name + ".png");
    }

    /** Asks for a photo of the world for this config, unless it has a fresh one. */
    static void want(String name, boolean always) {
        if (MinecraftClient.getInstance().world == null) {
            return;
        }
        Util.getIoWorkerExecutor().execute(() -> {
            if (always || System.currentTimeMillis() - stamp(file(name)) > FRESH_MS) {
                MinecraftClient.getInstance().execute(() -> wanted = name);
            }
        });
    }

    private static long stamp(Path f) {
        try {
            return Files.exists(f) ? Files.getLastModifiedTime(f).toMillis() : 0;
        } catch (IOException e) {
            return 0;
        }
    }

    /** Right after the world was drawn, before the hand and the HUD. */
    public static void capture() {
        String name = wanted;
        if (name == null) {
            return;
        }
        wanted = null;
        try {
            ScreenshotRecorder.takeScreenshot(MinecraftClient.getInstance().getFramebuffer(), img -> Util.getIoWorkerExecutor().execute(() -> save(name, img)));
        } catch (Exception e) {
            Problems.report("Aqua could not take a photo for a config", e);
        }
    }

    private static void save(String name, NativeImage img) {
        try (img; NativeImage small = shrink(img)) {
            Path f = file(name);
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
            small.writeTo(tmp);
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            Problems.report("Aqua could not save a config's photo", e);
        }
    }

    /** The middle of the picture in the card's shape, each pixel the average of what it covers. */
    private static NativeImage shrink(NativeImage img) {
        double scale = Math.min(img.getWidth() / (double) W, img.getHeight() / (double) H);
        double x0 = (img.getWidth() - W * scale) / 2;
        double y0 = (img.getHeight() - H * scale) / 2;
        NativeImage out = new NativeImage(W, H, false);
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int r = 0, g = 0, b = 0, n = 0;
                int ty = (int) (y0 + (y + 1) * scale);
                int tx = (int) (x0 + (x + 1) * scale);
                for (int sy = (int) (y0 + y * scale); n == 0 || sy < ty; sy++) {
                    for (int sx = (int) (x0 + x * scale), k = 0; k == 0 || sx < tx; sx++, k++) {
                        int c = img.getColorArgb(Math.min(sx, img.getWidth() - 1), Math.min(sy, img.getHeight() - 1));
                        r += c >> 16 & 255;
                        g += c >> 8 & 255;
                        b += c & 255;
                        n++;
                    }
                }
                out.setColorArgb(x, y, 0xFF000000 | r / n << 16 | g / n << 8 | b / n);
            }
        }
        return out;
    }

    /** The photo as a texture, or null while there is none; {@code check} looks at the file again. */
    @Nullable
    static Identifier of(String name, boolean check) {
        Shot s = READY.get(name);
        if ((s == null || check) && READING.add(name)) {
            long had = s == null ? 0 : s.stamp;
            Path f = file(name);
            Util.getIoWorkerExecutor().execute(() -> {
                long at = stamp(f);
                NativeImage img = null;
                if (at != 0 && at != had) {
                    try (InputStream in = Files.newInputStream(f)) {
                        img = NativeImage.read(in);
                    } catch (Exception e) {
                        // A damaged picture: the card draws its sky instead.
                        img = null;
                    }
                }
                NativeImage got = img;
                MinecraftClient.getInstance().execute(() -> show(name, got, at));
            });
        }
        return s == null ? null : s.id;
    }

    private static void show(String name, @Nullable NativeImage img, long at) {
        READING.remove(name);
        Shot old = READY.get(name);
        if (img != null) {
            Identifier id = Identifier.of("aqua", "config_photo/" + serial++);
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(id::toString, img));
            READY.put(name, new Shot(id, at));
        } else if (at == 0) {
            READY.remove(name);
        } else {
            return;
        }
        if (old != null) {
            MinecraftClient.getInstance().getTextureManager().destroyTexture(old.id);
        }
    }

    // ------------------------------------------------------------------ follows its config

    static void moved(String from, String to) {
        files(() -> Files.move(file(from), file(to), StandardCopyOption.REPLACE_EXISTING), file(from));
    }

    static void copied(String from, String to) {
        files(() -> Files.copy(file(from), file(to), StandardCopyOption.REPLACE_EXISTING), file(from));
    }

    static void deleted(String name) {
        files(() -> Files.deleteIfExists(file(name)), file(name));
    }

    private interface Task {
        void run() throws IOException;
    }

    private static void files(Task t, Path needs) {
        Util.getIoWorkerExecutor().execute(() -> {
            try {
                if (Files.exists(needs)) {
                    t.run();
                }
            } catch (IOException e) {
                Problems.report("Aqua could not keep a config's photo", e);
            }
        });
    }
}
