package dev.aqua.client.spatial.vr.app;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.spatial.vr.UiContent;
import dev.aqua.client.util.Session;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** A clock, and the world you are in at a glance. */
public final class WorldContent extends UiContent {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm"), DATE = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK);

    @Override
    public String title() {
        return "World";
    }

    @Override
    public Icon icon() {
        return Icon.CLOCK;
    }

    @Override
    public int[] size() {
        return new int[]{520, 330};
    }

    @Override
    public float metres() {
        return 1.8f;
    }

    @Override
    public String saveKey() {
        return "world";
    }

    @Override
    public float idleRate() {
        return 2;
    }

    @Override
    protected void draw(DrawContext ctx, float w, float h, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        R2D.textMid(ctx, now.format(TIME), 28, 58, 58, SEMI, INK);
        R2D.textMid(ctx, now.format(DATE), 31, 100, 13, MEDIUM, SOFT);
        // The sky of the world: sun or moon on its way.
        long day = mc.world.getTimeOfDay();
        float t = (day % 24000) / 24000f;
        float cx = w - 104, cy = 96, r = 64;
        boolean night = t > 0.53f && t < 0.97f;
        for (int i = 0; i <= 28; i++) {
            double a = Math.PI * i / 28;
            R2D.circle(ctx, cx - (float) Math.cos(a) * r, cy - (float) Math.sin(a) * r, 1.2f, Colors.withAlpha(0xFFFFFF, 0.24f));
        }
        float part = night ? (t - 0.53f) / 0.44f : (t < 0.53f ? t : t - 1) / 0.53f;
        double a = Math.PI * Math.max(0, Math.min(1, part));
        float sx = cx - (float) Math.cos(a) * r, sy = cy - (float) Math.sin(a) * r;
        R2D.shadow(ctx, sx - 11, sy - 11, 22, 22, 11, 14, night ? 0x669DB8FF : 0x80FFC44D);
        R2D.roundGradientV(ctx, sx - 11, sy - 11, 22, 22, 11, night ? 0xFFF1F5FF : 0xFFFFE08A, night ? 0xFFAEBBD9 : 0xFFFFB12E);
        int minutes = (int) ((day % 24000 + 6000) % 24000 * 60 / 1000);
        R2D.textCentered(ctx, String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60), cx, cy - 18, 17, SEMI, INK);
        R2D.textCentered(ctx, "Day " + (day / 24000 + 1), cx, cy + 1, 10.5f, MEDIUM, SOFT);

        PlayerListEntry me = mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        int players = mc.getNetworkHandler() == null ? 1 : mc.getNetworkHandler().getPlayerList().size();
        String biome = mc.world.getBiome(mc.player.getBlockPos()).getKey().map(k -> net.minecraft.text.Text.translatable(
                k.getValue().toTranslationKey("biome")).getString()).orElse("Unknown");
        String weather = mc.world.isThundering() ? "Thunder" : mc.world.isRaining() ? "Rain" : "Clear";
        boolean hide = mc.hasReducedDebugInfo();
        String[][] cells = {
                {"FPS", String.valueOf(mc.getCurrentFps())},
                {"Ping", mc.isInSingleplayer() || me == null ? "Local" : me.getLatency() + " ms"},
                {"Players", String.valueOf(players)},
                {"Session", Session.format(Session.durationMs())},
                {"Biome", hide ? "Hidden" : biome},
                {"Weather", weather},
                {"Position", hide ? "Hidden" : mc.player.getBlockX() + " " + mc.player.getBlockY() + " " + mc.player.getBlockZ()},
                {"Level", String.valueOf(mc.player.experienceLevel)}};
        float gap = 10, cw = (w - 56 - 3 * gap) / 4, ch = 72, top = h - 2 * ch - gap - 26;
        for (int i = 0; i < cells.length; i++) {
            float x = 28 + i % 4 * (cw + gap), y = top + i / 4 * (ch + gap);
            R2D.round(ctx, x, y, cw, ch, 14, Colors.withAlpha(0xFFFFFF, 0.075f));
            R2D.textMid(ctx, cells[i][0], x + 13, y + 20, 10, MEDIUM, FAINT);
            float size = 16;
            while (size > 10 && AquaFont.width(cells[i][1], size, SEMI) > cw - 24) {
                size -= 1;
            }
            R2D.textMid(ctx, AquaFont.ellipsize(cells[i][1], cw - 22, size, SEMI), x + 13, y + 46, size, SEMI, INK);
        }
    }
}
