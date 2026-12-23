package dev.aqua.client.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.client.web.WebEngine.Link;
import dev.aqua.client.web.cdp.BrowserFinder;
import dev.aqua.client.web.cdp.Cdp;
import dev.aqua.client.web.cdp.FrameBytes;
import dev.aqua.client.web.cdp.PageScripts;
import dev.aqua.client.web.cdp.WebKeys;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.cursor.Cursor;
import net.minecraft.client.gui.cursor.StandardCursors;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * One in-game page. It holds a stack of browser tabs: the page itself and any pop-up it opened (a
 * sign-in window, for example), of which the top one is shown. Commands go out through the
 * connection's queue; what comes back is kept in volatile fields for the client thread to read.
 */
final class BrowserView implements WebView {
    /** Chrome keeps its windows at least this wide. */
    private static final int MIN_WINDOW = 500;
    /** Height of the (invisible) toolbar of the browser's window; measured from the first frame. */
    private static volatile int chromeHeight = 143;
    private static volatile int chromeWidth;
    private static final int MAX_PIXELS = 3840 * 2160;

    private final boolean mobile;
    private final WebTexture texture = new WebTexture();
    private final List<Page> pages = new CopyOnWriteArrayList<>();
    private volatile Link link;
    private volatile int width;
    private volatile int height;
    private volatile float scale;
    private volatile String wanted;
    private volatile boolean visible = true;
    private volatile boolean muted;
    private volatile float volume = 1f;
    private volatile boolean closed;
    private volatile boolean asleep;
    private volatile boolean starting;
    private volatile String failure;
    private volatile String notice;
    private volatile long noticeAt;
    private volatile long hiddenSince;
    private volatile long usedAt = System.nanoTime();
    private volatile long dialogsRead;
    @Nullable private volatile Consumer<WebView> newPages;

    // Input, client thread only.
    private double moveX, moveY;
    private boolean movePending;
    private int buttons;
    private boolean finger;
    private int clicks;
    private long clickAt;
    private double clickX, clickY;
    private double wheelX, wheelY, wheelDx, wheelDy;
    private volatile long wheelSent;
    private double glideVx, glideVy;
    private final double[] trailX = new double[6], trailY = new double[6];
    private final long[] trailT = new long[6];
    private int trailN;
    private long lastTick;
    private long typedKeyAt;

    BrowserView(String url, int width, int height, float scale, boolean mobile) {
        this.mobile = mobile;
        setSize(width, height, scale);
        this.wanted = WebAddress.resolve(url);
    }

    private void setSize(int w, int h, float s) {
        width = Math.max(120, Math.min(4096, w));
        height = Math.max(90, Math.min(4096, h));
        float k = Math.max(0.25f, Math.min(4f, s));
        k = Math.max(k, MIN_WINDOW / (float) width);
        double px = (double) width * height * k * k;
        if (px > MAX_PIXELS) {
            k *= (float) Math.sqrt(MAX_PIXELS / px);
        }
        scale = k;
    }

    // ------------------------------------------------------------------ life

    void start() {
        if (closed || starting) {
            return;
        }
        String refusal = WebAddress.refusal(wanted);
        if (refusal != null) {
            failure = refusal;
            return;
        }
        starting = true;
        asleep = false;
        failure = null;
        WebEngine.link().whenComplete((l, e) -> {
            if (e != null) {
                failed(e);
                return;
            }
            link = l;
            l.open(pixelWidth(), pixelHeight() + chromeHeight, null, (target, session) -> {
                Page p = new Page(l, target, session);
                p.setUp();
                starting = false;
                if (closed || asleep) {
                    p.dispose();
                    return;
                }
                pages.add(p);
                p.load(wanted);
                p.show(visible);
            }, this::failed);
        });
    }

    private void failed(Throwable e) {
        Throwable c = e;
        while (c.getCause() != null && c instanceof java.util.concurrent.CompletionException) {
            c = c.getCause();
        }
        failure = c.getMessage() != null ? c.getMessage() : "The browser could not be started";
        starting = false;
    }

    /** The browser process or its connection ended. */
    void browserEnded(Link l) {
        if (link != l) {
            return;
        }
        link = null;
        boolean had = !pages.isEmpty();
        Page p = top();
        if (p != null && !p.url.isEmpty() && WebAddress.refusal(p.url) == null) {
            wanted = p.url;
        }
        pages.clear();
        if (had && !closed && !asleep) {
            failure = "The browser stopped. Reload to open the page again";
        }
    }

    boolean asleep() {
        return asleep || (link == null && !starting);
    }

    /** Lets the tab go but remembers where it was; it loads again when it is shown. */
    void sleep() {
        if (closed || asleep) {
            return;
        }
        Page p = top();
        if (p != null && !p.url.isEmpty() && WebAddress.refusal(p.url) == null) {
            wanted = p.url;
        }
        asleep = true;
        for (Page q : pages) {
            q.dispose();
        }
        pages.clear();
    }

    /** Loads a page in view again after the sign-in window was closed. */
    void wake() {
        if (asleep && visible && !closed) {
            start();
        }
    }

    void maybeSleep(long ms) {
        WebMedia m = media();
        if (!visible && !asleep && !starting && (m == null || !m.playing()) && System.nanoTime() - hiddenSince > ms * 1_000_000L) {
            sleep();
        }
    }

    @Nullable
    private Page top() {
        // Copy-on-write: take one snapshot, the reader thread may remove pages at any time.
        Object[] a = pages.toArray();
        return a.length == 0 ? null : (Page) a[a.length - 1];
    }

    boolean owns(Page p) {
        return pages.contains(p);
    }

    boolean recentlyUsed() {
        return System.nanoTime() - usedAt < 5_000_000_000L;
    }

    void say(String s) {
        notice = s;
        noticeAt = System.nanoTime();
    }

    @Override
    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        for (Page p : pages) {
            p.dispose();
        }
        pages.clear();
        texture.close();
        WebEngine.forget(this);
    }

    @Override
    public boolean closed() {
        return closed;
    }

    // ------------------------------------------------------------------ one tab

    /** A browser tab (or pop-up) of this view. Events arrive on the connection's reader thread. */
    final class Page implements Cdp.Session {
        final Link l;
        final String target;
        final String session;
        volatile String url = "";
        volatile String title = "";
        volatile boolean loading;
        volatile String error;
        volatile int backId = -1;
        volatile int forwardId = -1;
        volatile String cursor = "default";
        volatile WebDialog dialog;
        private final Map<String, JsonObject> media = new ConcurrentHashMap<>();
        private final Map<String, Boolean> edits = new ConcurrentHashMap<>();
        private volatile String mainFrame;
        private volatile int world = -1;
        private volatile int window = -1;
        private volatile boolean casting;
        private volatile int fixes;
        private volatile long fixedAt;
        private volatile long nextAck;
        private volatile boolean shown = true;
        private volatile String loadError;
        @Nullable private volatile String soundScript;
        @Nullable private volatile String reportScript;
        /** Aqua's isolated worlds by session: a page and the frames in it. */
        private final Map<String, java.util.Set<Integer>> worlds = new ConcurrentHashMap<>();
        /** Second at which the page's video player gave up, or -1. */
        private volatile double stoppedAt = -1;

        Page(Link l, String target, String session) {
            this.l = l;
            this.target = target;
            this.session = session;
            l.cdp.register(session, this);
            l.track(target, this);
        }

        CompletableFuture<JsonObject> send(String method, Object... params) {
            return l.cdp.send(session, method, Cdp.params(params));
        }

        /** Prepares the tab; it is waiting for this and has not run anything yet. */
        void setUp() {
            send("Page.enable");
            send("Runtime.enable");
            size();
            if (mobile) {
                // The browser's own user agent with a phone in it, so sites send their phone version.
                String ua = l.userAgent.replaceFirst("\\([^)]*\\)", "(Linux; Android 10; K)").replaceFirst(" Safari/", " Mobile Safari/");
                send("Emulation.setUserAgentOverride", "userAgent", ua, "platform", "Linux armv81", "userAgentMetadata",
                        Cdp.params("platform", "Android", "platformVersion", "", "architecture", "", "model", "", "mobile", true));
                send("Emulation.setTouchEmulationEnabled", "enabled", true, "maxTouchPoints", 5);
            }
            // While this is on a page always believes it is in view, so it is off while the page is hidden.
            send("Emulation.setFocusEmulationEnabled", "enabled", shown);
            look();
            guard(session);
            send("Page.setInterceptFileChooserDialog", "enabled", true);
            send("Runtime.runIfWaitingForDebugger");
            l.send("Browser.getWindowForTarget", "targetId", target).thenAccept(r -> {
                window = r.get("windowId").getAsInt();
                bounds();
                if (!shown) {
                    l.send("Browser.setWindowBounds", "windowId", window, "bounds", Cdp.params("windowState", "minimized"));
                }
            });
        }

        /** What pages and the frames in them from other sites need alike. */
        private void guard(String s) {
            var sound = l.cdp.send(s, "Page.addScriptToEvaluateOnNewDocument",
                    Cdp.params("source", PageScripts.sound(loudness(), muted), "runImmediately", true));
            if (s.equals(session)) {
                sound.thenAccept(r -> soundScript = r.get("identifier").getAsString());
            }
            l.cdp.send(s, "Runtime.addBinding", Cdp.params("name", PageScripts.BINDING, "executionContextName", PageScripts.WORLD));
            var reporter = l.cdp.send(s, "Page.addScriptToEvaluateOnNewDocument",
                    Cdp.params("source", PageScripts.reporter(loudness(), muted), "worldName", PageScripts.WORLD, "runImmediately", true));
            if (s.equals(session)) {
                reporter.thenAccept(r -> reportScript = r.get("identifier").getAsString());
            }
            JsonArray patterns = new JsonArray();
            patterns.add(Cdp.params("urlPattern", "*", "resourceType", "Document", "requestStage", "Request"));
            l.cdp.send(s, "Fetch.enable", Cdp.params("patterns", patterns));
            JsonArray frames = new JsonArray();
            frames.add(Cdp.params("type", "iframe"));
            l.cdp.send(s, "Target.setAutoAttach", Cdp.params("autoAttach", true, "waitForDebuggerOnStart", true, "flatten", true, "filter", frames));
        }

        /**
         * The page is laid out for {@code width x height} CSS pixels and drawn {@code scale} times as
         * large; the window around it is what decides how many pixels the pictures have.
         */
        void size() {
            send("Emulation.setDeviceMetricsOverride", "width", 0, "height", 0, "deviceScaleFactor", scale, "scale", scale, "mobile", mobile,
                    "screenWidth", width, "screenHeight", height);
            fixes = 0;
            bounds();
        }

        private void bounds() {
            if (window >= 0) {
                l.send("Browser.setWindowBounds", "windowId", window, "bounds",
                        Cdp.params("width", pixelWidth() + chromeWidth, "height", pixelHeight() + chromeHeight));
                fixedAt = System.nanoTime();
            }
        }

        void look() {
            JsonArray f = new JsonArray();
            f.add(Cdp.params("name", "prefers-color-scheme", "value", WebEngine.darkPages() ? "dark" : "light"));
            send("Emulation.setEmulatedMedia", "features", f);
        }

        void load(String address) {
            loading = true;
            error = null;
            loadError = null;
            url = address;
            send("Page.navigate", "url", address).whenComplete((r, e) -> {
                if (e != null) {
                    loading = false;
                    error = "That address could not be opened";
                } else if (r.has("errorText")) {
                    loadError = r.get("errorText").getAsString();
                    if (loadError.contains("ERR_ABORTED")) {
                        // A download, or another address took over.
                        loading = false;
                    } else if (error == null || error.equals(explain(null))) {
                        error = explain(loadError);
                        loading = false;
                    }
                }
            });
        }

        void show(boolean on) {
            shown = on;
            if (on) {
                send("Emulation.setFocusEmulationEnabled", "enabled", true);
                if (window >= 0) {
                    l.send("Browser.setWindowBounds", "windowId", window, "bounds", Cdp.params("windowState", "normal"));
                }
                if (!casting) {
                    casting = true;
                    send("Page.startScreencast", "format", "jpeg", "quality", 82, "everyNthFrame", 1);
                }
            } else {
                if (casting) {
                    casting = false;
                    send("Page.stopScreencast");
                }
                rest();
            }
        }

        void rest() {
            send("Emulation.setFocusEmulationEnabled", "enabled", false);
            if (window >= 0) {
                // A page in full screen has to leave it before its window can rest.
                l.send("Browser.setWindowBounds", "windowId", window, "bounds", Cdp.params("windowState", "normal"));
                l.send("Browser.setWindowBounds", "windowId", window, "bounds", Cdp.params("windowState", "minimized"));
            }
        }

        void dispose() {
            l.track(target, null);
            l.cdp.unregister(session);
            l.send("Target.closeTarget", "targetId", target);
        }

        /** The tab closed by itself ({@code window.close()}) or crashed away. */
        void gone() {
            l.cdp.unregister(session);
            boolean wasTop = top() == this;
            pages.remove(this);
            Page now = top();
            if (now != null && wasTop) {
                now.show(visible);
            } else if (now == null && !closed && !asleep) {
                failure = "The page closed itself";
            }
        }

        void popup(String popupTarget, String popupSession) {
            Page p;
            Consumer<WebView> h = newPages;
            if (h == null) {
                p = new Page(l, popupTarget, popupSession);
                p.setUp();
                p.loading = true;
                show(false);
                pages.add(p);
                p.show(visible);
                return;
            }
            BrowserView v = new BrowserView("about:blank", width, height, scale, mobile);
            v.link = l;
            v.muted = muted;
            v.volume = volume;
            Page q = v.new Page(l, popupTarget, popupSession);
            q.setUp();
            q.loading = true;
            v.pages.add(q);
            q.show(true);
            WebEngine.adopt(v);
            MinecraftClient.getInstance().execute(() -> h.accept(v));
        }

        void info(JsonObject i) {
            title = i.has("title") ? i.get("title").getAsString() : "";
        }

        private boolean main(JsonObject p, String key) {
            return p.has(key) && (mainFrame == null || p.get(key).getAsString().equals(mainFrame));
        }

        private void history() {
            send("Page.getNavigationHistory").thenAccept(r -> {
                int at = r.get("currentIndex").getAsInt();
                JsonArray e = r.getAsJsonArray("entries");
                int back = -1;
                if (at > 0) {
                    JsonObject b = e.get(at - 1).getAsJsonObject();
                    back = b.get("url").getAsString().equals("about:blank") ? -1 : b.get("id").getAsInt();
                }
                backId = back;
                String t = e.get(at).getAsJsonObject().get("title").getAsString();
                if (!t.isEmpty()) {
                    title = t;
                }
                forwardId = at + 1 < e.size() ? e.get(at + 1).getAsJsonObject().get("id").getAsInt() : -1;
            });
        }

        @Override
        public void event(String method, JsonObject p) {
            switch (method) {
                case "Page.frameStartedLoading" -> {
                    if (main(p, "frameId")) {
                        loading = true;
                    }
                }
                case "Page.frameStoppedLoading" -> {
                    if (main(p, "frameId")) {
                        loading = false;
                        history();
                    }
                }
                case "Page.frameNavigated" -> {
                    JsonObject f = p.getAsJsonObject("frame");
                    if (f.has("parentId")) {
                        return;
                    }
                    mainFrame = f.get("id").getAsString();
                    stoppedAt = -1;
                    media.clear();
                    edits.clear();
                    cursor = "default";
                    if (f.has("unreachableUrl")) {
                        url = f.get("unreachableUrl").getAsString();
                        if (error == null) {
                            error = explain(loadError);
                        }
                    } else {
                        url = f.get("url").getAsString() + (f.has("urlFragment") ? f.get("urlFragment").getAsString() : "");
                        error = null;
                        failure = null;
                    }
                    history();
                }
                case "Page.navigatedWithinDocument" -> {
                    if (main(p, "frameId")) {
                        url = p.get("url").getAsString();
                        history();
                    }
                }
                case "Page.javascriptDialogOpening" -> dialog(p);
                case "Page.javascriptDialogClosed" -> dialog = null;
                case "Page.fileChooserOpened" -> say("Choosing files is not available in game");
                case "Runtime.executionContextsCleared" -> worlds.remove(session);
                case "Runtime.executionContextCreated" -> {
                    world(session, p);
                    JsonObject c = p.getAsJsonObject("context");
                    JsonObject aux = c.has("auxData") ? c.getAsJsonObject("auxData") : new JsonObject();
                    if (c.get("name").getAsString().equals(PageScripts.WORLD) && main(aux, "frameId")) {
                        world = c.get("id").getAsInt();
                    }
                }
                case "Runtime.bindingCalled" -> report(p);
                case "Fetch.requestPaused" -> check(session, p);
                case "Inspector.targetCrashed" -> {
                    error = "The page crashed. Reload to try again";
                    loading = false;
                }
                case "Target.attachedToTarget" -> frameAttached(p);
                default -> {
                }
            }
        }

        /** A frame from another site: it runs in its own process and needs the same preparation. */
        private void frameAttached(JsonObject p) {
            String s = p.get("sessionId").getAsString();
            l.cdp.register(s, (m, q) -> {
                switch (m) {
                    case "Fetch.requestPaused" -> check(s, q);
                    case "Runtime.bindingCalled" -> report(q);
                    case "Runtime.executionContextsCleared" -> worlds.remove(s);
                    case "Runtime.executionContextCreated" -> world(s, q);
                    case "Target.attachedToTarget" -> frameAttached(q);
                    default -> {
                    }
                }
            });
            children.add(s);
            l.cdp.send(s, "Page.enable", null);
            l.cdp.send(s, "Runtime.enable", null);
            guard(s);
            l.cdp.send(s, "Runtime.runIfWaitingForDebugger", null);
        }

        private final List<String> children = new CopyOnWriteArrayList<>();

        private void world(String s, JsonObject p) {
            JsonObject c = p.getAsJsonObject("context");
            if (c.get("name").getAsString().equals(PageScripts.WORLD)) {
                var ids = worlds.computeIfAbsent(s, k -> ConcurrentHashMap.newKeySet());
                if (ids.size() < 64) {
                    ids.add(c.get("id").getAsInt());
                }
            }
        }

        /** The volume for pages that are not touched otherwise. */
        private void level() {
            String now = PageScripts.level(loudness(), muted);
            worlds.forEach((s, ids) -> ids.forEach(i -> l.cdp.send(s, "Runtime.evaluate", Cdp.params("expression", now, "contextId", i))));
            String old = reportScript;
            if (old != null) {
                send("Page.removeScriptToEvaluateOnNewDocument", "identifier", old);
            }
            send("Page.addScriptToEvaluateOnNewDocument", "source", PageScripts.reporter(loudness(), muted), "worldName", PageScripts.WORLD)
                    .thenAccept(r -> reportScript = r.get("identifier").getAsString());
        }

        /** Holds every document request for a moment to refuse addresses that are not the public web. */
        private void check(String s, JsonObject p) {
            String id = p.get("requestId").getAsString();
            String address = p.getAsJsonObject("request").get("url").getAsString();
            boolean mainFrameRequest = main(p, "frameId");
            WebEngine.background(() -> {
                String no = WebAddress.refusalByLookup(address);
                if (no == null) {
                    l.cdp.send(s, "Fetch.continueRequest", Cdp.params("requestId", id));
                    return;
                }
                if (mainFrameRequest) {
                    error = no;
                }
                l.cdp.send(s, "Fetch.failRequest", Cdp.params("requestId", id, "errorReason", "BlockedByClient"));
            });
        }

        private void report(JsonObject p) {
            if (!p.get("name").getAsString().equals(PageScripts.BINDING)) {
                return;
            }
            JsonObject o = JsonParser.parseString(p.get("payload").getAsString()).getAsJsonObject();
            if (o.has("title")) {
                title = o.get("title").getAsString();
            } else if (o.has("stopped")) {
                stoppedAt = o.get("stopped").getAsBoolean() ? Math.max(0, o.get("t").getAsDouble()) : -1;
            } else if (o.has("cursor")) {
                cursor = o.get("cursor").getAsString();
            } else if (o.has("edit")) {
                if (edits.size() < 64) {
                    edits.put(o.get("f").getAsString(), o.get("edit").getAsBoolean());
                }
            } else if (o.has("media") && media.size() < 64) {
                String f = o.get("f").getAsString();
                if (o.get("media").getAsInt() == 0) {
                    media.remove(f);
                } else {
                    o.addProperty("at", System.nanoTime());
                    media.put(f, o);
                }
            }
        }

        private void dialog(JsonObject p) {
            String type = p.get("type").getAsString();
            if (type.equals("beforeunload")) {
                send("Page.handleJavaScriptDialog", "accept", true);
                return;
            }
            WebDialog.Kind k = type.equals("confirm") ? WebDialog.Kind.CONFIRM : type.equals("prompt") ? WebDialog.Kind.PROMPT : WebDialog.Kind.ALERT;
            WebDialog d = new WebDialog(k, WebAddress.site(p.get("url").getAsString()), p.get("message").getAsString(),
                    p.has("defaultPrompt") ? p.get("defaultPrompt").getAsString() : "", (ok, text) -> {
                dialog = null;
                send("Page.handleJavaScriptDialog", "accept", ok, "promptText", text);
            });
            dialog = d;
            WebEngine.after(1500, () -> {
                if (dialog == d && System.nanoTime() - dialogsRead > 1_400_000_000L) {
                    if (k == WebDialog.Kind.ALERT) {
                        say(d.message());
                    }
                    d.answer(false, "");
                }
            });
        }

        @Override
        public void frame(byte[] buf, int off, int len, int ackId, JsonObject meta) {
            boolean use = casting && top() == this && !closed;
            if (use) {
                calibrate(meta);
                texture.offer(FrameBytes.size(len), b -> FrameBytes.decode(buf, off, len, b), () -> ack(ackId));
            } else {
                ack(ackId);
            }
        }

        /** The browser sends the next picture when this one is acknowledged, which sets the pace. */
        private void ack(int id) {
            long now = System.nanoTime();
            long step = 1_000_000_000L / Math.max(5, WebEngine.fps());
            long due = Math.max(now, nextAck);
            nextAck = Math.max(now - step, nextAck) + step;
            long wait = (due - now) / 1_000_000L;
            if (wait <= 0) {
                send("Page.screencastFrameAck", "sessionId", id);
            } else {
                WebEngine.after(wait, () -> send("Page.screencastFrameAck", "sessionId", id));
            }
        }

        /** Corrects the window if the picture is not the size asked for (the toolbar's height differs by browser). */
        private void calibrate(JsonObject meta) {
            if (fixes >= 5 || window < 0 || System.nanoTime() - fixedAt < 250_000_000L) {
                return;
            }
            int dw = pixelWidth() - Math.round(meta.get("deviceWidth").getAsFloat());
            int dh = pixelHeight() - Math.round(meta.get("deviceHeight").getAsFloat());
            if (dw != 0 || dh != 0) {
                fixes++;
                if (Math.abs(dh) < 400 && Math.abs(dw) < 200) {
                    chromeHeight = Math.max(0, chromeHeight + dh);
                    chromeWidth = Math.max(0, chromeWidth + dw);
                }
                bounds();
            } else {
                fixes = 5;
            }
        }
    }

    /** A sentence for the browser's error code. */
    private static String explain(@Nullable String code) {
        if (code == null) {
            return "This page could not be loaded";
        }
        if (code.contains("NAME_NOT_RESOLVED")) {
            return "No site was found at this address";
        }
        if (code.contains("INTERNET_DISCONNECTED") || code.contains("NETWORK_CHANGED")) {
            return "You are not connected to the internet";
        }
        if (code.contains("CERT") || code.contains("SSL")) {
            return "The connection to this site is not safe, so it was not opened";
        }
        if (code.contains("TIMED_OUT")) {
            return "The site took too long to answer";
        }
        if (code.contains("REFUSED") || code.contains("RESET") || code.contains("CLOSED") || code.contains("TUNNEL") || code.contains("PROXY")) {
            return "The site did not answer";
        }
        if (code.contains("BLOCKED")) {
            return "This page was blocked";
        }
        return "This page could not be loaded";
    }

    // ------------------------------------------------------------------ WebView

    private int pixelWidth() {
        return Math.round(width * scale);
    }

    private int pixelHeight() {
        return Math.round(height * scale);
    }

    @Override
    public void navigate(String addressOrSearch) {
        String a = WebAddress.resolve(addressOrSearch);
        String no = WebAddress.refusal(a);
        if (no != null) {
            Page p = top();
            if (p != null) {
                p.error = no;
            } else {
                failure = no;
            }
            return;
        }
        wanted = a;
        Page p = top();
        if (p != null) {
            p.load(a);
        } else {
            start();
        }
    }

    @Override
    public String url() {
        Page p = top();
        return p != null && !p.url.isEmpty() ? p.url : wanted;
    }

    @Override
    public String title() {
        Page p = top();
        String t = p != null ? p.title : "";
        return t.isEmpty() || t.equals("about:blank") ? WebAddress.pretty(url()) : t;
    }

    @Override
    public boolean loading() {
        Page p = top();
        return p != null ? p.loading : starting;
    }

    @Override
    public String error() {
        Page p = top();
        return p != null ? p.error : failure;
    }

    @Override
    public boolean canGoBack() {
        Page p = top();
        return p != null && (p.backId >= 0 || pages.size() > 1);
    }

    @Override
    public boolean canGoForward() {
        Page p = top();
        return p != null && p.forwardId >= 0;
    }

    @Override
    public void back() {
        Page p = top();
        if (p == null) {
            return;
        }
        if (p.backId >= 0) {
            p.send("Page.navigateToHistoryEntry", "entryId", p.backId);
        } else if (pages.size() > 1) {
            pages.remove(p);
            p.dispose();
            Page now = top();
            if (now != null) {
                now.show(visible);
            }
        } else {
            p.error = null;
        }
    }

    @Override
    public void forward() {
        Page p = top();
        if (p != null && p.forwardId >= 0) {
            p.send("Page.navigateToHistoryEntry", "entryId", p.forwardId);
        }
    }

    @Override
    public void reload() {
        Page p = top();
        if (p == null) {
            start();
        } else if (p.error != null) {
            p.load(p.url);
        } else {
            p.loading = true;
            p.send("Page.reload");
        }
    }

    @Override
    public void stop() {
        Page p = top();
        if (p != null) {
            p.send("Page.stopLoading");
            p.loading = false;
        }
    }

    @Override
    public void resize(int w, int h, float deviceScale) {
        int ow = width, oh = height;
        float os = scale;
        setSize(w, h, deviceScale);
        if (ow != width || oh != height || Math.abs(os - scale) > 0.001f) {
            for (Page p : pages) {
                p.size();
            }
        }
    }

    @Override
    public int width() {
        return width;
    }

    @Override
    public int height() {
        return height;
    }

    @Override
    public Identifier texture() {
        return texture.id();
    }

    WebTexture picture() {
        return texture;
    }

    @Override
    public long frame() {
        return texture.frame();
    }

    @Override
    public void run(String script) {
        Page p = top();
        if (p != null) {
            p.send("Runtime.evaluate", "expression", script, "userGesture", true);
        }
    }

    private double loudness() {
        return Math.max(0, Math.min(1, volume * WebEngine.masterVolume()));
    }

    void applySound() {
        String s = PageScripts.setSound(loudness(), muted);
        String next = PageScripts.sound(loudness(), muted);
        for (Page p : pages) {
            for (String t : new ArrayList<>(p.children)) {
                p.l.cdp.send(t, "Runtime.evaluate", Cdp.params("expression", s));
            }
            p.send("Runtime.evaluate", "expression", s);
            p.level();
            // The pages that follow in this tab start with the new volume.
            String old = p.soundScript;
            if (old != null) {
                p.send("Page.removeScriptToEvaluateOnNewDocument", "identifier", old);
            }
            p.send("Page.addScriptToEvaluateOnNewDocument", "source", next).thenAccept(r -> p.soundScript = r.get("identifier").getAsString());
        }
    }

    void applyLook() {
        for (Page p : pages) {
            p.look();
        }
    }

    @Override
    public void setMuted(boolean m) {
        if (m != muted) {
            muted = m;
            applySound();
        }
    }

    @Override
    public boolean muted() {
        return muted;
    }

    @Override
    public void setVolume(float v) {
        float n = Math.max(0f, Math.min(1f, v));
        if (n != volume) {
            volume = n;
            applySound();
        }
    }

    @Override
    public void setVisible(boolean on) {
        if (on == visible) {
            return;
        }
        visible = on;
        if (on) {
            if (asleep) {
                asleep = false;
                start();
            }
        } else {
            hiddenSince = System.nanoTime();
            release();
        }
        Page p = top();
        if (p != null) {
            p.show(on);
        }
    }

    @Override
    public boolean visible() {
        return visible;
    }

    @Override
    public boolean mobile() {
        return mobile;
    }

    @Override
    public boolean editing() {
        Page p = top();
        return p != null && p.edits.containsValue(true);
    }

    @Override
    @Nullable
    public WebMedia media() {
        Page p = top();
        if (p == null || p.media.isEmpty()) {
            return null;
        }
        JsonObject best = null;
        int score = -1;
        for (JsonObject o : p.media.values()) {
            boolean playing = o.get("playing").getAsBoolean() && System.nanoTime() - o.get("at").getAsLong() < 4_000_000_000L;
            int s = (playing ? 4 : 0) + (o.has("r") ? 2 : 0) + (o.get("video").getAsBoolean() ? 1 : 0);
            if (s > score) {
                score = s;
                best = o;
            }
        }
        float[] r = new float[4];
        if (best.has("r")) {
            JsonArray a = best.getAsJsonArray("r");
            for (int i = 0; i < 4; i++) {
                r[i] = a.get(i).getAsFloat();
            }
        }
        return new WebMedia(score >= 4, best.get("video").getAsBoolean(), r[0], r[1], r[2], r[3], best.get("t").getAsDouble(), best.get("d").getAsDouble());
    }

    @Override
    public void playPause() {
        Page p = top();
        if (p != null && p.world >= 0) {
            p.send("Runtime.evaluate", "expression", "self.aquaPlayPause&&aquaPlayPause()", "contextId", p.world, "userGesture", true);
        }
    }

    @Override
    public Cursor cursor() {
        Page p = top();
        if (p == null || mobile) {
            return StandardCursors.ARROW;
        }
        return switch (p.cursor) {
            case "pointer" -> StandardCursors.POINTING_HAND;
            case "text", "vertical-text" -> StandardCursors.IBEAM;
            case "crosshair", "cell" -> StandardCursors.CROSSHAIR;
            case "move", "all-scroll", "grab", "grabbing" -> StandardCursors.RESIZE_ALL;
            case "ew-resize", "e-resize", "w-resize", "col-resize" -> StandardCursors.RESIZE_EW;
            case "ns-resize", "n-resize", "s-resize", "row-resize" -> StandardCursors.RESIZE_NS;
            case "not-allowed", "no-drop" -> StandardCursors.NOT_ALLOWED;
            default -> StandardCursors.ARROW;
        };
    }

    @Override
    @Nullable
    public WebDialog dialog() {
        dialogsRead = System.nanoTime();
        Page p = top();
        return p != null ? p.dialog : null;
    }

    @Override
    @Nullable
    public String notice() {
        return notice != null && System.nanoTime() - noticeAt < 4_500_000_000L ? notice : null;
    }

    @Override
    public void onNewPage(@Nullable Consumer<WebView> handler) {
        newPages = handler;
    }

    // ------------------------------------------------------------------ input

    /** Once per game frame on the render thread. */
    void frameTick() {
        texture.upload();
        long now = System.nanoTime();
        double dt = Math.min(0.05, (now - lastTick) / 1e9);
        lastTick = now;
        if (glideVx != 0 || glideVy != 0) {
            wheelDx += glideVx * dt;
            wheelDy += glideVy * dt;
            double k = Math.exp(-dt * 3.2);
            glideVx *= k;
            glideVy *= k;
            if (Math.hypot(glideVx, glideVy) < 25) {
                glideVx = glideVy = 0;
            }
        }
        flushMove();
        flushWheel(now);
    }

    private void mouse(Page p, String type, double x, double y, int button, int held, int count) {
        p.send("Input.dispatchMouseEvent", "type", type, "x", x * scale, "y", y * scale, "button", name(button), "buttons", held,
                "clickCount", count, "pointerType", "mouse");
    }

    private static String name(int button) {
        return switch (button) {
            case 0 -> "left";
            case 1 -> "right";
            case 2 -> "middle";
            default -> "none";
        };
    }

    private void touch(Page p, String type, double x, double y, boolean point) {
        JsonArray a = new JsonArray();
        if (point) {
            a.add(Cdp.params("x", x * scale, "y", y * scale, "radiusX", 4, "radiusY", 4, "force", 1));
        }
        p.send("Input.dispatchTouchEvent", "type", type, "touchPoints", a);
    }

    private void flushMove() {
        Page p = top();
        if (!movePending || p == null) {
            return;
        }
        movePending = false;
        if (finger) {
            touch(p, "touchMove", moveX, moveY, true);
        } else if (!mobile) {
            mouse(p, "mouseMoved", moveX, moveY, buttons == 0 ? -1 : (buttons & 1) != 0 ? 0 : 1, buttons, 0);
        }
    }

    private void flushWheel(long now) {
        Page p = top();
        if (p == null || (Math.abs(wheelDx) < 0.5 && Math.abs(wheelDy) < 0.5)) {
            return;
        }
        // One wheel event at a time: the page answers each when it has scrolled, and what comes meanwhile adds up.
        if (wheelSent != 0 && now - wheelSent < 250_000_000L) {
            return;
        }
        double dx = wheelDx, dy = wheelDy;
        wheelDx = wheelDy = 0;
        wheelSent = now;
        p.send("Input.dispatchMouseEvent", "type", "mouseWheel", "x", wheelX * scale, "y", wheelY * scale, "deltaX", dx, "deltaY", dy,
                "pointerType", "mouse").whenComplete((r, e) -> wheelSent = 0);
    }

    private double clampX(double x) {
        return Math.max(0, Math.min(width - 1, x));
    }

    private double clampY(double y) {
        return Math.max(0, Math.min(height - 1, y));
    }

    /** Second at which the page's video player gave up, or -1. */
    double stoppedAt() {
        Page p = top();
        return p != null ? p.stoppedAt : -1;
    }

    @Override
    public boolean stopped() {
        return stoppedAt() >= 0;
    }

    double pointerX() {
        return moveX;
    }

    double pointerY() {
        return moveY;
    }

    void rescue(@Nullable WebRescue.Act act) {
        Page p = top();
        if (p == null || act == null) {
            return;
        }
        String at = WebRescue.continueAt(p.url, p.stoppedAt);
        p.stoppedAt = -1;
        switch (act) {
            case CONTINUE -> p.load(at);
            case SIGN_IN -> {
                p.url = at;
                WebEngine.openSignInWindow("https://www.youtube.com/");
            }
            case OUTSIDE -> {
                if (at.startsWith("https://") || at.startsWith("http://")) {
                    net.minecraft.util.Util.getOperatingSystem().open(java.net.URI.create(at));
                }
            }
            case CLOSE -> {
            }
        }
    }

    @Override
    public void mouseMove(double x, double y) {
        x = clampX(x);
        y = clampY(y);
        if (x == moveX && y == moveY) {
            return;
        }
        moveX = x;
        moveY = y;
        movePending = true;
        if (finger) {
            trail(x, y);
        }
    }

    private void trail(double x, double y) {
        int i = trailN++ % trailX.length;
        trailX[i] = x;
        trailY[i] = y;
        trailT[i] = System.nanoTime();
    }

    @Override
    public void mouseDown(double x, double y, int button) {
        Page p = top();
        usedAt = System.nanoTime();
        glideVx = glideVy = 0;
        if (button == 3) {
            back();
            return;
        }
        if (button == 4) {
            forward();
            return;
        }
        if (p == null || button < 0 || button > 2) {
            return;
        }
        x = clampX(x);
        y = clampY(y);
        moveX = x;
        moveY = y;
        movePending = false;
        if (WebRescue.covers(this, x, y)) {
            if (button == 0) {
                rescue(WebRescue.at(this, x, y));
            }
            return;
        }
        if (mobile) {
            if (button == 0) {
                finger = true;
                trailN = 0;
                trail(x, y);
                touch(p, "touchStart", x, y, true);
            }
            return;
        }
        long now = System.nanoTime();
        clicks = now - clickAt < 450_000_000L && Math.hypot(x - clickX, y - clickY) < 5 ? Math.min(3, clicks + 1) : 1;
        clickAt = now;
        clickX = x;
        clickY = y;
        buttons |= bit(button);
        mouse(p, "mousePressed", x, y, button, buttons, clicks);
    }

    /** The web's bits for held buttons: left 1, right 2, middle 4. */
    private static int bit(int button) {
        return button == 0 ? 1 : button == 1 ? 2 : 4;
    }

    @Override
    public void mouseUp(double x, double y, int button) {
        Page p = top();
        if (p == null || button < 0 || button > 2) {
            finger = false;
            buttons = 0;
            return;
        }
        x = clampX(x);
        y = clampY(y);
        if (mobile) {
            if (button == 0 && finger) {
                mouseMove(x, y);
                flushMove();
                finger = false;
                touch(p, "touchEnd", x, y, false);
                glide(x, y);
            }
            return;
        }
        flushMove();
        if ((buttons & bit(button)) == 0) {
            return;
        }
        buttons &= ~bit(button);
        mouse(p, "mouseReleased", x, y, button, buttons, clicks);
    }

    /** Carries a flick on after the finger is lifted. */
    private void glide(double x, double y) {
        // Speed over the last moment; a finger that rested before lifting does not glide.
        long now = System.nanoTime();
        int n = Math.min(trailN, trailX.length);
        int from = -1;
        for (int i = 1; i <= n; i++) {
            int j = Math.floorMod(trailN - i, trailX.length);
            if (now - trailT[j] > (i <= 2 ? 160_000_000L : 90_000_000L)) {
                break;
            }
            from = j;
        }
        if (from < 0) {
            return;
        }
        double dt = Math.max(0.008, (now - trailT[from]) / 1e9);
        double vx = (trailX[from] - x) / dt, vy = (trailY[from] - y) / dt;
        if (Math.hypot(vx, vy) > 220) {
            // Pages scroll one way at a time.
            boolean vertical = Math.abs(vy) >= Math.abs(vx);
            glideVx = vertical ? 0 : Math.max(-4000, Math.min(4000, vx));
            glideVy = vertical ? Math.max(-4000, Math.min(4000, vy)) : 0;
            wheelX = x;
            wheelY = y;
        }
    }

    /** Lets go of everything held, for example when the page is put away. */
    private void release() {
        Page p = top();
        if (p != null && finger) {
            touch(p, "touchCancel", moveX, moveY, false);
        }
        for (int b = 0; b < 3 && p != null; b++) {
            if ((buttons & bit(b)) != 0) {
                buttons &= ~bit(b);
                mouse(p, "mouseReleased", moveX, moveY, b, buttons, 1);
            }
        }
        finger = false;
        buttons = 0;
        glideVx = glideVy = wheelDx = wheelDy = 0;
    }

    @Override
    public void scroll(double x, double y, double dx, double dy) {
        usedAt = System.nanoTime();
        wheelX = clampX(x);
        wheelY = clampY(y);
        glideVx = glideVy = 0;
        wheelDx += dx;
        wheelDy += dy;
    }

    @Override
    public void type(String text) {
        Page p = top();
        if (p == null || text.isEmpty()) {
            return;
        }
        usedAt = System.nanoTime();
        if (text.length() > 24) {
            p.send("Input.insertText", "text", text);
            return;
        }
        boolean keySent = System.nanoTime() - typedKeyAt < 100_000_000L;
        typedKeyAt = 0;
        text.codePoints().forEach(c -> {
            String s = Character.toString(c);
            if (c == '\n' || c == '\r') {
                key(GLFW.GLFW_KEY_ENTER, 0, true);
                key(GLFW.GLFW_KEY_ENTER, 0, false);
            } else if (keySent) {
                p.send("Input.dispatchKeyEvent", "type", "char", "text", s, "key", s, "unmodifiedText", s);
            } else if (c < 0x10000) {
                int vk = Character.isLetterOrDigit(c) && c < 128 ? Character.toUpperCase(c) : 0;
                String code = vk >= 'A' ? "Key" + (char) vk : vk > 0 ? "Digit" + (char) vk : "";
                p.send("Input.dispatchKeyEvent", "type", "keyDown", "text", s, "key", s, "unmodifiedText", s, "windowsVirtualKeyCode", vk, "code", code);
                p.send("Input.dispatchKeyEvent", "type", "keyUp", "key", s, "windowsVirtualKeyCode", vk, "code", code);
            } else {
                p.send("Input.insertText", "text", s);
            }
        });
    }

    @Override
    public void key(int glfwKey, int modifiers, boolean down) {
        Page p = top();
        WebKeys.Key k = WebKeys.of(glfwKey);
        if (p == null || k == null) {
            return;
        }
        usedAt = System.nanoTime();
        int command = BrowserFinder.mac() ? GLFW.GLFW_MOD_SUPER : GLFW.GLFW_MOD_CONTROL;
        boolean shortcut = (modifiers & command) != 0 && (modifiers & GLFW.GLFW_MOD_ALT) == 0;
        String edit = null;
        if (down && shortcut) {
            switch (glfwKey) {
                case GLFW.GLFW_KEY_V -> {
                    paste();
                    return;
                }
                case GLFW.GLFW_KEY_C -> copy(p, false);
                case GLFW.GLFW_KEY_X -> copy(p, true);
                case GLFW.GLFW_KEY_A -> edit = "selectAll";
                case GLFW.GLFW_KEY_Z -> edit = (modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? "redo" : "undo";
                case GLFW.GLFW_KEY_Y -> edit = "redo";
                default -> {
                }
            }
        }
        String key = k.key();
        if (key == null) {
            String n = glfwKey == GLFW.GLFW_KEY_SPACE ? " " : GLFW.glfwGetKeyName(glfwKey, 0);
            key = n == null || n.isEmpty() ? k.code() : (modifiers & GLFW.GLFW_MOD_SHIFT) != 0 ? n.toUpperCase(java.util.Locale.ROOT) : n;
            if (down && !shortcut) {
                typedKeyAt = System.nanoTime();
            }
        }
        JsonObject o = Cdp.params("type", down ? "rawKeyDown" : "keyUp", "key", key, "code", k.code(), "windowsVirtualKeyCode", k.vk(),
                "nativeVirtualKeyCode", k.vk(), "modifiers", WebKeys.modifiers(modifiers), "location", k.location(), "isKeypad", k.location() == 3);
        if (down && "Enter".equals(key)) {
            o.addProperty("type", "keyDown");
            o.addProperty("text", "\r");
        }
        if (edit != null) {
            JsonArray a = new JsonArray();
            a.add(edit);
            o.add("commands", a);
        }
        p.l.cdp.send(p.session, "Input.dispatchKeyEvent", o);
    }

    private void copy(Page p, boolean cut) {
        p.send("Runtime.evaluate", "expression", PageScripts.SELECTION, "returnByValue", true).thenAccept(r -> {
            JsonObject v = r.getAsJsonObject("result");
            String s = v != null && v.has("value") ? v.get("value").getAsString() : "";
            if (!s.isEmpty()) {
                MinecraftClient mc = MinecraftClient.getInstance();
                mc.execute(() -> mc.keyboard.setClipboard(s));
                if (cut) {
                    JsonArray a = new JsonArray();
                    a.add("delete");
                    p.send("Input.dispatchKeyEvent", "type", "rawKeyDown", "key", "Delete", "code", "Delete", "windowsVirtualKeyCode", 46, "commands", a);
                }
            }
        });
    }

    @Override
    public void paste() {
        Page p = top();
        String s = MinecraftClient.getInstance().keyboard.getClipboard();
        if (p != null && s != null && !s.isEmpty()) {
            p.send("Input.insertText", "text", s.length() > 100_000 ? s.substring(0, 100_000) : s);
        }
    }
}
