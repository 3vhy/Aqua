package dev.aqua.client.hud.widgets;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudData;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.RowWidget;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.util.TextUtil;
import dev.aqua.client.util.TpsTracker;

/** {@code 24 ms} with a graph of the last seconds; the server tick rate is optional. What is not known shows N/A. */
public final class NetworkWidget extends RowWidget {
    private final BoolSetting ping = add(new BoolSetting("ping", "Ping", true));
    private final BoolSetting graph = add(new BoolSetting("graph", "Ping graph", true).describe("How your ping changed lately; bars turn amber and red as it climbs")
            .visibleWhen(ping::on));
    private final BoolSetting tps = add(new BoolSetting("tps", "TPS", false).describe("Exact in singleplayer, estimated (~) on servers"));

    /** One sample a second, oldest first once full. */
    private final int[] history = new int[20];
    private int count;
    private int ticks;

    public NetworkWidget() {
        super("network", "Ping", "Your connection's ping.", Icon.WIFI, false, Anchor.TOP_LEFT, 10, 118,
                "ping", "latency", "tps", "tick", "network", "ping graph");
    }

    @Override
    public void onTick() {
        if (mc.world == null) {
            count = 0;
            return;
        }
        if (++ticks % 20 != 0) {
            return;
        }
        int p = HudData.ping();
        if (p < 0) {
            return;
        }
        if (count == history.length) {
            System.arraycopy(history, 1, history, 0, history.length - 1);
            count--;
        }
        history[count++] = p;
    }

    /** The samples taken so far (the newest last). */
    public int samples() {
        return count;
    }

    private float[] bars(boolean preview) {
        float[] v = new float[history.length];
        if (count == 0 && preview) {
            for (int i = 0; i < v.length; i++) {
                v[i] = 0.35f + 0.25f * (float) Math.sin(i * 0.9f);
            }
            return v;
        }
        // The scale starts at 60 ms, so a steady low ping draws a low, flat line.
        float top = 60f;
        for (int i = 0; i < count; i++) {
            top = Math.max(top, history[i]);
        }
        for (int i = 0; i < count; i++) {
            v[v.length - count + i] = history[i] / top;
        }
        return v;
    }

    /** Green is left to the accent: only a slow connection gets a colour of its own. */
    private static int tone(int ms) {
        return ms >= 250 ? 0xFFFF6B6B : ms >= 130 ? 0xFFFFC24B : 0;
    }

    @Override
    protected void build(HudKit.Row r, boolean preview) {
        int ms = HudData.ping();
        r.icon(Icon.WIFI, tone(ms));
        if (ping.on()) {
            String v = HudData.pingText(preview);
            r.value(v);
            if (!"N/A".equals(v)) {
                r.unit("ms");
            }
        }
        if (tps.on()) {
            if (!r.empty()) {
                r.dot();
            }
            double t = mc.world != null ? TpsTracker.tps() : (preview ? 20.0 : -1);
            if (t < 0) {
                r.value("N/A");
            } else {
                r.value((TpsTracker.exact() || mc.world == null ? "" : "~") + TextUtil.fmt1(t)).unit("TPS");
            }
        }
        if (ping.on() && graph.on() && (count > 1 || preview)) {
            r.graph(bars(preview));
        }
    }
}
