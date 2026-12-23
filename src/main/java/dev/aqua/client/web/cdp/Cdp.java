package dev.aqua.client.web.cdp;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * One DevTools protocol connection to the player's browser, over loopback. Commands are queued and
 * written by their own thread, so nothing here blocks the game; replies complete futures and events
 * go to the page they belong to, on the reader thread.
 */
public final class Cdp implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger("Aqua browser");
    private static final byte[] FRAME_EVENT = "{\"method\":\"Page.screencastFrame\"".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] DATA = "\"data\":\"".getBytes(StandardCharsets.US_ASCII);
    private static final int MAX_MESSAGE = 64 << 20;

    /** Receives a page's events. */
    public interface Session {
        void event(String method, JsonObject params);

        /** A picture of the page: Base64 JPEG in {@code buf}, valid only during the call. */
        default void frame(byte[] buf, int off, int len, int ackId, JsonObject metadata) {}
    }

    private final Socket socket;
    private final WsFrames ws;
    private final AtomicInteger ids = new AtomicInteger();
    private final Map<Integer, CompletableFuture<JsonObject>> waiting = new ConcurrentHashMap<>();
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final LinkedBlockingQueue<String> outgoing = new LinkedBlockingQueue<>();
    private final Session browser;
    private final Runnable onClosed;
    private volatile boolean closed;

    /**
     * @param browser  receives events that belong to no page
     * @param onClosed runs once when the connection ends for any reason
     */
    public Cdp(int port, String path, Session browser, Runnable onClosed) throws IOException {
        this.browser = browser;
        this.onClosed = onClosed;
        socket = new Socket(java.net.Proxy.NO_PROXY);
        socket.setTcpNoDelay(true);
        socket.setReceiveBufferSize(1 << 20);
        socket.connect(new InetSocketAddress(InetAddress.getByAddress(new byte[]{127, 0, 0, 1}), port), 5000);
        socket.setSoTimeout(10000);
        var in = new BufferedInputStream(socket.getInputStream(), 1 << 16);
        String key = WsFrames.newKey();
        socket.getOutputStream().write(("GET " + path + " HTTP/1.1\r\nHost: 127.0.0.1:" + port + "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                + "Sec-WebSocket-Key: " + key + "\r\nSec-WebSocket-Version: 13\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        String head = WsFrames.readHead(in);
        if (!head.startsWith("HTTP/1.1 101") || !head.contains(WsFrames.accept(key))) {
            socket.close();
            throw new IOException("The browser refused the connection");
        }
        socket.setSoTimeout(0);
        ws = new WsFrames(in, socket.getOutputStream(), true, MAX_MESSAGE);
        thread("Aqua browser in", this::readLoop);
        thread("Aqua browser out", this::writeLoop);
    }

    private static void thread(String name, Runnable r) {
        Thread t = new Thread(r, name);
        t.setDaemon(true);
        t.start();
    }

    public boolean closed() {
        return closed;
    }

    public void register(String sessionId, Session s) {
        sessions.put(sessionId, s);
    }

    public void unregister(String sessionId) {
        sessions.remove(sessionId);
    }

    /** Sends a command; {@code session} is null for the browser itself. Never blocks. */
    public CompletableFuture<JsonObject> send(String session, String method, JsonObject params) {
        CompletableFuture<JsonObject> f = new CompletableFuture<>();
        if (closed) {
            f.completeExceptionally(new IOException("The browser is not running"));
            return f;
        }
        int id = ids.incrementAndGet();
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("method", method);
        if (params != null) {
            o.add("params", params);
        }
        if (session != null) {
            o.addProperty("sessionId", session);
        }
        waiting.put(id, f);
        outgoing.add(o.toString());
        if (closed) {
            failAll();
        }
        return f;
    }

    private void writeLoop() {
        try {
            while (!closed) {
                String s = outgoing.take();
                if (s.isEmpty()) {
                    return;
                }
                ws.writeText(s);
            }
        } catch (IOException | InterruptedException e) {
            close();
        }
    }

    private void readLoop() {
        try {
            while (!closed) {
                int type = ws.read();
                if (type == WsFrames.CLOSE) {
                    break;
                }
                try {
                    dispatch(ws.data(), ws.length());
                } catch (RuntimeException e) {
                    LOG.warn("A browser message could not be handled", e);
                }
            }
        } catch (IOException e) {
            // The browser went away; close() tells everyone.
        } finally {
            close();
        }
    }

    private void dispatch(byte[] b, int len) {
        if (startsWith(b, len, FRAME_EVENT) && frame(b, len)) {
            return;
        }
        JsonObject o = JsonParser.parseString(new String(b, 0, len, StandardCharsets.UTF_8)).getAsJsonObject();
        if (o.has("id")) {
            CompletableFuture<JsonObject> f = waiting.remove(o.get("id").getAsInt());
            if (f != null) {
                if (o.has("error")) {
                    f.completeExceptionally(new IOException(o.getAsJsonObject("error").get("message").getAsString()));
                } else {
                    f.complete(o.has("result") ? o.getAsJsonObject("result") : new JsonObject());
                }
            }
            return;
        }
        Session s = o.has("sessionId") ? sessions.get(o.get("sessionId").getAsString()) : browser;
        if (s != null) {
            s.event(o.get("method").getAsString(), o.has("params") ? o.getAsJsonObject("params") : new JsonObject());
        }
    }

    /** Picks the picture out of a frame event without turning megabytes of Base64 into a string. */
    private boolean frame(byte[] b, int len) {
        int d = indexOf(b, FRAME_EVENT.length, Math.min(len, FRAME_EVENT.length + 200), DATA);
        if (d < 0) {
            return false;
        }
        int start = d + DATA.length;
        int end = start;
        while (end < len && b[end] != '"') {
            end++;
        }
        // The rest is "...","metadata":{...},"sessionId":1},"sessionId":"..."}.
        JsonObject o = JsonParser.parseString("{\"params\":{\"data\":\"" + new String(b, end, len - end, StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject p = o.getAsJsonObject("params");
        Session s = o.has("sessionId") ? sessions.get(o.get("sessionId").getAsString()) : null;
        if (s != null) {
            s.frame(b, start, end - start, p.get("sessionId").getAsInt(), p.getAsJsonObject("metadata"));
        }
        return true;
    }

    private static boolean startsWith(byte[] b, int len, byte[] what) {
        return len > what.length && java.util.Arrays.equals(b, 0, what.length, what, 0, what.length);
    }

    private static int indexOf(byte[] b, int from, int to, byte[] what) {
        outer:
        for (int i = from; i + what.length <= to; i++) {
            for (int j = 0; j < what.length; j++) {
                if (b[i + j] != what[j]) {
                    continue outer;
                }
            }
            return i;
        }
        return -1;
    }

    private void failAll() {
        for (Integer id : waiting.keySet()) {
            CompletableFuture<JsonObject> f = waiting.remove(id);
            if (f != null) {
                f.completeExceptionally(new IOException("The browser stopped"));
            }
        }
    }

    @Override
    public void close() {
        synchronized (this) {
            if (closed) {
                return;
            }
            closed = true;
        }
        outgoing.clear();
        outgoing.add("");
        try {
            socket.close();
        } catch (IOException ignored) {
            // already gone
        }
        failAll();
        onClosed.run();
    }

    /** Builds a parameter object: name, value, name, value... */
    public static JsonObject params(Object... kv) {
        JsonObject o = new JsonObject();
        for (int i = 0; i < kv.length; i += 2) {
            String k = (String) kv[i];
            Object v = kv[i + 1];
            if (v instanceof String s) {
                o.addProperty(k, s);
            } else if (v instanceof Number n) {
                o.addProperty(k, n);
            } else if (v instanceof Boolean x) {
                o.addProperty(k, x);
            } else if (v instanceof com.google.gson.JsonElement e) {
                o.add(k, e);
            }
        }
        return o;
    }
}
