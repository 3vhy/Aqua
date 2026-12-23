package dev.aqua.client.spatial.vr.app;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont;
import dev.aqua.client.spatial.SpatialStore;
import dev.aqua.client.spatial.SpatialStyle;
import dev.aqua.client.spatial.vr.UiContent;
import dev.aqua.client.util.Problems;
import dev.aqua.client.web.WebEngine;
import dev.aqua.client.web.WebView;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.TestOnly;
import org.lwjgl.glfw.GLFW;

import java.net.URI;

/** A web page on a window: the browser, and the cinema (a large curved screen for videos). */
public final class WebContent extends UiContent {
    public static final String HOME = "https://www.google.com/", VIDEOS = "https://www.youtube.com/";
    private static final float BAR = 46;

    /** Where pages come from; the tests put a page of their own here. */
    public interface Source {
        boolean available();

        WebView open(String url, int w, int h, float scale);
    }

    private static final Source ENGINE = new Source() {
        @Override
        public boolean available() {
            return WebEngine.available();
        }

        @Override
        public WebView open(String url, int w, int h, float scale) {
            return WebEngine.open(url, w, h, scale, false);
        }
    };
    private static Source source = ENGINE;

    private final boolean cinema;
    private String start;
    @Nullable private WebView view;
    @Nullable private String problem;
    private long frame = -1;
    private boolean fresh;
    private int w = 880, h = 560;

    private boolean editing, all;
    private String text = "";
    private int caret;
    private boolean page;
    private int held = -1;
    private boolean hiddenBefore;

    public WebContent(String url, boolean cinema) {
        // Only web addresses are ever restored or opened.
        this.start = url != null && (url.startsWith("https://") || url.startsWith("http://")) ? url : cinema ? VIDEOS : HOME;
        this.cinema = cinema;
    }

    @TestOnly
    public static void source(@Nullable Source s) {
        source = s == null ? ENGINE : s;
    }

    @Override
    public String title() {
        String t = view == null ? "" : view.title();
        return t == null || t.isBlank() ? cinema ? "Cinema" : "Browser" : t;
    }

    @Override
    public Icon icon() {
        return cinema ? Icon.PLAY : Icon.GLOBE;
    }

    @Override
    public int[] size() {
        return cinema ? new int[]{960, 586} : new int[]{880, 580};
    }

    @Override
    public float metres() {
        return cinema ? 3.7f : 2.95f;
    }

    @Override
    public float radius() {
        return 18;
    }

    @Override
    public boolean keepsShape() {
        return cinema;
    }

    @Override
    public String saveKey() {
        String u = view == null ? start : view.url();
        return (cinema ? "cinema:" : "web:") + (u == null || u.isBlank() ? start : u);
    }

    @Override
    public float idleRate() {
        // Videos keep playing at full speed while you look elsewhere.
        return fresh ? 30 : 4;
    }

    // ------------------------------------------------------------------ page

    private void open() {
        problem = null;
        if (!source.available()) {
            problem = WebEngine.unavailableReason();
            return;
        }
        try {
            view = source.open(start, w, h - (int) BAR, 1.5f);
        } catch (RuntimeException e) {
            view = null;
            problem = e.getMessage() == null ? "The page could not be opened" : e.getMessage();
        }
    }

    @Override
    public void resized(int nw, int nh) {
        w = nw;
        h = nh;
        if (view != null) {
            view.resize(w, h - (int) BAR, 1.5f);
        } else if (problem == null) {
            open();
        }
    }

    @Override
    public void tick() {
        if (view != null) {
            boolean hidden = !window.visible() || window.minimised() || window.stowed();
            if (hidden != hiddenBefore) {
                hiddenBefore = hidden;
                view.setVisible(!hidden);
            }
            fresh = view.frame() != frame;
            frame = view.frame();
        }
    }

    @Override
    public void closed() {
        if (view != null) {
            try {
                view.close();
            } catch (RuntimeException e) {
                Problems.report("A web page could not close cleanly", e);
            }
            view = null;
        }
    }

    private void go(String where) {
        start = where;
        if (view != null) {
            view.navigate(where);
        } else {
            open();
        }
        SpatialStore.markDirty();
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void draw(DrawContext ctx, float w, float h, float delta) {
        float cy = BAR / 2;
        round(ctx, "back", Icon.CHEVRON_LEFT, 28, cy, 14, false, () -> with(WebView::back));
        round(ctx, "next", Icon.CHEVRON_RIGHT, 62, cy, 14, false, () -> with(WebView::forward));
        round(ctx, "again", Icon.RESET, 96, cy, 14, false, () -> {
            if (view == null) {
                open();
            } else {
                view.reload();
            }
        });
        float ax = 122, aw = w - ax - 56;
        round(ctx, "home", cinema ? Icon.PLAY : Icon.SEARCH, w - 28, cy, 14, false, () -> go(cinema ? VIDEOS : HOME));
        float v = zone("address", ax, 8, aw, BAR - 16, this::edit);
        R2D.round(ctx, ax, 8, aw, BAR - 16, 15, Colors.withAlpha(0x000000, 0.26f + (editing ? 0.12f : 0.05f * v)));
        if (editing) {
            R2D.outline(ctx, ax, 8, aw, BAR - 16, 15, 1.4f, SpatialStyle.accent());
        }
        R2D.pushClip(ctx, ax + 10, 8, aw - 20, BAR - 16);
        if (editing) {
            float cw = R2D.width(text.substring(0, caret), 12, REGULAR), off = Math.max(0, cw - (aw - 34));
            if (all && !text.isEmpty()) {
                R2D.round(ctx, ax + 13 - off, 14, R2D.width(text, 12, REGULAR) + 4, BAR - 28, 4, Colors.withAlpha(SpatialStyle.accent(), 0.6f));
            }
            if (text.isEmpty()) {
                R2D.textMid(ctx, "Search or type an address", ax + 15, cy, 12, REGULAR, FAINT);
            }
            R2D.textMid(ctx, text, ax + 15 - off, cy, 12, REGULAR, INK);
            if (System.currentTimeMillis() / 500 % 2 == 0) {
                R2D.rect(ctx, ax + 15 + cw - off, cy - 7, 1, 14, INK);
            }
        } else {
            String u = view == null ? start : view.url();
            String host = pretty(u);
            R2D.textCentered(ctx, AquaFont.ellipsize(host, aw - 40, 12, MEDIUM), ax + aw / 2, cy, 12, MEDIUM, SOFT);
        }
        R2D.popClip(ctx);
        float ph = h - BAR;
        String error = problem != null ? problem : view == null ? null : view.error();
        if (view == null || error != null) {
            String why = error == null ? "The page is not open." : error;
            empty(ctx, Icon.GLOBE, "This page cannot be shown", why, w / 2, BAR + ph / 2 - 24);
            float by = BAR + ph / 2 + 58;
            button(ctx, "retry", Icon.RESET, "Try again", w / 2 - 176, by, 130, 34, false, () -> {
                if (view == null) {
                    open();
                } else {
                    view.reload();
                }
            });
            button(ctx, "outside", Icon.EXPORT, "Open in my own browser", w / 2 - 36, by, 212, 34, true, this::outside);
            return;
        }
        if (view.texture() == null) {
            R2D.rect(ctx, 0, BAR, w, ph, 0xFFF4F5F7);
            R2D.textCentered(ctx, "Loading", w / 2, BAR + ph / 2, 13, MEDIUM, 0xFF7B8490);
        } else {
            R2D.rect(ctx, 0, BAR, w, ph, cinema ? 0xFF000000 : 0xFFFFFFFF);
            R2D.textureRegion(ctx, view.texture(), 0, BAR, w, ph, 0, 0, 1, 1, 0xFFFFFFFF);
            dev.aqua.client.web.WebRescue.draw(ctx, view, 0, BAR, w, ph, 1);
        }
        if (view.loading()) {
            float t = (System.currentTimeMillis() % 1400) / 1400f;
            R2D.round(ctx, t * (w + 200) - 200, BAR - 1, 200, 2.5f, 1.2f, SpatialStyle.accent());
        }
        if (mx >= 0 && my >= BAR && held < 0) {
            view.mouseMove(mx, my - BAR);
        }
    }

    private static String pretty(@Nullable String url) {
        if (url == null) {
            return "";
        }
        return url.replaceFirst("^https?://(www\\.)?", "").replaceFirst("/$", "");
    }

    private void with(java.util.function.Consumer<WebView> c) {
        if (view != null) {
            c.accept(view);
        }
    }

    private void outside() {
        String u = view == null || view.url() == null ? start : view.url();
        if (u.startsWith("https://") || u.startsWith("http://")) {
            Util.getOperatingSystem().open(URI.create(u));
        }
    }

    // ------------------------------------------------------------------ input

    private void edit() {
        editing = true;
        page = false;
        all = true;
        String u = view == null ? start : view.url();
        text = u == null ? "" : u;
        caret = text.length();
    }

    private boolean onPage(float y) {
        return view != null && view.error() == null && y >= BAR;
    }

    @Override
    public void mouseDown(float x, float y, int button, int modifiers, boolean doubled) {
        if (onPage(y)) {
            editing = false;
            // The page may have a text field here; keys go to it until Escape. Films keep the keyboard free.
            page = !cinema && button == 0;
            held = button;
            view.mouseDown(x, y - BAR, button);
            return;
        }
        page = false;
        super.mouseDown(x, y, button, modifiers, doubled);
    }

    @Override
    protected void clickedElsewhere(float x, float y) {
        editing = false;
    }

    @Override
    public void mouseDrag(float x, float y, float dx, float dy, int button) {
        if (held >= 0) {
            with(v -> v.mouseMove(x, y - BAR));
        } else {
            super.mouseDrag(x, y, dx, dy, button);
        }
    }

    @Override
    public void mouseUp(float x, float y, int button) {
        if (held >= 0) {
            held = -1;
            with(v -> v.mouseUp(x, y - BAR, button));
        } else {
            super.mouseUp(x, y, button);
        }
    }

    @Override
    public void scroll(float x, float y, double horizontal, double vertical) {
        if (onPage(y)) {
            view.scroll(x, y - BAR, -horizontal * 90, -vertical * 90);
        }
    }

    @Override
    public boolean typable() {
        return true;
    }

    @Override
    public boolean wantsKeyboard() {
        return editing || page;
    }

    @Override
    public void releaseKeyboard() {
        editing = false;
        page = false;
    }

    @Override
    public void character(CharInput in) {
        if (!in.isValidChar()) {
            return;
        }
        if (editing) {
            insert(in.asString());
        } else {
            with(v -> v.type(in.asString()));
        }
    }

    private void insert(String s) {
        if (all) {
            text = "";
            caret = 0;
            all = false;
        }
        s = s.replaceAll("[\\r\\n\\t]", " ");
        if (text.length() + s.length() <= 2000) {
            text = text.substring(0, caret) + s + text.substring(caret);
            caret += s.length();
        }
    }

    @Override
    public void key(KeyInput in, boolean repeat) {
        if (!editing) {
            with(v -> v.key(in.key(), in.modifiers(), true));
            return;
        }
        boolean ctrl = (in.modifiers() & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0;
        var clipboard = MinecraftClient.getInstance().keyboard;
        switch (in.key()) {
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                editing = false;
                if (!text.isBlank()) {
                    go(text.strip());
                }
            }
            case GLFW.GLFW_KEY_BACKSPACE -> {
                if (all) {
                    insert("");
                } else if (caret > 0) {
                    int n = text.offsetByCodePoints(caret, -1);
                    text = text.substring(0, n) + text.substring(caret);
                    caret = n;
                }
            }
            case GLFW.GLFW_KEY_DELETE -> {
                if (all) {
                    insert("");
                } else if (caret < text.length()) {
                    text = text.substring(0, caret) + text.substring(text.offsetByCodePoints(caret, 1));
                }
            }
            case GLFW.GLFW_KEY_LEFT -> {
                caret = all ? 0 : caret > 0 ? text.offsetByCodePoints(caret, -1) : 0;
                all = false;
            }
            case GLFW.GLFW_KEY_RIGHT -> {
                caret = all || caret >= text.length() ? text.length() : text.offsetByCodePoints(caret, 1);
                all = false;
            }
            case GLFW.GLFW_KEY_HOME -> {
                caret = 0;
                all = false;
            }
            case GLFW.GLFW_KEY_END -> {
                caret = text.length();
                all = false;
            }
            case GLFW.GLFW_KEY_A -> all |= ctrl;
            case GLFW.GLFW_KEY_C -> {
                if (ctrl && all) {
                    clipboard.setClipboard(text);
                }
            }
            case GLFW.GLFW_KEY_V -> {
                if (ctrl) {
                    insert(clipboard.getClipboard());
                }
            }
            default -> {}
        }
    }

    @Override
    public void keyUp(KeyInput in) {
        if (page) {
            with(v -> v.key(in.key(), in.modifiers(), false));
        }
    }
}
