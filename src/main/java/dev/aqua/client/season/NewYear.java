package dev.aqua.client.season;

import dev.aqua.client.Aqua;
import dev.aqua.client.cosmetic.BakedMesh;
import dev.aqua.client.cosmetic.Material;
import dev.aqua.client.cosmetic.Mesh;
import dev.aqua.client.gui.home.HomeGlass;
import dev.aqua.client.gui.home.HomeScale;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.ScreenOverlay;
import dev.aqua.client.render.Sprites;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.FxLayers;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.VertexConsumerProvider;
import org.jetbrains.annotations.Nullable;

import java.time.LocalDateTime;
import java.time.Month;
import java.time.MonthDay;
import java.time.temporal.ChronoUnit;

/** Fireworks on the title screen, a countdown through the last minute of the year and fireworks in the sky at midnight. */
public final class NewYear extends SeasonModule implements ScreenOverlay, WorldEffect {
    private static final int[] COLORS = {0xFFFFC94D, 0xFFFF5F7A, 0xFF62B6FF, 0xFF7CF29A, 0xFFC58BFF, 0xFFFFFFFF};
    /** Seconds from launch to the last spark. */
    private static final float LIFE = 4.2f, RISE = 1.3f;
    private static final int SPARKS = 46;
    private static final int MINUTES = 5;

    private final BoolSetting menu = add(new BoolSetting("menu", "Fireworks on the title screen", true));
    private final BoolSetting midnight = add(new BoolSetting("midnight", "Fireworks at midnight", true)
            .describe("In the sky around you for the first five minutes of the year. You alone see them"));
    private final BoolSetting last = add(new BoolSetting("last_minute", "Count the last minute", true).describe("Large numbers for the last ten seconds, a small clock before that"));
    private final NumberSetting amount = add(new NumberSetting("amount", "Fireworks", 1.0, 0.2, 2.0, 0.1).unit("x"));
    private final BoolSetting hat = add(new BoolSetting("hat", "Party hat", true).describe("On your own player, in place of another Aqua hat"));
    private final BoolSetting countdown = add(new BoolSetting("countdown", "Countdown on the title screen", true));
    private int worldSparks;

    public NewYear() {
        super("new_year", "New Year", "Fireworks, a countdown to midnight and a party hat (you only).",
                dev.aqua.client.module.Category.COSMETICS, MonthDay.of(Month.JANUARY, 1), 5, 1, "fireworks", "midnight", "party", "season", "january");
    }

    @Override
    public String dayName() {
        return "New Year";
    }

    @Override
    public Icon icon() {
        return Icon.FIREWORK;
    }

    @Override
    public String invitation() {
        return "Fireworks and a countdown?";
    }

    @Override
    public String greeting() {
        LocalDateTime now = Seasons.now();
        return now.getMonth() == Month.JANUARY && now.getDayOfMonth() <= 2 ? "Happy New Year " + now.getYear() : "Happy New Year";
    }

    @Override
    @Nullable
    public String countdown() {
        if (!countdown.on()) {
            return null;
        }
        long s = secondsLeft();
        return s <= 24 * 3600 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d until New Year", s / 3600, s / 60 % 60, s % 60) : super.countdown();
    }

    /** Whole seconds until the year ends, rounded up. */
    static long secondsLeft() {
        LocalDateTime now = Seasons.now();
        long ms = ChronoUnit.MILLIS.between(now, LocalDateTime.of(now.getYear() + 1, 1, 1, 0, 0));
        return (ms + 999) / 1000;
    }

    /** True in the first minutes of the year. */
    static boolean justStarted() {
        LocalDateTime now = Seasons.now();
        return now.getDayOfYear() == 1 && now.getHour() == 0 && now.getMinute() < MINUTES;
    }

    /** Where spark {@code i} of a burst is, {@code s} seconds after it, for a burst of radius 1: {x, y up, z}. */
    private static void spark(int seed, int i, float s, float[] out) {
        double up = 1 - 2 * (i + 0.5) / SPARKS, a = i * 2.399963 + seed;
        double ring = Math.sqrt(1 - up * up);
        float go = (1f - (float) Math.exp(-2.6f * s)) * (0.85f + 0.15f * Decor.rnd(i, seed));
        out[0] = (float) (Math.cos(a) * ring) * go;
        out[1] = (float) up * go - 0.10f * s * s;
        out[2] = (float) (Math.sin(a) * ring) * go;
    }

    private static float fade(int seed, int i, float s) {
        float f = Math.max(0f, 1f - s / (LIFE - RISE));
        float glitter = s > 1f ? 0.55f + 0.45f * (float) Math.sin(s * 26 + i * 1.7 + seed) : 1f;
        return f * f * glitter;
    }

    @Override
    public void drawFront(DrawContext ctx, float w, float h, float alpha) {
        if (!menu.on()) {
            return;
        }
        float t = Decor.seconds();
        int slots = Math.max(1, Math.round(4 * amount.f() * Math.max(0.25f, Aqua.ui().particleBudget())));
        float[] p = new float[3];
        Sprites s = Sprites.begin(ctx);
        for (int k = 0; k < slots; k++) {
            float at = t + k * LIFE / slots;
            int seed = k * 101 + (int) (at / LIFE);
            float age = at % LIFE;
            float x = w * (0.08f + 0.84f * Decor.rnd(seed, 1)), y = h * (0.14f + 0.28f * Decor.rnd(seed, 2)), r = h * (0.13f + 0.11f * Decor.rnd(seed, 3));
            int c = COLORS[(int) (Decor.rnd(seed, 4) * COLORS.length)], c2 = COLORS[(int) (Decor.rnd(seed, 5) * COLORS.length)];
            if (age < RISE) {
                float u = 1f - (1f - age / RISE) * (1f - age / RISE), y0 = h * 0.80f;
                for (int i = 0; i < 9; i++) {
                    float v = Math.max(0f, u - i * 0.018f);
                    s.add(Sprites.GLOW, x + (float) Math.sin(v * 9 + seed) * 3f, y0 + (y - y0) * v, 6f - i * 0.5f, Colors.withAlpha(0xFFE2A0, (0.8f - i * 0.085f) * alpha));
                }
                continue;
            }
            float b = age - RISE;
            if (b < 0.35f) {
                s.add(Sprites.GLOW, x, y, r * 1.5f, Colors.withAlpha(c, 0.55f * (1f - b / 0.35f) * alpha));
            }
            for (int i = 0; i < SPARKS; i++) {
                int col = i % 3 == 0 ? c2 : c;
                for (int trail = 0; trail < 3; trail++) {
                    float past = b - trail * 0.055f;
                    if (past < 0f) {
                        break;
                    }
                    spark(seed, i, past, p);
                    float f = fade(seed, i, b) * (1f - trail * 0.3f) * alpha;
                    s.add(Sprites.GLOW, x + p[0] * r, y - p[1] * r, 7.5f - trail * 1.6f, Colors.withAlpha(trail == 0 ? Colors.brighten(col, 0.35f) : col, f));
                }
            }
        }
        s.end();
    }

    // ------------------------------------------------------------------ while playing

    @Override
    public void renderOverlay(DrawContext ctx, float tickDelta) {
        if (!last.on() || Seasons.active() != this) {
            return;
        }
        long left = secondsLeft();
        boolean fresh = justStarted() && Seasons.now().getMinute() == 0 && Seasons.now().getSecond() < 12;
        if (left > 60 && !fresh) {
            return;
        }
        HomeScale s = HomeScale.of(ctx.getScaledWindowWidth(), ctx.getScaledWindowHeight());
        s.push(ctx);
        if (fresh) {
            HomeGlass.onPicture(ctx, greeting(), s.w() / 2f, s.h() * 0.24f, 44, Weight.BOLD, 1f);
        } else if (left > 10) {
            HomeGlass.onPicture(ctx, left + " seconds until New Year", s.w() / 2f, s.h() * 0.20f, 22, Weight.SEMIBOLD, 1f);
        } else {
            HomeGlass.onPicture(ctx, String.valueOf(left), s.w() / 2f, s.h() * 0.24f, 96, Weight.BOLD, 1f);
        }
        HomeScale.pop(ctx);
    }

    /** Sparks drawn in the world in the last frame (used by the in-game tests). */
    public int worldSparks() {
        return worldSparks;
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        worldSparks = 0;
        if (!midnight.on() || Seasons.active() != this || !justStarted()) {
            return;
        }
        fx.sparks = vcp.getBuffer(FxLayers.spark());
        float t = Decor.seconds();
        int slots = Math.max(2, Math.round(7 * amount.f() * Math.max(0.3f, Aqua.ui().particleBudget())));
        float[] p = new float[3];
        for (int k = 0; k < slots; k++) {
            float at = t + k * LIFE / slots;
            int seed = k * 101 + (int) (at / LIFE);
            float age = at % LIFE;
            double a = Decor.rnd(seed, 1) * Math.PI * 2, far = 38 + 22 * Decor.rnd(seed, 2);
            double x = fx.cam.x + Math.cos(a) * far, z = fx.cam.z + Math.sin(a) * far, y = fx.cam.y + 20 + 16 * Decor.rnd(seed, 3);
            int c = COLORS[(int) (Decor.rnd(seed, 4) * COLORS.length)], c2 = COLORS[(int) (Decor.rnd(seed, 5) * COLORS.length)];
            if (age < RISE) {
                float u = 1f - (1f - age / RISE) * (1f - age / RISE);
                for (int i = 0; i < 6; i++) {
                    fx.spark(x, fx.cam.y - 4 + (y - fx.cam.y + 4) * Math.max(0f, u - i * 0.02f), z, 0.42f - i * 0.05f, Colors.withAlpha(0xFFFFE2A0, 0.8f - i * 0.12f));
                    worldSparks++;
                }
                continue;
            }
            float b = age - RISE, r = 9f + 6f * Decor.rnd(seed, 6);
            for (int i = 0; i < SPARKS; i++) {
                spark(seed, i, b, p);
                fx.spark(x + p[0] * r, y + p[1] * r, z + p[2] * r, 0.5f, Colors.withAlpha(i % 3 == 0 ? c2 : c, fade(seed, i, b)));
                worldSparks++;
            }
        }
    }

    // ------------------------------------------------------------------ the hat

    private static final BakedMesh HAT = BakedMesh.of(m -> {
        m.mat(Material.LACQUER).surface(40, 72, (u, v) -> {
            int band = (int) (v * 7) % 3;
            return band == 0 ? 0xFF2C6FE0 : band == 1 ? 0xFFF1C95A : 0xFFE23D6B;
        }, (u, v, o) -> {
            double a = Math.PI * 2 * u;
            float r = 3.5f * (1f - v) + 0.12f;
            o.set((float) Math.cos(a) * r, -8.2f - 8.4f * v, (float) Math.sin(a) * r);
        });
        m.mat(Material.CLOTH.withRim(0.5f)).surface(30, 8, 0xFFF4F4F8, (u, v, o) -> {
            double a = Math.PI * 2 * u, b = Math.PI * 2 * v;
            float r = 3.5f + 0.5f * (float) Math.cos(b);
            o.set((float) Math.cos(a) * r, -8.3f - 0.5f * (float) Math.sin(b), (float) Math.sin(a) * r);
        });
        for (int i = 0; i < 26; i++) {
            double a = i * 2.399963, up = 1 - 2 * (i + 0.5) / 26, ring = Math.sqrt(1 - up * up);
            float x = (float) (Math.cos(a) * ring) * 1.8f, y = -16.8f - (float) up * 1.8f, z = (float) (Math.sin(a) * ring) * 1.8f;
            m.mat(Material.LACQUER).capsule(0f, -16.8f, 0f, x, y, z, 0.16f, 5, i % 2 == 0 ? 0xFFF1C95A : 0xFFFFFFFF);
        }
    });

    @Override
    public boolean wearsHat() {
        return hat.on();
    }

    @Override
    public void drawHat(Mesh m, float seconds) {
        HAT.draw(m.rotatedZ(8f, 0f, -8f));
    }
}
