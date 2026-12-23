package dev.aqua.gametest.sections;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.menu.MenuScreen;
import dev.aqua.client.gui.AquaTitleScreen;
import net.minecraft.client.option.Perspective;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import javax.management.ObjectName;

/**
 * Looks for memory that is never given back, outside Java's own (textures, buffers, pictures): each thing
 * is done over and over, and what the whole game uses before and after is compared. Linux only.
 */
public final class MemorySection extends Section {
    private static final int FRAMES = 120;

    @Override
    protected void run() {
        if (!Files.exists(Path.of("/proc/self/status"))) {
            pass("Memory: measured on Linux only");
            return;
        }
        command("gamemode creative @a");
        command("time set noon");
        command("clear @a");
        context.runOnClient(mc -> Aqua.modules().all().forEach(m -> m.setEnabled(false, false)));
        steady("nothing", () -> {});
        steady("screenshots", () -> {
            for (int i = 0; i < 15; i++) {
                context.takeScreenshot("memory");
            }
        });
        for (String id : new String[] {"hud", "custom_hotbar", "wings", "cape", "halo", "hats", "pet", "character_skin", "three_d_hand", "custom_sky", "ambience",
                "orbit", "particles", "chroma", "bokeh", "glass", "glass_floor", "cyberspace", "aqua_phone", "sky_lyrics", "christmas", "target_hud"}) {
            if (context.computeOnClient(mc -> Aqua.modules().byId(id) == null)) {
                System.out.println("[Memory] no module " + id);
                continue;
            }
            context.runOnClient(mc -> {
                Aqua.modules().byId(id).setEnabled(true, false);
                mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
            });
            steady(id, () -> {});
            context.runOnClient(mc -> {
                Aqua.modules().byId(id).setEnabled(false, false);
                mc.options.setPerspective(Perspective.FIRST_PERSON);
            });
        }
        context.setScreen(() -> new MenuScreen(null));
        steady("menu open", () -> {});
        context.setScreen(() -> null);
        steady("menu opened and closed", () -> {
            for (int i = 0; i < 12; i++) {
                context.setScreen(() -> new MenuScreen(null));
                ticks(4);
                context.setScreen(() -> null);
                ticks(2);
            }
        });
        steady("title screen opened and closed", () -> {
            for (int i = 0; i < 12; i++) {
                context.setScreen(AquaTitleScreen::new);
                ticks(4);
                context.setScreen(() -> null);
                ticks(2);
            }
        });
        steady("window resized", () -> {
            for (int i = 0; i < 12; i++) {
                context.getInput().resizeWindow(1000 + i % 2 * 200, 700);
                ticks(4);
            }
            context.getInput().resizeWindow(1280, 720);
        });
    }

    /** The first round may fill caches; the second one must not need more. */
    private void steady(String what, Runnable often) {
        round(often);
        double a = used();
        round(often);
        double b = used(), grew = b - a;
        if (grew > 40) {
            round(often);
            grew = Math.min(grew, used() - b);
        }
        System.out.printf(Locale.ROOT, "[Memory] %s: %.0f MB, then %+.1f MB%n", what, a, grew);
        check(grew < 40, String.format(Locale.ROOT, "Memory stays level: %s (%+.0f MB)", what, grew));
    }

    private void round(Runnable often) {
        often.run();
        int start = frames();
        for (int i = 0; i < 1200 && frames() < start + FRAMES; i++) {
            context.waitTick();
        }
    }

    /** What the game holds outside Java's heap, in MB, after giving back everything that is free. */
    private double used() {
        System.gc();
        ticks(4);
        System.gc();
        try {
            ManagementFactory.getPlatformMBeanServer().invoke(new ObjectName("com.sun.management:type=DiagnosticCommand"),
                    "systemTrimNativeHeap", null, null);
        } catch (Exception e) {
            System.out.println("[Memory] could not trim: " + e);
        }
        try {
            for (String line : Files.readAllLines(Path.of("/proc/self/status"))) {
                if (line.startsWith("VmRSS")) {
                    double all = Long.parseLong(line.replaceAll("\\D", "")) / 1024.0;
                    return all - Runtime.getRuntime().totalMemory() / 1048576.0;
                }
            }
        } catch (java.io.IOException e) {
            throw new RuntimeException(e);
        }
        return 0;
    }
}
