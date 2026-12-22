package dev.aqua.client.render.surface;

import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.render.EntityGuiElementRenderer;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.gui.render.PlayerSkinGuiElementRenderer;
import net.minecraft.client.gui.render.state.GuiRenderState;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import net.minecraft.client.render.command.RenderDispatcher;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

/**
 * GUI drawn into a texture instead of the screen, so a menu, the phone or a web page can be shown on
 * a 3D object: a phone in the hand, a window floating in the air.
 *
 * <pre>{@code
 * GuiSurface s = new GuiSurface("phone", 390, 844, 2);      // size in GUI units, pixels per unit
 * s.draw(ctx -> screen.render(ctx, mouseX, mouseY, delta)); // once per frame, or when it changed
 * vcp.getBuffer(SurfaceLayers.of(s.texture()));             // premultiplied-alpha textured quads
 * }</pre>
 *
 * <p>Call {@link #draw} on the render thread, outside other GUI drawing: register it with
 * {@link SurfaceQueue#beforeWorld}. The texture's first row is the <b>bottom</b> of the picture, so
 * v = 1 at the top and v = 0 at the bottom. The surface starts transparent; colours are stored
 * premultiplied.
 */
public final class GuiSurface implements AutoCloseable {
    /** The surface being drawn right now, or null while the normal screen GUI is drawn. */
    @Nullable private static GuiSurface current;

    private final String name;
    private final Identifier id;
    private int width;
    private int height;
    private int scale;
    @Nullable private SimpleFramebuffer target;
    @Nullable private GuiRenderer renderer;
    @Nullable private GuiRenderState state;
    @Nullable private VertexConsumerProvider.Immediate immediate;
    private boolean failed;
    private boolean drawn;

    private static final class View extends AbstractTexture {
        void show(SimpleFramebuffer fb) {
            glTexture = fb.getColorAttachment();
            glTextureView = fb.getColorAttachmentView();
            sampler = RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false);
        }

        @Override
        public void close() {
            // The framebuffer owns the texture.
        }
    }

    private final View view = new View();

    /** @param scale pixels per GUI unit (2 or 3 reads well at arm's length) */
    public GuiSurface(String name, int width, int height, int scale) {
        this.name = name;
        this.id = Identifier.of("aqua", "surface/" + name);
        this.width = width;
        this.height = height;
        this.scale = Math.max(1, scale);
    }

    @Nullable
    public static GuiSurface current() {
        return current;
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public int scale() {
        return scale;
    }

    public int pixelWidth() {
        return width * scale;
    }

    public int pixelHeight() {
        return height * scale;
    }

    @Nullable
    public SimpleFramebuffer framebuffer() {
        return target;
    }

    public Identifier texture() {
        return id;
    }

    /** True once something has been drawn (the texture can be used). */
    public boolean ready() {
        return drawn && !failed;
    }

    public void resize(int w, int h, int newScale) {
        width = w;
        height = h;
        scale = Math.max(1, newScale);
    }

    /** Clears the surface and draws GUI into it. Errors are reported once and switch the surface off. */
    public void draw(Consumer<DrawContext> content) {
        if (failed || current != null) {
            return;
        }
        RenderSystem.assertOnRenderThread();
        MinecraftClient mc = MinecraftClient.getInstance();
        var oldProjection = RenderSystem.getProjectionMatrixBuffer();
        ProjectionType oldType = RenderSystem.getProjectionType();
        current = this;
        try {
            ensure(mc);
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(target.getColorAttachment(), 0, target.getDepthAttachment(), 1.0);
            state.clear();
            content.accept(new DrawContext(mc, state, 0, 0));
            renderer.render(mc.gameRenderer.fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
            renderer.incrementFrame();
            drawn = true;
        } catch (Throwable t) {
            failed = true;
            Problems.report("Surface " + name + " could not be drawn", t);
        } finally {
            current = null;
            if (oldProjection != null) {
                RenderSystem.setProjectionMatrix(oldProjection, oldType);
            }
        }
    }

    private void ensure(MinecraftClient mc) {
        int pw = pixelWidth(), ph = pixelHeight();
        if (target == null) {
            target = new SimpleFramebuffer("Aqua surface " + name, pw, ph, true);
            view.show(target);
            mc.getTextureManager().registerTexture(id, view);
        } else if (target.textureWidth != pw || target.textureHeight != ph) {
            target.resize(pw, ph);
            view.show(target);
        }
        if (renderer == null) {
            state = new GuiRenderState();
            immediate = mc.getBufferBuilders().getEntityVertexConsumers();
            OrderedRenderCommandQueueImpl queue = new OrderedRenderCommandQueueImpl();
            RenderDispatcher dispatcher = new RenderDispatcher(queue, mc.getBlockRenderManager(), immediate, mc.getAtlasManager(),
                    mc.getBufferBuilders().getOutlineVertexConsumers(), mc.getBufferBuilders().getEffectVertexConsumers(), mc.textRenderer);
            renderer = new GuiRenderer(state, immediate, queue, dispatcher, List.of(
                    new EntityGuiElementRenderer(immediate, mc.getEntityRenderDispatcher()), new PlayerSkinGuiElementRenderer(immediate)));
        }
    }

    @Override
    public void close() {
        if (renderer != null) {
            renderer.close();
            renderer = null;
        }
        if (target != null) {
            target.delete();
            target = null;
        }
        drawn = false;
    }
}
