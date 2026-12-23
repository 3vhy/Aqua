package dev.aqua.client.phone.store;

import dev.aqua.client.Aqua;
import dev.aqua.client.web.WebAddress;
import org.jetbrains.annotations.Nullable;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Serves the files of one open web app to the phone's browser, only on this computer (127.0.0.1) and only under a
 * random path. Each open app gets its own port, so apps cannot see each other's data, and the page may load
 * nothing from the internet.
 */
public final class PackServer implements AutoCloseable {
    private static final int MAX_SAVE = 256 << 10;
    private static final String POLICY = "default-src 'self' 'unsafe-inline' 'wasm-unsafe-eval' data: blob:; connect-src 'self'; object-src 'none'; "
            + "base-uri 'none'; form-action 'none'; frame-ancestors 'none'; sandbox allow-scripts allow-same-origin allow-pointer-lock";
    private static final String SCRIPT = """
            (()=>{const at=new URL('.',document.currentScript.src);window.aqua={
            save:v=>fetch(new URL('save',at),{method:'POST',body:JSON.stringify(v)}).then(r=>r.ok),
            load:()=>fetch(new URL('load',at)).then(r=>r.status==200?r.json():null).catch(()=>null)}})();
            """;
    private static final Map<String, String> TYPES = Map.ofEntries(Map.entry("html", "text/html; charset=utf-8"), Map.entry("js", "text/javascript; charset=utf-8"),
            Map.entry("mjs", "text/javascript; charset=utf-8"), Map.entry("css", "text/css; charset=utf-8"), Map.entry("json", "application/json; charset=utf-8"),
            Map.entry("png", "image/png"), Map.entry("jpg", "image/jpeg"), Map.entry("jpeg", "image/jpeg"), Map.entry("gif", "image/gif"), Map.entry("webp", "image/webp"),
            Map.entry("svg", "image/svg+xml"), Map.entry("ico", "image/x-icon"), Map.entry("woff", "font/woff"), Map.entry("woff2", "font/woff2"), Map.entry("ttf", "font/ttf"),
            Map.entry("mp3", "audio/mpeg"), Map.entry("ogg", "audio/ogg"), Map.entry("wav", "audio/wav"), Map.entry("m4a", "audio/mp4"), Map.entry("mp4", "video/mp4"),
            Map.entry("webm", "video/webm"), Map.entry("wasm", "application/wasm"), Map.entry("txt", "text/plain; charset=utf-8"));

    private final Pack pack;
    private final ServerSocket socket;
    private final String token;
    private final ExecutorService pool;

    PackServer(Pack pack) throws IOException {
        this.pack = pack;
        byte[] r = new byte[24];
        new SecureRandom().nextBytes(r);
        token = HexFormat.of().formatHex(r);
        socket = new ServerSocket(0, 32, InetAddress.getByName("127.0.0.1"));
        pool = Executors.newFixedThreadPool(6, run -> {
            Thread t = new Thread(run, "Aqua phone app " + pack.id);
            t.setDaemon(true);
            return t;
        });
        WebAddress.allowLoopback(socket.getLocalPort());
        Thread t = new Thread(this::listen, "Aqua phone app server");
        t.setDaemon(true);
        t.start();
    }

    public String origin() {
        return "http://127.0.0.1:" + socket.getLocalPort() + "/";
    }

    public String url() {
        return origin() + token + "/index.html";
    }

    static Path saved(String id) {
        return Aqua.config().dir().resolve("phone").resolve("apps").resolve(id + ".json");
    }

    private void listen() {
        while (!socket.isClosed()) {
            try {
                Socket s = socket.accept();
                pool.execute(() -> {
                    try (s) {
                        s.setSoTimeout(5000);
                        answer(s);
                    } catch (IOException | RuntimeException ignored) {
                        // The browser went away, or it was no proper request.
                    }
                });
            } catch (IOException | java.util.concurrent.RejectedExecutionException e) {
                return; // closed
            }
        }
    }

    @Nullable
    private static String line(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        for (int c; (c = in.read()) != '\n'; ) {
            if (c < 0 || b.size() > 8192) {
                return null;
            }
            if (c != '\r') {
                b.write(c);
            }
        }
        return b.toString(StandardCharsets.ISO_8859_1);
    }

    private void answer(Socket s) throws IOException {
        InputStream in = new BufferedInputStream(s.getInputStream());
        String first = line(in);
        String[] q = first == null ? new String[0] : first.split(" ");
        if (q.length != 3) {
            return;
        }
        String host = "", origin = "";
        int length = 0;
        for (int i = 0; i < 100; i++) {
            String h = line(in);
            if (h == null) {
                return;
            }
            if (h.isEmpty()) {
                break;
            }
            int c = h.indexOf(':');
            String k = c < 0 ? "" : h.substring(0, c).toLowerCase(Locale.ROOT), v = h.substring(c + 1).strip();
            switch (k) {
                case "host" -> host = v;
                case "origin" -> origin = v;
                case "content-length" -> length = v.matches("\\d{1,9}") ? Integer.parseInt(v) : -1;
                default -> {
                }
            }
        }
        OutputStream out = s.getOutputStream();
        String own = "127.0.0.1:" + socket.getLocalPort(), start = "/" + token + "/";
        String path = q[1].replaceAll("[?#].*", "");
        if (!host.equals(own) || !path.startsWith(start)) {
            send(out, "404 Not Found", "text/plain", new byte[0]);
            return;
        }
        path = URLDecoder.decode(path.substring(start.length()).replace("+", "%2B"), StandardCharsets.UTF_8);
        switch (q[0] + " " + path) {
            case "GET _aqua/aqua.js" -> send(out, "200 OK", TYPES.get("js"), SCRIPT.getBytes(StandardCharsets.UTF_8));
            case "GET _aqua/load" -> {
                Path f = saved(pack.id);
                boolean there = Files.isRegularFile(f) && Files.size(f) <= MAX_SAVE;
                send(out, there ? "200 OK" : "204 No Content", TYPES.get("json"), there ? Files.readAllBytes(f) : new byte[0]);
            }
            case "POST _aqua/save" -> {
                if (!origin.equals("http://" + own) || length < 0 || length > MAX_SAVE) {
                    send(out, "413 Content Too Large", "text/plain", new byte[0]);
                    return;
                }
                byte[] body = in.readNBytes(length);
                if (body.length == length) {
                    synchronized (this) {
                        Path f = saved(pack.id), t = f.resolveSibling(pack.id + ".tmp");
                        Files.createDirectories(f.getParent());
                        Files.write(t, body);
                        Files.move(t, f, StandardCopyOption.REPLACE_EXISTING);
                    }
                    send(out, "200 OK", "text/plain", new byte[0]);
                }
            }
            default -> {
                byte[] data = q[0].equals("GET") ? pack.files.get(path.isEmpty() ? "index.html" : path) : null;
                String type = TYPES.getOrDefault(path.substring(path.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT), "application/octet-stream");
                send(out, data == null ? "404 Not Found" : "200 OK", path.isEmpty() ? TYPES.get("html") : type, data == null ? new byte[0] : data);
            }
        }
    }

    private static void send(OutputStream out, String status, String type, byte[] body) throws IOException {
        String head = "HTTP/1.1 " + status + "\r\nContent-Type: " + type + "\r\nContent-Length: " + body.length
                + "\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nReferrer-Policy: no-referrer\r\nPermissions-Policy: camera=(), microphone=(), geolocation=(), clipboard-read=()"
                + "\r\nContent-Security-Policy: " + POLICY + "\r\nConnection: close\r\n\r\n";
        out.write(head.getBytes(StandardCharsets.ISO_8859_1));
        out.write(body);
        out.flush();
    }

    @Override
    public void close() {
        WebAddress.forgetLoopback(socket.getLocalPort());
        try {
            socket.close();
        } catch (IOException ignored) {
            // Nothing left to do with it.
        }
        pool.shutdown();
    }
}
