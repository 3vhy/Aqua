package dev.aqua.relay;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads the relay's small JSON messages without a library. Depth, size and types are limited. */
final class RelayJson {
    private final String s;
    private int i;

    private RelayJson(String s) {
        this.s = s;
    }

    /** The object in {@code text}, or null if it is not one. */
    static Map<String, Object> object(String text) {
        try {
            RelayJson p = new RelayJson(text);
            Object v = p.value(0);
            p.space();
            if (p.i != text.length() || !(v instanceof Map<?, ?>)) {
                return null;
            }
            @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) v;
            return m;
        } catch (RuntimeException e) {
            return null;
        }
    }

    static String string(Map<String, Object> m, String key) {
        return m.get(key) instanceof String v ? v : "";
    }

    static long number(Map<String, Object> m, String key) {
        return m.get(key) instanceof Long v ? v : 0;
    }

    private void space() {
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
    }

    private char next() {
        return s.charAt(i++);
    }

    private void expect(char c) {
        if (next() != c) {
            throw new IllegalArgumentException();
        }
    }

    private Object value(int depth) {
        if (depth > 4) {
            throw new IllegalArgumentException();
        }
        space();
        char c = s.charAt(i);
        if (c == '{') {
            i++;
            Map<String, Object> m = new LinkedHashMap<>();
            space();
            if (s.charAt(i) == '}') {
                i++;
                return m;
            }
            while (true) {
                space();
                String k = str();
                space();
                expect(':');
                m.put(k, value(depth + 1));
                space();
                char e = next();
                if (e == '}') {
                    return m;
                }
                if (e != ',') {
                    throw new IllegalArgumentException();
                }
            }
        }
        if (c == '[') {
            i++;
            List<Object> l = new ArrayList<>();
            space();
            if (s.charAt(i) == ']') {
                i++;
                return l;
            }
            while (true) {
                l.add(value(depth + 1));
                space();
                char e = next();
                if (e == ']') {
                    return l;
                }
                if (e != ',') {
                    throw new IllegalArgumentException();
                }
            }
        }
        if (c == '"') {
            return str();
        }
        for (String w : new String[]{"true", "false", "null"}) {
            if (s.startsWith(w, i)) {
                i += w.length();
                return w.equals("null") ? null : (Object) w.equals("true");
            }
        }
        int from = i;
        if (c == '-') {
            i++;
        }
        while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') {
            i++;
        }
        return Long.parseLong(s.substring(from, i));
    }

    private String str() {
        expect('"');
        StringBuilder b = new StringBuilder();
        while (true) {
            char c = next();
            if (c == '"') {
                return b.toString();
            }
            if (c != '\\') {
                b.append(c);
                continue;
            }
            char e = next();
            switch (e) {
                case 'n' -> b.append('\n');
                case 't' -> b.append('\t');
                case 'r' -> b.append('\r');
                case 'b' -> b.append('\b');
                case 'f' -> b.append('\f');
                case 'u' -> {
                    b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                    i += 4;
                }
                default -> b.append(e);
            }
        }
    }
}
