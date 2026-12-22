package dev.aqua.client.stream.chat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.aqua.client.stream.StreamSecrets;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * YouTube live chat through Google's official Data API, with the streamer's own API key. The key is
 * sent only to Google, in a header, and never appears in an address, a log or a message.
 */
public final class YouTubeSource implements ChatSource {
    /** The official API (the in-game test points this at a local server). */
    public static volatile String endpoint = "https://www.googleapis.com/youtube/v3";

    private static final Pattern VIDEO = Pattern.compile("(?:[?&]v=|youtu\\.be/|/live/|/shorts/|/embed/|/video/)([A-Za-z0-9_-]{11})(?![A-Za-z0-9_-])");
    private static final Pattern CHANNEL = Pattern.compile("(UC[A-Za-z0-9_-]{22})");
    private static final Pattern HANDLE = Pattern.compile("@([\\p{L}\\p{N}_.\\-·]{3,30})");
    private static final int MAX_BODY = 8_000_000;

    private final String input;
    private final int minSeconds;
    private final AtomicLong received = new AtomicLong();
    private volatile Status status = Status.OFF;
    private volatile String detail = "";
    private volatile int generation;
    private int attempt;
    private String chatId;
    private String pageToken;
    private String title = "";
    private boolean first;

    /** @param minSeconds shortest time between two requests (saves the key's daily quota) */
    public YouTubeSource(String videoOrChannel, int minSeconds) {
        this.input = videoOrChannel == null ? "" : videoOrChannel.strip();
        this.minSeconds = Math.max(1, minSeconds);
    }

    /** The video id in a link, or a bare 11-character id, or null. */
    public static String videoId(String text) {
        String s = text == null ? "" : text.strip();
        Matcher m = VIDEO.matcher(s);
        if (m.find()) {
            return m.group(1);
        }
        return s.matches("[A-Za-z0-9_-]{11}") ? s : null;
    }

    @Override
    public Platform platform() {
        return Platform.YOUTUBE;
    }

    @Override
    public String target() {
        return title.isEmpty() ? input : title;
    }

    @Override
    public Status status() {
        return status;
    }

    @Override
    public String detail() {
        return detail;
    }

    @Override
    public long received() {
        return received.get();
    }

    @Override
    public void start() {
        int gen = ++generation;
        received.set(0);
        attempt = 0;
        chatId = null;
        pageToken = null;
        first = true;
        if (input.isEmpty()) {
            fail("Paste a link to your live video, or your @handle");
            return;
        }
        if (StreamSecrets.get(StreamSecrets.YOUTUBE_KEY).isEmpty()) {
            fail("Add your YouTube API key first, or read the chat page instead");
            return;
        }
        status = Status.CONNECTING;
        detail = "Finding the live chat";
        resolve(gen);
    }

    @Override
    public void stop() {
        generation++;
        status = Status.OFF;
        detail = "";
    }

    private void fail(String why) {
        status = Status.FAILED;
        detail = why;
    }

    // ------------------------------------------------------------------ requests

    /** Ends the whole attempt with a message for the player (a wrong key, no live stream, ...). */
    private static final class Stop extends RuntimeException {
        Stop(String message) {
            super(message, null, false, false);
        }
    }

    private CompletableFuture<JsonObject> get(String path) {
        HttpRequest r = HttpRequest.newBuilder(URI.create(endpoint + path)).timeout(Duration.ofSeconds(15))
                .header("X-Goog-Api-Key", StreamSecrets.get(StreamSecrets.YOUTUBE_KEY)).header("Accept", "application/json").GET().build();
        return Net.client().sendAsync(r, HttpResponse.BodyHandlers.ofInputStream()).thenApplyAsync(resp -> {
            String body;
            try (var in = resp.body()) {
                body = new String(in.readNBytes(MAX_BODY), StandardCharsets.UTF_8);
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            JsonObject o;
            try {
                JsonElement e = JsonParser.parseString(body);
                o = e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
            } catch (RuntimeException e) {
                o = new JsonObject();
            }
            int code = resp.statusCode();
            if (code == 200) {
                return o;
            }
            String reason = errorReason(o);
            switch (reason) {
                case "quotaExceeded", "dailyLimitExceeded" -> throw new Stop("This key's daily YouTube quota is used up. It resets at midnight Pacific time");
                case "keyInvalid", "badRequest", "API_KEY_INVALID" -> throw new Stop("YouTube did not accept the API key");
                case "liveChatEnded" -> throw new Stop("The live chat has ended");
                case "liveChatDisabled" -> throw new Stop("Live chat is turned off for this stream");
                case "liveChatNotFound", "videoNotFound" -> throw new Stop("That live chat was not found");
                case "accessNotConfigured", "SERVICE_DISABLED" -> throw new Stop("Switch on \"YouTube Data API v3\" for this key in Google Cloud");
                default -> {
                }
            }
            if (code == 401 || code == 403) {
                throw new Stop("YouTube refused this request (" + code + ")");
            }
            throw new IllegalStateException("HTTP " + code);
        }, Net.timer());
    }

    private static String errorReason(JsonObject o) {
        try {
            JsonObject err = o.getAsJsonObject("error");
            JsonArray list = err.getAsJsonArray("errors");
            if (list != null && !list.isEmpty()) {
                return list.get(0).getAsJsonObject().get("reason").getAsString();
            }
            return err.get("status").getAsString();
        } catch (RuntimeException e) {
            return "";
        }
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static JsonArray items(JsonObject o) {
        return o.has("items") && o.get("items").isJsonArray() ? o.getAsJsonArray("items") : new JsonArray();
    }

    private static String str(JsonObject o, String... path) {
        JsonElement e = o;
        for (String p : path) {
            if (e == null || !e.isJsonObject() || !e.getAsJsonObject().has(p)) {
                return "";
            }
            e = e.getAsJsonObject().get(p);
        }
        return e != null && e.isJsonPrimitive() ? e.getAsString() : "";
    }

    // ------------------------------------------------------------------ finding the chat

    private void resolve(int gen) {
        String video = videoId(input);
        CompletableFuture<String> id;
        if (video != null) {
            id = CompletableFuture.completedFuture(video);
        } else {
            Matcher ch = CHANNEL.matcher(input);
            CompletableFuture<String> channel;
            if (ch.find()) {
                channel = CompletableFuture.completedFuture(ch.group(1));
            } else {
                Matcher h = HANDLE.matcher(input.startsWith("@") || input.contains("/") ? input : "@" + input);
                if (!h.find()) {
                    fail("That does not look like a video link or a @handle");
                    return;
                }
                channel = get("/channels?part=id&forHandle=" + enc("@" + h.group(1))).thenApply(o -> {
                    JsonArray a = items(o);
                    if (a.isEmpty()) {
                        throw new Stop("No YouTube channel with that handle");
                    }
                    return str(a.get(0).getAsJsonObject(), "id");
                });
            }
            id = channel.thenCompose(c -> get("/search?part=id&eventType=live&type=video&maxResults=1&channelId=" + enc(c))).thenApply(o -> {
                JsonArray a = items(o);
                if (a.isEmpty()) {
                    throw new Stop("That channel is not live right now");
                }
                return str(a.get(0).getAsJsonObject(), "id", "videoId");
            });
        }
        id.thenCompose(v -> get("/videos?part=snippet,liveStreamingDetails&id=" + enc(v))).whenComplete((o, err) -> {
            if (gen != generation) {
                return;
            }
            if (err != null) {
                trouble(gen, err, () -> resolve(gen));
                return;
            }
            JsonArray a = items(o);
            String chat = a.isEmpty() ? "" : str(a.get(0).getAsJsonObject(), "liveStreamingDetails", "activeLiveChatId");
            if (chat.isEmpty()) {
                fail(a.isEmpty() ? "That video was not found" : "That video has no live chat right now");
                return;
            }
            title = ChatText.clean(str(a.get(0).getAsJsonObject(), "snippet", "title"), 60);
            chatId = chat;
            poll(gen);
        });
    }

    private void trouble(int gen, Throwable err, Runnable again) {
        if (gen != generation) {
            return;
        }
        Throwable c = err;
        while (c.getCause() != null && !(c instanceof Stop)) {
            c = c.getCause();
        }
        if (c instanceof Stop) {
            fail(c.getMessage());
            return;
        }
        attempt++;
        long wait = Net.backoffMs(attempt + 1);
        status = attempt > 4 ? Status.FAILED : Status.RETRYING;
        detail = (c instanceof IllegalStateException ? "YouTube had a problem" : Net.reason(err)) + ". Trying again in "
                + Math.max(1, Math.round(wait / 1000f)) + " s";
        Net.timer().schedule(() -> {
            if (gen == generation) {
                again.run();
            }
        }, wait, TimeUnit.MILLISECONDS);
    }

    // ------------------------------------------------------------------ messages

    private void poll(int gen) {
        String path = "/liveChat/messages?part=snippet,authorDetails&maxResults=2000&liveChatId=" + enc(chatId)
                + (pageToken != null ? "&pageToken=" + enc(pageToken) : "");
        get(path).whenComplete((o, err) -> {
            if (gen != generation) {
                return;
            }
            if (err != null) {
                trouble(gen, err, () -> poll(gen));
                return;
            }
            attempt = 0;
            status = Status.LIVE;
            detail = "Reading the live chat";
            for (JsonElement e : items(o)) {
                if (e.isJsonObject()) {
                    message(e.getAsJsonObject(), first);
                }
            }
            first = false;
            String next = str(o, "nextPageToken");
            pageToken = next.isEmpty() ? pageToken : next;
            if (o.has("offlineAt")) {
                fail("The stream has ended");
                return;
            }
            long asked = 0;
            try {
                asked = o.get("pollingIntervalMillis").getAsLong();
            } catch (RuntimeException ignored) {
                // Not given: the player's own interval applies.
            }
            long wait = Math.max(minSeconds * 1000L, Math.min(120_000, asked));
            Net.timer().schedule(() -> {
                if (gen == generation) {
                    poll(gen);
                }
            }, wait, TimeUnit.MILLISECONDS);
        });
    }

    private void message(JsonObject m, boolean history) {
        String text = str(m, "snippet", "displayMessage");
        String user = str(m, "authorDetails", "channelId");
        String name = str(m, "authorDetails", "displayName");
        if (text.isEmpty() || user.isEmpty()) {
            return;
        }
        received.incrementAndGet();
        ChatHub.get().offer(new ChatMessage(Platform.YOUTUBE, ChatText.clean(user, 40), ChatText.name(name.replaceFirst("^@", "")), ChatText.message(text), 0,
                "true".equals(str(m, "authorDetails", "isChatModerator")), "true".equals(str(m, "authorDetails", "isChatOwner")),
                "true".equals(str(m, "authorDetails", "isChatSponsor")), history, ChatText.clean(str(m, "id"), 120).toLowerCase(Locale.ROOT),
                System.currentTimeMillis()));
    }
}
