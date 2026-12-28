package dev.aqua.relay;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The configs players chose to show everyone on this relay (Aqua: Configs, Discover). Unlike messages these are public:
 * a name, the player name they gave, and the config code. Kept in memory, and in one file if the relay is given one.
 */
final class Board {
    static final int PAGE = 12;
    /** Longest config code. */
    static final int CODE = 14_000;
    private static final int PER_NUMBER = 5;
    private static final long KEEP_MS = 90L * 24 * 3600 * 1000;
    /** This many different players reporting a config takes it down. */
    private static final int REPORTS = 3;

    private static final class Entry {
        String id;
        String name;
        String by;
        String code;
        long owner;
        long time;
        int on;
        int uses;
        final Set<Long> users = new HashSet<>();
        final Set<Long> reports = new HashSet<>();
    }

    private final Map<String, Entry> all = new LinkedHashMap<>();
    private final int most;
    private final Path file;
    private boolean changed;

    /** {@code file} may be null: then a restart forgets the board. */
    Board(int most, Path file) {
        this.most = most;
        this.file = file;
        load();
    }

    /** One line without control characters, or null if nothing is left or it is too long. */
    private static String line(String s, int max) {
        String t = s.replaceAll("[\\p{C}\\p{Zl}\\p{Zp}]", "").strip();
        return t.isEmpty() || t.length() > max ? null : t;
    }

    /** Puts a config up, or replaces the one with the same name by the same player. The id, or null if it is not fit. */
    synchronized String put(long owner, String name, String by, int on, String code, long now) {
        String n = line(name, 32);
        if (n == null || most <= 0 || !by.matches("[A-Za-z0-9_]{1,16}") || !code.matches("[A-Za-z0-9_.:-]{16," + CODE + "}")) {
            return null;
        }
        Entry e = all.values().stream().filter(x -> x.owner == owner && x.name.equals(n)).findFirst().orElse(null);
        if (e == null) {
            List<Entry> mine = all.values().stream().filter(x -> x.owner == owner).sorted(Comparator.comparingLong(x -> x.time)).toList();
            if (mine.size() >= PER_NUMBER) {
                all.remove(mine.get(0).id);
            }
            while (all.size() >= most) {
                Entry least = all.values().stream().min(Comparator.<Entry>comparingInt(x -> x.uses).thenComparingLong(x -> x.time)).orElseThrow();
                all.remove(least.id);
            }
            e = new Entry();
            byte[] r = new byte[8];
            new SecureRandom().nextBytes(r);
            e.id = HexFormat.of().formatHex(r);
            e.name = n;
            e.owner = owner;
            all.put(e.id, e);
        }
        e.by = by;
        e.code = code;
        e.on = Math.max(0, Math.min(999, on));
        e.time = now;
        changed = true;
        return e.id;
    }

    synchronized String list(long reader, String query, boolean popular, int page) {
        String q = query.toLowerCase(Locale.ROOT).strip();
        List<Entry> l = new ArrayList<>(all.values().stream().filter(e -> !e.reports.contains(reader)
                && (e.name.toLowerCase(Locale.ROOT).contains(q) || e.by.toLowerCase(Locale.ROOT).contains(q))).toList());
        Comparator<Entry> fresh = Comparator.comparingLong(e -> -e.time);
        l.sort(popular ? Comparator.<Entry>comparingInt(e -> -e.uses).thenComparing(fresh) : fresh);
        int from = Math.max(0, Math.min(l.size(), page * PAGE)), to = Math.min(l.size(), from + PAGE);
        StringBuilder b = new StringBuilder("\"more\":").append(to < l.size()).append(",\"l\":[");
        for (int i = from; i < to; i++) {
            Entry e = l.get(i);
            b.append(i > from ? "," : "").append("{\"id\":\"").append(e.id).append("\",\"name\":").append(quote(e.name)).append(",\"by\":\"").append(e.by)
                    .append("\",\"on\":").append(e.on).append(",\"uses\":").append(e.uses).append(",\"time\":").append(e.time)
                    .append(",\"mine\":").append(e.owner == reader).append('}');
        }
        return b.append(']').toString();
    }

    synchronized String code(String id) {
        Entry e = all.get(id);
        return e == null ? null : e.code;
    }

    synchronized void used(long who, String id) {
        Entry e = all.get(id);
        if (e != null && e.owner != who && e.users.size() < 100_000 && e.users.add(who)) {
            e.uses++;
            changed = true;
        }
    }

    synchronized void drop(long who, String id) {
        Entry e = all.get(id);
        if (e != null && e.owner == who) {
            all.remove(id);
            changed = true;
        }
    }

    synchronized void report(long who, String id) {
        Entry e = all.get(id);
        if (e != null && e.owner != who && e.reports.add(who)) {
            if (e.reports.size() >= REPORTS) {
                all.remove(id);
            }
            changed = true;
        }
    }

    synchronized int size() {
        return all.size();
    }

    // ------------------------------------------------------------------ the file

    static String quote(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '"' || c == '\\') {
                b.append('\\').append(c);
            } else if (c < 32) {
                b.append(String.format("\\u%04x", (int) c));
            } else {
                b.append(c);
            }
        }
        return b.append('"').toString();
    }

    private void load() {
        if (file == null || !Files.exists(file)) {
            return;
        }
        try {
            for (String l : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                Map<String, Object> m = RelayJson.object(l);
                if (m == null || all.size() >= most) {
                    continue;
                }
                Entry e = new Entry();
                e.id = RelayJson.string(m, "id");
                e.name = RelayJson.string(m, "name");
                e.by = RelayJson.string(m, "by");
                e.code = RelayJson.string(m, "code");
                e.owner = RelayJson.number(m, "owner");
                e.time = RelayJson.number(m, "time");
                e.on = (int) RelayJson.number(m, "on");
                e.uses = (int) RelayJson.number(m, "uses");
                if (!e.id.isEmpty() && !e.code.isEmpty()) {
                    all.put(e.id, e);
                }
            }
        } catch (IOException e) {
            System.err.println("The board file could not be read: " + e);
        }
    }

    /** Forgets what is old and writes the file if anything changed. */
    void tidy(long now) {
        StringBuilder b = null;
        synchronized (this) {
            changed |= all.values().removeIf(e -> now - e.time > KEEP_MS);
            if (changed && file != null) {
                b = new StringBuilder();
                for (Entry e : all.values()) {
                    b.append("{\"id\":\"").append(e.id).append("\",\"name\":").append(quote(e.name)).append(",\"by\":").append(quote(e.by)).append(",\"owner\":").append(e.owner)
                            .append(",\"time\":").append(e.time).append(",\"on\":").append(e.on).append(",\"uses\":").append(e.uses)
                            .append(",\"code\":").append(quote(e.code)).append("}\n");
                }
            }
            changed = false;
        }
        if (b != null) {
            try {
                Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
                Files.writeString(tmp, b, StandardCharsets.UTF_8);
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                System.err.println("The board file could not be written: " + e);
            }
        }
    }
}
