package dev.aqua.client.phone.apps;

import dev.aqua.client.phone.ui.Digits;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.phone.ui.UiApp;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;

/** Where you look and where you stand, and a mark to find your way back. */
public final class CompassApp extends UiApp {
    private static double markX, markZ;
    private static String markWorld = "";

    public CompassApp() {
        super("compass", "Compass", Icon.COMPASS, 0xFF2A2A2E, 0xFF0C0C0E);
    }

    @Override
    public void drawIcon(DrawContext c, float x, float y, float s, float a) {
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.withAlpha(0x2A2A2E, a), Colors.withAlpha(0x0C0C0E, a));
        float cx = x + s / 2, cy = y + s / 2;
        for (int i = 0; i < 24; i++) {
            double k = Math.PI * i / 12;
            float r0 = s * (i % 6 == 0 ? 0.30f : 0.34f), r1 = s * 0.40f;
            R2D.line(c, cx + (float) Math.sin(k) * r0, cy - (float) Math.cos(k) * r0, cx + (float) Math.sin(k) * r1, cy - (float) Math.cos(k) * r1, Math.max(0.6f, s * 0.018f),
                    Colors.withAlpha(0xFFFFFF, (i % 6 == 0 ? 1f : 0.5f) * a));
        }
        needle(c, cx, cy, s * 0.29f, -0.6, a);
    }

    private static void needle(DrawContext c, float cx, float cy, float r, double k, float a) {
        float sx = (float) Math.sin(k), sy = -(float) Math.cos(k);
        for (int i = 0; i < 14; i++) {
            float t = i / 13f, w = r * 0.30f * (1 - t) + 0.4f;
            R2D.circle(c, cx + sx * r * t, cy + sy * r * t, w / 2, Colors.withAlpha(0xFF453A, a));
            R2D.circle(c, cx - sx * r * t, cy - sy * r * t, w / 2, Colors.withAlpha(0xF2F2F5, a));
        }
        R2D.circle(c, cx, cy, r * 0.07f, Colors.withAlpha(0x0C0C0E, a));
    }

    @Override
    public boolean lightBackground() {
        return false;
    }

    @Override
    protected void draw(Ui u) {
        u.palette(true);
        u.fill(0xFF000000);
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p == null || MinecraftClient.getInstance().world == null) {
            u.empty(Icon.COMPASS, "No world", "Join a world to use the compass.", u.h / 2);
            return;
        }
        // 0 = north (-z), 90 = east (+x)
        float head = MathHelper.wrapDegrees(p.getYaw() + 180);
        if (head < 0) {
            head += 360;
        }
        boolean wide = u.w > 600;
        float r = Math.min(wide ? u.w * 0.22f : u.w * 0.37f, (u.h - u.top - u.bottom) * 0.27f), cx = wide ? u.w * 0.29f : u.w / 2, cy = u.top + r + 54;
        if (wide) {
            cy = u.h / 2;
        }
        for (int i = 0; i < 120; i++) {
            double k = Math.toRadians(i * 3 - head);
            boolean big = i % 10 == 0;
            float r0 = r - (big ? 20 : 13);
            R2D.line(u.ctx, cx + (float) Math.sin(k) * r0, cy - (float) Math.cos(k) * r0, cx + (float) Math.sin(k) * r, cy - (float) Math.cos(k) * r, big ? 2.2f : 1.2f,
                    i == 0 ? 0xFFFF453A : big ? 0xFFFFFFFF : 0x80FFFFFF);
            if (big) {
                float rt = r + 18;
                u.center(String.valueOf(i * 3), cx + (float) Math.sin(k) * rt, cy - (float) Math.cos(k) * rt, 12.5f, Ui.M, 0xB3FFFFFF);
            }
        }
        String[] n = {"N", "E", "S", "W"};
        for (int i = 0; i < 4; i++) {
            double k = Math.toRadians(i * 90 - head);
            float rt = r - 40;
            u.center(n[i], cx + (float) Math.sin(k) * rt, cy - (float) Math.cos(k) * rt, 24, Ui.S, i == 0 ? 0xFFFF453A : 0xFFFFFFFF);
        }
        R2D.line(u.ctx, cx, cy - r - 32, cx, cy - r + 22, 3.4f, 0xFFFFFFFF);
        R2D.line(u.ctx, cx - 26, cy, cx + 26, cy, 1, 0x66FFFFFF);
        R2D.line(u.ctx, cx, cy - 26, cx, cy + 26, 1, 0x66FFFFFF);
        String world = MinecraftClient.getInstance().world.getRegistryKey().getValue().toString();
        boolean mark = world.equals(markWorld);
        double dist = 0;
        if (mark) {
            double dx = markX - p.getX(), dz = markZ - p.getZ();
            dist = Math.hypot(dx, dz);
            double k = Math.atan2(dx, -dz) - Math.toRadians(head);
            R2D.circle(u.ctx, cx + (float) Math.sin(k) * (r - 62), cy - (float) Math.cos(k) * (r - 62), 7, 0xFF2F95FF);
            R2D.ring(u.ctx, cx + (float) Math.sin(k) * (r - 62), cy - (float) Math.cos(k) * (r - 62), 10, 1.5f, 0x802F95FF);
        }
        float tx = wide ? u.w * 0.74f : u.w / 2, ty = wide ? u.h / 2 - 120 : cy + r + 74;
        int deg = Math.round(head) % 360;
        String[] w8 = {"North", "North-east", "East", "South-east", "South", "South-west", "West", "North-west"};
        String d = deg + "°";
        Digits.center(u.ctx, d, tx + 6, ty, 64, false, 0xFFFFFFFF);
        u.center(w8[Math.round(head / 45f) % 8], tx, ty + 46, 21, Ui.M, 0xFFFFFFFF);
        u.center("X " + p.getBlockX() + "   Y " + p.getBlockY() + "   Z " + p.getBlockZ(), tx, ty + 78, 16.5f, Ui.M, 0x99FFFFFF);
        u.center(mark ? "Mark: " + Math.round(dist) + " blocks away" : "Set a mark to find this place again", tx, ty + 106, 14.5f, Ui.M, mark ? 0xFF5CAEFF : 0x80FFFFFF);
        u.button("mark", mark ? "Remove mark" : "Mark this place", Icon.PIN, tx - 110, ty + 128, 220, 46, mark ? 0xFF2C2C30 : 0xFF2F95FF, 0xFFFFFFFF, () -> {
            if (world.equals(markWorld)) {
                markWorld = "";
            } else {
                markWorld = world;
                markX = p.getX();
                markZ = p.getZ();
            }
        });
    }
}
