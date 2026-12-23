package dev.aqua.client.render;

import dev.aqua.client.cosmetic.weapon.WeaponLook;
import org.jetbrains.annotations.Nullable;

/** Set on an item render state that is to be drawn as an Aqua 3D weapon (see WeaponStateMixin). */
public interface WeaponMark {
    void aqua$setWeapon(@Nullable WeaponLook look);

    @Nullable
    WeaponLook aqua$weapon();
}
