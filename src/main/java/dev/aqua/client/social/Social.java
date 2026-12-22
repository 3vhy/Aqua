package dev.aqua.client.social;

import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Aqua friends across servers, as shown by the menu's Friends page and the phone. Stub: the phone
 * network fills this in. Client thread only; every method returns at once.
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

    private Social() {}

    public static State state() {
        return State.OFF;
    }

    /** Why it is not online, in words for the player. */
    public static String stateText() {
        return "The Aqua network is off";
    }

    /** Turns the network on or off. */
    public static void setOnline(boolean on) {}

    /** Your own Aqua number, to give to friends. */
    public static String myNumber() {
        return "";
    }

    public static List<Friend> friends() {
        return List.of();
    }

    public static List<Request> requests() {
        return List.of();
    }

    /** Sends a friend request to an Aqua number (or to an Aqua user in the tab list by name). Returns an error text or null. */
    @Nullable
    public static String add(String numberOrName) {
        return stateText();
    }

    public static void accept(String id) {}

    public static void decline(String id) {}

    public static void remove(String id) {}

    /** Connects to the friend's server (the menu asks for confirmation first). */
    public static void join(Friend f) {}

    public static void message(Friend f) {}

    public static void call(Friend f, boolean video) {}
}
