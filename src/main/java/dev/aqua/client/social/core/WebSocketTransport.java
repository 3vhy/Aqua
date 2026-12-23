package dev.aqua.client.social.core;

import dev.aqua.relay.RelayProtocol;

import java.io.ByteArrayOutputStream;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/** {@link Transport} over a WebSocket, with the JDK's own client. */
public final class WebSocketTransport implements Transport, WebSocket.Listener {
    private static volatile HttpClient http;

    private final ArrayDeque<Object> queue = new ArrayDeque<>();
    private final AtomicLong queued = new AtomicLong();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final StringBuilder text = new StringBuilder();
    private final ByteArrayOutputStream binary = new ByteArrayOutputStream();
    private volatile WebSocket socket;
    private volatile Events events;
    private boolean sending;

    private static HttpClient http() {
        HttpClient h = http;
        if (h == null) {
            synchronized (WebSocketTransport.class) {
                h = http;
                if (h == null) {
                    http = h = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
                }
            }
        }
        return h;
    }

    @Override
    public void open(RelayAddress address, Events e) {
        events = e;
        http().newWebSocketBuilder().connectTimeout(Duration.ofSeconds(12)).buildAsync(address.uri(), this).whenComplete((ws, error) -> {
            if (error != null) {
                finish(reason(error));
            } else if (closed.get()) {
                ws.abort();
            }
        });
    }

    private static String reason(Throwable t) {
        while (t.getCause() != null && (t instanceof java.util.concurrent.CompletionException || t.getMessage() == null
                || t.getCause() instanceof java.net.UnknownHostException || t.getCause() instanceof java.nio.channels.UnresolvedAddressException)) {
            t = t.getCause();
        }
        if (t instanceof java.net.http.WebSocketHandshakeException) {
            return "That address answered, but it is not an Aqua relay";
        }
        if (t instanceof java.nio.channels.UnresolvedAddressException || t instanceof java.net.UnknownHostException) {
            return "There is no server with that address";
        }
        if (t instanceof java.net.http.HttpTimeoutException) {
            return "The relay did not answer";
        }
        if (t instanceof javax.net.ssl.SSLException) {
            return "The relay's certificate could not be checked";
        }
        return "Could not reach the relay";
    }

    @Override
    public void onOpen(WebSocket ws) {
        socket = ws;
        if (closed.get()) {
            ws.abort();
            return;
        }
        events.opened();
        pump();
        ws.request(1);
    }

    @Override
    public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
        if (text.length() + data.length() > RelayProtocol.MAX_TEXT * 4) {
            fail("The relay sent something too large");
            return null;
        }
        text.append(data);
        if (last) {
            String s = text.toString();
            text.setLength(0);
            events.text(s);
        }
        ws.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onBinary(WebSocket ws, ByteBuffer data, boolean last) {
        if (binary.size() + data.remaining() > RelayProtocol.MAX_MESSAGE + 64) {
            fail("The relay sent something too large");
            return null;
        }
        byte[] part = new byte[data.remaining()];
        data.get(part);
        if (last && binary.size() == 0) {
            events.binary(part);
        } else {
            binary.writeBytes(part);
            if (last) {
                byte[] all = binary.toByteArray();
                binary.reset();
                events.binary(all);
            }
        }
        ws.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onClose(WebSocket ws, int status, String reason) {
        finish("The relay closed the connection");
        return null;
    }

    @Override
    public void onError(WebSocket ws, Throwable error) {
        finish("The connection to the relay was lost");
    }

    private void fail(String why) {
        WebSocket ws = socket;
        if (ws != null) {
            ws.abort();
        }
        finish(why);
    }

    private void finish(String why) {
        if (closed.compareAndSet(false, true)) {
            events.closed(why);
        }
    }

    @Override
    public void sendText(String message) {
        enqueue(message);
    }

    @Override
    public void sendBinary(byte[] message) {
        queued.addAndGet(message.length);
        enqueue(message);
    }

    /** Sends an empty ping so that routers in between keep the connection. */
    public void ping() {
        enqueue(ByteBuffer.allocate(0));
    }

    private void enqueue(Object o) {
        synchronized (queue) {
            queue.add(o);
        }
        pump();
    }

    /** The JDK's WebSocket allows one send at a time: the next starts when the last one is done. */
    private void pump() {
        WebSocket ws = socket;
        if (ws == null || closed.get()) {
            return;
        }
        Object o;
        synchronized (queue) {
            if (sending || (o = queue.poll()) == null) {
                return;
            }
            sending = true;
        }
        CompletableFuture<WebSocket> f = switch (o) {
            case String s -> ws.sendText(s, true);
            case byte[] b -> ws.sendBinary(ByteBuffer.wrap(b), true);
            default -> ws.sendPing((ByteBuffer) o);
        };
        f.whenCompleteAsync((w, error) -> {
            if (o instanceof byte[] b) {
                queued.addAndGet(-b.length);
            }
            synchronized (queue) {
                sending = false;
            }
            if (error != null) {
                fail("The connection to the relay was lost");
            } else {
                pump();
            }
        });
    }

    @Override
    public long queued() {
        return queued.get();
    }

    @Override
    public void close() {
        WebSocket ws = socket;
        if (closed.compareAndSet(false, true) && ws != null) {
            ws.sendClose(WebSocket.NORMAL_CLOSURE, "").orTimeout(2, java.util.concurrent.TimeUnit.SECONDS)
                    .whenComplete((w, e) -> ws.abort());
        }
    }
}
