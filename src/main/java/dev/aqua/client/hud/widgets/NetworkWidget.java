package dev.aqua.client.hud.widgets;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudData;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.util.TextUtil;
import dev.aqua.client.util.TpsTracker;
import net.minecraft.client.gui.DrawContext;

/** "24 ms": your ping; the server tick rate is optional. Values that are not available show N/A. */
public final class NetworkWidget extends HudWidget {
    private final BoolSetting ping = add(new BoolSetting("ping", "Ping", true));
    private final BoolSetting tps = add(new BoolSetting("tps", "TPS", false).describe("Exact in singleplayer, estimated (~) on servers"));

    public NetworkWidget() {
        super("network", "Ping", "Your connection's ping.", Icon.WIFI, false, Anchor.TOP_LEFT, 10, 118,
                "ping", "latency", "tps", "tick", "network");
        hide(align);
    }

    private HudKit.Row row(boolean preview) {
        HudKit.Row r = HudKit.row(this).icon(Icon.WIFI);
        boolean first = true;
        if (ping.on()) {
            String v = HudData.pingText(preview);
            r.value(v);
            if (!"N/A".equals(v)) {
                r.unit("ms");
            }
            first = false;
        }
        if (tps.on()) {
            if (!first) {
                r.dot();
            }
            double t = mc.world != null ? TpsTracker.tps() : (preview ? 20.0 : -1);
            if (t < 0) {
                r.value("N/A");
            } else {
                r.value((TpsTracker.exact() || mc.world == null ? "" : "~") + TextUtil.fmt1(t)).unit("TPS");
            }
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
