package dev.aqua.client.cosmetic;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.visual.Skeleton;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;

/** Draws the Skeleton module's bones on players (depth tested, like the player itself). */
public final class SkeletonFeature extends FeatureRenderer<PlayerEntityRenderState, PlayerEntityModel> {
    public SkeletonFeature(FeatureRendererContext<PlayerEntityRenderState, PlayerEntityModel> context) {
        super(context);
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, PlayerEntityRenderState state, float limbAngle,
                       float limbDistance) {
        if (Aqua.modules() == null) {
            return;
        }
        Skeleton sk = Aqua.modules().get(Skeleton.class);
        if (sk == null || !sk.appliesTo(state)) {
            return;
        }
        Look look = Look.of(state);
        if (look != null && look.character() != null) {
            return; // a 3D character has no human bones
        }
        sk.submit(state.squaredDistanceToCamera < 20 * 20, matrices, getContextModel(), queue);
    }
}
