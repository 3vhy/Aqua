package dev.aqua.client.render.surface;

import dev.aqua.client.util.Problems;

import java.util.LinkedHashMap;
import java.util.Map;

/** Work that must run on the render thread each frame before the world and the GUI are drawn. */
public final class SurfaceQueue {
    private static final Map<String, Runnable> TASKS = new LinkedHashMap<>();

    private SurfaceQueue() {}

    /** Runs {@code task} every frame, before the world is drawn. A task that throws is reported and removed. */
    public static void beforeWorld(String key, Runnable task) {
        TASKS.put(key, task);
    }

    public static void remove(String key) {
        TASKS.remove(key);
    }

    /** Called at the start of every frame. */
    public static void run() {
        if (TASKS.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Runnable> e : Map.copyOf(TASKS).entrySet()) {
            try {
                e.getValue().run();
            } catch (Throwable t) {
                TASKS.remove(e.getKey());
                Problems.report("Surface task " + e.getKey() + " failed", t);
            }
        }
    }
}
