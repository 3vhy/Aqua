package dev.aqua.client.spatial;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.aqua.client.render.AquaPipelines;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;

import java.util.OptionalInt;

/**
 * The world behind a glass window in the air, softly blurred. Taken from the picture drawn so far,
 * just before a window is added to it, so windows are frosted glass from every side.
 */
final class WorldGlass {
    static final Identifier TEXTURE = Identifier.of("aqua", "spatial/glass");
    private static final int LEVELS = 5;

    private static final GpuTexture[] TEX = new GpuTexture[LEVELS];
    private static final GpuTextureView[] VIEW = new GpuTextureView[LEVELS];
    private static int srcW, srcH;
    private static boolean broken;
    private static boolean registered;
    static long captures;

    private static final class Shown extends AbstractTexture {
        void show(GpuTexture t, GpuTextureView v) {
            glTexture = t;
            glTextureView = v;
            sampler = SpatialLayers.linear();
        }

        @Override
        public void close() {}
    }

    private static final Shown SHOWN = new Shown();

    private WorldGlass() {}

    /** Whether windows can show the world through them. */
    static boolean ready() {
        return !broken && srcW > 0;
    }

    /** Makes sure the texture exists (it is bound even when glass is off). */
    static void prepare() {
        try {
            ensure(MinecraftClient.getInstance().getFramebuffer());
        } catch (Throwable t) {
            fail(t);
        }
    }

    static void capture() {
        if (broken) {
            return;
        }
        try {
            Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
            ensure(fb);
            CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
            GpuTextureView src = fb.getColorAttachmentView();
            for (int i = 0; i < LEVELS; i++) {
                pass(enc, AquaPipelines.KAWASE_DOWN, src, VIEW[i]);
                src = VIEW[i];
            }
            for (int i = LEVELS - 1; i > 0; i--) {
                pass(enc, AquaPipelines.KAWASE_UP, VIEW[i], VIEW[i - 1]);
            }
            captures++;
        } catch (Throwable t) {
            fail(t);
        }
    }

    private static void fail(Throwable t) {
        if (!broken) {
            broken = true;
            Problems.report("Frosted windows are unavailable on this system; using tinted ones", t);
        }
    }

    private static void ensure(Framebuffer fb) {
        int w = Math.max(64, fb.textureWidth), h = Math.max(64, fb.textureHeight);
        if (w == srcW && h == srcH) {
            return;
        }
        for (int i = 0; i < LEVELS; i++) {
            if (VIEW[i] != null) {
                VIEW[i].close();
                TEX[i].close();
            }
        }
        GpuDevice device = RenderSystem.getDevice();
        CommandEncoder enc = device.createCommandEncoder();
        int usage = GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_COPY_DST;
        for (int i = 0; i < LEVELS; i++) {
            final int level = i;
            TEX[i] = device.createTexture(() -> "Aqua air glass " + level, usage, TextureFormat.RGBA8, Math.max(1, w >> (i + 1)), Math.max(1, h >> (i + 1)), 1, 1);
            VIEW[i] = device.createTextureView(TEX[i]);
            enc.clearColorTexture(TEX[i], 0xFF20242A);
        }
        srcW = w;
        srcH = h;
        SHOWN.show(TEX[0], VIEW[0]);
        if (!registered) {
            registered = true;
            MinecraftClient.getInstance().getTextureManager().registerTexture(TEXTURE, SHOWN);
        }
    }

    private static void pass(CommandEncoder enc, RenderPipeline pipeline, GpuTextureView in, GpuTextureView out) {
        try (RenderPass p = enc.createRenderPass(() -> "Aqua air glass", out, OptionalInt.empty())) {
            p.setPipeline(pipeline);
            p.bindTexture("InSampler", in, SpatialLayers.linear());
            p.draw(0, 3);
        }
    }
}
