package dev.aqua.client.web;

/** Opens web pages in game. Stub: the browser engine fills this in. */
public final class WebEngine {
    private WebEngine() {}

    /** True if a browser that can be used was found on this computer. */
    public static boolean available() {
        return false;
    }

    /** What the player can do when {@link #available()} is false. */
    public static String unavailableReason() {
        return "The browser engine is not installed";
    }

    /**
     * Opens a page.
     *
     * @param mobile ask sites for their phone version (touch scrolling, narrow layout)
     */
    public static WebView open(String url, int width, int height, float deviceScale, boolean mobile) {
        throw new IllegalStateException(unavailableReason());
    }
}
