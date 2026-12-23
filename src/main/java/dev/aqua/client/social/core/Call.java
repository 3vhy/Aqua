package dev.aqua.client.social.core;

/**
 * The call going on now (an unchanging snapshot), or the one that just ended.
 *
 * @param since  when it was answered (active calls), else when it began
 * @param reason why it ended, in words
 * @param source what the friend shows: "off", "avatar", "game" or "cam"
 */
public record Call(String id, long number, String name, boolean outgoing, boolean video, Phase phase, long since, String reason,
                   String source, boolean theyAreMuted, boolean weak) {
    public enum Phase { CALLING, RINGING, INCOMING, ACTIVE, ENDED }

    public boolean live() {
        return phase != Phase.ENDED;
    }

    public boolean active() {
        return phase == Phase.ACTIVE;
    }
}
