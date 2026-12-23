package dev.aqua.client.donut.market;

import com.mojang.brigadier.tree.CommandNode;
import dev.aqua.client.Aqua;
import dev.aqua.client.module.Module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Sends Donut SMP commands, one for each click and never by itself. A command goes out only on Donut
 * SMP (by the address you joined) unless the player allowed other servers, and only when the server
 * offers that command, as its own command list says.
 */
public final class DonutLink {
    private DonutLink() {}

    /** Why a command cannot be sent. */
    public enum Refusal {
        OFFLINE("Join Donut SMP first"),
        ELSEWHERE("Only on Donut SMP (or allow other servers in the Donut SMP module)"),
        UNKNOWN("This server does not offer that command"),
        EMPTY("The command is empty"),
        DOUBLE("");

        public final String text;

        Refusal(String text) {
            this.text = text;
        }
    }

    /** A double click must not become two commands. */
    private static final long GUARD_MS = 400;
    private static long lastSent;
    private static final List<String> LOG = new ArrayList<>();

    /** True while connected to donutsmp.net or one of its own addresses. */
    public static boolean onDonut() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.getNetworkHandler() != null && mc.getCurrentServerEntry() != null && isDonut(mc.getCurrentServerEntry().address);
    }

    public static boolean isDonut(@Nullable String address) {
        if (address == null) {
            return false;
        }
        String host = address.strip().toLowerCase(Locale.ROOT);
        int colon = host.lastIndexOf(':');
        if (colon > 0) {
            host = host.substring(0, colon);
        }
        while (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        return host.equals("donutsmp.net") || host.endsWith(".donutsmp.net");
    }

    /** True where Donut commands and menus apply: on Donut SMP, or anywhere if the player said so. */
    public static boolean here() {
        if (onDonut()) {
            return true;
        }
        Module m = Aqua.modules() == null ? null : Aqua.modules().byId("donut_hub");
        return MinecraftClient.getInstance().getNetworkHandler() != null && m instanceof DonutHub h && h.anyServer.on();
    }

    /** A command line as it is sent: no slash, one line, at most 200 characters. */
    public static String clean(String line) {
        String s = line.replaceAll("[\\p{Cntrl}§]", " ").strip();
        while (s.startsWith("/")) {
            s = s.substring(1).strip();
        }
        return s.length() > 200 ? s.substring(0, 200) : s;
    }

    /** Why this command would not be sent now, or null when it would. */
    @Nullable
    public static Refusal refusal(String line) {
        String s = clean(line);
        ClientPlayNetworkHandler h = MinecraftClient.getInstance().getNetworkHandler();
        if (s.isEmpty()) {
            return Refusal.EMPTY;
        }
        if (h == null || MinecraftClient.getInstance().player == null) {
            return Refusal.OFFLINE;
        }
        if (!here()) {
            return Refusal.ELSEWHERE;
        }
        CommandNode<?> root = h.getCommandDispatcher().getRoot();
        // Without any command list the server's reply decides.
        if (!root.getChildren().isEmpty() && root.getChild(s.split(" ", 2)[0]) == null) {
            return Refusal.UNKNOWN;
        }
        return System.currentTimeMillis() - lastSent < GUARD_MS ? Refusal.DOUBLE : null;
    }

    /** Sends one command for one click. Returns true if it went out; says why when it did not. */
    public static boolean send(String line) {
        Refusal no = refusal(line);
        if (no != null) {
            if (!no.text.isEmpty()) {
                Aqua.notifications().warn("Donut SMP", no == Refusal.UNKNOWN ? "/" + clean(line).split(" ", 2)[0] + " is not a command here" : no.text);
            }
            return false;
        }
        String s = clean(line);
        lastSent = System.currentTimeMillis();
        LOG.add(s);
        if (LOG.size() > 100) {
            LOG.remove(0);
        }
        MinecraftClient.getInstance().getNetworkHandler().sendChatCommand(s);
        return true;
    }

    /** The commands sent this session, oldest first (for the tests). */
    public static List<String> log() {
        return List.copyOf(LOG);
    }

    /** Fills {@code %s} in a command template; a template without it gets the text added at the end. */
    public static String fill(String template, String text) {
        String t = text.strip();
        return (template.contains("%s") ? template.replace("%s", t) : template + " " + t).replaceAll("\\s+", " ").strip();
    }
}
