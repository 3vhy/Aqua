package dev.aqua.client.donut.money;

import dev.aqua.client.Aqua;
import net.minecraft.client.MinecraftClient;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;

/**
 * Sends the pay command, once per click of the player, and remembers what is still waiting for the
 * server's "You paid ..." line. Nothing in Aqua calls {@link #send} except a button being pressed.
 */
public final class PayCommand {
    private PayCommand() {}

    /** What a payment was for, so a refund is not counted as a gambling loss. */
    public enum Purpose { GENERAL, REFUND, TABLE }

    public static final class Sent {
        public final String player;
        public final long amount;
        public final Purpose purpose;
        public final long time = System.currentTimeMillis();
        private boolean confirmed;

        private Sent(String player, long amount, Purpose purpose) {
            this.player = player;
            this.amount = amount;
            this.purpose = purpose;
        }

        /** The server said the payment went through. */
        public boolean confirmed() {
            return confirmed;
        }

        /** No answer for a while: it may have failed (not enough money, player offline). */
        public boolean unanswered() {
            return !confirmed && System.currentTimeMillis() - time > 8000;
        }
    }

    private static final ArrayDeque<Sent> SENT = new ArrayDeque<>();
    private static long last;
    private static int count;

    public static boolean validName(String name) {
        return name != null && name.matches("[.*]?[A-Za-z0-9_]{1,16}");
    }

    /** The command that would be sent, without the slash. */
    public static String line(String player, long amount) {
        PayModule m = Aqua.modules().get(PayModule.class);
        String t = m == null ? "pay {player} {amount}" : m.command();
        return t.replace("{player}", player).replace("{amount}", Long.toString(amount));
    }

    /** Sends one pay command. Null if nothing was sent (bad name or amount, no server, or a double click). */
    @Nullable
    public static Sent send(String player, long amount, Purpose purpose) {
        MinecraftClient mc = MinecraftClient.getInstance();
        long now = System.currentTimeMillis();
        if (!validName(player) || amount <= 0 || mc.player == null || mc.getNetworkHandler() == null || now - last < 350) {
            return null;
        }
        last = now;
        count++;
        Sent s = new Sent(player, amount, purpose);
        SENT.addLast(s);
        if (SENT.size() > 64) {
            SENT.removeFirst();
        }
        mc.getNetworkHandler().sendChatCommand(line(player, amount));
        return s;
    }

    /** Called when the server confirms an outgoing payment; returns the click it belongs to, if any. */
    @Nullable
    static Sent confirm(String player, long amount) {
        for (Sent s : SENT) {
            // The server's line may be rounded ("$1.23M"), so close amounts to the same player match.
            if (!s.confirmed && s.player.equalsIgnoreCase(player) && Math.abs(s.amount - amount) <= Math.max(0, s.amount / 100)) {
                s.confirmed = true;
                return s;
            }
        }
        return null;
    }

    /** Commands sent since the game started (used by the in-game tests). */
    public static int count() {
        return count;
    }
}
