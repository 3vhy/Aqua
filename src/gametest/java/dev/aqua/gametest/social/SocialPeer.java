package dev.aqua.gametest.social;

import dev.aqua.client.social.core.Call;
import dev.aqua.client.social.core.ChatMessage;
import dev.aqua.client.social.core.Friend;
import dev.aqua.client.social.core.SocialCore;
import dev.aqua.client.social.core.Transport;
import dev.aqua.client.social.core.WebSocketTransport;
import dev.aqua.client.social.core.RelayAddress;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.UnaryOperator;

/** A complete Aqua network client without a game, for tests. */
public final class SocialPeer implements SocialCore.Listener, SocialCore.Account, AutoCloseable {
    /** Stands in for Mojang's session service: server id to who joined it. */
    public static final Map<String, SocialCore.Proven> SESSIONS = new ConcurrentHashMap<>();

    public final SocialCore core;
    public final List<ChatMessage> messages = new CopyOnWriteArrayList<>();
    public final List<Friend.Request> requests = new CopyOnWriteArrayList<>();
    public final List<String> notices = new CopyOnWriteArrayList<>();
    public final List<byte[]> pictures = new CopyOnWriteArrayList<>();
    public final List<byte[]> poses = new CopyOnWriteArrayList<>();
    public final List<int[]> sounds = new CopyOnWriteArrayList<>();
    public final List<byte[]> frames = new CopyOnWriteArrayList<>();
    /** Envelopes from the relay as they arrived. */
    public final List<byte[]> wire = new CopyOnWriteArrayList<>();
    /** Changes envelopes on their way in (a hostile relay). */
    public volatile UnaryOperator<byte[]> meddle = b -> b;
    public volatile Transport link;
    public volatile Transport.Events events;
    private volatile String name;
    private final UUID uuid;
    /** False for an account that Mojang does not know (offline mode). */
    public volatile boolean genuine = true;

    public SocialPeer(Path dir, String name) throws Exception {
        this.name = name;
        this.uuid = UUID.nameUUIDFromBytes(name.getBytes());
        this.core = new SocialCore(dir, this, () -> {
            WebSocketTransport real = new WebSocketTransport();
            link = real;
            return new Transport() {
                @Override
                public void open(RelayAddress a, Events e) {
                    events = e;
                    real.open(a, new Events() {
                        public void opened() {
                            e.opened();
                        }

                        public void text(String m) {
                            e.text(m);
                        }

                        public void binary(byte[] m) {
                            wire.add(m.clone());
                            e.binary(meddle.apply(m));
                        }

                        public void closed(String why) {
                            e.closed(why);
                        }
                    });
                }

                public void sendText(String m) {
                    real.sendText(m);
                }

                public void sendBinary(byte[] m) {
                    real.sendBinary(m);
                }

                public long queued() {
                    return real.queued();
                }

                public void close() {
                    real.close();
                }
            };
        }, this);
    }

    public SocialPeer connect(String relay) {
        core.updatePrefs(p -> {
            p.relay = relay;
            p.online = true;
            p.sharePresence = true;
            p.shareServer = true;
            p.allowJoin = true;
        });
        return this;
    }

    public boolean online() {
        return core.snapshot().state() == Friend.State.ONLINE;
    }

    public boolean phase(Call.Phase p) {
        return core.call() != null && core.call().phase() == p;
    }

    public Friend friend(SocialPeer other) {
        return core.snapshot().friend(other.core.number());
    }

    public static boolean waitFor(BooleanSupplier done, long ms) {
        long end = System.currentTimeMillis() + ms;
        while (System.currentTimeMillis() < end) {
            if (done.getAsBoolean()) {
                return true;
            }
            try {
                Thread.sleep(15);
            } catch (InterruptedException e) {
                return false;
            }
        }
        return done.getAsBoolean();
    }

    @Override
    public String name() {
        return name;
    }

    public void rename(String n) {
        name = n;
    }

    @Override
    public UUID uuid() {
        return uuid;
    }

    @Override
    public boolean join(String serverId) {
        if (genuine) {
            SESSIONS.put(serverId, new SocialCore.Proven(name, uuid));
        }
        return genuine;
    }

    @Override
    public SocialCore.Proven joined(String who, String serverId) {
        SocialCore.Proven p = SESSIONS.get(serverId);
        return p != null && p.name().equals(who) ? p : null;
    }

    @Override
    public void message(Friend from, ChatMessage message) {
        messages.add(message);
    }

    @Override
    public void request(Friend.Request from) {
        requests.add(from);
    }

    @Override
    public void notice(String title, String text) {
        notices.add(title + ": " + text);
    }

    @Override
    public void sound(int sequence, int flags, byte[] frame) {
        sounds.add(new int[]{sequence, flags, frame.length});
        frames.add(frame);
    }

    @Override
    public void pose(byte[] pose) {
        poses.add(pose);
    }

    @Override
    public void picture(byte[] jpeg) {
        pictures.add(jpeg);
    }

    @Override
    public void close() {
        core.close();
    }
}
