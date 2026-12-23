package dev.aqua.client.phone.apps;

import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.phone.ui.Digits;
import dev.aqua.client.phone.ui.RoundTex;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.phone.ui.UiApp;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.sound.SoundEvents;
import org.lwjgl.glfw.GLFW;

/** Real photos of the world, saved with your other screenshots. */
public final class CameraApp extends UiApp {
    private static final String[] MODES = {"Tall", "Square", "Wide"};
    private static final float[] RATIO = {0.75f, 1f, 16f / 9};

    private int mode;
    private float zoom = 1;
    private boolean grid;
    private boolean delay;
    private long shutterAt, flashAt;

    public CameraApp() {
        super("camera", "Camera", Icon.CAMERA, 0xFFD9DBE0, 0xFFA9ADB6);
    }

    @Override
    public void drawIcon(DrawContext c, float x, float y, float s, float a) {
        R2D.roundGradientV(c, x, y, s, s, s * 0.23f, Colors.withAlpha(0xE9EAEE, a), Colors.withAlpha(0xB9BCC5, a));
        int ink = Colors.withAlpha(0x222327, a);
        R2D.round(c, x + s * 0.38f, y + s * 0.21f, s * 0.24f, s * 0.14f, s * 0.05f, ink);
        R2D.round(c, x + s * 0.16f, y + s * 0.28f, s * 0.68f, s * 0.48f, s * 0.12f, ink);
        R2D.circle(c, x + s * 0.5f, y + s * 0.52f, s * 0.165f, Colors.withAlpha(0xE9EAEE, a));
        R2D.circle(c, x + s * 0.5f, y + s * 0.52f, s * 0.12f, Colors.withAlpha(0x2E6FC9, a));
        R2D.circle(c, x + s * 0.46f, y + s * 0.48f, s * 0.035f, Colors.withAlpha(0xFFFFFF, 0.9f * a));
        R2D.circle(c, x + s * 0.74f, y + s * 0.37f, s * 0.03f, Colors.withAlpha(0xFFC83A, a));
    }

    @Override
    public boolean lightBackground() {
        return false;
    }

    @Override
    public boolean landscape() {
        return true;
    }

    @Override
    public void onPause() {
        PhoneCamera.setSelfie(false);
        shutterAt = 0;
    }

    @Override
    public void onClose() {
        PhoneCamera.setSelfie(false);
    }

    private float[] crop() {
        float pw = PhoneCamera.width(), ph = PhoneCamera.height(), r = RATIO[mode];
        float h = Math.min(ph, pw / r) / zoom, w = h * r;
        return new float[]{(pw - w) / 2, (ph - h) / 2, w, h};
    }

    @Override
    protected void draw(Ui u) {
        MinecraftClient mc = MinecraftClient.getInstance();
        u.palette(true);
        u.fill(0xFF000000);
        if (mc.world == null) {
            u.empty(Icon.CAMERA, "Nothing to photograph", "Join a world to use the camera.", u.h / 2);
            return;
        }
        PhoneCamera.want();
        boolean side = PhoneOs.get().sideways() || u.w > 600;
        float room = side ? 124 : 176, top = side ? 6 : u.top;
        float aw = side ? u.w - room - 54 : u.w, ah = side ? u.h - 12 : u.h - top - room - u.bottom;
        float vw = Math.min(aw, ah * RATIO[mode]), vh = vw / RATIO[mode];
        float vx = (side ? 54 : 0) + (aw - vw) / 2, vy = top + (ah - vh) / 2;
        if (PhoneCamera.ready()) {
            float[] c = crop();
            float pw = PhoneCamera.width(), ph = PhoneCamera.height();
            float u0 = c[0] / pw, u1 = (c[0] + c[2]) / pw, v0 = 1 - c[1] / ph, v1 = 1 - (c[1] + c[3]) / ph;
            RoundTex.region(u.ctx, PhoneCamera.TEXTURE, false, vx, vy, vw, vh, 10, u0, v0, u1, v1, 1, 0xFFFFFF);
        }
        if (grid) {
            for (int i = 1; i < 3; i++) {
                R2D.rect(u.ctx, vx + vw * i / 3, vy, 0.8f, vh, 0x66FFFFFF);
                R2D.rect(u.ctx, vx, vy + vh * i / 3, vw, 0.8f, 0x66FFFFFF);
            }
        }
        float white = Math.max(0, 1 - (System.currentTimeMillis() - flashAt) / 260f);
        if (white > 0) {
            u.round(vx, vy, vw, vh, 10, Colors.withAlpha(0xFFFFFF, white));
        }
        // Zoom
        float zx = vx + vw / 2, zy = vy + vh - 26;
        for (int i = 0; i < 3; i++) {
            float z = i == 0 ? 1 : i == 1 ? 2 : 4, bx = zx + (i - 1) * 40;
            boolean on = Math.abs(zoom - z) < 0.3f || i == 0 && zoom < 1.7f || i == 1 && zoom >= 1.7f && zoom < 3 || i == 2 && zoom >= 3;
            u.tap("zoom" + i, bx - 18, zy - 18, 36, 36, () -> zoom = z);
            R2D.circle(u.ctx, bx, zy, on ? 16 : 13, 0x80101014);
            u.center(on ? (zoom == Math.round(zoom) ? Math.round(zoom) + "×" : String.format(java.util.Locale.ROOT, "%.1f×", zoom)) : String.valueOf(Math.round(z)), bx, zy, on ? 12.5f : 12, Ui.S,
                    on ? 0xFFFFD60A : 0xFFFFFFFF);
        }
        // Countdown
        if (shutterAt > 0) {
            long left = shutterAt - System.currentTimeMillis();
            if (left <= 0) {
                shutterAt = 0;
                shoot();
            } else {
                Digits.center(u.ctx, String.valueOf(left / 1000 + 1), vx + vw / 2, vy + vh / 2, 110, true, 0xE6FFFFFF);
            }
        }
        // Controls
        float cx, cy, lx, ly, fx, fy;
        if (side) {
            cx = u.w - room / 2;
            cy = u.h / 2;
            lx = cx;
            ly = cy + 96;
            fx = cx;
            fy = cy - 96;
        } else {
            cx = u.w / 2;
            cy = u.h - u.bottom - 62;
            lx = 52;
            ly = cy;
            fx = u.w - 52;
            fy = cy;
        }
        for (int i = 0; i < MODES.length; i++) {
            float mx = side ? 27 : u.w / 2 + (i - 1) * 74, my = side ? u.h / 2 + (i - 1) * 40 + 60 : cy - 66;
            int k = i;
            u.tap("mode" + i, mx - 34, my - 17, 68, 34, () -> mode = k);
            u.center(MODES[i], mx, my, 13.5f, Ui.S, i == mode ? 0xFFFFD60A : 0xFFFFFFFF);
        }
        boolean down = u.tap("shutter", cx - 40, cy - 40, 80, 80, this::press);
        R2D.ring(u.ctx, cx, cy, 36, 4, 0xFFFFFFFF);
        R2D.circle(u.ctx, cx, cy, down ? 27 : 30, 0xFFFFFFFF);
        PhotosApp.last(u, lx - 25, ly - 25, 50);
        u.tap("tophotos", lx - 25, ly - 25, 50, 50, () -> PhoneOs.get().open("photos"));
        u.disc("flip", Icon.RESET, fx, fy, 24, 0xFF2A2A2E, 0xFFFFFFFF, this::flip);
        float gx = side ? 27 : 30, gy = side ? u.h / 2 - 90 : u.top + 20;
        u.iconButton("grid", Icon.GRID, gx, gy, 19, grid ? 0xFFFFD60A : 0xFFFFFFFF, () -> grid = !grid);
        u.iconButton("delay", Icon.TIMER, side ? 27 : 72, side ? gy + 46 : gy, 19, delay ? 0xFFFFD60A : 0xFFFFFFFF, () -> {
            delay = !delay;
            u.toast(delay ? "3 second timer on" : "Timer off");
        });
    }

    private void flip() {
        if (!PhoneOs.get().inUse()) {
            dev.aqua.client.phone.PhoneModule.get().openFull();
        }
        PhoneCamera.setSelfie(!PhoneCamera.selfie());
    }

    private void press() {
        if (delay && shutterAt == 0) {
            shutterAt = System.currentTimeMillis() + 3000;
        } else if (shutterAt > 0) {
            shutterAt = 0;
        } else {
            shoot();
        }
    }

    private void shoot() {
        float[] c = crop();
        flashAt = System.currentTimeMillis();
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_LOOM_SELECT_PATTERN, 1.6f, 0.6f));
        PhoneCamera.take(img -> {
            int x = Math.max(0, Math.round(c[0])), y = Math.max(0, Math.round(c[1]));
            int w = Math.min(img.getWidth() - x, Math.round(c[2])), h = Math.min(img.getHeight() - y, Math.round(c[3]));
            NativeImage out = new NativeImage(w, h, false);
            img.copyRect(out, x, y, 0, 0, w, h, false, false);
            img.close();
            PhotosApp.save(out);
        });
    }

    @Override
    public boolean scroll(float x, float y, float dx, float dy) {
        zoom = Math.max(1, Math.min(6, zoom * (float) Math.exp(-dy / 400)));
        return true;
    }

    @Override
    public boolean page(int dir) {
        press();
        return true;
    }

    @Override
    public boolean key(KeyInput in) {
        if (in.key() == GLFW.GLFW_KEY_SPACE || in.key() == GLFW.GLFW_KEY_ENTER) {
            press();
            return true;
        }
        return super.key(in);
    }
}
