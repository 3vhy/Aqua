package dev.aqua.client.phone.web;

import dev.aqua.client.web.WebEngine;
import dev.aqua.client.web.WebView;

/** Where the phone gets its web pages from; tests put a pretend browser here. */
public class PhoneWeb {
    private static PhoneWeb engine = new PhoneWeb();

    public static PhoneWeb get() {
        return engine;
    }

    public static void use(PhoneWeb e) {
        engine = e;
    }

    public boolean available() {
        return WebEngine.available();
    }

    public String reason() {
        return WebEngine.unavailableReason();
    }

    public WebView open(String url, int width, int height, float deviceScale, boolean mobile) {
        return WebEngine.open(url, width, height, deviceScale, mobile);
    }

    /** Only http and https pages; anything else typed is a search. */
    public static String address(String typed) {
        String t = typed.trim();
        String low = t.toLowerCase(java.util.Locale.ROOT);
        if (low.startsWith("http://") || low.startsWith("https://")) {
            return t;
        }
        if (!t.contains(" ") && t.matches("(?i)(localhost|[a-z0-9-]+(\\.[a-z0-9-]+)+)(:\\d+)?([/?#].*)?")) {
            return "https://" + t;
        }
        return "https://www.google.com/search?q=" + java.net.URLEncoder.encode(t, java.nio.charset.StandardCharsets.UTF_8);
    }

    /** "www.example.com" becomes "example.com". */
    public static String host(String url) {
        try {
            String h = java.net.URI.create(url).getHost();
            return h == null ? url : h.startsWith("www.") ? h.substring(4) : h.startsWith("m.") ? h.substring(2) : h;
        } catch (IllegalArgumentException e) {
            return url;
        }
    }
}
