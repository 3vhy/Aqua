package dev.aqua.client.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

/** Render pipelines owned by Aqua. Registered once during client initialisation. */
public final class AquaPipelines {
    private AquaPipelines() {}

    /** Anti-aliased rounded rectangles, borders and soft shadows for the GUI. */
    public static final RenderPipeline ROUNDED = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("aqua", "pipeline/rounded"))
                    .withVertexShader(Identifier.of("aqua", "core/rounded"))
                    .withFragmentShader(Identifier.of("aqua", "core/rounded"))
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .build());

    /** Anti-aliased ellipse rings with depth fade and optional glow (the menu's orbit ring). */
    public static final RenderPipeline RING = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("aqua", "pipeline/ring"))
                    .withVertexShader(Identifier.of("aqua", "core/rounded"))
                    .withFragmentShader(Identifier.of("aqua", "core/ring"))
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .build());

    /** World-space translucent coloured geometry, depth tested, no depth write, no culling. */
    public static final RenderPipeline WORLD_COLOR = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("aqua", "pipeline/world_color"))
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build());

    /**
     * Lit geometry for 3D cosmetics (characters, knives, hats): depth tested and written. Vertices
     * carry a normal and a {@code Material}; the shader adds diffuse light, highlights, metal
     * reflections and rim light.
     */
    public static final RenderPipeline WORLD_SOLID = RenderPipelines.register(lit("world_solid")
            .withoutBlend()
            .withDepthWrite(true)
            .build());

    /** Lit translucent geometry (glass, slime, wings' membranes): depth tested, not written. */
    public static final RenderPipeline WORLD_LIT_TRANSLUCENT = RenderPipelines.register(lit("world_lit_translucent")
            .withBlend(BlendFunction.TRANSLUCENT)
            .withDepthWrite(false)
            .build());

    private static RenderPipeline.Builder lit(String name) {
        return RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                .withUniform("Lighting", net.minecraft.client.gl.UniformType.UNIFORM_BUFFER)
                .withLocation(Identifier.of("aqua", "pipeline/" + name))
                .withVertexShader(Identifier.of("aqua", "core/lit"))
                .withFragmentShader(Identifier.of("aqua", "core/lit"))
                .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                .withCull(false);
    }

    /** World-space additive glow geometry (particles, halos, trails). */
    public static final RenderPipeline WORLD_GLOW = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                    .withLocation(Identifier.of("aqua", "pipeline/world_glow"))
                    .withBlend(BlendFunction.LIGHTNING)
                    .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build());

    /** World-space textured translucent quads (sky dome, glowing text), depth tested. */
    public static final RenderPipeline WORLD_TEXTURED = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                    .withLocation(Identifier.of("aqua", "pipeline/world_textured"))
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build());

    /** World-space textured translucent quads drawn through walls (the dim part of a nametag, like vanilla's). */
    public static final RenderPipeline WORLD_TEXTURED_SEETHROUGH = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                    .withLocation(Identifier.of("aqua", "pipeline/world_textured_seethrough"))
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build());

    /** GUI surfaces shown in the world ({@code GuiSurface}): premultiplied alpha, depth tested and written. */
    public static final RenderPipeline SURFACE = RenderPipelines.register(surface("surface")
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(true)
            .build());

    /** {@link #SURFACE} drawn over everything. */
    public static final RenderPipeline SURFACE_ON_TOP = RenderPipelines.register(surface("surface_on_top")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false)
            .build());

    private static RenderPipeline.Builder surface(String name) {
        return RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                .withLocation(Identifier.of("aqua", "pipeline/" + name))
                .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
                .withCull(false);
    }

    /** World-space textured additive quads (text glow). */
    public static final RenderPipeline WORLD_TEXTURED_GLOW = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                    .withLocation(Identifier.of("aqua", "pipeline/world_textured_glow"))
                    .withBlend(BlendFunction.LIGHTNING)
                    .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build());

    /** Liquid glass: the frosted (Sampler0) and nearly clear (Sampler1) frame, bent at the edges of a rounded rectangle. */
    public static final RenderPipeline GLASS = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
                    .withLocation(Identifier.of("aqua", "pipeline/glass"))
                    .withVertexShader(Identifier.of("aqua", "core/rounded"))
                    .withFragmentShader(Identifier.of("aqua", "core/glass"))
                    .withSampler("Sampler0")
                    .withSampler("Sampler1")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .build());

    /** Dual-filter (Kawase) blur passes used by {@link GlassBlur}: halve the image, then double it back. */
    public static final RenderPipeline KAWASE_DOWN = kawasePass("kawase_down", "DOWN");
    public static final RenderPipeline KAWASE_UP = kawasePass("kawase_up", "UP");

    private static RenderPipeline kawasePass(String name, String define) {
        return RenderPipelines.register(
                RenderPipeline.builder(RenderPipelines.POST_EFFECT_PROCESSOR_SNIPPET)
                        .withLocation(Identifier.of("aqua", "pipeline/" + name))
                        .withVertexShader(Identifier.ofVanilla("core/screenquad"))
                        .withFragmentShader(Identifier.of("aqua", "core/kawase"))
                        .withShaderDefine(define)
                        .withShaderDefine("OFFSET", 1.0f)
                        .withSampler("InSampler")
                        .withoutBlend()
                        .build());
    }

    /** Color Grading, Bokeh, Haze and Motion Blur, in one pass over the finished world. */
    public static final RenderPipeline POST_GRADE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POST_EFFECT_PROCESSOR_SNIPPET)
                    .withLocation(Identifier.of("aqua", "pipeline/post_grade"))
                    .withVertexShader(Identifier.ofVanilla("core/screenquad"))
                    .withFragmentShader(Identifier.of("aqua", "core/post_fx"))
                    .withSampler("InSampler")
                    .withSampler("PrevSampler")
                    .withUniform("AquaGrade", net.minecraft.client.gl.UniformType.UNIFORM_BUFFER)
                    .withoutBlend()
                    .build());
    /** Glass Floor, Cyberspace and Chroma: the game image and its depth (see WorldFx). */
    public static final RenderPipeline POST_WORLD = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POST_EFFECT_PROCESSOR_SNIPPET)
                    .withLocation(Identifier.of("aqua", "pipeline/post_world"))
                    .withVertexShader(Identifier.ofVanilla("core/screenquad"))
                    .withFragmentShader(Identifier.of("aqua", "core/world_fx"))
                    .withSampler("InSampler")
                    .withSampler("DepthSampler")
                    .withUniform("AquaWorld", net.minecraft.client.gl.UniformType.UNIFORM_BUFFER)
                    .withoutBlend()
                    .build());

    private static RenderPipeline postPass(String name, String define, boolean prev) {
        RenderPipeline.Builder b = RenderPipeline.builder(RenderPipelines.POST_EFFECT_PROCESSOR_SNIPPET)
                .withLocation(Identifier.of("aqua", "pipeline/" + name))
                .withVertexShader(Identifier.ofVanilla("core/screenquad"))
                .withFragmentShader(Identifier.of("aqua", "core/post_fx"))
                .withSampler("InSampler")
                .withoutBlend();
        if (define != null) {
            b.withShaderDefine(define);
        }
        if (prev) {
            b.withSampler("PrevSampler");
            b.withUniform("AquaMix", net.minecraft.client.gl.UniformType.UNIFORM_BUFFER);
        }
        if ("GRADE".equals(define)) {
            b.withUniform("AquaGrade", net.minecraft.client.gl.UniformType.UNIFORM_BUFFER);
        }
        return RenderPipelines.register(b.build());
    }

    /** The title screen's wallpapers, drawn into their own texture (see gui.home.Wallpaper). */
    public static final RenderPipeline WALLPAPER = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POST_EFFECT_PROCESSOR_SNIPPET)
                    .withLocation(Identifier.of("aqua", "pipeline/wallpaper"))
                    .withVertexShader(Identifier.ofVanilla("core/screenquad"))
                    .withFragmentShader(Identifier.of("aqua", "core/wallpaper"))
                    .withUniform("AquaWallpaper", net.minecraft.client.gl.UniformType.UNIFORM_BUFFER)
                    .withoutBlend()
                    .build());

    /** Letters made of liquid glass: the frame's blur seen through a letter-shaped mask (Sampler2, see gui.home.GlassText). */
    public static final RenderPipeline GLASS_TEXT = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET, RenderPipelines.GLOBALS_SNIPPET)
                    .withLocation(Identifier.of("aqua", "pipeline/glass_text"))
                    .withFragmentShader(Identifier.of("aqua", "core/glass_text"))
                    .withSampler("Sampler1")
                    .withSampler("Sampler2")
                    .build());

    /** The same letters without glass: plain, coloured by the vertex colour. */
    public static final RenderPipeline TEXT_MASK = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.POSITION_TEX_COLOR_SNIPPET)
                    .withLocation(Identifier.of("aqua", "pipeline/text_mask"))
                    .withFragmentShader(Identifier.of("aqua", "core/text_mask"))
                    .build());

    /** Forces class loading so the static pipelines are registered before shaders compile. */
    public static void init() {
        dev.aqua.client.render.world.WearLayers.init();
    }
}
