package dev.aqua.client.registry;

import dev.aqua.client.module.Module;

import java.util.List;

/** Modules for Donut SMP tools. */
public final class DonutModules {
    private DonutModules() {}

    public static void add(List<Module> m) {
        m.add(new dev.aqua.client.donut.money.PaymentsModule());
        m.add(new dev.aqua.client.donut.money.PayModule());
        m.add(new dev.aqua.client.donut.money.PayEffects());
        m.add(new dev.aqua.client.donut.money.AuctionHost());
        m.add(new dev.aqua.client.donut.money.AuctionHud());
    }
}
