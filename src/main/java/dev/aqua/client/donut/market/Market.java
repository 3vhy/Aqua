package dev.aqua.client.donut.market;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Auctions, items and leaderboards as plain records. */
public final class Market {
    private Market() {}

    /** An item and what decides its price. */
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

    /** One auction as a menu showed it. {@code endsAt} is on this computer's clock, 0 when the menu did not say. */
    public record Listing(Goods goods, double price, String seller, long endsAt, long seenAt) {
        public double each() {
            return price / Math.max(1, goods.count());
        }

        /** The same auction seen again keeps the same key. */
        public String key() {
            return seller + "|" + goods.key() + "|" + goods.count() + "|" + (long) price;
        }
    }

    public record Leader(String name, double value) {}

    /** How auctions can be ordered. */
    public enum Sort {
        LOWEST("Cheapest"), HIGHEST("Priciest"), RECENT("Newest"), ENDING("Ending");

        public final String label;

        Sort(String label) {
            this.label = label;
        }
    }

    /** The server's leaderboards. */
    public enum Board {
        MONEY("Money", "money", true), SHARDS("Shards", "shards", false), KILLS("Kills", "kills", false), DEATHS("Deaths", "deaths", false),
        PLAYTIME("Playtime", "playtime", false), SELL("Made on /sell", "sell", true), SHOP("Spent in /shop", "shop", true),
        BROKEN("Blocks broken", "brokenblocks", false), PLACED("Blocks placed", "placedblocks", false), MOBS("Mobs killed", "mobskilled", false);

        public final String label;
        public final String path;
        public final boolean money;

        Board(String label, String path, boolean money) {
            this.label = label;
            this.path = path;
            this.money = money;
        }

        public String format(double v) {
            return this == PLAYTIME ? playtime(v) : money ? Amount.money(v) : v >= 100_000 ? Amount.compact(v) : Amount.full(v);
        }

        /** The leaderboard some lower-case text is about, or null. */
        @Nullable
        static Board named(String s) {
            return s.contains("mob") ? MOBS : s.contains("kill") ? KILLS : s.contains("death") ? DEATHS : s.contains("playtime") || s.contains("play time") ? PLAYTIME
                    : s.contains("broken") || s.contains("mined") ? BROKEN : s.contains("placed") ? PLACED : s.contains("shop") || s.contains("spent") ? SHOP
                    : s.contains("sell") || s.contains("sold") ? SELL : s.contains("shard") ? SHARDS
                    : s.contains("money") || s.contains("baltop") || s.contains("balance") || s.contains("rich") ? MONEY : null;
        }
    }

    /** Playtime, from milliseconds. */
    public static String playtime(double ms) {
        long h = (long) (ms / 3_600_000.0);
        return h >= 24 ? h / 24 + "d " + h % 24 + "h" : h + "h " + (long) (ms / 60_000.0) % 60 + "m";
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
