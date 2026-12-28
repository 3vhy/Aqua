package dev.aqua.gametest.social;

import dev.aqua.client.social.core.AquaNumber;
import dev.aqua.client.social.core.Call;
import dev.aqua.client.social.core.ChatMessage;
import dev.aqua.client.social.core.Crypto;
import dev.aqua.client.social.core.Friend;
import dev.aqua.client.social.core.Identity;
import dev.aqua.client.social.core.Noise;
import dev.aqua.client.social.core.PeerKeys;
import dev.aqua.client.social.core.RelayAddress;
import dev.aqua.client.social.core.SocialCore;
import dev.aqua.relay.RelayProtocol;
import dev.aqua.relay.RelayServer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import static dev.aqua.gametest.social.SocialPeer.waitFor;

/**
 * Checks of the Aqua network that need no game: the cryptography against independent test vectors, and
 * whole clients talking through a real relay. Also a program: {@code SocialCoreCheck [relay address]}
 * runs the client checks against any relay (used for the Cloudflare Worker).
 */
public final class SocialCoreCheck {
    @FunctionalInterface
    public interface Check {
        void check(boolean ok, String what);
    }

    private SocialCoreCheck() {}

    private static byte[] range(int from) {
        byte[] b = new byte[32];
        for (int i = 0; i < 32; i++) {
            b[i] = (byte) (from + i);
        }
        return b;
    }

    /** X25519 base point multiplication, for known secrets. */
    private static Crypto.Pair pair(byte[] secret) throws Exception {
        byte[] base = new byte[32];
        base[0] = 9;
        return new Crypto.Pair(secret, Crypto.agree(secret, base));
    }

    private static boolean refused(java.util.concurrent.Callable<?> c) {
        try {
            c.call();
            return false;
        } catch (Exception e) {
            return true;
        }
    }

    private static com.google.gson.JsonObject ask(SocialCore s, String... kv) throws Exception {
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        for (int i = 0; i < kv.length; i += 2) {
            if (kv[i + 1].matches("\\d{1,3}")) {
                o.addProperty(kv[i], Integer.parseInt(kv[i + 1]));
            } else {
                o.addProperty(kv[i], kv[i + 1]);
            }
        }
        com.google.gson.JsonObject r = s.board(o).get();
        return r == null ? new com.google.gson.JsonObject() : r;
    }

    /** The board of shared configs behind Discover. */
    private static void board(Check c, SocialCore a, SocialCore b) throws Exception {
        String code = "AQUA1:" + "abcDEF-_09".repeat(1000);
        String id = ask(a, "do", "put", "name", "Night \"one\"", "by", "Alice", "on", "12", "code", code).get("id").getAsString();
        com.google.gson.JsonObject l = ask(b, "do", "list", "q", "night", "s", "new", "p", "0");
        com.google.gson.JsonObject e = l.getAsJsonArray("l").get(0).getAsJsonObject();
        c.check(e.get("id").getAsString().equals(id) && e.get("name").getAsString().equals("Night \"one\"") && e.get("on").getAsInt() == 12 && !e.get("mine").getAsBoolean(),
                "A shared config is listed for others: " + e);
        c.check(ask(b, "do", "get", "id", id).get("code").getAsString().equals(code), "Its code arrives whole");
        b.board(com.google.gson.JsonParser.parseString("{\"do\":\"use\",\"id\":\"" + id + "\"}").getAsJsonObject());
        ask(b, "do", "drop", "id", id);
        l = ask(a, "do", "list", "q", "alice", "s", "top", "p", "0");
        c.check(l.getAsJsonArray("l").size() == 1 && l.getAsJsonArray("l").get(0).getAsJsonObject().get("uses").getAsInt() == 1, "Uses are counted, and only its owner can take it down");
        c.check(ask(a, "do", "put", "name", "Bad", "by", "Alice", "on", "1", "code", "<script>alert(1)</script>").has("none"), "What is not a config code is refused");
        ask(b, "do", "report", "id", id);
        c.check(ask(b, "do", "list", "q", "", "s", "new", "p", "0").getAsJsonArray("l").isEmpty(), "A reported config is gone for who reported it");
        ask(a, "do", "drop", "id", id);
        c.check(ask(a, "do", "get", "id", id).has("none"), "Taken down is gone");
    }

    public static void crypto(Check c) throws Exception {
        // Vectors made with the Python "noiseprotocol" library (its own code on OpenSSL).
        byte[] pro = "pro".getBytes();
        Crypto.Pair a = pair(range(1)), b = pair(range(65)), ea = pair(range(129)), eb = pair(range(161));
        byte[] x = Noise.sealX(pro, a, ea, b.pub(), "hello aqua".getBytes());
        c.check(Crypto.hex(x).equals("883186b800b41d5cf0429695da9b3cc4f328ebcd184a6e482fa578c103f06c77fb08426b65382b028106207cc0c837921326590e471f571f85dcafe315f50193d62b82d2bc577e3fb82a5c96e7e54a8fa973ba0331974675aa99e12cfd890f9a8352456a82bd730b4097"),
                "Sealed messages match an independent Noise X implementation");
        Noise.Opened o = Noise.openX(pro, b, x);
        c.check(new String(o.payload()).equals("hello aqua") && Arrays.equals(o.sender(), a.pub()), "A sealed message opens and names its sender");
        boolean all = true;
        for (int i = 0; i < x.length; i++) {
            byte[] t = x.clone();
            t[i] ^= 1;
            all &= refused(() -> Noise.openX(pro, b, t));
        }
        c.check(all, "A sealed message with any one byte changed is refused");
        c.check(refused(() -> Noise.openX("prO".getBytes(), b, x)) && refused(() -> Noise.openX(pro, a, x)), "... and with other numbers or another reader");

        Noise.KK i = new Noise.KK(true, pro, a, b.pub(), ea), r = new Noise.KK(false, pro, b, a.pub(), eb);
        byte[] m1 = i.first("one".getBytes());
        boolean ok = new String(r.readFirst(m1)).equals("one");
        byte[] m2 = r.second("two".getBytes());
        ok &= new String(i.readSecond(m2)).equals("two");
        ok &= Crypto.hex(m1).equals("883186b800b41d5cf0429695da9b3cc4f328ebcd184a6e482fa578c103f06c773eeda97731613bb5ba3ff4191df8fc5bce6672");
        ok &= Crypto.hex(m2).equals("ad438bfae31f6c093d61d4339255ea798092c9fadd07b97827f4b0ae9dee7c1c413f541319e55aabb40886d0975b1af87d2f54");
        byte[][] ik = i.keys(), rk = r.keys();
        ok &= Crypto.hex(Crypto.seal(ik[0], 0, new byte[0], "three".getBytes())).equals("ed3630a949556ea1e16a38dd3d96427953d3c9768e");
        ok &= Crypto.hex(Crypto.seal(rk[0], 0, new byte[0], "four".getBytes())).equals("a93e33f97e0dd6847908ce82b25e39d43c17da86");
        ok &= Arrays.equals(ik[0], rk[1]) && Arrays.equals(ik[1], rk[0]);
        c.check(ok, "Live sessions match an independent Noise KK implementation");
        c.check(refused(() -> Crypto.agree(a.secret(), new byte[32])), "A weak public key is refused");

        Identity me = Identity.create(), you = Identity.create();
        c.check(RelayProtocol.validNumber(me.number) && AquaNumber.parse(AquaNumber.format(me.number)) == me.number
                && AquaNumber.parse(AquaNumber.code(me.number)) == me.number && AquaNumber.parse(AquaNumber.qrText(me.number)) == me.number,
                "An Aqua number reads back from digits, short code and QR text (" + AquaNumber.format(me.number) + ", " + AquaNumber.code(me.number) + ")");
        String digits = AquaNumber.format(me.number);
        int bad = 0;
        for (int p = 0; p < digits.length(); p++) {
            if (Character.isDigit(digits.charAt(p))) {
                char d = digits.charAt(p) == '9' ? '0' : (char) (digits.charAt(p) + 1);
                bad += AquaNumber.parse(digits.substring(0, p) + d + digits.substring(p + 1)) == 0 ? 1 : 0;
            }
        }
        c.check(bad == 15, "One wrong digit anywhere is noticed");
        PeerKeys.verified(me.number, me.signing.pub(), me.agreement.pub(), me.binding);
        c.check(refused(() -> PeerKeys.verified(me.number, you.signing.pub(), you.agreement.pub(), you.binding))
                && refused(() -> PeerKeys.verified(me.number, me.signing.pub(), you.agreement.pub(), me.binding)),
                "A relay cannot hand out other keys for a number");
        String s1 = Crypto.safetyCode(me.signing.pub(), me.agreement.pub(), you.signing.pub(), you.agreement.pub());
        c.check(s1.equals(Crypto.safetyCode(you.signing.pub(), you.agreement.pub(), me.signing.pub(), me.agreement.pub())) && s1.matches("(\\d{5} ){7}\\d{5}"),
                "Both sides see the same safety code (" + s1 + ")");
        c.check(RelayAddress.problem("wss://relay.example.com") == null && RelayAddress.problem("relay.example.com") == null
                && RelayAddress.problem("ws://localhost:8787") == null && RelayAddress.problem("ws://192.168.1.20:8787") == null
                && RelayAddress.problem("ws://relay.example.com") != null && RelayAddress.problem("ws://8.8.8.8") != null
                && RelayAddress.problem("https://relay.example.com") != null && RelayAddress.problem("") != null
                && RelayAddress.problem("ws://10.0.0.1.evil.com") != null, "Plain ws:// is only taken for this computer and private networks");
    }

    /** Friends, messages, presence and a call's signalling between whole clients. */
    public static void clients(Check c, String relay, Path dir) throws Exception {
        try (SocialPeer a = new SocialPeer(dir.resolve("a"), "Alex"); SocialPeer b = new SocialPeer(dir.resolve("b"), "Bo_99");
             SocialPeer m = new SocialPeer(dir.resolve("m"), "Mallory")) {
            c.check(a.core.snapshot().state() == Friend.State.OFF && a.core.snapshot().text().contains("relay"), "Without a relay it is off and says what is missing");
            a.connect(relay);
            b.connect(relay);
            m.connect(relay);
            c.check(waitFor(() -> a.online() && b.online() && m.online(), 15_000), "Three clients log in with their keys" + (a.online() ? "" : " (" + a.core.snapshot().text() + ")"));
            long bn = b.core.number(), an = a.core.number();
            c.check("Nobody with that number has used this relay yet".equals(a.core.add(Identity.create().number).get()), "Adding an unknown number explains itself");
            c.check(a.core.add(an).get() != null, "You cannot add yourself");

            // ---- requests: nothing gets through before they are accepted
            c.check(a.core.add(bn).get() == null && waitFor(() -> b.requests.size() == 1, 5000) && b.requests.get(0).name().equals("Alex"), "A friend request arrives");
            a.core.sendText(bn, "too early");
            a.core.calls().start(bn, false);
            Thread.sleep(300);
            c.check(b.messages.isEmpty() && b.core.call() == null && b.friend(a) == null && a.friend(b) == null, "No message, call or presence before the request is accepted");
            b.core.accept(an);
            c.check(waitFor(() -> a.friend(b) != null && b.friend(a) != null, 5000) && a.friend(b).name().equals("Bo_99"), "Accepting makes both friends");
            c.check(a.friend(b).safetyCode().equals(b.friend(a).safetyCode()), "Their safety codes agree");

            // ---- presence
            b.core.setPresence("In a world", "play.example.net", "play.example.net:25570");
            c.check(waitFor(() -> a.friend(b).online() && "play.example.net:25570".equals(a.friend(b).address()), 5000) && a.friend(b).status().equals("In a world"),
                    "Presence, server and join address arrive");
            b.core.updatePrefs(p -> p.allowJoin = false);
            c.check(waitFor(() -> a.friend(b).address() == null && a.friend(b).server() != null, 3000), "Turning joining off takes the address back");
            b.core.updatePrefs(p -> p.shareServer = false);
            c.check(waitFor(() -> a.friend(b).server() == null && a.friend(b).online(), 3000), "Turning the server off hides it");
            c.check(waitFor(() -> a.friend(b).verified() && b.friend(a).verified(), 25_000), "Names are proven through the session service");
            c.check(SocialPeer.SESSIONS.keySet().stream().allMatch(s -> s.matches("-?[0-9a-f]{30,41}")), "Proof ids have the shape of a login");

            // ---- messages
            a.core.sendText(bn, "Hello from another server");
            b.core.sendText(an, "Hi! \u00a7cno colours\u202e");
            c.check(waitFor(() -> b.messages.size() == 1 && a.messages.size() == 1, 5000) && b.messages.get(0).text().equals("Hello from another server")
                    && a.messages.get(0).text().equals("Hi! cno colours"), "Messages both ways, without control characters");
            c.check(waitFor(() -> state(a, bn) == ChatMessage.State.DELIVERED, 5000) && b.core.unread(an) == 1, "One tick becomes two: delivered, and unread on the other side");
            b.core.markRead(an);
            c.check(waitFor(() -> state(a, bn) == ChatMessage.State.READ, 5000) && b.core.unread(an) == 0, "Read is told once it was looked at");
            a.core.typing(bn);
            c.check(waitFor(() -> b.friend(a).typing(), 3000), "Typing shows");
            byte[] jpeg = Crypto.random(150_000);
            jpeg[0] = (byte) 0xFF;
            jpeg[1] = (byte) 0xD8;
            a.core.sendPicture(bn, jpeg, 640, 360);
            c.check(waitFor(() -> b.messages.size() == 2, 8000) && Arrays.equals(b.core.picture(b.messages.get(1).id()), jpeg), "A 150 KB picture arrives whole");

            // ---- a hostile relay
            byte[] sealed = b.wire.stream().filter(w -> w[0] == RelayProtocol.STORED).findFirst().orElseThrow();
            byte[] live = b.wire.stream().filter(w -> w[9] == 0x22).reduce((p, q) -> q).orElseThrow();
            byte[] hello = b.wire.stream().filter(w -> w[9] == 0x20 || w[9] == 0x21).findFirst().orElseThrow();
            long refused = b.core.rejected();
            int had = b.messages.size();
            b.events.binary(sealed);
            b.events.binary(live);
            b.events.binary(hello);
            c.check(waitFor(() -> b.core.rejected() == refused + 3, 3000) && b.messages.size() == had, "Repeated envelopes are refused: message, live data and handshake");
            boolean[] once = {true};
            b.meddle = w -> {
                if (w[0] == RelayProtocol.STORED && once[0]) {
                    once[0] = false;
                    w[w.length - 20] ^= 4;
                }
                return w;
            };
            a.core.sendText(bn, "changed on the way");
            c.check(waitFor(() -> b.core.rejected() == refused + 4, 3000) && b.messages.size() == had, "A changed envelope is refused");
            b.meddle = w -> w;
            byte[] forged = b.wire.get(b.wire.size() - 1).clone();
            java.nio.ByteBuffer.wrap(forged).putLong(1, m.core.number());
            b.events.binary(forged);
            c.check(waitFor(() -> b.core.rejected() == refused + 5, 3000), "An envelope with another sender's number is refused");
            String text = "a very secret sentence";
            int from = b.wire.size();
            a.core.sendText(bn, text);
            waitFor(() -> b.messages.size() == had + 1, 3000);
            c.check(b.wire.subList(from, b.wire.size()).stream().noneMatch(w -> new String(w, java.nio.charset.StandardCharsets.ISO_8859_1).contains("secret")),
                    "The relay sees no readable text");
            c.check(b.messages.size() == had + 1 && b.messages.get(had).text().equals(text), "The conversation goes on after the attacks");

            // ---- offline mailbox, reconnecting
            b.core.updatePrefs(p -> p.online = false);
            c.check(waitFor(() -> !a.friend(b).online(), 4000), "Leaving shows at once");
            a.core.sendText(bn, "read this later");
            waitFor(() -> state(a, bn) == ChatMessage.State.SENT, 3000);
            c.check(state(a, bn) == ChatMessage.State.SENT, "A message to someone away waits at the relay (one tick)");
            b.core.updatePrefs(p -> p.online = true);
            c.check(waitFor(() -> b.messages.size() == had + 2, 6000) && waitFor(() -> state(a, bn) == ChatMessage.State.DELIVERED, 6000), "It is delivered when they are back");
            a.link.close();
            a.events.closed("Test cut");
            c.check(waitFor(() -> !a.online(), 900), "A cut connection is noticed");
            a.core.sendText(bn, "written while offline");
            c.check(waitFor(() -> a.online() && b.messages.size() == had + 3, 15_000), "It reconnects by itself and sends what was waiting");
            c.check(waitFor(() -> a.friend(b).online() && b.friend(a).online(), 6000), "Friends see each other again after the cut");

            // ---- calls
            a.core.calls().start(bn, false);
            c.check(waitFor(() -> b.phase(Call.Phase.INCOMING) && a.phase(Call.Phase.RINGING), 6000), "A call rings on both sides");
            a.core.calls().sendSound(0, 0, new byte[60]);
            Thread.sleep(200);
            c.check(b.sounds.isEmpty(), "No sound passes before it is answered");
            b.core.calls().answer();
            c.check(waitFor(() -> a.phase(Call.Phase.ACTIVE) && b.phase(Call.Phase.ACTIVE), 4000), "Answering connects both");
            a.core.calls().setMine("avatar", false);
            waitFor(() -> b.core.call().source().equals("avatar"), 3000);
            for (int i = 0; i < 50; i++) {
                a.core.calls().sendSound(i, 1, new byte[70]);
                a.core.calls().sendPose(new byte[20]);
                Thread.sleep(4);
            }
            c.check(waitFor(() -> b.sounds.size() == 50 && b.poses.size() == 50, 4000) && b.sounds.get(49)[0] == 49, "Sound and avatar poses arrive in order");
            a.core.calls().setMine("game", true);
            waitFor(() -> b.core.call().theyAreMuted(), 3000);
            byte[] pic = Crypto.random(90_000);
            a.core.calls().sendPicture(pic);
            c.check(waitFor(() -> b.pictures.size() == 1, 4000) && Arrays.equals(b.pictures.get(0), pic) && b.core.call().theyAreMuted(), "Video pictures arrive whole; mute shows");
            m.core.add(bn).get();
            waitFor(() -> b.requests.size() == 2, 4000);
            b.core.accept(m.core.number());
            waitFor(() -> m.friend(b) != null, 4000);
            m.core.calls().start(bn, false);
            c.check(waitFor(() -> m.phase(Call.Phase.ENDED) && m.core.call().reason().contains("another call"), 8000), "A second caller hears that the line is busy");
            a.link.close();
            a.events.closed("Test cut");
            c.check(waitFor(a::online, 10_000) && waitFor(() -> {
                a.core.calls().sendSound(999, 1, new byte[10]);
                return b.sounds.get(b.sounds.size() - 1)[0] == 999;
            }, 6000) && a.phase(Call.Phase.ACTIVE) && b.phase(Call.Phase.ACTIVE), "A call survives a short cut");
            b.core.calls().hangUp();
            c.check(waitFor(() -> a.phase(Call.Phase.ENDED) && b.phase(Call.Phase.ENDED), 4000) && a.core.snapshot().recents().size() == 1, "Hanging up ends it on both sides and lists it");
            a.core.calls().start(bn, true);
            waitFor(() -> b.phase(Call.Phase.INCOMING), 5000);
            a.core.calls().hangUp();
            c.check(waitFor(() -> b.core.snapshot().missed() == 2, 5000), "A cancelled call is listed as missed, once");

            // ---- blocking and removing
            b.core.block(m.core.number());
            waitFor(() -> b.friend(m) == null, 2000);
            int before = b.messages.size();
            m.core.sendText(bn, "let me in");
            m.core.calls().start(bn, false);
            Thread.sleep(700);
            c.check(b.messages.size() == before && !b.phase(Call.Phase.INCOMING), "A blocked player reaches nothing");
            m.core.calls().hangUp();
            b.core.remove(an);
            c.check(waitFor(() -> a.friend(b) == null && b.friend(a) == null, 4000), "Removing a friend removes both sides");
            a.core.sendText(bn, "still there?");
            Thread.sleep(300);
            c.check(b.messages.size() == before, "... and ends all contact");

            // ---- finding players on the same server
            a.core.setFindTag("ab".repeat(16));
            Thread.sleep(200);
            c.check(b.core.find(List.of("ab".repeat(16))).get().isEmpty(), "Nobody can be found who has not allowed it");
            a.core.updatePrefs(p -> p.findable = true);
            c.check(waitFor(() -> {
                try {
                    return List.of(an).equals(b.core.find(List.of("ab".repeat(16))).get().get("ab".repeat(16)));
                } catch (Exception e) {
                    return false;
                }
            }, 4000), "A findable player is found by the shared tag");
            board(c, a.core, b.core);
            c.check(a.notices.stream().noneMatch(n -> n.contains("went wrong")) && b.notices.stream().noneMatch(n -> n.contains("went wrong")), "No client ran into an error" + a.notices + b.notices);
        }
        // ---- what is kept
        String file = Files.readString(dir.resolve("a/social.json"));
        boolean plain = false;
        try (var s = Files.walk(dir)) {
            for (Path p : s.filter(Files::isRegularFile).toList()) {
                plain |= new String(Files.readAllBytes(p), java.nio.charset.StandardCharsets.ISO_8859_1).contains("another server");
            }
        }
        c.check(!plain && file.contains("prefs"), "Conversations are not readable on disk");
        try (SocialPeer again = new SocialPeer(dir.resolve("a"), "Alex")) {
            c.check(again.core.prefs().relay.equals(relay) && again.core.snapshot().recents().size() == 2, "Identity, preferences and recents come back after a restart");
        }
    }

    private static ChatMessage.State state(SocialPeer p, long friend) {
        return p.core.chat(friend).stream().filter(m -> m.mine() && m.kind() != ChatMessage.Kind.CALL).reduce((x, y) -> y).map(ChatMessage::state).orElse(null);
    }

    public static void main(String[] args) throws Exception {
        int[] n = new int[2];
        Check c = (ok, what) -> {
            n[ok ? 0 : 1]++;
            System.out.println((ok ? "ok    " : "FAIL  ") + what);
        };
        crypto(c);
        Path dir = Files.createTempDirectory("aqua-social");
        if (args.length > 0) {
            clients(c, args[0], dir);
        } else {
            RelayServer.Options o = new RelayServer.Options();
            o.bind = "127.0.0.1";
            o.port = 0;
            try (RelayServer r = new RelayServer(o).start()) {
                clients(c, "ws://localhost:" + r.port(), dir);
            }
        }
        System.out.println(n[0] + " ok, " + n[1] + " failed");
        System.exit(n[1] > 0 ? 1 : 0);
    }
}
