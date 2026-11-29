package dev.aqua.client.setting;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * An editable list of short text entries (item ids, player names, ...). Entries are trimmed, empty
 * ones and duplicates are dropped, and the list keeps the order they were added in.
 */
public final class ListSetting extends Setting<List<String>> {
    private final int maxEntries;
    private final int maxLength;
    private UnaryOperator<String> normalizer = s -> s;
    private UnaryOperator<String> displayer = s -> s;
    private String placeholder = "";

    public ListSetting(String id, String name, List<String> def, int maxEntries, int maxLength) {
        super(id, name, List.copyOf(def));
        this.maxEntries = maxEntries;
        this.maxLength = maxLength;
    }

    /** Turns typed text into the stored form (for example "diamond_sword" into "minecraft:diamond_sword"), or null to reject it. */
    public ListSetting normalizer(UnaryOperator<String> n) {
        this.normalizer = n;
        return this;
    }

    /** How an entry is shown in the menu (for example an item id as the item's name). */
    public ListSetting displayer(UnaryOperator<String> d) {
        this.displayer = d;
        return this;
    }

    public String display(String entry) {
        try {
            String d = displayer.apply(entry);
            return d == null || d.isBlank() ? entry : d;
        } catch (RuntimeException e) {
            return entry;
        }
    }

    public ListSetting placeholder(String text) {
        this.placeholder = text;
        return this;
    }

    public String placeholder() {
        return placeholder;
    }

    public int maxEntries() {
        return maxEntries;
    }

    public int maxLength() {
        return maxLength;
    }

    /** The stored form of a typed entry, or null if it is not valid. */
    public String normalize(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.replaceAll("[\\p{Cntrl}]", "").strip();
        if (s.isEmpty() || s.length() > maxLength) {
            return null;
        }
        return normalizer.apply(s);
    }

    public boolean contains(String entry) {
        return value.contains(entry);
    }

    /** Adds an entry; returns false if it was invalid, already there or the list is full. */
    public boolean add(String raw) {
        String s = normalize(raw);
        if (s == null || value.contains(s) || value.size() >= maxEntries) {
            return false;
        }
        List<String> l = new ArrayList<>(value);
        l.add(s);
        set(l);
        return true;
    }

    public boolean remove(String entry) {
        if (!value.contains(entry)) {
            return false;
        }
        List<String> l = new ArrayList<>(value);
        l.remove(entry);
        set(l);
        return true;
    }

    @Override
    protected List<String> validate(List<String> v) {
        if (v == null) {
            return null;
        }
        List<String> out = new ArrayList<>();
        for (String raw : v) {
            String s = normalize(raw);
            if (s != null && !out.contains(s) && out.size() < maxEntries) {
                out.add(s);
            }
        }
        return Collections.unmodifiableList(out);
    }

    @Override
    public JsonElement toJson() {
        JsonArray a = new JsonArray();
        for (String s : value) {
            a.add(new JsonPrimitive(s));
        }
        return a;
    }

    @Override
    public boolean fromJson(JsonElement e) {
        if (e == null || !e.isJsonArray()) {
            return false;
        }
        List<String> l = new ArrayList<>();
        for (JsonElement x : e.getAsJsonArray()) {
            if (x.isJsonPrimitive()) {
                l.add(x.getAsString());
            }
        }
        set(l);
        return true;
    }
}
