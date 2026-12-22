package dev.aqua.client.donut.market;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;
import org.jetbrains.annotations.Nullable;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * After you click Get key, looks for the key in the server's reply for half a minute, so it can be
 * offered with a button. It is held in memory only, and used only when you click.
 */
final class KeyFinder {
    private KeyFinder() {}

    private static final Pattern TOKEN = Pattern.compile("(?<![A-Za-z0-9_\\-./])[A-Za-z0-9_\\-.]{24,256}(?![A-Za-z0-9_\\-./])");
    private static final long WAIT_MS = 30_000;
    private static long until;
    @Nullable private static String found;

    static void register() {
        ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
            if (System.currentTimeMillis() < until && !overlay && found == null) {
                found = in(message);
            }
        });
    }

    static void listen() {
        found = null;
        until = System.currentTimeMillis() + WAIT_MS;
    }

    static boolean listening() {
        return found == null && System.currentTimeMillis() < until;
    }

    @Nullable
    static String found() {
        return found;
    }

    static void forget() {
        found = null;
        until = 0;
    }

    /** A key in a message: what clicking the text would copy, or a long token in it. */
    @Nullable
    static String in(Text t) {
        String[] copy = new String[1];
        t.visit((style, s) -> {
            if (style.getClickEvent() instanceof ClickEvent.CopyToClipboard c && token(c.value()) != null) {
                copy[0] = token(c.value());
            } else if (style.getClickEvent() instanceof ClickEvent.SuggestCommand c && token(c.command()) != null) {
                copy[0] = token(c.command());
            }
            return java.util.Optional.empty();
        }, net.minecraft.text.Style.EMPTY);
        return copy[0] != null ? copy[0] : token(t.getString());
    }

    @Nullable
    private static String token(String s) {
        Matcher m = TOKEN.matcher(s.replaceAll("§.", ""));
        while (m.find()) {
            String k = m.group();
            // A web address or an ordinary long word is not a key.
            if (!k.contains("donutsmp") && !k.startsWith("www.") && k.matches(".*[0-9].*") && k.matches(".*[A-Za-z].*")) {
                return k;
            }
        }
        return null;
    }
}
