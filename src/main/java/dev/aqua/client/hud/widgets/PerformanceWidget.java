package dev.aqua.client.hud.widgets;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.util.FrameStats;
import dev.aqua.client.util.TextUtil;
import net.minecraft.client.gui.DrawContext;

/** {@code ⌁ 60 FPS ▮▮▮▮}: frame rate with a tiny live bar graph; frame time and memory optional. */
public final class PerformanceWidget extends HudWidget {
    private final BoolSetting graph = add(new BoolSetting("graph", "Live graph", true).describe("The last few seconds of frame rate as tiny bars"));
    private final BoolSetting frameTime = add(new BoolSetting("frame_time", "Frame time", false));
    private final BoolSetting memory = add(new BoolSetting("memory", "Memory", false));

    public PerformanceWidget() {
        super("performance", "FPS", "Frame rate with a live graph.", Icon.PULSE, true, Anchor.TOP_LEFT, 10, 48,
                "fps", "frames", "ram", "memory", "frame time", "performance");
        hide(align);
    }

    private HudKit.Row row() {
        HudKit.Row r = HudKit.row(this).icon(Icon.PULSE).value(String.valueOf(mc.getCurrentFps())).unit("FPS");
        if (frameTime.on()) {
            r.dot().value(TextUtil.fmt1(FrameStats.frameTimeMs())).unit("ms");
        }
        if (memory.on()) {
            Runtime rt = Runtime.getRuntime();
            long used = (rt.totalMemory() - rt.freeMemory()) / 1048576L;
            long max = rt.maxMemory() / 1048576L;
            r.dot().value(used + " / " + max).unit("MB");
        }
        if (graph.on()) {
            r.graph(FrameStats.history(20));
        }
        return r;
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
