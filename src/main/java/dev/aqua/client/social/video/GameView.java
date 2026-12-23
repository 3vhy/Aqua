package dev.aqua.client.social.video;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import dev.aqua.client.render.AquaPipelines;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import org.jetbrains.annotations.Nullable;

import java.util.OptionalInt;
import java.util.function.Consumer;

/**
 * Small copies of the game picture: the world and the hand, taken before the HUD, chat, menus and the
 * phone are drawn, so none of those can ever be seen by a friend.
 */
public final class GameView implements VideoSource {
    private record Shot(int maxWidth, int maxHeight, Consumer<Frame> to) {}

    @Nullable private static volatile Shot wanted;
    private static boolean broken;

    @Nullable private Consumer<Frame> to;

    /** Takes one picture of the next frame that shows the world. The answer comes on the render thread. */
    public static void shoot(int maxWidth, int maxHeight, Consumer<Frame> to) {
        wanted = new Shot(maxWidth, maxHeight, to);
    }

    @Override
    public String id() {
        return "game";
    }

    @Override
    public void start(Consumer<Frame> t) {
        to = t;
    }

    @Override
    public void next() {
        if (to != null && wanted == null) {
            shoot(384, 288, to);
        }
    }

    @Override
    public void stop() {
        to = null;
    }

    /** Called once a frame, after the world and before the interface. */
    public static void capture() {
        Shot s = wanted;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (s == null || broken || mc.world == null) {
            return;
        }
        wanted = null;
        try {
            Framebuffer fb = mc.getFramebuffer();
            float k = Math.min(1, Math.min(s.maxWidth / (float) fb.textureWidth, s.maxHeight / (float) fb.textureHeight));
            int w = Math.max(16, Math.round(fb.textureWidth * k) & ~1), h = Math.max(16, Math.round(fb.textureHeight * k) & ~1);
            var device = RenderSystem.getDevice();
            int copies = GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT | GpuTexture.USAGE_COPY_SRC;
            // In two steps, so that thin lines do not flicker in the small picture.
            boolean twice = fb.textureWidth > w * 2;
            GpuTexture mid = twice ? device.createTexture(() -> "Aqua call mid", copies, TextureFormat.RGBA8, w * 2, h * 2, 1, 1) : null;
            GpuTexture small = device.createTexture(() -> "Aqua call view", copies, TextureFormat.RGBA8, w, h, 1, 1);
            GpuTextureView midView = twice ? device.createTextureView(mid) : null;
            GpuTextureView view = device.createTextureView(small);
            CommandEncoder enc = device.createCommandEncoder();
            if (twice) {
                pass(enc, fb.getColorAttachmentView(), midView);
                pass(enc, midView, view);
                midView.close();
                mid.close();
            } else {
                pass(enc, fb.getColorAttachmentView(), view);
            }
            GpuBuffer buffer = device.createBuffer(() -> "Aqua call pixels", GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, (long) w * h * 4);
            enc.copyTextureToBuffer(small, buffer, 0, () -> {
                int[] rgb = new int[w * h];
                try (GpuBuffer.MappedView m = device.createCommandEncoder().mapBuffer(buffer, true, false)) {
                    for (int y = 0; y < h; y++) {
                        for (int x = 0; x < w; x++) {
                            int p = m.data().getInt((x + y * w) * 4);
                            rgb[(h - 1 - y) * w + x] = (p & 0xFF) << 16 | p & 0xFF00 | p >> 16 & 0xFF;
                        }
                    }
                }
                buffer.close();
                view.close();
                small.close();
                s.to.accept(new Frame(w, h, rgb));
            }, 0);
        } catch (Throwable e) {
            broken = true;
            Problems.report("Showing your game in calls is unavailable on this system", e);
        }
    }

    private static void pass(CommandEncoder enc, GpuTextureView from, GpuTextureView to) {
        try (RenderPass p = enc.createRenderPass(() -> "Aqua call view", to, OptionalInt.empty())) {
            p.setPipeline(AquaPipelines.KAWASE_DOWN);
            p.bindTexture("InSampler", from, RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false));
            p.draw(0, 3);
        }
    }
}
