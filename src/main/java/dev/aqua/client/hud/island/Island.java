package dev.aqua.client.hud.island;

import dev.aqua.client.render.Icon;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * What the Island shows besides music and notifications. Any part of Aqua can post here, from any
 * thread; nothing appears unless the player has the Island element on.
 *
 * <p>Use {@link #toast} for something that happened (shown for a few seconds), and {@link #post} for
 * something that goes on: a live activity stays until {@link #end}, and posting the same id again
 * updates it in place. The highest priority shows; among equals, the newest.
 */
public final class Island {
    private Island() {}

    public static final int LOW = 0;
    public static final int NORMAL = 10;
    public static final int HIGH = 20;

    /**
     * One thing on the Island.
     *
     * @param id       names the activity; posting an id again replaces it without a new entrance
     * @param tone     colour of its icon tile and progress (0 = the accent)
     * @param subtitle second line; may be empty
     * @param trailing short text at the right end, such as a time; may be empty
     * @param progress 0..1 draws a ring, a negative value draws none
     * @param until    when it leaves by itself ({@link System#currentTimeMillis}), 0 = when ended
     */
    public record Activity(String id, Icon icon, int tone, String title, String subtitle, String trailing, float progress, int priority, long until) {
        boolean over() {
            return until > 0 && System.currentTimeMillis() > until;
        }
    }

    private static final int MAX = 12;
    private static final List<Activity> LIVE = new ArrayList<>();
    private static long serial;

    /** Shows a message for {@code ms} milliseconds. */
    public static void toast(Icon icon, int tone, String title, String subtitle, long ms) {
        synchronized (LIVE) {
            post(new Activity("toast#" + serial++, icon, tone, title, subtitle, "", -1f, HIGH, System.currentTimeMillis() + Math.max(500, ms)));
        }
    }

    /** Shows or updates a live activity. */
    public static void post(Activity a) {
        synchronized (LIVE) {
            for (int i = 0; i < LIVE.size(); i++) {
                if (LIVE.get(i).id.equals(a.id)) {
                    LIVE.set(i, a);
                    return;
                }
            }
            LIVE.add(a);
            if (LIVE.size() > MAX) {
                LIVE.remove(0);
            }
        }
    }

    /** Takes a live activity off the Island. */
    public static void end(String id) {
        synchronized (LIVE) {
            LIVE.removeIf(a -> a.id.equals(id));
        }
    }

    /** What to show now, or null. */
    @Nullable
    public static Activity current() {
        synchronized (LIVE) {
            Activity best = null;
            for (int i = LIVE.size() - 1; i >= 0; i--) {
                Activity a = LIVE.get(i);
                if (a.over()) {
                    LIVE.remove(i);
                } else if (best == null || a.priority > best.priority) {
                    best = a;
                }
            }
            return best;
        }
    }
}
