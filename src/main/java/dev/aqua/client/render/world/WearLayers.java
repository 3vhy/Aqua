package dev.aqua.client.render.world;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/**
 * More layers for 3D cosmetics and world effects, all sharing the lit shader's vertex format:
 *
 * <ul>
 * <li>{@link #AURA}: soft light. Any closed {@code Mesh} shape becomes a glow that fades towards its own
 * silhouette (material metal = 1 lights only the silhouette instead; gloss = how tight the falloff is).</li>
 * <li>{@link #cutout}: lit and textured, with holes where the texture is clear (feathers, petals, wings).</li>
 * <li>{@link #glowMap}: lit and textured; the texture's alpha is a glow map (capes).</li>
 * <li>{@link #translucent}: lit, textured, see-through (fairy wings, stained glass).</li>
 * </ul>
 */
public final class WearLayers {
    private WearLayers() {}

    private static final RenderPipeline AURA_PIPELINE = RenderPipelines.register(base("wear_aura", "aura")
            .withBlend(BlendFunction.LIGHTNING).withDepthWrite(false).build());
    private static final RenderPipeline AURA_THROUGH_PIPELINE = RenderPipelines.register(base("wear_aura_through", "aura")
            .withBlend(BlendFunction.LIGHTNING).withDepthWrite(false).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).build());
    private static final RenderPipeline CUTOUT_PIPELINE = RenderPipelines.register(base("wear_cutout", "lit")
            .withShaderDefine("TEXTURED").withShaderDefine("CUTOUT").withSampler("Sampler0").withoutBlend().withDepthWrite(true).build());
    private static final RenderPipeline GLOW_MAP_PIPELINE = RenderPipelines.register(base("wear_glow_map", "lit")
            .withShaderDefine("TEXTURED").withShaderDefine("GLOW_MAP").withSampler("Sampler0").withoutBlend().withDepthWrite(true).build());
    private static final RenderPipeline TRANSLUCENT_PIPELINE = RenderPipelines.register(base("wear_translucent", "lit")
            .withShaderDefine("TEXTURED").withSampler("Sampler0").withBlend(BlendFunction.TRANSLUCENT).withDepthWrite(false).build());

    private static final RenderPipeline SKY_TEXT_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET).withLocation(Identifier.of("aqua", "pipeline/wear_sky_text"))
                    .withBlend(BlendFunction.TRANSLUCENT).withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withDepthWrite(true).withCull(false).build());
    private static final RenderPipeline GLOW_THROUGH_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET).withLocation(Identifier.of("aqua", "pipeline/wear_textured_glow_through"))
                    .withBlend(BlendFunction.LIGHTNING).withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false).build());

    private static RenderPipeline.Builder base(String name, String fragment) {
        return RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                .withUniform("Lighting", UniformType.UNIFORM_BUFFER)
                .withLocation(Identifier.of("aqua", "pipeline/" + name))
                .withVertexShader(Identifier.of("aqua", "core/lit"))
                .withFragmentShader(Identifier.of("aqua", "core/" + fragment))
                .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                .withCull(false);
    }

    /** Additive soft light, hidden behind blocks. */
    public static final RenderLayer AURA = RenderLayer.of("aqua_aura",
            RenderSetup.builder(AURA_PIPELINE).expectedBufferSize(262144).build());
    /** The same drawn over everything. */
    public static final RenderLayer AURA_THROUGH = RenderLayer.of("aqua_aura_through",
            RenderSetup.builder(AURA_THROUGH_PIPELINE).expectedBufferSize(65536).build());

    private static final Map<Identifier, RenderLayer> CUTOUT = new HashMap<>();
    private static final Map<Identifier, RenderLayer> GLOW_MAP = new HashMap<>();
    private static final Map<Identifier, RenderLayer> TRANSLUCENT = new HashMap<>();

    public static RenderLayer cutout(Identifier texture) {
        if (ShaderPacks.active()) {
            return net.minecraft.client.render.RenderLayers.entityCutoutNoCull(texture);
        }
        return CUTOUT.computeIfAbsent(texture, t -> RenderLayer.of("aqua_wear_cutout",
                RenderSetup.builder(CUTOUT_PIPELINE).texture("Sampler0", t, WearLayers::linear).expectedBufferSize(262144).build()));
    }

    public static RenderLayer glowMap(Identifier texture) {
        if (ShaderPacks.active()) {
            return net.minecraft.client.render.RenderLayers.entityCutoutNoCull(texture);
        }
        return GLOW_MAP.computeIfAbsent(texture, t -> RenderLayer.of("aqua_wear_glow_map",
                RenderSetup.builder(GLOW_MAP_PIPELINE).texture("Sampler0", t, WearLayers::linear).expectedBufferSize(131072).build()));
    }

    public static RenderLayer translucent(Identifier texture) {
        if (ShaderPacks.active()) {
            return net.minecraft.client.render.RenderLayers.entityTranslucent(texture);
        }
        return TRANSLUCENT.computeIfAbsent(texture, t -> RenderLayer.of("aqua_wear_translucent",
                RenderSetup.builder(TRANSLUCENT_PIPELINE).texture("Sampler0", t, WearLayers::linear).translucent().expectedBufferSize(65536).build()));
    }

    private static final Map<Identifier, RenderLayer> SKY_TEXT = new HashMap<>();
    private static final Map<Identifier, RenderLayer> GLOW_THROUGH = new HashMap<>();

    /** Far text: drawn in order, and it writes depth so clouds behind it stay behind it. */
    public static RenderLayer skyText(Identifier texture) {
        return SKY_TEXT.computeIfAbsent(texture, t -> RenderLayer.of("aqua_sky_text",
                RenderSetup.builder(SKY_TEXT_PIPELINE).texture("Sampler0", t, WearLayers::linear).expectedBufferSize(65536).build()));
    }

    /** Additive textured quads that show through everything. */
    public static RenderLayer glowThrough(Identifier texture) {
        return GLOW_THROUGH.computeIfAbsent(texture, t -> RenderLayer.of("aqua_glow_through",
                RenderSetup.builder(GLOW_THROUGH_PIPELINE).texture("Sampler0", t, WearLayers::linear).expectedBufferSize(65536).build()));
    }

    private static final Map<Identifier, RenderLayer> TILED = new HashMap<>();

    /** {@link #cutout} with a repeating texture (knitwear, straw, fur). */
    public static RenderLayer tiled(Identifier texture) {
        if (ShaderPacks.active()) {
            return net.minecraft.client.render.RenderLayers.entityCutoutNoCull(texture);
        }
        return TILED.computeIfAbsent(texture, t -> RenderLayer.of("aqua_wear_tiled",
                RenderSetup.builder(CUTOUT_PIPELINE).texture("Sampler0", t, WearLayers::repeating).expectedBufferSize(262144).build()));
    }

    private static net.minecraft.client.gl.GpuSampler repeating() {
        return RenderSystem.getSamplerCache().get(AddressMode.REPEAT, AddressMode.REPEAT, FilterMode.LINEAR, FilterMode.LINEAR, false);
    }

    private static net.minecraft.client.gl.GpuSampler linear() {
        return RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
    }

    /** Loads the class, so its pipelines are registered before shaders compile. */
    public static void init() {
        ShaderPacks.assign("TEXTURED", SKY_TEXT_PIPELINE, GLOW_THROUGH_PIPELINE);
    }
}
