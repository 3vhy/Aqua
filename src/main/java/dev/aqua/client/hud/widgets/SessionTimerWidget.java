package dev.aqua.client.hud.widgets;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudData;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.RowWidget;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;

/** How long you've been in this world or on this server. */
public final class SessionTimerWidget extends RowWidget {
    private final BoolSetting label = add(new BoolSetting("label", "Label", true).describe("The word \"session\" after the time"));

    public SessionTimerWidget() {
        super("session_timer", "Session Timer", "How long you've been playing.", Icon.TIMER, false, Anchor.TOP_LEFT, 10, 246,
                "session", "playtime", "timer", "time played");
    }

    @Override
    protected String caption() {
        return "Session";
    }

    @Override
    protected void build(HudKit.Row r, boolean preview) {
        r.icon(Icon.TIMER).value(HudData.session(preview));
        if (label.on() && !size.is(Size.EXPANDED)) {
            r.unit("session");
        }
    }

    @Override
    public boolean hasContent() {
        return mc.world != null;
    }
}
