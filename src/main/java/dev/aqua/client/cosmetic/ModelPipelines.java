package dev.aqua.client.cosmetic;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

/** Pipelines for still models kept on the graphics card (see {@link GpuMesh}). */
final class ModelPipelines {
    static final RenderPipeline SOLID = RenderPipelines.register(model("model_solid").withoutBlend().withDepthWrite(true).build());
    /** Lays down the nearest surface of a clear model first, so only that one is seen. */
    static final RenderPipeline CLEAR_DEPTH = RenderPipelines.register(model("model_clear_depth").withoutBlend().withColorWrite(false, false)
            .withDepthWrite(true).build());
    static final RenderPipeline CLEAR = RenderPipelines.register(model("model_clear").withShaderDefine("MODEL_TRANSLUCENT")
            .withBlend(BlendFunction.TRANSLUCENT).withDepthWrite(false).build());
    static final RenderPipeline GLOW = RenderPipelines.register(model("model_glow").withShaderDefine("MODEL_GLOW")
            .withBlend(BlendFunction.LIGHTNING).withDepthWrite(false).build());

    /** The same two with the surroundings mirrored in shiny parts (the garage). */
    static final RenderPipeline SOLID_WORLD = RenderPipelines.register(model("model_solid_world").withShaderDefine("MODEL_WORLD").withSampler("Around")
            .withoutBlend().withDepthWrite(true).build());
    static final RenderPipeline CLEAR_WORLD = RenderPipelines.register(model("model_clear_world").withShaderDefine("MODEL_WORLD").withShaderDefine("MODEL_TRANSLUCENT")
            .withSampler("Around").withBlend(BlendFunction.TRANSLUCENT).withDepthWrite(false).build());

    private static final boolean PLAIN = Boolean.getBoolean("aqua.models.plain");

    private ModelPipelines() {}

    /**
     * Whether models are drawn straight from the graphics card's memory. Shader packs replace the game's own
     * shaders, so while one draws the world the much slower plain vertex path is taken instead.
     */
    static boolean direct() {
        return !PLAIN && !dev.aqua.client.render.world.ShaderPacks.active();
    }

    private static RenderPipeline.Builder model(String name) {
        return RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                .withUniform("Lighting", UniformType.UNIFORM_BUFFER)
                .withLocation(Identifier.of("aqua", "pipeline/" + name))
                .withVertexShader(Identifier.of("aqua", "core/model"))
                .withFragmentShader(Identifier.of("aqua", "core/model"))
                .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                .withCull(false);
    }
}
