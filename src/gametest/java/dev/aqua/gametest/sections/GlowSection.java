package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.cosmetic.HitParticles;
import dev.aqua.client.module.cosmetic.KillEffects;
import dev.aqua.client.module.cosmetic.Ripple;
import dev.aqua.client.module.visual.Fullbright;
import dev.aqua.client.render.RadianceShell;
import net.minecraft.client.option.Perspective;

/** Radiance, Afterglow's drifting light, Hit Splash, Ripple, Fullbright, HUD Hider and Low Fire. */
public final class GlowSection extends Section {
    private void home(float yaw, float pitch) {
        command(String.format(java.util.Locale.ROOT, "tp @a 0.5 -60 0.5 %.1f %.1f", yaw, pitch));
        ticks(4);
    }

    private long shells() {
        return context.computeOnClient(mc -> RadianceShell.drawn());
    }

    @Override
    protected void run() {
        int before = problems();
        context.runOnClient(mc -> {
            for (var m : Aqua.modules().all()) {
                m.setEnabled(false, false);
            }
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        });
        command("gamerule advance_time false");
        command("time set 13000");
        command("weather clear");
        command("gamemode creative @a");
        command("clear @a");
        command("kill @e[type=!player]");
        home(0, 8);
        // Radiance: mobs in the open, one behind a wall.
        enable("item_glow", true);
        command("summon minecraft:cow -1.6 -60 4.5 {NoAI:1b,Rotation:[150f,0f]}");
        command("summon minecraft:creeper 0.6 -60 4.8 {NoAI:1b,Rotation:[180f,0f]}");
        command("summon minecraft:zombie 2.6 -60 4.6 {NoAI:1b,Rotation:[200f,0f]}");
        ticks(12);
        long n = shells();
        ticks(4);
        check(shells() > n, "Radiance outlines the mobs you see and your hand");
        shot("glow_radiance");
        command("fill -4 -60 3 4 -57 3 minecraft:stone_bricks");
        ticks(8);
        shot("glow_radiance_wall");
        command("fill -4 -60 3 4 -57 3 minecraft:air");
        command("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        ticks(12);
        shot("glow_radiance_item");
        enable("item_glow", false);
        command("kill @e[type=!player]");
        ticks(25);
        // Hit Splash and Afterglow.
        enable("hit_particles", true);
        command("summon minecraft:husk 0.5 -60 3.0 {NoAI:1b,Health:20f,Rotation:[180f,0f]}");
        ticks(8);
        context.getInput().pressKey(o -> o.attackKey);
        ticks(2);
        check(context.computeOnClient(mc -> Aqua.modules().get(HitParticles.class).drops()) > 5, "Hit Splash throws drops");
        shot("glow_splash_a");
        ticks(5);
        shot("glow_splash_b");
        ticks(6);
        shot("glow_splash_c");
        enable("hit_particles", false);
        command("kill @e[type=!player]");
        ticks(30);
        enable("kill_effects", true);
        for (String mob : new String[]{"husk", "cow"}) {
            command("summon minecraft:" + mob + " 0.5 -60 3.2 {NoAI:1b,Health:1f,Rotation:[180f,0f]}");
            ticks(10);
            context.getInput().pressKey(o -> o.attackKey);
            context.waitFor(mc -> Aqua.modules().get(KillEffects.class).grains() > 0, 60);
            shot("glow_afterglow_" + mob + "_a");
            for (String at : new String[]{"b", "c", "d"}) {
                ticks(11);
                shot("glow_afterglow_" + mob + "_" + at);
            }
            pass("Afterglow turns a " + mob + " into drifting light");
            ticks(50);
            command("kill @e[type=!player]");
        }
        check(context.computeOnClient(mc -> Aqua.modules().get(KillEffects.class).grains()) == 0, "The light is gone after a moment");
        enable("kill_effects", false);
        // Ripple.
        enable("ripple", true);
        home(0, 38);
        long made = context.computeOnClient(mc -> Aqua.modules().get(Ripple.class).made());
        context.getInput().holdKeyFor(o -> o.forwardKey, 24);
        check(context.computeOnClient(mc -> Aqua.modules().get(Ripple.class).made()) >= made + 3, "Ripple answers the steps");
        shot("glow_ripple_first");
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.THIRD_PERSON_BACK));
        home(0, 30);
        context.getInput().holdKeyFor(o -> o.forwardKey, 18);
        shot("glow_ripple_third");
        context.getInput().holdKeyFor(o -> o.jumpKey, 2);
        ticks(15);
        shot("glow_ripple_land");
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));
        enable("ripple", false);
        // Bokeh: a cow in focus, blossoms and lamps behind it.
        command("time set 6000");
        command("fill -9 -60 16 9 -52 18 minecraft:cherry_leaves[persistent=true]");
        for (int i = 0; i < 14; i++) {
            command("setblock " + (i * 5 % 13 - 6) + " -60 " + (7 + i * 3 % 8) + " minecraft:" + (i % 3 == 0 ? "sea_lantern" : i % 3 == 1 ? "white_tulip" : "pink_tulip"));
        }
        command("summon minecraft:cow 0.5 -60 3.6 {NoAI:1b,Rotation:[140f,0f]}");
        enable("bokeh", true);
        home(0, 10);
        ticks(24);
        shot("glow_bokeh_cow");
        home(0, 0);
        command("kill @e[type=minecraft:cow]");
        ticks(40);
        shot("glow_bokeh_far");
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT));
        home(180, 5);
        ticks(16);
        shot("glow_bokeh_you");
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));
        enable("bokeh", false);
        command("fill -9 -60 5 9 -52 18 minecraft:air");
        // Fullbright.
        command("time set 18000");
        home(0, 5);
        ticks(20);
        shot("glow_dark");
        enable("fullbright", true);
        ticks(30);
        shot("glow_bright");
        check(context.computeOnClient(mc -> Aqua.modules().get(Fullbright.class).amount()) > 0.9f, "Fullbright lights up the night in your own world");
        enable("fullbright", false);
        command("time set 3000");
        // HUD Hider: each part away on its own.
        command("gamemode survival @a");
        command("scoreboard objectives add aqua_t dummy \"Board\"");
        command("scoreboard players set Player0 aqua_t 3");
        command("scoreboard objectives setdisplay sidebar aqua_t");
        ticks(10);
        shot("glow_hud_all");
        enable("hud_hider", true);
        for (String part : new String[]{"hotbar", "health", "experience", "crosshair"}) {
            set("hud_hider", part, "true");
        }
        ticks(6);
        shot("glow_hud_none");
        pass("HUD Hider runs with every part switched off");
        enable("hud_hider", false);
        command("scoreboard objectives remove aqua_t");
        command("gamemode creative @a");
        noProblemsSince(before, "Glow effects: no recovered errors");
    }
}
