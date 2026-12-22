package dev.aqua.client.social.core;

import dev.aqua.relay.RelayProtocol;

import java.util.Locale;

/** Aqua numbers as text: "482 913 557 201 664", or the same number as a short code, "AQ-7KQ2M-9XF4T". */
public final class AquaNumber {
    private AquaNumber() {}

    private static final String ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";

    public static String format(long n) {
        String s = String.format(Locale.ROOT, "%015d", n);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 15; i += 3) {
            b.append(i > 0 ? " " : "").append(s, i, i + 3);
        }
        return b.toString();
    }

    /** Digits typed so far, in groups of three. */
    public static String partial(String digits) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && i % 3 == 0) {
                b.append(' ');
            }
            b.append(digits.charAt(i));
        }
        return b.toString();
    }

    public static String code(long n) {
        return "AQ-" + base32(n).substring(0, 5) + "-" + base32(n).substring(5);
    }

    /** What the QR picture holds. */
    public static String qrText(long n) {
        return "AQUA:" + base32(n);
    }

    private static String base32(long n) {
        StringBuilder b = new StringBuilder();
        for (int i = 45; i >= 0; i -= 5) {
            b.append(ALPHABET.charAt((int) (n >>> i & 31)));
        }
        return b.toString();
    }

    /** Reads a number or a short code in any spacing; 0 if it is neither (or a digit is wrong). */
    public static long parse(String text) {
        String t = text.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s\\-.()+]", "");
        if (t.matches("\\d{15}")) {
            long n = Long.parseLong(t);
            return RelayProtocol.validNumber(n) ? n : 0;
        }
        t = t.replaceFirst("^AQUA:?", "").replaceFirst("^AQ", "").replace('O', '0').replace('I', '1').replace('L', '1');
        if (t.length() != 10) {
            return 0;
        }
        long n = 0;
        for (int i = 0; i < 10; i++) {
            int v = ALPHABET.indexOf(t.charAt(i));
            if (v < 0) {
                return 0;
            }
            n = n << 5 | v;
        }
        return RelayProtocol.validNumber(n) ? n : 0;
    }
}
