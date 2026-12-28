package dev.aqua.client.module.visual;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.Ground;
import dev.aqua.client.render.world.Particles;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;

/**
 * Weather of your own, only on your screen: Minecraft's clear, rain and thunder, or Aqua's glassy rain
 * with puddles, snow that settles and showers of embers. What lies on the ground is drawn by
 * {@link dev.aqua.client.render.WorldFx}, and only under the open sky.
 */
public final class WeatherChanger extends Module implements WorldEffect {
    public enum Weather implements EnumSetting.Displayable {
        GLASS_RAIN("Glassy rain"), SNOWFALL("Snowfall"), EMBERS("Ember shower"), CLEAR("Clear"), RAIN("Minecraft rain"), THUNDER("Thunderstorm");
        final String l;

        Weather(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private static final int MOST = 1600;
    /** Side and height of the box round you that drops fall through. */
    private static final double SIDE = 34, TALL = 24;

    private final EnumSetting<Weather> weather = add(new EnumSetting<>("kind", "Weather", Weather.GLASS_RAIN));
    private final NumberSetting amount = add(new NumberSetting("amount", "Amount", 0.5, 0.1, 1.0, 0.05).visibleWhen(this::own));
    private final BoolSetting onGround = add(new BoolSetting("on_ground", "On the ground", true)
            .describe("Puddles that mirror the world, snow that settles, or glowing cracks").visibleWhen(this::own));
    private final NumberSetting cover = add(new NumberSetting("cover", "How much of the ground", 0.5, 0.1, 1.0, 0.05).visibleWhen(() -> own() && onGround.on()));
    private final NumberSetting wind = add(new NumberSetting("wind", "Wind", 0.25, 0.0, 1.0, 0.05).visibleWhen(this::own));
    private final BoolSetting sound = add(new BoolSetting("sound", "Sound of rain", true).visibleWhen(() -> weather.is(Weather.GLASS_RAIN)));

    private final Random random = Random.create();
    private final float[] seed = new float[MOST * 4];
    private Weather last;
    private float settled;
    private float strength;
    private int drawn;

    public WeatherChanger() {
        super("weather_changer", "Weather", "Glassy rain with real puddles, snow that settles, and ember showers.", Category.RENDER, false,
                "weather", "rain", "clear", "thunder", "snow", "puddles", "embers", "weather changer");
        for (int i = 0; i < seed.length; i++) {
            seed[i] = random.nextFloat();
        }
    }

    private boolean own() {
        return weather.get().ordinal() <= Weather.EMBERS.ordinal();
    }

    public float rain() {
        return weather.is(Weather.RAIN) || weather.is(Weather.THUNDER) ? 1f : 0f;
    }

    public float thunder() {
        return weather.is(Weather.THUNDER) ? 1f : 0f;
    }

    /** For the shader: 1 rain, 2 snow, 3 embers. */
    public float kind() {
        return weather.get().ordinal() + 1;
    }

    /** How strongly the ground shows it (0 = not at all). */
    public float ground() {
        return own() && onGround.on() && outside() ? strength : 0f;
    }

    /** How much of the ground is covered by now, as a share of the shader's noise. */
    public float cover() {
        float most = weather.is(Weather.SNOWFALL) ? 0.30f + 0.62f * cover.f() : weather.is(Weather.EMBERS) ? 0.36f + 0.34f * cover.f() : 0.36f + 0.46f * cover.f();
        return most * settled;
    }

    /** Drops and flakes drawn in the last frame (used by the in-game tests). */
    public int drawn() {
        return drawn;
    }

    private static boolean outside() {
        return mc.world != null && mc.world.getRegistryKey() != World.NETHER && mc.world.getRegistryKey() != World.END;
    }

    @Override
    protected void onEnable() {
        settled = 0.55f;
        strength = 0f;
    }

    @Override
    public void onTick() {
        if (!own() || !outside() || mc.player == null) {
            return;
        }
        Ground.need();
        if (last != weather.get()) {
            last = weather.get();
            settled = 0.55f;
        }
        strength = Math.min(1f, strength + 0.04f);
        settled = Math.min(1f, settled + 0.0012f);
        Vec3d p = mc.player.getEntityPos();
        if (weather.is(Weather.GLASS_RAIN)) {
            int n = Math.round(9 * amount.f() * Math.min(1.5f, Aqua.ui().effectIntensity.f()));
            for (int i = 0; i < n; i++) {
                double x = p.x + (random.nextDouble() - 0.5) * 18, z = p.z + (random.nextDouble() - 0.5) * 18, y = Ground.top(x, z) + 0.02;
                if (Math.abs(y - p.y) < 10) {
                    for (int k = 0; k < 2; k++) {
                        double a = random.nextDouble() * Math.PI * 2;
                        Particles.spawn(x, y, z, (float) Math.cos(a) * 0.5f, 1.1f + random.nextFloat() * 0.8f, (float) Math.sin(a) * 0.5f,
                                0.24f, 0.014f, 0xB0E6F0FF, 9f, 1f);
                    }
                }
            }
            if (sound.on() && random.nextInt(4) == 0) {
                double x = p.x + (random.nextDouble() - 0.5) * 12, z = p.z + (random.nextDouble() - 0.5) * 12, y = Ground.top(x, z);
                boolean above = y > p.y + 2;
                mc.world.playSoundClient(x, y, z, above ? SoundEvents.WEATHER_RAIN_ABOVE : SoundEvents.WEATHER_RAIN, SoundCategory.WEATHER,
                        (above ? 0.08f : 0.16f) * (0.5f + amount.f()), above ? 0.6f : 1f, false);
            }
        } else if (weather.is(Weather.EMBERS)) {
            for (int i = 0; i < 3; i++) {
                double x = p.x + (random.nextDouble() - 0.5) * 20, z = p.z + (random.nextDouble() - 0.5) * 20;
                Particles.spawn(x, Ground.top(x, z) + 0.05, z, (random.nextFloat() - 0.5f) * 0.4f, 0.5f + random.nextFloat() * 0.9f, (random.nextFloat() - 0.5f) * 0.4f,
                        1.2f, 0.022f, 0xFFFF8A2A, -0.2f, 0.98f);
            }
        }
    }

    private static double wrap(double v, double around, double size) {
        double d = (v - around) % size;
        return around + (d < -size / 2 ? d + size : d >= size / 2 ? d - size : d);
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        drawn = 0;
        if (!own() || !outside()) {
            return;
        }
        double t = (System.nanoTime() / 1.0e9) % 100000.0;
        float k = Math.min(1f, Aqua.ui().effectIntensity.f());
        Weather w = weather.get();
        int n = Math.round((w == Weather.GLASS_RAIN ? 1100 : w == Weather.SNOWFALL ? MOST : 360) * amount.f() * k);
        double gust = wind.f() * (w == Weather.SNOWFALL ? 1.6 : 3.2);
        float light = 0.45f + 0.55f * Ground.daylight();
        VertexConsumer vc = w == Weather.SNOWFALL ? null : vcp.getBuffer(FxLayers.GLOW);
        VertexConsumer flakes = null;
        if (w == Weather.SNOWFALL) {
            FxLayers.spark();
            flakes = vcp.getBuffer(FxLayers.textured(FxLayers.SPARK));
        }
        for (int i = 0; i < n; i++) {
            float a = seed[i * 4], b = seed[i * 4 + 1], c = seed[i * 4 + 2], d = seed[i * 4 + 3];
            double fall = w == Weather.GLASS_RAIN ? 17 + 7 * d : w == Weather.SNOWFALL ? 1.3 + 1.1 * d : 6.5 + 5 * d;
            double y = wrap(b * TALL - t * fall, fx.cam.y + 4, TALL);
            double x = wrap(a * SIDE + t * gust, fx.cam.x, SIDE), z = wrap(c * SIDE + t * gust * 0.35, fx.cam.z, SIDE);
            if (w == Weather.SNOWFALL) {
                x += Math.sin(t * (0.6 + d) + a * 40) * 0.35;
                z += Math.cos(t * (0.5 + a) + d * 40) * 0.35;
            }
            if (y < Ground.top(x, z)) {
                continue;
            }
            double dx = x - fx.cam.x, dz = z - fx.cam.z;
            float edge = (float) Math.min(1, Math.max(0, (SIDE / 2 - Math.sqrt(dx * dx + dz * dz)) / 5));
            if (edge <= 0.01f) {
                continue;
            }
            drawn++;
            double lean = gust / fall;
            if (w == Weather.GLASS_RAIN) {
                double len = 0.55 + 0.9 * d;
                Vec3d head = new Vec3d(x, y, z), tail = new Vec3d(x - lean * len, y + len, z - lean * 0.35 * len);
                fx.ribbon(vc, tail, head, 0.003f, 0.0085f, 0x00FFFFFF, Colors.withAlpha(0xFFDDE9FF, (0.16f + 0.26f * a) * edge * light));
            } else if (w == Weather.SNOWFALL) {
                fx.billboardTex(flakes, x, y, z, 0.028f + 0.045f * d * d, Colors.withAlpha(Colors.lerp(0xFF8E98AC, 0xFFFFFFFF, light), 0.95f * edge));
            } else {
                double len = 0.35 + 0.75 * d;
                Vec3d head = new Vec3d(x, y, z), tail = new Vec3d(x - lean * len, y + len, z - lean * 0.35 * len);
                fx.ribbon(vc, tail, head, 0.004f, 0.026f, 0x00FF5A10, Colors.withAlpha(0xFFFF9030, 0.85f * edge));
                fx.ribbon(vc, tail.lerp(head, 0.5), head, 0.002f, 0.011f, 0x00FFD080, Colors.withAlpha(0xFFFFF0C0, 0.9f * edge));
            }
        }
    }
}
