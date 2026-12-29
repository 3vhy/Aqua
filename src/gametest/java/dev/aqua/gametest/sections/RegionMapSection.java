package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.donut.Regions;
import dev.aqua.client.hud.widgets.RegionMapWidget;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.StringSetting;
import dev.aqua.client.util.Place;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The region map: Donut SMP's regions, you, your waypoints and your last death. */
public final class RegionMapSection extends Section {
    private static RegionMapWidget map() {
        return Aqua.modules().get(RegionMapWidget.class);
    }

    private void kind(String k) {
        context.runOnClient(mc -> ((EnumSetting<?>) setting("region_map", "map")).fromJson(new com.google.gson.JsonPrimitive(k)));
    }

    private void across(double n) {
        context.runOnClient(mc -> ((NumberSetting) setting("region_map", "across")).set(n));
    }

    private static String at(double x, double z) {
        Regions.Region r = Regions.at(x, z);
        return r == null ? "outside" : r.number() + " " + r.zone().displayName();
    }

    @Override
    protected void run() {
        int before = problems();
        String[][] known = {{"0", "0", "5 NA East"}, {"-200000", "-200000", "82 Oceania"}, {"200000", "200000", "99 EU Central"}, {"30000", "30000", "7 EU Central"},
                {"-100000", "50000", "17 EU West"}, {"-100000", "0", "72 Asia"}, {"-50000", "-50000", "3 NA West"}, {"225001", "0", "outside"}, {"0", "-225001", "outside"}};
        for (String[] k : known) {
            check(at(Double.parseDouble(k[0]), Double.parseDouble(k[1])).equals(k[2]), "Region at " + k[0] + " " + k[1] + ": " + at(Double.parseDouble(k[0]), Double.parseDouble(k[1])));
        }
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < 81; i++) {
            seen.add(Regions.cell(i % 9, i / 9).number());
        }
        check(seen.size() == 81, "All 81 regions have a number of their own");
        context.getInput().resizeWindow(1600, 900);
        command("gamemode creative @a");
        command("tp @a 61200.5 -60 40800.5 150 8");
        ticks(60);
        List<String> on0 = context.computeOnClient(mc -> Aqua.modules().all().stream().filter(m -> m.isEnabled()).map(m -> m.id()).toList());
        context.runOnClient(mc -> {
            Aqua.modules().all().forEach(m -> m.setEnabled(false, false));
            Aqua.modules().byId("hud").setEnabled(true, false);
            map().setEnabled(true, false);
            String w = Place.world();
            StringBuilder b = new StringBuilder();
            for (String p : new String[]{"Home§60000.5§64.0§40000.5", "Mob farm§64400.5§64.0§39000.5", "Shop§-120000.5§64.0§-90000.5", "Trap§90000.5§64.0§-160000.5", "Old base§-60000.5§64.0§130000.5"}) {
                b.append(b.isEmpty() ? "" : "¶").append(p).append("§minecraft:overworld§").append(w);
            }
            b.append("¶Elsewhere§0§64§0§minecraft:overworld§server:other").append("¶Fortress§0§64§0§minecraft:the_nether§").append(w);
            ((StringSetting) setting("waypoints", "data")).set(b.toString());
        });
        kind("DONUT");
        ticks(10);
        shot("region_donut");
        List<String> on = context.computeOnClient(mc -> map().drawn().stream().map(RegionMapWidget.Pin::name).toList());
        check(on.equals(List.of("Home", "Mob farm", "Old base", "Trap", "Shop")), "Your waypoints of this world are on the map, nearest first: " + on);
        across(3);
        ticks(6);
        shot("region_donut_near");
        across(9);
        context.runOnClient(mc -> Aqua.modules().byId("death_waypoints").setEnabled(true, false));
        command("gamemode survival @a");
        command("kill @a");
        ticks(20);
        context.runOnClient(mc -> mc.player.requestRespawn());
        for (int i = 0; i < 80 && context.computeOnClient(mc -> mc.currentScreen != null); i++) {
            ticks(5);
        }
        ticks(10);
        command("gamemode creative @a");
        check(context.computeOnClient(mc -> map().drawn().stream().anyMatch(p -> p.name().equals("Last death") && Math.abs(p.x() - 61200) < 3)), "Your last death is on the map");
        shot("region_death");
        context.runOnClient(mc -> Aqua.modules().byId("streamer_mode").setEnabled(true, false));
        ticks(6);
        shot("region_streamer");
        check(context.computeOnClient(mc -> map().drawn().isEmpty()), "Streamer Mode hides you and your places");
        context.runOnClient(mc -> Aqua.modules().byId("streamer_mode").setEnabled(false, false));
        kind("AUTO");
        ticks(6);
        shot("region_grid");
        context.runOnClient(mc -> {
            ((StringSetting) setting("waypoints", "data")).set("");
            Aqua.modules().byId("death_waypoints").setEnabled(false, false);
            Aqua.modules().all().forEach(m -> m.setEnabled(on0.contains(m.id()), false));
        });
        check(problems() == before, "Region map: no recovered errors");
    }
}
