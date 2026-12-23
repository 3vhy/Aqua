package dev.aqua.client.registry;

import dev.aqua.client.module.Module;
import dev.aqua.client.module.cosmetic.WeaponSkins;

import java.util.List;

/** Modules built on the detailed 3D models. */
public final class ModelModules {
    private ModelModules() {}

    public static void add(List<Module> m) {
        m.add(new WeaponSkins());
    }
}
