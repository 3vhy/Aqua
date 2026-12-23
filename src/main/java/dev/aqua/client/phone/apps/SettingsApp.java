package dev.aqua.client.phone.apps;

import dev.aqua.client.phone.PhoneModule;
import dev.aqua.client.phone.device.Finish;
import dev.aqua.client.phone.device.PhoneModel;
import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.phone.os.PhonePreview;
import dev.aqua.client.phone.os.Wallpapers;
import dev.aqua.client.phone.ui.RoundTex;
import dev.aqua.client.phone.ui.Scroll;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.phone.ui.UiApp;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.KeySetting;
import dev.aqua.client.setting.NumberSetting;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.util.InputUtil;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/** Everything about the phone: model, colour, wallpaper, hand and keys. */
public final class SettingsApp extends UiApp {
    private enum Page { MAIN, PHONE, WALLPAPER, HAND, KEYS }

    private Page page = Page.MAIN;
    @Nullable private KeySetting waiting;

    public SettingsApp() {
        super("settings", "Settings", Icon.GEAR, 0xFFA7ACB5, 0xFF6B7079);
    }

    /** Opens the wallpaper page straight away. */
    public void wallpapers() {
        page = Page.WALLPAPER;
    }

    @Override
    protected void draw(Ui u) {
        PhoneModule m = PhoneModule.get();
        float cw = Math.min(600, u.w - 32), x = (u.w - cw) / 2;
        switch (page) {
            case MAIN -> main(u, m, x, cw);
            case PHONE -> phone(u, m, x, cw);
            case WALLPAPER -> wallpaper(u, m, x, cw);
            case HAND -> hand(u, m, x, cw);
            case KEYS -> keys(u, m, x, cw);
        }
    }

    private void main(Ui u, PhoneModule m, float x, float cw) {
        float top = u.title("Settings");
        Scroll s = u.beginScroll("main", 0, top, u.w, u.h - top);
        float y = 4;
        u.group(x, y, cw, 48 * 2);
        y = u.row("sphone", Icon.MONITOR, 0xFF5E5CE6, "Phone and colour", "", m.model.get().displayName(), true, x, y, cw, false, () -> page = Page.PHONE);
        y = u.row("swall", Icon.PALETTE, 0xFF30B0C7, "Wallpaper", "", "", true, x, y, cw, true, () -> page = Page.WALLPAPER) + 22;
        u.group(x, y, cw, 48 * 3 + 8);
        u.text("Appearance", x + 16, y + 26, 16.5f, Ui.R, u.text);
        float sw = Math.min(230, cw * 0.58f);
        u.segmented("look", new String[]{"Dark", "Light", "Day"}, m.look.get().ordinal(), x + cw - sw - 12, y + 9, sw, i -> m.look.set(PhoneModule.Look.values()[i]));
        u.line(x + 16, y + 55, cw - 16);
        y = toggle(u, m.largeText, null, x, y + 56, cw, false);
        y = toggle(u, m.lock, null, x, y, cw, true) + 22;
        u.group(x, y, cw, 48 * 2);
        y = u.row("shand", Icon.HAND, 0xFFFF9F0A, "In your hand", "", "", true, x, y, cw, false, () -> page = Page.HAND);
        y = u.row("skeys", Icon.KEYBOARD, 0xFF34C759, "Keys", "", "", true, x, y, cw, true, () -> page = Page.KEYS) + 22;
        u.group(x, y, cw, 48 * 2);
        y = toggle(u, m.awayBanners, "Banners while put away", x, y, cw, false);
        y = toggle(u, m.keepPlaying, "Play on while put away", x, y, cw, true);
        y += u.paragraph("Notes, scores, bookmarks and history are kept in config/aqua/phone on this computer.", x + 16, y + 10, cw - 32, 13, Ui.R, u.text2, false) + 30;
        u.endScroll(s, y + u.bottom);
    }

    private static float toggle(Ui u, BoolSetting b, @Nullable String name, float x, float y, float cw, boolean last) {
        u.textFit(name == null ? b.name() : name, x + 16, y + 24, cw - 90, 16.5f, Ui.R, u.text);
        u.toggle("t" + b.id(), b.on(), x + cw - 14, y + 24, () -> b.set(!b.on()));
        if (!last) {
            u.line(x + 16, y + 47.4f, cw - 16);
        }
        return y + 48;
    }

    private void phone(Ui u, PhoneModule m, float x, float cw) {
        float top = u.bar("Phone and colour", "Settings", () -> page = Page.MAIN) + 6;
        Scroll s = u.beginScroll("phone", 0, top, u.w, u.h - top);
        float ph = Math.min(300, u.h * 0.40f), y = 0;
        PhonePreview.want(Math.round(cw * PhoneOs.get().density()), Math.round(ph * PhoneOs.get().density()));
        if (PhonePreview.ready()) {
            RoundTex.region(u.ctx, PhonePreview.texture(), true, x, y, cw, ph, 0, 0, 1, 1, 0, 1, 0xFFFFFF);
        }
        u.draggable("spin", x, y, cw, ph, (px, py, p) -> PhonePreview.drag(px, p));
        y += ph + 10;
        PhoneModel[] ms = PhoneModel.values();
        String[] names = new String[ms.length];
        for (int i = 0; i < ms.length; i++) {
            names[i] = ms[i].displayName();
        }
        u.segmented("model", names, m.model.get().ordinal(), x, y, cw, i -> m.model.set(ms[i]));
        y += 54;
        Finish[] fs = Finish.values();
        float step = cw / 4;
        u.group(x, y, cw, 176);
        for (int i = 0; i < fs.length; i++) {
            Finish f = fs[i];
            float cx = x + step * (i % 4 + 0.5f), cy = y + 34 + (i / 4) * 84;
            boolean on = m.finish.get() == f;
            u.tap("fin" + f.name(), cx - step / 2, cy - 30, step, 78, () -> m.finish.set(f));
            R2D.circle(u.ctx, cx, cy, 22, f.metal);
            R2D.circle(u.ctx, cx, cy, 16, f.glass);
            if (on) {
                R2D.ring(u.ctx, cx, cy, 26.5f, 2.4f, u.accent);
            }
            u.center(dev.aqua.client.setting.EnumSetting.display(f), cx, cy + 40, 12.5f, Ui.M, on ? u.text : u.text2);
        }
        y += 196;
        if (m.model.get().folds()) {
            u.header("Folding", x + 16, y);
            y += 14;
            u.group(x, y, cw, 48 * 3);
            for (PhoneModule.Fold f : PhoneModule.Fold.values()) {
                boolean on = m.fold.get() == f;
                y = u.row("fold" + f, null, 0, f.displayName(), "", "", false, x, y, cw, f == PhoneModule.Fold.CLOSED, () -> m.fold.set(f));
                if (on) {
                    u.icon(Icon.CHECK, x + cw - 24, y - 24, 17, u.accent);
                }
            }
            y += 20;
        }
        u.endScroll(s, y + u.bottom);
    }

    private void wallpaper(Ui u, PhoneModule m, float x, float cw) {
        float top = u.bar("Wallpaper", "Settings", () -> page = Page.MAIN) + 6;
        Scroll s = u.beginScroll("wall", 0, top, u.w, u.h - top);
        Wallpapers.Design[] ds = Wallpapers.Design.values();
        int cols = cw > 460 ? 4 : 3;
        float gap = 12, w = (cw - gap * (cols - 1)) / cols, h = w * 1.8f;
        for (int i = 0; i < ds.length; i++) {
            Wallpapers.Design d = ds[i];
            float cx = x + (i % cols) * (w + gap), cy = 6 + (i / cols) * (h + 34);
            boolean on = m.wallpaper.get().equals(d.name());
            u.tap("wall" + d.name(), cx, cy, w, h, () -> m.wallpaper.set(d.name()));
            Wallpapers.thumb(u.ctx, d.name(), cx, cy, w, h, 16);
            if (on) {
                R2D.outline(u.ctx, cx - 3, cy - 3, w + 6, h + 6, 19, 3, u.accent);
            }
            u.center(d.title, cx + w / 2, cy + h + 15, 13, Ui.M, on ? u.text : u.text2);
        }
        float y = 6 + ((ds.length + cols - 1) / cols) * (h + 34) + 6;
        y += u.paragraph("Any photo can be a wallpaper too: open it in Photos and tap the picture button.", x + 6, y, cw - 12, 13.5f, Ui.R, u.text2, false);
        u.endScroll(s, y + u.bottom + 16);
    }

    private void hand(Ui u, PhoneModule m, float x, float cw) {
        float top = u.bar("In your hand", "Settings", () -> page = Page.MAIN) + 6;
        Scroll s = u.beginScroll("hand", 0, top, u.w, u.h - top);
        float y = 0;
        NumberSetting[] ns = {m.size, m.handX, m.handY, m.tilt};
        String[] names = {"Size", "Left or right", "Down or up", "Turn"};
        u.group(x, y, cw, 74 * ns.length + 48 * 2);
        for (int i = 0; i < ns.length; i++) {
            NumberSetting n = ns[i];
            u.text(names[i], x + 16, y + 20, 15.5f, Ui.R, u.text);
            u.right(n == m.size ? Math.round(n.get() * 100) + "%" : n == m.tilt ? Math.round(n.get()) + "°" : String.valueOf(Math.round(n.get() * 100)), x + cw - 16, y + 20, 15, Ui.M, u.text2);
            u.slider("n" + n.id(), (float) ((n.get() - n.min()) / (n.max() - n.min())), x + 26, y + 50, cw - 52, u.accent, v -> n.set(n.min() + v * (n.max() - n.min())));
            y += 74;
            u.line(x + 16, y - 0.6f, cw - 16);
        }
        y = toggle(u, m.showHand, null, x, y, cw, false);
        y = toggle(u, m.wheel, null, x, y, cw, true) + 16;
        u.button("hreset", "Reset", Icon.RESET, x, y, cw, 46, u.card, u.accent, () -> {
            for (NumberSetting n : ns) {
                n.reset();
            }
            m.showHand.reset();
            m.wheel.reset();
        });
        y += 60;
        y += u.paragraph("The wheel scrolls the phone while it is in your hand. Hold " + (m.hotbar.keybind().isBound() ? m.hotbar.display() : "the hotbar key") + " to change your hotbar slot with it, or use the number keys.\n\nThe phone is held in the hand without your sword. Your real off-hand item stays where it is and works as always; while you use it the phone steps aside.",
                x + 16, y, cw - 32, 13.5f, Ui.R, u.text2, false);
        u.endScroll(s, y + u.bottom + 16);
    }

    private void keys(Ui u, PhoneModule m, float x, float cw) {
        float top = u.bar("Keys", "Settings", () -> {
            page = Page.MAIN;
            waiting = null;
        }) + 6;
        Scroll s = u.beginScroll("keys", 0, top, u.w, u.h - top);
        KeySetting[] ks = {m.takeOut, m.open, m.next, m.previous, m.touch, m.hotbar};
        u.group(x, 0, cw, 48 * ks.length);
        float y = 0;
        for (int i = 0; i < ks.length; i++) {
            KeySetting k = ks[i];
            u.row("key" + i, null, 0, k.name(), "", waiting == k ? "Press a key" : k.keybind().isBound() ? k.display() : "None", false, x, y, cw, i == ks.length - 1,
                    () -> waiting = waiting == k ? null : k);
            if (waiting == k) {
                R2D.outline(u.ctx, x + 2, y + 2, cw - 4, 44, 12, 2, u.accent);
            }
            y += 48;
        }
        y += 14;
        y += u.paragraph("Tap a line, then press the new key. Backspace clears it.\n\nHold the touch key while walking: the mouse moves a finger on the phone, a click taps, the wheel scrolls. A quick press of it taps where the finger was.",
                x + 16, y, cw - 32, 13.5f, Ui.R, u.text2, false);
        u.endScroll(s, y + u.bottom + 16);
    }

    @Override
    public boolean typing() {
        return waiting != null || super.typing();
    }

    @Override
    public boolean key(KeyInput in) {
        if (waiting != null) {
            KeySetting k = waiting;
            waiting = null;
            if (in.key() == GLFW.GLFW_KEY_BACKSPACE || in.key() == GLFW.GLFW_KEY_DELETE) {
                k.clear();
            } else {
                k.setKey(InputUtil.Type.KEYSYM, in.key());
            }
            return true;
        }
        return super.key(in);
    }

    @Override
    public boolean back() {
        if (waiting != null) {
            waiting = null;
            return true;
        }
        if (super.back()) {
            return true;
        }
        if (page != Page.MAIN) {
            page = Page.MAIN;
            return true;
        }
        return false;
    }

    @Override
    public void onClose() {
        page = Page.MAIN;
        waiting = null;
    }
}
