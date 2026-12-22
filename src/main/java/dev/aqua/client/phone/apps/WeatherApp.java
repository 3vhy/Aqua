package dev.aqua.client.phone.apps;

import dev.aqua.client.phone.ui.Digits;
import dev.aqua.client.phone.ui.Scroll;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.phone.ui.UiApp;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LightType;
import net.minecraft.world.World;

import java.util.Locale;

/** The weather where you stand in Minecraft. */
public final class WeatherApp extends UiApp {
    public enum Kind { SUN, MOON, CLOUD, RAIN, SNOW, STORM, FIRE, VOID }

    public record Now(String place, int degrees, int high, int low, String text, Kind kind, int top, int bottom, boolean overworld) {}

    private static Now cached;
    private static long cachedAt;
    private final float[][] drops = new float[70][3];

    public WeatherApp() {
        super("weather", "Weather", Icon.SUN, 0xFF3FA9FF, 0xFF1767D8);
        for (float[] d : drops) {
            d[0] = (float) Math.random();
            d[1] = (float) Math.random();
            d[2] = 0.5f + (float) Math.random() * 0.8f;
        }
    }

    @Override
    public void drawIcon(net.minecraft.client.gui.DrawContext ctx, float x, float y, float size, float alpha) {
        R2D.roundGradientV(ctx, x, y, size, size, size * 0.23f, Colors.withAlpha(0x1F6FE0, alpha), Colors.withAlpha(0x6CC4FF, alpha));
        R2D.circle(ctx, x + size * 0.40f, y + size * 0.40f, size * 0.17f, Colors.withAlpha(0xFFD23C, alpha));
        cloud(ctx, x + size * 0.56f, y + size * 0.58f, size * 0.52f, Colors.withAlpha(0xFFFFFF, alpha));
    }

    static void cloud(net.minecraft.client.gui.DrawContext ctx, float cx, float cy, float w, int c) {
        float r = w * 0.17f;
        R2D.round(ctx, cx - w / 2, cy - r * 0.2f, w, r * 2, r, c);
        R2D.circle(ctx, cx - w * 0.14f, cy - r * 0.3f, r * 1.25f, c);
        R2D.circle(ctx, cx + w * 0.14f, cy - r * 0.05f, r * 1.05f, c);
    }

    public static Now now() {
        long t = System.currentTimeMillis();
        if (cached == null || t - cachedAt > 1000) {
            cachedAt = t;
            cached = read();
        }
        return cached;
    }

    private static Now read() {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientWorld w = mc.world;
        if (w == null || mc.player == null) {
            return new Now("No world", 0, 0, 0, "Join a world", Kind.CLOUD, 0xFF7A8CA3, 0xFF4B5A70, false);
        }
        BlockPos pos = mc.player.getBlockPos();
        if (w.getRegistryKey() == World.NETHER) {
            return new Now(biome(w, pos), 666, 999, 600, "Fire", Kind.FIRE, 0xFF7A1B0E, 0xFFE0602A, false);
        }
        if (w.getRegistryKey() == World.END) {
            return new Now(biome(w, pos), -80, -60, -100, "Empty sky", Kind.VOID, 0xFF120B22, 0xFF4A3470, false);
        }
        float b = w.getBiome(pos).value().getTemperature();
        long tod = Math.floorMod(w.getTimeOfDay(), 24000L);
        boolean night = night(tod), rain = w.isRaining(), snow = b < 0.15f, dry = b > 1.5f;
        int temp = degrees(b, pos.getY(), tod, rain), high = degrees(b, pos.getY(), 6000, false), low = degrees(b, pos.getY(), 18000, rain);
        if (w.isThundering() && !dry) {
            return new Now(biome(w, pos), temp, high, low, snow ? "Snowstorm" : "Thunderstorm", Kind.STORM, 0xFF23293A, 0xFF4F5B78, true);
        }
        if (rain && !dry) {
            return snow ? new Now(biome(w, pos), temp, high, low, "Snow", Kind.SNOW, 0xFF7E97B8, 0xFFB9CBE0, true)
                    : new Now(biome(w, pos), temp, high, low, "Rain", Kind.RAIN, 0xFF38506E, 0xFF6D8AA8, true);
        }
        if (rain) {
            return new Now(biome(w, pos), temp, high, low, "Cloudy", Kind.CLOUD, 0xFF8A95A5, 0xFFC0B9A6, true);
        }
        if (night) {
            return new Now(biome(w, pos), temp, high, low, "Clear night", Kind.MOON, 0xFF0B1433, 0xFF33457F, true);
        }
        return new Now(biome(w, pos), temp, high, low, dry ? "Hot and dry" : "Sunny", Kind.SUN, 0xFF1C6DD9, 0xFF67BDF7, true);
    }

    private static boolean night(long tod) {
        return tod > 13000 && tod < 23000;
    }

    /** Biome temperature turned into degrees, cooler at night, high up and in rain. */
    static int degrees(float biome, int y, long tod, boolean rain) {
        double sun = Math.sin((tod + 1000) / 24000.0 * Math.PI * 2);
        return (int) Math.round(biome * 22 + 2 + sun * 5 - Math.max(0, y - 80) / 25.0 - (rain ? 4 : 0));
    }

    private static String biome(ClientWorld w, BlockPos pos) {
        return w.getBiome(pos).getKey().map(k -> {
            String[] p = k.getValue().getPath().split("[_/]");
            StringBuilder s = new StringBuilder();
            for (String q : p) {
                s.append(s.isEmpty() ? q.substring(0, 1).toUpperCase(Locale.ROOT) + q.substring(1) : " " + q);
            }
            return s.toString();
        }).orElse("Unknown place");
    }

    public static void symbol(Ui ui, Kind k, float cx, float cy, float s, float a) {
        var ctx = ui.ctx;
        int white = Colors.withAlpha(0xFFFFFF, a);
        switch (k) {
            case SUN -> {
                R2D.circle(ctx, cx, cy, s * 0.42f, Colors.withAlpha(0xFFD23C, 0.25f * a));
                R2D.circle(ctx, cx, cy, s * 0.28f, Colors.withAlpha(0xFFD23C, a));
            }
            case MOON -> {
                R2D.circle(ctx, cx, cy, s * 0.30f, Colors.withAlpha(0xF3EFD8, a));
                R2D.circle(ctx, cx - s * 0.09f, cy - s * 0.06f, s * 0.06f, Colors.withAlpha(0xD0CAB0, a));
                R2D.circle(ctx, cx + s * 0.09f, cy + s * 0.09f, s * 0.045f, Colors.withAlpha(0xD0CAB0, a));
                R2D.circle(ctx, cx + s * 0.36f, cy - s * 0.28f, s * 0.03f, white);
                R2D.circle(ctx, cx - s * 0.38f, cy + s * 0.22f, s * 0.025f, white);
            }
            case CLOUD -> cloud(ctx, cx, cy, s * 0.86f, white);
            case RAIN, STORM, SNOW -> {
                cloud(ctx, cx, cy - s * 0.12f, s * 0.8f, white);
                for (int i = -1; i <= 1; i++) {
                    if (k == Kind.SNOW) {
                        R2D.circle(ctx, cx + i * s * 0.2f, cy + s * (0.30f + 0.05f * (i & 1)), s * 0.045f, white);
                    } else if (k == Kind.RAIN || i != 0) {
                        R2D.round(ctx, cx + i * s * 0.2f - s * 0.025f, cy + s * 0.2f, s * 0.05f, s * 0.2f, s * 0.025f, Colors.withAlpha(0x6CC4FF, a));
                    }
                }
                if (k == Kind.STORM) {
                    ui.icon(Icon.BOLT, cx, cy + s * 0.28f, s * 0.36f, Colors.withAlpha(0xFFD23C, a));
                }
            }
            case FIRE -> ui.icon(Icon.DROP, cx, cy, s * 0.8f, Colors.withAlpha(0xFFB03A, a));
            case VOID -> ui.icon(Icon.ORBIT, cx, cy, s * 0.8f, Colors.withAlpha(0xD8B8FF, a));
        }
    }

    @Override
    public boolean lightBackground() {
        return false;
    }

    @Override
    protected void draw(Ui u) {
        Now n = now();
        R2D.roundGradientV(u.ctx, 0, 0, u.w, u.h, 0, n.top(), n.bottom());
        fall(u, n.kind());
        u.palette(true);
        MinecraftClient mc = MinecraftClient.getInstance();
        float cw = Math.min(560, u.w - 32), x = (u.w - cw) / 2;
        Scroll s = u.beginScroll("weather", 0, 0, u.w, u.h);
        float y = u.top + 22;
        u.center(n.place(), u.w / 2, y + 14, 28, Ui.M, 0xFFFFFFFF);
        Digits.center(u.ctx, n.degrees() + "°", u.w / 2 + 12, y + 86, 92, false, 0xFFFFFFFF);
        u.center(n.text(), u.w / 2, y + 148, 19, Ui.M, 0xE6FFFFFF);
        u.center("High " + n.high() + "°   Low " + n.low() + "°", u.w / 2, y + 174, 17, Ui.M, 0xE6FFFFFF);
        y += 206;
        if (n.overworld() && mc.world != null) {
            y = hours(u, x, y, cw, mc.world, mc.player.getBlockPos());
            y = days(u, x, y, cw, mc.world);
        }
        if (mc.world != null && mc.player != null) {
            BlockPos p = mc.player.getBlockPos();
            float half = (cw - 14) / 2;
            fact(u, x, y, half, "Sky light", mc.world.getLightLevel(LightType.SKY, p) + " / 15", mc.world.getLightLevel(LightType.SKY, p) > 12 ? "Under open sky" : "Sheltered");
            fact(u, x + half + 14, y, half, "Block light", mc.world.getLightLevel(LightType.BLOCK, p) + " / 15", mc.world.getLightLevel(LightType.BLOCK, p) == 0 ? "Monsters can appear in the dark" : "Monsters stay away");
            y += 126;
            fact(u, x, y, half, "Height", "Y " + p.getY(), p.getY() > 192 ? "In the clouds" : p.getY() < 0 ? "Deep underground" : "Sea level is 63");
            fact(u, x + half + 14, y, half, "Moon", moon(mc.world), "Phase " + (phase(mc.world, 0) + 1) + " of 8");
            y += 126;
        }
        u.endScroll(s, y + u.bottom + 10);
    }

    private static int phase(World w, int add) {
        return (int) Math.floorMod(w.getTimeOfDay() / 24000L + add, 8L);
    }

    private static String moon(World w) {
        return new String[]{"Full", "Waning gibbous", "Last quarter", "Waning crescent", "New", "Waxing crescent", "First quarter", "Waxing gibbous"}[phase(w, 0)];
    }

    private static void card(Ui u, float x, float y, float w, float h, String title) {
        R2D.round(u.ctx, x, y, w, h, 18, 0x2E0A1430);
        R2D.outlineGradientV(u.ctx, x, y, w, h, 18, 1, R2D.ALL, 0x38FFFFFF, 0x10FFFFFF);
        u.text(title.toUpperCase(Locale.ROOT), x + 16, y + 20, 11.5f, Ui.S, 0xB3FFFFFF);
    }

    private float hours(Ui u, float x, float y, float w, ClientWorld world, BlockPos pos) {
        card(u, x, y, w, 128, "Next Minecraft hours");
        float b = world.getBiome(pos).value().getTemperature();
        int count = Math.max(5, (int) (w / 66));
        float step = w / count;
        long time = world.getTimeOfDay();
        for (int i = 0; i < count; i++) {
            long t = Math.floorMod(time + i * 1000L, 24000L);
            int hour = (int) ((t / 1000 + 6) % 24);
            float cx = x + step * (i + 0.5f);
            u.center(i == 0 ? "Now" : String.format(Locale.ROOT, "%02d", hour), cx, y + 46, 14, Ui.S, 0xFFFFFFFF);
            boolean rain = i == 0 && world.isRaining();
            symbol(u, rain ? now().kind() : night(t) ? Kind.MOON : Kind.SUN, cx, y + 74, 28, 1);
            u.center(degrees(b, pos.getY(), t, rain) + "°", cx + 2, y + 106, 16, Ui.M, 0xFFFFFFFF);
        }
        return y + 142;
    }

    private float days(Ui u, float x, float y, float w, ClientWorld world) {
        long t = Math.floorMod(world.getTimeOfDay(), 24000L);
        card(u, x, y, w, 112, "Sun");
        float ax = x + 24, aw = w - 48, base = y + 82;
        // The sun's path: up at 0, noon at 6000, down at 12000.
        float px = 0, py = 0;
        for (int i = 0; i <= 48; i++) {
            float k = i / 48f, qx = ax + aw * k, qy = base - (float) Math.sin(k * Math.PI * 2 - 0.0) * 26 * (k <= 0.5f ? 1 : 0.6f);
            if (i > 0) {
                R2D.line(u.ctx, px, py, qx, qy, 2, k <= 0.5f ? 0x99FFFFFF : 0x40FFFFFF);
            }
            px = qx;
            py = qy;
        }
        float k = t / 24000f;
        float sy = base - (float) Math.sin(k * Math.PI * 2) * 26 * (k <= 0.5f ? 1 : 0.6f);
        R2D.circle(u.ctx, ax + aw * k, sy, 9, 0x55FFE27A);
        R2D.circle(u.ctx, ax + aw * k, sy, 5.5f, 0xFFFFE27A);
        boolean day = t < 12542 || t > 23460;
        long left = day ? Math.floorMod(12542 - t, 24000L) : Math.floorMod(23460 - t, 24000L);
        u.right((day ? "Night in " : "Morning in ") + left / 20 / 60 + " min " + left / 20 % 60 + " s", x + w - 16, y + 20, 13, Ui.S, 0xFFFFFFFF);
        return y + 126;
    }

    private static void fact(Ui u, float x, float y, float w, String title, String big, String small) {
        card(u, x, y, w, 112, title);
        u.textFit(big, x + 16, y + 52, w - 28, 24, Ui.M, 0xFFFFFFFF);
        u.textFit(small, x + 16, y + 90, w - 28, 13, Ui.M, 0xCCFFFFFF);
    }

    private void fall(Ui u, Kind k) {
        if (k == Kind.MOON || k == Kind.VOID) {
            for (float[] d : drops) {
                float tw = 0.4f + 0.6f * (float) Math.abs(Math.sin(System.currentTimeMillis() / 900.0 * d[2] + d[0] * 9));
                R2D.circle(u.ctx, d[0] * u.w, d[1] * u.h * 0.6f, 0.6f + d[2] * 0.7f, Colors.withAlpha(0xFFFFFF, 0.6f * tw));
            }
            return;
        }
        if (k != Kind.RAIN && k != Kind.SNOW && k != Kind.STORM) {
            return;
        }
        boolean snow = k == Kind.SNOW;
        for (float[] d : drops) {
            d[1] += u.dt * d[2] * (snow ? 0.10f : 1.3f);
            if (d[1] > 1.05f) {
                d[1] = -0.05f;
                d[0] = (float) Math.random();
            }
            if (snow) {
                R2D.circle(u.ctx, d[0] * u.w + (float) Math.sin(d[1] * 9 + d[0] * 20) * 14, d[1] * u.h, 1.4f + d[2] * 1.3f, 0xAAFFFFFF);
            } else {
                R2D.line(u.ctx, d[0] * u.w, d[1] * u.h, d[0] * u.w - 3, d[1] * u.h + 14 * d[2], 1.1f, 0x55DDEBFF);
            }
        }
    }

    @Override
    public void onOpen() {
        cachedAt = 0;
    }

}
