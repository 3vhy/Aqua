package dev.aqua.client.phone.apps;

import dev.aqua.client.Aqua;
import dev.aqua.client.music.LyricLine;
import dev.aqua.client.music.MusicModule;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.music.Track;
import dev.aqua.client.phone.ui.Field;
import dev.aqua.client.phone.ui.RoundTex;
import dev.aqua.client.phone.ui.Scroll;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.phone.ui.UiApp;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.util.Util;

import java.util.List;
import java.util.Locale;

/** Aqua's music player on the phone. */
public final class MusicApp extends UiApp {
    private static final int PINK = 0xFFFF3B66;
    private boolean playing;
    private boolean lyrics;
    private final Field search = new Field(60);

    public MusicApp() {
        super("music", "Music", Icon.NOTE, 0xFFFF6E8E, 0xFFE8264F);
    }

    static void cover(Ui u, MusicPlayer m, float x, float y, float s, float r) {
        if (m.current() != null && m.cover() != null) {
            RoundTex.draw(u.ctx, m.cover(), x, y, s, s, r, 1);
        } else {
            tile(u, m.current() == null ? "" : m.current().title(), x, y, s, r);
        }
    }

    private static void tile(Ui u, String title, float x, float y, float s, float r) {
        float h = Math.floorMod(title.hashCode(), 360) / 360f;
        R2D.roundGradientV(u.ctx, x, y, s, s, r, Colors.hsv(h, 0.55f, 0.95f, 255), Colors.hsv((h + 0.1f) % 1, 0.75f, 0.62f, 255));
        u.icon(Icon.NOTE, x + s / 2, y + s / 2, s * 0.45f, 0xE6FFFFFF);
    }

    static String time(long ms) {
        long s = Math.max(0, ms) / 1000;
        return String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    @Override
    public boolean lightBackground() {
        return !playing && super.lightBackground();
    }

    @Override
    protected void draw(Ui u) {
        MusicPlayer m = MusicPlayer.get();
        if (m.current() == null) {
            playing = false;
        }
        if (playing) {
            now(u, m);
            return;
        }
        float y = u.title("Music"), cw = Math.min(680, u.w - 32), x = (u.w - cw) / 2;
        List<Track> all = m.library();
        boolean mini = m.current() != null;
        float bottom = u.h - (mini ? u.bottom + 70 : 0);
        if (all.isEmpty()) {
            u.empty(Icon.NOTE, m.scanning() ? "Looking for songs" : "No songs yet", "Put .ogg or .mp3 files in the music folder. Music playing in another app also shows up here.", u.h * 0.42f);
            u.button("mfolder", "Open the music folder", Icon.FOLDER, u.w / 2 - 130, u.h * 0.42f + 100, 260, 46, PINK, 0xFFFFFFFF, () -> Util.getOperatingSystem().open(m.folder()));
            u.button("mscan", "Look again", Icon.RESET, u.w / 2 - 130, u.h * 0.42f + 156, 260, 46, u.fill, u.text, m::rescan);
        } else {
            u.field("msearch", search, x, y, cw, 38, "Search songs", Icon.SEARCH);
            float bw = (cw - 12) / 2;
            u.button("mplay", "Play", Icon.PLAY, x, y + 50, bw, 44, u.fill, PINK, () -> m.play(0));
            u.button("mshuffle", "Shuffle", Icon.SPARKLES, x + bw + 12, y + 50, bw, 44, u.fill, PINK, () -> {
                MusicModule mm = Aqua.module(MusicModule.class);
                if (mm != null) {
                    mm.shuffleSetting().set(true);
                }
                m.play((int) (Math.random() * all.size()));
            });
            float top = y + 106;
            Scroll s = u.beginScroll("songs", 0, top, u.w, bottom - top);
            String q = search.get().toLowerCase(Locale.ROOT);
            float yy = 0;
            for (int i = 0; i < all.size(); i++) {
                Track t = all.get(i);
                if (!q.isEmpty() && !(t.title() + " " + t.artist()).toLowerCase(Locale.ROOT).contains(q)) {
                    continue;
                }
                if (yy - s.offset() > -62 && yy - s.offset() < bottom - top) {
                    int k = i;
                    boolean on = i == m.index() && !m.isExternal() && m.current() != null;
                    boolean down = u.tap("song" + i, x, yy, cw, 60, () -> {
                        if (t.supported()) {
                            m.play(k);
                        } else {
                            u.toast(t.problem());
                        }
                    });
                    if (down || u.over(x, yy, cw, 60)) {
                        u.round(x - 6, yy + 1, cw + 12, 58, 12, u.fill);
                    }
                    if (on) {
                        cover(u, m, x + 2, yy + 7, 46, 8);
                    } else {
                        tile(u, t.title(), x + 2, yy + 7, 46, 8);
                    }
                    u.textFit(t.title(), x + 60, yy + 21, cw - 120, 16, Ui.M, on ? PINK : t.supported() ? u.text : u.text3);
                    u.textFit(t.artist(), x + 60, yy + 41, cw - 120, 13.5f, Ui.R, u.text2);
                    u.right(time(t.durationMs()), x + cw - 4, yy + 30, 13.5f, Ui.M, u.text2);
                }
                yy += 60;
            }
            u.endScroll(s, yy + 12);
        }
        if (mini) {
            float by = u.h - u.bottom - 62;
            R2D.shadow(u.ctx, x - 4, by + 4, cw + 8, 58, 18, 18, 0x40000000);
            u.round(x - 4, by, cw + 8, 58, 18, u.dark ? 0xFF2A2A2F : 0xFFFFFFFF);
            u.tap("mini", x - 4, by, cw + 8, 58, () -> playing = true);
            cover(u, m, x + 4, by + 7, 44, 9);
            u.textFit(m.current().title(), x + 60, by + 21, cw - 150, 15.5f, Ui.S, u.text);
            u.textFit(m.current().artist(), x + 60, by + 40, cw - 150, 13, Ui.R, u.text2);
            u.iconButton("miniplay", m.isPlaying() ? Icon.PAUSE : Icon.PLAY, x + cw - 62, by + 29, 23, u.text, m::togglePause);
            u.iconButton("mininext", Icon.NEXT, x + cw - 20, by + 29, 21, u.text, m::next);
        }
    }

    private void now(Ui u, MusicPlayer m) {
        Track t = m.current();
        float h = Math.floorMod(t.title().hashCode(), 360) / 360f;
        R2D.roundGradientV(u.ctx, 0, 0, u.w, u.h, 0, Colors.hsv(h, 0.45f, 0.42f, 255), Colors.hsv((h + 0.08f) % 1, 0.6f, 0.13f, 255));
        u.palette(true);
        u.iconButton("nowback", Icon.CHEVRON_DOWN, 28, u.top + 16, 22, 0xFFFFFFFF, () -> playing = false);
        u.center(m.isExternal() ? "Playing in " + m.sourceApp() : "Now playing", u.w / 2, u.top + 16, 13.5f, Ui.S, 0xB3FFFFFF);
        List<LyricLine> lines = m.lyricsFor(t);
        boolean wide = u.w > 600;
        float cw = Math.min(wide ? 340 : 420, u.w - 56), x = wide ? u.w / 2 + 14 : (u.w - cw) / 2;
        float controls = 250, avail = u.h - u.top - u.bottom - 50 - (wide ? 0 : controls);
        float cs = Math.min(cw, avail);
        float cx = wide ? Math.max(28, u.w / 2 - 14 - cs) : (u.w - cs) / 2, cy = u.top + 44 + (wide ? 0 : (avail - cs) / 2);
        if (lyrics && !lines.isEmpty()) {
            lyrics(u, m, lines, wide ? 28 : 28, u.top + 44, wide ? u.w / 2 - 50 : u.w - 56, avail);
        } else {
            float k = u.anim("coverbig", m.isPlaying() ? 1 : 0.86f, 260), d = cs * k;
            R2D.shadow(u.ctx, cx + (cs - d) / 2, cy + (cs - d) / 2 + 12, d, d, 16, 34, 0x80000000);
            cover(u, m, cx + (cs - d) / 2, cy + (cs - d) / 2, d, 16);
        }
        float y = wide ? u.top + 44 + (avail - controls) / 2 + 10 : u.h - u.bottom - controls + 6;
        u.textFit(t.title(), x, y + 14, cw - 50, 22, Ui.S, 0xFFFFFFFF);
        u.textFit(t.artist(), x, y + 40, cw - 50, 17, Ui.R, 0xB3FFFFFF);
        if (!lines.isEmpty()) {
            u.disc("lyr", Icon.LIST, x + cw - 18, y + 26, 17, lyrics ? 0xFFFFFFFF : 0x33FFFFFF, lyrics ? 0xFF1A1A1D : 0xFFFFFFFF, () -> lyrics = !lyrics);
        }
        long d = Math.max(1, t.durationMs()), p = Math.min(d, m.positionMs());
        float by = y + 74, k = (float) p / d;
        float[] sc = u.wheels.computeIfAbsent("seek", q -> new float[]{-1});
        u.draggable("seek", x - 6, by - 16, cw + 12, 32, (px, py, ph) -> {
            sc[0] = Math.max(0, Math.min(1, (px - 6) / cw));
            if (ph == Ui.Drag.UP) {
                m.seek((long) (sc[0] * d));
                sc[0] = -1;
            }
        });
        if (sc[0] >= 0) {
            k = sc[0];
        }
        float g = u.anim("seekg", sc[0] >= 0) * 3;
        R2D.round(u.ctx, x, by - 3 - g / 2, cw, 6 + g, 3 + g / 2, 0x40FFFFFF);
        R2D.round(u.ctx, x, by - 3 - g / 2, Math.max(6, cw * k), 6 + g, 3 + g / 2, 0xE6FFFFFF);
        u.text(time((long) (k * d)), x, by + 17, 12, Ui.M, 0x99FFFFFF);
        u.right("-" + time(d - (long) (k * d)), x + cw, by + 17, 12, Ui.M, 0x99FFFFFF);
        float py = y + 138, mid = x + cw / 2;
        MusicModule mm = Aqua.module(MusicModule.class);
        u.iconButton("prev", Icon.PREV, mid - 76, py, 34, 0xFFFFFFFF, m::previous);
        u.iconButton("play", m.isPlaying() ? Icon.PAUSE : Icon.PLAY, mid, py, 44, 0xFFFFFFFF, m::togglePause);
        u.iconButton("next", Icon.NEXT, mid + 76, py, 34, 0xFFFFFFFF, m::next);
        if (mm != null) {
            boolean sh = mm.shuffleSetting().on(), one = mm.repeatOne();
            u.iconButton("shuffle", Icon.SPARKLES, x + 14, py, 21, sh ? PINK : 0x99FFFFFF, () -> {
                mm.shuffleSetting().set(!sh);
                u.toast(sh ? "Shuffle off" : "Shuffle on");
            });
            u.iconButton("repeat", Icon.RESET, x + cw - 14, py, 21, one ? PINK : 0x99FFFFFF, () -> {
                mm.repeatSetting().cycle(1);
                u.toast("Repeat: " + dev.aqua.client.setting.EnumSetting.display(mm.repeatSetting().get()));
            });
            if (!m.isExternal()) {
                float vy = y + 198;
                u.icon(Icon.VOLUME, x + 7, vy, 15, 0x99FFFFFF);
                u.slider("vol", (float) (mm.volumeSetting().get() / mm.volumeSetting().max()), x + 28, vy, cw - 40, 0xE6FFFFFF, v -> mm.volumeSetting().set(v * mm.volumeSetting().max()));
            }
        }
    }

    private void lyrics(Ui u, MusicPlayer m, List<LyricLine> lines, float x, float y, float w, float h) {
        int at = m.lyricIndex();
        u.clip(x, y, w, h);
        float line = 46, off = u.anim("lyroff", Math.max(0, at) * line, 320);
        for (int i = 0; i < lines.size(); i++) {
            float ly = y + h * 0.36f + i * line - off;
            if (ly < y - line || ly > y + h + line || lines.get(i).text().isBlank()) {
                continue;
            }
            float near = Math.max(0.15f, 1 - Math.abs(i - Math.max(0, at)) * 0.2f);
            long t = lines.get(i).timeMs();
            u.tap("ly" + i, x, ly - 20, w, 40, () -> m.seek(t));
            u.textFit(lines.get(i).text(), x, ly, w, 23, Ui.B, Colors.withAlpha(0xFFFFFF, i == at ? 1f : 0.42f * near + 0.1f));
        }
        u.unclip();
    }

    @Override
    public boolean page(int dir) {
        if (MusicPlayer.get().current() == null) {
            return false;
        }
        if (dir > 0) {
            MusicPlayer.get().next();
        } else {
            MusicPlayer.get().previous();
        }
        return true;
    }

    @Override
    public boolean back() {
        if (super.back()) {
            return true;
        }
        if (playing) {
            playing = false;
            return true;
        }
        return false;
    }
}
