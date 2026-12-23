package dev.aqua.client.donut.money;

/**
 * One payment the server confirmed in chat.
 *
 * @param time     when it was read (epoch milliseconds)
 * @param player   the other player
 * @param amount   whole dollars
 * @param incoming true if you received it
 * @param server   the server's address, or "singleplayer"
 */
public record Payment(long time, String player, long amount, boolean incoming, String server) {
    public long signed() {
        return incoming ? amount : -amount;
    }
}
