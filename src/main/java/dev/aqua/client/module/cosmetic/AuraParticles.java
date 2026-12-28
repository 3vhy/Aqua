package dev.aqua.client.module.cosmetic;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.world.Particles;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.util.math.random.Random;

/**
 * Particles (reference video): soft light streaks and motes rise around you. Only you see them.
 */
public final class AuraParticles extends Module implements dev.aqua.client.render.world.WorldEffect {
    public enum Style implements EnumSetting.Displayable {
        COMETS("Circling lights"), STREAKS("Rising streaks"), MOTES("Glowing motes"), EMBERS("Embers");
        final String l;

        Style(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Style> style = add(new EnumSetting<>("aura_style", "Style", Style.COMETS));
    private final NumberSetting lights = add(new NumberSetting("lights", "Lights", 3, 1, 6, 1).visibleWhen(() -> style.is(Style.COMETS)));
    private final NumberSetting tail = add(new NumberSetting("tail", "Tail", 1.0, 0.3, 2.0, 0.1).visibleWhen(() -> style.is(Style.COMETS)));
    private final ColorSetting color = add(new ColorSetting("aura_colour", "Colour", 0xFFD9A6FF, false, true));
    private final NumberSetting amount = add(new NumberSetting("amount", "Amount", 3, 1, 10, 1).unit(" per tick").visibleWhen(() -> !style.is(Style.COMETS)));
    private final NumberSetting radius = add(new NumberSetting("radius", "Radius", 2.5, 0.8, 6, 0.1).unit(" blocks").visibleWhen(() -> !style.is(Style.COMETS)));
    private final Random random = Random.create();
    private long spawned;

    public AuraParticles() {
        super("particles", "Aura", "Soft light that lives around you, in four styles.", Category.COSMETICS, false,
                "particles", "aura", "ambient", "streaks", "motes", "embers");
    }

    /** Particles spawned (used by the in-game tests). */
    public long spawned() {
        return spawned;
    }

    @Override
    public void onTick() {
        if (mc.player == null) {
            return;
        }
        if (style.is(Style.COMETS)) {
            spawned++;
            return;
        }
        float budget = Aqua.ui().particleBudget();
        int n = Math.max(1, Math.round((float) amount.d() * Math.min(1.5f, budget)));
        for (int i = 0; i < n; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double r = 0.6 + random.nextDouble() * radius.d();
            double x = mc.player.getX() + Math.cos(a) * r, z = mc.player.getZ() + Math.sin(a) * r;
            double y = mc.player.getY() + random.nextDouble() * 0.6;
            int c = color.color();
            switch (style.get()) {
                case COMETS -> {
                }
                case STREAKS -> Particles.spawn(x, y, z, 0, 0.6f + random.nextFloat() * 0.5f, 0, 1.4f + random.nextFloat(), 0.045f, c, 0f, 0.2f);
                case MOTES -> Particles.spawn(x, y + random.nextDouble(), z, (float) (random.nextGaussian() * 0.05), 0.15f + random.nextFloat() * 0.2f,
                        (float) (random.nextGaussian() * 0.05), 2f + random.nextFloat(), 0.07f, c, 0f, 0.5f);
                case EMBERS -> Particles.spawn(x, y, z, (float) (random.nextGaussian() * 0.08), 0.35f + random.nextFloat() * 0.4f,
                        (float) (random.nextGaussian() * 0.08), 1.2f + random.nextFloat(), 0.05f, random.nextBoolean() ? 0xFFFF8A1F : 0xFFFFC24D, -0.1f, 0.8f);
            }
            spawned++;
        }
    }

    /** Where one of the circling lights was, some seconds ago. */
    private static net.minecraft.util.math.Vec3d orbit(net.minecraft.util.math.Vec3d feet, double t, int i, int n) {
        double turn = t * (2.5 + 0.23 * i) + i * Math.PI * 2 / n;
        double rise = t * 0.55 + i * 1.9;
        double r = 0.72 + 0.16 * Math.sin(t * 0.8 + i * 2.4);
        return feet.add(Math.cos(turn) * r, 0.95 + 0.80 * Math.sin(rise), Math.sin(turn) * r);
    }

    @Override
    public void renderWorld(dev.aqua.client.render.world.Fx fx, net.minecraft.client.render.VertexConsumerProvider vcp) {
        if (!style.is(Style.COMETS) || mc.player == null || mc.options.getPerspective().isFirstPerson()) {
            return;
        }
        var feet = mc.player.getLerpedPos(fx.tickDelta);
        double now = (System.nanoTime() / 1.0e9) % 10000.0;
        fx.sparks = vcp.getBuffer(dev.aqua.client.render.world.FxLayers.spark());
        var vc = vcp.getBuffer(dev.aqua.client.render.world.FxLayers.GLOW);
        int n = lights.get().intValue(), c = color.color(), hot = dev.aqua.client.render.Colors.lerp(c, 0xFFFFFFFF, 0.65f), parts = 26;
        for (int i = 0; i < n; i++) {
            var before = orbit(feet, now, i, n);
            fx.spark(before.x, before.y, before.z, 0.075f, dev.aqua.client.render.Colors.withAlpha(hot, 0.95f));
            fx.spark(before.x, before.y, before.z, 0.20f, dev.aqua.client.render.Colors.withAlpha(c, 0.35f));
            for (int k = 1; k <= parts; k++) {
                var at = orbit(feet, now - k * 0.032 * tail.d(), i, n);
                float a0 = 1f - (k - 1f) / parts, a1 = 1f - (float) k / parts;
                fx.ribbon(vc, before, at, 0.034f * a0, 0.034f * a1, dev.aqua.client.render.Colors.withAlpha(hot, 0.85f * a0 * a0), dev.aqua.client.render.Colors.withAlpha(c, 0.85f * a1 * a1));
                fx.ribbon(vc, before, at, 0.10f * a0, 0.10f * a1, dev.aqua.client.render.Colors.withAlpha(c, 0.22f * a0 * a0), dev.aqua.client.render.Colors.withAlpha(c, 0.22f * a1 * a1));
                before = at;
            }
        }
    }
}
