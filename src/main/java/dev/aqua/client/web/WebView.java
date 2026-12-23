package dev.aqua.client.web;

import net.minecraft.client.gui.cursor.Cursor;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * A live web page (made by {@link WebEngine}). The page runs in a real browser on this computer; its
 * picture arrives as a texture and input is passed on to it. All methods are for the client thread
 * and return at once.
 *
 * <p>{@link WebDraw} draws a view with its loading, error and question states, and {@link WebInput}
 * passes a screen's keys on, so a host only has to say where the page goes.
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

    /**
     * Positions are CSS pixels from the page's top left. Button: 0 left, 1 right, 2 middle. A mobile
     * page gets the left button as a finger: dragging scrolls, and letting go in motion glides on.
     */
    void mouseMove(double x, double y);

    void mouseDown(double x, double y, int button);

    void mouseUp(double x, double y, int button);

    /** Scrolls by CSS pixels; positive dy moves the page's content up (towards the end). */
    void scroll(double x, double y, double dx, double dy);

    void type(String text);

    /**
     * A key by GLFW code with GLFW modifier bits. Pass every key, also the ones that type a character
     * (pages have shortcuts), and the characters themselves with {@link #type}. Copy, cut and paste
     * use the game's clipboard.
     */
    void key(int glfwKey, int modifiers, boolean down);

    /** Runs JavaScript in the page and ignores its result. */
    void run(String script);

    void setMuted(boolean muted);

    /** Hidden pages stop sending frames (and use far less CPU). */
    void setVisible(boolean visible);

    @Override
    void close();

    // ------------------------------------------------------------------ more, all optional to use

    boolean canGoBack();

    boolean canGoForward();

    void stop();

    boolean muted();

    /** 0 to 1, on top of the volume in the Web Browser module. */
    void setVolume(float volume);

    boolean visible();

    boolean mobile();

    /** True while a text field in the page has the focus: letters belong to the page now. */
    boolean editing();

    /** What the page plays, or null. */
    @Nullable
    WebMedia media();

    /** Plays or pauses the page's main video or sound. */
    void playPause();

    /** The pointer the page asks for (desktop pages). */
    Cursor cursor();

    /**
     * A question the page is asking, or null. Reading this says that the host shows questions; hosts
     * that never do have them answered with "cancel" after a moment.
     */
    @Nullable
    WebDialog dialog();

    /** A short message about the page for a few seconds ("Downloads are off"), or null. */
    @Nullable
    String notice();

    /** Receives pages that open in a new tab. Without a handler they open in this view, and Back returns. */
    void onNewPage(@Nullable Consumer<WebView> handler);

    /** True while the page's video player has given up; {@link WebRescue} offers a way on. */
    boolean stopped();

    /** Uses the clipboard's text as typed text. */
    void paste();

    boolean closed();
}
