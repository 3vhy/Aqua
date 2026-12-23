package dev.aqua.client.social.ui;

import dev.aqua.client.render.Colors;
import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.social.Social;
import dev.aqua.client.social.SocialClient;
import dev.aqua.client.social.core.ChatMessage;
import dev.aqua.client.social.core.Friend;
import dev.aqua.client.social.core.SocialCore;
import dev.aqua.client.social.video.Frame;
import dev.aqua.client.social.video.GameView;
import dev.aqua.client.social.video.Jpeg;
import dev.aqua.client.social.video.LiveTexture;
import net.minecraft.client.MinecraftClient;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Conversations with friends: text, emoji, stickers and pictures of the game. */
public final class MessagesApp extends SocialApp {
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMMM", Locale.ENGLISH);

    /** Pictures that were opened, by message id. */
    private final Map<String, LiveTexture> pictures = new HashMap<>();
    private boolean front;

    public MessagesApp() {
        super("messages", "Messages", Icon.SPEECH, 0xFF66C5FF, 0xFF1568F0);
    }

    @Override
    public int badge() {
        SocialCore c = SocialClient.core();
        int n = 0;
        if (c != null) {
            for (Friend f : c.snapshot().friends()) {
                n += c.unread(f.number());
            }
        }
        return n;
    }

    @Override
    protected Icon emptyIcon() {
        return Icon.SPEECH;
    }

    @Override
    protected String emptyText() {
        return "Choose a conversation";
    }

    /** Opens the conversation with a friend. */
    public void chat(long number) {
        if (!(page() instanceof Chat c) || c.number != number) {
            show(new Chat(number));
        }
    }

    @Override
    public void onOpen() {
        super.onOpen();
        front = true;
    }

    @Override
    public void onPause() {
        super.onPause();
        front = false;
        SocialClient.watching = 0;
    }

    @Override
    public void tick() {
        SocialClient.watching = front && page() instanceof Chat c ? c.number : 0;
    }

    // ------------------------------------------------------------------ list

    @Override
    protected void drawMain(Kit k) {
        float y = title(k, "Messages");
        SocialCore core = SocialClient.core();
        Friend.Snapshot s = SocialClient.snapshot();
        Kit.Scroll sc = k.beginScroll("chats", 0, y, k.w, k.h - y);
        y = 6;
        if (s.state() != Friend.State.ONLINE) {
            y = connection(k, y, Social::openSetup);
        }
        if (s.friends().isEmpty()) {
            y = CallsApp.nothing(k, y, Icon.SPEECH, "No conversations yet", "Add a friend first. Messages go to Aqua friends only, sealed from your computer to theirs.");
            k.button("addfriend", "Open Friends", k.w / 2 - 80, y + 12, 160, 44, k.accent, 0xFFFFFFFF, true, () -> SocialClient.open("friends"));
            k.endScroll(sc, y + 60);
            return;
        }
        List<Friend> l = new ArrayList<>(s.friends());
        l.sort((a, b) -> Long.compare(last(core, b), last(core, a)));
        float x = 16, w = k.w - 32;
        k.group(x, y, w, l.size() * 74);
        for (int i = 0; i < l.size(); i++) {
            Friend f = l.get(i);
            List<ChatMessage> m = core.chat(f.number());
            int unread = core.unread(f.number());
            boolean open = wide() && page() instanceof Chat c && c.number == f.number();
            if (open) {
                R2D.round(k.ctx, x + 3, y + 3, w - 6, 68, 13, Colors.withAlpha(k.accent, 0.22f));
            }
            boolean down = k.tap("chat" + f.number(), x, y, w, 74, () -> chat(f.number()));
            k.glowRow("chat" + f.number(), down, x, y, w, 74);
            face(k, f, x + 38, y + 37, 24);
            float tx = x + 76, right = x + w - 14;
            ChatMessage z = m.isEmpty() ? null : m.getLast();
            float tw = 0;
            if (z != null) {
                String t = when(z.time());
                tw = Kit.width(t, 13, Kit.R) + 8;
                k.right(t, right, y + 25, 13, Kit.R, unread > 0 ? k.accent : k.text2);
            }
            name(k, f, tx, y + 25, right - tx - tw, 16.5f, Kit.S);
            float room = right - tx - (unread > 0 ? 34 : 6);
            String line = f.typing() ? "Typing" : z == null ? "Say hello" : (z.mine() && z.kind() != ChatMessage.Kind.CALL ? "You: " : "") + brief(z);
            clipLine(k, line, tx, y + 49, room, unread > 0 ? k.text : f.typing() ? k.accent : k.text2);
            if (unread > 0) {
                String n = unread > 98 ? "99+" : String.valueOf(unread);
                float bw = Math.max(20, Kit.width(n, 12, Kit.B) + 11);
                R2D.round(k.ctx, right - bw, y + 39, bw, 20, 10, k.accent);
                k.center(n, right - bw / 2, y + 49, bw, 12, Kit.B, 0xFFFFFFFF);
            }
            y += 74;
            if (i + 1 < l.size()) {
                k.line(tx, y - 0.6f, x + w - tx);
            }
        }
        k.endScroll(sc, y + bottom + 14);
    }

    /** One line with emoji, faded out where it is cut. */
    private static void clipLine(Kit k, String s, float x, float cy, float room, int color) {
        String t = s.replace('\n', ' ');
        if (Emoji.width(t, 14.5f, Kit.R) > room) {
            int n = Math.min(t.length(), 60);
            while (n > 1 && Emoji.width(t.substring(0, n) + "…", 14.5f, Kit.R) > room) {
                n--;
            }
            t = t.substring(0, n) + "…";
        }
        Emoji.draw(k, t, x, cy, 14.5f, Kit.R, color);
    }

    private static long last(SocialCore c, Friend f) {
        List<ChatMessage> m = c.chat(f.number());
        return m.isEmpty() ? f.added() : m.getLast().time();
    }

    private static String brief(ChatMessage m) {
        return switch (m.kind()) {
            case STICKER -> "Sticker";
            case IMAGE -> "Picture";
            default -> m.text();
        };
    }

    private static String when(long time) {
        ZonedDateTime t = Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault());
        LocalDate d = t.toLocalDate(), now = LocalDate.now();
        return d.equals(now) ? CLOCK.format(t) : d.equals(now.minusDays(1)) ? "Yesterday" : DAY.format(t);
    }

    // ------------------------------------------------------------------ one conversation

    private final class Chat implements Page {
        private final long number;
        private final Kit.Field field = new Kit.Field(SocialCore.MAX_TEXT);
        private int panel;
        private long typed;

        Chat(long number) {
            this.number = number;
            field.onEnter(this::send).onChange(() -> {
                SocialCore c = SocialClient.core();
                long now = System.currentTimeMillis();
                if (c != null && now - typed > 3000 && !field.text().isBlank()) {
                    typed = now;
                    c.typing(number);
                }
            });
        }

        private void send() {
            SocialCore c = SocialClient.core();
            if (c != null && !field.text().isBlank()) {
                c.sendText(number, field.text());
                field.set("");
                typed = 0;
                side().scroll("chat" + number).toEnd();
            }
        }

        @Override
        public boolean back() {
            if (panel != 0) {
                panel = 0;
                return true;
            }
            return false;
        }

        @Override
        public void draw(Kit k) {
            SocialCore core = SocialClient.core();
            Friend f = SocialClient.friend(number);
            if (core == null || f == null) {
                bar(k, "");
                k.center("Not a friend any more", k.w / 2, k.h / 2, k.w - 40, 16, Kit.M, k.text2);
                return;
            }
            if (front) {
                core.markRead(number);
            }
            float in = Math.max(0, k.to("panel", panel != 0 ? 1 : 0));
            float panelH = Math.min(270, k.h * 0.42f);
            float inputY = k.h - 58 - bottom * (1 - Math.min(1, in)) - panelH * in - (in > 0.5f ? 6 : 0);

            // ---- the bubbles, under the bars
            float y0 = top + 62;
            Kit.Scroll sc = k.beginScroll("chat" + number, 0, y0, k.w, inputY - 4 - y0);
            sc.stickToEnd = true;
            List<ChatMessage> l = core.chat(number);
            float y = 12;
            if (l.isEmpty()) {
                y = 40;
                Faces.draw(k.ctx, f.uuid(), k.w / 2, y + 40, 36, 1);
                k.center(f.name(), k.w / 2, y + 98, k.w - 40, 20, Kit.B, k.text);
                y += 114 + k.paragraph("Only the two of you can read what you write here. History stays on this computer.", 50, y + 114, k.w - 100, 14, Kit.R, k.text2, true);
            }
            for (int i = 0; i < l.size(); i++) {
                y = bubble(k, core, l, i, y, sc);
            }
            if (f.typing()) {
                R2D.round(k.ctx, 16, y, 58, 34, 17, k.dark ? 0xFF262A34 : 0xFFE7E7EC);
                for (int i = 0; i < 3; i++) {
                    float a = 0.35f + 0.5f * (float) Math.max(0, Math.sin(System.currentTimeMillis() / 180.0 - i * 0.9));
                    R2D.circle(k.ctx, 33 + i * 12, y + 17, 3.6f, Colors.withAlpha(k.text, a));
                }
                y += 42;
            }
            k.endScroll(sc, y + 4);

            header(k, core, f);
            input(k, inputY);
            if (in > 0.01f) {
                panel(k, core, k.h - panelH * in, panelH);
            }
        }

        private void header(Kit k, SocialCore core, Friend f) {
            float cy = top + 30;
            float x = 14;
            if (!wide()) {
                boolean down = k.tap("back", 2, top + 8, 36, 44, MessagesApp.this::pop);
                k.icon(Icon.CHEVRON_LEFT, 20, cy, 21, Colors.fade(k.accent, down ? 0.4f : 1));
                x = 38;
            }
            face(k, f, x + 20, cy, 19);
            float room = k.w - x - 48 - 128;
            boolean down = k.tap("person", x, top + 6, room + 44, 48, () -> {
                if (dev.aqua.client.phone.PhoneApps.byId("friends") instanceof FriendsApp a) {
                    a.showFriend(number);
                    SocialClient.opener.accept(a);
                }
            });
            if (down) {
                R2D.round(k.ctx, x - 4, top + 6, room + 48, 48, 12, Colors.fade(k.fill, 0.6f));
            }
            name(k, f, x + 48, cy - 9, room, 16.5f, Kit.S);
            k.fit(f.typing() ? "Typing" : FriendsApp.where(f), x + 48, cy + 11, room, 12.5f, Kit.R, f.typing() ? k.accent : k.text2);
            k.round("cvideo", Icon.VIDEO_CAM, "", k.w - 108, cy, 17, k.fill, k.accent, () -> Social.startCall(number, true));
            k.round("cvoice", Icon.HANDSET, "", k.w - 68, cy, 17, k.fill, k.accent, () -> Social.startCall(number, false));
            k.round("clear", Icon.TRASH, "", k.w - 28, cy, 17, k.fill, k.text2, () -> k.ask("Clear this conversation?",
                    "It is deleted from this computer. Your friend keeps their copy.", "Clear", true, () -> core.clearChat(number)));
            k.line(0, top + 61, k.w);
        }

        private float bubble(Kit k, SocialCore core, List<ChatMessage> l, int i, float y, Kit.Scroll sc) {
            ChatMessage m = l.get(i), before = i > 0 ? l.get(i - 1) : null, after = i + 1 < l.size() ? l.get(i + 1) : null;
            if (before == null || m.time() - before.time() > 20 * 60_000) {
                ZonedDateTime t = Instant.ofEpochMilli(m.time()).atZone(ZoneId.systemDefault());
                String day = t.toLocalDate().equals(LocalDate.now()) ? "Today" : when(m.time());
                k.center(day + " " + CLOCK.format(t), k.w / 2, y + 12, k.w, 12, Kit.M, k.text3);
                y += 28;
            }
            if (m.kind() == ChatMessage.Kind.CALL) {
                boolean missed = m.text().startsWith("Missed");
                float tw = Kit.width(m.text(), 13, Kit.M) + 44;
                R2D.round(k.ctx, k.w / 2 - tw / 2, y + 2, tw, 28, 14, k.fill);
                k.icon(m.text().toLowerCase(Locale.ROOT).contains("video") ? Icon.VIDEO_CAM : Icon.HANDSET, k.w / 2 - tw / 2 + 18, y + 16, 13, missed ? Kit.RED : k.text2);
                k.text(m.text(), k.w / 2 - tw / 2 + 32, y + 16, 13, Kit.M, missed ? Kit.RED : k.text2);
                return y + 38;
            }
            boolean mine = m.mine();
            boolean joined = after != null && after.mine() == mine && after.kind() != ChatMessage.Kind.CALL && after.time() - m.time() < 3 * 60_000;
            float max = Math.min(330, k.w * 0.72f), bw, bh;
            List<String> lines = List.of();
            boolean big = m.kind() == ChatMessage.Kind.TEXT && Emoji.only(m.text());
            if (m.kind() == ChatMessage.Kind.STICKER) {
                bw = bh = 118;
            } else if (m.kind() == ChatMessage.Kind.IMAGE) {
                bw = Math.min(250, max);
                bh = Math.max(70, Math.min(260, bw * m.height() / Math.max(1, m.width())));
            } else if (big) {
                bw = Emoji.width(m.text(), 40, Kit.R);
                bh = 54;
            } else {
                lines = k.wrap(m.text(), max - 28, 15.5f, Kit.R);
                bw = 0;
                for (String s : lines) {
                    bw = Math.max(bw, Emoji.width(s, 15.5f, Kit.R));
                }
                bw += 28;
                bh = lines.size() * 20.5f + 15;
            }
            float x = mine ? k.w - 14 - bw : 14;
            boolean visible = y + bh > sc.at - 20 && y < sc.at + sc.h + 20;
            if (visible) {
                switch (m.kind()) {
                    case STICKER -> Emoji.sticker(k.ctx, m.text(), x, y, bw, 1);
                    case IMAGE -> {
                        R2D.round(k.ctx, x, y, bw, bh, 18, k.fill);
                        LiveTexture t = picture(core, m.id());
                        if (t.ready()) {
                            Picture.cover(k.ctx, t.id(), t.aspect(), false, x, y, bw, bh, 18, 1);
                            k.tap("pic" + m.id(), x, y, bw, bh, () -> push(new Viewer(m.id())));
                        } else {
                            k.icon(Icon.PICTURE, x + bw / 2, y + bh / 2, 28, k.text3);
                        }
                    }
                    default -> {
                        if (big) {
                            Emoji.draw(k, m.text(), x, y + bh / 2, 40, Kit.R, k.text);
                            break;
                        }
                        // The last bubble of a group points at whoever wrote it.
                        if (mine) {
                            if (!joined) {
                                R2D.round(k.ctx, x + bw - 20, y + bh - 20, 20, 20, 5, 0xFF0B66E4);
                            }
                            R2D.roundGradientV(k.ctx, x, y, bw, bh, 18, 0xFF2C93FF, 0xFF0B66E4);
                        } else {
                            int c = k.dark ? 0xFF262A34 : 0xFFE7E7EC;
                            if (!joined) {
                                R2D.round(k.ctx, x, y + bh - 20, 20, 20, 5, c);
                            }
                            R2D.round(k.ctx, x, y, bw, bh, 18, c);
                        }
                        for (int j = 0; j < lines.size(); j++) {
                            Emoji.draw(k, lines.get(j), x + 14, y + 7.5f + 20.5f * (j + 0.5f), 15.5f, Kit.R, mine ? 0xFFFFFFFF : k.text);
                        }
                    }
                }
            }
            y += bh + (joined ? 3 : 8);
            boolean newestOfMine = mine;
            for (int j = i + 1; j < l.size() && newestOfMine; j++) {
                newestOfMine = !l.get(j).mine() || l.get(j).kind() == ChatMessage.Kind.CALL;
            }
            if (newestOfMine) {
                if (visible) {
                    ticks(k, m.state(), k.w - 16, y + 3);
                }
                y += 20;
            }
            return y;
        }

        private void ticks(Kit k, ChatMessage.State s, float right, float cy) {
            String t = switch (s) {
                case WAITING -> "Waiting";
                case SENT -> "Sent";
                case DELIVERED -> "Delivered";
                case READ -> "Read";
            };
            int c = s == ChatMessage.State.READ ? k.accent : k.text2;
            float w = Kit.width(t, 11.5f, Kit.M);
            k.text(t, right - w, cy, 11.5f, Kit.M, c);
            float x = right - w - 11;
            if (s == ChatMessage.State.WAITING) {
                k.icon(Icon.CLOCK, x, cy, 11, c);
            } else {
                k.icon(Icon.CHECK, x, cy, 11, c);
                if (s != ChatMessage.State.SENT) {
                    k.icon(Icon.CHECK, x - 5.5f, cy, 11, c);
                }
            }
        }

        private void input(Kit k, float y) {
            R2D.rect(k.ctx, 0, y - 4, k.w, k.h - y + 4, k.dark ? 0xFF0F1218 : 0xFFF9F9FB);
            k.cover(0, y - 4, k.w, k.h - y + 4);
            k.line(0, y - 4, k.w);
            k.round("keep:shot", Icon.CAMERA, "", 28, y + 24, 18, k.fill, k.text2, this::shoot);
            k.round("keep:emoji", Icon.SMILE, "", 72, y + 24, 18, panel != 0 ? k.accent : k.fill, panel != 0 ? 0xFFFFFFFF : k.text2, () -> panel = panel == 0 ? 1 : 0);
            boolean can = !field.text().isBlank();
            float a = k.to("cansend", can);
            k.field("text", field, "Message", 100, y + 4, k.w - 100 - 14 - 44 * a, 40, 15.5f, null);
            if (a > 0.5f) {
                k.round("keep:send", Icon.SEND, "", k.w - 30, y + 24, 18, k.accent, 0xFFFFFFFF, this::send);
            }
        }

        private void shoot() {
            if (MinecraftClient.getInstance().world == null) {
                side().toast("Pictures show your game: enter a world first");
                return;
            }
            GameView.shoot(1280, 1280, f -> push(new Preview(number, f)));
        }

        private void panel(Kit k, SocialCore core, float y, float h) {
            k.cover(0, y, k.w, h);
            float tw = 104;
            R2D.round(k.ctx, k.w / 2 - tw, y + 4, tw * 2, 32, 16, k.fill);
            float t = k.to("paneltab", panel == 2 ? 1 : 0);
            R2D.round(k.ctx, k.w / 2 - tw + 2 + tw * t, y + 6, tw - 4, 28, 14, k.dark ? 0xFF4A4F5E : 0xFFFFFFFF);
            for (int i = 0; i < 2; i++) {
                int p = i + 1;
                k.tap("keep:tab" + p, k.w / 2 - tw + tw * i, y, tw, 40, () -> panel = p);
                k.center(i == 0 ? "Emoji" : "Stickers", k.w / 2 - tw / 2 + tw * i, y + 20, tw, 14, Kit.S, k.text);
            }
            Kit.Scroll sc = k.beginScroll("panel" + panel, 0, y + 42, k.w, h - 42);
            if (panel == 2) {
                int cols = Math.max(4, (int) (k.w / 110));
                float s = (k.w - 24) / cols;
                for (int i = 0; i < Emoji.STICKERS.size(); i++) {
                    String n = Emoji.STICKERS.get(i);
                    float x = 12 + i % cols * s, yy = i / cols * s;
                    boolean down = k.tap("keep:sticker:" + n, x, yy, s, s, () -> {
                        core.sendSticker(number, n);
                        k.scroll("chat" + number).toEnd();
                    });
                    float g = 1 - 0.08f * k.to("st" + i, down) + 0.04f * k.to("sth" + i, k.over(x, yy, s, s));
                    float d = (s - 12) * g;
                    Emoji.sticker(k.ctx, n, x + (s - d) / 2, yy + (s - d) / 2, d, 1);
                }
                k.endScroll(sc, (float) Math.ceil(Emoji.STICKERS.size() / (float) cols) * s + bottom);
            } else {
                int cols = Math.max(8, (int) (k.w / 52));
                float s = (k.w - 20) / cols;
                for (int i = 0; i < Emoji.NAMES.size(); i++) {
                    int n = i;
                    float x = 10 + i % cols * s, yy = i / cols * s;
                    boolean down = k.tap("keep:emoji" + i, x, yy, s, s, () -> field.insert(Emoji.character(n)));
                    float g = k.to("emh" + i, k.over(x, yy, s, s));
                    if (g > 0.02f) {
                        R2D.round(k.ctx, x + 3, yy + 3, s - 6, s - 6, 10, Colors.fade(k.fill, g));
                    }
                    float d = Math.min(32, s - 10) * (down ? 0.9f : 1);
                    Emoji.one(k.ctx, i, x + (s - d) / 2, yy + (s - d) / 2, d, 1);
                }
                k.endScroll(sc, (float) Math.ceil(Emoji.NAMES.size() / (float) cols) * s + bottom);
            }
        }

        @Override
        public void closed() {
            pictures.values().forEach(LiveTexture::clear);
            pictures.clear();
        }
    }

    /** The picture of a message; it is read and unpacked in the background the first time. */
    private LiveTexture picture(SocialCore core, String id) {
        LiveTexture t = pictures.get(id);
        if (t == null) {
            LiveTexture made = new LiveTexture("picture_" + id);
            pictures.put(id, made);
            net.minecraft.util.Util.getMainWorkerExecutor().execute(() -> {
                byte[] b = core.picture(id);
                Frame f = b == null ? null : Jpeg.decode(b, 4096, 4096);
                if (f != null) {
                    MinecraftClient.getInstance().execute(() -> {
                        if (pictures.get(id) == made) {
                            made.show(f);
                        }
                    });
                }
            });
            return made;
        }
        return t;
    }

    // ------------------------------------------------------------------ pictures

    private final class Viewer implements Page {
        private final String id;

        Viewer(String id) {
            this.id = id;
        }

        @Override
        public void draw(Kit k) {
            R2D.rect(k.ctx, 0, 0, k.w, k.h, 0xFF000000);
            LiveTexture t = pictures.get(id);
            if (t != null && t.ready()) {
                whole(k, t, top + 50, k.h - bottom - 10);
            }
            k.round("back", Icon.CHEVRON_LEFT, "", 30, top + 22, 17, 0x40FFFFFF, 0xFFFFFFFF, MessagesApp.this::pop);
        }
    }

    private static void whole(Kit k, LiveTexture t, float y0, float y1) {
        float w = k.w - 16, h = w / t.aspect();
        if (h > y1 - y0) {
            h = y1 - y0;
            w = h * t.aspect();
        }
        Picture.cover(k.ctx, t.id(), t.aspect(), false, (k.w - w) / 2, (y0 + y1 - h) / 2, w, h, 14, 1);
    }

    /** A new picture of the game, before it is sent. */
    private final class Preview implements Page {
        private final long number;
        private final Frame frame;
        @Nullable private LiveTexture texture;
        private boolean sending;

        Preview(long number, Frame frame) {
            this.number = number;
            this.frame = frame;
        }

        @Override
        public void draw(Kit k) {
            if (texture == null) {
                texture = new LiveTexture("preview");
                texture.show(frame);
            }
            R2D.rect(k.ctx, 0, 0, k.w, k.h, 0xFF000000);
            k.center("Send this picture?", k.w / 2, top + 22, k.w - 100, 17, Kit.S, 0xFFFFFFFF);
            whole(k, texture, top + 50, k.h - bottom - 100);
            k.center("Your view of the world, without chat, HUD or menus", k.w / 2, k.h - bottom - 82, k.w - 30, 13, Kit.R, 0xA0FFFFFF);
            float bw = Math.min(170, (k.w - 44) / 2);
            k.button("cancel", "Cancel", k.w / 2 - bw - 6, k.h - bottom - 60, bw, 46, 0xFF2A2D36, 0xFFFFFFFF, true, MessagesApp.this::pop);
            k.button("sendpic", sending ? "Sending" : "Send", k.w / 2 + 6, k.h - bottom - 60, bw, 46, k.accent, 0xFFFFFFFF, !sending, this::send);
        }

        private void send() {
            sending = true;
            SocialCore core = SocialClient.core();
            net.minecraft.util.Util.getMainWorkerExecutor().execute(() -> {
                try {
                    byte[] b = Jpeg.encodeWithin(frame, SocialCore.MAX_PICTURE);
                    core.sendPicture(number, b, frame.width(), frame.height());
                    MinecraftClient.getInstance().execute(() -> {
                        if (page() == this) {
                            pop();
                        }
                        side().scroll("chat" + number).toEnd();
                    });
                } catch (Exception e) {
                    MinecraftClient.getInstance().execute(() -> {
                        sending = false;
                        side().toast("The picture could not be sent");
                    });
                }
            });
        }

        @Override
        public void closed() {
            // Kept for the moment in which the page slides away.
            LiveTexture t = texture;
            if (t != null) {
                net.minecraft.util.Util.getMainWorkerExecutor().execute(() -> {
                    try {
                        Thread.sleep(700);
                    } catch (InterruptedException ignored) {
                    }
                    MinecraftClient.getInstance().execute(t::clear);
                });
            }
        }
    }
}
