package dev.aqua.client.registry;

import dev.aqua.client.module.Module;

import java.util.List;

/** Modules for seasonal features and the title screen. */
public final class SeasonModules {
    private SeasonModules() {}

    public static void add(List<Module> m) {
        dev.aqua.client.gui.home.LastPlayed.init();
    }
}
