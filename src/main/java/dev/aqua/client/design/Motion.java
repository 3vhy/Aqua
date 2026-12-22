package dev.aqua.client.design;

import dev.aqua.client.Aqua;

/**
 * Motion presets for {@link Spring}s. All interface motion uses one of these so the client moves
 * with one character: quick, soft, with at most a small overshoot.
 *
 * @param response period of the undamped spring in seconds (about how long the move takes)
 * @param damping  damping ratio: 1 settles without overshoot, lower values bounce a little
 */
public record Motion(float response, float damping) {
    /** Menus opening (fade + scale 0.96 to 1), pages changing. */
    public static final Motion STANDARD = new Motion(0.30f, 0.86f);
    /** Toggles, hover, small state changes. */
    public static final Motion SNAPPY = new Motion(0.22f, 0.90f);
    /** The tab pill morphing and the selected orbit node growing: a touch of bounce. */
    public static final Motion BOUNCY = new Motion(0.34f, 0.72f);
    /** Drag-release and scroll inertia (the orbit ring, scroll lists). */
    public static final Motion GLIDE = new Motion(0.42f, 1.0f);
    /** Hover glow and colour fades: no overshoot at all. */
    public static final Motion FADE = new Motion(0.24f, 1.0f);

    /** Scale a menu starts from when it opens. */
    public static final float OPEN_SCALE = 0.96f;

    /** True when the player turned on reduced animations. */
    public static boolean reduced() {
        return Aqua.ui() != null && Aqua.ui().reducedMotion.on();
    }

    /** Duration multiplier from the animation speed setting. */
    public static float durationScale() {
        if (Aqua.ui() == null) {
            return 1f;
        }
        return (float) (1.0 / Math.max(0.25, Aqua.ui().animationSpeed.d()));
    }
}
