package dev.aqua.client.garage;

import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.music.Track;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.render.surface.GuiSurface;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

/** The screen on the dash: a map, the music and the ride's own buttons. You look at a button and click it. */
final class DashScreen {
    static final int W = 320, H = 160;
    private static final float R = 9;

    enum Button { PREVIOUS, PLAY, NEXT, ZOOM, LIGHTS, HORN }

    private final GuiSurface surface = new GuiSurface("garage_dash", W, H, 3);
    private final GuiSurface dials = new GuiSurface("garage_dials", 176, 60, 3);
    private int zoom;
    /** Where you look on the screen (in its own units), or NaN. */
    private float px = Float.NaN, py;
    private float flash;
    @Nullable private Button last;

    GuiSurface surface() {
        return surface;
    }

    GuiSurface dials() {
        return dials;
    }

    void point(float u, float v) {
        px = u * W;
        py = v * H;
    }

    void away() {
        px = Float.NaN;
    }

    boolean pointing() {
        return !Float.isNaN(px);
    }

    private static float[] spot(Button b) {
        return switch (b) {
            case PREVIOUS -> new float[]{202, 76, 24, 24};
            case PLAY -> new float[]{228, 72, 32, 32};
            case NEXT -> new float[]{262, 76, 24, 24};
            case ZOOM -> new float[]{128, 128, 22, 22};
            case LIGHTS -> new float[]{168, 116, 68, 34};
            case HORN -> new float[]{242, 116, 68, 34};
        };
    }

    @Nullable
    Button under() {
        if (pointing()) {
            for (Button b : Button.values()) {
                float[] s = spot(b);
                if (px >= s[0] - 2 && px <= s[0] + s[2] + 2 && py >= s[1] - 2 && py <= s[1] + s[3] + 2) {
                    return b;
                }
            }
        }
        return null;
    }

    /** The middle of a button as shares of the screen (for the tests). */
    static float[] middle(Button b) {
        float[] s = spot(b);
        return new float[]{(s[0] + s[2] / 2) / W, (s[1] + s[3] / 2) / H};
    }

    /** Presses what you look at; lights and horn are answered by the garage. */
    @Nullable
    Button press() {
        Button b = under();
        if (b == null) {
            return null;
        }
        last = b;
        flash = 1;
        switch (b) {
            case PREVIOUS -> MusicPlayer.get().previous();
            case PLAY -> MusicPlayer.get().togglePause();
            case NEXT -> MusicPlayer.get().next();
            case ZOOM -> zoom = (zoom + 1) % 3;
            default -> {
            }
        }
        return b;
    }

    int zoom() {
        return zoom;
    }

    void draw(Garage g, WorldEye.Picture map, float dt) {
        flash = Math.max(0, flash - dt * 4);
        surface.draw(ctx -> paint(ctx, g, map));
        if (g.model().dials != null) {
            dials.draw(ctx -> clocks(ctx, g));
        }
    }

    private void paint(DrawContext ctx, Garage g, WorldEye.Picture map) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Paint.gradientV(ctx, 0, 0, W, H, 7, 0xFF10121A, 0xFF07080C);
        // Map: north is up and you are in the middle.
        float mx = 8, my = 8, ms = 144;
        Paint.fill(ctx, mx, my, ms, ms, R, 0xFF161922);
        int blocks = zoom == 0 ? 48 : zoom == 1 ? 80 : 124;
        if (mc.player != null) {
            float f = blocks / 128f, ox = (float) (mc.player.getX() - g.eyeOfWorld().mapX()) / 128f, oy = (float) (mc.player.getZ() - g.eyeOfWorld().mapZ()) / 128f;
            float u0 = 0.5f + ox - f / 2, v0 = 0.5f + oy - f / 2;
            R2D.textureRegionNearest(ctx, map.id, mx, my, ms, ms, u0, v0, u0 + f, v0 + f, 0xFFFFFFFF);
        }
        Paint.borderV(ctx, mx, my, ms, ms, R, 1.5f, 0x40FFFFFF, 0x18FFFFFF);
        // The arrow.
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(mx + ms / 2, my + ms / 2);
        ctx.getMatrices().rotate((float) Math.toRadians(g.heading() + 180));
        Paint.radial(ctx, 0, 0, 17, Colors.withAlpha(Tokens.accent(), 0.65f));
        R2D.icon(ctx, Icon.HEADING, -9, -9, 18, 0xFFFFFFFF);
        ctx.getMatrices().popMatrix();
        for (int i = 0; i < 4; i++) {
            float a = i * (float) Math.PI / 2;
            R2D.textCentered(ctx, "NESW".substring(i, i + 1), mx + ms / 2 + (float) Math.sin(a) * (ms / 2 - 9), my + ms / 2 - (float) Math.cos(a) * (ms / 2 - 9), 9, Weight.BOLD, i == 0 ? 0xFFFFFFFF : 0xB0FFFFFF);
        }
        round(ctx, Button.ZOOM, zoom == 0 ? "1" : zoom == 1 ? "2" : "3", null, false);
        // Speed.
        String speed = String.valueOf(Math.round(g.kmh()));
        R2D.textMid(ctx, speed, 164, 24, 27, Weight.BOLD, 0xFFFFFFFF);
        R2D.textMid(ctx, "km/h", 168 + R2D.width(speed, 27, Weight.BOLD), 29, 10, Weight.MEDIUM, 0xFF9A9DB0);
        java.time.LocalTime t = java.time.LocalTime.now();
        R2D.textRight(ctx, String.format("%02d:%02d", t.getHour(), t.getMinute()), W - 12, 20, 13, Weight.SEMIBOLD, 0xFFE8E9F2);
        // Music.
        MusicPlayer mp = MusicPlayer.get();
        Track track = mp.current();
        Paint.fill(ctx, 160, 42, W - 168, 68, R, 0xFF1A1D28);
        Identifier cover = mp.cover();
        if (cover != null) {
            R2D.texture(ctx, cover, 166, 48, 28, 28, 0xFFFFFFFF);
        } else {
            Paint.gradientV(ctx, 166, 48, 28, 28, 6, Tokens.gradientEnd(), Tokens.gradientStart());
            R2D.icon(ctx, Icon.NOTE, 173, 55, 14, 0xFFFFFFFF);
        }
        R2D.textMid(ctx, AquaFont.ellipsize(track != null ? track.title() : "Nothing playing", 108, 11, Weight.SEMIBOLD), 200, 54, 11, Weight.SEMIBOLD, 0xFFFFFFFF);
        R2D.textMid(ctx, AquaFont.ellipsize(track != null ? track.artist() : "Start a song in Music", 108, 9, Weight.MEDIUM), 200, 66, 9, Weight.MEDIUM, 0xFF9A9DB0);
        round(ctx, Button.PREVIOUS, null, Icon.PREV, false);
        round(ctx, Button.PLAY, null, mp.isPlaying() ? Icon.PAUSE : Icon.PLAY, true);
        round(ctx, Button.NEXT, null, Icon.NEXT, false);
        tile(ctx, Button.LIGHTS, Icon.SUN, "Lights", g.lights());
        tile(ctx, Button.HORN, Icon.SPEAKER, g.ride().kind == Ride.Kind.CYCLE ? "Bell" : "Horn", last == Button.HORN && flash > 0);
        if (pointing()) {
            Paint.radial(ctx, px, py, 9, Colors.withAlpha(0xFFFFFFFF, 0.5f));
            Paint.circle(ctx, px, py, 3, 0xFFFFFFFF);
        }
    }

    private void round(DrawContext ctx, Button b, @Nullable String text, @Nullable Icon icon, boolean main) {
        float[] s = spot(b);
        boolean over = under() == b;
        float r = s[2] / 2;
        if (main) {
            Paint.gradientV(ctx, s[0], s[1], s[2], s[3], r, Tokens.gradientEnd(), Tokens.gradientStart());
        } else {
            Paint.fill(ctx, s[0], s[1], s[2], s[3], r, over ? 0xE0454A60 : 0xC02A2E3C);
        }
        if (over) {
            Paint.border(ctx, s[0], s[1], s[2], s[3], r, 1.5f, 0xB0FFFFFF);
        }
        if (icon != null) {
            float k = main ? 14 : 11;
            R2D.icon(ctx, icon, s[0] + r - k / 2, s[1] + r - k / 2, k, 0xFFFFFFFF);
        } else if (text != null) {
            R2D.textCentered(ctx, text + "x", s[0] + r, s[1] + r, 9, Weight.SEMIBOLD, 0xFFFFFFFF);
        }
    }

    private void tile(DrawContext ctx, Button b, Icon icon, String text, boolean on) {
        float[] s = spot(b);
        boolean over = under() == b;
        if (on) {
            Paint.gradientH(ctx, s[0], s[1], s[2], s[3], R, Tokens.gradientStart(), Tokens.gradientEnd());
        } else {
            Paint.fill(ctx, s[0], s[1], s[2], s[3], R, over ? 0xFF323648 : 0xFF1A1D28);
        }
        if (over) {
            Paint.border(ctx, s[0], s[1], s[2], s[3], R, 1.5f, 0xB0FFFFFF);
        }
        R2D.icon(ctx, icon, s[0] + 9, s[1] + s[3] / 2 - 7, 14, 0xFFFFFFFF);
        R2D.textMid(ctx, text, s[0] + 28, s[1] + s[3] / 2, 10, Weight.SEMIBOLD, 0xFFFFFFFF);
    }

    /** Two round clocks behind the wheel: revs and speed. */
    private void clocks(DrawContext ctx, Garage g) {
        for (int i = 0; i < 2; i++) {
            float cx = 44 + i * 88, cy = 34, v = i == 0 ? 0.12f + 0.80f * g.rev() : Math.min(1, g.kmh() / 60f);
            Paint.circle(ctx, cx, cy, 26, 0xF00A0B10);
            R2D.ring(ctx, cx, cy, 25, 1.4f, 0xFF7E8494);
            for (int k = 0; k <= 10; k++) {
                double a = Math.toRadians(-220 + 26 * k);
                float c = (float) Math.cos(a), s = (float) Math.sin(a);
                boolean red = i == 0 && k >= 8;
                R2D.line(ctx, cx + c * 22, cy + s * 22, cx + c * (k % 2 == 0 ? 17 : 19), cy + s * (k % 2 == 0 ? 17 : 19), 1.3f, red ? 0xFFFF4B55 : 0xFFE6E9F2);
            }
            double a = Math.toRadians(-220 + 260 * v);
            R2D.line(ctx, cx, cy, cx + (float) Math.cos(a) * 19, cy + (float) Math.sin(a) * 19, 1.9f, Tokens.accent());
            Paint.circle(ctx, cx, cy, 3.4f, 0xFFDDE0EA);
            R2D.textCentered(ctx, i == 0 ? "rev" : String.valueOf(Math.round(g.kmh())), cx, cy + 14, i == 0 ? 6.5f : 9, Weight.SEMIBOLD, 0xFFFFFFFF);
        }
        if (g.lights()) {
            R2D.icon(ctx, Icon.SUN, 83, 20, 10, 0xFF5CE08A);
        }
    }
}
