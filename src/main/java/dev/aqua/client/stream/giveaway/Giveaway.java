package dev.aqua.client.stream.giveaway;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.aqua.client.Aqua;
import dev.aqua.client.stream.StreamFiles;
import dev.aqua.client.stream.chat.ChatMessage;
import dev.aqua.client.stream.chat.ChatText;
import dev.aqua.client.stream.chat.Platform;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * The giveaway: its set-up, the people in it, the clock and the draw. One runs at a time; finished ones
 * are kept in the history. Client thread only.
 *
 * <p>The winner is always chosen first, by {@link SecureRandom} with the same chance for everyone in
 * the list. The animations are only told who won.
 */
public final class Giveaway {
    public enum State { SETUP, OPEN, PAUSED, CLOSED, DRAWN }

    /** One draw: who was picked, out of how many, and a fingerprint of the list it was picked from. */
    public record Draw(Entry winner, int index, int count, long time, String receipt, boolean replaced) {
        /** "1 in 542 (0.18%)". */
        public String odds() {
            return Giveaway.odds(count);
        }
    }

    /** A finished giveaway. */
    public record Record(String title, String prize, int entries, Map<Platform, Integer> byPlatform, List<Draw> draws, long time) {}

    /** What happened, for the island and sounds. */
    public interface Listener {
        default void joined(Entry e, int count) {}

        default void state(State now) {}

        default void drawn(Draw d) {}
    }

    public static final int MAX_ENTRIES = 50_000;
    private static final int KEEP_HISTORY = 100;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Giveaway INSTANCE = new Giveaway();

    public String title = "Giveaway";
    public Prize prize = new Prize();

    private State state = State.SETUP;
    private final LinkedHashMap<String, Entry> entries = new LinkedHashMap<>();
    /** Taken out by hand: chat cannot put them back in. */
    private final Set<String> barred = new HashSet<>();
    private final List<Draw> draws = new ArrayList<>();
    private final List<Record> history = new ArrayList<>();
    private final List<Listener> listeners = new ArrayList<>();
    private long remainingNanos;
    private long totalNanos;
    private long lastTick;
    private boolean dirty;
    private long lastSave;
    private long version;
    private boolean loaded;
    @Nullable private JsonObject pendingPrize;

    private Giveaway() {}

    public static Giveaway get() {
        return INSTANCE;
    }

    public static String odds(int count) {
        if (count <= 0) {
            return "No entries yet";
        }
        double p = 100.0 / count;
        String s = p >= 10 ? String.format(Locale.ROOT, "%.0f", p) : p >= 1 ? String.format(Locale.ROOT, "%.1f", p) : String.format(Locale.ROOT, "%.2g", p);
        return "1 in " + number(count) + " (" + s + "%)";
    }

    public static String number(int n) {
        return String.format(Locale.UK, "%,d", n);
    }

    public void listen(Listener l) {
        listeners.add(l);
    }

    // ------------------------------------------------------------------ reading

    public State state() {
        return state;
    }

    public Collection<Entry> entries() {
        return Collections.unmodifiableCollection(entries.values());
    }

    public int count() {
        return entries.size();
    }

    public List<Draw> draws() {
        return Collections.unmodifiableList(draws);
    }

    @Nullable
    public Draw lastDraw() {
        return draws.isEmpty() ? null : draws.get(draws.size() - 1);
    }

    public List<Record> history() {
        return Collections.unmodifiableList(history);
    }

    /** Changes whenever the list of entries or draws does. */
    public long version() {
        return version;
    }

    /** Milliseconds left on the clock (0 without one). */
    public long remainingMs() {
        return Math.max(0, remainingNanos / 1_000_000);
    }

    public long totalMs() {
        return totalNanos / 1_000_000;
    }

    /** False for a giveaway without a time limit. */
    public boolean timed() {
        return totalNanos > 0;
    }

    /** Open or paused: people are, or will again be, able to join. */
    public boolean running() {
        return state == State.OPEN || state == State.PAUSED;
    }

    /** "12:34" or "1:02:03". */
    public static String clock(long ms) {
        long s = (ms + 999) / 1000;
        return s >= 3600 ? String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    public int count(Platform p) {
        int n = 0;
        for (Entry e : entries.values()) {
            if (e.platform() == p) {
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ running it

    private void state(State s) {
        state = s;
        changed();
        for (Listener l : listeners) {
            l.state(s);
        }
    }

    private void changed() {
        dirty = true;
        version++;
    }

    /** Opens the giveaway for {@code seconds} (0 = until ended by hand). Keeps people added beforehand. */
    public void start(int seconds) {
        if (state == State.DRAWN) {
            archive();
        }
        draws.clear();
        totalNanos = Math.max(0, seconds) * 1_000_000_000L;
        remainingNanos = totalNanos;
        lastTick = System.nanoTime();
        state(State.OPEN);
    }

    public void pause() {
        if (state == State.OPEN) {
            state(State.PAUSED);
        }
    }

    public void resume() {
        if (state == State.PAUSED) {
            lastTick = System.nanoTime();
            state(State.OPEN);
        }
    }

    /** Closes entries; the draw comes next. */
    public void end() {
        if (running()) {
            remainingNanos = 0;
            state(State.CLOSED);
        }
    }

    public void addTime(int seconds) {
        if (running() && timed()) {
            remainingNanos = Math.max(1_000_000_000L, remainingNanos + seconds * 1_000_000_000L);
            totalNanos = Math.max(totalNanos, remainingNanos);
            changed();
        }
    }

    /** Puts a finished giveaway in the history and clears the table for the next one. */
    public void reset() {
        archive();
        entries.clear();
        barred.clear();
        draws.clear();
        totalNanos = remainingNanos = 0;
        state(State.SETUP);
    }

    public void tick() {
        long now = System.nanoTime();
        if (state == State.OPEN && timed()) {
            remainingNanos -= Math.max(0, now - lastTick);
            if (remainingNanos <= 0) {
                remainingNanos = 0;
                lastTick = now;
                state(State.CLOSED);
            }
        }
        lastTick = now;
        if (dirty && now - lastSave > 2_000_000_000L + entries.size() * 400_000L) {
            save();
        }
    }

    // ------------------------------------------------------------------ people

    /** A chat message arrived: enter its author if it is one of the join commands and nothing excludes them. */
    public void onChat(ChatMessage m, GiveawayRules rules) {
        if (state != State.OPEN || m.history()) {
            return;
        }
        boolean join = false;
        for (String k : rules.keywords()) {
            if (ChatText.isCommand(m.text(), k)) {
                join = true;
                break;
            }
        }
        if (join && rules.allows(m, this)) {
            add(new Entry(m.platform(), m.userId(), m.name(), System.currentTimeMillis()));
        }
    }

    /** Adds a person once. False if they are in already, were removed by hand, or the list is full. */
    public boolean add(Entry e) {
        if (entries.size() >= MAX_ENTRIES || entries.containsKey(e.key()) || (e.platform() != Platform.MANUAL && barred.contains(e.key()))) {
            return false;
        }
        entries.put(e.key(), e);
        changed();
        for (Listener l : listeners) {
            l.joined(e, entries.size());
        }
        return true;
    }

    /** Adds a name typed by the streamer. */
    public boolean addByHand(String name) {
        String n = ChatText.clean(name, ChatText.MAX_NAME);
        if (n.isEmpty()) {
            return false;
        }
        return add(new Entry(Platform.MANUAL, n.toLowerCase(Locale.ROOT), n, System.currentTimeMillis()));
    }

    /** Takes a person out for good: joining again in chat does not bring them back. */
    public void remove(String key) {
        if (entries.remove(key) != null) {
            barred.add(key);
            changed();
        }
    }

    public void clearEntries() {
        entries.clear();
        barred.clear();
        changed();
    }

    /** Whether this person won one of the giveaways in the history. */
    public boolean wonBefore(String key) {
        for (Record r : history) {
            for (Draw d : r.draws()) {
                if (!d.replaced() && d.winner().key().equals(key)) {
                    return true;
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ the draw

    /** Everyone who can still be drawn: the entries without this giveaway's earlier winners. */
    public List<Entry> pool() {
        Set<String> out = new HashSet<>();
        for (Draw d : draws) {
            out.add(d.winner().key());
        }
        List<Entry> l = new ArrayList<>(entries.size());
        for (Entry e : entries.values()) {
            if (!out.contains(e.key())) {
                l.add(e);
            }
        }
        return l;
    }

    /** Picks one of {@code pool}, each with the same chance, and seals the choice. */
    public static Draw pick(List<Entry> pool) {
        int i = RANDOM.nextInt(pool.size());
        return new Draw(pool.get(i), i, pool.size(), System.currentTimeMillis(), receipt(pool, i), false);
    }

    /** Draws a winner (closing entries first), or null when nobody is left to draw. */
    @Nullable
    public Draw draw() {
        List<Entry> pool = pool();
        if (pool.isEmpty()) {
            return null;
        }
        if (running()) {
            remainingNanos = 0;
        }
        Draw d = pick(pool);
        draws.add(d);
        state(State.DRAWN);
        for (Listener l : listeners) {
            l.drawn(d);
        }
        save();
        return d;
    }

    /** The last winner did not turn up: mark them replaced and draw someone else. */
    @Nullable
    public Draw redraw() {
        Draw old = lastDraw();
        if (old != null && pool().isEmpty()) {
            return null;
        }
        if (old != null) {
            draws.set(draws.size() - 1, new Draw(old.winner(), old.index(), old.count(), old.time(), old.receipt(), true));
        }
        return draw();
    }

    /** First part of the SHA-256 of the list and the picked place: shows later that the list was not changed. */
    static String receipt(List<Entry> pool, int index) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            for (Entry e : pool) {
                sha.update((e.key() + "\n").getBytes(StandardCharsets.UTF_8));
            }
            byte[] h = sha.digest(("#" + index).getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < 5; i++) {
                b.append(String.format("%02X", h[i]));
            }
            return b.toString();
        } catch (NoSuchAlgorithmException e) {
            return "-";
        }
    }

    // ------------------------------------------------------------------ files

    private void archive() {
        if (draws.isEmpty()) {
            return;
        }
        Map<Platform, Integer> by = new java.util.EnumMap<>(Platform.class);
        for (Entry e : entries.values()) {
            by.merge(e.platform(), 1, Integer::sum);
        }
        history.add(0, new Record(title, prize.label(), entries.size(), by, List.copyOf(draws), System.currentTimeMillis()));
        while (history.size() > KEEP_HISTORY) {
            history.remove(history.size() - 1);
        }
        saveHistory();
    }

    public void deleteHistory(Record r) {
        if (history.remove(r)) {
            version++;
            saveHistory();
        }
    }

    /** Writes the entries as a spreadsheet file; returns where. {@code done} runs on the client thread. */
    public Path export(Runnable done) {
        StringBuilder b = new StringBuilder("Name,Platform,Joined,Result\r\n");
        DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        for (Entry e : entries.values()) {
            String result = "";
            for (Draw d : draws) {
                if (d.winner().key().equals(e.key())) {
                    result = d.replaced() ? "Drawn, then replaced" : "Winner";
                }
            }
            b.append(csv(e.name())).append(',').append(csv(e.platform().label)).append(',')
                    .append(LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(e.joinedAt()), java.time.ZoneId.systemDefault()).format(f))
                    .append(',').append(result).append("\r\n");
        }
        for (Draw d : draws) {
            b.append("\r\n").append(csv("Draw " + d.receipt() + ": place " + (d.index() + 1) + " of " + d.count() + ", " + d.odds()));
        }
        String safe = title.replaceAll("[^A-Za-z0-9 _-]", "").strip().replace(' ', '_');
        Path file = StreamFiles.dir().resolve("exports").resolve((safe.isEmpty() ? "giveaway" : safe) + "_"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".csv");
        StreamFiles.writeText(file, b.toString(), () -> net.minecraft.client.MinecraftClient.getInstance().execute(done));
        return file;
    }

    /** Quoted, and never starting with a character a spreadsheet would run as a formula. */
    static String csv(String s) {
        String v = !s.isEmpty() && "=+-@\t".indexOf(s.charAt(0)) >= 0 ? "'" + s : s;
        return '"' + v.replace("\"", "\"\"") + '"';
    }

    public void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        JsonObject h = StreamFiles.read("giveaway_history.json");
        if (h != null && h.has("giveaways") && h.get("giveaways").isJsonArray()) {
            for (JsonElement e : h.getAsJsonArray("giveaways")) {
                Record r = record(e);
                if (r != null && history.size() < KEEP_HISTORY) {
                    history.add(r);
                }
            }
        }
        JsonObject o = StreamFiles.read("giveaway.json");
        if (o == null) {
            return;
        }
        try {
            title = ChatText.clean(o.get("title").getAsString(), 40);
            pendingPrize = o.has("prize") && o.get("prize").isJsonObject() ? o.getAsJsonObject("prize") : null;
            prize = Prize.fromJson(pendingPrize);
            for (JsonElement e : o.getAsJsonArray("entries")) {
                Entry en = Entry.fromJson(e.getAsJsonObject());
                if (en != null && entries.size() < MAX_ENTRIES) {
                    entries.put(en.key(), en);
                }
            }
            for (JsonElement e : o.getAsJsonArray("barred")) {
                barred.add(e.getAsString());
            }
            draws.addAll(draws(o.getAsJsonArray("draws")));
            totalNanos = o.get("total").getAsLong() * 1_000_000L;
            remainingNanos = o.get("left").getAsLong() * 1_000_000L;
            State s = State.valueOf(o.get("state").getAsString());
            // The clock does not run while the game is closed: carry on when the player is ready.
            state = s == State.OPEN ? State.PAUSED : s;
        } catch (RuntimeException e) {
            dev.aqua.client.util.Problems.report("The saved giveaway could not be read", e);
        }
        version++;
    }

    /** Items need the world's registries: finish reading the saved prize once a world is there. */
    public void onJoinWorld() {
        if (pendingPrize != null) {
            prize = Prize.fromJson(pendingPrize);
            pendingPrize = null;
        }
    }

    public void setPrizeItem(net.minecraft.item.ItemStack stack) {
        prize.item = stack.copy();
        pendingPrize = null;
        changed();
    }

    public void edited() {
        changed();
    }

    public void save() {
        dirty = false;
        lastSave = System.nanoTime();
        JsonObject o = new JsonObject();
        o.addProperty("title", title);
        o.add("prize", pendingPrize != null ? pendingPrize : prize.toJson());
        o.addProperty("state", state.name());
        o.addProperty("total", totalNanos / 1_000_000);
        o.addProperty("left", remainingNanos / 1_000_000);
        JsonArray a = new JsonArray();
        entries.values().forEach(e -> a.add(e.toJson()));
        o.add("entries", a);
        JsonArray b = new JsonArray();
        barred.forEach(b::add);
        o.add("barred", b);
        o.add("draws", draws(draws));
        StreamFiles.write("giveaway.json", o);
    }

    private void saveHistory() {
        JsonArray a = new JsonArray();
        for (Record r : history) {
            JsonObject o = new JsonObject();
            o.addProperty("title", r.title());
            o.addProperty("prize", r.prize());
            o.addProperty("entries", r.entries());
            o.addProperty("time", r.time());
            JsonObject by = new JsonObject();
            r.byPlatform().forEach((p, n) -> by.addProperty(p.name(), n));
            o.add("platforms", by);
            o.add("draws", draws(r.draws()));
            a.add(o);
        }
        JsonObject o = new JsonObject();
        o.add("giveaways", a);
        StreamFiles.write("giveaway_history.json", o);
    }

    private static JsonArray draws(List<Draw> list) {
        JsonArray a = new JsonArray();
        for (Draw d : list) {
            JsonObject o = new JsonObject();
            o.add("winner", d.winner().toJson());
            o.addProperty("index", d.index());
            o.addProperty("count", d.count());
            o.addProperty("time", d.time());
            o.addProperty("receipt", d.receipt());
            o.addProperty("replaced", d.replaced());
            a.add(o);
        }
        return a;
    }

    private static List<Draw> draws(JsonArray a) {
        List<Draw> out = new ArrayList<>();
        for (JsonElement e : a) {
            JsonObject o = e.getAsJsonObject();
            Entry w = Entry.fromJson(o.getAsJsonObject("winner"));
            if (w != null) {
                out.add(new Draw(w, o.get("index").getAsInt(), o.get("count").getAsInt(), o.get("time").getAsLong(),
                        ChatText.clean(o.get("receipt").getAsString(), 20), o.get("replaced").getAsBoolean()));
            }
        }
        return out;
    }

    @Nullable
    private static Record record(JsonElement e) {
        try {
            JsonObject o = e.getAsJsonObject();
            Map<Platform, Integer> by = new java.util.EnumMap<>(Platform.class);
            for (var p : o.getAsJsonObject("platforms").entrySet()) {
                by.put(Platform.valueOf(p.getKey()), p.getValue().getAsInt());
            }
            return new Record(ChatText.clean(o.get("title").getAsString(), 40), ChatText.clean(o.get("prize").getAsString(), 60), o.get("entries").getAsInt(),
                    by, draws(o.getAsJsonArray("draws")), o.get("time").getAsLong());
        } catch (RuntimeException ex) {
            return null;
        }
    }
}
