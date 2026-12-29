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

import org.lwjgl.glfw.GLFW;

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
        if (only == null || only.contains("wand")) {
            enable("weapon_models", true);
            starWand();
            enable("weapon_models", false);
        }
        if (only == null || only.contains("characters")) {
            characters();
        }
        if (only == null || only.contains("shaders")) {
            shaderPack();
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
            if (onlyKnife != null && !onlyKnife.equals(t.name()) || t == Knives.Type.STAR_WAND) {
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

    /**
     * With Iris and a chosen shader pack (tools/make_test_shaderpack.sh makes a small one): everything Aqua draws in
     * the world must still be seen while the pack is on.
     */
    private void shaderPack() {
        if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("iris")
                || !packs()) {
            return;
        }
        command("gamemode creative @a");
        command("time set noon");
        command("item replace entity @a hotbar.0 with minecraft:diamond_sword");
        context.runOnClient(mc -> mc.options.hudHidden = true);
        shaders(true);
        ticks(40);
        boolean on = context.computeOnClient(mc -> {
            try {
                Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
                return (Boolean) api.getMethod("isShaderPackInUse").invoke(api.getMethod("getInstance").invoke(null));
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        });
        check(on, "Iris uses the shader pack of the test");
        for (String[] what : new String[][]{{"weapon_models", "a 3D sword"}, {"knives", "a knife"}, {"phone", "the phone in the hand"}}) {
            seen(what[0], what[1], Perspective.FIRST_PERSON);
        }
        command("item replace entity @a hotbar.0 with minecraft:air");
        for (String[] what : new String[][]{{"character_skin", "a 3D character"}, {"wings", "wings"}, {"hats", "a hat"}, {"cape", "a cape"}}) {
            seen(what[0], what[1], what[0].equals("wings") || what[0].equals("cape") ? Perspective.THIRD_PERSON_BACK : Perspective.THIRD_PERSON_FRONT);
        }
        long q0 = context.computeOnClient(mc -> ModelBatch.quadsDrawn());
        enable("weapon_models", true);
        command("item replace entity @a hotbar.0 with minecraft:diamond_sword");
        perspective(Perspective.FIRST_PERSON);
        ticks(10);
        check(context.computeOnClient(mc -> ModelBatch.quadsDrawn()) == q0, "With a shader pack on, models go the plain way");
        shaders(false);
        check(fromCard(), "With the pack off again they come from the graphics card's memory");
        enable("weapon_models", false);
        context.runOnClient(mc -> mc.options.hudHidden = false);
        command("item replace entity @a hotbar.0 with minecraft:air");
    }

    private static boolean packs() {
        try (var in = java.nio.file.Files.list(net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("shaderpacks"))) {
            return in.findAny().isPresent();
        } catch (java.io.IOException e) {
            return false;
        }
    }

    /** Two pictures, without the module and with it: they must differ clearly. */
    private void seen(String module, String name, Perspective p) {
        perspective(p);
        enable("weapon_models", false);
        boolean phone = module.equals("phone");
        if (!phone) {
            enable(module, false);
        }
        ticks(12);
        java.nio.file.Path without = context.takeScreenshot("m_pack_" + module + "_0");
        if (phone) {
            context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_H);
        } else {
            enable(module, true);
        }
        ticks(10);
        built();
        ticks(30);
        java.nio.file.Path with = context.takeScreenshot("m_pack_" + module + "_1");
        // What you wear is in the middle of the picture, what you hold is not.
        double share = Math.max(differs(without, with, 0), differs(without, with, 4));
        check(share > 0.012, String.format(Locale.ROOT, "With a shader pack on, %s is seen (%.1f%% of the view)", name, share * 100));
        if (phone) {
            context.getInput().pressKey(org.lwjgl.glfw.GLFW.GLFW_KEY_H);
            ticks(20);
        } else {
            enable(module, false);
        }
    }

    private static double differs(java.nio.file.Path a, java.nio.file.Path b, int edge) {
        try {
            var x = javax.imageio.ImageIO.read(a.toFile());
            var y = javax.imageio.ImageIO.read(b.toFile());
            int n = 0, all = 0;
            int w = x.getWidth(), h = x.getHeight(), mx = edge == 0 ? 0 : w / edge, my = edge == 0 ? 0 : h / edge;
            for (int i = my; i < h - my; i += 3) {
                for (int k = mx; k < w - mx; k += 3) {
                    int p = x.getRGB(k, i), q = y.getRGB(k, i);
                    int d = Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255));
                    n += d > 60 ? 1 : 0;
                    all++;
                }
            }
            return n / (double) all;
        } catch (java.io.IOException e) {
            throw new AssertionError(e);
        }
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

    /** The Star Wand look: on every pickaxe and on nothing else. */
    private void starWand() {
        set("weapon_models", "style", "\"CLASSIC\"");
        set("weapon_models", "pickaxe", "\"STAR_WAND\"");
        for (String item : new String[]{"diamond_pickaxe", "netherite_pickaxe", "diamond_shovel"}) {
            command("item replace entity @a hotbar.0 with minecraft:" + item);
            ticks(16);
            built();
            ticks(3);
            check((last().kind() == dev.aqua.client.cosmetic.model.WeaponModels.Kind.STAR_WAND) == item.endsWith("pickaxe"), "Star Wand: " + item + " shows " + last().kind());
            if (item.startsWith("diamond_p")) {
                ticks(30);
                shot("m_star_wand");
                context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
                ticks(1);
                shot("m_star_wand_swing");
                ticks(1);
                shot("m_star_wand_swing_b");
                ticks(10);
                perspective(Perspective.THIRD_PERSON_FRONT);
                ticks(4);
                shot("m_star_wand_third");
                perspective(Perspective.FIRST_PERSON);
            }
        }
        set("weapon_models", "pickaxe", "\"STYLE\"");
        enable("weapon_models", false);
        equipWand();
    }

    /** Puts the wand on the way a player does: Closet, Blades, a click on its picture; then on another item in CS Knife. */
    private void equipWand() {
        context.runOnClient(mc -> {
            Knives k = Aqua.modules().get(Knives.class);
            k.resetToDefaults();
            k.setEnabled(false, false);
        });
        command("item replace entity @a hotbar.0 with minecraft:diamond_pickaxe");
        command("item replace entity @a hotbar.1 with minecraft:diamond_sword");
        command("item replace entity @a hotbar.2 with minecraft:stick");
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        context.setScreen(() -> new dev.aqua.client.design.menu.MenuScreen(null));
        ticks(10);
        context.runOnClient(mc -> ((dev.aqua.client.design.menu.MenuScreen) mc.currentScreen).openTab(dev.aqua.client.design.menu.Tab.WARDROBE));
        ticks(20);
        press("wear.rack.4");
        ticks(12);
        built();
        shot("m_star_wand_closet");
        press("wear.knives.0");
        ticks(10);
        shot("m_star_wand_closet_on");
        check(context.computeOnClient(mc -> Aqua.modules().get(Knives.class).isEnabled() && Aqua.modules().get(Knives.class).wandOnPickaxes()), "Closet, Blades, Star Wand: it is on your pickaxes");
        context.setScreen(() -> null);
        drawnAs(0, true, "The pickaxe is the Star Wand");
        shot("m_star_wand_equipped");
        drawnAs(1, false, "The sword stays a sword");
        context.runOnClient(mc -> Aqua.modules().get(Knives.class).setLook("minecraft:stick", Knives.Type.STAR_WAND, Knives.Finish.EMERALD));
        drawnAs(2, true, "Any other item can be the Star Wand too");
        perspective(Perspective.THIRD_PERSON_FRONT);
        ticks(4);
        shot("m_star_wand_third_equipped");
        perspective(Perspective.FIRST_PERSON);
        context.runOnClient(mc -> Aqua.modules().get(Knives.class).resetToDefaults());
        enable("knives", false);
    }

    private void press(String id) {
        double[] at = context.computeOnClient(mc -> ((dev.aqua.client.design.menu.MenuScreen) mc.currentScreen).control(id));
        check(at != null, "The menu shows '" + id + "'");
        context.getInput().setCursorPos(at[0], at[1]);
        ticks(2);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(4);
    }

    private void drawnAs(int slot, boolean wand, String what) {
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(slot));
        ticks(16);
        built();
        long a = context.computeOnClient(mc -> Knives.drawnMain());
        ticks(4);
        check((context.computeOnClient(mc -> Knives.drawnMain()) > a) == wand, what);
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
