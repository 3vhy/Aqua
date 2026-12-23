package dev.aqua.client.social.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

/**
 * The network's own preferences. They live in {@code social/social.json}, not in Aqua profiles, so an
 * imported or shared config can never change who sees you or which relay you use.
 */
public final class Prefs {
    /** The relay to use; empty until the player enters one. */
    public volatile String relay = "";
    /** The player pressed Connect. */
    public volatile boolean online;
    /** Friends may see that I am online (and I see the same of them). */
    public volatile boolean sharePresence;
    /** ... and which server I am on. */
    public volatile boolean shareServer;
    /** ... and may use Join Friend. */
    public volatile boolean allowJoin;
    /** Aqua players on the same server may find my number from the tab list. */
    public volatile boolean findable;
    /** Answer a friend's request to prove my account name through Mojang's session service. */
    public volatile boolean proveName = true;
    public volatile boolean readReceipts = true;
    public volatile boolean doNotDisturb;
    /** Microphone and speaker names from OpenAL; empty = the system's choice. */
    public volatile String microphone = "";
    public volatile double callVolume = 1.0;
    public volatile double micGain = 1.0;

    JsonObject toJson() {
        JsonObject o = new JsonObject();
        for (Field f : Prefs.class.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers())) {
                continue;
            }
            try {
                Object v = f.get(this);
                o.add(f.getName(), v instanceof Boolean b ? new JsonPrimitive(b) : v instanceof Double d ? new JsonPrimitive(d) : new JsonPrimitive((String) v));
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        return o;
    }

    void read(JsonObject o) {
        for (Field f : Prefs.class.getDeclaredFields()) {
            JsonElement e = Modifier.isStatic(f.getModifiers()) ? null : o.get(f.getName());
            if (e == null || !e.isJsonPrimitive()) {
                continue;
            }
            try {
                JsonPrimitive p = e.getAsJsonPrimitive();
                if (f.getType() == boolean.class && p.isBoolean()) {
                    f.setBoolean(this, p.getAsBoolean());
                } else if (f.getType() == double.class && p.isNumber()) {
                    f.setDouble(this, Math.max(0, Math.min(3, p.getAsDouble())));
                } else if (f.getType() == String.class && p.isString()) {
                    f.set(this, p.getAsString());
                }
            } catch (IllegalAccessException ex) {
                throw new IllegalStateException(ex);
            }
        }
    }
}
