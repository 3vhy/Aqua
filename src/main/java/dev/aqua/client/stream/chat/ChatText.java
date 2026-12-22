package dev.aqua.client.stream.chat;

/** Cleans text that came from the internet before it is stored, compared or drawn. */
public final class ChatText {
    public static final int MAX_NAME = 32;
    public static final int MAX_MESSAGE = 240;

    private ChatText() {}

    public static String name(String raw) {
        String s = clean(raw, MAX_NAME);
        return s.isEmpty() ? "someone" : s;
    }

    public static String message(String raw) {
        return clean(raw, MAX_MESSAGE);
    }

    /**
     * Drops control characters, Minecraft formatting codes, invisible and direction-changing
     * characters and stacks of combining marks; collapses spaces; cuts to {@code max} characters
     * without splitting a surrogate pair.
     */
    public static String clean(String raw, int max) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        // Nothing useful is longer than this, and it bounds the work a hostile message can cause.
        int end = Math.min(raw.length(), max * 8);
        StringBuilder b = new StringBuilder(Math.min(end, max) + 2);
        boolean space = false;
        int marks = 0;
        for (int i = 0; i < end && b.length() < max; ) {
            int c = raw.codePointAt(i);
            i += Character.charCount(c);
            if (c == '\u00A7') {
                // A formatting code: the sign and the character after it.
                if (i < end) {
                    i += Character.charCount(raw.codePointAt(i));
                }
                continue;
            }
            int type = Character.getType(c);
            if (Character.isWhitespace(c) || type == Character.SPACE_SEPARATOR) {
                space = b.length() > 0;
                continue;
            }
            if (type == Character.CONTROL || type == Character.FORMAT || type == Character.SURROGATE || type == Character.PRIVATE_USE
                    || type == Character.UNASSIGNED || type == Character.LINE_SEPARATOR || type == Character.PARAGRAPH_SEPARATOR
                    || (c >= 0xFE00 && c <= 0xFE0F) || (c >= 0xE0000 && c <= 0xE0FFF) || c == 0x3164 || c == 0x115F || c == 0x1160 || c == 0x2800) {
                continue;
            }
            boolean mark = type == Character.NON_SPACING_MARK || type == Character.ENCLOSING_MARK;
            marks = mark ? marks + 1 : 0;
            if (marks > 2) {
                continue;
            }
            if (space) {
                b.append(' ');
                space = false;
            }
            if (b.length() + Character.charCount(c) > max) {
                break;
            }
            b.appendCodePoint(c);
        }
        return b.toString().strip();
    }

    /** Whether {@code text} is the command {@code keyword}, alone or followed by more words (any capitals). */
    public static boolean isCommand(String text, String keyword) {
        String k = keyword.strip();
        if (k.isEmpty() || text.length() < k.length() || !text.regionMatches(true, 0, k, 0, k.length())) {
            return false;
        }
        return text.length() == k.length() || text.charAt(k.length()) == ' ';
    }
}
