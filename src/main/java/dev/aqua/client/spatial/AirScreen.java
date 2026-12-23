package dev.aqua.client.spatial;

/**
 * Optional extras for a Screen shown in the air. Text boxes made with Minecraft's own widgets are
 * noticed without this; a screen that draws its own fields says here when it wants the keyboard.
 */
public interface AirScreen {
    /** True while a text field (or a key capture) of this screen is active: keys then go to it. */
    default boolean wantsKeyboard() {
        return false;
    }

    /** The player pressed Escape or clicked elsewhere: let go of the text field. */
    default void releaseKeyboard() {}

    /** Preferred size in GUI units, or null. */
    default int[] airSize() {
        return null;
    }
}
