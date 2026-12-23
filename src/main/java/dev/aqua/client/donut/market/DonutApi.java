package dev.aqua.client.donut.market;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The Donut SMP public API (https://api.donutsmp.net). Screens ask for data every frame and get a
 * {@link Slot}: the last answer, whether a new one is on its way and what went wrong. Requests run
 * on two background threads, answers are kept for a while so the same page is not fetched twice, and
 * no more than {@value #PER_MINUTE} requests leave in a minute (the server allows 250 per key).
 * Nothing is requested without a key, and nothing at all until a Donut screen or Price Watch asks.
 */
public final class DonutApi {
    public static final String HOST = "https://api.donutsmp.net";
    /** Below the server's own limit of 250, which other tools of the player may share. */
    public static final int PER_MINUTE = 180;
    private static final int MAX_BYTES = 6 * 1024 * 1024;
    private static final int KEEP = 160;

    /** How the auction list can be ordered (the API's own names). */
    public enum Sort {
        LOWEST("Cheapest", "lowest_price"), HIGHEST("Priciest", "highest_price"), RECENT("Newest", "recently_listed"),
        LAST("Oldest", "last_listed");

        public final String label;
        final String wire;

        Sort(String label, String wire) {
            this.label = label;
            this.wire = wire;
        }
    }

    /** The leaderboards of the API. */
    public enum Board {
        MONEY("Money", "money", true), SHARDS("Shards", "shards", false), KILLS("Kills", "kills", false), DEATHS("Deaths", "deaths", false),
        PLAYTIME("Playtime", "playtime", false), SELL("Made on /sell", "sell", true), SHOP("Spent in /shop", "shop", true),
        BROKEN("Blocks broken", "brokenblocks", false), PLACED("Blocks placed", "placedblocks", false), MOBS("Mobs killed", "mobskilled", false);

        public final String label;
        public final String path;
        public final boolean money;

        Board(String label, String path, boolean money) {
            this.label = label;
            this.path = path;
            this.money = money;
        }

        public String format(double v) {
            return this == PLAYTIME ? playtime(v) : money ? Amount.money(v) : v >= 100_000 ? Amount.compact(v) : Amount.full(v);
        }
    }

    /** Playtime arrives in milliseconds. */
    public static String playtime(double ms) {
        long h = (long) (ms / 3_600_000.0);
        return h >= 24 ? h / 24 + "d " + h % 24 + "h" : h + "h " + (long) (ms / 60_000.0) % 60 + "m";
    }

    /** What went wrong, in words for the player. */
    public enum Problem {
        NO_KEY("Add your API key to see this", "Get one on Donut SMP with /api, then paste it under Connect."),
        BAD_KEY("The server did not accept the key", "It may have been replaced. Make a new one with /api."),
        BUSY("A short breather", "The request limit was reached. This continues by itself in a moment."),
        OFFLINE("Could not get through", "Check your internet connection, then try again."),
        NOT_FOUND("Nothing here", "The player, item or page does not exist."),
        SERVER("Donut SMP's API has a problem", "It answered with an error. Try again in a little while."),
        BAD_ANSWER("The answer made no sense", "The API may have changed. Try again later.");

        public final String title;
        public final String help;

        Problem(String title, String help) {
            this.title = title;
            this.help = help;
        }
    }

    /** One piece of data: the last answer, if any, and what is happening with it. Client thread only. */
    public static final class Slot<T> {
        @Nullable private T value;
        @Nullable private Problem problem;
        private boolean loading;
        private long at;
        private long retryAt;

        @Nullable
        public T value() {
            return value;
        }

        @Nullable
        public Problem problem() {
            return problem;
        }

        public boolean loading() {
            return loading;
        }

        /** When the value arrived (this computer's clock, milliseconds). */
        public long at() {
            return at;
        }

        /** Asks again the next time the data is looked at. */
        public void refresh() {
            if (!loading) {
                at = 0;
                retryAt = 0;
                problem = null;
            }
        }
    }

    private static final DonutApi INSTANCE = new DonutApi();
    private static String base = HOST;

    private final ExecutorService threads = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "Aqua Donut API");
        t.setDaemon(true);
        return t;
    });
    @Nullable private HttpClient http;
    private final Map<String, Slot<?>> slots = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Slot<?>> e) {
            return size() > KEEP;
        }
    };
    private final ArrayDeque<Long> sent = new ArrayDeque<>();
    private volatile long pausedUntil;
    /** Counts keys: an answer to a request made with an earlier key is dropped. */
    private int generation;
    private int requests;

    private DonutApi() {}

    public static DonutApi get() {
        return INSTANCE;
    }

    /** For the in-game tests: talks to a stand-in server on this computer, and to nothing else. */
    public static void useLocal(@Nullable String url) {
        if (url != null && !url.startsWith("http://127.0.0.1:")) {
            throw new IllegalArgumentException("Only this computer");
        }
        base = url == null ? HOST : url;
        INSTANCE.forgetAll();
    }

    /** Drops every answer (the key changed). */
    public void forgetAll() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!mc.isOnThread()) {
            mc.execute(this::forgetAll);
            return;
        }
        slots.clear();
        generation++;
        pausedUntil = 0;
    }

    /** Requests sent since the game started (for the tests). */
    public int requests() {
        return requests;
    }

    /** Requests left in this minute. */
    public int left() {
        prune();
        return Math.max(0, PER_MINUTE - sent.size());
    }

    // ------------------------------------------------------------------ data

    public Slot<List<Market.Listing>> auctions(String search, Sort sort, int page) {
        JsonObject body = new JsonObject();
        if (!search.isBlank()) {
            body.addProperty("search", search.strip());
        }
        body.addProperty("sort", sort.wire);
        return slot("/v1/auction/list/" + Math.max(1, page), body.toString(), 20_000, o -> Market.listings(o, System.currentTimeMillis()), null);
    }

    /** Recent sales, newest first: pages 1 to 10 with 100 sales each. New ones are also added to {@link Prices}. */
    public Slot<List<Market.Sale>> sales(int page) {
        return slot("/v1/auction/transactions/" + Math.max(1, Math.min(10, page)), null, 90_000, Market::sales, Prices::learn);
    }

    public Slot<List<Market.Leader>> board(Board board, int page) {
        return slot("/v1/leaderboards/" + board.path + "/" + Math.max(1, page), null, 120_000, Market::leaders, null);
    }

    public Slot<Market.Stats> stats(String player) {
        return slot("/v1/stats/" + path(player), null, 60_000, Market::stats, null);
    }

    /** Where a player is, as /findplayer shows it (fails for players who are offline). */
    public Slot<Market.Lookup> lookup(String player) {
        return slot("/v1/lookup/" + path(player), null, 30_000, Market::lookup, null);
    }

    private static String path(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    // ------------------------------------------------------------------ requests

    @SuppressWarnings("unchecked")
    private <T> Slot<T> slot(String path, @Nullable String body, long keepMs, Function<JsonObject, T> read, @Nullable Consumer<T> then) {
        Slot<T> s = (Slot<T>) slots.computeIfAbsent(body == null ? path : path + "\n" + body, k -> new Slot<T>());
        long now = System.currentTimeMillis();
        if (s.loading || now < s.retryAt || s.value != null && s.problem == null && now - s.at < keepMs) {
            return s;
        }
        String key = ApiKey.get();
        if (key == null) {
            s.problem = Problem.NO_KEY;
            return s;
        }
        prune();
        if (now < pausedUntil || sent.size() >= PER_MINUTE) {
            s.problem = Problem.BUSY;
            return s;
        }
        sent.addLast(now);
        requests++;
        s.loading = true;
        int gen = generation;
        String url = base + path;
        threads.execute(() -> {
            Answer<T> a = fetch(url, body, key, read);
            MinecraftClient.getInstance().execute(() -> {
                if (gen != generation) {
                    return;
                }
                s.loading = false;
                s.problem = a.problem;
                s.at = System.currentTimeMillis();
                if (a.value != null) {
                    s.value = a.value;
                    if (then != null) {
                        then.accept(a.value);
                    }
                } else {
                    // A failed request is tried again after a pause, sooner when Refresh is clicked.
                    s.retryAt = s.at + (a.problem == Problem.NOT_FOUND || a.problem == Problem.BAD_KEY ? 60_000 : 15_000);
                }
            });
        });
        return s;
    }

    private void prune() {
        long old = System.currentTimeMillis() - 60_000;
        while (!sent.isEmpty() && sent.peekFirst() < old) {
            sent.removeFirst();
        }
    }

    private record Answer<T>(@Nullable T value, @Nullable Problem problem) {}

    private synchronized HttpClient http() {
        if (http == null) {
            // Redirects are not followed, so the key can never travel to another host.
            http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).followRedirects(HttpClient.Redirect.NEVER).build();
        }
        return http;
    }

    private <T> Answer<T> fetch(String url, @Nullable String body, String key, Function<JsonObject, T> read) {
        try {
            HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + key).header("Accept", "application/json").header("User-Agent", "AquaClient");
            if (body != null) {
                // The auction list takes its search and sort order as the body of a GET request.
                b.header("Content-Type", "application/json").method("GET", HttpRequest.BodyPublishers.ofString(body));
            }
            HttpResponse<InputStream> r = http().send(b.build(), HttpResponse.BodyHandlers.ofInputStream());
            String text;
            try (InputStream in = r.body()) {
                text = readLimited(in);
            }
            int code = r.statusCode();
            if (code == 401 || code == 403) {
                return new Answer<>(null, Problem.BAD_KEY);
            }
            if (code == 429) {
                pausedUntil = System.currentTimeMillis() + 1000L * Math.max(5, Math.min(120, retryAfter(r)));
                return new Answer<>(null, Problem.BUSY);
            }
            if (code == 404 || code == 500 && text.contains("does not exist")) {
                return new Answer<>(null, Problem.NOT_FOUND);
            }
            if (code != 200) {
                return new Answer<>(null, Problem.SERVER);
            }
            T v = read.apply(JsonParser.parseString(text).getAsJsonObject());
            return new Answer<>(v, null);
        } catch (HttpTimeoutException e) {
            return new Answer<>(null, Problem.OFFLINE);
        } catch (IOException e) {
            return new Answer<>(null, Problem.OFFLINE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Answer<>(null, Problem.OFFLINE);
        } catch (RuntimeException e) {
            return new Answer<>(null, Problem.BAD_ANSWER);
        }
    }

    private static long retryAfter(HttpResponse<?> r) {
        try {
            return Long.parseLong(r.headers().firstValue("Retry-After").orElse("30"));
        } catch (NumberFormatException e) {
            return 30;
        }
    }

    private static String readLimited(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > MAX_BYTES) {
                throw new IOException("Answer too large");
            }
        }
        return out.toString(StandardCharsets.UTF_8);
    }
}
