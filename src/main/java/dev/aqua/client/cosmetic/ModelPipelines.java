package dev.aqua.client.cosmetic;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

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

    private static final boolean PLAIN = Boolean.getBoolean("aqua.models.plain");
    /** Iris's public question "is a shader pack in use?", or null without Iris. */
    private static final MethodHandle SHADER_PACK = shaderPack();
    private static final boolean IRIS = FabricLoader.getInstance().isModLoaded("iris");

    private ModelPipelines() {}

    /**
     * Whether models are drawn straight from the graphics card's memory. Shader packs replace the game's own
     * shaders, so while one is in use the much slower plain vertex path is taken instead.
     */
    static boolean direct() {
        if (PLAIN) {
            return false;
        }
        if (!IRIS) {
            return true;
        }
        if (SHADER_PACK == null) {
            return false;
        }
        try {
            return !(boolean) SHADER_PACK.invokeExact();
        } catch (Throwable t) {
            return false;
        }
    }

    private static MethodHandle shaderPack() {
        if (!FabricLoader.getInstance().isModLoaded("iris")) {
            return null;
        }
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object iris = api.getMethod("getInstance").invoke(null);
            return MethodHandles.publicLookup().findVirtual(api, "isShaderPackInUse", MethodType.methodType(boolean.class)).bindTo(iris);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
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
