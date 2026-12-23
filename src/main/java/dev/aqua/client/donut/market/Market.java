package dev.aqua.client.donut.market;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/** What the Donut SMP API sends, read into plain records (see https://api.donutsmp.net/doc.json). */
public final class Market {
    private Market() {}

    /** An item as the API describes it. */
    public record Goods(String id, int count, String name, List<String> lore, Map<String, Integer> enchants,
                        @Nullable String trimMaterial, @Nullable String trimPattern, List<Goods> contents) {
        /** "Diamond Sword" from "minecraft:diamond_sword", or the name the item carries. */
        public String label() {
            if (!name.isBlank()) {
                return name.replaceAll("§.", "");
            }
            return pretty(id);
        }

        /**
         * What decides the price besides the id: the enchantments, the kind of potion or spawner, and
         * what is packed inside. Sales are compared within the same key.
         */
        public String key() {
            String path = id.substring(id.indexOf(':') + 1);
            StringBuilder b = new StringBuilder(id);
            if (!enchants.isEmpty()) {
                b.append('|').append(enchants);
            }
            if (path.contains("potion") || path.equals("tipped_arrow") || path.equals("spawner") || path.equals("player_head")) {
                b.append('|').append(label().toLowerCase(Locale.ROOT));
            }
            if (!contents.isEmpty()) {
                b.append("|c");
                int h = 0;
                for (Goods g : contents) {
                    h = h * 31 + (g.key() + g.count).hashCode();
                }
                b.append(Integer.toHexString(h));
            }
            return b.toString();
        }

        public boolean matches(String query) {
            String q = query.toLowerCase(Locale.ROOT).strip();
            if (q.isEmpty()) {
                return true;
            }
            String text = (label() + " " + id + " " + pretty(id) + " " + enchants.keySet()).toLowerCase(Locale.ROOT).replace('_', ' ');
            for (String word : q.replace('_', ' ').split("\\s+")) {
                if (!text.contains(word)) {
                    return false;
                }
            }
            return true;
        }
    }

    /** One auction. {@code endsAt} is on this computer's clock. */
    public record Listing(Goods goods, double price, String seller, String sellerId, long endsAt) {
        public double each() {
            return price / Math.max(1, goods.count());
        }

        /** The same auction seen again keeps the same key. */
        public String key() {
            return seller + "|" + goods.key() + "|" + goods.count() + "|" + (long) price;
        }
    }

    public record Sale(Goods goods, double price, String seller, long at) {}

    public record Stats(Map<String, Double> values) {
        public double get(String key) {
            return values.getOrDefault(key, 0.0);
        }
    }

    public record Leader(String name, String uuid, double value) {}

    public record Lookup(String name, String rank, String location) {}

    // ------------------------------------------------------------------ reading

    static List<Listing> listings(JsonObject root, long now) {
        List<Listing> out = new ArrayList<>();
        JsonArray rows = array(root, "result");
        long unit = 1;
        List<Long> left = new ArrayList<>();
        for (JsonElement e : rows) {
            left.add((long) number(object(e), "time_left"));
        }
        for (long l : left) {
            // The documentation does not say which unit it is; no auction runs for 23 days in seconds.
            if (l > 2_000_000L) {
                millis = true;
            }
        }
        if (!millis) {
            unit = 1000;
        }
        int i = 0;
        for (JsonElement e : rows) {
            JsonObject o = object(e);
            Goods g = goods(object(o.get("item")));
            long t = left.get(i++);
            if (g == null) {
                continue;
            }
            JsonObject s = object(o.get("seller"));
            out.add(new Listing(g, number(o, "price"), text(s, "name"), text(s, "uuid"), now + Math.max(0, t) * unit));
        }
        return out;
    }

    private static volatile boolean millis;

    static List<Sale> sales(JsonObject root) {
        List<Sale> out = new ArrayList<>();
        for (JsonElement e : array(root, "result")) {
            JsonObject o = object(e);
            Goods g = goods(object(o.get("item")));
            if (g != null) {
                out.add(new Sale(g, number(o, "price"), text(object(o.get("seller")), "name"), (long) number(o, "unixMillisDateSold")));
            }
        }
        return out;
    }

    static List<Leader> leaders(JsonObject root) {
        List<Leader> out = new ArrayList<>();
        for (JsonElement e : array(root, "result")) {
            JsonObject o = object(e);
            out.add(new Leader(text(o, "username"), text(o, "uuid"), number(o, "value")));
        }
        return out;
    }

    static Stats stats(JsonObject root) {
        Map<String, Double> m = new TreeMap<>();
        for (Map.Entry<String, JsonElement> e : object(root.get("result")).entrySet()) {
            m.put(e.getKey(), number(object(root.get("result")), e.getKey()));
        }
        return new Stats(m);
    }

    static Lookup lookup(JsonObject root) {
        JsonObject o = object(root.get("result"));
        return new Lookup(text(o, "username"), text(o, "rank"), text(o, "location"));
    }

    @Nullable
    private static Goods goods(JsonObject o) {
        String id = text(o, "id").toLowerCase(Locale.ROOT);
        if (id.isEmpty()) {
            return null;
        }
        if (id.indexOf(':') < 0) {
            id = "minecraft:" + id;
        }
        List<String> lore = new ArrayList<>();
        for (JsonElement l : array(o, "lore")) {
            if (l.isJsonPrimitive() && lore.size() < 40) {
                lore.add(clip(l.getAsString(), 200));
            }
        }
        JsonObject data = object(o.get("enchants"));
        Map<String, Integer> ench = new TreeMap<>();
        for (Map.Entry<String, JsonElement> e : object(object(data.get("enchantments")).get("levels")).entrySet()) {
            int lvl = (int) number(object(object(data.get("enchantments")).get("levels")), e.getKey());
            if (lvl > 0 && ench.size() < 40) {
                ench.put(e.getKey(), lvl);
            }
        }
        JsonObject trim = object(data.get("trim"));
        List<Goods> contents = new ArrayList<>();
        for (JsonElement c : array(o, "contents")) {
            Goods g = goods(object(c));
            if (g != null && contents.size() < 54) {
                contents.add(g);
            }
        }
        return new Goods(id, Math.max(1, (int) number(o, "count")), clip(text(o, "display_name"), 120), List.copyOf(lore), ench,
                blank(text(trim, "material")), blank(text(trim, "pattern")), List.copyOf(contents));
    }

    @Nullable
    private static String blank(String s) {
        return s.isBlank() ? null : s;
    }

    private static String clip(String s, int max) {
        return s.length() > max ? s.substring(0, max) : s;
    }

    static JsonObject object(@Nullable JsonElement e) {
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
    }

    static JsonArray array(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonArray() ? e.getAsJsonArray() : new JsonArray();
    }

    static String text(JsonObject o, String key) {
        JsonElement e = o.get(key);
        return e != null && e.isJsonPrimitive() ? e.getAsString() : "";
    }

    /** A number, also when the API sends it as text (statistics are strings). */
    static double number(JsonObject o, String key) {
        String s = text(o, key);
        if (s.isEmpty()) {
            return 0;
        }
        try {
            double v = Double.parseDouble(s);
            return Double.isFinite(v) ? v : 0;
        } catch (NumberFormatException e) {
            double v = Amount.find(s);
            return Double.isFinite(v) ? v : 0;
        }
    }

    /** "diamond_sword" as "Diamond Sword". */
    public static String pretty(String id) {
        String p = id.substring(id.indexOf(':') + 1).replace('_', ' ');
        StringBuilder b = new StringBuilder();
        boolean up = true;
        for (char c : p.toCharArray()) {
            b.append(up ? Character.toUpperCase(c) : c);
            up = c == ' ';
        }
        return b.toString();
    }
}
