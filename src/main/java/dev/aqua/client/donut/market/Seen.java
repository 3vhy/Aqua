package dev.aqua.client.donut.market;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import dev.aqua.client.Aqua;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * What Donut SMP's own menus, chat and sidebar have shown you: auctions, players' statistics and
 * leaderboards. Kept in {@code config/aqua/donut/seen.json}, on this computer only. Client thread only.
 */
public final class Seen {
    private Seen() {}

    private static final int MOST_LISTINGS = 2000;
    private static final int MOST_PLAYERS = 80;
    /** An auction whose end is not known is forgotten after this time. */
    private static final long KEEP_MS = 24L * 3600 * 1000;

    /** A player's numbers and when they were read. */
    public record Player(String name, Map<String, Double> values, long at) {
        public double get(String key) {
            return values.getOrDefault(key, 0.0);
        }

        public boolean has(String key) {
            return values.containsKey(key);
        }
    }

    /** A leaderboard: places and who holds them. */
    public record Ranking(TreeMap<Integer, Market.Leader> rows, long at) {}

    private static final class Data {
        List<Market.Listing> listings = new ArrayList<>();
        Map<String, Player> players = new LinkedHashMap<>();
        Map<String, Ranking> boards = new LinkedHashMap<>();
    }

    private static final Gson GSON = new Gson();
    private static final Map<String, Market.Listing> LISTINGS = new LinkedHashMap<>();
    private static Data data;
    private static boolean dirty;

    private static Path file() {
        return Aqua.config().dir().resolve("donut").resolve("seen.json");
    }

    private static Data data() {
        if (data == null) {
            Data d = null;
            try {
                Path f = file();
                if (Files.isRegularFile(f) && Files.size(f) < 12_000_000) {
                    d = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Data.class);
                }
            } catch (IOException | RuntimeException ignored) {
                // Only things seen before: without the file they are simply seen again.
            }
            data = new Data();
            if (d != null) {
                try {
                    if (d.players != null) {
                        d.players.values().removeIf(p -> p == null || p.name == null || p.values == null);
                        data.players.putAll(d.players);
                    }
                    if (d.boards != null) {
                        d.boards.values().removeIf(b -> b == null || b.rows == null);
                        data.boards.putAll(d.boards);
                    }
                    for (Market.Listing l : d.listings == null ? List.<Market.Listing>of() : d.listings) {
                        if (l != null && l.goods() != null && l.goods().id() != null && l.seller() != null) {
                            LISTINGS.put(l.key(), l);
                        }
                    }
                } catch (RuntimeException e) {
                    LISTINGS.clear();
                }
            }
        }
        return data;
    }

    /** Adds the auctions of one menu page; returns those not seen before. */
    static List<Market.Listing> add(List<Market.Listing> page) {
        data();
        List<Market.Listing> fresh = new ArrayList<>();
        for (Market.Listing l : page) {
            if (LISTINGS.remove(l.key()) == null) {
                fresh.add(l);
            }
            // Put back at the end: the newest look is the last to be dropped.
            LISTINGS.put(l.key(), l);
            dirty = true;
        }
        long now = System.currentTimeMillis();
        LISTINGS.values().removeIf(l -> gone(l, now));
        var it = LISTINGS.keySet().iterator();
        while (LISTINGS.size() > MOST_LISTINGS && it.hasNext()) {
            it.next();
            it.remove();
        }
        return fresh;
    }

    private static boolean gone(Market.Listing l, long now) {
        return l.endsAt() > 0 ? l.endsAt() < now : now - l.seenAt() > KEEP_MS;
    }

    public static Collection<Market.Listing> all() {
        data();
        return LISTINGS.values();
    }

    /** Auctions seen that match the words and have not ended. */
    public static List<Market.Listing> listings(String search, Market.Sort sort) {
        data();
        long now = System.currentTimeMillis();
        List<Market.Listing> out = new ArrayList<>();
        for (Market.Listing l : LISTINGS.values()) {
            if (!gone(l, now) && l.goods().matches(search)) {
                out.add(l);
            }
        }
        out.sort(switch (sort) {
            case LOWEST -> Comparator.comparingDouble(Market.Listing::each);
            case HIGHEST -> Comparator.comparingDouble(Market.Listing::each).reversed();
            case RECENT -> Comparator.comparingLong(Market.Listing::seenAt).reversed();
            case ENDING -> Comparator.comparingLong((Market.Listing l) -> l.endsAt() == 0 ? Long.MAX_VALUE : l.endsAt());
        });
        return out;
    }

    static void player(String name, Map<String, Double> values) {
        if (values.isEmpty()) {
            return;
        }
        Map<String, Player> all = data().players;
        String key = name.toLowerCase(Locale.ROOT);
        Player old = all.remove(key);
        Map<String, Double> v = new TreeMap<>(old == null ? Map.of() : old.values);
        v.putAll(values);
        all.put(key, new Player(name, v, System.currentTimeMillis()));
        while (all.size() > MOST_PLAYERS) {
            all.remove(all.keySet().iterator().next());
        }
        dirty = true;
    }

    @Nullable
    public static Player player(String name) {
        return data().players.get(name.toLowerCase(Locale.ROOT));
    }

    static void board(Market.Board board, Map<Integer, Market.Leader> rows) {
        if (rows.isEmpty()) {
            return;
        }
        Ranking old = data().boards.get(board.name());
        long now = System.currentTimeMillis();
        // Pages read one after another belong together; an old reading is replaced.
        TreeMap<Integer, Market.Leader> all = old == null || now - old.at > 15 * 60_000L ? new TreeMap<>() : new TreeMap<>(old.rows);
        all.values().removeIf(l -> rows.values().stream().anyMatch(r -> r.name().equalsIgnoreCase(l.name())));
        all.putAll(rows);
        while (all.size() > 200) {
            all.pollLastEntry();
        }
        data().boards.put(board.name(), new Ranking(all, now));
        dirty = true;
    }

    @Nullable
    public static Ranking board(Market.Board board) {
        return data().boards.get(board.name());
    }

    /** Writes what is new to disk in the background. */
    public static void save() {
        if (!dirty) {
            return;
        }
        dirty = false;
        Data copy = new Data();
        copy.listings = new ArrayList<>(LISTINGS.values());
        copy.players = new LinkedHashMap<>(data().players);
        copy.boards = new LinkedHashMap<>(data().boards);
        Path f = file();
        Thread t = new Thread(() -> {
            try {
                Files.createDirectories(f.getParent());
                Path tmp = f.resolveSibling("seen.tmp");
                Files.writeString(tmp, GSON.toJson(copy), StandardCharsets.UTF_8);
                Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException | JsonParseException ignored) {
                // Losing it costs nothing but looking again.
            }
        }, "Aqua seen auctions");
        t.setDaemon(true);
        t.start();
    }

    /** For the tests: reads the file again. */
    public static void reload() {
        LISTINGS.clear();
        data = null;
    }

    /** For the tests: forgets everything, in memory. */
    public static void clear() {
        data = new Data();
        LISTINGS.clear();
        dirty = false;
    }
}
