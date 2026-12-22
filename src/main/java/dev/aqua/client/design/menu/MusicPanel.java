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

import java.util.List;

/**
 * The music player inside the Music sheet: what is playing (with its cover), a seek bar, the
 * transport buttons, the current lyric lines and the library. The player's options (volume,
 * shuffle, lyrics, repeat, Spotify) are ordinary setting rows below it.
 */
final class MusicPanel {
    private MusicPanel() {}

    private static float pendingSeek = -1;

    static float render(Gui g, String pre, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        MusicPlayer mp = MusicPlayer.get();
        MusicModule mod = Aqua.modules().get(MusicModule.class);
        Paint.sectionLabel(ctx, "Now playing", x, y + 8, a);
        y += 24;
        Track tr = mp.current();
        float ch = 150;
        Paint.fill(ctx, x, y, w, ch, 14, Colors.withAlpha(0xFFFFFFFF, 0.04f * a));
        Paint.border(ctx, x, y, w, ch, 14, 1f, Colors.withAlpha(0xFFFFFFFF, 0.07f * a));
        float cs = 84;
        Identifier cover = mp.cover();
        if (cover != null) {
            R2D.texture(ctx, cover, x + 14, y + 14, cs, cs, Colors.withAlpha(0xFFFFFF, a));
        } else {
            Paint.gradientV(ctx, x + 14, y + 14, cs, cs, 12, Colors.withAlpha(Tokens.gradientEnd(), a), Colors.withAlpha(Tokens.gradientStart(), a));
            Paint.icon(ctx, Icon.NOTE, x + 14 + cs / 2f - 16, y + 14 + cs / 2f - 16, 32, Colors.withAlpha(0xFFFFFFFF, a));
        }
        float tx = x + 14 + cs + 14;
        float tw = x + w - 14 - tx;
        String app = mp.sourceApp();
        String title = !mod.isEnabled() ? "Music is off" : tr != null ? tr.title() : (mp.library().isEmpty() ? "No music yet" : "Pick a song below");
        String artist = !mod.isEnabled() ? "Turn it on to play your music"
                : tr != null ? (tr.artist().isEmpty() ? "Unknown artist" : tr.artist()) + (app != null ? "  ·  " + app : "")
                : (mp.library().isEmpty() ? "Play something in Spotify, or add .ogg files to config/aqua/music"
                : mp.library().size() + " songs in your library");
        Type.CARD_TITLE.draw(ctx, Type.CARD_TITLE.fit(title, tw), tx, y + 16, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.CARD_DESC.draw(ctx, Type.CARD_DESC.fit(artist, tw), tx, y + 36, Colors.withAlpha(Tokens.textSecondary(), a));
        String status = mp.lyricStatus();
        if (tr == null && mod.externalEnabled()) {
            status = dev.aqua.client.music.external.ExternalMedia.get().status();
        }
        if (mod.isEnabled() && !status.isEmpty()) {
            Paint.icon(ctx, Icon.NOTE, tx, y + 56, 11, Colors.withAlpha(Tokens.accent(), a));
            Type.HINT.draw(ctx, Type.HINT.fit(status, tw - 16), tx + 16, y + 55, Colors.withAlpha(Tokens.textMuted(), a));
            if (g.hover(tx, y + 52, tw, 18)) {
                g.tooltip(String.join("\n", mp.diagnostics()));
            }
        }
        // Transport.
        float by = y + 74;
        float bs = 30;
        if (Controls.iconButton(g, pre + "prev", tx, by, bs, Icon.PREV, "Previous")) {
            mp.previous();
        }
        float pxp = tx + bs + 8;
        boolean po = g.hover(pxp, by - 2, bs + 4, bs + 4);
        Paint.accentPill(ctx, pxp, by - 2, bs + 4, bs + 4, po ? 1f : 0.5f, a);
        Paint.icon(ctx, mp.isPlaying() ? Icon.PAUSE : Icon.PLAY, pxp + (bs + 4) / 2f - 7, by - 2 + (bs + 4) / 2f - 7, 14,
                Colors.withAlpha(0xFFFFFFFF, a));
        if (g.click(pxp, by - 2, bs + 4, bs + 4)) {
            UiSounds.click(1f);
            if (!mod.isEnabled()) {
                mod.setEnabled(true, true);
            }
            mp.togglePause();
        }
        if (Controls.iconButton(g, pre + "next", pxp + bs + 12, by, bs, Icon.NEXT, "Next")) {
            mp.next();
        }
        // Seek bar across the card's foot.
        long pos = mp.positionMs();
        long dur = tr != null ? tr.durationMs() : 0;
        float sy = y + ch - 24;
        Type.HINT.drawMid(ctx, Session.format(tr != null ? pos : 0), x + 14, sy, Colors.withAlpha(Tokens.textMuted(), a));
        Type.HINT.drawRight(ctx, dur > 0 ? Session.format(dur) : "--:--", x + w - 14, sy, Colors.withAlpha(Tokens.textMuted(), a));
        float bx = x + 56;
        float bw = w - 112;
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
        y += ch + 12;

        // Lyrics around the current line.
        List<LyricLine> lines = mp.lyricsFor(tr);
        if (mod.lyricsEnabled() && !lines.isEmpty()) {
            float lh = 74;
            Paint.fill(ctx, x, y, w, lh, 14, Colors.withAlpha(0xFFFFFFFF, 0.03f * a));
            int idx = mp.lyricIndex();
            for (int k = -1; k <= 1; k++) {
                int li = idx + k;
                if (li < 0 || li >= lines.size()) {
                    continue;
                }
                Type style = k == 0 ? Type.CARD_TITLE : Type.CARD_DESC;
                style.drawCentered(ctx, style.fit(lines.get(li).text(), w - 28), x + w / 2f, y + lh / 2f + k * 22,
                        Colors.withAlpha(k == 0 ? Tokens.textPrimary() : Tokens.textMuted(), a));
            }
            y += lh + 12;
        }

        // Library.
        List<Track> lib = mp.library();
        Paint.sectionLabel(ctx, "Library", x, y + 8, a);
        float fbw = Controls.buttonWidth("Open folder", null) - 10;
        float rbw = Controls.buttonWidth(mp.scanning() ? "Scanning" : "Rescan", null) - 10;
        if (Controls.button(g, pre + "folder", x + w - fbw, y - 6, fbw, 28, "Open folder", null, Controls.Style.GLASS)) {
            Util.getOperatingSystem().open(mp.folder());
        }
        if (Controls.button(g, pre + "rescan", x + w - fbw - 8 - rbw, y - 6, rbw, 28, mp.scanning() ? "Scanning" : "Rescan", null,
                Controls.Style.GLASS)) {
            mp.rescan();
        }
        y += 30;
        if (lib.isEmpty()) {
            for (String line : Rows.wrap(Type.CARD_DESC, "Put .ogg files (and .lrc lyrics if you have them) in config/aqua/music, then press Rescan", w)) {
                Type.CARD_DESC.draw(ctx, line, x, y, Colors.withAlpha(Tokens.textMuted(), a));
                y += 16;
            }
            return y;
        }
        float rowH = 36;
        for (int i = 0; i < lib.size(); i++) {
            Track tk = lib.get(i);
            boolean cur = !mp.isExternal() && i == mp.index() && tr != null;
            boolean over = g.hover(x, y, w, rowH - 2);
            float hov = g.hoverFade(pre + "lib." + i, over);
            if (cur || hov > 0.01f) {
                Paint.fill(ctx, x, y, w, rowH - 2, 9, cur ? Colors.withAlpha(Tokens.accent(), 0.18f * a) : Colors.withAlpha(0xFFFFFFFF, 0.05f * hov * a));
            }
            Paint.icon(ctx, cur && mp.isPlaying() ? Icon.PLAY : Icon.NOTE, x + 10, y + rowH / 2f - 8, 14,
                    Colors.withAlpha(cur ? Tokens.accent() : Tokens.textMuted(), a));
            Type.BODY_MEDIUM.drawMid(ctx, Type.BODY_MEDIUM.fit(tk.title(), w * 0.5f), x + 32, y + rowH / 2f - 1,
                    Colors.withAlpha(Tokens.textPrimary(), a));
            Type.CARD_DESC.drawMid(ctx, Type.CARD_DESC.fit(tk.artist().isEmpty() ? "Unknown artist" : tk.artist(), w * 0.28f),
                    x + 40 + w * 0.5f, y + rowH / 2f - 1, Colors.withAlpha(Tokens.textMuted(), a));
            String right = !tk.supported() ? "Unsupported" : (tk.durationMs() > 0 ? Session.format(tk.durationMs()) : "");
            Type.CARD_DESC.drawRight(ctx, right, x + w - 10, y + rowH / 2f - 1, Colors.withAlpha(tk.supported() ? Tokens.textMuted() : 0xFFFFB547, a));
            if (g.click(x, y, w, rowH - 2)) {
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
