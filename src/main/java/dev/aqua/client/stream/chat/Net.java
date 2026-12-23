package dev.aqua.client.stream.chat;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

/** The HTTP client and timer the chat connections share (made on first use). */
final class Net {
    private static HttpClient client;
    private static ScheduledExecutorService timer;

    private Net() {}

    static synchronized HttpClient client() {
        if (client == null) {
            client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(12)).followRedirects(HttpClient.Redirect.NEVER).build();
        }
        return client;
    }

    static synchronized ScheduledExecutorService timer() {
        if (timer == null) {
            timer = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "Aqua live chat");
                t.setDaemon(true);
                return t;
            });
        }
        return timer;
    }

    /** Seconds to wait before try number {@code attempt} (1, 2, 3...): 1, 2, 4 ... 60, each with some jitter. */
    static long backoffMs(int attempt) {
        long base = 1000L << Math.min(6, Math.max(0, attempt - 1));
        base = Math.min(60_000, base);
        return base / 2 + (long) (Math.random() * base / 2) + 250;
    }

    /** What went wrong, without addresses or keys that an exception message could contain. */
    static String reason(Throwable t) {
        Throwable c = t;
        while (c.getCause() != null && c.getCause() != c) {
            c = c.getCause();
        }
        if (c instanceof java.net.UnknownHostException || c instanceof java.nio.channels.UnresolvedAddressException) {
            return "No internet connection, or the address could not be found";
        }
        if (c instanceof java.net.http.HttpTimeoutException || c instanceof java.net.SocketTimeoutException) {
            return "The service took too long to answer";
        }
        if (c instanceof java.net.ConnectException) {
            return "The service could not be reached";
        }
        return "The connection was lost";
    }
}
