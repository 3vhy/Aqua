package dev.aqua.client.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.client.Aqua;
import dev.aqua.client.module.Module;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * What Aqua can honestly say about your playing: time in worlds, sessions, the last days, and how
 * long each module was switched on while you played. Counted on this computer from the first start
 * of the version that has it, kept in {@code config/aqua/stats.json}, and never sent anywhere.
 */
public final class Stats {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int KEEP_DAYS = 60;

    private static Path file;
    private static long since;
    private static long playMs;
    private static long longestMs;
    private static int sessions;
    private static final TreeMap<LocalDate, Long> DAYS = new TreeMap<>();
    private static final Map<String, Long> MODULES = new HashMap<>();
    private static long lastCount;
    private static long lastSave;
    private static boolean changed;

    private Stats() {}

    public record Used(Module module, long ms) {}

    /** Loads the file and starts counting. Called once while the game starts. */
    public static void init() {
        file = Aqua.config().dir().resolve("stats.json");
        read();
        ClientTickEvents.END_CLIENT_TICK.register(Stats::tick);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            sessions++;
            changed = true;
            lastCount = System.currentTimeMillis();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> save(true));
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> save(false));
    }

    private static void tick(MinecraftClient mc) {
        long now = System.currentTimeMillis();
        if (mc.world == null || mc.player == null) {
            lastCount = 0;
            return;
        }
        if (lastCount == 0) {
            lastCount = now;
            return;
        }
        long step = now - lastCount;
        if (step < 1000) {
            return;
        }
        lastCount = now;
        // A computer that slept is not playing.
        step = Math.min(step, 5000);
        playMs += step;
        longestMs = Math.max(longestMs, Session.durationMs());
        DAYS.merge(LocalDate.now(), step, Long::sum);
        for (Module m : Aqua.modules().all()) {
            if (m.isEnabled()) {
                MODULES.merge(m.id(), step, Long::sum);
            }
        }
        changed = true;
        if (now - lastSave > 60_000) {
            save(true);
        }
    }

    // ------------------------------------------------------------------ what the Profile page shows

    /** When counting started (epoch milliseconds). */
    public static long since() {
        return since;
    }

    public static long playMs() {
        return playMs;
    }

    public static long longestMs() {
        return longestMs;
    }

    public static int sessions() {
        return sessions;
    }

    /** Time played on a day, in milliseconds. */
    public static long day(LocalDate d) {
        return DAYS.getOrDefault(d, 0L);
    }

    /** The modules switched on longest while playing, leaving out what is on from the start. */
    public static List<Used> favourites(int max) {
        List<Used> out = new ArrayList<>();
        for (Module m : Aqua.modules().all()) {
            long ms = MODULES.getOrDefault(m.id(), 0L);
            if (ms > 0 && !m.enabledByDefault()) {
                out.add(new Used(m, ms));
            }
        }
        out.sort((a, b) -> Long.compare(b.ms, a.ms));
        return out.size() > max ? new ArrayList<>(out.subList(0, max)) : out;
    }

    /** "3 h 20 min", "12 min", "40 s". */
    public static String words(long ms) {
        long s = Math.max(0, ms) / 1000;
        if (s < 60) {
            return s + " s";
        }
        long m = s / 60;
        if (m < 60) {
            return m + " min";
        }
        long h = m / 60;
        return h >= 100 || m % 60 == 0 ? h + " h" : h + " h " + m % 60 + " min";
    }

    // ------------------------------------------------------------------ file

    private static void read() {
        since = System.currentTimeMillis();
        lastSave = since;
        if (!Files.exists(file)) {
            changed = true;
            return;
        }
        try {
            JsonObject o = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
            since = num(o, "since", since);
            playMs = num(o, "play_ms", 0);
            longestMs = num(o, "longest_ms", 0);
            sessions = (int) num(o, "sessions", 0);
            if (o.has("days")) {
                for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("days").entrySet()) {
                    DAYS.put(LocalDate.parse(e.getKey()), Math.max(0, e.getValue().getAsLong()));
                }
            }
            if (o.has("modules")) {
                for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("modules").entrySet()) {
                    MODULES.put(e.getKey(), Math.max(0, e.getValue().getAsLong()));
                }
            }
        } catch (IOException | RuntimeException e) {
            // A damaged file: keep it aside and start counting again.
            dev.aqua.client.AquaClient.LOGGER.warn("Aqua's play statistics could not be read; starting again", e);
            try {
                Files.move(file, file.resolveSibling("stats.json.corrupt"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
            }
        }
    }

    private static long num(JsonObject o, String key, long def) {
        return o.has(key) ? Math.max(0, o.get(key).getAsLong()) : def;
    }

    private static void save(boolean async) {
        if (!changed || file == null) {
            return;
        }
        changed = false;
        lastSave = System.currentTimeMillis();
        JsonObject o = new JsonObject();
        o.addProperty("since", since);
        o.addProperty("play_ms", playMs);
        o.addProperty("longest_ms", longestMs);
        o.addProperty("sessions", sessions);
        while (DAYS.size() > KEEP_DAYS) {
            DAYS.pollFirstEntry();
        }
        JsonObject d = new JsonObject();
        DAYS.forEach((k, v) -> d.addProperty(k.toString(), v));
        o.add("days", d);
        JsonObject m = new JsonObject();
        MODULES.forEach(m::addProperty);
        o.add("modules", m);
        String text = GSON.toJson(o);
        if (async) {
            Util.getIoWorkerExecutor().execute(() -> write(text));
        } else {
            write(text);
        }
    }

    private static synchronized void write(String text) {
        try {
            Path tmp = file.resolveSibling("stats.json.tmp");
            Files.writeString(tmp, text, StandardCharsets.UTF_8);
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            dev.aqua.client.AquaClient.LOGGER.warn("Aqua could not save its play statistics: {}", e.getMessage());
        }
    }
}
