package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.cosmetic.Cape;
import dev.aqua.client.module.cosmetic.CharacterSkin;
import dev.aqua.client.module.cosmetic.FloatingRelics;
import dev.aqua.client.module.cosmetic.Hats;
import dev.aqua.client.module.cosmetic.Pet;
import dev.aqua.client.module.cosmetic.Wings;
import net.minecraft.client.option.Perspective;
import net.minecraft.util.math.Vec3d;

import java.util.Locale;

/** Everything worn, and what follows you: seen from behind and in front, moving, with armour, gliding, and in first person. */
public final class WearablesSection extends Section {
    private static final Perspective BACK = Perspective.THIRD_PERSON_BACK, FRONT = Perspective.THIRD_PERSON_FRONT;

    private void view(Perspective p) {
        context.runOnClient(mc -> mc.options.setPerspective(p));
    }

    /** Turns the body a little under the head, for a three-quarter view. */
    private void turned(float degrees) {
        context.runOnClient(mc -> {
            mc.player.setBodyYaw(mc.player.getYaw() + degrees);
            mc.player.lastBodyYaw = mc.player.getBodyYaw();
        });
    }

    private void picture(String name, Perspective p, float turn) {
        view(p);
        turned(turn);
        ticks(4);
        turned(turn);
        ticks(1);
        shot(name);
    }

    private static String low(Enum<?> e) {
        return e.name().toLowerCase(Locale.ROOT);
    }

    /** Processor time of the render thread per tick, in milliseconds. */
    private double cost(int n) {
        long id = context.computeOnClient(mc -> Thread.currentThread().threadId());
        var bean = java.lang.management.ManagementFactory.getThreadMXBean();
        ticks(5);
        long a = bean.getThreadCpuTime(id);
        ticks(n);
        return (bean.getThreadCpuTime(id) - a) / 1e6 / n;
    }

    private void perf(String what, double base) {
        dev.aqua.client.AquaClient.LOGGER.info(String.format(Locale.ROOT, "[perf] %s: +%.2f ms per tick over %.2f", what, cost(30) - base, base));
    }

    @Override
    protected void run() {
        int before = problems();
        command("gamerule advance_time false");
        command("time set 3000");
        command("weather clear");
        command("gamemode creative @a");
        command("clear @a");
        command("tp @a 0.5 -60 0.5 0 0");
        enable("custom_sky", false);
        context.runOnClient(mc -> {
            mc.options.hudHidden = true;
            mc.options.getFov().setValue(40);
        });
        view(BACK);
        // Pictures are painted in the background the first time they are needed.
        for (int i = 0; i < 200 && !context.computeOnClient(mc -> {
            boolean all = true;
            for (var t : dev.aqua.client.cosmetic.wear.WearTex.values()) {
                all &= t.id() != null;
            }
            return all;
        }); i++) {
            ticks(5);
        }
        ticks(10);
        double base = cost(30);

        enable("wings", true);
        for (Wings.Style s : Wings.Style.values()) {
            set("wings", "style", "\"" + s.name() + "\"");
            picture("w_wings_" + low(s) + "_back", BACK, 25);
            picture("w_wings_" + low(s) + "_front", FRONT, 30);
        }
        view(BACK);
        set("wings", "style", "\"ANGEL\"");
        perf("angel wings", base);
        set("wings", "style", "\"DRAGON\"");
        perf("dragon wings", base);
        poses();
        enable("wings", false);

        enable("cape", true);
        for (Cape.Style s : Cape.Style.values()) {
            set("cape", "style", "\"" + s.name() + "\"");
            picture("w_cape_" + low(s), BACK, 25);
        }
        view(BACK);
        perf("cape", base);
        // Cloth reacts: running lifts it.
        context.getInput().holdKey(o -> o.sprintKey);
        context.getInput().holdKey(o -> o.forwardKey);
        ticks(16);
        shot("w_cape_sprint");
        context.getInput().releaseKey(o -> o.forwardKey);
        context.getInput().releaseKey(o -> o.sprintKey);
        enable("cape", false);
        command("tp @a 0.5 -60 0.5 0 0");

        enable("hats", true);
        for (Hats.Style s : Hats.Style.values()) {
            set("hats", "style", "\"" + s.name() + "\"");
            picture("w_hat_" + low(s), FRONT, 0);
        }
        perf("hat", base);
        command("item replace entity @a armor.head with minecraft:diamond_helmet");
        command("item replace entity @a armor.chest with minecraft:diamond_chestplate");
        for (String h : new String[]{"WITCH", "CROWN", "HEADPHONES"}) {
            set("hats", "style", "\"" + h + "\"");
            picture("w_helmet_" + h.toLowerCase(Locale.ROOT), FRONT, 25);
        }
        command("clear @a");
        enable("hats", false);

        enable("halo", true);
        picture("w_halo", FRONT, 20);
        enable("halo", false);
        enable("pharaoh_headdress", true);
        picture("w_pharaoh_front", FRONT, 20);
        picture("w_pharaoh_back", BACK, 30);
        enable("pharaoh_headdress", false);

        characters();
        pets(base);
        relics(base);

        enable("skeleton", true);
        for (String s : new String[]{"XRAY", "GLOW", "NEON"}) {
            set("skeleton", "style", "\"" + s + "\"");
            picture("w_skeleton_" + s.toLowerCase(Locale.ROOT), FRONT, 30);
        }
        set("skeleton", "style", "\"XRAY\"");
        perf("skeleton", base);
        enable("skeleton", false);

        firstPerson();
        context.runOnClient(mc -> {
            mc.options.hudHidden = false;
            mc.options.getFov().setValue(70);
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        });
        command("clear @a");
        noProblemsSince(before, "Wearables");
    }

    private void poses() {
        set("wings", "style", "\"DRAGON\"");
        context.getInput().holdKey(o -> o.sneakKey);
        picture("w_pose_sneak", BACK, 30);
        context.getInput().releaseKey(o -> o.sneakKey);
        command("item replace entity @a armor.chest with minecraft:elytra");
        command("gamemode survival @a");
        ticks(5);
        picture("w_pose_elytra_worn", BACK, 30);
        command("tp @a 0.5 -20 0.5 0 -5");
        ticks(4);
        context.getInput().holdKeyFor(o -> o.jumpKey, 2);
        ticks(8);
        boolean gliding = context.computeOnClient(mc -> mc.player.isGliding());
        shot("w_pose_gliding");
        check(gliding, "Gliding with an elytra while wearing wings");
        command("gamemode creative @a");
        command("clear @a");
        command("tp @a 0.5 -60 0.5 0 0");
        ticks(10);
        command("fill -4 -61 -4 4 -58 10 minecraft:water");
        command("tp @a 0.5 -60.5 -3 0 0");
        ticks(5);
        context.getInput().holdKey(o -> o.sprintKey);
        context.getInput().holdKey(o -> o.forwardKey);
        ticks(18);
        shot("w_pose_swim");
        context.getInput().releaseKey(o -> o.forwardKey);
        context.getInput().releaseKey(o -> o.sprintKey);
        command("fill -4 -60 -4 4 -58 10 minecraft:air");
        command("fill -4 -61 -4 4 -61 10 minecraft:grass_block");
        command("tp @a 0.5 -60 0.5 0 0");
        ticks(15);
    }

    private void characters() {
        enable("hats", true);
        enable("wings", true);
        enable("cape", false);
        set("wings", "style", "\"ANGEL\"");
        set("hats", "style", "\"WITCH\"");
        context.runOnClient(mc -> Aqua.modules().get(CharacterSkin.class).select(dev.aqua.client.cosmetic.character.Characters.PENGUIN));
        enable("character_skin", true);
        built(dev.aqua.client.cosmetic.character.Characters.PENGUIN);
        picture("w_character_penguin", FRONT, 25);
        context.runOnClient(mc -> Aqua.modules().get(CharacterSkin.class).select(dev.aqua.client.cosmetic.character.Characters.ROBO));
        built(dev.aqua.client.cosmetic.character.Characters.ROBO);
        picture("w_character_robo", FRONT, 25);
        enable("character_skin", false);
        enable("hats", false);
        enable("wings", false);
    }

    private void built(dev.aqua.client.cosmetic.character.Characters c) {
        boolean ready = false;
        for (int i = 0; i < 200 && !ready; i++) {
            ticks(5);
            ready = context.computeOnClient(mc -> c.rig().ready(true));
        }
        check(ready, "The figure " + c + " is built in the background");
    }

    private void pets(double base) {
        context.runOnClient(mc -> mc.options.getFov().setValue(34));
        enable("pet", true);
        for (Pet.Kind k : Pet.Kind.values()) {
            set("pet", "kind", "\"" + k.name() + "\"");
            view(FRONT);
            ticks(16);
            shot("w_pet_" + low(k));
        }
        perf("pet", base);
        set("pet", "kind", "\"FOX\"");
        view(BACK);
        context.runOnClient(mc -> mc.options.getFov().setValue(60));
        Vec3d p0 = context.computeOnClient(mc -> Aqua.modules().get(Pet.class).position());
        context.getInput().holdKeyFor(o -> o.forwardKey, 30);
        shot("w_pet_follows");
        ticks(25);
        double[] d = context.computeOnClient(mc -> {
            Vec3d p = Aqua.modules().get(Pet.class).position();
            return new double[]{p.distanceTo(p0), p.distanceTo(mc.player.getEntityPos()), p.y - mc.player.getY()};
        });
        check(d[0] > 2 && d[1] < 3.2, String.format(Locale.ROOT, "The pet walks after you (moved %.1f, now %.1f away)", d[0], d[1]));
        check(Math.abs(d[2]) < 0.05, String.format(Locale.ROOT, "A walking pet stands on the ground (%.2f)", d[2]));
        long w = System.currentTimeMillis();
        context.waitFor(mc -> Aqua.modules().get(Pet.class).mood()[0] > 0.9f, 1200);
        view(FRONT);
        ticks(3);
        shot("w_pet_sits");
        context.waitFor(mc -> Aqua.modules().get(Pet.class).mood()[1] > 0.9f, 8000);
        shot("w_pet_sleeps");
        pass("Standing still, the pet sits down and then falls asleep (" + (System.currentTimeMillis() - w) / 1000 + " s)");
        // Crouch and look at it: it wakes and is happy.
        view(Perspective.FIRST_PERSON);
        context.runOnClient(mc -> {
            Vec3d to = Aqua.modules().get(Pet.class).position().add(0, 0.25, 0).subtract(mc.player.getEntityPos().add(0, 1.27, 0));
            mc.player.setYaw((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
            mc.player.setPitch((float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z))));
        });
        context.getInput().holdKey(o -> o.sneakKey);
        context.waitFor(mc -> Aqua.modules().get(Pet.class).mood()[2] > 0.7f && Aqua.modules().get(Pet.class).mood()[1] < 0.5f, 400);
        ticks(10);
        shot("w_pet_petted");
        pass("Crouching and looking at the pet wakes it and makes it happy");
        context.getInput().releaseKey(o -> o.sneakKey);
        enable("pet", false);
        command("tp @a 0.5 -60 0.5 0 0");
        ticks(5);
    }

    private void relics(double base) {
        enable("floating_relics", true);
        set("floating_relics", "count", "8");
        context.runOnClient(mc -> mc.options.getFov().setValue(44));
        for (FloatingRelics.Shape s : FloatingRelics.Shape.values()) {
            set("floating_relics", "shape", "\"" + s.name() + "\"");
            view(FRONT);
            ticks(8);
            shot("w_relics_" + low(s));
        }
        set("floating_relics", "shape", "\"ARTEFACTS\"");
        perf("8 artefacts with trails", base);
        enable("floating_relics", false);
        command("time set 13400");
        enable("orbit", true);
        for (String s : new String[]{"SPIRAL", "COMET", "BINARY", "STARDUST"}) {
            set("orbit", "style", "\"" + s + "\"");
            set("orbit", "orbs", s.equals("SPIRAL") ? "3" : "2");
            view(FRONT);
            ticks(8);
            shot("w_orbit_" + s.toLowerCase(Locale.ROOT));
        }
        perf("aura", base);
        enable("orbit", false);
        command("time set 3000");
        context.runOnClient(mc -> mc.options.getFov().setValue(40));
    }

    /** What you wear must not get in your own way. */
    private void firstPerson() {
        view(Perspective.FIRST_PERSON);
        context.runOnClient(mc -> mc.options.getFov().setValue(70));
        command("tp @a 0.5 -60 0.5 0 0");
        ticks(6);
        java.nio.file.Path clean = context.takeScreenshot("w_first_clean");
        String[] on = {"wings", "cape", "hats", "halo", "pharaoh_headdress", "skeleton"};
        for (String id : on) {
            enable(id, true);
        }
        ticks(6);
        java.nio.file.Path worn = context.takeScreenshot("w_first_worn");
        int diff = differing(clean, worn);
        check(diff < 400, "In first person, what you wear is not in the way (" + diff + " pixels differ)");
        for (String id : on) {
            enable(id, false);
        }
    }

    private static int differing(java.nio.file.Path a, java.nio.file.Path b) {
        try {
            var x = javax.imageio.ImageIO.read(a.toFile());
            var y = javax.imageio.ImageIO.read(b.toFile());
            int n = 0;
            for (int j = 0; j < x.getHeight(); j++) {
                for (int i = 0; i < x.getWidth(); i++) {
                    int p = x.getRGB(i, j), q = y.getRGB(i, j);
                    if (Math.abs((p >> 16 & 255) - (q >> 16 & 255)) + Math.abs((p >> 8 & 255) - (q >> 8 & 255)) + Math.abs((p & 255) - (q & 255)) > 60) {
                        n++;
                    }
                }
            }
            return n;
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
    }
}
