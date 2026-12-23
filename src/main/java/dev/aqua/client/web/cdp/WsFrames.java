package dev.aqua.client.web.cdp;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.ThreadLocalRandom;

/**
 * WebSocket framing over a plain loopback socket. Messages are read into one buffer that is reused,
 * so a page streaming pictures at 30 frames a second leaves no garbage behind.
 */
public final class WsFrames {
    public static final int TEXT = 1;
    public static final int BINARY = 2;
    public static final int CLOSE = 8;
    private static final int PING = 9;
    private static final int PONG = 10;
    private static final int KEEP = 8 << 20;

    private final InputStream in;
    private final OutputStream out;
    private final boolean client;
    private final int maxMessage;
    private byte[] message = new byte[64 << 10];
    private int length;
    private byte[] sendBuffer = new byte[4 << 10];

    /** @param client true for the side that opened the connection (it masks what it sends) */
    public WsFrames(InputStream in, OutputStream out, boolean client, int maxMessage) {
        this.in = in;
        this.out = out;
        this.client = client;
        this.maxMessage = maxMessage;
    }

    /** The last message's bytes; only the first {@link #length()} count and only until the next read. */
    public byte[] data() {
        return message;
    }

    public int length() {
        return length;
    }

    /** Waits for the next text or binary message and returns its type, or {@link #CLOSE}. */
    public int read() throws IOException {
        length = 0;
        if (message.length > KEEP) {
            message = new byte[64 << 10];
        }
        int type = 0;
        while (true) {
            int b0 = need(in.read());
            int b1 = need(in.read());
            int op = b0 & 15;
            long len = b1 & 127;
            if (len == 126) {
                len = need(in.read()) << 8 | need(in.read());
            } else if (len == 127) {
                len = 0;
                for (int i = 0; i < 8; i++) {
                    len = len << 8 | need(in.read());
                }
            }
            byte[] mask = null;
            if ((b1 & 128) != 0) {
                mask = new byte[4];
                fill(mask, 0, 4);
            }
            if (op >= 8) {
                if (len > 125) {
                    throw new IOException("Bad control frame");
                }
                byte[] p = new byte[(int) len];
                fill(p, 0, p.length);
                unmask(p, 0, p.length, mask);
                if (op == CLOSE) {
                    return CLOSE;
                }
                if (op == PING) {
                    write(PONG, p, 0, p.length);
                }
                continue;
            }
            if (len < 0 || length + len > maxMessage) {
                throw new IOException("Message too large");
            }
            if (op != 0) {
                type = op;
            }
            int end = length + (int) len;
            if (end > message.length) {
                message = java.util.Arrays.copyOf(message, Math.min(maxMessage, Math.max(end, message.length * 2)));
            }
            fill(message, length, (int) len);
            unmask(message, length, (int) len, mask);
            length = end;
            if ((b0 & 128) != 0) {
                return type;
            }
        }
    }

    public void writeText(String s) throws IOException {
        byte[] b = s.getBytes(StandardCharsets.UTF_8);
        write(TEXT, b, 0, b.length);
    }

    public synchronized void write(int op, byte[] b, int off, int len) throws IOException {
        int need = len + 14;
        if (sendBuffer.length < need) {
            sendBuffer = new byte[need];
        }
        byte[] s = sendBuffer;
        int p = 0;
        s[p++] = (byte) (128 | op);
        int m = client ? 128 : 0;
        if (len < 126) {
            s[p++] = (byte) (m | len);
        } else if (len < 65536) {
            s[p++] = (byte) (m | 126);
            s[p++] = (byte) (len >> 8);
            s[p++] = (byte) len;
        } else {
            s[p++] = (byte) (m | 127);
            for (int i = 7; i >= 0; i--) {
                s[p++] = (byte) ((long) len >> (8 * i));
            }
        }
        if (client) {
            int key = ThreadLocalRandom.current().nextInt();
            int k = p;
            for (int i = 0; i < 4; i++) {
                s[p++] = (byte) (key >> (8 * i));
            }
            for (int i = 0; i < len; i++) {
                s[p++] = (byte) (b[off + i] ^ s[k + (i & 3)]);
            }
        } else {
            System.arraycopy(b, off, s, p, len);
            p += len;
        }
        out.write(s, 0, p);
        out.flush();
        if (sendBuffer.length > 1 << 20) {
            sendBuffer = new byte[4 << 10];
        }
    }

    private static void unmask(byte[] b, int off, int len, byte[] mask) {
        if (mask != null) {
            for (int i = 0; i < len; i++) {
                b[off + i] ^= mask[i & 3];
            }
        }
    }

    private void fill(byte[] b, int off, int len) throws IOException {
        if (in.readNBytes(b, off, len) != len) {
            throw new EOFException();
        }
    }

    private static int need(int b) throws EOFException {
        if (b < 0) {
            throw new EOFException();
        }
        return b;
    }

    // ------------------------------------------------------------------ handshake

    /** Reads one HTTP head (up to the blank line), at most 16 KB. */
    static String readHead(InputStream in) throws IOException {
        StringBuilder sb = new StringBuilder(512);
        int end = 0;
        while (end < 4) {
            int c = need(in.read());
            sb.append((char) c);
            end = c == ((end & 1) == 0 ? '\r' : '\n') ? end + 1 : (c == '\r' ? 1 : 0);
            if (sb.length() > 16384) {
                throw new IOException("Request too large");
            }
        }
        return sb.toString();
    }

    static String newKey() {
        byte[] k = new byte[16];
        new SecureRandom().nextBytes(k);
        return Base64.getEncoder().encodeToString(k);
    }

    static String accept(String key) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII));
            return Base64.getEncoder().encodeToString(d);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
