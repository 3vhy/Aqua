package dev.aqua.client.hud.widgets;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudData;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.client.gui.DrawContext;

/** How long you've been in this world or on this server. */
public final class SessionTimerWidget extends HudWidget {
    private final BoolSetting label = add(new BoolSetting("label", "Label", true).describe("The word \"session\" after the time"));

    public SessionTimerWidget() {
        super("session_timer", "Session Timer", "How long you've been playing.", Icon.TIMER, false, Anchor.TOP_LEFT, 10, 246,
                "session", "playtime", "timer", "time played");
        hide(align);
    }

    private HudKit.Row row(boolean preview) {
        HudKit.Row r = HudKit.row(this).icon(Icon.TIMER).value(HudData.session(preview));
        if (label.on()) {
            r.unit("session");
        }
        return r;
    }

    @Override
    public boolean hasContent() {
        return mc.world != null;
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
