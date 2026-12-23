package dev.aqua.client.stream.chat;

/**
 * One chat message, already cleaned (see {@link ChatText}).
 *
 * @param userId     stable id of the author on that platform (lower-case name where there is none)
 * @param color      the author's name colour, or 0
 * @param history    sent before Aqua connected: shown, but never counts as a command
 * @param id         the platform's message id, or ""
 */
public record ChatMessage(Platform platform, String userId, String name, String text, int color,
                          boolean moderator, boolean owner, boolean subscriber, boolean history, String id, long time) {
    public String key() {
        return platform.name() + ":" + userId;
    }

    public static ChatMessage simple(Platform p, String name, String text) {
        String n = ChatText.name(name);
        return new ChatMessage(p, n.toLowerCase(java.util.Locale.ROOT), n, ChatText.message(text), 0, false, false, false, false, "",
                System.currentTimeMillis());
    }
}
