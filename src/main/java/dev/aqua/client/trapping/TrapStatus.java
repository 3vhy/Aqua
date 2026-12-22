package dev.aqua.client.trapping;

import dev.aqua.client.Aqua;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** One small board with the state of your trap: the zone, the carts in it, lit TNT, your timer and the last death. */
public final class TrapStatus extends TrapHud {
    private final BoolSetting deaths = add(new BoolSetting("deaths", "Last death", true));
    private final BoolSetting fuse = add(new BoolSetting("fuse", "Lit TNT", true));

    public TrapStatus() {
        super("trap_status", "Trap Status", "Trap", "Your trap at a glance: zone, minecarts, lit TNT, timer and the last death.",
                Icon.LIST, Anchor.TOP_LEFT, 10, 90, 208, "trap", "board", "status", "zone");
        deaths.describe("Needs Death Alerts");
    }

    @Override
    List<Row> rows(boolean sample) {
        if (sample) {
            return List.of(Row.of(Icon.CROSSHAIR, "Steve", "In the zone", GOOD), Row.of(new ItemStack(Items.TNT_MINECART), "Minecarts in the zone", "24"),
                    Row.of(Icon.TIMER, "Lit TNT", "2.4 s", WARN));
        }
        List<Row> out = new ArrayList<>();
        TrapZone z = TrapZone.get();
        if (z.isEnabled() && z.box() != null) {
            List<String> in = z.inside();
            out.add(in.isEmpty() ? Row.of(Icon.CROSSHAIR, "Zone", "Nobody seen", 0) : Row.of(Icon.CROSSHAIR, String.join(", ", in), "In the zone", GOOD));
            int carts = Carts.inZone(Sight.carts());
            if (carts > 0) {
                out.add(Row.of(new ItemStack(Items.TNT_MINECART), "Minecarts in the zone", String.valueOf(carts)));
            }
        }
        if (fuse.on() && !Fuses.lit().isEmpty()) {
            Fuses.Lit l = Fuses.lit().get(0);
            int n = Fuses.lit().stream().mapToInt(Fuses.Lit::count).sum();
            out.add(Row.of(Icon.TIMER, n == 1 ? "Lit TNT" : n + " lit TNT", Fuses.seconds(l.fuse()), Fuses.tone(l.fuse())));
        }
        RailTimer t = RailTimer.get();
        if (t.isEnabled() && t.running()) {
            out.add(Row.of(Icon.CLOCK, "Countdown", String.format(Locale.ROOT, "%.1f s", t.left()), 0));
        }
        if (deaths.on() && Aqua.modules().byId("death_alerts").isEnabled() && !DeathAlerts.deaths().isEmpty()) {
            DeathAlerts.Death d = DeathAlerts.deaths().get(0);
            long ago = System.currentTimeMillis() - d.at();
            if (ago < 180_000) {
                out.add(Row.of(Icon.SKULL, d.who() + " died", ago < 60_000 ? ago / 1000 + " s ago" : ago / 60_000 + " min ago", 0));
            }
        }
        return out;
    }
}
