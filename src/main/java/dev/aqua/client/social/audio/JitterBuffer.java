package dev.aqua.client.social.audio;

import org.jetbrains.annotations.Nullable;

import java.util.TreeMap;

/**
 * Evens out the uneven arrival of sound frames. It waits until a few frames are there, hands out one
 * every 20 ms, bridges short gaps and catches up when too much has piled up.
 */
public final class JitterBuffer {
    /** What to play next. {@code LOST} frames are to be guessed by the decoder. */
    public enum Next { NOTHING, FRAME, LOST }

    /** This frame ends a stretch of speech: silence follows, not loss. */
    public static final int LAST = 2;
    private static final int MOST = 50;

    private record Item(int flags, byte[] data) {}

    private final TreeMap<Integer, Item> items = new TreeMap<>();
    private boolean playing;
    private boolean started;
    private int next;
    private int depth = 3;
    private int lost;
    private int calm;
    private byte @Nullable [] frame;
    private long firstAt;

    public synchronized void put(int sequence, int flags, byte[] data, long now) {
        if (started && sequence - next < 0 && next - sequence < 1000) {
            // Too late to be heard. A much smaller number means that the sender started again.
            return;
        }
        if (started && Math.abs((long) sequence - next) >= 1000) {
            reset();
        }
        if (items.isEmpty()) {
            firstAt = now;
        }
        items.put(sequence, new Item(flags, data));
        while (items.size() > MOST) {
            items.pollFirstEntry();
        }
    }

    public synchronized Next pull(long now) {
        frame = null;
        if (!playing) {
            boolean whole = !items.isEmpty() && (items.lastEntry().getValue().flags & LAST) != 0;
            if (items.isEmpty() || items.size() < depth && !whole && now - firstAt < depth * 20L + 40) {
                return Next.NOTHING;
            }
            playing = started = true;
            next = items.firstKey();
            lost = 0;
        }
        while (items.size() > depth + 6) {
            // Behind: skip one frame now rather than talk late for the rest of the call.
            items.pollFirstEntry();
            next = items.firstKey();
        }
        Item i = items.remove(next);
        if (i != null) {
            next++;
            lost = 0;
            frame = i.data;
            if (++calm > 500 && depth > 2) {
                calm = 0;
                depth--;
            }
            if ((i.flags & LAST) != 0) {
                playing = false;
            }
            return Next.FRAME;
        }
        calm = 0;
        if (++lost > 5) {
            // The gap is too long to guess: wait again, a little longer than before.
            playing = false;
            depth = Math.min(10, depth + 1);
            if (!items.isEmpty()) {
                firstAt = now;
            }
            return Next.NOTHING;
        }
        next++;
        return Next.LOST;
    }

    /** The frame of the last {@link #pull}. */
    public byte @Nullable [] frame() {
        return frame;
    }

    public synchronized int waiting() {
        return items.size();
    }

    public synchronized void reset() {
        items.clear();
        playing = started = false;
        lost = calm = 0;
        depth = 3;
    }
}
