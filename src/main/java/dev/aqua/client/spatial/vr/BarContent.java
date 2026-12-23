package dev.aqua.client.spatial.vr;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.spatial.AirPainter;
import dev.aqua.client.spatial.AirWindow;
import dev.aqua.client.spatial.SpatialStyle;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.sound.SoundCategory;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** The bar in front of you: time, battery and volume, favourite and open apps, and quick settings. */
final class BarContent extends UiContent {
    private static final String[] FAVOURITES = {"web", "cinema", "menu", "music", "photos"};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final boolean clear = glassLook();
    private final IconSheet sheet = new IconSheet();
    private List<VrApp> apps = shown();
    private float[][] spots = new float[0][];

    @Override
    public String title() {
        return "Bar";
    }

    @Override
    public int[] size() {
        return new int[]{640, 84};
    }

    @Override
    public float metres() {
        return 1.32f;
    }

    @Override
    public float radius() {
        return clear ? 42 : 24;
    }

    @Override
    public int tint() {
        return clear ? 0x80434B57 : 0xEB1B2027;
    }

    @Override
    public float pointerLift() {
        return 0.05f;
    }

    @Override
    public float idleRate() {
        return 2;
    }

    /** Favourites first, then whatever else is open. */
    private static List<VrApp> shown() {
        List<VrApp> out = new ArrayList<>();
        for (String id : FAVOURITES) {
            VrApp a = VrApps.byId(id);
            if (a != null) {
                out.add(a);
            }
        }
        for (AirWindow w : VrHome.windows()) {
            VrApp a = w.app == null ? null : VrApps.byId(w.app);
            if (a != null && out.stream().noneMatch(o -> o.id().equals(a.id())) && out.size() < 7) {
                out.add(a);
            }
        }
        return out;
    }

    @Override
    public void tick() {
        apps = shown();
        sheet.update(apps, clear);
    }

    @Override
    public void resized(int w, int h) {
        sheet.update(apps, clear);
    }

    @Override
    public void closed() {
        sheet.close();
    }

    @Override
    protected void draw(DrawContext ctx, float w, float h, float delta) {
        float cy = h / 2;
        // Status, opens the quick settings.
        float v = zone("status", 12, 12, 148, h - 24, () -> VrHome.showQuick(!VrHome.quickShown()));
        boolean q = VrHome.quickShown();
        R2D.round(ctx, 12, 12, 148, h - 24, clear ? 30 : 16, Colors.withAlpha(0xFFFFFF, q ? 0.20f : 0.05f + 0.10f * v));
        String time = LocalTime.now().format(TIME);
        R2D.textMid(ctx, time, 28, cy, 21, SEMI, INK);
        float x = 28 + R2D.width(time, 21, SEMI) + 12;
        float volume = MinecraftClient.getInstance().options.getSoundVolume(SoundCategory.MASTER);
        int p = Battery.percent();
        boolean two = p >= 0;
        float vy = two ? cy + 9 : cy;
        R2D.icon(ctx, volume <= 0.001f ? Icon.VOLUME_OFF : Icon.VOLUME, x, vy - 6, 12, SOFT);
        R2D.textMid(ctx, Math.round(volume * 100) + "%", x + 16, vy, 10, MEDIUM, SOFT);
        if (two) {
            battery(ctx, x, cy - 9, p, Battery.charging());
            R2D.textMid(ctx, p + "%", x + 21, cy - 9, 10, MEDIUM, SOFT);
        }
        // Apps.
        // They stay between the status and the buttons on the right, closer together when there are many.
        float from = 170, to = w - 40 - 96 - 20 - 10, n = Math.max(1, apps.size());
        float gap = Math.min(58, (to - from) / n), size = Math.min(42, gap - 7);
        float left = (from + to - n * gap) / 2;
        float[][] s = new float[apps.size()][];
        for (int i = 0; i < apps.size(); i++) {
            VrApp a = apps.get(i);
            float cx = left + i * gap + gap / 2;
            float hv = zone("bar." + a.id(), cx - gap / 2, 8, gap, h - 16, () -> click(a));
            AirWindow o = VrHome.find(a);
            if (o != null) {
                R2D.round(ctx, cx - (o.minimised() ? 2.5f : 6), h - 10, o.minimised() ? 5 : 12, 4, 2, o.minimised() ? SOFT : SpatialStyle.accent());
            }
            s[i] = new float[]{cx, cy - 2, size, hv};
        }
        spots = s;
        // Home, open windows, leave.
        float rx = w - 40;
        round(ctx, "leave", Icon.POWER, rx, cy, 20, false, VrHome::off);
        round(ctx, "open", Icon.LAYERS, rx - 48, cy, 20, VrHome.launcherShown() && tab() == LauncherContent.OPEN, () -> VrHome.showLauncher(LauncherContent.OPEN));
        round(ctx, "apps", Icon.GRID, rx - 96, cy, 20, VrHome.launcherShown() && tab() != LauncherContent.OPEN, () -> VrHome.showLauncher(LauncherContent.APPS));
    }

    private static int tab() {
        return VrHome.launcherTab();
    }

    /** Opens the app; a second click on an app that is open and in view puts it away. */
    private static void click(VrApp a) {
        AirWindow w = VrHome.find(a);
        if (w != null && !w.minimised() && !w.stowed()) {
            w.minimise(true);
        } else {
            VrHome.launch(a);
        }
    }

    static void battery(DrawContext ctx, float x, float cy, int percent, boolean charging) {
        R2D.outline(ctx, x, cy - 4, 15, 8, 2.4f, 1, SOFT);
        R2D.round(ctx, x + 15.6f, cy - 1.6f, 1.4f, 3.2f, 0.7f, SOFT);
        int c = charging ? 0xFF43D17A : percent <= 20 ? 0xFFFF5A4F : INK;
        R2D.round(ctx, x + 1.8f, cy - 2.2f, Math.max(1.4f, 11.4f * percent / 100f), 4.4f, 1, c);
    }

    @Override
    public void renderWorld(AirPainter p, float opacity) {
        for (int i = 0; i < spots.length; i++) {
            float v = spots[i][3], size = spots[i][2] * (1 + 0.16f * v), cx = spots[i][0], cy = spots[i][1] - 3 * v;
            float lift = 0.008f + 0.034f * v;
            p.glow(cx - size / 2, cy - size / 2 + 2 + 3 * v, size, size, clear ? size / 2 : size * 0.27f, 9 + 7 * v, p.hair(), Colors.withAlpha(0, 0.32f * opacity));
            p.flush();
            sheet.draw(p, i, cx, cy, size, lift, opacity);
            p.flush();
        }
    }
}
