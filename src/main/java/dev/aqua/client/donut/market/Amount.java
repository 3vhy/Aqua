package dev.aqua.client.donut.market;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Money amounts as the server writes them: 950, 12.5K, 1.2M, 3B, $1,250,000. */
public final class Amount {
    private Amount() {}

    private static final Pattern NUMBER = Pattern.compile("([0-9][0-9,]*(?:\\.[0-9]+)?|\\.[0-9]+)\\s?([kKmMbBtTqQ])?(?![A-Za-z0-9])");

    /** The first amount in some text, or NaN. */
    public static double find(String text) {
        Matcher m = NUMBER.matcher(text);
        return m.find() ? value(m) : Double.NaN;
    }

    /** The amount after a dollar sign, or NaN when the text has no price. */
    public static double findPrice(String text) {
        int i = text.indexOf('$');
        while (i >= 0) {
            Matcher m = NUMBER.matcher(text).region(i + 1, text.length());
            String gap = m.find() ? text.substring(i + 1, m.start()) : null;
            if (gap != null && gap.isBlank()) {
                return value(m);
            }
            i = text.indexOf('$', i + 1);
        }
        return Double.NaN;
    }

    /** What the player typed in a price field ("1.5m", "250,000"), or NaN if it is not an amount. */
    public static double parse(String typed) {
        String s = typed.strip();
        if (s.startsWith("$")) {
            s = s.substring(1).strip();
        }
        Matcher m = NUMBER.matcher(s);
        return m.matches() ? value(m) : Double.NaN;
    }

    private static double value(Matcher m) {
        try {
            double v = Double.parseDouble(m.group(1).replace(",", ""));
            String u = m.group(2);
            if (u != null) {
                v *= switch (Character.toLowerCase(u.charAt(0))) {
                    case 'k' -> 1e3;
                    case 'm' -> 1e6;
                    case 'b' -> 1e9;
                    case 't' -> 1e12;
                    default -> 1e15;
                };
            }
            return v;
        } catch (NumberFormatException e) {
            return Double.NaN;
        }
    }

    /** "$1.25M": three figures at most after rounding down, never rounded up past the real value. */
    public static String money(double v) {
        return v < 0 ? "-$" + compact(-v) : "$" + compact(v);
    }

    /** "+$1.2M" or "-$300". */
    public static String signed(double v) {
        return (v < 0 ? "-$" : "+$") + compact(Math.abs(v));
    }

    public static String compact(double v) {
        if (!Double.isFinite(v)) {
            return "?";
        }
        String[] unit = {"", "K", "M", "B", "T", "Q"};
        int i = 0;
        double x = v;
        while (x >= 1000 && i < unit.length - 1) {
            x /= 1000;
            i++;
        }
        if (i == 0) {
            return x == Math.floor(x) ? String.valueOf((long) x) : trim(x, 2);
        }
        return trim(x, x >= 100 ? 1 : 2) + unit[i];
    }

    private static String trim(double x, int places) {
        double p = Math.pow(10, places);
        String s = String.format(Locale.ROOT, "%." + places + "f", Math.floor(x * p + 1e-6) / p);
        return s.contains(".") ? s.replaceAll("0+$", "").replaceAll("\\.$", "") : s;
    }

    /** "1,250,000" (whole numbers; cents only below 100). */
    public static String full(double v) {
        return v < 100 && v != Math.floor(v) ? String.format(Locale.ROOT, "%.2f", v) : String.format(Locale.ROOT, "%,d", Math.round(v));
    }

    /** "2d 4h", "5h 12m", "8m 30s", "42s". */
    public static String duration(long ms) {
        long s = Math.max(0, ms / 1000);
        if (s >= 86400) {
            return s / 86400 + "d " + s % 86400 / 3600 + "h";
        }
        if (s >= 3600) {
            return s / 3600 + "h " + s % 3600 / 60 + "m";
        }
        return s >= 60 ? s / 60 + "m " + s % 60 + "s" : s + "s";
    }

    /** "just now", "4m ago", "3h ago", "2d ago". */
    public static String ago(long ms) {
        long s = Math.max(0, ms / 1000);
        return s < 45 ? "just now" : s < 3600 ? Math.max(1, s / 60) + "m ago" : s < 86400 ? s / 3600 + "h ago" : s / 86400 + "d ago";
    }
}
