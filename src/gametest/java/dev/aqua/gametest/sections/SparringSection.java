package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.spar.Sparring;

/** The sparring bots: each fights in its own way, rounds are counted, and nobody dies of practice. */
public final class SparringSection extends Section {
    private void on(String id, String... settings) {
        context.runOnClient(mc -> {
            var m = Aqua.modules().byId(id);
            m.resetToDefaults();
            for (int i = 0; i < settings.length; i += 2) {
                setting(id, settings[i]).fromJson(com.google.gson.JsonParser.parseString(settings[i + 1]));
            }
            m.setEnabled(true, false);
        });
    }

    private void off(String id) {
        context.runOnClient(mc -> Aqua.modules().byId(id).setEnabled(false, false));
        ticks(2);
    }

    private int[] report() {
        return context.computeOnClient(mc -> Aqua.modules().get(Sparring.class).report());
    }

    private int[] score() {
        return context.computeOnClient(mc -> Aqua.modules().get(Sparring.class).score());
    }

    private void begin(String bot) {
        off("sparring");
        ticks(4);
        command("tp @a 0.5 -60 0.5 0 5");
        command("effect clear @a");
        command("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        ticks(4);
        on("sparring", "bot", "\"" + bot + "\"", "level", "\"HARD\"", "rounds", "10");
        ticks(12);
        check(report() != null, bot + ": it stands before you");
        ticks(58);
    }

    /** Waits until {@code n} of the report is at least {@code most}, for as long as {@code ticks}. */
    private boolean until(int n, int most, int ticks) {
        for (int i = 0; i < ticks; i += 5) {
            int[] r = report();
            if (r != null && r[n] >= most) {
                return true;
            }
            ticks(5);
        }
        return false;
    }

    @Override
    public void run() {
        int problems = problems();
        context.getInput().resizeWindow(1280, 720);
        command("difficulty normal");
        command("gamerule doMobSpawning false");
        command("kill @e[type=!player]");
        command("fill -25 -60 -25 25 -40 25 minecraft:air");
        command("gamemode survival @a");
        command("give @a minecraft:diamond_chestplate");
        // Sword: it comes to you and hits; you lose rounds, not your life
        begin("SWORD");
        check(until(1, 1, 200), "The Sword Bot walks up and hits");
        shot("spar_sword");
        int before = score()[2];
        command("effect give @a minecraft:weakness 5 0");
        for (int i = 0; i < 80 && score()[2] == before; i++) {
            ticks(5);
        }
        check(score()[2] == before + 1, "A lost round is counted");
        // The score is read from the server; the health it gave back reaches the client a moment later.
        String state = "";
        for (int i = 0; i < 20; i++) {
            state = context.computeOnClient(mc -> (mc.player.isAlive() ? "alive" : "dead") + ", health " + mc.player.getHealth() + ", " + (mc.currentScreen == null ? "no screen" : mc.currentScreen.getClass().getSimpleName()));
            if (state.equals("alive, health 20.0, no screen")) {
                break;
            }
            ticks(1);
        }
        check(state.equals("alive, health 20.0, no screen"), "You are alive with full health after a lost round (" + state + ")");
        ticks(70);
        check(report() != null, "The next round begins by itself");
        ticks(70);
        int won = score()[1];
        command("execute as @e[tag=aqua_sparring] run damage @s 200 minecraft:player_attack by @p");
        ticks(10);
        check(score()[1] == won + 1, "Beating it counts as a win");
        // Mace: up on a wind charge, down with a smash
        command("effect give @a minecraft:resistance 60 3");
        begin("MACE");
        command("effect give @a minecraft:resistance 60 3");
        check(until(3, 1, 260), "The Mace Bot launches itself");
        ticks(7);
        shot("spar_mace");
        check(until(1, 1, 300), "The Mace Bot smashes");
        // Pot: hurt, it throws healing at its feet
        begin("POT");
        command("effect give @a minecraft:resistance 60 3");
        command("execute as @e[tag=aqua_sparring] run damage @s 14 minecraft:generic_kill");
        ticks(3);
        int low = report()[4];
        check(until(2, 1, 100), "The Pot Bot throws a potion when it is hurt");
        ticks(12);
        check(report()[4] > low, "The potion heals it (" + low + " -> " + report()[4] + ")");
        shot("spar_pot");
        // UHC: the bow from afar, an apple when it is low
        begin("UHC");
        command("effect give @a minecraft:resistance 60 3");
        command("tp @a 0.5 -60 -19.5 0 0");
        check(until(5, 1, 120), "The UHC Bot shoots from afar");
        shot("spar_uhc");
        command("tp @a 0.5 -60 0.5 0 5");
        command("execute as @e[tag=aqua_sparring] run damage @s 12 minecraft:generic_kill");
        check(until(2, 1, 200), "The UHC Bot eats a golden apple");
        off("sparring");
        ticks(5);
        check(report() == null && context.computeOnClient(mc -> {
            for (var e : mc.world.getEntities()) {
                if (e instanceof net.minecraft.entity.decoration.MannequinEntity) {
                    return false;
                }
            }
            return true;
        }), "Switched off, the bot is gone");
        command("effect clear @a");
        command("clear @a");
        command("gamemode creative @a");
        noProblemsSince(problems, "Sparring");
    }
}
