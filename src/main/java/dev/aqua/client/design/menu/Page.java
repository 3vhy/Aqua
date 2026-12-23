package dev.aqua.client.design.menu;

/**
 * One place in the menu: a category of modules, a module's settings, or an app such as Themes. A page
 * is laid out from the size it is given, so it works in the wide main window, in a small window of
 * its own and in a portrait column.
 */
interface Page {
    /** The title in the window's title bar. */
    String title();

    /** Draws this page's controls in the title bar, right-aligned at {@code right}; returns where they start. */
    default float toolbar(Gui g, float right, float cy) {
        return right;
    }

    /** Draws the content from (x, y) in the scrolled space; returns its height. */
    float render(Gui g, float x, float y, float w);

    /** True when the page fills the window itself instead of scrolling (see {@link #renderFixed}). */
    default boolean fixed(float w, float h) {
        return false;
    }

    default void renderFixed(Gui g, float x, float y, float w, float h) {}

    /** Where to scroll to, once (a setting opened from search); negative for nowhere. */
    default float takeScroll() {
        return -1;
    }

    /** Esc on this page: undo a page-level state first. Returns true if handled. */
    default boolean back() {
        return false;
    }
}
