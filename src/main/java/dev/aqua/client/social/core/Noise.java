package dev.aqua.client.social.core;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;

/**
 * Two handshakes of the Noise Protocol Framework (noiseprotocol.org, revision 34), on X25519,
 * AES-256-GCM and SHA-256:
 *
 * <ul>
 *   <li><b>X</b>, one message, for things that may wait in a mailbox. It proves the sender to the
 *       receiver, and every message has its own throw-away key.</li>
 *   <li><b>KK</b>, one message each way, for calls and presence while both are online. Both sides are
 *       proven and the keys are forgotten afterwards, so recorded traffic stays closed even if a
 *       long-term key leaks later.</li>
 * </ul>
 */
public final class Noise {
    private Noise() {}

    private static final byte[] NONE = new byte[0];

    /** Noise's SymmetricState with its CipherState. */
    private static final class State {
        private byte[] ck;
        private byte[] h;
        private byte[] k;
        private long n;

        State(String protocol, byte[] prologue) {
            byte[] name = protocol.getBytes(StandardCharsets.US_ASCII);
            h = name.length <= 32 ? Arrays.copyOf(name, 32) : Crypto.sha256(name);
            ck = h;
            mixHash(prologue);
        }

        void mixHash(byte[] data) {
            h = Crypto.sha256(h, data);
        }

        void mixKey(byte[] input) throws GeneralSecurityException {
            byte[][] o = Crypto.hkdf2(ck, input);
            ck = o[0];
            k = o[1];
            n = 0;
        }

        byte[] encrypt(byte[] plain) throws GeneralSecurityException {
            byte[] c = k == null ? plain : Crypto.seal(k, n++, h, plain);
            mixHash(c);
            return c;
        }

        byte[] decrypt(byte[] sealed) throws GeneralSecurityException {
            byte[] p = k == null ? sealed : Crypto.open(k, n++, h, sealed);
            mixHash(sealed);
            return p;
        }

        byte[][] split() throws GeneralSecurityException {
            return Crypto.hkdf2(ck, NONE);
        }
    }

    // ------------------------------------------------------------------ X: one sealed message

    /** What an opened X message held, and who (which agreement key) sent it. */
    public record Opened(byte[] sender, byte[] payload) {}

    public static final int X_OVERHEAD = 32 + 32 + 16 + 16;

    public static byte[] sealX(byte[] prologue, Crypto.Pair me, byte[] to, byte[] payload) throws GeneralSecurityException {
        return sealX(prologue, me, Crypto.newAgreementKey(), to, payload);
    }

    /** With a chosen throw-away key: only for checking against published test vectors. */
    public static byte[] sealX(byte[] prologue, Crypto.Pair me, Crypto.Pair e, byte[] to, byte[] payload) throws GeneralSecurityException {
        State s = new State("Noise_X_25519_AESGCM_SHA256", prologue);
        s.mixHash(to);
        s.mixHash(e.pub());
        s.mixKey(Crypto.agree(e.secret(), to));
        byte[] key = s.encrypt(me.pub());
        s.mixKey(Crypto.agree(me.secret(), to));
        return Crypto.concat(e.pub(), key, s.encrypt(payload));
    }

    public static Opened openX(byte[] prologue, Crypto.Pair me, byte[] message) throws GeneralSecurityException {
        if (message.length < X_OVERHEAD) {
            throw new GeneralSecurityException("Too short");
        }
        State s = new State("Noise_X_25519_AESGCM_SHA256", prologue);
        s.mixHash(me.pub());
        byte[] e = Arrays.copyOf(message, 32);
        s.mixHash(e);
        s.mixKey(Crypto.agree(me.secret(), e));
        byte[] sender = s.decrypt(Arrays.copyOfRange(message, 32, 80));
        s.mixKey(Crypto.agree(me.secret(), sender));
        return new Opened(sender, s.decrypt(Arrays.copyOfRange(message, 80, message.length)));
    }

    // ------------------------------------------------------------------ KK: a live session

    /** One side of a KK handshake. */
    public static final class KK {
        private final State s;
        private final boolean initiator;
        private final Crypto.Pair me;
        private final byte[] them;
        private final Crypto.Pair e;
        private byte[] theirE;

        public KK(boolean initiator, byte[] prologue, Crypto.Pair me, byte[] them) throws GeneralSecurityException {
            this(initiator, prologue, me, them, Crypto.newAgreementKey());
        }

        /** With a chosen throw-away key: only for test vectors. */
        public KK(boolean initiator, byte[] prologue, Crypto.Pair me, byte[] them, Crypto.Pair e) {
            this.initiator = initiator;
            this.me = me;
            this.them = them;
            this.e = e;
            s = new State("Noise_KK_25519_AESGCM_SHA256", prologue);
            s.mixHash(initiator ? me.pub() : them);
            s.mixHash(initiator ? them : me.pub());
        }

        /** Initiator: e, es, ss. */
        public byte[] first(byte[] payload) throws GeneralSecurityException {
            s.mixHash(e.pub());
            s.mixKey(Crypto.agree(e.secret(), them));
            s.mixKey(Crypto.agree(me.secret(), them));
            return Crypto.concat(e.pub(), s.encrypt(payload));
        }

        /** Responder reads the first message. */
        public byte[] readFirst(byte[] m) throws GeneralSecurityException {
            if (m.length < 48) {
                throw new GeneralSecurityException("Too short");
            }
            theirE = Arrays.copyOf(m, 32);
            s.mixHash(theirE);
            s.mixKey(Crypto.agree(me.secret(), theirE));
            s.mixKey(Crypto.agree(me.secret(), them));
            return s.decrypt(Arrays.copyOfRange(m, 32, m.length));
        }

        /** Responder: e, ee, se. */
        public byte[] second(byte[] payload) throws GeneralSecurityException {
            s.mixHash(e.pub());
            s.mixKey(Crypto.agree(e.secret(), theirE));
            s.mixKey(Crypto.agree(e.secret(), them));
            return Crypto.concat(e.pub(), s.encrypt(payload));
        }

        /** Initiator reads the answer. */
        public byte[] readSecond(byte[] m) throws GeneralSecurityException {
            if (m.length < 48) {
                throw new GeneralSecurityException("Too short");
            }
            theirE = Arrays.copyOf(m, 32);
            s.mixHash(theirE);
            s.mixKey(Crypto.agree(e.secret(), theirE));
            s.mixKey(Crypto.agree(me.secret(), theirE));
            return s.decrypt(Arrays.copyOfRange(m, 32, m.length));
        }

        /** {send key, receive key} for this side. */
        public byte[][] keys() throws GeneralSecurityException {
            byte[][] k = s.split();
            return initiator ? k : new byte[][]{k[1], k[0]};
        }
    }
}
