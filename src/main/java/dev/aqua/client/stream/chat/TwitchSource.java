package dev.aqua.client.stream.chat;

import dev.aqua.client.util.Problems;

import java.net.URI;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Twitch chat, read anonymously over its public IRC-over-WebSocket endpoint: no account, no key.
 * An anonymous visitor cannot send messages, and this class only ever sends the handshake (CAP, PASS,
 * NICK, JOIN) and PING/PONG.
 */
public final class TwitchSource implements ChatSource {
    /** Twitch's public chat endpoint (the in-game test points this at a local server). */
    public static volatile String endpoint = "wss://irc-ws.chat.twitch.tv:443";

    private static final long IDLE_PING_MS = 90_000;
    private static final long IDLE_DEAD_MS = 150_000;
    private static final int MAX_LINE = 16_384;

    private final String channel;
    private final AtomicLong received = new AtomicLong();
    private volatile Status status = Status.OFF;
    private volatile String detail = "";
    /** Bumped on every start, stop and reconnect: callbacks of an older connection are ignored. */
    private volatile int generation;
    private volatile WebSocket socket;
    private volatile long lastData;
    private volatile boolean joined;
    private volatile int attempt;

    public TwitchSource(String channelOrLink) {
        this.channel = channelName(channelOrLink);
    }

    /** "twitch.tv/Name?x", "@Name" or "Name" as a login name, or "" if it cannot be one. */
    public static String channelName(String text) {
        String s = text == null ? "" : text.strip();
        int i = s.toLowerCase(Locale.ROOT).indexOf("twitch.tv/");
        if (i >= 0) {
            s = s.substring(i + "twitch.tv/".length());
            if (s.startsWith("popout/")) {
                s = s.substring(7);
            }
        }
        int cut = s.length();
        for (char c : new char[]{'/', '?', '#'}) {
            int k = s.indexOf(c, s.startsWith("#") ? 1 : 0);
            if (k >= 0) {
                cut = Math.min(cut, k);
            }
        }
        s = s.substring(0, cut).replaceFirst("^[@#]", "").toLowerCase(Locale.ROOT);
        return s.matches("[a-z0-9_]{1,25}") ? s : "";
    }

    @Override
    public Platform platform() {
        return Platform.TWITCH;
    }

    @Override
    public String target() {
        return channel;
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
        stop();
        if (channel.isEmpty()) {
            status = Status.FAILED;
            detail = "Type your Twitch channel name";
            return;
        }
        attempt = 0;
        received.set(0);
        connect(++generation);
    }

    @Override
    public void stop() {
        generation++;
        status = Status.OFF;
        detail = "";
        WebSocket s = socket;
        socket = null;
        if (s != null) {
            s.sendClose(WebSocket.NORMAL_CLOSURE, "").exceptionally(e -> null);
            Net.timer().schedule(s::abort, 2, TimeUnit.SECONDS);
        }
    }

    private void connect(int gen) {
        if (gen != generation) {
            return;
        }
        status = attempt == 0 ? Status.CONNECTING : Status.RETRYING;
        detail = "Joining " + channel;
        joined = false;
        lastData = System.currentTimeMillis();
        try {
            Net.client().newWebSocketBuilder().connectTimeout(Duration.ofSeconds(12))
                    .buildAsync(URI.create(endpoint), new Listener(gen))
                    .whenComplete((ws, err) -> {
                        if (gen != generation) {
                            if (ws != null) {
                                ws.abort();
                            }
                            return;
                        }
                        if (err != null) {
                            lost(gen, Net.reason(err));
                            return;
                        }
                        socket = ws;
                        // One send at a time, in order: the client requires each to finish first.
                        ws.sendText("CAP REQ :twitch.tv/tags twitch.tv/commands\r\n", true)
                                .thenCompose(w -> w.sendText("PASS SCHMOOPIIE\r\n", true))
                                .thenCompose(w -> w.sendText("NICK justinfan" + (10_000 + (int) (Math.random() * 80_000)) + "\r\n", true))
                                .thenCompose(w -> w.sendText("JOIN #" + channel + "\r\n", true))
                                .exceptionally(e -> {
                                    lost(gen, Net.reason(e));
                                    return null;
                                });
                        Net.timer().schedule(() -> watch(gen), 10, TimeUnit.SECONDS);
                    });
        } catch (RuntimeException e) {
            lost(gen, "The chat address could not be opened");
        }
    }

    /** Checks on the connection every few seconds: was the channel joined, is it still alive. */
    private void watch(int gen) {
        if (gen != generation) {
            return;
        }
        long idle = System.currentTimeMillis() - lastData;
        if (!joined) {
            WebSocket s = socket;
            if (s != null) {
                s.abort();
            }
            attempt = Math.max(attempt, 4);
            lost(gen, "Twitch did not open a channel called " + channel);
            return;
        }
        if (idle > IDLE_DEAD_MS) {
            WebSocket s = socket;
            if (s != null) {
                s.abort();
            }
            lost(gen, "The connection went quiet");
            return;
        }
        WebSocket s = socket;
        if (idle > IDLE_PING_MS && s != null) {
            s.sendText("PING :aqua\r\n", true).exceptionally(e -> null);
        }
        Net.timer().schedule(() -> watch(gen), 15, TimeUnit.SECONDS);
    }

    private synchronized void lost(int gen, String why) {
        if (gen != generation) {
            return;
        }
        int next = ++generation;
        socket = null;
        attempt++;
        long wait = Net.backoffMs(attempt);
        status = attempt > 4 ? Status.FAILED : Status.RETRYING;
        detail = why + ". Trying again in " + Math.max(1, Math.round(wait / 1000f)) + " s";
        Net.timer().schedule(() -> connect(next), wait, TimeUnit.MILLISECONDS);
    }

    private final class Listener implements WebSocket.Listener {
        private final int gen;
        private final StringBuilder buffer = new StringBuilder();

        Listener(int gen) {
            this.gen = gen;
        }

        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            if (gen != generation) {
                ws.abort();
                return null;
            }
            lastData = System.currentTimeMillis();
            buffer.append(data);
            int from = 0;
            int nl;
            while ((nl = buffer.indexOf("\n", from)) >= 0) {
                String line = buffer.substring(from, nl);
                from = nl + 1;
                if (line.endsWith("\r")) {
                    line = line.substring(0, line.length() - 1);
                }
                try {
                    handle(ws, gen, line);
                } catch (RuntimeException e) {
                    Problems.report("A Twitch chat line could not be read", e);
                }
            }
            buffer.delete(0, from);
            if (buffer.length() > MAX_LINE) {
                buffer.setLength(0);
            }
            ws.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket ws, int code, String reason) {
            lost(gen, "Twitch closed the connection");
            return null;
        }

        @Override
        public void onError(WebSocket ws, Throwable error) {
            lost(gen, Net.reason(error));
        }
    }

    private void handle(WebSocket ws, int gen, String line) {
        if (line.isEmpty()) {
            return;
        }
        String tags = "";
        String rest = line;
        if (rest.startsWith("@")) {
            int sp = rest.indexOf(' ');
            if (sp < 0) {
                return;
            }
            tags = rest.substring(1, sp);
            rest = rest.substring(sp + 1);
        }
        String prefix = "";
        if (rest.startsWith(":")) {
            int sp = rest.indexOf(' ');
            if (sp < 0) {
                return;
            }
            prefix = rest.substring(1, sp);
            rest = rest.substring(sp + 1);
        }
        int sp = rest.indexOf(' ');
        String command = sp < 0 ? rest : rest.substring(0, sp);
        String params = sp < 0 ? "" : rest.substring(sp + 1);
        int colon = params.startsWith(":") ? 0 : params.indexOf(" :");
        String trailing = colon < 0 ? "" : params.substring(colon == 0 ? 1 : colon + 2);
        switch (command) {
            case "PING" -> ws.sendText("PONG :" + trailing + "\r\n", true).exceptionally(e -> null);
            // Only sent for a channel that exists (the name list is sent for any name).
            case "ROOMSTATE" -> {
                joined = true;
                attempt = 0;
                status = Status.LIVE;
                detail = "Reading " + channel + "'s chat";
            }
            case "RECONNECT" -> {
                // Twitch is about to restart this server: move over at once.
                attempt = 0;
                ws.abort();
                lost(gen, "Twitch asked to reconnect");
            }
            case "NOTICE" -> {
                if (!joined) {
                    detail = ChatText.clean(trailing, 80);
                }
            }
            case "CLEARMSG" -> ChatHub.get().delete(Platform.TWITCH, parseTags(tags).getOrDefault("target-msg-id", ""), null);
            case "CLEARCHAT" -> {
                String user = parseTags(tags).get("target-user-id");
                if (user != null) {
                    ChatHub.get().delete(Platform.TWITCH, null, user);
                }
            }
            case "PRIVMSG" -> message(parseTags(tags), prefix, trailing);
            default -> {
            }
        }
    }

    private void message(Map<String, String> t, String prefix, String text) {
        int bang = prefix.indexOf('!');
        String login = bang > 0 ? prefix.substring(0, bang) : prefix;
        String display = t.getOrDefault("display-name", "");
        String badges = t.getOrDefault("badges", "");
        String id = t.getOrDefault("user-id", login.toLowerCase(Locale.ROOT));
        if (login.isEmpty() && display.isEmpty()) {
            return;
        }
        if (text.startsWith("\u0001ACTION ")) {
            text = text.substring(8);
        }
        int color = 0;
        String c = t.getOrDefault("color", "");
        if (c.matches("#[0-9a-fA-F]{6}")) {
            color = 0xFF000000 | Integer.parseInt(c.substring(1), 16);
        }
        received.incrementAndGet();
        ChatHub.get().offer(new ChatMessage(Platform.TWITCH, ChatText.clean(id, 40), ChatText.name(display.isBlank() ? login : display),
                ChatText.message(text), color, "1".equals(t.get("mod")) || badges.contains("moderator/"), badges.contains("broadcaster/"),
                "1".equals(t.get("subscriber")) || badges.contains("founder/"), false, ChatText.clean(t.getOrDefault("id", ""), 64),
                System.currentTimeMillis()));
    }

    static Map<String, String> parseTags(String tags) {
        Map<String, String> m = new HashMap<>();
        for (String kv : tags.split(";")) {
            int eq = kv.indexOf('=');
            if (eq > 0) {
                String v = kv.substring(eq + 1);
                if (v.indexOf('\\') >= 0) {
                    v = v.replace("\\s", " ").replace("\\:", ";").replace("\\r", "").replace("\\n", "").replace("\\\\", "\\");
                }
                m.put(kv.substring(0, eq), v);
            }
        }
        return m;
    }
}
