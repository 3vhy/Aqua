package dev.aqua.client.social.core;

/**
 * A two-way connection to a relay. All calls return at once; events arrive on any thread, one at a
 * time. A transport is used for one connection only.
 */
public interface Transport {
    interface Events {
        void opened();

        void text(String message);

        void binary(byte[] message);

        /** Called once, also when the connection could not be made. */
        void closed(String why);
    }

    interface Factory {
        Transport create();
    }

    void open(RelayAddress address, Events events);

    void sendText(String message);

    void sendBinary(byte[] message);

    /** Bytes accepted by {@link #sendBinary} that have not left yet: live media slows down by this. */
    long queued();

    void close();
}
