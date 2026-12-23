package dev.aqua.client.spatial.vr.app;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.spatial.vr.UiContent;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/** Your screenshots: a grid, and one picture large. Pictures are read off the game thread and scaled down. */
public final class PhotosContent extends UiContent {
    private static final int MAX = 120;
    private static int number;

    private record Picture(Identifier id, float aspect) {}

    private volatile List<Path> files = List.of();
    private volatile boolean listed;
    private final Map<String, Picture> pictures = new HashMap<>();
    private final Set<String> asked = new HashSet<>();
    private boolean closed;
    private int open = -1;
    private int ticks;

    @Override
    public String title() {
        return "Photos";
    }

    @Override
    public Icon icon() {
        return Icon.CAMERA;
    }

    @Override
    public int[] size() {
        return new int[]{720, 440};
    }

    @Override
    public float metres() {
        return 2.7f;
    }

    @Override
    public String saveKey() {
        return "photos";
    }

    @Override
    public float idleRate() {
        return 3;
    }

    private static Path folder() {
        return MinecraftClient.getInstance().runDirectory.toPath().resolve("screenshots");
    }

    @Override
    public void tick() {
        if (ticks++ % 60 == 0) {
            Path dir = folder();
            Util.getIoWorkerExecutor().execute(() -> {
                try (Stream<Path> s = Files.isDirectory(dir) ? Files.list(dir) : Stream.empty()) {
                    files = s.filter(p -> p.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".png"))
                            .sorted(Comparator.comparingLong((Path p) -> p.toFile().lastModified()).reversed()).limit(MAX).toList();
                } catch (Exception e) {
                    files = List.of();
                }
                listed = true;
            });
        }
    }

    /** The picture no wider than {@code size}, or null until it has been read. */
    private Picture picture(Path p, int size) {
        String key = size + "|" + p.getFileName() + "|" + p.toFile().lastModified();
        Picture have = pictures.get(key);
        if (have == null && asked.add(key)) {
            Util.getIoWorkerExecutor().execute(() -> {
                NativeImage img = read(p, size);
                MinecraftClient.getInstance().execute(() -> {
                    if (img == null) {
                        return;
                    }
                    if (closed) {
                        img.close();
                        return;
                    }
                    Identifier id = Identifier.of("aqua", "vr_photo/" + number++);
                    float aspect = (float) img.getWidth() / img.getHeight();
                    MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(id::toString, img));
                    pictures.put(key, new Picture(id, aspect));
                });
            });
        }
        return have;
    }

    private static NativeImage read(Path p, int size) {
        try {
            BufferedImage src = javax.imageio.ImageIO.read(p.toFile());
            if (src == null) {
                return null;
            }
            // Halve step by step: clean small pictures without shimmering.
            int w = src.getWidth(), h = src.getHeight();
            while (w > size) {
                int nw = Math.max(size, w / 2), nh = Math.max(1, Math.round((float) h * nw / w));
                BufferedImage to = new BufferedImage(nw, nh, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = to.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.drawImage(src, 0, 0, nw, nh, null);
                g.dispose();
                src = to;
                w = nw;
                h = nh;
            }
            NativeImage out = new NativeImage(w, h, false);
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    out.setColorArgb(x, y, src.getRGB(x, y) | 0xFF000000);
                }
            }
            return out;
        } catch (Exception e) {
            return null; // not a readable picture: its place stays empty
        }
    }

    @Override
    public void closed() {
        closed = true;
        for (Picture p : pictures.values()) {
            MinecraftClient.getInstance().getTextureManager().destroyTexture(p.id);
        }
        pictures.clear();
    }

    @Override
    protected void draw(DrawContext ctx, float w, float h, float delta) {
        List<Path> f = files;
        if (open >= f.size()) {
            open = -1;
        }
        if (open >= 0) {
            large(ctx, f, w, h);
            return;
        }
        header(ctx, "Photos", 28, 36);
        button(ctx, "folder", Icon.FOLDER, "Folder", w - 110, 22, 84, 28, false, () -> Util.getOperatingSystem().open(folder()));
        if (f.isEmpty()) {
            if (listed) {
                String key = MinecraftClient.getInstance().options.screenshotKey.getBoundKeyLocalizedText().getString();
                empty(ctx, Icon.CAMERA, "No screenshots yet", "Press " + key + " in the game to take one. It appears here.", w / 2, h / 2);
            }
            return;
        }
        int cols = Math.max(2, Math.round((w - 48) / 165));
        float gap = 10, cw = (w - 48 - (cols - 1) * gap) / cols, ch = cw * 9 / 16, top = 64, vh = h - top - 16;
        float off = scrolled((f.size() + cols - 1) / cols * (ch + gap) - gap - vh);
        R2D.pushClip(ctx, 18, top, w - 36, vh);
        for (int i = 0; i < f.size(); i++) {
            float x = 24 + i % cols * (cw + gap), y = top + i / cols * (ch + gap) - off;
            if (y < top - ch || y > top + vh) {
                continue;
            }
            int index = i;
            float v = zone("p" + i, x, Math.max(top, y), cw, Math.min(y + ch, top + vh) - Math.max(top, y), () -> open = index);
            R2D.rect(ctx, x, y, cw, ch, Colors.withAlpha(0xFFFFFF, 0.08f));
            Picture p = picture(f.get(i), 480);
            if (p != null) {
                cover(ctx, p, x, y, cw, ch);
            }
            R2D.outline(ctx, x - 1, y - 1, cw + 2, ch + 2, 3, 1 + 1.4f * v, Colors.withAlpha(0xFFFFFF, 0.14f + 0.8f * v));
        }
        R2D.popClip(ctx);
    }

    /** Fills the area, cutting what does not fit. */
    private static void cover(DrawContext ctx, Picture p, float x, float y, float w, float h) {
        float want = w / h, u = 0, v = 0;
        if (p.aspect > want) {
            u = (1 - want / p.aspect) / 2;
        } else {
            v = (1 - p.aspect / want) / 2;
        }
        R2D.textureRegion(ctx, p.id, x, y, w, h, u, v, 1 - u, 1 - v, 0xFFFFFFFF);
    }

    private void large(DrawContext ctx, List<Path> f, float w, float h) {
        scrollMax = 0;
        Path file = f.get(open);
        Picture p = picture(file, 1440);
        if (p == null) {
            p = picture(file, 480);
        }
        float top = 54, bw = w - 40, bh = h - top - 20;
        if (p != null) {
            float iw = Math.min(bw, bh * p.aspect), ih = iw / p.aspect;
            float x = (w - iw) / 2, y = top + (bh - ih) / 2;
            R2D.shadow(ctx, x, y + 4, iw, ih, 4, 16, 0x59000000);
            R2D.texture(ctx, p.id, x, y, iw, ih, 0xFFFFFFFF);
        }
        round(ctx, "back", Icon.CHEVRON_LEFT, 36, 28, 15, false, () -> open = -1);
        R2D.textCentered(ctx, dev.aqua.client.render.font.AquaFont.ellipsize(file.getFileName().toString(), w - 220, 12, MEDIUM), w / 2, 28, 12, MEDIUM, SOFT);
        round(ctx, "newer", Icon.PREV, w - 72, 28, 15, false, () -> open = Math.max(0, open - 1));
        round(ctx, "older", Icon.NEXT, w - 36, 28, 15, false, () -> open = Math.min(files.size() - 1, open + 1));
    }
}
