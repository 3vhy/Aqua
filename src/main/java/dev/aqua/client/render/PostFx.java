package dev.aqua.client.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.aqua.client.Aqua;
import dev.aqua.client.module.visual.ColorGrading;
import dev.aqua.client.module.visual.MotionBlur;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

/**
 * Color Grading and Motion Blur: full-screen passes over the game image, made just before the
 * interface is drawn (so the HUD and menus are never graded or smeared).
 */
public final class PostFx {
    private PostFx() {}

    @Nullable private static GpuTexture temp;
    @Nullable private static GpuTexture history;
    @Nullable private static GpuTextureView tempView;
    @Nullable private static GpuTextureView historyView;
    @Nullable private static GpuBuffer gradeBuf;
    private static int w;
    private static int h;
    private static boolean historyFresh;
    private static boolean broken;
    private static long frames;

    /** Frames processed (used by the in-game tests). */
    public static long frames() {
        return frames;
    }

    public static void apply() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (broken || mc.world == null || Aqua.modules() == null || dev.aqua.client.spatial.Headset.active()) {
            return;
        }
        MotionBlur blur = Aqua.modules().get(MotionBlur.class);
        float trail = blur != null && blur.isEnabled() ? blur.frameAmount() : 0f;
        boolean grade = collect();
        if (!grade && trail <= 0f) {
            // Nothing to change this frame (standing still with only Motion Blur on costs nothing).
            historyFresh = true;
            return;
        }
        try {
            Framebuffer fb = mc.getFramebuffer();
            ensure(fb.textureWidth, fb.textureHeight);
            CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
            GpuSampler s = RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
            enc.copyTextureToTexture(fb.getColorAttachment(), temp, 0, 0, 0, 0, 0, w, h);
            PARAMS[11] = historyFresh ? 0f : trail;
            writeGrade(enc, PARAMS);
            pass(enc, AquaPipelines.POST_GRADE, tempView, historyView, fb.getColorAttachmentView(), s, "AquaGrade", gradeBuf);
            if (trail > 0f) {
                enc.copyTextureToTexture(fb.getColorAttachment(), history, 0, 0, 0, 0, 0, w, h);
            }
            historyFresh = trail <= 0f;
            frames++;
        } catch (Throwable e) {
            broken = true;
            Problems.report("Color Grading, Bokeh, Haze and Motion Blur are unavailable on this system", e);
        }
    }

    /** Saturation, contrast, brightness, vignette; tint, strength; bokeh radius, focus, light, trail; haze and its strength. */
    private static final float[] PARAMS = new float[16];

    /** Gathers this frame's look; false when no module changes the picture. */
    private static boolean collect() {
        java.util.Arrays.fill(PARAMS, 0f);
        PARAMS[0] = PARAMS[1] = 1f;
        boolean any = false;
        ColorGrading grade = Aqua.modules().get(ColorGrading.class);
        if (grade != null && grade.isEnabled()) {
            grade.write(PARAMS);
            any = true;
        }
        dev.aqua.client.module.visual.WorldTint haze = Aqua.modules().get(dev.aqua.client.module.visual.WorldTint.class);
        if (haze != null && haze.isEnabled()) {
            int c = haze.color();
            PARAMS[12] = Colors.r(c);
            PARAMS[13] = Colors.g(c);
            PARAMS[14] = Colors.b(c);
            PARAMS[15] = haze.strength();
            any = true;
        }
        return any;
    }

    private static boolean worldBroken;

    /**
     * Glass Floor, Cyberspace and Chroma: run right after the world is drawn, while the depth buffer
     * still holds the world (the game clears it before drawing your hand).
     */
    public static void applyWorld() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (worldBroken || mc.world == null || Aqua.modules() == null || !WorldFx.wanted() && !WorldFx.lensWanted() || dev.aqua.client.spatial.Headset.active()) {
            return;
        }
        try {
            Framebuffer fb = mc.getFramebuffer();
            if (fb.getDepthAttachmentView() == null) {
                return;
            }
            ensure(fb.textureWidth, fb.textureHeight);
            CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
            GpuTextureView main = fb.getColorAttachmentView();
            if (WorldFx.wanted()) {
                enc.copyTextureToTexture(fb.getColorAttachment(), temp, 0, 0, 0, 0, 0, w, h);
                WorldFx.draw(enc, tempView, fb.getDepthAttachmentView(), main);
            }
            if (WorldFx.lensWanted()) {
                enc.copyTextureToTexture(fb.getColorAttachment(), temp, 0, 0, 0, 0, 0, w, h);
                WorldFx.drawLens(enc, tempView, fb.getDepthAttachmentView(), main);
            }
        } catch (Throwable e) {
            worldBroken = true;
            worldBroken(e);
        }
    }

    private static void worldBroken(Throwable e) {
        Problems.report("Glass Floor, Cyberspace and Chroma are unavailable on this system", e);
        for (Class<? extends dev.aqua.client.module.Module> c : java.util.List.of(dev.aqua.client.module.visual.GlassFloor.class,
                dev.aqua.client.module.visual.Cyberspace.class, dev.aqua.client.module.visual.Chroma.class)) {
            var m = Aqua.modules().get(c);
            if (m != null) {
                m.setEnabled(false, false);
            }
        }
    }

    private static void ensure(int fw, int fh) {
        if (temp != null && w == fw && h == fh) {
            return;
        }
        close();
        GpuDevice d = RenderSystem.getDevice();
        int usage = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST;
        temp = d.createTexture(() -> "Aqua post temp", usage, TextureFormat.RGBA8, fw, fh, 1, 1);
        history = d.createTexture(() -> "Aqua post history", usage, TextureFormat.RGBA8, fw, fh, 1, 1);
        tempView = d.createTextureView(temp);
        historyView = d.createTextureView(history);
        if (gradeBuf == null) {
            gradeBuf = d.createBuffer(() -> "Aqua grade UBO", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 64);
        }
        w = fw;
        h = fh;
        historyFresh = true;
    }

    private static void close() {
        if (tempView != null) {
            tempView.close();
            historyView.close();
            temp.close();
            history.close();
        }
        tempView = historyView = null;
        temp = history = null;
    }

    private static void writeGrade(CommandEncoder enc, float[] p) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            ByteBuffer bb = Std140Builder.onStack(stack, 64)
                    .putVec4(p[0], p[1], p[2], p[3])
                    .putVec4(p[4], p[5], p[6], p[7])
                    .putVec4(p[8], p[9], p[10], p[11])
                    .putVec4(p[12], p[13], p[14], p[15])
                    .get();
            enc.writeToBuffer(gradeBuf.slice(), bb);
        }
    }

    private static void pass(CommandEncoder enc, RenderPipeline pipeline, GpuTextureView in, @Nullable GpuTextureView prev, GpuTextureView out,
                             GpuSampler sampler, @Nullable String uniform, @Nullable GpuBuffer buf) {
        try (RenderPass p = enc.createRenderPass(() -> "Aqua post", out, OptionalInt.empty())) {
            p.setPipeline(pipeline);
            p.bindTexture("InSampler", in, sampler);
            if (prev != null) {
                p.bindTexture("PrevSampler", prev, sampler);
            }
            if (uniform != null) {
                p.setUniform(uniform, buf);
            }
            p.draw(0, 3);
        }
    }
}
