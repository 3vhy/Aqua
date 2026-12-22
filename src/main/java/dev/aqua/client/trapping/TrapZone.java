package dev.aqua.client.trapping;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.notify.Notification;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.render.world.WorldText;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.KeySetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.StringSetting;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A place you mark yourself: two corners, or one spot with a size. While a player you can see stands
 * in it you get a cue. It only tells you; it presses, places and lights nothing.
 */
public final class TrapZone extends Module implements WorldEffect {
    private final KeySetting cornerA = add(new KeySetting("corner_a", "First corner key"));
    private final KeySetting cornerB = add(new KeySetting("corner_b", "Second corner key"));
    private final KeySetting spotKey = add(new KeySetting("spot", "Zone here key"));
    private final NumberSetting size = add(new NumberSetting("size", "Size of a spot", 2, 1, 16, 1).unit(" blocks"));
    private final BoolSetting cue = add(new BoolSetting("cue", "Notification", true));
    private final BoolSetting sound = add(new BoolSetting("sound", "Sound", true));
    private final BoolSetting outline = add(new BoolSetting("outline", "Show the zone", true));
    private final ColorSetting color = add(new ColorSetting("color", "Colour", 0xFF6FD6FF, false, true));
    private final StringSetting data = add(new StringSetting("data", "Saved zone", "", 200).visibleWhen(() -> false));

    @Nullable private BlockPos a;
    @Nullable private BlockPos b;
    private String dim = "";
    private String read = "";
    private List<String> inside = List.of();
    private long clearSince;
    private boolean told;

    public TrapZone() {
        super("trap_zone", "Trap Zone", "Mark a place and get a cue when a player you can see is in it. Never through walls, and it triggers nothing.",
                Category.TRAPPING, false, "trap", "zone", "area", "cue", "timing");
        add(new ActionSetting("here", "Zone around you", "Set", this::here));
        add(new ActionSetting("clear", "Remove the zone", "Clear", this::clear));
    }

    public static TrapZone get() {
        return Aqua.modules().get(TrapZone.class);
    }

    @Override
    public void onKeySetting(KeySetting k) {
        if (k == cornerA) {
            corner(true);
        } else if (k == cornerB) {
            corner(false);
        } else if (k == spotKey) {
            here();
        }
    }

    /** The block you look at, or the one you stand in. */
    private BlockPos pointed() {
        return mc.crosshairTarget instanceof BlockHitResult h && h.getType() == HitResult.Type.BLOCK ? h.getBlockPos().up() : mc.player.getBlockPos();
    }

    public void corner(boolean first) {
        if (mc.player == null) {
            return;
        }
        load();
        BlockPos p = pointed();
        if (!dim().equals(dim)) {
            a = b = null;
        }
        if (first) {
            a = p;
            b = b == null || far(a, b) ? p : b;
        } else {
            b = p;
            a = a == null || far(a, b) ? p : a;
        }
        store();
        Aqua.notifications().info("Trap Zone", (first ? "First" : "Second") + " corner set, " + describe());
    }

    /** Zones stay a sensible size. */
    private static boolean far(BlockPos p, BlockPos q) {
        return Math.abs(p.getX() - q.getX()) > 64 || Math.abs(p.getY() - q.getY()) > 64 || Math.abs(p.getZ() - q.getZ()) > 64;
    }

    /** A zone around the place you look at. */
    public void here() {
        if (mc.player == null) {
            return;
        }
        int r = size.i() - 1;
        BlockPos p = pointed();
        a = p.add(-r, 0, -r);
        b = p.add(r, Math.max(2, r), r);
        store();
        Aqua.notifications().info("Trap Zone", "Zone set, " + describe());
    }

    public void clear() {
        a = b = null;
        inside = List.of();
        told = false;
        read = "";
        data.set("");
    }

    private void store() {
        dim = dim();
        inside = List.of();
        told = false;
        read = a.getX() + "," + a.getY() + "," + a.getZ() + "," + b.getX() + "," + b.getY() + "," + b.getZ() + "," + dim + "," + place();
        data.set(read);
    }

    private void load() {
        if (data.get().equals(read)) {
            return;
        }
        read = data.get();
        a = b = null;
        String[] p = read.split(",", 8);
        try {
            if (p.length == 8 && mc.world != null) {
                BlockPos x = new BlockPos(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
                BlockPos y = new BlockPos(Integer.parseInt(p[3]), Integer.parseInt(p[4]), Integer.parseInt(p[5]));
                if (!far(x, y)) {
                    a = x;
                    b = y;
                    dim = p[6];
                }
            }
        } catch (NumberFormatException e) {
            a = b = null;
        }
    }

    private static String dim() {
        return mc.world == null ? "" : mc.world.getRegistryKey().getValue().toString();
    }

    private static String place() {
        return mc.getCurrentServerEntry() != null ? mc.getCurrentServerEntry().address.replace(',', ' ') : mc.getServer() != null ? "world" : "";
    }

    /** The zone in this world, or null. */
    @Nullable
    public Box box() {
        load();
        if (a == null || b == null || !dim.equals(dim()) || !read.endsWith("," + place())) {
            return null;
        }
        return new Box(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()), Math.max(a.getX(), b.getX()) + 1,
                Math.max(a.getY(), b.getY()) + 1, Math.max(a.getZ(), b.getZ()) + 1);
    }

    /** "5 x 3 x 5 blocks". */
    public String describe() {
        Box z = box();
        return z == null ? "no zone" : (int) z.getLengthX() + " x " + (int) z.getLengthY() + " x " + (int) z.getLengthZ() + " blocks";
    }

    /** Names of the players you can see in the zone now. */
    public List<String> inside() {
        return isEnabled() ? inside : List.of();
    }

    @Override
    protected void onDisable() {
        inside = List.of();
        told = false;
    }

    @Override
    public void onTick() {
        Box z = box();
        if (z == null || mc.player == null) {
            inside = List.of();
            return;
        }
        List<String> now = new ArrayList<>();
        for (AbstractClientPlayerEntity p : Sight.players()) {
            if (p.getBoundingBox().intersects(z)) {
                now.add(p.getGameProfile().name());
            }
        }
        inside = now;
        long t = System.currentTimeMillis();
        if (now.isEmpty()) {
            // Someone at the edge, or hidden for a moment, does not cause a string of cues.
            if (told && t - clearSince > 1200) {
                told = false;
            }
            return;
        }
        clearSince = t;
        if (!told) {
            told = true;
            if (cue.on()) {
                Aqua.notifications().push(new Notification("In the zone", String.join(", ", now), Icon.CROSSHAIR, Notification.Kind.WARNING, 2500, null, 1f));
            }
            if (sound.on()) {
                mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 0.8f, 1.6f);
            }
        }
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        Box z = box();
        if (!outline.on() || z == null || mc.player == null || mc.player.squaredDistanceTo(z.getCenter()) > 96 * 96) {
            return;
        }
        boolean hot = !inside.isEmpty();
        int c = hot ? 0xFF5FE3A1 : color.color();
        VertexConsumer vc = vcp.getBuffer(FxLayers.GLOW);
        double[] xs = {z.minX, z.maxX};
        double[] ys = {z.minY + 0.02, z.maxY};
        double[] zs = {z.minZ, z.maxZ};
        float w = hot ? 0.05f : 0.03f;
        for (double y : ys) {
            float f = y == ys[0] ? 0.9f : 0.4f;
            fx.line(vc, xs[0], y, zs[0], xs[1], y, zs[0], w, Colors.fade(c, f));
            fx.line(vc, xs[1], y, zs[0], xs[1], y, zs[1], w, Colors.fade(c, f));
            fx.line(vc, xs[1], y, zs[1], xs[0], y, zs[1], w, Colors.fade(c, f));
            fx.line(vc, xs[0], y, zs[1], xs[0], y, zs[0], w, Colors.fade(c, f));
        }
        for (double x : xs) {
            for (double q : zs) {
                fx.line(vc, x, ys[0], q, x, ys[1], q, w, Colors.fade(c, 0.5f));
            }
        }
        fx.box(vc, z.minX, z.minY, z.minZ, z.maxX, z.minY + 0.02, z.maxZ, Colors.fade(c, hot ? 0.22f : 0.10f));
        if (hot) {
            WorldText.draw(fx, vcp, "In the zone", z.getCenter().x, z.maxY + 0.7, z.getCenter().z, 0.42f, AquaFont.Weight.SEMIBOLD, 0xFFFFFFFF, c, 0.5f);
        }
    }
}
