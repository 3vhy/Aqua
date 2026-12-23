package dev.aqua.client.phone.os;

import dev.aqua.client.Aqua;
import dev.aqua.client.design.Motion;
import dev.aqua.client.design.Spring;
import dev.aqua.client.phone.PhoneApp;
import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.phone.PhoneModule;
import dev.aqua.client.phone.PhoneNotifications;
import dev.aqua.client.phone.device.PhoneModel;
import dev.aqua.client.phone.ui.RoundTex;
import dev.aqua.client.phone.ui.Ui;
import dev.aqua.client.render.Anim;
import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.surface.GuiSurface;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The phone's system: lock screen, home screen, running apps and everything drawn over them. It draws
 * itself into one {@link GuiSurface}, which the hand, the full view and the player model show.
 */
public final class PhoneOs {
    private static final PhoneOs INSTANCE = new PhoneOs();
    private static final int SNAPSHOTS = 5;

    /** Which overlay covers the screen. */
    enum Panel { NONE, CONTROLS, NOTIFICATIONS, SWITCHER, SEARCH }

    final Ui ui = new Ui();
    private final GuiSurface screen = new GuiSurface("phone", 402, 858, 1);
    private final LinkedHashMap<String, GuiSurface> snapshots = new LinkedHashMap<>(8, 0.75f, true);
    private int surfaces;
    final HomeView home = new HomeView(this);
    private final LockView lockView = new LockView(this);
    private final ControlView controls = new ControlView(this);
    private final SwitcherView switcher = new SwitcherView(this);
    private final StatusView status = new StatusView(this);

    // layout
    private float w = 402, h = 858, density = 1;
    private boolean inner;
    private boolean sideways;
    private boolean wantSideways;

    // state
    @Nullable private PhoneApp app;
    /** The app being shown while it opens or closes. */
    @Nullable private PhoneApp shown;
    final Spring openness = new Spring(new Motion(0.40f, 0.92f));
    private float[] from = {0, 0, 60, 60};
    final List<String> recents = new ArrayList<>();
    Panel panel = Panel.NONE;
    final Spring panelIn = new Spring(new Motion(0.34f, 0.95f));
    Panel panelShown = Panel.NONE;
    boolean locked = true;
    final Spring lockIn = new Spring(1, new Motion(0.42f, 0.95f));
    private final Anim power = new Anim(260);
    private long putAway;
    private boolean visible, wasVisible;
    float dt = 0.016f;

    // pointer
    private float mx = -1, my = -1;
    private float lastX, lastY;
    private boolean down, toApp;
    private float finger = 0;
    private float fingerX = 200, fingerY = 430;
    private int fullViewFrame = -10;
    private float dragUp, dragSide;
    private boolean homeDrag;
    private long homeDragAt;
    boolean quiet;

    // banner
    @Nullable PhoneNotifications.Entry banner;
    long bannerAt;

    private PhoneOs() {}

    public static PhoneOs get() {
        return INSTANCE;
    }

    // ------------------------------------------------------------------ geometry

    public float density() {
        return density;
    }

    public float width() {
        return w;
    }

    public float height() {
        return h;
    }

    public boolean dark() {
        PhoneModule m = PhoneModule.get();
        return m == null || m.dark();
    }

    public float insetTop() {
        return sideways ? 22 : inner ? 40 : h < 700 ? 50 : 56;
    }

    public float insetBottom() {
        return sideways ? 18 : 26;
    }

    /** Whether the big inner screen of the Duo is in use. */
    public boolean inner() {
        return inner;
    }

    public boolean sideways() {
        return sideways;
    }

    public void turn(boolean side) {
        wantSideways = side;
    }

    public boolean canTurn() {
        return !inner && app != null && app.landscape();
    }

    public Identifier texture() {
        return screen.texture();
    }

    public boolean ready() {
        return screen.ready();
    }

    public float brightness() {
        return power.get();
    }

    /** Framebuffer pixels per millimetre of phone in the full view. */
    public static float pixelsPerMm(PhoneModel m, boolean open, boolean side) {
        var win = MinecraftClient.getInstance().getWindow();
        return fit(m, open, side, Math.max(320, win.getFramebufferWidth()), Math.max(240, win.getFramebufferHeight()));
    }

    static float fit(PhoneModel m, boolean open, boolean side, float fw, float fh) {
        if (side) {
            return Math.min(fw * 0.86f / m.height, fh * 0.84f / m.deviceWidth(open));
        }
        return Math.min(fh * (m.folds() ? 0.80f : 0.93f) / m.height, fw * 0.84f / m.deviceWidth(open));
    }

    private void layout() {
        PhoneModule m = PhoneModule.get();
        PhoneModel model = m.model.get();
        sideways = wantSideways && canTurn();
        float k = pixelsPerMm(model, model.folds(), sideways);
        float points = model.pointsPerMm();
        float d = k / points;
        // Small windows get larger text instead of tiny letters.
        float zoom = Math.max(1, Math.min(1.25f, 0.82f / d * (sideways ? 1.2f : 1))) * (m.largeText.on() ? 1.12f : 1);
        points /= zoom;
        density = Math.max(0.4f, k / points);
        inner = PhoneState.innerPicture();
        w = model.screenW(inner) * points;
        h = model.screenH() * points;
        if (sideways) {
            float t = w;
            w = h;
            h = t;
        }
        int pw = Math.round(w * density), ph = Math.round(h * density);
        if (screen.width() != pw || screen.height() != ph) {
            screen.resize(pw, ph, 1);
        }
    }

    // ------------------------------------------------------------------ frame

    /** The full view is on screen this frame, with the pointer at (x, y) in points or off the screen. */
    void fullView(float x, float y) {
        fullViewFrame = (int) Anim.frameId();
        mx = x;
        my = y;
    }

    /** True while the phone is open in front of you (not just in the hand). */
    public boolean inUse() {
        return inFullView();
    }

    boolean inFullView() {
        return Anim.frameId() - fullViewFrame <= 2;
    }

    /** Runs before the world is drawn. */
    void frame() {
        PhoneModule m = PhoneModule.get();
        if (m == null) {
            return;
        }
        dt = Math.max(0.001f, Anim.delta());
        PhoneState.frame(m);
        visible = PhoneState.visible();
        boolean active = m.isEnabled() && (m.isOut() || inFullView());
        power.target(active ? 1 : 0);
        if (active != wasVisible) {
            wasVisible = active;
            if (active) {
                if (shown != null) {
                    call(shown, shown::onOpen);
                }
            } else {
                putAway = System.currentTimeMillis();
                up(lastX, lastY, 0);
                panel = Panel.NONE;
                if (shown != null && !(m.keepPlaying.on() && m.isEnabled())) {
                    call(shown, shown::onPause);
                }
                PhoneData.save(false);
            }
        }
        if (!visible) {
            finger = 0;
            return;
        }
        trackTouchKey(m.touching());
        if (m.touching()) {
            finger = Math.min(1, finger + dt * 8);
            mx = fingerX;
            my = fingerY;
        } else {
            finger = Math.max(0, finger - dt * 5);
            if (!inFullView()) {
                mx = my = -1;
                if (down) {
                    up(lastX, lastY, 0);
                }
            }
        }
        layout();
        PhonePreview.frame(dt);
        if (down && (mx != lastX || my != lastY)) {
            drag(mx, my);
        }
        float o = openness.target(app != null && !homeDrag ? 1 : homeDrag ? openness.peek() : 0).get();
        if (app == null && o < 0.004f && shown != null) {
            shown = null;
        }
        if (shown != null) {
            GuiSurface s = surface(shown.id());
            PhoneApp a = shown;
            s.draw(ctx -> {
                ctx.getMatrices().pushMatrix();
                ctx.getMatrices().scale(density, density);
                drawApp(ctx, a);
                ctx.getMatrices().popMatrix();
            });
        }
        screen.draw(ctx -> {
            ctx.getMatrices().pushMatrix();
            ctx.getMatrices().scale(density, density);
            draw(ctx);
            ctx.getMatrices().popMatrix();
        });
        if (inFullView()) {
            PhoneScreen.drawStage();
        }
    }

    private GuiSurface surface(String id) {
        int pw = Math.round(w * density), ph = Math.round(h * density);
        GuiSurface s = snapshots.get(id);
        if (s == null) {
            if (snapshots.size() >= SNAPSHOTS) {
                // Reuse the texture of the app that was used longest ago.
                String oldest = snapshots.keySet().iterator().next();
                s = snapshots.remove(oldest);
            } else {
                s = new GuiSurface("phone_app_" + surfaces++, pw, ph, 1);
            }
            snapshots.put(id, s);
        }
        if (s.width() != pw || s.height() != ph) {
            s.resize(pw, ph, 1);
        }
        return s;
    }

    @Nullable
    GuiSurface snapshot(String id) {
        GuiSurface s = snapshots.get(id);
        return s != null && s.ready() ? s : null;
    }

    private void drawApp(DrawContext ctx, PhoneApp a) {
        boolean live = panel == Panel.NONE && !locked;
        float px = live ? mx : -1, py = live ? my : -1;
        try {
            if (a.fullScreen()) {
                R2D.rect(ctx, 0, 0, w, h, a.background());
                a.render(ctx, w, h, px, py, dt);
            } else {
                float t = insetTop(), b = insetBottom();
                R2D.rect(ctx, 0, 0, w, h, a.background());
                ctx.getMatrices().pushMatrix();
                ctx.getMatrices().translate(0, t);
                ctx.enableScissor(0, 0, (int) Math.ceil(w), (int) Math.ceil(h - t - b));
                a.render(ctx, w, h - t - b, px, py < 0 ? -1 : py - t, dt);
                ctx.disableScissor();
                ctx.getMatrices().popMatrix();
            }
        } catch (Throwable t) {
            Problems.report("Phone app " + a.id() + " failed and was closed", t);
            MinecraftClient.getInstance().execute(() -> close(a.id()));
        }
    }

    private void draw(DrawContext ctx) {
        PhoneModule m = PhoneModule.get();
        ui.begin(ctx, w, h, mx, my, dt);
        float o = openness.get01Raw();
        float lock = lockIn.target(locked ? 1 : 0).get();
        String wall = m.wallpaper.get();
        if (o < 0.999f || lock > 0.01f) {
            Wallpapers.draw(ctx, wall, w, h, 1 + 0.06f * o + 0.03f * lock);
        }
        if (o < 0.999f && lock < 0.999f) {
            home.draw(ui, 1 - o, lock);
        }
        if (shown != null && lock < 0.999f) {
            drawFront(ctx, o, lock);
        }
        // Home bar gesture area lies over the app.
        if (lock < 0.5f) {
            drawHomeBar(ctx, o);
        }
        if (panel != Panel.NONE) {
            panelShown = panel;
        }
        float p = panelIn.target(panel != Panel.NONE ? 1 : 0).get();
        if (p > 0.004f) {
            switch (panelShown) {
                case CONTROLS -> controls.draw(ui, Math.min(1, p));
                case NOTIFICATIONS -> lockView.drawNotifications(ui, Math.min(1, p));
                case SWITCHER -> switcher.draw(ui, Math.min(1, p));
                case SEARCH -> home.drawSearch(ui, Math.min(1, p));
                default -> {
                }
            }
        } else {
            panelShown = Panel.NONE;
        }
        if (lock > 0.004f) {
            lockView.draw(ui, lock);
        }
        status.draw(ui, o, lock, p);
        if (finger > 0.01f) {
            float r = down ? 15 : 18;
            R2D.circle(ctx, fingerX, fingerY, r, Colors.withAlpha(0xFFFFFF, 0.30f * finger));
            R2D.ring(ctx, fingerX, fingerY, r, 1.8f, Colors.withAlpha(0xFFFFFF, 0.85f * finger));
            R2D.ring(ctx, fingerX, fingerY, r + 1.4f, 1.2f, Colors.withAlpha(0x000000, 0.35f * finger));
        }
        ui.end();
    }

    /** The running app, between its icon (0) and the whole screen (1). */
    private void drawFront(DrawContext ctx, float o, float lock) {
        GuiSurface s = snapshot(shown.id());
        if (s == null) {
            return;
        }
        float corner = PhoneState.cornerPoints();
        float x = Anim.lerp(from[0], 0, o), y = Anim.lerp(from[1], 0, o), aw = Anim.lerp(from[2], w, o), ah = Anim.lerp(from[3], h, o);
        if (homeDrag || dragUp > 0 && app != null) {
            // The app follows the finger while it is pushed up.
            float k = Math.max(0.35f, 1 - dragUp / h * 1.1f);
            aw = w * k;
            ah = h * k;
            x = (w - aw) / 2 + dragSide * 0.6f;
            y = Math.max(20, h - ah - dragUp);
        }
        boolean whole = o > 0.999f && !homeDrag;
        float r = whole ? 0 : Anim.lerp(from[2] * 0.23f, corner, o);
        if (!whole) {
            R2D.shadow(ctx, x, y + 6, aw, ah, r, 26, Colors.withAlpha(0, 0.35f * Math.min(1, o * 2)));
        }
        // Show the part of the app that fits the shape, so nothing is squashed on the way.
        float part = Math.min(1, (ah / aw) / (h / w));
        float a = Math.min(1, o * 5) * (1 - lock);
        RoundTex.region(ctx, s.texture(), true, x, y, aw, ah, r, 0, 1, 1, 1 - part, a, 0xFFFFFF);
        if (o < 0.35f && !homeDrag) {
            shown.drawIcon(ctx, x, y, Math.min(aw, ah), Math.max(0, 1 - o * 4) * (1 - lock));
        }
        if (o > 0.6f && lock < 0.1f && panel == Panel.NONE) {
            ui.block("app", 0, 0, w, h, null);
        }
    }

    private void drawHomeBar(DrawContext ctx, float o) {
        boolean light = o > 0.5f && shown != null && shown.lightBackground();
        float bw = sideways ? 210 : Math.min(144, w * 0.36f), y = h - 11;
        int c = Colors.withAlpha(light ? 0x000000 : 0xFFFFFF, 0.9f * Math.min(1, o * 2));
        R2D.round(ctx, (w - bw) / 2, y, bw, 5, 2.5f, c);
        if (app != null) {
            ui.draggable("homebar", 0, h - 22, w, 22, (x, y2, ph) -> homeBar(x, y2, ph));
        }
    }

    private float barX, barY;

    private void homeBar(float x, float y, int phase) {
        switch (phase) {
            case Ui.Drag.DOWN -> {
                barX = x;
                barY = y;
                dragUp = dragSide = 0;
                homeDragAt = System.currentTimeMillis();
            }
            case Ui.Drag.MOVE -> {
                dragUp = Math.max(0, barY - y);
                dragSide = x - barX;
                homeDrag = dragUp > 6;
            }
            default -> {
                boolean slow = System.currentTimeMillis() - homeDragAt > 420;
                boolean tapped = dragUp < 6 && Math.abs(dragSide) < 12;
                if (!homeDrag && Math.abs(dragSide) > 50) {
                    step(dragSide > 0 ? 1 : -1);
                } else if (tapped || dragUp > 40 && !(slow && dragUp > 140)) {
                    // Continue from where the finger let go.
                    openness.snap(Math.max(0.4f, 1 - dragUp / h));
                    goHome();
                } else if (dragUp > 140) {
                    showPanel(Panel.SWITCHER);
                }
                homeDrag = false;
                dragUp = dragSide = 0;
            }
        }
    }

    // ------------------------------------------------------------------ actions

    @Nullable
    public PhoneApp front() {
        return app;
    }

    public boolean isLocked() {
        return locked;
    }

    public void unlock() {
        locked = false;
    }

    public void lockNow() {
        locked = true;
        panel = Panel.NONE;
        home.stopEditing();
    }

    /** Called when the phone is taken out or opened. */
    public void wake() {
        PhoneModule m = PhoneModule.get();
        boolean away = putAway == 0 || System.currentTimeMillis() - putAway > 180_000;
        if (m != null && !m.lock.on()) {
            locked = false;
        } else if (away && !visible) {
            locked = true;
            lockIn.snap(1);
        }
        putAway = System.currentTimeMillis();
    }

    public void open(String id) {
        PhoneApp a = PhoneApps.byId(id);
        if (a == null) {
            return;
        }
        locked = false;
        panel = Panel.NONE;
        home.stopEditing();
        if (app == a) {
            return;
        }
        if (app != null) {
            call(app, app::onPause);
            openness.snap(0);
        } else if (shown != null && shown != a) {
            openness.snap(0);
        }
        from = home.iconRect(id);
        app = shown = a;
        recents.remove(id);
        recents.add(0, id);
        while (recents.size() > 12) {
            String old = recents.remove(recents.size() - 1);
            PhoneApp o = PhoneApps.byId(old);
            if (o != null) {
                call(o, o::onClose);
            }
        }
        call(a, a::onOpen);
    }

    public void goHome() {
        panel = Panel.NONE;
        wantSideways = false;
        if (app == null) {
            home.firstPage();
            return;
        }
        PhoneApp a = app;
        from = home.iconRect(a.id());
        app = null;
        call(a, a::onPause);
    }

    /** Ends an app and forgets its picture. */
    public void close(String id) {
        PhoneApp a = PhoneApps.byId(id);
        if (app != null && app.id().equals(id)) {
            app = null;
        }
        if (shown != null && shown.id().equals(id)) {
            shown = null;
            openness.snap(0);
        }
        recents.remove(id);
        if (a != null) {
            call(a, a::onClose);
        }
    }

    private void step(int dir) {
        if (app == null || recents.size() < 2) {
            return;
        }
        String id = dir > 0 ? recents.get(1) : recents.get(recents.size() - 1);
        List<String> order = new ArrayList<>(recents);
        open(id);
        openness.snap(0.7f);
        if (dir > 0) {
            return;
        }
        recents.clear();
        order.remove(id);
        order.add(0, id);
        recents.addAll(order);
    }

    void showPanel(Panel p) {
        panel = p;
        if (p != Panel.NONE) {
            home.stopEditing();
        }
    }

    void notificationTapped(PhoneNotifications.Entry e) {
        lockView.tapped(e);
    }

    public void openSwitcher() {
        if (!locked) {
            showPanel(Panel.SWITCHER);
        }
    }

    public void openControls() {
        showPanel(Panel.CONTROLS);
    }

    static void call(PhoneApp a, Runnable r) {
        try {
            r.run();
        } catch (Throwable t) {
            Problems.report("Phone app " + a.id() + " reported an error", t);
        }
    }

    /** One client tick. */
    void tick() {
        if (visible && app != null) {
            call(app, app::tick);
        }
        PhoneData.tick();
    }

    void stop() {
        for (PhoneApp a : List.copyOf(PhoneApps.all())) {
            call(a, a::onClose);
        }
        PhoneData.save(true);
    }

    /** The next / previous key. */
    public void page(int dir) {
        if (locked) {
            unlock();
            return;
        }
        if (panel != Panel.NONE) {
            panel = Panel.NONE;
            return;
        }
        if (app == null) {
            home.page(dir);
            return;
        }
        PhoneApp a = app;
        call(a, () -> {
            if (!a.page(dir)) {
                a.scroll(w / 2, h / 2 - (a.fullScreen() ? 0 : insetTop()), 0, dir * h * 0.72f);
            }
        });
    }

    public void onNotification(PhoneNotifications.Entry e, boolean away) {
        if (quiet) {
            return;
        }
        banner = e;
        bannerAt = System.currentTimeMillis();
        PhoneModule m = PhoneModule.get();
        if (away && !visible && m != null && m.isEnabled() && m.awayBanners.on() && Aqua.notifications() != null) {
            Aqua.notifications().info(e.title(), e.text());
        }
    }

    // ------------------------------------------------------------------ input (points)

    private float appY(float y) {
        return app != null && !app.fullScreen() ? y - insetTop() : y;
    }

    private boolean overApp(float x, float y) {
        return app != null && panel == Panel.NONE && !locked && y < h - 22 && !status.takes(x, y) && !(status.bannerShown() && y < 110)
                && (app.fullScreen() || y >= insetTop() && y < h - insetBottom());
    }

    public void down(float x, float y, int button) {
        lastX = x;
        lastY = y;
        down = button == 0;
        toApp = false;
        if (button == 3) {
            back();
            return;
        }
        if (overApp(x, y)) {
            toApp = true;
            PhoneApp a = app;
            call(a, () -> a.mouseDown(x, appY(y), button));
            return;
        }
        if (button == 0) {
            ui.down(x, y);
        }
    }

    public void drag(float x, float y) {
        float dx = x - lastX, dy = y - lastY;
        lastX = x;
        lastY = y;
        if (toApp) {
            PhoneApp a = app;
            if (a != null) {
                call(a, () -> a.mouseDrag(x, appY(y), dx, dy));
            }
            return;
        }
        ui.drag(x, y);
    }

    public void up(float x, float y, int button) {
        if (toApp) {
            toApp = false;
            down = false;
            PhoneApp a = app;
            if (a != null) {
                call(a, () -> a.mouseUp(x, appY(y), button));
            }
            return;
        }
        if (button == 0 && down) {
            down = false;
            ui.up(x, y);
        }
    }

    /** Middle of a button on the screen (system or front app) in points, or null if it is not there. */
    @Nullable
    public float[] find(String id) {
        float[] r = ui.find(id);
        return r == null && app instanceof dev.aqua.client.phone.ui.UiApp a ? a.ui().find(id) : r;
    }

    public boolean isDown() {
        return down;
    }

    /** Positive dy scrolls towards the end. */
    /** The wheel while the phone is in the hand and nothing touches it: scrolls what is in the middle. */
    public void scrollInHand(float dx, float dy) {
        scroll(w / 2f, h * 0.55f, dx, dy);
    }

    public void scroll(float x, float y, float dx, float dy) {
        if (overApp(x, y)) {
            PhoneApp a = app;
            call(a, () -> a.scroll(x, appY(y), dx, dy));
            return;
        }
        if (!ui.wheel(x, y, dy) && panel == Panel.NONE) {
            if (locked) {
                if (dy > 0) {
                    unlock();
                }
            } else if (app == null) {
                home.wheel(dx != 0 ? dx : dy);
            }
        }
    }

    public boolean key(KeyInput in) {
        if (locked) {
            if (in.key() == GLFW.GLFW_KEY_ENTER || in.key() == GLFW.GLFW_KEY_SPACE) {
                unlock();
                return true;
            }
            return false;
        }
        if (panel == Panel.SEARCH) {
            return home.searchKey(in) || ui.key(in);
        }
        if (panel != Panel.NONE) {
            return false;
        }
        if (app != null) {
            boolean[] used = {false};
            PhoneApp a = app;
            call(a, () -> used[0] = a.key(in));
            return used[0];
        }
        return home.key(in);
    }

    public boolean character(CharInput in) {
        if (locked || !in.isValidChar()) {
            return false;
        }
        if (panel == Panel.SEARCH) {
            return ui.typed(in.asString());
        }
        if (panel != Panel.NONE) {
            return false;
        }
        if (app != null) {
            boolean[] used = {false};
            PhoneApp a = app;
            call(a, () -> used[0] = a.character(in));
            return used[0];
        }
        return home.typed(in.asString());
    }

    /** Escape: closes what lies on top. False if the phone itself should close. */
    public boolean escape() {
        if (panel != Panel.NONE) {
            panel = Panel.NONE;
            ui.focus(null);
            return true;
        }
        if (app == null && home.stopEditing()) {
            return true;
        }
        if (app instanceof dev.aqua.client.phone.ui.UiApp a && (a.ui().focused() != null || a.ui().asking())) {
            return a.ui().back();
        }
        return false;
    }

    /** Back gesture: one step back inside the app, then home. */
    public void back() {
        if (escape() || locked) {
            return;
        }
        PhoneApp a = app;
        if (a != null) {
            boolean[] used = {false};
            call(a, () -> used[0] = a.back());
            if (!used[0]) {
                goHome();
            }
        }
    }

    // ------------------------------------------------------------------ the finger while walking

    /** Mouse movement (cursor pixels) while the touch key is held. */
    public void moveFinger(double dx, double dy) {
        moved |= Math.abs(dx) + Math.abs(dy) > 0;
        fingerX = Math.max(4, Math.min(w - 4, fingerX + (float) dx * 0.55f));
        fingerY = Math.max(4, Math.min(h - 4, fingerY + (float) dy * 0.55f));
        if (down) {
            drag(fingerX, fingerY);
        }
    }

    public void fingerDown(int button) {
        tapped = true;
        down(fingerX, fingerY, button);
    }

    public void fingerUp(int button) {
        up(fingerX, fingerY, button);
    }

    /** A quick press of the touch key is a tap where the finger was. */
    private void trackTouchKey(boolean held) {
        long now = System.currentTimeMillis();
        if (held && touchAt == 0) {
            touchAt = now;
            tapped = false;
            moved = false;
        } else if (!held && touchAt != 0) {
            if (now - touchAt < 230 && !tapped && !moved && !down) {
                down(fingerX, fingerY, 0);
                up(fingerX, fingerY, 0);
            }
            touchAt = 0;
        }
    }

    private long touchAt;
    private boolean tapped, moved;

    public float fingerX() {
        return fingerX;
    }

    public float fingerY() {
        return fingerY;
    }

    // ------------------------------------------------------------------ shared drawing

    /** Frosted panel showing the wallpaper softly; positions are screen points. */
    void glass(DrawContext ctx, float x, float y, float gw, float gh, float r, float absX, float absY, float alpha, int tint, float tintAlpha) {
        Wallpapers.glass(ctx, PhoneModule.get().wallpaper.get(), w, h, x, y, gw, gh, r, absX, absY, alpha);
        R2D.round(ctx, x, y, gw, gh, r, Colors.withAlpha(tint, tintAlpha * alpha));
        R2D.outlineGradientV(ctx, x, y, gw, gh, r, 1, R2D.ALL, Colors.withAlpha(0xFFFFFF, 0.38f * alpha), Colors.withAlpha(0xFFFFFF, 0.08f * alpha));
    }

    void glass(DrawContext ctx, float x, float y, float gw, float gh, float r, float alpha) {
        glass(ctx, x, y, gw, gh, r, x, y, alpha, 0xFFFFFF, 0.13f);
    }

    /** The app that shows this notification, for its icon. */
    static void appIcon(DrawContext ctx, String id, float x, float y, float size, float alpha) {
        PhoneApp a = PhoneApps.byId(id);
        if (a != null) {
            a.drawIcon(ctx, x, y, size, alpha);
        } else {
            R2D.roundGradientV(ctx, x, y, size, size, size * 0.23f, Colors.withAlpha(0x8E8E93, alpha), Colors.withAlpha(0x5A5A60, alpha));
            R2D.icon(ctx, Icon.BELL, x + size * 0.22f, y + size * 0.22f, size * 0.56f, Colors.withAlpha(0xFFFFFF, alpha));
        }
    }

    Map<String, GuiSurface> pictures() {
        return snapshots;
    }
}
