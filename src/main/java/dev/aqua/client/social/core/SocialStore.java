package dev.aqua.client.social.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * What the network keeps on this computer, in {@code config/aqua/social/}: the friends list and
 * preferences as JSON, conversations and pictures encrypted with a key made from the identity.
 * Used from the network thread only.
 */
final class SocialStore {
    static final int MAX_MESSAGES = 500;
    private static final int MAX_IMAGES = 60;

    static final class Entry {
        long number;
        PeerKeys keys;
        String name = "Player";
        @Nullable UUID uuid;
        boolean verified;
        long verifiedAt;
        boolean compared;
        boolean muted;
        long added;
        long lastSeen;
        // ---- live, not stored
        boolean online;
        long heard;
        String status = "";
        @Nullable String server;
        @Nullable String address;
        long typingUntil;
        long lastHandshake;
        String safetyCode = "";
        long challenged;
        final List<Session> sessions = new ArrayList<>();
        @Nullable Session current;
        @Nullable Noise.KK pending;
        int pendingId;
    }

    /** A control message that must reach the relay even if we are offline now. */
    record Outgoing(long to, byte[] key, String json) {}

    record Ask(PeerKeys keys, String name, @Nullable UUID uuid, long time) {}

    final Path dir;
    private final byte[] fileKey;
    final Prefs prefs = new Prefs();
    final Map<Long, Entry> friends = new LinkedHashMap<>();
    final Map<Long, Ask> requests = new LinkedHashMap<>();
    final Map<Long, Ask> sent = new LinkedHashMap<>();
    final Set<Long> blocked = new LinkedHashSet<>();
    final ArrayDeque<Friend.Recent> recents = new ArrayDeque<>();
    int missed;
    final List<Outgoing> outbox = new ArrayList<>();
    /** Envelopes already opened (hash of the throw-away key) and when, to refuse repeats. */
    final LinkedHashMap<String, Long> seen = new LinkedHashMap<>();
    final Map<Long, List<ChatMessage>> chats = new HashMap<>();
    private final Set<Long> dirtyChats = new LinkedHashSet<>();
    private boolean dirty;

    SocialStore(Path dir, Identity id) throws GeneralSecurityException, IOException {
        this.dir = dir;
        this.fileKey = Crypto.derive(Crypto.concat(id.signing.secret(), id.agreement.secret()), "aqua-local-history-v1");
        Files.createDirectories(dir.resolve("chats"));
        Files.createDirectories(dir.resolve("pictures"));
        load();
    }

    static void writeAtomic(Path file, byte[] data) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.write(tmp, data);
        try {
            Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    void changed() {
        dirty = true;
    }

    void chatChanged(long number) {
        dirtyChats.add(number);
    }

    boolean needsSave() {
        return dirty || !dirtyChats.isEmpty();
    }

    // ------------------------------------------------------------------ friends, preferences

    private Path main() {
        return dir.resolve("social.json");
    }

    private void load() throws IOException {
        if (!Files.exists(main())) {
            return;
        }
        JsonObject o;
        try {
            o = JsonParser.parseString(Files.readString(main())).getAsJsonObject();
        } catch (RuntimeException e) {
            Files.move(main(), main().resolveSibling("social.damaged-" + System.currentTimeMillis() + ".json"));
            return;
        }
        if (o.has("prefs")) {
            prefs.read(o.getAsJsonObject("prefs"));
        }
        for (JsonElement e : array(o, "friends")) {
            try {
                JsonObject f = e.getAsJsonObject();
                Entry x = new Entry();
                x.number = f.get("number").getAsLong();
                x.keys = keys(f);
                x.name = f.get("name").getAsString();
                x.uuid = f.has("uuid") ? UUID.fromString(f.get("uuid").getAsString()) : null;
                x.verified = flag(f, "verified");
                x.verifiedAt = time(f, "verifiedAt");
                x.compared = flag(f, "compared");
                x.muted = flag(f, "muted");
                x.added = time(f, "added");
                x.lastSeen = time(f, "lastSeen");
                friends.put(x.number, x);
                chats.put(x.number, loadChat(x.number));
            } catch (RuntimeException ignored) {
                // One unreadable entry does not cost the others.
            }
        }
        loadAsks(o, "requests", requests);
        loadAsks(o, "sent", sent);
        for (JsonElement e : array(o, "blocked")) {
            blocked.add(e.getAsLong());
        }
        for (JsonElement e : array(o, "recents")) {
            JsonObject r = e.getAsJsonObject();
            recents.addLast(new Friend.Recent(r.get("number").getAsLong(), r.get("name").getAsString(), flag(r, "outgoing"), flag(r, "video"),
                    flag(r, "missed"), time(r, "time"), (int) time(r, "seconds")));
        }
        missed = (int) time(o, "missed");
        for (JsonElement e : array(o, "outbox")) {
            JsonObject r = e.getAsJsonObject();
            outbox.add(new Outgoing(r.get("to").getAsLong(), Crypto.unhex(r.get("key").getAsString()), r.get("json").getAsString()));
        }
        if (o.has("seen")) {
            for (Map.Entry<String, JsonElement> e : o.getAsJsonObject("seen").entrySet()) {
                seen.put(e.getKey(), e.getValue().getAsLong());
            }
        }
    }

    private static JsonArray array(JsonObject o, String k) {
        return o.has(k) && o.get(k).isJsonArray() ? o.getAsJsonArray(k) : new JsonArray();
    }

    private static boolean flag(JsonObject o, String k) {
        return o.has(k) && o.get(k).getAsBoolean();
    }

    private static long time(JsonObject o, String k) {
        return o.has(k) ? o.get(k).getAsLong() : 0;
    }

    private static PeerKeys keys(JsonObject o) {
        return new PeerKeys(Crypto.unhex(o.get("ed").getAsString()), Crypto.unhex(o.get("x").getAsString()));
    }

    private static void loadAsks(JsonObject o, String k, Map<Long, Ask> into) {
        for (JsonElement e : array(o, k)) {
            JsonObject f = e.getAsJsonObject();
            into.put(f.get("number").getAsLong(), new Ask(keys(f), f.get("name").getAsString(),
                    f.has("uuid") ? UUID.fromString(f.get("uuid").getAsString()) : null, time(f, "time")));
        }
    }

    private static JsonObject keysJson(long number, PeerKeys k, String name, @Nullable UUID uuid) {
        JsonObject f = new JsonObject();
        f.addProperty("number", number);
        f.addProperty("ed", Crypto.hex(k.ed()));
        f.addProperty("x", Crypto.hex(k.x()));
        f.addProperty("name", name);
        if (uuid != null) {
            f.addProperty("uuid", uuid.toString());
        }
        return f;
    }

    private static JsonArray asks(Map<Long, Ask> m) {
        JsonArray a = new JsonArray();
        m.forEach((n, r) -> {
            JsonObject f = keysJson(n, r.keys, r.name, r.uuid);
            f.addProperty("time", r.time);
            a.add(f);
        });
        return a;
    }

    void save() throws IOException, GeneralSecurityException {
        if (dirty) {
            dirty = false;
            JsonObject o = new JsonObject();
            o.addProperty("version", 1);
            o.add("prefs", prefs.toJson());
            JsonArray fs = new JsonArray();
            for (Entry x : friends.values()) {
                JsonObject f = keysJson(x.number, x.keys, x.name, x.uuid);
                f.addProperty("verified", x.verified);
                f.addProperty("verifiedAt", x.verifiedAt);
                f.addProperty("compared", x.compared);
                f.addProperty("muted", x.muted);
                f.addProperty("added", x.added);
                f.addProperty("lastSeen", x.lastSeen);
                fs.add(f);
            }
            o.add("friends", fs);
            o.add("requests", asks(requests));
            o.add("sent", asks(sent));
            JsonArray b = new JsonArray();
            blocked.forEach(b::add);
            o.add("blocked", b);
            JsonArray rs = new JsonArray();
            for (Friend.Recent r : recents) {
                JsonObject j = new JsonObject();
                j.addProperty("number", r.number());
                j.addProperty("name", r.name());
                j.addProperty("outgoing", r.outgoing());
                j.addProperty("video", r.video());
                j.addProperty("missed", r.missed());
                j.addProperty("time", r.time());
                j.addProperty("seconds", r.seconds());
                rs.add(j);
            }
            o.add("recents", rs);
            o.addProperty("missed", missed);
            JsonArray out = new JsonArray();
            for (Outgoing g : outbox) {
                JsonObject j = new JsonObject();
                j.addProperty("to", g.to);
                j.addProperty("key", Crypto.hex(g.key));
                j.addProperty("json", g.json);
                out.add(j);
            }
            o.add("outbox", out);
            JsonObject s = new JsonObject();
            seen.forEach(s::addProperty);
            o.add("seen", s);
            writeAtomic(main(), o.toString().getBytes(StandardCharsets.UTF_8));
        }
        for (Long n : List.copyOf(dirtyChats)) {
            dirtyChats.remove(n);
            saveChat(n);
        }
    }

    // ------------------------------------------------------------------ conversations

    private Path chat(long number) {
        return dir.resolve("chats").resolve(number + ".aqc");
    }

    List<ChatMessage> loadChat(long number) {
        List<ChatMessage> l = new ArrayList<>();
        try {
            if (!Files.exists(chat(number))) {
                return l;
            }
            byte[] plain = Crypto.openFile(fileKey, ("chat " + number).getBytes(StandardCharsets.UTF_8), Files.readAllBytes(chat(number)));
            for (JsonElement e : JsonParser.parseString(new String(plain, StandardCharsets.UTF_8)).getAsJsonArray()) {
                JsonObject m = e.getAsJsonObject();
                l.add(new ChatMessage(m.get("id").getAsString(), flag(m, "mine"), time(m, "time"), ChatMessage.Kind.valueOf(m.get("kind").getAsString()),
                        m.get("text").getAsString(), ChatMessage.State.valueOf(m.get("state").getAsString()), (int) time(m, "w"), (int) time(m, "h")));
            }
        } catch (IOException | GeneralSecurityException | RuntimeException e) {
            try {
                Files.move(chat(number), chat(number).resolveSibling(number + ".damaged"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
            }
        }
        return l;
    }

    private void saveChat(long number) throws IOException, GeneralSecurityException {
        List<ChatMessage> l = chats.get(number);
        if (l == null || l.isEmpty()) {
            Files.deleteIfExists(chat(number));
            return;
        }
        JsonArray a = new JsonArray();
        for (ChatMessage m : l) {
            JsonObject o = new JsonObject();
            o.addProperty("id", m.id());
            o.addProperty("mine", m.mine());
            o.addProperty("time", m.time());
            o.addProperty("kind", m.kind().name());
            o.addProperty("text", m.text());
            o.addProperty("state", m.state().name());
            if (m.width() > 0) {
                o.addProperty("w", m.width());
                o.addProperty("h", m.height());
            }
            a.add(o);
        }
        writeAtomic(chat(number), Crypto.sealFile(fileKey, ("chat " + number).getBytes(StandardCharsets.UTF_8), a.toString().getBytes(StandardCharsets.UTF_8)));
    }

    /** Adds a message in time order and keeps the conversation to a sensible length. */
    void add(long number, ChatMessage m) {
        List<ChatMessage> l = chats.computeIfAbsent(number, k -> new ArrayList<>());
        l.add(m);
        int images = 0;
        for (int i = l.size() - 1; i >= 0; i--) {
            if (l.get(i).kind() == ChatMessage.Kind.IMAGE && ++images > MAX_IMAGES) {
                deletePicture(l.remove(i).id());
            }
        }
        while (l.size() > MAX_MESSAGES) {
            ChatMessage old = l.remove(0);
            if (old.kind() == ChatMessage.Kind.IMAGE) {
                deletePicture(old.id());
            }
        }
        chatChanged(number);
    }

    void clearChat(long number) {
        List<ChatMessage> l = chats.get(number);
        if (l != null) {
            for (ChatMessage m : l) {
                if (m.kind() == ChatMessage.Kind.IMAGE) {
                    deletePicture(m.id());
                }
            }
            l.clear();
        }
        chatChanged(number);
    }

    // ------------------------------------------------------------------ pictures

    private Path picture(String id) {
        return dir.resolve("pictures").resolve(id + ".aqp");
    }

    void savePicture(String id, byte[] jpeg) throws IOException, GeneralSecurityException {
        writeAtomic(picture(id), Crypto.sealFile(fileKey, id.getBytes(StandardCharsets.UTF_8), jpeg));
    }

    /** Safe to call from any thread. */
    byte @Nullable [] readPicture(String id) {
        if (!id.matches("[0-9a-f]{16}")) {
            return null;
        }
        try {
            return Crypto.openFile(fileKey, id.getBytes(StandardCharsets.UTF_8), Files.readAllBytes(picture(id)));
        } catch (IOException | GeneralSecurityException e) {
            return null;
        }
    }

    private void deletePicture(String id) {
        try {
            Files.deleteIfExists(picture(id));
        } catch (IOException ignored) {
        }
    }
}
