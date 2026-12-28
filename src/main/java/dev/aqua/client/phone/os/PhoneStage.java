package dev.aqua.client.phone.os;

import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.phone.device.PhoneDevice;
import dev.aqua.client.render.surface.SurfaceLayers;
import dev.aqua.client.render.world.FxBuffers;
import dev.aqua.client.render.world.FxLayers;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.ProjectionMatrix3;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;

/** Draws the phone in 3D into a picture of its own, for the full view and the settings preview. */
public final class PhoneStage implements AutoCloseable {
    private static final float DISTANCE = 1100;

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

    private final String name;
    private final Identifier id;
    private final View view = new View();
    private SimpleFramebuffer target;
    private ProjectionMatrix3 projection;
    private boolean ready;

    public PhoneStage(String name) {
        this.name = name;
        this.id = Identifier.of("aqua", "phone_stage/" + name);
    }

    public Identifier texture() {
        return id;
    }

    public boolean ready() {
        return ready;
    }

    /**
     * @param w,h  size of the picture in pixels
     * @param mm   pixels per millimetre at the front of the phone
     * @param pose moves and turns the phone; millimetres, y up, looking at the viewer
     */
    public void draw(int w, int h, float mm, Matrix4f pose, PhoneDevice.State s, Identifier screen) {
        RenderSystem.assertOnRenderThread();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (target == null) {
            target = new SimpleFramebuffer("Aqua phone " + name, w, h, true);
            view.show(target);
            mc.getTextureManager().registerTexture(id, view);
            projection = new ProjectionMatrix3("aqua phone " + name, 50, 4000);
        } else if (target.textureWidth != w || target.textureHeight != h) {
            target.resize(w, h);
            view.show(target);
        }
        var oldProjection = RenderSystem.getProjectionMatrixBuffer();
        ProjectionType oldType = RenderSystem.getProjectionType();
        var oldColor = RenderSystem.outputColorTextureOverride;
        var oldDepth = RenderSystem.outputDepthTextureOverride;
        var mv = RenderSystem.getModelViewStack();
        mv.pushMatrix().identity();
        try {
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(target.getColorAttachment(), 0, target.getDepthAttachment(), 1.0);
            RenderSystem.outputColorTextureOverride = target.getColorAttachmentView();
            RenderSystem.outputDepthTextureOverride = target.getDepthAttachmentView();
            float fov = (float) Math.toDegrees(2 * Math.atan(h / mm / 2 / DISTANCE));
            RenderSystem.setProjectionMatrix(projection.set(w, h, fov), ProjectionType.PERSPECTIVE);
            mc.gameRenderer.getDiffuseLighting().setShaderLights(DiffuseLighting.Type.LEVEL);
            MatrixStack ms = new MatrixStack();
            ms.translate(0, 0, -DISTANCE);
            ms.multiplyPositionMatrix(pose);
            ms.scale(1, -1, -1);
            MatrixStack.Entry e = ms.peek();
            PhoneDevice.drawBody(new Mesh(e, FxBuffers.provider().getBuffer(FxLayers.solid()), 1f), s);
            FxBuffers.flush();
            PhoneDevice.drawScreen(e, FxBuffers.provider().getBuffer(SurfaceLayers.of(screen)), s);
            FxBuffers.flush();
            PhoneDevice.drawGlare(e, FxBuffers.provider().getBuffer(FxLayers.GLOW), s);
            FxBuffers.flush();
            ready = true;
        } finally {
            RenderSystem.outputColorTextureOverride = oldColor;
            RenderSystem.outputDepthTextureOverride = oldDepth;
            mv.popMatrix();
            if (oldProjection != null) {
                RenderSystem.setProjectionMatrix(oldProjection, oldType);
            }
        }
    }

    @Override
    public void close() {
        if (target != null) {
            target.delete();
            target = null;
        }
        if (projection != null) {
            projection.close();
            projection = null;
        }
        ready = false;
    }
}
