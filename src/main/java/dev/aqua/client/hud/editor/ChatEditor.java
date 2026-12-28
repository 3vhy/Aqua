package dev.aqua.client.hud.editor;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Paint;
import dev.aqua.client.design.Spring;
import dev.aqua.client.design.Tokens;
import dev.aqua.client.design.menu.MenuScreen;
import dev.aqua.client.hud.HudKit;
import dev.aqua.client.hud.HudManager;
import dev.aqua.client.hud.HudModule;
import dev.aqua.client.hud.HudWidget;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * The HUD can be arranged wherever you can already use the mouse: with the chat open, drag an
 * element, scroll over it to resize it, double-click to centre it and right-click for its settings.
 * The full editor stays for everything else.
 */
public final class ChatEditor {
    private static final float DRAG_FROM = 3f;

    @Nullable private static HudWidget over;
    @Nullable private static HudWidget held;
    private static boolean moved;
    private static float grabX;
    private static float grabY;
    private static float pressX;
    private static float pressY;
    private static long lastClick;
    @Nullable private static HudWidget lastWidget;
    /** The element's name tag: {x, y, w, h} and where its settings button starts. */
    private static final float[] tag = new float[5];
    private static final Spring shown = new Spring(0f, Motion.FADE);
    @Nullable private static HudWidget last;
    private static final List<float[]> guides = new ArrayList<>();
    private static long idle;

    private ChatEditor() {}

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (!(screen instanceof ChatScreen)) {
                return;
            }
            held = null;
            idle = System.currentTimeMillis();
            ScreenMouseEvents.allowMouseClick(screen).register((s, c) -> !click(c));
            ScreenMouseEvents.allowMouseScroll(screen).register((s, x, y, dx, dy) -> !scroll(dy));
            ScreenEvents.afterRender(screen).register((s, ctx, mx, my, delta) -> render(ctx, mx, my));
            ScreenEvents.remove(screen).register(s -> done());
        });
    }

    private static boolean on() {
        HudModule master = Aqua.modules().get(HudModule.class);
        MinecraftClient mc = MinecraftClient.getInstance();
        return Aqua.hud().editInChat.on() && (master == null || master.isEnabled()) && !mc.options.hudHidden && mc.world != null;
    }

    private static void done() {
        for (HudWidget w : Aqua.hud().widgets()) {
            w.over(Float.NaN, Float.NaN);
        }
        over = null;
        held = null;
        guides.clear();
    }

    @Nullable
    private static HudWidget at(float x, float y) {
        // The line you type in stays the chat's.
        if (y > HudManager.screenH() - 16 / HudManager.unit()) {
            return null;
        }
        HudWidget best = null;
        for (HudWidget w : Aqua.hud().widgets()) {
            if (Aqua.hud().showing(w.id()) && w.movable() && x >= w.sx && y >= w.sy && x < w.sx + w.sw && y < w.sy + w.sh
                    && (best == null || w.sw * w.sh < best.sw * best.sh)) {
                best = w;
            }
        }
        return best;
    }

    private static boolean overTag(float x, float y) {
        return over != null && tag[2] > 0 && x >= tag[0] - 8 && x < tag[0] + tag[2] + 4 && y >= tag[1] - 6 && y < tag[1] + tag[3] + 6;
    }

    private static float lx(HudWidget w, float x) {
        return (x - w.sx) / w.drawScale();
    }

    private static float ly(HudWidget w, float y) {
        return (y - w.sy) / w.drawScale();
    }

    private static boolean click(Click c) {
        if (!on()) {
            return false;
        }
        float x = HudManager.fromGui(c.x());
        float y = HudManager.fromGui(c.y());
        if (overTag(x, y) && at(x, y) == null) {
            if (x >= tag[4]) {
                settings(over);
            }
            return true;
        }
        HudWidget w = at(x, y);
        if (w == null) {
            return false;
        }
        if (c.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            settings(w);
            return true;
        }
        if (c.button() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return false;
        }
        if (w.actionAt(lx(w, x), ly(w, y)) != null) {
            w.act(lx(w, x), ly(w, y));
            return true;
        }
        long now = System.currentTimeMillis();
        if (lastWidget == w && now - lastClick < 320 && !w.locked()) {
            lastWidget = null;
            w.moveTo((HudManager.screenW() - w.sw) / 2f, w.sy, HudManager.screenW(), HudManager.screenH());
            return true;
        }
        lastClick = now;
        lastWidget = w;
        held = w;
        moved = false;
        pressX = x;
        pressY = y;
        grabX = x - w.sx;
        grabY = y - w.sy;
        return true;
    }

    private static boolean scroll(double amount) {
        if (!on() || over == null || amount == 0) {
            return false;
        }
        HudWidget w = over;
        if (!w.locked()) {
            // It grows around its middle.
            float cx = w.sx + w.sw / 2f;
            float cy = w.sy + w.sh / 2f;
            float before = w.scale();
            w.setScale(before + (amount > 0 ? 0.05f : -0.05f));
            float k = w.scale() / before;
            w.sw *= k;
            w.sh *= k;
            float sw = HudManager.screenW();
            float sh = HudManager.screenH();
            w.moveTo(Math.max(0, Math.min(sw - w.sw, cx - w.sw / 2f)), Math.max(0, Math.min(sh - w.sh, cy - w.sh / 2f)), sw, sh);
        }
        return true;
    }

    private static void settings(HudWidget w) {
        MinecraftClient mc = MinecraftClient.getInstance();
        MenuScreen m = new MenuScreen(null);
        mc.setScreen(m);
        m.openSettings(w);
    }

    private static void render(DrawContext ctx, int mouseX, int mouseY) {
        if (!on()) {
            done();
            return;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        float mx = (float) (mc.mouse.getX() * HudManager.screenW() / Math.max(1, mc.getWindow().getWidth()));
        float my = (float) (mc.mouse.getY() * HudManager.screenH() / Math.max(1, mc.getWindow().getHeight()));
        float sw = HudManager.screenW();
        float sh = HudManager.screenH();
        guides.clear();
        if (held != null && !mc.mouse.wasLeftButtonClicked()) {
            held = null;
        }
        if (held != null && !held.locked()) {
            moved |= Math.hypot(mx - pressX, my - pressY) > DRAG_FROM;
            if (moved) {
                drag(held, mx - grabX, my - grabY, sw, sh);
            }
        }
        HudWidget now = held != null ? held : at(mx, my);
        if (now == null && overTag(mx, my)) {
            now = over;
        }
        for (HudWidget w : Aqua.hud().widgets()) {
            boolean in = w == now && held == null;
            w.over(in ? lx(w, mx) : Float.NaN, in ? ly(w, my) : Float.NaN);
        }
        over = now;
        if (now != null) {
            last = now;
        }
        float a = shown.target(now != null).get01();
        HudManager.push(ctx);
        for (float[] g : guides) {
            int c = Colors.withAlpha(Tokens.accent(), 0.75f);
            if (g[0] == 0) {
                Paint.fill(ctx, g[1] - 0.5f, 0, 1, sh, 0, c);
            } else {
                Paint.fill(ctx, 0, g[1] - 0.5f, sw, 1, 0, c);
            }
        }
        if (a > 0.01f && last != null) {
            outline(ctx, last, a);
            name(ctx, last, sw, sh, a);
            String act = now != null && held == null ? now.actionAt(lx(now, mx), ly(now, my)) : null;
            hint(ctx, act != null ? act : "Scroll to resize  ·  Double-click to centre  ·  Right-click for settings", sw, sh, a);
        } else if (System.currentTimeMillis() - idle < 3500) {
            float t = (System.currentTimeMillis() - idle) / 3500f;
            hint(ctx, "Drag anything on your screen to move it", sw, sh, Math.min(1f, Math.min(t * 8f, (1f - t) * 5f)));
        }
        HudManager.pop(ctx);
    }

    private static void outline(DrawContext ctx, HudWidget w, float a) {
        float p = 3;
        Paint.glow(ctx, w.sx, w.sy, w.sw, w.sh, 15, 10, Colors.withAlpha(Tokens.accent(), 0.22f * a));
        Paint.borderV(ctx, w.sx - p, w.sy - p, w.sw + p * 2, w.sh + p * 2, 17, 1.5f, Colors.withAlpha(Tokens.gradientEnd(), 0.9f * a),
                Colors.withAlpha(Tokens.gradientStart(), 0.9f * a));
    }

    private static void name(DrawContext ctx, HudWidget w, float sw, float sh, float a) {
        String pct = Math.round(w.scale() * 100) + "%";
        float nw = HudKit.width(w.name(), 14.5f, Weight.SEMIBOLD);
        float pw = HudKit.width(pct, 14.5f, Weight.SEMIBOLD);
        float tw = 14 + nw + 9 + pw + 34;
        float th = 28;
        float tx = w.sx + w.sw + 14;
        float ty = w.sy + w.sh / 2f - th / 2f;
        if (tx + tw > sw - 6) {
            tx = w.sx - 14 - tw;
        }
        if (tx < 6) {
            tx = Math.max(6, Math.min(sw - tw - 6, w.sx + w.sw / 2f - tw / 2f));
            ty = w.sy + w.sh + 12 + th < sh ? w.sy + w.sh + 12 : w.sy - 12 - th;
        }
        tag[0] = tx;
        tag[1] = ty;
        tag[2] = tw;
        tag[3] = th;
        tag[4] = tx + tw - 32;
        HudKit.glass(ctx, tx, ty, tw, th, th / 2f, a, 0.85f, 1f);
        float cy = ty + th / 2f;
        HudKit.text(ctx, null, w.name(), tx + 14, cy, 14.5f, Weight.SEMIBOLD, Colors.withAlpha(Tokens.textPrimary(), a));
        HudKit.text(ctx, null, pct, tx + 14 + nw + 9, cy, 14.5f, Weight.SEMIBOLD, Colors.withAlpha(Tokens.gradientEnd(), a));
        R2D.icon(ctx, w.locked() ? Icon.LOCK : Icon.SLIDERS, tag[4] + 8, cy - 7, 14, Colors.withAlpha(Tokens.textPrimary(), 0.9f * a));
    }

    private static void hint(DrawContext ctx, String s, float sw, float sh, float a) {
        if (a < 0.01f) {
            return;
        }
        float w = HudKit.width(s, 13.5f, Weight.MEDIUM) + 32;
        float y = sh - 190;
        HudKit.glass(ctx, (sw - w) / 2f, y, w, 28, 14, a, 0.75f, 1f);
        HudKit.textCentered(ctx, null, s, sw / 2f, y + 14, 13.5f, Weight.MEDIUM, Colors.withAlpha(Tokens.textPrimary(), 0.92f * a));
    }

    private static void drag(HudWidget w, float x, float y, float sw, float sh) {
        if (Aqua.hud().snapping.on()) {
            float margin = 10;
            List<Float> xs = new ArrayList<>(List.of(margin, sw - margin, sw / 2f, 0f, sw));
            List<Float> ys = new ArrayList<>(List.of(margin, sh - margin, sh / 2f, 0f, sh));
            for (HudWidget o : Aqua.hud().widgets()) {
                if (o != w && Aqua.hud().showing(o.id())) {
                    xs.addAll(List.of(o.sx, o.sx + o.sw, o.sx + o.sw + HudKit.STACK, o.sx - HudKit.STACK));
                    ys.addAll(List.of(o.sy, o.sy + o.sh, o.sy + o.sh + HudKit.STACK, o.sy - HudKit.STACK));
                }
            }
            float[] rx = HudEditorScreen.best(x, w.sw, xs);
            float[] ry = HudEditorScreen.best(y, w.sh, ys);
            if (rx != null) {
                x = rx[0];
                guides.add(new float[]{0, rx[1]});
            }
            if (ry != null) {
                y = ry[0];
                guides.add(new float[]{1, ry[1]});
            }
        }
        w.moveTo(Math.max(0, Math.min(sw - w.sw, x)), Math.max(0, Math.min(sh - w.sh, y)), sw, sh);
    }

    /** The element the mouse is over, by id (tests). */
    @Nullable
    public static String overId() {
        return over == null ? null : over.id();
    }
}
