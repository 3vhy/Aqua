package dev.aqua.client.trapping;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.render.world.WorldText;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.entity.Entity;
import net.minecraft.entity.TntEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The seconds left on lit TNT you can see, written above it. */
public final class Fuses extends Module implements WorldEffect {
    /** Lit TNT standing in one place. */
    public record Lit(double x, double y, double z, int fuse, int count, Entity one) {}

    private final NumberSetting distance = add(new NumberSetting("distance", "Show within", 48, 8, 96, 4).unit(" m"));
    private final BoolSetting carts = add(new BoolSetting("carts", "Lit TNT minecarts too", true));
    private static List<Lit> lit = List.of();
    private static int litAt = -1;

    public Fuses() {
        super("tnt_timers", "TNT Timers", "Shows the seconds left above lit TNT you can see.", Category.TRAPPING, false, "tnt", "fuse", "timer", "explosion", "minecart");
    }

    /** Lit TNT in sight, soonest first; TNT stacked in one place counts as one entry. Worked out once a tick. */
    public static List<Lit> lit() {
        if (mc.player == null || mc.world == null) {
            return List.of();
        }
        if (litAt == mc.player.age) {
            return lit;
        }
        litAt = mc.player.age;
        List<Lit> out = new ArrayList<>();
        int looked = 0;
        for (Entity e : mc.world.getEntities()) {
            int fuse = e instanceof TntEntity t ? t.getFuse() : e instanceof TntMinecartEntity c && c.isPrimed() ? c.getFuseTicks() : -1;
            if (fuse < 0) {
                continue;
            }
            boolean joined = false;
            for (int i = 0; i < out.size() && !joined; i++) {
                Lit l = out.get(i);
                if (Math.abs(l.fuse - fuse) <= 3 && l.one.squaredDistanceTo(e) < 0.8) {
                    out.set(i, new Lit(l.x, l.y, l.z, Math.min(l.fuse, fuse), l.count + 1, l.one));
                    joined = true;
                }
            }
            // A field of hundreds must not cost frames.
            if (!joined && looked++ < 120 && Sight.sees(e)) {
                out.add(new Lit(e.getX(), e.getY(), e.getZ(), fuse, 1, e));
            }
        }
        out.sort(java.util.Comparator.comparingInt(Lit::fuse));
        lit = out;
        return out;
    }

    public static String seconds(double ticks) {
        return String.format(Locale.ROOT, "%.1f s", Math.max(0, ticks) / 20);
    }

    static int tone(double ticks) {
        return ticks < 20 ? 0xFFFF6B81 : ticks < 45 ? 0xFFFFC04D : 0xFF7BE3B0;
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        if (mc.player == null) {
            return;
        }
        double max = distance.d() * distance.d();
        int n = 0;
        for (Lit l : lit()) {
            double d = mc.player.squaredDistanceTo(l.one);
            if (d > max || l.one instanceof TntMinecartEntity && !carts.on() || l.one.isRemoved() || n++ >= 40) {
                continue;
            }
            double left = l.fuse - fx.tickDelta;
            float h = (float) Math.max(0.28, Math.min(1.6, Math.sqrt(d) * 0.032));
            double x = l.one.lastX + (l.one.getX() - l.one.lastX) * fx.tickDelta;
            double y = l.one.lastY + (l.one.getY() - l.one.lastY) * fx.tickDelta;
            double z = l.one.lastZ + (l.one.getZ() - l.one.lastZ) * fx.tickDelta;
            WorldText.draw(fx, vcp, seconds(left) + (l.count > 1 ? "  x" + l.count : ""), x, y + 1.25 + h, z, h, AquaFont.Weight.BOLD, 0xFFFFFFFF, tone(left), 0.8f);
        }
    }
}
