package dev.aqua.client.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.Setting;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The part of a config that is only how Aqua looks. Configs from other players are cut down to it before they are
 * shown to others and again when they arrive, so a stranger's config can bring colours, effects and a HUD, but no
 * texts, commands, player names, keys, macros or money settings.
 */
public final class Look {
    private static final Set<Category> LOOKS = EnumSet.of(Category.RENDER, Category.PLAYER, Category.HUD, Category.COSMETICS);
    /** Looks that a stranger should not decide for you. */
    private static final Set<String> NOT = Set.of("fullbright", "hud_hider", "sparring", "garage");

    private Look() {}

    private static boolean part(Module m) {
        return LOOKS.contains(m.category()) && !NOT.contains(m.id()) && !m.momentary();
    }

    private static boolean plain(Setting<?> s) {
        return s.persistent() && !s.isPersonal() && (s instanceof BoolSetting || s instanceof NumberSetting || s instanceof EnumSetting<?> || s instanceof ColorSetting);
    }

    /** Only the looks of {@code profile}; what is not understood is left out. */
    public static JsonObject of(JsonObject profile) {
        JsonObject out = new JsonObject();
        out.addProperty("format", "aqua-profile");
        for (String k : List.of("version", "hud", "theme")) {
            if (profile.has(k) && (k.equals("version") ? profile.get(k).isJsonPrimitive() : profile.get(k).isJsonObject())) {
                out.add(k, profile.get(k).deepCopy());
            }
        }
        JsonObject from = profile.has("modules") && profile.get("modules").isJsonObject() ? profile.getAsJsonObject("modules") : new JsonObject();
        JsonObject mods = new JsonObject();
        for (Module m : Aqua.modules().all()) {
            if (!part(m) || !from.has(m.id()) || !from.get(m.id()).isJsonObject()) {
                continue;
            }
            JsonObject mo = from.getAsJsonObject(m.id());
            JsonObject n = new JsonObject();
            n.addProperty("enabled", mo.has("enabled") && mo.get("enabled").isJsonPrimitive() && mo.get("enabled").getAsBoolean());
            if (mo.has("settings") && mo.get("settings").isJsonObject()) {
                JsonObject so = mo.getAsJsonObject("settings"), kept = new JsonObject();
                for (Setting<?> s : m.settings()) {
                    if (plain(s) && so.has(s.id()) && (s instanceof ColorSetting ? so.get(s.id()).isJsonObject() : so.get(s.id()).isJsonPrimitive())) {
                        kept.add(s.id(), so.get(s.id()));
                    }
                }
                n.add("settings", kept);
            }
            mods.add(m.id(), n);
        }
        out.add("modules", mods);
        return out;
    }

    public static int modulesOn(JsonObject look) {
        int n = 0;
        for (Map.Entry<String, JsonElement> e : look.getAsJsonObject("modules").entrySet()) {
            n += e.getValue().getAsJsonObject().get("enabled").getAsBoolean() ? 1 : 0;
        }
        return n;
    }

    /** {@code mine} with this look on: everything else, and every key, stays as it is in {@code mine}. */
    static JsonObject onto(JsonObject mine, JsonObject look) {
        JsonObject o = mine.deepCopy();
        JsonObject mods = o.getAsJsonObject("modules");
        JsonObject theirs = look.getAsJsonObject("modules");
        for (Module m : Aqua.modules().all()) {
            if (!part(m) || !mods.has(m.id())) {
                continue;
            }
            JsonObject to = mods.getAsJsonObject(m.id());
            JsonObject from = theirs.has(m.id()) ? theirs.getAsJsonObject(m.id()) : null;
            to.addProperty("enabled", from != null ? from.get("enabled").getAsBoolean() : m.category() == Category.HUD && m.enabledByDefault());
            JsonObject so = to.has("settings") ? to.getAsJsonObject("settings") : new JsonObject();
            for (Setting<?> s : m.settings()) {
                if (plain(s)) {
                    so.remove(s.id());
                }
            }
            if (from != null && from.has("settings")) {
                from.getAsJsonObject("settings").entrySet().forEach(e -> so.add(e.getKey(), e.getValue()));
            }
            to.add("settings", so);
        }
        for (String k : List.of("hud", "theme")) {
            if (look.has(k)) {
                o.add(k, look.get(k).deepCopy());
            }
        }
        return o;
    }
}
