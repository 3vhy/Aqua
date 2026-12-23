package dev.aqua.client.registry;

import dev.aqua.client.donut.kit.ScreenModule;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.trapping.Arrows;
import dev.aqua.client.trapping.Carts;
import dev.aqua.client.trapping.DeathAlerts;
import dev.aqua.client.trapping.Fuses;
import dev.aqua.client.trapping.RailTimer;
import dev.aqua.client.trapping.TargetCard;
import dev.aqua.client.trapping.TrapKit;
import dev.aqua.client.trapping.TrapPlanner;
import dev.aqua.client.trapping.TrapStatus;
import dev.aqua.client.trapping.TrapZone;

import java.util.List;

/** Modules for Trapping: they inform, they never act. */
public final class TrappingModules {
    private TrappingModules() {}

    public static void add(List<Module> m) {
        m.add(new ScreenModule("trap_planner", "Trap Planner", "Set a zone, run a countdown, tick off a checklist and see who died, in one window.",
                Category.TRAPPING, p -> new TrapPlanner("plan", p), "trap", "plan", "zone", "checklist", "countdown"));
        m.add(new TrapStatus());
        m.add(new TrapZone());
        m.add(new TargetCard());
        m.add(new Carts());
        m.add(new Fuses());
        m.add(new RailTimer());
        m.add(new Arrows());
        m.add(new TrapKit());
        m.add(new DeathAlerts());
    }
}
