package dev.aqua.gametest.sections;

import dev.aqua.client.web.WebAddress;
import dev.aqua.client.web.WebDialog;
import dev.aqua.client.web.WebEngine;
import dev.aqua.client.web.WebMedia;
import dev.aqua.client.web.WebMini;
import dev.aqua.client.web.WebScreen;
import dev.aqua.client.web.WebView;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

/** The in-game browser against pages served by the test itself. */
@SuppressWarnings("UnstableApiUsage")
public final class BrowserSection extends Section {
    private WebTestServer server;
    private WebView view;

    @Override
    protected void run() {
        addresses();
        if (System.getenv("AQUA_BROWSER") == null) {
            pass("Browser: no test browser given (AQUA_BROWSER); page checks skipped");
            return;
        }
        int before = problems();
        try (WebTestServer s = new WebTestServer()) {
            server = s;
            WebAddress.allowLoopback(s.port());
            pages();
            window();
            realSites();
            for (String f : failures) {
                System.out.println("[browser] FAILED " + f);
            }
            check(failures.isEmpty(), "Browser: " + failures.size() + " failed checks " + failures);
            noProblemsSince(before, "Browser");
        } catch (IOException e) {
            expect(false, "Browser test server: " + e);
        }
    }

    private final java.util.List<String> failures = new java.util.ArrayList<>();

    /** Like check, but the section goes on and fails at its end, so one run shows everything that is wrong. */
    private void expect(boolean ok, String what) {
        if (ok) {
            pass(what);
        } else {
            failures.add(what);
        }
    }

    private void addresses() {
        expect(WebAddress.resolve("tiktok.com").equals("https://tiktok.com") && WebAddress.resolve("youtube.com/shorts").equals("https://youtube.com/shorts")
                && WebAddress.resolve("how to pvp").startsWith("https://www.google.com/search?q=how+to+pvp")
                && WebAddress.resolve("steve").contains("/search?q=steve"), "Browser: addresses and searches are told apart");
        boolean blocked = true;
        for (String a : new String[]{"file:///etc/passwd", "chrome://settings", "javascript:alert(1)", "http://localhost:80", "http://192.168.1.1/admin",
                "http://10.0.0.5", "http://[::1]/", "http://2130706433/", "http://0x7f.1/", "http://router.local", "http://user@127.0.0.1/", "http://127.0.0.1:9"}) {
            boolean no = WebAddress.refusal(WebAddress.resolve(a)) != null;
            if (!no) {
                System.out.println("not refused: " + a);
            }
            blocked &= no;
        }
        expect(blocked, "Browser: files, browser pages, this computer and the home network are refused");
        expect(WebAddress.refusal("https://www.youtube.com/watch?v=1") == null, "Browser: ordinary sites are allowed");
    }

    private void on(Consumer<WebView> c) {
        context.runOnClient(mc -> c.accept(view));
    }

    private <T> T get(Function<WebView, T> f) {
        return context.computeOnClient(mc -> f.apply(view));
    }

    /** Waits until something holds, at most {@code seconds}. */
    private boolean until(double seconds, BooleanSupplier b) {
        long end = System.nanoTime() + (long) (seconds * 1e9);
        while (System.nanoTime() < end) {
            if (b.getAsBoolean()) {
                return true;
            }
            context.waitTick();
        }
        return b.getAsBoolean();
    }

    private void click(double x, double y) {
        on(v -> v.mouseDown(x, y, 0));
        ticks(2);
        on(v -> v.mouseUp(x, y, 0));
    }

    private void pages() {
        view = context.computeOnClient(mc -> WebEngine.open(server.url("/"), 390, 780, 2f, true));
        expect(until(40, () -> get(v -> v.frame() > 3 && !v.loading())), "Browser: a page opens and sends pictures" + detail());
        long[] pids = WebEngine.processes();
        expect(until(5, () -> server.logged("size 390x780 2 touch 5")), "Browser: phone layout, 390x780 at 2x with touch " + server.log);
        expect(server.agents.stream().anyMatch(a -> a.contains("Android") && a.contains("Mobile")), "Browser: sites are asked for their phone version");
        expect(until(5, () -> get(v -> size(v)).equals("780x1560")), "Browser: pictures are drawn at full sharpness (" + get(BrowserSection::size) + ")");

        // Speed and load of a page that changes every frame.
        long f0 = get(WebView::frame), d0 = WebEngine.picturesDecoded(), t0 = System.nanoTime(), c0 = cpu(pids);
        ticks(100);
        double sec = (System.nanoTime() - t0) / 1e9;
        double fps = (get(WebView::frame) - f0) / sec, received = (WebEngine.picturesDecoded() - d0) / sec;
        int game = context.computeOnClient(mc -> mc.getCurrentFps());
        System.out.printf("[browser] phone page: %.1f pictures/s received, %.1f shown, browser CPU %.0f%% of one core, game %d fps%n", received, fps, (cpu(pids) - c0) / 1e7 / sec, game);
        expect(received > 15 && fps > Math.min(15, game * 0.7),
                String.format("Browser: animation at %.1f pictures a second, %.1f shown by the game at %d fps", received, fps, game));

        // Typing: a key press as the game delivers it (key, then character), then a paste.
        click(100, 385);
        expect(until(5, () -> get(WebView::editing)), "Browser: knows when a text field is in use");
        on(v -> {
            v.key(GLFW.GLFW_KEY_H, GLFW.GLFW_MOD_SHIFT, true);
            v.type("H");
            v.key(GLFW.GLFW_KEY_H, GLFW.GLFW_MOD_SHIFT, false);
            v.type("i é");
        });
        expect(until(5, () -> server.logged("input Hi é")), "Browser: typing reaches the page");
        expect(server.logged("key H KeyH 72") && server.log.stream().filter(l -> l.startsWith("key H")).count() == 1, "Browser: one key event per key " + server.log);
        context.runOnClient(mc -> mc.keyboard.setClipboard(" pasted"));
        on(v -> v.key(GLFW.GLFW_KEY_V, GLFW.GLFW_MOD_CONTROL, true));
        expect(until(5, () -> server.logged("input Hi é pasted")), "Browser: paste");
        on(v -> {
            v.key(GLFW.GLFW_KEY_BACKSPACE, 0, true);
            v.key(GLFW.GLFW_KEY_BACKSPACE, 0, false);
        });
        expect(until(5, () -> server.logged("input Hi é paste") && server.log.get(server.log.size() - 1).endsWith("paste")), "Browser: Backspace");
        on(v -> v.key(GLFW.GLFW_KEY_A, GLFW.GLFW_MOD_CONTROL, true));
        ticks(4);
        on(v -> v.key(GLFW.GLFW_KEY_C, GLFW.GLFW_MOD_CONTROL, true));
        expect(until(5, () -> "Hi é paste".equals(context.computeOnClient(mc -> mc.keyboard.getClipboard()))), "Browser: select all and copy to the game's clipboard");

        click(60, 445);
        expect(until(5, () -> server.logged("click 60,445 touch")), "Browser: taps land where they should " + server.log.get(server.log.size() - 1));

        // Wheel, drag and flick.
        on(v -> v.scroll(200, 500, 0, 240));
        expect(until(5, () -> server.logged("scroll 240")), "Browser: wheel scrolling by the asked distance");
        // A real finger moves many times a second; ticks of a busy test computer can be far apart.
        on(v -> {
            v.mouseDown(200, 600, 0);
            for (int i = 1; i <= 6; i++) {
                java.util.concurrent.locks.LockSupport.parkNanos(16_000_000L);
                v.mouseMove(200, 600 - i * 40);
            }
            v.mouseUp(200, 360, 0);
        });
        until(3, () -> lastScroll() > 500);
        ticks(30);
        int end = lastScroll();
        expect(end > 500, "Browser: dragging scrolls and a flick glides on (to " + end + ")");
        on(v -> v.run("scrollTo(0,0)"));
        ticks(6);

        // Links, back and forward, a new tab and back from it.
        click(60, 505);
        expect(until(8, () -> server.logged("two") && get(v -> v.title().equals("Second") && v.canGoBack())), "Browser: links, title and history");
        on(WebView::back);
        expect(until(8, () -> get(v -> v.title().equals("Aqua test page") && v.canGoForward() && !v.canGoBack())), "Browser: back");
        ticks(10);
        click(165, 505);
        expect(until(8, () -> get(v -> v.title().equals("Pop-up"))), "Browser: a new tab opens in the same view " + get(WebView::title));
        expect(until(5, () -> server.logged("pop 390")), "Browser: the new tab has the phone layout too " + server.log.get(server.log.size() - 1));
        on(WebView::back);
        expect(until(5, () -> get(v -> v.title().equals("Aqua test page"))), "Browser: back returns from it");

        // Questions and downloads.
        on(v -> v.navigate(server.url("/dialogs")));
        until(8, () -> get(v -> v.title().equals("Dialogs") && !v.loading()));
        click(100, 100);
        expect(until(5, () -> get(v -> v.dialog() != null && v.dialog().kind() == WebDialog.Kind.CONFIRM)), "Browser: a page's question is shown");
        on(v -> v.dialog().answer(true, null));
        expect(until(5, () -> get(v -> v.dialog() != null && v.dialog().kind() == WebDialog.Kind.PROMPT && v.dialog().defaultText().equals("Steve"))), "Browser: prompt");
        on(v -> v.dialog().answer(true, "Alex"));
        expect(until(5, () -> server.logged("answers true Alex")), "Browser: answers reach the page");
        click(100, 250);
        expect(until(5, () -> get(v -> v.notice() != null && v.notice().contains("secret.zip"))), "Browser: downloads are refused with a message");

        // Where pages may not go.
        on(v -> v.navigate(server.url("/escape?http://127.0.0.1:9/")));
        expect(until(8, () -> get(v -> v.error() != null)), "Browser: a page cannot lead to this computer (" + get(WebView::error) + ")");
        on(v -> v.navigate("chrome://version"));
        expect(get(v -> v.error() != null && !v.url().startsWith("chrome")), "Browser: browser pages stay closed");

        // Video.
        on(v -> v.navigate(server.url("/video")));
        until(8, () -> get(v -> v.title().equals("Video") && !v.loading()));
        on(v -> v.setVolume(0.5f));
        click(80, 300);
        expect(until(6, () -> get(v -> v.media() != null && v.media().playing() && v.media().hasPicture())), "Browser: playing video is recognised");
        WebMedia m = get(WebView::media);
        expect(Math.abs(m.x() - 15) < 2 && Math.abs(m.y() - 60) < 2 && Math.abs(m.width() - 360) < 2, "Browser: and where it is on the page " + m);
        expect(until(5, () -> server.logged("page volume 0.8 muted false")), "Browser: volume is applied without the page noticing");
        on(WebView::playPause);
        expect(until(6, () -> get(v -> v.media() != null && !v.media().playing())), "Browser: pause from the game");
        on(WebView::playPause);
        until(6, () -> get(v -> v.media() != null && v.media().playing()));
        click(280, 300);
        expect(until(6, () -> server.logged("full 390x780")), "Browser: full-screen video keeps the page's size " + server.log.get(server.log.size() - 1));
        ticks(10);
        expect(get(v -> size(v)).equals("780x1560"), "Browser: full-screen picture size " + get(BrowserSection::size));
        on(v -> v.run("document.exitFullscreen()"));

        // Hidden pages rest.
        on(v -> v.setVisible(false));
        expect(until(5, () -> server.logged("visibility hidden")), "Browser: hidden pages are told so");
        long h = get(WebView::frame);
        ticks(20);
        expect(get(WebView::frame) - h <= 1, "Browser: hidden pages send no pictures");
        on(v -> v.setVisible(true));
        expect(until(5, () -> get(WebView::frame) > h + 5), "Browser: and carry on when shown");
        on(v -> v.resize(500, 400, 1.5f));
        expect(until(6, () -> get(v -> size(v)).equals("750x600")), "Browser: resizing (" + get(BrowserSection::size) + ")");

        // A crashed browser is noticed and starts again.
        ProcessHandle.of(pids[0]).ifPresent(ProcessHandle::destroyForcibly);
        expect(until(8, () -> get(v -> v.error() != null)), "Browser: a stopped browser is noticed (" + get(WebView::error) + ")");
        long g = get(WebView::frame);
        on(WebView::reload);
        expect(until(30, () -> get(v -> v.error() == null && v.title().equals("Video") && v.frame() > g)), "Browser: reload starts it again");
        ticks(20);
        expect(ProcessHandle.of(pids[1]).map(p -> !p.isAlive()).orElse(true), "Browser: the old watchdog is gone");
        on(WebView::close);
        expect(context.computeOnClient(mc -> WebEngine.views().isEmpty()), "Browser: closing a page lets it go");
    }

    // ------------------------------------------------------------------ the browser window and the mini player

    private WebScreen screen() {
        return context.computeOnClient(mc -> mc.currentScreen instanceof WebScreen w ? w : null);
    }

    private boolean page(java.util.function.Predicate<WebView> p) {
        return context.computeOnClient(mc -> mc.currentScreen instanceof WebScreen w && w.page() != null && p.test(w.page()));
    }

    private void point(double cssX, double cssY) {
        double[] at = context.computeOnClient(mc -> {
            WebScreen w = (WebScreen) mc.currentScreen;
            float[] r = w.pageRect();
            double g = mc.getWindow().getScaleFactor();
            return new double[]{(r[0] + cssX / w.page().width() * r[2]) * g, (r[1] + cssY / w.page().height() * r[3]) * g};
        });
        context.getInput().setCursorPos(at[0], at[1]);
        ticks(2);
    }

    private void press() {
        context.getInput().pressMouse(0);
        ticks(2);
    }

    private void open(String address) {
        context.getInput().holdControl();
        context.getInput().pressKey(GLFW.GLFW_KEY_L);
        context.getInput().releaseControl();
        ticks(1);
        context.getInput().typeChars(address);
        ticks(1);
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
    }

    private void window() {
        dev.aqua.client.web.cdp.PageScripts.testHost = "127.0.0.1";
        context.runOnClient(mc -> WebScreen.open());
        ticks(12);
        shot("browser_start");
        open(server.url("/"));
        expect(until(20, () -> page(v -> v.frame() > 3 && !v.loading() && v.title().equals("Aqua test page"))), "Web Browser: an address typed in the bar opens");
        ticks(12);
        String want = context.computeOnClient(mc -> {
            WebScreen w = (WebScreen) mc.currentScreen;
            double g = mc.getWindow().getScaleFactor();
            return Math.round(w.pageRect()[2] * g) + "x" + Math.round(w.pageRect()[3] * g);
        });
        expect(until(5, () -> page(v -> size(v).equals(want))), "Web Browser: one page pixel per screen pixel (" + want + ")");
        server.log.clear();
        point(100, 445);
        press();
        expect(until(5, () -> server.logged("click 100,445 mouse") || server.logged("click 99,445 mouse") || server.logged("click 100,444 mouse")),
                "Web Browser: clicks land where they should " + server.log);
        point(100, 385);
        press();
        context.getInput().typeChars("glass");
        expect(until(5, () -> server.logged("input glass")), "Web Browser: typing " + server.log);
        context.getInput().scroll(-2);
        expect(until(5, () -> server.logged("scroll")), "Web Browser: the wheel scrolls");
        context.getInput().scroll(9);
        ticks(8);
        shot("browser_page");
        point(165, 505);
        press();
        expect(until(8, () -> page(v -> v.title().equals("Pop-up")) && screen().tabs() == 2), "Web Browser: links that open a new tab do");
        open(server.url("/dialogs"));
        until(8, () -> page(v -> v.title().equals("Dialogs") && !v.loading()));
        point(100, 100);
        press();
        until(5, () -> page(v -> v.dialog() != null));
        ticks(4);
        shot("browser_question");
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        until(5, () -> page(v -> v.dialog() != null && v.dialog().kind() == WebDialog.Kind.PROMPT));
        ticks(4);
        context.getInput().typeChars("Alex");
        shot("browser_prompt");
        context.getInput().pressKey(GLFW.GLFW_KEY_ENTER);
        expect(until(5, () -> server.logged("answers true Alex")), "Web Browser: questions are answered with the keyboard " + server.log);
        open(server.url("/missing"));
        ticks(20);
        open("http://192.168.1.1");
        expect(until(5, () -> page(v -> v.error() != null)), "Web Browser: a home network address is refused");
        ticks(5);
        shot("browser_refused");

        // A player that gives up, as YouTube's does: the page is left alone, and the game offers to carry on.
        context.setScreen(() -> null);
        context.runOnClient(mc -> WebScreen.open());
        open(server.url("/watch?v=abc&t=1s"));
        expect(until(10, () -> server.logged("watch ?v=abc&t=1s native true")), "Web Browser: a page of a player that checks is left untouched");
        expect(until(12, () -> page(WebView::stopped)), "Web Browser: a video player that gave up is noticed");
        ticks(6);
        shot("browser_stopped");
        int seen = server.log.size();
        context.runOnClient(mc -> dev.aqua.client.web.WebRescue.carryOn(((WebScreen) mc.currentScreen).page()));
        expect(until(8, () -> server.log.size() > seen && !page(WebView::stopped)), "Web Browser: one press loads it again " + server.log.get(server.log.size() - 1));
        dev.aqua.client.web.cdp.PageScripts.testHost = "";

        // Video, then the mini player while walking.
        open(server.url("/video"));
        until(8, () -> page(v -> v.title().equals("Video") && !v.loading()));
        point(100, 300);
        press();
        expect(until(6, () -> page(v -> v.media() != null && v.media().playing() && v.media().hasPicture())), "Web Browser: video plays");
        ticks(6);
        shot("browser_video");
        context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
        ticks(3);
        expect(context.computeOnClient(mc -> mc.currentScreen == null), "Web Browser: Escape closes the window");
        WebView v = context.computeOnClient(mc -> WebEngine.views().stream().filter(WebView::visible).findFirst().orElse(null));
        expect(v != null && context.computeOnClient(mc -> WebMini.pinned(v)), "Mini Player: a playing video moves to the corner");
        long f = context.computeOnClient(mc -> v.frame());
        double x0 = context.computeOnClient(mc -> mc.player.getX() + mc.player.getZ());
        context.getInput().holdKeyFor(o -> o.forwardKey, 20);
        expect(context.computeOnClient(mc -> v.frame()) > f + 3 && Math.abs(context.computeOnClient(mc -> mc.player.getX() + mc.player.getZ()) - x0) > 1,
                "Mini Player: keeps playing while you walk");
        shot("browser_mini");
        set("web_mini", "only_video", "false");
        ticks(6);
        shot("browser_mini_page");
        set("web_mini", "only_video", "true");
        context.runOnClient(mc -> WebMini.unpin());
        ticks(2);
        expect(context.computeOnClient(mc -> !v.visible()), "Mini Player: closed pages rest");
        context.runOnClient(mc -> WebEngine.views().forEach(WebView::close));
    }

    /** Real sites, if this computer can reach them: reported, not required. */
    private void realSites() {
        for (String site : new String[]{"google.com", "youtube.com", "tiktok.com", "instagram.com"}) {
            context.runOnClient(mc -> WebScreen.open(site));
            view = context.computeOnClient(mc -> ((WebScreen) mc.currentScreen).page());
            until(20, () -> get(v -> v.frame() > 2 && !v.loading() || v.error() != null));
            ticks(30);
            shot("browser_site_" + site.replace(".com", ""));
            System.out.println("[browser] SITE " + site + ": url " + get(WebView::url) + ", title " + get(WebView::title) + ", error " + get(WebView::error));
            context.runOnClient(mc -> mc.setScreen(null));
            on(WebView::close);
        }
    }

    private int lastScroll() {
        for (int i = server.log.size() - 1; i >= 0; i--) {
            if (server.log.get(i).startsWith("scroll ")) {
                return Integer.parseInt(server.log.get(i).substring(7));
            }
        }
        return 0;
    }

    private static String size(WebView v) {
        if (v.texture() == null) {
            return "none";
        }
        var t = net.minecraft.client.MinecraftClient.getInstance().getTextureManager().getTexture(v.texture()).getGlTexture();
        return t.getWidth(0) + "x" + t.getHeight(0);
    }

    private String detail() {
        return " (" + get(v -> v.url() + ", error " + v.error() + ", frames " + v.frame() + ", loading " + v.loading()) + ")";
    }

    /** Processor time of the browser and its helpers so far, in nanoseconds. */
    private static long cpu(long[] pids) {
        return pids.length == 0 ? 0 : ProcessHandle.of(pids[0]).map(p -> java.util.stream.Stream.concat(java.util.stream.Stream.of(p), p.descendants())
                .mapToLong(h -> h.info().totalCpuDuration().map(java.time.Duration::toNanos).orElse(0L)).sum()).orElse(0L);
    }
}
