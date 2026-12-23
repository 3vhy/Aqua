package dev.aqua.client.trapping;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.render.Icon;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

/** How many TNT minecarts stand where you look, and in your trap zone. Counts only what you can see. */
public final class Carts extends TrapHud {
    private final NumberSetting goal = add(new NumberSetting("goal", "Enough at", 20, 0, 200, 1));

    public Carts() {
        super("minecart_counter", "Minecart Counter", "TNT minecarts", "Counts the TNT minecarts stacked where you look and in your trap zone, as far as you can see them.",
                Icon.BOX, Anchor.TOP_LEFT, 10, 200, 178, "tnt", "minecart", "cart", "stack", "count");
        goal.describe("The number turns green from here; 0 switches this off");
    }

    /** Carts in the stack nearest to the crosshair, or 0. */
    public static int atCrosshair(List<TntMinecartEntity> seen) {
        if (mc.player == null) {
            return 0;
        }
        Vec3d eye = mc.player.getEyePos();
        Vec3d look = mc.player.getRotationVec(1f);
        TntMinecartEntity best = null;
        double most = Math.cos(Math.toRadians(7));
        for (TntMinecartEntity c : seen) {
            Vec3d to = c.getBoundingBox().getCenter().subtract(eye);
            double dot = to.length() < 1.2 ? 1 : to.normalize().dotProduct(look);
            if (dot > most) {
                most = dot;
                best = c;
            }
        }
        int n = 0;
        if (best != null) {
            for (TntMinecartEntity c : seen) {
                n += c.squaredDistanceTo(best) < 1.1 ? 1 : 0;
            }
        }
        return n;
    }

    /** Carts in the trap zone, or -1 without a zone. */
    public static int inZone(List<TntMinecartEntity> seen) {
        Box z = TrapZone.get() == null ? null : TrapZone.get().box();
        if (z == null) {
            return -1;
        }
        int n = 0;
        for (TntMinecartEntity c : seen) {
            n += c.getBoundingBox().intersects(z) ? 1 : 0;
        }
        return n;
    }

    private int tone(int n) {
        return goal.i() > 0 && n >= goal.i() ? GOOD : 0;
    }

    @Override
    List<Row> rows(boolean sample) {
        ItemStack icon = new ItemStack(Items.TNT_MINECART);
        if (sample) {
            return List.of(new Row(icon, null, "Where you look", "24", GOOD, -1), new Row(null, Icon.CROSSHAIR, "In the zone", "24", GOOD, -1));
        }
        List<TntMinecartEntity> seen = Sight.carts();
        int here = atCrosshair(seen);
        int zone = inZone(seen);
        List<Row> out = new ArrayList<>();
        if (here > 0) {
            out.add(new Row(icon, null, "Where you look", String.valueOf(here), tone(here), goal.i() > 0 ? here / (float) goal.i() : -1));
        }
        if (zone > 0) {
            out.add(new Row(null, Icon.CROSSHAIR, "In the zone", String.valueOf(zone), tone(zone), -1));
        }
        return out;
    }
}
