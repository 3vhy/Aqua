package dev.aqua.client.web;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.aqua.client.Aqua;
import dev.aqua.client.util.Problems;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Bookmarks, history and the browser window's place, kept in {@code config/aqua/browser.json}. */
public final class WebStore {
    /** @param time when it was last opened, epoch milliseconds (0 for bookmarks) */
    public record Entry(String title, String url, long time) {}

    private static final int KEEP = 400;
    private static WebStore instance;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    List<Entry> bookmarks = new ArrayList<>(List.of(new Entry("Google", "https://www.google.com/", 0), new Entry("YouTube", "https://www.youtube.com/", 0),
            new Entry("TikTok", "https://www.tiktok.com/", 0), new Entry("Instagram", "https://www.instagram.com/", 0),
            new Entry("Twitch", "https://www.twitch.tv/", 0), new Entry("Minecraft Wiki", "https://minecraft.wiki/", 0)));
    List<Entry> history = new ArrayList<>();
    /** The window as parts of the screen: left, top, width, height. */
    float[] window = {0.11f, 0.07f, 0.78f, 0.84f};
    boolean filled;

    public static WebStore get() {
        if (instance == null) {
            try {
                Path f = file();
                instance = Files.exists(f) ? GSON.fromJson(Files.readString(f), WebStore.class) : new WebStore();
            } catch (IOException | RuntimeException e) {
                WebEngine.LOG.warn("browser.json could not be read; starting with an empty one", e);
            }
            if (instance == null) {
                instance = new WebStore();
            }
            instance.tidy();
        }
        return instance;
    }

    private void tidy() {
        bookmarks = bookmarks == null ? new ArrayList<>() : new ArrayList<>(bookmarks);
        history = history == null ? new ArrayList<>() : new ArrayList<>(history);
        bookmarks.removeIf(e -> e == null || e.url == null || e.title == null || WebAddress.refusal(e.url) != null);
        history.removeIf(e -> e == null || e.url == null || e.title == null);
        if (window == null || window.length != 4) {
            window = new float[]{0.11f, 0.07f, 0.78f, 0.84f};
        }
    }

    private static Path file() {
        return Aqua.config().dir().resolve("browser.json");
    }

    void save() {
        String s = GSON.toJson(this);
        WebEngine.background(() -> {
            synchronized (WebStore.class) {
                try {
                    Path tmp = file().resolveSibling("browser.json.tmp");
                    Files.writeString(tmp, s);
                    Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException e) {
                    Problems.report("Bookmarks could not be saved", e);
                }
            }
        });
    }

    public List<Entry> bookmarks() {
        return List.copyOf(bookmarks);
    }

    /** Newest first. */
    public List<Entry> history() {
        return List.copyOf(history);
    }

    public boolean bookmarked(String url) {
        return bookmarks.stream().anyMatch(e -> e.url.equals(url));
    }

    public void toggleBookmark(String title, String url) {
        if (!bookmarks.removeIf(e -> e.url.equals(url)) && WebAddress.refusal(url) == null && bookmarks.size() < 200) {
            bookmarks.add(new Entry(title, url, 0));
        }
        save();
    }

    void remove(Entry e) {
        bookmarks.remove(e);
        history.remove(e);
        save();
    }

    public void clearHistory() {
        history.clear();
        save();
    }

    /** Notes a page the player opened, unless Keep history is off. */
    public void visited(String title, String url) {
        WebBrowserModule m = Aqua.modules().get(WebBrowserModule.class);
        if (url.equals("about:blank") || (m != null && !m.history.on())) {
            return;
        }
        history.removeIf(e -> e.url.equals(url));
        history.add(0, new Entry(title, url, System.currentTimeMillis()));
        while (history.size() > KEEP) {
            history.remove(history.size() - 1);
        }
        save();
    }

    /** Bookmarks and visited pages that match what is being typed. */
    List<Entry> suggest(String typed, int max) {
        String q = typed.toLowerCase(Locale.ROOT).strip();
        List<Entry> out = new ArrayList<>();
        if (q.isEmpty()) {
            return out;
        }
        for (List<Entry> l : List.of(bookmarks, history)) {
            for (Entry e : l) {
                if (out.size() < max && (e.title.toLowerCase(Locale.ROOT).contains(q) || WebAddress.pretty(e.url).toLowerCase(Locale.ROOT).contains(q))
                        && out.stream().noneMatch(o -> o.url.equals(e.url))) {
                    out.add(e);
                }
            }
        }
        return out;
    }
}
