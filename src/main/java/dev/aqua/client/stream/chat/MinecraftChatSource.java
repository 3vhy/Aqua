package dev.aqua.client.stream.chat;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.client.MinecraftClient;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The chat of the server the player is on: messages the game shows anyway. */
public final class MinecraftChatSource implements ChatSource {
    /** The part of a server-formatted line before the message: "[Rank] Name:", "Name »", "<Name>", "Name >". */
    private static final Pattern LINE = Pattern.compile("^(.{0,60}?)([A-Za-z0-9_.*]{2,20})(?:\\s*\\[[^\\]]{0,20}\\])?\\s*(?:>|:|»|›|➤|→|\\|)\\s+(.+)$");

    private static MinecraftChatSource active;
    private static boolean registered;
    private boolean on;
    private long received;

    @Override
    public Platform platform() {
        return Platform.MINECRAFT;
    }

    @Override
    public String target() {
        return "Game chat";
    }

    @Override
    public Status status() {
        return !on ? Status.OFF : MinecraftClient.getInstance().world != null ? Status.LIVE : Status.CONNECTING;
    }

    @Override
    public String detail() {
        return !on ? "" : MinecraftClient.getInstance().world != null ? "Reading this server's chat" : "Waits until you join a server";
    }

    @Override
    public long received() {
        return received;
    }

    @Override
    public void start() {
        on = true;
        received = 0;
        active = this;
        if (!registered) {
            registered = true;
            ClientReceiveMessageEvents.CHAT.register((message, signed, sender, params, time) -> {
                MinecraftChatSource s = active;
                if (s != null && s.on) {
                    if (sender != null) {
                        String text = signed != null ? signed.getSignedContent() : null;
                        s.from(sender, text != null ? text : afterName(message.getString(), sender.name()));
                    } else {
                        s.line(message.getString());
                    }
                }
            });
            ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
                MinecraftChatSource s = active;
                if (s != null && s.on && !overlay) {
                    s.line(message.getString());
                }
            });
        }
    }

    @Override
    public void stop() {
        on = false;
        if (active == this) {
            active = null;
        }
    }

    private static String afterName(String line, String name) {
        int i = line.indexOf(name);
        return i < 0 ? line : line.substring(i + name.length()).replaceFirst("^[>:»›\\s]+", "");
    }

    private void from(GameProfile p, String text) {
        received++;
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean me = mc.player != null && mc.player.getUuid().equals(p.id());
        ChatHub.get().offer(new ChatMessage(Platform.MINECRAFT, p.id().toString(), ChatText.name(p.name()), ChatText.message(text), 0,
                false, me, false, false, "", System.currentTimeMillis()));
    }

    /**
     * A line a server formatted itself. Only names in the tab list count, and only the first one before
     * the separator, so a player cannot write someone else's name into their message to enter them.
     */
    private void line(String line) {
        GameProfile[] who = new GameProfile[1];
        String text = parse(line, name -> {
            who[0] = online(name);
            return who[0] != null;
        });
        if (text != null && who[0] != null) {
            from(who[0], text);
        }
    }

    /** The message part of a formatted chat line, or null if {@code known} does not know its author. */
    @Nullable
    public static String parse(String raw, java.util.function.Predicate<String> known) {
        String line = ChatText.message(raw);
        Matcher m = LINE.matcher(line.startsWith("<") ? line.substring(1) : line);
        if (!m.find()) {
            return null;
        }
        String name = m.group(2);
        return known.test(name) ? m.group(3) : null;
    }

    @Nullable
    private static GameProfile online(String name) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.getNetworkHandler() == null) {
            return null;
        }
        String n = name.toLowerCase(Locale.ROOT);
        for (var e : mc.getNetworkHandler().getPlayerList()) {
            if (e.getProfile().name().toLowerCase(Locale.ROOT).equals(n)) {
                return e.getProfile();
            }
        }
        return null;
    }
}
