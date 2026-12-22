package dev.aqua.client.web.cdp;

import java.nio.ByteBuffer;
import java.util.Arrays;

/** Decodes Base64 from the middle of a byte array straight into a direct buffer, without garbage. */
public final class FrameBytes {
    private static final byte[] TABLE = new byte[256];

    static {
        Arrays.fill(TABLE, (byte) -1);
        String abc = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
        for (int i = 0; i < 64; i++) {
            TABLE[abc.charAt(i)] = (byte) i;
        }
    }

    private FrameBytes() {}

    /** Bytes {@link #decode} will need at most. */
    public static int size(int encoded) {
        return encoded / 4 * 3 + 3;
    }

    /** Fills {@code out} from position 0 and flips it. */
    public static void decode(byte[] src, int off, int len, ByteBuffer out) {
        out.clear();
        int end = off + len;
        while (end > off && src[end - 1] == '=') {
            end--;
        }
        int i = off;
        for (; i + 4 <= end; i += 4) {
            int v = TABLE[src[i] & 255] << 18 | TABLE[src[i + 1] & 255] << 12 | TABLE[src[i + 2] & 255] << 6 | TABLE[src[i + 3] & 255];
            if (v < 0) {
                throw new IllegalArgumentException("Not Base64");
            }
            out.put((byte) (v >> 16)).put((byte) (v >> 8)).put((byte) v);
        }
        int left = end - i;
        if (left >= 2) {
            int v = TABLE[src[i] & 255] << 18 | TABLE[src[i + 1] & 255] << 12 | (left == 3 ? TABLE[src[i + 2] & 255] << 6 : 0);
            out.put((byte) (v >> 16));
            if (left == 3) {
                out.put((byte) (v >> 8));
            }
        }
        out.flip();
    }
}
