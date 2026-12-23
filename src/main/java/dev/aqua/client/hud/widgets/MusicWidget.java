package dev.aqua.client.hud.widgets;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.hud.Anchor;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.music.LyricLine;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.music.Track;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.util.Session;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;

import java.util.List;

/** Now playing: album art, track, artist and progress, with synced lyrics if you like (uses Music). */
public final class MusicWidget extends HudWidget {
    public enum Style implements EnumSetting.Displayable {
        ISLAND("Island and lyric line"), CARD("Card"), COMPACT("Compact");
        final String l;

        Style(String l) {
            this.l = l;
        }

        public String displayName() {
            return l;
        }
    }

    private final EnumSetting<Style> style = add(new EnumSetting<>("look", "Style", Style.ISLAND)
            .describe("Island: a small card with the controls and the lyric line under it, as in the reference"));
    private final BoolSetting nextLine = add(new BoolSetting("next_line", "Show next lyric", true)
            .describe("The coming lyric, smaller and dimmer, under the lyric line").visibleWhen(() -> style.is(Style.ISLAND)));
    private final Anim islandChange = new Anim(1f, 300f);
    private int islandIndex = -2;
    private String islandTrack = "";
    private String islandLeaving = "";
    private final BoolSetting lyrics = add(new BoolSetting("lyrics", "Show lyrics on the card", false).visibleWhen(() -> style.is(Style.CARD)));
    private final BoolSetting hideWhenIdle = add(new BoolSetting("hide_idle", "Hide when nothing plays", true));
    private final Anim lyricScroll = new Anim(0f, 260f);
    private int lastLyric = -2;

    private static final float W = 270;
    private static final float ART = 48;
    private static final float PAD = 10;

    public MusicWidget() {
        super("music_card", "Now Playing", "The song that's playing, with its progress.", Icon.NOTE, true, Anchor.TOP_CENTER, 0, 74,
                "music", "song", "lyrics", "now playing", "spotify", "music card");
        hide(align);
    }

    /** The card is composed in small units and drawn larger, so its captions stay readable. */
    @Override
    public float unitScale() {
        return 1.3f;
    }

    @Override
    public boolean hasContent() {
        MusicPlayer.State st = MusicPlayer.get().state();
        return !hideWhenIdle.on() || st == MusicPlayer.State.PLAYING || st == MusicPlayer.State.PAUSED;
    }

    private boolean lyricsAllowed() {
        dev.aqua.client.music.MusicModule m = Aqua.modules().get(dev.aqua.client.music.MusicModule.class);
        return lyrics.on() && style.is(Style.CARD) && (m == null || m.lyricsEnabled());
    }

    private boolean showLyrics(Track t, boolean preview) {
        if (!lyricsAllowed()) {
            return false;
        }
        return t != null ? !MusicPlayer.get().lyricsFor(t).isEmpty() : preview;
    }

    @Override
    public float width(boolean preview) {
        return style.is(Style.ISLAND) ? IW : style.is(Style.COMPACT) ? 220 : W;
    }

    @Override
    public float height(boolean preview) {
        if (style.is(Style.ISLAND)) {
            return CH + (islandLyrics(preview) ? 8 + PH + (nextLine.on() ? 18 : 0) : 0);
        }
        if (style.is(Style.COMPACT)) {
            return 44;
        }
        Track t = MusicPlayer.get().current();
        return PAD * 2 + ART + 22 + (showLyrics(t, preview) ? 56 : 0);
    }

    private void art(DrawContext ctx, float x, float y, float s, float alpha) {
        Identifier cover = MusicPlayer.get().cover();
        if (cover != null) {
            R2D.texture(ctx, cover, x, y, s, s, Colors.withAlpha(0xFFFFFF, Math.round(alpha * 255)));
        } else {
            Paint.gradientV(ctx, x, y, s, s, s * 0.18f, Colors.withAlpha(Tokens.gradientEnd(), alpha * 0.9f),
                    Colors.withAlpha(Tokens.gradientStart(), alpha * 0.55f));
            R2D.icon(ctx, Icon.NOTE, x + s * 0.25f, y + s * 0.25f, s * 0.5f, Colors.withAlpha(0xFFFFFFFF, alpha));
        }
    }

    private String[] titles(Track t, boolean preview) {
        if (t == null) {
            return new String[]{preview ? "Sample Track" : "Nothing playing", preview ? "Sample Artist" : "Play something in Spotify"};
        }
        String artist = t.artist().isEmpty() ? "Unknown artist" : t.artist();
        MusicPlayer mp = MusicPlayer.get();
        if (mp.sourceApp() != null) {
            artist += "  ·  " + mp.sourceApp();
        }
        return new String[]{t.title(), artist};
    }

    private void equaliser(DrawContext ctx, float right, float baseY, float alpha) {
        MusicPlayer mp = MusicPlayer.get();
        float time = (System.currentTimeMillis() % 100000L) / 1000f;
        for (int i = 0; i < 4; i++) {
            float bh = mp.isPlaying() ? 3f + 9f * (0.5f + 0.5f * (float) Math.sin(time * (5f + i * 1.9f) + i)) : 3f;
            Paint.fill(ctx, right - 4 * 4.5f + i * 4.5f, baseY - bh, 2.5f, bh, 1.25f, Colors.withAlpha(accentColor(), alpha));
        }
    }

    private void drawCompact(DrawContext ctx, boolean preview, float alpha) {
        MusicPlayer mp = MusicPlayer.get();
        Track t = mp.current();
        float w = width(preview);
        HudKit.surface(ctx, this, 0, 0, w, 44, HudKit.CARD_R, alpha);
        art(ctx, 7, 7, 30, alpha);
        String[] tt = titles(t, preview);
        HudKit.text(ctx, this, AquaFont.ellipsize(tt[0], w - 80, 12.5f, Weight.SEMIBOLD), 45, 15, 12.5f, Weight.SEMIBOLD,
                Colors.withAlpha(Tokens.textPrimary(), alpha));
        HudKit.text(ctx, this, AquaFont.ellipsize(tt[1], w - 80, 10.5f, Weight.MEDIUM), 45, 29, 10.5f, Weight.MEDIUM,
                Colors.withAlpha(Tokens.textSecondary(), alpha));
        equaliser(ctx, w - 10, 26, alpha);
        long dur = t != null ? t.durationMs() : 0;
        float frac = dur > 0 ? Math.min(1f, mp.positionMs() / (float) dur) : (preview ? 0.3f : 0f);
        HudKit.bar(ctx, 45, 38, w - 55, 2f, frac, accentColor(), alpha);
    }

    // ------------------------------------------------------------------ island (reference 0:28-0:39)

    private static final float IW = 344, CW = 250, CH = 94, PH = 34;

    private boolean islandLyrics(boolean preview) {
        dev.aqua.client.music.MusicModule m = Aqua.modules().get(dev.aqua.client.music.MusicModule.class);
        if (m != null && !m.lyricsEnabled()) {
            return false;
        }
        Track t = MusicPlayer.get().current();
        return t != null ? !MusicPlayer.get().lyricsFor(t).isEmpty() : preview;
    }

    private void drawIsland(DrawContext ctx, boolean preview, float alpha) {
        MusicPlayer mp = MusicPlayer.get();
        Track t = mp.current();
        float cx0 = (IW - CW) / 2f;
        HudKit.surface(ctx, this, cx0, 0, CW, CH, 14, alpha);
        int white = Colors.withAlpha(0xFFFFFFFF, alpha), muted = Colors.withAlpha(0xFF9A9AA2, alpha);
        // The note tile (or the cover).
        Identifier cover = mp.cover();
        if (cover != null) {
            R2D.texture(ctx, cover, cx0 + 16, 16, 44, 44, Colors.withAlpha(0xFFFFFF, Math.round(alpha * 255)));
        } else {
            Paint.fill(ctx, cx0 + 16, 16, 44, 44, 9, Colors.withAlpha(0xFF2A2A2E, alpha));
            R2D.icon(ctx, Icon.NOTE, cx0 + 27, 27, 22, white);
        }
        String title = t != null ? t.title() : (preview ? "Sample Track" : "None");
        float mid = cx0 + 70 + (CW - 70 - 12) / 2f;
        HudKit.textCentered(ctx, this, AquaFont.ellipsize(title, CW - 90, 11f, Weight.SEMIBOLD), mid, 20, 11f, Weight.SEMIBOLD, white);
        // Previous, play / pause in a circle, next.
        R2D.icon(ctx, Icon.CHEVRON_LEFT, mid - 34, 40, 12, muted);
        Paint.circle(ctx, mid, 46, 12, Colors.withAlpha(0xFF3A3A40, alpha));
        R2D.icon(ctx, mp.isPlaying() ? Icon.PAUSE : Icon.PLAY, mid - 6, 40, 12, white);
        R2D.icon(ctx, Icon.CHEVRON_RIGHT, mid + 22, 40, 12, muted);
        long pos = t == null ? (preview ? 61000 : 0) : mp.positionMs();
        long dur = t == null ? (preview ? 215000 : 0) : t.durationMs();
        float frac = dur > 0 ? Math.min(1f, pos / (float) dur) : 0f;
        HudKit.text(ctx, this, Session.format(pos), cx0 + 70, 78, 8.5f, Weight.MEDIUM, muted);
        String total = dur > 0 ? Session.format(dur) : "0:00";
        HudKit.textRight(ctx, this, total, cx0 + CW - 12, 78, 8.5f, Weight.MEDIUM, muted);
        float bx = cx0 + 70 + 28, bw = CW - 70 - 12 - 56;
        HudKit.bar(ctx, bx, 77, bw, 2f, frac, 0xFFFFFFFF, alpha);
        if (!islandLyrics(preview)) {
            return;
        }
        // The lyric line: an equaliser and the current line, which slides up when the next one comes.
        List<LyricLine> lines = t != null ? mp.lyricsFor(t) : List.of(new LyricLine(0, "Sample Lyrics Line"), new LyricLine(1, "The next line"));
        int idx = t != null ? mp.lyricIndex() : 0;
        String trackKey = t != null ? t.file().toString() : "preview";
        String cur = idx >= 0 && idx < lines.size() ? lines.get(idx).text().strip() : "";
        if (!trackKey.equals(islandTrack)) {
            islandTrack = trackKey;
            islandIndex = idx;
            islandLeaving = "";
            islandChange.snap(1f);
        } else if (idx != islandIndex) {
            islandLeaving = islandIndex >= 0 && islandIndex < lines.size() ? lines.get(islandIndex).text().strip() : "";
            if (idx != islandIndex + 1) {
                islandLeaving = ""; // a seek: no slide
            }
            islandIndex = idx;
            islandChange.snap(0f).target(1f);
        }
        float py = CH + 8;
        HudKit.surface(ctx, this, 0, py, IW, PH, PH / 2f, alpha);
        float time = (System.currentTimeMillis() % 100000L) / 1000f;
        for (int i = 0; i < 3; i++) {
            float bh = mp.isPlaying() || t == null ? 4f + 9f * (0.5f + 0.5f * (float) Math.sin(time * (6f + i * 2.1f) + i * 1.7f)) : 4f;
            Paint.fill(ctx, 16 + i * 4.5f, py + PH / 2f + 6.5f - bh, 2.4f, bh, 1.2f, white);
        }
        float c = Anim.easeOutCubic(islandChange.get());
        R2D.pushClip(ctx, 34, py + 2, IW - 44, PH - 4);
        if (!islandLeaving.isEmpty() && c < 1f) {
            HudKit.text(ctx, this, AquaFont.ellipsize(islandLeaving, IW - 52, 11f, Weight.MEDIUM), 36, py + PH / 2f - 14 * c, 11f, Weight.MEDIUM,
                    Colors.withAlpha(0xFFFFFFFF, alpha * (1f - c)));
        }
        if (!cur.isEmpty()) {
            float rise = islandLeaving.isEmpty() ? 0f : 14 * (1f - c);
            HudKit.text(ctx, this, AquaFont.ellipsize(cur, IW - 52, 11f, Weight.MEDIUM), 36, py + PH / 2f + rise, 11f, Weight.MEDIUM,
                    Colors.withAlpha(0xFFFFFFFF, alpha * (islandLeaving.isEmpty() ? c : 1f)));
        } else {
            HudKit.text(ctx, this, "♪", 36, py + PH / 2f, 11f, Weight.MEDIUM, muted);
        }
        R2D.popClip(ctx);
        if (nextLine.on() && idx + 1 >= 0 && idx + 1 < lines.size()) {
            String next = lines.get(idx + 1).text().strip();
            HudKit.textCentered(ctx, this, AquaFont.ellipsize(next, IW - 40, 8.5f, Weight.MEDIUM), IW / 2f, py + PH + 10, 8.5f, Weight.MEDIUM,
                    Colors.withAlpha(0xFF9A9AA2, alpha * 0.85f * c));
        }
    }

    @Override
    public void draw(DrawContext ctx, boolean preview, float alpha) {
        if (style.is(Style.ISLAND)) {
            drawIsland(ctx, preview, alpha);
            return;
        }
        if (style.is(Style.COMPACT)) {
            drawCompact(ctx, preview, alpha);
            return;
        }
        MusicPlayer mp = MusicPlayer.get();
        Track t = mp.current();
        float h = height(preview);
        HudKit.surface(ctx, this, 0, 0, W, h, 12, alpha);
        art(ctx, PAD, PAD, ART, alpha);
        String[] tt = titles(t, preview);
        float tx = PAD + ART + 12;
        HudKit.text(ctx, this, AquaFont.ellipsize(tt[0], W - tx - 34, 14f, Weight.SEMIBOLD), tx, PAD + 15, 14f, Weight.SEMIBOLD,
                Colors.withAlpha(Tokens.textPrimary(), alpha));
        HudKit.text(ctx, this, AquaFont.ellipsize(tt[1], W - tx - 14, 11.5f, Weight.MEDIUM), tx, PAD + 34, 11.5f, Weight.MEDIUM,
                Colors.withAlpha(Tokens.textSecondary(), alpha));
        equaliser(ctx, W - PAD, PAD + 20, alpha);
        long pos = t == null ? (preview ? 61000 : 0) : mp.positionMs();
        long dur = t == null ? (preview ? 215000 : 0) : t.durationMs();
        float frac = dur > 0 ? Math.min(1f, pos / (float) dur) : 0f;
        float by = PAD + ART + 13;
        int muted = Colors.withAlpha(Tokens.textSecondary(), alpha);
        HudKit.text(ctx, this, Session.format(pos), PAD, by, 10.5f, Weight.MEDIUM, muted);
        HudKit.textRight(ctx, this, dur > 0 ? Session.format(dur) : "N/A", W - PAD, by, 10.5f, Weight.MEDIUM, muted);
        HudKit.bar(ctx, PAD + 38, by - 1.25f, W - PAD * 2 - 76, 2.5f, frac, accentColor(), alpha);

        if (showLyrics(t, preview)) {
            List<LyricLine> lines = t != null ? mp.lyricsFor(t) : List.of(new LyricLine(0, "First sample lyric line"),
                    new LyricLine(1, "Current sample lyric line"), new LyricLine(2, "Next sample lyric line"));
            int idx = t != null ? mp.lyricIndex() : 1;
            if (idx != lastLyric) {
                lyricScroll.snap(1f).target(0f);
                lastLyric = idx;
            }
            float sc = lyricScroll.get();
            float top = PAD + ART + 26;
            R2D.pushClip(ctx, 6, top, W - 12, 52);
            for (int k = -2; k <= 2; k++) {
                int li = idx + k;
                if (li < 0 || li >= lines.size()) {
                    continue;
                }
                float rel = k + sc;
                float vis = Math.max(0f, Math.min(1f, 2f - Math.abs(rel)));
                if (vis <= 0.01f) {
                    continue;
                }
                float ly = top + 26 + rel * 17f;
                boolean cur = k == 0;
                float size = cur ? 12.5f : 11f;
                Weight wt = cur ? Weight.SEMIBOLD : Weight.MEDIUM;
                String txt = AquaFont.ellipsize(lines.get(li).text(), W - PAD * 2, size, wt);
                HudKit.text(ctx, this, txt, PAD, ly, size, wt,
                        Colors.withAlpha(cur ? Tokens.textPrimary() : Tokens.textSecondary(), alpha * vis * (cur ? 1f : 0.7f)));
            }
            R2D.popClip(ctx);
        }
    }
}
