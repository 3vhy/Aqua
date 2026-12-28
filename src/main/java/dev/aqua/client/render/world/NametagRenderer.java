package dev.aqua.client.render.world;

import dev.aqua.client.AquaClient;
import dev.aqua.client.module.visual.PlayerNametags;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.GlyphAtlas;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Draws Aqua's player nametags: [rounded head] [media badge] [rank + name] [health ♥], in Aqua's smooth
 * bold font with a thin dark outline, a smooth pink heart, and (optionally) a subtle dark box.
 *
 * <p>It is called where the game would draw the player's nametag and follows the game's rules for it:
 * when the player is not sneaking the tag is drawn twice, once dim through walls and once normally;
 * when they sneak it is drawn once, dimmed and hidden behind walls. Whether there is a tag at all
 * (distance, invisibility, F1, teams) is still decided by the game.
 */
public final class NametagRenderer {
    /** Cap height of the name, in nametag units (the game's own nametag letters are 7 units tall). */
    private static final float H = 7f;
    private static final AquaFont.Weight WEIGHT = AquaFont.Weight.BOLD;
    /** Letters for tags near you, and a smaller set for those further away (no shimmer when shrunk). */
    private static final int NEAR_PX = 64, FAR_PX = 24;
    private static final int HEART_PINK = 0xFFFF5FB4;
    private static final int OUTLINE = 0x8C000000;

    private static final Map<PlayerEntityRenderState, PlayerNametags.Tag> TAGS = new WeakHashMap<>();
    private static long drawn;

    /** How many tags have been drawn (used by the in-game tests). */
    public static long drawn() {
        return drawn;
    }

    private NametagRenderer() {}

    /** Remembers the tag to draw for this render state (set while the state is filled in). */
    public static void attach(PlayerEntityRenderState state, PlayerNametags.Tag tag) {
        TAGS.put(state, tag);
    }

    @Nullable
    public static PlayerNametags.Tag tagOf(PlayerEntityRenderState state) {
        return TAGS.get(state);
    }

    /** Rasterises the letters a tag needs (called on the game thread, outside world drawing). */
    public static void prepare(PlayerNametags.Tag tag) {
        prepare(AquaFont.worldAtlas(WEIGHT, NEAR_PX), tag);
        prepare(AquaFont.worldAtlas(WEIGHT, FAR_PX), tag);
        if (tag.skin() != null) {
            HeadIcons.icon(tag.skin());
        }
    }

    private static void prepare(GlyphAtlas atlas, PlayerNametags.Tag tag) {
        for (PlayerNametags.Run r : tag.name()) {
            atlas.prepare(r.text());
        }
        if (tag.health() != null) {
            atlas.prepare(tag.health());
        }
        for (PlayerNametags.Run r : tag.extras()) {
            atlas.prepare(r.text());
        }
    }

    // ------------------------------------------------------------------ drawing

    private record Quad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, int color) {}

    /** Quads grouped by texture, in drawing order. */
    private static final class Batch {
        final Map<Identifier, List<Quad>> byTexture = new LinkedHashMap<>();

        void add(Identifier tex, Quad q) {
            byTexture.computeIfAbsent(tex, k -> new ArrayList<>()).add(q);
        }
    }

    public static void submit(OrderedRenderCommandQueue queue, MatrixStack matrices, Vec3d pos, int yOffset, PlayerNametags.Tag tag,
                              boolean notSneaking, CameraRenderState camera, float scale, boolean background) {
        drawn++;
        matrices.push();
        matrices.translate(pos.x, pos.y + 0.5, pos.z);
        float k = 0.025f * scale * tag.look().sizeAt();
        // How tall a letter ends up on the screen decides which set of letters is used.
        Matrix4f at = matrices.peek().getPositionMatrix();
        double away = Math.sqrt(at.m30() * at.m30() + at.m31() * at.m31() + at.m32() * at.m32());
        int px = H * k / WorldView.pixel(away) > FAR_PX * 0.73f ? NEAR_PX : FAR_PX;
        GlyphAtlas atlas = AquaFont.worldAtlas(WEIGHT, px);
        float unit = H / (px * 0.73f);
        // Layout, left to right, centred on the tag's middle line.
        float headS = tag.head() ? H * 1.75f : 0f;
        float gapHead = tag.head() ? H * 0.55f : 0f;
        float badgeH = H * 0.72f;
        float badgeW = tag.badge() ? badgeH * Textures.BADGE_W / (float) Textures.BADGE_H : 0f;
        float gapBadge = tag.badge() ? H * 0.22f : 0f;
        float nameW = 0;
        for (PlayerNametags.Run r : tag.name()) {
            nameW += atlas.width(r.text()) * unit;
        }
        float sp = tag.look().spacing();
        gapHead *= sp;
        gapBadge *= sp;
        float healthW = 0;
        float heartS = H * 1.08f;
        if (tag.health() != null) {
            healthW = H * 0.95f * sp + atlas.width(tag.health()) * unit + H * 0.38f + heartS;
        }
        float extrasW = 0;
        for (PlayerNametags.Run r : tag.extras()) {
            extrasW += H * 0.8f * sp + atlas.width(r.text()) * unit;
        }
        float total = headS + gapHead + badgeW + gapBadge + nameW + healthW + extrasW;
        float x0 = -total / 2f;
        float cy = yOffset + 4f;

        matrices.multiply(camera.orientation);
        matrices.scale(k, -k, k);

        // Only what you can see: never through walls, and dimmed while the player sneaks.
        float a = notSneaking ? 1f : 0.5f;
        boolean seeThrough = false;
        {
            float padX = 3.4f, padY = 2.2f;
            float bh = Math.max(headS, H) + padY * 2;
            if (background && tag.look().opacity() > 0.003f) {
                Batch box = new Batch();
                float bx = x0 - padX, bw = total + padX * 2, corner = bh * 0.24f;
                nineSlice(box, Textures.box(), bx, cy - bh / 2f, bw, bh, corner, Colors.fade(0xFF121016, a * tag.look().opacity()));
                if (tag.look().line()) {
                    // The accent runs along the lower edge.
                    int from = dev.aqua.client.design.Tokens.gradientStart(), to = dev.aqua.client.design.Tokens.gradientEnd();
                    float lh = 1.15f, lx = bx + corner * 0.55f, lw = bw - corner * 1.1f, ly = cy + bh / 2f - lh * 0.6f;
                    int parts = 8;
                    for (int i = 0; i < parts; i++) {
                        box.add(Textures.box(), new Quad(lx + lw * i / parts, ly, lx + lw * (i + 1) / parts, ly + lh, 0.5f, 0.5f, 0.5f, 0.5f,
                                Colors.fade(Colors.lerp(from, to, (i + 0.5f) / parts), a)));
                    }
                }
                submitBatch(queue.getBatchingQueue(0), matrices, box, seeThrough);
            }
            if (!seeThrough && !tag.items().isEmpty()) {
                items(queue, matrices, tag, cy - bh / 2f - 2f, a);
            }
            Batch b = new Batch();
            float x = x0;
            if (tag.head()) {
                Identifier icon = tag.skin() != null ? HeadIcons.icon(tag.skin()) : null;
                float hy = cy - headS / 2f;
                if (icon != null) {
                    b.add(icon, new Quad(x, hy, x + headS, hy + headS, 0, 0, 1, 1, Colors.fade(0xFFFFFFFF, a)));
                } else if (tag.skin() != null) {
                    // Until the rounded icon is ready: the face and hat straight from the skin.
                    b.add(tag.skin(), new Quad(x, hy, x + headS, hy + headS, 8 / 64f, 8 / 64f, 16 / 64f, 16 / 64f, Colors.fade(0xFFFFFFFF, a)));
                    b.add(tag.skin(), new Quad(x, hy, x + headS, hy + headS, 40 / 64f, 8 / 64f, 48 / 64f, 16 / 64f, Colors.fade(0xFFFFFFFF, a)));
                }
                x += headS + gapHead;
            }
            if (tag.badge()) {
                float by = cy - badgeH / 2f;
                b.add(Textures.badge(), new Quad(x, by, x + badgeW, by + badgeH, 0, 0, 1, 1, Colors.fade(0xFFFFFFFF, a)));
                x += badgeW + gapBadge;
            }
            boolean outline = !seeThrough && tag.look().outline();
            for (PlayerNametags.Run r : tag.name()) {
                x = text(b, atlas, unit, r.text(), x, cy, 0xFF000000 | r.rgb(), a, outline);
            }
            if (tag.health() != null) {
                x += H * 0.95f * sp;
                x = text(b, atlas, unit, tag.health(), x, cy, tag.healthColor(), a, outline);
                x += H * 0.38f;
                float hy = cy - heartS / 2f + H * 0.04f;
                float o = heartS * 0.09f;
                if (!seeThrough) {
                    b.add(Textures.heart(), new Quad(x - o, hy - o, x + heartS + o, hy + heartS + o, 0, 0, 1, 1, Colors.fade(OUTLINE, a)));
                }
                b.add(Textures.heart(), new Quad(x, hy, x + heartS, hy + heartS, 0, 0, 1, 1, Colors.fade(HEART_PINK, a)));
                x += heartS;
            }
            for (PlayerNametags.Run r : tag.extras()) {
                x += H * 0.8f * sp;
                x = text(b, atlas, unit, r.text(), x, cy, 0xFF000000 | r.rgb(), a, outline);
            }
            // Box first, then the tag itself on top (as the game orders them).
            submitBatch(queue.getBatchingQueue(seeThrough ? 1 : 2), matrices, b, seeThrough);
        }
        matrices.pop();
    }

    /**
     * Armour and held items above the tag, side by side and centred, each with its enchantment glint
     * and, when worn, a thin durability bar under it.
     */
    private static void items(OrderedRenderCommandQueue queue, MatrixStack matrices, PlayerNametags.Tag tag, float bottom, float a) {
        int n = tag.items().size();
        float s = H * 1.9f, gap = H * 0.35f * tag.look().spacing();
        float total = n * s + (n - 1) * gap;
        float x = -total / 2f;
        float cy = bottom - s / 2f - H * 0.25f;
        Batch bars = new Batch();
        for (int i = 0; i < n; i++) {
            float cx = x + s / 2f;
            matrices.push();
            matrices.translate(cx, cy, 0);
            matrices.scale(s, -s, s);
            tag.items().get(i).render(matrices, queue, 0xF000F0, net.minecraft.client.render.OverlayTexture.DEFAULT_UV, 0);
            matrices.pop();
            float d = i < tag.durability().length ? tag.durability()[i] : -1f;
            if (d >= 0f) {
                float bw = s * 0.8f, bx = cx - bw / 2f, by = cy + s / 2f + 0.6f;
                int col = 0xFF000000 | java.awt.Color.HSBtoRGB(d / 3f, 1f, 1f) & 0xFFFFFF;
                bars.add(Textures.box(), new Quad(bx, by, bx + bw, by + 1.6f, 0.5f, 0.5f, 0.5f, 0.5f, Colors.fade(0xFF000000, 0.8f * a)));
                bars.add(Textures.box(), new Quad(bx, by, bx + bw * d, by + 1f, 0.5f, 0.5f, 0.5f, 0.5f, Colors.fade(col, a)));
            }
            x += s + gap;
        }
        submitBatch(queue.getBatchingQueue(2), matrices, bars, false);
    }

    /** Four diagonal copies make the outline; more only cost time. */
    private static final float[][] OUTLINE_AT = {{-0.5f, -0.5f}, {0.5f, -0.5f}, {-0.5f, 0.5f}, {0.5f, 0.5f}};

    /** One run of text with a thin dark outline; returns the pen position after it. */
    private static float text(Batch b, GlyphAtlas atlas, float unit, String s, float x, float cy, int color, float a, boolean outline) {
        float baseY = cy + H / 2f;
        for (int pass = outline ? 0 : 1; pass < 2; pass++) {
            float pen = x;
            for (int i = 0; i < s.length(); i++) {
                GlyphAtlas.Glyph g = atlas.glyph(s.charAt(i));
                if (g.page() >= 0) {
                    Identifier tex = atlas.page(g.page()).id();
                    float gx0 = pen + g.offsetX() * unit;
                    float gy0 = baseY + g.offsetY() * unit;
                    float gx1 = gx0 + g.width() * unit;
                    float gy1 = gy0 + g.height() * unit;
                    if (pass == 0) {
                        for (float[] d : OUTLINE_AT) {
                            b.add(tex, new Quad(gx0 + d[0], gy0 + d[1], gx1 + d[0], gy1 + d[1], g.u0(), g.v0(), g.u1(), g.v1(),
                                    Colors.fade(OUTLINE, a)));
                        }
                    } else {
                        b.add(tex, new Quad(gx0, gy0, gx1, gy1, g.u0(), g.v0(), g.u1(), g.v1(), Colors.fade(color, a)));
                    }
                }
                pen += g.advance() * unit;
            }
            if (pass == 1) {
                return pen;
            }
        }
        return x;
    }

    /** A rounded box from a small rounded texture: fixed corners, stretched edges and middle. */
    private static void nineSlice(Batch b, Identifier tex, float x, float y, float w, float h, float c, int color) {
        float[] xs = {x, x + c, x + w - c, x + w};
        float[] ys = {y, y + c, y + h - c, y + h};
        float[] us = {0, 0.5f, 0.5f, 1};
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                b.add(tex, new Quad(xs[i], ys[j], xs[i + 1], ys[j + 1], us[i], us[j], us[i + 1], us[j + 1], color));
            }
        }
    }

    private static void submitBatch(net.minecraft.client.render.command.RenderCommandQueue queue, MatrixStack matrices, Batch b,
                                    boolean seeThrough) {
        for (Map.Entry<Identifier, List<Quad>> e : b.byTexture.entrySet()) {
            RenderLayer layer = seeThrough ? FxLayers.orderedSeeThrough(e.getKey()) : FxLayers.ordered(e.getKey());
            List<Quad> quads = e.getValue();
            queue.submitCustom(matrices, layer, (entry, vc) -> {
                Matrix4f m = entry.getPositionMatrix();
                for (Quad q : quads) {
                    vc.vertex(m, q.x0(), q.y0(), 0).texture(q.u0(), q.v0()).color(q.color());
                    vc.vertex(m, q.x0(), q.y1(), 0).texture(q.u0(), q.v1()).color(q.color());
                    vc.vertex(m, q.x1(), q.y1(), 0).texture(q.u1(), q.v1()).color(q.color());
                    vc.vertex(m, q.x1(), q.y0(), 0).texture(q.u1(), q.v0()).color(q.color());
                }
            });
        }
    }

    // ------------------------------------------------------------------ textures

    /** The badge, the heart and the box: made once, at first use. */
    static final class Textures {
        static final int BADGE_W = 35, BADGE_H = 24;
        private static Identifier badge, heart, box;

        static Identifier badge() {
            if (badge == null) {
                badge = Identifier.of("aqua", "dynamic/nametag_badge");
                NativeImage out = new NativeImage(BADGE_W * 4, BADGE_H * 4, true);
                Identifier src = Identifier.of("aqua", "textures/font/nametag_media_badge.png");
                try (InputStream in = MinecraftClient.getInstance().getResourceManager().getResourceOrThrow(src).getInputStream();
                     NativeImage img = NativeImage.read(in)) {
                    // Pixel art: each pixel becomes a 4x4 block, so it stays crisp when drawn smaller or larger.
                    for (int y = 0; y < out.getHeight(); y++) {
                        for (int x = 0; x < out.getWidth(); x++) {
                            out.setColorArgb(x, y, img.getColorArgb(Math.min(img.getWidth() - 1, x / 4), Math.min(img.getHeight() - 1, y / 4)));
                        }
                    }
                } catch (Exception e) {
                    AquaClient.LOGGER.warn("Nametag badge image could not be read", e);
                }
                register(badge, out);
            }
            return badge;
        }

        /** A smooth heart (white; tinted pink or dark when drawn). */
        static Identifier heart() {
            if (heart == null) {
                heart = Identifier.of("aqua", "dynamic/nametag_heart");
                int n = 64;
                NativeImage img = new NativeImage(n, n, true);
                for (int y = 0; y < n; y++) {
                    for (int x = 0; x < n; x++) {
                        int inside = 0;
                        for (int sy = 0; sy < 4; sy++) {
                            for (int sx = 0; sx < 4; sx++) {
                                // Heart curve (x²+y²-1)³ - x²y³ <= 0, scaled into the square.
                                double px = ((x + (sx + 0.5) / 4.0) / n - 0.5) * 2.5;
                                double py = -((y + (sy + 0.5) / 4.0) / n - 0.47) * 2.6;
                                double q = px * px + py * py - 1;
                                if (q * q * q - px * px * py * py * py <= 0) {
                                    inside++;
                                }
                            }
                        }
                        img.setColorArgb(x, y, (Math.round(inside / 16f * 255) << 24) | 0xFFFFFF);
                    }
                }
                register(heart, img);
            }
            return heart;
        }

        /** A white rounded square for the box behind the tag. */
        static Identifier box() {
            if (box == null) {
                box = Identifier.of("aqua", "dynamic/nametag_box");
                int n = 32;
                float r = 14f;
                NativeImage img = new NativeImage(n, n, true);
                for (int y = 0; y < n; y++) {
                    for (int x = 0; x < n; x++) {
                        float dx = Math.max(0, Math.max(r - (x + 0.5f), (x + 0.5f) - (n - r)));
                        float dy = Math.max(0, Math.max(r - (y + 0.5f), (y + 0.5f) - (n - r)));
                        float d = (float) Math.sqrt(dx * dx + dy * dy) - r;
                        float alpha = Math.max(0f, Math.min(1f, 0.5f - d));
                        img.setColorArgb(x, y, (Math.round(alpha * 255) << 24) | 0xFFFFFF);
                    }
                }
                register(box, img);
            }
            return box;
        }

        static void register(Identifier id, NativeImage img) {
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(id::toString, img));
        }
    }

    /**
     * Rounded head icons: the 8x8 face with the hat layer on top, scaled up, with soft rounded corners
     * and a thin dark rim. Made once per skin, on the game thread.
     */
    public static final class HeadIcons {
        private static final Map<Identifier, Identifier> ICONS = new HashMap<>();
        private static final Map<Identifier, Identifier> ROUND = new HashMap<>();
        private static final Map<Identifier, Integer> TRIES = new HashMap<>();
        private static final Map<Identifier, Integer> ROUND_TRIES = new HashMap<>();
        private static int serial;

        /** The rounded-square head used on name tags. */
        @Nullable
        public static Identifier icon(Identifier skin) {
            return make(skin, false);
        }

        /** A round head (a circle with a thin rim), used for the menu's profile avatar. */
        @Nullable
        public static Identifier round(Identifier skin) {
            return make(skin, true);
        }

        @Nullable
        private static Identifier make(Identifier skin, boolean circle) {
            Map<Identifier, Identifier> cache = circle ? ROUND : ICONS;
            Map<Identifier, Integer> tries = circle ? ROUND_TRIES : TRIES;
            Identifier done = cache.get(skin);
            if (done != null || tries.getOrDefault(skin, 0) >= 3) {
                return done;
            }
            tries.merge(skin, 1, Integer::sum);
            NativeImage src = null;
            boolean own = false;
            try {
                AbstractTexture t = MinecraftClient.getInstance().getTextureManager().getTexture(skin);
                if (t instanceof NativeImageBackedTexture n && n.getImage() != null) {
                    src = n.getImage();
                } else {
                    var res = MinecraftClient.getInstance().getResourceManager().getResource(skin);
                    if (res.isPresent()) {
                        try (InputStream in = res.get().getInputStream()) {
                            src = NativeImage.read(in);
                            own = true;
                        }
                    }
                }
                if (src == null || src.getWidth() < 64 || src.getHeight() < 32) {
                    return null;
                }
                int scale = src.getWidth() / 64;
                int size = 80, rim = circle ? 3 : 4, cell = circle ? 74 / 8 : 9;
                float outerR = circle ? size / 2f : 15f, innerR = circle ? size / 2f - rim : 11f;
                NativeImage out = new NativeImage(size, size, true);
                for (int y = 0; y < size; y++) {
                    for (int x = 0; x < size; x++) {
                        float outer = cover(x, y, 0, size, outerR);
                        if (outer <= 0f) {
                            out.setColorArgb(x, y, 0);
                            continue;
                        }
                        float inner = cover(x, y, rim, size - rim, innerR);
                        int face = 0xFF000000;
                        if (inner > 0f) {
                            int tx = Math.min(7, (x - rim) / cell), ty = Math.min(7, (y - rim) / cell);
                            int base = src.getColorArgb((8 + tx) * scale, (8 + ty) * scale) | 0xFF000000;
                            int hat = src.getHeight() >= 64 * scale || src.getHeight() == src.getWidth()
                                    ? src.getColorArgb((40 + tx) * scale, (8 + ty) * scale) : 0;
                            face = (hat >>> 24) > 0 ? Colors.lerp(base, hat | 0xFF000000, (hat >>> 24) / 255f) : base;
                        }
                        int rimColor = 0xFF14161A;
                        int c = Colors.lerp(rimColor, face, inner);
                        out.setColorArgb(x, y, (Math.round(outer * 235) << 24) | (c & 0xFFFFFF));
                    }
                }
                Identifier id = Identifier.of("aqua", "dynamic/" + (circle ? "round_head_" : "nametag_head_") + (serial++));
                Textures.register(id, out);
                cache.put(skin, id);
                return id;
            } catch (Exception e) {
                AquaClient.LOGGER.debug("Head icon for {} not ready: {}", skin, e.toString());
                return null;
            } finally {
                if (own && src != null) {
                    src.close();
                }
            }
        }

        /** How much of pixel (x, y) lies inside a rounded square from lo to hi with corner radius r (0..1). */
        private static float cover(int x, int y, int lo, int hi, float r) {
            float px = x + 0.5f, py = y + 0.5f;
            float dx = Math.max(0, Math.max(lo + r - px, px - (hi - r)));
            float dy = Math.max(0, Math.max(lo + r - py, py - (hi - r)));
            if (px < lo || px > hi || py < lo || py > hi) {
                return 0f;
            }
            float d = (float) Math.sqrt(dx * dx + dy * dy) - r;
            return Math.max(0f, Math.min(1f, 0.5f - d));
        }
    }
}
