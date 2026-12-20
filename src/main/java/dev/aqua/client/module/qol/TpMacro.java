package dev.aqua.client.module.qol;

import com.mojang.brigadier.tree.CommandNode;
import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.ListSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.StringSetting;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TP Macro: sends /tp, /tpa or /tpahere to one player, or to a list of players who agreed to it,
 * on a timer. Meant for servers that allow automated teleport requests.
 *
 * <p>Safeguards, all on by design:
 * <ul>
 *   <li>Never faster than one command every {@value #MIN_DELAY_S} seconds, whatever the Delay.</li>
 *   <li>A command the server does not offer you (it is missing from the command list the server
 *   sends) is never sent. "Unknown command" or "no permission" stops the macro.</li>
 *   <li>A "wait N seconds" reply pushes the next request back; a spam warning doubles the Delay for
 *   the rest of the session.</li>
 *   <li>A player who accepts or declines is not asked again. Repeat sends again only while there
 *   is no answer, up to Maximum Requests.</li>
 *   <li>Nothing is sent while disconnected; turning the module off clears the schedule.</li>
 * </ul>
 */
public final class TpMacro extends Module {
    /** Never send two commands closer together than this, whatever the Delay says. */
    public static final int MIN_DELAY_S = 3;
    /** Server replies to a command arrive within this long of sending it. */
    private static final long REPLY_WINDOW_MS = 4000;
    /** An answer with no name in it belongs to the last request sent within this long. */
    private static final long ANSWER_WINDOW_MS = 150_000;
    /** Extra time after (re)joining a server before the first request. */
    private static final long JOIN_GRACE_MS = 3000;
    private static final Pattern NAME = Pattern.compile("[.*]?[A-Za-z0-9_]{1,16}");
    /** "User disabled tpahere requests", "Steve has tpa requests toggled off", "Steve is not accepting teleport requests", ... */
    private static final Pattern BLOCKED_REPLY = Pattern.compile(
            "\\b(disabled|toggled off|turned off|switched off|blocked|blocking|ignoring|not accepting|isn't accepting|doesn't accept|does not accept)\\b"
                    + ".{0,40}\\b(tpa\\w*|tp\\w*|teleport\\w*)\\b"
                    + "|\\b(tpa\\w*|tp|teleport\\w*)\\b.{0,30}\\b(requests?)\\b.{0,20}\\b(are |is )?(disabled|off|toggled off|turned off|blocked)\\b");
    private static final Pattern TIME = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s*(h|hr|hrs|hours?|m|min|mins|minutes?|s|sec|secs|seconds?)\\b");

    public enum CommandType implements EnumSetting.Displayable {
        TP("tp"), TPA("tpa"), TPAHERE("tpahere");

        public final String command;

        CommandType(String command) {
            this.command = command;
        }

        @Override
        public String displayName() {
            return "/" + command;
        }
    }

    public enum Order implements EnumSetting.Displayable {
        SEQUENTIAL("Sequential"), RANDOM("Random"), ROUND_ROBIN("Round-robin");

        private final String label;

        Order(String label) {
            this.label = label;
        }

        @Override
        public String displayName() {
            return label;
        }
    }

    /** Where one target stands. */
    public enum Status {
        QUEUED("Queued", false), SENT("Waiting", false), ACCEPTED("Accepted", true), DECLINED("Declined", true),
        LIMIT("Limit reached", true), OFFLINE("Not online", false), BLOCKED("Not accepting", true), OFF("Off", true);

        public final String label;
        /** Finished: no more requests go to this target until the macro is restarted. */
        public final boolean done;

        Status(String label, boolean done) {
            this.label = label;
            this.done = done;
        }
    }

    /** What a server message means for the macro. */
    public enum Reply { NONE, SENT, ACCEPTED, DECLINED, EXPIRED, WAIT, NOT_FOUND, BLOCKED, NO_PERMISSION, SPAM }

    /** A classified server message: its kind and, for WAIT, how long in milliseconds. */
    public record Parsed(Reply reply, long waitMs) {}

    /** One target's progress in this run. */
    public static final class Target {
        public final String name;
        public Status status = Status.QUEUED;
        public int sent;
        long lastSent;

        Target(String name) {
            this.name = name;
        }
    }

    // ------------------------------------------------------------------ settings

    private final EnumSetting<CommandType> command = add(new EnumSetting<>("command", "Command type", CommandType.TPA)
            .describe("Which command is sent")
            // Chosen with three buttons in the panel, so all three are always in view.
            .visibleWhen(() -> false));
    private final BoolSetting multi = add(new BoolSetting("multi_target", "Multi-target", false)
            .describe("Use a list of players"));
    private final StringSetting username = add(new StringSetting("username", "Username", "", 17)
            .describe("The player to send it to").visibleWhen(() -> !this.multi.on()));
    private final ListSetting targets = add(new ListSetting("targets", "Target list", List.of(), 32, 18)
            .normalizer(TpMacro::normalizeEntry)
            .placeholder("Add a player name")
            .describe("Players who agreed to receive requests. Edit them in the panel above.")
            .visibleWhen(() -> false));
    private final NumberSetting delay = add(new NumberSetting("delay", "Delay", 10, MIN_DELAY_S, 300, 1).unit("s")
            .describe("Time between commands"));
    private final EnumSetting<Order> order = add(new EnumSetting<>("order", "Target order", Order.SEQUENTIAL)
            .describe("Who is asked next")
            .visibleWhen(() -> this.multi.on()));
    private final BoolSetting repeat = add(new BoolSetting("repeat", "Repeat", true)
            .describe("Ask again until they answer"));
    private final NumberSetting maxRequests = add(new NumberSetting("max_requests", "Maximum requests", 5, 1, 50, 1)
            .maxLabel("No limit")
            .describe("Most requests per player").visibleWhen(() -> this.repeat.on()));
    private final BoolSetting onlineOnly = add(new BoolSetting("online_only", "Only players online", true)
            .describe("Skip players not in the tab list"));
    private final BoolSetting notify = add(new BoolSetting("notifications", "Notifications", true)
            .describe("Notes for requests and errors"));
    private final BoolSetting countdown = add(new BoolSetting("countdown", "Countdown", true)
            .describe("Time left until the next one"));

    // ------------------------------------------------------------------ run state

    private final Map<String, Target> state = new LinkedHashMap<>();
    private final Random random = new Random();
    private long nextSendAt;
    private long periodMs;
    private float spamFactor = 1f;
    private boolean connected;
    private long joinedAt;
    private int sequentialIndex;
    private int roundRobinIndex;
    @Nullable
    private String lastTarget;
    private long lastSentAt;
    @Nullable
    private String stopReason;
    @Nullable
    private String lastCommand;
    private int totalSent;
    private boolean finishedNoted;
    /** Commands actually sent (for the in-game tests). */
    private final List<String> sentLog = new ArrayList<>();

    public TpMacro() {
        super("tp_macro", "TP Macro", "Sends /tp, /tpa or /tpahere to players on a timer, on servers that allow automated "
                        + "teleport requests. Stops for players who answer, waits out server cooldowns and never sends a "
                        + "command the server does not let you use.",
                Category.UTILITY, false, "tp", "tpa", "tpahere", "teleport", "macro", "request", "tp macro");
        targets.onChange(l -> dedupeTargets());
    }

    // ------------------------------------------------------------------ settings access

    public EnumSetting<CommandType> command() {
        return command;
    }

    public BoolSetting multi() {
        return multi;
    }

    public StringSetting username() {
        return username;
    }

    public ListSetting targetList() {
        return targets;
    }

    public NumberSetting delay() {
        return delay;
    }

    public EnumSetting<Order> order() {
        return order;
    }

    public BoolSetting repeat() {
        return repeat;
    }

    public NumberSetting maxRequests() {
        return maxRequests;
    }

    public BoolSetting onlineOnly() {
        return onlineOnly;
    }

    public BoolSetting notifications() {
        return notify;
    }

    public BoolSetting countdown() {
        return countdown;
    }

    // ------------------------------------------------------------------ target list

    /** A list entry's stored form: a valid name, with "-" in front when it is switched off. */
    @Nullable
    private static String normalizeEntry(String raw) {
        boolean off = raw.startsWith("-");
        String n = (off ? raw.substring(1) : raw).strip();
        if (!NAME.matcher(n).matches()) {
            return null;
        }
        return off ? "-" + n : n;
    }

    public static boolean validName(String s) {
        return s != null && NAME.matcher(s.strip()).matches();
    }

    private static String nameOf(String entry) {
        return entry.startsWith("-") ? entry.substring(1) : entry;
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    /** Removes names that differ only in letter case, keeping the first. */
    private void dedupeTargets() {
        List<String> out = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (String e : targets.get()) {
            if (seen.add(key(nameOf(e)))) {
                out.add(e);
            }
        }
        if (out.size() != targets.get().size()) {
            targets.set(out);
        }
    }

    /** [name, enabled] of each entry of the target list. */
    public List<Map.Entry<String, Boolean>> entries() {
        List<Map.Entry<String, Boolean>> l = new ArrayList<>();
        for (String e : targets.get()) {
            l.add(Map.entry(nameOf(e), !e.startsWith("-")));
        }
        return l;
    }

    private int indexOf(String name) {
        List<String> l = targets.get();
        for (int i = 0; i < l.size(); i++) {
            if (key(nameOf(l.get(i))).equals(key(name))) {
                return i;
            }
        }
        return -1;
    }

    public boolean hasTarget(String name) {
        return indexOf(name.strip()) >= 0;
    }

    /** Why a name cannot be added, or null if it can. */
    @Nullable
    public String addProblem(String raw) {
        String n = raw == null ? "" : raw.strip();
        if (n.isEmpty()) {
            return "Type a player name first";
        }
        if (!validName(n)) {
            return "\"" + n + "\" is not a Minecraft name (letters, digits and _, up to 16)";
        }
        if (indexOf(n) >= 0) {
            return n + " is already in the list";
        }
        if (targets.get().size() >= targets.maxEntries()) {
            return "The list is full (" + targets.maxEntries() + " names)";
        }
        return null;
    }

    /** Adds a name (switched on). Returns false if it is invalid, already there (any letter case) or the list is full. */
    public boolean addTarget(String raw) {
        if (addProblem(raw) != null) {
            return false;
        }
        List<String> l = new ArrayList<>(targets.get());
        l.add(raw.strip());
        targets.set(l);
        return true;
    }

    public boolean removeTarget(String name) {
        int i = indexOf(name);
        if (i < 0) {
            return false;
        }
        List<String> l = new ArrayList<>(targets.get());
        l.remove(i);
        targets.set(l);
        state.remove(key(name));
        return true;
    }

    /** Renames an entry, keeping its place and on/off state. Returns false if the new name is invalid or taken. */
    public boolean renameTarget(String from, String to) {
        int i = indexOf(from);
        String n = to == null ? "" : to.strip();
        if (i < 0 || !validName(n)) {
            return false;
        }
        int other = indexOf(n);
        if (other >= 0 && other != i) {
            return false;
        }
        List<String> l = new ArrayList<>(targets.get());
        boolean off = l.get(i).startsWith("-");
        l.set(i, off ? "-" + n : n);
        targets.set(l);
        Target old = state.remove(key(from));
        if (old != null) {
            Target t = new Target(n);
            t.sent = old.sent;
            t.status = old.status;
            state.put(key(n), t);
        }
        return true;
    }

    public boolean setTargetEnabled(String name, boolean on) {
        int i = indexOf(name);
        if (i < 0) {
            return false;
        }
        List<String> l = new ArrayList<>(targets.get());
        l.set(i, on ? nameOf(l.get(i)) : "-" + nameOf(l.get(i)));
        targets.set(l);
        Target t = state.get(key(name));
        if (t != null) {
            if (!on) {
                t.status = Status.OFF;
            } else if (t.status == Status.OFF) {
                t.status = Status.QUEUED;
            }
        }
        return true;
    }

    /** The names this run sends to, in list order: the enabled list entries, or the Username. */
    public List<String> activeNames() {
        List<String> out = new ArrayList<>();
        if (multi.on()) {
            for (String e : targets.get()) {
                if (!e.startsWith("-")) {
                    out.add(e);
                }
            }
        } else if (validName(username.get())) {
            out.add(username.get().strip());
        }
        return out;
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    protected void onEnable() {
        restart();
        // Switching to multi-target with an empty list: start it with the single name.
        if (multi.on() && targets.get().isEmpty() && validName(username.get())) {
            addTarget(username.get());
        }
        ClientPlayNetworkHandler h = mc.getNetworkHandler();
        connected = h != null && mc.player != null;
        joinedAt = System.currentTimeMillis() - JOIN_GRACE_MS;
        if (activeNames().isEmpty()) {
            note(false, multi.on() ? "Add a player to the target list" : "Type a player name in Username");
        }
    }

    @Override
    protected void onDisable() {
        // Stop at once: nothing stays scheduled.
        nextSendAt = 0;
        periodMs = 0;
        lastTarget = null;
    }

    /** Forgets this run's counts and answers and starts again after one Delay. */
    public void restart() {
        state.clear();
        totalSent = 0;
        spamFactor = 1f;
        stopReason = null;
        finishedNoted = false;
        sequentialIndex = 0;
        roundRobinIndex = 0;
        lastTarget = null;
        lastSentAt = 0;
        lastCommand = null;
        planned = null;
        // The first command goes out quickly; later ones wait the Delay.
        schedule(1000);
    }

    /** Called when the client joins a server. */
    public void onJoin() {
        connected = true;
        joinedAt = System.currentTimeMillis();
        // A refusal or a spam warning belonged to the last server; this one is checked afresh (its
        // command list is read again before the first command). The counts are kept.
        stopReason = null;
        spamFactor = 1f;
        if (isEnabled()) {
            schedule(currentDelayMs() + JOIN_GRACE_MS);
        }
    }

    /** Called when the client leaves a server: pause, keep the counts. */
    public void onDisconnect() {
        connected = false;
        lastTarget = null;
    }

    public boolean paused() {
        return isEnabled() && (!connected || mc.player == null || mc.getNetworkHandler() == null);
    }

    @Nullable
    public String stopReason() {
        return stopReason;
    }

    private long currentDelayMs() {
        return (long) (Math.max(MIN_DELAY_S, delay.d()) * 1000L * spamFactor);
    }

    private void schedule(long inMs) {
        long now = System.currentTimeMillis();
        nextSendAt = now + Math.max(0, inMs);
        periodMs = Math.max(1, inMs);
    }

    // ------------------------------------------------------------------ the timer

    @Override
    public void onTick() {
        if (stopReason != null || paused()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastOnlineCheck >= 500) {
            lastOnlineCheck = now;
            refreshOnline();
        }
        if (now - joinedAt < JOIN_GRACE_MS || nextSendAt == 0 || now < nextSendAt) {
            return;
        }
        // Never closer together than the minimum, whatever happened.
        if (now - lastSentAt < MIN_DELAY_S * 1000L) {
            nextSendAt = lastSentAt + MIN_DELAY_S * 1000L;
            return;
        }
        Target t = pick();
        if (t == null) {
            if (!activeNames().isEmpty() && allDone() && !finishedNoted) {
                finishedNoted = true;
                // With one player, the note about their answer (or the limit) already said why.
                if (activeNames().size() > 1) {
                    note(true, "Finished: every player has answered or reached the limit");
                }
            }
            schedule(currentDelayMs());
            return;
        }
        send(t, now);
        schedule(currentDelayMs());
    }

    private long lastOnlineCheck;

    /** Marks waiting players as not online (or back in the queue) from the tab list, so the panel is current. */
    private void refreshOnline() {
        if (!onlineOnly.on()) {
            return;
        }
        for (String n : activeNames()) {
            Target t = target(n);
            if (t.status == Status.QUEUED && !online(n)) {
                t.status = Status.OFFLINE;
            } else if (t.status == Status.OFFLINE && online(n)) {
                t.status = Status.QUEUED;
            }
        }
    }

    /** True when every active target is finished (answered, at the limit or not accepting). */
    public boolean allDone() {
        List<String> names = activeNames();
        if (names.isEmpty()) {
            return false;
        }
        for (String n : names) {
            Target t = state.get(key(n));
            if (t == null || !t.status.done) {
                return false;
            }
        }
        return true;
    }

    /** The target state for a name, created on first use. */
    public Target target(String name) {
        return state.computeIfAbsent(key(name), k -> new Target(name));
    }

    @Nullable
    public Target peekTarget(String name) {
        return state.get(key(name));
    }

    /** Requests one player gets in a run (Integer.MAX_VALUE with No limit). */
    public int limit() {
        if (!repeat.on()) {
            return 1;
        }
        return maxRequests.atMaxLabel() ? Integer.MAX_VALUE : Math.max(1, maxRequests.i());
    }

    public boolean unlimited() {
        return limit() == Integer.MAX_VALUE;
    }

    private boolean eligible(Target t, long now) {
        if (t.status.done) {
            return false;
        }
        if (t.sent >= limit()) {
            // The last request was sent; once it is answered or ignored this target is finished.
            if (t.status != Status.SENT || now - t.lastSent > ANSWER_WINDOW_MS) {
                t.status = Status.LIMIT;
                note(false, t.name + ": no answer after " + t.sent + (t.sent == 1 ? " request" : " requests")
                        + ". Not asking again (raise Maximum requests, or press Start over)");
            }
            return false;
        }
        if (onlineOnly.on() && !online(t.name)) {
            t.status = Status.OFFLINE;
            return false;
        }
        if (t.status == Status.OFFLINE) {
            t.status = Status.QUEUED;
        }
        return true;
    }

    /** Whether a name is in the tab list (always true when the server sends no tab list). */
    public boolean online(String name) {
        ClientPlayNetworkHandler h = mc.getNetworkHandler();
        if (h == null) {
            return false;
        }
        var list = h.getPlayerList();
        if (list.isEmpty()) {
            return true;
        }
        String bare = name.startsWith(".") || name.startsWith("*") ? name.substring(1) : name;
        for (PlayerListEntry e : list) {
            String n = e.getProfile().name();
            if (n.equalsIgnoreCase(name) || n.equalsIgnoreCase(bare)) {
                return true;
            }
        }
        return false;
    }

    /** Random order: the player picked ahead, so the countdown can name them. */
    @Nullable
    private String planned;

    /**
     * The player the next command goes to by the chosen order, or null if no one can be asked now.
     * Does not move the order on (the countdown asks this every frame); {@link #pick()} does.
     */
    @Nullable
    private Target choose() {
        List<String> names = activeNames();
        if (names.isEmpty()) {
            return null;
        }
        long now = System.currentTimeMillis();
        List<Target> all = new ArrayList<>();
        for (String n : names) {
            all.add(target(n));
        }
        Order o = multi.on() ? order.get() : Order.SEQUENTIAL;
        if (o == Order.RANDOM) {
            Target p = planned != null ? state.get(planned) : null;
            if (p != null && all.contains(p) && eligible(p, now)) {
                return p;
            }
            List<Target> ok = new ArrayList<>();
            for (Target t : all) {
                if (eligible(t, now)) {
                    ok.add(t);
                }
            }
            if (ok.isEmpty()) {
                planned = null;
                return null;
            }
            // Not the same player twice in a row when there is a choice.
            if (ok.size() > 1 && lastTarget != null) {
                ok.removeIf(t -> key(t.name).equals(lastTarget));
            }
            Target t = ok.get(random.nextInt(ok.size()));
            planned = key(t.name);
            return t;
        }
        // Sequential stays with one player until they are finished; round-robin takes turns.
        int start = o == Order.SEQUENTIAL ? sequentialIndex : roundRobinIndex;
        for (int k = 0; k < all.size(); k++) {
            Target t = all.get((start + k) % all.size());
            if (eligible(t, now)) {
                return t;
            }
        }
        return null;
    }

    /** The next target, moving the order on. */
    @Nullable
    private Target pick() {
        Target t = choose();
        if (t == null) {
            return null;
        }
        List<String> names = activeNames();
        int i = 0;
        for (int k = 0; k < names.size(); k++) {
            if (key(names.get(k)).equals(key(t.name))) {
                i = k;
                break;
            }
        }
        sequentialIndex = i;
        roundRobinIndex = (i + 1) % names.size();
        planned = null;
        return t;
    }

    /** Whether the server offers a command to this player (it lists only the commands you may use). */
    public boolean serverOffers(String cmd) {
        ClientPlayNetworkHandler h = mc.getNetworkHandler();
        if (h == null) {
            return false;
        }
        CommandNode<?> root = h.getCommandDispatcher().getRoot();
        if (root.getChildren().isEmpty()) {
            // No command list at all: let the server's reply decide.
            return true;
        }
        return root.getChild(cmd) != null;
    }

    private void send(Target t, long now) {
        ClientPlayNetworkHandler h = mc.getNetworkHandler();
        if (h == null) {
            return;
        }
        String cmd = command.get().command;
        if (!serverOffers(cmd)) {
            stop("This server does not let you use /" + cmd);
            return;
        }
        String line = cmd + " " + t.name;
        h.sendChatCommand(line);
        lastCommand = "/" + line;
        sentLog.add(lastCommand);
        t.sent++;
        t.lastSent = now;
        t.status = Status.SENT;
        lastTarget = key(t.name);
        lastSentAt = now;
        totalSent++;
        finishedNoted = false;
        String count = repeat.on() ? " (" + t.sent + "/" + limit() + ")" : "";
        note(true, "Sent /" + cmd + " to " + t.name + count);
    }

    /** Stops the macro for a reason the player must fix (shown in the panel and as a note). */
    private void stop(String reason) {
        stopReason = reason;
        nextSendAt = 0;
        note(false, reason + ". TP Macro stopped.");
    }

    private void note(boolean good, String text) {
        if (!notify.on() || Aqua.notifications() == null) {
            return;
        }
        if (good) {
            Aqua.notifications().info(name(), text);
        } else {
            Aqua.notifications().warn(name(), text);
        }
    }

    // ------------------------------------------------------------------ server replies

    /** Classifies a server message (lower case is not needed). */
    public static Parsed classify(String raw) {
        String m = raw.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ").strip();
        if (m.isEmpty() || m.startsWith("<")) {
            // A player's chat line ("<name> ..."), not a server reply.
            return new Parsed(Reply.NONE, 0);
        }
        if (has(m, "unknown or incomplete command", "unknown command", "you do not have permission", "you don't have permission",
                "you dont have permission", "no permission", "you do not have access", "insufficient permission", "not allowed to use",
                "you cannot use this command", "you can't use this command")) {
            return new Parsed(Reply.NO_PERMISSION, 0);
        }
        if (has(m, "spam", "too fast", "too quickly", "slow down", "sending commands too")) {
            return new Parsed(Reply.SPAM, 0);
        }
        long wait = waitMs(m);
        if (wait > 0 && has(m, "wait", "cooldown", "cool down", "again in", "before you can", "before using", "before sending",
                "time before next", "try again", "must wait", "please wait", "you can teleport again", "can't teleport for",
                "cannot teleport for", "may not teleport for", "for another", "seconds left", "remaining")) {
            return new Parsed(Reply.WAIT, wait);
        }
        if (BLOCKED_REPLY.matcher(m).find() || has(m, "teleportation disabled", "teleport disabled", "tpa disabled", "is not accepting",
                "isn't accepting", "has teleport toggled off", "has teleportation toggled off", "is ignoring you", "has blocked you",
                "blocked you", "cannot send teleport requests to", "can't send teleport requests to")) {
            return new Parsed(Reply.BLOCKED, 0);
        }
        if (has(m, "accepted your", "has accepted", "request accepted", "request was accepted", "accepted the teleport",
                "accepted teleport", "teleported ", "teleporting to", "teleportation will commence", "teleporting...")) {
            return new Parsed(Reply.ACCEPTED, 0);
        }
        if (has(m, "denied your", "declined your", "has denied", "has declined", "request denied", "request declined",
                "rejected your", "has rejected", "request was denied", "request was declined", "request rejected")) {
            return new Parsed(Reply.DECLINED, 0);
        }
        if (has(m, "player not found", "no player was found", "is not online", "isn't online", "not online", "could not find player",
                "couldn't find player", "player is offline", "is offline", "unknown player", "no entity was found")) {
            return new Parsed(Reply.NOT_FOUND, 0);
        }
        if (has(m, "timed out", "expired", "has run out")) {
            return new Parsed(Reply.EXPIRED, 0);
        }
        if (has(m, "request sent", "sent a teleport request", "sent teleport request", "sent you a teleport", "request has been sent",
                "requested to teleport")) {
            return new Parsed(Reply.SENT, 0);
        }
        return new Parsed(Reply.NONE, 0);
    }

    private static boolean has(String m, String... parts) {
        for (String p : parts) {
            if (m.contains(p)) {
                return true;
            }
        }
        return false;
    }

    /** The total of every "N unit" in a message ("1 minute 30 seconds" = 90 s), in milliseconds. */
    static long waitMs(String m) {
        Matcher mt = TIME.matcher(m);
        double total = 0;
        while (mt.find()) {
            double v = Double.parseDouble(mt.group(1).replace(',', '.'));
            String u = mt.group(2);
            total += u.startsWith("h") ? v * 3600 : u.startsWith("m") ? v * 60 : v;
        }
        return (long) (total * 1000);
    }

    /** Called for every system message (and action bar line) from the server. */
    public void onServerMessage(String text) {
        if (!isEnabled() || text == null) {
            return;
        }
        Parsed p = classify(text);
        if (p.reply() == Reply.NONE) {
            return;
        }
        long now = System.currentTimeMillis();
        boolean justSent = lastSentAt > 0 && now - lastSentAt <= REPLY_WINDOW_MS;
        Target named = named(text);
        Target recent = lastTarget != null && now - lastSentAt <= ANSWER_WINDOW_MS ? state.get(lastTarget) : null;
        switch (p.reply()) {
            case NO_PERMISSION -> {
                if (justSent) {
                    stop("The server refused /" + command.get().command + " (no permission or unknown command)");
                }
            }
            case SPAM -> {
                if (justSent) {
                    spamFactor = Math.min(4f, spamFactor * 2f);
                    schedule(currentDelayMs());
                    note(false, "The server asked to slow down. Waiting " + currentDelayMs() / 1000 + "s between commands now");
                }
            }
            case WAIT -> {
                if (justSent || lastSentAt > 0 && now - lastSentAt <= 20_000) {
                    long until = now + p.waitMs() + 1000;
                    if (until > nextSendAt) {
                        schedule(until - now);
                    }
                    // The refused request does not count against the player's limit.
                    if (recent != null && recent.status == Status.SENT && justSent) {
                        recent.sent = Math.max(0, recent.sent - 1);
                        recent.status = Status.QUEUED;
                        totalSent = Math.max(0, totalSent - 1);
                    }
                    note(false, "Server cooldown: next command in " + Math.max(1, (p.waitMs() + 1000) / 1000) + "s");
                }
            }
            case ACCEPTED, DECLINED, BLOCKED -> {
                // "User disabled tpahere requests" names no one: it is the answer to the command just sent.
                Target t = named != null ? named : p.reply() == Reply.BLOCKED ? (lastSentAt > 0 && now - lastSentAt <= 20_000 ? recent : null) : recent;
                if (t == null || (named == null && p.reply() == Reply.ACCEPTED && !justSent && command.get() == CommandType.TP)) {
                    return;
                }
                if (t.status.done && t.status != Status.LIMIT) {
                    return;
                }
                t.status = p.reply() == Reply.ACCEPTED ? Status.ACCEPTED : p.reply() == Reply.DECLINED ? Status.DECLINED : Status.BLOCKED;
                if (key(t.name).equals(lastTarget) && p.reply() != Reply.ACCEPTED) {
                    lastTarget = null;
                }
                switch (t.status) {
                    case ACCEPTED -> note(true, t.name + " accepted. No more requests to them");
                    case DECLINED -> note(false, t.name + " declined. No more requests to them");
                    default -> note(false, t.name + " has " + command.get().displayName() + " requests turned off. Not asking them again");
                }
            }
            case NOT_FOUND -> {
                Target t = named != null ? named : justSent ? recent : null;
                if (t != null && t.status == Status.SENT) {
                    // Still counts against the limit, so a name that is never online is not asked forever.
                    t.status = Status.OFFLINE;
                    note(false, t.name + " is not online");
                }
            }
            case EXPIRED -> {
                Target t = named != null ? named : recent;
                if (t != null && t.status == Status.SENT) {
                    t.status = Status.QUEUED;
                }
            }
            default -> {
                // SENT: the request went through; nothing to change.
            }
        }
    }

    /** The active target whose name appears in a message as a whole word, or null. */
    @Nullable
    private Target named(String text) {
        String low = text.toLowerCase(Locale.ROOT);
        Target best = null;
        int bestLen = 0;
        for (String n : activeNames()) {
            String k = key(n);
            int i = low.indexOf(k);
            while (i >= 0) {
                boolean startOk = i == 0 || !isNameChar(low.charAt(i - 1));
                int end = i + k.length();
                boolean endOk = end >= low.length() || !isNameChar(low.charAt(end));
                if (startOk && endOk && k.length() > bestLen) {
                    best = target(n);
                    bestLen = k.length();
                    break;
                }
                i = low.indexOf(k, i + 1);
            }
        }
        return best;
    }

    private static boolean isNameChar(char c) {
        return Character.isLetterOrDigit(c) || c == '_';
    }

    // ------------------------------------------------------------------ for the menu and HUD

    /** Milliseconds until the next command, or -1 when nothing is scheduled. */
    public long msUntilNext() {
        if (!isEnabled() || nextSendAt == 0 || stopReason != null || paused()) {
            return -1;
        }
        return Math.max(0, nextSendAt - System.currentTimeMillis());
    }

    /** 0..1 progress of the wait for the next command. */
    public float progress() {
        long left = msUntilNext();
        if (left < 0 || periodMs <= 0) {
            return 0f;
        }
        return 1f - Math.min(1f, left / (float) periodMs);
    }

    /** The name the next command goes to, or null when no one can be asked now. */
    @Nullable
    public String nextName() {
        if (!isEnabled()) {
            return null;
        }
        Target t = choose();
        return t == null ? null : t.name;
    }

    /** The player whose answer the macro is waiting for (the last one asked), or null. */
    @Nullable
    public String waitingFor() {
        Target best = null;
        for (String n : activeNames()) {
            Target t = state.get(key(n));
            if (t != null && t.status == Status.SENT && (best == null || t.lastSent > best.lastSent)) {
                best = t;
            }
        }
        return best == null ? null : best.name;
    }

    /** Why a finished player is finished, in a few words (for the status line). */
    private static String why(Target t) {
        return switch (t.status) {
            case ACCEPTED -> t.name + " accepted";
            case DECLINED -> t.name + " declined";
            case BLOCKED -> t.name + " has requests turned off";
            case LIMIT -> "no answer from " + t.name + " after " + t.sent + (t.sent == 1 ? " request" : " requests");
            default -> t.name + " " + t.status.label.toLowerCase(Locale.ROOT);
        };
    }

    /** One line describing what the macro is doing. */
    public String statusLine() {
        if (!isEnabled()) {
            return "Off. Turn it on to start sending";
        }
        if (stopReason != null) {
            return "Stopped: " + stopReason;
        }
        if (paused()) {
            return "Paused while not connected to a server";
        }
        if (activeNames().isEmpty()) {
            return multi.on() ? "Add a player to the target list" : "Type a player name in Username";
        }
        if (allDone()) {
            List<String> names = activeNames();
            if (names.size() == 1) {
                return "Finished: " + why(target(names.get(0)));
            }
            return "Finished. Every player answered or reached the limit";
        }
        long left = msUntilNext();
        String who = nextName();
        String cmd = command.get().displayName();
        if (left < 0) {
            return "Waiting";
        }
        if (who == null) {
            String w = waitingFor();
            if (w != null) {
                return "Waiting for " + w + " to answer";
            }
            if (!multi.on()) {
                return "Waiting: " + activeNames().get(0) + " is not online";
            }
            return "Waiting: no one on the list can be asked right now";
        }
        return cmd + " " + who + " in " + (left + 999) / 1000 + "s";
    }

    public int totalSent() {
        return totalSent;
    }

    /** How many active targets are at each status (for the panel's summary). */
    public Map<Status, Integer> counts() {
        Map<Status, Integer> m = new HashMap<>();
        for (String n : activeNames()) {
            Target t = state.get(key(n));
            Status s = t == null ? Status.QUEUED : t.status;
            m.merge(s, 1, Integer::sum);
        }
        return m;
    }

    public float spamFactor() {
        return spamFactor;
    }

    @Nullable
    public String lastCommand() {
        return lastCommand;
    }

    /** Every command sent since start (for the in-game tests). */
    public List<String> sentLog() {
        return sentLog;
    }

    /** Lets the in-game tests send the next command now instead of waiting the Delay. */
    public void fireNowForTest() {
        nextSendAt = System.currentTimeMillis();
        lastSentAt = 0;
        joinedAt = 0;
    }

    /** Lets the in-game tests jump to the end of a server cooldown. */
    public long nextSendAt() {
        return nextSendAt;
    }

    public boolean connected() {
        return connected;
    }
}
