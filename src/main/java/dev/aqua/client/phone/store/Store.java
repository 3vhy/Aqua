package dev.aqua.client.phone.store;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.client.Aqua;
import dev.aqua.client.AquaClient;
import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.phone.PhoneApp;
import dev.aqua.client.phone.os.PhoneData;
import dev.aqua.client.phone.os.PhoneOs;
import dev.aqua.client.util.Problems;
import net.minecraft.client.MinecraftClient;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Stream;

/**
 * The app store: a list of web apps kept with Aqua's source code. The list and its apps also come inside the mod,
 * so the store works without internet. Downloads must match the SHA-256 sum in the list. Nothing it downloads is
 * ever run as part of the game.
 */
public final class Store {
    private static final String HOME = "https://raw.githubusercontent.com/3vhy/Aqua/HEAD/appstore/", INSIDE = "/assets/aqua/appstore/";
    private static final int MAX_LIST = 512 << 10, MAX_APPS = 300;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NEVER).build();
    static final ExecutorService WORK = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "Aqua app store");
        t.setDaemon(true);
        return t;
    });

    /** One line of the list. */
    public record Entry(String id, String name, String version, String author, String category, String description, int top, int bottom, String file, String icon, long size,
                        String sha256) {}

    /** What is happening to an app: 0..1 while it loads, or a message why it failed. */
    static final class Job {
        volatile float progress;
        volatile String error = "";
    }

    private static String base = HOME;
    private static List<Entry> list = List.of();
    private static final Map<String, PackApp> INSTALLED = new LinkedHashMap<>();
    private static final Map<String, Job> JOBS = new LinkedHashMap<>();
    /** Files in the apps folder that are not proper apps, with the reason. */
    private static final Map<String, String> BAD = new LinkedHashMap<>();
    private static boolean loading, online;
    private static long checked;

    private Store() {}

    static Path dir() {
        return Aqua.config().dir().resolve("apps");
    }

    /** Reads the built-in list and the apps folder; no internet. */
    public static void start() {
        WORK.execute(() -> {
            try (InputStream in = Store.class.getResourceAsStream(INSIDE + "catalog.json")) {
                List<Entry> l = parse(in == null ? "{}" : new String(in.readNBytes(MAX_LIST), StandardCharsets.UTF_8));
                l.forEach(e -> PackIcon.load(e.id, inside(e.icon)));
                main(() -> list = list.isEmpty() ? l : list);
            } catch (IOException | RuntimeException e) {
                main(() -> Problems.report("The built-in app list could not be read", e));
            }
        });
        scan();
    }

    /** Looks for new, changed and deleted files in the apps folder. */
    public static void scan() {
        WORK.execute(() -> {
            Map<String, Pack> found = new LinkedHashMap<>();
            Map<String, Path> at = new LinkedHashMap<>();
            Map<String, String> bad = new LinkedHashMap<>();
            try {
                Files.createDirectories(dir());
                List<Path> zips;
                try (Stream<Path> s = Files.list(dir())) {
                    zips = s.filter(p -> p.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".zip")).sorted().limit(200).toList();
                }
                for (Path z : zips) {
                    String n = z.getFileName().toString();
                    try {
                        Pack p = Pack.read(z);
                        if (found.containsKey(p.id)) {
                            bad.put(n, "Another file already holds " + p.name);
                            continue;
                        }
                        PackIcon.load(p.id, p.icon());
                        found.put(p.id, p.light());
                        at.put(p.id, z);
                    } catch (IOException e) {
                        bad.put(n, e.getMessage() == null ? "It cannot be read" : e.getMessage());
                    }
                }
            } catch (IOException e) {
                AquaClient.LOGGER.warn("The phone's apps folder could not be read: {}", e.toString());
                return;
            }
            main(() -> {
                BAD.clear();
                BAD.putAll(bad);
                for (String id : List.copyOf(INSTALLED.keySet())) {
                    if (!found.containsKey(id)) {
                        drop(id);
                    }
                }
                found.forEach((id, p) -> put(p, at.get(id)));
            });
        });
    }

    private static void main(Runnable r) {
        MinecraftClient.getInstance().execute(r);
    }

    private static void put(Pack p, Path zip) {
        PackApp old = INSTALLED.get(p.id);
        if (old != null && old.zip.equals(zip) && old.pack.version.equals(p.version)) {
            return;
        }
        if (old != null) {
            PhoneOs.get().close(old.id());
        }
        PackApp a = new PackApp(p, zip);
        INSTALLED.put(p.id, a);
        PhoneApps.register(a);
    }

    private static void drop(String id) {
        PackApp a = INSTALLED.remove(id);
        if (a != null) {
            PhoneOs.get().close(a.id());
            a.onClose();
            PhoneApps.unregister(a.id());
        }
    }

    // ------------------------------------------------------------------ the list

    static List<Entry> list() {
        return list;
    }

    static boolean loading() {
        return loading;
    }

    static boolean online() {
        return online;
    }

    static Map<String, String> bad() {
        return BAD;
    }

    @Nullable
    static Entry entry(String id) {
        for (Entry e : list) {
            if (e.id.equals(id)) {
                return e;
            }
        }
        return null;
    }

    static List<Entry> parse(String json) {
        List<Entry> out = new ArrayList<>();
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        if (PhoneData.number(root, "format", 1) != 1 || !(root.get("apps") instanceof com.google.gson.JsonArray apps)) {
            return out;
        }
        for (JsonElement el : apps) {
            if (!(el instanceof JsonObject o) || out.size() >= MAX_APPS) {
                continue;
            }
            String id = PhoneData.text(o, "id", ""), file = PhoneData.text(o, "file", ""), icon = PhoneData.text(o, "icon", ""), sum = PhoneData.text(o, "sha256", "");
            long size = PhoneData.number(o, "size", -1);
            if (!Pack.ID.matcher(id).matches() || !file.matches("packs/[A-Za-z0-9_-][A-Za-z0-9._-]*\\.zip") || !icon.matches("icons/[A-Za-z0-9_-][A-Za-z0-9._-]*\\.png")
                    || !sum.matches("[0-9a-f]{64}") || size < 1 || size > Pack.MAX_ZIP) {
                continue;
            }
            int[] c = Pack.colors(o);
            out.add(new Entry(id, Pack.line(o, "name", 24), Pack.line(o, "version", 16), Pack.line(o, "author", 40), Pack.line(o, "category", 20), Pack.line(o, "description", 400), c[0], c[1],
                    file, icon, size, sum));
        }
        return out;
    }

    /** Asks for the newest list, at most every ten minutes unless {@code now}. */
    static void refresh(boolean now) {
        if (loading || !now && System.currentTimeMillis() - checked < 600_000) {
            return;
        }
        loading = true;
        checked = System.currentTimeMillis();
        String from = base;
        WORK.execute(() -> {
            List<Entry> l = null;
            try {
                l = parse(new String(get(from + "catalog.json", MAX_LIST, null), StandardCharsets.UTF_8));
            } catch (IOException | RuntimeException e) {
                AquaClient.LOGGER.info("App store: using the built-in list ({})", e.toString());
            }
            List<Entry> got = l;
            main(() -> {
                loading = false;
                online = got != null && !got.isEmpty();
                if (online) {
                    list = got;
                }
            });
            for (Entry e : got == null ? List.<Entry>of() : got) {
                if (!PackIcon.has(e.id)) {
                    try {
                        byte[] in = inside(e.icon);
                        PackIcon.load(e.id, in != null ? in : get(from + e.icon, 1 << 20, null));
                    } catch (IOException ex) {
                        AquaClient.LOGGER.info("App store: no icon for {}", e.id);
                    }
                }
            }
        });
    }

    private static byte @Nullable [] inside(String path) {
        try (InputStream in = Store.class.getResourceAsStream(INSIDE + path)) {
            return in == null ? null : in.readNBytes(Pack.MAX_ZIP);
        } catch (IOException e) {
            return null;
        }
    }

    private static byte[] get(String url, int max, @Nullable Job job) throws IOException {
        HttpResponse<InputStream> res;
        try {
            res = HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).header("User-Agent", "AquaClient").GET().build(), HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Stopped");
        }
        try (InputStream in = res.body()) {
            if (res.statusCode() != 200) {
                throw new IOException("The store answered " + res.statusCode());
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int k; (k = in.read(buf)) > 0; ) {
                out.write(buf, 0, k);
                if (out.size() > max) {
                    throw new IOException("The download is larger than it should be");
                }
                if (job != null) {
                    job.progress = Math.min(1, (float) out.size() / max);
                }
            }
            return out.toByteArray();
        }
    }

    // ------------------------------------------------------------------ apps

    @Nullable
    static Job job(String id) {
        return JOBS.get(id);
    }

    @Nullable
    static PackApp app(String id) {
        return INSTALLED.get(id);
    }

    static List<PackApp> apps() {
        return List.copyOf(INSTALLED.values());
    }

    /** True if this home-screen app came from the store or the apps folder. */
    public static boolean installed(String appId) {
        return PhoneApps.byId(appId) instanceof PackApp;
    }

    static boolean outdated(Entry e) {
        PackApp a = INSTALLED.get(e.id);
        return a != null && newer(e.version, a.pack.version);
    }

    static boolean newer(String a, String b) {
        String[] x = a.split("[^0-9]+"), y = b.split("[^0-9]+");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length && x[i].matches("\\d{1,8}") ? Integer.parseInt(x[i]) : 0, q = i < y.length && y[i].matches("\\d{1,8}") ? Integer.parseInt(y[i]) : 0;
            if (p != q) {
                return p > q;
            }
        }
        return false;
    }

    /** Downloads, checks and installs an app. The copy inside the mod is used if it is the same file. */
    static void install(Entry e) {
        Job job = JOBS.get(e.id);
        if (job != null && job.error.isEmpty()) {
            return;
        }
        Job j = new Job();
        JOBS.put(e.id, j);
        String from = base;
        WORK.execute(() -> {
            try {
                byte[] data = inside(e.file);
                if (data == null || !sum(data).equals(e.sha256)) {
                    data = get(from + e.file, (int) e.size, j);
                }
                if (data.length != e.size || !sum(data).equals(e.sha256)) {
                    throw new IOException("The download is damaged, so it was not installed");
                }
                Pack p = Pack.read(data);
                if (!p.id.equals(e.id)) {
                    throw new IOException("The download is a different app, so it was not installed");
                }
                PackApp old = INSTALLED.get(e.id);
                Path to = old != null ? old.zip : dir().resolve(e.id + ".zip"), t = dir().resolve(e.id + ".part");
                Files.createDirectories(dir());
                Files.write(t, data);
                Files.move(t, to, StandardCopyOption.REPLACE_EXISTING);
                PackIcon.load(p.id, p.icon());
                Pack light = p.light();
                main(() -> {
                    JOBS.remove(e.id);
                    put(light, to);
                });
            } catch (java.net.ConnectException | java.net.http.HttpTimeoutException ex) {
                j.error = "The store cannot be reached. Check your connection.";
            } catch (IOException | RuntimeException ex) {
                j.error = ex.getMessage() == null ? "The download failed" : ex.getMessage();
            }
        });
    }

    static String sum(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String removeText(String appId) {
        PhoneApp a = PhoneApps.byId(appId);
        return a instanceof PackApp p && entry(p.pack.id) != null ? "Its saved data is deleted too. You can get the app again in the App Store."
                : "Its file in the apps folder and its saved data are deleted.";
    }

    /** Deletes an app with its data. */
    public static void remove(String appId) {
        if (!(PhoneApps.byId(appId) instanceof PackApp a)) {
            return;
        }
        drop(a.pack.id);
        WORK.execute(() -> {
            try {
                Files.deleteIfExists(a.zip);
                Files.deleteIfExists(PackServer.saved(a.pack.id));
            } catch (IOException e) {
                main(() -> Problems.report("The app's file could not be deleted", e));
            }
        });
    }

    /** For tests: another place to download from; null for the normal one. */
    public static void useBase(@Nullable String url) {
        base = url == null ? HOME : url;
        checked = 0;
        online = false;
    }
}
