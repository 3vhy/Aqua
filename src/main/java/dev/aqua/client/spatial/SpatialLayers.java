package dev.aqua.client.spatial;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/** Pipelines and layers of the windows in the air and of the VR home. */
public final class SpatialLayers {
    /** One window: its picture over frosted glass, cut to rounded corners, with a lit rim. */
    private static final RenderPipeline WINDOW = RenderPipelines.register(window("air_window")
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).withDepthWrite(true).build());
    private static final RenderPipeline WINDOW_TOP = RenderPipelines.register(window("air_window_top")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).build());
    /** A plain picture (icons, captions, the bar under a window). */
    private static final RenderPipeline PICTURE = RenderPipelines.register(picture("air_picture")
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).build());
    private static final RenderPipeline PICTURE_TOP = RenderPipelines.register(picture("air_picture_top")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).build());
    /** Rounded rectangles, borders and soft shadows standing in the world. */
    private static final RenderPipeline SHAPE = RenderPipelines.register(shape("air_shape")
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).build());
    private static final RenderPipeline SHAPE_TOP = RenderPipelines.register(shape("air_shape_top")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).build());
    /** The home environment's sky: covers the world. */
    private static final RenderPipeline DOME = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("aqua", "pipeline/home_dome"))
                    .withVertexShader(Identifier.of("aqua", "core/home_dome"))
                    .withFragmentShader(Identifier.of("aqua", "core/home_dome"))
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build());
    /** Pushes the depth of everything nearer out to the box drawn: the closed home is then "behind" its windows. */
    private static final RenderPipeline FAR = RenderPipelines.register(depthOnly("home_far")
            .withDepthTestFunction(DepthTestFunction.GREATER_DEPTH_TEST).build());
    /** Writes only depth close to the eye, so clouds, rain and water drawn later cannot show in a closed home. */
    private static final RenderPipeline SEAL = RenderPipelines.register(depthOnly("home_seal")
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST).build());

    private static RenderPipeline.Builder depthOnly(String name) {
        return RenderPipeline.builder(RenderPipelines.POSITION_COLOR_SNIPPET)
                .withLocation(Identifier.of("aqua", "pipeline/" + name))
                .withColorWrite(false)
                .withVertexFormat(VertexFormats.POSITION_COLOR, VertexFormat.DrawMode.QUADS)
                .withDepthWrite(true)
                .withCull(false);
    }

    public static final RenderLayer SHAPES = RenderLayer.of("aqua_air_shapes", RenderSetup.builder(SHAPE).expectedBufferSize(65536).build());
    public static final RenderLayer SHAPES_TOP = RenderLayer.of("aqua_air_shapes_top", RenderSetup.builder(SHAPE_TOP).expectedBufferSize(65536).build());
    public static final RenderLayer HOME = RenderLayer.of("aqua_home_dome", RenderSetup.builder(DOME).expectedBufferSize(65536).build());
    public static final RenderLayer HOME_FAR = RenderLayer.of("aqua_home_far", RenderSetup.builder(FAR).expectedBufferSize(4096).build());
    public static final RenderLayer HOME_SEAL = RenderLayer.of("aqua_home_seal", RenderSetup.builder(SEAL).expectedBufferSize(4096).build());

    private static final Map<Identifier, RenderLayer> WINDOWS = new HashMap<>();
    private static final Map<Identifier, RenderLayer> WINDOWS_TOP = new HashMap<>();
    private static final Map<Identifier, RenderLayer> PICTURES = new HashMap<>();
    private static final Map<Identifier, RenderLayer> PICTURES_TOP = new HashMap<>();

    private SpatialLayers() {}

    private static RenderPipeline.Builder window(String name) {
        return RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                .withLocation(Identifier.of("aqua", "pipeline/" + name))
                .withVertexShader(Identifier.of("aqua", "core/air_window"))
                .withFragmentShader(Identifier.of("aqua", "core/air_window"))
                .withSampler("Sampler0")
                .withSampler("Sampler1")
                .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
                .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                .withCull(false);
    }

    private static RenderPipeline.Builder picture(String name) {
        return RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                .withLocation(Identifier.of("aqua", "pipeline/" + name))
                .withVertexShader(Identifier.of("aqua", "core/air_window"))
                .withFragmentShader(Identifier.of("aqua", "core/air_picture"))
                .withSampler("Sampler0")
                .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
                .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                .withDepthWrite(false)
                .withCull(false);
    }

    private static RenderPipeline.Builder shape(String name) {
        return RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                .withLocation(Identifier.of("aqua", "pipeline/" + name))
                .withVertexShader(Identifier.of("aqua", "core/rounded"))
                .withFragmentShader(Identifier.of("aqua", "core/rounded"))
                .withBlend(BlendFunction.TRANSLUCENT)
                .withVertexFormat(VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL, VertexFormat.DrawMode.QUADS)
                .withDepthWrite(false)
                .withCull(false);
    }

    /** The layer that shows {@code picture} (a GuiSurface texture) as a glass window. */
    public static RenderLayer window(Identifier picture, boolean onTop) {
        return (onTop ? WINDOWS_TOP : WINDOWS).computeIfAbsent(picture, t -> RenderLayer.of("aqua_air_window",
                RenderSetup.builder(onTop ? WINDOW_TOP : WINDOW).texture("Sampler0", t, SpatialLayers::linear)
                        .texture("Sampler1", WorldGlass.TEXTURE, SpatialLayers::linear).expectedBufferSize(8192).build()));
    }

    /** The layer that shows {@code picture} as it is, without a pane. */
    public static RenderLayer picture(Identifier picture, boolean onTop) {
        return (onTop ? PICTURES_TOP : PICTURES).computeIfAbsent(picture, t -> RenderLayer.of("aqua_air_picture",
                RenderSetup.builder(onTop ? PICTURE_TOP : PICTURE).texture("Sampler0", t, SpatialLayers::linear).expectedBufferSize(8192).build()));
    }

    static void forget(Identifier picture) {
        PICTURES.remove(picture);
        PICTURES_TOP.remove(picture);
        WINDOWS.remove(picture);
        WINDOWS_TOP.remove(picture);
    }

    static GpuSampler linear() {
        return RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
    }

    /** Registers the pipelines (called while the game starts). */
    public static void init() {}
}
