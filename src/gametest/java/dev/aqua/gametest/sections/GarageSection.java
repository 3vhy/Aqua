package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.garage.Garage;
import dev.aqua.client.garage.Ride;
import net.minecraft.client.option.Perspective;
import org.lwjgl.glfw.GLFW;

/** The garage: every ride comes, opens, drives, turns, lights up and lets you out again, and the server notices nothing. */
public final class GarageSection extends Section {
    private Garage garage() {
        return Aqua.modules().get(Garage.class);
    }

    private Garage.State state() {
        return context.computeOnClient(mc -> garage().state());
    }

    private float[] moving() {
        return context.computeOnClient(mc -> garage().moving());
    }

    private void view(Perspective p) {
        context.runOnClient(mc -> mc.options.setPerspective(p));
    }

    private void look(float yaw, float pitch) {
        context.runOnClient(mc -> {
            mc.player.setYaw(yaw);
            mc.player.setPitch(pitch);
        });
    }

    private void key(int k) {
        context.getInput().pressKey(k);
        ticks(2);
    }

    private boolean until(Garage.State s, int most) {
        for (int i = 0; i < most; i += 2) {
            if (state() == s) {
                return true;
            }
            ticks(2);
        }
        return state() == s;
    }

    private void scene() {
        command("time set 3000");
        command("weather clear");
        command("fill -30 -61 -30 30 -61 90 grass_block");
        command("fill -4 -61 -30 4 -61 90 gray_concrete");
        for (int z = -20; z < 80; z += 12) {
            command("fill 9 -60 " + z + " 11 -54 " + (z + 2) + " oak_log");
            command("fill 7 -55 " + (z - 2) + " 13 -51 " + (z + 4) + " cherry_leaves");
            command("fill -14 -60 " + z + " -9 -" + (56 - (z & 3)) + " " + (z + 6) + " " + (z % 24 == 4 ? "bricks" : "sandstone"));
        }
        ticks(20);
    }

    @Override
    public void run() {
        int problems = problems();
        context.getInput().resizeWindow(1280, 720);
        java.util.List<String> on = context.computeOnClient(mc -> Aqua.modules().all().stream().filter(m -> m.isEnabled()).map(m -> m.id()).toList());
        context.runOnClient(mc -> {
            for (var m : Aqua.modules().all()) {
                m.setEnabled(false, false);
            }
            garage().resetToDefaults();
            garage().setEnabled(true, false);
        });
        scene();
        for (Ride r : Ride.values()) {
            one(r);
        }
        night();
        noProblemsSince(problems, "Garage: no recovered errors");
        // Leave the world and the modules as they were for the tests after this one.
        command("fill 7 -60 -30 13 -51 90 air");
        command("fill -14 -60 -30 -9 -51 90 air");
        command("fill -4 -61 -30 4 -61 90 grass_block");
        context.runOnClient(mc -> on.forEach(id -> Aqua.modules().byId(id).setEnabled(true, false)));
        ticks(10);
    }

    private void one(Ride r) {
        String n = r.name();
        view(Perspective.FIRST_PERSON);
        command("tp @a 0.5 -60 0.5 -90 12");
        ticks(6);
        set("garage", "ride", "\"" + n + "\"");
        key(dev.aqua.client.module.KeybindManager.garageKey());
        check(state() == Garage.State.PARKED, n + ": the key calls it");
        for (int i = 0; i < 300 && !context.computeOnClient(mc -> garage().modelReady()); i++) {
            ticks(2);
        }
        check(context.computeOnClient(mc -> garage().modelReady()), n + ": its model is built");
        ticks(40);
        shot("garage_" + n.toLowerCase() + "_parked");
        check(context.computeOnClient(mc -> garage().aimed()), n + ": you look at it");
        context.getInput().pressMouse(1);
        ticks(8);
        check(state() == Garage.State.ENTERING, n + ": a click gets you in");
        if (r.ordinal() < 2) {
            shot("garage_" + n.toLowerCase() + "_door");
        }
        check(until(Garage.State.DRIVING, 60), n + ": you sit in it");
        command("tp @a 0.5 -60 0.5 0 6");
        ticks(6);
        look(0, 8);
        double[] before = context.computeOnClient(mc -> new double[]{mc.player.getX(), mc.player.getZ()});
        context.getInput().holdKeyFor(o -> o.forwardKey, 24);
        shot("garage_" + n.toLowerCase() + "_seat");
        float[] m = moving();
        double[] after = context.computeOnClient(mc -> new double[]{mc.player.getX(), mc.player.getZ()});
        check(Math.abs(m[4]) > 2, n + ": its wheels turn (" + m[4] + ")");
        check(after[1] - before[1] > 3 && after[1] - before[1] < 7.5, "It is no faster than walking (" + Math.round((after[1] - before[1]) * 10) / 10.0 + " blocks in 1.2 s)");
        double gap = context.computeOnClient(mc -> {
            double[] p = garage().place();
            return Math.hypot(p[0] - mc.player.getX(), p[2] - mc.player.getZ());
        });
        check(gap < 1.2, n + ": it is around you (" + Math.round(gap * 100) / 100.0 + ")");
        // Seen from outside, in a bend.
        view(Perspective.THIRD_PERSON_FRONT);
        look(0, 10);
        context.getInput().holdKey(o -> o.forwardKey);
        ticks(6);
        for (int i = 1; i <= 8; i++) {
            look(-i * 5, 10);
            ticks(1);
        }
        shot("garage_" + n.toLowerCase() + "_drive");
        m = moving();
        check(m[2] > 0.05f, n + ": the wheels steer into a left bend (" + m[2] + ")");
        if (r == Ride.KINGFISHER) {
            check(m[3] > 0.10f, "The superbike leans into it (" + m[3] + ")");
        }
        context.getInput().releaseKey(o -> o.forwardKey);
        view(Perspective.THIRD_PERSON_BACK);
        ticks(8);
        shot("garage_" + n.toLowerCase() + "_back");
        view(Perspective.FIRST_PERSON);
        if (r == Ride.LAGOON) {
            check(context.computeOnClient(mc -> garage().pressDash("LIGHTS")) && context.computeOnClient(mc -> garage().lights()), "The dash switches the lights on");
            context.runOnClient(mc -> garage().pressDash("LIGHTS"));
            check(context.computeOnClient(mc -> garage().pressDash("HORN")), "The horn answers");
            check(context.computeOnClient(mc -> garage().soundVolume()) > 0, "The engine runs");
            look(headingYaw() - 34, 24);
            ticks(4);
            shot("garage_dash");
        }
        context.getInput().holdKeyFor(o -> o.sneakKey, 3);
        check(until(Garage.State.PARKED, 60), n + ": sneaking lets you out");
        ticks(4);
        key(dev.aqua.client.module.KeybindManager.garageKey());
        check(state() == Garage.State.GONE, n + ": the key sends it away");
        look(0, 0);
    }

    private float headingYaw() {
        return context.computeOnClient(mc -> garage().heading());
    }

    private void night() {
        command("time set 18000");
        command("tp @a 0.5 -60 0.5 -90 12");
        set("garage", "ride", "\"RIPTIDE\"");
        ticks(6);
        key(dev.aqua.client.module.KeybindManager.garageKey());
        ticks(30);
        context.getInput().pressMouse(1);
        until(Garage.State.DRIVING, 80);
        command("tp @a 0.5 -60 0.5 0 6");
        ticks(20);
        check(context.computeOnClient(mc -> garage().lights()), "At night the lights come on by themselves");
        shot("garage_night_seat");
        view(Perspective.THIRD_PERSON_FRONT);
        ticks(6);
        shot("garage_night_front");
        view(Perspective.FIRST_PERSON);
        command("time set 3000");
        context.runOnClient(mc -> garage().setEnabled(false, false));
        ticks(3);
        check(state() == Garage.State.GONE, "Switched off, it is gone");
    }
}
