package dev.aqua.client.cosmetic;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gl.ScissorState;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.FxLayers;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Several {@link GpuMesh} pieces drawn together in one render pass: first everything solid, then clear
 * parts, then glow. Collect the pieces, then {@link #submit} the batch where an entity or item would be
 * drawn; it is drawn with the rest of the queue. With a shader pack the pieces are replayed through the
 * plain lit layer instead.
 */
public final class ModelBatch {
    private record Piece(GpuMesh mesh, Matrix4f at, int tint) {}

    private final List<Piece> pieces = new ArrayList<>();
    private float light = 1f;
    private float glint;
    private int aura;
    private static long quadsDrawn;
    private static long nanos;

    public ModelBatch light(float l) {
        this.light = l;
        return this;
    }

    @org.jetbrains.annotations.Nullable private net.minecraft.util.Identifier around;

    /** A picture of the surroundings (all directions, as on a globe) that shiny parts reflect. */
    public ModelBatch around(net.minecraft.util.Identifier picture) {
        this.around = picture;
        return this;
    }

    /** Strength of the enchantment shine, 0 for none. */
    public ModelBatch glint(float g) {
        this.glint = g;
        return this;
    }

    /** Draws a glowing outline shell in this colour instead of the model. */
    public ModelBatch aura(int argb) {
        this.aura = argb;
        return this;
    }

    /** Adds a piece; {@code at} is copied and maps the piece into the space of {@link #submit}'s matrices. */
    public ModelBatch add(GpuMesh mesh, Matrix4fc at, int tint) {
        if (mesh.ready()) {
            pieces.add(new Piece(mesh, new Matrix4f(at), tint));
        }
        return this;
    }

    public ModelBatch add(GpuMesh mesh) {
        return add(mesh, new Matrix4f(), 0xFFFFFFFF);
    }

    /** Hand Glow: two soft shells in this colour around everything added so far, drawn behind the model. */
    public void submitAura(MatrixStack matrices, OrderedRenderCommandQueue queue, int color) {
        for (float k : new float[]{1.06f, 1.12f}) {
            ModelBatch shell = new ModelBatch().aura(Colors.fade(color, k > 1.1f ? 0.22f : 0.45f));
            shell.pieces.addAll(pieces);
            matrices.push();
            matrices.scale(k, k, k);
            shell.submit(matrices, queue);
            matrices.pop();
        }
    }

    public boolean isEmpty() {
        return pieces.isEmpty();
    }

    /** Total faces sent to the graphics card from its own memory (for the performance test). */
    public static long quadsDrawn() {
        return quadsDrawn;
    }

    /** Total time spent on the processor drawing batches, in nanoseconds (for the performance test). */
    public static long nanos() {
        return nanos;
    }

    public void submit(MatrixStack matrices, OrderedRenderCommandQueue queue) {
        if (!pieces.isEmpty()) {
            queue.submitCustom(matrices, FxLayers.solid(), (entry, vc) -> drawNow(entry, vc));
        }
    }

    /** Draws at once; {@code vc} is only used when the direct path is off. */
    public void drawNow(MatrixStack.Entry entry, VertexConsumer vc) {
        long t0 = System.nanoTime();
        if (ModelPipelines.direct()) {
            direct(entry.getPositionMatrix());
        } else if (aura == 0) {
            Mesh m = new Mesh(entry, vc, light);
            for (Piece p : pieces) {
                p.mesh.plain().draw(m.transformed(q -> q.mul(p.at)).tint(p.tint));
            }
        }
        nanos += System.nanoTime() - t0;
    }

    private void direct(Matrix4f base) {
        Matrix4f view = RenderSystem.getModelViewMatrix();
        int n = pieces.size();
        GpuBuffer[] buffers = new GpuBuffer[n];
        GpuBufferSlice[] uniforms = new GpuBufferSlice[n];
        int most = 0;
        boolean anyClear = false, anyGlow = false;
        float time = (System.currentTimeMillis() % 1_000_000L) / 1000f;
        Vector3f extra = new Vector3f(light, aura != 0 ? -1f : glint, time);
        for (int i = 0; i < n; i++) {
            Piece p = pieces.get(i);
            buffers[i] = p.mesh.buffer();
            if (buffers[i] == null) {
                continue;
            }
            int c = aura != 0 ? aura : p.tint;
            uniforms[i] = RenderSystem.getDynamicUniforms().write(new Matrix4f(view).mul(base).mul(p.at),
                    new Vector4f(((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f, (c >>> 24) / 255f), extra, view);
            most = Math.max(most, p.mesh.solid + p.mesh.clear + p.mesh.glow);
            anyClear |= p.mesh.clear > 0;
            anyGlow |= p.mesh.glow > 0;
        }
        if (most == 0) {
            return;
        }
        RenderSystem.ShapeIndexBuffer shapes = RenderSystem.getSequentialBuffer(VertexFormat.DrawMode.QUADS);
        GpuBuffer index = shapes.getIndexBuffer(most * 6);
        Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
        GpuTextureView color = RenderSystem.outputColorTextureOverride != null ? RenderSystem.outputColorTextureOverride : fb.getColorAttachmentView();
        GpuTextureView depth = RenderSystem.outputDepthTextureOverride != null ? RenderSystem.outputDepthTextureOverride : fb.getDepthAttachmentView();
        net.minecraft.client.texture.AbstractTexture world = around == null ? null : MinecraftClient.getInstance().getTextureManager().getTexture(around);
        try (RenderPass pass = RenderSystem.getDevice().createCommandEncoder()
                .createRenderPass(() -> "Aqua models", color, OptionalInt.empty(), depth, OptionalDouble.empty())) {
            ScissorState scissor = RenderSystem.getScissorStateForRenderTypeDraws();
            if (scissor.isEnabled()) {
                pass.enableScissor(scissor.getX(), scissor.getY(), scissor.getWidth(), scissor.getHeight());
            }
            if (aura != 0) {
                step(pass, ModelPipelines.GLOW, buffers, uniforms, index, shapes.getIndexType(), 3);
                return;
            }
            if (world != null) {
                pass.bindTexture("Around", world.getGlTextureView(), RenderSystem.getSamplerCache().get(com.mojang.blaze3d.textures.AddressMode.REPEAT,
                        com.mojang.blaze3d.textures.AddressMode.CLAMP_TO_EDGE, com.mojang.blaze3d.textures.FilterMode.LINEAR, com.mojang.blaze3d.textures.FilterMode.LINEAR, false));
            }
            step(pass, world != null ? ModelPipelines.SOLID_WORLD : ModelPipelines.SOLID, buffers, uniforms, index, shapes.getIndexType(), 0);
            if (anyClear) {
                step(pass, ModelPipelines.CLEAR_DEPTH, buffers, uniforms, index, shapes.getIndexType(), 1);
                step(pass, world != null ? ModelPipelines.CLEAR_WORLD : ModelPipelines.CLEAR, buffers, uniforms, index, shapes.getIndexType(), 1);
            }
            if (anyGlow) {
                step(pass, ModelPipelines.GLOW, buffers, uniforms, index, shapes.getIndexType(), 2);
            }
        }
    }

    /** @param part 0 solid, 1 clear, 2 glow shells, 3 solid and clear */
    private void step(RenderPass pass, RenderPipeline pipeline, GpuBuffer[] buffers, GpuBufferSlice[] uniforms, GpuBuffer index,
                      VertexFormat.IndexType type, int part) {
        pass.setPipeline(pipeline);
        RenderSystem.bindDefaultUniforms(pass);
        pass.setIndexBuffer(index, type);
        for (int i = 0; i < buffers.length; i++) {
            GpuMesh g = pieces.get(i).mesh;
            int first = part == 1 ? g.solid : part == 2 ? g.solid + g.clear : 0;
            int count = part == 0 ? g.solid : part == 1 ? g.clear : part == 2 ? g.glow : g.solid + g.clear;
            if (buffers[i] == null || count == 0) {
                continue;
            }
            pass.setUniform("DynamicTransforms", uniforms[i]);
            pass.setVertexBuffer(0, buffers[i]);
            // Faces are four vertices each, so the start is given as a base vertex.
            pass.drawIndexed(first * 4, 0, count * 6, 1);
            quadsDrawn += count;
        }
    }
}
