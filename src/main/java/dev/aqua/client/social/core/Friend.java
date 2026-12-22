package dev.aqua.client.social.core;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * A friend as the interface sees them (an unchanging snapshot).
 *
 * @param verified  Mojang confirmed that this person owns the account {@code name}
 * @param compared  the player compared the safety code with them
 * @param online    they share it and are connected right now
 * @param status    short text such as "In a world", empty when offline
 * @param server    where they play, if they share it
 * @param address   what Join Friend connects to, if they allow it
 */
public record Friend(long number, String name, @Nullable UUID uuid, boolean verified, boolean compared, boolean muted, long added,
                     boolean online, long lastSeen, String status, @Nullable String server, @Nullable String address, boolean typing,
                     String safetyCode) {

    /** Someone asking to be a friend. The name is only what they say it is. */
    public record Request(long number, String name, @Nullable UUID uuid, long time) {}

    /** A request this player sent that has not been answered. */
    public record Sent(long number, String name, long time) {}

    /** A finished or missed call. */
    public record Recent(long number, String name, boolean outgoing, boolean video, boolean missed, long time, int seconds) {}

    /** Everything the interface needs, replaced as a whole whenever something changes. */
    public record Snapshot(State state, String text, List<Friend> friends, List<Request> requests, List<Sent> sent, List<Long> blocked,
                           List<Recent> recents, int missed) {
        @Nullable
        public Friend friend(long number) {
            for (Friend f : friends) {
                if (f.number == number) {
                    return f;
                }
            }
            return null;
        }
    }

    public enum State { OFF, CONNECTING, ONLINE, ERROR }
}
