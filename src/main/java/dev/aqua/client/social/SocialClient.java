package dev.aqua.client.social;

import dev.aqua.client.Aqua;
import dev.aqua.client.phone.PhoneApp;
import dev.aqua.client.phone.PhoneApps;
import dev.aqua.client.phone.PhoneModule;
import dev.aqua.client.phone.PhoneNotifications;
import dev.aqua.client.social.audio.Voice;
import dev.aqua.client.social.core.Call;
import dev.aqua.client.social.core.ChatMessage;
import dev.aqua.client.social.core.Crypto;
import dev.aqua.client.social.core.Friend;
import dev.aqua.client.social.core.SocialCore;
import dev.aqua.client.social.core.WebSocketTransport;
import dev.aqua.client.social.ui.AppScreen;
import dev.aqua.client.social.ui.CallsApp;
import dev.aqua.client.social.ui.Emoji;
import dev.aqua.client.social.ui.FriendsApp;
import dev.aqua.client.social.ui.MessagesApp;
import dev.aqua.client.social.ui.Picture;
import dev.aqua.client.social.ui.VideoApp;
import dev.aqua.client.social.video.Video;
import dev.aqua.client.util.Problems;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * The game's side of the Aqua network: it starts the {@link SocialCore}, tells it where the player is,
 * turns its events into notifications and opens the apps. Client thread only.
 */
public final class SocialClient {
    /** Shows an app to the player. The phone replaces this so that apps open on the phone. */
    public static Consumer<PhoneApp> opener = app -> MinecraftClient.getInstance().setScreen(new AppScreen(app, MinecraftClient.getInstance().currentScreen));

    /** True while the player looks at a conversation: its messages need no notification. */
    public static long watching;

    private static final Friend.Snapshot NOTHING = new Friend.Snapshot(Friend.State.OFF, "Starting", List.of(), List.of(), List.of(), List.of(), List.of(), 0);

    @Nullable private static volatile SocialCore core;
    private static boolean starting;
    private static int ticks;
    private static String find = "";
    /** The incoming call that was announced. */
    private static String rang = "";
    private static final List<Media> MEDIA = new ArrayList<>();

    /** Receives live media on the network thread. */
    public interface Media {
        default void sound(int sequence, int flags, byte[] frame) {}

        default void pose(byte[] pose) {}

        default void picture(byte[] jpeg) {}
    }

    private SocialClient() {}

    public static void init() {
        Picture.init();
        PhoneApps.register(new CallsApp());
        PhoneApps.register(new MessagesApp());
        PhoneApps.register(new VideoApp());
        PhoneApps.register(new FriendsApp());
        addMedia(Voice.get());
        addMedia(Video.get());
        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
            // The keys are made and read only once the network was used before, or when an app is opened.
            if (Files.exists(dir().resolve("social.json"))) {
                start();
            }
        });
        ClientTickEvents.END_CLIENT_TICK.register(SocialClient::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> {
            SocialCore c = core;
            if (c != null) {
                c.close();
            }
        });
    }

    public static void addMedia(Media m) {
        MEDIA.add(m);
    }

    private static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve("aqua/social");
    }

    /** Creates the network client on a thread of its own (making keys takes a moment). */
    public static void start() {
        if (core != null || starting) {
            return;
        }
        starting = true;
        Thread t = new Thread(() -> {
            try {
                core = new SocialCore(dir(), new GameAccount(), WebSocketTransport::new, new Events());
            } catch (Exception e) {
                Problems.report("The Aqua network could not start", e);
            }
        }, "Aqua Network Start");
        t.setDaemon(true);
        t.start();
    }

    /** The network, or null until {@link #start} has finished. */
    @Nullable
    public static SocialCore core() {
        return core;
    }

    public static Friend.Snapshot snapshot() {
        SocialCore c = core;
        return c == null ? NOTHING : c.snapshot();
    }

    @Nullable
    public static Friend friend(long number) {
        return snapshot().friend(number);
    }

    @Nullable
    public static Call call() {
        SocialCore c = core;
        Call v = c == null ? null : c.call();
        return v != null && v.live() ? v : null;
    }

    // ------------------------------------------------------------------ presence

    private static void tick(MinecraftClient mc) {
        SocialCore c = core;
        if (c == null) {
            return;
        }
        Call now = c.call();
        Voice.get().update(now);
        Video.get().update(now, Voice.get().muted());
        if (now != null && now.phase() == Call.Phase.INCOMING && !now.id().equals(rang)) {
            rang = now.id();
            Call in = now;
            // The call card already rings in the corner.
            CallWidget card = Aqua.module(CallWidget.class);
            notify(in.video() ? "facetime" : "phone", in.name(), in.video() ? "Incoming video call" : "Incoming call",
                    () -> open(in.video() ? "facetime" : "phone"), card == null || !card.isEnabled());
        }
        if (++ticks % 20 == 0) {
            Where w = where(mc);
            c.setPresence(w.status, w.server, w.address);
            String tag = "";
            if (c.prefs().findable && mc.player != null && serverKey(mc) != null) {
                tag = tag(mc.player.getUuid(), serverKey(mc));
            }
            if (!tag.equals(find)) {
                find = tag;
                c.setFindTag(tag);
            }
        }
    }

    public record Where(String status, @Nullable String server, @Nullable String address) {}

    /** Where the player is, in the words friends would see. What is really sent depends on the preferences. */
    public static Where where(MinecraftClient mc) {
        if (mc.world == null) {
            return new Where("In the menus", null, null);
        }
        ServerInfo s = mc.getCurrentServerEntry();
        if (mc.isInSingleplayer() || s == null) {
            return new Where("In a singleplayer world", null, null);
        }
        if (s.isLocal() || s.isRealm()) {
            return new Where(s.isRealm() ? "On a realm" : "In a local world", null, null);
        }
        ServerAddress a = ServerAddress.parse(s.address);
        String host = a.getAddress().toLowerCase(Locale.ROOT);
        // A bare number address may be somebody's home: only its existence is told, and nobody can join it.
        boolean named = host.contains(".") && !host.matches("[0-9.]+") && !host.contains(":") && !host.endsWith(".local") && !host.endsWith(".lan");
        return new Where("On a server", named ? host : "A private server", named ? host + (a.getPort() == 25565 ? "" : ":" + a.getPort()) : null);
    }

    @Nullable
    private static String serverKey(MinecraftClient mc) {
        ServerInfo s = mc.getCurrentServerEntry();
        if (s == null || mc.isInSingleplayer()) {
            return null;
        }
        ServerAddress a = ServerAddress.parse(s.address);
        return a.getAddress().toLowerCase(Locale.ROOT) + ":" + a.getPort();
    }

    private static String tag(UUID player, String server) {
        return Crypto.hex(Arrays.copyOf(Crypto.sha256(("aqua-find-v1|" + player + "|" + server).getBytes(StandardCharsets.UTF_8)), 16));
    }

    /** Aqua players in the tab list who let themselves be found: their name and number. */
    public static CompletableFuture<Map<String, Long>> nearby() {
        MinecraftClient mc = MinecraftClient.getInstance();
        SocialCore c = core;
        String key = mc.player == null ? null : serverKey(mc);
        if (c == null || key == null || mc.getNetworkHandler() == null) {
            return CompletableFuture.completedFuture(Map.of());
        }
        Map<String, String> names = new HashMap<>();
        for (PlayerListEntry e : mc.getNetworkHandler().getPlayerList()) {
            if (!e.getProfile().id().equals(mc.player.getUuid())) {
                names.put(tag(e.getProfile().id(), key), e.getProfile().name());
            }
        }
        return c.find(List.copyOf(names.keySet())).thenApply(found -> {
            Map<String, Long> out = new java.util.TreeMap<>();
            found.forEach((t, numbers) -> {
                // Two answers for one player means that somebody pretends: then nobody is offered.
                if (names.containsKey(t) && numbers.size() == 1 && numbers.get(0) != c.number()) {
                    out.put(names.get(t), numbers.get(0));
                }
            });
            return out;
        });
    }

    /** Leaves this world and connects to a friend's server. */
    public static void join(Friend f) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (f.address() == null || !ServerAddress.isValid(f.address())) {
            return;
        }
        if (mc.world != null) {
            boolean single = mc.isInSingleplayer();
            mc.world.disconnect(Text.translatable("menu.disconnect"));
            if (single) {
                mc.disconnectWithSavingScreen();
            } else {
                mc.disconnectWithProgressScreen();
            }
        }
        ServerInfo info = new ServerInfo(f.name() + "'s server", f.address(), ServerInfo.ServerType.OTHER);
        ConnectScreen.connect(new MultiplayerScreen(new TitleScreen()), mc, ServerAddress.parse(f.address()), info, false, null);
    }

    // ------------------------------------------------------------------ apps

    public static void open(String appId) {
        PhoneApp a = PhoneApps.byId(appId);
        if (a != null) {
            opener.accept(a);
        }
    }

    // ------------------------------------------------------------------ events

    /** A notification on the phone and, unless it is in the player's hand, a card on the screen. */
    static void notify(String app, String title, String text, @Nullable Runnable tap) {
        notify(app, title, text, tap, true);
    }

    private static void notify(String app, String title, String text, @Nullable Runnable tap, boolean away) {
        PhoneNotifications.post(app, title, text, tap, away);
        // The phone shows its own banners; without it this does.
        PhoneModule phone = PhoneModule.get();
        if (away && (phone == null || !phone.isEnabled()) && !(MinecraftClient.getInstance().currentScreen instanceof AppScreen)) {
            Aqua.notifications().info(title, text);
        }
    }

    private static final class Events implements SocialCore.Listener {
        private static void game(Runnable r) {
            MinecraftClient.getInstance().execute(r);
        }

        @Override
        public void message(Friend from, ChatMessage m) {
            game(() -> {
                SocialCore c = core;
                if (from.muted() || watching == from.number() || c == null || c.prefs().doNotDisturb) {
                    return;
                }
                String t = switch (m.kind()) {
                    case STICKER -> "Sent a sticker";
                    case IMAGE -> "Sent a picture";
                    default -> Emoji.plain(m.text());
                };
                SocialClient.notify("messages", from.name(), t, () -> Social.openChat(from.number()));
                dev.aqua.client.gui.UiSounds.click(1.6f);
            });
        }

        @Override
        public void request(Friend.Request r) {
            game(() -> SocialClient.notify("friends", "Friend request", r.name() + " wants to be friends", () -> open("friends")));
        }

        @Override
        public void accepted(Friend f) {
            game(() -> SocialClient.notify("friends", f.name(), "Accepted your friend request", () -> open("friends")));
        }

        @Override
        public void notice(String title, String text) {
            game(() -> {
                if (text.startsWith("Something went wrong")) {
                    Problems.report(title + ": " + text);
                } else {
                    SocialClient.notify(text.startsWith("Missed") ? "phone" : "friends", title, text, null);
                }
            });
        }

        @Override
        public void sound(int sequence, int flags, byte[] frame) {
            for (Media m : MEDIA) {
                m.sound(sequence, flags, frame);
            }
        }

        @Override
        public void pose(byte[] pose) {
            for (Media m : MEDIA) {
                m.pose(pose);
            }
        }

        @Override
        public void picture(byte[] jpeg) {
            for (Media m : MEDIA) {
                m.picture(jpeg);
            }
        }
    }

    /** The Minecraft account the game was started with. */
    private static final class GameAccount implements SocialCore.Account {
        @Override
        public String name() {
            return MinecraftClient.getInstance().getSession().getUsername();
        }

        @Override
        public UUID uuid() {
            return MinecraftClient.getInstance().getSession().getUuidOrNull();
        }

        @Override
        public boolean join(String serverId) {
            MinecraftClient mc = MinecraftClient.getInstance();
            UUID id = uuid();
            // Mojang remembers one login at a time: while a real one is under way it must not be replaced.
            if (id == null || mc.currentScreen instanceof ConnectScreen) {
                return false;
            }
            try {
                // The session token goes to Mojang's session service only, through Minecraft's own code.
                mc.getApiServices().sessionService().joinServer(id, mc.getSession().getAccessToken(), serverId);
                return true;
            } catch (Exception e) {
                return false;
            }
        }

        @Override
        public SocialCore.Proven joined(String name, String serverId) {
            try {
                var r = MinecraftClient.getInstance().getApiServices().sessionService().hasJoinedServer(name, serverId, null);
                return r == null ? null : new SocialCore.Proven(r.profile().name(), r.profile().id());
            } catch (Exception e) {
                return null;
            }
        }
    }
}
