package dev.aqua.client.registry;

import dev.aqua.client.module.Module;
import dev.aqua.client.spatial.AirWindows;
import dev.aqua.client.spatial.vr.VrMode;

import java.util.List;

/** Modules for the menu in the air and VR mode. */
public final class SpatialModules {
    private SpatialModules() {}

    public static void add(List<Module> m) {
        m.add(new AirWindows());
        m.add(new VrMode());
        AirWindows.init();
    }
}
