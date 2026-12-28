package dev.aqua.client.cosmetic.wear;

import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.WearLayers;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Where a model's parts go. A model describes itself once (this part is solid, this part is glass, this
 * part is light) and can then be drawn on a player, in the world or in a preview.
 */
public abstract class WearCanvas {
    /** Drawn in this order: solid things first, then see-through ones, then light. */
    protected enum Order { SOLID, CLEAR, LIGHT }

    protected abstract void submit(RenderLayer layer, Order order, BiConsumer<MatrixStack.Entry, VertexConsumer> draw);

    protected abstract float light();

    public void solid(Consumer<Mesh> d) {
        submit(FxLayers.solid(), Order.SOLID, (e, vc) -> d.accept(new Mesh(e, vc, light())));
    }

    /** Lit and see-through. */
    public void glass(Consumer<Mesh> d) {
        submit(FxLayers.litTranslucent(), Order.CLEAR, (e, vc) -> d.accept(new Mesh(e, vc, light())));
    }

    /** Soft light: see {@link WearLayers#AURA}. */
    public void aura(Consumer<Mesh> d) {
        submit(WearLayers.AURA, Order.LIGHT, (e, vc) -> d.accept(new Mesh(e, vc, 1f)));
    }

    public void cutout(WearTex tex, Consumer<TexMesh> d) {
        textured(tex.id(), tex.tiles() ? WearLayers::tiled : WearLayers::cutout, Order.SOLID, d);
    }

    public void translucent(WearTex tex, Consumer<TexMesh> d) {
        textured(tex.id(), WearLayers::translucent, Order.CLEAR, d);
    }

    /** Textured cloth whose alpha is a glow map. */
    public void glowMap(@Nullable Identifier tex, Consumer<TexMesh> d) {
        textured(tex, WearLayers::glowMap, Order.SOLID, d);
    }

    private void textured(@Nullable Identifier id, java.util.function.Function<Identifier, RenderLayer> layer, Order order, Consumer<TexMesh> d) {
        if (id != null) {
            submit(layer.apply(id), order, (e, vc) -> d.accept(new TexMesh(e, vc, light())));
        }
    }

    /** Draws as part of an entity model, at the matrices' current place. */
    public static WearCanvas queue(OrderedRenderCommandQueue queue, MatrixStack matrices, float light) {
        return new WearCanvas() {
            @Override
            protected void submit(RenderLayer layer, Order order, BiConsumer<MatrixStack.Entry, VertexConsumer> draw) {
                queue.getBatchingQueue(order.ordinal()).submitCustom(matrices, layer, draw::accept);
            }

            @Override
            protected float light() {
                return light;
            }
        };
    }

    /** Draws straight into buffers (world effects). Layers must have buffers of their own, as in {@code FxBuffers}. */
    public static WearCanvas buffers(VertexConsumerProvider vcp, MatrixStack matrices, float light) {
        return new WearCanvas() {
            @Override
            protected void submit(RenderLayer layer, Order order, BiConsumer<MatrixStack.Entry, VertexConsumer> draw) {
                draw.accept(matrices.peek(), vcp.getBuffer(layer));
            }

            @Override
            protected float light() {
                return light;
            }
        };
    }
}
