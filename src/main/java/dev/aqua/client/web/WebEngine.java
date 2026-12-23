package dev.aqua.client.web;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.aqua.client.Aqua;
import dev.aqua.client.render.surface.SurfaceQueue;
import dev.aqua.client.web.cdp.BrowserFinder;
import dev.aqua.client.web.cdp.BrowserProcess;
import dev.aqua.client.web.cdp.BrowserWatchdog;
import dev.aqua.client.web.cdp.Cdp;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.minecraft.client.MinecraftClient;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Opens web pages in game. There is no browser inside Aqua: it runs the Chrome, Edge, Brave or
 * Chromium that is already installed, without a window and with a profile of its own in
 * {@code config/aqua/browser} (never the player's normal one). All pages share one browser process,
 * which starts with the first page and stops with the game or a few minutes after the last page.
 */
public final class WebEngine {
    static final Logger LOG = LoggerFactory.getLogger("Aqua browser");
    /** Work that may block: finding, starting and stopping the browser, name lookups. */
    private static final ScheduledExecutorService WORK = Executors.newScheduledThreadPool(2, r -> {
        Thread t = new Thread(r, "Aqua browser work");
        t.setDaemon(true);
        return t;
    });
    static final int MAX_VIEWS = 24;

    private static final List<BrowserView> VIEWS = new CopyOnWriteArrayList<>();
    private static final List<Runnable> LATER = new ArrayList<>();
    private static volatile Path found;
    private static volatile boolean searched;
    private static volatile String searchedFor;
    private static volatile long searchedAt;
    @Nullable private static CompletableFuture<Link> link;
    private static long unusedSince;
    private static boolean hooked;
    @Nullable private static volatile Process signIn;
    private static long lastSweep;

    private WebEngine() {}

    // ------------------------------------------------------------------ settings

    private static WebBrowserModule settings() {
        return Aqua.modules() != null ? Aqua.modules().get(WebBrowserModule.class) : null;
    }

    private static String chosenPath() {
        WebBrowserModule m = settings();
        if (m != null && !m.browserPath.get().isBlank()) {
            return m.browserPath.get();
        }
        return System.getenv("AQUA_BROWSER");
    }

    /** More switches for the test container; ignored outside Aqua's own game tests. */
    private static List<String> testSwitches() {
        String s = System.getenv("AQUA_BROWSER_TEST_ARGS");
        return s == null || s.isBlank() || System.getProperty("fabric.client.gametest") == null ? List.of() : List.of(s.trim().split("\\s+"));
    }

    static int fps() {
        WebBrowserModule m = settings();
        return m != null ? m.frameRate.i() : 30;
    }

    static double masterVolume() {
        WebBrowserModule m = settings();
        return m != null ? m.volume.d() / 100.0 : 1.0;
    }

    static boolean darkPages() {
        WebBrowserModule m = settings();
        return m == null || m.darkPages.on();
    }

    private static long idleMs() {
        WebBrowserModule m = settings();
        return (long) ((m != null ? m.idleMinutes.d() : 3) * 60_000);
    }

    /** Called when a setting that affects open pages changes. */
    static void settingsChanged() {
        for (BrowserView v : VIEWS) {
            v.applySound();
            v.applyLook();
        }
    }

    // ------------------------------------------------------------------ finding a browser

    /** True if a browser that can be used was found on this computer. */
    public static boolean available() {
        look();
        return found != null || !searched;
    }

    /** What the player can do when {@link #available()} is false. */
    public static String unavailableReason() {
        return "Install Google Chrome or Microsoft Edge to open web pages, or choose your browser in the Web Browser module";
    }

    /** The browser in use ("Google Chrome"), or null. */
    @Nullable
    public static String browserName() {
        Path p = found;
        if (p == null) {
            return null;
        }
        String n = p.toString().toLowerCase(java.util.Locale.ROOT);
        return n.contains("edge") ? "Microsoft Edge" : n.contains("brave") ? "Brave" : n.contains("chromium") ? "Chromium" : "Google Chrome";
    }

    private static synchronized void look() {
        String want = String.valueOf(chosenPath());
        boolean again = searched && found == null && System.nanoTime() - searchedAt > 5_000_000_000L;
        if (want.equals(searchedFor) && !again) {
            return;
        }
        searchedFor = want;
        searchedAt = System.nanoTime();
        String path = chosenPath();
        WORK.execute(() -> {
            found = BrowserFinder.find(path);
            searched = true;
        });
    }

    // ------------------------------------------------------------------ the browser process

    /** A running browser. */
    static final class Link implements Cdp.Session {
        final Cdp cdp;
        final BrowserProcess process;
        String userAgent = "";
        private final Map<String, String> attached = new ConcurrentHashMap<>();
        private final Map<String, java.util.function.Consumer<String>> expected = new ConcurrentHashMap<>();
        private final Map<String, BrowserView.Page> pages = new ConcurrentHashMap<>();

        Link(BrowserProcess process) throws IOException {
            this.process = process;
            this.cdp = new Cdp(process.port, process.path, this, () -> ended(this));
        }

        CompletableFuture<JsonObject> send(String method, Object... params) {
            return cdp.send(null, method, Cdp.params(params));
        }

        /** Opens a tab and hands over its session id. */
        void open(int w, int h, @Nullable String context, java.util.function.BiConsumer<String, String> ready, java.util.function.Consumer<Throwable> failed) {
            JsonObject p = Cdp.params("url", "about:blank", "newWindow", true, "width", w, "height", h);
            if (context != null) {
                p.addProperty("browserContextId", context);
            }
            cdp.send(null, "Target.createTarget", p).whenComplete((r, e) -> {
                if (e != null) {
                    failed.accept(e);
                    return;
                }
                String target = r.get("targetId").getAsString();
                synchronized (attached) {
                    String s = attached.remove(target);
                    if (s == null) {
                        expected.put(target, x -> ready.accept(target, x));
                        return;
                    }
                    ready.accept(target, s);
                }
            });
        }

        void track(String target, @Nullable BrowserView.Page page) {
            if (page == null) {
                pages.remove(target);
            } else {
                pages.put(target, page);
            }
        }

        @Override
        public void event(String method, JsonObject p) {
            switch (method) {
                case "Target.attachedToTarget" -> {
                    JsonObject info = p.getAsJsonObject("targetInfo");
                    String target = info.get("targetId").getAsString();
                    String session = p.get("sessionId").getAsString();
                    BrowserView.Page opener = info.has("openerId") ? pages.get(info.get("openerId").getAsString()) : null;
                    if (opener != null) {
                        opener.popup(target, session);
                        return;
                    }
                    synchronized (attached) {
                        var c = expected.remove(target);
                        if (c != null) {
                            c.accept(session);
                        } else {
                            attached.put(target, session);
                        }
                    }
                }
                case "Target.detachedFromTarget" -> {
                    if (p.has("targetId")) {
                        String t = p.get("targetId").getAsString();
                        attached.remove(t);
                        BrowserView.Page page = pages.remove(t);
                        if (page != null) {
                            page.gone();
                        }
                    }
                }
                case "Target.targetInfoChanged" -> {
                    JsonObject info = p.getAsJsonObject("targetInfo");
                    BrowserView.Page page = pages.get(info.get("targetId").getAsString());
                    if (page != null) {
                        page.info(info);
                    }
                }
                case "Browser.downloadWillBegin" -> {
                    String name = p.has("suggestedFilename") ? p.get("suggestedFilename").getAsString() : "file";
                    String frame = p.has("frameId") ? p.get("frameId").getAsString() : "";
                    BrowserView.Page page = pages.get(frame);
                    for (BrowserView v : VIEWS) {
                        if (page != null ? v.owns(page) : v.recentlyUsed()) {
                            v.say("Downloads are off in game: " + name);
                        }
                    }
                }
                default -> {
                }
            }
        }

        void quit(long ms) {
            send("Browser.close");
            process.finish(ms);
            cdp.close();
        }
    }

    /** The running browser, started if needed. */
    static synchronized CompletableFuture<Link> link() {
        if (link != null && !(link.isDone() && (link.isCompletedExceptionally() || link.join().cdp.closed()))) {
            return link;
        }
        hook();
        String path = chosenPath();
        link = CompletableFuture.supplyAsync(() -> launch(path), WORK);
        return link;
    }

    private static Link launch(String path) {
        try {
            Process window = signIn;
            if (window != null && window.isAlive()) {
                throw new IOException("Close the sign-in window first, then reload");
            }
            Path browser = BrowserFinder.find(path);
            found = browser;
            searched = true;
            if (browser == null) {
                throw new IOException(unavailableReason());
            }
            long t0 = System.nanoTime();
            Path profile = BrowserProcess.profileFor(browser, profileDir());
            BrowserProcess p = BrowserProcess.start(browser, profile, testSwitches(), watchdogClassPath());
            Link l;
            try {
                l = new Link(p);
            } catch (IOException e) {
                p.finish(0);
                throw e;
            }
            JsonObject v = l.send("Browser.getVersion").get(10, TimeUnit.SECONDS);
            l.userAgent = v.get("userAgent").getAsString();
            l.send("Browser.setDownloadBehavior", "behavior", "deny", "eventsEnabled", true);
            for (String perm : new String[]{"geolocation", "notifications", "camera", "microphone", "midi", "clipboard-read", "screen-wake-lock",
                    "local-fonts", "window-management", "idle-detection", "storage-access", "local-network-access", "background-sync"}) {
                l.send("Browser.setPermission", "permission", Cdp.params("name", perm), "setting", "denied");
            }
            l.send("Target.setDiscoverTargets", "discover", true, "filter", pagesOnly());
            l.send("Target.setAutoAttach", "autoAttach", true, "waitForDebuggerOnStart", true, "flatten", true, "filter", pagesOnly())
                    .get(10, TimeUnit.SECONDS);
            LOG.info("Browser {} started in {} ms (process {})", v.get("product").getAsString(), (System.nanoTime() - t0) / 1_000_000, p.pid());
            return l;
        } catch (IOException e) {
            LOG.warn("The browser could not be started: {}", e.getMessage());
            throw new CompletionException(e);
        } catch (InterruptedException | java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
            throw new CompletionException(new IOException("The browser did not answer", e));
        }
    }

    private static JsonArray pagesOnly() {
        JsonArray a = new JsonArray();
        a.add(Cdp.params("type", "page"));
        return a;
    }

    private static Path profileDir() {
        return Aqua.config().dir().resolve("browser").toAbsolutePath();
    }

    /** The mod's own jar (or class folders in development), so the watchdog runs without the game. */
    @Nullable
    private static String watchdogClassPath() {
        var origin = FabricLoader.getInstance().getModContainer("aqua").map(c -> c.getOrigin()).orElse(null);
        if (origin == null || origin.getKind() != ModOrigin.Kind.PATH) {
            return null;
        }
        String cp = origin.getPaths().stream().map(p -> p.toAbsolutePath().toString()).collect(Collectors.joining(File.pathSeparator));
        String name = "/" + BrowserWatchdog.class.getName().replace('.', '/') + ".class";
        return BrowserWatchdog.class.getResource(name) != null ? cp : null;
    }

    private static void hook() {
        if (hooked) {
            return;
        }
        hooked = true;
        SurfaceQueue.beforeWorld("web", WebEngine::frame);
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> stop(2500));
    }

    /** The connection to a browser ended: by us, or because it crashed or was closed. */
    private static void ended(Link l) {
        synchronized (WebEngine.class) {
            if (link != null && link.isDone() && !link.isCompletedExceptionally() && link.join() == l) {
                link = null;
            }
        }
        for (BrowserView v : VIEWS) {
            v.browserEnded(l);
        }
        WORK.execute(() -> l.process.finish(1500));
    }

    /** Closes the browser. Pages that are still open start it again when they are reloaded. */
    static void stop(long waitMs) {
        CompletableFuture<Link> f;
        synchronized (WebEngine.class) {
            f = link;
            link = null;
        }
        if (f != null && f.isDone() && !f.isCompletedExceptionally()) {
            f.join().quit(waitMs);
        } else if (f != null) {
            f.thenAccept(l -> l.quit(waitMs));
        }
    }

    public static boolean running() {
        CompletableFuture<Link> f = link;
        return f != null && f.isDone() && !f.isCompletedExceptionally() && !f.join().cdp.closed();
    }

    /** Pictures received and decoded so far, of all pages (for the in-game tests). */
    public static long picturesDecoded() {
        return WebTexture.DECODED.get();
    }

    /** Process ids of the browser and its watchdog, or an empty array (for the in-game tests). */
    public static long[] processes() {
        CompletableFuture<Link> f = link;
        return running() ? new long[]{f.join().process.pid(), f.join().process.watchdogPid()} : new long[0];
    }

    // ------------------------------------------------------------------ pages

    /**
     * Opens a page.
     *
     * @param mobile ask sites for their phone version (touch scrolling, narrow layout)
     */
    public static WebView open(String url, int width, int height, float deviceScale, boolean mobile) {
        if (VIEWS.size() >= MAX_VIEWS) {
            throw new IllegalStateException("Too many pages are open");
        }
        hook();
        BrowserView v = new BrowserView(url, width, height, deviceScale, mobile);
        VIEWS.add(v);
        v.start();
        return v;
    }

    static void adopt(BrowserView v) {
        VIEWS.add(v);
    }

    static void forget(BrowserView v) {
        VIEWS.remove(v);
        unusedSince = System.nanoTime();
    }

    /** Open pages, oldest first. */
    public static List<WebView> views() {
        return List.copyOf(VIEWS);
    }

    static void background(Runnable r) {
        WORK.execute(r);
    }

    static void after(long ms, Runnable r) {
        WORK.schedule(r, ms, TimeUnit.MILLISECONDS);
    }

    /** Runs on the render thread before the next frame. */
    static void later(Runnable r) {
        synchronized (LATER) {
            LATER.add(r);
        }
    }

    /** Start of every frame: uploads new pictures, sends collected input, and lets unused pages and the browser go. */
    private static void frame() {
        List<Runnable> now = List.of();
        synchronized (LATER) {
            if (!LATER.isEmpty()) {
                now = List.copyOf(LATER);
                LATER.clear();
            }
        }
        now.forEach(Runnable::run);
        for (BrowserView v : VIEWS) {
            v.frameTick();
        }
        long t = System.nanoTime();
        if (t - lastSweep > 1_000_000_000L) {
            lastSweep = t;
            boolean used = false;
            for (BrowserView v : VIEWS) {
                v.maybeSleep(Math.max(60_000, idleMs()));
                used |= !v.asleep();
            }
            if (used) {
                unusedSince = t;
            } else if (running() && t - unusedSince > idleMs() * 1_000_000L) {
                LOG.info("Browser stopped: no page open for a while");
                WORK.execute(() -> stop(2500));
                unusedSince = t;
            }
        }
    }

    // ------------------------------------------------------------------ signing in, clearing

    /**
     * Opens Aqua's browser profile in an ordinary window, where the player can sign in to sites
     * themselves. In-game pages pause until that window is closed, then stay signed in.
     */
    public static void openSignInWindow(String url) {
        for (BrowserView v : VIEWS) {
            v.sleep();
        }
        String path = chosenPath();
        WORK.execute(() -> {
            try {
                stop(4000);
                Path browser = BrowserFinder.find(path);
                if (browser == null) {
                    say("Web Browser", unavailableReason());
                    return;
                }
                signIn = BrowserProcess.openWindow(browser, BrowserProcess.profileFor(browser, profileDir()), url, testSwitches());
                say("Web Browser", "Sign in in the window that opened, then close it. Your page comes back by itself");
                signIn.onExit().thenRun(() -> later(() -> VIEWS.forEach(BrowserView::wake)));
            } catch (IOException e) {
                LOG.warn("The sign-in window could not be opened", e);
                say("Web Browser", "The window could not be opened");
            }
        });
    }

    /** Deletes cookies, sign-ins and stored site data. */
    public static void clearData() {
        for (BrowserView v : List.copyOf(VIEWS)) {
            v.sleep();
        }
        WORK.execute(() -> {
            stop(4000);
            Process window = signIn;
            if (window != null && window.isAlive()) {
                say("Web Browser", "Close the sign-in window first");
                return;
            }
            Path dir = profileDir();
            try {
                if (java.nio.file.Files.exists(dir)) {
                    try (var walk = java.nio.file.Files.walk(dir)) {
                        for (Path p : walk.sorted(java.util.Comparator.reverseOrder()).toList()) {
                            java.nio.file.Files.deleteIfExists(p);
                        }
                    }
                }
                say("Web Browser", "Cookies, sign-ins and site data deleted");
            } catch (IOException e) {
                LOG.warn("Browser data could not be deleted", e);
                say("Web Browser", "Some data is still in use. Try again in a moment");
            }
        });
    }

    static void say(String title, String text) {
        MinecraftClient.getInstance().execute(() -> Aqua.notifications().info(title, text));
    }
}
