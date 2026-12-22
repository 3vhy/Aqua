package dev.aqua.client.design.menu;

import dev.aqua.client.Aqua;
import dev.aqua.client.config.UiSettings;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.Type;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.module.Module;
import dev.aqua.client.music.MusicModule;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.music.Track;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The panel at the top right with the switches and sliders used most, what is playing, and your starred modules. */
final class ControlCentre {
    private static final float W = 344;
    private static final float PAD = 12;
    private static final float GAP = 10;

    private final MenuScreen menu;
    private final Spring appear = new Spring(0f, Motion.SNAPPY);
    private boolean open;
    private float contentH;
    private float scroll;

    ControlCentre(MenuScreen menu) {
        this.menu = menu;
    }

    boolean isOpen() {
        return open;
    }

    void open() {
        open = true;
        scroll = 0;
        appear.target(1f);
    }

    void close() {
        open = false;
        appear.target(0f);
        if (Motion.reduced()) {
            appear.snap(0f);
        }
    }

    void render(Gui g, float sw, float sh, float alpha, boolean hot) {
        float ap = appear.get01();
        if (ap < 0.01f) {
            return;
        }
        DrawContext ctx = g.ctx;
        float a = alpha * ap;
        g.alpha = a;
        g.blocked = !hot || !open;
        float w = Math.min(W, sw - 16);
        float h = Math.min(sh - 24, contentH <= 0 ? 480 : contentH + PAD * 2);
        float x = sw - w - 12 + (1f - ap) * 18f;
        float y = 12;
        Skin.pane(ctx, x, y, w, h, 24, a);
        float max = Math.max(0, contentH + PAD * 2 - h);
        scroll = Math.max(0, Math.min(max, scroll - g.scrollIn(x, y, w, h) * 40f));
        g.pushClip(x, y, w, h);
        g.translate(0, y + PAD - scroll);
        contentH = content(g, x + PAD, 0, w - PAD * 2, a);
        g.untranslate();
        g.popClip();
        if (g.clicked && !g.blocked && !g.hover(x, y, w, h)) {
            close();
        }
        if (!g.blocked) {
            g.clicked = false;
            g.rightClicked = false;
        }
        g.blocked = false;
    }

    private float content(Gui g, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        UiSettings ui = Aqua.ui();
        float half = (w - GAP) / 2f;
        // Three modules everyone reaches for, beside what is playing.
        float ch = 158;
        card(ctx, x, y, half, ch, a);
        float ry = y + 12;
        for (String id : new String[]{"hud", "performance_mode", "streamer_mode"}) {
            Module m = Aqua.modules().byId(id);
            if (m == null) {
                continue;
            }
            Tab t = Tab.of(m.category());
            if (round(g, "cc.m." + id, Catalog.icon(m), x + 12, ry, 36, m.isEnabled(), t != null ? t.bottom : Tokens.accent(), null)) {
                ModulesPage.toggle(m);
            }
            Type.BODY_MEDIUM.draw(ctx, Type.BODY_MEDIUM.fit(m.name(), half - 68), x + 58, ry + 3, Colors.withAlpha(Tokens.textPrimary(), a));
            Type.HINT.draw(ctx, m.isEnabled() ? "On" : "Off", x + 58, ry + 20, Colors.withAlpha(Tokens.textSecondary(), a));
            ry += 48;
        }
        playing(g, x + half + GAP, y, half, ch, a);
        y += ch + GAP;
        // Round switches for the interface.
        card(ctx, x, y, w, 78, a);
        boolean glass = ui.glass();
        float step = (w - 24 - 40) / 4f;
        float cy = y + 10;
        if (round(g, "cc.glass", Icon.DROP, x + 12, cy, 40, glass, Tokens.accent(), "Glass")) {
            ui.style.set(glass ? UiSettings.Style.SOLID : UiSettings.Style.GLASS);
        }
        flip(g, "cc.hud_glass", Icon.LAYOUT, x + 12 + step, cy, ui.hudGlass, "Glass HUD");
        flip(g, "cc.sounds", Icon.BELL, x + 12 + step * 2, cy, ui.sounds, "Sounds");
        flip(g, "cc.motion", Icon.WAVE, x + 12 + step * 3, cy, ui.reducedMotion, "Less motion");
        flip(g, "cc.sync", Icon.PALETTE, x + 12 + step * 4, cy, ui.colorSync, "Sync");
        y += 78 + GAP;
        y = slider(g, "cc.clarity", "Glass clarity", Icon.EYE, ui.glassClarity, x, y, w, a);
        y = slider(g, "cc.tint", "Glass tint", Icon.DROP, ui.glassTint, x, y, w, a);
        y = slider(g, "cc.scale", "HUD scale", Icon.EXPAND, Aqua.hud().scale, x, y, w, a);
        MusicModule music = Aqua.modules().get(MusicModule.class);
        if (music != null) {
            y = slider(g, "cc.volume", "Music volume", Icon.NOTE, music.volumeSetting(), x, y, w, a);
        }
        return starred(g, x, y, w, a);
    }

    private static void card(DrawContext ctx, float x, float y, float w, float h, float a) {
        Paint.fill(ctx, x, y, w, h, 16, Colors.withAlpha(0xFFFFFFFF, 0.075f * a));
        Paint.borderV(ctx, x, y, w, h, 16, 1f, Colors.withAlpha(0xFFFFFFFF, 0.13f * a), Colors.withAlpha(0xFFFFFFFF, 0.05f * a));
    }

    private void flip(Gui g, String id, Icon icon, float x, float y, BoolSetting s, String label) {
        if (round(g, id, icon, x, y, 40, s.on(), Tokens.accent(), label)) {
            s.set(!s.on());
        }
    }

    /** A round switch; {@code label} goes under it. True when clicked. */
    private static boolean round(Gui g, String id, Icon icon, float x, float y, float s, boolean on, int tone, @Nullable String label) {
        DrawContext ctx = g.ctx;
        float a = g.alpha;
        g.place(id, x, y, s, s);
        boolean over = g.hover(x - 3, y - 3, s + 6, s + 6);
        float hov = g.hoverFade(id, over);
        float v = Math.max(0f, Math.min(1f, g.onSpring(id, on)));
        Paint.circle(ctx, x + s / 2f, y + s / 2f, s / 2f, Colors.withAlpha(0xFFFFFFFF, (0.13f + 0.06f * hov) * (1f - v) * a));
        Paint.circle(ctx, x + s / 2f, y + s / 2f, s / 2f, Colors.withAlpha(Colors.lerp(tone, 0xFFFFFFFF, 0.10f * hov), v * a));
        float is = s * 0.46f;
        int ink = tone == Tokens.accent() ? Tokens.onAccent() : 0xFFFFFFFF;
        Paint.icon(ctx, icon, x + (s - is) / 2f, y + (s - is) / 2f, is, Colors.withAlpha(Colors.lerp(Tokens.textPrimary(), ink, v), a));
        if (label != null) {
            Type.HINT.drawCentered(ctx, label, x + s / 2f, y + s + 11, Colors.withAlpha(Tokens.textSecondary(), a));
        }
        if (g.click(x - 3, y - 3, s + 6, s + 6)) {
            UiSounds.toggle(!on);
            return true;
        }
        return false;
    }

    /** A thick slider: the bar itself is the control. */
    private float slider(Gui g, String id, String label, Icon icon, NumberSetting n, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        float h = 34;
        g.place(id, x, y, w, h);
        boolean over = g.hover(x, y, w, h);
        boolean held = g.drag(id, x, y, w, h);
        float hov = g.hoverFade(id, over || held);
        if (held) {
            n.setNormalized(Math.max(0f, Math.min(1f, (g.mx - x - h / 2f) / (w - h))));
        }
        float t = (float) n.normalized();
        float v = g.spring(id + "#v", t, Motion.SNAPPY).target(t).get();
        Paint.fill(ctx, x, y, w, h, h / 2f, Colors.withAlpha(0xFF000000, 0.22f * a));
        g.pushClip(x, y, h + Math.max(0f, Math.min(1f, held ? t : v)) * (w - h), h);
        Paint.fill(ctx, x, y, w, h, h / 2f, Colors.withAlpha(0xFFFFFFFF, (0.30f + 0.08f * hov) * a));
        g.popClip();
        Paint.borderV(ctx, x, y, w, h, h / 2f, 1f, Colors.withAlpha(0xFFFFFFFF, 0.10f * a), Colors.withAlpha(0xFFFFFFFF, 0.16f * a));
        Paint.icon(ctx, icon, x + 11, y + h / 2f - 7, 14, Colors.withAlpha(0xFFFFFFFF, 0.95f * a));
        Type.BODY_MEDIUM.drawMid(ctx, label, x + 35, y + h / 2f, Colors.withAlpha(0xFFFFFFFF, 0.95f * a));
        Type.BODY_MEDIUM.drawRight(ctx, n.format(), x + w - 14, y + h / 2f, Colors.withAlpha(0xFFFFFFFF, 0.95f * a));
        return y + h + GAP;
    }

    private void playing(Gui g, float x, float y, float w, float h, float a) {
        DrawContext ctx = g.ctx;
        card(ctx, x, y, w, h, a);
        MusicModule mod = Aqua.modules().get(MusicModule.class);
        MusicPlayer mp = MusicPlayer.get();
        Track tr = mod != null && mod.isEnabled() ? mp.current() : null;
        Identifier cover = tr != null ? mp.cover() : null;
        float cs = 44;
        if (cover != null) {
            R2D.texture(ctx, cover, x + 12, y + 12, cs, cs, Colors.withAlpha(0xFFFFFF, a));
        } else {
            Skin.tile(ctx, Icon.NOTE, x + 12, y + 12, cs, Tab.MUSIC.top, Tab.MUSIC.bottom, a);
        }
        String title = tr != null ? tr.title() : "Not playing";
        String sub = tr != null ? (tr.artist().isEmpty() ? "Unknown artist" : tr.artist()) : "Open Music";
        Type.BODY_MEDIUM.draw(ctx, Type.BODY_MEDIUM.fit(title, w - 24), x + 12, y + 64, Colors.withAlpha(Tokens.textPrimary(), a));
        Type.HINT.draw(ctx, Type.HINT.fit(sub, w - 24), x + 12, y + 82, Colors.withAlpha(Tokens.textSecondary(), a));
        float by = y + h - 44;
        float mid = x + w / 2f;
        if (mod != null) {
            if (Controls.iconButton(g, "cc.prev", mid - 52, by, 30, Icon.PREV, "Previous")) {
                mp.previous();
            }
            if (Controls.iconButton(g, "cc.play", mid - 17, by - 2, 34, tr != null && mp.isPlaying() ? Icon.PAUSE : Icon.PLAY, null)) {
                playPause(mod, mp);
            }
            if (Controls.iconButton(g, "cc.next", mid + 22, by, 30, Icon.NEXT, "Next")) {
                mp.next();
            }
        }
        if (g.click(x, y, w, h - 48)) {
            UiSounds.click(1.05f);
            close();
            menu.openApp(Tab.MUSIC);
        }
    }

    static void playPause(MusicModule mod, MusicPlayer mp) {
        if (!mod.isEnabled()) {
            mod.setEnabled(true, true);
        }
        mp.togglePause();
    }

    private float starred(Gui g, float x, float y, float w, float a) {
        DrawContext ctx = g.ctx;
        List<Module> stars = new ArrayList<>();
        for (Module m : Aqua.modules().all()) {
            if (Aqua.ui().isStarred(m.id()) && stars.size() < 10) {
                stars.add(m);
            }
        }
        int rows = Math.max(1, (stars.size() + 4) / 5);
        float h = stars.isEmpty() ? 48 : 12 + rows * 62;
        card(ctx, x, y, w, h, a);
        if (stars.isEmpty()) {
            Paint.icon(ctx, Icon.STAR, x + 14, y + 17, 14, Colors.withAlpha(Tokens.textSecondary(), a));
            Type.BODY.drawMid(ctx, Type.BODY.fit("Star a module to switch it from here", w - 50), x + 38, y + 24, Colors.withAlpha(Tokens.textSecondary(), a));
            return y + h;
        }
        float step = (w - 24 - 40) / 4f;
        for (int i = 0; i < stars.size(); i++) {
            Module m = stars.get(i);
            Tab t = Tab.of(m.category());
            float ix = x + 12 + (i % 5) * step;
            float iy = y + 10 + (i / 5) * 62;
            if (g.hover(ix, iy, 40, 40)) {
                g.tooltip(m.name() + "\nRight-click for settings");
            }
            if (g.rightClick(ix, iy, 40, 40)) {
                close();
                menu.openSettings(m);
            }
            if (round(g, "cc.star." + m.id(), Catalog.icon(m), ix, iy, 40, m.isEnabled(), t != null ? t.bottom : Tokens.accent(),
                    Type.HINT.fit(m.name(), step - 4))) {
                ModulesPage.toggle(m);
            }
        }
        return y + h;
    }
}
