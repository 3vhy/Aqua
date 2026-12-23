package dev.aqua.client.social.core;

import dev.aqua.relay.RelayProtocol;

import java.security.GeneralSecurityException;

/** Another player's public keys. */
public record PeerKeys(byte[] ed, byte[] x) {
    /** Checks keys the relay handed out: they must belong together and give exactly this number. */
    public static PeerKeys verified(long number, byte[] ed, byte[] x, byte[] binding) throws GeneralSecurityException {
        if (x.length != 32 || !RelayProtocol.verify(ed, RelayProtocol.agreementMessage(x), binding)) {
            throw new GeneralSecurityException("The keys are not signed correctly");
        }
        if (RelayProtocol.number(ed) != number) {
            throw new GeneralSecurityException("The keys belong to another number");
        }
        return new PeerKeys(ed, x);
    }
}
