package dev.aqua.client.donut.money.gamble;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;

/**
 * Commit and reveal. A secret is chosen and only its SHA-256 fingerprint is shown; every result then
 * follows from that secret, a seed anyone can choose and the number of the round. Revealing the
 * secret lets everybody check that it was fixed beforehand and that no result was changed.
 */
public final class Fair {
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Not shown to anyone until it is revealed. */
    public final String secret;
    public final String fingerprint;
    /** Rounds already played with this secret. */
    public int rounds;

    public Fair(String secret, int rounds) {
        this.secret = secret;
        this.fingerprint = sha256(secret);
        this.rounds = rounds;
    }

    public static Fair fresh() {
        return new Fair(random(32), 0);
    }

    public static String random(int bytes) {
        byte[] b = new byte[bytes];
        RANDOM.nextBytes(b);
        return HexFormat.of().formatHex(b);
    }

    public static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Draw number {@code draw} of a round: 0 .. bound-1, every value equally likely. The bytes come from
     * HMAC-SHA256(secret, "seed:round:block"); numbers from the uneven tail are skipped, not wrapped.
     */
    public static int pick(String secret, String seed, int round, int draw, int bound) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            long range = 1L << 32, limit = range - range % bound;
            int found = 0;
            for (int block = 0; ; block++) {
                byte[] b = mac.doFinal((seed + ":" + round + ":" + block).getBytes(StandardCharsets.UTF_8));
                for (int i = 0; i + 4 <= b.length; i += 4) {
                    long v = (b[i] & 0xFFL) << 24 | (b[i + 1] & 0xFFL) << 16 | (b[i + 2] & 0xFFL) << 8 | b[i + 3] & 0xFFL;
                    if (v < limit && found++ == draw) {
                        return (int) (v % bound);
                    }
                }
            }
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
