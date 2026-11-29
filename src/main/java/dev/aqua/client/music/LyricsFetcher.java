package dev.aqua.client.music;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.client.Aqua;
import dev.aqua.client.AquaClient;
import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * Finds lyrics for a track on LRCLIB (https://lrclib.net, a free public lyrics database; no account or
 * token) and caches them in config/aqua/lyrics. Only the track's title, artist, album and length are sent.
 *
 * <p>Lookup order: {@code /api/get} with title, artist, album and length; again without the album;
 * {@code /api/search} by title and artist; the same with a cleaned title ("Song - Remastered 2011" ->
 * "Song", "(feat. ...)" removed); and a free-text search. Synced lyrics (LRC) are preferred; plain
 * lyrics are used when no synced ones exist, spread evenly over the song. Instrumentals are recognised.
 */
public final class LyricsFetcher {
    public enum Result {
        /** Time-synced lyrics. */
        SYNCED,
        /** Only plain lyrics exist; their timing is spread evenly over the song. */
        PLAIN,
        /** LRCLIB marks the track as instrumental. */
        INSTRUMENTAL,
        NOT_FOUND,
        FAILED
    }

    /** @param detail what happened, for the Music page ("LRCLIB", "cache", the error, ...) */
    public record Outcome(Result result, List<LyricLine> lines, String detail) {}

    private static final String API = "https://lrclib.net/api";
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    /** Cache files from earlier versions (synced only, long "not found") are ignored. */
    private static final String CACHE_VERSION = "v2_";

    private LyricsFetcher() {}

    private static Path cacheDir() {
        return Aqua.config().dir().resolve("lyrics");
    }

    /** One cache entry per song: artist and title (the same song from another app shares it). */
    static String key(Track t) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] h = md.digest((t.artist().toLowerCase(Locale.ROOT) + "\n" + t.title().toLowerCase(Locale.ROOT)).getBytes(StandardCharsets.UTF_8));
            return CACHE_VERSION + HexFormat.of().formatHex(h, 0, 10);
        } catch (Exception e) {
            return CACHE_VERSION + Integer.toHexString((t.artist() + t.title()).hashCode());
        }
    }

    public static CompletableFuture<Outcome> fetch(Track t, @Nullable String album) {
        return CompletableFuture.supplyAsync(() -> fetchNow(t, album == null ? "" : album), net.minecraft.util.Util.getDownloadWorkerExecutor());
    }

    private static Outcome fetchNow(Track t, String album) {
        Path dir = cacheDir();
        String key = key(t);
        Path lrc = dir.resolve(key + ".lrc");
        Path plain = dir.resolve(key + ".txt");
        Path instrumental = dir.resolve(key + ".instrumental");
        Path none = dir.resolve(key + ".none");
        try {
            Files.createDirectories(dir);
            if (Files.exists(lrc) && t.durationMs() > 0) {
                return new Outcome(Result.SYNCED, LrcParser.parse(Files.readString(lrc, StandardCharsets.UTF_8)), "cache");
            }
            if (Files.exists(instrumental)) {
                return new Outcome(Result.INSTRUMENTAL, List.of(), "cache");
            }
            if (Files.exists(plain) && t.durationMs() > 0) {
                return new Outcome(Result.PLAIN, spread(Files.readString(plain, StandardCharsets.UTF_8), t.durationMs()), "cache");
            }
            // A miss is remembered for a day, and only for lookups that knew the song's length.
            if (Files.exists(none) && t.durationMs() > 0
                    && System.currentTimeMillis() - Files.getLastModifiedTime(none).toMillis() < 24L * 3600 * 1000) {
                return new Outcome(Result.NOT_FOUND, List.of(), "cache");
            }
            Found f = lookup(t, album);
            // Only a lookup that knew the song's length is cached: without it, the match may be another version.
            boolean cache = t.durationMs() > 0;
            if (f.synced != null) {
                if (cache) {
                    Files.writeString(lrc, f.synced, StandardCharsets.UTF_8);
                }
                return new Outcome(Result.SYNCED, LrcParser.parse(f.synced), "LRCLIB");
            }
            if (f.isInstrumental()) {
                Files.writeString(instrumental, "");
                return new Outcome(Result.INSTRUMENTAL, List.of(), "LRCLIB");
            }
            if (f.plain != null) {
                if (cache) {
                    Files.writeString(plain, f.plain, StandardCharsets.UTF_8);
                }
                if (t.durationMs() > 0) {
                    return new Outcome(Result.PLAIN, spread(f.plain, t.durationMs()), "LRCLIB");
                }
                return new Outcome(Result.PLAIN, List.of(), "LRCLIB (song length unknown)");
            }
            if (t.durationMs() > 0) {
                Files.writeString(none, "");
            }
            return new Outcome(Result.NOT_FOUND, List.of(), "LRCLIB");
        } catch (Exception e) {
            AquaClient.LOGGER.warn("Lyrics lookup failed for {} - {}: {}", t.artist(), t.title(), e.toString());
            return new Outcome(Result.FAILED, List.of(), e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    private static final class Found {
        String synced;
        String plain;
        boolean instrumental;

        /** Takes what a LRCLIB entry offers; true once synced lyrics (the best result) are known. */
        boolean take(@Nullable JsonObject o) {
            if (o == null) {
                return false;
            }
            String s = str(o, "syncedLyrics");
            String p = str(o, "plainLyrics");
            if (s != null && !s.isBlank()) {
                synced = s;
                return true;
            }
            if (plain == null && p != null && !p.isBlank()) {
                plain = p;
            }
            if (o.has("instrumental") && o.get("instrumental").isJsonPrimitive() && o.get("instrumental").getAsBoolean()) {
                instrumental = true;
            }
            return false;
        }

        /** Instrumental only when no entry offered any lyrics (one instrumental take of a sung song doesn't count). */
        boolean isInstrumental() {
            return instrumental && synced == null && plain == null;
        }

        boolean any() {
            return synced != null || plain != null || instrumental;
        }
    }

    private static Found lookup(Track t, String album) throws Exception {
        Found f = new Found();
        String title = t.title();
        String artist = t.artist();
        long sec = t.durationMs() > 0 ? Math.round(t.durationMs() / 1000.0) : -1;
        if (!artist.isBlank() && sec > 0) {
            String base = API + "/get?track_name=" + enc(title) + "&artist_name=" + enc(artist) + "&duration=" + sec;
            if (!album.isBlank() && f.take(getObject(base + "&album_name=" + enc(album)))) {
                return f;
            }
            if (f.take(getObject(base))) {
                return f;
            }
        }
        if (f.plain != null) {
            // An exact match without synced lyrics: keep looking for a synced copy, but don't drop it.
            Found s = search(t, title, artist);
            return s.synced != null ? s : f;
        }
        if (f.isInstrumental()) {
            // The exact song (same title, artist and length) is marked instrumental.
            return f;
        }
        Found s = search(t, title, artist);
        if (s.synced != null) {
            return s;
        }
        String clean = cleanTitle(title);
        String mainArtist = mainArtist(artist);
        if (!clean.equals(title) || !mainArtist.equals(artist)) {
            Found c = search(t, clean, mainArtist);
            if (c.synced != null || (!s.any() && c.any())) {
                s = c;
            }
        }
        if (s.synced == null) {
            JsonArray free = getArray(API + "/search?q=" + enc((mainArtist + " " + clean).strip()));
            Found q = best(free, t);
            if (q.synced != null || (!s.any() && q.any())) {
                s = q;
            }
        }
        return s;
    }

    private static Found search(Track t, String title, String artist) throws Exception {
        String q = API + "/search?track_name=" + enc(title) + (artist.isBlank() ? "" : "&artist_name=" + enc(artist));
        return best(getArray(q), t);
    }

    /** The best entry of a search: same length (within 3 s) when the length is known; synced before plain. */
    private static Found best(@Nullable JsonArray arr, Track t) {
        Found f = new Found();
        if (arr == null) {
            return f;
        }
        Found loose = new Found();
        for (JsonElement e : arr) {
            if (!e.isJsonObject()) {
                continue;
            }
            JsonObject o = e.getAsJsonObject();
            boolean lengthOk = t.durationMs() <= 0 || !o.has("duration") || o.get("duration").isJsonNull()
                    || Math.abs(o.get("duration").getAsDouble() * 1000 - t.durationMs()) < 3000;
            if (lengthOk) {
                if (f.take(o)) {
                    return f;
                }
            } else if (t.durationMs() > 0) {
                loose.take(o);
            }
        }
        if (f.any()) {
            return f;
        }
        // Nothing of the same length: a synced copy of another length is still better than nothing.
        return loose;
    }

    /** "Song - Remastered 2011", "Song (feat. X)", "Song [Live]" -> "Song". */
    static String cleanTitle(String title) {
        String s = title.replaceAll("(?i)\\s*[(\\[](feat\\.?|ft\\.?|with|from|remaster(ed)?|live|radio edit|explicit|clean|bonus|deluxe|version|mono|stereo)[^)\\]]*[)\\]]", "");
        s = s.replaceAll("(?i)\\s+-\\s+(\\d{4}\\s+)?(remaster(ed)?|live|radio edit|single version|album version|mono|stereo|edit|version).*$", "");
        s = s.strip();
        return s.isEmpty() ? title : s;
    }

    /** "Artist A, Artist B" or "Artist A & Artist B" -> "Artist A" (the media controls often list everyone). */
    static String mainArtist(String artist) {
        String s = artist.split(",| & | x | feat\\.? | ft\\.? ", 2)[0].strip();
        return s.isEmpty() ? artist : s;
    }

    /** Plain lyrics as lines spread evenly over the song (skipping a short intro and outro). */
    static List<LyricLine> spread(String plain, long durationMs) {
        List<String> lines = new ArrayList<>();
        for (String l : plain.split("\\R")) {
            if (!l.isBlank()) {
                lines.add(l.strip());
            }
        }
        List<LyricLine> out = new ArrayList<>();
        if (lines.isEmpty() || durationMs <= 0) {
            return out;
        }
        long start = Math.round(durationMs * 0.08), end = Math.round(durationMs * 0.92);
        for (int i = 0; i < lines.size(); i++) {
            out.add(new LyricLine(start + (end - start) * i / lines.size(), lines.get(i)));
        }
        return out;
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : null;
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String get(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(12))
                .header("User-Agent", "AquaClient/" + Aqua.VERSION + " (Minecraft mod; lyrics lookup)").GET().build();
        HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (res.statusCode() == 404) {
            return null;
        }
        if (res.statusCode() != 200) {
            throw new IllegalStateException("LRCLIB answered HTTP " + res.statusCode());
        }
        String body = res.body();
        return body.length() > 2_000_000 ? null : body;
    }

    @Nullable
    private static JsonObject getObject(String url) throws Exception {
        String b = get(url);
        if (b == null) {
            return null;
        }
        JsonElement e = JsonParser.parseString(b);
        return e.isJsonObject() ? e.getAsJsonObject() : null;
    }

    @Nullable
    private static JsonArray getArray(String url) throws Exception {
        String b = get(url);
        if (b == null) {
            return null;
        }
        JsonElement e = JsonParser.parseString(b);
        return e.isJsonArray() ? e.getAsJsonArray() : null;
    }
}
