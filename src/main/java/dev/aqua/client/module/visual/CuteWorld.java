package dev.aqua.client.module.visual;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Cute World: sparkling eyes, rosy cheeks and little smiles on mobs (and players, if you like), hearts
 * that float up from them now and then, and a soft pastel light over everything. Your view only.
 * Faces are drawn by {@link dev.aqua.client.cosmetic.CuteFaceFeature}; the pastel light by WorldFx.
 */
public final class CuteWorld extends Module implements WorldEffect {
    public enum Expression implements EnumSetting.Displayable {
        SPARKLE("Sparkle"), HAPPY("Happy"), SLEEPY("Sleepy"), WINK("Wink");
        private final String label;

        Expression(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    public enum Scenery implements EnumSetting.Displayable {
        OFF("Off"), SAKURA("Sakura"), LAVENDER("Lavender"), PEACH("Peach");
        private final String label;

        Scenery(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    private final EnumSetting<Expression> expression = add(new EnumSetting<>("expression", "Expression", Expression.SPARKLE));
    private final BoolSetting mobs = add(new BoolSetting("mobs", "Mob faces", true));
    private final BoolSetting players = add(new BoolSetting("players", "Player faces", true).describe("You and other players too"));
    private final BoolSetting cheeks = add(new BoolSetting("cheeks", "Rosy cheeks", true));
    private final BoolSetting hearts = add(new BoolSetting("hearts", "Floating hearts", true));
    private final EnumSetting<Scenery> scenery = add(new EnumSetting<>("scenery", "Pastel scenery", Scenery.SAKURA)
            .describe("A soft pastel light over the whole world"));
    private final NumberSetting pastel = add(new NumberSetting("pastel", "Pastel strength", 0.45, 0.1, 1.0, 0.05)
            .visibleWhen(() -> !scenery.is(Scenery.OFF)));

    public static final Identifier FACES = Identifier.of("aqua", "dynamic/cute_faces");
    private static boolean painted;

    public CuteWorld() {
        super("cute_world", "Cute World", "Sparkling eyes, rosy cheeks and a world full of little smiles.", Category.RENDER, false,
                "cute", "kawaii", "faces", "eyes", "anime", "hearts", "pastel", "sakura");
    }

    public boolean faceOn(boolean player) {
        if (!isEnabled()) {
            return false;
        }
        return player ? players.on() : mobs.on();
    }

    public Expression expression() {
        return expression.get();
    }

    public boolean cheeks() {
        return cheeks.on();
    }

    /** Pastel tint for WorldFx: rgb and strength (0 when off). */
    public float[] pastel() {
        int c = switch (scenery.get()) {
            case OFF -> 0;
            case SAKURA -> 0xFFFFC4DC;
            case LAVENDER -> 0xFFD9C8FF;
            case PEACH -> 0xFFFFD6BE;
        };
        if (c == 0 || !isEnabled()) {
            return new float[]{0, 0, 0, 0};
        }
        return new float[]{((c >> 16) & 0xFF) / 255f, ((c >> 8) & 0xFF) / 255f, (c & 0xFF) / 255f, pastel.f()};
    }

    // ------------------------------------------------------------------ hearts

    private record Heart(Vec3d at, long start, float size, float sway) {}

    private final List<Heart> live = new ArrayList<>();
    private final Random random = new Random();
    private long nextHeart;

    @Override
    public void onTick() {
        if (!hearts.on() || mc.world == null || mc.player == null) {
            live.clear();
            return;
        }
        long now = System.currentTimeMillis();
        if (now >= nextHeart) {
            nextHeart = now + 700 + random.nextInt(1600);
            List<LivingEntity> near = mc.world.getEntitiesByClass(LivingEntity.class, new Box(mc.player.getBlockPos()).expand(14),
                    e -> e != mc.player && e.isAlive() && !e.isInvisible() && (mobs.on() || e instanceof net.minecraft.entity.player.PlayerEntity));
            if (!near.isEmpty() && live.size() < 12) {
                LivingEntity e = near.get(random.nextInt(near.size()));
                live.add(new Heart(new Vec3d(e.getX() + (random.nextDouble() - 0.5) * 0.4, e.getY() + e.getHeight() + 0.25,
                        e.getZ() + (random.nextDouble() - 0.5) * 0.4), now, 0.18f + random.nextFloat() * 0.14f, random.nextFloat() * 6f));
            }
        }
    }

    @Override
    public Phase phase() {
        return Phase.WORLD;
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        if (live.isEmpty()) {
            return;
        }
        ensurePainted();
        VertexConsumer vc = vcp.getBuffer(FxLayers.textured(FACES));
        Matrix4f m = fx.matrices.peek().getPositionMatrix();
        long now = System.currentTimeMillis();
        Iterator<Heart> it = live.iterator();
        while (it.hasNext()) {
            Heart h = it.next();
            float t = (now - h.start()) / 2200f;
            if (t >= 1f) {
                it.remove();
                continue;
            }
            float a = t < 0.15f ? t / 0.15f : 1f - Math.max(0f, (t - 0.6f) / 0.4f);
            float pop = t < 0.15f ? 0.6f + 0.4f * (t / 0.15f) : 1f;
            double x = h.at().x + Math.sin(t * 5 + h.sway()) * 0.12, y = h.at().y + t * 1.1, z = h.at().z;
            float s = h.size() * pop;
            float px = (float) (x - fx.cam.x), py = (float) (y - fx.cam.y), pz = (float) (z - fx.cam.z);
            float rx = fx.right.x * s, ry = fx.right.y * s, rz = fx.right.z * s;
            float ux = fx.up.x * s, uy = fx.up.y * s, uz = fx.up.z * s;
            int col = Colors.fade(0xFFFFFFFF, a);
            // The heart is the fifth cell of the face atlas.
            float u0 = 4f / CELLS, u1 = 5f / CELLS;
            vc.vertex(m, px - rx - ux, py - ry - uy, pz - rz - uz).texture(u0, 1).color(col);
            vc.vertex(m, px + rx - ux, py + ry - uy, pz + rz - uz).texture(u1, 1).color(col);
            vc.vertex(m, px + rx + ux, py + ry + uy, pz + rz + uz).texture(u1, 0).color(col);
            vc.vertex(m, px - rx + ux, py - ry + uy, pz - rz + uz).texture(u0, 0).color(col);
        }
    }

    // ------------------------------------------------------------------ painting

    private static final int S = 32;

    /** Paints the four faces, a heart, cheeks and a white cell into one 224x32 texture (once). */
    public static void ensurePainted() {
        if (painted) {
            return;
        }
        painted = true;
        NativeImage img = new NativeImage(S * CELLS, S, true);
        for (int i = 0; i < 4; i++) {
            Canvas c = new Canvas(img, i * S);
            switch (i) {
                case 0 -> {
                    c.sparkleEye(10, 17, false);
                    c.sparkleEye(22, 17, true);
                    c.smile();
                }
                case 1 -> {
                    c.closedEye(10, 18, true);
                    c.closedEye(22, 18, true);
                    c.openSmile();
                }
                case 2 -> {
                    c.closedEye(10, 18, false);
                    c.closedEye(22, 18, false);
                    c.tinyMouth();
                }
                default -> {
                    c.sparkleEye(10, 17, false);
                    c.closedEye(22, 18, true);
                    c.smile();
                }
            }
        }
        new Canvas(img, 4 * S).heart();
        Canvas cc = new Canvas(img, 5 * S);
        cc.cheek(6.5f, 23f);
        cc.cheek(25.5f, 23f);
        for (int y = 0; y < S; y++) {
            for (int x = 0; x < S; x++) {
                img.setColorArgb(6 * S + x, y, 0xFFFFFFFF);
            }
        }
        MinecraftClient.getInstance().getTextureManager().registerTexture(FACES, new NativeImageBackedTexture(() -> "aqua_cute_faces", img));
    }

    /** Cells of the face atlas: faces 0-3, heart 4, cheeks 5, white 6. */
    public static final int CELLS = 7;

    /** A tiny anti-aliased painter on one 32x32 cell. */
    private static final class Canvas {
        final NativeImage img;
        final int ox;

        Canvas(NativeImage img, int ox) {
            this.img = img;
            this.ox = ox;
        }

        void blend(int x, int y, int argb, float cover) {
            if (x < 0 || y < 0 || x >= S || y >= S || cover <= 0f) {
                return;
            }
            int dst = img.getColorArgb(ox + x, y);
            float sa = ((argb >>> 24) / 255f) * Math.min(1f, cover);
            float da = (dst >>> 24) / 255f;
            float oa = sa + da * (1 - sa);
            if (oa <= 0f) {
                return;
            }
            int r = Math.round((((argb >> 16) & 0xFF) * sa + ((dst >> 16) & 0xFF) * da * (1 - sa)) / oa);
            int g = Math.round((((argb >> 8) & 0xFF) * sa + ((dst >> 8) & 0xFF) * da * (1 - sa)) / oa);
            int b = Math.round(((argb & 0xFF) * sa + (dst & 0xFF) * da * (1 - sa)) / oa);
            img.setColorArgb(ox + x, y, (Math.round(oa * 255) << 24) | (r << 16) | (g << 8) | b);
        }

        void ellipse(float cx, float cy, float rx, float ry, int argb) {
            for (int y = (int) (cy - ry - 1); y <= cy + ry + 1; y++) {
                for (int x = (int) (cx - rx - 1); x <= cx + rx + 1; x++) {
                    float dx = (x + 0.5f - cx) / rx, dy = (y + 0.5f - cy) / ry;
                    float d = (float) Math.sqrt(dx * dx + dy * dy);
                    blend(x, y, argb, (1f - d) * Math.min(rx, ry) + 0.5f);
                }
            }
        }

        void line(float x0, float y0, float x1, float y1, float w, int argb) {
            int minX = (int) Math.floor(Math.min(x0, x1) - w), maxX = (int) Math.ceil(Math.max(x0, x1) + w);
            int minY = (int) Math.floor(Math.min(y0, y1) - w), maxY = (int) Math.ceil(Math.max(y0, y1) + w);
            float dx = x1 - x0, dy = y1 - y0, len2 = dx * dx + dy * dy;
            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) {
                    float px = x + 0.5f, py = y + 0.5f;
                    float t = len2 == 0 ? 0 : Math.max(0, Math.min(1, ((px - x0) * dx + (py - y0) * dy) / len2));
                    float qx = x0 + dx * t - px, qy = y0 + dy * t - py;
                    float d = (float) Math.sqrt(qx * qx + qy * qy);
                    blend(x, y, argb, w / 2f - d + 0.5f);
                }
            }
        }

        void sparkleEye(float cx, float cy, boolean right) {
            ellipse(cx, cy, 3.6f, 4.6f, 0xFF1C1230);
            // Iris: a violet glow in the lower half.
            ellipse(cx, cy + 1.6f, 2.6f, 2.4f, 0xFF6C45D8);
            ellipse(cx, cy + 2.2f, 1.6f, 1.3f, 0xFFB79CFF);
            ellipse(cx - 1.3f, cy - 1.8f, 1.35f, 1.35f, 0xFFFFFFFF);
            ellipse(cx + 1.4f, cy + 1.2f, 0.65f, 0.65f, 0xFFFFFFFF);
            // Lashes, flicked outwards.
            float s = right ? 1 : -1;
            line(cx - 3.2f, cy - 4.2f, cx + 3.2f, cy - 4.2f, 1.2f, 0xFF1C1230);
            line(cx + s * 3.2f, cy - 4.2f, cx + s * 4.6f, cy - 5.6f, 1.0f, 0xFF1C1230);
        }

        void closedEye(float cx, float cy, boolean happy) {
            if (happy) {
                // ^ shaped
                line(cx - 3.4f, cy + 1.2f, cx, cy - 2.2f, 1.5f, 0xFF1C1230);
                line(cx, cy - 2.2f, cx + 3.4f, cy + 1.2f, 1.5f, 0xFF1C1230);
            } else {
                // a soft sleepy curve with lashes
                line(cx - 3.4f, cy - 0.6f, cx - 1.2f, cy + 0.9f, 1.4f, 0xFF1C1230);
                line(cx - 1.2f, cy + 0.9f, cx + 1.2f, cy + 0.9f, 1.4f, 0xFF1C1230);
                line(cx + 1.2f, cy + 0.9f, cx + 3.4f, cy - 0.6f, 1.4f, 0xFF1C1230);
                for (float k = -2f; k <= 2.01f; k += 2f) {
                    line(cx + k, cy + 1.4f, cx + k * 1.15f, cy + 2.6f, 0.9f, 0xFF1C1230);
                }
            }
        }

        void smile() {
            // A small "w"
            line(13.2f, 24.2f, 14.8f, 25.8f, 1.2f, 0xFF2A1830);
            line(14.8f, 25.8f, 16f, 24.6f, 1.2f, 0xFF2A1830);
            line(16f, 24.6f, 17.2f, 25.8f, 1.2f, 0xFF2A1830);
            line(17.2f, 25.8f, 18.8f, 24.2f, 1.2f, 0xFF2A1830);
        }

        void openSmile() {
            ellipse(16f, 25f, 3f, 2.2f, 0xFF3A1626);
            ellipse(16f, 26.2f, 1.8f, 1.0f, 0xFFFF7A9C);
            line(12.8f, 23.6f, 19.2f, 23.6f, 1.1f, 0xFF3A1626);
        }

        void tinyMouth() {
            ellipse(16f, 25.2f, 1.2f, 1.3f, 0xFF3A1626);
        }

        void cheek(float cx, float cy) {
            ellipse(cx, cy, 3.3f, 1.7f, 0xB0FF7FA8);
            line(cx - 1.6f, cy + 0.6f, cx - 0.8f, cy - 0.6f, 0.7f, 0x80FFFFFF);
            line(cx + 0.2f, cy + 0.6f, cx + 1.0f, cy - 0.6f, 0.7f, 0x80FFFFFF);
        }

        void heart() {
            // A chunky pixel heart (as the game's own), with a highlight.
            String[] rows = {
                    "..XXX...XXX..",
                    ".XXXXX.XXXXX.",
                    "XXWWXXXXXXXXX",
                    "XXWXXXXXXXXXX",
                    "XXXXXXXXXXXXX",
                    ".XXXXXXXXXXX.",
                    "..XXXXXXXXX..",
                    "...XXXXXXX...",
                    "....XXXXX....",
                    ".....XXX.....",
                    "......X......"};
            int px = 2;
            int x0 = (S - rows[0].length() * px) / 2, y0 = (S - rows.length * px) / 2;
            for (int r = 0; r < rows.length; r++) {
                for (int c = 0; c < rows[r].length(); c++) {
                    char ch = rows[r].charAt(c);
                    int col = ch == 'X' ? 0xFFE8314F : ch == 'W' ? 0xFFFFB3C0 : 0;
                    if (col != 0) {
                        for (int yy = 0; yy < px; yy++) {
                            for (int xx = 0; xx < px; xx++) {
                                blend(x0 + c * px + xx, y0 + r * px + yy, col, 1f);
                            }
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ face colours

    private static final Map<String, Integer> FACE_COLOUR = new HashMap<>();

    public static void forgetFaces() {
        FACE_COLOUR.clear();
    }

    /**
     * The most common colour of a region of an entity texture (its skin, under the eyes and mouth), or 0
     * if the texture cannot be read (a dynamic player skin, for instance).
     */
    public static int faceColour(Identifier texture, float u0, float v0, float u1, float v1) {
        String key = texture + "|" + u0 + "," + v0 + "," + u1 + "," + v1;
        Integer known = FACE_COLOUR.get(key);
        if (known != null) {
            return known;
        }
        int colour = 0;
        try {
            var res = MinecraftClient.getInstance().getResourceManager().getResource(texture);
            if (res.isPresent()) {
                try (InputStream in = res.get().getInputStream(); NativeImage img = NativeImage.read(in)) {
                    colour = mode(img, u0, v0, u1, v1);
                }
            } else if (MinecraftClient.getInstance().getTextureManager().getTexture(texture) instanceof NativeImageBackedTexture t
                    && t.getImage() != null) {
                colour = mode(t.getImage(), u0, v0, u1, v1);
            }
        } catch (Exception ignored) {
            colour = 0;
        }
        FACE_COLOUR.put(key, colour);
        return colour;
    }

    private static int mode(NativeImage img, float u0, float v0, float u1, float v1) {
        int x0 = (int) Math.floor(Math.min(u0, u1) * img.getWidth()), x1 = (int) Math.ceil(Math.max(u0, u1) * img.getWidth());
        int y0 = (int) Math.floor(Math.min(v0, v1) * img.getHeight()), y1 = (int) Math.ceil(Math.max(v0, v1) * img.getHeight());
        // Skip the top third (hair, helmets) and count coarse colour buckets.
        y0 = y0 + (y1 - y0) / 3;
        Map<Integer, int[]> buckets = new HashMap<>();
        for (int y = Math.max(0, y0); y < Math.min(img.getHeight(), y1); y++) {
            for (int x = Math.max(0, x0); x < Math.min(img.getWidth(), x1); x++) {
                int c = img.getColorArgb(x, y);
                if ((c >>> 24) < 200) {
                    continue;
                }
                // Leave out eyes, mouths and shadows: the fill should be the skin.
                int lum = (((c >> 16) & 0xFF) * 3 + ((c >> 8) & 0xFF) * 6 + (c & 0xFF)) / 10;
                if (lum < 40) {
                    continue;
                }
                int key = ((c >> 20) & 0xF) << 8 | ((c >> 12) & 0xF) << 4 | ((c >> 4) & 0xF);
                int[] b = buckets.computeIfAbsent(key, k -> new int[4]);
                b[0]++;
                b[1] += (c >> 16) & 0xFF;
                b[2] += (c >> 8) & 0xFF;
                b[3] += c & 0xFF;
            }
        }
        int[] best = null;
        for (int[] b : buckets.values()) {
            if (best == null || b[0] > best[0]) {
                best = b;
            }
        }
        if (best == null || best[0] == 0) {
            return 0;
        }
        return 0xFF000000 | (best[1] / best[0]) << 16 | (best[2] / best[0]) << 8 | (best[3] / best[0]);
    }

}
