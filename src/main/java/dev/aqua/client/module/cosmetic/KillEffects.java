package dev.aqua.client.module.cosmetic;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.Particles;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Plays an effect where something you hit dies: lightning, a rising soul, a burst, a splash, hearts or
 * fireworks. Purely visual and local (nobody else sees or hears it); it never affects combat.
 */
public final class KillEffects extends Module implements WorldEffect {
    public enum Effect implements EnumSetting.Displayable {
        LIGHT("Drifting light"), LIGHTNING("Lightning"), SOUL("Soul"), BURST("Burst"), BLOOD("Blood splash"), HEARTS("Hearts"), FIREWORK("Firework");
        final String l;

        Effect(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Effect> effect = add(new EnumSetting<>("effect", "Effect", Effect.LIGHT));
    private final ColorSetting color = add(new ColorSetting("color", "Colour", 0xFF52E4F2, false, true));
    private final BoolSetting sound = add(new BoolSetting("sound", "Play a sound (only you hear it)", true));
    private final BoolSetting playersOnly = add(new BoolSetting("players_only", "Players only", false));

    private final Map<Integer, Long> recentlyHit = new HashMap<>();
    private final Random random = Random.create();

    /** On a mob that is turning into light: its id. */
    public static final net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey<Integer> KEY = net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey.create(() -> "aqua:dissolving");
    private static final int GRAINS = 620;
    private static final float LIGHT_TIME = 3.4f;

    /** A body coming apart: where each grain of light starts, and how it wanders. */
    private static final class Body {
        final long start = System.currentTimeMillis();
        final Vec3d pos;
        final float height, width;
        double[] at;
        float[] seed;

        Body(Vec3d pos, float height, float width) {
            this.pos = pos;
            this.height = height;
            this.width = width;
        }

        float age() {
            return (System.currentTimeMillis() - start) / 1000f;
        }
    }

    private final Map<Integer, Body> bodies = new HashMap<>();
    private int loose = -1;

    public boolean dissolves(int id) {
        return bodies.containsKey(id);
    }

    /** Grains of light in the air (for the tests). */
    public int grains() {
        int n = 0;
        for (Body b : bodies.values()) {
            n += b.at == null ? 0 : b.at.length / 3;
        }
        return n;
    }

    /** Takes the body's own shape at the moment it falls; from then on only its light is drawn. */
    @SuppressWarnings("unchecked")
    public static boolean dissolve(net.minecraft.client.render.entity.state.LivingEntityRenderState state, net.minecraft.client.model.Model<?> model, net.minecraft.client.util.math.MatrixStack matrices) {
        Integer id = state.getData(KEY);
        KillEffects k = id == null ? null : Aqua.modules().get(KillEffects.class);
        Body b = k == null ? null : k.bodies.get(id);
        if (b == null) {
            return false;
        }
        if (b.at == null) {
            ((net.minecraft.client.model.Model<Object>) model).setAngles(state);
            List<float[]> boxes = new ArrayList<>();
            List<org.joml.Matrix4f> poses = new ArrayList<>();
            float[] all = {0};
            model.getRootPart().forEachCuboid(matrices, (e, path, i, c) -> {
                float x = (c.maxX - c.minX) / 16, y = (c.maxY - c.minY) / 16, z = (c.maxZ - c.minZ) / 16, area = x * y + y * z + z * x;
                all[0] += area;
                boxes.add(new float[]{c.minX / 16, c.minY / 16, c.minZ / 16, x, y, z, all[0]});
                poses.add(new org.joml.Matrix4f(e.getPositionMatrix()));
            });
            if (boxes.isEmpty()) {
                return false;
            }
            Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
            Random r = k.random;
            double[] at = new double[GRAINS * 3];
            org.joml.Vector3f p = new org.joml.Vector3f();
            for (int g = 0; g < GRAINS; g++) {
                float pick = r.nextFloat() * all[0];
                int n = 0;
                while (n < boxes.size() - 1 && boxes.get(n)[6] < pick) {
                    n++;
                }
                float[] q = boxes.get(n);
                float u = r.nextFloat(), v = r.nextFloat(), side = r.nextBoolean() ? 1 : 0, w = r.nextFloat() * (q[3] * q[4] + q[4] * q[5] + q[5] * q[3]);
                float fx, fy, fz;
                if (w < q[3] * q[4]) {
                    fx = u;
                    fy = v;
                    fz = side;
                } else if (w < q[3] * q[4] + q[4] * q[5]) {
                    fx = side;
                    fy = u;
                    fz = v;
                } else {
                    fx = u;
                    fy = side;
                    fz = v;
                }
                poses.get(n).transformPosition(p.set(q[0] + q[3] * fx, q[1] + q[4] * fy, q[2] + q[5] * fz));
                at[g * 3] = p.x + cam.x;
                at[g * 3 + 1] = p.y + cam.y;
                at[g * 3 + 2] = p.z + cam.z;
            }
            b.at = at;
            k.seeds(b);
        }
        return true;
    }

    private void seeds(Body b) {
        b.seed = new float[b.at.length];
        for (int i = 0; i < b.seed.length; i++) {
            b.seed[i] = random.nextFloat();
        }
    }

    /** Nobody drew the body (or this is only a preview): a loose figure of light. */
    private void figure(Body b) {
        b.at = new double[GRAINS * 3];
        for (int g = 0; g < GRAINS; g++) {
            double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * b.width * 0.5;
            b.at[g * 3] = b.pos.x + Math.cos(a) * r;
            b.at[g * 3 + 1] = b.pos.y + random.nextDouble() * b.height;
            b.at[g * 3 + 2] = b.pos.z + Math.sin(a) * r;
        }
        seeds(b);
    }

    private void light(Fx fx, VertexConsumer glow) {
        int c = color.color(), white = Colors.lerp(c, 0xFFFFFFFF, 0.72f);
        int step = Math.max(1, Math.round(1f / Math.max(0.25f, Math.min(1, Aqua.ui().effectIntensity.f()))));
        bodies.values().removeIf(b -> b.age() > LIGHT_TIME);
        for (Body b : bodies.values()) {
            float t = b.age();
            if (b.at == null) {
                if (t < 0.12f) {
                    continue;
                }
                figure(b);
            }
            for (int g = 0; g < b.at.length / 3; g += step) {
                float s0 = b.seed[g * 3], s1 = b.seed[g * 3 + 1], s2 = b.seed[g * 3 + 2];
                // It comes apart from the feet to the head.
                float h = (float) Math.max(0, Math.min(1, (b.at[g * 3 + 1] - b.pos.y) / Math.max(0.3f, b.height)));
                float own = t - 0.15f - h * 0.75f - s0 * 0.35f, life = 1.1f + s1 * 0.95f;
                if (own > life) {
                    continue;
                }
                float go = Math.max(0, own), ease = go * go / (0.5f + go), fade = own < 0 ? 1 : 1 - go / life;
                double angle = s2 * Math.PI * 2 + go * (1.2 + s0 * 1.6);
                double x = b.at[g * 3] + Math.cos(angle) * ease * 0.42 * (0.4 + s1), y = b.at[g * 3 + 1] + ease * (0.85 + s2 * 0.75), z = b.at[g * 3 + 2] + Math.sin(angle) * ease * 0.42 * (0.4 + s1);
                float twinkle = 0.75f + 0.25f * (float) Math.sin(t * (6 + s1 * 7) + s2 * 20);
                float size = (0.020f + 0.024f * s0) * (own < 0 ? 1.0f : 1.25f - 0.45f * go / life);
                fx.spark(x, y, z, size, Colors.fade(s1 > 0.6f ? white : c, fade * twinkle * (own < 0 ? 0.60f : 0.85f)));
                if (s0 > 0.93f) {
                    fx.spark(x, y, z, size * 3.4f, Colors.fade(c, fade * 0.30f));
                }
            }
            float ring = Math.min(1, t / 0.9f);
            if (ring < 1) {
                fx.ring(glow, b.pos.x, b.pos.y + 0.03, b.pos.z, 0.2f + ring * b.width * 1.3f, 0.10f, Colors.fade(c, (1 - ring) * 0.5f), 36);
            }
        }
    }

    private record Active(Effect effect, Vec3d pos, float height, long start, long seed) {}

    private final List<Active> active = new ArrayList<>();
    private int triggered;

    public KillEffects() {
        super("kill_effects", "Afterglow", "An effect where something you hit is defeated (you only).", Category.RENDER, false,
                "kill effect", "death effect", "lightning", "soul", "firework");
    }

    /** Remember entities you hit for a few seconds so their death can be attributed to you. */
    public void onAttack(Entity target) {
        recentlyHit.put(target.getId(), System.currentTimeMillis());
    }

    /** Called for entity status 3 (death). */
    public void onDeath(Entity e) {
        Long t = recentlyHit.remove(e.getId());
        if (t == null || System.currentTimeMillis() - t > 6000 || e == mc.player) {
            return;
        }
        if (playersOnly.on() && !(e instanceof PlayerEntity)) {
            return;
        }
        if (effect.is(Effect.LIGHT)) {
            loose = e.getId();
        }
        trigger(effect.get(), e.getEntityPos(), e.getHeight());
    }

    /** Starts an effect at a position (also used by the wardrobe preview). */
    public void trigger(Effect fx, Vec3d pos, float height) {
        triggered++;
        if (fx == Effect.LIGHT) {
            if (bodies.size() < 6) {
                bodies.put(loose >= 0 ? loose : -2 - triggered, new Body(pos, height, 0.6f * height / 1.8f + 0.2f));
            }
            loose = -1;
            if (sound.on()) {
                mc.getSoundManager().play(new PositionedSoundInstance(SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME, SoundCategory.PLAYERS, 0.7f, 0.8f, Random.create(), pos.x, pos.y, pos.z));
            }
            return;
        }
        active.add(new Active(fx, pos, height, System.currentTimeMillis(), random.nextLong()));
        while (active.size() > 8) {
            active.remove(0);
        }
        int c = color.color();
        float budget = Aqua.ui().effectIntensity.f();
        switch (fx) {
            case BURST -> burst(pos.add(0, height * 0.5, 0), Math.round(70 * budget), c, 4.5f, 2.5f);
            case BLOOD -> {
                for (int i = 0; i < Math.round(60 * budget); i++) {
                    double a = random.nextDouble() * Math.PI * 2;
                    float sp = 1f + random.nextFloat() * 3f;
                    Particles.spawn(pos.x, pos.y + height * 0.6, pos.z, (float) Math.cos(a) * sp, 1.5f + random.nextFloat() * 3f, (float) Math.sin(a) * sp,
                            0.8f + random.nextFloat() * 0.6f, 0.07f, random.nextBoolean() ? 0xFFB3122A : 0xFF7A0A18, 12f, 1.5f);
                }
            }
            case HEARTS -> {
                for (int i = 0; i < 9; i++) {
                    mc.world.addParticleClient(ParticleTypes.HEART, pos.x + (random.nextDouble() - 0.5) * 1.2,
                            pos.y + height * 0.5 + random.nextDouble() * height, pos.z + (random.nextDouble() - 0.5) * 1.2, 0, 0.1, 0);
                }
                burst(pos.add(0, height * 0.6, 0), Math.round(25 * budget), 0xFFFF5FAE, 2f, 1f);
            }
            case FIREWORK -> {
                int[] cols = {c, 0xFFFFD25A, 0xFFFF5FAE, 0xFFB48CFF, 0xFF5BE38C};
                for (int i = 0; i < Math.round(120 * budget); i++) {
                    double th = random.nextDouble() * Math.PI * 2;
                    double ph = Math.acos(2 * random.nextDouble() - 1);
                    float sp = 5f + random.nextFloat() * 1.5f;
                    Particles.spawn(pos.x, pos.y + height + 1.5, pos.z, (float) (Math.sin(ph) * Math.cos(th)) * sp,
                            (float) Math.cos(ph) * sp, (float) (Math.sin(ph) * Math.sin(th)) * sp, 1.1f + random.nextFloat() * 0.4f, 0.06f,
                            cols[random.nextInt(cols.length)], 2.5f, 2.2f);
                }
            }
            default -> {
            }
        }
        if (sound.on()) {
            SoundEvent ev = switch (fx) {
                case LIGHTNING -> SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER;
                case SOUL -> SoundEvents.PARTICLE_SOUL_ESCAPE.value();
                case FIREWORK -> SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST;
                case HEARTS -> SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP;
                default -> SoundEvents.ENTITY_PLAYER_LEVELUP;
            };
            float vol = fx == Effect.LIGHTNING ? 0.35f : 0.6f;
            mc.getSoundManager().play(new PositionedSoundInstance(ev, SoundCategory.PLAYERS, vol, 1f, net.minecraft.util.math.random.Random.create(),
                    pos.x, pos.y, pos.z));
        }
    }

    private void burst(Vec3d p, int n, int c, float speed, float life) {
        for (int i = 0; i < n; i++) {
            double th = random.nextDouble() * Math.PI * 2;
            double ph = Math.acos(2 * random.nextDouble() - 1);
            float sp = speed * (0.5f + random.nextFloat());
            Particles.spawn(p.x, p.y, p.z, (float) (Math.sin(ph) * Math.cos(th)) * sp, (float) Math.cos(ph) * sp,
                    (float) (Math.sin(ph) * Math.sin(th)) * sp, life * (0.4f + random.nextFloat() * 0.3f), 0.06f, c, 2f, 2.5f);
        }
    }

    /** Number of effects started since launch (used by the in-game tests). */
    public int triggered() {
        return triggered;
    }

    @Override
    public void onTick() {
        long now = System.currentTimeMillis();
        recentlyHit.values().removeIf(t -> now - t > 6000);
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        long now = System.currentTimeMillis();
        VertexConsumer glow = vcp.getBuffer(FxLayers.GLOW);
        if (!bodies.isEmpty()) {
            fx.sparks = vcp.getBuffer(FxLayers.spark());
            light(fx, glow);
        }
        Iterator<Active> it = active.iterator();
        while (it.hasNext()) {
            Active a = it.next();
            float t = (now - a.start) / 1000f;
            switch (a.effect) {
                case LIGHTNING -> {
                    if (t > 0.6f) {
                        it.remove();
                        continue;
                    }
                    float alpha = t < 0.08f ? 1f : Math.max(0f, 1f - (t - 0.08f) / 0.5f);
                    Random r = Random.create(a.seed + (long) (t * 12));
                    Vec3d top = a.pos.add(0, 30, 0);
                    Vec3d prev = top;
                    int segs = 14;
                    for (int i = 1; i <= segs; i++) {
                        float f = i / (float) segs;
                        Vec3d next = i == segs ? a.pos : new Vec3d(a.pos.x + (r.nextDouble() - 0.5) * 2.2 * (1 - f * 0.6),
                                top.y - (top.y - a.pos.y) * f, a.pos.z + (r.nextDouble() - 0.5) * 2.2 * (1 - f * 0.6));
                        fx.ribbon(glow, prev, next, 0.35f, 0.35f, Colors.fade(color.color(), alpha * 0.45f), Colors.fade(color.color(), alpha * 0.45f));
                        fx.ribbon(glow, prev, next, 0.09f, 0.09f, Colors.fade(0xFFFFFFFF, alpha), Colors.fade(0xFFFFFFFF, alpha));
                        prev = next;
                    }
                    fx.ring(glow, a.pos.x, a.pos.y + 0.03, a.pos.z, 0.6f + t * 5f, 0.25f, Colors.fade(color.color(), alpha * 0.7f), 32);
                }
                case SOUL -> {
                    if (t > 2f) {
                        it.remove();
                        continue;
                    }
                    float alpha = Math.min(1f, t * 4f) * (1f - t / 2f);
                    double y = a.pos.y + a.height * 0.5 + t * 2.2;
                    double sway = Math.sin(t * 5) * 0.25;
                    fx.sparks = vcp.getBuffer(FxLayers.spark());
                    fx.spark(a.pos.x + sway, y, a.pos.z, 0.35f, Colors.fade(color.color(), alpha));
                    for (int k = 1; k < 8; k++) {
                        double ty = y - k * 0.18;
                        fx.spark(a.pos.x + Math.sin((t - k * 0.06) * 5) * 0.25, ty, a.pos.z, 0.22f * (1 - k / 8f), Colors.fade(color.color(), alpha * 0.6f));
                    }
                    if (random.nextFloat() < 0.4f) {
                        Particles.spawn(a.pos.x + sway, y, a.pos.z, (random.nextFloat() - 0.5f) * 0.6f, 0.3f, (random.nextFloat() - 0.5f) * 0.6f,
                                0.8f, 0.05f, color.color(), -0.2f, 0.5f);
                    }
                }
                default -> {
                    if (t > 1.5f) {
                        it.remove();
                        continue;
                    }
                    if (a.effect == Effect.BURST || a.effect == Effect.FIREWORK) {
                        float alpha = 1f - t / 1.5f;
                        fx.ring(glow, a.pos.x, a.pos.y + 0.03, a.pos.z, 0.4f + t * 3f, 0.15f, Colors.fade(color.color(), alpha * 0.6f), 28);
                    }
                }
            }
        }
    }
}
