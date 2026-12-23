package dev.aqua.client.web;

import org.jetbrains.annotations.Nullable;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * What may be opened: turns what the player typed into an address or a search, and keeps pages to
 * http(s) on the public internet. Files, browser-internal pages, this computer and the home network
 * are refused, except loopback ports that Aqua itself serves (phone app packs).
 */
public final class WebAddress {
    private static final Pattern HOST = Pattern.compile(
            "(?i)(localhost|(\\d{1,3}\\.){3}\\d{1,3}|\\[[0-9a-f:.]+]|([\\p{L}\\p{N}_]([\\p{L}\\p{N}_-]*[\\p{L}\\p{N}_])?\\.)+(xn--[a-z0-9-]+|\\p{L}{2,}))\\.?(:\\d{1,5})?([/?#].*)?");
    private static final Pattern SCHEME = Pattern.compile("(?i)[a-z][a-z0-9+.-]*:.*", Pattern.DOTALL);
    private static final Pattern PORT = Pattern.compile("[^/?#]*:\\d{1,5}([/?#].*)?");
    private static final Set<Integer> LOOPBACK = ConcurrentHashMap.newKeySet();
    static volatile boolean allowLocal;
    static volatile String searchUrl = "https://www.google.com/search?q=";

    private WebAddress() {}

    /** Lets pages open {@code http://127.0.0.1:port} (something Aqua serves itself). */
    public static void allowLoopback(int port) {
        LOOPBACK.add(port);
    }

    public static void forgetLoopback(int port) {
        LOOPBACK.remove(port);
    }

    /** The address to load for what was typed: an address, or a search for anything else. */
    public static String resolve(String typed) {
        String t = typed.strip();
        if (t.isEmpty() || t.equals("about:blank")) {
            return "about:blank";
        }
        String low = t.toLowerCase(Locale.ROOT);
        if (low.startsWith("http://") || low.startsWith("https://")) {
            return t.replace(" ", "%20");
        }
        boolean spaces = t.indexOf(' ') >= 0;
        if (!spaces && HOST.matcher(t).matches()) {
            return (local(hostOf(t)) ? "http://" : "https://") + t;
        }
        if (!spaces && SCHEME.matcher(t).matches() && !PORT.matcher(t).matches() && blockedScheme(low)) {
            return t;
        }
        return search(t);
    }

    public static String search(String words) {
        return searchUrl + URLEncoder.encode(words, StandardCharsets.UTF_8);
    }

    private static boolean blockedScheme(String low) {
        for (String s : new String[]{"file:", "chrome:", "edge:", "brave:", "about:", "javascript:", "data:", "blob:", "view-source:", "ftp:",
                "chrome-extension:", "devtools:", "filesystem:", "ws:", "wss:"}) {
            if (low.startsWith(s)) {
                return true;
            }
        }
        return false;
    }

    /** Why this address may not be opened, or null if it may. No network use. */
    @Nullable
    public static String refusal(String url) {
        if (url.equals("about:blank") || url.equals("about:srcdoc")) {
            return null;
        }
        String low = url.toLowerCase(Locale.ROOT);
        if (!low.startsWith("http://") && !low.startsWith("https://")) {
            return "Aqua only opens web addresses (http and https)";
        }
        String host = hostOf(url.substring(url.indexOf("//") + 2));
        if (host.isEmpty()) {
            return "That is not a web address";
        }
        if (local(host) && !allowLocal && !ownPort(host, url)) {
            return "Aqua does not open addresses on this computer or your home network";
        }
        return null;
    }

    /** Like {@link #refusal} but also looks the name up. Slow: not for the client thread. */
    @Nullable
    static String refusalByLookup(String url) {
        String r = refusal(url);
        if (r != null || allowLocal || url.startsWith("about:")) {
            return r;
        }
        String host = hostOf(url.substring(url.indexOf("//") + 2));
        if (local(host)) {
            return null;
        }
        try {
            for (InetAddress a : InetAddress.getAllByName(host)) {
                if (isPrivate(a)) {
                    return "That address leads to your home network, so Aqua did not open it";
                }
            }
        } catch (java.io.IOException | RuntimeException ignored) {
            // The browser will say that the name cannot be found.
        }
        return null;
    }

    private static boolean ownPort(String host, String url) {
        if (!host.equals("127.0.0.1") && !host.equals("localhost")) {
            return false;
        }
        try {
            int p = URI.create(url.replaceAll("[?#].*", "")).getPort();
            return LOOPBACK.contains(p < 0 ? 80 : p);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** Host of {@code host[:port][/path]}, lower case, without user info. */
    static String hostOf(String rest) {
        int end = rest.length();
        for (int i = 0; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if (c == '/' || c == '?' || c == '#' || c == '\\') {
                end = i;
                break;
            }
        }
        String h = rest.substring(0, end);
        h = h.substring(h.lastIndexOf('@') + 1);
        if (h.startsWith("[")) {
            int close = h.indexOf(']');
            return close < 0 ? "" : h.substring(0, close + 1).toLowerCase(Locale.ROOT);
        }
        int colon = h.indexOf(':');
        h = colon < 0 ? h : h.substring(0, colon);
        while (h.endsWith(".")) {
            h = h.substring(0, h.length() - 1);
        }
        return h.toLowerCase(Locale.ROOT);
    }

    /** Names and literal addresses of this computer or a private network. */
    static boolean local(String host) {
        if (host.equals("localhost") || host.endsWith(".localhost") || host.endsWith(".local") || host.endsWith(".internal")
                || host.endsWith(".lan") || host.endsWith(".home.arpa") || (host.indexOf('.') < 0 && !host.startsWith("[") && !host.isEmpty())) {
            return true;
        }
        // Only digits, dots and hex: a literal address, which getByName parses without a lookup.
        boolean v4 = host.matches("(\\d{1,3}\\.){3}\\d{1,3}");
        if (!v4 && !host.startsWith("[")) {
            return host.matches("(0x[0-9a-f]+|\\d+)(\\.(0x[0-9a-f]+|\\d+))*");
        }
        try {
            return isPrivate(InetAddress.getByName(host));
        } catch (java.io.IOException e) {
            return true;
        }
    }

    static boolean isPrivate(InetAddress a) {
        if (a.isLoopbackAddress() || a.isAnyLocalAddress() || a.isLinkLocalAddress() || a.isSiteLocalAddress() || a.isMulticastAddress()) {
            return true;
        }
        byte[] b = a.getAddress();
        if (a instanceof Inet4Address) {
            int x = b[0] & 255, y = b[1] & 255;
            return x == 0 || (x == 100 && y >= 64 && y < 128) || x >= 240;
        }
        return (b[0] & 0xFE) == 0xFC;
    }

    /** The address as a browser shows it: no scheme, no "www.", no lone slash. */
    public static String pretty(String url) {
        if (url.equals("about:blank")) {
            return "";
        }
        String s = url.replaceFirst("(?i)^https?://", "").replaceFirst("^www\\.", "");
        return s.endsWith("/") && s.indexOf('/') == s.length() - 1 ? s.substring(0, s.length() - 1) : s;
    }

    /** Just the site's name, for tabs and history. */
    public static String site(String url) {
        int i = url.indexOf("//");
        return i < 0 ? "" : hostOf(url.substring(i + 2)).replaceFirst("^www\\.", "");
    }
}
