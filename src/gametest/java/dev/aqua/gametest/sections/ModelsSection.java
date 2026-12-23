package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.GpuMesh;
import dev.aqua.client.cosmetic.ModelBatch;
import dev.aqua.client.cosmetic.weapon.WeaponLook;
import dev.aqua.client.cosmetic.weapon.WeaponRenderer;
import dev.aqua.client.module.cosmetic.Knives;
import dev.aqua.client.module.cosmetic.WeaponSkins;
import net.minecraft.client.option.Perspective;

import java.util.Locale;

/** Detailed 3D models: knives, 3D weapons and characters, on the ground, in the hand and from the front. */
public final class ModelsSection extends Section {
    @Override
    protected void run() {
        int before = problems();
        command("time set noon");
        command("weather clear");
        command("gamerule doDaylightCycle false");
        // A plain backdrop to judge the models against.
        command("execute at @a run fill ~-9 ~-1 ~-9 ~9 ~-1 ~9 minecraft:light_gray_concrete");
        command("execute at @a run fill ~-9 ~ ~7 ~9 ~9 ~7 minecraft:light_gray_concrete");
        context.runOnClient(mc -> {
            mc.player.setYaw(0f);
            mc.player.setPitch(8f);
            mc.options.hudHidden = true;
        });
        ticks(10);
        String only = System.getenv("AQUA_MODELS");
        if (only == null || only.contains("knives")) {
            knives();
        }
        if (only == null || only.contains("weapons")) {
            weapons();
        }
        context.runOnClient(mc -> mc.options.hudHidden = false);
        noProblemsSince(before, "3D models");
    }

    private void perspective(Perspective p) {
        context.runOnClient(mc -> mc.options.setPerspective(p));
    }

    private void built() {
        context.waitFor(mc -> GpuMesh.pending() == 0, 400);
        ticks(3);
    }

    private void knives() {
        command("item replace entity @a hotbar.0 with minecraft:diamond_sword");
        command("item replace entity @a hotbar.1 with minecraft:stick");
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        ticks(12);
        enable("knives", true);
        set("knives", "finish", "\"SILVER\"");
        Knives.Finish[] fins = Knives.Finish.values();
        for (Knives.Type t : Knives.Type.values()) {
            String n = t.name().toLowerCase(Locale.ROOT);
            context.runOnClient(mc -> Aqua.modules().get(Knives.class).select(t));
            set("knives", "finish", "\"" + fins[(t.ordinal() * 5 + 2) % fins.length] + "\"");
            ticks(2);
            built();
            long a = context.computeOnClient(mc -> Knives.drawnMain());
            ticks(3);
            check(context.computeOnClient(mc -> Knives.drawnMain()) > a, "Knife '" + n + "' is drawn in the hand");
            shot("m_knife_" + n + "_1");
            context.getInput().pressKey(o -> Aqua.keybinds().inspect);
            ticks(18);
            shot("m_knife_" + n + "_2_inspect");
            ticks(45);
            perspective(Perspective.THIRD_PERSON_FRONT);
            ticks(3);
            shot("m_knife_" + n + "_3_third");
            perspective(Perspective.FIRST_PERSON);
        }
        // Swing.
        context.getInput().pressMouse(0);
        ticks(3);
        shot("m_knife_swing");
        ticks(8);
        enable("knives", false);
    }

    private void weapons() {
        enable("weapon_models", true);
        String[][] rows = {{"iron_sword", "iron_axe", "iron_pickaxe", "mace", "trident", "iron_spear", "bow", "crossbow", "shield"}};
        for (WeaponSkins.Look l : WeaponSkins.Look.values()) {
            set("weapon_models", "style", "\"" + l.name() + "\"");
            for (String item : rows[0]) {
                String it = item.replace("iron", l.ordinal() % 2 == 0 ? "diamond" : "netherite");
                command("item replace entity @a hotbar.0 with minecraft:" + it);
                ticks(14);
                built();
                long a = context.computeOnClient(mc -> WeaponRenderer.drawn());
                ticks(2);
                check(context.computeOnClient(mc -> WeaponRenderer.drawn()) > a, "3D weapon: " + l.name().toLowerCase(Locale.ROOT) + " " + it + " is drawn");
                shot("m_weapon_" + l.name().toLowerCase(Locale.ROOT) + "_" + item);
            }
        }
        long q0 = context.computeOnClient(mc -> ModelBatch.quadsDrawn());
        ticks(5);
        check(context.computeOnClient(mc -> ModelBatch.quadsDrawn()) > q0, "Models are drawn from the graphics card's memory");
        useStages();
        perspective(Perspective.THIRD_PERSON_FRONT);
        for (String item : new String[]{"diamond_sword", "iron_axe", "trident", "golden_spear", "bow", "crossbow", "mace", "shield"}) {
            command("item replace entity @a hotbar.0 with minecraft:" + item);
            ticks(6);
            built();
            shot("m_weapon_third_" + item);
        }
        perspective(Perspective.FIRST_PERSON);
        placesAndCoexistence();
        enable("weapon_models", false);
    }

    private WeaponLook last() {
        return context.computeOnClient(mc -> WeaponRenderer.last());
    }

    /** The draw of a bow, the load of a crossbow and a raised shield must stay readable. */
    private void useStages() {
        set("weapon_models", "style", "\"CLASSIC\"");
        command("item replace entity @a hotbar.0 with minecraft:bow");
        command("item replace entity @a hotbar.1 with minecraft:arrow 32");
        ticks(14);
        built();
        check(last().pull() == 0f && last().load() == WeaponLook.Load.NONE, "3D bow at rest: no arrow, string straight");
        context.getInput().holdMouse(1);
        ticks(6);
        float early = last().pull();
        shot("m_bow_draw_early");
        ticks(18);
        float full = last().pull();
        check(early > 0.05f && early < 0.6f && full == 1f && last().load() == WeaponLook.Load.ARROW,
                "3D bow follows the draw (" + early + " early, " + full + " full) with the arrow on the string");
        shot("m_bow_draw_full");
        context.getInput().releaseMouse(1);
        ticks(5);
        command("item replace entity @a hotbar.0 with minecraft:crossbow[charged_projectiles=[{id:\"minecraft:arrow\"}]]");
        ticks(14);
        check(last().pull() == 1f && last().load() == WeaponLook.Load.ARROW, "3D crossbow shows that it is loaded");
        shot("m_crossbow_loaded");
        command("item replace entity @a hotbar.0 with minecraft:shield");
        ticks(14);
        shot("m_shield_down");
        context.getInput().holdMouse(1);
        ticks(8);
        check(context.computeOnClient(mc -> mc.player.isUsingItem()), "The shield is up while its 3D model is drawn");
        shot("m_shield_up");
        context.getInput().releaseMouse(1);
        ticks(5);
    }

    private void placesAndCoexistence() {
        command("item replace entity @a hotbar.0 with minecraft:diamond_sword[enchantments={sharpness:5}]");
        ticks(14);
        built();
        shot("m_weapon_enchanted");
        // Knives win on the items they cover.
        enable("knives", true);
        ticks(3);
        built();
        long k = context.computeOnClient(mc -> Knives.drawnMain()), w = context.computeOnClient(mc -> WeaponRenderer.drawn());
        ticks(4);
        check(context.computeOnClient(mc -> Knives.drawnMain()) > k && context.computeOnClient(mc -> WeaponRenderer.drawn()) == w,
                "With both on, the sword is the knife and not also a 3D weapon");
        enable("knives", false);
        // Dropped items and slots only when asked.
        command("item replace entity @a hotbar.0 with minecraft:air");
        command("execute at @a run summon minecraft:item ~ ~1 ~2.2 {Item:{id:\"minecraft:diamond_axe\",count:1},PickupDelay:32767}");
        ticks(14);
        w = context.computeOnClient(mc -> WeaponRenderer.drawn());
        ticks(4);
        check(context.computeOnClient(mc -> WeaponRenderer.drawn()) == w, "Dropped items keep the game's own look by default");
        set("weapon_models", "dropped", "true");
        ticks(3);
        built();
        check(context.computeOnClient(mc -> WeaponRenderer.drawn()) > w, "Dropped items turn into 3D weapons when switched on");
        context.runOnClient(mc -> mc.player.setPitch(35f));
        ticks(3);
        shot("m_weapon_dropped");
        set("weapon_models", "dropped", "false");
        command("kill @e[type=item]");
        command("item replace entity @a hotbar.0 with minecraft:diamond_sword");
        command("item replace entity @a hotbar.1 with minecraft:bow");
        command("item replace entity @a hotbar.2 with minecraft:trident");
        command("item replace entity @a hotbar.3 with minecraft:shield");
        command("item replace entity @a hotbar.4 with minecraft:golden_pickaxe");
        command("item replace entity @a hotbar.5 with minecraft:crossbow");
        context.runOnClient(mc -> mc.options.hudHidden = false);
        set("weapon_models", "gui", "true");
        ticks(3);
        built();
        ticks(5);
        shot("m_weapon_gui");
        set("weapon_models", "gui", "false");
        context.runOnClient(mc -> {
            mc.options.hudHidden = true;
            mc.player.setPitch(8f);
        });
        command("clear @a");
        ticks(5);
    }
}
