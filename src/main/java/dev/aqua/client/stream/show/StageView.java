package dev.aqua.client.stream.show;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.systems.ProjectionType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import dev.aqua.client.render.TexQuadState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.RawProjectionMatrix;
import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.math.MatrixStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.lwjgl.system.MemoryStack;

import java.util.function.Consumer;

/**
 * A 3D picture for the GUI: a scene drawn with a camera and studio lights into its own texture
 * (transparent where nothing is), then shown like any other image. Draw it before the frame
 * ({@code SurfaceQueue.beforeWorld}), show it from any screen or HUD element.
 */
public final class StageView implements AutoCloseable {
    /** Where the picture is taken from. */
    public static final class Camera {
        public final Vector3f eye = new Vector3f(0, 0, 8);
        public final Vector3f look = new Vector3f();
        /** Vertical field of view in degrees. */
        public float fov = 34f;
        /** Roll in radians (for shakes). */
        public float roll;

        public Camera at(float x, float y, float z) {
            eye.set(x, y, z);
            return this;
        }

        public Camera look(float x, float y, float z) {
            look.set(x, y, z);
            return this;
        }
    }

    private final String name;
    @Nullable private SimpleFramebuffer target;
    @Nullable private RawProjectionMatrix projection;
    @Nullable private static GpuBuffer lights;
    private boolean drawn;

    public StageView(String name) {
        this.name = name;
    }

    /** Studio lighting: a key light from the upper left, a softer one from the upper right. */
    private static GpuBufferSlice lights() {
        int size = DiffuseLighting.UBO_SIZE;
        if (lights == null) {
            lights = RenderSystem.getDevice().createBuffer(() -> "Aqua studio lights", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, size);
            try (MemoryStack stack = MemoryStack.stackPush()) {
                RenderSystem.getDevice().createCommandEncoder().writeToBuffer(lights.slice(), Std140Builder.onStack(stack, size)
                        .putVec3(new Vector3f(-0.45f, 0.85f, 0.62f).normalize()).putVec3(new Vector3f(0.62f, 0.7f, 0.22f).normalize()).get());
            }
        }
        return lights.slice();
    }

    /** Takes the picture: {@code w} x {@code h} pixels. */
    public void draw(int w, int h, Camera cam, Consumer<Stage> scene) {
        RenderSystem.assertOnRenderThread();
        MinecraftClient mc = MinecraftClient.getInstance();
        w = Math.max(16, Math.min(8192, w));
        h = Math.max(16, Math.min(8192, h));
        if (target == null) {
            target = new SimpleFramebuffer("Aqua stage " + name, w, h, true);
        } else if (target.textureWidth != w || target.textureHeight != h) {
            target.resize(w, h);
        }
        if (projection == null) {
            projection = new RawProjectionMatrix("Aqua stage " + name);
        }
        GpuBufferSlice oldProjection = RenderSystem.getProjectionMatrixBuffer();
        ProjectionType oldType = RenderSystem.getProjectionType();
        GpuBufferSlice oldLights = RenderSystem.getShaderLights();
        GpuBufferSlice oldFog = RenderSystem.getShaderFog();
        Matrix4fStack view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        try {
            RenderSystem.getDevice().createCommandEncoder().clearColorAndDepthTextures(target.getColorAttachment(), 0, target.getDepthAttachment(), 1.0);
            RenderSystem.outputColorTextureOverride = target.getColorAttachmentView();
            RenderSystem.outputDepthTextureOverride = target.getDepthAttachmentView();
            Vector3f f = new Vector3f(cam.look).sub(cam.eye).normalize();
            Vector3f right = new Vector3f(f).cross(0, 1, 0).normalize();
            Vector3f up = new Vector3f(right).cross(f);
            up.rotateAxis(cam.roll, f.x, f.y, f.z);
            right.rotateAxis(cam.roll, f.x, f.y, f.z);
            float fov = (float) Math.toRadians(cam.fov);
            RenderSystem.setProjectionMatrix(projection.set(new Matrix4f().setPerspective(fov, (float) w / h, 0.1f, 120f)), ProjectionType.PERSPECTIVE);
            RenderSystem.setShaderLights(lights());
            RenderSystem.setShaderFog(mc.gameRenderer.fogRenderer.getFogBuffer(FogRenderer.FogType.NONE));
            view.identity().lookAt(cam.eye, cam.look, up);
            Stage stage = new Stage(new MatrixStack(), 1f, h / (2f * (float) Math.tan(fov / 2f)), right, up, cam.eye);
            try {
                scene.accept(stage);
                stage.flush();
            } catch (Throwable t) {
                Stage.abandon();
                throw t;
            }
            drawn = true;
        } finally {
            RenderSystem.outputColorTextureOverride = null;
            RenderSystem.outputDepthTextureOverride = null;
            view.popMatrix();
            if (oldProjection != null) {
                RenderSystem.setProjectionMatrix(oldProjection, oldType);
            }
            RenderSystem.setShaderLights(oldLights);
            RenderSystem.setShaderFog(oldFog);
        }
    }

    public boolean ready() {
        return drawn && target != null;
    }

    /** Shows the picture in a GUI rectangle. */
    public void show(DrawContext ctx, float x, float y, float w, float h, float alpha) {
        if (!ready() || alpha <= 0.003f) {
            return;
        }
        int a = Math.round(Math.min(1f, alpha) * 255);
        // Premultiplied: fading scales the colour as well.
        int c = a << 24 | a << 16 | a << 8 | a;
        TextureSetup setup = TextureSetup.of(target.getColorAttachmentView(),
                RenderSystem.getSamplerCache().get(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, false));
        ctx.state.addSimpleElement(TexQuadState.of(RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA, setup, new Matrix3x2f(ctx.getMatrices()),
                x, y, x + w, y + h, 0, 1, 1, 0, c, ctx.scissorStack.peekLast()));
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
        drawn = false;
    }
}
