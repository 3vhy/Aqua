package dev.aqua.client.social.video;

import java.util.function.Consumer;

/**
 * Something that makes moving pictures for a call. A webcam can be added with {@link Video#register};
 * an option is only offered for sources that exist.
 */
public interface VideoSource {
    /** "game" or "cam", as told to the other side. */
    String id();

    /** Starts making pictures. Called on the client thread, only after the player chose this source. */
    void start(Consumer<Frame> to);

    /** Asks for the next picture (the pace follows the connection); it may come later, on any thread. */
    void next();

    void stop();
}
