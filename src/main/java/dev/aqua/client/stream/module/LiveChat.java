package dev.aqua.client.stream.module;

import dev.aqua.client.module.Category;
import dev.aqua.client.module.Module;
import dev.aqua.client.setting.ActionSetting;
import dev.aqua.client.setting.BoolSetting;
import dev.aqua.client.setting.EnumSetting;
import dev.aqua.client.setting.NumberSetting;
import dev.aqua.client.setting.StringSetting;
import dev.aqua.client.stream.StreamSecrets;
import dev.aqua.client.stream.chat.ChatHub;
import dev.aqua.client.stream.chat.ChatSource;
import dev.aqua.client.stream.chat.MinecraftChatSource;
import dev.aqua.client.stream.chat.Platform;
import dev.aqua.client.stream.chat.TwitchSource;
import dev.aqua.client.stream.chat.WebChatSource;
import dev.aqua.client.stream.chat.YouTubeSource;
import dev.aqua.client.stream.ui.StudioScreen;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** Which live chats are read. Nothing is connected until one of them is switched on here. */
public final class LiveChat extends Module {
    public enum Via implements EnumSetting.Displayable {
        API("Official API (your key)"), PAGE("Public chat page");
        private final String l;

        Via(String l) {
            this.l = l;
        }

        @Override
        public String displayName() {
            return l;
        }
    }

    /** What must match for a connection to be left alone; a change reconnects after a moment's quiet. */
    private static final int SETTLE_TICKS = 15;

    public final ActionSetting open = add(new ActionSetting("open", "Live chats", "Open", () -> mc.setScreen(new StudioScreen(mc.currentScreen).page(StudioScreen.Page.CHAT))));
    public final BoolSetting twitchOn = add(new BoolSetting("twitch_on", "Read Twitch chat", false).describe("Anonymous: no account and no password. Connects to Twitch's chat server."));
    public final StringSetting twitch = add(new StringSetting("twitch", "Twitch channel", "", 80));
    public final BoolSetting youtubeOn = add(new BoolSetting("youtube_on", "Read YouTube live chat", false).describe("Connects to Google with your own API key, or opens the public chat page in the in-game browser."));
    public final StringSetting youtube = add(new StringSetting("youtube", "YouTube video link or @handle", "", 160));
    public final EnumSetting<Via> youtubeVia = add(new EnumSetting<>("youtube_via", "Read YouTube through", Via.API));
    public final NumberSetting youtubeEvery = add(new NumberSetting("youtube_every", "Ask YouTube every", 6, 2, 30, 1).unit(" s")
            .describe("Google allows a key a limited number of requests a day. 6 seconds lasts a long evening.").visibleWhen(() -> youtubeVia.is(Via.API)));
    public final BoolSetting tiktokOn = add(new BoolSetting("tiktok_on", "Read TikTok live chat", false)
            .describe("TikTok has no public chat service, so this reads your live page in the in-game browser. It cannot work if TikTok asks for a sign-in or a check."));
    public final StringSetting tiktok = add(new StringSetting("tiktok", "TikTok name", "", 80));
    public final BoolSetting minecraftOn = add(new BoolSetting("minecraft_on", "Read Minecraft chat", false).describe("Players on your server can take part as well."));

    private final Map<Platform, String> wanted = new EnumMap<>(Platform.class);
    private final Map<Platform, String> current = new EnumMap<>(Platform.class);
    private final Map<Platform, Integer> quiet = new EnumMap<>(Platform.class);

    public LiveChat() {
        super("live_chat", "Live Chat", "Reads your Twitch, YouTube, TikTok or Minecraft chat for giveaways, polls and the chat overlay. Aqua never writes in your chat. "
                + "Off until you switch a chat on; then it connects only to that service.", Category.STREAM, false, "twitch", "youtube", "tiktok", "stream chat");
    }

    public BoolSetting switchOf(Platform p) {
        return switch (p) {
            case TWITCH -> twitchOn;
            case YOUTUBE -> youtubeOn;
            case TIKTOK -> tiktokOn;
            default -> minecraftOn;
        };
    }

    /** Switches one chat on or off, and the module with it when needed. */
    public void set(Platform p, boolean on) {
        switchOf(p).set(on);
        if (on && !isEnabled()) {
            setEnabled(true, false);
        }
        quiet.put(p, SETTLE_TICKS);
        if (on) {
            current.remove(p);
        }
    }

    public void retry(Platform p) {
        current.remove(p);
        quiet.put(p, SETTLE_TICKS);
    }

    /** Everything a connection depends on, or null when it should be off. */
    @Nullable
    private String target(Platform p) {
        if (!switchOf(p).on()) {
            return null;
        }
        return switch (p) {
            case TWITCH -> twitch.get();
            case YOUTUBE -> youtubeVia.get() + "|" + youtube.get() + "|" + youtubeEvery.i() + "|" + StreamSecrets.get(StreamSecrets.YOUTUBE_KEY).hashCode();
            case TIKTOK -> tiktok.get();
            default -> "";
        };
    }

    private ChatSource source(Platform p) {
        return switch (p) {
            case TWITCH -> new TwitchSource(twitch.get());
            case YOUTUBE -> {
                WebChatSource page = youtubeVia.is(Via.PAGE) ? WebChatSource.youtube(youtube.get()) : null;
                yield page != null ? page : youtubeVia.is(Via.PAGE) ? new Problem(p, "Paste the link to your live video") : new YouTubeSource(youtube.get(), youtubeEvery.i());
            }
            case TIKTOK -> {
                WebChatSource page = WebChatSource.tiktok(tiktok.get());
                yield page != null ? page : new Problem(p, "Type your TikTok name");
            }
            default -> new MinecraftChatSource();
        };
    }

    /** Stands in for a connection that cannot be tried yet, saying what is missing. */
    private record Problem(Platform platform, String detail) implements ChatSource {
        @Override
        public String target() {
            return "";
        }

        @Override
        public Status status() {
            return Status.FAILED;
        }

        @Override
        public void start() {}

        @Override
        public void stop() {}

        @Override
        public long received() {
            return 0;
        }
    }

    @Override
    public void onTick() {
        for (Platform p : Platform.values()) {
            if (p == Platform.MANUAL) {
                continue;
            }
            String want = target(p);
            if (want == null) {
                if (current.remove(p) != null || ChatHub.get().source(p) != null) {
                    ChatHub.get().disconnect(p);
                }
                continue;
            }
            // Wait until the player has stopped changing it.
            int q = want.equals(wanted.put(p, want)) ? quiet.merge(p, 1, Integer::sum) : 0;
            if (q == 0) {
                quiet.put(p, 0);
            }
            if (q >= SETTLE_TICKS && !want.equals(current.get(p))) {
                current.put(p, want);
                ChatHub.get().connect(source(p));
            }
        }
    }

    @Override
    protected void onDisable() {
        ChatHub.get().disconnectAll();
        current.clear();
    }
}
