package dev.aqua.client.social;

import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.social.core.AquaNumber;
import dev.aqua.client.social.core.SocialCore;
import dev.aqua.client.social.ui.FriendsApp;
import dev.aqua.client.social.ui.MessagesApp;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Aqua friends across servers, as shown by the menu's Friends page and the phone. Client thread only;
 * every method returns at once.
 */
public final class Social {
    public enum State { OFF, CONNECTING, ONLINE, ERROR }

    /**
     * @param id       the friend's Aqua number
     * @param verified Mojang confirmed that this person owns the account name
     * @param server   where they play, if they share it, else null
     * @param canJoin  they allow friends to join and the server has an address
     */
    public record Friend(String id, String name, boolean verified, boolean online, String status, @Nullable String server, boolean canJoin) {}

    /** Someone who wants to be your friend. */
    public record Request(String id, String name, boolean verified) {}

    /** Aqua players found on this server by the last search. */
    private static Map<String, Long> nearby = Map.of();

    private Social() {}

    public static State state() {
        return State.valueOf(SocialClient.snapshot().state().name());
    }

    /** Why it is not online, in words for the player. */
    public static String stateText() {
        SocialCore c = SocialClient.core();
        return c == null ? "Calls and messages need a relay address. Add one under Friends > Network" : c.snapshot().text();
    }

    /** Turns the network on or off. Without a relay address it opens the page where one is entered. */
    public static void setOnline(boolean on) {
        SocialClient.start();
        SocialCore c = SocialClient.core();
        if (c == null || on && c.prefs().relay.isBlank()) {
            if (on) {
                openSetup();
            }
            return;
        }
        c.updatePrefs(p -> p.online = on);
    }

    /** Opens the page with the relay address and what friends may see. */
    public static void openSetup() {
        if (PhoneApps.byId("friends") instanceof FriendsApp a) {
            a.showNetwork();
            SocialClient.opener.accept(a);
        }
    }

    /** Your own Aqua number, to give to friends. */
    public static String myNumber() {
        SocialCore c = SocialClient.core();
        if (c == null) {
            SocialClient.start();
            return "";
        }
        return AquaNumber.format(c.number());
    }

    public static List<Friend> friends() {
        List<Friend> out = new ArrayList<>();
        for (dev.aqua.client.social.core.Friend f : SocialClient.snapshot().friends()) {
            out.add(new Friend(id(f.number()), f.name(), f.verified(), f.online(), f.online() ? f.status() : "Offline", f.server(), f.address() != null));
        }
        return out;
    }

    public static List<Request> requests() {
        // Nobody's name is proven before they are a friend.
        return SocialClient.snapshot().requests().stream().map(r -> new Request(id(r.number()), r.name(), false)).toList();
    }

    /** Sends a friend request to an Aqua number (or to an Aqua user in the tab list by name). Returns an error text or null. */
    @Nullable
    public static String add(String numberOrName) {
        SocialCore c = SocialClient.core();
        if (c == null || state() != State.ONLINE) {
            return stateText();
        }
        String s = numberOrName.trim();
        long n = AquaNumber.parse(s);
        if (n == 0) {
            for (Map.Entry<String, Long> e : nearby.entrySet()) {
                if (e.getKey().equalsIgnoreCase(s)) {
                    n = e.getValue();
                }
            }
        }
        if (n == 0) {
            // Ready for the next try.
            SocialClient.nearby().thenAccept(m -> nearby = m);
            return "Enter an Aqua number or code, or the name of an Aqua player on this server who lets others find them";
        }
        CompletableFuture<String> r = c.add(n);
        r.thenAccept(error -> {
            if (error != null) {
                net.minecraft.client.MinecraftClient.getInstance().execute(() -> SocialClient.notify("friends", "Friend request", error, null));
            }
        });
        return null;
    }

    public static void accept(String id) {
        with(id, SocialCore::accept);
    }

    public static void decline(String id) {
        with(id, SocialCore::decline);
    }

    public static void remove(String id) {
        with(id, SocialCore::remove);
    }

    /** Connects to the friend's server (the menu asks for confirmation first). */
    public static void join(Friend f) {
        dev.aqua.client.social.core.Friend x = SocialClient.friend(number(f.id()));
        if (x != null) {
            SocialClient.join(x);
        }
    }

    public static void message(Friend f) {
        openChat(number(f.id()));
    }

    /** Opens the conversation with a friend. */
    public static void openChat(long number) {
        if (PhoneApps.byId("messages") instanceof MessagesApp a) {
            a.chat(number);
            SocialClient.opener.accept(a);
        }
    }

    public static void call(Friend f, boolean video) {
        startCall(number(f.id()), video);
    }

    /** Calls a friend and shows the call. */
    public static void startCall(long number, boolean video) {
        SocialCore c = SocialClient.core();
        if (c == null || SocialClient.friend(number) == null) {
            return;
        }
        if (state() != State.ONLINE) {
            openSetup();
            return;
        }
        if (SocialClient.call() == null) {
            c.calls().start(number, video);
        }
        SocialClient.open(video ? "facetime" : "phone");
    }

    private static String id(long n) {
        return String.format(java.util.Locale.ROOT, "%015d", n);
    }

    private static long number(String id) {
        try {
            return Long.parseLong(id);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private interface Action {
        void run(SocialCore c, long number);
    }

    private static void with(String id, Action a) {
        SocialCore c = SocialClient.core();
        if (c != null) {
            a.run(c, number(id));
        }
    }
}
