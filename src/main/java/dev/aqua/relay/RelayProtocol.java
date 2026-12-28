package dev.aqua.relay;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.HexFormat;

/**
 * What the relay and the clients agree on. Plain Java with no other libraries, so the relay can run
 * from the mod's jar on its own.
 *
 * <p>A client opens a WebSocket. Text messages are small JSON objects, binary messages are envelopes:
 *
 * <pre>
 * relay  > {"t":"hello","v":1,"nonce":hex32,"time":ms}
 * client > {"t":"auth","ed":hex32,"x":hex32,"xs":hex64,"sig":hex64}   sig over authMessage(nonce, host)
 * relay  > {"t":"ready","n":"123456789012345","queued":3}
 * client > {"t":"who","n":number}      relay > {"t":"who","n":number,"ed":..,"x":..,"xs":..} or "none":true
 * client > {"t":"tag","h":hex}         be found by players who can work out the same tag (empty = no)
 * client > {"t":"find","h":[hex,..]}   relay > {"t":"found","m":[[hex,number],..]}
 * relay  > {"t":"ok","i":id}           the relay took (or, on purpose, silently dropped) a stored envelope
 * client > {"t":"board","r":request,"do":"put","name":..,"by":..,"on":modules,"code":..}   shows a config to everyone
 * client > {"t":"board","r":request,"do":"list","q":text,"s":"top" or "new","p":page}
 * client > {"t":"board","r":request,"do":"get" / "use" / "drop" / "report","id":..}
 * relay  > {"t":"board","r":request, id / code / l and more / "none" / "busy" / "done"}
 * relay  > {"t":"error","c":code,"m":text}
 *
 * client > [1][to: 8 bytes][body]               live envelope: dropped when the other side is not connected
 * client > [2][to: 8 bytes][id: 8 bytes][body]  stored envelope: kept in a short mailbox when it is not
 * relay  > [1 or 2][from: 8 bytes][body]
 * </pre>
 *
 * The relay never learns what is in a body: it is encrypted between the two players.
 */
public final class RelayProtocol {
    private RelayProtocol() {}

    public static final int VERSION = 1;
    public static final int DEFAULT_PORT = 8787;

    public static final byte LIVE = 1;
    public static final byte STORED = 2;

    /** Largest WebSocket message either way. */
    public static final int MAX_MESSAGE = 64 * 1024;
    /** Largest JSON message. */
    public static final int MAX_TEXT = 16 * 1024;
    /** How long an undelivered stored envelope is kept. */
    public static final long MAILBOX_MS = 72L * 60 * 60 * 1000;
    /** Mailbox limits for each number. */
    public static final int MAILBOX_ENVELOPES = 300;
    public static final int MAILBOX_BYTES = 3 * 1024 * 1024;

    private static final byte[] ED25519_SPKI = HexFormat.of().parseHex("302a300506032b6570032100");

    /** Digits in a number, the last one being a check digit. */
    public static final int NUMBER_DIGITS = 15;
    private static final long NUMBER_SPAN = 100_000_000_000_000L;
    private static final byte[] NUMBER_SALT = "aqua-number-v1".getBytes(StandardCharsets.UTF_8);
    private static final int NUMBER_ROUNDS = 20_000;

    /**
     * The Aqua number of a signing key. The slow hash makes it expensive to search for a second key
     * with the same number; two friends can still compare the safety code to be sure.
     */
    public static long number(byte[] ed25519) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(HexFormat.of().formatHex(ed25519).toCharArray(), NUMBER_SALT, NUMBER_ROUNDS, 64);
        byte[] h = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        long v = Long.remainderUnsigned(ByteBuffer.wrap(h).getLong(), NUMBER_SPAN);
        return v * 10 + checkDigit(v);
    }

    /** Luhn check digit, so a mistyped number is noticed at once. */
    public static int checkDigit(long v) {
        int sum = 0;
        boolean twice = true;
        for (long n = v; n > 0; n /= 10) {
            int d = (int) (n % 10);
            if (twice) {
                d *= 2;
                if (d > 9) {
                    d -= 9;
                }
            }
            sum += d;
            twice = !twice;
        }
        return (10 - sum % 10) % 10;
    }

    public static boolean validNumber(long n) {
        return n > 0 && n < NUMBER_SPAN * 10 && checkDigit(n / 10) == n % 10;
    }

    /** What a client signs to log in: tied to this connection's nonce and to the relay it dialled. */
    public static byte[] authMessage(byte[] nonce, String host) {
        return ("aqua-relay-auth-v1\n" + HexFormat.of().formatHex(nonce) + "\n" + host.toLowerCase(java.util.Locale.ROOT)).getBytes(StandardCharsets.UTF_8);
    }

    /** What ties a client's X25519 agreement key to its signing key. */
    public static byte[] agreementMessage(byte[] x25519) {
        return ("aqua-agreement-key-v1\n" + HexFormat.of().formatHex(x25519)).getBytes(StandardCharsets.UTF_8);
    }

    public static boolean verify(byte[] ed25519, byte[] message, byte[] signature) {
        if (ed25519.length != 32 || signature.length != 64) {
            return false;
        }
        try {
            byte[] spki = ByteBuffer.allocate(44).put(ED25519_SPKI).put(ed25519).array();
            PublicKey key = KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(spki));
            Signature s = Signature.getInstance("Ed25519");
            s.initVerify(key);
            s.update(message);
            return s.verify(signature);
        } catch (GeneralSecurityException e) {
            return false;
        }
    }

    public static byte[] sha256(byte[]... parts) {
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            for (byte[] p : parts) {
                d.update(p);
            }
            return d.digest();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
