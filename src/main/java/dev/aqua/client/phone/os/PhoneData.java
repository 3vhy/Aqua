package dev.aqua.client.phone.os;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.client.Aqua;
import dev.aqua.client.util.Problems;
import net.minecraft.util.Util;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** What the phone remembers (notes, scores, bookmarks, icon order), in config/aqua/phone/phone.json. */
public final class PhoneData {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static JsonObject root;
    private static boolean dirty;
    private static long dirtyAt;
    private static final Object LOCK = new Object();

    private PhoneData() {}

    public static Path dir() {
        return Aqua.config().dir().resolve("phone");
    }

    private static Path file() {
        return dir().resolve("phone.json");
    }

    public static JsonObject root() {
        if (root == null) {
            root = new JsonObject();
            try {
                if (Files.isRegularFile(file())) {
                    JsonElement e = JsonParser.parseString(Files.readString(file()));
                    if (e.isJsonObject()) {
                        root = e.getAsJsonObject();
                    }
                }
            } catch (Exception e) {
                Problems.report("The phone's saved data could not be read; starting fresh", e);
                try {
                    Files.move(file(), dir().resolve("phone.broken.json"), StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception ignored) {
                }
            }
        }
        return root;
    }

    public static JsonObject section(String name) {
        JsonElement e = root().get(name);
        if (e == null || !e.isJsonObject()) {
            JsonObject o = new JsonObject();
            root().add(name, o);
            return o;
        }
        return e.getAsJsonObject();
    }

    public static JsonArray list(String name) {
        JsonElement e = root().get(name);
        if (e == null || !e.isJsonArray()) {
            JsonArray a = new JsonArray();
            root().add(name, a);
            return a;
        }
        return e.getAsJsonArray();
    }

    public static void put(String name, JsonElement value) {
        root().add(name, value);
        changed();
    }

    public static String text(JsonObject o, String key, String def) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : def;
    }

    public static long number(JsonObject o, String key, long def) {
        try {
            JsonElement e = o.get(key);
            return e != null && e.isJsonPrimitive() ? e.getAsLong() : def;
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public static boolean flag(JsonObject o, String key, boolean def) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsBoolean() : def;
    }

    /** Best score of a game. */
    public static long best(String game) {
        return number(section("scores"), game, 0);
    }

    /** Stores a score if it beats the best; true if it does. */
    public static boolean score(String game, long value) {
        if (value <= best(game)) {
            return false;
        }
        section("scores").addProperty(game, value);
        changed();
        return true;
    }

    public static void changed() {
        if (!dirty) {
            dirty = true;
            dirtyAt = System.currentTimeMillis();
        }
    }

    static void tick() {
        if (dirty && System.currentTimeMillis() - dirtyAt > 1500) {
            save(false);
        }
    }

    public static void save(boolean now) {
        if (!dirty) {
            return;
        }
        dirty = false;
        String json = GSON.toJson(root());
        Runnable write = () -> {
            synchronized (LOCK) {
                try {
                    Files.createDirectories(dir());
                    Path tmp = dir().resolve("phone.json.tmp");
                    Files.writeString(tmp, json);
                    Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
                } catch (Exception e) {
                    Problems.report("The phone's data could not be saved", e);
                }
            }
        };
        if (now) {
            write.run();
        } else {
            Util.getIoWorkerExecutor().execute(write);
        }
    }
}
