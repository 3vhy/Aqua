package dev.aqua.client.mixin;

import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Nametags tests: the id of a player's absorption value in its synced data. */
@Mixin(PlayerEntity.class)
public interface PlayerEntityAccessor {
    @Accessor("ABSORPTION_AMOUNT")
    static TrackedData<Float> aqua$absorptionKey() {
        throw new AssertionError();
    }
}
