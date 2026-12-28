package dev.aqua.client.hud.widgets;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.RowWidget;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;

import java.util.Locale;

/** How fast you are moving, in blocks a second. */
public final class SpeedWidget extends RowWidget {
    private final BoolSetting up = add(new BoolSetting("up", "Count up and down too", false).describe("Falling and flying upwards as well"));
    private float shown;
    private int age = -1;

    public SpeedWidget() {
        super("speedometer", "Speedometer", "How fast you are moving, in blocks a second.", Icon.GAUGE, false, Anchor.TOP_LEFT, 10, 250, "speed", "bps", "blocks per second");
    }

    @Override
    protected String caption() {
        return "Speed";
    }

    @Override
    protected void build(HudKit.Row r, boolean preview) {
        var p = MinecraftClient.getInstance().player;
        if (p == null) {
            shown = 5.61f;
        } else if (p.age != age) {
            age = p.age;
            Entity e = p.getRootVehicle();
            double x = e.getX() - e.lastX, y = up.on() ? e.getY() - e.lastY : 0, z = e.getZ() - e.lastZ;
            float now = (float) Math.sqrt(x * x + y * y + z * z) * 20;
            shown = now > 200 ? shown : shown + (now - shown) * 0.35f;
        }
        r.icon(Icon.GAUGE).value(String.format(Locale.ROOT, "%.1f", shown < 0.05f ? 0 : shown)).unit("blocks/s");
    }
}
