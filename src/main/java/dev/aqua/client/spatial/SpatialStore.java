package dev.aqua.client.spatial;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.client.Aqua;
import dev.aqua.client.gui.Menus;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Util;
import net.minecraft.util.WorldSavePath;
import net.minecraft.util.math.Vec3d;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Remembers pinned windows per world or server and dimension, in config/aqua/spatial.json (this computer only). */
public final class SpatialStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int MAX_PLACES = 200;
    /** Makes content again from what was written down: prefix before ':' to maker of the rest. */
    private static final Map<String, Function<String, AirContent>> MAKERS = new HashMap<>();
    private static JsonObject data;
    private static boolean dirty;
    private static long dirtySince;

    static {
        MAKERS.put("menu", rest -> new ScreenContent(Menus.create(null), "menu"));
    }

    private SpatialStore() {}

    /** Lets a kind of content come back in pinned windows; its {@link AirContent#saveKey} is "prefix" or "prefix:rest". */
    public static void maker(String prefix, Function<String, AirContent> make) {
        MAKERS.put(prefix, make);
    }

    /** Which world or server this is. */
    static String worldKey() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getServer() != null) {
            return "world:" + mc.getServer().getSavePath(WorldSavePath.ROOT).normalize().getFileName();
        }
        return mc.getCurrentServerEntry() != null ? "server:" + mc.getCurrentServerEntry().address.toLowerCase(java.util.Locale.ROOT) : "server:?";
    }

    private static Path file() {
        return Aqua.config().dir().resolve("spatial.json");
    }

    private static JsonObject data() {
        if (data == null) {
            data = new JsonObject();
            try {
                if (Files.exists(file())) {
                    JsonElement e = JsonParser.parseString(Files.readString(file()));
                    if (e.isJsonObject()) {
                        data = e.getAsJsonObject();
                    }
                }
            } catch (Exception e) {
                Problems.report("Pinned windows could not be read; starting without them", e);
            }
        }
        return data;
    }

    public static void markDirty() {
        if (!dirty) {
            dirty = true;
            dirtySince = System.nanoTime();
        }
    }

    static List<AirWindow> restore(String world, String dimension) {
        List<AirWindow> out = new ArrayList<>();
        AirWindows m = AirWindows.get();
        if (m == null || !m.remember.on()) {
            return out;
        }
        JsonElement list = data().get(world + "|" + dimension);
        if (list == null || !list.isJsonArray()) {
            return out;
        }
        for (JsonElement e : list.getAsJsonArray()) {
            try {
                JsonObject o = e.getAsJsonObject();
                String key = o.get("content").getAsString();
                int i = key.indexOf(':');
                Function<String, AirContent> maker = MAKERS.get(i < 0 ? key : key.substring(0, i));
                AirContent c = maker == null ? null : maker.apply(i < 0 ? "" : key.substring(i + 1));
                if (c == null || out.size() >= 12) {
                    continue;
                }
                AirWindow w = new AirWindow(c);
                w.panel.pos = new Vec3d(o.get("x").getAsDouble(), o.get("y").getAsDouble(), o.get("z").getAsDouble());
                w.panel.unit = Math.max(0.001f, Math.min(0.05f, o.get("unit").getAsFloat()));
                w.panel.bend = Math.max(0, Math.min(2, o.get("bend").getAsFloat()));
                w.panel.turn(o.get("yaw").getAsFloat(), o.get("pitch").getAsFloat());
                w.resize(o.get("w").getAsInt(), o.get("h").getAsInt());
                w.pinned = true;
                out.add(w);
            } catch (RuntimeException ex) {
                Problems.report("A pinned window could not be brought back", ex);
            }
        }
        return out;
    }

    private static void collect(List<AirWindow> windows, String world, String dimension) {
        JsonArray a = new JsonArray();
        for (AirWindow w : windows) {
            String key = w.content.saveKey();
            if (!w.pinned || w.closing() || w.gone() || key == null) {
                continue;
            }
            JsonObject o = new JsonObject();
            o.addProperty("content", key);
            o.addProperty("x", w.panel.pos.x);
            o.addProperty("y", w.panel.pos.y);
            o.addProperty("z", w.panel.pos.z);
            o.addProperty("yaw", w.panel.yaw());
            o.addProperty("pitch", w.panel.pitch());
            o.addProperty("w", Math.round(w.panel.w));
            o.addProperty("h", Math.round(w.panel.h));
            o.addProperty("unit", w.panel.unit);
            o.addProperty("bend", w.panel.bend);
            a.add(o);
        }
        String k = world + "|" + dimension;
        data().remove(k);
        if (!a.isEmpty()) {
            data().add(k, a);
            while (data().size() > MAX_PLACES) {
                data().remove(data().keySet().iterator().next());
            }
        }
    }

    static void tick(List<AirWindow> open, String world, String dimension, Map<String, List<AirWindow>> away) {
        if (dirty && System.nanoTime() - dirtySince > 2_000_000_000L) {
            String text = gather(open, world, dimension, away);
            if (text != null) {
                Util.getIoWorkerExecutor().execute(() -> write(text));
            }
        }
    }

    static void saveNow(List<AirWindow> open, String world, String dimension, Map<String, List<AirWindow>> away) {
        String text = gather(open, world, dimension, away);
        if (text != null) {
            write(text);
        }
    }

    private static String gather(List<AirWindow> open, String world, String dimension, Map<String, List<AirWindow>> away) {
        dirty = false;
        AirWindows m = AirWindows.get();
        if (world == null || dimension == null || m == null || !m.remember.on()) {
            return null;
        }
        String before = data().toString();
        collect(open, world, dimension);
        away.forEach((d, l) -> collect(l, world, d));
        return before.equals(data().toString()) ? null : GSON.toJson(data());
    }

    private static synchronized void write(String text) {
        try {
            Path tmp = file().resolveSibling("spatial.json.tmp");
            Files.createDirectories(file().getParent());
            Files.writeString(tmp, text);
            Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            Problems.report("Pinned windows could not be saved", e);
        }
    }
}
