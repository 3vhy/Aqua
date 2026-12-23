package dev.aqua.client.social.core;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;

/**
 * A live encrypted session with a friend (after a KK handshake). Every message carries a counter that
 * is part of the encryption and must grow, so an old or repeated message is refused.
 */
final class Session {
    final int id;
    final long created;
    private final byte[] sendKey;
    private final byte[] receiveKey;
    private long sent;
    private long received = -1;
    /** The other side has proven that it holds the keys (it sent something that opened). */
    boolean confirmed;

    Session(int id, byte[][] keys, long now) {
        this.id = id;
        this.sendKey = keys[0];
        this.receiveKey = keys[1];
        this.created = now;
    }

    /** [session id][counter][sealed payload] */
    byte[] seal(byte[] payload) throws GeneralSecurityException {
        byte[] head = ByteBuffer.allocate(12).putInt(id).putLong(sent).array();
        byte[] c = Crypto.seal(sendKey, sent++, head, payload);
        return Crypto.concat(head, c);
    }

    byte[] open(byte[] message) throws GeneralSecurityException {
        if (message.length < 12 + Crypto.TAG) {
            throw new GeneralSecurityException("Too short");
        }
        ByteBuffer b = ByteBuffer.wrap(message);
        b.getInt();
        long n = b.getLong();
        if (n <= received) {
            throw new GeneralSecurityException("Repeated or old message");
        }
        byte[] head = java.util.Arrays.copyOf(message, 12);
        byte[] p = Crypto.open(receiveKey, n, head, java.util.Arrays.copyOfRange(message, 12, message.length));
        received = n;
        confirmed = true;
        return p;
    }
}
