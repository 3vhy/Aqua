package dev.aqua.client.hud.widgets;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudData;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.client.gui.DrawContext;

/**
 * A quiet row across the top: ping, server address, clock and frame rate, each an accent icon and
 * a value, with no background (top centre).
 */
public final class StatusBarWidget extends HudWidget {
    private final BoolSetting ping = add(new BoolSetting("ping", "Ping", true));
    private final BoolSetting server = add(new BoolSetting("server", "Server address", true));
    private final BoolSetting clock = add(new BoolSetting("clock", "Clock", true));
    private final BoolSetting twelveHour = add(new BoolSetting("twelve_hour", "12-hour clock", false).visibleWhen(clock::on));
    private final BoolSetting fps = add(new BoolSetting("fps", "FPS", true));

    public StatusBarWidget() {
        super("status_bar", "Status Bar", "Ping, server, time and FPS in one row.", Icon.LIST, false, Anchor.TOP_CENTER, 0, 10,
                "status", "bar", "info bar", "top bar");
        background.withDefault(false);
        shadow.withDefault(true);
        hide(align);
    }

    private HudKit.Row row(boolean preview) {
        HudKit.Row r = HudKit.row(this).pad(6);
        boolean any = false;
        if (ping.on()) {
            String v = HudData.pingText(preview);
            r.icon(Icon.WIFI).value(v);
            if (!"N/A".equals(v)) {
                r.unit("ms");
            }
            any = true;
        }
        if (server.on()) {
            if (any) {
                r.space(18);
            }
            r.icon(Icon.SERVER).value(HudData.server(preview));
            any = true;
        }
        if (clock.on()) {
            if (any) {
                r.space(18);
            }
            r.icon(Icon.CLOCK).value(HudData.clock(twelveHour.on()));
            any = true;
        }
        if (fps.on()) {
            if (any) {
                r.space(18);
            }
            r.icon(Icon.PULSE).value(String.valueOf(mc.getCurrentFps())).unit("FPS");
            any = true;
        }
        if (!any) {
            r.muted("Status Bar");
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
