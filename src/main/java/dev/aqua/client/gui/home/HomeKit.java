package dev.aqua.client.gui.home;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Paint;
import dev.aqua.client.gui.UiSounds;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * The monochrome home style shared by the title screen and the pause screen: your face and a greeting
 * top left, the clock, date and a settings button top right, a plain list of icons and words on the
 * left, links in the bottom corner, and ripples where you click. Sizes follow the window's height
 * (reference: a 576 px tall video), so it keeps its proportions at any GUI scale and aspect ratio.
 */
public final class HomeKit {
    public record Item(String label, Icon icon, Runnable action) {}

    private final List<Anim> hover = new ArrayList<>();
    private final Anim gearHover = new Anim(0f, 120f);
    private final long opened = System.nanoTime();
    private int keyboard = -1;
    @Nullable private Supplier<SkinTextures> skin;

    private record Ripple(float x, float y, long at) {}

    private final List<Ripple> ripples = new ArrayList<>();

    /** Reference pixel → GUI units. */
    public static float k(float h) {
        return h / 576f;
    }

    public float since() {
        return (System.nanoTime() - opened) / 1.0e9f;
    }

    /** 0..1 for something that starts {@code delay} seconds after opening and takes {@code dur}. */
    public float in(float delay, float dur) {
        return Anim.easeOutCubic(Math.max(0f, Math.min(1f, (since() - delay) / dur)));
    }

    // ------------------------------------------------------------------ header

    public void header(DrawContext ctx, float w, float h, int mx, int my, float alpha) {
        float k = k(h);
        float a = alpha * in(0.05f, 0.35f);
        float slide = (1 - in(0.05f, 0.35f)) * -8 * k;
        MinecraftClient mc = MinecraftClient.getInstance();
        String name = mc.getSession().getUsername();
        // Avatar: the face (and hat) from the skin, in a small rounded frame.
        float ax = 24 * k, ay = 12 * k + slide, as = 24 * k;
        Paint.fill(ctx, ax - 1, ay - 1, as + 2, as + 2, 5 * k, Colors.withAlpha(0xFF2A2A2E, a));
        Identifier tex = skinTexture();
        R2D.textureRegionNearest(ctx, tex, ax, ay, as, as, 8 / 64f, 8 / 64f, 16 / 64f, 16 / 64f, Colors.withAlpha(0xFFFFFF, a));
        R2D.textureRegionNearest(ctx, tex, ax, ay, as, as, 40 / 64f, 8 / 64f, 48 / 64f, 16 / 64f, Colors.withAlpha(0xFFFFFF, a));
        AquaFont.draw(ctx, name, 54 * k, 13 * k + slide, 11 * k, Weight.BOLD, Colors.withAlpha(0xFFFFFFFF, a));
        AquaFont.draw(ctx, greeting(), 54 * k, 27 * k + slide, 7.2f * k, Weight.REGULAR, Colors.withAlpha(0xFF9A9AA2, a));
        // Clock, date and the settings button.
        LocalDateTime now = LocalDateTime.now();
        String time = now.format(DateTimeFormatter.ofPattern("HH:mm"));
        String date = now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()));
        float right = w - 33 * k;
        AquaFont.draw(ctx, time, right - AquaFont.width(time, 12.5f * k, Weight.BOLD), 9 * k + slide, 12.5f * k, Weight.BOLD,
                Colors.withAlpha(0xFFFFFFFF, a));
        AquaFont.draw(ctx, date, right - AquaFont.width(date, 7f * k, Weight.REGULAR), 25 * k + slide, 7f * k, Weight.REGULAR,
                Colors.withAlpha(0xFF8E8E96, a));
        float gx = w - 14 * k, gy = 21 * k + slide;
        boolean over = Math.hypot(mx - gx, my - gy) < 11 * k;
        float gh = gearHover.target(over ? 1f : 0f).get();
        Paint.circle(ctx, gx, gy, 9.5f * k, Colors.withAlpha(Colors.lerp(0xFF232327, 0xFF3A3A40, gh), a));
        float is = 9 * k;
        var m = ctx.getMatrices();
        m.pushMatrix();
        m.translate(gx, gy);
        m.rotate(gh * 0.8f);
        R2D.icon(ctx, Icon.GEAR, -is / 2f, -is / 2f, is, Colors.withAlpha(0xFFFFFFFF, a));
        m.popMatrix();
    }

    public boolean gearHit(double mx, double my, float w, float h) {
        float k = k(h);
        return Math.hypot(mx - (w - 14 * k), my - 21 * k) < 11 * k;
    }

    private static String greeting() {
        int hour = LocalDateTime.now().getHour();
        String part = hour < 5 ? "Good night" : hour < 12 ? "Good morning" : hour < 18 ? "Good afternoon" : "Good evening";
        return part + ", professional block placer";
    }

    private Identifier skinTexture() {
        MinecraftClient mc = MinecraftClient.getInstance();
        try {
            SkinTextures s;
            if (mc.player != null) {
                s = mc.player.getSkin();
            } else {
                if (skin == null) {
                    skin = mc.getSkinProvider().supplySkinTextures(mc.getGameProfile(), false);
                }
                s = skin.get();
            }
            if (s != null && s.body() != null) {
                return s.body().texturePath();
            }
        } catch (RuntimeException ignored) {
            // default below
        }
        return Identifier.ofVanilla("textures/entity/player/wide/steve.png");
    }

    // ------------------------------------------------------------------ navigation

    /** Top of the list, so that it sits a little above the middle as in the reference. */
    public static float navTop(float h, int count) {
        float k = k(h);
        return h * 0.5f - count * 26.3f * k / 2f - 8 * k;
    }

    public static float rowH(float h) {
        return 26.3f * k(h);
    }

    /** Index of the item under the mouse, or -1. */
    public int hit(List<Item> items, double mx, double my, float h) {
        float k = k(h);
        float top = navTop(h, items.size());
        for (int i = 0; i < items.size(); i++) {
            float cy = top + i * rowH(h) + rowH(h) / 2f;
            float tw = 22 * k + AquaFont.width(items.get(i).label(), 11 * k, Weight.MEDIUM);
            if (mx >= 26 * k && mx <= 33 * k + tw + 10 * k && Math.abs(my - cy) < rowH(h) / 2f) {
                return i;
            }
        }
        return -1;
    }

    public void nav(DrawContext ctx, List<Item> items, float h, int mx, int my, float alpha) {
        float k = k(h);
        while (hover.size() < items.size()) {
            hover.add(new Anim(0f, 110f));
        }
        float top = navTop(h, items.size());
        int over = hit(items, mx, my, h);
        for (int i = 0; i < items.size(); i++) {
            Item it = items.get(i);
            float appear = in(0.12f + i * 0.05f, 0.35f);
            float a = alpha * appear;
            float hv = hover.get(i).target(i == over || i == keyboard ? 1f : 0f).get();
            float cy = top + i * rowH(h) + rowH(h) / 2f;
            float x = 33 * k + (1 - appear) * -14 * k + hv * 4 * k;
            // A thin bar grows on the left of the item under the mouse.
            if (hv > 0.01f) {
                Paint.fill(ctx, 24 * k, cy - 5 * k * hv, 1.6f * k, 10 * k * hv, 0.8f * k, Colors.withAlpha(0xFFFFFFFF, 0.9f * hv * a));
            }
            int c = Colors.withAlpha(Colors.lerp(0xFFD8D8DE, 0xFFFFFFFF, hv), a * (0.82f + 0.18f * hv));
            float is = 9.5f * k;
            R2D.icon(ctx, it.icon(), x - is / 2f + 1 * k, cy - is / 2f, is, c);
            AquaFont.draw(ctx, it.label(), x + 13 * k, cy - AquaFont.height(11 * k, Weight.MEDIUM) / 2f, 11 * k, Weight.MEDIUM, c);
        }
    }

    /** Arrow keys and Enter on the list; returns true when consumed. */
    public boolean key(List<Item> items, int key) {
        if (items.isEmpty()) {
            return false;
        }
        switch (key) {
            case org.lwjgl.glfw.GLFW.GLFW_KEY_DOWN, org.lwjgl.glfw.GLFW.GLFW_KEY_TAB -> {
                keyboard = (keyboard + 1) % items.size();
                return true;
            }
            case org.lwjgl.glfw.GLFW.GLFW_KEY_UP -> {
                keyboard = keyboard <= 0 ? items.size() - 1 : keyboard - 1;
                return true;
            }
            case org.lwjgl.glfw.GLFW.GLFW_KEY_ENTER, org.lwjgl.glfw.GLFW.GLFW_KEY_KP_ENTER, org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE -> {
                if (keyboard >= 0 && keyboard < items.size()) {
                    run(items.get(keyboard));
                    return true;
                }
                return false;
            }
            default -> {
                return false;
            }
        }
    }

    public void run(Item it) {
        UiSounds.click(1f);
        it.action().run();
    }

    // ------------------------------------------------------------------ footer and small buttons

    /** Small text links in the bottom-left corner; returns the index under the mouse. */
    public int links(DrawContext ctx, String[] labels, float h, int mx, int my, float alpha) {
        float k = k(h);
        float x = 27 * k, y = h - 31 * k;
        int over = -1;
        float a = alpha * in(0.3f, 0.4f);
        for (int i = 0; i < labels.length; i++) {
            float tw = AquaFont.width(labels[i], 7.5f * k, Weight.MEDIUM);
            boolean o = mx >= x && mx <= x + tw && my >= y - 2 && my <= y + 10 * k;
            if (o) {
                over = i;
            }
            AquaFont.draw(ctx, labels[i], x, y, 7.5f * k, Weight.MEDIUM, Colors.withAlpha(o ? 0xFFFFFFFF : 0xFFC9C9CF, a));
            x += tw + 12 * k;
        }
        return over;
    }

    public int linkHit(String[] labels, double mx, double my, float h) {
        float k = k(h);
        float x = 27 * k, y = h - 31 * k;
        for (int i = 0; i < labels.length; i++) {
            float tw = AquaFont.width(labels[i], 7.5f * k, Weight.MEDIUM);
            if (mx >= x && mx <= x + tw && my >= y - 2 && my <= y + 10 * k) {
                return i;
            }
            x += tw + 12 * k;
        }
        return -1;
    }

    public void version(DrawContext ctx, float h, String text, float alpha) {
        float k = k(h);
        AquaFont.draw(ctx, text, 27 * k, h - 17 * k, 6.8f * k, Weight.REGULAR, Colors.withAlpha(0xFF6E6E76, alpha * in(0.3f, 0.4f)));
    }

    /** A dark pill button (such as Recall letters) in the bottom-right corner; true if the mouse is over it. */
    public static boolean pill(DrawContext ctx, String label, float w, float h, int mx, int my, float alpha) {
        float k = k(h);
        float tw = AquaFont.width(label, 7.5f * k, Weight.MEDIUM);
        float pw = tw + 20 * k, ph = 16 * k;
        float x = w - 9 * k - pw, y = h - 13 * k - ph;
        boolean over = mx >= x && mx <= x + pw && my >= y && my <= y + ph;
        Paint.fill(ctx, x, y, pw, ph, ph / 2f, Colors.withAlpha(over ? 0xFF2E2E34 : 0xFF1C1C20, 0.92f * alpha));
        Paint.border(ctx, x, y, pw, ph, ph / 2f, 0.8f, Colors.withAlpha(0xFFFFFFFF, 0.18f * alpha));
        AquaFont.draw(ctx, label, x + 10 * k, y + ph / 2f - AquaFont.height(7.5f * k, Weight.MEDIUM) / 2f, 7.5f * k, Weight.MEDIUM,
                Colors.withAlpha(0xFFFFFFFF, alpha));
        return over;
    }

    // ------------------------------------------------------------------ ripples

    public void ripple(double x, double y) {
        ripples.add(new Ripple((float) x, (float) y, System.nanoTime()));
        while (ripples.size() > 8) {
            ripples.remove(0);
        }
    }

    public void ripples(DrawContext ctx, float h) {
        float k = k(h);
        long now = System.nanoTime();
        Iterator<Ripple> it = ripples.iterator();
        while (it.hasNext()) {
            Ripple r = it.next();
            float t = (now - r.at()) / 0.55e9f;
            if (t >= 1f) {
                it.remove();
                continue;
            }
            float e = Anim.easeOutCubic(t);
            float rad = (4 + 26 * e) * k;
            float a = (1 - t) * (1 - t);
            Paint.border(ctx, r.x() - rad, r.y() - rad, rad * 2, rad * 2, rad, 1.1f * k, Colors.withAlpha(0xFFFFFFFF, 0.55f * a));
            Paint.radial(ctx, r.x(), r.y(), rad * 0.8f, Colors.withAlpha(0xFFFFFF, 0.08f * a));
        }
    }

    // ------------------------------------------------------------------ accounts panel

    /** The current account: face, name, UUID and kind, with a button to copy the UUID. */
    public static final class Accounts {
        public boolean open;
        private final Anim show = new Anim(0f, 180f);
        private long copiedAt;

        public void draw(DrawContext ctx, HomeKit kit, float w, float h, int mx, int my) {
            float s = show.target(open ? 1f : 0f).get();
            if (s <= 0.003f) {
                return;
            }
            float k = k(h);
            R2D.rect(ctx, 0, 0, w, h, Colors.withAlpha(0xFF000000, 0.55f * s));
            float pw = 250 * k, ph = 150 * k;
            float x = (w - pw) / 2f, y = (h - ph) / 2f + (1 - s) * 10 * k;
            Paint.fill(ctx, x, y, pw, ph, 12 * k, Colors.withAlpha(0xFF131316, 0.97f * s));
            Paint.border(ctx, x, y, pw, ph, 12 * k, 0.8f, Colors.withAlpha(0xFFFFFFFF, 0.12f * s));
            MinecraftClient mc = MinecraftClient.getInstance();
            var session = mc.getSession();
            AquaFont.draw(ctx, "Account", x + 16 * k, y + 14 * k, 11 * k, Weight.BOLD, Colors.withAlpha(0xFFFFFFFF, s));
            float as = 34 * k;
            Identifier tex = kit.skinTexture();
            R2D.textureRegionNearest(ctx, tex, x + 16 * k, y + 38 * k, as, as, 8 / 64f, 8 / 64f, 16 / 64f, 16 / 64f, Colors.withAlpha(0xFFFFFF, s));
            R2D.textureRegionNearest(ctx, tex, x + 16 * k, y + 38 * k, as, as, 40 / 64f, 8 / 64f, 48 / 64f, 16 / 64f, Colors.withAlpha(0xFFFFFF, s));
            AquaFont.draw(ctx, session.getUsername(), x + 60 * k, y + 40 * k, 10 * k, Weight.SEMIBOLD, Colors.withAlpha(0xFFFFFFFF, s));
            String kind = session.getXuid().isPresent() ? "Microsoft account" : "Offline account";
            AquaFont.draw(ctx, kind, x + 60 * k, y + 54 * k, 7.5f * k, Weight.REGULAR, Colors.withAlpha(0xFF9A9AA2, s));
            String uuid = session.getUuidOrNull() != null ? session.getUuidOrNull().toString() : "no UUID (offline)";
            AquaFont.draw(ctx, uuid, x + 16 * k, y + 84 * k, 6.8f * k, Weight.REGULAR, Colors.withAlpha(0xFF8E8E96, s));
            AquaFont.draw(ctx, "To switch accounts, use your launcher.", x + 16 * k, y + 98 * k, 7f * k, Weight.REGULAR,
                    Colors.withAlpha(0xFF8E8E96, s));
            boolean copied = System.currentTimeMillis() - copiedAt < 1500;
            button(ctx, copied ? "Copied" : "Copy UUID", x + 16 * k, y + ph - 30 * k, 70 * k, 18 * k, mx, my, s);
            button(ctx, "Close", x + pw - 16 * k - 54 * k, y + ph - 30 * k, 54 * k, 18 * k, mx, my, s);
        }

        private static boolean button(DrawContext ctx, String label, float x, float y, float bw, float bh, int mx, int my, float a) {
            boolean over = mx >= x && mx <= x + bw && my >= y && my <= y + bh;
            float k = bh / 18f;
            Paint.fill(ctx, x, y, bw, bh, bh / 2f, Colors.withAlpha(over ? 0xFF34343A : 0xFF222226, a));
            Paint.border(ctx, x, y, bw, bh, bh / 2f, 0.8f, Colors.withAlpha(0xFFFFFFFF, 0.15f * a));
            AquaFont.draw(ctx, label, x + (bw - AquaFont.width(label, 7.5f * k, Weight.MEDIUM)) / 2f,
                    y + bh / 2f - AquaFont.height(7.5f * k, Weight.MEDIUM) / 2f, 7.5f * k, Weight.MEDIUM, Colors.withAlpha(0xFFFFFFFF, a));
            return over;
        }

        /** Handles a click while open; returns true if it was used. */
        public boolean click(double mx, double my, float w, float h) {
            if (!open) {
                return false;
            }
            float k = k(h);
            float pw = 250 * k, ph = 150 * k;
            float x = (w - pw) / 2f, y = (h - ph) / 2f;
            if (mx >= x + 16 * k && mx <= x + 86 * k && my >= y + ph - 30 * k && my <= y + ph - 12 * k) {
                var session = MinecraftClient.getInstance().getSession();
                if (session.getUuidOrNull() != null) {
                    MinecraftClient.getInstance().keyboard.setClipboard(session.getUuidOrNull().toString());
                    copiedAt = System.currentTimeMillis();
                    UiSounds.click(1.1f);
                }
                return true;
            }
            if (mx >= x + pw - 70 * k && mx <= x + pw - 16 * k && my >= y + ph - 30 * k && my <= y + ph - 12 * k
                    || mx < x || mx > x + pw || my < y || my > y + ph) {
                open = false;
                UiSounds.click(0.9f);
            }
            return true;
        }
    }

    /** Whether Aqua is ready (the screens can be shown before the client finished starting). */
    public static boolean ready() {
        return Aqua.modules() != null;
    }
}
