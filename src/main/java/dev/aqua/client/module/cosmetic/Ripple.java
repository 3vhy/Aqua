package dev.aqua.client.module.cosmetic;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.Iterator;

/** Ripple: the ground answers your steps like still water. Visual only, and only you see it. */
public final class Ripple extends Module implements WorldEffect {
    private record Wave(Vec3d at, long start, float strength) {}

    private final ColorSetting color = add(new ColorSetting("color", "Colour", 0xFF9FC8FF, false, true));
    private final NumberSetting size = add(new NumberSetting("size", "Size", 1.5, 0.4, 2.5, 0.1).unit("blocks"));
    private final NumberSetting rings = add(new NumberSetting("rings", "Rings", 3, 1, 5, 1));
    private final NumberSetting time = add(new NumberSetting("time", "Duration", 1.1, 0.5, 2.5, 0.1).unit("s"));
    private final BoolSetting landing = add(new BoolSetting("landing", "Bigger when you land", true));
    private final ArrayDeque<Wave> waves = new ArrayDeque<>();
    private double lastX, lastZ, walked;
    private boolean left, ground;
    private float fell;
    private long made;

    public Ripple() {
        super("ripple", "Ripple", "Rings spread from every step, as if you walked on still water.", Category.PLAYER, false,
                "steps", "footsteps", "water", "rings", "walk");
    }

    /** Ripples started since launch (for the tests). */
    public long made() {
        return made;
    }

    @Override
    public void onWorldChange() {
        waves.clear();
        walked = 0;
    }

    private void start(double x, double y, double z, float strength) {
        made++;
        waves.addLast(new Wave(new Vec3d(x, y + 0.025, z), System.currentTimeMillis(), strength));
        while (waves.size() > 40) {
            waves.removeFirst();
        }
    }

    @Override
    public void onTick() {
        var p = mc.player;
        if (p == null) {
            return;
        }
        double dx = p.getX() - lastX, dz = p.getZ() - lastZ, d = Math.sqrt(dx * dx + dz * dz);
        lastX = p.getX();
        lastZ = p.getZ();
        boolean on = p.isOnGround();
        if (on && !ground && landing.on() && fell > 0.4f) {
            start(p.getX(), p.getY(), p.getZ(), Math.min(2.4f, 1.2f + fell * 0.25f));
        }
        fell = on ? 0 : Math.max(fell, (float) p.fallDistance);
        ground = on;
        if (!on || d > 3 || p.hasVehicle()) {
            walked = 0;
            return;
        }
        walked += d;
        if (walked > (p.isSprinting() ? 1.25 : 0.95)) {
            walked = 0;
            left = !left;
            double yaw = Math.toRadians(p.getYaw()), side = left ? 0.14 : -0.14;
            start(p.getX() + Math.cos(yaw) * side, p.getY(), p.getZ() + Math.sin(yaw) * side, p.isSneaking() ? 0.5f : 1f);
        }
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        if (waves.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        VertexConsumer vc = vcp.getBuffer(FxLayers.GLOW);
        int c = color.color(), n = rings.i();
        float k = Aqua.ui().effectIntensity.f();
        for (Iterator<Wave> it = waves.iterator(); it.hasNext(); ) {
            Wave w = it.next();
            float t = (now - w.start) / 1000f / time.f();
            if (t >= 1) {
                it.remove();
                continue;
            }
            for (int i = 0; i < n; i++) {
                float own = t * 1.35f - i * 0.16f;
                if (own <= 0 || own >= 1) {
                    continue;
                }
                float r = size.f() * w.strength * (1 - (1 - own) * (1 - own)), a = (1 - own) * (1 - own) * (1 - i * 0.18f) * Math.min(1.3f, k);
                float thick = 0.035f + 0.05f * own;
                // A bright crest with a soft slope on both sides.
                fx.ring(vc, w.at.x, w.at.y, w.at.z, r, thick, Colors.fade(Colors.lerp(c, 0xFFFFFFFF, 0.35f), a * 0.85f), 44);
                fx.ring(vc, w.at.x, w.at.y, w.at.z, r, thick * 3.2f, Colors.fade(c, a * 0.22f), 44);
            }
        }
    }
}
