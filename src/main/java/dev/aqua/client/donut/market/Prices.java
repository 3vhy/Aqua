package dev.aqua.client.donut.market;

import dev.aqua.client.Aqua;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Sales your game has seen in the API's transaction list, kept on this computer so a price history
 * grows over time (the API itself only lists the latest 1000 sales of the whole server). Client
 * thread only; the file is read and written in the background.
 */
public final class Prices {
    private Prices() {}

    private static final int KEEP = 12_000;
    private static final long KEEP_MS = 21L * 24 * 3600 * 1000;

    /** One sale: the price of a single item, when, and of what. */
    public record Point(String id, String key, double each, int count, long at) {}

    /** What an item usually costs. {@code exact} is false when only other versions of the item were sold. */
    public record Typical(double each, double low, double high, int sales, boolean exact) {}

    private static final List<Point> POINTS = new ArrayList<>();
    private static final Set<Long> SEEN = new HashSet<>();
    private static boolean loaded;
    private static boolean dirty;
    /** Changes whenever new sales arrive (for caches). */
    private static int version;

    public static int version() {
        return version;
    }

    public static int size() {
        load();
        return POINTS.size();
    }

    private static Path file() {
        return Aqua.config().dir().resolve("donut").resolve("sales.tsv");
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        try {
            Path f = file();
            if (!Files.isRegularFile(f) || Files.size(f) > 8_000_000) {
                return;
            }
            long old = System.currentTimeMillis() - KEEP_MS;
            for (String line : Files.readAllLines(f, StandardCharsets.UTF_8)) {
                String[] p = line.split("\t", -1);
                if (p.length != 4) {
                    continue;
                }
                try {
                    long at = Long.parseLong(p[0]);
                    int bar = p[3].indexOf('|');
                    if (at > old) {
                        add(new Point(bar < 0 ? p[3] : p[3].substring(0, bar), p[3], Double.parseDouble(p[1]), Integer.parseInt(p[2]), at));
                    }
                } catch (NumberFormatException ignored) {
                    // skip a damaged line
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // Without the file the history simply starts again.
        }
    }

    private static boolean add(Point p) {
        long h = p.at * 31 + p.key.hashCode() * 1_000_003L + Double.hashCode(p.each) * 17L + p.count;
        if (!SEEN.add(h)) {
            return false;
        }
        POINTS.add(p);
        return true;
    }

    static void learn(List<Market.Sale> sales) {
        load();
        boolean any = false;
        for (Market.Sale s : sales) {
            int n = Math.max(1, s.goods().count());
            if (s.price() > 0 && s.at() > 0) {
                any |= add(new Point(s.goods().id(), s.goods().key().replace('\t', ' ').replace('\n', ' '), s.price() / n, n, s.at()));
            }
        }
        if (any) {
            version++;
            dirty = true;
            if (POINTS.size() > KEEP) {
                POINTS.sort(Comparator.comparingLong(Point::at));
                POINTS.subList(0, POINTS.size() - KEEP * 3 / 4).clear();
            }
        }
    }

    /** Writes new sales to disk in the background (called when a Donut screen closes). */
    public static void save() {
        if (!dirty) {
            return;
        }
        dirty = false;
        List<Point> copy = List.copyOf(POINTS);
        Path f = file();
        Thread t = new Thread(() -> {
            StringBuilder b = new StringBuilder();
            for (Point p : copy) {
                b.append(p.at).append('\t').append(p.each).append('\t').append(p.count).append('\t').append(p.key).append('\n');
            }
            try {
                Files.createDirectories(f.getParent());
                Path tmp = f.resolveSibling("sales.tmp");
                Files.writeString(tmp, b, StandardCharsets.UTF_8);
                Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // Only a cache: losing it costs nothing but history.
            }
        }, "Aqua price history");
        t.setDaemon(true);
        t.start();
    }

    /** For the tests: forgets every sale in memory. */
    public static void clear() {
        POINTS.clear();
        SEEN.clear();
        loaded = true;
        dirty = false;
        version++;
    }

    /** Sales of exactly this kind of item, oldest first; of any version of it when there are fewer than three. */
    public static List<Point> history(Market.Goods g) {
        load();
        List<Point> exact = pick(g, true);
        return exact.size() >= 3 ? exact : pick(g, false);
    }

    private static List<Point> pick(Market.Goods g, boolean exact) {
        List<Point> out = new ArrayList<>();
        String key = g.key();
        for (Point p : POINTS) {
            if (exact ? p.key.equals(key) : p.id.equals(g.id())) {
                out.add(p);
            }
        }
        out.sort(Comparator.comparingLong(Point::at));
        return out;
    }

    /** The middle price of recent sales (the median, so one silly sale does not move it), or null. */
    @Nullable
    public static Typical typical(Market.Goods g) {
        load();
        List<Point> l = pick(g, true);
        boolean exact = l.size() >= 3;
        if (!exact) {
            // An enchanted or filled item is not worth what a plain one is: no guess then.
            if (!g.enchants().isEmpty() || !g.contents().isEmpty()) {
                return null;
            }
            l = pick(g, false);
            if (l.size() < 3) {
                return null;
            }
        }
        return typical(l, exact);
    }

    @Nullable
    public static Typical typical(List<Point> sales, boolean exact) {
        if (sales.isEmpty()) {
            return null;
        }
        List<Point> recent = sales.subList(Math.max(0, sales.size() - 80), sales.size());
        double[] v = recent.stream().mapToDouble(Point::each).sorted().toArray();
        double mid = v.length % 2 == 1 ? v[v.length / 2] : (v[v.length / 2 - 1] + v[v.length / 2]) / 2;
        return new Typical(mid, v[(int) (v.length * 0.1)], v[Math.min(v.length - 1, (int) (v.length * 0.9))], recent.size(), exact);
    }
}
