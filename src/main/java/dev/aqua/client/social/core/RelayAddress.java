package dev.aqua.client.social.core;

import org.jetbrains.annotations.Nullable;

import java.net.URI;
import java.util.Locale;

/** A relay address the player typed, checked. */
public record RelayAddress(URI uri, String host) {
    /** Explains what is wrong with an address, or null if it can be used. */
    @Nullable
    public static String problem(String text) {
        try {
            parse(text);
            return null;
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
    }

    public static RelayAddress parse(String text) {
        String t = text.trim();
        if (t.isEmpty()) {
            throw new IllegalArgumentException("Enter a relay address");
        }
        if (!t.contains("://")) {
            t = "wss://" + t;
        }
        URI u;
        try {
            u = URI.create(t);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("That is not an address");
        }
        String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
        String host = u.getHost();
        if (host == null || host.isEmpty() || u.getUserInfo() != null) {
            throw new IllegalArgumentException("That is not an address");
        }
        if (!scheme.equals("wss") && !scheme.equals("ws")) {
            throw new IllegalArgumentException("A relay address starts with wss://");
        }
        if (scheme.equals("ws") && !local(host)) {
            throw new IllegalArgumentException("Outside your own network, a relay needs wss:// (encrypted)");
        }
        int port = u.getPort();
        boolean usual = port < 0 || port == (scheme.equals("wss") ? 443 : 80);
        String path = u.getRawPath() == null || u.getRawPath().isEmpty() ? "/" : u.getRawPath();
        String h = host.toLowerCase(Locale.ROOT) + (usual ? "" : ":" + port);
        return new RelayAddress(URI.create(scheme + "://" + h + path + (u.getRawQuery() != null ? "?" + u.getRawQuery() : "")), h);
    }

    /** True for this computer and private networks (by address, never by looking a name up). */
    static boolean local(String host) {
        String h = host.toLowerCase(Locale.ROOT);
        if (h.equals("localhost") || h.endsWith(".localhost") || h.endsWith(".local")) {
            return true;
        }
        if (h.startsWith("[") && h.endsWith("]")) {
            String v6 = h.substring(1, h.length() - 1);
            return v6.equals("::1") || v6.startsWith("fc") || v6.startsWith("fd") || v6.startsWith("fe80:");
        }
        if (!h.matches("\\d{1,3}(\\.\\d{1,3}){3}")) {
            return false;
        }
        String[] p = h.split("\\.");
        int a = Integer.parseInt(p[0]);
        int b = Integer.parseInt(p[1]);
        return a == 127 || a == 10 || a == 192 && b == 168 || a == 172 && b >= 16 && b < 32 || a == 169 && b == 254;
    }
}
