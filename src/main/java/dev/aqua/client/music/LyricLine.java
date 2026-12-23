package dev.aqua.client.music;

/**
 * One line of a song.
 *
 * @param words when each part of the text starts, as pairs of {character index, time in ms}; empty when the
 *              lyrics only have line times
 */
public record LyricLine(long timeMs, String text, long[] words) {
    private static final long[] NONE = {};

    public LyricLine(long timeMs, String text) {
        this(timeMs, text, NONE);
    }
}
