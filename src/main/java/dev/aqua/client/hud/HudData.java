package dev.aqua.client.hud;

import dev.aqua.client.Aqua;
import dev.aqua.client.module.qol.StreamerMode;
import dev.aqua.client.util.Session;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.util.math.Direction;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Values shown by several HUD elements (the Status Bar and the standalone Ping, Server Address,
 * Clock and Session Timer), so they always agree. Everything here is your own connection or
 * information Minecraft already shows you.
 */
public final class HudData {
    private HudData() {}

    private static final DateTimeFormatter H24 = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter H12 = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);

    /** Your ping in milliseconds as the server reports it in the tab list, or -1. */
    public static int ping() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null || mc.getNetworkHandler() == null) {
            return -1;
        }
        PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        return e != null ? e.getLatency() : -1;
    }

    /** The ping as text: "24" (or a sample in the editor, or "N/A"). */
    public static String pingText(boolean preview) {
        int p = ping();
        if (p >= 0) {
            return String.valueOf(p);
        }
        return preview ? "24" : "N/A";
    }

    private static boolean streamerHides() {
        StreamerMode sm = Aqua.modules().get(StreamerMode.class);
        return sm != null && sm.isEnabled() && sm.hideServer();
    }

    /** The address of the server you're on, "Singleplayer", or a sample in the editor. */
    public static String server(boolean preview) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.isInSingleplayer()) {
            return "Singleplayer";
        }
        if (mc.getCurrentServerEntry() != null) {
            return streamerHides() ? "Hidden" : mc.getCurrentServerEntry().address;
        }
        return preview ? "play.example.net" : "Offline";
    }

    public static String clock(boolean twelveHour) {
        return LocalTime.now().format(twelveHour ? H12 : H24);
    }

    /** How long you've been in this world or server, "12:34" (a sample in the editor). */
    public static String session(boolean preview) {
        long d = Session.durationMs();
        return d < 0 && preview ? "12:34" : Session.format(Math.max(0, d));
    }

    /** "North", "South"... for the direction you face. */
    public static String facingName(Direction d) {
        return switch (d) {
            case NORTH -> "North";
            case SOUTH -> "South";
            case EAST -> "East";
            case WEST -> "West";
            default -> "";
        };
    }

    /** The axis you move along facing that way: North is −Z, East is +X. */
    public static String facingAxis(Direction d) {
        return switch (d) {
            case NORTH -> "-Z";
            case SOUTH -> "+Z";
            case EAST -> "+X";
            case WEST -> "-X";
            default -> "";
        };
    }
}
