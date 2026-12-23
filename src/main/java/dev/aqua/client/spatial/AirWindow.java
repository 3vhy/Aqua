package dev.aqua.client.spatial;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.render.surface.GuiSurface;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.Vec3d;

import java.util.BitSet;

/**
 * One window standing in the world: a picture (its {@link AirContent}) on a glass pane, with a bar
 * under it to move, close and pin it and handles at the lower corners to resize it.
 */
public final class AirWindow {
    /** Parts of a window that can be pointed at. */
    public enum Part { CONTENT, BAR, CLOSE, PIN, KEYBOARD, CORNER_LEFT, CORNER_RIGHT }

    public static final float CHROME_W = 250, CHROME_H = 58, CHROME_GAP = 6;
    static final float CORNER = 26;
    public static final int MIN_W = 220, MIN_H = 140, MAX_W = 1280, MAX_H = 960;

    private static final BitSet SLOTS = new BitSet();

    public final AirContent content;
    public final Panel panel = new Panel();
    private final int slot;
    private final GuiSurface surface;
    private final GuiSurface chrome;

    /** Id of the home's app shown here, or null. */
    @org.jetbrains.annotations.Nullable public String app;
    boolean pinned;
    /** Part of the VR home: hidden with it (unless pinned). */
    boolean home;
    /** Home furniture (launcher, bar): no bar under it, cannot be moved or closed by the player. */
    boolean fixed;
    /** Not shown for now (kept in Recents). */
    boolean minimised;
    /** Put away together with the VR home; comes back with it. */
    private boolean stowed;
    private boolean closing;
    private boolean gone;
    private boolean broken;

    final Spring open = new Spring(0, Motion.STANDARD);
    final Spring shown = new Spring(1, Motion.STANDARD);
    /** Steps back while the glass look's free-floating app icons are shown in front of it. */
    private final Spring forward = new Spring(1, Motion.STANDARD);
    final Spring hover = new Spring(0, Motion.FADE);
    final Spring focus = new Spring(0, Motion.FADE);
    private final Spring barHover = new Spring(0, Motion.SNAPPY);
    private final Spring closeHover = new Spring(0, Motion.SNAPPY);
    private final Spring pinHover = new Spring(0, Motion.SNAPPY);
    private final Spring keyHover = new Spring(0, Motion.SNAPPY);
    final Spring cornerL = new Spring(0, Motion.SNAPPY);
    final Spring cornerR = new Spring(0, Motion.SNAPPY);

    long lastDrawn;
    long lastUsed;
    private int chromeKey;
    private boolean sizeDirty = true;
    /** Pictures drawn, for the tests and the frame cost. */
    long draws;

    AirWindow(AirContent content) {
        this.content = content;
        synchronized (SLOTS) {
            slot = SLOTS.nextClearBit(0);
            SLOTS.set(slot);
        }
        int[] s = content.size();
        panel.w = s[0];
        panel.h = s[1];
        panel.unit = content.metres() / s[0];
        surface = new GuiSurface("air" + slot, s[0], s[1], content.sharpness());
        chrome = new GuiSurface("air_bar" + slot, (int) CHROME_W, (int) CHROME_H, 2);
        content.attach(this);
        open.target(1);
        lastUsed = System.nanoTime();
    }

    public GuiSurface surface() {
        return surface;
    }

    public boolean pinned() {
        return pinned;
    }

    public boolean minimised() {
        return minimised;
    }

    public void pin(boolean on) {
        pinned = on;
        SpatialStore.markDirty();
    }

    public void minimise(boolean on) {
        minimised = on;
        shown.target(minimised || stowed ? 0 : 1);
        if (!on) {
            lastUsed = System.nanoTime();
        }
    }

    public boolean stowed() {
        return stowed;
    }

    public void stow(boolean on) {
        stowed = on;
        shown.target(minimised || stowed ? 0 : 1);
    }

    /** The show / hide animation. */
    public Spring shown() {
        return shown;
    }

    /** A small bounce that says "here I am". */
    public void nudge() {
        open.impulse(1.6f);
    }

    /** Marks a window as furniture of the home: always there, without a bar under it. */
    public AirWindow furniture() {
        fixed = true;
        home = true;
        return this;
    }

    public AirWindow inHome() {
        home = true;
        return this;
    }

    public boolean isHome() {
        return home;
    }

    public boolean isFixed() {
        return fixed;
    }

    public boolean closing() {
        return closing;
    }

    boolean gone() {
        return gone || closing && open.peek() < 0.02f;
    }

    /** Closes the window (it shrinks away). */
    public void close() {
        if (closing) {
            return;
        }
        closing = true;
        open.target(0);
        Windows.stopTyping(this);
        content.closed();
        SpatialStore.markDirty();
    }

    /** Frees the textures. */
    void dispose() {
        if (gone) {
            return;
        }
        gone = true;
        if (!closing) {
            closing = true;
            content.closed();
        }
        surface.close();
        chrome.close();
        synchronized (SLOTS) {
            SLOTS.clear(slot);
        }
    }

    public boolean visible() {
        return !gone && shown.peek() > 0.02f;
    }

    private boolean behindLauncher() {
        return home && !fixed && dev.aqua.client.spatial.vr.VrHome.floatingIcons();
    }

    /** Can be pointed at and clicked. */
    boolean usable() {
        return !closing && !minimised && !stowed && !broken && open.peek() > 0.5f && !behindLauncher();
    }

    /** Changes the size in units (the screen lays itself out again). */
    public void resize(int w, int h) {
        w = Math.max(MIN_W, Math.min(MAX_W, w));
        h = Math.max(MIN_H, Math.min(MAX_H, h));
        if (Math.round(panel.w) != w || Math.round(panel.h) != h) {
            panel.w = w;
            panel.h = h;
            sizeDirty = true;
            SpatialStore.markDirty();
        }
    }

    // ------------------------------------------------------------------ pointing

    boolean hasKeyboardButton() {
        return content.typable();
    }

    float chromeX() {
        return (panel.w - CHROME_W) / 2f;
    }

    float chromeY() {
        return panel.h + CHROME_GAP;
    }

    /** What is at these units, or null. */
    Part partAt(float x, float y) {
        float w = panel.w, h = panel.h;
        if (fixed) {
            return x >= 0 && y >= 0 && x <= w && y <= h ? Part.CONTENT : null;
        }
        // The handles sit just outside the lower corners and reach a little way in.
        if (y > h - 10 && y < h + CORNER && x > w - 10 && x < w + CORNER) {
            return Part.CORNER_RIGHT;
        }
        if (y > h - 10 && y < h + CORNER && x < 10 && x > -CORNER) {
            return Part.CORNER_LEFT;
        }
        if (x >= 0 && y >= 0 && x <= w && y <= h) {
            return Part.CONTENT;
        }
        float cx = x - chromeX(), cy = y - chromeY();
        if (cx >= 0 && cx <= CHROME_W && cy >= -CHROME_GAP && cy <= CHROME_H) {
            if (cx < 44) {
                return Part.CLOSE;
            }
            if (cx > CHROME_W - 44) {
                return Part.PIN;
            }
            if (cx > CHROME_W - 86 && hasKeyboardButton()) {
                return Part.KEYBOARD;
            }
            return Part.BAR;
        }
        return null;
    }

    // ------------------------------------------------------------------ frame

    void animate(Windows.Pointed p) {
        boolean me = p != null && p.window() == this;
        boolean dragging = Windows.dragging(this);
        hover.target(me || dragging);
        focus.target(Windows.typing() == this || dragging);
        Part part = me ? p.part() : null;
        barHover.target(part == Part.BAR || dragging);
        closeHover.target(part == Part.CLOSE);
        pinHover.target(part == Part.PIN);
        keyHover.target(part == Part.KEYBOARD);
        cornerL.target(part == Part.CORNER_LEFT || Windows.resizing(this, Part.CORNER_LEFT));
        cornerR.target(part == Part.CORNER_RIGHT || Windows.resizing(this, Part.CORNER_RIGHT));
        open.get();
        shown.get();
        forward.target(behindLauncher() ? 0 : 1).get();
        hover.get();
        focus.get();
        cornerL.get();
        cornerR.get();
    }

    /** Draws the window's picture if it is due. Returns true if it was drawn. */
    boolean redraw(boolean hot, boolean inView, float mx, float my, long now) {
        if (broken || gone) {
            return false;
        }
        boolean first = !surface.ready();
        if (!first && !sizeDirty) {
            float rate = hot || content.animating() ? Windows.activeRate() : content.idleRate();
            if (!inView || rate <= 0 || now - lastDrawn < 1.0e9 / rate - 1.0e6) {
                return false;
            }
        }
        int w = Math.round(panel.w), h = Math.round(panel.h);
        if (sizeDirty) {
            sizeDirty = false;
            surface.resize(w, h, content.sharpness());
            try {
                content.resized(w, h);
            } catch (RuntimeException e) {
                fail(e);
                return false;
            }
        }
        float delta = MinecraftClient.getInstance().getRenderTickCounter().getDynamicDeltaTicks();
        lastDrawn = now;
        draws++;
        surface.draw(ctx -> content.render(ctx, w, h, mx, my, delta));
        if (!surface.ready()) {
            fail(null);
        }
        return true;
    }

    void fail(Throwable t) {
        if (!broken) {
            broken = true;
            if (t != null) {
                Problems.report("The window \"" + content.title() + "\" stopped working and was closed", t);
            }
            dev.aqua.client.Aqua.notifications().warn(content.title(), "This window hit an error and was closed");
            closing = true;
            gone = true;
            surface.close();
            chrome.close();
            synchronized (SLOTS) {
                SLOTS.clear(slot);
            }
        }
    }

    void redrawChrome() {
        if (fixed || gone) {
            return;
        }
        float bh = barHover.get(), c = closeHover.get(), p = pinHover.get(), k = keyHover.get(), hv = hover.get();
        boolean typing = Windows.typing() == this;
        int key = Math.round(bh * 60) * 31 + Math.round(c * 60);
        key = key * 61 + Math.round(p * 60);
        key = key * 61 + Math.round(k * 60);
        key = key * 61 + Math.round(hv * 60);
        key = key * 2 + (pinned ? 1 : 0);
        key = key * 2 + (typing ? 1 : 0);
        key = key * 31 + content.title().hashCode();
        if (chrome.ready() && key == chromeKey) {
            return;
        }
        chromeKey = key;
        chrome.draw(ctx -> drawChrome(ctx, bh, c, p, k, hv, typing));
    }

    private void drawChrome(DrawContext ctx, float bh, float c, float p, float k, float hv, boolean typing) {
        float cy = 19, mid = CHROME_W / 2f;
        float show = 0.55f + 0.45f * hv;
        boolean keys = hasKeyboardButton();
        // The grab bar.
        float bw = 74 + 18 * bh, bt = 5 + 2.5f * bh;
        float shift = keys ? -10 : 0;
        R2D.shadow(ctx, mid + shift - bw / 2, cy - bt / 2 + 1, bw, bt, bt / 2, 6, Colors.withAlpha(0, 0.35f * show));
        R2D.round(ctx, mid + shift - bw / 2, cy - bt / 2, bw, bt, bt / 2, Colors.withAlpha(0xFFFFFF, (0.62f + 0.38f * bh) * show));
        button(ctx, Icon.CLOSE, 22, cy, c, false, show);
        button(ctx, Icon.PIN, CHROME_W - 22, cy, p, pinned, show);
        if (keys) {
            button(ctx, Icon.KEYBOARD, CHROME_W - 64, cy, k, typing, show);
        }
        String text = typing ? "Typing here. Esc to stop" : c > 0.5f ? "Close" : p > 0.5f ? pinned ? "Unpin" : "Pin here" : k > 0.5f ? "Type here" : content.title();
        float ta = Math.max(typing ? 1 : 0, hv);
        if (ta > 0.02f) {
            String t = AquaFont.ellipsize(text, CHROME_W - 30, 9.5f, AquaFont.Weight.MEDIUM);
            float tw = AquaFont.width(t, 9.5f, AquaFont.Weight.MEDIUM);
            R2D.round(ctx, mid - tw / 2 - 9, 38, tw + 18, 17, 8.5f, Colors.withAlpha(0x14171C, 0.62f * ta));
            R2D.textCentered(ctx, t, mid, 46.5f, 9.5f, AquaFont.Weight.MEDIUM, Colors.withAlpha(0xFFFFFF, 0.95f * ta));
        }
    }

    private static void button(DrawContext ctx, Icon icon, float cx, float cy, float hover, boolean on, float show) {
        float r = 11.5f + 2f * hover;
        R2D.shadow(ctx, cx - r, cy - r + 1, r * 2, r * 2, r, 6, Colors.withAlpha(0, 0.3f * show));
        int fill = on ? SpatialStyle.accent() : Colors.lerp(0xFF2A2F36, 0xFFFFFFFF, hover * 0.92f);
        R2D.round(ctx, cx - r, cy - r, r * 2, r * 2, r, Colors.withAlpha(fill, (on ? 0.95f : 0.62f + 0.33f * hover) * show));
        R2D.outlineGradientV(ctx, cx - r, cy - r, r * 2, r * 2, r, 0.7f, R2D.ALL, Colors.withAlpha(0xFFFFFF, 0.42f * show), Colors.withAlpha(0xFFFFFF, 0.1f * show));
        float s = 11.5f + hover;
        int ink = on ? 0xFFFFFFFF : Colors.lerp(0xFFFFFFFF, 0xFF14171C, hover);
        R2D.icon(ctx, icon, cx - s / 2, cy - s / 2, s, Colors.withAlpha(ink, show));
    }

    /** Draws the window into the world. */
    void renderWorld(Vec3d cam, net.minecraft.client.util.math.MatrixStack matrices, net.minecraft.client.render.VertexConsumerProvider buffers,
                     Windows.Pointed pointed, float dim, boolean onTop, boolean blur) {
        if (!surface.ready() || gone) {
            return;
        }
        float o = Math.max(0, Math.min(1, open.peek())) * Math.max(0, Math.min(1, shown.peek())) * dim * (0.12f + 0.88f * Math.max(0, Math.min(1, forward.peek())));
        if (o < 0.01f) {
            return;
        }
        float grow = 0.86f + 0.14f * open.peek() * shown.peek();
        Panel shownPanel = panel;
        if (Math.abs(grow - 1f) > 0.0005f) {
            shownPanel = panel.copy();
            shownPanel.unit *= grow;
            shownPanel.bend /= grow;
        }
        AirPainter p = new AirPainter(shownPanel, cam, matrices, buffers, onTop);
        float hair = p.hair() * (p.front ? 1 : -1);
        float w = panel.w, h = panel.h, r = content.radius();
        if (content.glass()) {
            // A soft shadow behind the pane gives it weight against the world.
            p.glow(4, 18, w - 8, h - 6, r + 6, 62, -hair * 3, Colors.withAlpha(0, 0.36f * o));
            p.glow(0, 4, w, h, r, 18, -hair * 2, Colors.withAlpha(0, 0.30f * o));
            p.flush();
        }
        p.pane(surface.texture(), r, o, Math.max(hover.peek() * 0.35f, focus.peek()), content.glass() ? 1 : 0, content.tint(), blur);
        p.flush();
        if (p.front) {
            content.renderWorld(p, o);
        }
        if (fixed) {
            p.flush();
            return;
        }
        if (focus.peek() > 0.01f) {
            p.border(-3, -3, w + 6, h + 6, r + 3, 2, hair, Colors.withAlpha(SpatialStyle.accent(), 0.85f * focus.peek() * o));
        }
        corner(p, o, cornerR.peek(), true, hair);
        corner(p, o, cornerL.peek(), false, hair);
        p.flush();
        if (chrome.ready()) {
            float x = chromeX(), y = chromeY();
            if (p.front) {
                p.picture(chrome.texture(), x, y, CHROME_W, CHROME_H, 0, 0, 1, 1, hair, Colors.withAlpha(0xFFFFFF, o));
            } else {
                p.picture(chrome.texture(), x, y, CHROME_W, CHROME_H, 1, 0, 0, 1, hair, Colors.withAlpha(0xFFFFFF, o * 0.7f));
            }
            p.flush();
        }
    }

    private void corner(AirPainter p, float o, float v, boolean rightSide, float hair) {
        float base = 0.35f * hover.peek();
        float a = Math.max(base, v) * o;
        if (a < 0.02f) {
            return;
        }
        float g = 9, r = content.radius() + g, t = 3.2f + 1.6f * v, reach = r + 4;
        float x0 = rightSide ? panel.w + g - reach : -g - 2, x1 = rightSide ? panel.w + g + 2 : -g + reach;
        p.borderPart(-g, -g, panel.w + 2 * g, panel.h + 2 * g, r, t, hair, Colors.withAlpha(0xFFFFFF, a), x0, panel.h + g - reach, x1, panel.h + g + 2);
    }
}
