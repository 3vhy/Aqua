package dev.aqua.client.phone.web;

import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.phone.ui.RoundTex;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.util.Problems;
import dev.aqua.client.web.WebView;
import net.minecraft.client.input.KeyInput;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.net.URI;

/** One web page inside the phone: opens when first shown, follows the phone's size and turns finger movements into scrolling. */
public final class WebPane {
    private static final String NEXT = "(function(d){var w=innerWidth,h=innerHeight,e=document.elementFromPoint(w/2,h/2);"
            + "while(e&&e!==document.documentElement&&e!==document.body){var o=getComputedStyle(e).overflowY;"
            + "if(e.scrollHeight>e.clientHeight+40&&e.clientHeight>h*0.5&&(o==='auto'||o==='scroll')){"
            + "e.scrollBy({top:d*e.clientHeight,behavior:'smooth'});return;}e=e.parentElement;}"
            + "scrollBy({top:d*h*0.85,behavior:'smooth'});})(%d)";

    private final boolean mobile;
    /** Pages that are dragged themselves (maps): pass the finger on as it is. */
    private final boolean rawDrag;
    private String url;
    @Nullable private WebView view;
    private String failure = "";
    private long failedAt;
    private boolean active, muted;
    private int sentW, sentH, wantW, wantH;
    private float sentScale;
    private long sizeAt;
    private float x, y, w, h;

    // finger
    private boolean pressed, sentDown, scrolling;
    private float downX, downY, lastX, lastY, fling;
    private long downAt;
    private float hoverX = -1, hoverY = -1;

    public WebPane(String url, boolean mobile, boolean rawDrag) {
        this.url = url;
        this.mobile = mobile;
        this.rawDrag = rawDrag;
    }

    public String url() {
        String u = view == null ? null : view.url();
        return u == null || u.isEmpty() || u.equals("about:blank") ? url : u;
    }

    public String title() {
        String t = view == null ? null : view.title();
        return t == null || t.isBlank() ? PhoneWeb.host(url()) : t;
    }

    public boolean loading() {
        return view != null && view.loading();
    }

    public boolean live() {
        return view != null;
    }

    @Nullable
    public WebView view() {
        return view;
    }

    public void navigate(String address) {
        url = PhoneWeb.address(address);
        failure = "";
        if (view != null) {
            guard(() -> view.navigate(url));
        }
    }

    public void back() {
        guard(() -> view.back());
    }

    public void forward() {
        guard(() -> view.forward());
    }

    public void reload() {
        failure = "";
        failedAt = 0;
        guard(() -> view.reload());
    }

    public boolean muted() {
        return muted;
    }

    public void mute(boolean on) {
        muted = on;
        if (view != null && active) {
            guard(() -> view.setMuted(on));
        }
    }

    /** Shown pages play and draw; hidden ones are silent and rest. */
    public void show(boolean on) {
        if (active == on) {
            return;
        }
        active = on;
        if (view != null) {
            guard(() -> {
                view.setVisible(on);
                view.setMuted(!on || muted);
            });
        }
        pressed = scrolling = sentDown = false;
        fling = 0;
    }

    public void next(int dir) {
        guard(() -> view.run(String.format(java.util.Locale.ROOT, NEXT, dir)));
    }

    public void close() {
        WebView v = view;
        view = null;
        active = false;
        sentW = 0;
        if (v != null) {
            url = v.url() == null || v.url().isEmpty() || v.url().equals("about:blank") ? url : v.url();
            try {
                v.close();
            } catch (Exception e) {
                Problems.report("A web page did not close cleanly", e);
            }
        }
    }

    private void guard(Runnable r) {
        if (view == null) {
            return;
        }
        try {
            r.run();
        } catch (Throwable t) {
            fail(t);
        }
    }

    private void fail(Throwable t) {
        failure = t.getMessage() == null ? "The page stopped working" : t.getMessage();
        failedAt = System.currentTimeMillis();
        close();
    }

    private void ensure() {
        PhoneWeb e = PhoneWeb.get();
        float scale = Math.max(0.75f, Math.min(3, PhoneOs.get().density()));
        int cw = Math.max(200, Math.round(w)), ch = Math.max(120, Math.round(h));
        if (view == null) {
            if (!e.available() || !failure.isEmpty()) {
                return;
            }
            try {
                view = e.open(url, cw, ch, scale, mobile);
                sentW = wantW = cw;
                sentH = wantH = ch;
                sentScale = scale;
                active = true;
                view.setVisible(true);
                view.setMuted(muted);
            } catch (Throwable t) {
                failure = t.getMessage() == null ? "The browser did not start" : t.getMessage();
                failedAt = System.currentTimeMillis();
            }
            return;
        }
        show(true);
        if (cw != wantW || ch != wantH) {
            wantW = cw;
            wantH = ch;
            sizeAt = System.currentTimeMillis();
        }
        // While the phone unfolds the size changes every frame; tell the page once it rests.
        if ((wantW != sentW || wantH != sentH || Math.abs(scale - sentScale) > 0.01f) && System.currentTimeMillis() - sizeAt > 180) {
            sentW = wantW;
            sentH = wantH;
            sentScale = scale;
            guard(() -> view.resize(sentW, sentH, sentScale));
        }
    }

    /** Draws the page (or why there is none) and moves it along. Buttons go through {@code u}. */
    public void draw(Ui u, String id, float px, float py, float pw, float ph) {
        x = px;
        y = py;
        w = pw;
        h = ph;
        ensure();
        if (view == null) {
            if (!PhoneWeb.get().available()) {
                unavailable(u, id);
            } else {
                problem(u, id, failure);
            }
            return;
        }
        String err = view.error();
        if (err != null && !err.isEmpty()) {
            problem(u, id, err);
            return;
        }
        if (view.texture() != null) {
            // Until the page has the new size, keep its shape and show the part that fits.
            float k = Math.max(w / view.width(), h / view.height());
            float uw = w / (view.width() * k), uh = h / (view.height() * k);
            RoundTex.region(u.ctx, view.texture(), false, x, y, w, h, 0, 0, 0, uw, uh, 1, 0xFFFFFF);
        } else {
            R2D.rect(u.ctx, x, y, w, h, u.bg);
            spinner(u, x + w / 2, y + h / 2, 15, u.text2);
        }
        move(u);
    }

    public static void spinner(Ui u, float cx, float cy, float r, int color) {
        int at = (int) (System.currentTimeMillis() / 90 % 10);
        for (int i = 0; i < 10; i++) {
            double a = Math.PI * 2 * i / 10;
            float f = ((i - at + 10) % 10) / 10f;
            R2D.circle(u.ctx, cx + (float) Math.sin(a) * r, cy - (float) Math.cos(a) * r, r * 0.17f, Colors.fade(color, 0.15f + 0.85f * f));
        }
    }

    private void move(Ui u) {
        float ax = u.mx - x, ay = u.my - y;
        if (pressed && !sentDown && !scrolling && System.currentTimeMillis() - downAt > 380) {
            sentDown = true;
            guard(() -> view.mouseDown(downX, downY, 0)); // a long press
        }
        if (!pressed && u.mx >= 0 && ax >= 0 && ay >= 0 && ax < w && ay < h && (Math.abs(ax - hoverX) > 0.5f || Math.abs(ay - hoverY) > 0.5f)) {
            hoverX = ax;
            hoverY = ay;
            guard(() -> view.mouseMove(ax, ay));
        }
        if (Math.abs(fling) > 20 && !pressed) {
            float d = fling * u.dt;
            fling *= (float) Math.exp(-u.dt * 3.4f);
            guard(() -> view.scroll(lastX, lastY, 0, d));
        }
    }

    private void unavailable(Ui u, String id) {
        R2D.rect(u.ctx, x, y, w, h, u.grouped);
        float cy = y + h / 2 - 70;
        u.icon(Icon.GLOBE, x + w / 2, cy - 50, 54, u.text3);
        u.center("Web pages need a browser", x + w / 2, cy + 8, 20, Ui.S, u.text);
        float th = u.paragraph(PhoneWeb.get().reason(), x + 34, cy + 28, w - 68, 14.5f, Ui.R, u.text2, true);
        u.button(id + "outside", "Open in your normal browser", Icon.EXPORT, x + (w - Math.min(300, w - 48)) / 2, cy + 50 + th, Math.min(300, w - 48), 46, u.accent, 0xFFFFFFFF,
                () -> outside(url()));
        u.button(id + "again", "Try again", Icon.RESET, x + (w - Math.min(300, w - 48)) / 2, cy + 106 + th, Math.min(300, w - 48), 46, u.fill, u.text, () -> failure = "");
    }

    private void problem(Ui u, String id, String why) {
        R2D.rect(u.ctx, x, y, w, h, u.grouped);
        float cy = y + h / 2 - 60;
        u.icon(Icon.CLOUD, x + w / 2, cy - 46, 52, u.text3);
        u.center("This page cannot be shown", x + w / 2, cy + 8, 20, Ui.S, u.text);
        float th = u.paragraph(why, x + 34, cy + 28, w - 68, 14.5f, Ui.R, u.text2, true);
        if (System.currentTimeMillis() - failedAt > 400) {
            u.button(id + "again", "Try again", Icon.RESET, x + (w - 200) / 2, cy + 50 + th, 200, 46, u.accent, 0xFFFFFFFF, this::reload);
        }
    }

    /** Opens the page in the computer's own browser. */
    public static void outside(String url) {
        try {
            URI u = URI.create(url);
            if ("https".equals(u.getScheme()) || "http".equals(u.getScheme())) {
                Util.getOperatingSystem().open(u);
            }
        } catch (IllegalArgumentException ignored) {
            // Not an address: nothing to open.
        }
    }

    // ------------------------------------------------------------------ input

    public boolean has(float px, float py) {
        return view != null && px >= x && py >= y && px < x + w && py < y + h;
    }

    public void down(float px, float py, int button) {
        if (view == null) {
            return;
        }
        fling = 0;
        downX = lastX = px - x;
        downY = lastY = py - y;
        downAt = System.currentTimeMillis();
        if (button != 0) {
            guard(() -> {
                view.mouseMove(downX, downY);
                view.mouseDown(downX, downY, button);
            });
            return;
        }
        pressed = true;
        scrolling = false;
        sentDown = rawDrag || !mobile;
        guard(() -> {
            view.mouseMove(downX, downY);
            if (sentDown) {
                view.mouseDown(downX, downY, 0);
            }
        });
    }

    public void drag(float px, float py) {
        if (!pressed || view == null) {
            return;
        }
        float ax = px - x, ay = py - y, dy = ay - lastY, dx = ax - lastX;
        if (!sentDown && !scrolling && Math.hypot(ax - downX, ay - downY) > 7) {
            if (Math.abs(ay - downY) >= Math.abs(ax - downX)) {
                scrolling = true;
            } else {
                sentDown = true;
                guard(() -> view.mouseDown(downX, downY, 0));
            }
        }
        lastX = ax;
        lastY = ay;
        if (scrolling) {
            fling = fling * 0.6f - dy / Math.max(0.008f, dev.aqua.client.render.Anim.delta()) * 0.4f;
            guard(() -> view.scroll(ax, ay, 0, -dy));
        } else if (sentDown && (dx != 0 || dy != 0)) {
            guard(() -> view.mouseMove(ax, ay));
        }
    }

    public void up(float px, float py, int button) {
        if (view == null) {
            return;
        }
        float ax = px - x, ay = py - y;
        if (button != 0) {
            guard(() -> view.mouseUp(ax, ay, button));
            return;
        }
        if (!pressed) {
            return;
        }
        pressed = false;
        if (scrolling) {
            scrolling = false;
            fling = Math.max(-4000, Math.min(4000, fling));
            return;
        }
        boolean was = sentDown;
        guard(() -> {
            if (!was) {
                view.mouseDown(ax, ay, 0);
            }
            view.mouseUp(ax, ay, 0);
        });
        sentDown = false;
    }

    public void scroll(float px, float py, float dx, float dy) {
        fling = 0;
        guard(() -> view.scroll(px - x, py - y, dx, dy));
    }

    public void type(String s) {
        guard(() -> view.type(s));
    }

    /** Keys that are not text (and shortcuts such as Ctrl+V) go to the page. */
    public boolean key(KeyInput in) {
        if (view == null) {
            return false;
        }
        int k = in.key();
        boolean special = k >= GLFW.GLFW_KEY_ENTER && k <= GLFW.GLFW_KEY_END && k != GLFW.GLFW_KEY_ESCAPE || k == GLFW.GLFW_KEY_KP_ENTER;
        boolean ctrl = (in.modifiers() & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0;
        if (ctrl && k == GLFW.GLFW_KEY_V) {
            String clip = net.minecraft.client.MinecraftClient.getInstance().keyboard.getClipboard();
            if (clip != null && !clip.isEmpty()) {
                type(clip.length() > 4000 ? clip.substring(0, 4000) : clip);
            }
            return true;
        }
        if (!special && !ctrl) {
            return true; // text arrives through type()
        }
        guard(() -> {
            view.key(k, in.modifiers(), true);
            view.key(k, in.modifiers(), false);
        });
        return true;
    }
}
