package dev.aqua.client.social.core;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;
import java.util.HexFormat;

/** The JDK's X25519, Ed25519, AES-GCM and HMAC behind small functions on raw 32-byte keys. */
public final class Crypto {
    private Crypto() {}

    public static final int KEY = 32;
    public static final int TAG = 16;
    public static final SecureRandom RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();
    private static final byte[] X_SPKI = HEX.parseHex("302a300506032b656e032100");
    private static final byte[] X_PKCS8 = HEX.parseHex("302e020100300506032b656e04220420");
    private static final byte[] ED_PKCS8 = HEX.parseHex("302e020100300506032b657004220420");

    /** A raw key pair. */
    public record Pair(byte[] secret, byte[] pub) {}

    public static byte[] random(int n) {
        byte[] b = new byte[n];
        RANDOM.nextBytes(b);
        return b;
    }

    public static String hex(byte[] b) {
        return HEX.formatHex(b);
    }

    public static byte[] unhex(String s) {
        return HEX.parseHex(s);
    }

    public static byte[] concat(byte[]... parts) {
        int n = 0;
        for (byte[] p : parts) {
            n += p.length;
        }
        ByteBuffer b = ByteBuffer.allocate(n);
        for (byte[] p : parts) {
            b.put(p);
        }
        return b.array();
    }

    public static Pair newAgreementKey() throws GeneralSecurityException {
        return newPair("X25519");
    }

    public static Pair newSigningKey() throws GeneralSecurityException {
        return newPair("Ed25519");
    }

    private static Pair newPair(String algorithm) throws GeneralSecurityException {
        var kp = KeyPairGenerator.getInstance(algorithm).generateKeyPair();
        byte[] priv = kp.getPrivate().getEncoded();
        byte[] pub = kp.getPublic().getEncoded();
        // Both encodings end with the raw 32-byte key.
        return new Pair(Arrays.copyOfRange(priv, priv.length - KEY, priv.length), Arrays.copyOfRange(pub, pub.length - KEY, pub.length));
    }

    /** X25519. Throws for keys that would give an all-zero secret. */
    public static byte[] agree(byte[] secret, byte[] pub) throws GeneralSecurityException {
        KeyFactory f = KeyFactory.getInstance("X25519");
        KeyAgreement a = KeyAgreement.getInstance("X25519");
        a.init(f.generatePrivate(new PKCS8EncodedKeySpec(concat(X_PKCS8, secret))));
        a.doPhase(f.generatePublic(new X509EncodedKeySpec(concat(X_SPKI, pub))), true);
        byte[] s = a.generateSecret();
        int or = 0;
        for (byte b : s) {
            or |= b;
        }
        if (or == 0) {
            throw new GeneralSecurityException("Weak key");
        }
        return s;
    }

    public static byte[] sign(byte[] secret, byte[] message) throws GeneralSecurityException {
        PrivateKey k = KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(concat(ED_PKCS8, secret)));
        Signature s = Signature.getInstance("Ed25519");
        s.initSign(k);
        s.update(message);
        return s.sign();
    }

    public static byte[] sha256(byte[]... parts) {
        return dev.aqua.relay.RelayProtocol.sha256(parts);
    }

    public static byte[] hmac(byte[] key, byte[]... parts) throws GeneralSecurityException {
        Mac m = Mac.getInstance("HmacSHA256");
        // An empty key is legal in HKDF but not in the JDK's key class; HMAC pads with zeros anyway.
        m.init(new SecretKeySpec(key.length == 0 ? new byte[KEY] : key, "HmacSHA256"));
        for (byte[] p : parts) {
            m.update(p);
        }
        return m.doFinal();
    }

    /** HKDF-SHA256 as Noise uses it: two 32-byte outputs. */
    static byte[][] hkdf2(byte[] chainingKey, byte[] input) throws GeneralSecurityException {
        byte[] temp = hmac(chainingKey, input);
        byte[] a = hmac(temp, new byte[]{1});
        byte[] b = hmac(temp, a, new byte[]{2});
        return new byte[][]{a, b};
    }

    /** A 32-byte key for one purpose. */
    public static byte[] derive(byte[] secret, String purpose) throws GeneralSecurityException {
        return hkdf2(sha256(purpose.getBytes(java.nio.charset.StandardCharsets.UTF_8)), secret)[0];
    }

    private static byte[] iv(long n) {
        return ByteBuffer.allocate(12).putInt(0).putLong(n).array();
    }

    public static byte[] seal(byte[] key, long n, byte[] ad, byte[] plain) throws GeneralSecurityException {
        return gcm(Cipher.ENCRYPT_MODE, key, iv(n), ad, plain);
    }

    /** Throws if the text or {@code ad} were changed. */
    public static byte[] open(byte[] key, long n, byte[] ad, byte[] sealed) throws GeneralSecurityException {
        return gcm(Cipher.DECRYPT_MODE, key, iv(n), ad, sealed);
    }

    /** Seals with a random nonce that is stored in front (local files). */
    public static byte[] sealFile(byte[] key, byte[] ad, byte[] plain) throws GeneralSecurityException {
        byte[] iv = random(12);
        return concat(iv, gcm(Cipher.ENCRYPT_MODE, key, iv, ad, plain));
    }

    public static byte[] openFile(byte[] key, byte[] ad, byte[] file) throws GeneralSecurityException {
        if (file.length < 12 + TAG) {
            throw new GeneralSecurityException("Too short");
        }
        return gcm(Cipher.DECRYPT_MODE, key, Arrays.copyOf(file, 12), ad, Arrays.copyOfRange(file, 12, file.length));
    }

    private static byte[] gcm(int mode, byte[] key, byte[] iv, byte[] ad, byte[] data) throws GeneralSecurityException {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
        c.updateAAD(ad);
        return c.doFinal(data);
    }

    /**
     * The code two friends can compare (in person, on a call) to be sure nobody sits between them:
     * eight groups of five digits, the same on both sides.
     */
    public static String safetyCode(byte[] edA, byte[] xA, byte[] edB, byte[] xB) {
        byte[] a = concat(edA, xA);
        byte[] b = concat(edB, xB);
        byte[] both = Arrays.compareUnsigned(a, b) < 0 ? concat(a, b) : concat(b, a);
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-512");
            byte[] h = d.digest(concat("aqua-safety-v1".getBytes(java.nio.charset.StandardCharsets.UTF_8), both));
            for (int i = 0; i < 2000; i++) {
                d.update(h);
                h = d.digest(both);
            }
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < 8; i++) {
                long v = 0;
                for (int j = 0; j < 6; j++) {
                    v = v << 8 | (h[i * 6 + j] & 255);
                }
                s.append(i > 0 ? " " : "").append(String.format(java.util.Locale.ROOT, "%05d", v % 100_000));
            }
            return s.toString();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
