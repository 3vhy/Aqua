package dev.aqua.client.hud.widgets;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudData;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.client.gui.DrawContext;

/** Your computer's local time. */
public final class ClockWidget extends HudWidget {
    private final BoolSetting twelveHour = add(new BoolSetting("twelve_hour", "12-hour clock", false));
    private final BoolSetting session = add(new BoolSetting("session", "Session time", false)
            .describe("How long you've played, beside the time (also its own element: Session Timer)"));

    public ClockWidget() {
        super("clock", "Clock", "Local time.", Icon.CLOCK, false, Anchor.TOP_LEFT, 10, 182, "time", "playtime");
        hide(align);
    }

    private HudKit.Row row(boolean preview) {
        HudKit.Row r = HudKit.row(this).icon(Icon.CLOCK).value(HudData.clock(twelveHour.on()));
        if (session.on()) {
            r.dot().value(HudData.session(preview)).unit("session");
        }
        return r;
    }

    @Override
    public float width(boolean preview) {
        return row(preview).width();
    }

    @Override
    public float height(boolean preview) {
        return HudKit.PILL_H;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        row(preview).draw(ctx, 0, 0, true, alpha);
    }
}
