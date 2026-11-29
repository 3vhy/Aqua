package dev.aqua.client.mixin;

import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Whether an entity's nametag is shown (used by the in-game tests of Nametags). */
@Mixin(EntityRenderer.class)
public interface EntityRendererInvoker {
    @Invoker("hasLabel")
    boolean aqua$hasLabel(Entity entity, double squaredDistanceToCamera);
}
