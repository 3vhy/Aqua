package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.cosmetic.HitFx;
import dev.aqua.client.module.cosmetic.KillEffects;
import dev.aqua.client.module.cosmetic.PlayerTrail;
import dev.aqua.client.module.cosmetic.SwingTrails;
import net.minecraft.client.option.Perspective;

import java.util.Locale;

/** World effects seen while they happen: hits, falls, trails, jumps and what drifts through the air. */
public final class EffectsSection extends Section {
    private void view(Perspective p) {
        context.runOnClient(mc -> mc.options.setPerspective(p));
    }

    private void home(float yaw, float pitch) {
        command(String.format(Locale.ROOT, "tp @a 0.5 -60 0.5 %.1f %.1f", yaw, pitch));
        ticks(4);
    }

    private void jump() {
        context.getInput().holdKeyFor(o -> o.jumpKey, 2);
    }

    private void husk(double x, double z, int health) {
        command(String.format(Locale.ROOT, "summon minecraft:husk %.1f -60 %.1f {NoAI:1b,Health:%df,Rotation:[180f,0f]}", x, z, health));
        ticks(8);
    }

    @Override
    protected void run() {
        int before = problems();
        command("gamerule advance_time false");
        command("time set 13000");
        command("weather clear");
        command("gamemode creative @a");
        enable("custom_sky", false);
        // A small place to look at: grass, a wall, a tree, water.
        command("fill -6 -60 9 6 -57 9 minecraft:stone_bricks");
        command("fill -5 -60 5 -5 -57 5 minecraft:oak_log");
        command("fill -7 -56 3 -3 -54 7 minecraft:oak_leaves[persistent=true]");
        command("fill 3 -61 4 6 -61 7 minecraft:water");
        command("item replace entity @a hotbar.0 with minecraft:diamond_sword");
        context.runOnClient(mc -> {
            mc.options.hudHidden = true;
            mc.player.getInventory().setSelectedSlot(0);
        });
        fights();
        trails();
        air();
        screen();
        building();
        context.runOnClient(mc -> {
            mc.options.hudHidden = false;
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        });
        command("fill -7 -60 3 6 -54 9 minecraft:air");
        command("fill 3 -61 4 6 -61 7 minecraft:grass_block");
        command("clear @a");
        noProblemsSince(before, "World effects");
    }

    private void fights() {
        view(Perspective.FIRST_PERSON);
        home(0, 12);
        enable("hit_fx", true);
        enable("hit_particles", true);
        for (HitFx.Style s : HitFx.Style.values()) {
            set("hit_fx", "style", "\"" + s.name() + "\"");
            husk(0.5, 3.0, 20);
            context.getInput().pressKey(o -> o.attackKey);
            ticks(2);
            int on = context.computeOnClient(mc -> Aqua.modules().get(HitFx.class).active());
            shot("e_hit_" + s.name().toLowerCase(Locale.ROOT) + "_a");
            ticks(4);
            shot("e_hit_" + s.name().toLowerCase(Locale.ROOT) + "_b");
            check(on > 0, "Hit FX " + s + " plays when you hit");
            command("kill @e[type=minecraft:husk]");
            command("kill @e[type=minecraft:item]");
            ticks(24);
        }
        enable("hit_fx", false);
        enable("hit_particles", false);
        enable("swing_trails", true);
        for (SwingTrails.Style s : SwingTrails.Style.values()) {
            set("swing_trails", "style", "\"" + s.name() + "\"");
            context.getInput().pressKey(o -> o.attackKey);
            ticks(3);
            int on = context.computeOnClient(mc -> Aqua.modules().get(SwingTrails.class).active());
            shot("e_swing_" + s.name().toLowerCase(Locale.ROOT));
            check(on > 0, "Swing trail " + s + " follows a swing");
            ticks(15);
        }
        enable("swing_trails", false);
        enable("kill_effects", true);
        set("kill_effects", "sound", "false");
        for (KillEffects.Effect k : KillEffects.Effect.values()) {
            set("kill_effects", "effect", "\"" + k.name() + "\"");
            husk(0.5, 3.0, 1);
            int n = context.computeOnClient(mc -> Aqua.modules().get(KillEffects.class).triggered());
            context.getInput().pressKey(o -> o.attackKey);
            context.waitFor(mc -> Aqua.modules().get(KillEffects.class).triggered() > n, 60);
            ticks(3);
            shot("e_kill_" + k.name().toLowerCase(Locale.ROOT) + "_a");
            ticks(9);
            shot("e_kill_" + k.name().toLowerCase(Locale.ROOT) + "_b");
            pass("Afterglow " + k + " plays where something falls");
            command("kill @e[type=minecraft:item]");
            ticks(35);
        }
        enable("kill_effects", false);
        enable("crystal_pulse", true);
        command("summon minecraft:end_crystal 0.5 -60 4.5 {ShowBottom:0b}");
        ticks(14);
        shot("e_crystal_pulse");
        command("kill @e[type=minecraft:end_crystal]");
        enable("crystal_pulse", false);
        enable("pop_effect", true);
        view(Perspective.THIRD_PERSON_FRONT);
        command("gamemode survival @a");
        command("item replace entity @a weapon.offhand with minecraft:totem_of_undying");
        ticks(5);
        command("damage @p 60 minecraft:generic");
        ticks(5);
        shot("e_pop_a");
        ticks(8);
        shot("e_pop_b");
        enable("pop_effect", false);
        enable("damage_fx", true);
        view(Perspective.FIRST_PERSON);
        ticks(30);
        command("damage @p 3 minecraft:generic");
        ticks(3);
        shot("e_damage");
        enable("damage_fx", false);
        command("gamemode creative @a");
        command("effect clear @a");
        ticks(20);
    }

    private void trails() {
        view(Perspective.THIRD_PERSON_BACK);
        enable("player_trail", true);
        for (PlayerTrail.Style s : PlayerTrail.Style.values()) {
            home(-60, 25);
            set("player_trail", "trail_style", "\"" + s.name() + "\"");
            context.getInput().holdKeyFor(o -> o.forwardKey, 16);
            shot("e_trail_" + s.name().toLowerCase(Locale.ROOT));
            int marks = context.computeOnClient(mc -> Aqua.modules().get(PlayerTrail.class).marks());
            check(marks > 0 || s == PlayerTrail.Style.SPARKLES, "Player Trail " + s + " leaves marks (" + marks + ")");
        }
        enable("player_trail", false);
        enable("dash_trail", true);
        for (String s : new String[]{"RIBBON", "TWIN", "COMET"}) {
            home(-60, 15);
            set("dash_trail", "style", "\"" + s + "\"");
            context.getInput().holdKey(o -> o.sprintKey);
            context.getInput().holdKeyFor(o -> o.forwardKey, 16);
            context.getInput().releaseKey(o -> o.sprintKey);
            shot("e_dash_" + s.toLowerCase(Locale.ROOT));
        }
        enable("dash_trail", false);
        home(0, 25);
        enable("jump_circles", true);
        for (String s : new String[]{"GLOW", "CLASSIC", "RUNE", "ELECTRIC"}) {
            set("jump_circles", "ring_style", "\"" + s + "\"");
            jump();
            ticks(5);
            shot("e_jump_" + s.toLowerCase(Locale.ROOT));
            ticks(25);
        }
        enable("jump_circles", false);
        enable("jump_effects", true);
        jump();
        ticks(4);
        shot("e_jump_effects");
        ticks(20);
        enable("jump_effects", false);
        enable("shockwave", true);
        jump();
        ticks(16);
        shot("e_shockwave_a");
        ticks(6);
        shot("e_shockwave_b");
        enable("shockwave", false);
        view(Perspective.FIRST_PERSON);
        home(0, -12);
        enable("projectile_trails", true);
        command("item replace entity @a weapon.mainhand with minecraft:ender_pearl 16");
        ticks(12);
        context.getInput().pressKey(o -> o.useKey);
        ticks(7);
        shot("e_projectile");
        enable("projectile_trails", false);
        ticks(30);
        command("clear @a");
    }

    private void air() {
        home(20, 0);
        enable("ambience", true);
        for (String s : new String[]{"CHERRY", "AUTUMN", "SNOW", "HALLOWEEN"}) {
            set("ambience", "theme", "\"" + s + "\"");
            ticks(45);
            shot("e_ambience_" + s.toLowerCase(Locale.ROOT));
        }
        enable("ambience", false);
        for (String id : new String[]{"fireflies", "wind"}) {
            enable(id, true);
            ticks(40);
            shot("e_" + id);
            enable(id, false);
        }
        home(0, -35);
        enable("floating_cubes", true);
        ticks(5);
        shot("e_cubes_night");
        command("time set 3000");
        ticks(5);
        shot("e_cubes_day");
        enable("floating_cubes", false);
        view(Perspective.THIRD_PERSON_FRONT);
        home(0, 5);
        enable("particles", true);
        for (var v : ((dev.aqua.client.setting.EnumSetting<?>) setting("particles", "aura_style")).get().getDeclaringClass().getEnumConstants()) {
            set("particles", "aura_style", "\"" + v.name() + "\"");
            ticks(30);
            shot("e_motes_" + v.name().toLowerCase(Locale.ROOT));
        }
        enable("particles", false);
        enable("glass", true);
        ticks(5);
        shot("e_glass_skin");
        enable("glass", false);
        view(Perspective.FIRST_PERSON);
    }

    private void screen() {
        home(15, 8);
        command("summon minecraft:pig 1.5 -60 4.5 {NoAI:1b,Rotation:[180f,0f]}");
        command("summon minecraft:cow -1.5 -60 5.5 {NoAI:1b,Rotation:[170f,0f]}");
        for (String id : new String[]{"bokeh", "chroma", "cyberspace", "cute_world"}) {
            enable(id, true);
            ticks(20);
            shot("e_" + id);
            enable(id, false);
        }
        enable("glass_floor", true);
        set("glass_floor", "when", "\"ALWAYS\"");
        ticks(20);
        shot("e_glass_floor");
        enable("glass_floor", false);
        command("kill @e[type=minecraft:pig]");
        command("kill @e[type=minecraft:cow]");
    }

    private void building() {
        home(0, 30);
        command("item replace entity @a weapon.mainhand with minecraft:polished_andesite 64");
        ticks(5);
        enable("place_animation", true);
        set("place_animation", "grow_ms", "1200");
        for (String s : new String[]{"SMOOTH_SCALE", "ELASTIC", "GLOW"}) {
            set("place_animation", "mode", "\"" + s + "\"");
            int before = context.computeOnClient(mc -> dev.aqua.client.module.visual.PlaceAnimation.skipped());
            context.getInput().pressKey(o -> o.useKey);
            ticks(5);
            int left = context.computeOnClient(mc -> dev.aqua.client.module.visual.PlaceAnimation.skipped()) - before;
            check(left > 0, "Place Animation " + s + ": the finished block is not in the world yet while it grows (" + left + ")");
            shot("e_place_" + s.toLowerCase(Locale.ROOT));
            ticks(25);
            command("fill -3 -60 1 3 -56 4 minecraft:air");
            ticks(5);
        }
        enable("place_animation", false);
    }
}
