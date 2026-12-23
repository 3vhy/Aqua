package dev.aqua.client.donut.market;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.aqua.client.Aqua;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * The player's own lists for Donut SMP: watched prices, the quick command pad, shop shortcuts and
 * recent searches. Kept in {@code config/aqua/donut/lists.json}. Client thread only.
 */
public final class MarketStore {
    private MarketStore() {}

    /** Tell me when {@code search} is listed at or under {@code under} for one item. */
    public static final class Watch {
        public String search = "";
        public String icon = "minecraft:paper";
        public double under;
        public boolean on = true;
        /** Cheapest seen at the last check (0 = none seen yet). */
        public transient double lowest;
        public transient long checked;
        public transient int hits;
    }

    /** A tile on a command pad. */
    public static final class Tile {
        public String label = "";
        public String command = "";
        public String icon = "minecraft:paper";
        /** Highlighted in the server's menu that this command opens. */
        public String find = "";

        public Tile() {}

        Tile(String label, String command, String icon, String find) {
            this.label = label;
            this.command = command;
            this.icon = icon;
            this.find = find;
        }
    }

    private static final class Data {
        List<Watch> watches = new ArrayList<>();
        List<Tile> pad = new ArrayList<>(List.of(
                new Tile("Auction House", "ah", "minecraft:gold_ingot", ""),
                new Tile("Orders", "order", "minecraft:writable_book", ""),
                new Tile("Shop", "shop", "minecraft:emerald", ""),
                new Tile("Sell", "sell", "minecraft:hopper", ""),
                new Tile("Spawn", "spawn", "minecraft:nether_star", ""),
                new Tile("Home", "home", "minecraft:red_bed", ""),
                new Tile("Random teleport", "rtp", "minecraft:ender_pearl", ""),
                new Tile("Balance", "bal", "minecraft:sunflower", ""),
                new Tile("Baltop", "baltop", "minecraft:diamond", ""),
                new Tile("AFK area", "afk", "minecraft:clock", ""),
                new Tile("Team", "team", "minecraft:shield", ""),
                new Tile("Settings", "settings", "minecraft:comparator", "")));
        List<Tile> shop = new ArrayList<>(List.of(
                new Tile("End", "shop", "minecraft:end_stone", "end"),
                new Tile("Nether", "shop", "minecraft:netherrack", "nether"),
                new Tile("Gear", "shop", "minecraft:totem_of_undying", "gear"),
                new Tile("Food", "shop", "minecraft:cooked_beef", "food"),
                new Tile("Shards", "shop", "minecraft:amethyst_shard", "shard")));
        List<String> searches = new ArrayList<>();
        List<String> orders = new ArrayList<>();
        List<String> players = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Data data;

    private static Path file() {
        return Aqua.config().dir().resolve("donut").resolve("lists.json");
    }

    private static Data data() {
        if (data == null) {
            try {
                Path f = file();
                if (Files.isRegularFile(f) && Files.size(f) < 1_000_000) {
                    data = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Data.class);
                }
            } catch (IOException | JsonParseException e) {
                Aqua.notifications().warn("Donut SMP", "Your saved lists could not be read; starting fresh");
            }
            Data d = data == null ? new Data() : data;
            Data fresh = new Data();
            // Fields missing from an older or damaged file keep their defaults.
            d.watches = clean(d.watches, fresh.watches);
            d.pad = clean(d.pad, fresh.pad);
            d.shop = clean(d.shop, fresh.shop);
            d.searches = clean(d.searches, fresh.searches);
            d.orders = clean(d.orders, fresh.orders);
            d.players = clean(d.players, fresh.players);
            for (Watch w : d.watches) {
                w.search = or(w.search);
                w.icon = or(w.icon);
            }
            for (List<Tile> l : List.of(d.pad, d.shop)) {
                for (Tile t : l) {
                    t.label = or(t.label);
                    t.command = or(t.command);
                    t.icon = or(t.icon);
                    t.find = or(t.find);
                }
            }
            data = d;
        }
        return data;
    }

    private static String or(String s) {
        return s == null ? "" : s;
    }

    private static <T> List<T> clean(List<T> l, List<T> fallback) {
        if (l == null) {
            return fallback;
        }
        List<T> out = new ArrayList<>(l);
        out.removeIf(java.util.Objects::isNull);
        return out;
    }

    public static List<Watch> watches() {
        return data().watches;
    }

    public static List<Tile> pad() {
        return data().pad;
    }

    public static List<Tile> shop() {
        return data().shop;
    }

    public static List<String> searches() {
        return data().searches;
    }

    public static List<String> orders() {
        return data().orders;
    }

    public static List<String> players() {
        return data().players;
    }

    /** Puts an entry at the front of a recent list. */
    public static void recent(List<String> list, String entry) {
        String e = entry.strip();
        if (e.isEmpty()) {
            return;
        }
        list.removeIf(x -> x.equalsIgnoreCase(e));
        list.add(0, e);
        while (list.size() > 8) {
            list.remove(list.size() - 1);
        }
        save();
    }

    public static void resetPad() {
        data().pad = new Data().pad;
        save();
    }

    public static void save() {
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            Path tmp = f.resolveSibling("lists.tmp");
            Files.writeString(tmp, GSON.toJson(data()), StandardCharsets.UTF_8);
            Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            Aqua.notifications().warn("Donut SMP", "Your lists could not be saved");
        }
    }

    /** For the tests: back to the first-start lists, in memory. */
    public static void fresh() {
        data = new Data();
    }
}
