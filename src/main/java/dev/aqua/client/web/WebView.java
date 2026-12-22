package dev.aqua.client.web;

import net.minecraft.util.Identifier;

/**
 * A live web page (made by {@link WebEngine}). The page runs in a real browser on this computer; its
 * picture arrives as a texture and input is passed on to it. All methods are for the client thread
 * and return at once.
 */
public interface WebView extends AutoCloseable {
    /** Loads an address. Text that is not an address is searched for with Google. */
    void navigate(String addressOrSearch);

    String url();

    String title();

    boolean loading();

    /** Why the page cannot be shown, or null. */
    String error();

    void back();

    void forward();

    void reload();

    /** Changes the page size in CSS pixels; {@code deviceScale} is texture pixels per CSS pixel. */
    void resize(int width, int height, float deviceScale);

    int width();

    int height();

    /** The page's picture (first row = top), or null until the first frame arrives. */
    Identifier texture();

    /** Counts the frames received, to tell whether the picture changed. */
    long frame();

    /** Positions are CSS pixels from the page's top left. Button: 0 left, 1 right, 2 middle. */
    void mouseMove(double x, double y);

    void mouseDown(double x, double y, int button);

    void mouseUp(double x, double y, int button);

    /** Scrolls by CSS pixels; positive dy moves the page's content up (towards the end). */
    void scroll(double x, double y, double dx, double dy);

    void type(String text);

    /** A non-text key by GLFW code (Enter, Backspace, arrows, ...) with GLFW modifier bits. */
    void key(int glfwKey, int modifiers, boolean down);

    /** Runs JavaScript in the page and ignores its result. */
    void run(String script);

    void setMuted(boolean muted);

    /** Hidden pages stop sending frames (and use far less CPU). */
    void setVisible(boolean visible);

    @Override
    void close();
}
