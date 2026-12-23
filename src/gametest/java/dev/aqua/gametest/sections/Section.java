package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.Setting;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import java.util.function.Consumer;

/**
 * One part of the in-game test suite. Every section runs in the full suite; run some of them alone,
 * in a fresh flat world, with {@code tools/quick_test.sh name[,name]}.
 */
@SuppressWarnings("UnstableApiUsage")
public abstract class Section {
    protected ClientGameTestContext context;
    protected TestSingleplayerContext sp;
    private Consumer<String> pass;
    private Consumer<String> fail;

    public final void start(ClientGameTestContext c, TestSingleplayerContext world, Consumer<String> onPass, Consumer<String> onFail) {
        context = c;
        sp = world;
        pass = onPass;
        fail = onFail;
        ground();
        run();
    }

    /** On a busy computer the world can arrive long after the player: waits until there is ground all round. */
    protected final void ground() {
        for (int i = 0; i < 200; i++) {
            boolean there = context.computeOnClient(mc -> {
                if (mc.world == null || mc.player == null) {
                    return true;
                }
                for (int x = -1; x <= 1; x++) {
                    for (int z = -1; z <= 1; z++) {
                        if (mc.world.getChunk((mc.player.getBlockX() >> 4) + x, (mc.player.getBlockZ() >> 4) + z,
                                net.minecraft.world.chunk.ChunkStatus.FULL, false) == null) {
                            return false;
                        }
                    }
                }
                return true;
            });
            if (there) {
                return;
            }
            context.waitTicks(5);
        }
    }

    protected abstract void run();

    protected final void pass(String what) {
        pass.accept(what);
    }

    /** Records a pass, or fails the run. */
    protected final void check(boolean ok, String what) {
        if (ok) {
            pass.accept(what);
        } else {
            fail.accept(what);
        }
    }

    private static volatile int frames = -1;

    /** Frames of the world drawn since the first {@link #ticks}. */
    protected final int frames() {
        return frames;
    }

    /** Waits; on a crowded processor also until the world was drawn once more, so there is something to look at. */
    protected final void ticks(int n) {
        if (frames < 0) {
            frames = 0;
            net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.END_MAIN.register(c -> frames++);
        }
        int before = frames;
        context.waitTicks(n);
        for (int i = 0; n > 1 && i < 20 && frames < before + 2; i++) {
            context.waitTick();
        }
    }

    /** Saves a screenshot in build/run/clientGameTest/screenshots (and in the results folder). */
    protected final void shot(String name) {
        context.takeScreenshot(name);
    }

    protected final void command(String cmd) {
        sp.getServer().runCommand(cmd);
    }

    protected final void enable(String module, boolean on) {
        context.runOnClient(mc -> Aqua.modules().byId(module).setEnabled(on, false));
        context.waitTicks(1);
        check(context.computeOnClient(mc -> Aqua.modules().byId(module).isEnabled()) == on, "Module '" + module + "' is " + (on ? "on" : "off"));
    }

    protected static Setting<?> setting(String module, String id) {
        Module m = Aqua.modules().byId(module);
        for (Setting<?> s : m.settings()) {
            if (s.id().equals(id)) {
                return s;
            }
        }
        throw new IllegalStateException("No setting " + module + "." + id);
    }

    /** Sets a setting from its JSON form ("true", "0.5", an enum constant's name in quotes, ...). */
    protected final void set(String module, String id, String json) {
        context.runOnClient(mc -> setting(module, id).fromJson(com.google.gson.JsonParser.parseString(json)));
    }

    /** Fails if Aqua recovered from any error since {@code before} (see {@link #problems()}). */
    protected final void noProblemsSince(int before, String what) {
        int now = problems();
        check(now == before, what + ": no recovered errors" + (now == before ? "" : " (" + context.computeOnClient(mc ->
                String.join("; ", dev.aqua.client.util.Problems.all())) + ")"));
    }

    protected final int problems() {
        return context.computeOnClient(mc -> dev.aqua.client.util.Problems.count());
    }
}
