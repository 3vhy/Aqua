package dev.aqua.gametest.sections;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

/** A tiny IRC-over-WebSocket server on this computer that behaves like Twitch's chat endpoint. */
final class MockIrc implements AutoCloseable {
    final AtomicInteger connections = new AtomicInteger();
    private final ServerSocket server = new ServerSocket(0, 5, InetAddress.getByName("127.0.0.1"));
    private final List<String> heard = new CopyOnWriteArrayList<>();
    private volatile Socket client;
    private int ids;

    MockIrc() throws IOException {
        Thread t = new Thread(() -> {
            while (!server.isClosed()) {
                try {
                    Socket s = server.accept();
                    Thread c = new Thread(() -> serve(s), "mock irc client");
                    c.setDaemon(true);
                    c.start();
                } catch (IOException e) {
                    return;
                }
            }
        }, "mock irc");
        t.setDaemon(true);
        t.start();
    }

    String url() {
        return "ws://127.0.0.1:" + server.getLocalPort();
    }

    boolean heard(String start) {
        return heard.stream().anyMatch(s -> s.startsWith(start));
    }

    private void serve(Socket s) {
        try {
            InputStream in = new BufferedInputStream(s.getInputStream());
            StringBuilder head = new StringBuilder();
            while (head.indexOf("\r\n\r\n") < 0) {
                int b = in.read();
                if (b < 0) {
                    return;
                }
                head.append((char) b);
            }
            String key = "";
            for (String l : head.toString().split("\r\n")) {
                if (l.toLowerCase().startsWith("sec-websocket-key:")) {
                    key = l.substring(18).strip();
                }
            }
            String accept = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").getBytes(StandardCharsets.US_ASCII)));
            s.getOutputStream().write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: " + accept + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            s.getOutputStream().flush();
            client = s;
            connections.incrementAndGet();
            while (true) {
                int op = in.read(), len = in.read() & 127;
                if (op < 0) {
                    return;
                }
                if (len == 126) {
                    len = in.read() << 8 | in.read();
                }
                byte[] mask = in.readNBytes(4), data = in.readNBytes(len);
                for (int i = 0; i < data.length; i++) {
                    data[i] ^= mask[i % 4];
                }
                if ((op & 15) == 8) {
                    s.close();
                    return;
                }
                for (String l : new String(data, StandardCharsets.UTF_8).split("\r\n")) {
                    heard.add(l);
                    if (l.startsWith("JOIN ")) {
                        raw(":tmi.twitch.tv 001 justinfan1 :Welcome\r\n@room-id=1 :tmi.twitch.tv ROOMSTATE " + l.substring(5));
                    }
                }
            }
        } catch (Exception e) {
            // The connection was dropped on purpose.
        }
    }

    synchronized void raw(String text) {
        try {
            byte[] b = (text + "\r\n").getBytes(StandardCharsets.UTF_8);
            OutputStream o = client.getOutputStream();
            o.write(0x81);
            if (b.length < 126) {
                o.write(b.length);
            } else {
                o.write(126);
                o.write(b.length >> 8);
                o.write(b.length & 255);
            }
            o.write(b);
            o.flush();
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    void say(String user, String name, String text) {
        raw("@badges=;color=#1E90FF;display-name=" + name + ";id=id" + ids++ + ";mod=0;user-id=" + user + " :" + name.toLowerCase() + "!x@x PRIVMSG #aqua_test :" + text);
    }

    void owner(String user, String name, String text) {
        raw("@badges=broadcaster/1;display-name=" + name + ";id=id" + ids++ + ";user-id=" + user + " :" + name.toLowerCase() + "!x@x PRIVMSG #aqua_test :" + text);
    }

    void drop() {
        try {
            client.close();
        } catch (IOException ignored) {
            // Already gone.
        }
    }

    @Override
    public void close() {
        try {
            server.close();
            if (client != null) {
                client.close();
            }
        } catch (IOException ignored) {
            // Nothing left to close.
        }
    }
}
