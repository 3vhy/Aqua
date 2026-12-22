package dev.aqua.client.stream.chat;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Joins the live chats into one stream. Connections offer messages from their own threads; the client
 * thread takes them once per tick, in order, a bounded number at a time, so a flooded chat can never
 * stall the game.
 */
public final class ChatHub {
    private static final ChatHub INSTANCE = new ChatHub();
    private static final int MAX_WAITING = 20_000;
    private static final int PER_TICK = 800;
    private static final int KEEP = 120;
    private static final int KEEP_IDS = 6_000;

    private final ConcurrentLinkedQueue<ChatMessage> waiting = new ConcurrentLinkedQueue<>();
    private final AtomicInteger waitingCount = new AtomicInteger();
    private final ConcurrentLinkedQueue<Object[]> deletions = new ConcurrentLinkedQueue<>();
    private final Map<Platform, ChatSource> sources = new EnumMap<>(Platform.class);
    private final Deque<ChatMessage> recent = new ArrayDeque<>();
    private final List<Consumer<ChatMessage>> listeners = new ArrayList<>();
    private final LinkedHashMap<String, Boolean> seen = new LinkedHashMap<>(1024, 0.75f, false) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Boolean> eldest) {
            return size() > KEEP_IDS;
        }
    };
    private long dropped;
    private long total;
    private long version;

    private ChatHub() {}

    public static ChatHub get() {
        return INSTANCE;
    }

    /** Called for every new message, on the client thread. */
    public void listen(Consumer<ChatMessage> listener) {
        listeners.add(listener);
    }

    // ------------------------------------------------------------------ connections

    /** Replaces (and stops) the connection of that platform and starts the new one. */
    public void connect(ChatSource source) {
        disconnect(source.platform());
        sources.put(source.platform(), source);
        source.start();
    }

    public void disconnect(Platform p) {
        ChatSource old = sources.remove(p);
        if (old != null) {
            old.stop();
        }
    }

    public void disconnectAll() {
        for (Platform p : Platform.values()) {
            disconnect(p);
        }
    }

    @Nullable
    public ChatSource source(Platform p) {
        return sources.get(p);
    }

    public Collection<ChatSource> sources() {
        return sources.values();
    }

    public int live() {
        int n = 0;
        for (ChatSource s : sources.values()) {
            if (s.status() == ChatSource.Status.LIVE) {
                n++;
            }
        }
        return n;
    }

    // ------------------------------------------------------------------ messages

    /** Any thread. When far too many are waiting, new ones are dropped (and counted). */
    public void offer(ChatMessage m) {
        if (m.text().isEmpty()) {
            return;
        }
        if (waitingCount.get() >= MAX_WAITING) {
            dropped++;
            return;
        }
        waitingCount.incrementAndGet();
        waiting.add(m);
    }

    /** Any thread: a moderator removed one message ({@code id}) or everything by one user. */
    public void delete(Platform p, @Nullable String id, @Nullable String userId) {
        if (deletions.size() < 1000) {
            deletions.add(new Object[]{p, id, userId});
        }
    }

    /** Once per client tick. */
    public void tick() {
        for (ChatSource s : List.copyOf(sources.values())) {
            s.tick();
        }
        for (int i = 0; i < PER_TICK; i++) {
            ChatMessage m = waiting.poll();
            if (m == null) {
                break;
            }
            waitingCount.decrementAndGet();
            if (!m.id().isEmpty() && seen.put(m.platform().name() + m.id(), Boolean.TRUE) != null) {
                continue;
            }
            total++;
            recent.addLast(m);
            while (recent.size() > KEEP) {
                recent.removeFirst();
            }
            version++;
            for (Consumer<ChatMessage> l : listeners) {
                try {
                    l.accept(m);
                } catch (RuntimeException e) {
                    dev.aqua.client.util.Problems.report("A chat message could not be handled", e);
                }
            }
        }
        Object[] d;
        while ((d = deletions.poll()) != null) {
            for (Iterator<ChatMessage> it = recent.iterator(); it.hasNext(); ) {
                ChatMessage m = it.next();
                if (m.platform() == d[0] && (d[1] != null ? m.id().equals(d[1]) : m.userId().equals(d[2]))) {
                    it.remove();
                    version++;
                }
            }
        }
    }

    /** The latest messages, oldest first. */
    public Deque<ChatMessage> recent() {
        return recent;
    }

    /** Changes whenever {@link #recent()} does. */
    public long version() {
        return version;
    }

    public long total() {
        return total;
    }

    public long dropped() {
        return dropped;
    }

    public void clear() {
        recent.clear();
        version++;
    }
}
