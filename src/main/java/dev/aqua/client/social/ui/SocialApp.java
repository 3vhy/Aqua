package dev.aqua.client.social.ui;

import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.phone.PhoneApp;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.social.SocialClient;
import dev.aqua.client.social.core.Friend;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * An app with a list and pages that open from it. On a narrow screen a page slides over the list; on
 * a wide one (the open Duo, a window) both stand side by side.
 */
public abstract class SocialApp extends PhoneApp {
    /** Space kept free for the status bar and the home bar; the phone sets this. */
    public static Supplier<float[]> insets = () -> new float[]{52, 26};

    /** One page: draws itself from the kit's {@code w} and {@code h}. */
    public interface Page {
        void draw(Kit k);

        /** Handles the back gesture itself; false to be closed. */
        default boolean back() {
            return false;
        }

        default void closed() {}
    }

    protected final Kit main = new Kit();
    private final Kit over = new Kit();
    private final Kit side = new Kit();
    private final List<Page> pages = new ArrayList<>();
    @Nullable private Page leaving;
    private final Spring slide = new Spring(0f, Motion.STANDARD);
    private float width;
    private float split;
    protected float top;
    protected float bottom;
    private boolean onSide;
    private Kit held = main;

    protected SocialApp(String id, String name, Icon icon, int colorTop, int colorBottom) {
        super(id, name, icon, colorTop, colorBottom);
    }

    protected abstract void drawMain(Kit k);

    /** True while something covers the whole app (a call). */
    protected boolean covered() {
        return false;
    }

    protected void drawOver(Kit k) {}

    // ------------------------------------------------------------------ pages

    public void push(Page p) {
        pages.add(p);
        leaving = null;
        main.focus(null);
        side.focus(null);
        if (!wide()) {
            slide.snap(Math.min(slide.peek(), 0.0f));
        }
    }

    /** Opens a page from the list, replacing the one beside it. */
    public void show(Page p) {
        while (!pages.isEmpty()) {
            pages.removeLast().closed();
        }
        push(p);
    }

    public void pop() {
        if (!pages.isEmpty()) {
            leaving = pages.removeLast();
            leaving.closed();
            side.focus(null);
            slide.snap(1f);
        }
    }

    public void popAll() {
        while (pages.size() > 1) {
            pages.remove(0).closed();
        }
        pop();
    }

    @Nullable
    public Page page() {
        return pages.isEmpty() ? null : pages.getLast();
    }

    /** The kit pages are drawn with. */
    public Kit side() {
        return side;
    }

    public Kit main() {
        return main;
    }

    public boolean wide() {
        return width > 620;
    }

    @Override
    public boolean fullScreen() {
        return true;
    }

    @Override
    public boolean lightBackground() {
        return !Kit.darkMode.getAsBoolean();
    }

    /** True while keys belong to a text box. */
    public boolean typing() {
        return main.focused() != null || side.focused() != null;
    }

    @Override
    public void onOpen() {
        SocialClient.start();
    }

    // ------------------------------------------------------------------ frame

    @Override
    public void render(DrawContext ctx, float w, float h, float mouseX, float mouseY, float delta) {
        width = w;
        float[] in = insets.get();
        top = in[0];
        bottom = in[1];
        if (covered()) {
            main.focus(null);
            side.focus(null);
            over.begin(ctx, w, h, mouseX, mouseY);
            drawOver(over);
            over.end();
            return;
        }
        boolean wide = wide();
        split = wide ? Math.min(360, w * 0.42f) : w;
        Page page = page();
        float s = Math.max(0, Math.min(1, slide.target(page != null ? 1 : 0).get()));
        if (page == null && s < 0.01f) {
            leaving = null;
        }
        Page shown = page != null ? page : leaving;
        R2D.pushClip(ctx, 0, 0, w, h);
        boolean covered = !wide && shown != null && s > 0.995f;
        if (!covered) {
            ctx.getMatrices().pushMatrix();
            if (!wide) {
                ctx.getMatrices().translate(-w * 0.28f * s, 0);
            }
            main.begin(ctx, split, h, mouseX, mouseY);
            main.freeze(!wide && page != null);
            background(ctx, main, split, h);
            drawMain(main);
            main.end();
            ctx.getMatrices().popMatrix();
            if (!wide && s > 0) {
                R2D.rect(ctx, 0, 0, w, h, Colors.withAlpha(0, 0.45f * s));
            }
        }
        if (wide) {
            sidePane(ctx, split, w - split, h, mouseX, mouseY, page, 0);
            R2D.rect(ctx, split - 0.5f, 0, 1, h, main.sep);
        } else if (shown != null) {
            float x = w * (1 - s);
            R2D.shadow(ctx, x, 0, w, h, 0, 26, Colors.withAlpha(0, 0.4f * s));
            sidePane(ctx, x, w, h, mouseX, mouseY, shown, page == null ? 1 : 0);
        }
        R2D.popClip(ctx);
    }

    private void sidePane(DrawContext ctx, float x, float w, float h, float mouseX, float mouseY, @Nullable Page p, int gone) {
        ctx.getMatrices().pushMatrix();
        ctx.getMatrices().translate(x, 0);
        side.begin(ctx, w, h, mouseX < 0 ? -1 : mouseX - x, mouseY);
        side.freeze(gone > 0);
        background(ctx, side, w, h);
        if (p != null) {
            p.draw(side);
        } else {
            side.icon(emptyIcon(), w / 2, h / 2 - 22, 46, Colors.withAlpha(side.text3, 0.6f));
            side.center(emptyText(), w / 2, h / 2 + 24, w - 40, 15, Kit.M, side.text2);
        }
        side.end();
        ctx.getMatrices().popMatrix();
    }

    protected Icon emptyIcon() {
        return Icon.USER;
    }

    protected String emptyText() {
        return "";
    }

    /** Near-black with a breath of the app's colour at the top. */
    protected void background(DrawContext ctx, Kit k, float w, float h) {
        R2D.rect(ctx, 0, 0, w, h, k.bg);
        if (k.dark) {
            R2D.roundGradientV(ctx, 0, 0, w, Math.min(h, 340), 0, tint(), 0x000B0C10);
        }
    }

    protected int tint() {
        return 0x381B62C4;
    }

    // ------------------------------------------------------------------ parts shared by the apps

    /** Large title of the list; returns the y below it. */
    protected float title(Kit k, String s) {
        k.text(s, 20, top + 26, 32, Kit.B, k.text);
        return top + 54;
    }

    /** Title bar of a page with a way back; returns the y below it. */
    protected float bar(Kit k, String title) {
        float cy = top + 20;
        if (!wide() || pages.size() > 1) {
            boolean down = k.tap("back", 4, top, 74, 40, this::pop);
            int c = Colors.fade(k.accent, down ? 0.4f : 1);
            k.icon(Icon.CHEVRON_LEFT, 20, cy, 20, c);
            k.text("Back", 32, cy, 16.5f, Kit.R, c);
        }
        k.center(title, k.w / 2, cy, k.w - 170, 17, Kit.S, k.text);
        return top + 46;
    }

    /** The two lines about the connection, as a card that opens the network page; returns the y below it. */
    protected float connection(Kit k, float y, Runnable open) {
        Friend.Snapshot s = SocialClient.snapshot();
        boolean ready = SocialClient.core() != null;
        boolean bare = ready && SocialClient.core().prefs().relay.isBlank();
        float x = 16, w = k.w - 32, h = bare ? 64 + k.wrap(BARE, w - 76, 13.5f, Kit.R).size() * 18.4f : 50;
        boolean down = k.tap("connection", x, y, w, h, () -> {
            dev.aqua.client.gui.UiSounds.click(1.2f);
            open.run();
        });
        k.group(x, y, w, h);
        k.glowRow("connection", down, x, y, w, h);
        int c = switch (s.state()) {
            case ONLINE -> Kit.GREEN;
            case CONNECTING -> Kit.ORANGE;
            case ERROR -> Kit.RED;
            default -> Kit.GREY;
        };
        if (bare) {
            R2D.roundGradientV(k.ctx, x + 14, y + 16, 34, 34, 10, 0xFF4DB2FF, 0xFF1668E8);
            k.icon(Icon.GLOBE, x + 31, y + 33, 20, 0xFFFFFFFF);
            k.text("Connect to a relay", x + 60, y + 24, 16.5f, Kit.S, k.text);
            k.paragraph(BARE, x + 60, y + 37, w - 76, 13.5f, Kit.R, k.text2, false);
            k.text("Set up", x + 60, y + h - 15, 14.5f, Kit.S, k.accent);
        } else {
            float pulse = s.state() == Friend.State.CONNECTING ? 0.55f + 0.45f * (float) Math.sin(System.currentTimeMillis() / 220.0) : 1;
            R2D.circle(k.ctx, x + 22, y + h / 2, 8, Colors.withAlpha(c, 0.22f * pulse));
            R2D.circle(k.ctx, x + 22, y + h / 2, 4.5f, Colors.withAlpha(c, pulse));
            k.fit(s.text(), x + 40, y + h / 2, w - 70, 14.5f, Kit.M, k.text);
            k.icon(Icon.CHEVRON_RIGHT, x + w - 18, y + h / 2, 13, k.text3);
        }
        return y + h + 14;
    }

    private static final String BARE = "Calls, messages and friends need a relay: a small server that passes sealed envelopes on. Aqua has none of its own yet.";

    /** A friend's face with a dot when online. */
    public static void face(Kit k, Friend f, float cx, float cy, float r) {
        Faces.draw(k.ctx, f.uuid(), cx, cy, r, 1);
        if (f.online()) {
            float d = r * 0.7f;
            R2D.circle(k.ctx, cx + d, cy + d, r * 0.31f, k.bg);
            R2D.circle(k.ctx, cx + d, cy + d, r * 0.21f, Kit.GREEN);
        }
    }

    /** A name, with a tick if Mojang confirmed it; returns the x after it. */
    public static float name(Kit k, Friend f, float x, float cy, float max, float size, dev.aqua.client.render.font.AquaFont.Weight wt) {
        float tick = f.verified() ? size + 4 : 0;
        String n = dev.aqua.client.render.font.AquaFont.ellipsize(f.name(), max - tick, size, wt);
        k.text(n, x, cy, size, wt, k.text);
        x += Kit.width(n, size, wt);
        if (f.verified()) {
            tick(k, x + 4 + size * 0.42f, cy, size * 0.42f);
        }
        return x + tick;
    }

    public static void tick(Kit k, float cx, float cy, float r) {
        R2D.circle(k.ctx, cx, cy, r, Kit.BLUE);
        k.icon(Icon.CHECK, cx, cy, r * 1.35f, 0xFFFFFFFF);
    }

    /** The middle of a named button in the app's coordinates, or null if it is not in view (for the in-game tests). */
    public float @Nullable [] find(String id) {
        if (covered()) {
            float[] o = over.area(id);
            return o == null ? null : new float[]{o[0] + o[2] / 2, o[1] + o[3] / 2};
        }
        float[] a = page() != null || wide() ? side.area(id) : null;
        float dx = a != null && wide() ? split : 0;
        if (a == null && (page() == null || wide())) {
            a = main.area(id);
        }
        return a == null ? null : new float[]{a[0] + a[2] / 2 + dx, a[1] + a[3] / 2};
    }

    // ------------------------------------------------------------------ input

    private Kit at(float x) {
        if (covered()) {
            return over;
        }
        if (wide()) {
            return x >= split ? side : main;
        }
        return page() != null ? side : main;
    }

    private float localX(float x) {
        return wide() && onSide && held != over ? x - split : x;
    }

    @Override
    public boolean mouseDown(float x, float y, int button) {
        if (button != 0) {
            return false;
        }
        Kit k = at(x);
        onSide = k == side;
        held = k;
        if (k != over) {
            (onSide ? main : side).focus(null);
        }
        return k.down(localX(x), y);
    }

    @Override
    public boolean mouseUp(float x, float y, int button) {
        return button == 0 && held.up(localX(x), y);
    }

    @Override
    public boolean mouseDrag(float x, float y, float dx, float dy) {
        return held.drag(localX(x), y);
    }

    @Override
    public boolean scroll(float x, float y, float dx, float dy) {
        Kit k = at(x);
        return k.wheel(wide() && k == side ? x - split : x, y, dy);
    }

    @Override
    public boolean key(KeyInput input) {
        return side.focused() != null ? side.key(input) : main.key(input);
    }

    @Override
    public boolean character(CharInput input) {
        if (!input.isValidChar()) {
            return false;
        }
        return side.typed(input.asString()) || main.typed(input.asString());
    }

    @Override
    public boolean back() {
        if (covered()) {
            // The call goes on in a corner of the screen.
            return over.back();
        }
        if (side.back() || main.back()) {
            return true;
        }
        Page p = page();
        if (p == null) {
            return false;
        }
        if (!p.back()) {
            if (wide() && pages.size() == 1) {
                return false;
            }
            pop();
        }
        return true;
    }

    @Override
    public void onPause() {
        main.focus(null);
        side.focus(null);
    }
}
