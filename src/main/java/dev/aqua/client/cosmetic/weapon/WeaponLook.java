package dev.aqua.client.cosmetic.weapon;

import dev.aqua.client.cosmetic.model.WeaponModels;
import net.minecraft.item.ItemDisplayContext;

/**
 * What to draw for an item.
 *
 * @param pull how far a bow or crossbow is drawn, 0..1
 * @param load what lies on the string
 * @param detail 1 for things close to you, less for others
 */
public record WeaponLook(WeaponModels.Kind kind, WeaponModels.Style style, WeaponModels.Tier tier, float pull, Load load, ItemDisplayContext context, float detail) {
    public enum Load { NONE, ARROW, ROCKET }
}
