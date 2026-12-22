package dev.aqua.client.phone;

import dev.aqua.client.render.Icon;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Things in progress shown in the island at the top of the phone (a call, a timer). Client thread only. */
public final class PhoneIsland {
    /** @param text read every frame: a running clock, a name */
    public record Activity(String id, Icon icon, int color, Supplier<String> text, @Nullable Runnable onTap) {}

    private static final Map<String, Activity> LIVE = new LinkedHashMap<>();

    private PhoneIsland() {}

    public static void show(Activity a) {
        LIVE.put(a.id(), a);
    }

    public static void hide(String id) {
        LIVE.remove(id);
    }

    /** The activity to show now (the one added last), or null. */
    @Nullable
    public static Activity current() {
        Activity last = null;
        for (Activity a : LIVE.values()) {
            last = a;
        }
        return last;
    }
}
