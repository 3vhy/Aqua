package dev.aqua.client.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import dev.aqua.client.Aqua;
import dev.aqua.client.module.visual.Chroma;
import dev.aqua.client.module.visual.Cyberspace;
import dev.aqua.client.module.visual.GlassFloor;
import dev.aqua.client.module.visual.Haze;
import dev.aqua.client.module.visual.Mist;
import dev.aqua.client.module.visual.WeatherChanger;
import dev.aqua.client.render.world.Ground;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

/**
 * The depth-aware world pass (Glass Floor, Cyberspace, Chroma): one full-screen draw that rebuilds
 * each pixel's position from the depth buffer. Runs from {@link PostFx} before Color Grading.
 */
public final class WorldFx {
    private WorldFx() {}

    private static final int UBO_SIZE = 64 * 2 + 16 * 6 + 16 * 8 + 16 * 8;
    private static final Matrix4f projection = new Matrix4f();
    private static boolean haveProjection;
    @Nullable private static GpuBuffer ubo;
    private static final float[] trail = new float[32];

    /** The world's projection matrix for this frame, as the game uploads it (see GameRendererMixin). */
    public static void captureProjection(Matrix4f m) {
        projection.set(m);
        haveProjection = true;
    }

    private static <T extends dev.aqua.client.module.Module> T on(Class<T> type) {
        T m = Aqua.modules() == null ? null : Aqua.modules().get(type);
        return m != null && m.isEnabled() ? m : null;
    }

    /** Whether any effect in this pass is on (and the pass can run). */
    public static boolean wanted() {
        if (!haveProjection) {
            return false;
        }
        GlassFloor g = on(GlassFloor.class);
        dev.aqua.client.module.visual.CuteWorld cw = on(dev.aqua.client.module.visual.CuteWorld.class);
        WeatherChanger wc = on(WeatherChanger.class);
        return on(Mist.class) != null || on(Haze.class) != null || (wc != null && wc.ground() > 0f) || on(Chroma.class) != null || on(Cyberspace.class) != null || (g != null && g.amount() > 0.01f)
                || (cw != null && cw.pastel()[3] > 0f);
    }

    @Nullable private static GpuBuffer lens;

    static boolean lensWanted() {
        return haveProjection && on(dev.aqua.client.module.visual.Bokeh.class) != null;
    }

    /** Bokeh: runs after the other world effects, on their picture. */
    static void drawLens(CommandEncoder enc, GpuTextureView copy, GpuTextureView depth, GpuTextureView out) {
        dev.aqua.client.module.visual.Bokeh b = on(dev.aqua.client.module.visual.Bokeh.class);
        if (lens == null) {
            lens = RenderSystem.getDevice().createBuffer(() -> "Aqua lens UBO", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 32);
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            enc.writeToBuffer(lens.slice(), Std140Builder.onStack(stack, 32).putVec4(b.focus(), b.radius(), b.light(), b.range()).putVec4(projection.m22(), projection.m32(),
                    new float[]{0.4f, 0.7f, 1f}[dev.aqua.client.Aqua.ui().quality.get().ordinal()], 0f).get());
        }
        GpuSampler linear = RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.NEAREST, FilterMode.NEAREST, false);
        try (RenderPass p = enc.createRenderPass(() -> "Aqua lens", out, OptionalInt.empty())) {
            p.setPipeline(AquaPipelines.POST_BOKEH);
            p.bindTexture("InSampler", copy, linear);
            p.bindTexture("DepthSampler", depth, nearest);
            p.setUniform("AquaBokeh", lens);
            p.draw(0, 3);
        }
    }

    /** Draws the pass from {@code copy} (a copy of the game image) and {@code depth} into {@code out}. */
    static void draw(CommandEncoder enc, GpuTextureView copy, GpuTextureView depth, GpuTextureView out) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Camera camera = mc.gameRenderer.getCamera();
        if (ubo == null) {
            ubo = RenderSystem.getDevice().createBuffer(() -> "Aqua world UBO", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, UBO_SIZE);
        }
        Matrix4f view = new Matrix4f().rotation(new org.joml.Quaternionf(camera.getRotation()).conjugate());
        Matrix4f viewProj = new Matrix4f(projection).mul(view);
        Matrix4f inv = new Matrix4f(viewProj).invert();
        Vec3d cam = camera.getCameraPos();
        float time = (float) ((System.nanoTime() / 1.0e9) % 3600.0);

        Chroma chroma = on(Chroma.class);
        Cyberspace cyber = on(Cyberspace.class);
        GlassFloor glass = on(GlassFloor.class);
        int trailCount = chroma != null ? chroma.trail(cam, trail) : 0;
        int line = cyber != null ? cyber.colour() : 0xFFFFFFFF;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            Std140Builder b = Std140Builder.onStack(stack, UBO_SIZE)
                    .putMat4f(inv)
                    .putMat4f(viewProj)
                    .putVec4((float) (cam.x % 256.0), (float) (cam.y % 256.0), (float) (cam.z % 256.0), time)
                    .putVec4(chroma != null ? chroma.amount() : 0f, chroma != null ? chroma.radius() : 0f,
                            chroma != null ? chroma.tint() : 0f, trailCount)
                    .putVec4(cyber != null ? 1f : 0f, cyber != null ? cyber.width() : 0f, cyber != null ? cyber.dome() : 0f,
                            cyber != null ? cyber.darkness() : 0f)
                    .putVec4(((line >> 16) & 0xFF) / 255f, ((line >> 8) & 0xFF) / 255f, (line & 0xFF) / 255f, cyber != null ? cyber.glow() : 0f)
                    .putVec4(glass != null ? glass.amount() : 0f, glass != null ? glass.clarity() : 0f,
                            glass != null ? glass.distance() : 0f, glass != null ? glass.ripples() : 0f);
            dev.aqua.client.module.visual.CuteWorld cw = on(dev.aqua.client.module.visual.CuteWorld.class);
            float[] pastel = cw != null ? cw.pastel() : new float[4];
            b.putVec4(pastel[0], pastel[1], pastel[2], pastel[3]);
            for (int i = 0; i < 8; i++) {
                b.putVec4(trail[i * 4], trail[i * 4 + 1], trail[i * 4 + 2], i < trailCount ? trail[i * 4 + 3] : 0f);
            }
            b.putVec4(cyber != null ? cyber.spread() : 0f, cyber != null ? cyber.circuits() : 0f, 0f, 0f);
            WeatherChanger wc = on(WeatherChanger.class);
            b.putVec4(wc != null ? wc.kind() : 0f, wc != null ? wc.cover() : 0f, Ground.daylight(), wc != null ? wc.ground() : 0f);
            Mist mist = on(Mist.class);
            float[] m = mist != null ? mist.values(cam) : new float[8];
            b.putVec4(m[0], m[1], m[2], m[3]).putVec4(m[4], m[5], m[6], m[7]);
            Haze haze = on(Haze.class);
            float[] h = haze != null ? haze.values() : new float[9];
            b.putVec4(h[0], h[1], h[2], 0f).putVec4(h[3], h[4], h[5], 0f).putVec4(h[6], h[7], h[8], 0f);
            Vec3d sun = Ground.sun();
            b.putVec4((float) sun.x, (float) sun.y, (float) sun.z, 0f);
            ByteBuffer bb = b.get();
            enc.writeToBuffer(ubo.slice(), bb);
        }
        GpuSampler linear = RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
        GpuSampler nearest = RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.NEAREST, FilterMode.NEAREST, false);
        // Made on first use, which is not allowed inside a pass.
        com.mojang.blaze3d.textures.GpuTextureView ground = Ground.view();
        try (RenderPass p = enc.createRenderPass(() -> "Aqua world fx", out, OptionalInt.empty())) {
            p.setPipeline(AquaPipelines.POST_WORLD);
            p.bindTexture("InSampler", copy, linear);
            p.bindTexture("DepthSampler", depth, nearest);
            p.bindTexture("GroundSampler", ground, nearest);
            p.setUniform("AquaWorld", ubo);
            p.draw(0, 3);
        }
    }
}
