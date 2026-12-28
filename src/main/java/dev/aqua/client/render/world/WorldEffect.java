package dev.aqua.client.render.world;

import net.minecraft.client.render.VertexConsumerProvider;

/** A module that draws in the world. */
public interface WorldEffect {
    /** AFTER: over the depth-aware pass (Cyberspace and its relatives), which paints over whatever leaves no depth. */
    enum Phase { SKY, WORLD, AFTER }

    default Phase phase() {
        return Phase.WORLD;
    }

    void renderWorld(Fx fx, VertexConsumerProvider vcp);
}
