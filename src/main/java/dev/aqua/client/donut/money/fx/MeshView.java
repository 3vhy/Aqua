package dev.aqua.client.donut.money.fx;

import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.cosmetic.ModelBatch;
import dev.aqua.client.render.world.FxLayers;
import net.fabricmc.fabric.api.client.rendering.v1.SpecialGuiElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.SpecialGuiElementRenderer;
import net.minecraft.client.gui.render.state.special.SpecialGuiElementRenderState;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

import java.util.function.Consumer;

/**
 * Lit 3D models inside the 2D interface (a spinning coin in the banner, the dice on the table, an
 * auctioned item). The model is drawn into its own picture at full resolution, then placed like any
 * other element, clipped and layered with the rest.
 */
public final class MeshView {
    private MeshView() {}

    /** @param span how many model pixels fit from the centre to the nearer edge */
    private record State(int x1, int y1, int x2, int y2, float unit, Consumer<MatrixStack> turn, @Nullable Consumer<Mesh> mesh, @Nullable ItemRenderState item,
                         @Nullable ModelBatch batch, @Nullable ScreenRect scissorArea) implements SpecialGuiElementRenderState {
        @Override
        public float scale() {
            return 1f;
        }

        @Override
        public ScreenRect bounds() {
            return SpecialGuiElementRenderState.createBounds(x1, y1, x2, y2, scissorArea);
        }
    }

    private static final class Renderer extends SpecialGuiElementRenderer<State> {
        private Renderer(VertexConsumerProvider.Immediate v) {
            super(v);
        }

        @Override
        public Class<State> getElementClass() {
            return State.class;
        }

        @Override
        protected float getYOffset(int height, int windowScaleFactor) {
            return height / 2f;
        }

        @Override
        protected String getName() {
            return "aqua mesh";
        }

        @Override
        protected void render(State s, MatrixStack ms) {
            var game = MinecraftClient.getInstance().gameRenderer;
            // The base class mirrors z; undo it, so models face the viewer with -z as everywhere else.
            ms.scale(s.unit, s.unit, s.unit);
            s.turn.accept(ms);
            if (s.mesh != null) {
                game.getDiffuseLighting().setShaderLights(DiffuseLighting.Type.ENTITY_IN_UI);
                s.mesh.accept(new Mesh(ms.peek(), vertexConsumers.getBuffer(FxLayers.solid()), 1f));
                vertexConsumers.draw();
            }
            if (s.batch != null) {
                game.getDiffuseLighting().setShaderLights(DiffuseLighting.Type.ENTITY_IN_UI);
                s.batch.drawNow(ms.peek(), vertexConsumers.getBuffer(FxLayers.solid()));
                vertexConsumers.draw();
            }
            if (s.item != null) {
                ms.scale(1f, -1f, -1f);
                game.getDiffuseLighting().setShaderLights(s.item.isSideLit() ? DiffuseLighting.Type.ITEMS_3D : DiffuseLighting.Type.ITEMS_FLAT);
                var dispatcher = game.getEntityRenderDispatcher();
                s.item.render(ms, dispatcher.getQueue(), 0xF000F0, OverlayTexture.DEFAULT_UV, 0);
                dispatcher.render();
            }
        }
    }

    /** Must run while the mod starts, before the game builds its interface renderer. */
    public static void init() {
        SpecialGuiElementRegistry.register(ctx -> new Renderer(ctx.vertexConsumers()));
    }

    /**
     * Draws a model centred at (cx, cy) in the current coordinates.
     *
     * @param half  half the size of the square picture around it
     * @param scale interface units per model pixel
     */
    public static void mesh(DrawContext ctx, float cx, float cy, float half, float scale, Consumer<MatrixStack> pose, Consumer<Mesh> mesh) {
        add(ctx, cx, cy, half, scale, pose, mesh, null, null);
    }

    /** Draws ready-made model pieces centred at (cx, cy); see {@link #mesh}. */
    public static void batch(DrawContext ctx, float cx, float cy, float half, float scale, Consumer<MatrixStack> pose, ModelBatch batch) {
        if (!batch.isEmpty()) {
            add(ctx, cx, cy, half, scale, pose, null, null, batch);
        }
    }

    /** Draws an item as a real 3D model, {@code size} units tall. */
    public static void item(DrawContext ctx, ItemStack stack, float cx, float cy, float size, Consumer<MatrixStack> pose) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (stack.isEmpty()) {
            return;
        }
        ItemRenderState st = new ItemRenderState();
        mc.getItemModelManager().clearAndUpdate(st, stack, ItemDisplayContext.GUI, mc.world, mc.player, 0);
        add(ctx, cx, cy, size * 0.75f, size, pose, null, st, null);
    }

    private static void add(DrawContext ctx, float cx, float cy, float half, float scale, Consumer<MatrixStack> pose, @Nullable Consumer<Mesh> mesh,
                            @Nullable ItemRenderState item, @Nullable ModelBatch batch) {
        Matrix3x2f m = ctx.getMatrices();
        float k = (float) Math.sqrt(m.m00 * m.m00 + m.m01 * m.m01);
        Vector2f c = m.transformPosition(cx, cy, new Vector2f());
        // Whole interface units, so the picture lands on the pixel grid.
        int h = Math.max(1, (int) Math.ceil(half * k));
        int x = Math.round(c.x), y = Math.round(c.y);
        ScreenRect clip = ctx.scissorStack.peekLast();
        if (clip != null && clip.intersection(new ScreenRect(x - h, y - h, h * 2, h * 2)) == null) {
            return;
        }
        ctx.state.addSpecialElement(new State(x - h, y - h, x + h, y + h, scale * k, pose, mesh, item, batch, clip));
    }
}
