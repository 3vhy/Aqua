package dev.aqua.client.stream.giveaway;

import com.google.gson.JsonObject;
import dev.aqua.client.render.Colors;
import dev.aqua.client.stream.chat.ChatText;
import dev.aqua.client.stream.chat.Platform;
import org.jetbrains.annotations.Nullable;

/** One person in a giveaway. {@code userId} is unique per platform. */
public record Entry(Platform platform, String userId, String name, long joinedAt) {
    public String key() {
        return platform.name() + ":" + userId;
    }

    /** A pleasant colour that belongs to this name. */
    public int color() {
        return color(name);
    }

    public static int color(String name) {
        int h = name.toLowerCase(java.util.Locale.ROOT).hashCode() * 0x9E3779B9;
        float hue = ((h >>> 8) & 0xFFFF) / 65536f;
        return Colors.hsv(hue, 0.58f, 0.92f, 255);
    }

    public String initial() {
        return initial(name);
    }

    public static String initial(String name) {
        for (int i = 0; i < name.length(); ) {
            int c = name.codePointAt(i);
            if (Character.isLetterOrDigit(c) && c < 0x10000) {
                return new String(Character.toChars(Character.toUpperCase(c)));
            }
            i += Character.charCount(c);
        }
        return "?";
    }

    JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("p", platform.name());
        o.addProperty("id", userId);
        o.addProperty("n", name);
        o.addProperty("t", joinedAt);
        return o;
    }

    @Nullable
    static Entry fromJson(JsonObject o) {
        try {
            return new Entry(Platform.valueOf(o.get("p").getAsString()), ChatText.clean(o.get("id").getAsString(), 80),
                    ChatText.name(o.get("n").getAsString()), o.get("t").getAsLong());
        } catch (RuntimeException e) {
            return null;
        }
    }
}
