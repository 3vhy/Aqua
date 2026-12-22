package dev.aqua.client.render.surface;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import dev.aqua.client.render.AquaPipelines;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;

/** Layers that show a {@link GuiSurface} (or any premultiplied texture) on quads in the world or in a hand. */
public final class SurfaceLayers {
    private static final Map<Identifier, RenderLayer> LAYERS = new HashMap<>();
    private static final Map<Identifier, RenderLayer> ON_TOP = new HashMap<>();

    private SurfaceLayers() {}

    /** Depth tested. Vertices: position, texture, colour. */
    public static RenderLayer of(Identifier texture) {
        return LAYERS.computeIfAbsent(texture, t -> RenderLayer.of("aqua_surface",
                RenderSetup.builder(AquaPipelines.SURFACE).texture("Sampler0", t, SurfaceLayers::linear).translucent().expectedBufferSize(4096).build()));
    }

    /** Not depth tested: always visible, whatever is in front. */
    public static RenderLayer onTop(Identifier texture) {
        return ON_TOP.computeIfAbsent(texture, t -> RenderLayer.of("aqua_surface_on_top",
                RenderSetup.builder(AquaPipelines.SURFACE_ON_TOP).texture("Sampler0", t, SurfaceLayers::linear).translucent().expectedBufferSize(4096).build()));
    }

    private static net.minecraft.client.gl.GpuSampler linear() {
        return RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
    }
}
