package dev.aqua.client.mixin;

import net.minecraft.client.render.item.ItemRenderState;
import net.minecraft.client.render.model.json.Transformation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads where an item layer is drawn and whether it shines, so 3D models take exactly its place. */
@Mixin(ItemRenderState.LayerRenderState.class)
public interface ItemLayerAccessor {
    @Accessor("transform")
    Transformation aqua$transform();

    @Accessor("glint")
    ItemRenderState.Glint aqua$glint();
}
