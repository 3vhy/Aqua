package dev.aqua.client.donut.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads and writes amounts of in-game money: {@code $1.2M}, {@code 500k}, {@code 1,250,000}. Whole dollars only. */
public final class Money {
    private Money() {}

    /** The text of an amount, for use inside a larger pattern (no groups). */
    static final String AMOUNT = "[$€£]?\\s?(?:\\d{1,3}(?:,\\d{3})+|\\d{1,19})(?:\\.\\d{1,6})?\\s?(?:[KkMmBbTtQq](?![A-Za-z]))?";
    private static final Pattern ONE = Pattern.compile("[$€£]?\\s?(\\d{1,3}(?:,\\d{3})+|\\d{1,19})(\\.\\d{1,6})?\\s?([KkMmBbTtQq])?");
    /** Nothing in the game goes beyond this; larger numbers are treated as nonsense. */
    public static final long MAX = 1_000_000_000_000_000_000L;

    /** The amount in whole dollars (cents are dropped), or -1 if the text is not exactly one amount. */
    public static long parse(String text) {
        if (text == null) {
            return -1;
        }
        Matcher m = ONE.matcher(text.strip());
        if (!m.matches()) {
            return -1;
        }
        BigDecimal v = new BigDecimal(m.group(1).replace(",", "") + (m.group(2) == null ? "" : m.group(2)));
        if (m.group(3) != null) {
            v = v.scaleByPowerOfTen(switch (Character.toLowerCase(m.group(3).charAt(0))) {
                case 'k' -> 3;
                case 'm' -> 6;
                case 'b' -> 9;
                case 't' -> 12;
                default -> 15;
            });
        }
        v = v.setScale(0, RoundingMode.DOWN);
        return v.compareTo(BigDecimal.valueOf(MAX)) > 0 ? -1 : v.longValue();
    }

    /** {@link #parse} for optional fields: 0 when empty or not an amount. */
    public static long orZero(String text) {
        return Math.max(0, parse(text));
    }

    private static final String[] UNITS = {"", "K", "M", "B", "T", "Q"};

    /** "$1.25M": at most two decimals, always rounded down so it never says more than it is. */
    public static String brief(long amount) {
        boolean neg = amount < 0;
        long a = Math.abs(amount);
        int u = 0;
        long div = 1;
        while (u < 5 && a / div >= 1000) {
            div *= 1000;
            u++;
        }
        String s;
        if (u == 0) {
            s = Long.toString(a);
        } else {
            long hundredths = BigDecimal.valueOf(a).multiply(BigDecimal.valueOf(100)).divide(BigDecimal.valueOf(div), 0, RoundingMode.DOWN).longValue();
            s = hundredths % 100 == 0 ? Long.toString(hundredths / 100)
                    : hundredths % 10 == 0 ? hundredths / 100 + "." + hundredths % 100 / 10
                    : hundredths / 100 + "." + String.format(Locale.ROOT, "%02d", hundredths % 100);
        }
        return (neg ? "-$" : "$") + s + UNITS[u];
    }

    /** "$1,250,000". */
    public static String full(long amount) {
        return (amount < 0 ? "-$" : "$") + String.format(Locale.ROOT, "%,d", Math.abs(amount));
    }

    /** A signed amount for profit and loss: "+$1.2M", "-$300K". */
    public static String signed(long amount) {
        return (amount > 0 ? "+" : "") + brief(amount);
    }
}
