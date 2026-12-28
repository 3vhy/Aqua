package dev.aqua.client.social.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.relay.RelayProtocol;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * One player's side of the Aqua network: the relay connection, friends, presence, messages and call
 * signalling. It knows nothing about Minecraft, so tests run several of them side by side.
 *
 * <p>All work happens on one thread of its own. Methods can be called from anywhere and return at
 * once; {@link #snapshot()}, {@link #chat} and {@link #call()} are always current and never block.
 */
public final class SocialCore implements AutoCloseable {
    /** This player's Minecraft account. The two proof methods may block; they run on their own thread. */
    public interface Account {
        String name();

        @Nullable
        UUID uuid();

        /** Tells Mojang's session service that this account joins {@code serverId}, as a server login does. */
        boolean join(String serverId);

        /** Asks Mojang's session service who joined {@code serverId} under this name; null if nobody. */
        @Nullable
        Proven joined(String name, String serverId);
    }

    public record Proven(String name, UUID uuid) {}

    /** What happens, told on the network thread. */
    public interface Listener {
        /** {@link #snapshot()}, a conversation or the call changed. */
        default void changed() {}

        default void message(Friend from, ChatMessage message) {}

        default void request(Friend.Request from) {}

        /** They accepted this player's request. */
        default void accepted(Friend friend) {}

        /** Something the player should read. */
        default void notice(String title, String text) {}

        /** Live sound: a sequence number, flags and one encoded frame. */
        default void sound(int sequence, int flags, byte[] frame) {}

        /** Avatar pose of the friend. */
        default void pose(byte[] pose) {}

        /** One JPEG picture of the friend's video. */
        default void picture(byte[] jpeg) {}
    }

    static final byte SEALED = 0x10;
    static final byte HELLO = 0x20;
    static final byte ANSWER = 0x21;
    static final byte DATA = 0x22;

    static final byte JSON = 0;
    static final byte SOUND = 1;
    static final byte POSE = 2;
    static final byte PICTURE = 3;

    private static final byte[] PROLOGUE = "aqua-network-v1".getBytes(StandardCharsets.UTF_8);
    private static final long OPEN_WINDOW = RelayProtocol.MAILBOX_MS + 24L * 3600_000;
    private static final int MAX_FRIENDS = 200;
    private static final int MAX_REQUESTS = 30;
    public static final int MAX_TEXT = 1000;
    public static final int MAX_PICTURE = 240 * 1024;
    private static final int PICTURE_PART = 40 * 1024;

    private final ScheduledExecutorService exec = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "Aqua Network");
        t.setDaemon(true);
        return t;
    });
    private final Identity me;
    private final SocialStore store;
    private final Account account;
    private final Transport.Factory transports;
    private final Listener listener;
    private final Calls calls;

    private volatile Friend.Snapshot snapshot;
    private final Map<Long, List<ChatMessage>> chatViews = new ConcurrentHashMap<>();

    // ---- network thread only
    @Nullable private Transport link;
    private RelayAddress address;
    private Friend.State state = Friend.State.OFF;
    private String stateText = "";
    private boolean ready;
    private int failures;
    private long retryAt;
    /** Relay time minus our clock, so a wrong clock does not make messages look old. */
    private long clockOffset;
    private long lastBeat;
    private long lastPing;
    private String myStatus = "";
    @Nullable private String myServer;
    @Nullable private String myAddress;
    private String myTag = "";
    private String myPresence = "";
    private long accountProofs;
    private final Map<Long, Runnable> waitingOk = new HashMap<>();
    private final Map<Long, List<CompletableFuture<PeerKeys>>> lookups = new HashMap<>();
    @Nullable private CompletableFuture<Map<String, List<Long>>> finding;
    private final Map<Long, CompletableFuture<JsonObject>> boardWaiting = new HashMap<>();
    private long boardAsked;
    private final Map<String, Assembly> assemblies = new HashMap<>();
    private final Map<Long, Integer> resent = new HashMap<>();
    private final Map<String, String> challenges = new HashMap<>();
    private long rejected;

    private static final class Assembly {
        final byte[][] parts;
        final long started;
        final int w;
        final int h;

        Assembly(int n, int w, int h, long now) {
            parts = new byte[n][];
            started = now;
            this.w = w;
            this.h = h;
        }
    }

    public SocialCore(Path dir, Account account, Transport.Factory transports, Listener listener) throws GeneralSecurityException, IOException {
        this.me = Identity.loadOrCreate(dir.resolve("identity.json"));
        this.store = new SocialStore(dir, me);
        this.account = account;
        this.transports = transports;
        this.listener = listener;
        this.calls = new Calls(this, listener);
        for (SocialStore.Entry f : store.friends.values()) {
            code(f);
            chatViews.put(f.number, List.copyOf(store.chats.get(f.number)));
        }
        idleText();
        publish();
        exec.scheduleWithFixedDelay(this::safeTick, 200, 200, TimeUnit.MILLISECONDS);
        if (store.prefs.online) {
            run(this::connect);
        }
    }

    // ------------------------------------------------------------------ public, any thread

    public Friend.Snapshot snapshot() {
        return snapshot;
    }

    public long number() {
        return me.number;
    }

    public Prefs prefs() {
        return store.prefs;
    }

    /** Messages with a friend, oldest first. */
    public List<ChatMessage> chat(long number) {
        return chatViews.getOrDefault(number, List.of());
    }

    public int unread(long number) {
        int n = 0;
        List<ChatMessage> l = chat(number);
        for (int i = l.size() - 1; i >= 0 && n < 99; i--) {
            ChatMessage m = l.get(i);
            if (!m.mine() && m.kind() != ChatMessage.Kind.CALL && m.state() != ChatMessage.State.READ) {
                n++;
            }
        }
        return n;
    }

    @Nullable
    public Call call() {
        return calls.view();
    }

    public Calls calls() {
        return calls;
    }

    /** Envelopes refused because they were changed, repeated, too old or from strangers. */
    public long rejected() {
        return rejected;
    }

    /** Bytes of live media still waiting to leave; senders of video slow down by this. */
    public long queued() {
        Transport t = link;
        return t == null ? 0 : t.queued();
    }

    /** Relay time, in the reader's terms. */
    long now() {
        return System.currentTimeMillis() + clockOffset;
    }

    void run(Runnable r) {
        try {
            exec.execute(() -> {
                try {
                    r.run();
                } catch (RuntimeException e) {
                    listener.notice("Aqua network", "Something went wrong: " + e);
                }
            });
        } catch (RejectedExecutionException ignored) {
            // Closed.
        }
    }

    /** Changes preferences, saves them and tells friends what they may now see. */
    public void updatePrefs(Consumer<Prefs> change) {
        run(() -> {
            Prefs p = store.prefs;
            boolean online = p.online;
            boolean shared = p.sharePresence;
            String relay = p.relay;
            change.accept(p);
            store.changed();
            if (p.online != online || !p.relay.equals(relay)) {
                failures = 0;
                disconnect();
                if (p.online) {
                    connect();
                }
            } else if (ready) {
                if (p.sharePresence && !shared) {
                    greetFriends();
                }
                if (!p.sharePresence && shared) {
                    for (SocialStore.Entry f : store.friends.values()) {
                        JsonObject o = json("pres");
                        o.addProperty("on", false);
                        live(f, o);
                        f.online = false;
                    }
                }
                myPresence = "";
                tellPresence();
                sendTag();
            }
            publish();
        });
    }

    /** What friends may see about where this player is; sent only as far as the preferences allow. */
    public void setPresence(String status, @Nullable String server, @Nullable String joinAddress) {
        run(() -> {
            myStatus = status;
            myServer = server;
            myAddress = joinAddress;
            tellPresence();
        });
    }

    /** A value only players on the same server can work out, for "find players on this server"; empty = none. */
    public void setFindTag(String tag) {
        run(() -> {
            if (!tag.equals(myTag)) {
                myTag = tag;
                sendTag();
            }
        });
    }

    /** Which of these tags are set by connected players, and their numbers. */
    public CompletableFuture<Map<String, List<Long>>> find(List<String> tags) {
        CompletableFuture<Map<String, List<Long>>> f = new CompletableFuture<>();
        run(() -> {
            if (!ready || tags.isEmpty()) {
                f.complete(Map.of());
                return;
            }
            if (finding != null) {
                finding.complete(Map.of());
            }
            finding = f;
            JsonObject o = json("find");
            JsonArray a = new JsonArray();
            tags.stream().limit(200).forEach(a::add);
            o.add("h", a);
            link.sendText(o.toString());
        });
        return f.completeOnTimeout(Map.of(), 8, TimeUnit.SECONDS);
    }

    /** Asks the relay's board of shared configs; null when there is no answer. */
    public CompletableFuture<JsonObject> board(JsonObject what) {
        CompletableFuture<JsonObject> f = new CompletableFuture<>();
        run(() -> {
            if (!ready) {
                f.complete(null);
                return;
            }
            long id = ++boardAsked;
            what.addProperty("t", "board");
            what.addProperty("r", id);
            boardWaiting.put(id, f);
            link.sendText(what.toString());
        });
        return f.completeOnTimeout(null, 8, TimeUnit.SECONDS).whenComplete((a, b) -> run(() -> boardWaiting.values().remove(f)));
    }

    /** Asks a number to be friends. The result is an explanation if it did not work, else null. */
    public CompletableFuture<String> add(long number) {
        CompletableFuture<String> result = new CompletableFuture<>();
        run(() -> {
            String no = !RelayProtocol.validNumber(number) ? "That is not an Aqua number"
                    : number == me.number ? "That is your own number"
                    : store.friends.containsKey(number) ? "You are already friends"
                    : store.friends.size() >= MAX_FRIENDS ? "Your friends list is full"
                    : !ready ? "Connect to a relay first" : null;
            if (no != null) {
                result.complete(no);
                return;
            }
            if (store.requests.containsKey(number)) {
                acceptNow(number);
                result.complete(null);
                return;
            }
            lookup(number).whenComplete((keys, error) -> {
                if (error != null || keys == null) {
                    result.complete("Nobody with that number has used this relay yet");
                    return;
                }
                store.blocked.remove(number);
                store.sent.put(number, new SocialStore.Ask(keys, "", null, System.currentTimeMillis()));
                JsonObject o = introduce("req");
                o.addProperty("ed", Crypto.hex(me.signing.pub()));
                o.addProperty("xs", Crypto.hex(me.binding));
                reliable(number, keys.x(), o);
                store.changed();
                publish();
                result.complete(null);
            });
        });
        return result;
    }

    public void accept(long number) {
        run(() -> acceptNow(number));
    }

    /** Drops a request. The other side is not told. */
    public void decline(long number) {
        run(() -> {
            store.requests.remove(number);
            store.changed();
            publish();
        });
    }

    public void cancelRequest(long number) {
        run(() -> {
            SocialStore.Ask a = store.sent.remove(number);
            if (a != null) {
                reliable(number, a.keys().x(), json("rem"));
                store.changed();
                publish();
            }
        });
    }

    /** Ends the friendship on both sides. */
    public void remove(long number) {
        run(() -> {
            SocialStore.Entry f = store.friends.get(number);
            if (f != null) {
                calls.lost(number, "Friend removed");
                reliable(number, f.keys.x(), json("rem"));
                drop(f);
            }
        });
    }

    /** Removes someone and ignores everything they send from now on. They are not told. */
    public void block(long number) {
        run(() -> {
            store.blocked.add(number);
            store.requests.remove(number);
            store.sent.remove(number);
            calls.lost(number, "Blocked");
            SocialStore.Entry f = store.friends.get(number);
            if (f != null) {
                drop(f);
            }
            store.changed();
            publish();
        });
    }

    public void unblock(long number) {
        run(() -> {
            store.blocked.remove(number);
            store.changed();
            publish();
        });
    }

    public void setMuted(long number, boolean muted) {
        edit(number, f -> f.muted = muted);
    }

    /** The player compared the safety code with this friend. */
    public void setCompared(long number, boolean compared) {
        edit(number, f -> f.compared = compared);
    }

    private void edit(long number, Consumer<SocialStore.Entry> change) {
        run(() -> {
            SocialStore.Entry f = store.friends.get(number);
            if (f != null) {
                change.accept(f);
                store.changed();
                publish();
            }
        });
    }

    // ---- messages

    public void sendText(long number, String text) {
        String t = Clean.text(text, MAX_TEXT).strip();
        if (!t.isEmpty()) {
            run(() -> post(number, ChatMessage.Kind.TEXT, t, null, 0, 0));
        }
    }

    public void sendSticker(long number, String sticker) {
        run(() -> post(number, ChatMessage.Kind.STICKER, sticker, null, 0, 0));
    }

    /** Sends a JPEG of at most {@link #MAX_PICTURE} bytes. */
    public void sendPicture(long number, byte[] jpeg, int width, int height) {
        if (jpeg.length > MAX_PICTURE) {
            throw new IllegalArgumentException("Picture too large");
        }
        run(() -> post(number, ChatMessage.Kind.IMAGE, "", jpeg, width, height));
    }

    /** A picture's JPEG bytes (reads a file: not for the render thread). */
    public byte @Nullable [] picture(String id) {
        return store.readPicture(id);
    }

    /** The player has seen the conversation. */
    public void markRead(long number) {
        if (unread(number) == 0) {
            return;
        }
        run(() -> {
            List<ChatMessage> l = store.chats.get(number);
            SocialStore.Entry f = store.friends.get(number);
            if (l == null || f == null) {
                return;
            }
            JsonArray ids = new JsonArray();
            for (int i = 0; i < l.size(); i++) {
                ChatMessage m = l.get(i);
                if (!m.mine() && m.state() != ChatMessage.State.READ) {
                    l.set(i, m.with(ChatMessage.State.READ));
                    if (m.kind() != ChatMessage.Kind.CALL && ids.size() < 200) {
                        ids.add(m.id());
                    }
                }
            }
            chatChanged(number);
            if (store.prefs.readReceipts && !ids.isEmpty()) {
                JsonObject o = json("rcp");
                o.add("r", ids);
                reliable(number, f.keys.x(), o);
            }
            publish();
        });
    }

    /** Tells an online friend that this player is typing (at most every few seconds). */
    public void typing(long number) {
        run(() -> {
            SocialStore.Entry f = store.friends.get(number);
            if (f != null) {
                live(f, json("typ"));
            }
        });
    }

    /** Deletes a conversation from this computer. */
    public void clearChat(long number) {
        run(() -> {
            store.clearChat(number);
            chatChanged(number);
            publish();
        });
    }

    public void clearAllChats() {
        run(() -> {
            for (Long n : List.copyOf(store.chats.keySet())) {
                store.clearChat(n);
                chatChanged(n);
            }
            publish();
        });
    }

    public void clearRecents() {
        run(() -> {
            store.recents.clear();
            store.missed = 0;
            store.changed();
            publish();
        });
    }

    public void seenMissedCalls() {
        run(() -> {
            if (store.missed > 0) {
                store.missed = 0;
                store.changed();
                publish();
            }
        });
    }

    @Override
    public void close() {
        run(() -> {
            calls.hangUp();
            disconnect();
            saveNow();
        });
        exec.shutdown();
        try {
            exec.awaitTermination(3, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ------------------------------------------------------------------ connection

    private void idleText() {
        state = Friend.State.OFF;
        stateText = store.prefs.relay.isBlank() ? "Calls and messages need a relay address. Add one under Friends > Network" : "Not connected";
    }

    private void connect() {
        try {
            address = RelayAddress.parse(store.prefs.relay);
        } catch (IllegalArgumentException e) {
            idleText();
            if (!store.prefs.relay.isBlank()) {
                state = Friend.State.ERROR;
                stateText = e.getMessage();
            }
            publish();
            return;
        }
        state = Friend.State.CONNECTING;
        stateText = "Connecting to " + address.host();
        Transport t = transports.create();
        link = t;
        t.open(address, new Transport.Events() {
            @Override
            public void opened() {}

            @Override
            public void text(String m) {
                run(() -> {
                    if (link == t) {
                        onText(m);
                    }
                });
            }

            @Override
            public void binary(byte[] m) {
                run(() -> {
                    if (link == t) {
                        onEnvelope(m);
                    }
                });
            }

            @Override
            public void closed(String why) {
                run(() -> {
                    if (link == t) {
                        onClosed(why);
                    }
                });
            }
        });
        publish();
    }

    private void disconnect() {
        Transport t = link;
        if (t != null && ready) {
            for (SocialStore.Entry f : store.friends.values()) {
                live(f, json("bye"));
            }
        }
        link = null;
        if (t != null) {
            t.close();
        }
        reset();
        retryAt = 0;
        idleText();
    }

    private void reset() {
        ready = false;
        waitingOk.clear();
        lookups.values().forEach(l -> l.forEach(f -> f.complete(null)));
        lookups.clear();
        resent.clear();
        myPresence = "";
        for (SocialStore.Entry f : store.friends.values()) {
            f.sessions.clear();
            f.current = null;
            f.pending = null;
            f.online = false;
            f.typingUntil = 0;
        }
    }

    private void onClosed(String why) {
        link = null;
        boolean was = ready;
        reset();
        if (state != Friend.State.ERROR) {
            // Try again soon, then less and less often, never all at the same moment.
            failures = was ? 1 : failures + 1;
            long wait = Math.min(60_000, 1000L << Math.min(6, failures - 1));
            retryAt = System.currentTimeMillis() + wait + Crypto.RANDOM.nextInt(700);
            state = Friend.State.CONNECTING;
            stateText = why + ". Trying again";
        }
        publish();
    }

    private void onText(String s) {
        JsonObject o;
        try {
            o = JsonParser.parseString(s).getAsJsonObject();
        } catch (RuntimeException e) {
            return;
        }
        switch (Clean.line(o, "t", 16)) {
            case "hello" -> {
                try {
                    long time = Clean.number(o, "time");
                    clockOffset = time > 0 ? time - System.currentTimeMillis() : 0;
                    if (Math.abs(clockOffset) < 5000) {
                        clockOffset = 0;
                    }
                    JsonObject a = json("auth");
                    a.addProperty("ed", Crypto.hex(me.signing.pub()));
                    a.addProperty("x", Crypto.hex(me.agreement.pub()));
                    a.addProperty("xs", Crypto.hex(me.binding));
                    a.addProperty("sig", Crypto.hex(Crypto.sign(me.signing.secret(),
                            RelayProtocol.authMessage(Crypto.unhex(Clean.line(o, "nonce", 64)), address.host()))));
                    link.sendText(a.toString());
                } catch (GeneralSecurityException | IllegalArgumentException e) {
                    state = Friend.State.ERROR;
                    stateText = "This relay speaks another version of the network";
                    publish();
                }
            }
            case "ready" -> {
                ready = true;
                failures = 0;
                state = Friend.State.ONLINE;
                stateText = "Connected to " + address.host();
                lastPing = lastBeat = System.currentTimeMillis();
                for (SocialStore.Outgoing g : List.copyOf(store.outbox)) {
                    transmit(g);
                }
                for (SocialStore.Entry f : store.friends.values()) {
                    flush(f, false);
                }
                sendTag();
                if (store.prefs.sharePresence) {
                    greetFriends();
                }
                calls.reconnected();
                publish();
            }
            case "ok" -> {
                Runnable r = null;
                try {
                    r = waitingOk.remove(Long.parseUnsignedLong(Clean.line(o, "i", 16), 16));
                } catch (NumberFormatException ignored) {
                }
                if (r != null) {
                    r.run();
                }
            }
            case "who" -> {
                long n = Clean.number(o, "n");
                List<CompletableFuture<PeerKeys>> waiting = lookups.remove(n);
                if (waiting != null) {
                    PeerKeys k = null;
                    try {
                        k = o.has("ed") ? PeerKeys.verified(n, Crypto.unhex(o.get("ed").getAsString()), Crypto.unhex(o.get("x").getAsString()),
                                Crypto.unhex(o.get("xs").getAsString())) : null;
                    } catch (GeneralSecurityException | RuntimeException e) {
                        rejected++;
                    }
                    PeerKeys keys = k;
                    waiting.forEach(f -> f.complete(keys));
                }
            }
            case "found" -> {
                if (finding != null) {
                    Map<String, List<Long>> m = new HashMap<>();
                    for (JsonElement e : o.getAsJsonArray("m")) {
                        JsonArray p = e.getAsJsonArray();
                        m.computeIfAbsent(p.get(0).getAsString(), k -> new ArrayList<>()).add(p.get(1).getAsLong());
                    }
                    finding.complete(m);
                    finding = null;
                }
            }
            case "board" -> {
                CompletableFuture<JsonObject> f = boardWaiting.remove(Clean.number(o, "r"));
                if (f != null) {
                    f.complete(o);
                }
            }
            case "error" -> {
                String code = Clean.line(o, "c", 16);
                String text = Clean.line(o, "m", 120);
                if (code.equals("replaced") || code.equals("auth")) {
                    // Trying again by itself would only fight with the other game.
                    state = Friend.State.ERROR;
                    stateText = code.equals("replaced") ? "Your number is in use in another game" : text;
                    publish();
                } else if (code.equals("busy")) {
                    lookups.values().forEach(l -> l.forEach(f -> f.complete(null)));
                    lookups.clear();
                    listener.notice("Relay", text);
                }
            }
            default -> {
            }
        }
    }

    private void safeTick() {
        try {
            tick();
        } catch (RuntimeException e) {
            listener.notice("Aqua network", "Something went wrong: " + e);
        }
    }

    private void tick() {
        long now = System.currentTimeMillis();
        if (link == null && retryAt > 0 && now >= retryAt && store.prefs.online) {
            retryAt = 0;
            connect();
        }
        boolean changed = false;
        if (ready) {
            if (now - lastPing > 25_000 && link instanceof WebSocketTransport w) {
                lastPing = now;
                w.ping();
            }
            if (now - lastBeat > 25_000) {
                lastBeat = now;
                for (SocialStore.Entry f : store.friends.values()) {
                    if (f.current != null && store.prefs.sharePresence) {
                        live(f, presence());
                    }
                }
            }
            for (SocialStore.Entry f : store.friends.values()) {
                if (f.online && now - f.heard > 70_000) {
                    offline(f);
                    changed = true;
                }
                if (f.typingUntil > 0 && now > f.typingUntil) {
                    f.typingUntil = 0;
                    changed = true;
                }
            }
        }
        assemblies.values().removeIf(a -> now - a.started > 600_000);
        calls.tick();
        if (changed) {
            publish();
        }
        if (now - lastSave > 1000 && store.needsSave()) {
            saveNow();
        }
    }

    private long lastSave;

    private void saveNow() {
        lastSave = System.currentTimeMillis();
        try {
            store.save();
        } catch (IOException | GeneralSecurityException e) {
            listener.notice("Aqua network", "Could not save: " + e.getMessage());
        }
    }

    private void sendTag() {
        if (ready) {
            JsonObject o = json("tag");
            o.addProperty("h", store.prefs.findable ? myTag : "");
            link.sendText(o.toString());
        }
    }

    private CompletableFuture<PeerKeys> lookup(long number) {
        CompletableFuture<PeerKeys> f = new CompletableFuture<>();
        boolean first = !lookups.containsKey(number);
        lookups.computeIfAbsent(number, k -> new ArrayList<>()).add(f);
        if (first) {
            JsonObject o = json("who");
            o.addProperty("n", number);
            link.sendText(o.toString());
        }
        return f;
    }

    // ------------------------------------------------------------------ sealed messages (may wait in a mailbox)

    static JsonObject json(String kind) {
        JsonObject o = new JsonObject();
        o.addProperty(kind.equals("auth") || kind.equals("who") || kind.equals("tag") || kind.equals("find") ? "t" : "k", kind);
        return o;
    }

    private static byte[] prologue(long from, long to) {
        return ByteBuffer.allocate(PROLOGUE.length + 16).put(PROLOGUE).putLong(from).putLong(to).array();
    }

    private static byte[] pack(JsonObject o, byte @Nullable [] data) {
        byte[] j = o.toString().getBytes(StandardCharsets.UTF_8);
        ByteBuffer b = ByteBuffer.allocate(2 + j.length + (data == null ? 0 : data.length)).putShort((short) j.length).put(j);
        if (data != null) {
            b.put(data);
        }
        return b.array();
    }

    private static JsonObject head(byte[] packed) {
        int n = ByteBuffer.wrap(packed).getShort() & 0xFFFF;
        return JsonParser.parseString(new String(packed, 2, n, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static byte[] tail(byte[] packed) {
        int n = ByteBuffer.wrap(packed).getShort() & 0xFFFF;
        return Arrays.copyOfRange(packed, 2 + n, packed.length);
    }

    /** Seals and sends now; {@code ok} runs when the relay has it. */
    private void sealed(long to, byte[] key, JsonObject o, byte @Nullable [] data, @Nullable Runnable ok) {
        if (!ready) {
            return;
        }
        o.addProperty("time", now());
        try {
            byte[] box = Noise.sealX(prologue(me.number, to), me.agreement, key, pack(o, data));
            long id = Crypto.RANDOM.nextLong();
            if (ok != null) {
                waitingOk.put(id, ok);
            }
            link.sendBinary(ByteBuffer.allocate(18 + box.length).put(RelayProtocol.STORED).putLong(to).putLong(id).put(SEALED).put(box).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A control message that is kept until a relay has taken it. */
    void reliable(long to, byte[] key, JsonObject o) {
        SocialStore.Outgoing g = new SocialStore.Outgoing(to, key, o.toString());
        if (store.outbox.size() < 300) {
            store.outbox.add(g);
            store.changed();
        }
        if (ready) {
            transmit(g);
        }
    }

    private void transmit(SocialStore.Outgoing g) {
        sealed(g.to(), g.key(), JsonParser.parseString(g.json()).getAsJsonObject(), null, () -> {
            store.outbox.remove(g);
            store.changed();
        });
    }

    private JsonObject introduce(String kind) {
        JsonObject o = json(kind);
        o.addProperty("name", account.name());
        if (account.uuid() != null) {
            o.addProperty("uuid", account.uuid().toString());
        }
        return o;
    }

    private void onEnvelope(byte[] m) {
        if (m.length < 10) {
            return;
        }
        ByteBuffer b = ByteBuffer.wrap(m);
        b.get();
        long from = b.getLong();
        byte type = b.get();
        byte[] body = Arrays.copyOfRange(m, 10, m.length);
        if (store.blocked.contains(from) || from == me.number) {
            rejected++;
            return;
        }
        try {
            if (type == SEALED) {
                onSealed(from, body);
                return;
            }
            SocialStore.Entry f = store.friends.get(from);
            if (f == null) {
                rejected++;
                return;
            }
            switch (type) {
                case HELLO -> onHello(f, body);
                case ANSWER -> onAnswer(f, body);
                case DATA -> onData(f, body);
                default -> rejected++;
            }
        } catch (GeneralSecurityException | RuntimeException e) {
            // Changed on the way, repeated, or simply broken: it is dropped and nothing else happens.
            rejected++;
        }
    }

    private void onSealed(long from, byte[] body) throws GeneralSecurityException {
        String mark = Crypto.hex(Arrays.copyOf(Crypto.sha256(body), 12));
        if (store.seen.containsKey(mark)) {
            throw new GeneralSecurityException("Repeated");
        }
        Noise.Opened x = Noise.openX(prologue(from, me.number), me.agreement, body);
        JsonObject o = head(x.payload());
        long time = Clean.number(o, "time");
        long now = now();
        if (time < now - OPEN_WINDOW || time > now + 3600_000) {
            throw new GeneralSecurityException("Too old");
        }
        store.seen.put(mark, now);
        store.seen.entrySet().removeIf(e -> e.getValue() < now - OPEN_WINDOW - 3600_000);
        store.changed();
        String kind = Clean.line(o, "k", 8);
        SocialStore.Entry f = store.friends.get(from);
        if (f == null) {
            stranger(from, x.sender(), kind, o);
            return;
        }
        if (!MessageDigest.isEqual(x.sender(), f.keys.x())) {
            throw new GeneralSecurityException("Wrong sender key");
        }
        switch (kind) {
            case "msg", "stk", "img" -> receive(f, kind, o, x.payload(), time);
            case "rcp" -> receipts(f, o);
            case "rem" -> {
                calls.lost(from, "Call ended");
                String name = f.name;
                drop(f);
                listener.notice(name, "removed you from their friends");
            }
            case "req" -> {
                // They lost their list (or never got the answer): they are still welcome.
                reliable(from, f.keys.x(), introduce("acc"));
            }
            case "missed" -> calls.missed(f, Clean.id(o, "id"), Clean.flag(o, "v"), time);
            default -> {
            }
        }
    }

    private void stranger(long from, byte[] sender, String kind, JsonObject o) throws GeneralSecurityException {
        SocialStore.Ask asked = store.sent.get(from);
        if (kind.equals("rem")) {
            store.requests.remove(from);
            publish();
            return;
        }
        if (kind.equals("acc") && asked != null && MessageDigest.isEqual(sender, asked.keys().x())) {
            listener.accepted(befriend(from, asked.keys(), Clean.name(o), Clean.uuid(o)));
            return;
        }
        if (!kind.equals("req") || store.requests.size() >= MAX_REQUESTS && !store.requests.containsKey(from)) {
            rejected++;
            return;
        }
        PeerKeys keys = PeerKeys.verified(from, Crypto.unhex(o.get("ed").getAsString()), sender, Crypto.unhex(o.get("xs").getAsString()));
        if (asked != null) {
            // Both asked: that is a yes from both.
            befriend(from, keys, Clean.name(o), Clean.uuid(o));
            reliable(from, keys.x(), introduce("acc"));
            return;
        }
        boolean fresh = !store.requests.containsKey(from);
        store.requests.put(from, new SocialStore.Ask(keys, Clean.name(o), Clean.uuid(o), System.currentTimeMillis()));
        store.changed();
        publish();
        if (fresh) {
            listener.request(new Friend.Request(from, Clean.name(o), Clean.uuid(o), System.currentTimeMillis()));
        }
    }

    private void acceptNow(long number) {
        SocialStore.Ask a = store.requests.get(number);
        if (a != null && store.friends.size() < MAX_FRIENDS) {
            befriend(number, a.keys(), a.name(), a.uuid());
            reliable(number, a.keys().x(), introduce("acc"));
        }
    }

    private Friend befriend(long number, PeerKeys keys, String name, @Nullable UUID uuid) {
        store.requests.remove(number);
        store.sent.remove(number);
        SocialStore.Entry f = new SocialStore.Entry();
        f.number = number;
        f.keys = keys;
        f.name = name;
        f.uuid = uuid;
        f.added = System.currentTimeMillis();
        code(f);
        store.friends.put(number, f);
        store.chats.computeIfAbsent(number, store::loadChat);
        chatViews.put(number, List.copyOf(store.chats.get(number)));
        store.changed();
        if (ready && store.prefs.sharePresence) {
            hello(f, "p");
        }
        publish();
        return view(f);
    }

    private void drop(SocialStore.Entry f) {
        store.friends.remove(f.number);
        store.clearChat(f.number);
        chatViews.remove(f.number);
        store.changed();
        publish();
    }

    private void code(SocialStore.Entry f) {
        f.safetyCode = Crypto.safetyCode(me.signing.pub(), me.agreement.pub(), f.keys.ed(), f.keys.x());
    }

    // ------------------------------------------------------------------ chat

    private void chatChanged(long number) {
        store.chatChanged(number);
        List<ChatMessage> l = store.chats.get(number);
        chatViews.put(number, l == null ? List.of() : List.copyOf(l));
    }

    private static String newId() {
        return Crypto.hex(Crypto.random(8));
    }

    private void post(long number, ChatMessage.Kind kind, String text, byte @Nullable [] jpeg, int w, int h) {
        SocialStore.Entry f = store.friends.get(number);
        if (f == null) {
            return;
        }
        ChatMessage m = new ChatMessage(newId(), true, now(), kind, text, ChatMessage.State.WAITING, w, h);
        if (jpeg != null) {
            try {
                store.savePicture(m.id(), jpeg);
            } catch (IOException | GeneralSecurityException e) {
                listener.notice("Messages", "Could not save the picture");
                return;
            }
        }
        store.add(number, m);
        chatChanged(number);
        deliver(f, m);
        publish();
    }

    private void deliver(SocialStore.Entry f, ChatMessage m) {
        if (!ready) {
            return;
        }
        Runnable ok = () -> progress(f.number, m.id(), ChatMessage.State.SENT);
        switch (m.kind()) {
            case TEXT, STICKER -> {
                JsonObject o = json(m.kind() == ChatMessage.Kind.TEXT ? "msg" : "stk");
                o.addProperty("id", m.id());
                o.addProperty("x", m.text());
                o.addProperty("at", m.time());
                sealed(f.number, f.keys.x(), o, null, ok);
            }
            case IMAGE -> {
                byte[] jpeg = store.readPicture(m.id());
                if (jpeg == null) {
                    return;
                }
                int n = (jpeg.length + PICTURE_PART - 1) / PICTURE_PART;
                int[] left = {n};
                for (int i = 0; i < n; i++) {
                    JsonObject o = json("img");
                    o.addProperty("id", m.id());
                    o.addProperty("at", m.time());
                    o.addProperty("i", i);
                    o.addProperty("n", n);
                    o.addProperty("w", m.width());
                    o.addProperty("h", m.height());
                    sealed(f.number, f.keys.x(), o, Arrays.copyOfRange(jpeg, i * PICTURE_PART, Math.min(jpeg.length, (i + 1) * PICTURE_PART)), () -> {
                        if (--left[0] == 0) {
                            ok.run();
                        }
                    });
                }
            }
            default -> {
            }
        }
    }

    /** Sends what the relay has not taken yet, and what an online friend still has not received. */
    private void flush(SocialStore.Entry f, boolean undelivered) {
        for (ChatMessage m : List.copyOf(store.chats.getOrDefault(f.number, List.of()))) {
            if (m.mine() && (m.state() == ChatMessage.State.WAITING
                    || undelivered && m.state() == ChatMessage.State.SENT && now() - m.time() > 15_000)) {
                deliver(f, m);
            }
        }
    }

    private void progress(long number, String id, ChatMessage.State to) {
        List<ChatMessage> l = store.chats.get(number);
        if (l == null) {
            return;
        }
        for (int i = l.size() - 1; i >= 0; i--) {
            ChatMessage m = l.get(i);
            if (m.mine() && m.id().equals(id)) {
                if (to.ordinal() > m.state().ordinal()) {
                    l.set(i, m.with(to));
                    chatChanged(number);
                    publish();
                }
                return;
            }
        }
    }

    private void receipts(SocialStore.Entry f, JsonObject o) {
        for (String k : new String[]{"d", "r"}) {
            if (o.has(k)) {
                for (JsonElement e : o.getAsJsonArray(k)) {
                    progress(f.number, e.getAsString(), k.equals("d") ? ChatMessage.State.DELIVERED : ChatMessage.State.READ);
                }
            }
        }
    }

    private void receive(SocialStore.Entry f, String kind, JsonObject o, byte[] packed, long time) {
        String id = Clean.id(o, "id");
        if (id.isEmpty()) {
            return;
        }
        List<ChatMessage> l = store.chats.computeIfAbsent(f.number, k -> new ArrayList<>());
        boolean known = l.stream().anyMatch(m -> m.id().equals(id));
        if (!known) {
            long at = Math.min(time, Math.max(time - OPEN_WINDOW, Clean.number(o, "at")));
            ChatMessage m;
            switch (kind) {
                case "msg" -> {
                    String text = Clean.text(o, "x", MAX_TEXT).strip();
                    if (text.isEmpty()) {
                        return;
                    }
                    m = new ChatMessage(id, false, at, ChatMessage.Kind.TEXT, text, ChatMessage.State.DELIVERED, 0, 0);
                }
                case "stk" -> m = new ChatMessage(id, false, at, ChatMessage.Kind.STICKER, Clean.line(o, "x", 24), ChatMessage.State.DELIVERED, 0, 0);
                default -> {
                    byte[] jpeg = assemble(f, id, o, packed);
                    if (jpeg == null) {
                        return;
                    }
                    try {
                        store.savePicture(id, jpeg);
                    } catch (IOException | GeneralSecurityException e) {
                        return;
                    }
                    m = new ChatMessage(id, false, at, ChatMessage.Kind.IMAGE, "", ChatMessage.State.DELIVERED,
                            (int) Math.max(1, Math.min(4096, Clean.number(o, "w"))), (int) Math.max(1, Math.min(4096, Clean.number(o, "h"))));
                }
            }
            store.add(f.number, m);
            chatChanged(f.number);
            f.typingUntil = 0;
            publish();
            listener.message(view(f), m);
        }
        JsonObject r = json("rcp");
        JsonArray a = new JsonArray();
        a.add(id);
        r.add("d", a);
        reliable(f.number, f.keys.x(), r);
    }

    private byte @Nullable [] assemble(SocialStore.Entry f, String id, JsonObject o, byte[] packed) {
        int n = (int) Clean.number(o, "n");
        int i = (int) Clean.number(o, "i");
        byte[] part = tail(packed);
        if (n < 1 || n > MAX_PICTURE / PICTURE_PART + 1 || i < 0 || i >= n || part.length > PICTURE_PART) {
            return null;
        }
        String key = f.number + "/" + id;
        if (!assemblies.containsKey(key) && assemblies.keySet().stream().filter(k -> k.startsWith(f.number + "/")).count() >= 4) {
            return null;
        }
        Assembly a = assemblies.computeIfAbsent(key, k -> new Assembly(n, (int) Clean.number(o, "w"), (int) Clean.number(o, "h"), System.currentTimeMillis()));
        if (a.parts.length != n) {
            return null;
        }
        a.parts[i] = part;
        for (byte[] p : a.parts) {
            if (p == null) {
                return null;
            }
        }
        assemblies.remove(key);
        byte[] all = Crypto.concat(a.parts);
        return all.length > 4 && (all[0] & 255) == 0xFF && (all[1] & 255) == 0xD8 ? all : null;
    }

    // ------------------------------------------------------------------ live sessions

    private void greetFriends() {
        for (SocialStore.Entry f : store.friends.values()) {
            hello(f, "p");
        }
    }

    /** Starts a session: {@code why} is "p" (presence) or "c" (a call). */
    void hello(SocialStore.Entry f, String why) {
        if (!ready) {
            return;
        }
        try {
            f.pending = new Noise.KK(true, prologue(me.number, f.number), me.agreement, f.keys.x());
            f.pendingId = Crypto.RANDOM.nextInt();
            JsonObject o = json(why);
            o.addProperty("time", now());
            envelope(f.number, HELLO, Crypto.concat(ByteBuffer.allocate(4).putInt(f.pendingId).array(), f.pending.first(o.toString().getBytes(StandardCharsets.UTF_8))));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private void envelope(long to, byte type, byte[] body) {
        link.sendBinary(ByteBuffer.allocate(10 + body.length).put(RelayProtocol.LIVE).putLong(to).put(type).put(body).array());
    }

    private void onHello(SocialStore.Entry f, byte[] m) throws GeneralSecurityException {
        Noise.KK kk = new Noise.KK(false, prologue(f.number, me.number), me.agreement, f.keys.x());
        JsonObject o = JsonParser.parseString(new String(kk.readFirst(Arrays.copyOfRange(m, 4, m.length)), StandardCharsets.UTF_8)).getAsJsonObject();
        long time = Clean.number(o, "time");
        if (Math.abs(now() - time) > 120_000 || time <= f.lastHandshake) {
            throw new GeneralSecurityException("Repeated handshake");
        }
        f.lastHandshake = time;
        boolean call = Clean.line(o, "k", 2).equals("c");
        if (!call && !store.prefs.sharePresence) {
            // They would learn that this player is online.
            return;
        }
        int id = ByteBuffer.wrap(m).getInt();
        byte[] answer = kk.second(new byte[0]);
        f.sessions.removeIf(s -> !s.confirmed);
        f.sessions.add(new Session(id, kk.keys(), System.currentTimeMillis()));
        trim(f);
        envelope(f.number, ANSWER, Crypto.concat(ByteBuffer.allocate(4).putInt(id).array(), answer));
    }

    private void onAnswer(SocialStore.Entry f, byte[] m) throws GeneralSecurityException {
        if (f.pending == null || ByteBuffer.wrap(m).getInt() != f.pendingId) {
            throw new GeneralSecurityException("No such handshake");
        }
        f.pending.readSecond(Arrays.copyOfRange(m, 4, m.length));
        Session s = new Session(f.pendingId, f.pending.keys(), System.currentTimeMillis());
        s.confirmed = true;
        f.pending = null;
        f.sessions.add(s);
        trim(f);
        f.current = s;
        // The first message also proves to the other side that this is no replay.
        live(f, presence());
        opened(f);
    }

    private static void trim(SocialStore.Entry f) {
        while (f.sessions.size() > 4) {
            Session s = f.sessions.remove(0);
            if (f.current == s) {
                f.current = f.sessions.getLast();
            }
        }
    }

    private void onData(SocialStore.Entry f, byte[] m) throws GeneralSecurityException {
        int id = ByteBuffer.wrap(m).getInt();
        for (Session s : f.sessions) {
            if (s.id == id) {
                boolean first = !s.confirmed;
                byte[] p = s.open(m);
                f.heard = System.currentTimeMillis();
                if (first) {
                    f.current = s;
                    live(f, presence());
                    opened(f);
                }
                onLive(f, p);
                return;
            }
        }
        throw new GeneralSecurityException("No such session");
    }

    private void opened(SocialStore.Entry f) {
        f.heard = System.currentTimeMillis();
        if (resent.merge(f.number, 1, Integer::sum) == 1) {
            flush(f, true);
        }
        challenge(f);
        calls.sessionOpen(f);
    }

    /** Sends a control message on the live session; false if there is none. */
    boolean live(SocialStore.Entry f, JsonObject o) {
        return live(f, JSON, o.toString().getBytes(StandardCharsets.UTF_8));
    }

    boolean live(SocialStore.Entry f, byte kind, byte[] data) {
        if (!ready || f.current == null) {
            return false;
        }
        try {
            envelope(f.number, DATA, f.current.seal(Crypto.concat(new byte[]{kind}, data)));
            return true;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private void onLive(SocialStore.Entry f, byte[] p) {
        if (p.length == 0) {
            return;
        }
        if (p[0] != JSON) {
            calls.media(f, p[0], Arrays.copyOfRange(p, 1, p.length));
            return;
        }
        JsonObject o = JsonParser.parseString(new String(p, 1, p.length - 1, StandardCharsets.UTF_8)).getAsJsonObject();
        String k = Clean.line(o, "k", 8);
        switch (k) {
            case "pres" -> presence(f, o);
            case "typ" -> {
                f.typingUntil = System.currentTimeMillis() + 5000;
                publish();
            }
            case "bye" -> {
                f.sessions.clear();
                f.current = null;
                offline(f);
                publish();
            }
            case "vq" -> prove(f, o);
            case "va" -> proven(f, o);
            default -> calls.control(f, k, o);
        }
    }

    // ------------------------------------------------------------------ presence

    private JsonObject presence() {
        Prefs p = store.prefs;
        JsonObject o = introduce("pres");
        o.addProperty("on", p.sharePresence);
        if (p.sharePresence) {
            o.addProperty("st", myStatus);
            if (p.shareServer && myServer != null) {
                o.addProperty("sv", myServer);
            }
            if (p.shareServer && p.allowJoin && myAddress != null) {
                o.addProperty("ad", myAddress);
            }
        }
        return o;
    }

    private void tellPresence() {
        String p = presence().toString();
        if (!ready || p.equals(myPresence)) {
            return;
        }
        myPresence = p;
        for (SocialStore.Entry f : store.friends.values()) {
            live(f, presence());
        }
    }

    private void presence(SocialStore.Entry f, JsonObject o) {
        boolean on = Clean.flag(o, "on");
        boolean was = f.online;
        f.online = on && store.prefs.sharePresence;
        f.status = on ? Clean.line(o, "st", 40) : "";
        f.server = on && o.has("sv") ? Clean.line(o, "sv", 64) : null;
        f.address = on ? Clean.address(o, "ad") : null;
        f.lastSeen = System.currentTimeMillis();
        String name = Clean.name(o);
        UUID uuid = Clean.uuid(o);
        if (!name.equals("Player") && (!name.equals(f.name) || uuid != null && !uuid.equals(f.uuid))) {
            // Another account or a new name: it has to be proven again.
            f.name = name;
            f.uuid = uuid;
            f.verified = false;
            f.challenged = 0;
            challenge(f);
        }
        if (was != f.online) {
            store.changed();
        }
        publish();
    }

    private void offline(SocialStore.Entry f) {
        f.online = false;
        f.status = "";
        f.server = null;
        f.address = null;
        f.typingUntil = 0;
        store.changed();
    }

    // ------------------------------------------------------------------ account proof

    /**
     * What both sides give to Mojang's session service. It mixes both players' keys and a random part
     * from each, so a friend can never make this client "join" a real server's login in their place.
     */
    public static String proofId(byte[] prover, byte[] verifier, String fromVerifier, String fromProver) {
        byte[] h = Crypto.sha256(("aqua-name-proof-v1\n" + Crypto.hex(prover) + "\n" + Crypto.hex(verifier) + "\n" + fromVerifier + "\n" + fromProver)
                .getBytes(StandardCharsets.UTF_8));
        return new java.math.BigInteger(Arrays.copyOf(h, 20)).toString(16);
    }

    private void challenge(SocialStore.Entry f) {
        long now = System.currentTimeMillis();
        if (f.current == null || f.verified && now - f.verifiedAt < 30L * 24 * 3600_000 || now - f.challenged < 120_000) {
            return;
        }
        f.challenged = now;
        String n = Crypto.hex(Crypto.random(16));
        challenges.put(n, f.number + "");
        JsonObject o = json("vq");
        o.addProperty("n", n);
        live(f, o);
    }

    private void prove(SocialStore.Entry f, JsonObject o) {
        String n = Clean.line(o, "n", 32);
        long now = System.currentTimeMillis();
        if (!store.prefs.proveName || !n.matches("[0-9a-f]{32}") || now - accountProofs < 8000) {
            return;
        }
        accountProofs = now;
        String mine = Crypto.hex(Crypto.random(16));
        String id = proofId(me.signing.pub(), f.keys.ed(), n, mine);
        String name = account.name();
        Thread.ofVirtual().start(() -> {
            boolean ok = account.join(id);
            run(() -> {
                if (ok) {
                    JsonObject a = json("va");
                    a.addProperty("n", n);
                    a.addProperty("p", mine);
                    a.addProperty("name", name);
                    live(f, a);
                }
            });
        });
    }

    private void proven(SocialStore.Entry f, JsonObject o) {
        String n = Clean.line(o, "n", 32);
        String p = Clean.line(o, "p", 32);
        String name = Clean.name(o);
        if (!(f.number + "").equals(challenges.remove(n)) || !p.matches("[0-9a-f]{32}")) {
            return;
        }
        String id = proofId(f.keys.ed(), me.signing.pub(), n, p);
        Thread.ofVirtual().start(() -> {
            Proven who = account.joined(name, id);
            run(() -> {
                if (who != null && store.friends.get(f.number) == f) {
                    f.name = who.name();
                    f.uuid = who.uuid();
                    f.verified = true;
                    f.verifiedAt = System.currentTimeMillis();
                    store.changed();
                    publish();
                }
            });
        });
    }

    // ------------------------------------------------------------------ for Calls

    SocialStore store() {
        return store;
    }

    boolean ready() {
        return ready;
    }

    void callNote(SocialStore.Entry f, boolean mine, String text) {
        store.add(f.number, new ChatMessage(newId(), mine, now(), ChatMessage.Kind.CALL, text, ChatMessage.State.READ, 0, 0));
        chatChanged(f.number);
    }

    Friend view(SocialStore.Entry f) {
        return new Friend(f.number, f.name, f.uuid, f.verified, f.compared, f.muted, f.added, f.online, f.lastSeen, f.status, f.server, f.address,
                f.typingUntil > System.currentTimeMillis(), f.safetyCode);
    }

    void publish() {
        List<Friend> fs = new ArrayList<>();
        for (SocialStore.Entry f : store.friends.values()) {
            fs.add(view(f));
        }
        fs.sort((a, b) -> a.online() != b.online() ? (a.online() ? -1 : 1) : a.name().compareToIgnoreCase(b.name()));
        List<Friend.Request> rs = new ArrayList<>();
        store.requests.forEach((n, a) -> rs.add(new Friend.Request(n, a.name(), a.uuid(), a.time())));
        List<Friend.Sent> ss = new ArrayList<>();
        store.sent.forEach((n, a) -> ss.add(new Friend.Sent(n, a.name(), a.time())));
        snapshot = new Friend.Snapshot(state, stateText, List.copyOf(fs), List.copyOf(rs), List.copyOf(ss), List.copyOf(store.blocked),
                List.copyOf(store.recents), store.missed);
        listener.changed();
    }
}
