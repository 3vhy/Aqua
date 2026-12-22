package dev.aqua.client.registry;

import dev.aqua.client.module.Module;
import dev.aqua.client.spatial.AirWindows;

import java.util.List;

/** Modules for the menu in the air and VR mode. */
public final class SpatialModules {
    private SpatialModules() {}

    public static void add(List<Module> m) {
        m.add(new AirWindows());
        AirWindows.init();
    }
}
