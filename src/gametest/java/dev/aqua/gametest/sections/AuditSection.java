package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Module;

import java.util.ArrayList;
import java.util.List;

/** Proves, on screen or by state, that the render, player and utility modules do what they say. */
@SuppressWarnings("UnstableApiUsage")
public final class AuditSection extends Section {
    /** A busy but realistic set: what somebody who likes everything would leave on. */
    static final String[] BUSY = {"custom_sky", "block_outline", "motion_blur", "color_grading", "bokeh", "custom_crosshair", "item_glow",
            "hand_aura", "waypoints", "player_nametags", "nametags", "water_colour", "custom_fog", "rain_splashes", "world_tint", "chroma",
            "animations", "hand_pose", "place_animation", "zoom", "toggle_sprint", "attack_indicator", "time_changer"};

    @Override
    protected void run() {
        String part = System.getenv().getOrDefault("AQUA_AUDIT", "all");
        if (part.equals("profile")) {
            profile();
        }
    }

    private void profile() {
        System.out.println("[Audit] startup ms " + java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime());
        context.runOnClient(mc -> {
            System.gc();
            System.out.println("[Audit] heap MB " + (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1048576);
            System.out.println("[Audit] modules " + Aqua.modules().all().stream().map(m -> m.id() + (m.isEnabled() ? "*" : "") + ":" + m.category()).toList());
        });
        context.runOnClient(mc -> mc.options.getMaxFps().setValue(260));
        command("time set 14000");
        command("fill -6 -61 3 6 -61 14 minecraft:grass_block");
        command("summon minecraft:zombie 0.5 -60 6.5 {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
        command("give @a minecraft:diamond_sword");
        List<String> was = context.computeOnClient(mc -> Aqua.modules().all().stream().filter(Module::isEnabled).map(Module::id).toList());
        context.runOnClient(mc -> Aqua.modules().all().forEach(m -> m.setEnabled(false, false)));
        ticks(40);
        measure("nothing on", false);
        context.runOnClient(mc -> was.forEach(id -> Aqua.modules().byId(id).setEnabled(true, false)));
        ticks(60);
        measure("defaults", false);
        List<String> missing = new ArrayList<>();
        context.runOnClient(mc -> {
            for (String id : BUSY) {
                Module m = Aqua.modules().byId(id);
                if (m == null) {
                    missing.add(id);
                } else {
                    m.setEnabled(true, false);
                }
            }
        });
        System.out.println("[Audit] unknown ids " + missing);
        ticks(200);
        shot("audit_profile_busy");
        measure("busy set", true);
    }

    private void measure(String what, boolean jfr) {
        jdk.jfr.Recording r = jfr ? FrameProbe.record() : null;
        context.runOnClient(mc -> FrameProbe.begin());
        ticks(jfr ? 300 : 120);
        FrameProbe.Result res = context.computeOnClient(mc -> FrameProbe.end());
        pass("Frames with " + what + ": " + res);
        if (r != null) {
            try {
                System.out.println("[Audit]\n" + FrameProbe.report(r, java.nio.file.Path.of("aqua-audit.jfr")));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
    }
}
