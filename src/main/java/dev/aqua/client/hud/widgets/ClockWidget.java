package dev.aqua.client.hud.widgets;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudData;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.RowWidget;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;

/** Your computer's local time. */
public final class ClockWidget extends RowWidget {
    private final BoolSetting twelveHour = add(new BoolSetting("twelve_hour", "12-hour clock", false));
    private final BoolSetting session = add(new BoolSetting("session", "Session time", false)
            .describe("How long you've played, beside the time (also its own element: Session Timer)"));

    public ClockWidget() {
        super("clock", "Clock", "Local time.", Icon.CLOCK, false, Anchor.TOP_LEFT, 10, 182, "time", "playtime");
    }

    @Override
    protected String caption() {
        return java.time.LocalDate.now().format(DATE);
    }

    private static final java.time.format.DateTimeFormatter DATE = java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", java.util.Locale.ENGLISH);

    @Override
    protected void build(HudKit.Row r, boolean preview) {
        r.icon(Icon.CLOCK).value(HudData.clock(twelveHour.on()));
        if (session.on()) {
            r.dot().value(HudData.session(preview)).unit("session");
        }
    }
}
