package dev.aqua.client.phone.os;

import dev.aqua.client.Aqua;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.hud.HudData;
import dev.aqua.client.music.MusicModule;
import dev.aqua.client.music.MusicPlayer;
import dev.aqua.client.phone.PhoneModule;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundCategory;

/** Control centre: music, volumes and quick switches. */
final class ControlView {
    private final PhoneOs os;

    ControlView(PhoneOs os) {
        this.os = os;
    }

    void draw(Ui ui, float p) {
        MinecraftClient mc = MinecraftClient.getInstance();
        PhoneModule m = PhoneModule.get();
        float w = ui.w, h = ui.h;
        ui.block("controls", 0, 0, w, h, () -> os.showPanel(PhoneOs.Panel.NONE));
        os.glass(ui.ctx, 0, 0, w, h, 0, 0, 0, p, 0x0A0A10, 0.30f);
        boolean flat = os.sideways();
        float gap = 14, cell = Math.min(80, (Math.min(w, flat ? 700 : 420) - 44 - gap * 3) / 4), full = cell * 4 + gap * 3, big = cell * 2 + gap;
        float x = (w - full) / 2, y = os.insetTop() + (h < 700 ? 6 : 26) - (1 - p) * 40;
        if (flat) {
            // Two columns side by side.
            x = (w - full * 2 - gap) / 2;
            if (x < 10) {
                cell = (w - 20 - gap * 7) / 8;
                full = cell * 4 + gap * 3;
                big = cell * 2 + gap;
                x = 10;
            }
        }
        // Where you are
        tile(ui, x, y, big, big, p);
        String place = mc.isInSingleplayer() || mc.getCurrentServerEntry() == null ? "Single player" : mc.getCurrentServerEntry().name;
        int ping = HudData.ping();
        R2D.circle(ui.ctx, x + 34, y + 34, 19, Colors.withAlpha(0x34C759, p));
        ui.icon(Icon.WIFI, x + 34, y + 32, 21, Colors.withAlpha(0xFFFFFF, p));
        ui.textFit(place, x + 15, y + big - 40, big - 26, 15, Ui.S, Colors.withAlpha(0xFFFFFF, p));
        ui.textFit(ping < 0 ? "Connected" : ping + " ms", x + 15, y + big - 20, big - 26, 13, Ui.M, Colors.withAlpha(0xFFFFFF, 0.7f * p));
        // Music
        float mx = x + big + gap;
        tile(ui, mx, y, big, big, p);
        MusicPlayer mp = MusicPlayer.get();
        int white = Colors.withAlpha(0xFFFFFF, p);
        ui.tap("ccopenmusic", mx, y, big, big * 0.6f, () -> os.open("music"));
        ui.centerFit(mp.current() == null ? "Not playing" : mp.current().title(), mx + big / 2, y + big * 0.26f, big - 24, 15, Ui.S, white);
        ui.centerFit(mp.current() == null ? "Music" : mp.current().artist(), mx + big / 2, y + big * 0.26f + 20, big - 24, 13, Ui.M, Colors.withAlpha(0xFFFFFF, 0.7f * p));
        float by = y + big * 0.74f, sp = Math.min(48, big * 0.29f);
        ui.iconButton("ccprev", Icon.PREV, mx + big / 2 - sp, by, 21, white, mp::previous);
        ui.iconButton("ccplay", mp.isPlaying() ? Icon.PAUSE : Icon.PLAY, mx + big / 2, by, 27, white, () -> {
            if (mp.current() == null && !mp.library().isEmpty()) {
                mp.play(0);
            } else {
                mp.togglePause();
            }
        });
        ui.iconButton("ccnext", Icon.NEXT, mx + big / 2 + sp, by, 21, white, mp::next);
        float ry = y + big + gap, rx = x;
        // Round switches
        round(ui, "ccdark", Icon.SUN, "Dark", m.dark(), rx, ry, cell, p, 0x5E5CE6, () -> m.look.set(m.dark() ? PhoneModule.Look.LIGHT : PhoneModule.Look.DARK));
        round(ui, "ccquiet", Icon.BELL, "Quiet", os.quiet, rx + cell + gap, ry, cell, p, 0xFF9F0A, () -> os.quiet = !os.quiet);
        if (m.model.get().folds()) {
            boolean open = os.inner();
            round(ui, "ccfold", Icon.LAYOUT, open ? "Fold" : "Open", open, rx + 2 * (cell + gap), ry, cell, p, 0x0A84FF,
                    () -> m.fold.set(open ? PhoneModule.Fold.CLOSED : PhoneModule.Fold.OPEN));
        } else {
            round(ui, "ccturn", Icon.RESET, "Turn", os.sideways(), rx + 2 * (cell + gap), ry, cell, p, 0x0A84FF, () -> {
                if (os.canTurn()) {
                    os.turn(!os.sideways());
                    os.showPanel(PhoneOs.Panel.NONE);
                } else {
                    ui.toast("Open a video, web page or photo to turn the phone");
                }
            });
        }
        round(ui, "cclock", Icon.LOCK, "Lock", false, rx + 3 * (cell + gap), ry, cell, p, 0x8E8E93, os::lockNow);
        ry += cell + gap;
        String[] apps = {"camera", "calculator", "clock", "settings"};
        Icon[] icons = {Icon.CAMERA, Icon.GRID, Icon.TIMER, Icon.GEAR};
        String[] names = {"Camera", "Calculator", "Timer", "Settings"};
        for (int i = 0; i < 4; i++) {
            String id = apps[i];
            round(ui, "ccapp" + i, icons[i], names[i], false, rx + i * (cell + gap), ry, cell, p, 0, () -> os.open(id));
        }
        // Volumes
        float vx = x, vy = ry + cell + gap;
        if (flat) {
            vx = x + full + gap;
            vy = y;
        }
        MusicModule mm = Aqua.module(MusicModule.class);
        if (mm != null) {
            bar(ui, "ccmusic", Icon.NOTE, "Music", vx, vy, full, p, mm.volumeSetting().get().floatValue() / (float) mm.volumeSetting().max(),
                    v -> mm.volumeSetting().set(v * mm.volumeSetting().max()));
            vy += 58 + gap;
        }
        var master = mc.options.getSoundVolumeOption(SoundCategory.MASTER);
        bar(ui, "ccgame", Icon.SPEAKER, "Minecraft", vx, vy, full, p, master.getValue().floatValue(), v -> master.setValue((double) Math.round(v * 100) / 100));
        vy += 58 + gap;
        bar(ui, "ccsize", Icon.HAND, "Size in hand", vx, vy, full, p, (float) ((m.size.get() - m.size.min()) / (m.size.max() - m.size.min())),
                v -> m.size.set(m.size.min() + v * (m.size.max() - m.size.min())));
    }

    private void tile(Ui ui, float x, float y, float w, float h, float p) {
        os.glass(ui.ctx, x, y, w, h, 26, x, y, p, 0x000000, 0.28f);
        ui.block("t" + x, x, y, w, h, null);
    }

    private void round(Ui ui, String id, Icon icon, String label, boolean on, float x, float y, float s, float p, int color, Runnable run) {
        float a = ui.anim("on" + id, on), r = s / 2 - 8, cx = x + s / 2, cy = y + r;
        boolean down = ui.tap(id, x, y, s, s, () -> {
            UiSounds.toggle(!on);
            run.run();
        });
        os.glass(ui.ctx, cx - r, cy - r, r * 2, r * 2, r, cx - r, cy - r, p, 0x000000, 0.28f);
        float hv = Math.max(ui.anim("hv" + id, ui.over(x, y, s, s)) * 0.5f, ui.anim("dn" + id, down));
        if (a > 0.01f || hv > 0.01f) {
            R2D.circle(ui.ctx, cx, cy, r, Colors.lerp(Colors.withAlpha(0xFFFFFF, 0.22f * hv * p), Colors.withAlpha(color, p), a));
        }
        ui.icon(icon, cx, cy, r * 0.86f, Colors.withAlpha(0xFFFFFF, p));
        ui.center(label, cx, y + s - 6, 11.5f, Ui.M, Colors.withAlpha(0xFFFFFF, 0.9f * p));
    }

    private void bar(Ui ui, String id, Icon icon, String label, float x, float y, float w, float p, float value, java.util.function.Consumer<Float> set) {
        float v = Math.max(0, Math.min(1, value)), h = 58;
        os.glass(ui.ctx, x, y, w, h, 22, x, y, p, 0x000000, 0.28f);
        if (v > 0.001f) {
            ui.clip(x, y, w * v, h);
            R2D.round(ui.ctx, x, y, w, h, 22, Colors.withAlpha(0xFFFFFF, 0.88f * p));
            ui.unclip();
        }
        int ic = v * w > 38 ? 0xFF2A2A30 : 0xFFFFFFFF;
        ui.icon(icon, x + 27, y + h / 2, 21, Colors.fade(ic, p));
        float lx = x + 48, lw = Ui.width(label, 14, Ui.S);
        ui.text(label, lx, y + h / 2, 14, Ui.S, Colors.fade(v * w > lx - x + lw * 0.6f ? 0xFF2A2A30 : 0xFFFFFFFF, p));
        String pc = Math.round(v * 100) + "%";
        ui.right(pc, x + w - 16, y + h / 2, 14, Ui.S, Colors.fade(v * w > w - 30 ? 0xFF2A2A30 : 0xFFFFFFFF, p));
        ui.draggable(id, x, y, w, h, (px, py, ph) -> set.accept(Math.max(0, Math.min(1, px / w))));
    }
}
