package dev.aqua.client.hud.widgets;

import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Weather card: the weather where you stand, as a phone's weather widget would show it. The
 * temperature comes from your biome, the time of day, rain and height; the week strip is the world's
 * day counted in sevens. Everything shown is what your own client already knows.
 */
public final class WeatherCardWidget extends HudWidget {
    private final BoolSetting jokes = add(new BoolSetting("jokes", "Feels like", true).describe("A small line on how it feels"));
    private final BoolSetting week = add(new BoolSetting("week", "Week strip", true));
    private final BoolSetting fahrenheit = add(new BoolSetting("fahrenheit", "Fahrenheit", false));

    private static final String[] DAYS = {"M", "T", "W", "T", "F", "S", "S"};
    private static final String[] DAY_NAMES = {"MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY"};
    private static final float W = 230, H_FULL = 96, H_SHORT = 74;

    public WeatherCardWidget() {
        super("weather_card", "Weather Card", "The weather where you stand, on a little card.", Icon.SUN, false, Anchor.TOP_LEFT, 10, 300,
                "weather", "forecast", "temperature", "widget");
        hide(align);
    }

    private record Now(String temp, String condition, String feels, Icon icon, int day, boolean today) {}

    private Now now(boolean preview) {
        if (preview || mc.world == null || mc.player == null) {
            return new Now("21°", "Sunny", "Feels like: Minecraft", Icon.SUN, 0, true);
        }
        World w = mc.world;
        BlockPos pos = mc.player.getBlockPos();
        long time = w.getTimeOfDay();
        int day = (int) Math.floorMod(time / 24000L, 7L);
        if (w.getRegistryKey() == World.NETHER) {
            return new Now(deg(999), "Fire", "Feels like: fine", Icon.BOLT, day, false);
        }
        if (w.getRegistryKey() == World.END) {
            return new Now(deg(-270), "Space", "Sky: not found", Icon.ORBIT, day, false);
        }
        float biome = w.getBiome(pos).value().getTemperature();
        long tod = time % 24000L;
        boolean night = tod > 13000 && tod < 23000;
        double c = biome * 25.0 + 1.0;
        c -= night ? 6 : 0;
        c -= Math.max(0, pos.getY() - 80) / 25.0;
        boolean thunder = w.isThundering(), rain = w.isRaining();
        boolean snowy = biome < 0.15f;
        if (rain) {
            c -= 5;
        }
        int t = (int) Math.round(c);
        if (thunder) {
            return new Now(deg(t), "Lightning", "Chance of you: 100%", Icon.BOLT, day, true);
        }
        if (rain && snowy) {
            return new Now(deg(Math.min(t, -2)), "Snow", "Hat: required", Icon.CLOUD, day, true);
        }
        if (rain) {
            return new Now(deg(t), "Rain", "Feels like: glass", Icon.CLOUD, day, true);
        }
        if (night) {
            return new Now(deg(t), "Clear night", "Feels like: stars", Icon.STAR, day, true);
        }
        return new Now(deg(t), biome > 1.5f ? "Scorching" : "Sunny", "Feels like: Minecraft", Icon.SUN, day, true);
    }

    private String deg(int c) {
        return (fahrenheit.on() ? Math.round(c * 9 / 5f + 32) : c) + "°";
    }

    /** The card is composed in small units and drawn larger, so its captions stay readable. */
    @Override
    public float unitScale() {
        return 1.35f;
    }

    @Override
    public boolean hasContent() {
        return mc.world != null;
    }

    @Override
    public float width(boolean preview) {
        return W;
    }

    @Override
    public float height(boolean preview) {
        return week.on() ? H_FULL : H_SHORT;
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        Now n = now(preview);
        float h = height(preview);
        HudKit.surface(ctx, this, 0, 0, W, h, 14, alpha);
        int accent = accentColor();
        int white = Colors.withAlpha(0xFFFFFFFF, alpha);
        int muted = Colors.withAlpha(0xFFB9B3C9, alpha);
        R2D.circle(ctx, 14, 13, 2.2f, Colors.withAlpha(accent, alpha));
        HudKit.text(ctx, this, "AQUA WEATHER", 20, 13, 7.5f, Weight.SEMIBOLD, muted, 0.9f);
        HudKit.textRight(ctx, this, n.today() ? (n.day() == 0 ? "TODAY" : DAY_NAMES[n.day()]) : "SOMEWHERE", W - 12, 13, 7.5f, Weight.SEMIBOLD, muted);
        HudKit.text(ctx, this, n.temp(), 11, 37, 28, Weight.BOLD, white);
        HudKit.icon(ctx, this, n.icon(), W - 12 - 24, 24, 24, white);
        HudKit.text(ctx, this, n.condition(), 12, 60, 11, Weight.SEMIBOLD, white);
        if (jokes.on()) {
            HudKit.textRight(ctx, this, n.feels(), W - 12, 60, 8.5f, Weight.MEDIUM, muted);
        }
        if (week.on()) {
            float gap = (W - 24) / 7f;
            for (int i = 0; i < 7; i++) {
                float cx = 12 + gap * (i + 0.5f);
                boolean on = i == n.day();
                if (on) {
                    R2D.round(ctx, cx - 9, 76, 18, 14, 4, Colors.withAlpha(accent, 0.9f * alpha));
                }
                HudKit.textCentered(ctx, this, DAYS[i], cx, 83, 8.5f, Weight.SEMIBOLD, on ? white : muted);
            }
        }
    }
}
