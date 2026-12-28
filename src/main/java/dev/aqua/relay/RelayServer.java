package dev.aqua.relay;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingDeque;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A small relay for the Aqua network. It passes encrypted envelopes between Aqua players and cannot
 * read them. Run it from the mod's jar with Java 21 or newer:
 *
 * <pre>java -cp aqua-client.jar dev.aqua.relay.RelayServer --port 8787</pre>
 *
 * <p>Everything is kept in memory. It writes no log of messages, numbers or addresses. Put a web
 * server that does TLS in front of it (Caddy, nginx, a tunnel) and give players the {@code wss://}
 * address; plain {@code ws://} is only accepted by Aqua for this computer and the local network.
 */
public final class RelayServer implements AutoCloseable {
    /** Limits and addresses; the defaults suit a few hundred players on a small machine. */
    public static final class Options {
        public String bind = "0.0.0.0";
        public int port = RelayProtocol.DEFAULT_PORT;
        /** The host players type, when a proxy in front changes the Host header. Empty = use the header. */
        public String publicHost = "";
        /**
         * Everyone arrives through a proxy on another machine (a cloud host): limits count the address that proxy
         * reports. Only for a relay that cannot be reached any other way, because anyone could claim any address.
         */
        public boolean behindProxy;
        public int maxConnections = 2000;
        public int maxPerAddress = 24;
        public int connectsPerMinute = 90;
        /** Sustained limits for one connection; a burst of two seconds' worth is allowed. */
        public int messagesPerSecond = 160;
        public int bytesPerSecond = 600 * 1024;
        public int storedPerMinute = 240;
        public int lookupsPerMinute = 40;
        public long mailboxBytes = 128L * 1024 * 1024;
        /** Configs kept on the board everyone can see (Discover); 0 turns it off. */
        public int boardConfigs = 2000;
        /** Where the board is kept between restarts; empty = only in memory. */
        public String boardFile = "";
    }

    private record Bundle(byte[] ed, byte[] x, byte[] xs) {}

    private record Mail(long from, byte[] body, long time) {}

    private static final String GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
    private static final HexFormat HEX = HexFormat.of();

    private final Options opt;
    private final ServerSocket server;
    private final SecureRandom random = new SecureRandom();
    private final Map<Long, Client> online = new ConcurrentHashMap<>();
    /** Public keys of players seen lately, so someone who has a number can write to it. */
    private final Map<Long, Bundle> bundles = new LinkedHashMap<>(256, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Bundle> e) {
            return size() > 100_000;
        }
    };
    private final Map<Long, ArrayDeque<Mail>> mail = new HashMap<>();
    private long mailTotal;
    private final Board board;
    private final Map<String, List<Client>> tags = new HashMap<>();
    private final Map<String, int[]> perAddress = new HashMap<>();
    private final AtomicInteger connections = new AtomicInteger();
    private final AtomicLong passed = new AtomicLong();
    private volatile boolean closed;

    public RelayServer(Options options) throws IOException {
        opt = options;
        board = new Board(opt.boardConfigs, opt.boardFile.isEmpty() ? null : java.nio.file.Path.of(opt.boardFile));
        server = new ServerSocket();
        server.setReuseAddress(true);
        server.bind(new InetSocketAddress(InetAddress.getByName(opt.bind), opt.port), 128);
    }

    /** Starts accepting players in the background. */
    public RelayServer start() {
        Thread.ofPlatform().name("Aqua relay").daemon(true).start(this::accept);
        Thread.ofPlatform().name("Aqua relay cleanup").daemon(true).start(this::cleanup);
        return this;
    }

    public int port() {
        return server.getLocalPort();
    }

    public int players() {
        return online.size();
    }

    /** Envelopes passed on since the start. */
    public long passed() {
        return passed.get();
    }

    /** Envelopes waiting for players who are away. */
    public int waiting() {
        synchronized (mail) {
            return mail.values().stream().mapToInt(ArrayDeque::size).sum();
        }
    }

    @Override
    public void close() {
        closed = true;
        board.tidy(System.currentTimeMillis());
        try {
            server.close();
        } catch (IOException ignored) {
        }
        for (Client c : online.values()) {
            c.drop();
        }
    }

    private void accept() {
        while (!closed) {
            try {
                Socket s = server.accept();
                if (connections.get() >= opt.maxConnections) {
                    s.close();
                    continue;
                }
                connections.incrementAndGet();
                Thread.ofVirtual().start(() -> {
                    Client c = new Client(s);
                    try {
                        c.run();
                    } catch (IOException | RuntimeException e) {
                        // The player left or sent something broken: the connection just ends.
                    } finally {
                        c.finish();
                        connections.decrementAndGet();
                    }
                });
            } catch (IOException e) {
                if (closed) {
                    return;
                }
                pause(50);
            }
        }
    }

    private void cleanup() {
        while (!closed) {
            pause(60_000);
            board.tidy(System.currentTimeMillis());
            long old = System.currentTimeMillis() - RelayProtocol.MAILBOX_MS;
            synchronized (mail) {
                for (Iterator<ArrayDeque<Mail>> it = mail.values().iterator(); it.hasNext(); ) {
                    ArrayDeque<Mail> box = it.next();
                    while (!box.isEmpty() && box.peekFirst().time < old) {
                        mailTotal -= box.pollFirst().body.length;
                    }
                    if (box.isEmpty()) {
                        it.remove();
                    }
                }
            }
            synchronized (perAddress) {
                perAddress.values().removeIf(v -> v[0] <= 0 && ++v[2] > 2);
                perAddress.values().forEach(v -> v[1] = 0);
            }
        }
    }

    private static void pause(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Counts open connections and new ones this minute for an address (kept in memory only while needed). */
    private boolean enter(String address) {
        synchronized (perAddress) {
            int[] v = perAddress.computeIfAbsent(address, k -> new int[3]);
            v[2] = 0;
            if (v[0] >= opt.maxPerAddress || v[1] >= opt.connectsPerMinute) {
                return false;
            }
            v[0]++;
            v[1]++;
            return true;
        }
    }

    private void leave(String address) {
        synchronized (perAddress) {
            int[] v = perAddress.get(address);
            if (v != null) {
                v[0]--;
            }
        }
    }

    private void deliver(long from, long to, byte kind, byte[] body) {
        Client target = online.get(to);
        if (target != null && target.sendEnvelope(kind, from, body)) {
            passed.incrementAndGet();
            return;
        }
        if (kind != RelayProtocol.STORED) {
            return;
        }
        synchronized (mail) {
            // They may have connected a moment ago (a login empties the mailbox under this lock).
            target = online.get(to);
            if (target != null && target.sendEnvelope(kind, from, body)) {
                passed.incrementAndGet();
                return;
            }
            ArrayDeque<Mail> box = mail.computeIfAbsent(to, k -> new ArrayDeque<>());
            int bytes = box.stream().mapToInt(m -> m.body.length).sum();
            if (box.size() >= RelayProtocol.MAILBOX_ENVELOPES || bytes + body.length > RelayProtocol.MAILBOX_BYTES
                    || mailTotal + body.length > opt.mailboxBytes) {
                if (box.isEmpty()) {
                    mail.remove(to);
                }
                return;
            }
            box.addLast(new Mail(from, body, System.currentTimeMillis()));
            mailTotal += body.length;
        }
    }

    /** Refills steadily; {@link #take} says how long to wait before the next message is due. */
    private static final class Bucket {
        private final double perMs;
        private final double burst;
        private double level;
        private long at = System.nanoTime();

        Bucket(double perSecond, double burst) {
            this.perMs = perSecond / 1000.0;
            this.burst = burst;
            this.level = burst;
        }

        long take(double n) {
            long now = System.nanoTime();
            level = Math.min(burst, level + (now - at) / 1e6 * perMs);
            at = now;
            level -= n;
            return level >= 0 ? 0 : (long) Math.ceil(-level / perMs);
        }

        boolean tryTake() {
            if (take(1) == 0) {
                return true;
            }
            level += 1;
            return false;
        }
    }

    private final class Client {
        private final Socket socket;
        private final LinkedBlockingDeque<byte[]> out = new LinkedBlockingDeque<>();
        private final AtomicLong outBytes = new AtomicLong();
        private final Bucket messages = new Bucket(opt.messagesPerSecond, opt.messagesPerSecond * 2.0);
        private final Bucket bytes = new Bucket(opt.bytesPerSecond, opt.bytesPerSecond * 2.0);
        private final Bucket stored = new Bucket(opt.storedPerMinute / 60.0, Math.max(40, opt.storedPerMinute / 2.0));
        private final Bucket lookups = new Bucket(opt.lookupsPerMinute / 60.0, Math.max(10, opt.lookupsPerMinute / 2.0));
        /** Looking through the board; putting something on it costs more. */
        private final Bucket board = new Bucket(3, 60);
        private final Bucket posts = new Bucket(10 / 3600.0, 10);
        private final byte[] nonce = new byte[32];
        private String address;
        private String host = "";
        private long number;
        private volatile boolean gone;
        private final List<String> myTags = new ArrayList<>();

        Client(Socket s) {
            socket = s;
        }

        void run() throws IOException {
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(10_000);
            InputStream raw = new BufferedInputStream(socket.getInputStream(), 16 * 1024);
            OutputStream os = new BufferedOutputStream(socket.getOutputStream(), 16 * 1024);
            if (!handshake(raw, os)) {
                return;
            }
            Thread.ofVirtual().start(() -> write(os));
            random.nextBytes(nonce);
            text("{\"t\":\"hello\",\"v\":" + RelayProtocol.VERSION + ",\"nonce\":\"" + HEX.formatHex(nonce)
                    + "\",\"time\":" + System.currentTimeMillis() + "}");
            read(new DataInputStream(raw));
        }

        // ---------------------------------------------------------------- HTTP upgrade

        private boolean handshake(InputStream in, OutputStream os) throws IOException {
            Map<String, String> head = new HashMap<>();
            String request = line(in);
            for (int n = 0; ; n++) {
                String l = line(in);
                if (l.isEmpty()) {
                    break;
                }
                if (n > 60) {
                    return false;
                }
                int c = l.indexOf(':');
                if (c > 0) {
                    head.put(l.substring(0, c).trim().toLowerCase(Locale.ROOT), l.substring(c + 1).trim());
                }
            }
            address = socket.getInetAddress().getHostAddress();
            if ((opt.behindProxy || socket.getInetAddress().isLoopbackAddress()) && head.containsKey("x-forwarded-for")) {
                // Behind a proxy: limit by the address the proxy saw.
                String[] hops = head.get("x-forwarded-for").split(",");
                address = hops[hops.length - 1].trim();
            }
            if (!enter(address)) {
                address = null;
                reply(os, "429 Too Many Requests", "Too many connections");
                return false;
            }
            String key = head.get("sec-websocket-key");
            if (!request.startsWith("GET ") || key == null || !"websocket".equalsIgnoreCase(head.get("upgrade"))) {
                reply(os, "426 Upgrade Required", "This is an Aqua relay. Enter its address in Aqua: phone > Friends > Network.");
                return false;
            }
            host = opt.publicHost.isEmpty() ? head.getOrDefault("host", "") : opt.publicHost;
            String accept;
            try {
                accept = Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-1").digest((key + GUID).getBytes(StandardCharsets.US_ASCII)));
            } catch (java.security.GeneralSecurityException e) {
                throw new IOException(e);
            }
            os.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: "
                    + accept + "\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            os.flush();
            return true;
        }

        private static String line(InputStream in) throws IOException {
            StringBuilder b = new StringBuilder();
            int c;
            while ((c = in.read()) != '\n') {
                if (c < 0) {
                    throw new EOFException();
                }
                if (c != '\r') {
                    b.append((char) c);
                }
                if (b.length() > 8192) {
                    throw new IOException("Header too long");
                }
            }
            return b.toString();
        }

        private void reply(OutputStream os, String status, String body) throws IOException {
            byte[] b = body.getBytes(StandardCharsets.UTF_8);
            os.write(("HTTP/1.1 " + status + "\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: " + b.length
                    + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            os.write(b);
            os.flush();
        }

        // ---------------------------------------------------------------- WebSocket frames

        private void read(DataInputStream in) throws IOException {
            byte[] message = null;
            int kind = 0;
            while (!gone) {
                int b0 = in.readUnsignedByte();
                int b1 = in.readUnsignedByte();
                int op = b0 & 15;
                long len = b1 & 127;
                if ((b1 & 128) == 0) {
                    fail("protocol", "Frames from players must be masked");
                    return;
                }
                if (len == 126) {
                    len = in.readUnsignedShort();
                } else if (len == 127) {
                    len = in.readLong();
                }
                if (len < 0 || len > RelayProtocol.MAX_MESSAGE) {
                    fail("size", "That message is too large");
                    return;
                }
                byte[] mask = in.readNBytes(4);
                byte[] data = in.readNBytes((int) len);
                if (mask.length < 4 || data.length < len) {
                    return;
                }
                for (int i = 0; i < data.length; i++) {
                    data[i] ^= mask[i & 3];
                }
                long wait = Math.max(messages.take(1), bytes.take(data.length + 16));
                if (wait > 15_000) {
                    fail("rate", "Too many messages");
                    return;
                }
                if (wait > 0) {
                    // Not reading makes the sender's connection fill up, which slows it down by itself.
                    pause(wait);
                }
                switch (op) {
                    case 8 -> {
                        frame(8, data.length >= 2 ? java.util.Arrays.copyOf(data, 2) : new byte[0]);
                        return;
                    }
                    case 9 -> frame(10, data);
                    case 10 -> {
                    }
                    case 0, 1, 2 -> {
                        if (op != 0) {
                            kind = op;
                            message = data;
                        } else if (message == null) {
                            return;
                        } else {
                            if (message.length + data.length > RelayProtocol.MAX_MESSAGE) {
                                fail("size", "That message is too large");
                                return;
                            }
                            byte[] joined = java.util.Arrays.copyOf(message, message.length + data.length);
                            System.arraycopy(data, 0, joined, message.length, data.length);
                            message = joined;
                        }
                        if ((b0 & 128) != 0) {
                            byte[] done = message;
                            message = null;
                            if (!(kind == 1 ? onText(new String(done, StandardCharsets.UTF_8)) : onEnvelope(done))) {
                                return;
                            }
                        }
                    }
                    default -> {
                        return;
                    }
                }
            }
        }

        private void write(OutputStream os) {
            try {
                while (!gone || !out.isEmpty()) {
                    byte[] f = out.poll(1, TimeUnit.SECONDS);
                    if (f == null) {
                        continue;
                    }
                    os.write(f);
                    outBytes.addAndGet(-f.length);
                    if (out.isEmpty()) {
                        os.flush();
                    }
                }
                os.flush();
            } catch (IOException | InterruptedException e) {
                gone = true;
            }
            try {
                socket.close();
            } catch (IOException ignored) {
            }
        }

        private void frame(int op, byte[] data) {
            int n = data.length;
            ByteBuffer b = ByteBuffer.allocate(n + (n < 126 ? 2 : n < 65536 ? 4 : 10));
            b.put((byte) (128 | op));
            if (n < 126) {
                b.put((byte) n);
            } else if (n < 65536) {
                b.put((byte) 126).putShort((short) n);
            } else {
                b.put((byte) 127).putLong(n);
            }
            b.put(data);
            outBytes.addAndGet(b.capacity());
            out.add(b.array());
        }

        private void text(String s) {
            frame(1, s.getBytes(StandardCharsets.UTF_8));
        }

        private void fail(String code, String why) {
            text("{\"t\":\"error\",\"c\":\"" + code + "\",\"m\":\"" + why + "\"}");
            frame(8, new byte[]{0x03, (byte) 0xF0});
            gone = true;
        }

        void drop() {
            frame(8, new byte[]{0x03, (byte) 0xE9});
            gone = true;
        }

        boolean sendEnvelope(byte kind, long from, byte[] body) {
            long queued = outBytes.get();
            if (gone || queued > (kind == RelayProtocol.STORED ? 4L << 20 : 300L << 10)) {
                return kind == RelayProtocol.LIVE;
            }
            frame(2, ByteBuffer.allocate(9 + body.length).put(kind).putLong(from).put(body).array());
            return true;
        }

        // ---------------------------------------------------------------- messages

        private boolean onEnvelope(byte[] m) {
            if (number == 0 || m.length < 9) {
                fail("auth", "Log in first");
                return false;
            }
            ByteBuffer b = ByteBuffer.wrap(m);
            byte kind = b.get();
            long to = b.getLong();
            if (!RelayProtocol.validNumber(to) || to == number) {
                return true;
            }
            if (kind == RelayProtocol.LIVE) {
                byte[] body = new byte[b.remaining()];
                b.get(body);
                deliver(number, to, kind, body);
            } else if (kind == RelayProtocol.STORED && b.remaining() > 8) {
                long id = b.getLong();
                byte[] body = new byte[b.remaining()];
                b.get(body);
                long wait = stored.take(1);
                if (wait > 0) {
                    pause(Math.min(wait, 5000));
                }
                deliver(number, to, kind, body);
                // The same answer whether they are here or not: numbers cannot be probed for who is online.
                text("{\"t\":\"ok\",\"i\":\"" + Long.toHexString(id) + "\"}");
            }
            return true;
        }

        private boolean onText(String s) {
            Map<String, Object> m = s.length() <= RelayProtocol.MAX_TEXT ? RelayJson.object(s) : null;
            if (m == null) {
                fail("protocol", "That is not a message this relay understands");
                return false;
            }
            String t = RelayJson.string(m, "t");
            if (number == 0) {
                return t.equals("auth") && auth(m);
            }
            switch (t) {
                case "who" -> {
                    long n = RelayJson.number(m, "n");
                    Bundle b = null;
                    if (!lookups.tryTake()) {
                        text("{\"t\":\"error\",\"c\":\"busy\",\"m\":\"Too many lookups, try again in a minute\"}");
                        return true;
                    }
                    synchronized (bundles) {
                        b = bundles.get(n);
                    }
                    text("{\"t\":\"who\",\"n\":" + n + (b == null ? ",\"none\":true}" : ",\"ed\":\"" + HEX.formatHex(b.ed) + "\",\"x\":\""
                            + HEX.formatHex(b.x) + "\",\"xs\":\"" + HEX.formatHex(b.xs) + "\"}"));
                }
                case "tag" -> setTag(RelayJson.string(m, "h"));
                case "find" -> {
                    if (m.get("h") instanceof List<?> l && l.size() <= 200 && lookups.tryTake()) {
                        find(l);
                    }
                }
                case "board" -> board(m);
                default -> {
                }
            }
            return true;
        }

        private void board(Map<String, Object> m) {
            String id = RelayJson.string(m, "id");
            String head = "{\"t\":\"board\",\"r\":" + RelayJson.number(m, "r") + ",";
            String what = RelayJson.string(m, "do");
            if (!board.tryTake() || what.equals("put") && !posts.tryTake()) {
                text(head + "\"busy\":true}");
                return;
            }
            Board b = RelayServer.this.board;
            switch (what) {
                case "put" -> {
                    String got = b.put(number, RelayJson.string(m, "name"), RelayJson.string(m, "by"), (int) RelayJson.number(m, "on"), RelayJson.string(m, "code"),
                            System.currentTimeMillis());
                    text(head + (got == null ? "\"none\":true}" : "\"id\":\"" + got + "\"}"));
                }
                case "list" -> text(head + b.list(number, RelayJson.string(m, "q"), RelayJson.string(m, "s").equals("top"),
                        (int) Math.max(0, Math.min(1000, RelayJson.number(m, "p")))) + "}");
                case "get" -> {
                    String code = b.code(id);
                    text(head + (code == null ? "\"none\":true}" : "\"code\":\"" + code + "\"}"));
                }
                case "use" -> b.used(number, id);
                case "drop" -> {
                    b.drop(number, id);
                    text(head + "\"done\":true}");
                }
                case "report" -> {
                    b.report(number, id);
                    text(head + "\"done\":true}");
                }
                default -> {
                }
            }
        }

        private boolean auth(Map<String, Object> m) {
            byte[] ed, x, xs, sig;
            long n;
            try {
                ed = HEX.parseHex(RelayJson.string(m, "ed"));
                x = HEX.parseHex(RelayJson.string(m, "x"));
                xs = HEX.parseHex(RelayJson.string(m, "xs"));
                sig = HEX.parseHex(RelayJson.string(m, "sig"));
                if (x.length != 32 || !RelayProtocol.verify(ed, RelayProtocol.authMessage(nonce, host), sig)
                        || !RelayProtocol.verify(ed, RelayProtocol.agreementMessage(x), xs)) {
                    fail("auth", "The relay could not check this login");
                    return false;
                }
                n = RelayProtocol.number(ed);
            } catch (IllegalArgumentException | java.security.GeneralSecurityException e) {
                fail("auth", "The relay could not check this login");
                return false;
            }
            synchronized (bundles) {
                bundles.put(n, new Bundle(ed, x, xs));
            }
            try {
                socket.setSoTimeout(90_000);
            } catch (IOException e) {
                return false;
            }
            number = n;
            ArrayDeque<Mail> box;
            Client before = online.put(n, this);
            if (before != null && before != this) {
                before.fail("replaced", "Aqua connected from somewhere else");
            }
            synchronized (mail) {
                box = mail.remove(n);
                if (box != null) {
                    mailTotal -= box.stream().mapToLong(b -> b.body.length).sum();
                }
            }
            text("{\"t\":\"ready\",\"n\":" + n + ",\"queued\":" + (box == null ? 0 : box.size()) + "}");
            long old = System.currentTimeMillis() - RelayProtocol.MAILBOX_MS;
            while (box != null && !box.isEmpty()) {
                Mail one = box.pollFirst();
                if (one.time >= old) {
                    passed.incrementAndGet();
                    frame(2, ByteBuffer.allocate(9 + one.body.length).put(RelayProtocol.STORED).putLong(one.from).put(one.body).array());
                }
            }
            return true;
        }

        private void setTag(String h) {
            synchronized (tags) {
                clearTags();
                if (h.matches("[0-9a-f]{32,64}")) {
                    tags.computeIfAbsent(h, k -> new ArrayList<>()).add(this);
                    myTags.add(h);
                }
            }
        }

        private void clearTags() {
            for (String t : myTags) {
                List<Client> l = tags.get(t);
                if (l != null) {
                    l.remove(this);
                    if (l.isEmpty()) {
                        tags.remove(t);
                    }
                }
            }
            myTags.clear();
        }

        private void find(List<?> hashes) {
            StringBuilder b = new StringBuilder("{\"t\":\"found\",\"m\":[");
            int n = 0;
            synchronized (tags) {
                for (Object h : hashes) {
                    List<Client> l = h instanceof String key ? tags.get(key) : null;
                    if (l == null) {
                        continue;
                    }
                    for (Client c : l) {
                        if (c != this && n < 200) {
                            b.append(n++ > 0 ? "," : "").append("[\"").append(h).append("\",").append(c.number).append("]");
                        }
                    }
                }
            }
            text(b.append("]}").toString());
        }

        void finish() {
            gone = true;
            if (number != 0) {
                online.remove(number, this);
            }
            synchronized (tags) {
                clearTags();
            }
            if (address != null) {
                leave(address);
            }
            // The writer closes the socket after what is still queued; without one, close it here.
            if (host.isEmpty()) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        Options o = new Options();
        for (int i = 0; i < args.length; i++) {
            String a = args[i];
            String v = i + 1 < args.length ? args[i + 1] : "";
            switch (a) {
                case "--port" -> o.port = Integer.parseInt(v);
                case "--bind" -> o.bind = v;
                case "--public-host" -> o.publicHost = v;
                case "--behind-proxy" -> o.behindProxy = v.equals("true");
                case "--board" -> o.boardConfigs = Integer.parseInt(v);
                case "--board-file" -> o.boardFile = v;
                case "--max-players" -> o.maxConnections = Integer.parseInt(v);
                default -> {
                    System.out.println("""
                            Aqua relay
                              --port 8787             port to listen on
                              --bind 0.0.0.0          address to listen on (127.0.0.1 behind a proxy on this machine)
                              --public-host name      the host players type, if your proxy changes the Host header
                              --behind-proxy true     all players come through a cloud host's proxy
                              --max-players 2000      most connections at once
                              --board 2000            shared configs kept for Discover (0 turns it off)
                              --board-file path       keeps them between restarts""");
                    return;
                }
            }
            i++;
        }
        RelayServer r = new RelayServer(o).start();
        System.out.println("Aqua relay is listening on " + o.bind + ":" + r.port());
        System.out.println("On this computer, Aqua can use ws://localhost:" + r.port());
        System.out.println("For friends elsewhere, put TLS in front of it and share the wss:// address.");
        Runtime.getRuntime().addShutdownHook(new Thread(r::close));
        Thread.currentThread().join();
    }
}
