package dev.aqua.client.stream.ui;

import dev.aqua.client.render.Icon;
import dev.aqua.client.render.R2D;
import dev.aqua.client.render.font.AquaFont.Weight;
import dev.aqua.client.stream.StreamHub;
import dev.aqua.client.stream.StreamSecrets;
import dev.aqua.client.stream.chat.ChatHub;
import dev.aqua.client.stream.chat.ChatMessage;
import dev.aqua.client.stream.chat.ChatSource;
import dev.aqua.client.stream.chat.ChatText;
import dev.aqua.client.stream.chat.Platform;
import dev.aqua.client.stream.chat.WebChatSource;
import dev.aqua.client.stream.hud.StreamPaint;
import dev.aqua.client.stream.module.LiveChat;
import dev.aqua.client.web.WebEngine;
import net.minecraft.client.MinecraftClient;

import java.util.Iterator;
import java.util.Locale;

/** Connects the live chats and shows what is coming in. */
final class ChatPage extends StudioPage {
    ChatPage(StudioScreen s) {
        super(s);
    }

    @Override
    void draw(Kit k, float x, float y, float w, float h) {
        LiveChat c = StreamHub.liveChat();
        title(k, x, "Live chats", "Aqua only reads. It never writes in your chat, and only connects to what you switch on.", w);
        float top = 86, cw = 440, lh = h - top - 24;
        boolean api = c.youtubeVia.is(LiveChat.Via.API);
        float hTw = 112, hYt = api ? 194 : 152, hTt = 112, hMc = 72, gap = 10;
        float off = k.scrollArea("chats", x, top, cw + 8, lh, hTw + hYt + hTt + hMc + gap * 3);
        float cy = top - off;
        source(k, c, Platform.TWITCH, x, cy, cw, hTw);
        k.field("twitch", x + 16, cy + 66, cw - 32, 32, c.twitch.get(), "Your channel name", 80, v -> c.twitch.set(ChatText.clean(v, 80)));
        cy += hTw + gap;
        source(k, c, Platform.YOUTUBE, x, cy, cw, hYt);
        k.segments("via", x + 16, cy + 66, cw - 32, 28, new String[]{"Official API, with your key", "Public chat page"}, c.youtubeVia.get().ordinal(), i -> c.youtubeVia.set(LiveChat.Via.values()[i]));
        k.field("youtube", x + 16, cy + 104, cw - 32, 32, c.youtube.get(), api ? "Link to your live video, or @handle" : "Link to your live video", 160, v -> c.youtube.set(ChatText.clean(v, 160)));
        if (api) {
            String masked = StreamSecrets.masked(StreamSecrets.YOUTUBE_KEY);
            k.field("ytkey", x + 16, cy + 146, cw - 32 - (masked.isEmpty() ? 0 : 88), 32, masked, "Your YouTube Data API key", 200, true, null, v -> {
                StreamSecrets.set(StreamSecrets.YOUTUBE_KEY, v);
                c.retry(Platform.YOUTUBE);
            });
            k.tip("Kept in its own file on this computer. Sent only to Google.", x + 16, cy + 146, cw - 32, 32);
            if (!masked.isEmpty()) {
                k.button("forgetkey", x + cw - 96, cy + 146, 80, 32, "Forget", null, Kit.Look.NORMAL, true, () -> {
                    StreamSecrets.set(StreamSecrets.YOUTUBE_KEY, "");
                    c.retry(Platform.YOUTUBE);
                });
            }
        }
        cy += hYt + gap;
        source(k, c, Platform.TIKTOK, x, cy, cw, hTt);
        k.field("tiktok", x + 16, cy + 66, cw - 32, 32, c.tiktok.get(), "Your TikTok name", 80, v -> c.tiktok.set(ChatText.clean(v, 80)));
        cy += hTt + gap;
        source(k, c, Platform.MINECRAFT, x, cy, cw, hMc);
        k.endScroll();
        incoming(k, x + cw + 18, top, w - cw - 18, lh);
    }

    private void source(Kit k, LiveChat c, Platform p, float x, float y, float w, float h) {
        card(k, x, y, w, h);
        ChatSource s = ChatHub.get().source(p);
        boolean on = c.isEnabled() && c.switchOf(p).on();
        R2D.circle(k.ctx, x + 24, y + 24, 6, k.a(p.color));
        k.text(p.label, x + 40, y + 24, 15.5f, Weight.SEMIBOLD, Kit.TEXT);
        if (s != null) {
            float sx = x + 40 + R2D.width(p.label, 15.5f, Weight.SEMIBOLD) + 12;
            k.text(s.status().label, sx, y + 24.5f, 12, Weight.SEMIBOLD, StudioScreen.status(s.status()));
        }
        String about = s != null && !s.detail().isEmpty() ? s.detail() + (s.received() > 0 ? " · " + s.received() + " messages" : "") : about(c, p);
        float room = w - 34;
        boolean page = s instanceof WebChatSource wc && wc.view() != null;
        boolean retry = s != null && s.status() == ChatSource.Status.FAILED;
        k.cut(about, x + 18, y + 49, 12, Weight.MEDIUM, Kit.DIM, room);
        k.tip(about, x + 18, y + 40, room, 18);
        float bx = x + w - 16 - Kit.TOGGLE_W;
        if (page) {
            float bw = k.buttonWidth("Show page", null);
            bx -= bw + 10;
            k.button("page." + p, bx, y + 11, bw, 26, "Show page", null, Kit.Look.NORMAL, true, () -> MinecraftClient.getInstance().setScreen(new PageScreen(screen, (WebChatSource) s)));
        } else if (retry) {
            float bw = k.buttonWidth("Try again", null);
            bx -= bw + 10;
            k.button("retry." + p, bx, y + 11, bw, 26, "Try again", null, Kit.Look.NORMAL, true, () -> c.retry(p));
        }
        k.toggle("chat." + p.name().toLowerCase(Locale.ROOT), x + w - 16 - Kit.TOGGLE_W, y + 24, on, () -> c.set(p, !on));
    }

    private static String about(LiveChat c, Platform p) {
        return switch (p) {
            case TWITCH -> "Just the channel name. No account, no password.";
            case YOUTUBE -> c.youtubeVia.is(LiveChat.Via.API) ? "Needs a free key from Google Cloud with YouTube Data API v3 switched on."
                    : WebEngine.available() ? "Reads the chat page any visitor can open." : "Not possible right now: " + WebEngine.unavailableReason();
            case TIKTOK -> WebEngine.available() ? "TikTok has no chat service, so this reads your live page in the in-game browser."
                    : "Not possible right now: " + WebEngine.unavailableReason();
            default -> "Players on the server you are on can join by typing in chat.";
        };
    }

    private void incoming(Kit k, float x, float y, float w, float h) {
        card(k, x, y, w, h);
        label(k, "Coming in", x + 16, y + 22);
        ChatHub hub = ChatHub.get();
        if (hub.recent().isEmpty()) {
            k.centre("New messages appear here.", x + w / 2, y + h / 2, 13, Weight.MEDIUM, Kit.DIM);
            return;
        }
        k.clip(x + 4, y + 38, w - 8, h - 46);
        float cy = y + h - 14 - 38;
        for (Iterator<ChatMessage> it = hub.recent().descendingIterator(); it.hasNext() && cy > y; ) {
            ChatMessage m = it.next();
            StreamPaint.avatar(k.ctx, x + 14, cy + 3, 28, m.name(), m.platform(), k.alpha);
            k.cut(m.name(), x + 52, cy + 9, 12.5f, Weight.SEMIBOLD, Kit.TEXT, w - 66);
            k.cut(m.text(), x + 52, cy + 25, 12.5f, Weight.MEDIUM, Kit.SOFT, w - 66);
            cy -= 42;
        }
        k.unclip();
    }
}
