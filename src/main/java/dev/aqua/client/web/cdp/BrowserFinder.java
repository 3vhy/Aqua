package dev.aqua.client.web.cdp;

import org.jetbrains.annotations.Nullable;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/** Finds a Chrome, Edge, Brave or Chromium the player already has. */
public final class BrowserFinder {
    private static final boolean WINDOWS = os().contains("win");
    private static final boolean MAC = os().contains("mac");

    private BrowserFinder() {}

    private static String os() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
    }

    public static boolean windows() {
        return WINDOWS;
    }

    public static boolean mac() {
        return MAC;
    }

    /**
     * The browser to use, or null. May start {@code reg.exe} on Windows, so call it off the client thread.
     *
     * @param chosen the player's own path, tried first; may be empty, a program or (macOS) an app folder
     */
    @Nullable
    public static Path find(@Nullable String chosen) {
        Path own = usable(chosen);
        if (own != null) {
            return own;
        }
        for (String s : candidates()) {
            Path p = usable(s);
            if (p != null) {
                return p;
            }
        }
        if (WINDOWS) {
            for (String exe : new String[]{"chrome.exe", "msedge.exe", "brave.exe"}) {
                for (String root : new String[]{"HKCU", "HKLM"}) {
                    Path p = usable(registry(root + "\\SOFTWARE\\Microsoft\\Windows\\CurrentVersion\\App Paths\\" + exe));
                    if (p != null) {
                        return p;
                    }
                }
            }
        }
        return null;
    }

    @Nullable
    private static Path usable(@Nullable String s) {
        if (s == null || s.isBlank()) {
            return null;
        }
        String t = s.trim();
        if (t.length() > 1 && t.startsWith("\"") && t.endsWith("\"")) {
            t = t.substring(1, t.length() - 1);
        }
        try {
            Path p = Path.of(t);
            if (MAC && t.endsWith(".app") && Files.isDirectory(p)) {
                try (var list = Files.list(p.resolve("Contents/MacOS"))) {
                    p = list.filter(Files::isExecutable).findFirst().orElse(p);
                }
            }
            return p.isAbsolute() && Files.isRegularFile(p) && Files.isExecutable(p) ? p : null;
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static Set<String> candidates() {
        Set<String> out = new LinkedHashSet<>();
        if (WINDOWS) {
            String[] tails = {"Google\\Chrome\\Application\\chrome.exe", "Microsoft\\Edge\\Application\\msedge.exe",
                    "BraveSoftware\\Brave-Browser\\Application\\brave.exe", "Chromium\\Application\\chrome.exe"};
            for (String t : tails) {
                for (String v : new String[]{"ProgramFiles", "ProgramFiles(x86)", "ProgramW6432", "LOCALAPPDATA"}) {
                    String base = System.getenv(v);
                    if (base != null) {
                        out.add(base + "\\" + t);
                    }
                }
            }
        } else if (MAC) {
            for (String app : new String[]{"Google Chrome", "Microsoft Edge", "Brave Browser", "Chromium"}) {
                for (String base : new String[]{"/Applications", System.getProperty("user.home") + "/Applications"}) {
                    out.add(base + "/" + app + ".app/Contents/MacOS/" + app);
                }
            }
        } else {
            List<String> dirs = new ArrayList<>();
            String path = System.getenv("PATH");
            if (path != null) {
                dirs.addAll(List.of(path.split(":")));
            }
            dirs.addAll(List.of("/usr/bin", "/usr/local/bin", "/snap/bin"));
            for (String n : new String[]{"google-chrome-stable", "google-chrome", "microsoft-edge-stable", "microsoft-edge", "brave-browser",
                    "brave", "chromium", "chromium-browser"}) {
                for (String d : dirs) {
                    if (!d.isBlank()) {
                        out.add(d + "/" + n);
                    }
                }
            }
            out.add("/opt/google/chrome/chrome");
            out.add("/opt/microsoft/msedge/msedge");
            out.add("/opt/brave.com/brave/brave-browser");
        }
        return out;
    }

    /** The default value of a registry key, or null. */
    @Nullable
    private static String registry(String key) {
        try {
            Process p = new ProcessBuilder("reg", "query", key, "/ve").redirectErrorStream(true).start();
            p.getOutputStream().close();
            String found = null;
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) {
                    int i = line.indexOf("REG_SZ");
                    if (i >= 0) {
                        found = line.substring(i + 6).trim();
                    }
                }
            }
            if (!p.waitFor(3, TimeUnit.SECONDS)) {
                p.destroyForcibly();
            }
            return found;
        } catch (IOException e) {
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    /** Snap packages may only write below their own folder, so their profile has to live there. */
    static boolean isSnap(Path browser) {
        try {
            Path real = browser.toRealPath();
            if (browser.startsWith("/snap") || real.startsWith("/snap") || real.endsWith("snap")) {
                return true;
            }
            if (Files.size(real) < 16384) {
                try (InputStream in = Files.newInputStream(real)) {
                    return new String(in.readAllBytes(), StandardCharsets.ISO_8859_1).contains("/snap/bin/");
                }
            }
        } catch (IOException ignored) {
            // treated as an ordinary program
        }
        return false;
    }
}
