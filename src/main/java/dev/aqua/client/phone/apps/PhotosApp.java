package dev.aqua.client.phone.apps;

import dev.aqua.client.phone.PhoneModule;
import dev.aqua.client.phone.ui.RoundTex;
import dev.aqua.client.phone.ui.Scroll;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.phone.ui.UiApp;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/** Your screenshots and the photos the phone took. */
public final class PhotosApp extends UiApp {
    private static final int THUMB = 260, KEEP = 90;

    private static final class Pic {
        @Nullable Identifier id;
        int w = 1, h = 1;
        boolean failed;
    }

    private record Item(Path file, long time) {}

    private static final Map<Path, Pic> THUMBS = new LinkedHashMap<>(64, 0.75f, true);
    private static volatile List<Item> items = List.of();
    private static long listed;
    private static int serial;
    private static boolean listing;

    private int open = -1;
    @Nullable private Path bigFile;
    @Nullable private Pic big;
    private float zoom = 1, panX, panY, swipe, startX, startY;

    public PhotosApp() {
        super("photos", "Photos", Icon.SPARKLE, 0xFFFFFFFF, 0xFFF1F1F4);
    }

    @Override
    public void drawIcon(DrawContext c, float x, float y, float s, float a) {
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.withAlpha(0xFFFFFF, a), Colors.withAlpha(0xEFEFF3, a));
        // Overlapping drops of colour around the middle.
        int[] col = {0xFF9F0A, 0xFFD60A, 0x7ED957, 0x40C8A0, 0x2F95FF, 0x7D5CF0, 0xD65CD6, 0xFF453A};
        for (int i = 0; i < 8; i++) {
            double k = Math.PI * i / 4;
            R2D.circle(c, x + s / 2 + (float) Math.sin(k) * s * 0.20f, y + s / 2 - (float) Math.cos(k) * s * 0.20f, s * 0.125f, Colors.withAlpha(col[i], 0.82f * a));
        }
        R2D.circle(c, x + s / 2, y + s / 2, s * 0.075f, Colors.withAlpha(0xFFFFFF, a));
    }

    private static Path dir() {
        return MinecraftClient.getInstance().runDirectory.toPath().resolve("screenshots");
    }

    static void refresh() {
        if (listing) {
            return;
        }
        listing = true;
        listed = System.currentTimeMillis();
        Util.getIoWorkerExecutor().execute(() -> {
            List<Item> found = new ArrayList<>();
            try {
                if (Files.isDirectory(dir())) {
                    try (Stream<Path> s = Files.list(dir())) {
                        for (Path p : (Iterable<Path>) s::iterator) {
                            if (p.toString().toLowerCase(Locale.ROOT).endsWith(".png")) {
                                found.add(new Item(p, Files.getLastModifiedTime(p).toMillis()));
                            }
                        }
                    }
                }
                found.sort((a, b) -> Long.compare(b.time, a.time));
            } catch (Exception e) {
                MinecraftClient.getInstance().execute(() -> Problems.report("Photos could not be listed", e));
            }
            MinecraftClient.getInstance().execute(() -> {
                items = found;
                listing = false;
            });
        });
    }

    /** Stores a new photo and shows it first. */
    static void save(NativeImage img) {
        String name = "aqua_photo_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss.SSS")) + ".png";
        Util.getIoWorkerExecutor().execute(() -> {
            try (img) {
                Files.createDirectories(dir());
                img.writeTo(dir().resolve(name));
            } catch (Exception e) {
                MinecraftClient.getInstance().execute(() -> Problems.report("The photo could not be saved", e));
            }
            MinecraftClient.getInstance().execute(PhotosApp::refresh);
        });
    }

    private static Pic load(Path file, int size, Pic p) {
        Util.getIoWorkerExecutor().execute(() -> {
            try (InputStream in = Files.newInputStream(file); NativeImage full = NativeImage.read(in)) {
                float k = Math.min(1, (float) size / Math.min(full.getWidth(), full.getHeight()));
                NativeImage out = new NativeImage(Math.max(1, Math.round(full.getWidth() * k)), Math.max(1, Math.round(full.getHeight() * k)), false);
                if (k < 0.5f) {
                    shrink(full, out);
                } else {
                    full.resizeSubRectTo(0, 0, full.getWidth(), full.getHeight(), out);
                }
                MinecraftClient.getInstance().execute(() -> {
                    Identifier id = Identifier.of("aqua", "dynamic/phone/photo_" + serial++);
                    MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(() -> "aqua phone photo", out));
                    p.w = out.getWidth();
                    p.h = out.getHeight();
                    p.id = id;
                });
            } catch (Exception e) {
                p.failed = true; // not a readable picture: shown as an empty tile
            }
        });
        return p;
    }

    /** Averages blocks of pixels, so small pictures stay smooth. */
    private static void shrink(NativeImage a, NativeImage b) {
        for (int y = 0; y < b.getHeight(); y++) {
            int y0 = y * a.getHeight() / b.getHeight(), y1 = Math.max(y0 + 1, (y + 1) * a.getHeight() / b.getHeight());
            for (int x = 0; x < b.getWidth(); x++) {
                int x0 = x * a.getWidth() / b.getWidth(), x1 = Math.max(x0 + 1, (x + 1) * a.getWidth() / b.getWidth());
                int r = 0, g = 0, bl = 0, n = 0;
                for (int j = y0; j < y1; j++) {
                    for (int i = x0; i < x1; i++) {
                        int c = a.getColorArgb(i, j);
                        r += c >> 16 & 255;
                        g += c >> 8 & 255;
                        bl += c & 255;
                        n++;
                    }
                }
                b.setColorArgb(x, y, Colors.argb(255, r / n, g / n, bl / n));
            }
        }
    }

    private static void drop(Pic p) {
        if (p.id != null) {
            MinecraftClient.getInstance().getTextureManager().destroyTexture(p.id);
            p.id = null;
        }
    }

    private static Pic thumb(Path f) {
        Pic p = THUMBS.get(f);
        if (p == null) {
            p = load(f, THUMB, new Pic());
            THUMBS.put(f, p);
            Iterator<Map.Entry<Path, Pic>> it = THUMBS.entrySet().iterator();
            while (THUMBS.size() > KEEP && it.hasNext()) {
                Pic old = it.next().getValue();
                if (old.id == null && !old.failed) {
                    break;
                }
                drop(old);
                it.remove();
            }
        }
        return p;
    }

    /** The newest photo as a small button. */
    static void last(Ui u, float x, float y, float s) {
        if (listed == 0) {
            refresh();
        }
        Pic p = items.isEmpty() ? null : thumb(items.get(0).file);
        if (p != null && p.id != null) {
            RoundTex.cover(u.ctx, p.id, p.w, p.h, x, y, s, s, 10, 1);
        } else {
            u.round(x, y, s, s, 10, 0xFF2A2A2E);
        }
        R2D.outline(u.ctx, x, y, s, s, 10, 1.4f, 0xCCFFFFFF);
    }

    @Override
    public void onOpen() {
        refresh();
    }

    @Override
    public boolean landscape() {
        return true;
    }

    @Override
    public boolean lightBackground() {
        return open < 0 && super.lightBackground();
    }

    @Override
    protected void draw(Ui u) {
        List<Item> l = items;
        if (open >= l.size()) {
            open = -1;
        }
        if (open >= 0) {
            viewer(u, l);
            return;
        }
        u.fill(u.bg);
        float y = u.title("Photos");
        u.iconButton("pfolder", Icon.FOLDER, u.w - 30, u.top + 28, 20, u.accent, () -> Util.getOperatingSystem().open(dir()));
        if (l.isEmpty()) {
            u.empty(Icon.CAMERA, listing ? "Looking for photos" : "No photos yet", "Take one with the Camera app. Minecraft screenshots show up here too.", u.h / 2);
            return;
        }
        int cols = Math.max(3, (int) (u.w / 128));
        float gap = 2.5f, c = (u.w - gap * (cols - 1)) / cols;
        Scroll s = u.beginScroll("photos", 0, y, u.w, u.h - y);
        for (int i = 0; i < l.size(); i++) {
            float x = (i % cols) * (c + gap), py = (i / cols) * (c + gap);
            if (py - s.offset() < -c || py - s.offset() > u.h - y) {
                continue;
            }
            Pic p = thumb(l.get(i).file);
            int k = i;
            boolean down = u.tap("ph" + i, x, py, c, c, () -> show(k));
            if (p.id != null) {
                RoundTex.cover(u.ctx, p.id, p.w, p.h, x, py, c, c, 0, down ? 0.7f : 1);
            } else {
                R2D.rect(u.ctx, x, py, c, c, u.fill);
            }
        }
        u.endScroll(s, ((l.size() + cols - 1) / cols) * (c + gap) + u.bottom);
    }

    private void show(int i) {
        open = i;
        zoom = 1;
        panX = panY = swipe = 0;
        Path f = items.get(i).file;
        if (!f.equals(bigFile)) {
            if (big != null) {
                drop(big);
            }
            bigFile = f;
            big = load(f, 1400, new Pic());
        }
    }

    private void viewer(Ui u, List<Item> l) {
        u.palette(true);
        u.fill(0xFF000000);
        Item it = l.get(open);
        Pic p = big != null && big.id != null ? big : thumb(it.file);
        float bottom = u.h - u.bottom - 52;
        u.draggable("pan", 0, 0, u.w, u.h, (x, y, ph) -> {
            if (ph == Ui.Drag.DOWN) {
                startX = x;
                startY = y;
            } else if (ph == Ui.Drag.MOVE) {
                if (zoom > 1.02f) {
                    panX += x - startX;
                    panY += y - startY;
                    startX = x;
                    startY = y;
                } else {
                    swipe = x - startX;
                }
            } else {
                if (swipe < -60 && open < items.size() - 1) {
                    show(open + 1);
                } else if (swipe > 60 && open > 0) {
                    show(open - 1);
                }
                swipe = 0;
            }
        });
        if (p.id != null) {
            float k = Math.min(u.w / p.w, u.h / p.h) * zoom, w = p.w * k, h = p.h * k;
            panX = Math.max(-Math.max(0, (w - u.w) / 2), Math.min(Math.max(0, (w - u.w) / 2), panX));
            panY = Math.max(-Math.max(0, (h - u.h) / 2), Math.min(Math.max(0, (h - u.h) / 2), panY));
            RoundTex.draw(u.ctx, p.id, (u.w - w) / 2 + panX + swipe, (u.h - h) / 2 + panY, w, h, 0, 1);
        }
        R2D.roundGradientV(u.ctx, 0, 0, u.w, u.top + 60, 0, 0xB3000000, 0x00000000);
        R2D.roundGradientV(u.ctx, 0, bottom - 30, u.w, u.h - bottom + 30, 0, 0x00000000, 0xB3000000);
        u.iconButton("pback", Icon.CHEVRON_LEFT, 28, u.top + 20, 21, 0xFFFFFFFF, () -> open = -1);
        String when = java.time.Instant.ofEpochMilli(it.time).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMMM yyyy, HH:mm", Locale.UK));
        u.centerFit(when, u.w / 2, u.top + 20, u.w - 120, 15.5f, Ui.S, 0xFFFFFFFF);
        float step = u.w / 5, cy = bottom + 20;
        u.iconButton("pprev", Icon.CHEVRON_LEFT, step * 0.5f, cy, 21, open > 0 ? 0xFFFFFFFF : 0x55FFFFFF, () -> {
            if (open > 0) {
                show(open - 1);
            }
        });
        u.iconButton("pwall", Icon.PALETTE, step * 1.5f, cy, 21, 0xFFFFFFFF, () -> {
            PhoneModule.get().wallpaper.set("photo:" + it.file.toAbsolutePath());
            u.toast("Set as wallpaper");
        });
        u.iconButton("pshow", Icon.FOLDER, step * 2.5f, cy, 21, 0xFFFFFFFF, () -> Util.getOperatingSystem().open(it.file));
        u.iconButton("pdel", Icon.TRASH, step * 3.5f, cy, 21, Ui.RED, () -> u.confirm("Delete this photo?", it.file.getFileName().toString(), "Delete", true, () -> {
            try {
                Files.deleteIfExists(it.file);
            } catch (Exception e) {
                Problems.report("The photo could not be deleted", e);
            }
            List<Item> rest = new ArrayList<>(items);
            rest.remove(it);
            items = rest;
            open = -1;
        }));
        u.iconButton("pnext", Icon.CHEVRON_RIGHT, step * 4.5f, cy, 21, open < l.size() - 1 ? 0xFFFFFFFF : 0x55FFFFFF, () -> {
            if (open < items.size() - 1) {
                show(open + 1);
            }
        });
    }

    @Override
    public boolean scroll(float x, float y, float dx, float dy) {
        if (open >= 0) {
            zoom = Math.max(1, Math.min(8, zoom * (float) Math.exp(-dy / 300)));
            return true;
        }
        return super.scroll(x, y, dx, dy);
    }

    @Override
    public boolean page(int dir) {
        if (open >= 0 && open + dir >= 0 && open + dir < items.size()) {
            show(open + dir);
            return true;
        }
        return open >= 0;
    }

    @Override
    public boolean key(KeyInput in) {
        if (open >= 0 && (in.key() == GLFW.GLFW_KEY_LEFT || in.key() == GLFW.GLFW_KEY_RIGHT)) {
            page(in.key() == GLFW.GLFW_KEY_LEFT ? -1 : 1);
            return true;
        }
        return super.key(in);
    }

    @Override
    public boolean back() {
        if (super.back()) {
            return true;
        }
        if (open >= 0) {
            open = -1;
            return true;
        }
        return false;
    }

    @Override
    public void onClose() {
        open = -1;
        THUMBS.values().forEach(PhotosApp::drop);
        THUMBS.clear();
        if (big != null) {
            drop(big);
            big = null;
            bigFile = null;
        }
    }
}
