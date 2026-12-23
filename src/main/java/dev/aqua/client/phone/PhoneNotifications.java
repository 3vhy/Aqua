package dev.aqua.client.phone;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** Banners on the phone (new message, incoming call, ...). The phone shows them; apps post them. */
public final class PhoneNotifications {
    public record Entry(String appId, String title, String text, long time, @Nullable Runnable onTap) {}

    private static final int KEEP = 40;
    private static final Deque<Entry> RECENT = new ArrayDeque<>();

    private PhoneNotifications() {}

    public static void post(String appId, String title, String text, @Nullable Runnable onTap) {
        post(appId, title, text, onTap, true);
    }

    /** {@code away}: may also be shown over the game while the phone is put away. */
    public static void post(String appId, String title, String text, @Nullable Runnable onTap, boolean away) {
        RECENT.addFirst(new Entry(appId, title, text, System.currentTimeMillis(), onTap));
        while (RECENT.size() > KEEP) {
            RECENT.removeLast();
        }
        dev.aqua.client.phone.os.PhoneOs.get().onNotification(RECENT.peekFirst(), away);
    }

    /** Removes one notification from the list. */
    public static void dismiss(Entry e) {
        RECENT.remove(e);
    }

    /** Newest first. */
    public static List<Entry> recent() {
        return List.copyOf(RECENT);
    }

    public static void clear() {
        RECENT.clear();
    }
}
