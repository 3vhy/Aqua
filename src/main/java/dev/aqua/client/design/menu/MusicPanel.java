package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.music.LyricLine;
import dev.aqua.client.music.MusicModule;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.music.Track;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.util.Session;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The music player: the cover large, what is playing, a seek bar, the transport, the lyric lines
 * around now, and the library. Shown by the Music app and on the Music module's page.
 */
final class MusicPanel {
    private MusicPanel() {}

    private static float pendingSeek = -1;

    static float render(Gui g, String pre, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        MusicPlayer mp = MusicPlayer.get();
        MusicModule mod = Aqua.modules().get(MusicModule.class);
        Track tr = mp.current();
        String app = mp.sourceApp();
        boolean on = mod.isEnabled();
        String title = !on ? "Music is off" : tr != null ? tr.title() : (mp.library().isEmpty() ? "No music yet" : "Pick a song below");
        String artist = !on ? "Turn it on to play your music"
                : tr != null ? (tr.artist().isEmpty() ? "Unknown artist" : tr.artist()) + (app != null ? "  ·  " + app : "")
                : (mp.library().isEmpty() ? "Play something in Spotify, or add .ogg files" : mp.library().size() + " songs in your library");
        String status = mp.lyricStatus();
        if (tr == null && mod.externalEnabled()) {
            status = dev.aqua.client.music.external.ExternalMedia.get().status();
        }
        boolean wide = w >= 520;
        float cs = wide ? 188 : Math.min(220, w - 40);
        float h = wide ? cs + 32 : cs + 218;
        Skin.card(ctx, x, y, w, h, 20, 0, 0.8f, Tab.MUSIC.bottom, a);
        float cx = wide ? x + 16 : x + (w - cs) / 2f;
        cover(ctx, on && tr != null ? mp.cover() : null, cx, y + 16, cs, a);
        float tx = wide ? cx + cs + 26 : x + 20;
        float tw = wide ? x + w - 24 - tx : w - 40;
        float ty = wide ? y + 26 : y + cs + 30;
        Type big = wide ? Type.PAGE_TITLE : Type.SECTION_TITLE;
        if (wide) {
            big.draw(ctx, big.fit(title, tw), tx, ty, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.ROW.draw(ctx, Type.ROW.fit(artist, tw), tx, ty + 40, Colors.withAlpha(Tokens.textSecondary(), a));
        } else {
            big.drawCentered(ctx, big.fit(title, tw), x + w / 2f, ty + 10, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.ROW.drawCentered(ctx, Type.ROW.fit(artist, tw), x + w / 2f, ty + 34, Colors.withAlpha(Tokens.textSecondary(), a));
        }
        if (on && !status.isEmpty()) {
            String line = Type.BODY.fit(status, tw - 20);
            float sx = wide ? tx : x + (w - Type.BODY.width(line) - 18) / 2f;
            float sy = wide ? ty + 70 : ty + 56;
            Paint.icon(ctx, Icon.INFO, sx, sy - 6, 12, Colors.withAlpha(Tokens.textMuted(), a));
            Type.BODY.drawMid(ctx, line, sx + 18, sy, Colors.withAlpha(Tokens.textMuted(), a));
            if (g.hover(tx, sy - 10, tw, 20)) {
                g.tooltip(String.join("\n", mp.diagnostics()));
            }
        }
        // Seek bar with the times at its ends.
        long pos = mp.positionMs();
        long dur = tr != null ? tr.durationMs() : 0;
        float sy = wide ? y + h - 78 : ty + 84;
        float bx = tx + 44;
        float bw = tw - 88;
        Type.BODY.drawMid(ctx, Session.format(tr != null ? pos : 0), tx, sy, Colors.withAlpha(Tokens.textSecondary(), a));
        Type.BODY.drawRight(ctx, dur > 0 ? Session.format(dur) : "--:--", tx + tw, sy, Colors.withAlpha(Tokens.textSecondary(), a));
        float frac = dur > 0 ? Math.min(1f, pos / (float) dur) : 0f;
        float t = Controls.slider(g, pre + "seek", bx, sy, bw, pendingSeek >= 0 ? pendingSeek : frac);
        if (t >= 0) {
            // Seek once, when the knob is let go.
            pendingSeek = t;
        } else if (pendingSeek >= 0) {
            if (dur > 0) {
                mp.seek((long) (pendingSeek * dur));
            }
            pendingSeek = -1;
        }
        // Transport.
        float by = sy + 38;
        float mid = wide ? tx + 23 + 46 : x + w / 2f;
        if (Controls.iconButton(g, pre + "prev", mid - 23 - 46, by - 18, 36, Icon.PREV, "Previous")) {
            mp.previous();
        }
        play(g, pre + "play", mid, by, mod, mp, a);
        if (Controls.iconButton(g, pre + "next", mid + 23 + 10, by - 18, 36, Icon.NEXT, "Next")) {
            mp.next();
        }
        if (wide && tw > 330) {
            float vw = Math.min(150, tw - 210);
            Paint.icon(ctx, Icon.NOTE, tx + tw - vw - 24, by - 7, 14, Colors.withAlpha(Tokens.textSecondary(), a));
            Controls.slider(g, pre + "volume", tx + tw - vw, by, vw, mod.volumeSetting());
            if (g.hover(tx + tw - vw - 26, by - 12, vw + 26, 24)) {
                g.tooltip("Volume " + mod.volumeSetting().format());
            }
        }
        y += h + 14;
        y = lyrics(ctx, mp, mod, tr, x, y, w, a);
        return library(g, pre, mp, mod, tr, x, y + 6, w, a);
    }

    private static void cover(DrawContext ctx, @Nullable Identifier cover, float x, float y, float s, float a) {
        Paint.shadow(ctx, x, y, s, s, 14, 22, 8, 0.42f * a);
        if (cover != null) {
            R2D.texture(ctx, cover, x, y, s, s, Colors.withAlpha(0xFFFFFF, a));
            return;
        }
        Paint.gradientV(ctx, x, y, s, s, 16, Colors.withAlpha(Tab.MUSIC.top, a), Colors.withAlpha(Tab.MUSIC.bottom, a));
        R2D.pushClip(ctx, x, y, s, s);
        Paint.radial(ctx, x + s * 0.8f, y + s * 0.12f, s * 0.7f, Colors.withAlpha(0xFFFFFFFF, 0.28f * a));
        R2D.popClip(ctx);
        Paint.borderV(ctx, x, y, s, s, 16, 1f, Colors.withAlpha(0xFFFFFFFF, 0.5f * a), Colors.withAlpha(0xFFFFFFFF, 0.1f * a));
        float is = s * 0.42f;
        Paint.icon(ctx, Icon.NOTE, x + (s - is) / 2f, y + (s - is) / 2f, is, Colors.withAlpha(0xFFFFFFFF, 0.95f * a));
    }

    private static void play(Gui g, String id, float cx, float cy, MusicModule mod, MusicPlayer mp, float a) {
        float r = 23;
        g.place(id, cx - r, cy - r, r * 2, r * 2);
        float hov = g.hoverFade(id, g.hover(cx - r, cy - r, r * 2, r * 2));
        Paint.shadow(g.ctx, cx - r, cy - r, r * 2, r * 2, r, 10, 3, 0.3f * a);
        Paint.circle(g.ctx, cx, cy, r, Colors.withAlpha(0xFFFFFFFF, (0.92f + 0.08f * hov) * a));
        Paint.icon(g.ctx, mp.isPlaying() ? Icon.PAUSE : Icon.PLAY, cx - 9, cy - 9, 18, Colors.withAlpha(0xFF15161A, a));
        if (g.click(cx - r, cy - r, r * 2, r * 2)) {
            UiSounds.click(1f);
            ControlCentre.playPause(mod, mp);
        }
    }

    private static float lyrics(DrawContext ctx, MusicPlayer mp, MusicModule mod, @Nullable Track tr, float x, float y, float w, float a) {
        List<LyricLine> lines = tr != null ? mp.lyricsFor(tr) : List.of();
        if (!mod.lyricsEnabled() || lines.isEmpty()) {
            return y;
        }
        float lh = 96;
        Skin.group(ctx, x, y, w, lh, a);
        int idx = Math.max(0, mp.lyricIndex());
        for (int k = -1; k <= 1; k++) {
            int li = idx + k;
            if (li < 0 || li >= lines.size()) {
                continue;
            }
            Type style = k == 0 ? Type.CARD_TITLE : Type.ROW;
            style.drawCentered(ctx, style.fit(lines.get(li).text(), w - 28), x + w / 2f, y + lh / 2f + k * 27, Colors.withAlpha(k == 0 ? Tokens.textPrimary() : Tokens.textMuted(), a));
        }
        return y + lh + 14;
    }

    private static float library(Gui g, String pre, MusicPlayer mp, MusicModule mod, @Nullable Track tr, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        List<Track> lib = mp.library();
        Skin.heading(ctx, lib.isEmpty() ? "Library" : "Library · " + lib.size(), x + 4, y + 6, a);
        float right = x + w;
        right -= 30;
        if (Skin.toolButton(g, pre + "folder", right, y + 12, Icon.FOLDER, "Open the music folder", false)) {
            Util.getOperatingSystem().open(mp.folder());
        }
        right -= 34;
        if (Skin.toolButton(g, pre + "rescan", right, y + 12, Icon.RESET, mp.scanning() ? "Looking for songs" : "Look for new songs", mp.scanning())) {
            mp.rescan();
        }
        y += 34;
        if (lib.isEmpty()) {
            List<String> text = Rows.wrap(Type.BODY, "Put .ogg files (and .lrc lyrics if you have them) in config/aqua/music, then press the round arrow", w - 32);
            float h = text.size() * 17 + 26;
            Skin.group(ctx, x, y, w, h, a);
            for (int i = 0; i < text.size(); i++) {
                Type.BODY.draw(ctx, text.get(i), x + 16, y + 13 + i * 17, Colors.withAlpha(Tokens.textSecondary(), a));
            }
            return y + h;
        }
        float rowH = 46;
        Skin.group(ctx, x, y, w, lib.size() * rowH, a);
        for (int i = 0; i < lib.size(); i++) {
            Track tk = lib.get(i);
            boolean cur = !mp.isExternal() && i == mp.index() && tr != null;
            boolean over = g.hover(x, y, w, rowH);
            String id = pre + "lib." + i;
            float hov = g.hoverFade(id, over);
            if (g.visible(x, y, w, rowH)) {
                if (cur || hov > 0.01f) {
                    Paint.fill(ctx, x + 5, y + 3, w - 10, rowH - 6, 9, cur ? Colors.withAlpha(Tokens.accent(), 0.26f * a) : Colors.withAlpha(0xFFFFFFFF, 0.06f * hov * a));
                }
                Skin.tile(ctx, cur && mp.isPlaying() ? Icon.PLAY : Icon.NOTE, x + 13, y + 9, 28, cur ? Tab.MUSIC.top : 0xFF8D93A1, cur ? Tab.MUSIC.bottom : 0xFF5C626F, a);
                String time = !tk.supported() ? "Unsupported" : (tk.durationMs() > 0 ? Session.format(tk.durationMs()) : "");
                float rw = Type.BODY.width(time) + 14;
                Type.BODY.drawRight(ctx, time, x + w - 14, y + rowH / 2f, Colors.withAlpha(tk.supported() ? Tokens.textSecondary() : 0xFFFFB547, a));
                Type.ROW.draw(ctx, Type.ROW.fit(tk.title(), w - 66 - rw), x + 52, y + 6, Colors.withAlpha(Tokens.textPrimary(), a));
                Type.BODY.draw(ctx, Type.BODY.fit(tk.artist().isEmpty() ? "Unknown artist" : tk.artist(), w - 66 - rw), x + 52, y + 25, Colors.withAlpha(Tokens.textSecondary(), a));
                if (i < lib.size() - 1) {
                    Paint.hairline(ctx, x + 52, y + rowH, w - 66, a);
                }
            }
            if (g.click(x, y, w, rowH)) {
                if (!mod.isEnabled()) {
                    mod.setEnabled(true, true);
                }
                mp.play(i);
                UiSounds.click(1.1f);
            }
            y += rowH;
        }
        return y;
    }
}
