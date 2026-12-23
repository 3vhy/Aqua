package dev.aqua.client.social.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.relay.RelayProtocol;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;

/**
 * This player's keys on the Aqua network: Ed25519 to sign, X25519 to agree on message keys. Made once
 * on this computer; the secret halves are only ever written to {@code social/identity.json}.
 */
public final class Identity {
    public final Crypto.Pair signing;
    public final Crypto.Pair agreement;
    /** The agreement key signed by the signing key. */
    public final byte[] binding;
    public final long number;

    private Identity(Crypto.Pair signing, Crypto.Pair agreement) throws GeneralSecurityException {
        this.signing = signing;
        this.agreement = agreement;
        this.binding = Crypto.sign(signing.secret(), RelayProtocol.agreementMessage(agreement.pub()));
        this.number = RelayProtocol.number(signing.pub());
    }

    public static Identity create() throws GeneralSecurityException {
        return new Identity(Crypto.newSigningKey(), Crypto.newAgreementKey());
    }

    /** Loads the identity in {@code file}, or makes one. A damaged file is kept aside, never overwritten. */
    public static Identity loadOrCreate(Path file) throws GeneralSecurityException, IOException {
        if (Files.exists(file)) {
            try {
                JsonObject o = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                Identity id = new Identity(pair(o, "sign"), pair(o, "agree"));
                if (!RelayProtocol.verify(id.signing.pub(), RelayProtocol.agreementMessage(id.agreement.pub()), id.binding)) {
                    throw new GeneralSecurityException("Keys do not belong together");
                }
                return id;
            } catch (RuntimeException e) {
                Files.move(file, file.resolveSibling("identity.damaged-" + System.currentTimeMillis() + ".json"));
            }
        }
        Identity id = create();
        JsonObject o = new JsonObject();
        o.addProperty("note", "Your Aqua number's secret keys. Anyone with this file can be you: never share it.");
        put(o, "sign", id.signing);
        put(o, "agree", id.agreement);
        SocialStore.writeAtomic(file, o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
        try {
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
        } catch (UnsupportedOperationException ignored) {
            // Windows: the file is in the player's own folder.
        }
        return id;
    }

    private static Crypto.Pair pair(JsonObject o, String name) {
        return new Crypto.Pair(Crypto.unhex(o.get(name + "_secret").getAsString()), Crypto.unhex(o.get(name + "_public").getAsString()));
    }

    private static void put(JsonObject o, String name, Crypto.Pair p) {
        o.addProperty(name + "_secret", Crypto.hex(p.secret()));
        o.addProperty(name + "_public", Crypto.hex(p.pub()));
    }
}
