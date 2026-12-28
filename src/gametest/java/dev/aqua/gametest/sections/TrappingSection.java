package dev.aqua.gametest.sections;

import com.mojang.authlib.GameProfile;
import dev.aqua.client.Aqua;
import dev.aqua.client.donut.kit.Kit;
import dev.aqua.client.module.Category;
import dev.aqua.client.trapping.Arrows;
import dev.aqua.client.trapping.Carts;
import dev.aqua.client.trapping.DeathAlerts;
import dev.aqua.client.trapping.Fuses;
import dev.aqua.client.trapping.RailTimer;
import dev.aqua.client.trapping.Sight;
import dev.aqua.client.trapping.TargetCard;
import dev.aqua.client.trapping.TrapPlanner;
import dev.aqua.client.trapping.TrapZone;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.UUID;

/** Trapping tools with players, minecarts and TNT in the test world, in the open and behind a wall. */
@SuppressWarnings("UnstableApiUsage")
public final class TrappingSection extends Section {
    private static final int FAKE_ID = 990_001;
    private int x;
    private int y;
    private int z;

    @Override
    protected void run() {
        int before = problems();
        int[] size = context.computeOnClient(mc -> new int[]{mc.getWindow().getWidth(), mc.getWindow().getHeight(), mc.options.getGuiScale().getValue()});
        size(1600, 900, 2);
        List<String> wasOn = context.computeOnClient(mc -> {
            mc.setScreen(null);
            List<String> on = Aqua.modules().inCategory(Category.HUD).stream().filter(m -> m.isEnabled() && !m.id().equals("hud")).map(m -> m.id()).toList();
            on.forEach(id -> Aqua.modules().byId(id).setEnabled(false, false));
            return on;
        });
        command("gamemode creative @a");
        command("time set 1000");
        command("tp @a 200 -60 200 0 0");
        ticks(20);
        // Aqua takes land it has not received for a wall, so the land has to be there first.
        for (int i = 0; i < 120 && !context.computeOnClient(mc -> {
            for (int cx = 11; cx <= 13; cx++) {
                for (int cz = 11; cz <= 14; cz++) {
                    if (mc.world.getChunk(cx, cz, net.minecraft.world.chunk.ChunkStatus.FULL, false) == null) {
                        return false;
                    }
                }
            }
            return true;
        }); i++) {
            ticks(5);
        }
        ground();
        int[] at = context.computeOnClient(mc -> new int[]{mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ()});
        x = at[0];
        y = at[1];
        z = at[2];
        try {
            zoneAndTarget();
            carts();
            tnt();
            arrows();
            kit();
            deaths();
            timer();
            planner();
        } finally {
            context.runOnClient(mc -> {
                mc.setScreen(null);
                Entity e = mc.world.getEntityById(FAKE_ID);
                if (e != null) {
                    e.discard();
                }
                TrapZone.get().clear();
                Aqua.modules().inCategory(Category.TRAPPING).forEach(m -> m.setEnabled(false, false));
                wasOn.forEach(id -> Aqua.modules().byId(id).setEnabled(true, false));
            });
            command("kill @e[type=tnt_minecart]");
            command("fill " + (x - 6) + " " + y + " " + (z + 1) + " " + (x + 6) + " " + (y + 5) + " " + (z + 14) + " air");
            command("clear @a");
            size(size[0], size[1], size[2]);
        }
        noProblemsSince(before, "Trapping");
    }

    private void size(int w, int h, int scale) {
        context.getInput().resizeWindow(w, h);
        context.runOnClient(mc -> {
            mc.options.getGuiScale().setValue(scale);
            mc.onResolutionChanged();
        });
        ticks(5);
    }

    private void press(String id) {
        double[] p = context.computeOnClient(mc -> Kit.center(id));
        if (p == null) {
            check(false, "'" + id + "' is on screen");
            return;
        }
        context.getInput().setCursorPos(p[0], p[1]);
        ticks(2);
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
        ticks(3);
    }

    /** Another player in the client's world, as the server would show them. */
    private void player(double px, double py, double pz) {
        context.runOnClient(mc -> {
            Entity old = mc.world.getEntityById(FAKE_ID);
            if (old != null) {
                old.discard();
            }
            OtherClientPlayerEntity p = new OtherClientPlayerEntity(mc.world, new GameProfile(UUID.nameUUIDFromBytes("Trapped".getBytes()), "Trapped"));
            p.setId(FAKE_ID);
            p.refreshPositionAndAngles(px, py, pz, 180, 0);
            p.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
            p.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
            p.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
            p.equipStack(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING));
            mc.world.addEntity(p);
        });
        ticks(6);
    }

    private boolean inZone() {
        return context.computeOnClient(mc -> TrapZone.get().inside().contains("Trapped"));
    }

    private String target() {
        return context.computeOnClient(mc -> ((TargetCard) Aqua.modules().byId("target_card")).shown());
    }

    private void zoneAndTarget() {
        set("trap_zone", "size", "2");
        set("target_card", "linger", "0");
        command("tp @a " + (x + 0.5) + " " + y + " " + (z + 0.5) + " 0 35");
        ticks(8);
        enable("trap_zone", true);
        enable("target_card", true);
        enable("trap_status", true);
        // The spot is a block looked at within reach; then look up again.
        context.runOnClient(mc -> TrapZone.get().here());
        check(context.computeOnClient(mc -> TrapZone.get().box() != null), "A zone can be set where you look");
        int[] mid = context.computeOnClient(mc -> {
            var c = TrapZone.get().box().getCenter();
            return new int[]{(int) Math.floor(c.x), (int) Math.floor(c.z)};
        });
        command("tp @a " + (x + 0.5) + " " + y + " " + (z - 4.5) + " 0 8");
        ticks(8);
        check(!inZone(), "An empty zone gives no cue");
        player(mid[0] + 0.5, y, mid[1] + 0.5);
        check(context.computeOnClient(mc -> Sight.sees(mc.world.getEntityById(FAKE_ID))), "A player in the open can be seen");
        check(inZone(), "A visible player in the zone gives the cue");
        check("Trapped".equals(target()), "The target card shows the player looked at");
        ticks(6);
        shown("target_card");
        shown("trap_status");
        shot("trapping_zone");
        // A wall between: nothing may be known.
        command("fill " + (x - 6) + " " + y + " " + (z - 2) + " " + (x + 6) + " " + (y + 5) + " " + (z - 2) + " stone");
        ticks(10);
        check(!context.computeOnClient(mc -> Sight.sees(mc.world.getEntityById(FAKE_ID))), "Behind a wall the player is not seen");
        check(!inZone(), "Behind a wall there is no cue");
        check(target() == null, "Behind a wall there is no target card");
        shot("trapping_wall");
        command("fill " + (x - 6) + " " + y + " " + (z - 2) + " " + (x + 6) + " " + (y + 5) + " " + (z - 2) + " glass");
        ticks(10);
        check(inZone(), "Through glass the player is seen again");
        command("fill " + (x - 6) + " " + y + " " + (z - 2) + " " + (x + 6) + " " + (y + 5) + " " + (z - 2) + " air");
        command("tp @a " + (x + 0.5) + " " + y + " " + (z - 4.5) + " 180 8");
        ticks(10);
        check(!inZone(), "With your back turned there is no cue");
        command("tp @a " + (x + 0.5) + " " + y + " " + (z - 4.5) + " 0 8");
        ticks(6);
        player(mid[0] + 6.5, y, mid[1] + 0.5);
        check(!inZone(), "A player beside the zone gives no cue");
    }

    private void carts() {
        enable("minecart_counter", true);
        int[] mid = context.computeOnClient(mc -> {
            Entity e = mc.world.getEntityById(FAKE_ID);
            if (e != null) {
                e.discard();
            }
            var c = TrapZone.get().box().getCenter();
            return new int[]{(int) Math.floor(c.x), (int) Math.floor(c.z)};
        });
        command("setblock " + mid[0] + " " + y + " " + mid[1] + " rail");
        for (int i = 0; i < 14; i++) {
            command("summon tnt_minecart " + (mid[0] + 0.5) + " " + (y + 0.1) + " " + (mid[1] + 0.5) + " {NoGravity:1b,NoAI:1b}");
        }
        ticks(3);
        command("tp @a " + (x + 0.5) + " " + y + " " + (z - 2.5) + " 0 20");
        ticks(8);
        int seen = context.computeOnClient(mc -> Carts.inZone(Sight.carts()));
        int all = context.computeOnClient(mc -> {
            int n = 0;
            for (Entity e : mc.world.getEntities()) {
                n += e instanceof net.minecraft.entity.vehicle.TntMinecartEntity && e.getBoundingBox().intersects(TrapZone.get().box()) ? 1 : 0;
            }
            return n;
        });
        check(seen == all && seen > 0, "All " + all + " minecarts in the zone are counted: " + seen);
        check(context.computeOnClient(mc -> Carts.atCrosshair(Sight.carts())) > 0, "The stack where you look is counted");
        shown("minecart_counter");
        shot("trapping_carts");
        command("fill " + (x - 6) + " " + y + " " + z + " " + (x + 6) + " " + (y + 5) + " " + z + " stone");
        ticks(8);
        check(context.computeOnClient(mc -> Sight.carts().isEmpty()), "Minecarts behind a wall are not counted");
        command("fill " + (x - 6) + " " + y + " " + z + " " + (x + 6) + " " + (y + 5) + " " + z + " air");
        command("kill @e[type=tnt_minecart]");
        ticks(4);
    }

    private void tnt() {
        enable("tnt_timers", true);
        command("tp @a " + (x + 0.5) + " " + y + " " + (z - 6.5) + " 0 5");
        command("gamerule tnt_explodes false");
        ticks(4);
        command("summon tnt " + (x + 0.5) + " " + y + " " + (z + 4.5) + " {fuse:75}");
        command("summon tnt " + (x + 0.5) + " " + y + " " + (z + 4.5) + " {fuse:75}");
        command("summon tnt " + (x + 3.5) + " " + y + " " + (z + 4.5) + " {fuse:38}");
        ticks(8);
        List<Integer> l = context.computeOnClient(mc -> Fuses.lit().stream().map(f -> f.count() * 1000 + f.fuse()).toList());
        check(l.size() == 2 && l.get(0) / 1000 == 1 && l.get(1) / 1000 == 2, "Lit TNT is timed, soonest first, stacks counted: " + l);
        shot("trapping_tnt");
        command("fill " + (x - 6) + " " + y + " " + z + " " + (x + 6) + " " + (y + 5) + " " + z + " stone");
        ticks(5);
        check(context.computeOnClient(mc -> Fuses.lit().isEmpty()), "Lit TNT behind a wall has no timer");
        command("kill @e[type=tnt]");
        command("fill " + (x - 6) + " " + y + " " + z + " " + (x + 6) + " " + (y + 5) + " " + z + " air");
        ticks(4);
    }

    private void arrows() {
        enable("arrow_panel", true);
        command("clear @a");
        command("item replace entity @a weapon.mainhand with bow[enchantments={power:5}]");
        command("give @a arrow 96");
        command("give @a spectral_arrow 12");
        command("give @a tipped_arrow[potion_contents={potion:\"minecraft:slowness\"}] 32");
        command("gamemode survival @a");
        ticks(6);
        context.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        ticks(26);
        shown("arrow_panel");
        shot("trapping_bow");
        float hurt = context.computeOnClient(mc -> net.minecraft.item.BowItem.getPullProgress(mc.player.getItemUseTime()));
        check(hurt >= 1f, "The bow is drawn");
        // Power 5: 2.0 + 3.0 = 5 a unit of speed, 3 blocks a tick, half as much again plus one on a critical hit.
        check(java.util.Arrays.equals(Arrows.damage(3f, 5, true), new int[]{15, 23}), "A full Power V shot does 15 to 23 before armour");
        check(java.util.Arrays.equals(Arrows.damage(3f, 0, true), new int[]{6, 10}), "A full plain shot does 6 to 10 before armour");
        // Put the bow away before letting go: the test shoots nothing.
        context.getInput().pressKey(GLFW.GLFW_KEY_9);
        ticks(2);
        context.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        ticks(2);
        context.getInput().pressKey(GLFW.GLFW_KEY_1);
        ticks(2);
    }

    private void kit() {
        enable("trap_kit", true);
        command("give @a ender_pearl 14");
        command("give @a totem_of_undying");
        command("give @a wind_charge 48");
        command("give @a rail 32");
        ticks(4);
        context.runOnClient(mc -> mc.player.getItemCooldownManager().set(new ItemStack(Items.ENDER_PEARL), 100));
        ticks(10);
        shown("trap_kit");
        shot("trapping_kit");
        command("gamemode creative @a");
    }

    private void deaths() {
        enable("death_alerts", true);
        int n = context.computeOnClient(mc -> DeathAlerts.deaths().size());
        String me = context.computeOnClient(mc -> mc.player.getGameProfile().name());
        set("death_alerts", "own", "true");
        say(Text.literal(me + " was slain by Zombie"));
        say(Text.literal("Nobody_Here was slain by Zombie"));
        say(Text.literal("<Steve> " + me + " was slain by me lol"));
        say(Text.literal(me + " was here"));
        ticks(6);
        int now = context.computeOnClient(mc -> DeathAlerts.deaths().size());
        check(now - n == 1, "Death messages about players here are heard, chat and strangers are not: " + (now - n));
        say(Text.translatable("death.attack.arrow", Text.literal(me), Text.literal("Skeleton")));
        ticks(4);
        check(context.computeOnClient(mc -> DeathAlerts.deaths().get(0).by()).equals("Skeleton"), "The game's own death message names who did it");
        shot("trapping_death");
    }

    private void say(Text t) {
        sp.getServer().runOnServer(s -> s.getPlayerManager().getPlayerList().get(0).sendMessage(t));
    }

    private void shown(String id) {
        check(context.computeOnClient(mc -> Aqua.hud().showing(id)), "Panel '" + id + "' is on the screen");
    }

    private void timer() {
        set("rail_timer", "seconds", "2");
        enable("rail_timer", true);
        ticks(20);
        check(!context.computeOnClient(mc -> RailTimer.get().running()), "The countdown never starts by itself");
        context.runOnClient(mc -> RailTimer.get().press());
        ticks(10);
        check(context.computeOnClient(mc -> RailTimer.get().running() && RailTimer.get().left() < 2), "It runs once you start it");
        shown("rail_timer");
        shot("trapping_timer");
        long t = System.currentTimeMillis();
        while (System.currentTimeMillis() - t < 2600) {
            ticks(2);
        }
        check(!context.computeOnClient(mc -> RailTimer.get().running()), "It ends at zero and stays stopped");
    }

    private void planner() {
        context.runOnClient(mc -> Aqua.modules().byId("trap_planner").setEnabled(true, false));
        ticks(14);
        check(context.computeOnClient(mc -> mc.currentScreen instanceof TrapPlanner), "The Trap Planner opens");
        press("trap.step.0");
        press("trap.step.1");
        check(context.computeOnClient(mc -> RailTimer.get().done(RailTimer.get().steps().get(0))), "A checklist step is ticked by a click");
        press("trap.start");
        check(context.computeOnClient(mc -> RailTimer.get().running()), "Start begins the countdown");
        ticks(6);
        shot("trapping_planner");
        press("side.tools");
        ticks(10);
        shot("trapping_tools");
        press("side.deaths");
        ticks(10);
        shot("trapping_deaths");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(3);
        check(context.computeOnClient(mc -> mc.currentScreen == null), "Escape closes the planner");
    }
}
