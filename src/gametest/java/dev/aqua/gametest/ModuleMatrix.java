package dev.aqua.gametest;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.KeySetting;
import dev.aqua.client.setting.ListSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.Setting;
import dev.aqua.client.setting.StringSetting;
import dev.aqua.client.util.FrameStats;
import dev.aqua.client.util.Problems;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The per-module test matrix (AQUA_TEST_ONLY=module_matrix). Every registered module, one by one: on,
 * drawn in first and third person, every setting tried (every choice of every option, numbers at
 * their minimum and maximum, switches both ways, colours, text with other scripts, lists, keys), its
 * key bind set and cleared, its config exported, changed and imported back, off again. Problems
 * reported by Aqua's error handling count as failures. Then the whole client: everything on, a
 * dimension change, death and respawn, a profile switch, GUI scales and window shapes, memory.
 * Results go to aqua-module-matrix.md in the game folder.
 */
@SuppressWarnings({"UnstableApiUsage", "unchecked", "rawtypes"})
final class ModuleMatrix {
    private ModuleMatrix() {}

    private record Row(String id, String name, String category, int settings, int tried, int skipped, String result, String notes,
                       double msOn) {}

    static void run(ClientGameTestContext context, TestSingleplayerContext sp) {
        var s = sp.getServer();
        s.runCommand("gamerule advance_time false");
        s.runCommand("gamerule advance_weather false");
        s.runCommand("gamerule spawn_mobs false");
        s.runCommand("gamerule immediate_respawn true");
        s.runCommand("time set 6000");
        s.runCommand("summon minecraft:zombie ~2 ~ ~4 {NoAI:1b,Silent:1b,PersistenceRequired:1b}");
        s.runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
        List<Module> all = new ArrayList<>(context.computeOnClient(mc -> Aqua.modules().all()));
        all.sort(Comparator.comparing((Module m) -> m.category().name()).thenComparing(Module::name, String.CASE_INSENSITIVE_ORDER));
        // Start from everything off, as a fresh baseline.
        List<String> wasOn = context.computeOnClient(mc -> {
            List<String> on = new ArrayList<>();
            for (Module m : Aqua.modules().all()) {
                if (m.isEnabled()) {
                    on.add(m.id());
                }
                m.setEnabled(false, false);
            }
            return on;
        });
        context.waitTicks(20);
        double baseline = context.computeOnClient(mc -> FrameStats.frameTimeMs());
        List<Row> rows = new ArrayList<>();
        for (Module m : all) {
            rows.add(one(context, m));
        }
        List<String> scenario = scenarios(context, sp, all);
        // Put back what was on before.
        context.runOnClient(mc -> {
            for (Module m : Aqua.modules().all()) {
                m.setEnabled(wasOn.contains(m.id()), false);
            }
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        });
        write(rows, scenario, baseline);
    }

    private static Row one(ClientGameTestContext context, Module m) {
        int p0 = context.computeOnClient(mc -> Problems.count());
        List<String> notes = new ArrayList<>();
        String original = context.computeOnClient(mc -> m.exportConfig());
        // On, then drawn in first and third person.
        context.runOnClient(mc -> {
            m.setEnabled(true, false);
            mc.options.setPerspective(Perspective.FIRST_PERSON);
        });
        context.waitTicks(3);
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.THIRD_PERSON_BACK));
        context.waitTicks(3);
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));
        context.waitTicks(6);
        double msOn = context.computeOnClient(mc -> FrameStats.frameTimeMs());
        // Every setting.
        int[] counts = new int[2];
        for (Setting<?> st : m.settings()) {
            try {
                if (!tryOne(context, st)) {
                    counts[1]++;
                } else {
                    counts[0]++;
                }
            } catch (Throwable t) {
                notes.add("setting '" + st.id() + "' threw " + t);
            }
        }
        // Key bind: set and clear.
        context.runOnClient(mc -> m.bind().set(InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F10));
        boolean bound = context.computeOnClient(mc -> m.bind().isBound() && m.bind().code() == GLFW.GLFW_KEY_F10);
        context.runOnClient(mc -> m.bind().clear());
        boolean cleared = context.computeOnClient(mc -> !m.bind().isBound());
        if (!bound || !cleared) {
            notes.add("key bind did not set or clear");
        }
        // Config: change a number, import the original back, check it is restored.
        String restored = context.computeOnClient(mc -> {
            NumberSetting n = null;
            for (Setting<?> st : m.settings()) {
                if (st instanceof NumberSetting ns) {
                    n = ns;
                    break;
                }
            }
            if (n == null) {
                return !m.importConfig(original) ? "import failed" : m.exportConfig().equals(original) ? "ok" : "not restored";
            }
            double before = n.get();
            n.set(before == n.max() ? n.min() : n.max());
            boolean imported = m.importConfig(original);
            // Every setting is back, not only this one (a preset may have changed several).
            return !imported ? "import failed" : m.exportConfig().equals(original) ? "ok" : "not restored";
        });
        if (!restored.equals("ok")) {
            notes.add("config " + restored);
        }
        context.runOnClient(mc -> m.setEnabled(false, false));
        context.waitTicks(2);
        context.runOnClient(mc -> m.importConfig(original));
        int p1 = context.computeOnClient(mc -> Problems.count());
        if (p1 > p0) {
            List<String> all = context.computeOnClient(mc -> Problems.all());
            for (int i = Math.max(0, all.size() - (p1 - p0)); i < all.size(); i++) {
                notes.add(all.get(i));
            }
        }
        String result = notes.isEmpty() ? "PASS" : "FAIL";
        System.out.println("AQUA MATRIX " + result + " " + m.id() + (notes.isEmpty() ? "" : " " + notes));
        return new Row(m.id(), m.name(), m.category().name(), m.settings().size(), counts[0], counts[1], result, String.join("; ", notes), msOn);
    }

    /** Tries every value of one setting for a frame or two, then puts it back. Returns false if not tried. */
    private static boolean tryOne(ClientGameTestContext context, Setting<?> st) {
        if (st instanceof ActionSetting) {
            return false; // buttons such as "Reset all" act on other settings: not pressed here
        }
        String before = context.computeOnClient(mc -> st.toJson().toString());
        if (st instanceof BoolSetting b) {
            context.runOnClient(mc -> b.set(!b.get()));
            context.waitTicks(1);
        } else if (st instanceof EnumSetting e) {
            for (Object v : e.values()) {
                context.runOnClient(mc -> e.set((Enum) v));
                context.waitTicks(1);
            }
        } else if (st instanceof NumberSetting n) {
            context.runOnClient(mc -> n.set(n.min()));
            context.waitTicks(1);
            context.runOnClient(mc -> n.set(n.max()));
            context.waitTicks(1);
        } else if (st instanceof ColorSetting c) {
            context.runOnClient(mc -> c.set(0xFFFF3355));
            context.waitTicks(1);
        } else if (st instanceof StringSetting t) {
            context.runOnClient(mc -> t.set("Tëst 漢字 ✓"));
            context.waitTicks(1);
        } else if (st instanceof ListSetting l) {
            context.runOnClient(mc -> l.add("MatrixTest"));
            context.waitTicks(1);
            context.runOnClient(mc -> l.remove("MatrixTest"));
        } else if (st instanceof KeySetting k) {
            context.runOnClient(mc -> k.setKey(InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F9));
            context.waitTicks(1);
            context.runOnClient(mc -> k.clear());
        } else {
            return false;
        }
        context.runOnClient(mc -> st.fromJson(com.google.gson.JsonParser.parseString(before)));
        return true;
    }

    // ------------------------------------------------------------------ whole-client scenarios

    private static List<String> scenarios(ClientGameTestContext context, TestSingleplayerContext sp, List<Module> all) {
        List<String> out = new ArrayList<>();
        var s = sp.getServer();
        Runtime rt = Runtime.getRuntime();
        System.gc();
        long mem0 = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        // Everything on at once.
        int p0 = context.computeOnClient(mc -> Problems.count());
        context.runOnClient(mc -> {
            for (Module m : all) {
                m.setEnabled(true, false);
            }
        });
        context.waitTicks(30);
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.THIRD_PERSON_BACK));
        context.waitTicks(20);
        context.takeScreenshot("matrix_all_on_third_person");
        context.runOnClient(mc -> mc.options.setPerspective(Perspective.FIRST_PERSON));
        context.waitTicks(20);
        context.takeScreenshot("matrix_all_on_first_person");
        out.add(line("All modules on together, first and third person", context, p0));
        // Dimensions.
        p0 = context.computeOnClient(mc -> Problems.count());
        s.runCommand("execute in minecraft:the_nether run tp @a 0 100 0");
        context.waitTicks(80);
        context.takeScreenshot("matrix_nether");
        s.runCommand("execute in minecraft:the_end run tp @a 100 60 0");
        context.waitTicks(80);
        s.runCommand("execute in minecraft:overworld run tp @a 0 -60 0");
        context.waitTicks(80);
        out.add(line("Nether, End and back to the Overworld with everything on", context, p0));
        // Death and respawn.
        p0 = context.computeOnClient(mc -> Problems.count());
        s.runCommand("gamemode survival @a");
        s.runCommand("kill @a");
        context.waitTicks(30);
        context.runOnClient(mc -> {
            if (mc.player != null && mc.player.isDead()) {
                mc.player.requestRespawn();
            }
        });
        context.waitTicks(40);
        s.runCommand("gamemode creative @a");
        boolean alive = context.computeOnClient(mc -> mc.player != null && !mc.player.isDead());
        out.add(line("Death and respawn with everything on" + (alive ? "" : " (player did not respawn)"), context, p0));
        // GUI scales and window shapes (16:9, 16:10, ultrawide, 4:3) with menus open.
        p0 = context.computeOnClient(mc -> Problems.count());
        int[][] sizes = {{1280, 720}, {1920, 1200}, {2560, 1080}, {1024, 768}};
        for (int[] sz : sizes) {
            context.getInput().resizeWindow(sz[0], sz[1]);
            for (int scale = 1; scale <= 4; scale++) {
                final int gs = scale;
                context.runOnClient(mc -> {
                    mc.options.getGuiScale().setValue(gs);
                    mc.onResolutionChanged();
                });
                context.waitTicks(3);
            }
            context.runOnClient(mc -> {
                mc.options.getGuiScale().setValue(0);
                mc.onResolutionChanged();
            });
            context.setScreen(() -> new dev.aqua.client.design.menu.MenuScreen(null));
            context.waitTicks(6);
            context.takeScreenshot("matrix_menu_" + sz[0] + "x" + sz[1]);
            context.setScreen(() -> new dev.aqua.client.gui.AquaTitleScreen());
            context.waitTicks(6);
            context.takeScreenshot("matrix_title_" + sz[0] + "x" + sz[1]);
            context.setScreen(() -> null);
            context.runOnClient(mc -> mc.openGameMenu(false));
            context.waitTicks(6);
            context.takeScreenshot("matrix_pause_" + sz[0] + "x" + sz[1]);
            context.setScreen(() -> null);
            context.waitTicks(4);
            context.takeScreenshot("matrix_hud_" + sz[0] + "x" + sz[1]);
        }
        context.getInput().resizeWindow(1600, 900);
        out.add(line("GUI scales 1-4 and auto at 1280x720, 1920x1200, 2560x1080 and 1024x768, with the menu, title, pause screen and HUD",
                context, p0));
        // Everything off: memory comes back.
        context.runOnClient(mc -> {
            for (Module m : all) {
                m.setEnabled(false, false);
            }
        });
        context.waitTicks(20);
        System.gc();
        context.waitTicks(10);
        System.gc();
        long mem1 = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        out.add("Memory: " + mem0 + " MB in use before everything was switched on, " + mem1 + " MB after it was all switched off again"
                + " (after a garbage collection; " + (mem1 - mem0 > 300 ? "CHECK: grew by more than 300 MB" : "no leak seen") + ")");
        // Profiles: a new profile, a change in it, back to the first; the change stays in the new one only.
        String profileResult = context.computeOnClient(mc -> {
            var cfg = Aqua.config();
            String first = cfg.activeProfile();
            String made = cfg.create("Matrix Test");
            if (made == null) {
                return "could not create a profile";
            }
            cfg.switchTo(made);
            Module zoom = Aqua.modules().byId("zoom");
            zoom.setEnabled(true, false);
            cfg.switchTo(first);
            boolean offInFirst = !zoom.isEnabled();
            cfg.switchTo(made);
            boolean onInNew = zoom.isEnabled();
            cfg.switchTo(first);
            cfg.delete(made);
            return offInFirst && onInNew ? "ok" : "settings leaked between profiles (" + offInFirst + "/" + onInNew + ")";
        });
        out.add((profileResult.equals("ok") ? "PASS  " : "FAIL  ") + "Profile switching keeps each profile's own settings" +
                (profileResult.equals("ok") ? "" : ": " + profileResult));
        return out;
    }

    private static String line(String what, ClientGameTestContext context, int p0) {
        int p1 = context.computeOnClient(mc -> Problems.count());
        if (p1 == p0) {
            return "PASS  " + what;
        }
        List<String> all = context.computeOnClient(mc -> Problems.all());
        return "FAIL  " + what + ": " + String.join("; ", all.subList(Math.max(0, all.size() - (p1 - p0)), all.size()));
    }

    private static void write(List<Row> rows, List<String> scenario, double baseline) {
        StringBuilder b = new StringBuilder();
        b.append("| Module | Id | Category | Status | Settings tried / total | Frame time on (ms) | Bugs found |\n");
        b.append("|---|---|---|---|---|---|---|\n");
        for (Row r : rows) {
            b.append("| ").append(r.name()).append(" | `").append(r.id()).append("` | ").append(r.category().toLowerCase(Locale.ROOT))
                    .append(" | ").append(r.result()).append(" | ").append(r.tried()).append(" / ").append(r.settings())
                    .append(r.skipped() > 0 ? " (" + r.skipped() + " button" + (r.skipped() > 1 ? "s" : "") + " not pressed)" : "")
                    .append(" | ").append(String.format(Locale.ROOT, "%.1f", r.msOn()))
                    .append(" | ").append(r.notes().isEmpty() ? "—" : r.notes().replace("|", "/")).append(" |\n");
        }
        b.append("\nBaseline frame time with every module off: ").append(String.format(Locale.ROOT, "%.1f", baseline)).append(" ms\n\n");
        for (String sline : scenario) {
            b.append("* ").append(sline).append('\n');
        }
        try {
            Path out = FabricLoader.getInstance().getGameDir().resolve("aqua-module-matrix.md");
            Files.writeString(out, b.toString());
            System.out.println("AQUA MATRIX written to " + out);
        } catch (Exception e) {
            System.out.println("AQUA MATRIX could not write the report: " + e);
        }
    }
}
