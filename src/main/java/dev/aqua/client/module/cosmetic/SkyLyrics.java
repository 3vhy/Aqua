package dev.aqua.client.module.cosmetic;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.music.Track;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.world.Fx;
import dev.aqua.client.render.world.WorldEffect;
import dev.aqua.client.render.world.WorldText;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.ColorSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.StringSetting;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.util.math.Vec3d;

/**
 * Glowing text in the sky (R1 0:03 "fern", R2 0:01/0:05, R1 "Lyrics Text"): shows the current lyric
 * line of the playing track, or your own text.
 */
public final class SkyLyrics extends Module implements WorldEffect {
    public enum Source implements EnumSetting.Displayable {
        LYRICS("Synced lyrics"), CUSTOM("Custom text");
        final String l;

        Source(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    public enum Placement implements EnumSetting.Displayable {
        FOLLOW("Follow your view"), FIXED("Fixed in the world");
        final String l;

        Placement(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Source> source = add(new EnumSetting<>("source", "Source", Source.LYRICS));
    private final EnumSetting<Placement> placement = add(new EnumSetting<>("placement", "Placement", Placement.FOLLOW)
            .describe("Follow your view keeps the line in front of you when you turn or move"));
    private final StringSetting text = add(new StringSetting("text", "Custom text", "aqua", 48).visibleWhen(() -> isCustom()));
    private final ColorSetting color = add(new ColorSetting("color", "Text colour", 0xFFFFFFFF, false, false));
    private final ColorSetting glow = add(new ColorSetting("glow", "Glow colour", 0xFF52E4F2, false, true));
    private final NumberSetting size = add(new NumberSetting("size", "Size", 3.0, 1.0, 8.0, 0.25).unit(" blocks"));
    private final NumberSetting distance = add(new NumberSetting("distance", "Distance", 28, 10, 80, 1).unit(" blocks"));

    private final BoolSetting showNext = add(new BoolSetting("show_next", "Show next line", true)
            .describe("The coming line, smaller and dimmer, under the current one").visibleWhen(() -> !isCustom()));
    private final NumberSetting glowStrength = add(new NumberSetting("glow_strength", "Glow", 0.8, 0.0, 1.0, 0.05)
            .describe("How strongly the letters glow"));
    private final NumberSetting opacity = add(new NumberSetting("opacity", "Opacity", 1.0, 0.2, 1.0, 0.05));
    private final NumberSetting height = add(new NumberSetting("height", "Height", 0.28, -0.1, 0.8, 0.02)
            .describe("How high above the horizon the lines float (as a share of the distance)"));

    /** What is on screen: the current line, the one it replaced (leaving) and the coming one. */
    private String shown = "";
    private String leaving = "";
    private String upcoming = "";
    /** Which song and line is shown ("" when nothing): a repeated line still counts as a new line. */
    private String shownKey = "";
    private boolean slide = true;
    private Vec3d anchor;
    /** 0 -> 1 over a change of line (the old one slides up and fades, the new one rises from below). */
    private final Anim change = new Anim(1f, 420f);
    private final Anim presence = new Anim(0f, 300f);
    private final Anim pausedDim = new Anim(0f, 250f);
    private int lastIndex = -2;
    private String lastTrack = "";

    public SkyLyrics() {
        super("sky_lyrics", "Sky Lyrics", "Glowing lyric lines or your own words floating in the sky.", Category.RENDER, false,
                "lyrics text", "sky text", "3d text", "song lyrics");
    }

    private boolean isCustom() {
        return source.is(Source.CUSTOM);
    }

    /** The highlighted line and the coming one (used by the in-game tests). */
    public String shownLine() {
        return shown;
    }

    public String upcomingLine() {
        return upcoming;
    }

    /** Where the current line is drawn (null when nothing is shown); used by the in-game tests. */
    @org.jetbrains.annotations.Nullable
    public Vec3d anchor() {
        return shown.isEmpty() ? null : anchor;
    }

    /** A point ahead of the camera (horizontally), raised into the sky. */
    private Vec3d placeAhead() {
        net.minecraft.client.render.Camera cam = mc.gameRenderer.getCamera();
        double yaw = Math.toRadians(cam.getYaw());
        Vec3d flat = new Vec3d(-Math.sin(yaw), 0, Math.cos(yaw));
        Vec3d eye = cam.getCameraPos();
        return eye.add(flat.multiply(distance.d())).add(0, distance.d() * height.d(), 0);
    }

    private long lastFrame;

    /** The state of the music this frame: the track, the active line and the next one. */
    private record Now(String track, int index, String line, String next, boolean paused, boolean stopped) {}

    private Now now() {
        if (isCustom()) {
            return new Now("custom", 0, text.get(), "", false, text.get().isEmpty());
        }
        MusicPlayer mp = MusicPlayer.get();
        Track t = mp == null ? null : mp.current();
        if (t == null) {
            return new Now("", -1, "", "", false, true);
        }
        java.util.List<dev.aqua.client.music.LyricLine> lines = mp.lyricsFor(t);
        int idx = mp.lyricIndex();
        String line = idx >= 0 && idx < lines.size() ? lines.get(idx).text().strip() : "";
        String next = idx + 1 >= 0 && idx + 1 < lines.size() ? lines.get(idx + 1).text().strip() : "";
        return new Now(t.file().toString(), idx, line, next, !mp.isPlaying(), false);
    }

    @Override
    public void onTick() {
        // Prepare any new letters (accents, other scripts) outside of world rendering.
        if (mc.player != null) {
            Now n = now();
            for (String l : new String[]{n.line(), n.next()}) {
                if (!l.isEmpty()) {
                    AquaFont.worldAtlas(AquaFont.Weight.BOLD, 64).prepare(l);
                }
            }
        }
    }

    @Override
    protected void onDisable() {
        reset();
    }

    private void reset() {
        shown = leaving = upcoming = shownKey = "";
        lastIndex = -2;
        presence.snap(0f);
        change.snap(1f);
        anchor = null;
    }

    @Override
    public void renderWorld(Fx fx, VertexConsumerProvider vcp) {
        if (mc.player == null) {
            return;
        }
        Now n = now();
        if (n.stopped() || !n.track().equals(lastTrack)) {
            // Music stopped or a new song: the old words go at once.
            if (!shown.isEmpty() || !leaving.isEmpty()) {
                reset();
            }
            lastTrack = n.track();
            if (n.stopped()) {
                return;
            }
        }
        String key = n.track() + "#" + n.index();
        if (!key.equals(shownKey)) {
            boolean next = n.index() == lastIndex + 1;
            leaving = next ? shown : "";
            shown = n.line();
            shownKey = key;
            // One line on: slide. A seek or skip: just fade in the right line.
            slide = next;
            change.snap(0f).target(1f);
            if (anchor == null || presence.get() < 0.02f) {
                anchor = placeAhead();
            }
            lastIndex = n.index();
        }
        upcoming = showNext.on() ? n.next() : "";
        pausedDim.target(n.paused() ? 1f : 0f);
        presence.target(shown.isEmpty() && upcoming.isEmpty() ? 0f : 1f);
        if (anchor == null || presence.get() < 0.01f && shown.isEmpty()) {
            return;
        }
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0 ? 0f : Math.min(0.25f, (now - lastFrame) / 1000f);
        lastFrame = now;
        if (placement.is(Placement.FOLLOW)) {
            // Glide after the view (frame-rate independent) so the lines stay in sight when you turn or walk.
            Vec3d target = placeAhead();
            double k = 1 - Math.exp(-dt * 2.5);
            anchor = anchor.add(target.subtract(anchor).multiply(k));
        } else if (anchor.squaredDistanceTo(mc.player.getEyePos()) > Math.pow(distance.d() * 2.2, 2)) {
            anchor = placeAhead();
        }
        float pres = presence.get() * opacity.f() * (1f - 0.45f * pausedDim.get());
        float c = Anim.easeInOutCubic(change.get());
        float bob = (float) Math.sin(now / 900.0) * 0.25f;
        float h = size.f();
        float gap = h * 1.25f;
        float small = 0.55f;
        float g = glowStrength.f();
        if (slide && !leaving.isEmpty() && c < 1f) {
            float a = (1f - c) * pres;
            WorldText.draw(fx, vcp, leaving, anchor.x, anchor.y + bob + gap * c, anchor.z, h * (1f - 0.15f * c), AquaFont.Weight.BOLD,
                    Colors.fade(color.color(), a), glow.color(), a * 0.6f * g);
        }
        if (!shown.isEmpty()) {
            float scale = slide ? small + (1f - small) * c : 1f;
            float dim = slide ? 0.45f + 0.55f * c : c;
            float rise = slide ? gap * 0.8f * (1f - c) : 0f;
            WorldText.draw(fx, vcp, shown, anchor.x, anchor.y + bob - rise, anchor.z, h * scale, AquaFont.Weight.BOLD,
                    Colors.fade(color.color(), dim * pres), glow.color(), c * pres * g);
        }
        if (!upcoming.isEmpty()) {
            float a = 0.45f * c * pres;
            WorldText.draw(fx, vcp, upcoming, anchor.x, anchor.y + bob - gap * 0.8f, anchor.z, h * small, AquaFont.Weight.BOLD,
                    Colors.fade(color.color(), a), glow.color(), 0f);
        }
    }
}
