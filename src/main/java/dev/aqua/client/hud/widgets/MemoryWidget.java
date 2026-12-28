package dev.aqua.client.hud.widgets;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.RowWidget;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;

/** How much of the memory Minecraft may use is in use: {@code 59%} and a small bar. */
public final class MemoryWidget extends RowWidget {
    private final BoolSetting amount = add(new BoolSetting("amount", "In megabytes", false).describe("The amount beside the percentage"));
    private final Anim bar = new Anim(0f, 400f);

    public MemoryWidget() {
        super("memory", "Memory", "How full Minecraft's memory is.", Icon.MEMORY, true, Anchor.TOP_LEFT, 10, 224, "ram", "memory", "heap");
    }

    @Override
    protected String caption() {
        return "Memory";
    }

    @Override
    protected void build(HudKit.Row r, boolean preview) {
        Runtime rt = Runtime.getRuntime();
        long used = rt.totalMemory() - rt.freeMemory();
        float part = used / (float) rt.maxMemory();
        r.icon(Icon.MEMORY).value(Math.round(part * 100) + "%");
        if (amount.on()) {
            r.unit(used / 1048576L + " MB");
        }
        r.meter(bar.target(part).get());
    }
}
