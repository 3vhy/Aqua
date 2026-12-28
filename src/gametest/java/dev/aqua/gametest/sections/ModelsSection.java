package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.GpuMesh;
import dev.aqua.client.cosmetic.ModelBatch;
import dev.aqua.client.cosmetic.character.CharacterRenderer;
import dev.aqua.client.cosmetic.character.Characters;
import dev.aqua.client.cosmetic.weapon.WeaponLook;
import dev.aqua.client.cosmetic.weapon.WeaponRenderer;
import dev.aqua.client.module.cosmetic.CharacterSkin;
import dev.aqua.client.module.cosmetic.Knives;
import dev.aqua.client.module.cosmetic.WeaponSkins;
import dev.aqua.client.module.visual.ThreeDHand;
import net.minecraft.client.option.Perspective;

import java.util.Locale;

/** Detailed 3D models: knives, 3D weapons and characters, on the ground, in the hand and from the front. */
public final class ModelsSection extends Section {
    @Override
    protected void run() {
        int before = problems();
        command("time set noon");
        command("weather clear");
        command("gamerule advance_time false");
        // A plain backdrop to judge the models against.
        command("execute at @a run fill ~-9 ~-1 ~-9 ~9 ~-1 ~9 minecraft:light_gray_concrete");
        command("execute at @a run fill ~-9 ~ ~7 ~9 ~9 ~7 minecraft:light_gray_concrete");
        context.runOnClient(mc -> {
            mc.player.setYaw(0f);
            mc.player.setPitch(8f);
        });
        ticks(10);
        String only = System.getenv("AQUA_MODELS");
        if (only == null || only.contains("knives")) {
            knives();
        }
        if (only == null || only.contains("weapons")) {
            weapons();
        }
        if (only == null || only.contains("characters")) {
            characters();
        }
        context.runOnClient(mc -> mc.options.hudHidden = false);
        noProblemsSince(before, "3D models");
    }

    private void perspective(Perspective p) {
        // Hiding the HUD hides the first-person hand too, so only from outside.
        context.runOnClient(mc -> {
            mc.options.setPerspective(p);
            mc.options.hudHidden = !p.isFirstPerson();
        });
    }

    private void built() {
        context.waitFor(mc -> GpuMesh.pending() == 0, 400);
        ticks(3);
    }

    private void knives() {
        String onlyKnife = System.getenv("AQUA_KNIFE");
        command("item replace entity @a hotbar.0 with minecraft:diamond_sword");
        command("item replace entity @a hotbar.1 with minecraft:stick");
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        ticks(12);
        enable("knives", true);
        set("knives", "finish", "\"SILVER\"");
        Knives.Finish[] fins = Knives.Finish.values();
        for (Knives.Type t : Knives.Type.values()) {
            if (onlyKnife != null && !onlyKnife.equals(t.name())) {
                continue;
            }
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
            ticks(55);
            perspective(Perspective.THIRD_PERSON_FRONT);
            ticks(3);
            // The body stays while the head turns, so this looks at the player from the side.
            context.runOnClient(mc -> mc.player.setYaw(mc.player.getYaw() - 44));
            ticks(2);
            shot("m_knife_" + n + "_3_third");
            context.runOnClient(mc -> mc.player.setYaw(mc.player.getYaw() + 44));
            perspective(Perspective.FIRST_PERSON);
        }
        // Left-handed: mirrored, hand included.
        context.runOnClient(mc -> {
            mc.options.getMainArm().setValue(net.minecraft.util.Arm.LEFT);
            mc.options.sendClientSettings();
        });
        context.waitFor(mc -> mc.player.getMainArm() == net.minecraft.util.Arm.LEFT, 200);
        ticks(20);
        shot("m_knife_left_handed");
        context.runOnClient(mc -> {
            mc.options.getMainArm().setValue(net.minecraft.util.Arm.RIGHT);
            mc.options.sendClientSettings();
        });
        // The menu: an item from the hotbar, its knife and its finish.
        context.runOnClient(mc -> Aqua.modules().get(Knives.class).setLook("minecraft:stick", Knives.Type.BUTTERFLY, Knives.Finish.GALAXY));
        context.setScreen(() -> new dev.aqua.client.design.menu.MenuScreen(null));
        ticks(5);
        context.runOnClient(mc -> ((dev.aqua.client.design.menu.MenuScreen) mc.currentScreen).openSettings(Aqua.modules().get(Knives.class), "type"));
        ticks(40);
        shot("m_knife_menu");
        context.runOnClient(mc -> ((dev.aqua.client.design.menu.MenuScreen) mc.currentScreen).openSettings(Aqua.modules().get(Knives.class), "finish"));
        ticks(30);
        shot("m_knife_menu_finishes");
        context.setScreen(() -> null);
        ticks(10);
        // Swing.
        context.getInput().pressMouse(0);
        ticks(3);
        shot("m_knife_swing");
        ticks(8);
        enable("knives", false);
    }

    private boolean fromCard() {
        long q0 = context.computeOnClient(mc -> ModelBatch.quadsDrawn());
        ticks(5);
        return context.computeOnClient(mc -> ModelBatch.quadsDrawn()) > q0;
    }

    /** With Iris and the small pack that tools/make_test_shaderpack.sh made: the plain path while it is on, then back. */
    private void shaderPack() {
        if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("iris")
                || !java.nio.file.Files.isDirectory(net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("shaderpacks/aqua_test"))) {
            return;
        }
        shot("m_iris_pack_off");
        long drawn = context.computeOnClient(mc -> WeaponRenderer.drawn());
        shaders(true);
        check(!fromCard() && context.computeOnClient(mc -> WeaponRenderer.drawn()) > drawn, "With a shader pack on, models go the plain way");
        shot("m_iris_pack_on");
        shaders(false);
        check(fromCard(), "With the pack off again they come from the graphics card's memory");
    }

    private void shaders(boolean on) {
        context.runOnClient(mc -> {
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                Object config = api.getMethod("getConfig").invoke(api.getMethod("getInstance").invoke(null));
                Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class).invoke(config, on);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
        ticks(20);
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
        check(fromCard(), "Models are drawn from the graphics card's memory");
        shaderPack();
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
        set("weapon_models", "gui", "true");
        ticks(3);
        built();
        ticks(5);
        shot("m_weapon_gui");
        set("weapon_models", "gui", "false");
        context.runOnClient(mc -> mc.player.setPitch(8f));
        command("clear @a");
        ticks(5);
    }

    private long figures() {
        return context.computeOnClient(mc -> CharacterRenderer.drawn());
    }

    private void look(float yaw, float pitch) {
        context.runOnClient(mc -> {
            mc.player.setYaw(yaw);
            mc.player.setPitch(pitch);
        });
    }

    private void characters() {
        command("clear @a");
        enable("character_skin", true);
        for (Characters c : Characters.values()) {
            String n = c.name().toLowerCase(Locale.ROOT);
            context.runOnClient(mc -> Aqua.modules().get(CharacterSkin.class).select(c));
            perspective(Perspective.THIRD_PERSON_FRONT);
            look(180f, 4f);
            ticks(3);
            built();
            long a = figures();
            for (int i = 0; i < 25 && figures() <= a; i++) {
                ticks(4);
            }
            check(figures() > a, "3D character '" + n + "' is drawn");
            check(context.computeOnClient(mc -> c.rig().quads(false) < c.rig().quads(true) * 0.7f), "'" + n + "' has a simpler model for far away");
            command("item replace entity @a weapon.mainhand with minecraft:iron_sword");
            ticks(4);
            shot("m_char_" + n + "_1_front");
            context.getInput().holdKey(o -> o.forwardKey);
            ticks(7);
            shot("m_char_" + n + "_2_walk");
            context.getInput().releaseKey(o -> o.forwardKey);
            command("execute at @a run tp @a ~ ~ ~ 0 4");
            perspective(Perspective.THIRD_PERSON_BACK);
            ticks(8);
            shot("m_char_" + n + "_3_back");
            command("clear @a");
            // First person: the arm belongs to the same figure.
            perspective(Perspective.FIRST_PERSON);
            enable("three_d_hand", true);
            long h = context.computeOnClient(mc -> ThreeDHand.drawn());
            ticks(14);
            check(context.computeOnClient(mc -> ThreeDHand.drawn()) > h, "The first-person arm of '" + n + "' is drawn");
            shot("m_char_" + n + "_4_arm");
            enable("three_d_hand", false);
            command("tp @a 0 ~ 0");
        }
        poses();
        cost();
        enable("character_skin", false);
        perspective(Perspective.FIRST_PERSON);
    }

    /** Sneaking, riding, swinging, swimming and gliding with the figure that has the most moving parts. */
    private void poses() {
        context.runOnClient(mc -> Aqua.modules().get(CharacterSkin.class).select(Characters.SEA_DRAGON));
        perspective(Perspective.THIRD_PERSON_FRONT);
        look(180f, 4f);
        context.getInput().holdKey(o -> o.sneakKey);
        ticks(8);
        shot("m_pose_sneak");
        context.getInput().releaseKey(o -> o.sneakKey);
        ticks(5);
        context.getInput().pressMouse(0);
        ticks(3);
        shot("m_pose_swing");
        command("execute at @a run summon minecraft:minecart ~ ~ ~ {Tags:[\"seat\"]}");
        ticks(3);
        command("execute as @p run ride @s mount @e[tag=seat,limit=1]");
        ticks(8);
        check(context.computeOnClient(mc -> mc.player.hasVehicle()), "Sitting while the 3D character is on");
        shot("m_pose_sit");
        command("ride @p dismount");
        command("kill @e[tag=seat]");
        command("item replace entity @a armor.chest with minecraft:elytra");
        command("execute at @a run tp @a ~ ~80 ~ 180 20");
        boolean glide = false;
        for (int i = 0; i < 20 && !glide; i++) {
            ticks(3);
            // As a player would: only once falling, with the elytra on.
            if (context.computeOnClient(mc -> !mc.player.isOnGround() && mc.player.getVelocity().y < -0.2
                    && mc.player.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST).isOf(net.minecraft.item.Items.ELYTRA))) {
                context.getInput().holdKeyFor(o -> o.jumpKey, 2);
                ticks(4);
                glide = context.computeOnClient(mc -> mc.player.isGliding());
            }
        }
        if (!glide) {
            System.out.println("[models] not gliding: " + context.computeOnClient(mc -> mc.player.getEntityPos() + " " + mc.player.getVelocity() + " ground "
                    + mc.player.isOnGround() + " flying " + mc.player.getAbilities().flying + " " + mc.player.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST)));
        }
        long a = figures();
        ticks(3);
        check(glide && figures() > a, "Gliding on an elytra while the 3D character is on");
        shot("m_pose_glide");
        command("gamemode creative @a");
        command("tp @a 0 ~ 0");
        command("item replace entity @a armor.chest with minecraft:air");
        ticks(60);
    }

    /** What one figure costs the processor in each frame. */
    private void cost() {
        perspective(Perspective.THIRD_PERSON_FRONT);
        for (Characters c : new Characters[]{Characters.KNIGHT, Characters.SAKURA, Characters.BLOB}) {
            context.runOnClient(mc -> Aqua.modules().get(CharacterSkin.class).select(c));
            ticks(3);
            built();
            ticks(20);
            long f = figures(), t = context.computeOnClient(mc -> ModelBatch.nanos());
            ticks(60);
            long frames = figures() - f, nanos = context.computeOnClient(mc -> ModelBatch.nanos()) - t;
            check(frames > 0 && nanos / frames < 20_000_000L, String.format(Locale.ROOT, "Cost of '%s': %.3f ms of processor time a frame for %d faces (%d frames)",
                    c.name().toLowerCase(Locale.ROOT), nanos / 1e6 / Math.max(1, frames), context.computeOnClient(mc -> c.rig().quads(true)), frames));
        }
    }
}
