package dev.aqua.client.stream.show;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.command.OrderedRenderCommandQueueImpl;
import net.minecraft.client.render.command.RenderDispatcher;
import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemDisplayContext;
import net.minecraft.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** Draws a real item model (glint, enchantments and all) in a {@link StageView} or in the world. */
public final class StageItem {
    private static final ItemRenderState STATE = new ItemRenderState();
    @Nullable private static RenderDispatcher dispatcher;
    @Nullable private static VertexConsumerProvider.Immediate immediate;

    private StageItem() {}

    /** The item, one unit tall, centred on the matrix's origin. */
    public static void draw(MatrixStack ms, ItemStack stack) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (stack.isEmpty()) {
            return;
        }
        if (dispatcher == null) {
            immediate = mc.getBufferBuilders().getEntityVertexConsumers();
            dispatcher = new RenderDispatcher(new OrderedRenderCommandQueueImpl(), mc.getBlockRenderManager(), immediate, mc.getAtlasManager(),
                    mc.getBufferBuilders().getOutlineVertexConsumers(), mc.getBufferBuilders().getEffectVertexConsumers(), mc.textRenderer);
        }
        STATE.clear();
        mc.getItemModelManager().clearAndUpdate(STATE, stack, ItemDisplayContext.FIXED, mc.world, null, 0);
        ms.push();
        STATE.render(ms, dispatcher.getQueue(), LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, 0);
        ms.pop();
        dispatcher.render();
        immediate.draw();
    }
}
