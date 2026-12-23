package dev.aqua.gametest.sections;

import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordingFile;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Measures frames on the render thread: time, bytes allocated, and (with JFR) where both went inside Aqua. */
final class FrameProbe {
    private static final com.sun.management.ThreadMXBean THREADS =
            (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
    private static boolean registered;
    private static volatile boolean on;
    private static final List<long[]> SAMPLES = new ArrayList<>();

    private FrameProbe() {}

    record Result(int frames, double medianMs, double cpuMs, double kbPerFrame) {
        @Override
        public String toString() {
            return String.format(Locale.ROOT, "%d frames, median %.2f ms, render thread CPU %.2f ms, %.0f KB allocated per frame",
                    frames, medianMs, cpuMs, kbPerFrame);
        }
    }

    static void begin() {
        if (!registered) {
            registered = true;
            WorldRenderEvents.START_MAIN.register(ctx -> {
                if (on) {
                    long id = Thread.currentThread().threadId();
                    SAMPLES.add(new long[]{System.nanoTime(), THREADS.getThreadCpuTime(id), THREADS.getThreadAllocatedBytes(id)});
                }
            });
        }
        SAMPLES.clear();
        on = true;
    }

    /** Call on the client thread. */
    static Result end() {
        on = false;
        int n = SAMPLES.size() - 1;
        if (n < 2) {
            return new Result(Math.max(0, n), 0, 0, 0);
        }
        double[] ms = new double[n];
        double[] cpu = new double[n];
        double[] kb = new double[n];
        for (int i = 0; i < n; i++) {
            ms[i] = (SAMPLES.get(i + 1)[0] - SAMPLES.get(i)[0]) / 1e6;
            cpu[i] = (SAMPLES.get(i + 1)[1] - SAMPLES.get(i)[1]) / 1e6;
            kb[i] = (SAMPLES.get(i + 1)[2] - SAMPLES.get(i)[2]) / 1024.0;
        }
        java.util.Arrays.sort(ms);
        java.util.Arrays.sort(cpu);
        java.util.Arrays.sort(kb);
        return new Result(n, ms[n / 2], cpu[n / 2], kb[n / 2]);
    }

    static Recording record() {
        Recording r = new Recording();
        r.enable("jdk.ExecutionSample").withPeriod(Duration.ofMillis(5));
        r.enable("jdk.NativeMethodSample").withPeriod(Duration.ofMillis(5));
        r.enable("jdk.ObjectAllocationSample").with("throttle", "2000/s").withStackTrace();
        r.start();
        return r;
    }

    /** The Aqua methods with the most time and the most allocation on the render thread, as text. */
    static String report(Recording r, Path file) throws java.io.IOException {
        r.stop();
        Files.deleteIfExists(file);
        r.dump(file);
        r.close();
        Map<String, Double> time = new HashMap<>();
        Map<String, Double> alloc = new HashMap<>();
        double total = 0;
        double bytes = 0;
        try (RecordingFile rf = new RecordingFile(file)) {
            while (rf.hasMoreEvents()) {
                RecordedEvent e = rf.readEvent();
                boolean a = e.getEventType().getName().equals("jdk.ObjectAllocationSample");
                var thread = e.hasField("sampledThread") ? e.getThread("sampledThread") : e.getThread();
                if (thread == null || thread.getJavaName() == null || !thread.getJavaName().equals("Render thread") || e.getStackTrace() == null) {
                    continue;
                }
                double w = a ? e.getLong("weight") : 1;
                if (a) {
                    bytes += w;
                } else {
                    total += w;
                }
                // Charged to the innermost Aqua method (self + what it calls outside Aqua) and to its caller chain's owner.
                List<String> chain = new ArrayList<>();
                for (RecordedFrame f : e.getStackTrace().getFrames()) {
                    String c = f.getMethod().getType().getName();
                    if (c.startsWith("dev.aqua.client")) {
                        chain.add(c.substring("dev.aqua.client.".length()) + "." + f.getMethod().getName());
                    } else if (f.getMethod().getName().contains("aqua$")) {
                        chain.add("mixin " + f.getMethod().getName());
                    }
                }
                Map<String, Double> m = a ? alloc : time;
                if (chain.isEmpty()) {
                    m.merge("(Minecraft)", w, Double::sum);
                } else {
                    m.merge(chain.get(0), w, Double::sum);
                    for (int i = 1; i < chain.size(); i++) {
                        if (!chain.subList(0, i).contains(chain.get(i))) {
                            m.merge("  incl. " + chain.get(i), w, Double::sum);
                        }
                    }
                }
            }
        }
        StringBuilder sb = new StringBuilder();
        top(sb, "time", time, total);
        top(sb, "allocation", alloc, bytes);
        return sb.toString();
    }

    private static void top(StringBuilder sb, String what, Map<String, Double> m, double total) {
        sb.append("== ").append(what).append(" (").append(Math.round(total)).append(")\n");
        m.entrySet().stream().sorted((a, b) -> Double.compare(b.getValue(), a.getValue())).limit(60)
                .forEach(e -> sb.append(String.format(Locale.ROOT, "%5.1f%%  %s%n", e.getValue() / total * 100, e.getKey())));
    }
}
