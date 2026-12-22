package dev.aqua.client.social.ui;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;

/** Opaque pictures with smooth rounded corners: video, photos and players' faces. */
public final class Picture {
    private Picture() {}

    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("aqua", "pipeline/social_picture"))
                    .withVertexShader(Identifier.of("aqua", "core/rounded"))
                    .withFragmentShader(Identifier.of("aqua", "core/social_picture"))
                    .withSampler("Sampler0")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .build());

    /** Registers the pipeline (before the game loads its shaders). */
    public static void init() {}

    /**
     * Fills a rectangle with a picture, cutting off what does not fit.
     *
     * @param aspect the picture's width / height
     * @param flipped true for textures whose first row is the bottom ({@code GuiSurface})
     */
    public static void cover(DrawContext ctx, Identifier tex, float aspect, boolean flipped, float x, float y, float w, float h, float r, float alpha) {
        float box = w / Math.max(0.001f, h);
        boolean sides = aspect > box;
        float crop = sides ? 1f - box / aspect : 1f - aspect / box;
        float mode = (sides ? 1f : -1f) * (flipped ? 0.4f : 1f);
        add(ctx, tex, FilterMode.LINEAR, x, y, w, h, r, crop * 1000f, 0f, mode, (Math.round(alpha * 255) << 24) | 0xFFFFFF);
    }

    /** The face of a skin, hat layer included. */
    public static void face(DrawContext ctx, Identifier skin, float x, float y, float size, float r, float alpha) {
        int a = Math.round(alpha * 255) << 24;
        add(ctx, skin, FilterMode.NEAREST, x, y, size, size, r, 0, 1f, 1f, a | 8 << 16 | 8 << 8 | 8);
        add(ctx, skin, FilterMode.NEAREST, x, y, size, size, r, 0, 1f, 1f, a | 40 << 16 | 8 << 8 | 8);
    }

    private static void add(DrawContext ctx, Identifier tex, FilterMode filter, float x, float y, float w, float h, float r, float crop, float nx, float nz, int color) {
        if (w <= 0 || h <= 0 || (color >>> 24) == 0) {
            return;
        }
        var t = MinecraftClient.getInstance().getTextureManager().getTexture(tex);
        TextureSetup setup = TextureSetup.of(t.getGlTextureView(), RenderSystem.getSamplerCache()
                .get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, filter, filter, false));
        Matrix3x2f pose = new Matrix3x2f(ctx.getMatrices());
        ScreenRect scissor = ctx.scissorStack.peekLast();
        ScreenRect b = new ScreenRect((int) Math.floor(x) - 1, (int) Math.floor(y) - 1, (int) Math.ceil(w) + 3, (int) Math.ceil(h) + 3).transformEachVertex(pose);
        ctx.state.addSimpleElement(new State(setup, pose, x, y, w, h, r, crop, nx, nz, color, scissor, scissor != null ? scissor.intersection(b) : b));
    }

    private record State(TextureSetup textureSetup, Matrix3x2f pose, float x, float y, float w, float h, float r, float crop, float nx, float nz, int color,
                         @Nullable ScreenRect scissorArea, @Nullable ScreenRect bounds) implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer v) {
            float pad = 1.5f;
            put(v, x - pad, y - pad);
            put(v, x - pad, y + h + pad);
            put(v, x + w + pad, y + h + pad);
            put(v, x + w + pad, y - pad);
        }

        private void put(VertexConsumer v, float px, float py) {
            v.vertex(pose, px, py).color(color).texture(px - x - w / 2, py - y - h / 2)
                    .overlay(Math.round(w * 4), Math.round(h * 4)).light(Math.round(r * 8), Math.round(crop * 8)).normal(nx, 0f, nz);
        }

        @Override
        public RenderPipeline pipeline() {
            return PIPELINE;
        }
    }
}
