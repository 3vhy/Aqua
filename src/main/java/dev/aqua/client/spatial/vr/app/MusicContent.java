package dev.aqua.client.spatial.vr.app;

import dev.aqua.client.music.LyricLine;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.music.Track;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.spatial.vr.UiContent;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Util;

import java.util.List;

/** What is playing, with cover, controls, lyrics and your songs. */
public final class MusicContent extends UiContent {
    private boolean songs;

    @Override
    public String title() {
        return "Music";
    }

    @Override
    public Icon icon() {
        return Icon.NOTE;
    }

    @Override
    public int[] size() {
        return new int[]{640, 360};
    }

    @Override
    public float metres() {
        return 2.3f;
    }

    @Override
    public String saveKey() {
        return "music";
    }

    @Override
    public float idleRate() {
        return MusicPlayer.get().isPlaying() ? 8 : 3;
    }

    private static String time(long ms) {
        long s = Math.max(0, ms / 1000);
        return s / 60 + ":" + (s % 60 < 10 ? "0" : "") + s % 60;
    }

    @Override
    protected void draw(DrawContext ctx, float w, float h, float delta) {
        MusicPlayer p = MusicPlayer.get();
        Track t = p.current();
        List<Track> library = p.library();
        if (t == null && library.isEmpty()) {
            empty(ctx, Icon.NOTE, "No music yet", "Put MP3, OGG or WAV files in the music folder, or play something in another player.", w / 2, h / 2 - 20);
            button(ctx, "folder", Icon.FOLDER, "Open music folder", w / 2 - 85, h / 2 + 62, 170, 34, true, () -> Util.getOperatingSystem().open(p.folder()));
            return;
        }
        float art = Math.min(188, h - 172), ax = 28, ay = 28;
        float lw = Math.min(260, w * 0.42f);
        ax += (lw - art) / 2;
        R2D.shadow(ctx, ax, ay + 6, art, art, 18, 20, 0x66000000);
        R2D.roundGradientV(ctx, ax, ay, art, art, 18, 0xFFFF7FA8, 0xFFB52A63);
        if (t != null && p.cover() != null) {
            R2D.texture(ctx, p.cover(), ax, ay, art, art, 0xFFFFFFFF);
            R2D.outline(ctx, ax, ay, art, art, 2, 1, 0x33FFFFFF);
        } else {
            R2D.icon(ctx, Icon.NOTE, ax + art * 0.34f, ay + art * 0.34f, art * 0.32f, 0xF2FFFFFF);
        }
        float cx = 28 + lw / 2, y = ay + art + 24;
        R2D.textCentered(ctx, AquaFont.ellipsize(t == null ? "Nothing playing" : t.title(), lw, 15, SEMI), cx, y, 15, SEMI, INK);
        String artist = t == null ? "Pick a song on the right" : t.artist().isBlank() ? "Unknown artist" : t.artist();
        R2D.textCentered(ctx, AquaFont.ellipsize(artist, lw, 11.5f, REGULAR), cx, y + 18, 11.5f, REGULAR, SOFT);
        if (t != null && t.durationMs() > 0) {
            float v = (float) p.positionMs() / t.durationMs();
            seek(ctx, "seek", 28, y + 39, lw, v, f -> p.seek((long) (f * t.durationMs())));
            R2D.textMid(ctx, time(p.positionMs()), 28, y + 54, 9.5f, MEDIUM, FAINT);
            R2D.textRight(ctx, time(t.durationMs()), 28 + lw, y + 54, 9.5f, MEDIUM, FAINT);
        }
        float by = y + 76;
        round(ctx, "prev", Icon.PREV, cx - 52, by, 16, false, p::previous);
        round(ctx, "play", p.isPlaying() ? Icon.PAUSE : Icon.PLAY, cx, by, 22, true, () -> {
            if (p.current() == null) {
                p.play(0);
            } else {
                p.togglePause();
            }
        });
        round(ctx, "next", Icon.NEXT, cx + 52, by, 16, false, p::next);

        float x = 28 + lw + 32, rw = w - x - 24;
        List<LyricLine> lines = t == null ? List.of() : p.lyricsFor(t);
        boolean showSongs = !library.isEmpty() && (songs || lines.isEmpty());
        if (!library.isEmpty() && !lines.isEmpty()) {
            button(ctx, "mode", songs ? Icon.EDIT : Icon.LIST, songs ? "Lyrics" : "Songs", x + rw - 84, 20, 84, 26, false, () -> songs = !songs);
        }
        float top = 58, vh = h - top - 24;
        header(ctx, showSongs ? "Songs" : "Lyrics", x, 34);
        if (showSongs) {
            float row = 40, off = scrolled(library.size() * row - vh);
            R2D.pushClip(ctx, x, top, rw, vh);
            for (int i = 0; i < library.size(); i++) {
                float ry = top + i * row - off;
                if (ry < top - row || ry > top + vh) {
                    continue;
                }
                Track s = library.get(i);
                int index = i;
                boolean on = s.equals(t);
                float v = ry > top - 14 && ry + row < top + vh + 14 ? zone("song" + i, x, ry, rw, row - 4, () -> p.play(index)) : 0;
                R2D.round(ctx, x, ry, rw, row - 4, 10, Colors.withAlpha(0xFFFFFF, (on ? 0.13f : 0.03f) + 0.09f * v));
                R2D.icon(ctx, on && p.isPlaying() ? Icon.PULSE : Icon.NOTE, x + 11, ry + 11, 14, on ? 0xFFFF7FA8 : SOFT);
                R2D.textMid(ctx, AquaFont.ellipsize(s.title(), rw - 90, 12, MEDIUM), x + 35, ry + 12, 12, MEDIUM, INK);
                R2D.textMid(ctx, AquaFont.ellipsize(s.artist(), rw - 90, 9.5f, REGULAR), x + 35, ry + 26, 9.5f, REGULAR, FAINT);
                R2D.textRight(ctx, time(s.durationMs()), x + rw - 12, ry + 18, 10, REGULAR, FAINT);
            }
            R2D.popClip(ctx);
        } else if (lines.isEmpty()) {
            scrollMax = 0;
            R2D.textMid(ctx, p.isExternal() ? "Playing in " + p.sourceApp() : "No lyrics for this song", x, top + 10, 12, REGULAR, SOFT);
        } else {
            scrollMax = 0;
            int now = p.lyricIndex();
            float off = ease("lyrics", Math.max(0, now) * 32f);
            R2D.pushClip(ctx, x, top, rw, vh);
            for (int i = 0; i < lines.size(); i++) {
                float ly = top + vh * 0.38f + i * 32 - off;
                if (ly < top - 20 || ly > top + vh + 20) {
                    continue;
                }
                float edge = Math.min(1, Math.min(ly - top + 10, top + vh - ly + 10) / 50f);
                R2D.textMid(ctx, AquaFont.ellipsize(lines.get(i).text(), rw, i == now ? 17 : 15, SEMI), x, ly, i == now ? 17 : 15, SEMI,
                        Colors.withAlpha(0xFFFFFF, Math.max(0, edge) * (i == now ? 1f : i < now ? 0.32f : 0.5f)));
            }
            R2D.popClip(ctx);
        }
    }
}
