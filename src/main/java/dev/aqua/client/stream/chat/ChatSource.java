package dev.aqua.client.stream.chat;

/**
 * A live chat that is only ever read. Sources deliver to {@link ChatHub#offer}, which may be called
 * from any thread; everything else here is for the client thread.
 */
public interface ChatSource {
    enum Status {
        OFF("Off"), CONNECTING("Connecting"), LIVE("Connected"), RETRYING("Reconnecting"), FAILED("Not connected");

        public final String label;

        Status(String label) {
            this.label = label;
        }
    }

    Platform platform();

    /** The channel or video being read, for the menu. */
    String target();

    Status status();

    /** One short sentence about the status: what is happening or what the player can do. */
    String detail();

    void start();

    void stop();

    /** Every client tick while started. */
    default void tick() {}

    /** Messages received since it was started. */
    long received();
}
