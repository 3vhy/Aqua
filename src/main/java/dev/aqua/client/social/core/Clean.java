package dev.aqua.client.social.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Everything another player sends is cut to size and freed of control characters before it is used. */
final class Clean {
    private Clean() {}

    static String line(JsonObject o, String key, int max) {
        return text(o, key, max).replace('\n', ' ').trim();
    }

    static String text(JsonObject o, String key, int max) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() ? text(e.getAsString(), max) : "";
    }

    static String text(String s, int max) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length() && b.length() < max; i++) {
            char c = s.charAt(i);
            boolean direction = c >= 0x202A && c <= 0x202E || c >= 0x2066 && c <= 0x2069 || c == 0x200E || c == 0x200F || c == 0xFEFF;
            if (c == '\n' || c >= ' ' && c != 0x7F && !(c >= 0x80 && c < 0xA0) && c != 0xA7 && !direction) {
                b.append(c);
            }
        }
        if (b.length() == max && b.length() > 0 && Character.isHighSurrogate(b.charAt(b.length() - 1))) {
            b.setLength(b.length() - 1);
        }
        return b.toString();
    }

    static String name(JsonObject o) {
        String n = line(o, "name", 16);
        return n.matches("[A-Za-z0-9_]{1,16}") ? n : "Player";
    }

    @Nullable
    static UUID uuid(JsonObject o) {
        try {
            return o.has("uuid") ? UUID.fromString(o.get("uuid").getAsString()) : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** A server address in the shape Minecraft accepts, or null. */
    @Nullable
    static String address(JsonObject o, String key) {
        String a = line(o, key, 128);
        return a.matches("(\\[[0-9A-Fa-f:]+]|[A-Za-z0-9][A-Za-z0-9.\\-_]*)(:\\d{1,5})?") ? a : null;
    }

    static boolean flag(JsonObject o, String key) {
        try {
            return o.has(key) && o.get(key).getAsBoolean();
        } catch (RuntimeException e) {
            return false;
        }
    }

    static long number(JsonObject o, String key) {
        try {
            return o.has(key) ? o.get(key).getAsLong() : 0;
        } catch (RuntimeException e) {
            return 0;
        }
    }

    static String id(JsonObject o, String key) {
        String s = line(o, key, 16);
        return s.matches("[0-9a-f]{16}") ? s : "";
    }
}
