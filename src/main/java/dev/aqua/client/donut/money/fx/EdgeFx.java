package dev.aqua.client.donut.money.fx;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.aqua.client.render.Colors;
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

/** The frame of light around a rectangle (the screen, or a preview card), drawn by one shader with six looks. */
public final class EdgeFx {
    private EdgeFx() {}

    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("aqua", "pipeline/money_edge"))
                    .withVertexShader(Identifier.of("aqua", "core/money_edge"))
                    .withFragmentShader(Identifier.of("aqua", "core/money_edge"))
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .build());

    /** Registers the shader before the game compiles its own. */
    public static void init() {
    }

    /**
     * Draws the frame inside a rectangle.
     *
     * @param seconds  time since the effect started
     * @param grow     0..1: how far it has grown in from the edge
     * @param strength 0..1: opacity
     */
    public static void draw(DrawContext ctx, float x, float y, float w, float h, Tier tier, float seconds, float grow, float strength, float seed) {
        if (strength <= 0.004f || grow <= 0.004f || w < 2 || h < 2) {
            return;
        }
        // Only the border is drawn, so the middle of the screen costs nothing.
        float d = Math.min(h * tier.depth, h * 0.5f);
        float side = Math.min(d, w / 2f);
        strip(ctx, x, y, w, h, 0, 0, w, d, tier, seconds, grow, strength, seed);
        strip(ctx, x, y, w, h, 0, h - d, w, d, tier, seconds, grow, strength, seed);
        if (h > d * 2) {
            strip(ctx, x, y, w, h, 0, d, side, h - d * 2, tier, seconds, grow, strength, seed);
            strip(ctx, x, y, w, h, w - side, d, side, h - d * 2, tier, seconds, grow, strength, seed);
        }
    }

    private static void strip(DrawContext ctx, float x, float y, float w, float h, float sx, float sy, float sw, float sh, Tier tier,
                              float seconds, float grow, float strength, float seed) {
        ctx.state.addSimpleElement(new State(new Matrix3x2f(ctx.getMatrices()), x + sx, y + sy, x + sx + sw, y + sy + sh,
                sx / h, sy / h, (sx + sw) / h, (sy + sh) / h, w / h, tier.ordinal(), Colors.withAlpha(tier.color, Math.min(1f, strength)),
                Math.max(0, Math.min(32000, Math.round(seconds * 100f))), Math.round(Math.max(0f, Math.min(1f, grow)) * 1000f), seed,
                ctx.scissorStack.peekLast()));
    }

    private record State(Matrix3x2f pose, float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1, float aspect, int look,
                         int color, int time, int grow, float seed, @Nullable ScreenRect scissorArea) implements SimpleGuiElementRenderState {
        @Override
        public void setupVertices(VertexConsumer v) {
            put(v, x0, y0, u0, v0);
            put(v, x0, y1, u0, v1);
            put(v, x1, y1, u1, v1);
            put(v, x1, y0, u1, v0);
        }

        private void put(VertexConsumer v, float x, float y, float u, float w) {
            v.vertex(pose, x, y).color(color).texture(u, w).overlay(look, Math.min(32000, Math.round(aspect * 1000f))).light(time, grow).normal(seed, 0f, 1f);
        }

        @Override
        public RenderPipeline pipeline() {
            return PIPELINE;
        }

        @Override
        public TextureSetup textureSetup() {
            return TextureSetup.empty();
        }

        @Override
        public ScreenRect bounds() {
            ScreenRect r = new ScreenRect((int) Math.floor(x0), (int) Math.floor(y0), Math.max(1, (int) Math.ceil(x1 - x0) + 1),
                    Math.max(1, (int) Math.ceil(y1 - y0) + 1)).transformEachVertex(pose);
            return scissorArea != null ? scissorArea.intersection(r) : r;
        }
    }
}
