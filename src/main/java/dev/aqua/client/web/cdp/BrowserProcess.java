package dev.aqua.client.web.cdp;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * The hidden browser: starts it with Aqua's own profile, finds its loopback port and makes sure it
 * ends with the game ({@link BrowserWatchdog}, a shutdown hook, and a record on disk that lets the
 * next start stop a leftover one).
 */
public final class BrowserProcess {
    private static final Logger LOG = LoggerFactory.getLogger("Aqua browser");
    private static final String RECORD = "aqua-process.json";

    private final Process process;
    private final Path profile;
    @Nullable private final Process watchdog;
    private final Thread hook = new Thread(this::kill, "Aqua browser stop");
    public final int port;
    public final String path;

    private BrowserProcess(Process process, Path profile, @Nullable Process watchdog, int port, String path) {
        this.process = process;
        this.profile = profile;
        this.watchdog = watchdog;
        this.port = port;
        this.path = path;
        Runtime.getRuntime().addShutdownHook(hook);
    }

    /** The profile folder for this browser; one that another running game uses is skipped. */
    public static Path profileFor(Path browser, Path wanted) throws IOException {
        Path base = !BrowserFinder.windows() && !BrowserFinder.mac() && BrowserFinder.isSnap(browser)
                ? Path.of(System.getProperty("user.home"), "snap", "chromium", "common", "aqua-browser") : wanted;
        for (int i = 1; i < 6; i++) {
            Path p = i == 1 ? base : base.resolveSibling(base.getFileName() + "-" + i);
            if (clearLeftover(p)) {
                Files.createDirectories(p);
                return p;
            }
        }
        throw new IOException("The browser profile is in use by other games");
    }

    /** Stops a browser left by a game that is gone. False if the profile belongs to another running game. */
    private static boolean clearLeftover(Path profile) {
        Path record = profile.resolve(RECORD);
        if (!Files.exists(record)) {
            return true;
        }
        try {
            JsonObject o = JsonParser.parseString(Files.readString(record)).getAsJsonObject();
            long game = o.get("game").getAsLong();
            if (game != ProcessHandle.current().pid() && BrowserWatchdog.alive(game, o.get("gameStart").getAsLong()) != null) {
                return false;
            }
            ProcessHandle h = BrowserWatchdog.alive(o.get("pid").getAsLong(), o.get("start").getAsLong());
            if (h != null) {
                LOG.info("Stopping a browser left over from an earlier game");
                BrowserWatchdog.kill(h);
                h.onExit().get(3, TimeUnit.SECONDS);
            }
        } catch (Exception e) {
            LOG.warn("The old browser record could not be read: {}", e.toString());
        }
        try {
            Files.deleteIfExists(record);
        } catch (IOException ignored) {
            // overwritten on start
        }
        return true;
    }

    /** Switches every launch uses, also the visible sign-in window (cookies must stay readable to both). */
    private static List<String> base(Path browser, Path profile) {
        List<String> a = new ArrayList<>(List.of(browser.toString(), "--user-data-dir=" + profile, "--no-first-run", "--no-default-browser-check",
                "--disable-sync", "--hide-crash-restore-bubble", "--disable-features=Translate,MediaRouter,GlobalMediaControls"));
        if (!BrowserFinder.windows() && !BrowserFinder.mac()) {
            a.add("--password-store=basic");
        }
        return a;
    }

    /**
     * Starts the browser without a window. Blocks until it answers (a second or two).
     *
     * @param extra     more switches (tests only)
     * @param classPath where {@link BrowserWatchdog} can be loaded from, or null to go without
     */
    public static BrowserProcess start(Path browser, Path profile, List<String> extra, @Nullable String classPath) throws IOException {
        Path portFile = profile.resolve("DevToolsActivePort");
        Files.deleteIfExists(portFile);
        List<String> args = base(browser, profile);
        args.addAll(List.of("--headless=new", "--remote-debugging-port=0", "--force-device-scale-factor=1", "--force-color-profile=srgb",
                "--window-size=800,900", "--disable-backgrounding-occluded-windows", "--disable-renderer-backgrounding"));
        args.addAll(extra);
        args.add("about:blank");
        ProcessBuilder b = new ProcessBuilder(args);
        b.redirectErrorStream(true);
        b.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        Process p = b.start();
        p.getOutputStream().close();
        ProcessHandle self = ProcessHandle.current();
        long start = started(p.toHandle());
        JsonObject o = Cdp.params("pid", p.pid(), "start", start, "game", self.pid(), "gameStart", started(self));
        Files.writeString(profile.resolve(RECORD), o.toString());
        Process dog = classPath != null ? watchdog(p.pid(), start, classPath) : null;
        try {
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(25);
            while (System.nanoTime() < deadline) {
                if (!p.isAlive()) {
                    throw new IOException("The browser closed right after starting (code " + p.exitValue() + ")");
                }
                if (Files.exists(portFile)) {
                    String[] lines = Files.readString(portFile).split("\\R");
                    if (lines.length >= 2 && !lines[1].isBlank()) {
                        return new BrowserProcess(p, profile, dog, Integer.parseInt(lines[0].trim()), lines[1].trim());
                    }
                }
                Thread.sleep(40);
            }
            throw new IOException("The browser did not start in time");
        } catch (IOException | RuntimeException e) {
            BrowserWatchdog.kill(p.toHandle());
            dismiss(dog);
            throw e;
        } catch (InterruptedException e) {
            BrowserWatchdog.kill(p.toHandle());
            dismiss(dog);
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted");
        }
    }

    /** Opens the same profile in an ordinary window, for signing in to sites. */
    public static Process openWindow(Path browser, Path profile, String url, List<String> extra) throws IOException {
        List<String> args = base(browser, profile);
        args.addAll(extra);
        args.add("--new-window");
        args.add(url);
        Process p = new ProcessBuilder(args).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        p.getOutputStream().close();
        return p;
    }

    private static long started(ProcessHandle h) {
        return h.info().startInstant().map(java.time.Instant::toEpochMilli).orElse(0L);
    }

    @Nullable
    private static Process watchdog(long pid, long start, String classPath) {
        String java = Path.of(System.getProperty("java.home"), "bin", BrowserFinder.windows() ? "javaw.exe" : "java").toString();
        if (!new File(java).exists()) {
            java = ProcessHandle.current().info().command().orElse(null);
            if (java == null) {
                return null;
            }
        }
        try {
            ProcessBuilder b = new ProcessBuilder(java, "-Xmx12m", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-cp", classPath,
                    BrowserWatchdog.class.getName(), Long.toString(pid), Long.toString(start));
            b.environment().keySet().removeAll(List.of("JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS", "JDK_JAVA_OPTIONS"));
            return b.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        } catch (IOException e) {
            LOG.warn("The browser watchdog could not start; a leftover browser is stopped at the next start instead", e);
            return null;
        }
    }

    private static void dismiss(@Nullable Process dog) {
        if (dog != null) {
            try {
                dog.getOutputStream().write(1);
                dog.getOutputStream().close();
            } catch (IOException e) {
                dog.destroyForcibly();
            }
        }
    }

    public boolean alive() {
        return process.isAlive();
    }

    public long pid() {
        return process.pid();
    }

    public long watchdogPid() {
        return watchdog != null ? watchdog.pid() : -1;
    }

    /** Waits up to {@code ms} for the browser to end by itself, then ends it. */
    public void finish(long ms) {
        try {
            process.waitFor(ms, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        kill();
        try {
            Runtime.getRuntime().removeShutdownHook(hook);
        } catch (IllegalStateException ignored) {
            // the game is already going down
        }
    }

    private void kill() {
        if (process.isAlive()) {
            BrowserWatchdog.kill(process.toHandle());
        }
        dismiss(watchdog);
        try {
            Files.deleteIfExists(profile.resolve(RECORD));
        } catch (IOException ignored) {
            // cleared at the next start
        }
    }
}
