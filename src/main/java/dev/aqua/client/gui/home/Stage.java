package dev.aqua.client.gui.home;

import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.TexQuadState;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.ProjectionMatrix2;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.command.RenderDispatcher;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.math.MatrixStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;

import java.util.function.BiConsumer;

/**
 * A small 3D scene drawn into its own texture and shown on a screen, with or without a world. It is
 * drawn at twice the size it is shown at, which gives clean edges, and may be shown at positions
 * between pixels, which is what makes slow movement smooth. The origin is on the ground in the middle;
 * one unit is one block, y down as in the game's models, -z towards the viewer.
 */
public final class Stage implements AutoCloseable {
    private static final int MAX = 1536;

    private final String name;
    private final float blocksW, blocksUp, blocksDown;
    @Nullable private SimpleFramebuffer fb;
    @Nullable private TextureSetup setup;
    @Nullable private ProjectionMatrix2 projection;
    private boolean broken;

    /** @param up blocks above the ground that fit, {@code down} blocks below it */
    public Stage(String name, float blocksW, float up, float down) {
        this.name = name;
        this.blocksW = blocksW;
        this.blocksUp = up;
        this.blocksDown = down;
    }

    public boolean broken() {
        return broken;
    }

    public boolean ready() {
        return setup != null && !broken;
    }

    /** Draws the scene again. {@code pixelsPerBlock} is the size it will be shown at, in screen pixels. */
    public void render(float pixelsPerBlock, BiConsumer<MatrixStack, OrderedRenderCommandQueue> scene) {
        if (broken) {
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        float k = Math.min(pixelsPerBlock * 2f, MAX / Math.max(blocksW, blocksUp + blocksDown));
        int w = Math.max(16, Math.round(blocksW * k)), h = Math.max(16, Math.round((blocksUp + blocksDown) * k));
        var oldProjection = RenderSystem.getProjectionMatrixBuffer();
        ProjectionType oldType = RenderSystem.getProjectionType();
        var oldColor = RenderSystem.outputColorTextureOverride;
        var oldDepth = RenderSystem.outputDepthTextureOverride;
        RenderSystem.getModelViewStack().pushMatrix().identity();
        try {
            if (fb == null) {
                fb = new SimpleFramebuffer("Aqua stage " + name, w, h, true);
                setup = null;
            } else if (fb.textureWidth != w || fb.textureHeight != h) {
                fb.resize(w, h);
                setup = null;
            }
            if (setup == null) {
                setup = TextureSetup.of(fb.getColorAttachmentView(), RenderSystem.getSamplerCache()
                        .get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false));
            }
            if (projection == null) {
                projection = new ProjectionMatrix2("aqua_stage_" + name, -1000f, 1000f, true);
            }
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(fb.getColorAttachment(), 0, fb.getDepthAttachment(), 1.0);
            RenderSystem.outputColorTextureOverride = fb.getColorAttachmentView();
            RenderSystem.outputDepthTextureOverride = fb.getDepthAttachmentView();
            RenderSystem.setProjectionMatrix(projection.set(w, h), ProjectionType.ORTHOGRAPHIC);
            mc.gameRenderer.getDiffuseLighting().setShaderLights(DiffuseLighting.Type.ENTITY_IN_UI);
            MatrixStack ms = new MatrixStack();
            ms.translate(w / 2f, blocksUp * k, 0f);
            ms.scale(k, k, -k);
            RenderDispatcher rd = mc.gameRenderer.getEntityRenderDispatcher();
            scene.accept(ms, rd.getQueue());
            rd.render();
            mc.getBufferBuilders().getEntityVertexConsumers().draw();
        } catch (Throwable t) {
            broken = true;
            Problems.report("The 3D scene \"" + name + "\" could not be drawn", t);
        } finally {
            RenderSystem.getModelViewStack().popMatrix();
            RenderSystem.outputColorTextureOverride = oldColor;
            RenderSystem.outputDepthTextureOverride = oldDepth;
            if (oldProjection != null) {
                RenderSystem.setProjectionMatrix(oldProjection, oldType);
            }
        }
    }

    /** Shows the scene with its origin at (x, y); {@code block} is the length of a block there. */
    public void show(DrawContext ctx, float x, float y, float block, float alpha) {
        show(ctx, x, y, block, 1f, alpha);
    }

    /** As above in weaker light: {@code shade} 1 is full light, below that it turns darker and bluer. */
    public void show(DrawContext ctx, float x, float y, float block, float shade, float alpha) {
        if (!ready() || alpha <= 0.003f) {
            return;
        }
        int a = Math.round(alpha * 255);
        // Premultiplied: the colour fades with the opacity.
        ctx.state.addSimpleElement(TexQuadState.of(RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, setup, new Matrix3x2f(ctx.getMatrices()),
                x - blocksW / 2f * block, y - blocksUp * block, x + blocksW / 2f * block, y + blocksDown * block,
                0f, 1f, 1f, 0f, Colors.argb(a, Math.round(a * shade), Math.round(a * shade), Math.round(a * (0.35f + 0.65f * shade))), ctx.scissorStack.peekLast()));
    }

    @Override
    public void close() {
        if (fb != null) {
            fb.delete();
            fb = null;
        }
        if (projection != null) {
            projection.close();
            projection = null;
        }
        setup = null;
    }
}
