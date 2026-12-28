package dev.aqua.client.gui.home;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.render.AquaPipelines;
import dev.aqua.client.render.TexQuadState;
import dev.aqua.client.season.Seasons;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.texture.TextureSetup;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.lwjgl.system.MemoryStack;

import java.time.LocalTime;
import java.util.OptionalInt;

/**
 * The wallpapers behind the title screen and Minecraft's own menus outside a world. The four modern
 * ones are formulas in {@code wallpaper.fsh}, painted into a texture of their own: at most 1080 rows
 * and thirty times a second (they move slowly, more would not be seen), so the screen itself only
 * draws one textured quad. Colours follow the time of day on this computer unless a light is chosen.
 */
public final class Wallpaper {
    public enum Picture implements EnumSetting.Displayable {
        FLOW("Flow"), DUNES("Dunes"), SILK("Silk"), AURORA("Aurora"), NIGHT("Night landscape"), PANORAMA("Minecraft panorama"), FLAT("Plain dark"), WORLD("Living world");
        final String label;

        Picture(String l) {
            label = l;
        }

        public String displayName() {
            return label;
        }

        /** Painted by the wallpaper shader. */
        public boolean painted() {
            return ordinal() <= AURORA.ordinal();
        }
    }

    public enum Light implements EnumSetting.Displayable {
        AUTO("By the time of day"), DAY("Day"), DUSK("Dusk"), NIGHT("Night");
        final String label;

        Light(String l) {
            label = l;
        }

        public String displayName() {
            return label;
        }
    }

    // Eight colours per picture for day, dusk and night. 0-1 sky, 2-4 middle, 5-6 near the front, 7 light.
    private static final int[][][] COLORS = {
            {{0x2E8BFF, 0x8FD0FF, 0x3FA0FF, 0xFF9FC2, 0xFF7A6B, 0x6A5BFF, 0x2B49E0, 0xFFE6C8},
                    {0x2A1F6B, 0xD9668C, 0x7A3FC8, 0xFF7E6E, 0xFF5E8A, 0x5A3BD6, 0x2A1C8C, 0xFFC08A},
                    {0x071233, 0x1A3C8A, 0x1F57C9, 0x3A8BE8, 0x6A4BD0, 0x2A3FB4, 0x0E1C5E, 0x7FB4FF}},
            {{0x3F8FE0, 0xCFE6F7, 0xE9C9A4, 0xF0CFA0, 0xEDC08A, 0xE9B77C, 0xA8704A, 0xFFF1D0},
                    {0x2B2A6E, 0xF2A287, 0xC98A8E, 0xE08F72, 0xD97C60, 0xD2714F, 0x5A2B4E, 0xFFC27A},
                    {0x060C24, 0x2A3B72, 0x43538C, 0x3C4A80, 0x34437A, 0x3B4C88, 0x0E1636, 0xBFD2FF}},
            {{0x0A66D8, 0x1E9BEA, 0x49C3F2, 0x7AE0E8, 0xB9EFFF, 0x5FA8FF, 0x0B4FB0, 0xFFFFFF},
                    {0x3A1668, 0x7A2B9A, 0xD94F8F, 0xF27E7A, 0xFFC08A, 0xB05FE0, 0x34125E, 0xFFE2C0},
                    {0x030B22, 0x0B2A66, 0x0F52B8, 0x1B7FE0, 0x39B6E8, 0x3E54D8, 0x06143C, 0x9FD8FF}},
            {{0x1B3A6B, 0x7FA6C8, 0x3FD6A8, 0x58C8E8, 0x8E9CFF, 0xC9DDF0, 0x4C6E93, 0xFFFFFF},
                    {0x1A1A4E, 0xB0648C, 0x38D6A0, 0x5EB8F0, 0xC070E8, 0x8C86C0, 0x2E2A5C, 0xFFC8A0},
                    {0x020617, 0x0B2440, 0x27E29A, 0x3CC4E8, 0x9A6BFF, 0x4C7CA8, 0x081A30, 0xCFE8FF}}};
    /** The walking line per picture: height, amplitude, frequency, speed (fractions of the screen height, radians). */
    private static final float[][] GROUND = {{0.735f, 0.016f, 1.9f, 0.05f}, {0.735f, 0.020f, 1.7f, 0.012f},
            {0.735f, 0.018f, 2.1f, 0.05f}, {0.735f, 0.010f, 2.3f, 0.03f}};

    private static final int UBO_SIZE = 176;
    private static final long INTERVAL = 33_000_000L;
    private static final int THUMB_W = 192, THUMB_H = 108;
    private static final long START = System.nanoTime();

    private static final class Canvas {
        @Nullable SimpleFramebuffer fb;
        @Nullable TextureSetup setup;
        long at;
        String key = "";
    }

    private static final Canvas MAIN = new Canvas();
    private static final Canvas[] THUMBS = {new Canvas(), new Canvas(), new Canvas(), new Canvas()};
    @Nullable private static GpuBuffer ubo;
    private static boolean broken;
    private static long paints;
    private static float seconds;

    private Wallpaper() {}

    public static Picture picture() {
        Picture p = Aqua.ui() != null ? Aqua.ui().titleWallpaper.get() : Picture.WORLD;
        if (p == Picture.WORLD && TitleWorld.broken()) {
            p = Picture.FLOW;
        }
        return p.painted() && broken ? Picture.FLAT : p;
    }

    /** How often a wallpaper was painted (used by the in-game tests). */
    public static long paints() {
        return paints;
    }

    private static float now() {
        // Long sessions stay precise: the pictures repeat nothing visible within three hours.
        return Motion.reduced() ? 20f : (float) ((System.nanoTime() - START) / 1.0e9 % 10800.0) + 20f;
    }

    /**
     * How much of the day, dusk and night colours to use at this hour (0..24): day from 8 to 17,
     * night from 21 to 5, warm light in between.
     */
    public static float[] mix(Light light, float hour) {
        switch (light) {
            case DAY -> {
                return new float[]{1f, 0f, 0f};
            }
            case DUSK -> {
                return new float[]{0f, 1f, 0f};
            }
            case NIGHT -> {
                return new float[]{0f, 0f, 1f};
            }
            default -> {
            }
        }
        float day = Math.min(ramp(hour, 6.8f, 8.2f), 1f - ramp(hour, 16.8f, 18.4f));
        float night = Math.max(1f - ramp(hour, 5.2f, 6.6f), ramp(hour, 19.4f, 21f));
        return new float[]{day, Math.max(0f, 1f - day - night), night};
    }

    private static float ramp(float v, float a, float b) {
        float t = Math.max(0f, Math.min(1f, (v - a) / (b - a)));
        return t * t * (3f - 2f * t);
    }

    private static float hour() {
        LocalTime t = LocalTime.now();
        return t.getHour() + t.getMinute() / 60f;
    }

    /** 0 in bright daylight, 1 at night: how dark the picture is (for shadows and text). */
    public static float darkness() {
        Picture p = picture();
        if (!p.painted() && p != Picture.WORLD) {
            return 1f;
        }
        float[] m = mix(Aqua.ui().titleLight.get(), hour());
        return m[2] + m[1] * 0.45f;
    }

    /**
     * Height of the ground at {@code x} (both as fractions of the screen height), or -1 when the
     * picture has none to walk on. The same line as {@code groundLine} in the shader.
     */
    public static float groundY(float x, float parX) {
        Picture p = picture();
        if (p == Picture.NIGHT) {
            return Night.HORIZON + 0.135f;
        }
        if (!p.painted()) {
            return -1f;
        }
        float[] g = GROUND[p.ordinal()];
        float at = x + parX * 0.03f;
        return (float) (g[0] + g[1] * Math.sin(at * g[2] + seconds * g[3]) + g[1] * 0.45 * Math.sin(at * g[2] * 1.9 - seconds * g[3] * 0.6 + 1.7));
    }

    /** Fills a screen of this size (GUI units, untransformed) with the chosen picture. False: draw the panorama yourself. */
    public static boolean draw(DrawContext ctx, int w, int h, float parX, float parY) {
        Picture p = picture();
        switch (p) {
            case PANORAMA -> {
                return false;
            }
            case FLAT -> ctx.fillGradient(0, 0, w, h, 0xFF17191E, 0xFF0B0C0F);
            case WORLD -> {
                int[] size = size(w, h);
                TextureSetup t = TitleWorld.paint(TitleWorld.place(), size[0], size[1], mix(Aqua.ui().titleLight.get(), hour()), parX, parY, loading());
                if (t == null) {
                    ctx.fillGradient(0, 0, w, h, 0xFF10122B, 0xFF0B0C16);
                } else {
                    picture(ctx, t, w, h);
                }
            }
            case NIGHT -> {
                float t = now();
                Night.draw(ctx, w, h, parX, parY, t, 1f);
                Night.dust(ctx, w, h, parX, parY, t, 1f);
                Night.vignette(ctx, w, h, 0.7f);
            }
            default -> {
                int[] size = size(w, h);
                if (!paint(MAIN, p, size[0], size[1], parX, parY, false) || MAIN.setup == null) {
                    ctx.fillGradient(0, 0, w, h, 0xFF17191E, 0xFF0B0C0F);
                    return true;
                }
                picture(ctx, MAIN.setup, w, h);
            }
        }
        return true;
    }

    /** Pixels to paint: the window's, at most 1080 rows. */
    private static int[] size(int w, int h) {
        int ph = Math.max(180, Math.min(1080, MinecraftClient.getInstance().getWindow().getFramebufferHeight()));
        int pw = Math.max(180, Math.round(ph * (w / (float) Math.max(1, h))));
        if (pw > 2560) {
            ph = Math.round(ph * 2560f / pw);
            pw = 2560;
        }
        return new int[]{pw, ph};
    }

    private static void picture(DrawContext ctx, TextureSetup t, int w, int h) {
        // The texture's first row is the bottom of the picture.
        ctx.state.addSimpleElement(TexQuadState.of(RenderPipelines.GUI_TEXTURED, t, new Matrix3x2f(ctx.getMatrices()),
                0, 0, w, h, 0f, 1f, 1f, 0f, 0xFFFFFFFF, ctx.scissorStack.peekLast()));
    }

    /** A small still picture of a wallpaper (for the picker), or null when it is not a painted one. */
    @Nullable
    public static TextureSetup thumbnail(Picture p) {
        if (p == Picture.WORLD) {
            return TitleWorld.last();
        }
        if (!p.painted() || broken) {
            return null;
        }
        Canvas c = THUMBS[p.ordinal()];
        paint(c, p, THUMB_W, THUMB_H, 0f, 0f, true);
        return c.setup;
    }

    /** While a world loads the picture stands still: everything the computer has goes into loading. */
    private static boolean loading() {
        return MinecraftClient.getInstance().currentScreen instanceof net.minecraft.client.gui.screen.world.LevelLoadingScreen;
    }

    private static boolean paint(Canvas c, Picture p, int pw, int ph, float parX, float parY, boolean still) {
        if (broken) {
            return false;
        }
        try {
            float snow = Seasons.snowOnGround();
            Light light = Aqua.ui().titleLight.get();
            float[] mix = mix(light, hour());
            // Quantised: a change of light or parallax repaints at once, everything else waits its turn.
            String key = p + "|" + pw + "x" + ph + "|" + light + "|" + Math.round(mix[0] * 400) + "|" + Math.round(mix[2] * 400) + "|"
                    + Math.round(snow * 100) + (still ? "" : "|" + Math.round(parX * 2000) + "|" + Math.round(parY * 2000));
            long now = System.nanoTime();
            boolean same = key.equals(c.key);
            if (same && c.fb != null && (still || Motion.reduced() || now - c.at < INTERVAL || loading())) {
                return true;
            }
            if (c.fb == null) {
                c.fb = new SimpleFramebuffer("Aqua wallpaper", pw, ph, false);
            } else if (c.fb.textureWidth != pw || c.fb.textureHeight != ph) {
                c.fb.resize(pw, ph);
                c.setup = null;
            }
            if (c.setup == null) {
                c.setup = TextureSetup.of(c.fb.getColorAttachmentView(), RenderSystem.getSamplerCache()
                        .get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false));
            }
            float t = still ? 20f : now();
            if (!still) {
                seconds = t;
            }
            if (ubo == null) {
                ubo = RenderSystem.getDevice().createBuffer(() -> "Aqua wallpaper UBO", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, UBO_SIZE);
            }
            CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
            float[] g = GROUND[p.ordinal()];
            try (MemoryStack stack = MemoryStack.stackPush()) {
                Std140Builder b = Std140Builder.onStack(stack, UBO_SIZE)
                        .putVec4(t, pw / (float) ph, p.ordinal(), mix[2] + mix[1] * 0.25f)
                        .putVec4(parX, parY, snow, 0f)
                        .putVec4(g[0], g[1], g[2], g[3]);
                for (int i = 0; i < 8; i++) {
                    float cr = 0, cg = 0, cb = 0;
                    for (int k = 0; k < 3; k++) {
                        int col = COLORS[p.ordinal()][k][i];
                        cr += mix[k] * ((col >> 16) & 0xFF) / 255f;
                        cg += mix[k] * ((col >> 8) & 0xFF) / 255f;
                        cb += mix[k] * (col & 0xFF) / 255f;
                    }
                    b.putVec4(cr, cg, cb, 1f);
                }
                enc.writeToBuffer(ubo.slice(), b.get());
            }
            try (RenderPass pass = enc.createRenderPass(() -> "Aqua wallpaper", c.fb.getColorAttachmentView(), OptionalInt.empty())) {
                pass.setPipeline(AquaPipelines.WALLPAPER);
                pass.setUniform("AquaWallpaper", ubo);
                pass.draw(0, 3);
            }
            c.key = key;
            c.at = now;
            paints++;
            return true;
        } catch (Throwable t) {
            broken = true;
            Problems.report("The wallpaper could not be painted; using a plain background", t);
            return false;
        }
    }
}
