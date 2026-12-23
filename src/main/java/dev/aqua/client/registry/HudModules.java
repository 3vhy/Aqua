package dev.aqua.client.registry;

import dev.aqua.client.hud.widgets.BlockInfoWidget;
import dev.aqua.client.hud.widgets.CooldownsWidget;
import dev.aqua.client.hud.widgets.PickupLogWidget;
import dev.aqua.client.module.Module;
import dev.aqua.client.module.info.ArmourAlert;
import dev.aqua.client.module.info.FoodPreview;

import java.util.List;

/** Modules for the custom hotbar and newer HUD widgets. */
public final class HudModules {
    private HudModules() {}

    public static void add(List<Module> m) {
        m.add(new PickupLogWidget());
        m.add(new BlockInfoWidget());
        m.add(new CooldownsWidget());
        m.add(new FoodPreview());
        m.add(new ArmourAlert());
    }
}
