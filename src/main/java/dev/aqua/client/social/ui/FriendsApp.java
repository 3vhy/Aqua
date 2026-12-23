package dev.aqua.client.social.ui;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.social.Social;
import dev.aqua.client.social.SocialClient;
import dev.aqua.client.social.core.AquaNumber;
import dev.aqua.client.social.core.Friend;
import dev.aqua.client.social.core.Prefs;
import dev.aqua.client.social.core.RelayAddress;
import dev.aqua.client.social.core.SocialCore;
import net.minecraft.client.MinecraftClient;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Friends, requests, your own card and the network's settings. */
public final class FriendsApp extends SocialApp {
    public FriendsApp() {
        super("friends", "Friends", Icon.USER, 0xFF5AC8FA, 0xFF0A6CE8);
    }

    @Override
    public int badge() {
        return SocialClient.snapshot().requests().size();
    }

    @Override
    protected String emptyText() {
        return "Choose a friend";
    }

    public void showNetwork() {
        show(new Network());
    }

    public void showFriend(long number) {
        show(new Card(number));
    }

    // ------------------------------------------------------------------ list

    @Override
    protected void drawMain(Kit k) {
        float y = title(k, "Friends");
        k.round("add", Icon.PERSON_ADD, "", k.w - 38, top + 26, 18, k.fill, k.accent, () -> show(new Add()));
        SocialCore core = SocialClient.core();
        Friend.Snapshot s = SocialClient.snapshot();
        Kit.Scroll sc = k.beginScroll("friends", 0, y, k.w, k.h - y);
        float x = 16, w = k.w - 32;
        y = connection(k, 6, () -> show(new Network()));
        if (core != null) {
            boolean down = k.tap("mycard", x, y, w, 66, () -> show(new Mine()));
            k.group(x, y, w, 66);
            k.glowRow("mycard", down, x, y, w, 66);
            MinecraftClient mc = MinecraftClient.getInstance();
            Faces.draw(k.ctx, mc.getSession().getUuidOrNull(), x + 36, y + 33, 21, 1);
            k.fit(mc.getSession().getUsername(), x + 70, y + 23, w - 130, 17, Kit.S, k.text);
            k.fit(AquaNumber.format(core.number()), x + 70, y + 45, w - 130, 14, Kit.M, k.text2);
            k.icon(Icon.QR_CODE, x + w - 26, y + 33, 21, k.accent);
            y += 82;
        }
        if (!s.requests().isEmpty()) {
            k.header("Requests", x + 4, y + 6);
            y += 20;
            k.group(x, y, w, s.requests().size() * 104);
            for (int i = 0; i < s.requests().size(); i++) {
                Friend.Request r = s.requests().get(i);
                Faces.draw(k.ctx, r.uuid(), x + 34, y + 32, 20, 1);
                k.fit(r.name(), x + 66, y + 24, w - 80, 16.5f, Kit.S, k.text);
                k.fit("Name not proven, " + AquaNumber.format(r.number()), x + 66, y + 44, w - 80, 12.5f, Kit.R, k.text2);
                float bw = (w - 44) / 2;
                k.button("no" + r.number(), "Decline", x + 16, y + 62, bw, 32, k.fill, k.text, true, () -> core.decline(r.number()));
                k.button("yes" + r.number(), "Accept", x + 28 + bw, y + 62, bw, 32, k.accent, 0xFFFFFFFF, true, () -> core.accept(r.number()));
                y += 104;
                if (i + 1 < s.requests().size()) {
                    k.line(x + 16, y - 0.6f, w - 16);
                }
            }
            y += 16;
        }
        List<Friend> fs = s.friends();
        long on = fs.stream().filter(Friend::online).count();
        if (!fs.isEmpty()) {
            k.header(on > 0 ? "Online: " + on + " of " + fs.size() : fs.size() == 1 ? "1 friend" : fs.size() + " friends", x + 4, y + 6);
            y += 20;
            k.group(x, y, w, fs.size() * 66);
            for (int i = 0; i < fs.size(); i++) {
                row(k, fs.get(i), x, y, w);
                y += 66;
                if (i + 1 < fs.size()) {
                    k.line(x + 68, y - 0.6f, w - 68);
                }
            }
            y += 16;
        } else if (core != null && s.requests().isEmpty()) {
            float cy = y + 70;
            k.icon(Icon.PERSON_ADD, k.w / 2, cy, 40, k.text3);
            k.center("No friends yet", k.w / 2, cy + 40, w, 18, Kit.S, k.text);
            y = cy + 56 + k.paragraph("Swap Aqua numbers with someone, on any server. They have to accept before anything is shared.",
                    x + 20, cy + 54, w - 40, 14.5f, Kit.R, k.text2, true) + 16;
        }
        if (!s.sent().isEmpty()) {
            k.header("Waiting for an answer", x + 4, y + 6);
            y += 20;
            k.group(x, y, w, s.sent().size() * 48);
            for (int i = 0; i < s.sent().size(); i++) {
                Friend.Sent r = s.sent().get(i);
                k.icon(Icon.CLOCK, x + 24, y + 24, 17, k.text3);
                k.fit(AquaNumber.format(r.number()), x + 44, y + 24, w - 130, 15.5f, Kit.M, k.text);
                boolean down = k.tap("cancel" + r.number(), x + w - 78, y + 6, 72, 36, () -> core.cancelRequest(r.number()));
                k.right("Cancel", x + w - 16, y + 24, 14.5f, Kit.M, Colors.fade(k.accent, down ? 0.4f : 1));
                y += 48;
            }
            y += 16;
        }
        k.endScroll(sc, y + bottom + 14);
    }

    private void row(Kit k, Friend f, float x, float y, float w) {
        boolean down = k.tap("friend" + f.number(), x, y, w, 66, () -> show(new Card(f.number())));
        k.glowRow("friend" + f.number(), down, x, y, w, 66);
        face(k, f, x + 34, y + 33, 21);
        float room = w - 68 - (f.online() ? 96 : 28);
        name(k, f, x + 68, y + 23, room, 16.5f, Kit.S);
        k.fit(where(f), x + 68, y + 44, room, 13.5f, Kit.R, f.online() ? k.text2 : k.text3);
        if (f.online()) {
            k.round("msg" + f.number(), Icon.SPEECH, "", x + w - 72, y + 33, 16, k.fill, k.accent, () -> Social.openChat(f.number()));
            k.round("call" + f.number(), Icon.HANDSET, "", x + w - 30, y + 33, 16, k.fill, Kit.GREEN, () -> Social.startCall(f.number(), false));
        } else {
            k.icon(Icon.CHEVRON_RIGHT, x + w - 18, y + 33, 13, k.text3);
        }
    }

    static String where(Friend f) {
        if (f.online()) {
            return f.server() != null ? f.server() : f.status().isEmpty() ? "Online" : f.status();
        }
        if (f.lastSeen() <= 0) {
            return "Offline";
        }
        return "Seen " + ago(f.lastSeen());
    }

    static String ago(long time) {
        long m = Math.max(0, System.currentTimeMillis() - time) / 60_000;
        return m < 1 ? "just now" : m < 60 ? m + " min ago" : m < 48 * 60 ? m / 60 + " h ago" : m / 1440 + " days ago";
    }

    // ------------------------------------------------------------------ a friend

    private final class Card implements Page {
        private final long number;

        Card(long number) {
            this.number = number;
        }

        @Override
        public void draw(Kit k) {
            float y = bar(k, "");
            Friend f = SocialClient.friend(number);
            SocialCore core = SocialClient.core();
            if (f == null || core == null) {
                k.center("Not a friend any more", k.w / 2, k.h / 2, k.w - 40, 16, Kit.M, k.text2);
                return;
            }
            Kit.Scroll sc = k.beginScroll("card" + number, 0, y, k.w, k.h - y);
            float x = 16, w = k.w - 32, cx = k.w / 2;
            face(k, f, cx, 54, 48);
            float nw = Math.min(w - 30, Kit.width(f.name(), 26, Kit.B) + (f.verified() ? 30 : 0));
            name(k, f, cx - nw / 2, 124, w, 26, Kit.B);
            k.center(f.verified() ? where(f) : where(f) + "  ·  Name not proven", cx, 149, w, 14.5f, Kit.R, k.text2);
            y = 174;
            float bw = (w - 24) / 3;
            big(k, "message", Icon.SPEECH, "Message", x, y, bw, k.accent, () -> Social.openChat(number));
            big(k, "voice", Icon.HANDSET, "Call", x + bw + 12, y, bw, Kit.GREEN, () -> Social.startCall(number, false));
            big(k, "video", Icon.VIDEO_CAM, "Video", x + 2 * (bw + 12), y, bw, Kit.GREEN, () -> Social.startCall(number, true));
            y += 84;
            if (f.address() != null) {
                k.button("join", "Join on " + f.server(), x, y, w, 48, k.accent, 0xFFFFFFFF, true, () ->
                        k.ask("Join " + f.name() + "?", "You leave this world and connect to\n" + f.address(), "Join", false, () -> SocialClient.join(f)));
                y += 64;
            }
            k.group(x, y, w, 58);
            k.text("Aqua number", x + 16, y + 19, 13, Kit.R, k.text2);
            k.text(AquaNumber.format(number), x + 16, y + 40, 16, Kit.M, k.text);
            y += 74;
            float text = 13.5f * 1.36f * k.wrap(SAFETY, w - 32, 13.5f, Kit.R).size();
            float h = 122 + text;
            k.group(x, y, w, h);
            k.icon(f.compared() ? Icon.CHECK : Icon.LOCK, x + 26, y + 25, 17, f.compared() ? Kit.GREEN : k.accent);
            k.text(f.compared() ? "Safety code compared" : "Safety code", x + 42, y + 25, 16, Kit.S, k.text);
            String[] parts = f.safetyCode().split(" ");
            for (int i = 0; i < parts.length; i++) {
                k.center(parts[i], x + 16 + (w - 32) * (i % 4 + 0.5f) / 4, y + 53 + i / 4 * 24, w / 4, 16.5f, Kit.M, k.text);
            }
            k.paragraph(SAFETY, x + 16, y + 90, w - 32, 13.5f, Kit.R, k.text2, false);
            boolean down = k.tap("compared", x, y + h - 34, w, 34, () -> core.setCompared(number, !f.compared()));
            k.text(f.compared() ? "Forget the comparison" : "The codes match", x + 16, y + h - 19, 14.5f, Kit.S, Colors.fade(k.accent, down ? 0.4f : 1));
            y += h + 16;
            k.group(x, y, w, 50 + 96);
            y = k.toggleRow("mute", "Mute notifications", "", x, y, w, f.muted(), false, () -> core.setMuted(number, !f.muted()));
            danger(k, "remove", "Remove friend", x, y, w, false, () -> k.ask("Remove " + f.name() + "?",
                    "You both lose each other, and this conversation is deleted here.", "Remove", true, () -> {
                        core.remove(number);
                        pop();
                    }));
            danger(k, "block", "Block", x, y + 48, w, true, () -> k.ask("Block " + f.name() + "?",
                    "They are removed, and nothing they send reaches you. They are not told.", "Block", true, () -> {
                        core.block(number);
                        pop();
                    }));
            y += 96;
            k.endScroll(sc, y + bottom + 16);
        }
    }

    private static final String SAFETY = "Read this aloud in a call or compare it another way. If it is the same for both of you, nobody sits in between.";

    private static void big(Kit k, String id, Icon i, String label, float x, float y, float w, int color, Runnable run) {
        boolean down = k.tap(id, x, y, w, 68, () -> {
            dev.aqua.client.gui.UiSounds.click(1.2f);
            run.run();
        });
        k.group(x, y, w, 68);
        k.glowRow(id, down, x, y, w, 68);
        k.icon(i, x + w / 2, y + 26, 23, color);
        k.center(label, x + w / 2, y + 51, w, 13, Kit.M, k.text);
    }

    private static void danger(Kit k, String id, String label, float x, float y, float w, boolean last, Runnable run) {
        boolean down = k.tap(id, x, y, w, 48, run);
        k.glowRow(id, down, x, y, w, 48);
        k.text(label, x + 16, y + 24, 16, Kit.M, Kit.RED);
        if (!last) {
            k.line(x + 16, y + 47.4f, w - 16);
        }
    }

    // ------------------------------------------------------------------ add

    private final class Add implements Page {
        private final Kit.Field field = new Kit.Field(32).onEnter(this::send);
        @Nullable private Map<String, Long> near;
        private boolean searching;

        private void send() {
            long n = AquaNumber.parse(field.text());
            if (n == 0) {
                side().toast("That is not an Aqua number or code");
                return;
            }
            ask(side(), n, () -> {
                field.set("");
                pop();
            });
        }

        @Override
        public void draw(Kit k) {
            float y = bar(k, "Add a friend");
            Kit.Scroll sc = k.beginScroll("add", 0, y, k.w, k.h - y);
            float x = 16, w = k.w - 32;
            y = 12;
            y += k.paragraph("Enter the Aqua number or the short code your friend gave you.", x + 4, y, w - 8, 14.5f, Kit.R, k.text2, false) + 12;
            k.field("number", field, "Number or AQ- code", x, y, w, 50, 18, null);
            y += 62;
            boolean full = AquaNumber.parse(field.text()) != 0;
            k.button("paste", "Paste", x, y, (w - 12) / 2, 46, k.fill, k.text, true, () -> {
                field.set(MinecraftClient.getInstance().keyboard.getClipboard().trim());
                k.focus(field);
            });
            k.button("send", "Send request", x + (w + 12) / 2, y, (w - 12) / 2, 46, k.accent, 0xFFFFFFFF, full, this::send);
            y += 74;
            Prefs p = SocialClient.core() == null ? null : SocialClient.core().prefs();
            if (p != null) {
                k.header("On this server", x + 4, y);
                y += 14;
                boolean online = SocialClient.snapshot().state() == Friend.State.ONLINE;
                int rows = near == null || near.isEmpty() ? 1 : near.size();
                k.group(x, y, w, 50 + rows * 48);
                boolean ok = online && !searching;
                boolean down = k.tap("search", x, y, w, 50, () -> {
                    if (ok) {
                        searching = true;
                        SocialClient.nearby().thenAccept(m -> {
                            near = m;
                            searching = false;
                        });
                    }
                });
                k.glowRow("search", down, x, y, w, 50);
                k.icon(Icon.SEARCH, x + 26, y + 25, 17, ok ? k.accent : k.text3);
                k.text(searching ? "Looking" : "Look for Aqua players here", x + 46, y + 25, 16, Kit.M, ok ? k.accent : k.text3);
                k.line(x + 16, y + 49.4f, w - 16);
                y += 50;
                if (near == null || near.isEmpty()) {
                    k.fit(!online ? "Connect to the relay first" : near == null ? "Finds players who share your relay and allow it" : "Nobody here lets others find them",
                            x + 16, y + 24, w - 32, 14, Kit.R, k.text2);
                    y += 48;
                } else {
                    for (Map.Entry<String, Long> e : near.entrySet()) {
                        k.fit(e.getKey(), x + 16, y + 24, w - 100, 16, Kit.M, k.text);
                        k.button("near" + e.getValue(), "Add", x + w - 76, y + 8, 62, 32, k.accent, 0xFFFFFFFF, true, () -> ask(k, e.getValue(), () -> {}));
                        y += 48;
                    }
                }
                y += 10;
            }
            k.endScroll(sc, y + bottom);
        }
    }

    private void ask(Kit k, long number, Runnable done) {
        SocialCore c = SocialClient.core();
        if (c == null) {
            return;
        }
        k.toast("Sending");
        c.add(number).thenAccept(error -> MinecraftClient.getInstance().execute(() -> {
            if (error == null) {
                done.run();
                main.toast("Request sent");
                k.toast("Request sent");
            } else {
                k.toast(error);
            }
        }));
    }

    // ------------------------------------------------------------------ my card

    private final class Mine implements Page {
        private boolean[] @Nullable [] qr;

        @Override
        public void draw(Kit k) {
            float y = bar(k, "Your card");
            SocialCore c = SocialClient.core();
            if (c == null) {
                return;
            }
            if (qr == null) {
                qr = QrCode.encode(AquaNumber.qrText(c.number()));
            }
            Kit.Scroll sc = k.beginScroll("mine", 0, y, k.w, k.h - y);
            float x = 16, w = k.w - 32, cx = k.w / 2;
            float cw = Math.min(w, 330), px = cx - cw / 2;
            y = 10;
            float h = cw + 92;
            R2D.shadow(k.ctx, px, y + 6, cw, h, 28, 26, 0x50000000);
            R2D.roundGradientV(k.ctx, px, y, cw, h, 28, 0xFF46B6FF, 0xFF0D55D8);
            R2D.outlineGradientV(k.ctx, px, y, cw, h, 28, 1, R2D.ALL, 0x90FFFFFF, 0x18FFFFFF);
            float q = cw - 72, qx = px + 36, qy = y + 30;
            R2D.round(k.ctx, qx, qy, q, q, 20, 0xFFFFFFFF);
            float cell = (q - 36) / QrCode.SIZE;
            for (int r = 0; r < QrCode.SIZE; r++) {
                for (int i = 0; i < QrCode.SIZE; i++) {
                    if (qr[r][i]) {
                        int run = 1;
                        while (i + run < QrCode.SIZE && qr[r][i + run]) {
                            run++;
                        }
                        R2D.rect(k.ctx, qx + 18 + i * cell, qy + 18 + r * cell, cell * run + 0.1f, cell + 0.1f, 0xFF0A2C66);
                        i += run;
                    }
                }
            }
            k.center(MinecraftClient.getInstance().getSession().getUsername(), cx, qy + q + 30, cw - 30, 21, Kit.B, 0xFFFFFFFF);
            k.center(AquaNumber.format(c.number()), cx, qy + q + 58, cw - 30, 17, Kit.M, 0xF0FFFFFF);
            k.center(AquaNumber.code(c.number()), cx, qy + q + 82, cw - 30, 15, Kit.M, 0xB8FFFFFF);
            y += h + 20;
            float bw = (w - 12) / 2;
            k.button("copyn", "Copy number", x, y, bw, 46, k.fill, k.text, true, () -> copy(k, AquaNumber.format(c.number())));
            k.button("copyc", "Copy code", x + bw + 12, y, bw, 46, k.fill, k.text, true, () -> copy(k, AquaNumber.code(c.number())));
            y += 60;
            y += k.paragraph("Your number comes from a key kept only on this computer. Anyone may know it: they still need your yes before anything is shared.",
                    x + 4, y, w - 8, 13.5f, Kit.R, k.text2, true);
            k.endScroll(sc, y + bottom + 16);
        }
    }

    private static void copy(Kit k, String s) {
        MinecraftClient.getInstance().keyboard.setClipboard(s);
        k.toast("Copied");
    }

    // ------------------------------------------------------------------ network and privacy

    private final class Network implements Page {
        private final Kit.Field field = new Kit.Field(120).onEnter(this::connect);
        private boolean filled;

        private void connect() {
            SocialCore c = SocialClient.core();
            String a = field.text().trim();
            String no = RelayAddress.problem(a);
            if (no != null) {
                side().toast(no);
            } else if (c != null) {
                side().focus(null);
                c.updatePrefs(p -> {
                    p.relay = a;
                    p.online = true;
                });
            }
        }

        @Override
        public void draw(Kit k) {
            float y = bar(k, "Network");
            SocialCore c = SocialClient.core();
            if (c == null) {
                k.center("Making your keys", k.w / 2, k.h / 2, k.w - 40, 16, Kit.M, k.text2);
                return;
            }
            Prefs p = c.prefs();
            if (!filled) {
                field.set(p.relay);
                filled = true;
            }
            Friend.Snapshot s = c.snapshot();
            Kit.Scroll sc = k.beginScroll("network", 0, y, k.w, k.h - y);
            float x = 16, w = k.w - 32;
            y = 10;
            k.header("Relay", x + 4, y);
            y += 14;
            k.field("relay", field, "relay.example.com", x, y, w, 50, 16, Icon.GLOBE);
            y += 62;
            boolean on = p.online;
            boolean same = field.text().trim().equals(p.relay);
            if (on && same) {
                k.button("disconnect", "Disconnect", x, y, w, 46, k.fill, Kit.RED, true, () -> c.updatePrefs(q -> q.online = false));
            } else {
                k.button("connect", "Connect", x, y, w, 46, k.accent, 0xFFFFFFFF, !field.text().isBlank(), this::connect);
            }
            y += 62;
            int dot = switch (s.state()) {
                case ONLINE -> Kit.GREEN;
                case CONNECTING -> Kit.ORANGE;
                case ERROR -> Kit.RED;
                default -> Kit.GREY;
            };
            String state = p.relay.isBlank() ? "No relay yet" : s.text();
            R2D.circle(k.ctx, x + 10, y, 4.5f, dot);
            k.fit(state, x + 22, y, w - 26, 14, Kit.M, k.text2);
            y += 22;
            boolean down = k.tap("how", x, y, w, 48, () -> push(new HowTo()));
            k.group(x, y, w, 48);
            k.glowRow("how", down, x, y, w, 48);
            k.text("How to get a relay", x + 16, y + 24, 16, Kit.M, k.text);
            k.icon(Icon.CHEVRON_RIGHT, x + w - 18, y + 24, 13, k.text3);
            y += 72;

            k.header("What friends see", x + 4, y);
            y += 14;
            float g = y;
            float h = rowH(k, w, SEE) + rowH(k, w, SERVER) + rowH(k, w, JOIN) + rowH(k, w, FIND);
            k.group(x, g, w, h);
            y = k.toggleRow("p1", "Show when I am online", SEE, x, y, w, p.sharePresence, false, () -> set(c, q -> q.sharePresence = !q.sharePresence));
            y = k.toggleRow("p2", "Show my server", SERVER, x, y, w, p.shareServer, false, () -> set(c, q -> {
                q.shareServer = !q.shareServer;
                q.sharePresence |= q.shareServer;
            }));
            y = k.toggleRow("p3", "Let friends join me", JOIN, x, y, w, p.allowJoin, false, () -> set(c, q -> {
                q.allowJoin = !q.allowJoin;
                q.shareServer |= q.allowJoin;
                q.sharePresence |= q.allowJoin;
            }));
            y = k.toggleRow("p4", "Players here can find me", FIND, x, y, w, p.findable, true, () -> set(c, q -> q.findable = !q.findable));
            y += 24;

            k.header("Messages and calls", x + 4, y);
            y += 14;
            k.group(x, y, w, rowH(k, w, READ) + rowH(k, w, QUIET) + rowH(k, w, NAME));
            y = k.toggleRow("p5", "Read receipts", READ, x, y, w, p.readReceipts, false, () -> set(c, q -> q.readReceipts = !q.readReceipts));
            y = k.toggleRow("p6", "Do not disturb", QUIET, x, y, w, p.doNotDisturb, false, () -> set(c, q -> q.doNotDisturb = !q.doNotDisturb));
            y = k.toggleRow("p7", "Prove my name to friends", NAME, x, y, w, p.proveName, true, () -> set(c, q -> q.proveName = !q.proveName));
            y += 24;
            if (!s.blocked().isEmpty()) {
                k.header("Blocked", x + 4, y);
                y += 14;
                k.group(x, y, w, s.blocked().size() * 48);
                for (long n : s.blocked()) {
                    k.fit(AquaNumber.format(n), x + 16, y + 24, w - 120, 15.5f, Kit.M, k.text);
                    boolean d = k.tap("unblock" + n, x + w - 90, y + 4, 86, 40, () -> c.unblock(n));
                    k.right("Unblock", x + w - 16, y + 24, 14.5f, Kit.M, Colors.fade(k.accent, d ? 0.4f : 1));
                    y += 48;
                }
                y += 24;
            }
            y += k.paragraph("The relay sees your number, your network address, and to whom and when sealed envelopes go. It cannot read messages, hear calls or see names.",
                    x + 4, y, w - 8, 13.5f, Kit.R, k.text2, false);
            k.endScroll(sc, y + bottom + 16);
        }
    }

    private static final String SEE = "You see the same of friends who share it";
    private static final String SERVER = "The server's name, never a home address";
    private static final String JOIN = "Friends get the server's address and a Join button";
    private static final String FIND = "Aqua players on the same server and relay can look up your number";
    private static final String READ = "Friends see when you have read a message";
    private static final String QUIET = "No ringing and no message cards";
    private static final String NAME = "Mojang confirms your account, as when you join a server. Your login goes to nobody else";

    private static float rowH(Kit k, float w, String sub) {
        return 38 + k.wrap(sub, w - 100, 13, Kit.R).size() * 17.7f;
    }

    private static void set(SocialCore c, Consumer<Prefs> change) {
        c.updatePrefs(change);
    }

    private final class HowTo implements Page {
        private static final String[][] STEPS = {
                {"Join a friend's relay", "One relay is enough for a whole group. Ask whoever runs it for the address and enter it under Network."},
                {"Run one on a computer", "Aqua contains a relay. With Java 21, run this next to the mod file:"},
                {"Run one for free in the cloud", "The folder \"relay\" of the Aqua source has a version for Cloudflare Workers and a short guide. It gives you a wss:// address."}
        };
        private static final String COMMAND = "java -cp aqua-client.jar dev.aqua.relay.RelayServer --port 8787";

        @Override
        public void draw(Kit k) {
            float y = bar(k, "Get a relay");
            Kit.Scroll sc = k.beginScroll("how", 0, y, k.w, k.h - y);
            float x = 16, w = k.w - 32;
            y = 12;
            y += k.paragraph("Aqua has no public relay yet, so calls and messages work once you and your friends use the same one.", x + 4, y, w - 8, 14.5f, Kit.R, k.text2, false) + 16;
            for (int i = 0; i < STEPS.length; i++) {
                float body = k.wrap(STEPS[i][1], w - 72, 14, Kit.R).size() * 14 * 1.36f;
                float extra = i == 1 ? 116 + k.wrap(LOCAL, w - 72, 13, Kit.R).size() * 17.7f : 0;
                float h = 46 + body + 14 + extra;
                k.group(x, y, w, h);
                R2D.roundGradientV(k.ctx, x + 14, y + 13, 30, 30, 15, 0xFF4DB2FF, 0xFF1668E8);
                k.center(String.valueOf(i + 1), x + 29, y + 28, 30, 15, Kit.B, 0xFFFFFFFF);
                k.fit(STEPS[i][0], x + 56, y + 28, w - 70, 16.5f, Kit.S, k.text);
                k.paragraph(STEPS[i][1], x + 56, y + 46, w - 72, 14, Kit.R, k.text2, false);
                if (i == 1) {
                    float cy = y + 50 + body;
                    R2D.round(k.ctx, x + 14, cy, w - 28, 62, 12, k.fill);
                    k.paragraph(COMMAND, x + 26, cy + 11, w - 52, 13, Kit.M, k.text, false);
                    k.button("copycmd", "Copy", x + w - 78, cy + 70, 64, 30, k.fill, k.accent, true, () -> copy(k, COMMAND));
                    k.paragraph(LOCAL, x + 56, cy + 104, w - 72, 13, Kit.R, k.text2, false);
                }
                y += h + 14;
            }
            k.endScroll(sc, y + bottom);
        }

        private static final String LOCAL = "On your own network the address is ws:// and the computer's number, for example ws://192.168.1.20:8787. Over the internet it needs wss://, from a web server or tunnel in front.";
    }
}
