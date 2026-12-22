package dev.aqua.client.web;

import java.util.function.BiConsumer;

/** A question from a page ({@code alert}, {@code confirm}, {@code prompt}). The page waits until it is answered. */
public final class WebDialog {
    public enum Kind { ALERT, CONFIRM, PROMPT }

    private final Kind kind;
    private final String site;
    private final String message;
    private final String defaultText;
    private final BiConsumer<Boolean, String> reply;
    private boolean answered;
    final long opened = System.nanoTime();

    WebDialog(Kind kind, String site, String message, String defaultText, BiConsumer<Boolean, String> reply) {
        this.kind = kind;
        this.site = site;
        this.message = message.length() > 600 ? message.substring(0, 600) + "…" : message;
        this.defaultText = defaultText;
        this.reply = reply;
    }

    public Kind kind() {
        return kind;
    }

    public String site() {
        return site;
    }

    public String message() {
        return message;
    }

    public String defaultText() {
        return defaultText;
    }

    /** Answers once; later calls do nothing. {@code text} is only used by prompts. */
    public synchronized void answer(boolean ok, String text) {
        if (!answered) {
            answered = true;
            reply.accept(ok, text == null ? "" : text);
        }
    }
}
