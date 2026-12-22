package dev.aqua.client.hud.widgets;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.util.CpsTracker;
import net.minecraft.client.gui.DrawContext;

/** Left | right clicks per second, counted from your own real clicks only. */
public final class CpsWidget extends HudWidget {
    private final BoolSetting right = add(new BoolSetting("right", "Right clicks", true));

    public CpsWidget() {
        super("cps", "CPS", "Your left and right clicks per second.", Icon.MOUSE, false, Anchor.TOP_LEFT, 10, 150,
                "clicks", "cps", "mouse");
        hide(align);
    }

    private HudKit.Row row() {
        HudKit.Row r = HudKit.row(this).icon(Icon.MOUSE).value(String.valueOf(CpsTracker.left()));
        if (right.on()) {
            r.muted("|").value(String.valueOf(CpsTracker.right()));
        }
        return r.unit("CPS");
    }

    @Override
    public float width(boolean preview) {
        return row().width();
    }

    @Override
    public float height(boolean preview) {
        return HudKit.PILL_H;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        row().draw(ctx, 0, 0, true, alpha);
    }
}
