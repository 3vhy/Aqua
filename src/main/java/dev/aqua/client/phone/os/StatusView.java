package dev.aqua.client.phone.os;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.hud.HudData;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.phone.PhoneIsland;
import dev.aqua.client.phone.PhoneModule;
import dev.aqua.client.phone.PhoneNotifications;
import dev.aqua.client.phone.ui.RoundTex;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import org.jetbrains.annotations.Nullable;

/** Clock, signal, battery and the island at the top, and banners that drop from it. */
final class StatusView {
    private final PhoneOs os;
    private final Spring iw = new Spring(new Motion(0.42f, 0.78f));
    private final Spring ih = new Spring(new Motion(0.42f, 0.80f));
    private final Spring bannerIn = new Spring(new Motion(0.42f, 0.82f));
    private boolean expanded;
    private long expandedAt;
    private boolean started;
    private float ix, iy;
    @Nullable private PhoneNotifications.Entry shown;
    private float bannerPull;

    StatusView(PhoneOs os) {
        this.os = os;
    }

    boolean bannerShown() {
        return bannerIn.peek() > 0.1f;
    }

    /** True if the bar at the top wants this touch rather than the app. */
    boolean takes(float x, float y) {
        if (expanded && x > ix && x < ix + iw.peek() && y < iy + ih.peek()) {
            return true;
        }
        if (os.sideways()) {
            return y < 16;
        }
        return y < os.insetTop() - 12;
    }

    void draw(Ui ui, float o, float lock, float panel) {
        boolean light = o > 0.5f && lock < 0.5f && panel < 0.5f && os.front() != null && os.front().lightBackground();
        int ink = light ? 0xFF000000 : 0xFFFFFFFF;
        float w = ui.w;
        boolean flat = os.sideways();
        float cy = flat ? 14 : 30.5f - (os.insetTop() < 56 ? 5 : 0);
        if (os.inner()) {
            cy = 21;
        }
        float side = os.inner() ? 30 : flat ? 40 : Math.max(26, w * 0.11f);
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!flat) {
            ui.tap("stleft", 0, 0, w / 2, os.insetTop() - 12, () -> os.showPanel(os.panel == PhoneOs.Panel.NOTIFICATIONS ? PhoneOs.Panel.NONE : PhoneOs.Panel.NOTIFICATIONS));
            ui.tap("stright", w / 2, 0, w / 2, os.insetTop() - 12, () -> os.showPanel(os.panel == PhoneOs.Panel.CONTROLS ? PhoneOs.Panel.NONE : PhoneOs.Panel.CONTROLS));
        }
        if (lock < 0.5f && panel < 0.9f || flat) {
            ui.text(LockView.time(), side, cy, 16.5f, Ui.S, ink);
        } else if (mc.getCurrentServerEntry() != null) {
            ui.textFit(mc.getCurrentServerEntry().name, side - 8, cy, w * 0.26f, 13.5f, Ui.S, ink);
        }
        float x = w - side;
        battery(ui, mc.player, x - 27, cy, ink);
        if (flat || x - 55 > w / 2 + iw.peek() / 2) {
            wifi(ui, x - 45, cy, ink);
        }
        // A wide island needs the room.
        if (flat || x - 77 > w / 2 + iw.peek() / 2) {
            signal(ui, x - 71, cy, ink);
        }
        island(ui, cy);
        banner(ui);
    }

    /** The battery is your health. */
    private void battery(Ui ui, @Nullable ClientPlayerEntity p, float x, float cy, int ink) {
        float v = p == null ? 1 : Math.max(0, Math.min(1, p.getHealth() / Math.max(1, p.getMaxHealth())));
        float h = 12.5f, bw = 25;
        R2D.outline(ui.ctx, x, cy - h / 2, bw, h, 4, 1.1f, Colors.withAlpha(ink, 0.42f));
        R2D.round(ui.ctx, x + bw + 1.2f, cy - 2.2f, 1.6f, 4.4f, 0.8f, Colors.withAlpha(ink, 0.45f));
        int c = v <= 0.3f ? Ui.RED : ink;
        float fw = Math.max(3, (bw - 4) * v);
        R2D.round(ui.ctx, x + 2, cy - h / 2 + 2, fw, h - 4, Math.min(2.3f, fw / 2), c);
    }

    private void wifi(Ui ui, float cx, float cy, int ink) {
        ui.icon(Icon.WIFI, cx, cy - 1.5f, 18, ink);
    }

    /** Four bars from the ping to the server (full in single player). */
    private void signal(Ui ui, float x, float cy, int ink) {
        int ping = HudData.ping();
        int bars = ping < 0 ? 4 : ping < 80 ? 4 : ping < 160 ? 3 : ping < 300 ? 2 : 1;
        for (int i = 0; i < 4; i++) {
            float bh = 4 + i * 2.6f;
            R2D.round(ui.ctx, x + i * 4.6f - 4, cy + 5.8f - bh, 3.1f, bh, 1.1f, Colors.withAlpha(ink, i < bars ? 1f : 0.3f));
        }
    }

    // ------------------------------------------------------------------ island

    private void island(Ui ui, float cy) {
        boolean flat = os.sideways();
        MusicPlayer music = MusicPlayer.get();
        PhoneIsland.Activity live = PhoneIsland.current();
        boolean playing = music.current() != null && (music.isPlaying() || expanded);
        boolean any = live != null || playing;
        boolean hole = PhoneModule.get().model.get().folds();
        float baseW = hole ? 32 : 116, baseH = hole ? 32 : 34;
        if (expanded && (!any || System.currentTimeMillis() - expandedAt > 7000 && !ui.over(ix, iy, iw.peek(), ih.peek()))) {
            expanded = false;
        }
        boolean fits = !flat;
        float tw = baseW, th = baseH;
        if (any && fits) {
            tw = expanded ? Math.min(380, ui.w - 22) : Math.min(ui.w - 200, live != null ? 196 : 184);
            tw = Math.max(tw, expanded ? 260 : hole ? 150 : 150);
            th = expanded ? live != null ? 84 : 168 : baseH;
        }
        if (!started) {
            started = true;
            iw.snap(tw);
            ih.snap(th);
        }
        float w = iw.target(tw).get(), h = ih.target(th).get();
        if (flat) {
            // Turned on its side, the camera hole is at the left edge.
            if (!hole) {
                R2D.round(ui.ctx, 10, ui.h / 2 - baseW / 2, baseH, baseW, baseH / 2, 0xFF000000);
            }
            return;
        }
        ix = ui.w / 2 - w / 2;
        iy = cy - baseH / 2;
        float r = Math.min(h / 2, 40);
        R2D.round(ui.ctx, ix, iy, w, h, r, 0xFF000000);
        float big = Math.max(0, Math.min(1, (h - baseH) / 60));
        if (!any) {
            lens(ui, ui.w / 2 + (hole ? 0 : baseW / 2 - 17), cy, 1);
            return;
        }
        R2D.outline(ui.ctx, ix, iy, w, h, r, 0.8f, 0x26FFFFFF);
        ui.hold("island", ix, iy, w, h, () -> {
            if (expanded) {
                expanded = false;
                if (live != null) {
                    if (live.onTap() != null) {
                        live.onTap().run();
                    }
                } else {
                    os.open("music");
                }
            } else {
                expand();
            }
        }, this::expand);
        float small = 1 - big;
        if (small > 0.02f) {
            int c = Colors.withAlpha(0xFFFFFF, small);
            if (live != null) {
                ui.icon(live.icon(), ix + 19, cy, 17, Colors.withAlpha(live.color(), small));
                ui.right(live.text().get(), ix + w - 14, cy, 13.5f, Ui.S, Colors.withAlpha(live.color(), small));
            } else {
                cover(ui, music, ix + 6, cy - 11, 22, 6, small);
                bars(ui, ix + w - 28, cy, small, music.isPlaying());
            }
        }
        if (big > 0.05f) {
            if (live != null) {
                R2D.circle(ui.ctx, ix + 42, iy + h / 2, 21, Colors.withAlpha(live.color(), 0.25f * big));
                ui.icon(live.icon(), ix + 42, iy + h / 2, 22, Colors.withAlpha(live.color(), big));
                ui.textFit(live.text().get(), ix + 78, iy + h / 2, w - 100, 24, Ui.S, Colors.withAlpha(0xFFFFFF, big));
            } else {
                player(ui, music, ix, iy, w, big);
            }
        }
    }

    private void expand() {
        expanded = true;
        expandedAt = System.currentTimeMillis();
    }

    private void lens(Ui ui, float cx, float cy, float a) {
        R2D.circle(ui.ctx, cx, cy, 6.2f, 0xFF0B0D14);
        R2D.circle(ui.ctx, cx, cy, 3.4f, 0xFF111A33);
        R2D.circle(ui.ctx, cx - 1.2f, cy - 1.3f, 1.1f, 0xFF3E5A96);
    }

    static void cover(Ui ui, MusicPlayer m, float x, float y, float s, float r, float a) {
        if (m.current() != null && m.cover() != null) {
            RoundTex.draw(ui.ctx, m.cover(), x, y, s, s, r, a);
        } else {
            R2D.roundGradientV(ui.ctx, x, y, s, s, r, Colors.withAlpha(0xFF6E95, a), Colors.withAlpha(0xD9274F, a));
            ui.icon(Icon.NOTE, x + s / 2, y + s / 2, s * 0.55f, Colors.withAlpha(0xFFFFFF, a));
        }
    }

    private void bars(Ui ui, float x, float cy, float a, boolean moving) {
        double t = System.currentTimeMillis() % 1000000 / 1000.0;
        for (int i = 0; i < 5; i++) {
            float v = moving ? (float) (0.55 + 0.45 * Math.sin(t * (6 + i * 1.7) + i * 2.1)) : 0.2f;
            float h = 3 + 11 * v;
            R2D.round(ui.ctx, x + i * 3.6f, cy - h / 2, 2.2f, h, 1.1f, Colors.withAlpha(0xFF7FA0, a));
        }
    }

    private void player(Ui ui, MusicPlayer m, float x, float y, float w, float a) {
        int white = Colors.withAlpha(0xFFFFFF, a), grey = Colors.withAlpha(0xFFFFFF, 0.55f * a);
        var t = m.current();
        if (t == null) {
            return;
        }
        cover(ui, m, x + 18, y + 18, 54, 12, a);
        ui.textFit(t.title(), x + 84, y + 36, w - 130, 16, Ui.S, white);
        ui.textFit(t.artist(), x + 84, y + 56, w - 130, 14, Ui.M, grey);
        bars(ui, x + w - 40, y + 45, a, m.isPlaying());
        float bx = x + 58, bw = w - 116, by = y + 92;
        long d = Math.max(1, t.durationMs()), p = Math.max(0, Math.min(d, m.positionMs()));
        ui.text(clock(p), x + 18, by, 11.5f, Ui.M, grey);
        ui.right("-" + clock(d - p), x + w - 18, by, 11.5f, Ui.M, grey);
        R2D.round(ui.ctx, bx, by - 2.5f, bw, 5, 2.5f, Colors.withAlpha(0xFFFFFF, 0.25f * a));
        R2D.round(ui.ctx, bx, by - 2.5f, Math.max(5, bw * p / d), 5, 2.5f, white);
        if (a > 0.7f) {
            float cx = x + w / 2, cy = y + 132;
            ui.iconButton("iprev", Icon.PREV, cx - 62, cy, 25, white, m::previous);
            ui.iconButton("iplay", m.isPlaying() ? Icon.PAUSE : Icon.PLAY, cx, cy, 31, white, () -> {
                expandedAt = System.currentTimeMillis();
                m.togglePause();
            });
            ui.iconButton("inext", Icon.NEXT, cx + 62, cy, 25, white, m::next);
        }
    }

    static String clock(long ms) {
        long s = ms / 1000;
        return s >= 3600 ? String.format(java.util.Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(java.util.Locale.ROOT, "%d:%02d", s / 60, s % 60);
    }

    // ------------------------------------------------------------------ banner

    private void banner(Ui ui) {
        boolean on = os.banner != null && System.currentTimeMillis() - os.bannerAt < 5200 && !os.locked && os.panel == PhoneOs.Panel.NONE;
        if (on) {
            shown = os.banner;
        }
        float p = bannerIn.target(on ? 1 : 0).get();
        if (p < 0.01f || shown == null) {
            shown = on ? shown : null;
            return;
        }
        float bw = Math.min(420, ui.w - 20), x = (ui.w - bw) / 2, y = Anim.lerp(-84, os.sideways() ? 10 : os.inner() ? 44 : 14, p) - bannerPull;
        R2D.shadow(ui.ctx, x, y + 5, bw, 66, 24, 20, Colors.withAlpha(0, 0.35f));
        R2D.round(ui.ctx, x, y, bw, 66, 24, 0xF21A1A1E);
        R2D.outlineGradientV(ui.ctx, x, y, bw, 66, 24, 1, R2D.ALL, 0x4DFFFFFF, 0x12FFFFFF);
        LockView.body(ui, shown, x, y, bw, 1);
        PhoneNotifications.Entry e = shown;
        ui.draggable("banner", x, Math.max(0, y), bw, 66, new Ui.Drag() {
            @Override
            public void at(float px, float py, int phase) {
                if (phase == Ui.Drag.DOWN) {
                    bannerFrom = py;
                } else if (phase == Ui.Drag.MOVE) {
                    bannerPull = Math.max(0, bannerFrom - py);
                } else {
                    if (bannerPull > 14) {
                        os.bannerAt = 0;
                    } else if (bannerPull < 6) {
                        os.bannerAt = 0;
                        os.notificationTapped(e);
                    }
                    bannerPull = 0;
                }
            }
        });
    }

    private float bannerFrom;
}
