package dev.aqua.client.cosmetic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.client.Aqua;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.Setting;
import dev.aqua.client.util.Problems;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/** The looks you kept in the Closet: everything you wear with its styles and colours, in {@code config/aqua/looks.json}. */
public final class SavedLooks {
    /** What belongs to a look. */
    public static final List<String> WORN = List.of("character_skin", "wings", "cape", "hats", "halo", "pharaoh_headdress", "orbit", "pet", "floating_relics",
            "particles", "player_trail", "dash_trail", "jump_circles", "jump_effects", "swing_trails", "knives");
    public static final int MOST = 12;

    public record Saved(String name, JsonObject worn) {}

    private static List<Saved> looks;

    private SavedLooks() {}

    private static Path file() {
        return Aqua.config().dir().resolve("looks.json");
    }

    public static List<Saved> all() {
        if (looks == null) {
            looks = new ArrayList<>();
            try {
                if (Files.exists(file())) {
                    for (JsonElement e : JsonParser.parseString(Files.readString(file())).getAsJsonArray()) {
                        JsonObject o = e.getAsJsonObject();
                        looks.add(new Saved(o.get("name").getAsString(), o.getAsJsonObject("worn")));
                    }
                }
            } catch (Exception e) {
                Problems.report("Aqua could not read the saved looks", e);
            }
        }
        return looks;
    }

    /** Keeps what you wear now under the next free name. */
    public static Saved keep() {
        JsonObject worn = new JsonObject();
        for (String id : WORN) {
            Module m = Aqua.modules().byId(id);
            if (m == null) {
                continue;
            }
            JsonObject o = new JsonObject();
            o.addProperty("on", m.isEnabled());
            if (m.isEnabled()) {
                for (Setting<?> s : m.settings()) {
                    if (s.persistent() && !s.isPersonal()) {
                        o.add(s.id(), s.toJson());
                    }
                }
            }
            worn.add(id, o);
        }
        int n = 1;
        while (named("Look " + n)) {
            n++;
        }
        Saved s = new Saved("Look " + n, worn);
        all().add(s);
        write();
        return s;
    }

    private static boolean named(String name) {
        return all().stream().anyMatch(s -> s.name().equals(name));
    }

    public static void wear(Saved look) {
        for (String id : WORN) {
            Module m = Aqua.modules().byId(id);
            if (m == null || !look.worn().has(id)) {
                continue;
            }
            JsonObject o = look.worn().getAsJsonObject(id);
            boolean on = o.get("on").getAsBoolean();
            if (on) {
                for (Setting<?> s : m.settings()) {
                    if (o.has(s.id())) {
                        s.fromJson(o.get(s.id()));
                    }
                }
            }
            if (m.isEnabled() != on) {
                m.setEnabled(on, false);
            }
        }
        Aqua.config().markDirty();
    }

    public static void remove(Saved look) {
        all().remove(look);
        write();
    }

    private static void write() {
        JsonArray a = new JsonArray();
        for (Saved s : looks) {
            JsonObject o = new JsonObject();
            o.addProperty("name", s.name());
            o.add("worn", s.worn());
            a.add(o);
        }
        try {
            Path tmp = file().resolveSibling("looks.json.tmp");
            Files.createDirectories(tmp.getParent());
            Files.writeString(tmp, a.toString());
            Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
        } catch (Exception e) {
            Problems.report("Aqua could not save your looks", e);
        }
    }
}
