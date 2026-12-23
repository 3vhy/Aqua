package dev.aqua.client.social.core;

/**
 * One message in a conversation.
 *
 * @param text   the text, the sticker's name, or a call note
 * @param width  picture size (pictures only)
 */
public record ChatMessage(String id, boolean mine, long time, Kind kind, String text, State state, int width, int height) {
    public enum Kind { TEXT, STICKER, IMAGE, CALL }

    /** WAITING: not at the relay yet. SENT: the relay has it. DELIVERED and READ come from the friend. */
    public enum State { WAITING, SENT, DELIVERED, READ }

    ChatMessage with(State s) {
        return new ChatMessage(id, mine, time, kind, text, s, width, height);
    }
}
