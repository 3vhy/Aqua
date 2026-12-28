package dev.aqua.client.module.cosmetic;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.Particles;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.entity.Entity;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.List;

/** Where you hit something, drops of light splash away, fall and leave little rings on the ground. Visual only. */
public final class HitParticles extends Module implements WorldEffect {
    public enum Style implements EnumSetting.Displayable {
        SPLASH("Splash"), SPARKS("Sparks");
        final String l;

        Style(String l) {
            this.l = l;
        }

        @Override
        public String displayName() {
            return l;
        }
    }

    private static final class Drop {
        double x, y, z, floor;
        float vx, vy, vz, size, age, ring = -1;
    }

    private final EnumSetting<Style> style = add(new EnumSetting<>("style", "Style", Style.SPLASH));
    private final ColorSetting color = add(new ColorSetting("color", "Colour", 0xFF52E4F2, false, true));
    private final NumberSetting amount = add(new NumberSetting("amount", "Drops", 14, 4, 40, 1));
    private final Random random = Random.create();
    private final List<Drop> drops = new ArrayList<>();
    private final List<double[]> crowns = new ArrayList<>();
    private long last;

    public HitParticles() {
        super("hit_particles", "Hit Splash", "Drops of light splash from where you hit (only you see them).", Category.RENDER, false,
                "hit", "crit", "sparks", "particles", "splash", "hit particles");
    }

    public void onHit(Entity target) {
        int n = Math.round(amount.f() * Aqua.ui().effectIntensity.f());
        if (style.is(Style.SPARKS)) {
            for (int i = 0; i < n; i++) {
                float sp = 1.5f + random.nextFloat() * 2.5f;
                double a = random.nextDouble() * Math.PI * 2;
                Particles.spawn(target.getX(), target.getY() + target.getHeight() * 0.55, target.getZ(),
                        (float) Math.cos(a) * sp, 0.5f + random.nextFloat() * 2f, (float) Math.sin(a) * sp,
                        0.35f + random.nextFloat() * 0.3f, 0.04f + random.nextFloat() * 0.03f, color.color(), 6f, 3.5f);
            }
            return;
        }
        Vec3d at = mc.crosshairTarget instanceof EntityHitResult h && h.getEntity() == target ? h.getPos() : target.getEntityPos().add(0, target.getHeight() * 0.6, 0);
        Vec3d back = mc.player == null ? new Vec3d(0, 0, 1) : mc.player.getRotationVec(1).multiply(-1);
        crowns.add(new double[]{at.x, at.y, at.z, System.nanoTime() / 1e9, back.x, back.y, back.z});
        for (int i = 0; i < n * 2 && drops.size() < 260; i++) {
            Drop d = new Drop();
            double a = random.nextDouble() * Math.PI * 2;
            float out = 1.1f + random.nextFloat() * 1.9f;
            d.x = at.x;
            d.y = at.y;
            d.z = at.z;
            // Around the line of the blow, mostly back towards you.
            Vec3d side = back.crossProduct(new Vec3d(0, 1, 0)).normalize(), up = side.crossProduct(back).normalize();
            Vec3d v = back.multiply(0.5 + random.nextDouble() * 1.3).add(side.multiply(Math.cos(a) * out)).add(up.multiply(Math.sin(a) * out)).add(0, 1.3, 0);
            d.vx = (float) v.x;
            d.vy = (float) v.y;
            d.vz = (float) v.z;
            d.size = 0.022f + random.nextFloat() * random.nextFloat() * 0.055f;
            d.floor = target.getY() + 0.02;
            drops.add(d);
        }
    }

    /** Drops and rings on screen (for the tests). */
    public int drops() {
        return drops.size();
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        long now = System.nanoTime();
        float dt = last == 0 ? 0 : Math.min(0.05f, (now - last) / 1e9f);
        last = now;
        if (drops.isEmpty() && crowns.isEmpty()) {
            return;
        }
        int c = color.color(), white = Colors.lerp(c, 0xFFFFFFFF, 0.65f);
        VertexConsumer glow = vcp.getBuffer(FxLayers.GLOW);
        fx.sparks = vcp.getBuffer(FxLayers.spark());
        double t = now / 1e9;
        crowns.removeIf(k -> t - k[3] > 0.42);
        for (double[] k : crowns) {
            float s = (float) ((t - k[3]) / 0.42), e = 1 - (1 - s) * (1 - s);
            fx.spark(k[0], k[1], k[2], 0.35f * (1 - s) + 0.08f, Colors.fade(white, (1 - s) * 0.8f));
            // A crown of water opening towards you.
            Vec3d back = new Vec3d(k[4], k[5], k[6]), side = back.crossProduct(new Vec3d(0, 1, 0)).normalize(), up = side.crossProduct(back).normalize();
            Vec3d prev = null, prevOut = null;
            for (int i = 0; i <= 28; i++) {
                double a = Math.PI * 2 * i / 28;
                double r = 0.10 + 0.42 * e, tip = 0.10 + 0.22 * e * (1 + 0.45 * Math.sin(a * 7));
                Vec3d d = side.multiply(Math.cos(a)).add(up.multiply(Math.sin(a)));
                Vec3d in = new Vec3d(k[0], k[1], k[2]).add(d.multiply(r)), out = in.add(d.multiply(tip * 0.5)).add(back.multiply(tip));
                if (prev != null) {
                    quad(fx, glow, prev, in, out, prevOut, Colors.fade(c, (1 - s) * 0.55f), Colors.fade(white, 0));
                }
                prev = in;
                prevOut = out;
            }
        }
        for (int i = drops.size() - 1; i >= 0; i--) {
            Drop d = drops.get(i);
            d.age += dt;
            if (d.ring < 0) {
                d.vy -= 9.5f * dt;
                d.x += d.vx * dt;
                d.y += d.vy * dt;
                d.z += d.vz * dt;
                if (d.y <= d.floor) {
                    d.y = d.floor;
                    d.ring = 0;
                }
                Vec3d head = new Vec3d(d.x, d.y, d.z), tail = head.subtract(d.vx * 0.035, d.vy * 0.035, d.vz * 0.035);
                fx.ribbon(glow, tail, head, d.size * 0.2f, d.size, Colors.fade(c, 0), Colors.fade(c, 0.75f));
                fx.spark(d.x, d.y, d.z, d.size * 1.5f, Colors.fade(white, 0.95f));
                if (d.age > 2.2f) {
                    drops.remove(i);
                }
            } else {
                d.ring += dt / 0.5f;
                if (d.ring >= 1) {
                    drops.remove(i);
                    continue;
                }
                fx.ring(glow, d.x, d.y, d.z, 0.03f + d.ring * d.size * 5.5f, 0.022f, Colors.fade(c, (1 - d.ring) * 0.7f), 16);
            }
        }
    }

    private static void quad(Fx fx, VertexConsumer vc, Vec3d a, Vec3d b, Vec3d c, Vec3d d, int inner, int outer) {
        var m = fx.matrices.peek().getPositionMatrix();
        Vec3d o = fx.cam;
        vc.vertex(m, (float) (a.x - o.x), (float) (a.y - o.y), (float) (a.z - o.z)).color(inner);
        vc.vertex(m, (float) (b.x - o.x), (float) (b.y - o.y), (float) (b.z - o.z)).color(inner);
        vc.vertex(m, (float) (c.x - o.x), (float) (c.y - o.y), (float) (c.z - o.z)).color(outer);
        vc.vertex(m, (float) (d.x - o.x), (float) (d.y - o.y), (float) (d.z - o.z)).color(outer);
    }
}
