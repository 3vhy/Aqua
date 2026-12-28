package dev.aqua.client.gui.home;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.render.AquaPipelines;
import dev.aqua.client.season.Seasons;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.texture.SpriteAtlasTexture;
import net.minecraft.client.texture.TextureSetup;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * A living block world behind the title screen, seen from a slowly turning camera. The blocks are built
 * once in the background ({@link TitleTerrain}) and stay on the graphics card; every frame is two draws
 * into a texture of its own: the sky (a formula) and the mesh. Nothing here needs a world.
 */
public final class TitleWorld {
    public enum Place implements EnumSetting.Displayable {
        CHERRY("Cherry lake"), PINES("Pine lake"), MEADOW("Birch meadow"), WINTER("Frozen lake");
        final String label;

        Place(String l) {
            label = l;
        }

        public String displayName() {
            return label;
        }
    }

    /** Eye height over the ground and half the vertical field of view. */
    private static final float EYE = 4.4f, HALF = (float) Math.toRadians(30.5);
    /** Towards the moon in the sky, and where the light on the blocks comes from: more from the side, which shows their shape. */
    private static final Vector3f MOON = new Vector3f(0.30f, 0.62f, -0.72f).normalize(), LIGHT = new Vector3f(0.56f, 0.70f, 0.24f).normalize();
    private static final long INTERVAL = 11_000_000L;
    private static final long START = System.nanoTime();

    @Nullable private static SimpleFramebuffer fb;
    @Nullable private static TextureSetup setup;
    @Nullable private static GpuBuffer buffer;
    private static int quads;
    @Nullable private static Place shown;
    @Nullable private static volatile Place building;
    @Nullable private static volatile TitleTerrain.Built built;
    private static boolean broken;
    private static long painted;
    private static long paints;
    private static float reveal;
    private static float yaw, pitch, aspect = 16f / 9f;
    private static String key = "";
    private static long introAt;

    private TitleWorld() {}

    public static boolean broken() {
        return broken;
    }

    /** How often it was painted, whether the blocks are there, and how many faces (used by the in-game tests). */
    public static long paints() {
        return paints;
    }

    public static boolean ready() {
        return buffer != null && building == null && shown == place();
    }

    public static int quads() {
        return quads;
    }

    /** How far the blocks have risen into place, 0..1. */
    public static float reveal() {
        return reveal;
    }

    /** The camera starts in the sky again and sinks to the lake. */
    public static void intro() {
        introAt = System.nanoTime();
    }

    private static boolean picked;

    /** The place on show: the chosen one, or the frozen lake while a season with snow is switched on. */
    public static Place place() {
        if (!picked && (Seasons.snowOnGround() > 0.5f || dev.aqua.client.season.WinterMenu.on())) {
            return Place.WINTER;
        }
        return Aqua.ui().titlePlace.get();
    }

    public static void pick(Place p) {
        picked = true;
        Aqua.ui().titlePlace.set(p);
    }

    /** On to the next place. */
    public static void next() {
        Place[] all = Place.values();
        pick(all[(place().ordinal() + 1) % all.length]);
    }

    /** Blocks come from the loaded resource packs, so a reload builds the world again. */
    public static void rebuild() {
        shown = null;
    }

    private static float seconds() {
        return Motion.reduced() ? 24f : (float) ((System.nanoTime() - START) / 1.0e9 % 7200.0) + 24f;
    }

    // ------------------------------------------------------------------ where things are on the screen

    /** Height on the screen (fraction from the top) of the ground {@code away} blocks in front of the viewer. */
    public static float groundAt(float away) {
        return screenY(-EYE, away);
    }

    private static float screenY(float up, float away) {
        float cp = (float) Math.cos(pitch), sp = (float) Math.sin(pitch);
        float f = away * cp + up * sp, u = up * cp - away * sp;
        return 0.5f - u / Math.max(0.1f, f) / (float) Math.tan(HALF) * 0.5f;
    }

    /** Length of a block there, as a fraction of the screen height. */
    public static float blockAt(float away) {
        float f = away * (float) Math.cos(pitch) - EYE * (float) Math.sin(pitch);
        return 0.5f / (float) Math.tan(HALF) / Math.max(0.1f, f);
    }

    /** How a thing standing on the ground at {@code x} (fraction of the height from the middle) moves while the camera turned by {@code by}. */
    public static float turned(float x, float by) {
        float f = 0.5f / (float) Math.tan(HALF);
        return f * (float) Math.tan(Math.atan(x / f) - by) - x;
    }

    public static float yaw() {
        return yaw;
    }

    // ------------------------------------------------------------------ drawing

    /** Paints the world at this size if it is time to. {@code mix}: day, dusk and night, adding up to 1. */
    @Nullable
    static TextureSetup paint(Place place, int w, int h, float[] mix, float parX, float parY, boolean loading) {
        if (broken) {
            return null;
        }
        try {
            build(place);
            long now = System.nanoTime();
            String k = w + "x" + h + "|" + Math.round(mix[0] * 200) + "|" + Math.round(mix[2] * 200) + "|" + shown + "|" + Tokens.accent();
            boolean fresh = !k.equals(key);
            if (fb != null && setup != null && !fresh && (now - painted < INTERVAL || loading || Motion.reduced() && reveal >= 1f && painted != 0)) {
                return setup;
            }
            float dt = Math.min(0.1f, (now - painted) / 1.0e9f);
            painted = now;
            key = k;
            if (fb == null) {
                fb = new SimpleFramebuffer("Aqua title world", w, h, true);
                setup = null;
            } else if (fb.textureWidth != w || fb.textureHeight != h) {
                fb.resize(w, h);
                setup = null;
            }
            if (setup == null) {
                setup = TextureSetup.of(fb.getColorAttachmentView(), RenderSystem.getSamplerCache()
                        .get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false));
            }
            if (buffer != null) {
                reveal = Motion.reduced() ? 1f : Math.min(1f, reveal + dt / 2.2f);
            }
            draw(w, h, mix, parX, parY);
            paints++;
            return setup;
        } catch (Throwable t) {
            broken = true;
            Problems.report("The title screen's world could not be drawn; using another background", t);
            return null;
        }
    }

    private static void build(Place place) {
        TitleTerrain.Built b = built;
        if (b != null) {
            built = null;
            if (buffer != null) {
                buffer.close();
            }
            buffer = RenderSystem.getDevice().createBuffer(() -> "Aqua title world", GpuBuffer.USAGE_VERTEX, b.data());
            quads = b.quads();
            shown = building;
            building = null;
            reveal = 0f;
        }
        if (place != shown && building == null) {
            building = place;
            Thread t = new Thread(() -> {
                try {
                    built = TitleTerrain.build(place, LIGHT);
                } catch (Throwable e) {
                    broken = true;
                    Problems.report("The title screen's world could not be built; using another background", e);
                }
            }, "Aqua title world");
            t.setDaemon(true);
            t.setPriority(Thread.MIN_PRIORITY);
            t.start();
        }
    }

    private static void draw(int w, int h, float[] mix, float parX, float parY) {
        MinecraftClient mc = MinecraftClient.getInstance();
        float t = seconds();
        aspect = w / (float) h;
        yaw = 0.52f * (float) Math.sin((t - 24f) * 0.036f + 0.15f) + parX * 0.035f;
        float drop = introAt == 0 || Motion.reduced() ? 0f : 1f - Math.min(1f, (System.nanoTime() - introAt) / 4.2e9f);
        pitch = -0.115f - parY * 0.022f + 0.62f * drop * drop * drop;
        float ty = (float) Math.tan(HALF), tx = ty * aspect;
        Matrix4f proj = new Matrix4f().perspective(2f * HALF, aspect, 0.2f, 420f);
        Matrix4f view = new Matrix4f().rotateX(-pitch).rotateY(yaw);
        Vector3f eye = new Vector3f(0f, EYE, 0f);
        Matrix4f all = new Matrix4f(proj).mul(view).translate(-eye.x, -eye.y, -eye.z);
        Matrix4f inv = new Matrix4f(view).invert();
        Vector3f right = inv.transformDirection(new Vector3f(1, 0, 0)), up = inv.transformDirection(new Vector3f(0, 1, 0)), ahead = inv.transformDirection(new Vector3f(0, 0, -1));
        int a = Tokens.accent();
        Matrix4f more = new Matrix4f(
                right.x * tx, right.y * tx, right.z * tx, (a >> 16 & 255) / 255f,
                up.x * ty, up.y * ty, up.z * ty, (a >> 8 & 255) / 255f,
                ahead.x, ahead.y, ahead.z, (a & 255) / 255f,
                MOON.x, MOON.y, MOON.z, reveal);
        var uniform = RenderSystem.getDynamicUniforms().write(all, new Vector4f(t, mix[2], mix[1], shown == Place.WINTER ? 1f : 0f), eye, more);
        CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
        try (RenderPass pass = enc.createRenderPass(() -> "Aqua title world", fb.getColorAttachmentView(), OptionalInt.empty(), fb.getDepthAttachmentView(), OptionalDouble.of(1.0))) {
            pass.setPipeline(AquaPipelines.TITLE_SKY);
            pass.setUniform("DynamicTransforms", uniform);
            pass.draw(0, 3);
            if (buffer != null && quads > 0) {
                RenderSystem.ShapeIndexBuffer shapes = RenderSystem.getSequentialBuffer(VertexFormat.DrawMode.QUADS);
                GpuBuffer index = shapes.getIndexBuffer(quads * 6);
                var atlas = mc.getTextureManager().getTexture(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
                pass.setPipeline(AquaPipelines.TITLE_WORLD);
                RenderSystem.bindDefaultUniforms(pass);
                pass.setUniform("DynamicTransforms", uniform);
                pass.bindTexture("Sampler0", atlas.getGlTextureView(), atlas.getSampler());
                pass.setVertexBuffer(0, buffer);
                pass.setIndexBuffer(index, shapes.getIndexType());
                pass.drawIndexed(0, 0, quads * 6, 1);
            }
        }
    }

    /** The last picture, for a small preview; null before the first one. */
    @Nullable
    static TextureSetup last() {
        return broken ? null : setup;
    }
}
