package dev.aqua.client.hud.widgets;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.RowWidget;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.util.CpsTracker;

/** Left and right clicks per second, counted from your own real clicks only. */
public final class CpsWidget extends RowWidget {
    private final BoolSetting right = add(new BoolSetting("right", "Right clicks", true));

    public CpsWidget() {
        super("cps", "CPS", "Your left and right clicks per second.", Icon.MOUSE, false, Anchor.TOP_LEFT, 10, 150,
                "clicks", "cps", "mouse");
    }

    @Override
    protected String caption() {
        return right.on() ? "Left | right clicks" : "Clicks per second";
    }

    @Override
    protected void build(HudKit.Row r, boolean preview) {
        r.icon(Icon.MOUSE).value(String.valueOf(CpsTracker.left()));
        if (right.on()) {
            r.muted("|").value(String.valueOf(CpsTracker.right()));
        }
        r.unit("CPS");
    }
}
