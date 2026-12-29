package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.qol.AutoElytra;
import net.minecraft.item.Items;
import org.lwjgl.glfw.GLFW;

/** Auto Elytra in a real flight: it waits for your first rocket, keeps the boost going, and stops when told. */
public final class AutoElytraSection extends Section {
    private int left() {
        return context.computeOnClient(mc -> mc.player.getInventory().count(Items.FIREWORK_ROCKET));
    }

    private int fired() {
        return context.computeOnClient(mc -> Aqua.modules().get(AutoElytra.class).fired());
    }

    private void glide() {
        command("tp @a 0.5 240 0.5 0 -8");
        ticks(8);
        for (int i = 0; i < 20 && !context.computeOnClient(mc -> mc.player.isGliding()); i++) {
            context.getInput().holdKeyFor(GLFW.GLFW_KEY_SPACE, 2);
            ticks(2);
        }
        check(context.computeOnClient(mc -> mc.player.isGliding()), "The player glides");
    }

    @Override
    protected void run() {
        int before = problems();
        command("gamemode survival @a");
        command("effect give @a resistance 600 4");
        command("item replace entity @a armor.chest with minecraft:elytra");
        command("item replace entity @a hotbar.0 with minecraft:firework_rocket[fireworks={flight_duration:1b}] 64");
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        enable("auto_elytra", true);
        glide();
        ticks(25);
        check(fired() == 0 && left() == 64, "It leaves the first rocket to you");
        context.getInput().pressMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        // Seven seconds of flight: the boost must hardly ever stop.
        int gaps = 0;
        for (int i = 0; i < 70; i++) {
            ticks(2);
            if (i > 4 && context.computeOnClient(mc -> mc.world.getEntitiesByClass(net.minecraft.entity.projectile.FireworkRocketEntity.class, mc.player.getBoundingBox().expand(12), e -> true).isEmpty())) {
                gaps++;
            }
        }
        int own = fired();
        shot("auto_elytra");
        check(own >= 5 && own <= 9, "It went on by itself (" + own + " in 7 s)");
        check(gaps <= 3, "The boost goes on without a gap (" + gaps + " of 65 looks)");
        // Another item in the hand: the chain ends and does not start again by itself.
        command("item replace entity @a hotbar.1 with minecraft:stick");
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(1));
        int n = fired();
        ticks(80);
        check(64 - left() == n + 1, "Every rocket counted: yours and " + n + " of its own, " + (64 - left()) + " used");
        context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        ticks(20);
        check(fired() == n, "Putting the rockets away ends it");
        // Rockets that explode hurt, so they are never used.
        command("item replace entity @a hotbar.0 with minecraft:firework_rocket[fireworks={flight_duration:1b,explosions:[{shape:\"small_ball\",colors:[I;255]}]}] 64");
        ticks(5);
        n = fired();
        set("auto_elytra", "first", "true");
        glide();
        ticks(20);
        check(fired() == n, "Rockets that explode are left alone");
        command("item replace entity @a hotbar.0 with minecraft:firework_rocket[fireworks={flight_duration:1b}] 64");
        ticks(30);
        check(fired() > n, "With 'Fire the first one too' it starts by itself");
        enable("auto_elytra", false);
        int off = fired();
        ticks(40);
        check(fired() == off, "Switched off, it does nothing");
        set("auto_elytra", "first", "false");
        command("clear @a");
        command("gamemode creative @a");
        command("tp @a 0.5 -60 0.5 0 0");
        noProblemsSince(before, "Auto Elytra");
    }
}
