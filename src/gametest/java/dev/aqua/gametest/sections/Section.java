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
        run();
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

    protected final void ticks(int n) {
        context.waitTicks(n);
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
