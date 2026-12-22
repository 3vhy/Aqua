package dev.aqua.client.donut.money;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns a server message into a payment, or refuses it.
 *
 * <p>Patterns are written as {@code {player} paid you {amount}}. They are matched against the
 * <b>whole</b> message, never a part of it, and {player} can only be a real player name (no spaces,
 * brackets or symbols). That is what stops spoofing on servers that send player chat as system
 * messages: a chat line always carries its sender ("Eve: Bob paid you $5M", "[VIP] Eve » ...",
 * "&lt;Eve&gt; ..."), so the whole line can never be a payment line. Lines that arrive as player chat
 * are not passed to this class at all.
 */
public final class PaymentReader {
    public record Hit(String player, long amount) {}

    private record Template(Pattern pattern, boolean playerFirst) {}

    private List<Template> templates = List.of();

    private static final String NAME = "([.*]?[A-Za-z0-9_]{1,16})";

    /** Compiles patterns, leaving out the ones that are not valid (see {@link #valid}). */
    public PaymentReader compile(List<String> patterns) {
        List<Template> out = new ArrayList<>();
        for (String p : patterns) {
            Template t = template(p);
            if (t != null) {
                out.add(t);
            }
        }
        templates = List.copyOf(out);
        return this;
    }

    /** A usable pattern has {player} and {amount} once each, and some words that make it a payment. */
    public static boolean valid(String pattern) {
        return template(pattern) != null;
    }

    @Nullable
    private static Template template(String p) {
        if (p == null) {
            return null;
        }
        p = p.strip();
        int a = p.indexOf("{amount}"), n = p.indexOf("{player}");
        if (a < 0 || n < 0 || a != p.lastIndexOf("{amount}") || n != p.lastIndexOf("{player}")) {
            return null;
        }
        String words = p.replace("{amount}", "").replace("{player}", "");
        if (words.chars().filter(Character::isLetter).count() < 3) {
            return null;
        }
        StringBuilder rx = new StringBuilder();
        for (String part : p.split("(?=\\{(?:amount|player)})|(?<=\\{(?:amount|player)})")) {
            switch (part) {
                case "{amount}" -> rx.append('(').append(Money.AMOUNT).append(')');
                case "{player}" -> rx.append(NAME);
                default -> {
                    for (String word : part.split("(?<=\\s)|(?=\\s)")) {
                        rx.append(word.isBlank() ? (word.isEmpty() ? "" : "\\s+") : Pattern.quote(word));
                    }
                }
            }
        }
        return new Template(Pattern.compile(rx + "\\s*[.!]?", Pattern.CASE_INSENSITIVE), n < a);
    }

    /** The payment in a system message, or null. {@code line} is the message without colour codes. */
    @Nullable
    public Hit read(String line) {
        String s = line.strip();
        // A line break inside a message is how a relayed chat line could fake a line of its own.
        if (s.isEmpty() || s.length() > 160 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0) {
            return null;
        }
        for (Template t : templates) {
            Matcher m = t.pattern.matcher(s);
            if (m.matches()) {
                long amount = Money.parse(m.group(t.playerFirst ? 2 : 1));
                if (amount > 0) {
                    return new Hit(m.group(t.playerFirst ? 1 : 2), amount);
                }
            }
        }
        return null;
    }
}
